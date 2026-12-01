package android.content;

import java.io.File;

public class Context {
    public Context getApplicationContext() {
        return this;
    }

    public String getPackageName() {
        return "com.solisreel.desktop";
    }

    public File getCacheDir() {
        return ensureDir(new File(System.getProperty("java.io.tmpdir"), "solisreel"));
    }

    public File getFilesDir() {
        return ensureDir(new File(System.getProperty("java.io.tmpdir"), "solisreel"));
    }

    private static File ensureDir(File dir) {
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }
}
