package com.ardy.armediaplayer.ui.music;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.LiveData;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ardy.armediaplayer.App;
import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.data.db.MediaEntity;
import com.ardy.armediaplayer.player.PlaybackHelper;
import com.ardy.armediaplayer.ui.adapter.MediaAdapter;
import com.ardy.armediaplayer.ui.player.NowPlayingActivity;

import java.util.Collections;
import java.util.List;

public class LibraryDetailActivity extends AppCompatActivity implements MediaAdapter.Listener {

    public static final String EXTRA_TYPE = "type";
    public static final String EXTRA_VALUE = "value";

    private MediaAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_library_detail);

        String type = getIntent().getStringExtra(EXTRA_TYPE);
        String value = getIntent().getStringExtra(EXTRA_VALUE);
        if (value == null) {
            value = "";
        }

        TextView title = findViewById(R.id.txt_title);
        title.setText(value);

        RecyclerView list = findViewById(R.id.list_songs);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MediaAdapter(this);
        list.setAdapter(adapter);

        LiveData<List<MediaEntity>> source;
        if ("Artist".equals(type)) {
            source = App.get().db().mediaDao().artistSongs(value);
        } else {
            source = App.get().db().mediaDao().albumSongs(value);
        }
        source.observe(this, items -> {
            adapter.submit(items);
            title.setText(value + "  ·  " + items.size() + " songs");
        });
    }

    @Override
    public void onClick(MediaEntity item, int position) {
        PlaybackHelper.playQueue(this, adapter.items(), position);
        startActivity(new Intent(this, NowPlayingActivity.class));
    }

    @Override
    public void onMenu(MediaEntity item, android.view.View anchor) {
        PlaybackHelper.addToQueue(this, item);
    }
}
