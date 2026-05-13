package com.android.privacymonitor;

import android.content.Context;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.ServiceManager;
import android.privacy.IPrivacyMonitorService;
import android.privacy.NetworkAccessEvent;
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

public class NetworkAccessFragment extends Fragment {

    private static final String TAG = "NetworkAccessFragment";

    private RecyclerView mRecyclerView;
    private TextView mEmptyView;
    private NetworkAccessAdapter mAdapter;
    private LoadTask mLoadTask;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_list, container, false);
        mRecyclerView = view.findViewById(R.id.recycler_view);
        mEmptyView = view.findViewById(R.id.empty_view);
        mRecyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        mAdapter = new NetworkAccessAdapter(true);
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

    private void onDataLoaded(List<NetworkAccessEvent> result) {
        if (result == null || result.isEmpty()) {
            mEmptyView.setVisibility(View.VISIBLE);
            mRecyclerView.setVisibility(View.GONE);
        } else {
            mEmptyView.setVisibility(View.GONE);
            mRecyclerView.setVisibility(View.VISIBLE);
            mAdapter.setData(result);
        }
    }

    private static class LoadTask extends AsyncTask<Void, Void, List<NetworkAccessEvent>> {
        private final WeakReference<NetworkAccessFragment> mFragmentRef;

        LoadTask(NetworkAccessFragment fragment) {
            mFragmentRef = new WeakReference<>(fragment);
        }

        @Override
        protected List<NetworkAccessEvent> doInBackground(Void... voids) {
            try {
                android.os.IBinder binder = ServiceManager.getService(Context.PRIVACY_MONITOR_SERVICE);
                if (binder == null) {
                    Log.e(TAG, "PrivacyMonitorService not available");
                    return null;
                }
                IPrivacyMonitorService service = IPrivacyMonitorService.Stub.asInterface(binder);
                long endTime = System.currentTimeMillis();
                long startTime = endTime - 7L * 24 * 60 * 60 * 1000;
                return service.getNetworkAccessEvents(null, startTime, endTime, 500);
            } catch (Exception e) {
                Log.e(TAG, "Failed to load network access events", e);
                return null;
            }
        }

        @Override
        protected void onPostExecute(List<NetworkAccessEvent> result) {
            NetworkAccessFragment fragment = mFragmentRef.get();
            if (fragment == null || fragment.isRemoving() || fragment.isDetached()) {
                return;
            }
            fragment.onDataLoaded(result);
        }
    }
}
