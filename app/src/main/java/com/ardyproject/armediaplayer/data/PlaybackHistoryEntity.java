package com.ardyproject.armediaplayer.data;

import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.ardyproject.armediaplayer.model.MediaItemModel;

@Entity(tableName = "playback_history")
public class PlaybackHistoryEntity {
    @PrimaryKey
    @NonNull
    public String uriString;

    public String title;
    public String artist;
    public String album;
    public long duration;
    public boolean isVideo;
    public long positionMs;
    public long updatedAt;

    public PlaybackHistoryEntity(@NonNull String uriString, String title, String artist,
                                 String album, long duration, boolean isVideo,
                                 long positionMs, long updatedAt) {
        this.uriString = uriString;
        this.title = title != null && !title.isEmpty() ? title : "Unknown Media";
        this.artist = artist != null && !artist.isEmpty() ? artist : (isVideo ? "Local Video" : "Unknown Artist");
        this.album = album != null && !album.isEmpty() ? album : (isVideo ? "Videos" : "Unknown Album");
        this.duration = duration;
        this.isVideo = isVideo;
        this.positionMs = positionMs;
        this.updatedAt = updatedAt;
    }

    public MediaItemModel toMediaItemModel() {
        MediaItemModel model = new MediaItemModel(
                uriString.hashCode(),
                title,
                artist,
                album,
                duration,
                Uri.parse(uriString),
                0L,
                0L,
                isVideo
        );
        if (isVideo && positionMs > 0L) {
            model.setWatchPositionMs(positionMs);
        }
        return model;
    }
}
