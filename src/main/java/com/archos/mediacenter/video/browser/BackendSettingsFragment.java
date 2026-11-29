package com.archos.mediacenter.video.browser;

import android.os.Bundle;

import androidx.preference.CheckBoxPreference;
import androidx.preference.ListPreference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;

import com.archos.mediacenter.video.R;
import com.archos.mediacenter.video.utils.BackendSettings;

/** Settings > Backend: background services, metadata types, intervals and performance. */
public class BackendSettingsFragment extends PreferenceFragmentCompat {
    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(requireContext());
        setPreferenceScreen(screen);

        PreferenceCategory start = category(screen, R.string.backend_cat_start);
        check(start, BackendSettings.KEY_START_META, R.string.backend_start_meta, R.string.backend_start_meta_sum, false);
        check(start, BackendSettings.KEY_START_RESCAN, R.string.backend_start_rescan, R.string.backend_start_rescan_sum, true);

        list(start, BackendSettings.KEY_START_DELAY, R.string.backend_start_delay, R.array.backend_delay_labels, R.array.backend_delay_values, "0");

        PreferenceCategory play = category(screen, R.string.backend_cat_playback);
        check(play, BackendSettings.KEY_PLAY_PAUSE_META, R.string.backend_play_pause, R.string.backend_play_pause_sum, true);

        PreferenceCategory browse = category(screen, R.string.backend_cat_browse);
        check(browse, com.archos.mediascraper.AutoScrapeService.KEY_ENABLE_AUTO_SCRAP, R.string.backend_browse_auto, R.string.backend_browse_auto_sum, true);

        PreferenceCategory meta = category(screen, R.string.backend_cat_meta);
        check(meta, BackendSettings.KEY_SHOW_POSTERS, R.string.backend_meta_posters, R.string.backend_meta_posters_sum, true);
        check(meta, BackendSettings.KEY_SHOW_BACKDROPS, R.string.backend_meta_backdrops, R.string.backend_meta_backdrops_sum, true);

        list(meta, BackendSettings.KEY_POSTER_QUALITY, R.string.backend_poster_quality, R.array.backend_quality3_labels, R.array.backend_quality3_values, "medium");
        list(meta, BackendSettings.KEY_BACKDROP_QUALITY, R.string.backend_backdrop_quality, R.array.backend_quality4_labels, R.array.backend_quality4_values, "original");
        check(meta, BackendSettings.KEY_BACKDROP_WIFI, R.string.backend_backdrop_wifi, R.string.backend_backdrop_wifi_sum, false);

        PreferenceCategory interval = category(screen, R.string.backend_cat_interval);
        list(interval, BackendSettings.KEY_RESCAN_INTERVAL, R.string.backend_rescan_interval, R.array.backend_rescan_labels, R.array.backend_rescan_values, "0");
        list(interval, BackendSettings.KEY_REFRESH_INTERVAL, R.string.backend_refresh_interval, R.array.backend_refresh_labels, R.array.backend_refresh_values, "0");

        PreferenceCategory perf = category(screen, R.string.backend_cat_perf);
        check(perf, BackendSettings.KEY_WIFI_ONLY, R.string.backend_wifi_only, R.string.backend_wifi_only_sum, false);
        check(perf, BackendSettings.KEY_SKIP_LOW_BATTERY, R.string.backend_low_battery, R.string.backend_low_battery_sum, true);
        list(perf, BackendSettings.KEY_HOME_ROW_LIMIT, R.string.backend_row_limit, R.array.backend_row_limit_labels, R.array.backend_row_limit_values, "40");
        addCacheAction(perf);
    }

    private void addCacheAction(PreferenceCategory cat) {
        androidx.preference.Preference p = new androidx.preference.Preference(requireContext());
        p.setTitle(R.string.backend_clear_cache);
        p.setSummary(R.string.backend_clear_cache_sum);
        p.setOnPreferenceClickListener(pref -> {
            long freed = BackendSettings.clearImageCache(requireContext());
            android.widget.Toast.makeText(requireContext(), getString(R.string.backend_cache_cleared, freed / 1024 / 1024), android.widget.Toast.LENGTH_SHORT).show();
            return true;
        });
        cat.addPreference(p);
    }

    private PreferenceCategory category(PreferenceScreen screen, int title) {
        PreferenceCategory c = new PreferenceCategory(requireContext());
        c.setTitle(title);
        screen.addPreference(c);
        return c;
    }

    private void check(PreferenceCategory cat, String key, int title, int summary, boolean def) {
        CheckBoxPreference p = new CheckBoxPreference(requireContext());
        p.setKey(key);
        p.setTitle(title);
        p.setSummary(summary);
        p.setDefaultValue(def);
        cat.addPreference(p);
    }

    private void list(PreferenceCategory cat, String key, int title, int labels, int values, String def) {
        ListPreference p = new ListPreference(requireContext());
        p.setKey(key);
        p.setTitle(title);
        p.setEntries(labels);
        p.setEntryValues(values);
        p.setDefaultValue(def);
        p.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        cat.addPreference(p);
    }
}
