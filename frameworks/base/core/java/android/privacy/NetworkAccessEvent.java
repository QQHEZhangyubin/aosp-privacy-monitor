package android.privacy;

import android.os.Parcel;
import android.os.Parcelable;

/** {@hide} */
public final class NetworkAccessEvent implements Parcelable {
    public static final int EVENT_TYPE_DNS = 0;
    public static final int EVENT_TYPE_CONNECT = 1;

    public String packageName;
    public int uid;
    public String hostname;
    public String ipAddress;
    public int port;
    public long timestamp;
    public int eventType;
    public boolean isAdDomain;

    public NetworkAccessEvent() {
    }

    public NetworkAccessEvent(String packageName, int uid, String hostname,
            String ipAddress, int port, long timestamp, int eventType, boolean isAdDomain) {
        this.packageName = packageName;
        this.uid = uid;
        this.hostname = hostname;
        this.ipAddress = ipAddress;
        this.port = port;
        this.timestamp = timestamp;
        this.eventType = eventType;
        this.isAdDomain = isAdDomain;
    }

    private NetworkAccessEvent(Parcel in) {
        packageName = in.readString();
        uid = in.readInt();
        hostname = in.readString();
        ipAddress = in.readString();
        port = in.readInt();
        timestamp = in.readLong();
        eventType = in.readInt();
        isAdDomain = in.readInt() != 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(packageName);
        dest.writeInt(uid);
        dest.writeString(hostname);
        dest.writeString(ipAddress);
        dest.writeInt(port);
        dest.writeLong(timestamp);
        dest.writeInt(eventType);
        dest.writeInt(isAdDomain ? 1 : 0);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<NetworkAccessEvent> CREATOR = new Creator<NetworkAccessEvent>() {
        @Override
        public NetworkAccessEvent createFromParcel(Parcel in) {
            return new NetworkAccessEvent(in);
        }

        @Override
        public NetworkAccessEvent[] newArray(int size) {
            return new NetworkAccessEvent[size];
        }
    };
}
