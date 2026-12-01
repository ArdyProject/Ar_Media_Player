package com.ardyproject.armediaplayer.model;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "playlist_items")
public class PlaylistItemEntity {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long playlistId;
    public String title;
    public String artist;
    public String uriString;
    public long duration;
    public boolean isVideo;

    public PlaylistItemEntity(long playlistId, String title, String artist,
                              String uriString, long duration, boolean isVideo) {
        this.playlistId = playlistId;
        this.title = title;
        this.artist = artist;
        this.uriString = uriString;
        this.duration = duration;
        this.isVideo = isVideo;
    }
}
