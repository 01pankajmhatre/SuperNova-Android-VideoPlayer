package com.archos.mediacenter.video.utils;

import com.archos.mediacenter.video.R;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

import com.archos.mediaprovider.video.VideoStore;
import com.archos.mediascraper.AutoScrapeService;
import com.archos.mediascraper.MediaScraper;

import java.io.File;
import java.util.concurrent.Executors;

/** Settings > Backend: what runs in the background and when. All values live in the default preferences. */
public final class BackendSettings {
    // when the app loads
    public static final String KEY_START_META = "phone_fetch_meta_missing_on_startup";   // same key as the re-scan popup checkbox
    public static final String KEY_START_RESCAN = "backend_start_rescan";
    // during playback
    public static final String KEY_PLAY_PAUSE_META = "backend_play_pause_meta";
    // while browsing
    public static final String KEY_SHOW_POSTERS = "backend_show_posters";
    public static final String KEY_SHOW_BACKDROPS = "backend_show_backdrops";
    // intervals
    public static final String KEY_RESCAN_INTERVAL = "backend_rescan_interval_h";
    public static final String KEY_REFRESH_INTERVAL = "backend_refresh_interval_h";
    // performance
    public static final String KEY_WIFI_ONLY = "backend_wifi_only";
    public static final String KEY_SKIP_LOW_BATTERY = "backend_skip_low_battery";
    public static final String KEY_HOME_ROW_LIMIT = "backend_home_row_limit";
    public static final String KEY_POSTER_QUALITY = "backend_poster_quality";
    public static final String KEY_BACKDROP_QUALITY = "backend_backdrop_quality";
    public static final String KEY_BACKDROP_WIFI = "backend_backdrop_wifi_only";
    public static final String KEY_START_DELAY = "backend_start_delay_s";
    // network
    public static final String KEY_DISABLE_NET_DISCOVERY = "backend_disable_net_discovery";
    public static final String KEY_NET_DISCOVERY_ON_PAGE = "backend_net_discovery_on_page";

    // phone re-scan popup
    public static final String KEY_DISABLE_META = "phone_disable_meta";
    public static final String KEY_PLAY_DIRECT = "phone_play_direct";

    private static final String LAST_RESCAN = "backend_last_rescan";
    private static final String LAST_REFRESH = "backend_last_refresh";
    private static final String PAUSED_FOR_PLAYBACK = "backend_paused_for_playback";

    private BackendSettings() {}

    private static android.content.SharedPreferences p(Context c) {
        return PreferenceManager.getDefaultSharedPreferences(c);
    }

    /** "Disable meta" in the re-scan popup: no metadata is loaded for any video. */
    public static boolean isMetaDisabled(Context c) { return c != null && p(c).getBoolean(KEY_DISABLE_META, false); }

    /** No automatic search for SMB computers / DLNA servers: only the "Discover network sources" button on the Network page. */
    public static boolean isNetworkDiscoveryDisabled(Context c) { return c != null && p(c).getBoolean(KEY_DISABLE_NET_DISCOVERY, false); }

    /** With the automatic discovery disabled: still search on its own while the Network page is open. */
    public static boolean discoverOnNetworkPage(Context c) { return c != null && p(c).getBoolean(KEY_NET_DISCOVERY_ON_PAGE, false); }

    /** "Play videos directly" in the re-scan popup: tapping a video starts it, no detail page. */
    public static boolean playDirectly(Context c) { return c != null && p(c).getBoolean(KEY_PLAY_DIRECT, false); }

    public static void setMetaDisabled(Context c, boolean disabled) {
        Context app = c.getApplicationContext();
        p(app).edit().putBoolean(KEY_DISABLE_META, disabled)
                .putBoolean(AutoScrapeService.KEY_ENABLE_AUTO_SCRAP, !disabled).apply();   // the scraper library follows this key
        if (disabled) {
            app.stopService(new Intent(app, AutoScrapeService.class));
            // existing metadata is erased; the videos show with their file names and thumbnails taken from the videos
            clearAllMeta(app, R.string.backend_disable_meta_done);
        } else {
            refetchMeta(app);   // fetching on again, earlier failures retried
        }
    }

    /** Erases the metadata of every video (the files stay) and the downloaded posters / backdrops / caches. */
    private static void clearAllMeta(final Context app, final int doneMessage) {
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

    /** Metadata turned on again: videos the scraper gave up on earlier get another try. */
    private static void refetchMeta(final Context app) {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                ContentValues values = new ContentValues(2);
                values.put(VideoStore.Video.Media.ARCHOS_MEDIA_SCRAPER_ID, 0);
                values.put(VideoStore.Video.Media.ARCHOS_MEDIA_SCRAPER_TYPE, 0);
                app.getContentResolver().update(VideoStore.Video.Media.EXTERNAL_CONTENT_URI, values,
                        VideoStore.Video.Media.ARCHOS_MEDIA_SCRAPER_ID + "<0", null);
                AutoScrapeService.startService(app);
            } catch (Throwable ignored) { }
            toast(app, R.string.backend_meta_download_again);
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

    public static boolean loadPosters(Context c) { return p(c).getBoolean(KEY_SHOW_POSTERS, true); }
    public static boolean loadBackdrops(Context c) { return p(c).getBoolean(KEY_SHOW_BACKDROPS, true); }

    /** Poster size factor: low 0.6, medium 1, high 1.5. */
    public static float posterScale(Context c) {
        String q = p(c).getString(KEY_POSTER_QUALITY, "medium");
        return "low".equals(q) ? 0.6f : "high".equals(q) ? 1.5f : 1f;
    }

    /** Longest backdrop side in pixels (decoded size cap). */
    public static int backdropMaxSide(Context c) {
        String q = p(c).getString(KEY_BACKDROP_QUALITY, "original");
        return "low".equals(q) ? 1280 : "medium".equals(q) ? 1920 : "high".equals(q) ? 3840 : Integer.MAX_VALUE;
    }

    public static boolean canDownloadBackdrop(Context c) {
        return !p(c).getBoolean(KEY_BACKDROP_WIFI, false) || isUnmetered(c);
    }

    public static boolean isUnmetered(Context c) {
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities caps = cm == null || cm.getActiveNetwork() == null ? null : cm.getNetworkCapabilities(cm.getActiveNetwork());
        return caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
    }

    /** Settings > Backend > Clear image cache. Returns the freed bytes. */
    public static long clearImageCache(Context c) {
        long freed = 0;
        for (java.io.File dir : new java.io.File[]{new java.io.File(c.getCacheDir(), "picasso-cache"),
                new java.io.File(c.getCacheDir(), "image_cache")}) freed += delete(dir);
        return freed;
    }

    private static long delete(java.io.File f) {
        if (f == null || !f.exists()) return 0;
        long n = 0;
        java.io.File[] kids = f.listFiles();
        if (kids != null) for (java.io.File k : kids) n += delete(k);
        else n = f.length();
        if (!f.getName().equals("picasso-cache") && !f.getName().equals("image_cache")) f.delete();
        return n;
    }

    public static int homeRowLimit(Context c) {
        try { return Integer.parseInt(p(c).getString(KEY_HOME_ROW_LIMIT, "40")); } catch (NumberFormatException e) { return 40; }
    }

    private static long hours(Context c, String key) {
        try { return Long.parseLong(p(c).getString(key, "0")); } catch (NumberFormatException e) { return 0; }
    }

    /** Wi-Fi only / low battery rules for work the app starts on its own. */
    public static boolean canRunBackground(Context c) {
        if (p(c).getBoolean(KEY_WIFI_ONLY, false) && !isUnmetered(c)) return false;
        if (p(c).getBoolean(KEY_SKIP_LOW_BATTERY, true)) {
            Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (b != null) {
                int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                boolean charging = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
                if (!charging && level >= 0 && level * 100 / Math.max(1, scale) < 20) return false;
            }
        }
        return true;
    }

    private static Intent scrapeIntent(Context c, boolean onlyMissing) {
        Intent i = new Intent(AutoScrapeService.RESCAN_EVERYTHING, null, c, AutoScrapeService.class);
        i.putExtra(AutoScrapeService.RESCAN_EVERYTHING, true);
        i.putExtra(AutoScrapeService.RESCAN_ONLY_DESC_NOT_FOUND, onlyMissing);
        return i;
    }

    /** Called once per app start. */
    public static void runOnAppStart(final Context c) {
        long delay = 0;
        try { delay = Long.parseLong(p(c).getString(KEY_START_DELAY, "0")); } catch (NumberFormatException ignored) { }
        final Context app = c.getApplicationContext();
        if (delay <= 0) { runNow(app); return; }
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> runNow(app), delay * 1000L);
    }

    private static void runNow(Context c) {
        if (isMetaDisabled(c) || !AutoScrapeService.isEnable(c) || !canRunBackground(c)) return;
        long now = System.currentTimeMillis();
        android.content.SharedPreferences prefs = p(c);
        if (prefs.getBoolean(KEY_START_META, false)) c.startService(scrapeIntent(c, true));
        long rescan = hours(c, KEY_RESCAN_INTERVAL);
        if (prefs.getBoolean(KEY_START_RESCAN, true) && rescan > 0
                && now - prefs.getLong(LAST_RESCAN, 0) >= rescan * 3600_000L) {
            prefs.edit().putLong(LAST_RESCAN, now).apply();
            c.startService(scrapeIntent(c, true));   // missing metadata of new files
        }
        long refresh = hours(c, KEY_REFRESH_INTERVAL);
        if (refresh > 0 && now - prefs.getLong(LAST_REFRESH, 0) >= refresh * 3600_000L) {
            prefs.edit().putLong(LAST_REFRESH, now).apply();
            c.startService(scrapeIntent(c, false));   // refresh everything
        }
    }

    /** Playback starts: stop background metadata work so it does not compete with the player. */
    public static void onPlaybackStart(Context c) {
        if (!p(c).getBoolean(KEY_PLAY_PAUSE_META, true)) return;
        if (LoaderUtilsBridge.scrapeRunning()) {
            p(c).edit().putBoolean(PAUSED_FOR_PLAYBACK, true).apply();
            c.stopService(new Intent(c, AutoScrapeService.class));
        }
    }

    /** Playback ends: resume what was stopped. */
    public static void onPlaybackEnd(Context c) {
        if (!p(c).getBoolean(PAUSED_FOR_PLAYBACK, false)) return;
        p(c).edit().putBoolean(PAUSED_FOR_PLAYBACK, false).apply();
        if (!isMetaDisabled(c) && AutoScrapeService.isEnable(c) && canRunBackground(c)) c.startService(scrapeIntent(c, true));
    }

    private static final class LoaderUtilsBridge {
        static boolean scrapeRunning() {
            return com.archos.mediascraper.AutoScrapeService.getNumberOfFilesRemainingToProcess() > 0;
        }
    }
}
