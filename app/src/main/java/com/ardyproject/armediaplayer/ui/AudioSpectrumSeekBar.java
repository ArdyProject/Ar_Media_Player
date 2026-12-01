package com.ardyproject.armediaplayer.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.audiofx.Visualizer;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import com.ardyproject.armediaplayer.R;

public class AudioSpectrumSeekBar extends View {

    public interface OnSeekListener {
        void onSeekTo(long positionMs);
    }

    private static final int BAR_COUNT = 54;
    private final float[] barHeights = new float[BAR_COUNT];
    private final float[] targetHeights = new float[BAR_COUNT];
    private final Paint activePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inactivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();

    private long durationMs = 0L;
    private long positionMs = 0L;
    private boolean isPlaying = false;
    private float phase = 0f;
    private OnSeekListener seekListener;
    private Visualizer visualizer;

    public AudioSpectrumSeekBar(Context context) {
        super(context);
        init(context);
    }

    public AudioSpectrumSeekBar(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AudioSpectrumSeekBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        int accentColor = resolveThemeAccent(context);
        activePaint.setColor(accentColor);
        activePaint.setStyle(Paint.Style.FILL);

        inactivePaint.setColor(0x5594A3B8);
        inactivePaint.setStyle(Paint.Style.FILL);

        thumbPaint.setColor(0xFFFFFFFF);
        thumbPaint.setStyle(Paint.Style.FILL);

        for (int i = 0; i < BAR_COUNT; i++) {
            barHeights[i] = 0.22f;
            targetHeights[i] = 0.22f;
        }
    }

    private int resolveThemeAccent(Context context) {
        TypedValue tv = new TypedValue();
        if (context.getTheme().resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true)) {
            return tv.data;
        }
        return context.getColor(R.color.accent_cyan);
    }

    public void setOnSeekListener(OnSeekListener listener) {
        this.seekListener = listener;
    }

    public void setProgress(long positionMs, long durationMs, boolean isPlaying) {
        this.positionMs = Math.max(0L, positionMs);
        this.durationMs = Math.max(0L, durationMs);
        this.isPlaying = isPlaying;

        if (isPlaying && visualizer == null) {
            phase += 0.38f;
            for (int i = 0; i < BAR_COUNT; i++) {
                double wave1 = Math.sin(phase + i * 0.42);
                double wave2 = Math.cos(phase * 1.4 - i * 0.27);
                double envelope = 0.35 + 0.65 * Math.sin((Math.PI * i) / (BAR_COUNT - 1));
                float normalized = (float) (0.18 + 0.78 * Math.abs((wave1 + wave2) * 0.5) * envelope);
                targetHeights[i] = Math.min(1.0f, Math.max(0.15f, normalized));
            }
        } else if (!isPlaying) {
            for (int i = 0; i < BAR_COUNT; i++) {
                targetHeights[i] = 0.18f;
            }
        }
        invalidate();
    }

    public void attachAudioSession(int audioSessionId) {
        releaseVisualizer();
        if (audioSessionId <= 0) return;
        try {
            visualizer = new Visualizer(audioSessionId);
            visualizer.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
            visualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override
                public void onWaveFormDataCapture(Visualizer v, byte[] waveform, int samplingRate) {
                }

                @Override
                public void onFftDataCapture(Visualizer v, byte[] fft, int samplingRate) {
                    if (fft == null || fft.length < 4) return;
                    int bins = Math.min(BAR_COUNT, (fft.length / 2) - 1);
                    for (int i = 0; i < BAR_COUNT; i++) {
                        int idx = ((i * bins) / BAR_COUNT) * 2 + 2;
                        if (idx + 1 < fft.length) {
                            float re = fft[idx];
                            float im = fft[idx + 1];
                            float mag = (float) Math.hypot(re, im);
                            float norm = Math.min(1.0f, Math.max(0.16f, (mag / 48f) + 0.16f));
                            targetHeights[i] = norm;
                        }
                    }
                    postInvalidate();
                }
            }, Visualizer.getMaxCaptureRate() / 2, false, true);
            visualizer.setEnabled(true);
        } catch (Exception ignored) {
            visualizer = null;
        }
    }

    public void releaseVisualizer() {
        if (visualizer != null) {
            try {
                visualizer.setEnabled(false);
                visualizer.release();
            } catch (Exception ignored) {
            }
            visualizer = null;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        float progressRatio = durationMs > 0 ? Math.min(1f, Math.max(0f, (float) positionMs / durationMs)) : 0f;
        float progressX = progressRatio * width;

        float slotWidth = (float) width / BAR_COUNT;
        float barWidth = Math.max(3f, slotWidth * 0.58f);
        float maxBarHeight = height * 0.86f;
        float centerY = height / 2f;

        boolean needsMoreFrames = false;
        for (int i = 0; i < BAR_COUNT; i++) {
            float diff = targetHeights[i] - barHeights[i];
            if (Math.abs(diff) > 0.01f) {
                barHeights[i] += diff * 0.35f;
                needsMoreFrames = true;
            } else {
                barHeights[i] = targetHeights[i];
            }

            float left = i * slotWidth + (slotWidth - barWidth) / 2f;
            float right = left + barWidth;
            float currentH = Math.max(6f, barHeights[i] * maxBarHeight);
            float top = centerY - currentH / 2f;
            float bottom = centerY + currentH / 2f;

            barRect.set(left, top, right, bottom);
            Paint p = (left + barWidth / 2f) <= progressX ? activePaint : inactivePaint;
            canvas.drawRoundRect(barRect, barWidth / 2f, barWidth / 2f, p);
        }

        // Draw crisp playhead indicator line
        if (durationMs > 0) {
            float indicatorX = Math.max(3f, Math.min(width - 3f, progressX));
            canvas.drawRoundRect(indicatorX - 2.5f, height * 0.06f, indicatorX + 2.5f, height * 0.94f, 4f, 4f, thumbPaint);
        }

        if (isPlaying || needsMoreFrames) {
            postInvalidateOnAnimation();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (durationMs <= 0) return super.onTouchEvent(event);
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
            float ratio = Math.max(0f, Math.min(1f, event.getX() / Math.max(1, getWidth())));
            long targetMs = (long) (ratio * durationMs);
            this.positionMs = targetMs;
            invalidate();
            if (action == MotionEvent.ACTION_UP && seekListener != null) {
                seekListener.onSeekTo(targetMs);
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseVisualizer();
        super.onDetachedFromWindow();
    }
}
