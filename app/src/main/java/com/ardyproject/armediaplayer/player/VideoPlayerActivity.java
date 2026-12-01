package com.ardyproject.armediaplayer.player;

import android.app.PictureInPictureParams;
import android.content.Context;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Rational;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.data.AppDatabase;
import com.ardyproject.armediaplayer.data.PlaybackHistoryEntity;
import com.ardyproject.armediaplayer.model.MediaItemModel;
import com.ardyproject.armediaplayer.theme.ThemeManager;

import java.util.ArrayList;
import java.util.List;

public class VideoPlayerActivity extends AppCompatActivity {

    public static final String EXTRA_VIDEO_QUEUE = "extra_video_queue";
    public static final String EXTRA_VIDEO_INDEX = "extra_video_index";

    private PlayerView playerView;
    private ExoPlayer exoPlayer;
    private TextView tvVideoTitle, tvGestureIndicator;
    private View videoTopOverlay;
    private ArrayList<MediaItemModel> videoQueue = new ArrayList<>();
    private int startIndex = 0;

    private AudioManager audioManager;
    private GestureDetector gestureDetector;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_video_player);

        playerView = findViewById(R.id.playerView);
        tvVideoTitle = findViewById(R.id.tvVideoTitle);
        tvGestureIndicator = findViewById(R.id.tvGestureIndicator);
        videoTopOverlay = findViewById(R.id.videoTopOverlay);
        ImageButton btnPip = findViewById(R.id.btnVideoPip);

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        Object rawQueue = getIntent().getSerializableExtra(EXTRA_VIDEO_QUEUE);
        if (rawQueue instanceof ArrayList<?>) {
            for (Object item : (ArrayList<?>) rawQueue) {
                if (item instanceof MediaItemModel) {
                    videoQueue.add((MediaItemModel) item);
                }
            }
        }
        startIndex = getIntent().getIntExtra(EXTRA_VIDEO_INDEX, 0);

        btnPip.setOnClickListener(v -> enterPipMode());
        setupGestures();
        initializePlayer();
    }

    private void initializePlayer() {
        exoPlayer = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(exoPlayer);

        List<MediaItem> mediaItems = new ArrayList<>();
        for (MediaItemModel model : videoQueue) {
            mediaItems.add(MediaItem.fromUri(model.getUri()));
        }

        if (!mediaItems.isEmpty()) {
            MediaItemModel currentModel = videoQueue.get(startIndex);
            tvVideoTitle.setText(currentModel.getTitle());

            long resumePos = 0L;
            if (ThemeManager.isVideoResumeEnabled(this)) {
                Long saved = AppDatabase.getInstance(this).mediaDao().getSavedPosition(currentModel.getUriString());
                if (saved != null && saved > 2000L) {
                    resumePos = saved;
                }
            }

            exoPlayer.setMediaItems(mediaItems, startIndex, resumePos);
            exoPlayer.prepare();
            exoPlayer.play();
        }

        exoPlayer.addListener(new Player.Listener() {
            @Override
            public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                int idx = exoPlayer.getCurrentMediaItemIndex();
                if (idx >= 0 && idx < videoQueue.size()) {
                    tvVideoTitle.setText(videoQueue.get(idx).getTitle());
                }
            }

            @Override
            public void onPlaybackStateChanged(int playbackState) {
                if (playbackState == Player.STATE_ENDED && !ThemeManager.isAutoNextEnabled(VideoPlayerActivity.this)) {
                    exoPlayer.pause();
                }
            }
        });
    }

    private void setupGestures() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onScroll(MotionEvent e1, @NonNull MotionEvent e2, float distanceX, float distanceY) {
                if (e1 == null) return false;
                float screenWidth = playerView.getWidth();
                if (Math.abs(distanceY) > Math.abs(distanceX)) {
                    if (e1.getX() < screenWidth / 2f) {
                        adjustBrightness(distanceY > 0 ? 0.05f : -0.05f);
                    } else {
                        adjustVolume(distanceY > 0 ? 1 : -1);
                    }
                    return true;
                }
                return false;
            }
        });

        playerView.setOnTouchListener((v, event) -> {
            gestureDetector.onTouchEvent(event);
            if (event.getAction() == MotionEvent.ACTION_UP) {
                tvGestureIndicator.postDelayed(() -> tvGestureIndicator.setVisibility(View.GONE), 800);
            }
            return false;
        });
    }

    private void adjustBrightness(float delta) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        float brightness = lp.screenBrightness;
        if (brightness < 0) brightness = 0.5f;
        brightness = Math.max(0.05f, Math.min(1.0f, brightness + delta));
        lp.screenBrightness = brightness;
        getWindow().setAttributes(lp);

        tvGestureIndicator.setVisibility(View.VISIBLE);
        tvGestureIndicator.setText("Brightness: " + Math.round(brightness * 100) + "%");
    }

    private void adjustVolume(int direction) {
        if (audioManager == null) return;
        int maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        int nextVol = Math.max(0, Math.min(maxVol, curVol + direction));
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0);

        int pct = Math.round((nextVol * 100f) / Math.max(1, maxVol));
        tvGestureIndicator.setVisibility(View.VISIBLE);
        tvGestureIndicator.setText("Volume: " + pct + "%");
    }

    private void enterPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PictureInPictureParams params = new PictureInPictureParams.Builder()
                    .setAspectRatio(new Rational(16, 9))
                    .build();
            enterPictureInPictureMode(params);
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, @NonNull Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        videoTopOverlay.setVisibility(isInPictureInPictureMode ? View.GONE : View.VISIBLE);
        playerView.setUseController(!isInPictureInPictureMode);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (exoPlayer != null && !videoQueue.isEmpty()) {
            int idx = exoPlayer.getCurrentMediaItemIndex();
            if (idx >= 0 && idx < videoQueue.size()) {
                String uri = videoQueue.get(idx).getUriString();
                long pos = exoPlayer.getCurrentPosition();
                AppDatabase.getInstance(this).mediaDao().savePlaybackPosition(
                        new PlaybackHistoryEntity(uri, pos, System.currentTimeMillis())
                );
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode()) {
            return;
        }
        if (exoPlayer != null) {
            exoPlayer.pause();
        }
    }

    @Override
    protected void onDestroy() {
        if (exoPlayer != null) {
            exoPlayer.release();
            exoPlayer = null;
        }
        super.onDestroy();
    }
}
