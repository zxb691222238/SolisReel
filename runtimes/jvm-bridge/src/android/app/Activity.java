package android.app;

import android.content.ComponentName;
import android.content.Context;
import android.view.View;
import android.view.Window;

public class Activity extends Context {
    private final Window window = new Window();

    public void runOnUiThread(Runnable action) {
        if (action != null) {
            action.run();
        }
    }

    public ComponentName getComponentName() {
        return new ComponentName(getPackageName(), getClass().getName());
    }

    public Window getWindow() {
        return window;
    }

    public View findViewById(int id) {
        return null;
    }

    public boolean isFinishing() {
        return false;
    }

    public boolean isDestroyed() {
        return false;
    }

    public void requestPermissions(String[] permissions, int requestCode) {}

    public boolean shouldShowRequestPermissionRationale(String permission) {
        return false;
    }

    public void finish() {}
}
