package com.ardy.armediaplayer.ui.playlist;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ardy.armediaplayer.App;
import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.data.db.MediaEntity;
import com.ardy.armediaplayer.data.db.PlaylistEntity;
import com.ardy.armediaplayer.data.db.PlaylistItemEntity;
import com.ardy.armediaplayer.player.PlaybackHelper;
import com.ardy.armediaplayer.ui.adapter.FolderAdapter;
import com.ardy.armediaplayer.ui.adapter.MediaAdapter;
import com.ardy.armediaplayer.ui.player.NowPlayingActivity;

import java.util.ArrayList;
import java.util.List;

public class PlaylistActivity extends AppCompatActivity implements FolderAdapter.Listener, MediaAdapter.Listener {

    private FolderAdapter playlistAdapter;
    private MediaAdapter songAdapter;
    private TextView songsTitle;
    private int selectedPlaylistId = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_playlist);

        RecyclerView playlists = findViewById(R.id.list_playlists);
        playlists.setLayoutManager(new LinearLayoutManager(this));
        playlistAdapter = new FolderAdapter(this);
        playlists.setAdapter(playlistAdapter);

        RecyclerView songs = findViewById(R.id.list_songs);
        songs.setLayoutManager(new LinearLayoutManager(this));
        songAdapter = new MediaAdapter(this);
        songs.setAdapter(songAdapter);

        songsTitle = findViewById(R.id.txt_songs_title);

        findViewById(R.id.btn_new).setOnClickListener(v -> createPlaylist());

        App.get().db().mediaDao().playlists().observe(this, this::bindPlaylists);
    }

    private void bindPlaylists(List<PlaylistEntity> playlists) {
        App.get().io().execute(() -> {
            List<FolderAdapter.Entry> entries = new ArrayList<>();
            for (PlaylistEntity playlist : playlists) {
                int count = App.get().db().mediaDao().playlistItemCount(playlist.id);
                entries.add(new FolderAdapter.Entry(playlist.name, count + " songs", String.valueOf(playlist.id)));
            }
            runOnUiThread(() -> {
                playlistAdapter.submit(entries);
                findViewById(R.id.txt_empty).setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    private void createPlaylist() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("Playlist name");
        new AlertDialog.Builder(this)
                .setTitle("New playlist")
                .setView(input)
                .setPositiveButton("Create", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        return;
                    }
                    App.get().io().execute(() -> {
                        PlaylistEntity playlist = new PlaylistEntity();
                        playlist.name = name;
                        playlist.createdDate = System.currentTimeMillis();
                        App.get().db().mediaDao().insertPlaylist(playlist);
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void loadSongs(int playlistId) {
        selectedPlaylistId = playlistId;
        App.get().io().execute(() -> {
            List<String> ids = new ArrayList<>();
            for (PlaylistItemEntity item : App.get().db().mediaDao().playlistItems(playlistId)) {
                ids.add(item.mediaId);
            }
            List<MediaEntity> songs = new ArrayList<>();
            for (String id : ids) {
                MediaEntity entity = App.get().db().mediaDao().byId(id);
                if (entity != null) {
                    songs.add(entity);
                }
            }
            runOnUiThread(() -> {
                songAdapter.submit(songs);
                songsTitle.setText(songs.size() + " songs in this playlist");
            });
        });
    }

    @Override
    public void onClick(FolderAdapter.Entry entry, int position) {
        loadSongs(Integer.parseInt(entry.uri));
    }

    @Override
    public void onLongClick(FolderAdapter.Entry entry, int position) {
        final int playlistId = Integer.parseInt(entry.uri);
        new AlertDialog.Builder(this)
                .setTitle(entry.name)
                .setItems(new String[]{"Play", "Rename", "Delete"}, (dialog, which) -> {
                    if (which == 0) {
                        loadSongs(playlistId);
                        App.get().io().execute(() -> {
                            List<String> ids = new ArrayList<>();
                            for (PlaylistItemEntity item : App.get().db().mediaDao().playlistItems(playlistId)) {
                                ids.add(item.mediaId);
                            }
                            com.ardy.armediaplayer.data.repository.MediaRepository.get().loadSongs(ids, songs -> {
                                if (!songs.isEmpty()) {
                                    PlaybackHelper.playQueue(this, songs, 0);
                                    startActivity(new Intent(this, NowPlayingActivity.class));
                                }
                            });
                        });
                    } else if (which == 1) {
                        EditText input = new EditText(this);
                        input.setText(entry.name);
                        new AlertDialog.Builder(this)
                                .setTitle("Rename playlist")
                                .setView(input)
                                .setPositiveButton("Save", (d, w) -> App.get().io().execute(() ->
                                        App.get().db().mediaDao().renamePlaylist(playlistId, input.getText().toString().trim())))
                                .setNegativeButton("Cancel", null)
                                .show();
                    } else {
                        App.get().io().execute(() -> {
                            App.get().db().mediaDao().clearPlaylistItems(playlistId);
                            App.get().db().mediaDao().deletePlaylist(playlistId);
                        });
                    }
                })
                .show();
    }

    @Override
    public void onClick(MediaEntity item, int position) {
        PlaybackHelper.playQueue(this, songAdapter.items(), position);
        startActivity(new Intent(this, NowPlayingActivity.class));
    }

    @Override
    public void onMenu(MediaEntity item, View anchor) {
        if (selectedPlaylistId < 0) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(item.title)
                .setItems(new String[]{"Remove from playlist", "Add to queue"}, (dialog, which) -> {
                    if (which == 0) {
                        App.get().io().execute(() -> App.get().db().mediaDao()
                                .removePlaylistItem(selectedPlaylistId, item.id));
                        loadSongs(selectedPlaylistId);
                    } else {
                        PlaybackHelper.addToQueue(this, item);
                    }
                })
                .show();
    }

    public static void showAddToPlaylist(Context context, String mediaId) {
        App.get().io().execute(() -> {
            List<PlaylistEntity> playlists = App.get().db().mediaDao().playlistsNow();
            List<String> names = new ArrayList<>();
            for (PlaylistEntity playlist : playlists) {
                names.add(playlist.name);
            }
            names.add("+ New playlist");
            ((android.app.Activity) context).runOnUiThread(() -> new AlertDialog.Builder(context)
                    .setTitle("Add to playlist")
                    .setItems(names.toArray(new String[0]), (dialog, which) -> {
                        if (which == playlists.size()) {
                            EditText input = new EditText(context);
                            input.setHint("Playlist name");
                            new AlertDialog.Builder(context)
                                    .setTitle("New playlist")
                                    .setView(input)
                                    .setPositiveButton("Create", (d, w) -> {
                                        String name = input.getText().toString().trim();
                                        if (!name.isEmpty()) {
                                            App.get().io().execute(() -> {
                                                PlaylistEntity playlist = new PlaylistEntity();
                                                playlist.name = name;
                                                playlist.createdDate = System.currentTimeMillis();
                                                long id = App.get().db().mediaDao().insertPlaylist(playlist);
                                                addSong((int) id, mediaId);
                                            });
                                        }
                                    })
                                    .setNegativeButton("Cancel", null)
                                    .show();
                        } else {
                            addSong(playlists.get(which).id, mediaId);
                        }
                    })
                    .show());
        });
    }

    private static void addSong(int playlistId, String mediaId) {
        App.get().io().execute(() -> {
            Integer max = App.get().db().mediaDao().maxPosition(playlistId);
            PlaylistItemEntity item = new PlaylistItemEntity();
            item.playlistId = playlistId;
            item.mediaId = mediaId;
            item.position = max == null ? 0 : max + 1;
            App.get().db().mediaDao().insertPlaylistItem(item);
        });
    }
}
