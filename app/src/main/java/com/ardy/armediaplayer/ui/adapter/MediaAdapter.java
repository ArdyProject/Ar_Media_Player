package com.ardy.armediaplayer.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.data.db.MediaEntity;
import com.ardy.armediaplayer.utils.FormatUtil;

import java.util.ArrayList;
import java.util.List;

public class MediaAdapter extends RecyclerView.Adapter<MediaAdapter.VH> {

    public interface Listener {
        void onClick(MediaEntity item, int position);

        void onMenu(MediaEntity item, View anchor);
    }

    private final List<MediaEntity> items = new ArrayList<>();
    private final Listener listener;

    public MediaAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<MediaEntity> data) {
        items.clear();
        if (data != null) {
            items.addAll(data);
        }
        notifyDataSetChanged();
    }

    public List<MediaEntity> items() {
        return items;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_media, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        final MediaEntity entity = items.get(position);
        holder.title.setText(entity.title);
        String subtitle = entity.video
                ? FormatUtil.size(entity.sizeBytes) + "  ·  " + FormatUtil.resolution(entity.width, entity.height)
                : entity.artist + "  ·  " + entity.album;
        holder.subtitle.setText(subtitle);
        holder.duration.setText(FormatUtil.duration(entity.durationMs));
        Glide.with(holder.art.getContext())
                .load(entity.uri)
                .placeholder(R.drawable.ic_placeholder)
                .centerCrop()
                .into(holder.art);
        holder.itemView.setOnClickListener(v -> {
            int adapterPosition = holder.getAdapterPosition();
            if (adapterPosition != RecyclerView.NO_POSITION) {
                listener.onClick(items.get(adapterPosition), adapterPosition);
            }
        });
        holder.more.setOnClickListener(v -> listener.onMenu(entity, v));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView art;
        final TextView title;
        final TextView subtitle;
        final TextView duration;
        final ImageButton more;

        VH(@NonNull View itemView) {
            super(itemView);
            art = itemView.findViewById(R.id.img_art);
            title = itemView.findViewById(R.id.txt_title);
            subtitle = itemView.findViewById(R.id.txt_subtitle);
            duration = itemView.findViewById(R.id.txt_duration);
            more = itemView.findViewById(R.id.btn_more);
        }
    }
}
