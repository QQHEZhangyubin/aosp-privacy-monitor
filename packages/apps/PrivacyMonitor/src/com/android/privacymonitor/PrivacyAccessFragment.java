package com.android.privacymonitor;

import android.content.Context;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.ServiceManager;
import android.privacy.IPrivacyMonitorService;
import android.privacy.PrivacyAccessEvent;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.lang.ref.WeakReference;
import java.util.List;

public class PrivacyAccessFragment extends Fragment {

    private static final String TAG = "PrivacyAccessFragment";

    private RecyclerView mRecyclerView;
    private TextView mEmptyView;
    private PrivacyAccessAdapter mAdapter;
    private LoadTask mLoadTask;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_list, container, false);
        mRecyclerView = view.findViewById(R.id.recycler_view);
        mEmptyView = view.findViewById(R.id.empty_view);
        mRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new PrivacyAccessAdapter();
        mRecyclerView.setAdapter(mAdapter);
        loadData();
        return view;
    }

    @Override
    public void onDestroyView() {
        cancelLoadTask();
        super.onDestroyView();
    }

    private void loadData() {
        cancelLoadTask();
        mLoadTask = new LoadTask(this);
        mLoadTask.execute();
    }

    private void cancelLoadTask() {
        if (mLoadTask != null) {
            mLoadTask.cancel(false);
            mLoadTask = null;
        }
    }

    private void onDataLoaded(List<PrivacyAccessEvent> result) {
        if (result == null || result.isEmpty()) {
            mEmptyView.setVisibility(View.VISIBLE);
            mRecyclerView.setVisibility(View.GONE);
        } else {
            mEmptyView.setVisibility(View.GONE);
            mRecyclerView.setVisibility(View.VISIBLE);
            mAdapter.setData(result);
        }
    }

    private static class LoadTask extends AsyncTask<Void, Void, List<PrivacyAccessEvent>> {
        private final WeakReference<PrivacyAccessFragment> mFragmentRef;

        LoadTask(PrivacyAccessFragment fragment) {
            mFragmentRef = new WeakReference<>(fragment);
        }

        @Override
        protected List<PrivacyAccessEvent> doInBackground(Void... voids) {
            try {
                android.os.IBinder binder = ServiceManager.getService(Context.PRIVACY_MONITOR_SERVICE);
                if (binder == null) {
                    Log.e(TAG, "PrivacyMonitorService not available");
                    return null;
                }
                IPrivacyMonitorService service = IPrivacyMonitorService.Stub.asInterface(binder);
                long endTime = System.currentTimeMillis();
                long startTime = endTime - 7L * 24 * 60 * 60 * 1000;
                return service.getPrivacyAccessEvents(null, startTime, endTime, 500);
            } catch (Exception e) {
                Log.e(TAG, "Failed to load privacy access events", e);
                return null;
            }
        }

        @Override
        protected void onPostExecute(List<PrivacyAccessEvent> result) {
            PrivacyAccessFragment fragment = mFragmentRef.get();
            if (fragment == null || fragment.isRemoving() || fragment.isDetached()) {
                return;
            }
            fragment.onDataLoaded(result);
        }
    }
}
