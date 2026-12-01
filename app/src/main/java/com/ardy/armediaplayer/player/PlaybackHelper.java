package com.ardy.armediaplayer.player;

import android.content.ComponentName;
import android.content.Context;
import android.net.Uri;

import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.ardy.armediaplayer.data.db.MediaEntity;
import com.ardy.armediaplayer.data.repository.MediaRepository;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class PlaybackHelper {

    private static MediaController controller;

    private PlaybackHelper() {
    }

    public static MediaController controller() {
        return controller;
    }

    public static void withController(Context context, Consumer<MediaController> action) {
        if (controller != null) {
            action.accept(controller);
            return;
        }
        final Context app = context.getApplicationContext();
        SessionToken token = new SessionToken(app, new ComponentName(app, PlaybackService.class));
        ListenableFuture<MediaController> future = new MediaController.Builder(app, token).buildAsync();
        future.addListener(() -> {
            try {
                controller = future.get();
                action.accept(controller);
            } catch (Exception ignored) {
                // The service could not be reached; the UI stays idle instead of crashing.
            }
        }, ContextCompat.getMainExecutor(app));
    }

    public static Uri artworkUri(MediaEntity entity) {
        if (entity == null || entity.video || entity.albumId <= 0) {
            return null;
        }
        return Uri.parse("content://media/external/audio/albumart/" + entity.albumId);
    }

    public static MediaItem toMediaItem(MediaEntity entity) {
        MediaMetadata.Builder metadata = new MediaMetadata.Builder()
                .setTitle(entity.title)
                .setArtist(entity.artist)
                .setAlbumTitle(entity.album);
        Uri art = artworkUri(entity);
        if (art != null) {
            metadata.setArtworkUri(art);
        }
        return new MediaItem.Builder()
                .setMediaId(entity.id)
                .setUri(entity.uri)
                .setMediaMetadata(metadata.build())
                .build();
    }

    public static void playQueue(Context context, List<MediaEntity> items, int startIndex) {
        if (items == null || items.isEmpty()) {
            return;
        }
        final List<MediaItem> mediaItems = new ArrayList<>();
        for (MediaEntity entity : items) {
            mediaItems.add(toMediaItem(entity));
        }
        final int index = Math.max(0, Math.min(startIndex, mediaItems.size() - 1));
        final MediaEntity first = items.get(index);
        withController(context, c -> {
            c.setMediaItems(mediaItems, index, 0L);
            c.prepare();
            c.play();
            MediaRepository.get().markPlayed(first.id);
        });
    }

    public static void playNext(Context context, MediaEntity entity) {
        withController(context, c -> {
            int current = c.getCurrentMediaItemIndex();
            c.addMediaItem(Math.max(0, current + 1), toMediaItem(entity));
        });
    }

    public static void addToQueue(Context context, MediaEntity entity) {
        withController(context, c -> c.addMediaItem(toMediaItem(entity)));
    }
}
