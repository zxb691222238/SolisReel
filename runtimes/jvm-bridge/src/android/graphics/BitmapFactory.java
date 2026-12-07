package android.graphics;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;

public class BitmapFactory {
    public static class Options {
        public boolean inJustDecodeBounds;
        public int outWidth;
        public int outHeight;
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length) {
        return decodeByteArray(data, offset, length, null);
    }

    public static Bitmap decodeByteArray(byte[] data, int offset, int length, Options opts) {
        if (data == null || length <= 0 || offset < 0 || offset + length > data.length) {
            return new Bitmap();
        }
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(data, offset, length));
            if (img == null) {
                return new Bitmap();
            }
            int w = Math.max(1, img.getWidth());
            int h = Math.max(1, img.getHeight());
            if (opts != null) {
                opts.outWidth = w;
                opts.outHeight = h;
                if (opts.inJustDecodeBounds) {
                    return null;
                }
            }
            int[] pixels = new int[w * h];
            img.getRGB(0, 0, w, h, pixels, 0, w);
            return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888);
        } catch (Throwable t) {
            return new Bitmap();
        }
    }
}
