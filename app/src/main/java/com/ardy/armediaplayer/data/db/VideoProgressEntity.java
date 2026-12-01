package com.ardy.armediaplayer.data.db;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "video_progress")
public class VideoProgressEntity {

    @PrimaryKey
    @NonNull
    public String mediaId = "";

    public long positionMs;
    public long durationMs;
    public long updatedAt;
}
