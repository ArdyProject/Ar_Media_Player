package com.ardy.armediaplayer.data.db;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "playlists")
public class PlaylistEntity {

    @PrimaryKey(autoGenerate = true)
    public int id;

    public String name;
    public long createdDate;
}
