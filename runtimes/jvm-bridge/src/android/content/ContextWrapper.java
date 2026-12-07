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

    @Override
    public int checkSelfPermission(String permission) {
        return base != null ? base.checkSelfPermission(permission) : 0;
    }

    @Override
    public int checkCallingOrSelfPermission(String permission) {
        return base != null ? base.checkCallingOrSelfPermission(permission) : 0;
    }
}
