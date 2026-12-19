package app.syncplay.lan;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

final class LanRoom {
    private static final double[] RATES = {.5, .75, 1, 1.25, 1.5, 1.75, 2};
    final String id = UUID.randomUUID().toString().replace("-", "");
    final String filename, contentType;
    final String fingerprint;
    final long duration;
    final long size;
    private final long started = System.nanoTime();
    private Anchor current = new Anchor(0, 0, 0, 1, false, 0);
    private Anchor pending;

    LanRoom(String filename, long duration, long size, String fingerprint) {
        this.filename = filename;
        contentType = filename.toLowerCase(java.util.Locale.ROOT).endsWith(".mp3") ? "audio/mpeg" : "video/mp4";
        this.duration = duration;
        this.size = size;
        this.fingerprint = fingerprint;
    }

    double now() {
        return (System.nanoTime() - started) / 1_000_000.0;
    }

    synchronized boolean advance(double time) {
        if (pending != null && pending.at <= time) {
            current = pending;
            pending = null;
        }
        if (pending == null && current.playing && current.position(time) >= duration) {
            current = new Anchor(current.rev + 1, time, duration, current.rate, false, current.seek);
            return true;
        }
        return false;
    }

    synchronized boolean command(JSONObject input, int worstRtt) {
        if (!id.equals(input.optString("id"))) return false;
        double time = now();
        advance(time);
        Anchor base = pending != null ? pending : current;
        double deadline = pending != null ? pending.at : time + Math.max(125, Math.min(350, 100 + worstRtt));
        double position = Math.min(duration, base.position(deadline));
        double value = input.optDouble("value", Double.NaN);
        double rate = base.rate;
        long seek = base.seek;
        boolean playing = base.playing;
        switch (input.optString("op")) {
            case "play":
                if (position >= duration) { position = 0; seek++; }
                playing = true;
                break;
            case "pause":
                playing = false;
                break;
            case "skip":
            case "seek":
                if (!Double.isFinite(value)) return false;
                if ("skip".equals(input.optString("op"))) value += position;
                position = Math.max(0, Math.min(duration, value));
                if (position == duration) playing = false;
                seek++;
                break;
            case "rate":
                boolean valid = false;
                for (double allowed : RATES) valid |= allowed == value;
                if (!valid) return false;
                rate = value;
                break;
            default:
                return false;
        }
        pending = new Anchor(base.rev + 1, deadline, position, rate, playing, seek);
        return true;
    }

    synchronized String snapshot(int devices, boolean full, String inviteUrl) {
        JSONObject state = object("type", "state", "id", id, "now", now(), "current", current.json(),
                "devices", devices, "shared", true, "hostName", "اندروید", "inviteUrl", inviteUrl);
        if (pending != null) put(state, "next", pending.json());
        if (full) put(state, "media", object("id", id, "name", filename, "duration", duration,
                "size", size, "fingerprint", fingerprint, "contentType", contentType));
        return state.toString();
    }

    static JSONObject object(Object... fields) {
        JSONObject json = new JSONObject();
        for (int i = 0; i < fields.length; i += 2) put(json, (String) fields[i], fields[i + 1]);
        return json;
    }

    private static void put(JSONObject json, String key, Object value) {
        try {
            json.put(key, value);
        } catch (JSONException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static final class Anchor {
        final long rev, seek;
        final double at, pos, rate;
        final boolean playing;

        Anchor(long rev, double at, double pos, double rate, boolean playing, long seek) {
            this.rev = rev;
            this.at = at;
            this.pos = pos;
            this.rate = rate;
            this.playing = playing;
            this.seek = seek;
        }

        double position(double time) {
            return pos + (playing ? Math.max(0, time - at) * rate : 0);
        }

        JSONObject json() {
            return object("rev", rev, "at", at, "pos", pos, "rate", rate, "playing", playing, "seek", seek);
        }
    }
}
