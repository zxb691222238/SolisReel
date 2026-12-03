package android.view;

import android.graphics.drawable.Drawable;

public class Window {
    public static final int FEATURE_NO_TITLE = 1;

    private final WindowManager.LayoutParams attributes = new WindowManager.LayoutParams();

    public void setBackgroundDrawable(Drawable drawable) {}
    public void setBackgroundDrawableResource(int resId) {}
    public void setLayout(int width, int height) {}
    public void setGravity(int gravity) {}
    public void setFlags(int flags, int mask) {}
    public void addFlags(int flags) {}
    public void clearFlags(int flags) {}
    public void setSoftInputMode(int mode) {}
    public void setDimAmount(float amount) {}
    public boolean requestFeature(int featureId) { return true; }
    public WindowManager.LayoutParams getAttributes() { return attributes; }
    public void setAttributes(WindowManager.LayoutParams a) {}
    public View getDecorView() { return new View(null); }
}
