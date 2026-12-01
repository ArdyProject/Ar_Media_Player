package com.ardy.armediaplayer.ui.video;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ardy.armediaplayer.App;
import com.ardy.armediaplayer.R;
import com.ardy.armediaplayer.data.db.MediaEntity;
import com.ardy.armediaplayer.ui.adapter.MediaAdapter;
import com.ardy.armediaplayer.ui.player.VideoPlayerActivity;

import java.util.ArrayList;
import java.util.List;

public class VideoFragment extends Fragment implements MediaAdapter.Listener {

    private MediaAdapter adapter;
    private LiveData<List<MediaEntity>> source;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_video, container, false);
        RecyclerView list = root.findViewById(R.id.list_video);
        list.setLayoutManager(new GridLayoutManager(getContext(), 2));
        adapter = new MediaAdapter(this);
        list.setAdapter(adapter);

        EditText search = root.findViewById(R.id.edit_search);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                reload(s.toString().trim());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        root.findViewById(R.id.btn_scan_empty).setOnClickListener(v -> {
            if (getActivity() instanceof com.ardy.armediaplayer.MainActivity) {
                ((com.ardy.armediaplayer.MainActivity) getActivity()).rescan();
            }
        });

        reload("");
        return root;
    }

    private void reload(String query) {
        if (source != null) {
            source.removeObservers(getViewLifecycleOwner());
        }
        if (query.isEmpty()) {
            source = App.get().db().mediaDao().videoLibrary();
        } else {
            source = App.get().db().mediaDao().searchVideo("%" + query + "%");
        }
        source.observe(getViewLifecycleOwner(), items -> {
            adapter.submit(items);
            View view = getView();
            if (view != null) {
                view.findViewById(R.id.empty_state).setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
    }

    @Override
    public void onClick(MediaEntity item, int position) {
        ArrayList<String> queue = new ArrayList<>();
        for (MediaEntity entity : adapter.items()) {
            queue.add(entity.id);
        }
        Intent intent = new Intent(getContext(), VideoPlayerActivity.class);
        intent.putExtra(VideoPlayerActivity.EXTRA_MEDIA_ID, item.id);
        intent.putStringArrayListExtra(VideoPlayerActivity.EXTRA_QUEUE, queue);
        startActivity(intent);
    }

    @Override
    public void onMenu(MediaEntity item, View anchor) {
        Intent intent = new Intent(getContext(), VideoPlayerActivity.class);
        intent.putExtra(VideoPlayerActivity.EXTRA_MEDIA_ID, item.id);
        startActivity(intent);
    }
}
