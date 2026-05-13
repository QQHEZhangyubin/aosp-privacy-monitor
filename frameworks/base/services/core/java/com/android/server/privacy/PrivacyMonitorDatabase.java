package com.android.server.privacy;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.privacy.PrivacyAccessEvent;
import android.privacy.NetworkAccessEvent;
import android.util.Log;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * SQLite database helper for privacy monitor data.
 *
 * {@hide}
 */
class PrivacyMonitorDatabase extends SQLiteOpenHelper {
    private static final String TAG = "PrivacyMonitorDB";
    private static final String DATABASE_NAME = "/data/system/privacy_monitor.db";
    private static final int DATABASE_VERSION = 1;

    private static final long MAX_DB_SIZE_BYTES = 50 * 1024 * 1024; // 50MB
    private static final long DATA_RETENTION_DAYS = 7;
    private static final long DATA_RETENTION_MS = DATA_RETENTION_DAYS * 24 * 60 * 60 * 1000L;

    // Table: privacy_access
    private static final String TABLE_PRIVACY_ACCESS = "privacy_access";
    private static final String COL_ID = "_id";
    private static final String COL_PACKAGE_NAME = "package_name";
    private static final String COL_UID = "uid";
    private static final String COL_API_NAME = "api_name";
    private static final String COL_CALL_STACK = "call_stack";
    private static final String COL_TIMESTAMP = "timestamp";

    // Table: network_access
    private static final String TABLE_NETWORK_ACCESS = "network_access";
    private static final String COL_HOSTNAME = "hostname";
    private static final String COL_IP_ADDRESS = "ip_address";
    private static final String COL_PORT = "port";
    private static final String COL_EVENT_TYPE = "event_type";
    private static final String COL_IS_AD_DOMAIN = "is_ad_domain";

    PrivacyMonitorDatabase(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
        // Ensure the database file has the correct SELinux label
        android.os.SELinux.restorecon(DATABASE_NAME);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_PRIVACY_ACCESS + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                + COL_PACKAGE_NAME + " TEXT NOT NULL,"
                + COL_UID + " INTEGER NOT NULL,"
                + COL_API_NAME + " TEXT NOT NULL,"
                + COL_CALL_STACK + " TEXT,"
                + COL_TIMESTAMP + " INTEGER NOT NULL"
                + ")");
        db.execSQL("CREATE INDEX idx_privacy_pkg ON " + TABLE_PRIVACY_ACCESS
                + "(" + COL_PACKAGE_NAME + ")");
        db.execSQL("CREATE INDEX idx_privacy_time ON " + TABLE_PRIVACY_ACCESS
                + "(" + COL_TIMESTAMP + ")");

        db.execSQL("CREATE TABLE " + TABLE_NETWORK_ACCESS + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                + COL_PACKAGE_NAME + " TEXT,"
                + COL_UID + " INTEGER NOT NULL,"
                + COL_HOSTNAME + " TEXT,"
                + COL_IP_ADDRESS + " TEXT,"
                + COL_PORT + " INTEGER,"
                + COL_TIMESTAMP + " INTEGER NOT NULL,"
                + COL_EVENT_TYPE + " INTEGER NOT NULL,"
                + COL_IS_AD_DOMAIN + " INTEGER DEFAULT 0"
                + ")");
        db.execSQL("CREATE INDEX idx_network_pkg ON " + TABLE_NETWORK_ACCESS
                + "(" + COL_PACKAGE_NAME + ")");
        db.execSQL("CREATE INDEX idx_network_time ON " + TABLE_NETWORK_ACCESS
                + "(" + COL_TIMESTAMP + ")");
        db.execSQL("CREATE INDEX idx_network_ad ON " + TABLE_NETWORK_ACCESS
                + "(" + COL_IS_AD_DOMAIN + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // No upgrade path for v1
    }

    void insertPrivacyAccessEvent(PrivacyAccessEvent event) {
        if (event == null) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_PACKAGE_NAME, event.packageName);
        values.put(COL_UID, event.uid);
        values.put(COL_API_NAME, event.apiName);
        values.put(COL_CALL_STACK, event.callStack);
        values.put(COL_TIMESTAMP, event.timestamp);
        db.insert(TABLE_PRIVACY_ACCESS, null, values);
    }

    void insertPrivacyAccessEvents(List<PrivacyAccessEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (PrivacyAccessEvent event : events) {
                ContentValues values = new ContentValues();
                values.put(COL_PACKAGE_NAME, event.packageName);
                values.put(COL_UID, event.uid);
                values.put(COL_API_NAME, event.apiName);
                values.put(COL_CALL_STACK, event.callStack);
                values.put(COL_TIMESTAMP, event.timestamp);
                db.insert(TABLE_PRIVACY_ACCESS, null, values);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    void insertNetworkAccessEvent(NetworkAccessEvent event) {
        if (event == null) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_PACKAGE_NAME, event.packageName);
        values.put(COL_UID, event.uid);
        values.put(COL_HOSTNAME, event.hostname);
        values.put(COL_IP_ADDRESS, event.ipAddress);
        values.put(COL_PORT, event.port);
        values.put(COL_TIMESTAMP, event.timestamp);
        values.put(COL_EVENT_TYPE, event.eventType);
        values.put(COL_IS_AD_DOMAIN, event.isAdDomain ? 1 : 0);
        db.insert(TABLE_NETWORK_ACCESS, null, values);
    }

    void insertNetworkAccessEvents(List<NetworkAccessEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (NetworkAccessEvent event : events) {
                ContentValues values = new ContentValues();
                values.put(COL_PACKAGE_NAME, event.packageName);
                values.put(COL_UID, event.uid);
                values.put(COL_HOSTNAME, event.hostname);
                values.put(COL_IP_ADDRESS, event.ipAddress);
                values.put(COL_PORT, event.port);
                values.put(COL_TIMESTAMP, event.timestamp);
                values.put(COL_EVENT_TYPE, event.eventType);
                values.put(COL_IS_AD_DOMAIN, event.isAdDomain ? 1 : 0);
                db.insert(TABLE_NETWORK_ACCESS, null, values);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    List<PrivacyAccessEvent> getPrivacyAccessEvents(String packageName,
            long startTime, long endTime, int limit) {
        List<PrivacyAccessEvent> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String selection = COL_TIMESTAMP + " >= ? AND " + COL_TIMESTAMP + " <= ?";
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(startTime));
        args.add(String.valueOf(endTime));
        if (packageName != null) {
            selection += " AND " + COL_PACKAGE_NAME + " = ?";
            args.add(packageName);
        }
        String limitStr = limit > 0 ? String.valueOf(limit) : null;
        Cursor cursor = db.query(TABLE_PRIVACY_ACCESS, null, selection,
                args.toArray(new String[0]), null, null,
                COL_TIMESTAMP + " DESC", limitStr);
        try {
            while (cursor.moveToNext()) {
                PrivacyAccessEvent event = new PrivacyAccessEvent();
                event.packageName = cursor.getString(cursor.getColumnIndex(COL_PACKAGE_NAME));
                event.uid = cursor.getInt(cursor.getColumnIndex(COL_UID));
                event.apiName = cursor.getString(cursor.getColumnIndex(COL_API_NAME));
                event.callStack = cursor.getString(cursor.getColumnIndex(COL_CALL_STACK));
                event.timestamp = cursor.getLong(cursor.getColumnIndex(COL_TIMESTAMP));
                result.add(event);
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    List<NetworkAccessEvent> getNetworkAccessEvents(String packageName,
            long startTime, long endTime, int limit) {
        List<NetworkAccessEvent> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String selection = COL_TIMESTAMP + " >= ? AND " + COL_TIMESTAMP + " <= ?";
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(startTime));
        args.add(String.valueOf(endTime));
        if (packageName != null) {
            selection += " AND " + COL_PACKAGE_NAME + " = ?";
            args.add(packageName);
        }
        String limitStr = limit > 0 ? String.valueOf(limit) : null;
        Cursor cursor = db.query(TABLE_NETWORK_ACCESS, null, selection,
                args.toArray(new String[0]), null, null,
                COL_TIMESTAMP + " DESC", limitStr);
        try {
            while (cursor.moveToNext()) {
                NetworkAccessEvent event = new NetworkAccessEvent();
                event.packageName = cursor.getString(cursor.getColumnIndex(COL_PACKAGE_NAME));
                event.uid = cursor.getInt(cursor.getColumnIndex(COL_UID));
                event.hostname = cursor.getString(cursor.getColumnIndex(COL_HOSTNAME));
                event.ipAddress = cursor.getString(cursor.getColumnIndex(COL_IP_ADDRESS));
                event.port = cursor.getInt(cursor.getColumnIndex(COL_PORT));
                event.timestamp = cursor.getLong(cursor.getColumnIndex(COL_TIMESTAMP));
                event.eventType = cursor.getInt(cursor.getColumnIndex(COL_EVENT_TYPE));
                event.isAdDomain = cursor.getInt(cursor.getColumnIndex(COL_IS_AD_DOMAIN)) != 0;
                result.add(event);
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    List<NetworkAccessEvent> getAdNetworkEvents(long startTime, long endTime, int limit) {
        List<NetworkAccessEvent> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String selection = COL_TIMESTAMP + " >= ? AND " + COL_TIMESTAMP
                + " <= ? AND " + COL_IS_AD_DOMAIN + " = 1";
        String[] args = {String.valueOf(startTime), String.valueOf(endTime)};
        String limitStr = limit > 0 ? String.valueOf(limit) : null;
        Cursor cursor = db.query(TABLE_NETWORK_ACCESS, null, selection, args,
                null, null, COL_TIMESTAMP + " DESC", limitStr);
        try {
            while (cursor.moveToNext()) {
                NetworkAccessEvent event = new NetworkAccessEvent();
                event.packageName = cursor.getString(cursor.getColumnIndex(COL_PACKAGE_NAME));
                event.uid = cursor.getInt(cursor.getColumnIndex(COL_UID));
                event.hostname = cursor.getString(cursor.getColumnIndex(COL_HOSTNAME));
                event.ipAddress = cursor.getString(cursor.getColumnIndex(COL_IP_ADDRESS));
                event.port = cursor.getInt(cursor.getColumnIndex(COL_PORT));
                event.timestamp = cursor.getLong(cursor.getColumnIndex(COL_TIMESTAMP));
                event.eventType = cursor.getInt(cursor.getColumnIndex(COL_EVENT_TYPE));
                event.isAdDomain = true;
                result.add(event);
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    List<String> getMonitoredPackages() {
        List<String> result = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT DISTINCT package_name FROM ("
                        + "SELECT package_name FROM " + TABLE_PRIVACY_ACCESS
                        + " UNION SELECT package_name FROM " + TABLE_NETWORK_ACCESS
                        + ") WHERE package_name IS NOT NULL ORDER BY package_name", null);
        try {
            while (cursor.moveToNext()) {
                result.add(cursor.getString(0));
            }
        } finally {
            cursor.close();
        }
        return result;
    }

    void clearAllData() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_PRIVACY_ACCESS, null, null);
        db.delete(TABLE_NETWORK_ACCESS, null, null);
    }

    void cleanupOldData() {
        try {
            long cutoff = System.currentTimeMillis() - DATA_RETENTION_MS;
            SQLiteDatabase db = getWritableDatabase();
            int deletedPrivacy = db.delete(TABLE_PRIVACY_ACCESS,
                    COL_TIMESTAMP + " < ?", new String[]{String.valueOf(cutoff)});
            int deletedNetwork = db.delete(TABLE_NETWORK_ACCESS,
                    COL_TIMESTAMP + " < ?", new String[]{String.valueOf(cutoff)});
            if (deletedPrivacy > 0 || deletedNetwork > 0) {
                Log.d(TAG, "Cleaned up " + deletedPrivacy + " privacy events, "
                        + deletedNetwork + " network events older than " + DATA_RETENTION_DAYS
                        + " days");
            }

            // Check database size and trim if needed
            trimDatabaseIfTooLarge(db);
        } catch (Exception e) {
            Log.w(TAG, "Failed to cleanup old data", e);
        }
    }

    private void trimDatabaseIfTooLarge(SQLiteDatabase db) {
        File dbFile = new File(DATABASE_NAME);
        if (!dbFile.exists()) {
            return;
        }
        long size = dbFile.length();
        if (size < MAX_DB_SIZE_BYTES) {
            return;
        }
        Log.w(TAG, "Database size " + size + " exceeds limit " + MAX_DB_SIZE_BYTES
                + ", trimming oldest records");

        // Delete oldest 10% of records from both tables
        db.execSQL("DELETE FROM " + TABLE_PRIVACY_ACCESS + " WHERE " + COL_ID
                + " IN (SELECT " + COL_ID + " FROM " + TABLE_PRIVACY_ACCESS
                + " ORDER BY " + COL_TIMESTAMP + " ASC LIMIT "
                + "(SELECT COUNT(*) / 10 FROM " + TABLE_PRIVACY_ACCESS + "))");
        db.execSQL("DELETE FROM " + TABLE_NETWORK_ACCESS + " WHERE " + COL_ID
                + " IN (SELECT " + COL_ID + " FROM " + TABLE_NETWORK_ACCESS
                + " ORDER BY " + COL_TIMESTAMP + " ASC LIMIT "
                + "(SELECT COUNT(*) / 10 FROM " + TABLE_NETWORK_ACCESS + "))");

        // Vacuum to reclaim space
        db.execSQL("VACUUM");
    }
}
