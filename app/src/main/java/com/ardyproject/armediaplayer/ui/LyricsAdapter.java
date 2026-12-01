package com.ardyproject.armediaplayer.ui;

import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.utils.LrcParser;

import java.util.ArrayList;
import java.util.List;

public class LyricsAdapter extends RecyclerView.Adapter<LyricsAdapter.LyricViewHolder> {

    public interface OnLyricClickListener {
        void onLyricClick(LrcParser.LyricLine line);
    }

    private final List<LrcParser.LyricLine> lines = new ArrayList<>();
    private final OnLyricClickListener listener;
    private int activeIndex = -1;

    public LyricsAdapter(OnLyricClickListener listener) {
        this.listener = listener;
    }

    public void setLines(List<LrcParser.LyricLine> newLines) {
        lines.clear();
        if (newLines != null) {
            lines.addAll(newLines);
        }
        activeIndex = -1;
        notifyDataSetChanged();
    }

    public void setActiveIndex(int index) {
        if (index == activeIndex) return;
        int prev = activeIndex;
        activeIndex = index;
        if (prev >= 0 && prev < lines.size()) notifyItemChanged(prev);
        if (activeIndex >= 0 && activeIndex < lines.size()) notifyItemChanged(activeIndex);
    }

    public int getActiveIndex() {
        return activeIndex;
    }

    @NonNull
    @Override
    public LyricViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        TextView tv = new TextView(parent.getContext());
        RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, 8, 0, 8);
        tv.setLayoutParams(lp);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(24, 10, 24, 10);
        return new LyricViewHolder(tv);
    }

    @Override
    public void onBindViewHolder(@NonNull LyricViewHolder holder, int position) {
        LrcParser.LyricLine line = lines.get(position);
        holder.tvLine.setText(line.text);

        boolean isActive = (position == activeIndex);
        if (isActive) {
            TypedValue tv = new TypedValue();
            int accent = ContextCompat.getColor(holder.tvLine.getContext(), R.color.accent_cyan);
            if (holder.tvLine.getContext().getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true)) {
                accent = tv.data;
            }
            holder.tvLine.setTextColor(accent);
            holder.tvLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
            holder.tvLine.setTypeface(null, Typeface.BOLD);
            holder.tvLine.setAlpha(1.0f);
        } else {
            holder.tvLine.setTextColor(ContextCompat.getColor(holder.tvLine.getContext(), R.color.text_primary));
            holder.tvLine.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            holder.tvLine.setTypeface(null, Typeface.NORMAL);
            holder.tvLine.setAlpha(0.68f);
        }

        holder.tvLine.setOnClickListener(v -> {
            if (listener != null && line.isSynced()) {
                listener.onLyricClick(line);
            }
        });
    }

    @Override
    public int getItemCount() {
        return lines.size();
    }

    static class LyricViewHolder extends RecyclerView.ViewHolder {
        final TextView tvLine;

        LyricViewHolder(@NonNull TextView itemView) {
            super(itemView);
            this.tvLine = itemView;
        }
    }
}
