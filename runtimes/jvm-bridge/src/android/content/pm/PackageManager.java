package android.content.pm;

public class PackageManager {
    public static final int GET_SIGNATURES = 64;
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
}
