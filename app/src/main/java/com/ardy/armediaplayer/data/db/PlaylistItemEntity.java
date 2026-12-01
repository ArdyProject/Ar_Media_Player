package com.ardy.armediaplayer.data.db;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "playlist_items")
public class PlaylistItemEntity {

    @PrimaryKey(autoGenerate = true)
    public int id;

    public int playlistId;
    public String mediaId;
    public int position;
}
