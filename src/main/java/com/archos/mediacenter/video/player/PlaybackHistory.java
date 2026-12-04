package com.archos.mediacenter.video.player;

/**
 * Playback history switch: nothing is remembered while the player shows a video opened from another app.
 * (This is what is left of the removed private mode.)
 */
public class PlaybackHistory {

    private static boolean sExternalSession = false;

    /** Set while the player shows a video opened from another app: nothing of it is remembered. */
    public static void setExternalSession(boolean external) {
        sExternalSession = external;
    }

    /** True when watching must leave no history: a video opened from another app. */
    public static boolean isHistoryOff() {
        return sExternalSession;
    }
}
