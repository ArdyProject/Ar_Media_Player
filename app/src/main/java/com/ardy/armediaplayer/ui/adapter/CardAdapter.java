package com.ardy.armediaplayer.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.data.db.MediaEntity;

import java.util.ArrayList;
import java.util.List;

public class CardAdapter extends RecyclerView.Adapter<CardAdapter.VH> {

    public interface Listener {
        void onClick(MediaEntity item);
    }

    private final List<MediaEntity> items = new ArrayList<>();
    private final Listener listener;

    public CardAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<MediaEntity> data) {
        items.clear();
        if (data != null) {
            items.addAll(data);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_card, parent, false);
        return new VH(view);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        final MediaEntity entity = items.get(position);
        holder.title.setText(entity.title);
        holder.subtitle.setText(entity.video ? entity.bucket : entity.artist);
        Glide.with(holder.art.getContext())
                .load(entity.uri)
                .placeholder(R.drawable.ic_placeholder)
                .centerCrop()
                .into(holder.art);
        holder.itemView.setOnClickListener(v -> listener.onClick(entity));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView art;
        final TextView title;
        final TextView subtitle;

        VH(@NonNull View itemView) {
            super(itemView);
            art = itemView.findViewById(R.id.img_art);
            title = itemView.findViewById(R.id.txt_title);
            subtitle = itemView.findViewById(R.id.txt_subtitle);
        }
    }
}
