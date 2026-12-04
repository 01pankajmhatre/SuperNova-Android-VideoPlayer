package com.archos.mediacenter.video.player;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

/** Picture adjustments of the player (Video > Adjust). The values are in the units shown to the user. */
public final class VideoAdjust {

    public static final class Spec {
        public final String key;
        public final float min, max, step, def;
        public final int label;

        Spec(String key, int label, float min, float max, float step, float def) {
            this.key = key;
            this.label = label;
            this.min = min;
            this.max = max;
            this.step = step;
            this.def = def;
        }
    }

    public static final int BRIGHTNESS = 0, CONTRAST = 1, SATURATION = 2, EXPOSURE = 3, GAMMA = 4;

    public static final Spec[] SPECS = {
            new Spec("video_adjust_brightness", com.archos.mediacenter.video.R.string.video_adjust_brightness, -50f, 50f, 1f, 0f),
            new Spec("video_adjust_contrast", com.archos.mediacenter.video.R.string.video_adjust_contrast, 50f, 150f, 1f, 100f),
            new Spec("video_adjust_saturation", com.archos.mediacenter.video.R.string.video_adjust_saturation, 0f, 200f, 1f, 100f),
            new Spec("video_adjust_exposure", com.archos.mediacenter.video.R.string.video_adjust_exposure, -2f, 2f, 0.1f, 0f),
            new Spec("video_adjust_gamma", com.archos.mediacenter.video.R.string.video_adjust_gamma, 0.5f, 2f, 0.01f, 1f),
    };
    private static final String KEY_HDR_TO_SDR = "video_adjust_hdr_to_sdr";

    private static final float[] sValues = new float[SPECS.length];
    private static volatile boolean sHdrToSdr;
    private static boolean sLoaded;

    static {
        for (int i = 0; i < SPECS.length; i++) sValues[i] = SPECS[i].def;
    }

    private VideoAdjust() {
    }

    public static synchronized void load(Context context) {
        if (sLoaded) return;
        sLoaded = true;
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        for (int i = 0; i < SPECS.length; i++) sValues[i] = prefs.getFloat(SPECS[i].key, SPECS[i].def);
        sHdrToSdr = prefs.getBoolean(KEY_HDR_TO_SDR, false);
    }

    private static void save(Context context) {
        SharedPreferences.Editor editor = PreferenceManager.getDefaultSharedPreferences(context).edit();
        for (int i = 0; i < SPECS.length; i++) editor.putFloat(SPECS[i].key, sValues[i]);
        editor.putBoolean(KEY_HDR_TO_SDR, sHdrToSdr).apply();
    }

    public static float get(int index) {
        return sValues[index];
    }

    public static void set(Context context, int index, float value) {
        Spec spec = SPECS[index];
        sValues[index] = Math.max(spec.min, Math.min(spec.max, value));
        save(context);
    }

    public static boolean isHdrToSdr() {
        return sHdrToSdr;
    }

    public static void setHdrToSdr(Context context, boolean on) {
        sHdrToSdr = on;
        save(context);
    }

    public static void reset(Context context) {
        for (int i = 0; i < SPECS.length; i++) sValues[i] = SPECS[i].def;
        sHdrToSdr = false;
        save(context);
    }

    /** True when something differs from the untouched picture (then the player draws through the shader). */
    public static boolean isActive() {
        if (sHdrToSdr) return true;
        for (int i = 0; i < SPECS.length; i++) {
            if (Math.abs(sValues[i] - SPECS[i].def) > 0.0001f) return true;
        }
        return false;
    }
}
