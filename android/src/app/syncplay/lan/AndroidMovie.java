package app.syncplay.lan;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.EOFException;
import java.io.IOException;
import java.util.Locale;

final class AndroidMovie implements LanHost.Movie {
    final ContentResolver resolver;
    final Uri uri;

    AndroidMovie(ContentResolver resolver, Uri uri) {
        this.resolver = resolver;
        this.uri = uri;
    }

    LanRoom read(Context context) throws IOException {
        String name = displayName();
        boolean music = name.toLowerCase(Locale.ROOT).endsWith(".mp3");
        if (!music && !name.toLowerCase(Locale.ROOT).endsWith(".mp4"))
            throw new IOException("برای میزبانی از گوشی، فایل MP3 یا MP4 انتخاب کنید.");
        long duration;
        MediaMetadataRetriever metadata = new MediaMetadataRetriever();
        try {
            metadata.setDataSource(context, uri);
            if (!"yes".equals(metadata.extractMetadata(music ? MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO : MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)))
                throw new IOException("محتوای فایل با پسوند آن سازگار نیست.");
            duration = Long.parseLong(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            if (duration <= 0) throw new IOException("مدت فایل قابل خواندن نیست.");
        } catch (IllegalArgumentException exception) {
            throw new IOException("این فایل MP3 یا MP4 روی اندروید باز نشد.", exception);
        } finally {
            metadata.release();
        }

        try (ParcelFileDescriptor.AutoCloseInputStream input = open(0)) {
            long length = input.getChannel().size();
            if (length <= 0) throw new IOException("ابتدا فایل را روی حافظهٔ گوشی دانلود کنید.");
            byte[] sample = new byte[(int) Math.min(32768, length)];
            int fingerprint = 0x811c9dc5;
            for (long offset : new long[]{0, (length - sample.length) / 2, length - sample.length}) {
                input.getChannel().position(offset);
                int filled = 0;
                while (filled < sample.length) {
                    int received = input.read(sample, filled, sample.length - filled);
                    if (received < 0) throw new EOFException("فایل رسانه کامل خوانده نشد.");
                    filled += received;
                }
                for (byte value : sample) fingerprint = (fingerprint ^ (value & 0xff)) * 0x01000193;
            }
            return new LanRoom(name, duration, length, String.format(Locale.ROOT, "%08x", fingerprint));
        }
    }

    private String displayName() throws IOException {
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getString(0);
        }
        throw new IOException("نام فایل قابل خواندن نیست.");
    }

    @Override public ParcelFileDescriptor.AutoCloseInputStream open(long start) throws IOException {
        ParcelFileDescriptor descriptor = resolver.openFileDescriptor(uri, "r");
        if (descriptor == null) throw new IOException("فایل در دسترس نیست.");
        ParcelFileDescriptor.AutoCloseInputStream input = new ParcelFileDescriptor.AutoCloseInputStream(descriptor);
        try {
            input.getChannel().position(start);
            return input;
        } catch (IOException exception) {
            input.close();
            throw exception;
        }
    }
}
