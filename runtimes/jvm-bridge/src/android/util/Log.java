package android.util;

public class Log {
    public static int d(String tag, String msg) {
        System.err.println("D/" + tag + ": " + msg);
        return 0;
    }

    public static int d(String tag, String msg, Throwable tr) {
        d(tag, msg);
        if (tr != null) {
            tr.printStackTrace(System.err);
        }
        return 0;
    }

    public static int i(String tag, String msg) {
        System.err.println("I/" + tag + ": " + msg);
        return 0;
    }

    public static int i(String tag, String msg, Throwable tr) {
        i(tag, msg);
        if (tr != null) {
            tr.printStackTrace(System.err);
        }
        return 0;
    }

    public static int w(String tag, String msg) {
        System.err.println("W/" + tag + ": " + msg);
        return 0;
    }

    public static int w(String tag, String msg, Throwable tr) {
        w(tag, msg);
        if (tr != null) {
            tr.printStackTrace(System.err);
        }
        return 0;
    }

    public static int w(String tag, Throwable tr) {
        return w(tag, "", tr);
    }

    public static int e(String tag, String msg) {
        System.err.println("E/" + tag + ": " + msg);
        return 0;
    }

    public static int e(String tag, String msg, Throwable tr) {
        e(tag, msg);
        if (tr != null) {
            tr.printStackTrace(System.err);
        }
        return 0;
    }
}
