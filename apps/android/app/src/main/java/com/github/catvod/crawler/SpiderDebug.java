package com.github.catvod.crawler;

import android.util.Log;

public class SpiderDebug {

    private static final String TAG = "SpiderDebug";

    public static void log(Throwable e) {
        if (e == null) {
            return;
        }
        Log.e(TAG, Log.getStackTraceString(e), e);
    }

    public static void log(String msg) {
        if (msg == null) {
            return;
        }
        Log.d(TAG, msg);
    }
}
