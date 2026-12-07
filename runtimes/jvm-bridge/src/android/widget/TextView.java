package android.widget;

import android.content.Context;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;

public class TextView extends View {
    private CharSequence text = "";
    private CharSequence hint = "";

    public TextView(Context context) {
        super(context);
    }

    public void setText(CharSequence text) { this.text = text == null ? "" : text; }
    public void setText(int resId) { this.text = String.valueOf(resId); }
    public CharSequence getText() { return text; }
    public void append(CharSequence t) { this.text = String.valueOf(this.text) + (t == null ? "" : t); }
    public void setHint(CharSequence hint) { this.hint = hint == null ? "" : hint; }
    public CharSequence getHint() { return hint; }
    public void setTextColor(int color) {}
    public void setTextSize(float size) {}
    public void setTextSize(int unit, float size) {}
    public void setLineSpacing(float add, float mult) {}
    public void setTypeface(android.graphics.Typeface tf) {}
    public void setTypeface(android.graphics.Typeface tf, int style) {}
    public void setMovementMethod(Object method) {}
    public void setGravity(int gravity) {}
    public void setSingleLine(boolean singleLine) {}
    public void setMaxLines(int maxLines) {}
    public void setEllipsize(TextUtils.TruncateAt where) {}
    public void setPadding(int left, int top, int right, int bottom) {}
    public void setOnEditorActionListener(OnEditorActionListener l) {}

    public interface OnEditorActionListener {
        boolean onEditorAction(TextView v, int actionId, KeyEvent event);
    }
}
