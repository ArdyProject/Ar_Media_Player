package com.ardyproject.armediaplayer;

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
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
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.ardyproject.armediaplayer.player.AudioPlayerActivity;
import com.ardyproject.armediaplayer.service.PlaybackService;
import com.ardyproject.armediaplayer.theme.ThemeManager;
import com.ardyproject.armediaplayer.ui.AudioFragment;
import com.ardyproject.armediaplayer.ui.SettingsFragment;
import com.ardyproject.armediaplayer.ui.VideoFragment;
import com.ardyproject.armediaplayer.utils.ThumbnailLoader;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String KEY_ACTIVE_TAB = "active_tab_tag";
    private static final String TAG_AUDIO = "tab_audio";
    private static final String TAG_VIDEO = "tab_video";
    private static final String TAG_SETTINGS = "tab_settings";

    private String currentTabTag = TAG_AUDIO;
    private BottomNavigationView bottomNav;
    private View miniPlayerCard;
    private ImageView ivMiniArt;
    private TextView tvMiniTitle, tvMiniArtist;
    private ImageButton btnMiniPlayPause;
    private MediaController mediaController;
    private ListenableFuture<MediaController> controllerFuture;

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

        miniPlayerCard = findViewById(R.id.miniPlayerCard);
        ivMiniArt = findViewById(R.id.ivMiniArt);
        tvMiniTitle = findViewById(R.id.tvMiniTitle);
        tvMiniArtist = findViewById(R.id.tvMiniArtist);
        btnMiniPlayPause = findViewById(R.id.btnMiniPlayPause);

        miniPlayerCard.setOnClickListener(v -> {
            Intent intent = new Intent(this, AudioPlayerActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        });

        btnMiniPlayPause.setOnClickListener(v -> {
            if (mediaController == null) return;
            if (mediaController.isPlaying()) {
                mediaController.pause();
            } else {
                mediaController.play();
            }
        });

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
            } else if (id == R.id.menu_settings) {
                showTab(TAG_SETTINGS);
                return true;
            }
            return false;
        });

        requestMediaPermissions();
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
        Fragment settings = fm.findFragmentByTag(TAG_SETTINGS);

        if (audio != null && !TAG_AUDIO.equals(targetTag)) tx.hide(audio);
        if (video != null && !TAG_VIDEO.equals(targetTag)) tx.hide(video);
        if (settings != null && !TAG_SETTINGS.equals(targetTag)) tx.hide(settings);

        Fragment target = fm.findFragmentByTag(targetTag);
        if (target == null) {
            if (TAG_VIDEO.equals(targetTag)) {
                target = new VideoFragment();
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
        updateMiniPlayerUI();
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
        MediaMetadata meta = mediaController.getMediaMetadata();
        tvMiniTitle.setText(meta.title != null ? meta.title : "Now Playing");
        tvMiniArtist.setText(meta.artist != null ? meta.artist : "AR Media Player");
        btnMiniPlayPause.setImageResource(mediaController.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);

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
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
        }
        super.onStop();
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
