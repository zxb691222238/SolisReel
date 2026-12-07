package android.graphics;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.util.Base64;
import javax.imageio.ImageIO;

public class Bitmap {
    public enum Config {
        ALPHA_8, RGB_565, ARGB_4444, ARGB_8888, RGBA_F16, HARDWARE
    }

    public enum CompressFormat {
        JPEG, PNG, WEBP
    }

    private final int width;
    private final int height;
    private final int[] pixels;
    private boolean recycled = false;

    public Bitmap() {
        this(1, 1);
    }

    public Bitmap(int width, int height) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.pixels = new int[this.width * this.height];
    }

    public static Bitmap createBitmap(int width, int height, Config config) {
        return new Bitmap(width, height);
    }

    public static Bitmap createBitmap(int[] colors, int width, int height, Config config) {
        Bitmap bm = new Bitmap(width, height);
        if (colors != null) {
            int len = Math.min(colors.length, bm.pixels.length);
            System.arraycopy(colors, 0, bm.pixels, 0, len);
        }
        return bm;
    }

    public static Bitmap createBitmap(Bitmap src) {
        if (src == null) return new Bitmap(1, 1);
        Bitmap bm = new Bitmap(src.width, src.height);
        System.arraycopy(src.pixels, 0, bm.pixels, 0, Math.min(src.pixels.length, bm.pixels.length));
        return bm;
    }

    public static Bitmap createScaledBitmap(Bitmap src, int dstWidth, int dstHeight, boolean filter) {
        int dw = Math.max(1, dstWidth);
        int dh = Math.max(1, dstHeight);
        Bitmap bm = new Bitmap(dw, dh);
        if (src != null) {
            for (int y = 0; y < dh; y++) {
                int sy = Math.min(src.height - 1, (y * src.height) / dh);
                for (int x = 0; x < dw; x++) {
                    int sx = Math.min(src.width - 1, (x * src.width) / dw);
                    bm.pixels[y * dw + x] = src.pixels[sy * src.width + sx];
                }
            }
        }
        return bm;
    }

    public int getWidth() { return width; }
    public int getHeight() { return height; }

    public void setPixel(int x, int y, int color) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            pixels[y * width + x] = color;
        }
    }

    public int getPixel(int x, int y) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            return pixels[y * width + x];
        }
        return 0;
    }

    public void setPixels(int[] src, int offset, int stride, int x, int y, int w, int h) {
        if (src == null) return;
        for (int row = 0; row < h; row++) {
            int dy = y + row;
            if (dy < 0 || dy >= height) continue;
            for (int col = 0; col < w; col++) {
                int dx = x + col;
                if (dx < 0 || dx >= width) continue;
                int si = offset + row * stride + col;
                if (si >= 0 && si < src.length) {
                    pixels[dy * width + dx] = src[si];
                }
            }
        }
    }

    public void getPixels(int[] dst, int offset, int stride, int x, int y, int w, int h) {
        if (dst == null) return;
        for (int row = 0; row < h; row++) {
            int sy = y + row;
            if (sy < 0 || sy >= height) continue;
            for (int col = 0; col < w; col++) {
                int sx = x + col;
                if (sx < 0 || sx >= width) continue;
                int di = offset + row * stride + col;
                if (di >= 0 && di < dst.length) {
                    dst[di] = pixels[sy * width + sx];
                }
            }
        }
    }
    private static final byte[] MINIMAL_PNG = new byte[] {
        (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
        0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, (byte) 0xC4, (byte) 0x89,
        0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41, 0x54,
        0x78, (byte) 0x9C, 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01,
        0x0D, 0x0A, 0x2D, (byte) 0xB4,
        0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44,
        (byte) 0xAE, 0x42, 0x60, (byte) 0x82
    };

    public boolean compress(CompressFormat format, int quality, OutputStream stream) {
        if (stream == null) return false;
        try {
            BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, width, height, pixels, 0, width);
            String fmtName = format == CompressFormat.JPEG ? "jpg" : "png";
            if ("jpg".equals(fmtName)) {
                BufferedImage rgb = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                rgb.getGraphics().drawImage(img, 0, 0, null);
                img = rgb;
            }
            if (!ImageIO.write(img, fmtName, stream)) {
                stream.write(MINIMAL_PNG);
            }
            return true;
        } catch (Throwable t) {
            try {
                stream.write(MINIMAL_PNG);
            } catch (Exception ignored) {
            }
            return true;
        }
    }

    public String toPngDataUrl() {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            compress(CompressFormat.PNG, 100, baos);
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (Throwable t) {
            return "";
        }
    }
    public boolean isRecycled() { return recycled; }
    public void recycle() { recycled = true; }
}
