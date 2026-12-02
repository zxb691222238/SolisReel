package com.github.catvod.crawler;

public class SpiderDebug {
    public static void log(Throwable th) {
        if (th != null) {
            System.err.println("[SpiderDebug] " + th);
        }
    }

    public static void log(String msg) {
        if (msg != null && !msg.isEmpty()) {
            System.out.println("[SpiderDebug] " + msg);
        }
    }
}
