// Copyright 2017 Archos SA
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//      http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.


package com.archos.mediacenter.video.browser.BrowserByIndexedVideos;

import com.archos.mediacenter.utils.LocalWatchState;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.ContextMenu;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RelativeLayout;
import com.archos.mediacenter.video.browser.PhoneMovieRowView;
import com.archos.mediacenter.video.browser.adapters.CursorAdapterByVideo;
import com.archos.mediacenter.video.browser.adapters.mappers.VideoCursorMapper;
import com.archos.mediacenter.video.browser.adapters.object.Base;
import com.archos.mediacenter.video.browser.adapters.object.Episode;
import com.archos.mediacenter.video.browser.adapters.object.Video;
import com.archos.mediacenter.video.player.PlayerActivity;
import com.archos.mediacenter.video.utils.PlayUtils;
import android.widget.AdapterView;

import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.loader.app.LoaderManager;
import androidx.loader.content.Loader;

import com.archos.filecorelibrary.FileUtils;
import com.archos.mediacenter.utils.ActionBarSubmenu;
import com.archos.mediacenter.video.R;
import com.archos.mediacenter.video.browser.Browser;
import com.archos.mediacenter.video.browser.BrowserCategory;
import com.archos.mediacenter.video.browser.adapters.AllTvShowsAdapter;
import com.archos.mediacenter.video.browser.adapters.PresenterAdapterByCursor;
import com.archos.mediacenter.video.browser.adapters.object.Tvshow;
import com.archos.mediacenter.video.browser.loader.AllTvshowsLoader;
import com.archos.mediacenter.video.browser.loader.VideoLoader;
import com.archos.mediacenter.video.browser.presenter.TvshowDetailedPresenter;
import com.archos.mediacenter.video.browser.presenter.TvshowGridPresenter;
import com.archos.mediacenter.video.browser.presenter.TvshowGridShortPresenter;
import com.archos.mediacenter.video.browser.presenter.TvshowListPresenter;
import com.archos.mediacenter.video.utils.VideoPreferencesCommon;
import com.archos.mediacenter.video.utils.VideoUtils;
import com.archos.mediaprovider.video.LoaderUtils;
import com.archos.mediaprovider.video.VideoStore;
import com.archos.mediaprovider.video.VideoStore.Video.VideoColumns;

import java.util.ArrayList;

public class BrowserAllTvShows extends CursorBrowserByVideo {

    private static final boolean DBG = false;
    private static final String TAG = "BrowserAllTvShows";

    static final public String SELECTION = VideoColumns.SCRAPER_SHOW_ID + " > '0') GROUP BY (" +VideoColumns.SCRAPER_SHOW_ID;
    static final public String SELECTION_HIDE_WATCHED = VideoColumns.SCRAPER_SHOW_ID + " > '0') AND "+VideoStore.Video.VideoColumns.ARCHOS_TRAKT_SEEN + " != "+LocalWatchState.WATCHED+" GROUP BY (" +VideoColumns.SCRAPER_SHOW_ID;
	
	static final public String DEFAULT_SORT = VideoColumns.SCRAPER_TITLE;

	static final String SORT_PARAM_KEY = BrowserAllTvShows.class.getName()+"_SORT";

	private String mSortOrder = DEFAULT_SORT;

	@Override
	public void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		if (savedInstanceState!=null) {
			mSortOrder = savedInstanceState.getString(SORT_PARAM_KEY);
		}
		else if (getArguments()!=null && getArguments().getString(SORT_PARAM_KEY, null)!=null){
            mSortOrder = getArguments().getString(SORT_PARAM_KEY, null);
        }
		else {
			mSortOrder = mPreferences.getString(SORT_PARAM_KEY, DEFAULT_SORT);
		}
		mHideOption = true;
        if (!mHideOption){
            mHideWatched = false;
        }
	}

	@Override
	public void onDestroy() {
		// Save the sort mode
		mPreferences.edit()
		.putString(SORT_PARAM_KEY, mSortOrder)
		.apply();

		super.onDestroy();
	}

	@Override
	public void onSaveInstanceState(Bundle state) {
		super.onSaveInstanceState(state);
		state.putString(SORT_PARAM_KEY, mSortOrder);
	}

	public boolean shouldEnableMultiSelection(){
		return false;
	}

    @Override
    public int getDefaultViewMode() {
        return VideoUtils.VIEW_MODE_GRID;
    }

    @Override
    protected void setViewMode(int mode) {
        // on the phone the page is always the poster grid
        super.setViewMode(usesPhoneGrid() ? VideoUtils.VIEW_MODE_GRID : mode);
        if (usesPhoneGrid() && mArchosGridView instanceof android.widget.GridView) {
            com.archos.mediacenter.video.browser.presenter.PhoneCardStyle.styleGrid(
                    (android.widget.GridView) mArchosGridView, mRootView);   // Home page background
        }
    }

    private static final int MENU_ROW_VIEW = 0x5202;
    private static final String PREF_ROW_VIEW = "phone_tvshow_row_view";
    private PhoneMovieRowView mRowView;
    private boolean mRowMode;

    private void applyRowMode() {
        if (mRowView == null || mArchosGridView == null) return;
        final boolean has = mBrowserAdapter != null && mBrowserAdapter.getCount() > 0;
        final boolean row = mRowMode && has;
        mRowView.setVisibility(row ? View.VISIBLE : View.GONE);
        mArchosGridView.setVisibility(row ? View.GONE : View.VISIBLE);
    }

    private void refreshRowView() {
        if (mRowView == null) return;
        mRowView.refresh();
        applyRowMode();
    }

    @Override
    protected void postBindAdapter() {
        super.postBindAdapter();
        refreshRowView();
    }

    @Override
    public void onLoadFinished(Loader<Cursor> loader, Cursor cursor) {
        super.onLoadFinished(loader, cursor);
        refreshRowView();
    }

    @Override
    public void onDestroyView() {
        if (mRowView != null) {
            mRowView.release();
            mRowView = null;
        }
        super.onDestroyView();
    }

    private void createRowView() {
        mRowMode = mPreferences.getBoolean(PREF_ROW_VIEW, false);
        mRowView = new PhoneMovieRowView(requireContext(), new PhoneMovieRowView.Host() {
            @Override public int getCount() {
                return mBrowserAdapter == null ? 0 : mBrowserAdapter.getCount();
            }
            @Override public Base getItem(int position) {
                if (mBrowserAdapter == null || position < 0 || position >= mBrowserAdapter.getCount()) return null;
                final Object o = mBrowserAdapter.getItem(position);
                return o instanceof Base ? (Base) o : null;
            }
            @Override public java.util.List<PhoneMovieRowView.Action> getActions(int position) {
                final java.util.List<PhoneMovieRowView.Action> list = new java.util.ArrayList<>();
                list.add(new PhoneMovieRowView.Action(getString(R.string.row_view_open_show),
                        b -> onItemClick(null, null, position, 0)));
                return list;
            }
            @Override public void loadEpisodes(int position, PhoneMovieRowView.EpisodesCallback callback) {
                final Base item = getItem(position);
                if (!(item instanceof Tvshow) || getContext() == null) return;
                final Tvshow show = (Tvshow) item;
                final android.content.Context app = requireContext().getApplicationContext();
                final android.app.Activity activity = requireActivity();
                new Thread(() -> {
                    final java.util.List<Episode> episodes = queryEpisodes(app, show.getTvshowId());
                    final java.util.List<PhoneMovieRowView.Action> primary = new java.util.ArrayList<>();
                    final java.util.List<PhoneMovieRowView.Action> rows = new java.util.ArrayList<>();
                    Episode next = null;
                    final ArrayList<Uri> remote = new ArrayList<>();
                    int season = Integer.MIN_VALUE;
                    for (Episode e : episodes) {
                        if (next == null && e.getResumeMs() != PlayerActivity.LAST_POSITION_END) next = e;
                        if (e.getFileUri() != null && !FileUtils.isLocal(e.getFileUri())) remote.add(e.getFileUri());
                        if (e.getSeasonNumber() != season) {
                            season = e.getSeasonNumber();
                            rows.add(PhoneMovieRowView.Action.header(app.getString(R.string.season_identification, season)));
                        }
                        final String name = e.getEpisodeName() != null && !e.getEpisodeName().isEmpty() ? e.getEpisodeName() : e.getName();
                        final boolean resume = e.getResumeMs() > 0 && e.getResumeMs() != PlayerActivity.LAST_POSITION_END;
                        final String detail = resume
                                ? app.getString(R.string.resume) + " " + com.archos.mediacenter.utils.MediaUtils.formatTime(e.getResumeMs())
                                : e.getDescriptionBody();
                        final Episode ep = e;
                        rows.add(new PhoneMovieRowView.Action(String.format(java.util.Locale.US, "E%02d  %s", e.getEpisodeNumber(), name),
                                detail, false, e.getResumeMs() == PlayerActivity.LAST_POSITION_END,
                                b -> PlayUtils.startVideo(activity, ep, PlayerActivity.RESUME_FROM_LAST_POS, true, -1, BrowserAllTvShows.this, -1)));
                    }
                    if (next == null && !episodes.isEmpty()) next = episodes.get(0);
                    if (next != null) {
                        final Episode ne = next;
                        final boolean resume = ne.getResumeMs() > 0 && ne.getResumeMs() != PlayerActivity.LAST_POSITION_END;
                        primary.add(new PhoneMovieRowView.Action(
                                app.getString(resume ? R.string.resume : R.string.play_selection)
                                        + String.format(java.util.Locale.US, " S%02dE%02d", ne.getSeasonNumber(), ne.getEpisodeNumber()),
                                b -> PlayUtils.startVideo(activity, ne, PlayerActivity.RESUME_FROM_LAST_POS, true, -1, BrowserAllTvShows.this, -1)));
                    }
                    if (!remote.isEmpty()) {
                        primary.add(new PhoneMovieRowView.Action(app.getString(R.string.copy_on_device_multi),
                                b -> startDownloadingVideo(remote)));
                    }
                    activity.runOnUiThread(() -> {
                        if (mRowView != null && !activity.isFinishing()) callback.done(primary, rows);
                    });
                }).start();
            }
        });
        ((ViewGroup) mRootView).addView(mRowView,
                new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mRowView.setVisibility(View.GONE);
    }

    private static java.util.List<Episode> queryEpisodes(android.content.Context ctx, long showId) {
        final java.util.List<Episode> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(VideoStore.Video.Media.EXTERNAL_CONTENT_URI, VideoLoader.mProjection,
                    VideoColumns.SCRAPER_SHOW_ID + " = ? AND " + LoaderUtils.HIDE_USER_HIDDEN_FILTER,
                    new String[]{String.valueOf(showId)},
                    VideoColumns.SCRAPER_E_SEASON + " ASC, " + VideoColumns.SCRAPER_E_EPISODE + " ASC");
            if (c != null) {
                final VideoCursorMapper mapper = new VideoCursorMapper();
                mapper.publicBindColumns(c);
                while (c.moveToNext()) {
                    final Object o = mapper.publicBind(c);
                    if (o instanceof Episode) out.add((Episode) o);
                }
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "queryEpisodes failed", e);
        } finally {
            if (c != null) c.close();
        }
        return out;
    }

    private boolean usesPhoneGrid() {
        return getActivity() != null && com.archos.mediacenter.video.utils.ThemeManager.getInstance(requireContext())
                .isPhoneMode(requireContext());
    }

    @Override
    protected boolean usesHomeStyle() {
        return usesPhoneGrid();
    }

    @Override
    public String getActionBarTitle() {
        return getString(R.string.all_tv_shows);
    }

	@Override
	public void onViewCreated(View view, Bundle savedInstanceState) {
		super.onViewCreated(view, savedInstanceState);
		if (usesPhoneGrid() && mRootView instanceof ViewGroup) createRowView();
		requireActivity().addMenuProvider(new MenuProvider() {
			@Override
			public void onCreateMenu(Menu menu, MenuInflater menuInflater) {
				menu.removeItem(Browser.MENU_VIEW_MODE);
				menu.removeItem(MENU_ROW_VIEW);
				if (mRowView != null && mBrowserAdapter != null && !mBrowserAdapter.isEmpty()) {
					MenuItem rowItem = menu.add(Browser.MENU_VIEW_MODE_GROUP, MENU_ROW_VIEW, Menu.NONE, R.string.row_view);
					rowItem.setIcon(mRowMode ? R.drawable.ic_menu_grid_view : R.drawable.ic_menu_row_view);
					rowItem.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
				}
				if (mBrowserAdapter != null && !mBrowserAdapter.isEmpty() && mSortModeSubmenu != null) {
					MenuItem sortMenuItem = menu.add(Browser.MENU_VIEW_MODE_GROUP, Browser.MENU_VIEW_MODE, Menu.NONE, R.string.sort_mode);
					sortMenuItem.setIcon(R.drawable.ic_menu_sort);
					sortMenuItem.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
					mSortModeSubmenu.attachMenuItem(sortMenuItem);
					mSortModeSubmenu.clear();
					mSortModeSubmenu.addSubmenuItem(0, R.string.sort_by_name_asc,              MENU_ITEM_SORT+MENU_ITEM_NAME  +MENU_ITEM_ASC);
					mSortModeSubmenu.addSubmenuItem(0, R.string.sort_by_name_desc,             MENU_ITEM_SORT+MENU_ITEM_NAME  +MENU_ITEM_DESC);
					mSortModeSubmenu.addSubmenuItem(0, R.string.sort_by_date_premiered_desc,   MENU_ITEM_SORT+MENU_ITEM_YEAR  +MENU_ITEM_DESC);
					mSortModeSubmenu.addSubmenuItem(0, R.string.sort_by_date_premiered_asc,    MENU_ITEM_SORT+MENU_ITEM_YEAR  +MENU_ITEM_ASC);
					mSortModeSubmenu.addSubmenuItem(0, R.string.sort_by_rating_asc,            MENU_ITEM_SORT+MENU_ITEM_RATING+MENU_ITEM_DESC);
					mSortModeSubmenu.addSubmenuItem(0, R.string.sort_by_recently_added_episode_desc, MENU_ITEM_SORT+MENU_ITEM_ADDED+MENU_ITEM_DESC);
					int initId = sortorder2itemid(mSortOrder);
					if (initId == -1) {
						mSortModeSubmenu.selectSubmenuItem(0);
					} else {
						int position = mSortModeSubmenu.getPosition(initId);
						mSortModeSubmenu.selectSubmenuItem(position < 0 ? 0 : position);
					}
				}
			}
			@Override
			public void onPrepareMenu(Menu menu) {
				MenuItem item = menu.findItem(Browser.MENU_VIEW_MODE);
				if (item != null) item.setIcon(R.drawable.ic_menu_sort);
			}
			@Override
			public boolean onMenuItemSelected(MenuItem item) {
				if (item.getItemId() == MENU_ROW_VIEW && mRowView != null) {
					mRowMode = !mRowMode;
					mPreferences.edit().putBoolean(PREF_ROW_VIEW, mRowMode).apply();
					applyRowMode();
					item.setIcon(mRowMode ? R.drawable.ic_menu_grid_view : R.drawable.ic_menu_row_view);
					return true;
				}
				return false;
			}
		}, getViewLifecycleOwner());
	}

	@Override
	public void onSubmenuItemSelected(ActionBarSubmenu submenu, int position, long itemId) {
		if (submenu==mSortModeSubmenu) {
			if ((itemId & MENU_ITEM_SORT_MASK)==MENU_ITEM_SORT) {
				mSortOrder = itemid2sortorder((int)itemId);
				// It's not enough to call notifyDataSetChanged() here to have the sort mode changed, must reset at Loader level.
				LoaderManager.getInstance(this).restartLoader(0, null, this);
			}
		}
		else {
			super.onSubmenuItemSelected(submenu, position, itemId);
		}
	}


	@Override
	public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
		//menu.add(0, R.string.delete, 0, R.string.delete);
		menu.add(0, R.string.info, 0, R.string.info);
		// Subloader
		//menu.add(0, R.string.get_subtitles_online, 0, R.string.get_subtitles_online);
		//menu.add(0, R.string.video_browser_unindex_file, 0, R.string.video_browser_unindex_file);


		AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
		Tvshow tvshow = (Tvshow) mBrowserAdapter.getItem(info.position);
		Cursor cursor2 = getEpisodeForShowCursor(tvshow.getTvshowId());
		boolean distant = false;
		if(cursor2!=null) {
			if (cursor2.getCount() > 0) {
				cursor2.moveToFirst();
				int uri = cursor2.getColumnIndex(VideoStore.MediaColumns.DATA);
				do {
					if (!FileUtils.isLocal(Uri.parse(cursor2.getString(uri)))) {
						distant = true;
					}
				} while (cursor2.moveToNext() && !distant);

			}
			cursor2.close();
		}

		if(distant)
			menu.add(0, R.string.copy_on_device_multi, 0, R.string.copy_on_device_multi);
	}
	private Cursor getEpisodeForShowCursor(long showId){
		String [] projection2 = new String[]{VideoStore.MediaColumns.DATA,VideoStore.Files.FileColumns._ID};
		String []  args2 = new String[]{String.valueOf(showId)};
		String selection2 = VideoStore.Video.VideoColumns.SCRAPER_SHOW_ID+" = ? AND "+ LoaderUtils.HIDE_USER_HIDDEN_FILTER;
		return getContext().getContentResolver().query(VideoStore.Video.Media.EXTERNAL_CONTENT_URI, projection2, selection2, args2, VideoStore.Video.VideoColumns.SCRAPER_E_EPISODE);

	}
	@Override
	public boolean onContextItemSelected(MenuItem item) {
		if(item.getItemId() ==  R.string.copy_on_device_multi){
			AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
			Tvshow tvshow = (Tvshow) mBrowserAdapter.getItem(info.position);
			ArrayList<Uri> list = new ArrayList<>();
			Cursor cursor2 = getEpisodeForShowCursor(tvshow.getTvshowId());
			if(cursor2!=null) {
				if (cursor2.getCount() > 0) {
					cursor2.moveToFirst();
					int uriCol = cursor2.getColumnIndex(VideoStore.MediaColumns.DATA);
					do {
						Uri uri = Uri.parse(cursor2.getString(uriCol));
						if (!FileUtils.isLocal(uri))
							list.add(uri);
					} while (cursor2.moveToNext());
					startDownloadingVideo(list);

				}
			}
			cursor2.close();
			return  true;
		}
		else return super.onContextItemSelected(item);

	}

	public Uri getRealPathUriFromPosition(int position){

		mCursor.moveToPosition(position);
		int dataColumn = mCursor.getColumnIndex(VideoStore.MediaColumns.DATA);
		return dataColumn >= 0 ? Uri.parse(mCursor.getString(dataColumn)) : null;
	}

	private static String itemid2sortorder(int itemid) {

		String sortOrder = DEFAULT_SORT;

		switch (itemid & MENU_ITEM_SORT_TYPE_MASK) {
		// What is sorted
		case MENU_ITEM_NAME:
			sortOrder = VideoColumns.SCRAPER_TITLE;
			break;
		case MENU_ITEM_YEAR:
			sortOrder = VideoColumns.SCRAPER_S_PREMIERED;
			break;
		case MENU_ITEM_RATING:
			sortOrder = "IFNULL("+VideoColumns.SCRAPER_S_RATING+", 0)";	// assign rating zero to the non-scraped files
			break;
		case MENU_ITEM_ADDED:
			sortOrder = AllTvshowsLoader.SORT_COUMN_LAST_ADDED;
			break;
		}

		// Order of the sort
		switch (itemid & MENU_ITEM_SORT_ORDER_MASK) {
			case MENU_ITEM_ASC:
				sortOrder += " ASC";
				break;
			case MENU_ITEM_DESC:
				sortOrder += " DESC";
				break;
		}

		if (DBG) Log.d(TAG, "itemid2sortorder: sortOrder="+sortOrder);
		return sortOrder;
	}

	/**
	 * Returns -1 if given sortOrder can't be found in the menuid list
	 * @param sortOrder
	 * @return
	 */
	private static int sortorder2itemid(String sortOrder) {
		int itemId = MENU_ITEM_SORT;

		if (sortOrder.contains(VideoColumns.SCRAPER_TITLE)) {
			itemId |= MENU_ITEM_NAME;
		}
		else if (sortOrder.contains(VideoColumns.SCRAPER_S_PREMIERED)) {
			itemId |= MENU_ITEM_YEAR;
		}
		else if (sortOrder.contains(VideoColumns.SCRAPER_S_RATING)) {
			itemId |= MENU_ITEM_RATING;
		}
		else if (sortOrder.contains(AllTvshowsLoader.SORT_COUMN_LAST_ADDED)) {
			itemId |= MENU_ITEM_ADDED;
		}
		else {
			return -1; // better return an error in case we don't manage to find what is the current settings (it may be not supported anymore)
		}

		if (sortOrder.contains("ASC")) {
			itemId |= MENU_ITEM_ASC;
		} else if (sortOrder.contains("DESC")) {
			itemId |= MENU_ITEM_DESC;
		} else {
			return -1; // better return an error in case we don't manage to find what is the current settings (it may be not supported anymore)
		}

		return itemId;
	}

	@Override
	protected void setupAdapter(boolean createNewAdapter) {
		if (createNewAdapter || mBrowserAdapter == null) {
			mBrowserAdapter = new AllTvShowsAdapter(mContext, mCursor);
			if (usesPhoneGrid()) {
				((PresenterAdapterByCursor)mBrowserAdapter).setPresenter(Tvshow.class,
						new com.archos.mediacenter.video.browser.presenter.PhoneTvshowGridPresenter(getActivity(), this));
			}
			else if(mViewMode== VideoUtils.VIEW_MODE_GRID || mViewMode== VideoUtils.VIEW_MODE_GRID_SHORT) {
				((PresenterAdapterByCursor)mBrowserAdapter).setPresenter(Tvshow.class, new TvshowGridPresenter(getActivity(), this));
			}
			else if(mViewMode== VideoUtils.VIEW_MODE_GRID_SHORT) {
				((PresenterAdapterByCursor)mBrowserAdapter).setPresenter(Tvshow.class, new TvshowGridShortPresenter(getActivity(), this));
			}
			else if(mViewMode== VideoUtils.VIEW_MODE_DETAILS) {
				((PresenterAdapterByCursor)mBrowserAdapter).setPresenter(Tvshow.class, new TvshowDetailedPresenter(getActivity(), this));
			}
			else {
				((PresenterAdapterByCursor)mBrowserAdapter).setPresenter(Tvshow.class, new TvshowListPresenter(getActivity(), this));
			}
		} else {
			PresenterAdapterByCursor adapter = (PresenterAdapterByCursor)mBrowserAdapter;
			adapter.setData(mCursor);
		}
	}


    @Override
    public void onItemClick(AdapterView parent, View v, int position, long id) {
    	if(mMultiplePositionEnabled){
    		super.onItemClick(parent, v, position, id);
    		return;
    	}
		Tvshow tvshow = (Tvshow) mBrowserAdapter.getItem(position);
        Bundle args;
		args = new Bundle(3);
		int seasonColumn = mCursor
				.getColumnIndex(VideoColumns.SCRAPER_E_SEASON);
		args.putInt(VideoColumns.SCRAPER_E_SEASON,
				mCursor.getInt(seasonColumn));
		args.putString(SUBCATEGORY_NAME, tvshow.getName());
		args.putSerializable(BrowserListOfSeasons.EXTRA_SHOW_ITEM, tvshow);
        args.putLong(VideoColumns.SCRAPER_SHOW_ID,
				tvshow.getTvshowId());

        Fragment f = null;
		if(tvshow.getSeasonCount()>1) {
			f = new BrowserListOfSeasons();
			f.setArguments(args);
		} else {
			f = new BrowserListOfEpisodes();
			f.setArguments(args);
		}
        BrowserCategory category = (BrowserCategory) getParentFragmentManager().findFragmentById(R.id.category);
        category.startContent(f);

        mSelectedPosition=position;
    }

    @Override
    public int getEmptyMessage() {
        return R.string.scraper_no_tv_show_text;
    }

    @Override
    public int getEmptyViewButtonLabel() {
        return R.string.scraper_no_tv_show_button_label;
    }

    public boolean showEmptyViewButton() {
        return true;
    }

	@Override
	public Loader<Cursor> onCreateLoader(int id, Bundle args) {
		return new AllTvshowsLoader(getContext(), mSortOrder, true, VideoLoader.GRIDVIDEO_THROTTLE, VideoLoader.GRIDVIDEO_THROTTLE_DELAY).getV4CursorLoader(false, mPreferences.getBoolean(VideoPreferencesCommon.KEY_HIDE_WATCHED, false));
	}

}
