package com.ardyproject.armediaplayer.utils;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.MediaStore;

import androidx.documentfile.provider.DocumentFile;

import com.ardyproject.armediaplayer.data.AppDatabase;
import com.ardyproject.armediaplayer.data.MediaDao;
import com.ardyproject.armediaplayer.model.MediaItemModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MediaScanner {

    public static List<MediaItemModel> scanAudio(Context context) {
        List<MediaItemModel> list = new ArrayList<>();
        ContentResolver resolver = context.getContentResolver();
        Uri collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;

        String[] projection = new String[]{
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE
        };

        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0";
        String sortOrder = MediaStore.Audio.Media.TITLE + " ASC";

        try (Cursor cursor = resolver.query(collection, projection, selection, null, sortOrder)) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
                int artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
                int albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
                int albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);
                int durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
                int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE);

                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    String title = cursor.getString(titleCol);
                    String artist = cursor.getString(artistCol);
                    String album = cursor.getString(albumCol);
                    long albumId = cursor.getLong(albumIdCol);
                    long duration = cursor.getLong(durationCol);
                    long size = cursor.getLong(sizeCol);
                    Uri contentUri = ContentUris.withAppendedId(collection, id);

                    list.add(new MediaItemModel(id, title, artist, album, duration, contentUri, albumId, size, false));
                }
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public static List<MediaItemModel> scanVideo(Context context) {
        List<MediaItemModel> list = new ArrayList<>();
        ContentResolver resolver = context.getContentResolver();
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        MediaDao dao = AppDatabase.getInstance(context).mediaDao();

        String[] projection = new String[]{
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE
        };

        String sortOrder = MediaStore.Video.Media.DATE_ADDED + " DESC";

        try (Cursor cursor = resolver.query(collection, projection, null, null, sortOrder)) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE);
                int durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION);
                int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);

                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    String title = cursor.getString(titleCol);
                    long duration = cursor.getLong(durationCol);
                    long size = cursor.getLong(sizeCol);
                    Uri contentUri = ContentUris.withAppendedId(collection, id);

                    MediaItemModel item = new MediaItemModel(id, title, "Local Video", "Videos", duration, contentUri, 0L, size, true);
                    Long savedPos = dao.getSavedPosition(item.getUriString());
                    if (savedPos != null && savedPos > 0L) {
                        item.setWatchPositionMs(savedPos);
                    }
                    list.add(item);
                }
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public static String getFolderDisplayName(Context context, Uri treeUri) {
        try {
            DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
            if (root != null && root.getName() != null) {
                return root.getName();
            }
        } catch (Exception ignored) {
        }
        return "Selected Folder";
    }

    public static List<MediaItemModel> scanSafDirectory(Context context, Uri treeUri, boolean videoMode) {
        List<MediaItemModel> results = new ArrayList<>();
        try {
            DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
            if (root == null || !root.exists()) return results;
            String folderName = root.getName() != null ? root.getName() : "Selected Folder";
            MediaDao dao = videoMode ? AppDatabase.getInstance(context).mediaDao() : null;
            traverseDocumentTree(context, root, folderName, videoMode, dao, results);
        } catch (Exception ignored) {
        }
        return results;
    }

    private static void traverseDocumentTree(Context context, DocumentFile dir, String folderName,
                                             boolean videoMode, MediaDao dao, List<MediaItemModel> out) {
        DocumentFile[] files = dir.listFiles();
        for (DocumentFile file : files) {
            if (file.isDirectory()) {
                traverseDocumentTree(context, file, folderName, videoMode, dao, out);
            } else if (file.isFile()) {
                String name = file.getName() != null ? file.getName() : "Unknown";
                String type = file.getType();
                boolean matches = videoMode ? isVideoFile(type, name) : isAudioFile(type, name);
                if (matches) {
                    long duration = extractDurationSafe(context, file.getUri());
                    MediaItemModel item = new MediaItemModel(
                            file.getUri().toString().hashCode(),
                            stripExtension(name),
                            folderName,
                            folderName,
                            duration,
                            file.getUri(),
                            0L,
                            file.length(),
                            videoMode
                    );
                    if (videoMode && dao != null) {
                        Long savedPos = dao.getSavedPosition(item.getUriString());
                        if (savedPos != null && savedPos > 0L) {
                            item.setWatchPositionMs(savedPos);
                        }
                    }
                    out.add(item);
                }
            }
        }
    }

    private static boolean isAudioFile(String mime, String name) {
        if (mime != null && mime.toLowerCase(Locale.ROOT).startsWith("audio/")) return true;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".mp3") || lower.endsWith(".m4a") || lower.endsWith(".wav")
                || lower.endsWith(".flac") || lower.endsWith(".ogg") || lower.endsWith(".aac")
                || lower.endsWith(".opus") || lower.endsWith(".wma");
    }

    private static boolean isVideoFile(String mime, String name) {
        if (mime != null && mime.toLowerCase(Locale.ROOT).startsWith("video/")) return true;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".webm")
                || lower.endsWith(".avi") || lower.endsWith(".mov") || lower.endsWith(".3gp")
                || lower.endsWith(".flv") || lower.endsWith(".m4v");
    }

    private static String stripExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    private static long extractDurationSafe(Context context, Uri uri) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(context, uri);
            String dur = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (dur != null) {
                return Long.parseLong(dur);
            }
        } catch (Exception ignored) {
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }
        return 0L;
    }
}
