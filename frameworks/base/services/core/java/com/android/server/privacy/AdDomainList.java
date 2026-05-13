package com.android.server.privacy;

import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Maintains a list of known advertising/tracking domains.
 * Built-in list covers major ad SDKs, with optional external file extension.
 *
 * {@hide}
 */
class AdDomainList {
    private static final String TAG = "AdDomainList";
    private static final String EXTERNAL_DOMAIN_FILE = "/data/system/privacy_monitor_ad_domains.txt";

    private final Set<String> mAdDomains = new HashSet<>();

    AdDomainList() {
        loadBuiltInDomains();
        loadExternalDomains();
    }

    private void loadBuiltInDomains() {
        String[] domains = {
                // Google Ads
                "doubleclick.net",
                "googleadservices.com",
                "googlesyndication.com",
                "google-analytics.com",
                "admob.com",
                "app-measurement.com",
                "googleads.g.doubleclick.net",
                "pagead2.googlesyndication.com",
                "googleusercontent.com",
                "googletagmanager.com",
                // Facebook
                "facebook.com",
                "graph.facebook.com",
                "fbcdn.net",
                "connect.facebook.net",
                // Chinese ad platforms
                "umeng.com",
                "umengcloud.com",
                "umtrack.com",
                "adview.cn",
                "miaozhen.com",
                "toutiao.com",
                "pangle.io",
                "pangolin-sdk-toutiao.com",
                "gdt.qq.com",
                "qq.com",
                "baidu.com",
                "pos.baidu.com",
                "cpro.baidu.com",
                // Attribution / Analytics
                "appsflyer.com",
                "adjust.com",
                "branch.io",
                "kochava.com",
                "mixpanel.com",
                "segment.io",
                "amplitude.com",
                "firebaseio.com",
                "crashlytics.com",
                // Other major ad networks
                "flurry.com",
                "inmobi.com",
                "unity3d.com",
                "applovin.com",
                "chartboost.com",
                "vungle.com",
                "ironsource.com",
                "mopub.com",
                "tapjoy.com",
                "adcolony.com",
                "supersonicads.com",
                "startapp.com",
                "admarvel.com",
                "millennialmedia.com",
                "pubmatic.com",
                "openx.net",
                "rubiconproject.com",
                "appnexus.com",
                "criteo.com",
                "taboola.com",
                "outbrain.com",
        };
        mAdDomains.addAll(Arrays.asList(domains));
    }

    private void loadExternalDomains() {
        File file = new File(EXTERNAL_DOMAIN_FILE);
        if (!file.exists()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim().toLowerCase();
                if (!line.isEmpty() && !line.startsWith("#")) {
                    mAdDomains.add(line);
                }
            }
            Log.i(TAG, "Loaded " + mAdDomains.size() + " ad domains from external file");
        } catch (IOException e) {
            Log.w(TAG, "Failed to load external ad domains", e);
        }
    }

    boolean isAdDomain(String hostname) {
        if (hostname == null) {
            return false;
        }
        String lower = hostname.toLowerCase();
        for (String adDomain : mAdDomains) {
            if (lower.equals(adDomain) || lower.endsWith("." + adDomain)) {
                return true;
            }
        }
        return false;
    }
}
