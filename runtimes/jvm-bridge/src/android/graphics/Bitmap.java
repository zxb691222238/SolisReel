package android.graphics;

import java.io.OutputStream;

public class Bitmap {
    public enum Config {
        ALPHA_8, RGB_565, ARGB_4444, ARGB_8888, RGBA_F16, HARDWARE
    }

    public enum CompressFormat {
        JPEG, PNG, WEBP
    }

    private final int width;
    private final int height;
    private boolean recycled = false;

    public Bitmap() {
        this(1, 1);
    }

    public Bitmap(int width, int height) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
    }

    public static Bitmap createBitmap(int width, int height, Config config) {
        return new Bitmap(width, height);
    }

    public static Bitmap createBitmap(int[] colors, int width, int height, Config config) {
        return new Bitmap(width, height);
    }

    public static Bitmap createBitmap(Bitmap src) {
        return src != null ? new Bitmap(src.width, src.height) : new Bitmap(1, 1);
    }

    public static Bitmap createScaledBitmap(Bitmap src, int dstWidth, int dstHeight, boolean filter) {
        return new Bitmap(dstWidth, dstHeight);
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public void setPixel(int x, int y, int color) {}
    public int getPixel(int x, int y) { return 0; }
    public void setPixels(int[] pixels, int offset, int stride, int x, int y, int width, int height) {}
    public void getPixels(int[] pixels, int offset, int stride, int x, int y, int width, int height) {}
    public boolean compress(CompressFormat format, int quality, OutputStream stream) { return true; }
    public boolean isRecycled() { return recycled; }
    public void recycle() { recycled = true; }
}
