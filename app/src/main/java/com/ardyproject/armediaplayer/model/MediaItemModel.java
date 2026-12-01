package com.ardyproject.armediaplayer.model;

import android.net.Uri;
import java.io.Serializable;

public class MediaItemModel implements Serializable {
    private final long id;
    private final String title;
    private final String artist;
    private final String album;
    private final long duration;
    private final String uriString;
    private final long albumId;
    private final long size;
    private final boolean isVideo;
    private long watchPositionMs = 0L;

    public MediaItemModel(long id, String title, String artist, String album,
                          long duration, Uri uri, long albumId, long size, boolean isVideo) {
        this.id = id;
        this.title = title != null ? title : "Unknown";
        this.artist = artist != null ? artist : "Unknown Artist";
        this.album = album != null ? album : "Unknown Album";
        this.duration = duration;
        this.uriString = uri != null ? uri.toString() : "";
        this.albumId = albumId;
        this.size = size;
        this.isVideo = isVideo;
    }

    public long getId() { return id; }
    public String getTitle() { return title; }
    public String getArtist() { return artist; }
    public String getAlbum() { return album; }
    public long getDuration() { return duration; }
    public String getUriString() { return uriString; }
    public Uri getUri() { return Uri.parse(uriString); }
    public long getAlbumId() { return albumId; }
    public long getSize() { return size; }
    public boolean isVideo() { return isVideo; }

    public long getWatchPositionMs() { return watchPositionMs; }
    public void setWatchPositionMs(long watchPositionMs) { this.watchPositionMs = watchPositionMs; }
}
