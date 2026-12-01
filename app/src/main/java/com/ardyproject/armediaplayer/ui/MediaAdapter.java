package com.ardyproject.armediaplayer.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.model.MediaItemModel;
import com.ardyproject.armediaplayer.utils.FormatUtils;
import com.ardyproject.armediaplayer.utils.ThumbnailLoader;

import java.util.ArrayList;
import java.util.List;

public class MediaAdapter extends RecyclerView.Adapter<MediaAdapter.MediaViewHolder> {

    public interface OnMediaClickListener {
        void onMediaClick(MediaItemModel item, int position);
    }

    private final List<MediaItemModel> items = new ArrayList<>();
    private final OnMediaClickListener listener;

    public MediaAdapter(OnMediaClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<MediaItemModel> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    public ArrayList<MediaItemModel> getItems() {
        return new ArrayList<>(items);
    }

    @NonNull
    @Override
    public MediaViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_media, parent, false);
        return new MediaViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MediaViewHolder holder, int position) {
        MediaItemModel item = items.get(position);
        holder.tvTitle.setText(item.getTitle());
        holder.tvSubtitle.setText(item.getArtist() + " • " + item.getAlbum());
        holder.tvDuration.setText(FormatUtils.formatDuration(item.getDuration()));

        if (item.isVideo()) {
            holder.pbVideoWatchProgress.setVisibility(View.VISIBLE);
            long dur = item.getDuration();
            long watched = item.getWatchPositionMs();
            int pct = 0;
            if (dur > 0 && watched > 0) {
                pct = (int) Math.min(100L, Math.max(1L, (watched * 100L) / dur));
            }
            holder.pbVideoWatchProgress.setProgress(pct);
        } else {
            holder.pbVideoWatchProgress.setVisibility(View.GONE);
        }

        ThumbnailLoader.loadThumbnail(holder.itemView.getContext(), item, holder.ivIcon, false);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onMediaClick(item, holder.getBindingAdapterPosition());
            }
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class MediaViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivIcon;
        final TextView tvTitle;
        final TextView tvSubtitle;
        final TextView tvDuration;
        final ProgressBar pbVideoWatchProgress;

        MediaViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.ivMediaIcon);
            tvTitle = itemView.findViewById(R.id.tvMediaTitle);
            tvSubtitle = itemView.findViewById(R.id.tvMediaSubtitle);
            tvDuration = itemView.findViewById(R.id.tvMediaDuration);
            pbVideoWatchProgress = itemView.findViewById(R.id.pbVideoWatchProgress);
        }
    }
}
