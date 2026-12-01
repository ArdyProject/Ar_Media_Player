package com.ardyproject.armediaplayer.utils;

import android.content.ContentUris;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.util.Size;
import android.widget.ImageView;

import com.ardyproject.armediaplayer.R;
import com.ardyproject.armediaplayer.model.MediaItemModel;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ThumbnailLoader {

    private static final int MAX_CACHE_BYTES = (int) (Runtime.getRuntime().maxMemory() / 8);
    private static final LruCache<String, Bitmap> MEMORY_CACHE = new LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public static void loadThumbnail(Context context, MediaItemModel item, ImageView target, boolean highRes) {
        if (item == null || target == null) return;
        String cacheKey = item.getUriString() + (highRes ? "_hq" : "_thumb");
        target.setTag(cacheKey);

        Bitmap cached = MEMORY_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) {
            target.setScaleType(ImageView.ScaleType.CENTER_CROP);
            target.setImageBitmap(cached);
            return;
        }

        target.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        target.setImageResource(item.isVideo() ? R.drawable.ic_video : R.drawable.ic_music);

        final Context appContext = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            Bitmap bmp = extractBitmap(appContext, item, highRes ? 720 : 180);
            if (bmp != null) {
                MEMORY_CACHE.put(cacheKey, bmp);
                MAIN_HANDLER.post(() -> {
                    if (cacheKey.equals(target.getTag())) {
                        target.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        target.setImageBitmap(bmp);
                    }
                });
            }
        });
    }

    public static Bitmap extractBitmapSync(Context context, Uri uri, boolean isVideo, int targetSize) {
        MediaItemModel dummy = new MediaItemModel(0L, "", "", "", 0L, uri, 0L, 0L, isVideo);
        return extractBitmap(context.getApplicationContext(), dummy, targetSize);
    }

    private static Bitmap extractBitmap(Context context, MediaItemModel item, int targetSize) {
        Uri uri = item.getUri();
        if (uri == null) return null;

        // 1. Try system content thumbnail API on Android Q+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && "content".equalsIgnoreCase(uri.getScheme())) {
            try {
                Bitmap thumb = context.getContentResolver().loadThumbnail(
                        uri, new Size(targetSize, targetSize), null);
                if (thumb != null) return thumb;
            } catch (Exception ignored) {
            }
        }

        // 2. For Audio: try Album Art URI if albumId > 0
        if (!item.isVideo() && item.getAlbumId() > 0) {
            try {
                Uri albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"), item.getAlbumId());
                try (InputStream is = context.getContentResolver().openInputStream(albumArtUri)) {
                    if (is != null) {
                        Bitmap bmp = BitmapFactory.decodeStream(is);
                        if (bmp != null) return bmp;
                    }
                }
            } catch (Exception ignored) {
            }
        }

        // 3. Fallback: MediaMetadataRetriever (embedded art for audio or keyframe for video)
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(context, uri);
            if (item.isVideo()) {
                Bitmap frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                if (frame == null) {
                    frame = retriever.getFrameAtTime();
                }
                return frame;
            } else {
                byte[] embedded = retriever.getEmbeddedPicture();
                if (embedded != null && embedded.length > 0) {
                    return BitmapFactory.decodeByteArray(embedded, 0, embedded.length);
                }
            }
        } catch (Exception ignored) {
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
