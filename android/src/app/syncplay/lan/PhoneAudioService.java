package app.syncplay.lan;

import android.app.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import java.util.Arrays;

/** Captures only playback which Android and the producing app allow to be shared. */
public final class PhoneAudioService extends Service {
    interface Listener {
        void started();
        void samples(byte[] pcm);
        void signal(boolean audible);
        void ended(boolean failed);
    }

    static volatile Listener requested;
    private static final String CHANNEL = "syncplay-phone-audio";
    static final int RATE = 48000;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener owner;
    private MediaProjection projection;
    private AudioRecord record;
    private volatile boolean running;
    private boolean failed;
    private Thread reader;
    private PowerManager.WakeLock wakeLock;

    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onTaskRemoved(Intent rootIntent) { stopSelf(); }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        if (intent == null || "stop".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (owner != null) return START_NOT_STICKY;
        owner = requested;
        try {
            boolean english = intent.getBooleanExtra("english", false);
            NotificationManager notifications = getSystemService(NotificationManager.class);
            notifications.createNotificationChannel(new NotificationChannel(CHANNEL,
                    "SyncPlay audio", NotificationManager.IMPORTANCE_LOW));
            Intent stop = new Intent(this, PhoneAudioService.class).setAction("stop");
            PendingIntent action = PendingIntent.getService(this, 1, stop,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            PendingIntent show = PendingIntent.getActivity(this, 2,
                    new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification notice = new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_media_play)
                    .setContentTitle("SyncPlay")
                    .setContentText(english ? "Sharing phone audio" : "در حال اشتراک صدای گوشی")
                    .setOngoing(true).setContentIntent(show)
                    .addAction(android.R.drawable.ic_menu_close_clear_cancel,
                            english ? "Stop" : "توقف", action).build();
            startForeground(23, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            if (owner == null || Build.VERSION.SDK_INT < 29) throw new IllegalStateException();

            MediaProjectionManager manager = getSystemService(MediaProjectionManager.class);
            projection = manager.getMediaProjection(intent.getIntExtra("result", 0),
                    intent.getParcelableExtra("consent"));
            if (projection == null) throw new IllegalStateException();
            projection.registerCallback(new MediaProjection.Callback() {
                @Override public void onStop() { stopSelf(); }
            }, main);
            AudioPlaybackCaptureConfiguration config = new AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .excludeUid(android.os.Process.myUid()).build();
            AudioFormat format = new AudioFormat.Builder().setSampleRate(RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build();
            int minimum = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT);
            if (minimum <= 0) throw new IllegalStateException();
            record = new AudioRecord.Builder().setAudioFormat(format)
                    .setAudioPlaybackCaptureConfig(config).setBufferSizeInBytes(Math.max(minimum * 2, 15360)).build();
            record.startRecording();
            if (record.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) throw new IllegalStateException();
            wakeLock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SyncPlay:PhoneAudio");
            wakeLock.acquire();
            running = true;
            owner.started();
            AudioRecord source = record;
            Listener target = owner;
            reader = new Thread(() -> read(source, target), "SyncPlay phone audio");
            reader.start();
        } catch (Exception exception) {
            failed = true;
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void read(AudioRecord source, Listener target) {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
        // 40 ms, little-endian stereo PCM. No recordings are kept on disk.
        byte[] chunk = new byte[RATE * 4 / 25];
        int filled = 0;
        long lastSound = 0;
        boolean audible = false;
        while (running) {
            int count = source.read(chunk, filled, chunk.length - filled, AudioRecord.READ_BLOCKING);
            if (count < 0) {
                if (running) main.post(() -> { failed = true; stopSelf(); });
                break;
            }
            filled += count;
            if (filled == chunk.length) {
                if (running) {
                    long now = SystemClock.elapsedRealtime();
                    for (int i = 0; i < chunk.length; i += 2) {
                        int sample = (short)((chunk[i] & 255) | (chunk[i+1] << 8));
                        if (Math.abs(sample) > 60) { lastSound = now; break; }
                    }
                    boolean heard = lastSound != 0 && now - lastSound < 3000;
                    if (audible != heard) {
                        audible = heard;
                        target.signal(audible);
                    }
                    target.samples(Arrays.copyOf(chunk, chunk.length));
                }
                filled = 0;
            }
        }
    }

    @Override public void onDestroy() {
        running = false;
        if (record != null) {
            try { record.stop(); } catch (Exception ignored) {}
            try { if (reader != null) reader.join(500); } catch (InterruptedException ignored) {}
            record.release();
        }
        if (projection != null) projection.stop();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        if (owner != null) owner.ended(failed);
        owner = null;
        stopForeground(true);
        super.onDestroy();
    }
}
