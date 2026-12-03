package android.app;

import android.content.ComponentName;
import android.content.Context;

public class Activity extends Context {
    public void runOnUiThread(Runnable action) {
        if (action != null) {
            action.run();
        }
    }

    public ComponentName getComponentName() {
        return new ComponentName(getPackageName(), getClass().getName());
    }

    public boolean isFinishing() {
        return false;
    }

    public boolean isDestroyed() {
        return false;
    }
}
