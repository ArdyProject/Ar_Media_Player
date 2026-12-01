package com.ardyproject.armediaplayer.data;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "playback_history")
public class PlaybackHistoryEntity {
    @PrimaryKey
    @NonNull
    public String uriString;

    public long positionMs;
    public long updatedAt;

    public PlaybackHistoryEntity(@NonNull String uriString, long positionMs, long updatedAt) {
        this.uriString = uriString;
        this.positionMs = positionMs;
        this.updatedAt = updatedAt;
    }
}
