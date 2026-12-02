package android.os;

public class SystemClock {
    public static long elapsedRealtime() { return System.currentTimeMillis(); }
    public static long uptimeMillis() { return System.currentTimeMillis(); }
    public static void sleep(long ms) {
        try { Thread.sleep(Math.max(0L, ms)); } catch (InterruptedException ignored) {}
    }
}
