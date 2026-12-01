package com.ardyproject.armediaplayer;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.media3.ui.PlayerView;

import com.ardyproject.armediaplayer.data.AppDatabase;
import com.ardyproject.armediaplayer.data.PlaybackHistoryEntity;
import com.ardyproject.armediaplayer.model.MediaItemModel;
import com.ardyproject.armediaplayer.player.AudioPlayerActivity;
import com.ardyproject.armediaplayer.player.FloatingVideoManager;
import com.ardyproject.armediaplayer.player.VideoPlayerActivity;
import com.ardyproject.armediaplayer.service.PlaybackService;
import com.ardyproject.armediaplayer.theme.ThemeManager;
import com.ardyproject.armediaplayer.ui.AudioFragment;
import com.ardyproject.armediaplayer.ui.AudioSpectrumSeekBar;
import com.ardyproject.armediaplayer.ui.HistoryFragment;
import com.ardyproject.armediaplayer.ui.SettingsFragment;
import com.ardyproject.armediaplayer.ui.VideoFragment;
import com.ardyproject.armediaplayer.utils.FormatUtils;
import com.ardyproject.armediaplayer.utils.ThumbnailLoader;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements FloatingVideoManager.PopupListener {

    private static final String KEY_ACTIVE_TAB = "active_tab_tag";
    private static final String TAG_AUDIO = "tab_audio";
    private static final String TAG_VIDEO = "tab_video";
    private static final String TAG_HISTORY = "tab_history";
    private static final String TAG_SETTINGS = "tab_settings";

    private String currentTabTag = TAG_AUDIO;
    private BottomNavigationView bottomNav;
    private View miniPlayerCard;
    private ImageView ivMiniArt;
    private TextView tvMiniStatusBadge, tvMiniTitle, tvMiniArtist, tvMiniCurrentTime, tvMiniTotalTime;
    private ImageButton btnMiniPrev, btnMiniPlayPause, btnMiniNext;
    private AudioSpectrumSeekBar spectrumSeekBarMini;
    private final Handler miniHandler = new Handler(Looper.getMainLooper());
    private MediaController mediaController;
    private ListenableFuture<MediaController> controllerFuture;

    private final Runnable miniProgressRunnable = new Runnable() {
        @Override
        public void run() {
            if (mediaController != null && mediaController.getMediaItemCount() > 0) {
                long duration = mediaController.getDuration();
                long pos = mediaController.getCurrentPosition();
                boolean playing = mediaController.isPlaying();
                if (duration > 0) {
                    spectrumSeekBarMini.setProgress(pos, duration, playing);
                    tvMiniCurrentTime.setText(FormatUtils.formatDuration(pos));
                    tvMiniTotalTime.setText(FormatUtils.formatDuration(duration));
                }
            }
            miniHandler.postDelayed(this, 120L);
        }
    };

    // Floating Popup Video Player
    private View mainRootContainer;
    private View floatingVideoCard;
    private PlayerView floatingPlayerView;
    private TextView tvFloatingVideoTitle;
    private ImageButton btnFloatingPlayPause;
    private ExoPlayer floatingExoPlayer;
    private ArrayList<MediaItemModel> floatingQueue = new ArrayList<>();
    private float dragOffsetX = 0f;
    private float dragOffsetY = 0f;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Fragment fAudio = getSupportFragmentManager().findFragmentByTag(TAG_AUDIO);
                if (fAudio instanceof AudioFragment) {
                    ((AudioFragment) fAudio).loadAudio();
                }
                Fragment fVideo = getSupportFragmentManager().findFragmentByTag(TAG_VIDEO);
                if (fVideo instanceof VideoFragment) {
                    ((VideoFragment) fVideo).loadVideos();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mainRootContainer = findViewById(R.id.mainRootContainer);
        miniPlayerCard = findViewById(R.id.miniPlayerCard);
        ivMiniArt = findViewById(R.id.ivMiniArt);
        tvMiniStatusBadge = findViewById(R.id.tvMiniStatusBadge);
        tvMiniTitle = findViewById(R.id.tvMiniTitle);
        tvMiniArtist = findViewById(R.id.tvMiniArtist);
        tvMiniCurrentTime = findViewById(R.id.tvMiniCurrentTime);
        tvMiniTotalTime = findViewById(R.id.tvMiniTotalTime);
        btnMiniPrev = findViewById(R.id.btnMiniPrev);
        btnMiniPlayPause = findViewById(R.id.btnMiniPlayPause);
        btnMiniNext = findViewById(R.id.btnMiniNext);
        spectrumSeekBarMini = findViewById(R.id.spectrumSeekBarMini);

        miniPlayerCard.setOnClickListener(v -> {
            Intent intent = new Intent(this, AudioPlayerActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        });

        btnMiniPrev.setOnClickListener(v -> {
            if (mediaController != null && mediaController.hasPreviousMediaItem()) {
                mediaController.seekToPreviousMediaItem();
            }
        });

        btnMiniPlayPause.setOnClickListener(v -> {
            if (mediaController == null) return;
            if (mediaController.isPlaying()) {
                mediaController.pause();
            } else {
                closeFloatingVideoPlayer();
                mediaController.play();
            }
        });

        btnMiniNext.setOnClickListener(v -> {
            if (mediaController != null && mediaController.hasNextMediaItem()) {
                mediaController.seekToNextMediaItem();
            }
        });

        spectrumSeekBarMini.setOnSeekListener(positionMs -> {
            if (mediaController != null) {
                mediaController.seekTo(positionMs);
            }
        });

        setupFloatingPopupViews();

        bottomNav = findViewById(R.id.bottomNavigation);

        if (savedInstanceState != null) {
            currentTabTag = savedInstanceState.getString(KEY_ACTIVE_TAB, TAG_AUDIO);
        }

        showTab(currentTabTag);
        syncBottomNavSelection(currentTabTag);

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.menu_audio) {
                showTab(TAG_AUDIO);
                return true;
            } else if (id == R.id.menu_video) {
                showTab(TAG_VIDEO);
                return true;
            } else if (id == R.id.menu_history) {
                showTab(TAG_HISTORY);
                return true;
            } else if (id == R.id.menu_settings) {
                showTab(TAG_SETTINGS);
                return true;
            }
            return false;
        });

        requestMediaPermissions();
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupFloatingPopupViews() {
        floatingVideoCard = findViewById(R.id.floatingVideoCard);
        floatingPlayerView = findViewById(R.id.floatingPlayerView);
        tvFloatingVideoTitle = findViewById(R.id.tvFloatingVideoTitle);
        btnFloatingPlayPause = findViewById(R.id.btnFloatingPlayPause);
        ImageButton btnFloatingExpand = findViewById(R.id.btnFloatingExpand);
        ImageButton btnFloatingClose = findViewById(R.id.btnFloatingClose);

        btnFloatingPlayPause.setOnClickListener(v -> {
            if (floatingExoPlayer == null) return;
            if (floatingExoPlayer.isPlaying()) {
                floatingExoPlayer.pause();
            } else {
                if (mediaController != null && mediaController.isPlaying()) {
                    mediaController.pause();
                }
                floatingExoPlayer.play();
            }
        });

        btnFloatingClose.setOnClickListener(v -> closeFloatingVideoPlayer());

        btnFloatingExpand.setOnClickListener(v -> {
            if (floatingExoPlayer == null || floatingQueue.isEmpty()) return;
            int idx = Math.max(0, floatingExoPlayer.getCurrentMediaItemIndex());
            long pos = Math.max(0L, floatingExoPlayer.getCurrentPosition());
            ArrayList<MediaItemModel> queueCopy = new ArrayList<>(floatingQueue);
            closeFloatingVideoPlayer();

            Intent intent = new Intent(this, VideoPlayerActivity.class);
            intent.putExtra(VideoPlayerActivity.EXTRA_VIDEO_QUEUE, queueCopy);
            intent.putExtra(VideoPlayerActivity.EXTRA_VIDEO_INDEX, idx);
            intent.putExtra(VideoPlayerActivity.EXTRA_START_POSITION_MS, pos);
            startActivity(intent);
        });

        floatingVideoCard.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragOffsetX = v.getX() - event.getRawX();
                    dragOffsetY = v.getY() - event.getRawY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float maxX = Math.max(0f, mainRootContainer.getWidth() - v.getWidth());
                    float maxY = Math.max(0f, mainRootContainer.getHeight() - v.getHeight() - bottomNav.getHeight());
                    float nextX = Math.max(0f, Math.min(maxX, event.getRawX() + dragOffsetX));
                    float nextY = Math.max(0f, Math.min(maxY, event.getRawY() + dragOffsetY));
                    v.setX(nextX);
                    v.setY(nextY);
                    return true;
                default:
                    return false;
            }
        });
    }

    @Override
    public void onOpenPopupRequested() {
        if (!FloatingVideoManager.hasPendingPopup()) return;
        ArrayList<MediaItemModel> queue = FloatingVideoManager.consumeQueue();
        int idx = FloatingVideoManager.getPendingIndex();
        long startPos = FloatingVideoManager.getPendingPositionMs();
        openFloatingVideoPlayer(queue, idx, startPos);
    }

    @Override
    public void onClosePopupRequested() {
        closeFloatingVideoPlayer();
    }

    private void openFloatingVideoPlayer(ArrayList<MediaItemModel> queue, int startIndex, long startPosMs) {
        if (queue == null || queue.isEmpty()) return;
        closeFloatingVideoPlayer();

        if (mediaController != null && mediaController.isPlaying()) {
            mediaController.pause();
        }
        PlaybackService.pauseAudioIfPlaying();

        floatingQueue = new ArrayList<>(queue);
        int safeIndex = Math.max(0, Math.min(startIndex, floatingQueue.size() - 1));

        floatingExoPlayer = new ExoPlayer.Builder(this).build();
        floatingPlayerView.setPlayer(floatingExoPlayer);

        List<MediaItem> items = new ArrayList<>();
        for (MediaItemModel m : floatingQueue) {
            items.add(MediaItem.fromUri(m.getUri()));
        }

        tvFloatingVideoTitle.setText(floatingQueue.get(safeIndex).getTitle());
        floatingVideoCard.setVisibility(View.VISIBLE);

        floatingExoPlayer.setMediaItems(items, safeIndex, startPosMs);
        floatingExoPlayer.prepare();
        floatingExoPlayer.play();

        floatingExoPlayer.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                btnFloatingPlayPause.setImageResource(isPlaying ? R.drawable.ic_pause : R.drawable.ic_play);
                saveFloatingVideoProgress();
            }

            @Override
            public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                int idx = floatingExoPlayer.getCurrentMediaItemIndex();
                if (idx >= 0 && idx < floatingQueue.size()) {
                    tvFloatingVideoTitle.setText(floatingQueue.get(idx).getTitle());
                    saveFloatingVideoProgress();
                }
            }
        });
    }

    private void saveFloatingVideoProgress() {
        if (floatingExoPlayer != null && !floatingQueue.isEmpty()) {
            int idx = floatingExoPlayer.getCurrentMediaItemIndex();
            if (idx >= 0 && idx < floatingQueue.size()) {
                MediaItemModel m = floatingQueue.get(idx);
                long pos = Math.max(0L, floatingExoPlayer.getCurrentPosition());
                long dur = Math.max(m.getDuration(), floatingExoPlayer.getDuration());
                AppDatabase.getInstance(this).mediaDao().savePlaybackHistory(
                        new PlaybackHistoryEntity(
                                m.getUriString(),
                                m.getTitle(),
                                m.getArtist(),
                                m.getAlbum(),
                                dur,
                                true,
                                pos,
                                System.currentTimeMillis()
                        )
                );
            }
        }
    }

    private void closeFloatingVideoPlayer() {
        saveFloatingVideoProgress();
        if (floatingExoPlayer != null) {
            floatingExoPlayer.release();
            floatingExoPlayer = null;
        }
        if (floatingPlayerView != null) {
            floatingPlayerView.setPlayer(null);
        }
        if (floatingVideoCard != null) {
            floatingVideoCard.setVisibility(View.GONE);
        }
        floatingQueue.clear();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(KEY_ACTIVE_TAB, currentTabTag);
        super.onSaveInstanceState(outState);
    }

    private void syncBottomNavSelection(String tag) {
        if (bottomNav == null) return;
        int menuId = R.id.menu_audio;
        if (TAG_VIDEO.equals(tag)) {
            menuId = R.id.menu_video;
        } else if (TAG_HISTORY.equals(tag)) {
            menuId = R.id.menu_history;
        } else if (TAG_SETTINGS.equals(tag)) {
            menuId = R.id.menu_settings;
        }
        if (bottomNav.getSelectedItemId() != menuId) {
            bottomNav.setSelectedItemId(menuId);
        }
    }

    private void showTab(String targetTag) {
        currentTabTag = targetTag;
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction();

        Fragment audio = fm.findFragmentByTag(TAG_AUDIO);
        Fragment video = fm.findFragmentByTag(TAG_VIDEO);
        Fragment history = fm.findFragmentByTag(TAG_HISTORY);
        Fragment settings = fm.findFragmentByTag(TAG_SETTINGS);

        if (audio != null && !TAG_AUDIO.equals(targetTag)) tx.hide(audio);
        if (video != null && !TAG_VIDEO.equals(targetTag)) tx.hide(video);
        if (history != null && !TAG_HISTORY.equals(targetTag)) tx.hide(history);
        if (settings != null && !TAG_SETTINGS.equals(targetTag)) tx.hide(settings);

        Fragment target = fm.findFragmentByTag(targetTag);
        if (target == null) {
            if (TAG_VIDEO.equals(targetTag)) {
                target = new VideoFragment();
            } else if (TAG_HISTORY.equals(targetTag)) {
                target = new HistoryFragment();
            } else if (TAG_SETTINGS.equals(targetTag)) {
                target = new SettingsFragment();
            } else {
                target = new AudioFragment();
            }
            tx.add(R.id.fragmentContainer, target, targetTag);
        } else {
            tx.show(target);
        }

        tx.commitNowAllowingStateLoss();
    }

    @Override
    protected void onStart() {
        super.onStart();
        FloatingVideoManager.setListener(this);
        SessionToken sessionToken = new SessionToken(this, new ComponentName(this, PlaybackService.class));
        controllerFuture = new MediaController.Builder(this, sessionToken).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();
                bindMiniPlayer();
            } catch (Exception ignored) {
            }
        }, MoreExecutors.directExecutor());
    }

    private void bindMiniPlayer() {
        if (mediaController == null) return;
        spectrumSeekBarMini.reloadSpectrumStyle();
        spectrumSeekBarMini.attachAudioSession(PlaybackService.getCurrentAudioSessionId());
        updateMiniPlayerUI();
        miniHandler.removeCallbacks(miniProgressRunnable);
        miniHandler.post(miniProgressRunnable);
        mediaController.addListener(new Player.Listener() {
            @Override
            public void onIsPlayingChanged(boolean isPlaying) {
                updateMiniPlayerUI();
            }

            @Override
            public void onMediaItemTransition(MediaItem mediaItem, int reason) {
                updateMiniPlayerUI();
            }
        });
    }

    private void updateMiniPlayerUI() {
        if (mediaController == null || mediaController.getMediaItemCount() == 0) {
            miniPlayerCard.setVisibility(View.GONE);
            return;
        }
        miniPlayerCard.setVisibility(View.VISIBLE);
        spectrumSeekBarMini.reloadSpectrumStyle();
        boolean playing = mediaController.isPlaying();
        tvMiniStatusBadge.setText(playing ? "SEDANG DIPUTAR • SPECTRUM" : "DIJEDA • SPECTRUM");
        MediaMetadata meta = mediaController.getMediaMetadata();
        tvMiniTitle.setText(meta.title != null ? meta.title : "Now Playing");
        tvMiniArtist.setText(meta.artist != null ? meta.artist : "AR Media Player");
        btnMiniPlayPause.setImageResource(playing ? R.drawable.ic_pause : R.drawable.ic_play);

        MediaItem item = mediaController.getCurrentMediaItem();
        if (item != null && item.localConfiguration != null) {
            Uri uri = item.localConfiguration.uri;
            Executors.newSingleThreadExecutor().execute(() -> {
                Bitmap art = ThumbnailLoader.extractBitmapSync(this, uri, false, 160);
                runOnUiThread(() -> {
                    if (art != null) {
                        ivMiniArt.setImageBitmap(art);
                    } else {
                        ivMiniArt.setImageResource(R.drawable.ic_music);
                    }
                });
            });
        }
    }

    @Override
    protected void onStop() {
        miniHandler.removeCallbacks(miniProgressRunnable);
        spectrumSeekBarMini.releaseVisualizer();
        FloatingVideoManager.clearListener(this);
        if (floatingExoPlayer != null && floatingExoPlayer.isPlaying()) {
            saveFloatingVideoProgress();
            floatingExoPlayer.pause();
        }
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        closeFloatingVideoPlayer();
        super.onDestroy();
    }

    private void requestMediaPermissions() {
        List<String> needed = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO)
                    != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_MEDIA_AUDIO);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO)
                    != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_MEDIA_VIDEO);
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO);
        }

        if (!needed.isEmpty()) {
            permissionLauncher.launch(needed.toArray(new String[0]));
        }
    }
}
