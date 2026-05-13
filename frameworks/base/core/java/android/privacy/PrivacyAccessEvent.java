package android.privacy;

import android.os.Parcel;
import android.os.Parcelable;

/** {@hide} */
public final class PrivacyAccessEvent implements Parcelable {
    public String packageName;
    public int uid;
    public String apiName;
    public String callStack;
    public long timestamp;

    public PrivacyAccessEvent() {
    }

    public PrivacyAccessEvent(String packageName, int uid, String apiName,
            String callStack, long timestamp) {
        this.packageName = packageName;
        this.uid = uid;
        this.apiName = apiName;
        this.callStack = callStack;
        this.timestamp = timestamp;
    }

    private PrivacyAccessEvent(Parcel in) {
        packageName = in.readString();
        uid = in.readInt();
        apiName = in.readString();
        callStack = in.readString();
        timestamp = in.readLong();
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(packageName);
        dest.writeInt(uid);
        dest.writeString(apiName);
        dest.writeString(callStack);
        dest.writeLong(timestamp);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    public static final Creator<PrivacyAccessEvent> CREATOR = new Creator<PrivacyAccessEvent>() {
        @Override
        public PrivacyAccessEvent createFromParcel(Parcel in) {
            return new PrivacyAccessEvent(in);
        }

        @Override
        public PrivacyAccessEvent[] newArray(int size) {
            return new PrivacyAccessEvent[size];
        }
    };
}
