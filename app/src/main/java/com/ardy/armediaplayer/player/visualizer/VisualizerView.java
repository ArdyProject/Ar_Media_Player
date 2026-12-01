package com.ardy.armediaplayer.player.visualizer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.audiofx.Visualizer;
import android.util.AttributeSet;
import android.view.View;

public class VisualizerView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private byte[] fft;
    private Visualizer visualizer;
    private int accent = Color.parseColor("#06B6D4");

    public VisualizerView(Context context) {
        super(context);
    }

    public VisualizerView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public VisualizerView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setAccent(int color) {
        accent = color;
        invalidate();
    }

    public boolean start(int sessionId) {
        stop();
        try {
            visualizer = new Visualizer(sessionId);
            int size = Visualizer.getCaptureSizeRange()[1];
            if (visualizer.setCaptureSize(size) != Visualizer.SUCCESS) {
                stop();
                return false;
            }
            visualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override
                public void onWaveFormDataCapture(Visualizer visualizer, byte[] waveform, int samplingRate) {
                    fft = waveform;
                    invalidate();
                }

                @Override
                public void onFftDataCapture(Visualizer visualizer, byte[] bytes, int samplingRate) {
                    fft = bytes;
                    invalidate();
                }
            }, Visualizer.getMaxCaptureRate() / 2, true, true);
            visualizer.setEnabled(true);
            return true;
        } catch (Exception e) {
            stop();
            return false;
        }
    }

    public void stop() {
        if (visualizer != null) {
            try {
                visualizer.setEnabled(false);
                visualizer.release();
            } catch (Exception ignored) {
                // Already released.
            }
            visualizer = null;
        }
        fft = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width == 0 || height == 0) {
            return;
        }
        int bars = 44;
        float density = getResources().getDisplayMetrics().density;
        float gap = 2f * density;
        float barWidth = Math.max(2f, (width - gap * (bars - 1)) / bars);
        paint.setColor(accent);

        if (fft == null) {
            paint.setAlpha(50);
            for (int i = 0; i < bars; i++) {
                float x = i * (barWidth + gap);
                canvas.drawRoundRect(x, height * 0.9f, x + barWidth, height, barWidth / 2f, barWidth / 2f, paint);
            }
            return;
        }

        paint.setAlpha(255);
        int usable = fft.length / 2;
        for (int i = 0; i < bars; i++) {
            int index = (int) ((float) i / bars * usable);
            if (index < 0 || index + 1 >= fft.length) {
                continue;
            }
            float real = fft[index * 2];
            float imag = fft[index * 2 + 1];
            float magnitude = (float) Math.sqrt(real * real + imag * imag);
            float level = Math.min(1f, magnitude / 96f);
            float barHeight = Math.max(barWidth, level * height);
            float x = i * (barWidth + gap);
            canvas.drawRoundRect(x, height - barHeight, x + barWidth, height, barWidth / 2f, barWidth / 2f, paint);
        }
    }
}
