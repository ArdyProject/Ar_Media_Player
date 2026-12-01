package com.ardyproject.armediaplayer.data;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface MediaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void savePlaybackPosition(PlaybackHistoryEntity history);

    @Query("SELECT positionMs FROM playback_history WHERE uriString = :uriString LIMIT 1")
    Long getSavedPosition(String uriString);
}
