package com.ardy.armediaplayer.data.db;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "media")
public class MediaEntity {

    @PrimaryKey
    @NonNull
    public String id = "";

    public String uri;
    public String title;
    public String artist;
    public String album;
    public String mimeType;
    public String bucket;
    public long durationMs;
    public long sizeBytes;
    public long albumId;
    public long dateAdded;
    public long lastPlayedAt;
    public int width;
    public int height;
    public boolean video;
}
