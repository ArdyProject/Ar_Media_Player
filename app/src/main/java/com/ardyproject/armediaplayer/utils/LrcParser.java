package com.ardyproject.armediaplayer.utils;

import android.content.Context;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;

import androidx.documentfile.provider.DocumentFile;

import com.ardyproject.armediaplayer.theme.ThemeManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LrcParser {

    public static class LyricLine {
        public final long timestampMs;
        public final String text;

        public LyricLine(long timestampMs, String text) {
            this.timestampMs = timestampMs;
            this.text = text;
        }

        public boolean isSynced() {
            return timestampMs >= 0L;
        }
    }

    private static final Pattern TIME_TAG_PATTERN =
            Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");

    public static List<LyricLine> parseLrcText(String raw) {
        List<LyricLine> result = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) {
            return result;
        }

        String[] lines = raw.split("\\r?\\n");
        boolean foundAnyTimestamp = false;

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            Matcher matcher = TIME_TAG_PATTERN.matcher(trimmed);
            List<Long> timestamps = new ArrayList<>();
            int lastMatchEnd = 0;

            while (matcher.find()) {
                long min = Long.parseLong(matcher.group(1));
                long sec = Long.parseLong(matcher.group(2));
                String fracStr = matcher.group(3);
                long millis = 0L;
                if (fracStr != null) {
                    if (fracStr.length() == 1) {
                        millis = Long.parseLong(fracStr) * 100L;
                    } else if (fracStr.length() == 2) {
                        millis = Long.parseLong(fracStr) * 10L;
                    } else {
                        millis = Long.parseLong(fracStr.substring(0, 3));
                    }
                }
                timestamps.add((min * 60_000L) + (sec * 1_000L) + millis);
                lastMatchEnd = matcher.end();
            }

            if (!timestamps.isEmpty()) {
                foundAnyTimestamp = true;
                String lyricText = trimmed.substring(lastMatchEnd).trim();
                if (lyricText.isEmpty()) {
                    lyricText = "♪";
                }
                for (Long ts : timestamps) {
                    result.add(new LyricLine(ts, lyricText));
                }
            } else if (!trimmed.startsWith("[")) {
                result.add(new LyricLine(-1L, trimmed));
            }
        }

        if (foundAnyTimestamp) {
            List<LyricLine> syncedOnly = new ArrayList<>();
            for (LyricLine item : result) {
                if (item.isSynced()) {
                    syncedOnly.add(item);
                }
            }
            Collections.sort(syncedOnly, Comparator.comparingLong(a -> a.timestampMs));
            return syncedOnly;
        }

        return result;
    }

    public static int findActiveLineIndex(List<LyricLine> lines, long positionMs) {
        if (lines == null || lines.isEmpty()) return -1;
        if (!lines.get(0).isSynced()) return -1;
        int active = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timestampMs <= positionMs + 150L) {
                active = i;
            } else {
                break;
            }
        }
        return active;
    }

    public static List<LyricLine> loadLyricsForTrack(Context context, Uri audioUri, String trackTitle) {
        if (context == null || audioUri == null) return Collections.emptyList();

        // 1. Check user-selected custom .lrc file for this track
        Uri customLrc = ThemeManager.getCustomLrcUri(context, audioUri.toString());
        if (customLrc != null) {
            String text = readTextFromUri(context, customLrc);
            List<LyricLine> parsed = parseLrcText(text);
            if (!parsed.isEmpty()) return parsed;
        }

        String displayName = resolveDisplayName(context, audioUri);
        String baseName = stripExtension(displayName != null ? displayName : trackTitle);

        // 2. Check sibling .lrc inside saved SAF folder if configured
        Uri safFolder = ThemeManager.getSavedAudioFolderUri(context);
        if (safFolder != null && baseName != null && !baseName.isEmpty()) {
            String safText = searchLrcInSafFolder(context, safFolder, baseName + ".lrc");
            List<LyricLine> parsed = parseLrcText(safText);
            if (!parsed.isEmpty()) return parsed;
        }

        // 3. Check sibling .lrc on local storage path (if MediaStore provides DATA)
        String filePath = resolveFilePath(context, audioUri);
        if (filePath != null) {
            File audioFile = new File(filePath);
            File parent = audioFile.getParentFile();
            if (parent != null) {
                String siblingName = stripExtension(audioFile.getName()) + ".lrc";
                File lrcFile = new File(parent, siblingName);
                if (lrcFile.exists() && lrcFile.canRead()) {
                    List<LyricLine> parsed = parseLrcText(readTextFromFile(lrcFile));
                    if (!parsed.isEmpty()) return parsed;
                }
            }
        }

        // 4. Check common Music / Download / Lyrics folders by baseName or trackTitle
        if (baseName != null && !baseName.isEmpty()) {
            File[] searchDirs = new File[]{
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    new File(Environment.getExternalStorageDirectory(), "Lyrics")
            };
            for (File dir : searchDirs) {
                if (dir != null && dir.exists()) {
                    File candidate = new File(dir, baseName + ".lrc");
                    if (candidate.exists() && candidate.canRead()) {
                        List<LyricLine> parsed = parseLrcText(readTextFromFile(candidate));
                        if (!parsed.isEmpty()) return parsed;
                    }
                }
            }
        }

        // 5. Check embedded lyrics tag in audio file
        String embedded = extractEmbeddedLyrics(context, audioUri);
        return parseLrcText(embedded);
    }

    public static String readTextFromUri(Context context, Uri uri) {
        if (uri == null) return null;
        try (InputStream is = context.getContentResolver().openInputStream(uri)) {
            if (is == null) return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String readTextFromFile(File file) {
        try (InputStream is = new FileInputStream(file)) {
            BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            return sb.toString();
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String searchLrcInSafFolder(Context context, Uri treeUri, String targetFileName) {
        try {
            DocumentFile root = DocumentFile.fromTreeUri(context, treeUri);
            if (root == null || !root.exists()) return null;
            DocumentFile found = findFileRecursive(root, targetFileName.toLowerCase(Locale.ROOT), 0);
            if (found != null) {
                return readTextFromUri(context, found.getUri());
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static DocumentFile findFileRecursive(DocumentFile dir, String lowerTarget, int depth) {
        if (depth > 3) return null;
        DocumentFile[] children = dir.listFiles();
        for (DocumentFile f : children) {
            if (f.isFile() && f.getName() != null && f.getName().toLowerCase(Locale.ROOT).equals(lowerTarget)) {
                return f;
            }
        }
        for (DocumentFile f : children) {
            if (f.isDirectory()) {
                DocumentFile nested = findFileRecursive(f, lowerTarget, depth + 1);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private static String resolveDisplayName(Context context, Uri uri) {
        try (Cursor c = context.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                return c.getString(0);
            }
        } catch (Exception ignored) {
        }
        String last = uri.getLastPathSegment();
        if (last != null && last.contains("/")) {
            last = last.substring(last.lastIndexOf('/') + 1);
        }
        return last;
    }

    private static String resolveFilePath(Context context, Uri uri) {
        if ("file".equalsIgnoreCase(uri.getScheme())) {
            return uri.getPath();
        }
        try (Cursor c = context.getContentResolver().query(uri, new String[]{MediaStore.Audio.Media.DATA}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                return c.getString(0);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String extractEmbeddedLyrics(Context context, Uri uri) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(context, uri);
            // Key 1000 is internal/OEM lyrics key on many Android devices; fallback safely if null
            String lyrics = retriever.extractMetadata(1000);
            if (lyrics != null && !lyrics.trim().isEmpty()) {
                return lyrics;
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

    private static String stripExtension(String name) {
        if (name == null) return null;
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
