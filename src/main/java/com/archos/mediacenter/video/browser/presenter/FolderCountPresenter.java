package com.archos.mediacenter.video.browser.presenter;

import android.content.Context;
import android.view.View;

import com.archos.filecorelibrary.MetaFile2;
import com.archos.mediacenter.utils.InfoDialog;
import com.archos.mediacenter.utils.ThumbnailEngine;

import java.util.Map;

/** Folder row of the internal storage list, with the number of folders and files inside (counted by the caller). */
public class FolderCountPresenter extends Metafile2ListPresenter {
    private final Map<String, int[]> mInside;   // path -> {folders, files}

    public FolderCountPresenter(Context context, Map<String, int[]> inside) {
        super(context);
        mInside = inside;
    }

    @Override
    public View bindView(View view, Object object, ThumbnailEngine.Result result, int position) {
        View v = super.bindView(view, object, result, position);
        Object tag = v.getTag();
        if (tag instanceof ViewHolder && object instanceof MetaFile2) {
            ViewHolder holder = (ViewHolder) tag;
            int[] n = mInside.get(((MetaFile2) object).getUri().getPath());
            if (n != null && holder.info != null) {
                holder.info.setVisibility(View.VISIBLE);
                holder.info.setText(InfoDialog.formatDirectoryInfo(mContext, n[0], n[1]));
            }
        }
        return v;
    }
}
