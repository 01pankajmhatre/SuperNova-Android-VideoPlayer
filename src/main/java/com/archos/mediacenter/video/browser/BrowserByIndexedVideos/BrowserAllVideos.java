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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.view.MenuProvider;
import androidx.loader.app.LoaderManager;
import androidx.loader.content.Loader;

import com.archos.mediacenter.utils.ActionBarSubmenu;
import com.archos.mediacenter.video.R;
import com.archos.mediacenter.video.browser.Browser;
import com.archos.mediacenter.video.browser.loader.AllVideosLoader;
import com.archos.mediacenter.video.utils.SortOrder;
import com.archos.mediacenter.video.utils.VideoPreferencesCommon;
import com.archos.mediaprovider.ArchosMediaIntent;
import com.archos.mediaprovider.video.VideoStore;
import com.archos.mediaprovider.video.VideoStoreImportService;
import com.archos.mediaprovider.video.VideoStore.MediaColumns;
import com.archos.mediaprovider.video.VideoStore.Video.VideoColumns;
import com.archos.mediascraper.AutoScrapeService;

public class BrowserAllVideos extends CursorBrowserByVideo {

    private static final boolean DBG = false;
    private static final String TAG = "BrowserAllVideos";

    private static final String SELECTION = VideoStore.Video.VideoColumns.ARCHOS_HIDE_FILE + "=0";

	private static final String DEFAULT_SORT = "name COLLATE LOCALIZED ASC,"
            + VideoColumns.SCRAPER_E_SEASON + " ASC ,"
            + VideoColumns.SCRAPER_E_EPISODE + " ASC";

	static final String SORT_PARAM_KEY = BrowserAllVideos.class.getName()+"_SORT";

	private String mSortOrder = DEFAULT_SORT;

	@Override
	public void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);

		if (savedInstanceState!=null) {
			mSortOrder = savedInstanceState.getString(SORT_PARAM_KEY);
		}else if (getArguments()!=null && getArguments().getString(SORT_PARAM_KEY, null)!=null){
		    mSortOrder = getArguments().getString(SORT_PARAM_KEY, null);
		}
		else {
			mSortOrder = mPreferences.getString(SORT_PARAM_KEY, DEFAULT_SORT);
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




    @Override
    protected String getActionBarTitle() {
        return getString(R.string.all_videos);
    }

	@Override
	public void onViewCreated(View view, Bundle savedInstanceState) {
		super.onViewCreated(view, savedInstanceState);
		requireActivity().addMenuProvider(new MenuProvider() {
			@Override
			public void onCreateMenu(Menu menu, MenuInflater menuInflater) {
				// Replace base class view-mode item with sort-mode item
				menu.removeItem(Browser.MENU_VIEW_MODE);
				// Sort button: always in the action bar (also while the list is still empty): Latest / Name / Oldest
				MenuItem sortMenuItem = menu.add(0, R.string.sort_mode, 1, R.string.sort_mode);
				sortMenuItem.setIcon(R.drawable.ic_menu_sort);
				sortMenuItem.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
				menu.add(0, R.string.rescrap_not_found, 0, R.string.rescrap_not_found).setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
			}
			@Override
			public void onPrepareMenu(Menu menu) {
				// Keep sort icon; prevent base class onPrepareMenu from overwriting with view-mode icon
				MenuItem item = menu.findItem(Browser.MENU_VIEW_MODE);
				if (item != null) item.setIcon(R.drawable.ic_menu_sort);
			}
			@Override
			public boolean onMenuItemSelected(MenuItem item) {
				if (item.getItemId() == R.string.sort_mode) {
					showSortDialog();
					return true;
				}
				if (item.getItemId() == R.string.rescrap_not_found) {
 if (com.archos.mediacenter.video.utils.BackendSettings.isMetaDisabled(getActivity())) { Toast.makeText(getActivity(), R.string.rescan_meta_disabled, Toast.LENGTH_SHORT).show(); return true; }
					Intent intent = new Intent(getActivity(), AutoScrapeService.class);
					intent.putExtra(AutoScrapeService.RESCAN_EVERYTHING, true);
					intent.putExtra(AutoScrapeService.RESCAN_ONLY_DESC_NOT_FOUND, true);
					getActivity().startService(intent);
					Toast.makeText(getActivity(), R.string.rescrap_in_progress, Toast.LENGTH_SHORT).show();
					return true;
				}
				return false;
			}
		}, getViewLifecycleOwner());
	}

	// Sort choices: 0 = Latest (newest first), 1 = Name, 2 = Oldest (oldest first)
	private static final String SORT_LATEST = MediaColumns.DATE_ADDED + " DESC, name COLLATE LOCALIZED ASC";
	private static final String SORT_OLDEST = MediaColumns.DATE_ADDED + " ASC, name COLLATE LOCALIZED ASC";

	private int currentSortChoice() {
		if (mSortOrder == null) return 1;
		if (mSortOrder.contains(MediaColumns.DATE_ADDED)) return mSortOrder.contains(" DESC") ? 0 : 2;
		if (mSortOrder.contains("name")) return 1;
		return -1;
	}

	private void showSortDialog() {
		if (getActivity() == null) return;
		CharSequence[] labels = {getString(R.string.all_videos_sort_latest), getString(R.string.all_videos_sort_name),
				getString(R.string.all_videos_sort_oldest)};
		new AlertDialog.Builder(requireActivity())
				.setTitle(R.string.sort_mode)
				.setSingleChoiceItems(labels, currentSortChoice(), (dialog, which) -> {
					mSortOrder = which == 0 ? SORT_LATEST : which == 2 ? SORT_OLDEST : DEFAULT_SORT;
					mPreferences.edit().putString(SORT_PARAM_KEY, mSortOrder).apply();
					LoaderManager.getInstance(this).restartLoader(0, null, this);
					dialog.dismiss();
				})
				.setNegativeButton(android.R.string.cancel, null)
				.show();
	}

	// After a scan the list is reloaded: new files show up, deleted ones disappear.
	private static long sLastScanRequest;
	private final BroadcastReceiver mScanReceiver = new BroadcastReceiver() {
		@Override
		public void onReceive(Context context, Intent intent) {
			if (isAdded() && getActivity() != null) {
				LoaderManager.getInstance(BrowserAllVideos.this).restartLoader(0, null, BrowserAllVideos.this);
			}
		}
	};

	@Override
	public void onStart() {
		super.onStart();
		IntentFilter filter = new IntentFilter(ArchosMediaIntent.ACTION_VIDEO_SCANNER_SCAN_FINISHED);
		ContextCompat.registerReceiver(requireContext(), mScanReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
		// ask for a scan of new / deleted files when the page opens (at most every 30 s)
		long now = System.currentTimeMillis();
		if (now - sLastScanRequest > 30000) {
			sLastScanRequest = now;
			Intent scan = new Intent(ArchosMediaIntent.ACTION_VIDEO_SCANNER_IMPORT_INCR);
			scan.setPackage(requireContext().getPackageName());
			VideoStoreImportService.startIfHandles(requireContext().getApplicationContext(), scan);
		}
	}

	@Override
	public void onStop() {
		try {
			requireContext().unregisterReceiver(mScanReceiver);
		} catch (IllegalArgumentException ignored) { }
		super.onStop();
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
	protected static final String COALESCE = "COALESCE(";
	private static String itemid2sortorder(int itemid) {

		String sortOrder = DEFAULT_SORT;
		boolean parseOrderAfterType = true;
		boolean isDesc = (itemid & MENU_ITEM_SORT_ORDER_MASK) == MENU_ITEM_DESC;

		switch (itemid & MENU_ITEM_SORT_TYPE_MASK) {
		// What is sorted
		case MENU_ITEM_NAME:
			String sSort = " ASC";
			if ((itemid & MENU_ITEM_SORT_ORDER_MASK) == MENU_ITEM_DESC) {
				sSort = " DESC";
			}
			sortOrder = "name COLLATE LOCALIZED" + sSort + ","
	            + VideoColumns.SCRAPER_E_SEASON + sSort + ","
	            + VideoColumns.SCRAPER_E_EPISODE + sSort;
			parseOrderAfterType = false; // sort order is already integrated in sortOrder this stage
			break;
		case MENU_ITEM_YEAR:
			sortOrder = COALESCE + "datetime("+													// Sort by either...
					VideoColumns.SCRAPER_E_AIRED+" / 1000, 'unixepoch'), " +					// episode aired time...
					"strftime('%Y-%m-%d', ("+VideoColumns.SCRAPER_M_YEAR+"||'-01-01')), " +     // or movie year...
					"datetime(" + MediaColumns.DATE_ADDED + ", 'unixepoch')" +					// or date file is added to the library
					")";
			break;
		case MENU_ITEM_DURATION:
		    sortOrder = SortOrder.DURATION.get(isDesc);
		    parseOrderAfterType = false;
			break;
		case MENU_ITEM_RATING:
		    sortOrder = SortOrder.SCRAPER_RATING.get(isDesc);
		    parseOrderAfterType = false;
			break;
		case MENU_ITEM_ADDED:
			sortOrder = MediaColumns.DATE_ADDED;
			break;
		}

		// Order of the sort
		if (parseOrderAfterType) { 
			switch (itemid & MENU_ITEM_SORT_ORDER_MASK) {
			case MENU_ITEM_ASC:
				sortOrder += " ASC";
				break;
			case MENU_ITEM_DESC:
				sortOrder += " DESC";
				break;
			}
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

		if (sortOrder.contains("name")) {
			itemId |= MENU_ITEM_NAME;
		}
		else if (sortOrder.contains(VideoColumns.SCRAPER_E_AIRED) && sortOrder.contains(VideoColumns.SCRAPER_M_YEAR)) {
			itemId |= MENU_ITEM_YEAR;
		}
		else if (sortOrder.contains(VideoColumns.DURATION)) {
			itemId |= MENU_ITEM_DURATION;
		}
		else if (sortOrder.contains(VideoColumns.SCRAPER_RATING)) {
			itemId |= MENU_ITEM_RATING;
		}
		else if (sortOrder.contains(MediaColumns.DATE_ADDED)) {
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
	public Loader<Cursor> onCreateLoader(int id, Bundle args) {

		return new AllVideosLoader(getContext(), mSortOrder).getV4CursorLoader(false, mPreferences.getBoolean(VideoPreferencesCommon.KEY_HIDE_WATCHED, false));
	}
}
