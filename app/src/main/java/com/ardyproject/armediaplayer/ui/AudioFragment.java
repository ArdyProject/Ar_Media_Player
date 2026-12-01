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
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.model.MediaItemModel;
import com.ardyproject.armediaplayer.player.AudioPlayerActivity;
import com.ardyproject.armediaplayer.theme.ThemeManager;
import com.ardyproject.armediaplayer.utils.MediaScanner;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.Executors;

public class AudioFragment extends Fragment {

    private MediaAdapter adapter;
    private TextView tvEmptyState;
    private View layoutFolderFilterBar;
    private TextView tvActiveFolderName;
    private EditText etSearch;
    private final List<MediaItemModel> activeAudioList = new ArrayList<>();

    private final ActivityResultLauncher<Uri> folderPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), uri -> {
                if (uri != null && getContext() != null) {
                    try {
                        requireContext().getContentResolver().takePersistableUriPermission(
                                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Exception ignored) {
                    }
                    ThemeManager.setSavedAudioFolderUri(requireContext(), uri);
                    loadFolderOnly(uri);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_media_list, container, false);

        RecyclerView recyclerView = view.findViewById(R.id.recyclerViewMedia);
        tvEmptyState = view.findViewById(R.id.tvEmptyState);
        etSearch = view.findViewById(R.id.etSearch);
        MaterialButton btnShufflePlay = view.findViewById(R.id.btnShufflePlay);
        MaterialButton btnSafFolder = view.findViewById(R.id.btnSafFolder);
        layoutFolderFilterBar = view.findViewById(R.id.layoutFolderFilterBar);
        tvActiveFolderName = view.findViewById(R.id.tvActiveFolderName);
        TextView btnResetAllMedia = view.findViewById(R.id.btnResetAllMedia);

        btnShufflePlay.setVisibility(View.VISIBLE);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new MediaAdapter((item, position) -> {
            Intent intent = new Intent(requireContext(), AudioPlayerActivity.class);
            intent.putExtra(AudioPlayerActivity.EXTRA_QUEUE, adapter.getItems());
            intent.putExtra(AudioPlayerActivity.EXTRA_INDEX, position);
            intent.putExtra(AudioPlayerActivity.EXTRA_SHUFFLE, false);
            startActivity(intent);
        });
        recyclerView.setAdapter(adapter);

        btnShufflePlay.setOnClickListener(v -> {
            ArrayList<MediaItemModel> list = adapter.getItems();
            if (list.isEmpty()) {
                Toast.makeText(requireContext(), "Tidak ada lagu untuk diputar acak", Toast.LENGTH_SHORT).show();
                return;
            }
            int randomIndex = new Random().nextInt(list.size());
            Intent intent = new Intent(requireContext(), AudioPlayerActivity.class);
            intent.putExtra(AudioPlayerActivity.EXTRA_QUEUE, list);
            intent.putExtra(AudioPlayerActivity.EXTRA_INDEX, randomIndex);
            intent.putExtra(AudioPlayerActivity.EXTRA_SHUFFLE, true);
            startActivity(intent);
        });

        btnSafFolder.setOnClickListener(v -> folderPickerLauncher.launch(null));

        btnResetAllMedia.setOnClickListener(v -> {
            ThemeManager.setSavedAudioFolderUri(requireContext(), null);
            loadAudio();
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilter(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        loadAudio();
        return view;
    }

    public void loadAudio() {
        if (getContext() == null) return;
        Uri savedUri = ThemeManager.getSavedAudioFolderUri(requireContext());
        if (savedUri != null) {
            loadFolderOnly(savedUri);
            return;
        }
        if (layoutFolderFilterBar != null) {
            layoutFolderFilterBar.setVisibility(View.GONE);
        }
        final android.content.Context ctx = requireContext().getApplicationContext();
        Executors.newSingleThreadExecutor().execute(() -> {
            List<MediaItemModel> scanned = MediaScanner.scanAudio(ctx);
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    activeAudioList.clear();
                    activeAudioList.addAll(scanned);
                    applyFilter(etSearch != null ? etSearch.getText().toString() : "");
                });
            }
        });
    }

    private void loadFolderOnly(Uri treeUri) {
        if (getContext() == null) return;
        final android.content.Context ctx = requireContext().getApplicationContext();
        String folderName = MediaScanner.getFolderDisplayName(ctx, treeUri);
        if (layoutFolderFilterBar != null && tvActiveFolderName != null) {
            layoutFolderFilterBar.setVisibility(View.VISIBLE);
            tvActiveFolderName.setText("Folder: " + folderName);
        }
        Executors.newSingleThreadExecutor().execute(() -> {
            List<MediaItemModel> folderItems = MediaScanner.scanSafDirectory(ctx, treeUri, false);
            if (getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    activeAudioList.clear();
                    activeAudioList.addAll(folderItems);
                    applyFilter(etSearch != null ? etSearch.getText().toString() : "");
                });
            }
        });
    }

    private void applyFilter(String query) {
        String q = query.toLowerCase(Locale.ROOT).trim();
        List<MediaItemModel> filtered = new ArrayList<>();
        for (MediaItemModel item : activeAudioList) {
            if (q.isEmpty() || item.getTitle().toLowerCase(Locale.ROOT).contains(q)
                    || item.getArtist().toLowerCase(Locale.ROOT).contains(q)) {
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
