package android.app;

import java.util.HashMap;
import java.util.Map;

public final class ActivityThread {
    private static final ActivityThread INSTANCE = new ActivityThread();
    private static final Application APP = new Application();
    private final Map<Object, Object> mActivities = new HashMap<>();

    public static final class ActivityClientRecord {
        public Activity activity = new Activity();
        public boolean paused = false;
    }

    private ActivityThread() {
        mActivities.put("main", new ActivityClientRecord());
    }

    public static ActivityThread currentActivityThread() {
        return INSTANCE;
    }

    public static Application currentApplication() {
        return APP;
    }

    public Application getApplication() {
        return APP;
    }

    public static String currentPackageName() {
        return APP.getPackageName();
    }
}
