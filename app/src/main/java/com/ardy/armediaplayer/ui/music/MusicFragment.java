package com.ardy.armediaplayer.ui.music;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ardy.armediaplayer.App;
import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.data.db.MediaEntity;
import com.ardy.armediaplayer.data.repository.MediaRepository;
import com.ardy.armediaplayer.player.PlaybackHelper;
import com.ardy.armediaplayer.ui.adapter.MediaAdapter;
import com.ardy.armediaplayer.ui.player.NowPlayingActivity;
import com.ardy.armediaplayer.ui.playlist.PlaylistActivity;
import com.ardy.armediaplayer.utils.Settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MusicFragment extends Fragment implements MediaAdapter.Listener {

    private MediaAdapter adapter;
    private LiveData<List<MediaEntity>> source;
    private int sortMode;
    private String query = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_music, container, false);
        RecyclerView list = root.findViewById(R.id.list_media);
        list.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new MediaAdapter(this);
        list.setAdapter(adapter);

        final EditText search = root.findViewById(R.id.edit_search);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s.toString().trim();
                reload();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        Spinner sort = root.findViewById(R.id.spin_sort);
        ArrayAdapter<String> sortAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Title", "Artist", "Album", "Duration", "Date added"});
        sort.setAdapter(sortAdapter);
        sort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, android.view.View view, int position, long id) {
                sortMode = position;
                reload();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        root.findViewById(R.id.btn_scan_empty).setOnClickListener(v -> {
            if (getActivity() instanceof com.ardy.armediaplayer.MainActivity) {
                ((com.ardy.armediaplayer.MainActivity) getActivity()).rescan();
            }
        });

        reload();
        return root;
    }

    private void reload() {
        long minDuration = Settings.minDurationMs(requireContext());
        if (source != null) {
            source.removeObservers(getViewLifecycleOwner());
        }
        if (query.isEmpty()) {
            source = App.get().db().mediaDao().audioLibrary(minDuration);
        } else {
            source = App.get().db().mediaDao().searchAudio(minDuration, "%" + query + "%");
        }
        source.observe(getViewLifecycleOwner(), items -> {
            List<MediaEntity> sorted = new ArrayList<>(items);
            Collections.sort(sorted, comparator());
            adapter.submit(sorted);
            View view = getView();
            if (view != null) {
                view.findViewById(R.id.empty_state).setVisibility(sorted.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
    }

    private Comparator<MediaEntity> comparator() {
        switch (sortMode) {
            case 1:
                return (a, b) -> safe(a.artist).compareToIgnoreCase(safe(b.artist));
            case 2:
                return (a, b) -> safe(a.album).compareToIgnoreCase(safe(b.album));
            case 3:
                return (a, b) -> Long.compare(b.durationMs, a.durationMs);
            case 4:
                return (a, b) -> Long.compare(b.dateAdded, a.dateAdded);
            default:
                return (a, b) -> safe(a.title).compareToIgnoreCase(safe(b.title));
        }
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    @Override
    public void onClick(MediaEntity item, int position) {
        PlaybackHelper.playQueue(requireContext(), adapter.items(), position);
        startActivity(new Intent(getContext(), NowPlayingActivity.class));
    }

    @Override
    public void onMenu(MediaEntity item, View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenuInflater().inflate(R.menu.menu_media, menu.getMenu());
        menu.setOnMenuItemClickListener(menuItem -> {
            int id = menuItem.getItemId();
            if (id == R.id.action_play) {
                PlaybackHelper.playQueue(requireContext(), Collections.singletonList(item), 0);
                startActivity(new Intent(getContext(), NowPlayingActivity.class));
            } else if (id == R.id.action_play_next) {
                PlaybackHelper.playNext(requireContext(), item);
                Toast.makeText(getContext(), "Playing next", Toast.LENGTH_SHORT).show();
            } else if (id == R.id.action_queue) {
                PlaybackHelper.addToQueue(requireContext(), item);
                Toast.makeText(getContext(), "Added to queue", Toast.LENGTH_SHORT).show();
            } else if (id == R.id.action_playlist) {
                PlaylistActivity.showAddToPlaylist(requireContext(), item.id);
            } else if (id == R.id.action_favorite) {
                MediaRepository.get().setFavorite(item.id, true, result ->
                        Toast.makeText(getContext(), "Added to favorites", Toast.LENGTH_SHORT).show());
            } else if (id == R.id.action_album) {
                openDetail("Album", item.album);
            } else if (id == R.id.action_artist) {
                openDetail("Artist", item.artist);
            } else if (id == R.id.action_info) {
                String info = item.title + "\n" + item.artist + "\n" + item.album
                        + "\nDuration: " + com.ardy.armediaplayer.utils.FormatUtil.duration(item.durationMs)
                        + "\nSize: " + com.ardy.armediaplayer.utils.FormatUtil.size(item.sizeBytes)
                        + "\nFile: " + item.mimeType;
                new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle("Song information")
                        .setMessage(info)
                        .setPositiveButton("Close", null)
                        .show();
            }
            return true;
        });
        menu.show();
    }

    private void openDetail(String type, String value) {
        Intent intent = new Intent(getContext(), LibraryDetailActivity.class);
        intent.putExtra(LibraryDetailActivity.EXTRA_TYPE, type);
        intent.putExtra(LibraryDetailActivity.EXTRA_VALUE, value);
        startActivity(intent);
    }
}
