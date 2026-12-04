package com.archos.mediacenter.video.browser.filebrowsing;

import android.database.Cursor;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;

import androidx.annotation.NonNull;
import androidx.fragment.app.ListFragment;

import com.archos.filecorelibrary.MetaFile2;
import com.archos.filecorelibrary.localstorage.JavaFile2;
import com.archos.mediacenter.video.R;
import com.archos.mediacenter.video.browser.presenter.FolderCountPresenter;
import com.archos.mediacenter.video.browser.presenter.Metafile2ListPresenter;
import com.archos.mediacenter.video.browser.BrowserCategory;
import com.archos.mediaprovider.video.LoaderUtils;
import com.archos.mediaprovider.video.VideoStore;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.Executors;

/**
 * Sources > Video Folders: every folder that directly contains at least one video, with its video count.
 * A tap opens the folder in the normal folder browser.
 */
public class BrowserVideoFolders extends ListFragment {

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final List<String> mPaths = new ArrayList<>();      // folder paths, same order as the rows
    private final List<MetaFile2> mFiles = new ArrayList<>();    // the rows: same objects as the internal storage list
    private final List<Object> mItems = new ArrayList<>();
    private ListingAdapter mAdapter;
    private final java.util.Map<String, int[]> mInside = new java.util.HashMap<>();   // path -> {folders, files}

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        // Same rows as the internal storage list: folder icon + folder name
        mAdapter = new ListingAdapter(requireContext(), mItems, mFiles);
        mAdapter.setPresenter(JavaFile2.class, new FolderCountPresenter(requireContext(), mInside));
        mAdapter.setPresenter(MetaFile2.class, new FolderCountPresenter(requireContext(), mInside));
        setListAdapter(mAdapter);
        setEmptyText(getString(R.string.video_folders_empty));
        load();
    }

    private void load() {
        final android.content.Context app = requireContext().getApplicationContext();
        Executors.newSingleThreadExecutor().execute(() -> {
            TreeMap<String, Integer> counts = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            String where = LoaderUtils.mustHideUserHiddenObjects() ? LoaderUtils.HIDE_USER_HIDDEN_FILTER : null;
            try (Cursor c = app.getContentResolver().query(VideoStore.Video.Media.EXTERNAL_CONTENT_URI,
                    new String[]{VideoStore.Video.VideoColumns.DATA}, where, null, null)) {
                if (c != null) {
                    while (c.moveToNext()) {
                        String data = c.getString(0);
                        if (data == null || !data.startsWith("/")) continue;   // local files only
                        File parent = new File(data).getParentFile();
                        if (parent == null) continue;
                        String dir = parent.getPath();
                        Integer n = counts.get(dir);
                        counts.put(dir, n == null ? 1 : n + 1);
                    }
                }
            } catch (Throwable ignored) { }
            final List<String> paths = new ArrayList<>(counts.keySet());
            final List<MetaFile2> files = new ArrayList<>();
            final java.util.Map<String, int[]> inside = new java.util.HashMap<>();
            for (String path : paths) {
                files.add(new JavaFile2(new File(path)));
                int dirs = 0, regular = 0;
                File[] kids = new File(path).listFiles();
                if (kids != null) for (File k : kids) { if (k.isDirectory()) dirs++; else regular++; }
                inside.put(path, new int[]{dirs, regular});
            }
            mHandler.post(() -> {
                if (!isAdded() || mAdapter == null) return;
                mInside.clear();
                mInside.putAll(inside);
                mPaths.clear();
                mFiles.clear();
                mItems.clear();
                mPaths.addAll(paths);
                mFiles.addAll(files);
                mItems.addAll(files);
                mAdapter.notifyDataSetChanged();
            });
        });
    }

    @Override
    public void onListItemClick(@NonNull ListView l, @NonNull View v, int position, long id) {
        if (position < 0 || position >= mPaths.size() || getView() == null) return;
        Bundle args = new Bundle();
        args.putString(BrowserCategory.MOUNT_POINT, mPaths.get(position));
        BrowserByExtStorage folder = new BrowserByExtStorage();
        folder.setArguments(args);
        getParentFragmentManager().beginTransaction()
                .replace(((ViewGroup) getView().getParent()).getId(), folder)
                .addToBackStack(null)
                .commit();
    }
}
