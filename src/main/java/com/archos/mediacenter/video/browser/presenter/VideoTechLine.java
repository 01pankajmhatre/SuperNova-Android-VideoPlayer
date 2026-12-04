package com.archos.mediacenter.video.browser.presenter;

import android.content.Context;
import android.net.Uri;
import android.text.TextUtils;

import com.archos.filecorelibrary.FileUtils;
import com.archos.mediacenter.video.browser.adapters.object.Video;
import com.archos.mediacenter.video.info.VideoInfoCommonClass;
import com.archos.mediacenter.video.utils.VideoMetadata;
import com.archos.mediaprovider.video.VideoStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Third row of the list rows: resolution, video codec, audio codec and channel type, e.g. "1920x1080 . HEVC . EAC3 . 5.1". */
final class VideoTechLine {
    private static final String SEPARATOR = "  \u00B7  ";

    private static final Set<String> sRequested = ConcurrentHashMap.newKeySet();
    private static final ExecutorService sExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "list-tech-info");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });

    private VideoTechLine() { }

    /** The library only has resolution / codecs once the file was analysed (opened or played before). */
    static boolean isIncomplete(Video video) {
        return video.getKnownWidth() <= 0 || TextUtils.isEmpty(video.getCalculatedVideoFormat())
                || TextUtils.isEmpty(video.getCalculatedBestAudioFormat());
    }

    /**
     * Analyses a local, indexed video in the background (one file at a time, once per file) and saves the result
     * in the library; the list reloads by itself when the library changes and then shows the details.
     */
    static void requestMissing(Context context, Video video) {
        if (!video.isIndexed() || !isIncomplete(video)) return;
        final String path = video.getFilePath();
        final Uri uri = video.getFileUri();
        if (path == null || uri == null || !FileUtils.isLocal(uri)) return;
        if (!sRequested.add(path)) return;
        final Context app = context.getApplicationContext();
        sExecutor.execute(() -> {
            try {
                VideoMetadata metadata = VideoInfoCommonClass.retrieveMetadata(video, app);
                if (metadata != null && metadata.getVideoWidth() > 0) metadata.save(app, path);
            } catch (Throwable ignored) { }
        });
    }

    static String build(Video video) {
        List<String> parts = new ArrayList<>();
        int width = video.getKnownWidth();
        int height = video.getKnownHeight();
        if (width > 0 && height > 0) {
            parts.add(width + "\u00D7" + height);
        } else {
            int definition = video.getNormalizedDefinition();
            if (definition == VideoStore.Video.VideoColumns.ARCHOS_DEFINITION_4K) parts.add("4K");
            else if (definition == VideoStore.Video.VideoColumns.ARCHOS_DEFINITION_1080P) parts.add("1080p");
            else if (definition == VideoStore.Video.VideoColumns.ARCHOS_DEFINITION_720P) parts.add("720p");
            else if (definition == VideoStore.Video.VideoColumns.ARCHOS_DEFINITION_SD) parts.add("SD");
        }
        String videoCodec = video.getVideoFormat();
        if (TextUtils.isEmpty(videoCodec)) videoCodec = video.getGuessedVideoFormat();
        if (!TextUtils.isEmpty(videoCodec)) parts.add(videoCodec.toUpperCase(Locale.getDefault()));

        String audioCodec = null;
        String channels = null;
        String audioJson = video.getCalculatedBestAudioFormat();
        if (!TextUtils.isEmpty(audioJson)) {
            try {
                JSONArray tracks = new JSONObject(audioJson).getJSONArray("audiotracks");
                if (tracks.length() > 0) {
                    JSONObject best = tracks.getJSONObject(0);
                    audioCodec = best.optString("format", null);
                    channels = best.optString("channels", null);
                }
            } catch (Exception ignored) { }
        }
        if (TextUtils.isEmpty(audioCodec)) audioCodec = video.getGuessedAudioFormat();
        if (!TextUtils.isEmpty(audioCodec)) parts.add(audioCodec.toUpperCase(Locale.getDefault()));
        String channelLabel = channelLabel(channels);
        if (channelLabel != null) parts.add(channelLabel);
        return TextUtils.join(SEPARATOR, parts);
    }

    private static String channelLabel(String channels) {
        if (TextUtils.isEmpty(channels) || "unknown".equalsIgnoreCase(channels)) return null;
        String c = channels.trim().toLowerCase(Locale.US);
        if (c.startsWith("7")) return "7.1";
        if (c.startsWith("5") || c.startsWith("6")) return "5.1";
        if (c.startsWith("2") || c.startsWith("stereo")) return "Stereo";
        if (c.startsWith("1") || c.startsWith("mono")) return "Mono";
        return channels;
    }
}
