package android.os;

public class Looper {
    private static final Looper MAIN = new Looper();
    private final Thread thread = Thread.currentThread();

    public static Looper getMainLooper() { return MAIN; }
    public static Looper myLooper() { return MAIN; }
    public static void prepare() {}
    public static void loop() {}
    public Thread getThread() { return thread; }
    public boolean isCurrentThread() { return Thread.currentThread() == thread; }
    public void quit() {}
    public void quitSafely() {}
}
