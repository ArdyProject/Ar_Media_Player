package com.ardy.armediaplayer.data.db;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface MediaDao {

    @Query("SELECT * FROM media WHERE video = 0 AND durationMs >= :minDuration ORDER BY title COLLATE NOCASE")
    LiveData<List<MediaEntity>> audioLibrary(long minDuration);

    @Query("SELECT * FROM media WHERE video = 0 AND durationMs >= :minDuration AND (title LIKE :query OR artist LIKE :query OR album LIKE :query) ORDER BY title COLLATE NOCASE")
    LiveData<List<MediaEntity>> searchAudio(long minDuration, String query);

    @Query("SELECT * FROM media WHERE video = 0 ORDER BY title COLLATE NOCASE")
    LiveData<List<MediaEntity>> allAudio();

    @Query("SELECT * FROM media WHERE video = 1 ORDER BY title COLLATE NOCASE")
    LiveData<List<MediaEntity>> videoLibrary();

    @Query("SELECT * FROM media WHERE video = 1 AND title LIKE :query ORDER BY title COLLATE NOCASE")
    LiveData<List<MediaEntity>> searchVideo(String query);

    @Query("SELECT * FROM media WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    LiveData<List<MediaEntity>> recentlyPlayed(int limit);

    @Query("SELECT * FROM media WHERE video = 0 ORDER BY dateAdded DESC LIMIT :limit")
    LiveData<List<MediaEntity>> recentlyAdded(int limit);

    @Query("SELECT * FROM media WHERE id IN (SELECT mediaId FROM favorites) ORDER BY title COLLATE NOCASE")
    LiveData<List<MediaEntity>> favorites();

    @Query("SELECT * FROM media WHERE video = 0 AND album = :album ORDER BY title COLLATE NOCASE")
    LiveData<List<MediaEntity>> albumSongs(String album);

    @Query("SELECT * FROM media WHERE video = 0 AND artist = :artist ORDER BY title COLLATE NOCASE")
    LiveData<List<MediaEntity>> artistSongs(String artist);

    @Query("SELECT * FROM media WHERE id = :id")
    MediaEntity byId(String id);

    @Query("SELECT * FROM media WHERE id = :id")
    LiveData<MediaEntity> observeById(String id);

    @Query("SELECT COUNT(*) FROM media WHERE video = 0")
    int countAudio();

    @Query("SELECT COUNT(*) FROM media WHERE video = 1")
    int countVideo();

    @Query("SELECT id FROM media")
    List<String> allIds();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertAll(List<MediaEntity> items);

    @Query("DELETE FROM media WHERE id IN (:ids)")
    void deleteByIds(List<String> ids);

    @Query("UPDATE media SET lastPlayedAt = :timestamp WHERE id = :id")
    void touchPlayed(String id, long timestamp);

    @Query("DELETE FROM media")
    void clearMedia();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertFavorite(FavoriteEntity favorite);

    @Query("DELETE FROM favorites WHERE mediaId = :mediaId")
    void removeFavorite(String mediaId);

    @Query("SELECT COUNT(*) FROM favorites WHERE mediaId = :mediaId")
    int favoriteCount(String mediaId);

    @Insert
    long insertPlaylist(PlaylistEntity playlist);

    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE")
    LiveData<List<PlaylistEntity>> playlists();

    @Query("SELECT * FROM playlists ORDER BY name COLLATE NOCASE")
    List<PlaylistEntity> playlistsNow();

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    void renamePlaylist(int id, String name);

    @Query("DELETE FROM playlists WHERE id = :id")
    void deletePlaylist(int id);

    @Insert
    long insertPlaylistItem(PlaylistItemEntity item);

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY position ASC")
    List<PlaylistItemEntity> playlistItems(int playlistId);

    @Query("SELECT COUNT(*) FROM playlist_items WHERE playlistId = :playlistId")
    int playlistItemCount(int playlistId);

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaId = :mediaId")
    void removePlaylistItem(int playlistId, String mediaId);

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId")
    void clearPlaylistItems(int playlistId);

    @Query("SELECT MAX(position) FROM playlist_items WHERE playlistId = :playlistId")
    Integer maxPosition(int playlistId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void saveVideoProgress(VideoProgressEntity progress);

    @Query("SELECT * FROM video_progress WHERE mediaId = :mediaId")
    VideoProgressEntity videoProgress(String mediaId);

    @Query("DELETE FROM video_progress WHERE mediaId = :mediaId")
    void clearVideoProgress(String mediaId);
}
