package android.privacy;

import java.util.List;
import android.privacy.PrivacyAccessEvent;
import android.privacy.NetworkAccessEvent;

/** {@hide} */
interface IPrivacyMonitorService {
    // Report interfaces (internal use only)
    void reportPrivacyAccess(String packageName, int uid, String apiName,
            String callStack, long timestamp);
    void reportDnsEvent(int uid, String hostname, in String[] ipAddresses, long timestamp);
    void reportConnectEvent(int uid, String ipAddr, int port, long timestamp);

    // Query interfaces (requires READ_PRIVACY_MONITOR permission)
    List<PrivacyAccessEvent> getPrivacyAccessEvents(String packageName,
            long startTime, long endTime, int limit);
    List<NetworkAccessEvent> getNetworkAccessEvents(String packageName,
            long startTime, long endTime, int limit);
    List<NetworkAccessEvent> getAdNetworkEvents(long startTime, long endTime, int limit);
    List<String> getMonitoredPackages();

    // Management interfaces
    void clearData();
    void setEnabled(boolean enabled);
    boolean isEnabled();
}
