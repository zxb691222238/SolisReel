package android.content.pm;

public class PackageManager {
    public static final int GET_SIGNATURES = 64;
    public static final int GET_META_DATA = 128;
    public static final int PERMISSION_GRANTED = 0;

    public static class NameNotFoundException extends Exception {
        public NameNotFoundException() { super(); }
        public NameNotFoundException(String name) { super(name); }
    }

    public PackageInfo getPackageInfo(String packageName, int flags) throws NameNotFoundException {
        PackageInfo info = new PackageInfo();
        if (packageName != null) {
            info.packageName = packageName;
        }
        return info;
    }

    public ApplicationInfo getApplicationInfo(String packageName, int flags) throws NameNotFoundException {
        ApplicationInfo info = new ApplicationInfo();
        if (packageName != null) {
            info.packageName = packageName;
        }
        return info;
    }

    public PackageInfo getPackageArchiveInfo(String archiveFilePath, int flags) {
        return new PackageInfo();
    }

    public int checkPermission(String permName, String pkgName) {
        return PERMISSION_GRANTED;
    }

    public boolean hasSystemFeature(String name) {
        return false;
    }
}
