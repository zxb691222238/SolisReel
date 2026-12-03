package android.content;

import android.content.pm.PackageManager;
import android.content.res.Resources;

public class ContextWrapper extends Context {
    private final Context base;

    public ContextWrapper(Context base) {
        this.base = base;
    }

    public Context getBaseContext() {
        return base;
    }

    @Override
    public Resources getResources() {
        return base != null ? base.getResources() : super.getResources();
    }

    @Override
    public PackageManager getPackageManager() {
        return base != null ? base.getPackageManager() : super.getPackageManager();
    }
}
