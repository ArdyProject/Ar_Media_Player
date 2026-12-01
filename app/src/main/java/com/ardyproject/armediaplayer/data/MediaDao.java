package com.ardyproject.armediaplayer.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.ardyproject.armediaplayer.model.PlaylistEntity;
import com.ardyproject.armediaplayer.model.PlaylistItemEntity;

import java.util.List;

@Dao
public interface MediaDao {
    @Insert
    long insertPlaylist(PlaylistEntity playlist);

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    List<PlaylistEntity> getAllPlaylists();

    @Insert
    void insertPlaylistItem(PlaylistItemEntity item);

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId")
    List<PlaylistItemEntity> getItemsForPlaylist(long playlistId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void savePlaybackPosition(PlaybackHistoryEntity history);

    @Query("SELECT positionMs FROM playback_history WHERE uriString = :uriString LIMIT 1")
    Long getSavedPosition(String uriString);
}
