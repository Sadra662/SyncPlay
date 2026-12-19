package app.syncplay.lan;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import fi.iki.elonen.NanoWSD;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

final class LanHost extends NanoWSD {
    interface Assets {
        InputStream open(String name) throws IOException;
    }

    interface Movie {
        InputStream open(long start) throws IOException;
    }

    private final String base = "/" + token() + "/";
    private final LanRoom room;
    private final Assets assets;
    private final Movie movie;
    private final String address;
    private final boolean liveAudio;
    private final Set<Client> clients = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor();
    private volatile String invitationQr = "";
    private volatile boolean closed;
    volatile boolean audioDetected;
    private double lastBeat;

    LanHost(String address, LanRoom room, Assets assets, Movie movie) {
        this(address, room, assets, movie, false);
    }

    LanHost(String address, LanRoom room, Assets assets, Movie movie, boolean liveAudio) {
        super(0);
        this.address = address;
        this.room = room;
        this.assets = assets;
        this.movie = movie;
        this.liveAudio = liveAudio;
    }

    void open() throws IOException {
        super.start(20000, true);
        try {
            invitationQr = qr(inviteUrl());
            clock.scheduleWithFixedDelay(() -> {
                double now = room.now();
                if (room.advance(now) || now - lastBeat >= 1600) {
                    lastBeat = now;
                    publish();
                }
            }, 100, 100, TimeUnit.MILLISECONDS);
        } catch (Exception exception) {
            stop();
            throw new IOException("Unable to create the QR invitation", exception);
        }
    }

    String inviteUrl() {
        return "http://" + advertisedHost() + base;
    }

    String ownUrl() {
        return "http://" + loopbackHost() + base;
    }

    private String advertisedHost() {
        return address + ":" + getListeningPort();
    }

    private String loopbackHost() {
        return "127.0.0.1:" + getListeningPort();
    }

    private static String token() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        StringBuilder text = new StringBuilder(32);
        for (byte value : bytes) text.append(String.format(Locale.ROOT, "%02x", value & 0xff));
        return text.toString();
    }

    private static String qr(String url) throws Exception {
            com.google.zxing.common.BitMatrix matrix =
                    new QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 0, 0);
            int size = matrix.getWidth();
            StringBuilder svg = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ");
            svg.append(size).append(' ').append(size).append("\" shape-rendering=\"crispEdges\"><path fill=\"white\" d=\"M0 0h")
                    .append(size).append('v').append(size).append("H0z\"/><path fill=\"black\" d=\"");
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    if (matrix.get(x, y)) svg.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
                }
            }
            return svg.append("\"/></svg>").toString();
    }

    @Override public Response serve(IHTTPSession request) {
        String host = request.getHeaders().get("host");
        if (closed || !(advertisedHost().equals(host) || loopbackHost().equals(host)) ||
                !request.getUri().startsWith(base)) return reply(Response.Status.NOT_FOUND);
        if (request.getMethod() != Method.GET && request.getMethod() != Method.HEAD)
            return reply(Response.Status.METHOD_NOT_ALLOWED);
        if (request.getUri().equals(base + "sync")) {
            if (request.getMethod() != Method.GET || !isWebsocketRequested(request) ||
                    !("http://" + host).equals(request.getHeaders().get("origin"))) return reply(Response.Status.FORBIDDEN);
            if (clients.size() >= 16) return reply(Response.Status.TOO_MANY_REQUESTS);
            return super.serve(request);
        }
        Response response = serveHttp(request);
        response.addHeader("Cache-Control", "private, no-store");
        response.addHeader("Referrer-Policy", "no-referrer");
        response.addHeader("Cross-Origin-Resource-Policy", "same-origin");
        response.addHeader("X-Content-Type-Options", "nosniff");
        response.addHeader("Content-Security-Policy", "default-src 'self'; connect-src 'self' ws://" + host +
                " https://0.peerjs.com wss://0.peerjs.com; media-src 'self' blob:; img-src 'self' data:; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; object-src 'none'; base-uri 'none'");
        return response;
    }

    @Override protected Response serveHttp(IHTTPSession request) {
        String path = request.getUri().substring(base.length());
        String resource;
        String type;
        switch (path) {
            case "": resource = liveAudio ? "live.html" : "index.html"; type = "text/html"; break;
            case "online.html": resource = path; type = "text/html"; break;
            case "peerjs-LICENSE.txt": resource=path;type="text/plain";break;
            case "peerjs.min.js":
            case "online.js":
            case "live.js":
            case "phone-audio.js":
            case "lang.js":
            case "app.js":
            case "sync.js": resource = path; type = "text/javascript"; break;
            case "style.css": resource = path; type = "text/css"; break;
            case "invite.png":
                return newFixedLengthResponse(Response.Status.OK, "image/svg+xml", invitationQr);
            default:
                return !liveAudio && path.equals("movie/" + room.id) ? serveMovie(request) : reply(Response.Status.NOT_FOUND);
        }
        try (InputStream input = assets.open(resource)) {
            java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) data.write(buffer, 0, count);
            return newFixedLengthResponse(Response.Status.OK, type + "; charset=utf-8",
                    new ByteArrayInputStream(data.toByteArray()), data.size());
        } catch (IOException exception) {
            return reply(Response.Status.NOT_FOUND);
        }
    }

    private Response serveMovie(IHTTPSession request) {
        String header = request.getHeaders().get("range");
        long start = 0, end = room.size - 1;
        if (header != null) {
            if (!header.startsWith("bytes=")) return invalidRange();
            String range = header.substring(6);
            int divider = range.indexOf('-');
            if (divider < 0 || range.indexOf(',') >= 0) return invalidRange();
            try {
                String after = range.substring(divider + 1);
                if (divider == 0) {
                    long count = Long.parseLong(after);
                    if (count < 1) return invalidRange();
                    start = Math.max(0, room.size - count);
                } else {
                    start = Long.parseLong(range.substring(0, divider));
                    if (!after.isEmpty()) end = Math.min(end, Long.parseLong(after));
                }
            } catch (NumberFormatException exception) {
                return invalidRange();
            }
            if (start < 0 || end < start || start >= room.size) return invalidRange();
        }
        try {
            InputStream data = request.getMethod() == Method.HEAD
                    ? new ByteArrayInputStream(new byte[0]) : movie.open(start);
            Response reply = newFixedLengthResponse(header == null ? Response.Status.OK : Response.Status.PARTIAL_CONTENT,
                    room.contentType, data, end - start + 1);
            reply.addHeader("Accept-Ranges", "bytes");
            if (header != null) reply.addHeader("Content-Range", "bytes " + start + "-" + end + "/" + room.size);
            return reply;
        } catch (IOException exception) {
            return reply(Response.Status.INTERNAL_ERROR);
        }
    }

    private Response invalidRange() {
        Response reply = reply(Response.Status.RANGE_NOT_SATISFIABLE);
        reply.addHeader("Content-Range", "bytes */" + room.size);
        return reply;
    }

    private static Response reply(Response.Status status) {
        return newFixedLengthResponse(status, "text/plain; charset=utf-8", "");
    }

    @Override protected WebSocket openWebSocket(IHTTPSession session) {
        return new Client(session);
    }

    private synchronized void publish() {
        String state = snapshot();
        for (Client client : clients) client.enqueue(state);
    }

    private synchronized void refresh(Client client) {
        client.enqueue(snapshot());
    }

    private String snapshot() {
        if (liveAudio) return LanRoom.object("type", "live", "devices", clients.size(), "audioDetected", audioDetected,
                "inviteUrl", inviteUrl()).toString();
        return room.snapshot(clients.size(), true, inviteUrl());
    }

    void broadcastAudio(byte[] pcm) {
        if (!liveAudio || closed) return;
        for (Client client : clients)
            if (client.listening) client.enqueue(pcm);
    }

    @Override public void stop() {
        closed = true;
        clock.shutdownNow();
        for (Client client : clients) client.stopSender();
        super.stop();
    }

    private final class Client extends WebSocket {
        final LinkedBlockingDeque<Object> out = new LinkedBlockingDeque<>(12);
        volatile boolean listening;
        volatile Thread sender;
        volatile int rtt = 40;
        double window = room.now();
        int received;

        Client(IHTTPSession request) {
            super(request);
        }

        @Override protected void onOpen() {
            if (closed) return;
            clients.add(this);
            sender = new Thread(() -> {
                try {
                    while (isOpen()) {
                        Object message = out.takeFirst();
                        if (message instanceof byte[]) send((byte[]) message);
                        else send((String) message);
                    }
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                } catch (IOException exception) {
                    stopSender();
                }
            }, "SyncPlay socket sender");
            sender.setDaemon(true);
            sender.start();
            publish();
        }

        void enqueue(Object data) {
            if (!out.offerLast(data)) {
                out.pollFirst();
                out.offerLast(data);
            }
        }

        @Override protected void onMessage(WebSocketFrame frame) {
            double at = room.now();
            if (at - window >= 1000) { window = at; received = 0; }
            if (++received > 40 || frame.getBinaryPayload().length > 2048) return;
            try {
                JSONObject input = new JSONObject(frame.getTextPayload());
                if (liveAudio) {
                    if ("listen".equals(input.optString("type"))) listening = true;
                    if ("mute".equals(input.optString("type"))) {
                        listening = false;
                        out.removeIf(item -> item instanceof byte[]);
                    }
                    return;
                }
                switch (input.optString("type")) {
                    case "hello":
                        refresh(this);
                        break;
                    case "ping":
                        double t = input.optDouble("t", Double.NaN);
                        if (!Double.isFinite(t)) break;
                        rtt = Math.max(0, Math.min(10000, input.optInt("rtt", rtt)));
                        enqueue(LanRoom.object("type", "pong", "t", t, "received", at, "sent", room.now()).toString());
                        break;
                    case "cmd":
                        int worst = 0;
                        for (Client client : clients) worst = Math.max(worst, client.rtt);
                        if (room.command(input, worst)) publish();
                        break;
                }
            } catch (JSONException ignored) { }
        }

        @Override protected void onPong(WebSocketFrame ttl) { }

        @Override protected void onException(IOException exception) {
            stopSender();
        }

        @Override protected void onClose(WebSocketFrame.CloseCode code, String message, boolean remote) {
            stopSender();
        }

        void stopSender() {
            listening = false;
            Thread thread = sender;
            if (thread != null && thread != Thread.currentThread()) thread.interrupt();
            if (clients.remove(this)) publish();
        }
    }
}
