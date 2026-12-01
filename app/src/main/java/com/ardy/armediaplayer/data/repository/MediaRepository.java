package com.ardy.armediaplayer.data.repository;

import android.os.Handler;
import android.os.Looper;

import com.ardy.armediaplayer.App;
import com.ardy.armediaplayer.data.db.FavoriteEntity;
import com.ardy.armediaplayer.data.db.MediaDao;
import com.ardy.armediaplayer.data.db.MediaEntity;

import java.util.ArrayList;
import java.util.List;

public class MediaRepository {

    public interface SongsCallback {
        void onSongs(List<MediaEntity> songs);
    }

    public interface FavoriteCallback {
        void onResult(boolean favorite);
    }

    private static MediaRepository instance;

    public static synchronized MediaRepository get() {
        if (instance == null) {
            instance = new MediaRepository();
        }
        return instance;
    }

    public MediaDao dao() {
        return App.get().db().mediaDao();
    }

    public void setFavorite(final String mediaId, final boolean favorite, final FavoriteCallback callback) {
        App.get().io().execute(() -> {
            if (favorite) {
                FavoriteEntity entity = new FavoriteEntity();
                entity.mediaId = mediaId;
                entity.createdAt = System.currentTimeMillis();
                dao().insertFavorite(entity);
            } else {
                dao().removeFavorite(mediaId);
            }
            if (callback != null) {
                new Handler(Looper.getMainLooper()).post(() -> callback.onResult(favorite));
            }
        });
    }

    public void isFavorite(final String mediaId, final FavoriteCallback callback) {
        App.get().io().execute(() -> {
            final boolean favorite = dao().favoriteCount(mediaId) > 0;
            new Handler(Looper.getMainLooper()).post(() -> callback.onResult(favorite));
        });
    }

    public void markPlayed(final String mediaId) {
        App.get().io().execute(() -> dao().touchPlayed(mediaId, System.currentTimeMillis()));
    }

    public void loadSongs(final List<String> mediaIds, final SongsCallback callback) {
        App.get().io().execute(() -> {
            List<MediaEntity> songs = new ArrayList<>();
            for (String id : mediaIds) {
                MediaEntity entity = dao().byId(id);
                if (entity != null) {
                    songs.add(entity);
                }
            }
            new Handler(Looper.getMainLooper()).post(() -> callback.onSongs(songs));
        });
    }
}
