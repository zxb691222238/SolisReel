package android.view;

import android.content.Context;

public class View {
    private final Context context;

    public View(Context context) {
        this.context = context;
    }

    public Context getContext() { return context; }
    public ViewParent getParent() { return null; }
    public void setVisibility(int visibility) {}
    public void setOnClickListener(OnClickListener l) {}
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
