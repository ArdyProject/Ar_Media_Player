package com.ardyproject.armediaplayer.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface MediaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void savePlaybackHistory(PlaybackHistoryEntity history);

    @Query("SELECT * FROM playback_history WHERE uriString = :uriString LIMIT 1")
    PlaybackHistoryEntity getHistoryByUri(String uriString);

    @Query("SELECT positionMs FROM playback_history WHERE uriString = :uriString LIMIT 1")
    Long getSavedPosition(String uriString);

    @Query("SELECT * FROM playback_history ORDER BY updatedAt DESC LIMIT 60")
    List<PlaybackHistoryEntity> getRecentHistory();

    @Query("DELETE FROM playback_history")
    void clearAllHistory();
}
