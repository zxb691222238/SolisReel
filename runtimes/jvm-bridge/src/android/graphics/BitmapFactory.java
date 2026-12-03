package android.graphics;

public class BitmapFactory {
    public static class Options {
        public boolean inJustDecodeBounds;
        public int outWidth;
        public int outHeight;
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length) {
        return new Bitmap();
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length, Options opts) {
        return new Bitmap();
    }
}
