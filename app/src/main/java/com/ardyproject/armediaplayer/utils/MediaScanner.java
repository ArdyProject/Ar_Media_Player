package com.ardyproject.armediaplayer.utils;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import androidx.documentfile.provider.DocumentFile;

import com.ardyproject.armediaplayer.model.MediaItemModel;

import java.util.ArrayList;
import java.util.List;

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
                int durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
                int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE);

                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    String title = cursor.getString(titleCol);
                    String artist = cursor.getString(artistCol);
                    String album = cursor.getString(albumCol);
                    long duration = cursor.getLong(durationCol);
                    long size = cursor.getLong(sizeCol);
                    Uri contentUri = ContentUris.withAppendedId(collection, id);

                    list.add(new MediaItemModel(id, title, artist, album, duration, contentUri, size, false));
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

                    list.add(new MediaItemModel(id, title, "Local Video", "Videos", duration, contentUri, size, true));
                }
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public static List<MediaItemModel> scanSafDirectory(Context context, Uri treeUri, boolean videoMode) {
        List<MediaItemModel> results = new ArrayList<>();
        DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
        if (root == null || !root.exists()) return results;
        traverseDocumentTree(root, videoMode, results);
        return results;
    }

    private static void traverseDocumentTree(DocumentFile dir, boolean videoMode, List<MediaItemModel> out) {
        DocumentFile[] files = dir.listFiles();
        for (DocumentFile file : files) {
            if (file.isDirectory()) {
                traverseDocumentTree(file, videoMode, out);
            } else if (file.isFile()) {
                String type = file.getType();
                if (type != null) {
                    if (videoMode && type.startsWith("video/")) {
                        out.add(new MediaItemModel(file.hashCode(), file.getName(), "SAF Folder",
                                "External Folder", 0L, file.getUri(), file.length(), true));
                    } else if (!videoMode && type.startsWith("audio/")) {
                        out.add(new MediaItemModel(file.hashCode(), file.getName(), "SAF Folder",
                                "External Folder", 0L, file.getUri(), file.length(), false));
                    }
                }
            }
        }
    }
}
