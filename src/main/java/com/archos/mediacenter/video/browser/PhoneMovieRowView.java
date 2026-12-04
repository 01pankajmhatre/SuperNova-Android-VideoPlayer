package com.archos.mediacenter.video.browser;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.TransitionDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import androidx.preference.PreferenceManager;
import java.util.List;
import java.util.function.Consumer;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.archos.mediacenter.video.R;
import com.archos.mediacenter.video.browser.adapters.object.Base;
import com.archos.mediacenter.video.browser.adapters.object.Movie;
import com.archos.mediacenter.video.browser.adapters.object.Tvshow;
import com.archos.mediacenter.video.browser.adapters.object.Video;
import com.squareup.picasso.Picasso;
import com.squareup.picasso.Target;

import java.util.Locale;

/**
 * Movies "row view": a horizontal row of posters on top, the selected movie's details below,
 * and the selected movie's backdrop as the page background.
 */
public final class PhoneMovieRowView extends FrameLayout {

    /** One button below the details, or one line of the episode list. */
    public static final class Action {
        public final String label;
        public final String detail;
        public final boolean header;
        public final boolean watched;
        public final Consumer<View> run;
        public Action(String label, Consumer<View> run) {
            this(label, null, false, false, run);
        }
        public Action(String label, String detail, boolean header, boolean watched, Consumer<View> run) {
            this.label = label;
            this.detail = detail;
            this.header = header;
            this.watched = watched;
            this.run = run;
        }
        public static Action header(String label) {
            return new Action(label, null, true, false, null);
        }
    }

    public interface EpisodesCallback {
        /** primary: buttons added first (e.g. "Play S01E02"); rows: the episode list (season headers allowed). */
        void done(List<Action> primary, List<Action> rows);
    }

    public interface Host {
        int getCount();
        Base getItem(int position);
        List<Action> getActions(int position);
        /** TV shows only: loads the episodes off the UI thread, then calls back on the UI thread. */
        default void loadEpisodes(int position, EpisodesCallback callback) { }
    }

    private static final int ACCENT = 0xFFE02B33;
    private static final int DARK_PILL = 0xFF2A2A2E;

    private final Host mHost;
    private final float mDensity;
    private final ImageView mBackdrop;
    private final RecyclerView mRow;
    private final LinearLayoutManager mLayoutManager;
    private final TextView mTitle, mPlot;
    private final LinearLayout mButtons, mEpisodes;
    private List<Action> mPrimary;
    private int mToken;
    private final SwipeFrame mSwipe;
    private final TextView mRating, mYear, mDuration;
    private final int mPosterW, mPosterH;

    private int mSelected = -1;
    private int mCount = 0;
    private Uri mBackdropUri;

    private final Target mBackdropTarget = new Target() {
        @Override public void onBitmapLoaded(Bitmap bitmap, Picasso.LoadedFrom from) {
            final Drawable old = mBackdrop.getDrawable();
            final BitmapDrawable next = new BitmapDrawable(getResources(), bitmap);
            if (old != null) {
                final TransitionDrawable td = new TransitionDrawable(new Drawable[]{old, next});
                mBackdrop.setImageDrawable(td);
                td.startTransition(300);
            } else {
                mBackdrop.setImageDrawable(next);
            }
        }
        @Override public void onBitmapFailed(Exception e, Drawable errorDrawable) { }
        @Override public void onPrepareLoad(Drawable placeHolderDrawable) { }
    };

    public PhoneMovieRowView(Context context, Host host) {
        super(context);
        mHost = host;
        mDensity = context.getResources().getDisplayMetrics().density;
        mPosterW = dp(112);
        mPosterH = dp(168);
        setBackgroundColor(Color.BLACK);

        mBackdrop = new ImageView(context);
        mBackdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(mBackdrop, new LayoutParams(-1, -1));

        final View scrim = new View(context);
        final GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x99000000, 0xCC000000, 0xF2000000});
        scrim.setBackground(g);
        addView(scrim, new LayoutParams(-1, -1));

        final ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(-1, -1));

        final LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ViewGroup.LayoutParams(-1, -2));

        // posters row
        mRow = new RecyclerView(context);
        mLayoutManager = new LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false);
        mRow.setLayoutManager(mLayoutManager);
        mRow.setClipToPadding(false);
        mRow.setClipChildren(false);
        mRow.setOverScrollMode(OVER_SCROLL_NEVER);
        mRow.setAdapter(new RowAdapter());
        mRow.setPadding(dp(12), 0, dp(12), 0);   // left aligned
        final LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, mPosterH + dp(36));
        rowLp.topMargin = dp(12);
        content.addView(mRow, rowLp);

        // details (swipe left / right here to change movie)
        mSwipe = new SwipeFrame(context);
        content.addView(mSwipe, new LinearLayout.LayoutParams(-1, -2));
        final LinearLayout details = new LinearLayout(context);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(dp(20), dp(16), dp(20), dp(24));
        mSwipe.addView(details, new FrameLayout.LayoutParams(-1, -2));

        final LinearLayout chips = new LinearLayout(context);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER_VERTICAL);
        mRating = chip(ACCENT, Color.WHITE);
        mYear = chip(Color.WHITE, Color.BLACK);
        mDuration = chip(DARK_PILL, Color.WHITE);
        chips.addView(mRating);
        chips.addView(mYear);
        chips.addView(mDuration);
        details.addView(chips, new LinearLayout.LayoutParams(-2, -2));

        mTitle = new TextView(context);
        mTitle.setTextColor(Color.WHITE);
        mTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        mTitle.setTypeface(Typeface.DEFAULT_BOLD);
        mTitle.setMaxLines(2);
        mTitle.setEllipsize(TextUtils.TruncateAt.END);
        final LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(-1, -2);
        tLp.topMargin = dp(12);
        details.addView(mTitle, tLp);

        mPlot = new TextView(context);
        mPlot.setTextColor(0xFFA9AEB8);
        mPlot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        mPlot.setMaxLines(4);
        mPlot.setEllipsize(TextUtils.TruncateAt.END);
        mPlot.setLineSpacing(0, 1.1f);
        final LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(-1, -2);
        pLp.topMargin = dp(10);
        details.addView(mPlot, pLp);

        mButtons = new LinearLayout(context);
        mButtons.setOrientation(LinearLayout.VERTICAL);
        final LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-1, -2);
        bLp.topMargin = dp(20);
        details.addView(mButtons, bLp);

        mEpisodes = new LinearLayout(context);
        mEpisodes.setOrientation(LinearLayout.VERTICAL);
        final LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(-1, -2);
        eLp.topMargin = dp(16);
        details.addView(mEpisodes, eLp);
    }

    /** Swipe left / right on this area selects the next / previous movie; everything else passes through. */
    private final class SwipeFrame extends FrameLayout {
        private final int mSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        private float mDownX, mDownY;
        private boolean mSwiping;

        SwipeFrame(Context c) { super(c); }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mDownX = e.getX();
                    mDownY = e.getY();
                    mSwiping = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    final float dx = e.getX() - mDownX, dy = e.getY() - mDownY;
                    if (Math.abs(dx) > mSlop && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                        mSwiping = true;
                        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                    break;
            }
            return false;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_UP && mSwiping) {
                final float dx = e.getX() - mDownX;
                if (Math.abs(dx) > dp(60)) step(dx < 0 ? 1 : -1);
                mSwiping = false;
            } else if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                mSwiping = false;
            }
            return true;
        }
    }

    private void step(int dir) {
        final int target = mSelected + dir;
        if (target < 0 || target >= mCount) return;
        select(target, true, dir);
    }

    /** Called when the underlying data has changed. */
    public void refresh() {
        mCount = mHost.getCount();
        mRow.getAdapter().notifyDataSetChanged();
        if (mCount == 0) {
            mSelected = -1;
            return;
        }
        final int target = mSelected < 0 ? 0 : Math.min(mSelected, mCount - 1);
        mSelected = -1;
        select(target, true);
    }

    private void select(int position, boolean scroll) {
        select(position, scroll, 0);
    }

    private void select(int position, boolean scroll, int dir) {
        if (position < 0 || position >= mCount || position == mSelected) return;
        final int old = mSelected;
        mSelected = position;
        if (old >= 0) mRow.getAdapter().notifyItemChanged(old);
        mRow.getAdapter().notifyItemChanged(position);
        if (scroll) {
            if (old < 0) mLayoutManager.scrollToPositionWithOffset(position, 0);
            else mRow.smoothScrollToPosition(position);
        }
        bindDetails();
        if (dir != 0) {
            mSwipe.setTranslationX(dir * dp(48));
            mSwipe.setAlpha(0f);
            mSwipe.animate().translationX(0).alpha(1f).setDuration(200).start();
        }
    }

    private void bindDetails() {
        final Base v = mHost.getItem(mSelected);
        if (v == null) return;
        mTitle.setText(v.getName());
        String plot = null;
        String rating = null, year = null, third = null;
        if (v instanceof Movie) {
            final Movie m = (Movie) v;
            plot = m.getDescriptionBody();
            if (m.getRating() > 0) rating = String.format(Locale.US, "\u2605 %.1f", m.getRating());
            if (m.getYear() > 0) year = String.valueOf(m.getYear());
            third = formatDuration(m.getDurationMs());
        } else if (v instanceof Tvshow) {
            final Tvshow t = (Tvshow) v;
            plot = t.getPlot();
            if (t.getRating() > 0) rating = String.format(Locale.US, "\u2605 %.1f", t.getRating());
            if (t.getYear() > 0) year = String.valueOf(t.getYear());
            third = t.getCountString(getContext());
        } else if (v instanceof Video) {
            third = formatDuration(((Video) v).getDurationMs());
        }
        mPlot.setText(plot);
        mPlot.setVisibility(TextUtils.isEmpty(plot) ? GONE : VISIBLE);
        setChip(mRating, rating);
        setChip(mYear, year);
        setChip(mDuration, third);

        mPrimary = null;
        buildButtons();
        mEpisodes.removeAllViews();
        final int token = ++mToken;
        final int position = mSelected;
        mHost.loadEpisodes(position, (primary, rows) -> {
            if (token != mToken) return;     // another item was selected meanwhile
            mPrimary = primary;
            buildButtons();
            buildEpisodes(rows);
        });

        Uri uri = v.getBannerUri();
        if (uri == null) uri = v.getPosterUri();
        if (uri == null || !uri.equals(mBackdropUri)) {
            mBackdropUri = uri;
            Picasso.get().cancelRequest(mBackdropTarget);
            if (uri == null) {
                mBackdrop.setImageDrawable(null);
            } else {
                final DisplayMetrics dm = getResources().getDisplayMetrics();
                Picasso.get().load(uri).resize(dm.widthPixels, dm.heightPixels).centerCrop().into(mBackdropTarget);
            }
        }
    }

    private int cardColor() {
        return PreferenceManager.getDefaultSharedPreferences(getContext())
                .getInt(BrowserCategory.HOME_CARD_COLOR, 0xFF1F2B44);
    }

    /** Episode list below the buttons: season headers, then one card-coloured square row per episode. */
    private void buildEpisodes(List<Action> rows) {
        mEpisodes.removeAllViews();
        if (rows == null || rows.isEmpty()) return;
        final int color = cardColor();
        for (Action a : rows) {
            if (a.header) {
                final TextView h = new TextView(getContext());
                h.setText(a.label);
                h.setTextColor(Color.WHITE);
                h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                h.setTypeface(Typeface.DEFAULT_BOLD);
                h.setPadding(0, dp(12), 0, dp(6));
                mEpisodes.addView(h, new LinearLayout.LayoutParams(-1, -2));
                continue;
            }
            final LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(14), dp(10), dp(14), dp(10));
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), new ColorDrawable(color), null));
            final TextView t = new TextView(getContext());
            t.setText((a.watched ? "\u2713  " : "") + a.label);
            t.setTextColor(a.watched ? 0xFFB0B6C2 : Color.WHITE);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setMaxLines(2);
            t.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(t, new LinearLayout.LayoutParams(-1, -2));
            if (!TextUtils.isEmpty(a.detail)) {
                final TextView d = new TextView(getContext());
                d.setText(a.detail);
                d.setTextColor(0xFFA9AEB8);
                d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                d.setMaxLines(2);
                d.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(d, new LinearLayout.LayoutParams(-1, -2));
            }
            if (a.run != null) row.setOnClickListener(v -> a.run.accept(v));
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(2);
            mEpisodes.addView(row, lp);
        }
    }

    /** Square buttons in the poster card colour (Settings > card colour), two per row. */
    private void buildButtons() {
        mButtons.removeAllViews();
        final List<Action> base = mHost.getActions(mSelected);
        if (base == null) return;
        final List<Action> actions = new java.util.ArrayList<>();
        if (mPrimary != null) actions.addAll(mPrimary);
        actions.addAll(base);
        final int color = cardColor();
        LinearLayout row = null;
        for (int i = 0; i < actions.size(); i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(getContext());
                row.setOrientation(LinearLayout.HORIZONTAL);
                final LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
                if (i > 0) rlp.topMargin = dp(8);
                mButtons.addView(row, rlp);
            }
            final Action a = actions.get(i);
            final TextView b = new TextView(getContext());
            b.setText(a.label);
            b.setTextColor(Color.WHITE);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setGravity(Gravity.CENTER);
            b.setMaxLines(2);
            b.setEllipsize(TextUtils.TruncateAt.END);
            b.setPadding(dp(10), dp(6), dp(10), dp(6));
            b.setMinHeight(dp(48));
            b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), new ColorDrawable(color), null));
            b.setOnClickListener(v -> a.run.accept(v));
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i % 2 == 1) lp.setMarginStart(dp(8));
            row.addView(b, lp);
        }
        // a lone last button keeps half width
        if (actions.size() % 2 == 1 && row != null)
            row.addView(new View(getContext()), new LinearLayout.LayoutParams(0, 1, 1f));
    }

    private static String formatDuration(int ms) {
        if (ms <= 0) return null;
        final int min = ms / 60000;
        return min >= 60 ? String.format(Locale.US, "%dh %02dm", min / 60, min % 60) : min + " min";
    }

    private void setChip(TextView chip, String text) {
        chip.setText(text);
        chip.setVisibility(TextUtils.isEmpty(text) ? GONE : VISIBLE);
    }

    private TextView chip(int bg, int fg) {
        final TextView t = new TextView(getContext());
        t.setTextColor(fg);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        t.setPadding(dp(10), dp(4), dp(10), dp(4));
        final GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(999));
        d.setColor(bg);
        t.setBackground(d);
        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(dp(8));
        t.setLayoutParams(lp);
        return t;
    }

    private TextView pill(int bg, int textRes) {
        final TextView t = new TextView(getContext());
        t.setText(textRes);
        t.setTextColor(Color.WHITE);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(20), 0, dp(22), 0);
        final GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(999));
        d.setColor(bg);
        t.setBackground(d);
        return t;
    }

    private int dp(float v) {
        return Math.round(v * mDensity);
    }

    /** Stop pending image requests (view is going away). */
    public void release() {
        Picasso.get().cancelRequest(mBackdropTarget);
    }

    private final class RowAdapter extends RecyclerView.Adapter<RowAdapter.Holder> {
        final class Holder extends RecyclerView.ViewHolder {
            final ImageView poster;
            Holder(FrameLayout root, ImageView poster) {
                super(root);
                this.poster = poster;
            }
        }

        @NonNull @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            final FrameLayout root = new FrameLayout(parent.getContext());
            final RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(mPosterW + dp(16), mPosterH + dp(16));
            root.setLayoutParams(lp);
            root.setClipChildren(false);
            final ImageView iv = new ImageView(parent.getContext());
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(0xFF1F2B44);
            iv.setClipToOutline(true);
            iv.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(12));
                }
            });
            final FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(mPosterW, mPosterH, Gravity.CENTER);
            root.addView(iv, ip);
            return new Holder(root, iv);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            final boolean selected = position == mSelected;
            final Base v = mHost.getItem(position);
            final Uri uri = v == null ? null : v.getPosterUri();
            if (uri != null) {
                Picasso.get().load(uri).resize(300, 450).centerCrop().into(h.poster);
            } else {
                Picasso.get().cancelRequest(h.poster);
                h.poster.setImageDrawable(null);
            }
            final View root = h.itemView;
            root.setScaleX(selected ? 1.05f : 0.92f);
            root.setScaleY(selected ? 1.05f : 0.92f);
            root.setAlpha(selected ? 1f : 0.75f);
            root.setOnClickListener(vw -> {
                final int p = h.getBindingAdapterPosition();
                if (p == RecyclerView.NO_POSITION) return;
                select(p, true);
            });
        }

        @Override
        public int getItemCount() {
            return mCount;
        }
    }
}
