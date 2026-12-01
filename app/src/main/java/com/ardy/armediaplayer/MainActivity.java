package com.ardy.armediaplayer;

import android.Manifest;
import android.app.ProgressDialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.ardy.armediaplayer.data.scanner.MediaScanner;
import com.ardy.armediaplayer.ui.folder.FolderFragment;
import com.ardy.armediaplayer.ui.home.HomeFragment;
import com.ardy.armediaplayer.ui.music.MusicFragment;
import com.ardy.armediaplayer.ui.settings.SettingsFragment;
import com.ardy.armediaplayer.ui.video.VideoFragment;
import com.ardy.armediaplayer.utils.Settings;
import com.ardy.armediaplayer.utils.ThemeUtil;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_PERMISSIONS = 41;

    private Fragment[] fragments;
    private int currentIndex = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeUtil.applyNightMode(Settings.themeMode(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        fragments = new Fragment[]{
                new HomeFragment(),
                new MusicFragment(),
                new VideoFragment(),
                new FolderFragment(),
                new SettingsFragment()
        };

        BottomNavigationView navigation = findViewById(R.id.bottom_nav);
        navigation.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });

        ThemeUtil.applyAccent(this);
        showTab(R.id.nav_home);

        if (!hasPermissions()) {
            requestPermissions();
        } else if (!Settings.scanned(this)) {
            rescan();
        }
    }

    private void showTab(int itemId) {
        int index = 0;
        if (itemId == R.id.nav_music) {
            index = 1;
        } else if (itemId == R.id.nav_video) {
            index = 2;
        } else if (itemId == R.id.nav_folder) {
            index = 3;
        } else if (itemId == R.id.nav_settings) {
            index = 4;
        }
        if (index == currentIndex) {
            return;
        }
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        if (currentIndex >= 0) {
            transaction.hide(fragments[currentIndex]);
        }
        if (fragments[index].isAdded()) {
            transaction.show(fragments[index]);
        } else {
            transaction.add(R.id.container, fragments[index], "tab" + index);
        }
        transaction.commitAllowingStateLoss();
        currentIndex = index;
    }

    private String[] requiredPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return new String[]{
                    Manifest.permission.READ_MEDIA_AUDIO,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.POST_NOTIFICATIONS
            };
        }
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    private boolean hasPermissions() {
        for (String permission : requiredPermissions()) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void requestPermissions() {
        ActivityCompat.requestPermissions(this, requiredPermissions(), REQUEST_PERMISSIONS);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSIONS) {
            if (hasPermissions()) {
                rescan();
            } else {
                Toast.makeText(this, "Media permission is needed to list your songs and videos.", Toast.LENGTH_LONG).show();
            }
        }
    }

    public void rescan() {
        final ProgressDialog dialog = new ProgressDialog(this);
        dialog.setMessage("Scanning device media...");
        dialog.setCancelable(false);
        dialog.show();
        MediaScanner.scan(this, (audioCount, videoCount) -> {
            if (isFinishing()) {
                return;
            }
            dialog.dismiss();
            Settings.setScanned(this, true);
            Toast.makeText(this, audioCount + " audio and " + videoCount + " video files found", Toast.LENGTH_LONG).show();
        });
    }
}
