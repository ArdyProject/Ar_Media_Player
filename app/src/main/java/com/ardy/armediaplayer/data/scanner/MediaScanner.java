package com.ardy.armediaplayer.data.scanner;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;

import com.ardy.armediaplayer.App;
import com.ardy.armediaplayer.data.db.MediaDao;
import com.ardy.armediaplayer.data.db.MediaEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reads the media that already exists on the device through MediaStore and mirrors it into Room.
 * Original files are only read, never modified or deleted.
 */
public final class MediaScanner {

    public interface Listener {
        void onFinished(int audioCount, int videoCount);
    }

    private MediaScanner() {
    }

    public static void scan(Context context, Listener listener) {
        final Context appContext = context.getApplicationContext();
        App.get().io().execute(() -> {
            List<MediaEntity> items = new ArrayList<>();
            int audio = scanAudio(appContext, items);
            int video = scanVideo(appContext, items);
            MediaDao dao = App.get().db().mediaDao();
            if (!items.isEmpty()) {
                dao.upsertAll(items);
            }
            pruneMissing(dao, items);
            final int audioTotal = audio;
            final int videoTotal = video;
            if (listener != null) {
                new Handler(Looper.getMainLooper()).post(() -> listener.onFinished(audioTotal, videoTotal));
            }
        });
    }

    private static void pruneMissing(MediaDao dao, List<MediaEntity> scanned) {
        Set<String> found = new HashSet<>();
        for (MediaEntity entity : scanned) {
            found.add(entity.id);
        }
        List<String> missing = new ArrayList<>();
        for (String id : dao.allIds()) {
            if (!found.contains(id)) {
                missing.add(id);
            }
        }
        if (!missing.isEmpty()) {
            dao.deleteByIds(missing);
        }
    }

    private static int scanAudio(Context context, List<MediaEntity> out) {
        Uri collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] projection = new String[]{
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.DATE_ADDED
        };
        int count = 0;
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    collection, projection, null, null,
                    MediaStore.Audio.Media.DATE_ADDED + " DESC");
            if (cursor == null) {
                return 0;
            }
            while (cursor.moveToNext()) {
                long mediaId = cursor.getLong(0);
                MediaEntity entity = new MediaEntity();
                entity.id = "a" + mediaId;
                entity.uri = ContentUris.withAppendedId(collection, mediaId).toString();
                entity.title = safeString(cursor, 1, "Unknown track");
                entity.artist = safeString(cursor, 2, "Unknown artist");
                entity.album = safeString(cursor, 3, "Unknown album");
                entity.albumId = cursor.getLong(4);
                entity.durationMs = cursor.getLong(5);
                entity.sizeBytes = cursor.getLong(6);
                entity.mimeType = safeString(cursor, 7, "");
                entity.dateAdded = cursor.getLong(8) * 1000L;
                entity.video = false;
                out.add(entity);
                count++;
            }
        } catch (Exception ignored) {
            // An inaccessible provider or a revoked permission must never crash the app.
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return count;
    }

    private static int scanVideo(Context context, List<MediaEntity> out) {
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = new String[]{
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
                MediaStore.Video.Media.MIME_TYPE
        };
        int count = 0;
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    collection, projection, null, null,
                    MediaStore.Video.Media.DATE_ADDED + " DESC");
            if (cursor == null) {
                return 0;
            }
            while (cursor.moveToNext()) {
                long mediaId = cursor.getLong(0);
                MediaEntity entity = new MediaEntity();
                entity.id = "v" + mediaId;
                entity.uri = ContentUris.withAppendedId(collection, mediaId).toString();
                entity.title = safeString(cursor, 1, "Untitled video");
                entity.artist = "";
                entity.album = safeString(cursor, 7, "");
                entity.durationMs = cursor.getLong(2);
                entity.sizeBytes = cursor.getLong(3);
                entity.width = cursor.getInt(4);
                entity.height = cursor.getInt(5);
                entity.dateAdded = cursor.getLong(6) * 1000L;
                entity.mimeType = safeString(cursor, 8, "");
                entity.bucket = safeString(cursor, 7, "");
                entity.video = true;
                out.add(entity);
                count++;
            }
        } catch (Exception ignored) {
            // Ignore broken providers.
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return count;
    }

    private static String safeString(Cursor cursor, int index, String fallback) {
        String value = cursor.getString(index);
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        return value;
    }
}
