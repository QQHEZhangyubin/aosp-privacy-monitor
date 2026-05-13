package com.android.server.privacy;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.IIpConnectivityMetrics;
import android.net.INetdEventCallback;
import android.net.metrics.IpConnectivityLog;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Message;
import android.os.Process;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.privacy.IPrivacyMonitorService;
import android.privacy.NetworkAccessEvent;
import android.privacy.PrivacyAccessEvent;
import android.util.Slog;

import com.android.server.SystemService;

import java.util.ArrayList;
import java.util.List;

/**
 * System service for monitoring privacy-related API accesses and network connections.
 *
 * {@hide}
 */
public class PrivacyMonitorService extends SystemService {
    private static final String TAG = "PrivacyMonitorService";

    private static final int MSG_REPORT_PRIVACY_ACCESS = 1;
    private static final int MSG_REPORT_DNS_EVENT = 2;
    private static final int MSG_REPORT_CONNECT_EVENT = 3;
    private static final int MSG_FLUSH_BUFFER = 4;
    private static final int MSG_CLEANUP_OLD_DATA = 5;

    private static final int BUFFER_SIZE_THRESHOLD = 1;
    private static final long FLUSH_INTERVAL_MS = 5000; // 5 seconds
    private static final long CLEANUP_INTERVAL_MS = 24 * 60 * 60 * 1000; // 24 hours

    private final Context mContext;
    private final Object mLock = new Object();
    private final BinderService mBinderService;
    private final PrivacyMonitorDatabase mDatabase;
    private final AdDomainList mAdDomainList;

    private final INetdEventCallback mNetdCallback = new INetdEventCallback.Stub() {
        @Override
        public void onDnsEvent(int netId, int eventType, int returnCode, String hostname,
                String[] ipAddresses, int ipAddressesCount, long timestamp, int uid) {
            PrivacyMonitorService.this.onDnsEvent(netId, eventType, returnCode, hostname,
                    ipAddresses, ipAddressesCount, timestamp, uid);
        }

        @Override
        public void onNat64PrefixEvent(int netId, boolean added, String prefixString,
                int prefixLength) {
            // Not interested
        }

        @Override
        public void onPrivateDnsValidationEvent(int netId, String ipAddress, String hostname,
                boolean validated) {
            // Not interested
        }

        @Override
        public void onConnectEvent(String ipAddr, int port, long timestamp, int uid) {
            PrivacyMonitorService.this.onConnectEvent(ipAddr, port, timestamp, uid);
        }
    };

    private HandlerThread mHandlerThread;
    private Handler mHandler;

    private final ArrayList<PrivacyAccessEvent> mPrivacyAccessBuffer = new ArrayList<>();
    private final ArrayList<NetworkAccessEvent> mNetworkAccessBuffer = new ArrayList<>();

    private volatile boolean mEnabled = true;

    public PrivacyMonitorService(Context context) {
        super(context);
        mContext = context;
        mBinderService = new BinderService();
        mDatabase = new PrivacyMonitorDatabase(context);
        mAdDomainList = new AdDomainList();
    }

    @Override
    public void onStart() {
        Slog.i(TAG, "Starting PrivacyMonitorService");
        publishBinderService(Context.PRIVACY_MONITOR_SERVICE, mBinderService);

        mHandlerThread = new HandlerThread("PrivacyMonitorThread",
                Process.THREAD_PRIORITY_BACKGROUND);
        mHandlerThread.start();
        mHandler = new Handler(mHandlerThread.getLooper()) {
            @Override
            public void handleMessage(Message msg) {
                switch (msg.what) {
                    case MSG_REPORT_PRIVACY_ACCESS:
                        if (!mEnabled) return;
                        handlePrivacyAccess((PrivacyAccessEvent) msg.obj);
                        break;
                    case MSG_REPORT_DNS_EVENT:
                        if (!mEnabled) return;
                        handleDnsEvent((NetworkAccessEvent) msg.obj);
                        break;
                    case MSG_REPORT_CONNECT_EVENT:
                        if (!mEnabled) return;
                        handleConnectEvent((NetworkAccessEvent) msg.obj);
                        break;
                    case MSG_FLUSH_BUFFER:
                        flushBuffers();
                        break;
                    case MSG_CLEANUP_OLD_DATA:
                        mDatabase.cleanupOldData();
                        scheduleCleanup();
                        break;
                }
            }
        };

        scheduleFlush();
        scheduleCleanup();

        // Register for netd events
        registerNetdEventCallback();
    }

    private void registerNetdEventCallback() {
        try {
            IIpConnectivityMetrics ipConnectivityMetrics =
                    IIpConnectivityMetrics.Stub.asInterface(
                            ServiceManager.getService(IpConnectivityLog.SERVICE_NAME));
            if (ipConnectivityMetrics != null) {
                boolean success = ipConnectivityMetrics.addNetdEventCallback(
                        INetdEventCallback.CALLBACK_CALLER_PRIVACY_MONITOR, mNetdCallback);
                Slog.i(TAG, "Registered netd event callback: " + success);
            } else {
                Slog.w(TAG, "IpConnectivityMetrics not available, cannot register netd callback");
            }
        } catch (RemoteException e) {
            Slog.w(TAG, "Failed to register netd event callback", e);
        }
    }

    private void unregisterNetdEventCallback() {
        try {
            IIpConnectivityMetrics ipConnectivityMetrics =
                    IIpConnectivityMetrics.Stub.asInterface(
                            ServiceManager.getService(IpConnectivityLog.SERVICE_NAME));
            if (ipConnectivityMetrics != null) {
                ipConnectivityMetrics.removeNetdEventCallback(INetdEventCallback.CALLBACK_CALLER_PRIVACY_MONITOR);
            }
        } catch (RemoteException e) {
            Slog.w(TAG, "Failed to unregister netd event callback", e);
        }
    }

    @Override
    public void onBootPhase(int phase) {
        super.onBootPhase(phase);
        if (phase == PHASE_SYSTEM_SERVICES_READY) {
            // Retry netd callback registration in case onStart() raced
            // with IpConnectivityMetrics initialization.
            registerNetdEventCallback();
        }
    }

    @Override
    public void onStartUser(int userHandle) {
        // No per-user logic needed
    }

    @Override
    public void onStopUser(int userHandle) {
        // No per-user logic needed
    }

    @Override
    public void onCleanupUser(int userHandle) {
        // Netd callbacks are global; do not unregister on user cleanup.
    }

    // --- INetdEventCallback implementation ---

    private void onDnsEvent(int netId, int eventType, int returnCode, String hostname,
            String[] ipAddresses, int ipAddressesCount, long timestamp, int uid) {
        if (!mEnabled) {
            return;
        }
        Slog.d(TAG, "onDnsEvent: uid=" + uid + ", hostname=" + hostname);
        NetworkAccessEvent event = new NetworkAccessEvent();
        event.packageName = getPackageNameForUid(uid);
        event.uid = uid;
        event.hostname = hostname;
        if (ipAddresses != null && ipAddresses.length > 0) {
            event.ipAddress = ipAddresses[0];
        }
        event.timestamp = timestamp;
        event.eventType = NetworkAccessEvent.EVENT_TYPE_DNS;
        event.isAdDomain = mAdDomainList.isAdDomain(hostname);

        mHandler.obtainMessage(MSG_REPORT_DNS_EVENT, event).sendToTarget();
    }

    private void onConnectEvent(String ipAddr, int port, long timestamp, int uid) {
        if (!mEnabled) {
            return;
        }
        Slog.d(TAG, "onConnectEvent: uid=" + uid + ", ip=" + ipAddr + ", port=" + port);
        NetworkAccessEvent event = new NetworkAccessEvent();
        event.packageName = getPackageNameForUid(uid);
        event.uid = uid;
        event.ipAddress = ipAddr;
        event.port = port;
        event.timestamp = timestamp;
        event.eventType = NetworkAccessEvent.EVENT_TYPE_CONNECT;

        mHandler.obtainMessage(MSG_REPORT_CONNECT_EVENT, event).sendToTarget();
    }

    // --- Internal handlers ---

    private void handlePrivacyAccess(PrivacyAccessEvent event) {
        try {
            mDatabase.insertPrivacyAccessEvent(event);
        } catch (Exception e) {
            Slog.w(TAG, "Failed to insert privacy access event", e);
        }
    }

    private void handleDnsEvent(NetworkAccessEvent event) {
        try {
            mDatabase.insertNetworkAccessEvent(event);
        } catch (Exception e) {
            Slog.w(TAG, "Failed to insert DNS event", e);
        }
    }

    private void handleConnectEvent(NetworkAccessEvent event) {
        try {
            mDatabase.insertNetworkAccessEvent(event);
        } catch (Exception e) {
            Slog.w(TAG, "Failed to insert connect event", e);
        }
    }

    private void flushBuffers() {
        synchronized (mLock) {
            flushPrivacyBufferLocked();
            flushNetworkBufferLocked();
        }
        scheduleFlush();
    }

    private void flushPrivacyBufferLocked() {
        if (mPrivacyAccessBuffer.isEmpty()) {
            return;
        }
        ArrayList<PrivacyAccessEvent> batch = new ArrayList<>(mPrivacyAccessBuffer);
        mPrivacyAccessBuffer.clear();
        try {
            mDatabase.insertPrivacyAccessEvents(batch);
        } catch (Exception e) {
            Slog.w(TAG, "Failed to flush privacy access buffer", e);
        }
    }

    private void flushNetworkBufferLocked() {
        if (mNetworkAccessBuffer.isEmpty()) {
            return;
        }
        ArrayList<NetworkAccessEvent> batch = new ArrayList<>(mNetworkAccessBuffer);
        mNetworkAccessBuffer.clear();
        try {
            mDatabase.insertNetworkAccessEvents(batch);
        } catch (Exception e) {
            Slog.w(TAG, "Failed to flush network access buffer", e);
        }
    }

    private void scheduleFlush() {
        if (mHandler != null) {
            mHandler.sendEmptyMessageDelayed(MSG_FLUSH_BUFFER, FLUSH_INTERVAL_MS);
        }
    }

    private void scheduleCleanup() {
        if (mHandler != null) {
            mHandler.sendEmptyMessageDelayed(MSG_CLEANUP_OLD_DATA, CLEANUP_INTERVAL_MS);
        }
    }

    private String getPackageNameForUid(int uid) {
        try {
            String[] packages = mContext.getPackageManager().getPackagesForUid(uid);
            if (packages != null && packages.length > 0) {
                return packages[0];
            }
        } catch (Exception e) {
            // Ignore
        }
        return String.valueOf(uid);
    }

    private void enforceReadPermission() {
        mContext.enforceCallingOrSelfPermission(
                android.Manifest.permission.READ_PRIVACY_MONITOR, null);
    }

    // --- Binder service ---

    private final class BinderService extends IPrivacyMonitorService.Stub {
        @Override
        public void reportPrivacyAccess(String packageName, int uid, String apiName,
                String callStack, long timestamp) {
            if (!mEnabled) {
                return;
            }
            int callingUid = Binder.getCallingUid();
            if (callingUid < 10000 || callingUid != uid) {
                return;
            }
            PrivacyAccessEvent event = new PrivacyAccessEvent(packageName, uid, apiName,
                    callStack, timestamp);
            mHandler.obtainMessage(MSG_REPORT_PRIVACY_ACCESS, event).sendToTarget();
        }

        @Override
        public void reportDnsEvent(int uid, String hostname, String[] ipAddresses,
                long timestamp) {
            if (!mEnabled) {
                return;
            }
            int callingUid = Binder.getCallingUid();
            if (callingUid < 10000 || callingUid != uid) {
                return;
            }
            // This is called from PrivacyMonitorLog for DNS events that are not
            // captured by netd callback. In practice, the INetdEventCallback covers
            // most DNS events, so this may not be heavily used.
            NetworkAccessEvent event = new NetworkAccessEvent();
            event.packageName = getPackageNameForUid(uid);
            event.uid = uid;
            event.hostname = hostname;
            if (ipAddresses != null && ipAddresses.length > 0) {
                event.ipAddress = ipAddresses[0];
            }
            event.timestamp = timestamp;
            event.eventType = NetworkAccessEvent.EVENT_TYPE_DNS;
            event.isAdDomain = mAdDomainList.isAdDomain(hostname);
            mHandler.obtainMessage(MSG_REPORT_DNS_EVENT, event).sendToTarget();
        }

        @Override
        public void reportConnectEvent(int uid, String ipAddr, int port, long timestamp) {
            if (!mEnabled) {
                return;
            }
            int callingUid = Binder.getCallingUid();
            if (callingUid < 10000 || callingUid != uid) {
                return;
            }
            NetworkAccessEvent event = new NetworkAccessEvent();
            event.packageName = getPackageNameForUid(uid);
            event.uid = uid;
            event.ipAddress = ipAddr;
            event.port = port;
            event.timestamp = timestamp;
            event.eventType = NetworkAccessEvent.EVENT_TYPE_CONNECT;
            mHandler.obtainMessage(MSG_REPORT_CONNECT_EVENT, event).sendToTarget();
        }

        @Override
        public List<PrivacyAccessEvent> getPrivacyAccessEvents(String packageName,
                long startTime, long endTime, int limit) {
            enforceReadPermission();
            if (endTime <= 0) {
                endTime = System.currentTimeMillis();
            }
            if (startTime <= 0) {
                startTime = endTime - 7L * 24 * 60 * 60 * 1000; // default 7 days
            }
            return mDatabase.getPrivacyAccessEvents(packageName, startTime, endTime, limit);
        }

        @Override
        public List<NetworkAccessEvent> getNetworkAccessEvents(String packageName,
                long startTime, long endTime, int limit) {
            enforceReadPermission();
            if (endTime <= 0) {
                endTime = System.currentTimeMillis();
            }
            if (startTime <= 0) {
                startTime = endTime - 7L * 24 * 60 * 60 * 1000;
            }
            return mDatabase.getNetworkAccessEvents(packageName, startTime, endTime, limit);
        }

        @Override
        public List<NetworkAccessEvent> getAdNetworkEvents(long startTime, long endTime,
                int limit) {
            enforceReadPermission();
            if (endTime <= 0) {
                endTime = System.currentTimeMillis();
            }
            if (startTime <= 0) {
                startTime = endTime - 7L * 24 * 60 * 60 * 1000;
            }
            return mDatabase.getAdNetworkEvents(startTime, endTime, limit);
        }

        @Override
        public List<String> getMonitoredPackages() {
            enforceReadPermission();
            return mDatabase.getMonitoredPackages();
        }

        @Override
        public void clearData() {
            enforceReadPermission();
            mHandler.post(() -> {
                synchronized (mLock) {
                    mPrivacyAccessBuffer.clear();
                    mNetworkAccessBuffer.clear();
                    mDatabase.clearAllData();
                }
            });
        }

        @Override
        public void setEnabled(boolean enabled) {
            enforceReadPermission();
            mEnabled = enabled;
            Slog.i(TAG, "Monitoring " + (enabled ? "enabled" : "disabled"));
        }

        @Override
        public boolean isEnabled() {
            enforceReadPermission();
            return mEnabled;
        }
    }
}
