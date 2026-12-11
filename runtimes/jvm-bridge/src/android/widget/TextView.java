package android.widget;

import android.content.Context;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;

public class TextView extends View {
    private CharSequence text = "";
    private CharSequence hint = "";
    private float textSize = 14f;
    private int textColor = 0xFF000000;
    private int gravity = 0;

    public TextView(Context context) {
        super(context);
    }

    public void setText(CharSequence text) { this.text = text == null ? "" : text; }
    public void setText(int resId) { this.text = String.valueOf(resId); }
    public CharSequence getText() { return text; }
    public void append(CharSequence t) { this.text = String.valueOf(this.text) + (t == null ? "" : t); }
    public void setHint(CharSequence hint) { this.hint = hint == null ? "" : hint; }
    public CharSequence getHint() { return hint; }
    public void setTextColor(int color) { this.textColor = color; }
    public int getCurrentTextColor() { return textColor; }
    public void setTextSize(float size) { this.textSize = size; }
    public void setTextSize(int unit, float size) { this.textSize = size; }
    public float getTextSize() { return textSize; }
    public void setLineSpacing(float add, float mult) {}
    public void setTypeface(android.graphics.Typeface tf) {}
    public void setTypeface(android.graphics.Typeface tf, int style) {}
    public void setMovementMethod(Object method) {}
    public void setGravity(int gravity) { this.gravity = gravity; }
    public int getGravity() { return gravity; }
    public void setSingleLine(boolean singleLine) {}
    public void setMaxLines(int maxLines) {}
    public void setEllipsize(TextUtils.TruncateAt where) {}
    public void setPadding(int left, int top, int right, int bottom) {}
    public void setTextIsSelectable(boolean selectable) {}
    public void setAutoLinkMask(int mask) {}
    public void setLinksClickable(boolean whether) {}
    public void setIncludeFontPadding(boolean includepad) {}
    public void setAllCaps(boolean allCaps) {}
    public void setMinHeight(int minPixels) {}
    public void setMinWidth(int minPixels) {}
    public void setTextAlignment(int textAlignment) {}
    public void setOnEditorActionListener(OnEditorActionListener l) {}

    public interface OnEditorActionListener {
        boolean onEditorAction(TextView v, int actionId, KeyEvent event);
    }
}
