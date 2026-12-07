package android.os;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Handler {
    private static final ScheduledExecutorService EXEC = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "solis-android-handler");
        t.setDaemon(true);
        return t;
    });

    public Handler() {}
    public Handler(Looper looper) {}

    public boolean post(Runnable r) {
        if (r != null) EXEC.execute(() -> {
            try {
                r.run();
            } catch (Throwable t) {
                t.printStackTrace(System.err);
            }
        });
        return true;
    }

    public boolean postDelayed(Runnable r, long delayMillis) {
        if (r != null) EXEC.schedule(() -> {
            try {
                r.run();
            } catch (Throwable t) {
                t.printStackTrace(System.err);
            }
        }, Math.max(0L, delayMillis), TimeUnit.MILLISECONDS);
        return true;
    }

    public void removeCallbacks(Runnable r) {}
    public void removeCallbacksAndMessages(Object token) {}
}
