package android.os;

import java.io.File;

public class Environment {
    public static final String DIRECTORY_DOWNLOADS = "Download";
    public static final String MEDIA_MOUNTED = "mounted";

    public static String getExternalStorageState() {
        return MEDIA_MOUNTED;
    }

    public static File getExternalStorageDirectory() {
        File dir = new File(System.getProperty("java.io.tmpdir"), "solisreel/sdcard");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static File getExternalStoragePublicDirectory(String type) {
        File dir = new File(getExternalStorageDirectory(), type == null ? "" : type);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }
}
