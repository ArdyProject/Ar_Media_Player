package com.ardyproject.armediaplayer.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.data.AppDatabase;
import com.ardyproject.armediaplayer.data.PlaybackHistoryEntity;
import com.ardyproject.armediaplayer.model.MediaItemModel;
import com.ardyproject.armediaplayer.player.AudioPlayerActivity;
import com.ardyproject.armediaplayer.player.VideoPlayerActivity;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class HistoryFragment extends Fragment {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_AUDIO = 1;
    private static final int FILTER_VIDEO = 2;

    private MediaAdapter adapter;
    private TextView tvEmptyState;
    private MaterialButton btnAll, btnAudio, btnVideo;
    private final List<MediaItemModel> allHistoryModels = new ArrayList<>();
    private int currentFilter = FILTER_ALL;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_history, container, false);

        RecyclerView recyclerView = view.findViewById(R.id.recyclerViewHistory);
        tvEmptyState = view.findViewById(R.id.tvHistoryEmptyState);
        btnAll = view.findViewById(R.id.btnHistFilterAll);
        btnAudio = view.findViewById(R.id.btnHistFilterAudio);
        btnVideo = view.findViewById(R.id.btnHistFilterVideo);
        MaterialButton btnClearHistory = view.findViewById(R.id.btnClearHistory);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new MediaAdapter((item, position) -> {
            if (item.isVideo()) {
                ArrayList<MediaItemModel> videoOnlyQueue = new ArrayList<>();
                int targetIndex = 0;
                for (MediaItemModel m : adapter.getItems()) {
                    if (m.isVideo()) {
                        if (m.getUriString().equals(item.getUriString())) {
                            targetIndex = videoOnlyQueue.size();
                        }
                        videoOnlyQueue.add(m);
                    }
                }
                Intent intent = new Intent(requireContext(), VideoPlayerActivity.class);
                intent.putExtra(VideoPlayerActivity.EXTRA_VIDEO_QUEUE, videoOnlyQueue);
                intent.putExtra(VideoPlayerActivity.EXTRA_VIDEO_INDEX, targetIndex);
                startActivity(intent);
            } else {
                ArrayList<MediaItemModel> audioOnlyQueue = new ArrayList<>();
                int targetIndex = 0;
                for (MediaItemModel m : adapter.getItems()) {
                    if (!m.isVideo()) {
                        if (m.getUriString().equals(item.getUriString())) {
                            targetIndex = audioOnlyQueue.size();
                        }
                        audioOnlyQueue.add(m);
                    }
                }
                Intent intent = new Intent(requireContext(), AudioPlayerActivity.class);
                intent.putExtra(AudioPlayerActivity.EXTRA_QUEUE, audioOnlyQueue);
                intent.putExtra(AudioPlayerActivity.EXTRA_INDEX, targetIndex);
                intent.putExtra(AudioPlayerActivity.EXTRA_SHUFFLE, false);
                startActivity(intent);
            }
        });
        recyclerView.setAdapter(adapter);

        btnAll.setOnClickListener(v -> {
            currentFilter = FILTER_ALL;
            applyFilter();
        });
        btnAudio.setOnClickListener(v -> {
            currentFilter = FILTER_AUDIO;
            applyFilter();
        });
        btnVideo.setOnClickListener(v -> {
            currentFilter = FILTER_VIDEO;
            applyFilter();
        });

        btnClearHistory.setOnClickListener(v -> {
            if (allHistoryModels.isEmpty()) return;
            new AlertDialog.Builder(requireContext())
                    .setTitle("Hapus Riwayat")
                    .setMessage("Hapus semua daftar musik dan video yang baru saja diputar?")
                    .setPositiveButton("Hapus", (dialog, which) -> {
                        AppDatabase.getInstance(requireContext()).mediaDao().clearAllHistory();
                        loadHistory();
                        Toast.makeText(requireContext(), "Riwayat dibersihkan", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Batal", null)
                    .show();
        });

        loadHistory();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadHistory();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            loadHistory();
        }
    }

    public void loadHistory() {
        if (getContext() == null) return;
        final android.content.Context ctx = requireContext().getApplicationContext();
        Executors.newSingleThreadExecutor().execute(() -> {
            List<PlaybackHistoryEntity> entities = AppDatabase.getInstance(ctx).mediaDao().getRecentHistory();
            List<MediaItemModel> converted = new ArrayList<>();
            if (entities != null) {
                for (PlaybackHistoryEntity e : entities) {
                    converted.add(e.toMediaItemModel());
                }
            }
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    allHistoryModels.clear();
                    allHistoryModels.addAll(converted);
                    applyFilter();
                });
            }
        });
    }

    private void applyFilter() {
        if (btnAll != null) btnAll.setAlpha(currentFilter == FILTER_ALL ? 1.0f : 0.55f);
        if (btnAudio != null) btnAudio.setAlpha(currentFilter == FILTER_AUDIO ? 1.0f : 0.55f);
        if (btnVideo != null) btnVideo.setAlpha(currentFilter == FILTER_VIDEO ? 1.0f : 0.55f);

        List<MediaItemModel> filtered = new ArrayList<>();
        for (MediaItemModel item : allHistoryModels) {
            if (currentFilter == FILTER_ALL
                    || (currentFilter == FILTER_AUDIO && !item.isVideo())
                    || (currentFilter == FILTER_VIDEO && item.isVideo())) {
                filtered.add(item);
            }
        }
        if (adapter != null) {
            adapter.setItems(filtered);
        }
        if (tvEmptyState != null) {
            tvEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }
}
