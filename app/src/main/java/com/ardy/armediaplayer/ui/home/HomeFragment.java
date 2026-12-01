package com.ardy.armediaplayer.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ardy.armediaplayer.App;
import com.ardy.armediaplayer.MainActivity;
import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.data.db.MediaEntity;
import com.ardy.armediaplayer.player.PlaybackHelper;
import com.ardy.armediaplayer.ui.adapter.CardAdapter;
import com.ardy.armediaplayer.ui.player.NowPlayingActivity;
import com.ardy.armediaplayer.ui.player.VideoPlayerActivity;

import java.util.ArrayList;
import java.util.List;

public class HomeFragment extends Fragment {

    private CardAdapter recentAdapter;
    private CardAdapter addedAdapter;
    private CardAdapter favoriteAdapter;
    private TextView stats;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_home, container, false);
        stats = root.findViewById(R.id.txt_stats);

        recentAdapter = new CardAdapter(this::openItem);
        addedAdapter = new CardAdapter(this::openItem);
        favoriteAdapter = new CardAdapter(this::openItem);

        setupList(root.findViewById(R.id.list_recent), recentAdapter);
        setupList(root.findViewById(R.id.list_added), addedAdapter);
        setupList(root.findViewById(R.id.list_favorites), favoriteAdapter);

        Button music = root.findViewById(R.id.btn_music);
        Button video = root.findViewById(R.id.btn_video);
        Button rescan = root.findViewById(R.id.btn_rescan);
        music.setOnClickListener(v -> selectTab(R.id.nav_music));
        video.setOnClickListener(v -> selectTab(R.id.nav_video));
        rescan.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).rescan();
            }
        });
        root.findViewById(R.id.btn_scan_empty).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).rescan();
            }
        });
        root.findViewById(R.id.btn_folder_empty).setOnClickListener(v -> selectTab(R.id.nav_folder));

        App.get().db().mediaDao().recentlyPlayed(10).observe(getViewLifecycleOwner(), recentAdapter::submit);
        App.get().db().mediaDao().recentlyAdded(10).observe(getViewLifecycleOwner(), addedAdapter::submit);
        App.get().db().mediaDao().favorites().observe(getViewLifecycleOwner(), favoriteAdapter::submit);

        App.get().db().mediaDao().recentlyPlayed(1).observe(getViewLifecycleOwner(), items -> updateStats(root));

        return root;
    }

    private void updateStats(View root) {
        App.get().io().execute(() -> {
            int audio = App.get().db().mediaDao().countAudio();
            int video = App.get().db().mediaDao().countVideo();
            if (getActivity() == null) {
                return;
            }
            getActivity().runOnUiThread(() -> {
                stats.setText(audio + " songs  ·  " + video + " videos in your library");
                boolean empty = audio == 0 && video == 0;
                root.findViewById(R.id.empty_state).setVisibility(empty ? View.VISIBLE : View.GONE);
                root.findViewById(R.id.content_scroll).setVisibility(empty ? View.GONE : View.VISIBLE);
            });
        });
    }

    private void setupList(RecyclerView list, CardAdapter adapter) {
        list.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.HORIZONTAL, false));
        list.setAdapter(adapter);
    }

    private void openItem(MediaEntity entity) {
        if (entity.video) {
            Intent intent = new Intent(getContext(), VideoPlayerActivity.class);
            intent.putExtra(VideoPlayerActivity.EXTRA_MEDIA_ID, entity.id);
            startActivity(intent);
            return;
        }
        List<MediaEntity> queue = new ArrayList<>();
        queue.add(entity);
        PlaybackHelper.playQueue(requireContext(), queue, 0);
        startActivity(new Intent(getContext(), NowPlayingActivity.class));
    }

    private void selectTab(int itemId) {
        if (getActivity() == null) {
            return;
        }
        com.google.android.material.bottomnavigation.BottomNavigationView navigation =
                getActivity().findViewById(R.id.bottom_nav);
        if (navigation != null) {
            navigation.setSelectedItemId(itemId);
        }
    }
}
