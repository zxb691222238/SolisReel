package android.content;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import java.io.File;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Context {
    private static final Map<String, SharedPreferences> PREFS = new ConcurrentHashMap<>();
    private final ApplicationInfo applicationInfo = new ApplicationInfo();
    private final Resources resources = new Resources();
    private final PackageManager packageManager = new PackageManager();

    public Context getApplicationContext() {
        return this;
    }

    public ApplicationInfo getApplicationInfo() {
        if (applicationInfo.dataDir == null || applicationInfo.dataDir.isEmpty()) {
            applicationInfo.dataDir = getFilesDir().getAbsolutePath();
        }
        return applicationInfo;
    }

    public String getPackageName() {
        return "com.github.tvbox.osc";
    }

    public File getCacheDir() {
        return ensureDir(new File(System.getProperty("java.io.tmpdir"), "solisreel/cache"));
    }

    public File getCodeCacheDir() {
        return getCacheDir();
    }

    public File getFilesDir() {
        return ensureDir(new File(System.getProperty("java.io.tmpdir"), "solisreel/files"));
    }

    public File getExternalFilesDir(String type) {
        return ensureDir(new File(getFilesDir(), type == null ? "ext" : type));
    }

    public SharedPreferences getSharedPreferences(String name, int mode) {
        return PREFS.computeIfAbsent(name == null ? "default" : name, k -> new SharedPreferences.InMemory());
    }

    public ClassLoader getClassLoader() {
        return Context.class.getClassLoader();
    }

    public Object getSystemService(String name) {
        if ("wifi".equals(name)) {
            return new android.net.wifi.WifiManager();
        }
        if ("connectivity".equals(name)) {
            return new android.net.ConnectivityManager();
        }
        if ("clipboard".equals(name)) {
            return new ClipboardManager();
        }
        return null;
    }

    public int checkSelfPermission(String permission) {
        return 0;
    }

    public int checkCallingOrSelfPermission(String permission) {
        return 0;
    }

    public void startActivity(Intent intent) {
    }

    public Resources getResources() {
        return resources;
    }

    public PackageManager getPackageManager() {
        return packageManager;
    }

    public ContentResolver getContentResolver() {
        return new ContentResolver();
    }

    private static File ensureDir(File dir) {
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }
}
