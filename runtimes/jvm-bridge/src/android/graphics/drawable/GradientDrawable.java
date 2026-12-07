package android.graphics.drawable;

public class GradientDrawable extends Drawable {
    public static final int RECTANGLE = 0;
    public static final int OVAL = 1;
    public static final int LINE = 2;
    public static final int RING = 3;

    public enum Orientation {
        TOP_BOTTOM, TR_BL, RIGHT_LEFT, BR_TL, BOTTOM_TOP, BL_TR, LEFT_RIGHT, TL_BR
    }

    public GradientDrawable() {}
    public GradientDrawable(Orientation orientation, int[] colors) {}
    public void setShape(int shape) {}
    public void setColor(int argb) {}
    public void setColors(int[] colors) {}
    public void setCornerRadius(float radius) {}
    public void setCornerRadii(float[] radii) {}
    public void setStroke(int width, int color) {}
    public void setSize(int width, int height) {}
}
