package com.ardy.armediaplayer.ui.folder;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.documentfile.provider.DocumentFile;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.ui.adapter.FolderAdapter;
import com.ardy.armediaplayer.ui.player.VideoPlayerActivity;
import com.ardy.armediaplayer.utils.Settings;

import java.util.ArrayList;
import java.util.List;

public class FolderFragment extends Fragment implements FolderAdapter.Listener {

    private FolderAdapter adapter;
    private final List<DocumentFile> stack = new ArrayList<>();
    private final List<DocumentFile> currentFiles = new ArrayList<>();

    private final ActivityResultLauncher<Uri> treePicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), uri -> {
                if (uri != null) {
                    requireContext().getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    saveFolder(uri);
                    browse(DocumentFile.fromTreeUri(requireContext(), uri));
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_folder, container, false);
        RecyclerView list = root.findViewById(R.id.list_folders);
        list.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new FolderAdapter(this);
        list.setAdapter(adapter);

        Button add = root.findViewById(R.id.btn_add_folder);
        add.setOnClickListener(v -> treePicker.launch(null));

        root.findViewById(R.id.btn_roots).setOnClickListener(v -> showRoots());

        showRoots();
        return root;
    }

    private void saveFolder(Uri uri) {
        String stored = Settings.extraFolders(requireContext());
        if (stored.contains(uri.toString())) {
            return;
        }
        String updated = stored.isEmpty() ? uri.toString() : stored + "\n" + uri.toString();
        Settings.setExtraFolders(requireContext(), updated);
    }

    private void showRoots() {
        stack.clear();
        currentFiles.clear();
        List<FolderAdapter.Entry> entries = new ArrayList<>();
        String stored = Settings.extraFolders(requireContext());
        if (!stored.isEmpty()) {
            for (String line : stored.split("\n")) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                DocumentFile dir = DocumentFile.fromTreeUri(requireContext(), Uri.parse(line.trim()));
                if (dir != null && dir.exists()) {
                    entries.add(new FolderAdapter.Entry(dir.getName() == null ? "Folder" : dir.getName(), "Selected folder", line.trim()));
                }
            }
        }
        TextView hint = getView() == null ? null : getView().findViewById(R.id.txt_hint);
        if (hint != null) {
            hint.setText(entries.isEmpty()
                    ? "No folders yet. Add a folder to browse files outside your media library."
                    : "Long press a folder to remove it.");
        }
        adapter.submit(entries);
    }

    private void browse(DocumentFile dir) {
        if (dir == null || !dir.isDirectory()) {
            Toast.makeText(getContext(), "That folder cannot be opened", Toast.LENGTH_SHORT).show();
            return;
        }
        stack.add(dir);
        currentFiles.clear();
        List<FolderAdapter.Entry> entries = new ArrayList<>();
        entries.add(new FolderAdapter.Entry(".. Up", "Parent folder", null));
        DocumentFile[] files = dir.listFiles();
        for (DocumentFile file : files) {
            String name = file.getName() == null ? "" : file.getName();
            if (file.isDirectory()) {
                entries.add(new FolderAdapter.Entry(name, "Folder", file.getUri().toString()));
            } else {
                String lower = name.toLowerCase();
                boolean media = lower.endsWith(".mp3") || lower.endsWith(".flac") || lower.endsWith(".wav")
                        || lower.endsWith(".m4a") || lower.endsWith(".aac") || lower.endsWith(".ogg")
                        || lower.endsWith(".opus") || lower.endsWith(".mp4") || lower.endsWith(".mkv")
                        || lower.endsWith(".webm") || lower.endsWith(".avi") || lower.endsWith(".mov")
                        || lower.endsWith(".ts") || lower.endsWith(".m4v") || lower.endsWith(".flv");
                if (media) {
                    currentFiles.add(file);
                    String meta = file.isDirectory() ? "Folder" : android.text.format.Formatter.formatShortFileSize(requireContext(), file.length());
                    entries.add(new FolderAdapter.Entry(name, meta, file.getUri().toString()));
                }
            }
        }
        adapter.submit(entries);
        TextView hint = getView() == null ? null : getView().findViewById(R.id.txt_hint);
        if (hint != null) {
            hint.setText(dir.getName() + "  ·  " + entries.size() + " entries");
        }
    }

    @Override
    public void onClick(FolderAdapter.Entry entry, int position) {
        if (entry.uri == null) {
            if (stack.size() > 1) {
                stack.remove(stack.size() - 1);
                DocumentFile parent = stack.remove(stack.size() - 1);
                browse(parent);
            } else {
                showRoots();
            }
            return;
        }
        if ("Folder".equals(entry.meta)) {
            DocumentFile current = stack.isEmpty() ? null : stack.get(stack.size() - 1);
            DocumentFile child = current == null ? null : current.findFile(entry.name);
            if (child != null && child.isDirectory()) {
                browse(child);
            } else {
                Toast.makeText(getContext(), "Folder cannot be opened here", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        String lower = entry.name.toLowerCase();
        boolean video = lower.endsWith(".mp4") || lower.endsWith(".mkv") || lower.endsWith(".webm")
                || lower.endsWith(".avi") || lower.endsWith(".mov") || lower.endsWith(".ts")
                || lower.endsWith(".m4v") || lower.endsWith(".flv");
        if (video) {
            Intent intent = new Intent(getContext(), VideoPlayerActivity.class);
            intent.setData(Uri.parse(entry.uri));
            startActivity(intent);
        } else {
            Toast.makeText(getContext(), "Audio from a custom folder plays from the library once scanned.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onLongClick(FolderAdapter.Entry entry, int position) {
        if (entry.uri == null) {
            return;
        }
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Remove folder?")
                .setMessage(entry.name + " will be removed from your selected folders. Files are never deleted.")
                .setPositiveButton("Remove", (dialog, which) -> {
                    String stored = Settings.extraFolders(requireContext());
                    StringBuilder builder = new StringBuilder();
                    for (String line : stored.split("\n")) {
                        if (!line.trim().isEmpty() && !line.trim().equals(entry.uri)) {
                            builder.append(line.trim()).append("\n");
                        }
                    }
                    Settings.setExtraFolders(requireContext(), builder.toString().trim());
                    showRoots();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
