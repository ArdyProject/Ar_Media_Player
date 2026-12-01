package com.ardyproject.armediaplayer.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.model.MediaItemModel;
import com.ardyproject.armediaplayer.player.VideoPlayerActivity;
import com.ardyproject.armediaplayer.utils.MediaScanner;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class VideoFragment extends Fragment {

    private MediaAdapter adapter;
    private TextView tvEmptyState;
    private final List<MediaItemModel> fullVideoList = new ArrayList<>();

    private final ActivityResultLauncher<Uri> folderPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), uri -> {
                if (uri != null && getContext() != null) {
                    requireContext().getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    List<MediaItemModel> safItems = MediaScanner.scanSafDirectory(requireContext(), uri, true);
                    fullVideoList.addAll(safItems);
                    applyFilter("");
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_media_list, container, false);

        RecyclerView recyclerView = view.findViewById(R.id.recyclerViewMedia);
        tvEmptyState = view.findViewById(R.id.tvEmptyState);
        EditText etSearch = view.findViewById(R.id.etSearch);
        MaterialButton btnSafFolder = view.findViewById(R.id.btnSafFolder);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new MediaAdapter((item, position) -> {
            Intent intent = new Intent(requireContext(), VideoPlayerActivity.class);
            intent.putExtra(VideoPlayerActivity.EXTRA_VIDEO_QUEUE, adapter.getItems());
            intent.putExtra(VideoPlayerActivity.EXTRA_VIDEO_INDEX, position);
            startActivity(intent);
        });
        recyclerView.setAdapter(adapter);

        btnSafFolder.setOnClickListener(v -> folderPickerLauncher.launch(null));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        loadVideos();
        return view;
    }

    public void loadVideos() {
        if (getContext() == null) return;
        fullVideoList.clear();
        fullVideoList.addAll(MediaScanner.scanVideo(requireContext()));
        applyFilter("");
    }

    private void applyFilter(String query) {
        String q = query.toLowerCase(Locale.ROOT).trim();
        List<MediaItemModel> filtered = new ArrayList<>();
        for (MediaItemModel item : fullVideoList) {
            if (q.isEmpty() || item.getTitle().toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(item);
            }
        }
        adapter.setItems(filtered);
        tvEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
