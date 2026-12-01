package com.ardy.armediaplayer;

import android.Manifest;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.ardy.armediaplayer.data.scanner.MediaScanner;
import com.ardy.armediaplayer.utils.Settings;
import com.ardy.armediaplayer.utils.ThemeUtil;

public class OnboardingActivity extends AppCompatActivity {

    private static final int REQUEST_PERMISSIONS = 11;

    private TextView status;
    private ProgressBar progress;
    private Button grantButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeUtil.applyNightMode(Settings.themeMode(this));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        status = findViewById(R.id.txt_status);
        progress = findViewById(R.id.progress_scan);
        grantButton = findViewById(R.id.btn_grant);

        grantButton.setOnClickListener(v -> {
            if (hasPermissions()) {
                startScan();
            } else {
                ActivityCompat.requestPermissions(this, requiredPermissions(), REQUEST_PERMISSIONS);
            }
        });

        findViewById(R.id.btn_skip).setOnClickListener(v -> openMain());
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

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSIONS) {
            if (hasPermissions()) {
                startScan();
            } else {
                status.setText("Permission denied. AR Media Player cannot read your library without it. Tap the button to try again.");
                Toast.makeText(this, "Permission denied", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void startScan() {
        progress.setVisibility(View.VISIBLE);
        grantButton.setEnabled(false);
        status.setText("Scanning your device...");
        MediaScanner.scan(this, (audioCount, videoCount) -> {
            Settings.setScanned(this, true);
            progress.setVisibility(View.GONE);
            status.setText(audioCount + " songs and " + videoCount + " videos found");
            openMain();
        });
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
