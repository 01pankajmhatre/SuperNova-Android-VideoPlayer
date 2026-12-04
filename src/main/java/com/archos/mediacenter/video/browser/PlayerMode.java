package com.archos.mediacenter.video.browser;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

import com.archos.mediacenter.video.R;
import com.archos.mediacenter.video.player.PlayerController;
import com.archos.mediaprovider.video.VideoStore;
import com.archos.mediascraper.AutoScrapeService;
import com.archos.mediascraper.MediaScraper;

import java.io.File;
import java.util.concurrent.Executors;

/**
 * Settings > Player Mode. "standard" is the Compact mode. "simple" (Simple compact) has no metadata at all: nothing is
 * fetched, everything fetched before is erased and the files show with their file names. Switching back to Compact
 * turns the fetching on again and downloads the metadata again.
 */
public final class PlayerMode {
    public static final String SIMPLE = "simple";

    private PlayerMode() { }

    public static boolean isSimple(Context context) {
        return context != null && SIMPLE.equals(PreferenceManager.getDefaultSharedPreferences(context)
                .getString(PlayerController.PREF_PLAYER_UI, "standard"));
    }

    /** True when no metadata is used: Simple compact mode or Settings > Backend > Disable metadata. */
    public static boolean noMeta(Context context) {
        return isSimple(context) || com.archos.mediacenter.video.utils.BackendSettings.isMetaDisabled(context);
    }

    /** Called once the mode was switched to Simple compact. */
    public static void enterSimple(Context context) {
        final Context app = context.getApplicationContext();
        PreferenceManager.getDefaultSharedPreferences(app).edit()
                .putBoolean(AutoScrapeService.KEY_ENABLE_AUTO_SCRAP, false).apply();
        clearAllMeta(app, R.string.player_mode_simple_done);
    }

    /** Erases the metadata of every video (the files stay) and the downloaded posters / backdrops / caches. */
    public static void clearAllMeta(final Context app, final int doneMessage) {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                // every video is "not scraped" again: the library removes the scraper data of the videos itself
                ContentValues values = new ContentValues(2);
                values.put(VideoStore.Video.Media.ARCHOS_MEDIA_SCRAPER_ID, 0);
                values.put(VideoStore.Video.Media.ARCHOS_MEDIA_SCRAPER_TYPE, 0);
                app.getContentResolver().update(VideoStore.Video.Media.EXTERNAL_CONTENT_URI, values, null, null);
                // downloaded posters, backdrops and caches
                deleteContent(MediaScraper.getPosterDirectory(app));
                deleteContent(MediaScraper.getBackdropDirectory(app));
                deleteContent(MediaScraper.getImageCacheDirectory(app));
                deleteContent(MediaScraper.getBackdropCacheDirectory(app));
                deleteContent(MediaScraper.getXmlCacheDirectory(app));
            } catch (Throwable ignored) { }
            toast(app, doneMessage);
        });
    }

    /** Called when the mode is switched back to Compact. */
    public static void leaveSimple(Context context) {
        final Context app = context.getApplicationContext();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(app);
        if (com.archos.mediacenter.video.utils.BackendSettings.isMetaDisabled(app)) { toast(app, R.string.player_mode_compact_done); return; }
        prefs.edit().putBoolean(AutoScrapeService.KEY_ENABLE_AUTO_SCRAP, true).apply();
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                // videos the scraper gave up on earlier get another try
                ContentValues values = new ContentValues(2);
                values.put(VideoStore.Video.Media.ARCHOS_MEDIA_SCRAPER_ID, 0);
                values.put(VideoStore.Video.Media.ARCHOS_MEDIA_SCRAPER_TYPE, 0);
                app.getContentResolver().update(VideoStore.Video.Media.EXTERNAL_CONTENT_URI, values,
                        VideoStore.Video.Media.ARCHOS_MEDIA_SCRAPER_ID + "<0", null);
                AutoScrapeService.startService(app);
            } catch (Throwable ignored) { }
            toast(app, R.string.player_mode_compact_done);
        });
    }

    private static void deleteContent(File directory) {
        File[] files = directory == null ? null : directory.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.isDirectory()) deleteContent(file);
            file.delete();
        }
    }

    private static void toast(Context context, int message) {
        new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(context, message, Toast.LENGTH_LONG).show());
    }
}
