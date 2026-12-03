package android.graphics;

public class Color {
    public static final int BLACK = 0xFF000000;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int TRANSPARENT = 0x00000000;
    public static final int RED = 0xFFFF0000;
    public static final int GREEN = 0xFF00FF00;
    public static final int BLUE = 0xFF0000FF;
    public static final int GRAY = 0xFF888888;

    public static int parseColor(String colorString) {
        if (colorString == null || colorString.isEmpty()) return BLACK;
        String s = colorString.startsWith("#") ? colorString.substring(1) : colorString;
        try {
            long val = Long.parseLong(s, 16);
            if (s.length() == 6) val |= 0xFF000000L;
            return (int) val;
        } catch (NumberFormatException e) {
            return BLACK;
        }
    }

    public static int argb(int alpha, int red, int green, int blue) {
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    public static int rgb(int red, int green, int blue) {
        return (0xFF << 24) | (red << 16) | (green << 8) | blue;
    }
}
