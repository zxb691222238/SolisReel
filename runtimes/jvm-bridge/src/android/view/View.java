package android.view;

import android.content.Context;

public class View {
    public static final int VISIBLE = 0;
    public static final int INVISIBLE = 4;
    public static final int GONE = 8;

    private static final android.os.Handler VIEW_HANDLER = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Context context;
    private int id = -1;
    private int visibility = VISIBLE;
    private boolean clickable = false;
    private boolean enabled = true;
    private Object tag;
    private ViewGroup.LayoutParams layoutParams;
    private OnClickListener onClickListener;

    public View(Context context) {
        this.context = context;
    }

    public Context getContext() { return context; }
    public ViewParent getParent() { return null; }
    public void setId(int id) { this.id = id; }
    public int getId() { return id; }
    public View findViewById(int id) { return this.id == id ? this : null; }
    public void setVisibility(int visibility) { this.visibility = visibility; }
    public int getVisibility() { return visibility; }
    public void setClickable(boolean clickable) { this.clickable = clickable; }
    public boolean isClickable() { return clickable || onClickListener != null; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isEnabled() { return enabled; }
    public void setTag(Object tag) { this.tag = tag; }
    public Object getTag() { return tag; }
    public void setLayoutParams(ViewGroup.LayoutParams params) { this.layoutParams = params; }
    public ViewGroup.LayoutParams getLayoutParams() { return layoutParams; }
    public void setPadding(int left, int top, int right, int bottom) {}
    public void setOnClickListener(OnClickListener l) {
        this.onClickListener = l;
        if (l != null) this.clickable = true;
    }
    public OnClickListener getOnClickListener() { return onClickListener; }
    public boolean performClick() {
        if (onClickListener != null) {
            onClickListener.onClick(this);
            return true;
        }
        return false;
    }
    public void setOnLongClickListener(OnLongClickListener l) {}
    public void setOnFocusChangeListener(OnFocusChangeListener l) {}
    public void setOnTouchListener(OnTouchListener l) {}
    public void setOnKeyListener(OnKeyListener l) {}
    public void addOnAttachStateChangeListener(OnAttachStateChangeListener l) {}
    public void setFocusable(boolean focusable) {}
    public void setFocusableInTouchMode(boolean focusableInTouchMode) {}
    public void setBackground(android.graphics.drawable.Drawable background) {}
    public void setBackgroundColor(int color) {}
    public void requestFocus() {}
    public boolean post(Runnable action) { return VIEW_HANDLER.post(action); }
    public boolean postDelayed(Runnable action, long delayMillis) { return VIEW_HANDLER.postDelayed(action, delayMillis); }

    public interface OnClickListener {
        void onClick(View v);
    }

    public interface OnLongClickListener {
        boolean onLongClick(View v);
    }

    public interface OnFocusChangeListener {
        void onFocusChange(View v, boolean hasFocus);
    }

    public interface OnTouchListener {
        boolean onTouch(View v, MotionEvent event);
    }

    public interface OnKeyListener {
        boolean onKey(View v, int keyCode, KeyEvent event);
    }

    public interface OnAttachStateChangeListener {
        void onViewAttachedToWindow(View v);
        void onViewDetachedFromWindow(View v);
    }

    public static class MeasureSpec {
        public static int getSize(int measureSpec) { return measureSpec & 0x3fffffff; }
        public static int getMode(int measureSpec) { return measureSpec & ~0x3fffffff; }
        public static int makeMeasureSpec(int size, int mode) { return (size & 0x3fffffff) | (mode & ~0x3fffffff); }
    }
}
