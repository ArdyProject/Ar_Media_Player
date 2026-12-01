package com.ardyproject.armediaplayer.ui;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.ardyproject.armediaplayer.model.PlaylistEntity;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class PlaylistsFragment extends Fragment {

    private TextView tvNoPlaylists;
    private PlaylistAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_playlists, container, false);

        MaterialButton btnCreate = view.findViewById(R.id.btnCreatePlaylist);
        tvNoPlaylists = view.findViewById(R.id.tvNoPlaylists);
        RecyclerView recyclerView = view.findViewById(R.id.recyclerPlaylists);

        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new PlaylistAdapter();
        recyclerView.setAdapter(adapter);

        btnCreate.setOnClickListener(v -> showCreateDialog());

        refreshPlaylists();
        return view;
    }

    private void showCreateDialog() {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("Playlist name");

        new AlertDialog.Builder(requireContext())
                .setTitle("Create Playlist")
                .setView(input)
                .setPositiveButton("Create", (dialog, which) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) {
                        AppDatabase.getInstance(requireContext()).mediaDao()
                                .insertPlaylist(new PlaylistEntity(name, System.currentTimeMillis()));
                        refreshPlaylists();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void refreshPlaylists() {
        List<PlaylistEntity> playlists = AppDatabase.getInstance(requireContext()).mediaDao().getAllPlaylists();
        adapter.setPlaylists(playlists);
        tvNoPlaylists.setVisibility(playlists.isEmpty() ? View.VISIBLE : View.GONE);
    }

    static class PlaylistAdapter extends RecyclerView.Adapter<PlaylistAdapter.VH> {
        private final List<PlaylistEntity> data = new ArrayList<>();

        void setPlaylists(List<PlaylistEntity> list) {
            data.clear();
            data.addAll(list);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_playlist, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            PlaylistEntity p = data.get(position);
            holder.tvName.setText(p.name);
            holder.itemView.setOnClickListener(v ->
                    Toast.makeText(v.getContext(), "Playlist: " + p.name, Toast.LENGTH_SHORT).show()
            );
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        static class VH extends RecyclerView.ViewHolder {
            final TextView tvName;
            VH(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvPlaylistName);
            }
        }
    }
}
