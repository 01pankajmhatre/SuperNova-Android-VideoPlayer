package com.archos.mediacenter.video.player;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;

import com.archos.mediacenter.video.R;

import java.util.Locale;

/**
 * Video > Adjust: brightness, contrast, saturation, exposure, gamma and HDR to SDR.
 * Right aligned, above the buttons pill. BACK goes to the previous popup.
 */
final class PlayerAdjustPanel {

    private PlayerAdjustPanel() {
    }

    private static String format(int index, float value) {
        switch (index) {
            case VideoAdjust.BRIGHTNESS:
                return String.format(Locale.US, "%+d", Math.round(value));
            case VideoAdjust.EXPOSURE:
                return String.format(Locale.US, "%+.1f EV", value);
            case VideoAdjust.GAMMA:
                return String.format(Locale.US, "%.2f", value);
            default:
                return Math.round(value) + "%";
        }
    }

    /**
     * @param onBack    the previous popup (called after this one is dismissed by Back)
     * @param onDismiss called whenever this popup goes away
     * @param onChanged called after each change (the player puts the shader on / updates the picture)
     */
    static PopupWindow show(final Activity activity, final Runnable onBack, final Runnable onDismiss,
                            final Runnable onChanged) {
        VideoAdjust.load(activity);
        final int seekColor = seekColor(activity);

        PlayerPopup.BackPanel panel = new PlayerPopup.BackPanel(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(PlayerPopup.PANEL_BACKGROUND);
        panel.setPadding(PlayerPopup.dp(activity, 6), PlayerPopup.dp(activity, 6), PlayerPopup.dp(activity, 6), PlayerPopup.dp(activity, 6));

        final PopupWindow popup = new PopupWindow(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        panel.onBack = () -> {
            if (!popup.isShowing()) return;
            popup.dismiss();
            if (onBack != null) onBack.run();
        };

        // header: Back, title, Reset
        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = new TextView(activity);
        back.setText(R.string.mobile_player_back);
        back.setTextColor(Color.WHITE);
        back.setTextSize(14f);
        back.setMinHeight(PlayerPopup.dp(activity, 44));
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setPadding(PlayerPopup.dp(activity, 12), 0, PlayerPopup.dp(activity, 12), 0);
        back.setFocusable(true);
        back.setBackground(PlayerPopup.rowBackground());
        back.setOnClickListener(view -> panel.onBack.run());
        header.addView(back);
        TextView title = new TextView(activity);
        title.setText(R.string.video_adjust);
        title.setTextColor(0xFF9FB3D1);
        title.setTextSize(14f);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView reset = new TextView(activity);
        reset.setText(R.string.video_adjust_reset);
        reset.setTextColor(Color.WHITE);
        reset.setTextSize(14f);
        reset.setMinHeight(PlayerPopup.dp(activity, 44));
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(PlayerPopup.dp(activity, 12), 0, PlayerPopup.dp(activity, 12), 0);
        reset.setFocusable(true);
        reset.setBackground(PlayerPopup.rowBackground());
        header.addView(reset);
        panel.addView(header);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        final SeekBar[] bars = new SeekBar[VideoAdjust.SPECS.length];
        final TextView[] values = new TextView[VideoAdjust.SPECS.length];
        for (int i = 0; i < VideoAdjust.SPECS.length; i++) {
            final int index = i;
            final VideoAdjust.Spec spec = VideoAdjust.SPECS[i];
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(PlayerPopup.dp(activity, 12), PlayerPopup.dp(activity, 4), PlayerPopup.dp(activity, 12), PlayerPopup.dp(activity, 2));

            LinearLayout line = new LinearLayout(activity);
            TextView label = new TextView(activity);
            label.setText(spec.label);
            label.setTextColor(Color.WHITE);
            label.setTextSize(14f);
            line.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView value = new TextView(activity);
            value.setTextColor(0xFFC3CEDD);
            value.setTextSize(14f);
            line.addView(value);
            row.addView(line);

            SeekBar bar = new SeekBar(activity);
            final int steps = Math.round((spec.max - spec.min) / spec.step);
            bar.setMax(steps);
            bar.setKeyProgressIncrement(Math.max(1, steps / 50));
            bar.setProgressTintList(ColorStateList.valueOf(seekColor));
            bar.setThumbTintList(ColorStateList.valueOf(seekColor));
            bar.setFocusable(true);
            bar.setProgress(Math.round((VideoAdjust.get(index) - spec.min) / spec.step));
            value.setText(format(index, VideoAdjust.get(index)));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    float v = spec.min + progress * spec.step;
                    VideoAdjust.set(activity, index, v);
                    value.setText(format(index, VideoAdjust.get(index)));
                    if (onChanged != null) onChanged.run();
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {
                }
            });
            bars[i] = bar;
            values[i] = value;
            row.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            box.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // HDR to SDR
        final SwitchCompat hdr = new SwitchCompat(activity);
        hdr.setText(R.string.video_adjust_hdr_to_sdr);
        hdr.setTextColor(Color.WHITE);
        hdr.setTextSize(14f);
        hdr.setChecked(VideoAdjust.isHdrToSdr());
        hdr.setPadding(PlayerPopup.dp(activity, 12), PlayerPopup.dp(activity, 10), PlayerPopup.dp(activity, 12), PlayerPopup.dp(activity, 10));
        hdr.setBackground(PlayerPopup.rowBackground());
        hdr.setFocusable(true);
        hdr.setOnCheckedChangeListener((button, checked) -> {
            VideoAdjust.setHdrToSdr(activity, checked);
            if (onChanged != null) onChanged.run();
        });
        panel.addView(hdr, 1, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));   // under the header, on top of the sliders

        reset.setOnClickListener(view -> {
            VideoAdjust.reset(activity);
            for (int i = 0; i < bars.length; i++) {
                VideoAdjust.Spec spec = VideoAdjust.SPECS[i];
                bars[i].setProgress(Math.round((spec.def - spec.min) / spec.step));
                values[i].setText(format(i, spec.def));
            }
            hdr.setChecked(false);
            if (onChanged != null) onChanged.run();
        });

        final int bottomOffset = PlayerPopup.abovePillOffset(activity);   // bottom centre, above the buttons pill
        int screenHeight = activity.getResources().getDisplayMetrics().heightPixels;
        int maxHeight = Math.max(PlayerPopup.dp(activity, 96), Math.min((int) (screenHeight * 0.7f),
                screenHeight - bottomOffset - PlayerPopup.dp(activity, 24) - PlayerPopup.dp(activity, 104)));
        PlayerPopup.MaxHeightScroll scroll = new PlayerPopup.MaxHeightScroll(activity, maxHeight);
        scroll.addView(box);
        panel.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int width = Math.min(activity.getResources().getDisplayMetrics().widthPixels - PlayerPopup.dp(activity, 32), PlayerPopup.dp(activity, 340));
        popup.setContentView(panel);
        popup.setWidth(width);
        popup.setFocusable(true);
        popup.setOutsideTouchable(true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOnDismissListener(() -> {
            if (onDismiss != null) onDismiss.run();
        });
        popup.showAtLocation(activity.getWindow().getDecorView(), Gravity.BOTTOM | Gravity.END, PlayerPopup.dp(activity, 12), bottomOffset);   // right aligned
        bars[0].post(bars[0]::requestFocus);
        return popup;
    }

    private static int seekColor(Activity activity) {
        try {
            return Color.parseColor(androidx.preference.PreferenceManager.getDefaultSharedPreferences(activity)
                    .getString(PlayerController.PREF_YTUI_SEEK_COLOR, "#2B2BE0"));
        } catch (IllegalArgumentException e) {
            return Color.parseColor("#2B2BE0");
        }
    }
}
