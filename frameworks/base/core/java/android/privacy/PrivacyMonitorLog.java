package android.privacy;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.util.Log;

/**
 * Static helper class for logging privacy API access events.
 * This class is called from framework APIs and reports access to PrivacyMonitorService.
 *
 * {@hide}
 */
public final class PrivacyMonitorLog {
    private static final String TAG = "PrivacyMonitorLog";
    private static final int MAX_STACK_DEPTH = 10;

    private static IPrivacyMonitorService sService;
    private static android.content.pm.IPackageManager sPackageManager;
    private static final Object sLock = new Object();

    private PrivacyMonitorLog() {
    }

    /**
     * Log a privacy API access event.
     * This method is designed to be called from framework APIs and is
     * fully wrapped in try-catch to ensure it never affects normal functionality.
     */
    public static void logAccess(String apiName) {
        try {
            int uid = Binder.getCallingUid();
            if (uid < 10000) {
                // Skip system UIDs
                return;
            }

            String packageName = getPackageNameForUid(uid);
            if (packageName == null) {
                packageName = String.valueOf(uid);
            }

            String callStack = getCallStack();
            long timestamp = System.currentTimeMillis();

            IPrivacyMonitorService service = getService();
            if (service != null) {
                service.reportPrivacyAccess(packageName, uid, apiName, callStack, timestamp);
            }
        } catch (Throwable t) {
            // Silently ignore all errors to never affect normal functionality
            if (Log.isLoggable(TAG, Log.DEBUG)) {
                Log.d(TAG, "Failed to log privacy access", t);
            }
        }
    }

    private static IPrivacyMonitorService getService() {
        synchronized (sLock) {
            if (sService != null) {
                try {
                    sService.asBinder().pingBinder();
                    return sService;
                } catch (Exception e) {
                    sService = null;
                }
            }
            android.os.IBinder binder = ServiceManager.getService(Context.PRIVACY_MONITOR_SERVICE);
            if (binder != null) {
                sService = IPrivacyMonitorService.Stub.asInterface(binder);
            }
            return sService;
        }
    }

    private static String getPackageNameForUid(int uid) {
        try {
            android.content.pm.IPackageManager pm = getPackageManager();
            if (pm != null) {
                String[] packages = pm.getPackagesForUid(uid);
                if (packages != null && packages.length > 0) {
                    return packages[0];
                }
            }
        } catch (RemoteException e) {
            // Ignore
        }
        return null;
    }

    private static android.content.pm.IPackageManager getPackageManager() {
        synchronized (sLock) {
            if (sPackageManager != null) {
                try {
                    sPackageManager.asBinder().pingBinder();
                    return sPackageManager;
                } catch (Exception e) {
                    sPackageManager = null;
                }
            }
            android.os.IBinder pmBinder = ServiceManager.getService("package");
            if (pmBinder != null) {
                sPackageManager = android.content.pm.IPackageManager.Stub.asInterface(pmBinder);
            }
            return sPackageManager;
        }
    }

    private static String getCallStack() {
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        StringBuilder sb = new StringBuilder();
        // Skip: getStackTrace, getCallStack, logAccess, and the API method itself
        int skip = 4;
        int count = 0;
        for (int i = skip; i < stack.length && count < MAX_STACK_DEPTH; i++) {
            StackTraceElement e = stack[i];
            String className = e.getClassName();
            // Skip system framework frames for cleaner output
            if (className.startsWith("android.privacy.PrivacyMonitorLog")) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append(className).append(".").append(e.getMethodName())
                    .append("(").append(e.getFileName()).append(":")
                    .append(e.getLineNumber()).append(")");
            count++;
        }
        return sb.toString();
    }
}
