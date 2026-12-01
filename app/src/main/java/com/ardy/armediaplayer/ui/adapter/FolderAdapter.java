package com.ardy.armediaplayer.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.ardy.armediaplayer.R;

import java.util.ArrayList;
import java.util.List;

public class FolderAdapter extends RecyclerView.Adapter<FolderAdapter.VH> {

    public static class Entry {
        public final String name;
        public final String meta;
        public final String uri;

        public Entry(String name, String meta, String uri) {
            this.name = name;
            this.meta = meta;
            this.uri = uri;
        }
    }

    public interface Listener {
        void onClick(Entry entry, int position);

        void onLongClick(Entry entry, int position);
    }

    private final List<Entry> entries = new ArrayList<>();
    private final Listener listener;

    public FolderAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<Entry> data) {
        entries.clear();
        if (data != null) {
            entries.addAll(data);
        }
        notifyDataSetChanged();
    }

    public List<Entry> entries() {
        return entries;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_folder, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        final Entry entry = entries.get(position);
        holder.name.setText(entry.name);
        holder.meta.setText(entry.meta);
        holder.itemView.setOnClickListener(v -> listener.onClick(entry, holder.getAdapterPosition()));
        holder.itemView.setOnLongClickListener(v -> {
            listener.onLongClick(entry, holder.getAdapterPosition());
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView meta;

        VH(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.txt_name);
            meta = itemView.findViewById(R.id.txt_meta);
        }
    }
}
