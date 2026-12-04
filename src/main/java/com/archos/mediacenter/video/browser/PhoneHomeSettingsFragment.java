package com.archos.mediacenter.video.browser;

import android.os.Bundle;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.preference.SeekBarPreference;
import androidx.preference.SwitchPreferenceCompat;

import com.archos.mediacenter.video.R;
import com.archos.mediacenter.video.utils.AppUpdater;
import com.archos.mediacenter.video.player.PlayerBrightnessManager;
import com.archos.mediacenter.video.player.PlayerController;

public class PhoneHomeSettingsFragment extends PreferenceFragmentCompat {
    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        // null when shown in the player's side panel (no home screen behind it): home-only actions are left out then
        final MainActivity activity = requireActivity() instanceof MainActivity ? (MainActivity) requireActivity() : null;
        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(requireContext());
        setPreferenceScreen(screen);

        // Preferences (app settings) live inside Settings
        if (activity != null) {
            androidx.preference.Preference prefs = new androidx.preference.Preference(requireContext());
            prefs.setTitle(R.string.preferences);
            prefs.setOnPreferenceClickListener(p -> { activity.startPreference(); return true; });
            screen.addPreference(prefs);
        }

        if (activity != null) {
            androidx.preference.Preference backend = new androidx.preference.Preference(requireContext());
            backend.setTitle(R.string.backend_title);
            backend.setSummary(R.string.backend_title_sum);
            backend.setOnPreferenceClickListener(p -> { activity.showBackendSettings(); return true; });
            screen.addPreference(backend);
        }

        PreferenceCategory decoder = addCategory(screen, R.string.decoder_category);
        ListPreference engine = new ListPreference(requireContext());
        engine.setKey(com.archos.mediacenter.video.player.Player.PREF_PLAYBACK_ENGINE);
        engine.setTitle(R.string.decoder_engine);
        engine.setEntries(new CharSequence[]{getText(R.string.decoder_avos), getText(R.string.decoder_android)});
        engine.setEntryValues(new String[]{com.archos.mediacenter.video.player.Player.ENGINE_AVOS,
                com.archos.mediacenter.video.player.Player.ENGINE_ANDROID});
        engine.setDefaultValue(com.archos.mediacenter.video.player.Player.ENGINE_AVOS);
        engine.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        decoder.addPreference(engine);
        if ("hybrid".equals(engine.getValue())) {
            engine.setValue(com.archos.mediacenter.video.player.Player.ENGINE_AVOS);
        }

        androidx.preference.CheckBoxPreference fallback = new androidx.preference.CheckBoxPreference(requireContext());
        fallback.setKey(com.archos.mediacenter.video.player.Player.PREF_ENGINE_FALLBACK);
        fallback.setTitle(R.string.decoder_enable_fallback);
        fallback.setDefaultValue(true);
        decoder.addPreference(fallback);

        PreferenceCategory appearance = addCategory(screen, R.string.phone_settings_appearance);
        addAction(appearance, R.string.home_background_theme, activity == null ? null : () -> activity.showHomeColorPicker(false));
        addAction(appearance, R.string.home_card_color, activity == null ? null : () -> activity.showHomeColorPicker(true));
        addAction(appearance, R.string.phone_details_style, activity == null ? null : activity::showDetailsStylePicker);

        final Preference[] sourcesView = new Preference[1];
        sourcesView[0] = addAction(appearance, R.string.phone_sources_view, activity == null ? null
                : () -> activity.showSourcesViewPicker(() -> sourcesView[0].setSummary(sourcesViewLabel())));
        if (sourcesView[0] != null) sourcesView[0].setSummary(sourcesViewLabel());

        addAction(appearance, R.string.phone_home_rows, activity == null ? null : activity::showHomeRowsPicker);

        PreferenceCategory playback = addCategory(screen, R.string.phone_settings_playback);
        // Seek bar color (Compact playback UI)
        ListPreference ytSeekColor = new ListPreference(requireContext());
        ytSeekColor.setKey(PlayerController.PREF_YTUI_SEEK_COLOR);
        ytSeekColor.setTitle(R.string.phone_ytui_seek_color);
        ytSeekColor.setEntries(R.array.phone_ytui_seek_color_entries);
        ytSeekColor.setEntryValues(R.array.phone_ytui_seek_color_values);
        ytSeekColor.setDefaultValue("#2B2BE0");
        ytSeekColor.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        playback.addPreference(ytSeekColor);

        SwitchPreferenceCompat swipeSeek = new SwitchPreferenceCompat(requireContext());
        swipeSeek.setKey(PlayerController.PREF_GESTURE_SWIPE_SEEK);
        swipeSeek.setTitle(R.string.phone_gesture_swipe_seek);
        swipeSeek.setSummary(R.string.phone_gesture_swipe_seek_summary);
        swipeSeek.setDefaultValue(true);
        playback.addPreference(swipeSeek);

        SwitchPreferenceCompat doubleTap = new SwitchPreferenceCompat(requireContext());
        doubleTap.setKey(PlayerController.PREF_STANDARD_TAP_ZONES);
        doubleTap.setTitle(R.string.phone_standard_tap_zones);
        doubleTap.setSummary(R.string.phone_standard_tap_zones_summary);
        doubleTap.setDefaultValue(true);
        playback.addPreference(doubleTap);
        SwitchPreferenceCompat buttonPill = new SwitchPreferenceCompat(requireContext());
        buttonPill.setKey(PlayerController.PREF_BUTTON_PILL);
        buttonPill.setTitle(R.string.phone_button_pill);
        buttonPill.setSummary(R.string.phone_button_pill_summary);
        buttonPill.setDefaultValue(true);
        playback.addPreference(buttonPill);

        // the buttons pill (swipe up / UP on the remote) has the other buttons: the control area can keep only playback
        final SwitchPreferenceCompat hideExtraButtons = new SwitchPreferenceCompat(requireContext());
        hideExtraButtons.setKey(PlayerController.PREF_HIDE_EXTRA_BUTTONS);
        hideExtraButtons.setTitle(R.string.phone_hide_extra_buttons);
        hideExtraButtons.setSummary(R.string.phone_hide_extra_buttons_summary);
        hideExtraButtons.setDefaultValue(false);
        playback.addPreference(hideExtraButtons);

        // hides the whole button bar (playback buttons too); only possible while the pill is on
        final SwitchPreferenceCompat hideButtonBar = new SwitchPreferenceCompat(requireContext());
        hideButtonBar.setKey(PlayerController.PREF_HIDE_BUTTON_BAR);
        hideButtonBar.setTitle(R.string.phone_hide_button_bar);
        hideButtonBar.setSummary(R.string.phone_hide_button_bar_summary);
        hideButtonBar.setDefaultValue(false);
        playback.addPreference(hideButtonBar);

        final android.content.SharedPreferences saved =
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(requireContext());
        // settings saved before the single "Title position" setting (title on top / center switches) are converted once
        if (!saved.contains(PlayerController.PREF_MINI_TITLE_POSITION)) {
            saved.edit().putString(PlayerController.PREF_MINI_TITLE_POSITION,
                    PlayerController.getMiniTitlePosition(saved)).apply();
        }
        // the former "Hide title row" switch is now an entry of the Title position list
        if (saved.getBoolean(PlayerController.PREF_HIDE_TITLE_ROW, false)
                && !PlayerController.MINI_TITLE_HIDDEN.equals(PlayerController.getMiniTitlePosition(saved))) {
            saved.edit().putString(PlayerController.PREF_MINI_TITLE_POSITION, PlayerController.MINI_TITLE_HIDDEN).apply();
        }
        final Preference titlePosition = new Preference(requireContext());
        titlePosition.setTitle(R.string.phone_mini_title_position);
        titlePosition.setSummary(titlePositionLabel(saved));
        titlePosition.setOnPreferenceClickListener(p -> {
            showTitlePositionPopup(saved, titlePosition);
            return true;
        });
        playback.addPreference(titlePosition);

        androidx.preference.ListPreference sidePill = new androidx.preference.ListPreference(requireContext());
        sidePill.setKey(PlayerController.PREF_SIDE_PILL);
        sidePill.setTitle(R.string.phone_side_pill);
        sidePill.setSummary(R.string.phone_side_pill_summary);
        sidePill.setDialogTitle(R.string.phone_side_pill);
        sidePill.setEntries(new CharSequence[]{getString(R.string.phone_side_pill_off),
                getString(R.string.phone_side_pill_top_left), getString(R.string.phone_side_pill_top_right)});
        sidePill.setEntryValues(new CharSequence[]{PlayerController.SIDE_PILL_OFF,
                PlayerController.SIDE_PILL_TOP_LEFT, PlayerController.SIDE_PILL_TOP_RIGHT});
        sidePill.setDefaultValue(PlayerController.SIDE_PILL_OFF);
        sidePill.setSummaryProvider(androidx.preference.ListPreference.SimpleSummaryProvider.getInstance());
        playback.addPreference(sidePill);

        // Settings that do not apply right now are greyed out, never hidden.
        final boolean[] state = {
                saved.getBoolean(PlayerController.PREF_BUTTON_PILL, true),
                saved.getBoolean(PlayerController.PREF_HIDE_EXTRA_BUTTONS, false),
                saved.getBoolean(PlayerController.PREF_HIDE_BUTTON_BAR, false)};
        final Runnable updateStates = () -> {
            hideExtraButtons.setEnabled(state[0]);
            hideButtonBar.setEnabled(state[0]);
        };
        updateStates.run();
        final androidx.preference.Preference[] prefs = {buttonPill, hideExtraButtons, hideButtonBar};
        for (int i = 0; i < prefs.length; i++) {
            final int index = i;
            prefs[i].setOnPreferenceChangeListener((preference, value) -> {
                state[index] = Boolean.TRUE.equals(value);
                updateStates.run();
                return true;
            });
        }

        addAction(playback, R.string.phone_poster_tap, activity == null ? null : activity::showPosterTapPicker);

        SwitchPreferenceCompat rememberBrightness = new SwitchPreferenceCompat(requireContext());
        rememberBrightness.setKey(PlayerBrightnessManager.PREF_REMEMBER_BRIGHTNESS);
        rememberBrightness.setTitle(R.string.phone_remember_brightness);
        rememberBrightness.setSummary(R.string.phone_remember_brightness_summary);
        rememberBrightness.setDefaultValue(true);
        playback.addPreference(rememberBrightness);

        PreferenceCategory updates = addCategory(screen, R.string.phone_settings_updates);
        Preference check = new Preference(requireContext());
        check.setTitle(R.string.update_check_latest);
        check.setSummary(R.string.update_check_latest_summary);
        check.setOnPreferenceClickListener(item -> {
            AppUpdater.checkLatestVersion(requireActivity());
            return true;
        });
        updates.addPreference(check);
        androidx.preference.EditTextPreference updateUrl = new androidx.preference.EditTextPreference(requireContext());
        updateUrl.setKey(AppUpdater.PREF_UPDATE_URL);
        updateUrl.setTitle(R.string.update_url_title);
        updateUrl.setDialogMessage(R.string.update_url_dialog);
        updateUrl.setDefaultValue(AppUpdater.DEFAULT_UPDATE_URL);
        updateUrl.setSummaryProvider(pref -> AppUpdater.getConfiguredUrl(requireContext()));
        updates.addPreference(updateUrl);
    }

    @Override
    public void onResume() {
        super.onResume();
        AppUpdater.onResume(requireActivity());   // back from the installer: delete the downloaded APK
    }

    private void addSkipDuration(PreferenceCategory category, String key, int title) {
        String[] values = {"5", "10", "15", "20", "30", "60"};
        CharSequence[] labels = new CharSequence[values.length];
        for (int i = 0; i < values.length; i++) {
            labels[i] = getString(R.string.phone_skip_duration_seconds, Integer.parseInt(values[i]));
        }
        ListPreference duration = new ListPreference(requireContext());
        duration.setKey(key);
        duration.setTitle(title);
        duration.setEntries(labels);
        duration.setEntryValues(values);
        duration.setDefaultValue(PlayerController.DEFAULT_COMPACT_SKIP_SECONDS);
        duration.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
        category.addPreference(duration);
    }

    // Title position popup: where the title sits, and for the positions that allow it, the buttons in the title row.
    private static final int TP_ABOVE = 0, TP_ABOVE_BUTTONS = 1, TP_LEFT = 2, TP_LEFT_BUTTONS = 3, TP_CENTER = 4, TP_HIDDEN = 5;

    private int titlePositionIndex(android.content.SharedPreferences saved) {
        String position = PlayerController.getMiniTitlePosition(saved);
        boolean buttons = saved.getBoolean(PlayerController.PREF_TITLE_ROW_BUTTONS, false)
                && PlayerController.titleRowAllowsButtons(position);
        if (PlayerController.MINI_TITLE_HIDDEN.equals(position)) return TP_HIDDEN;
        if (PlayerController.MINI_TITLE_TOP_CENTER.equals(position)) return TP_CENTER;
        if (PlayerController.MINI_TITLE_TOP_LEFT.equals(position)) return buttons ? TP_LEFT_BUTTONS : TP_LEFT;
        return buttons ? TP_ABOVE_BUTTONS : TP_ABOVE;
    }

    private CharSequence[] titlePositionLabels() {
        return new CharSequence[]{getString(R.string.phone_mini_title_position_above_seekbar),
                getString(R.string.phone_mini_title_position_above_seekbar_buttons),
                getString(R.string.phone_mini_title_position_top_left),
                getString(R.string.phone_mini_title_position_top_left_buttons),
                getString(R.string.phone_mini_title_position_top_center),
                getString(R.string.phone_hide_title_row)};
    }

    private CharSequence titlePositionLabel(android.content.SharedPreferences saved) {
        return titlePositionLabels()[titlePositionIndex(saved)];
    }

    private void showTitlePositionPopup(final android.content.SharedPreferences saved, final Preference preference) {
        // the buttons pill with "hide extra buttons" keeps the extra buttons in the pill only: no buttons in the title row then
        final boolean buttonsPossible = !(saved.getBoolean(PlayerController.PREF_BUTTON_PILL, true)
                && saved.getBoolean(PlayerController.PREF_HIDE_EXTRA_BUTTONS, false));
        final CharSequence[] all = titlePositionLabels();
        final java.util.ArrayList<Integer> indexes = new java.util.ArrayList<>();
        for (int i = 0; i < all.length; i++) {
            if (!buttonsPossible && (i == TP_ABOVE_BUTTONS || i == TP_LEFT_BUTTONS)) continue;
            indexes.add(i);
        }
        CharSequence[] labels = new CharSequence[indexes.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = all[indexes.get(i)];
        int current = titlePositionIndex(saved);
        if (!buttonsPossible) {
            if (current == TP_ABOVE_BUTTONS) current = TP_ABOVE;
            if (current == TP_LEFT_BUTTONS) current = TP_LEFT;
        }
        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.phone_mini_title_position)
                .setSingleChoiceItems(labels, indexes.indexOf(current), (dialog, which) -> {
                    int choice = indexes.get(which);
                    String position;
                    boolean buttons = false;
                    switch (choice) {
                        case TP_ABOVE_BUTTONS: position = PlayerController.MINI_TITLE_ABOVE_SEEKBAR; buttons = true; break;
                        case TP_LEFT: position = PlayerController.MINI_TITLE_TOP_LEFT; break;
                        case TP_LEFT_BUTTONS: position = PlayerController.MINI_TITLE_TOP_LEFT; buttons = true; break;
                        case TP_CENTER: position = PlayerController.MINI_TITLE_TOP_CENTER; break;
                        case TP_HIDDEN: position = PlayerController.MINI_TITLE_HIDDEN; break;
                        default: position = PlayerController.MINI_TITLE_ABOVE_SEEKBAR;
                    }
                    saved.edit().putString(PlayerController.PREF_MINI_TITLE_POSITION, position)
                            .putBoolean(PlayerController.PREF_TITLE_ROW_BUTTONS, buttons)
                            .putBoolean(PlayerController.PREF_HIDE_TITLE_ROW, PlayerController.MINI_TITLE_HIDDEN.equals(position))
                            .apply();
                    preference.setSummary(titlePositionLabels()[choice]);
                    dialog.dismiss();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private PreferenceCategory addCategory(PreferenceScreen screen, int title) {
        PreferenceCategory category = new PreferenceCategory(requireContext());
        category.setTitle(title);
        screen.addPreference(category);
        return category;
    }

    private String sourcesViewLabel() {
        android.content.SharedPreferences prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(requireContext());
        return getString(prefs.getBoolean(BrowserCategory.SOURCES_LIST, false) ? R.string.phone_sources_view_list
                : prefs.getBoolean(BrowserCategory.SOURCES_GRID, false) ? R.string.phone_sources_view_grid
                : R.string.phone_sources_view_cards);
    }

    private Preference addAction(PreferenceCategory category, int title, Runnable action) {
        if (action == null) return null;   // not available in the player side panel
        Preference preference = new Preference(requireContext());
        preference.setTitle(title);
        preference.setOnPreferenceClickListener(item -> {
            action.run();
            return true;
        });
        category.addPreference(preference);
        return preference;
    }
}
