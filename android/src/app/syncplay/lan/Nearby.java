package app.syncplay.lan;

import org.json.JSONObject;
import java.net.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.function.Supplier;

// Only SyncPlay participants advertise. A broadcast never contains the room URL.
final class Nearby implements AutoCloseable {
    interface Listener { void receive(String id,String name,String ip,String room,String kind,String link); }
    static final int PORT = 43821;
    final String id = UUID.randomUUID().toString().replace("-","");
    final String name;
    private final Supplier<List<String>> targets;
    private final Listener listener;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private volatile DatagramSocket socket;
    volatile boolean visible=true;
    volatile String room = "";
    private volatile boolean closed;

    Nearby(String name, Supplier<List<String>> targets, Listener listener) {
        this.name = name;
        this.targets = targets;
        this.listener = listener;
    }
    void start() {
        Thread rx = new Thread(() -> {
            try (DatagramSocket s = new DatagramSocket(null)) {
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(PORT));
                s.setBroadcast(true);
                socket = s;
                byte[] bytes = new byte[1024];
                while (!closed) {
                    DatagramPacket packet = new DatagramPacket(bytes, bytes.length);
                    s.receive(packet);
                    if(!visible) continue;
                    try {
                        String ip = packet.getAddress().getHostAddress();
                        if (!local(ip) || packet.getPort()!=PORT || packet.getLength()>=1024) continue;
                        JSONObject m = new JSONObject(new String(bytes,0,packet.getLength(),StandardCharsets.UTF_8));
                        String other=m.optString("id"), kind=m.optString("kind"), target=m.optString("to");
                        if (m.optInt("sp")!=2 || other.equals(id) || !other.matches("[0-9a-f]{32}")) continue;
                        if (!"hi".equals(kind) && !id.equals(target)) continue;
                        String who=m.optString("name").replaceAll("[\\p{Cc}\\p{Cf}]","").trim();
                        if (who.isEmpty() || who.length()>64) continue;
                        String key=m.optString("key");
                        String link = "invite".equals(kind) && key.matches("[0-9a-f]{32}")
                                ? "http://"+ip+":"+m.optInt("port")+"/"+key+"/" : "";
                        if ("hi".equals(kind)) send(ip,other,"here","");
                        listener.receive(other,who,ip,m.optString("room"),kind,link);
                    } catch (Exception ignored) { }
                }
            } catch (Exception ignored) {
                if (!closed) listener.receive("","","","","failed","");
            }
        },"SyncPlay nearby");
        rx.setDaemon(true);
        rx.start();
        worker.scheduleWithFixedDelay(() -> {
            try {
                if(visible) for (String ip:targets.get()) transmit(ip,"","hi","");
            } catch (Exception ignored) { }
        },150,2200,TimeUnit.MILLISECONDS);
    }

    static boolean local(String ip) {
        try {
            if (ip==null || !ip.matches("[0-9.]+")) return false;
            InetAddress a=InetAddress.getByName(ip);
            byte[] b=a.getAddress();
            return a instanceof Inet4Address && (a.isSiteLocalAddress() || (b[0]==100 && (b[1]&192)==64));
        } catch(Exception ignored) {return false;}
    }
    void send(String ip,String target,String kind,String link) {
        if (closed) return;
        try { worker.execute(()->transmit(ip,target,kind,link)); }
        catch (RejectedExecutionException ignored) { }
    }
    private void transmit(String ip,String target,String kind,String link) {
        try {
            DatagramSocket s=socket;
            if (closed || s==null) return;
            JSONObject m=LanRoom.object("sp",2,"kind",kind,"id",id,"name",name,"to",target,"room",room);
            if ("invite".equals(kind)) {
                URI uri=SessionLink.parse(link);
                if (uri==null) return;
                m.put("key",uri.getPath().substring(1,33));
                m.put("port",uri.getPort());
            }
            byte[] b=m.toString().getBytes(StandardCharsets.UTF_8);
            s.send(new DatagramPacket(b,b.length,InetAddress.getByName(ip),PORT));
        } catch(Exception ignored) { }
    }
    @Override public void close() {
        closed=true;
        worker.shutdownNow();
        if (socket!=null) socket.close();
    }
}
