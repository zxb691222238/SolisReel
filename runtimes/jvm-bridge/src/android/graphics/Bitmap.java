package android.graphics;

public class Bitmap {
    public enum Config {
        ALPHA_8, RGB_565, ARGB_4444, ARGB_8888
    }

    public enum CompressFormat {
        JPEG, PNG, WEBP
    }

    public int getWidth() { return 1; }
    public int getHeight() { return 1; }
    public boolean isRecycled() { return false; }
    public void recycle() {}
}
