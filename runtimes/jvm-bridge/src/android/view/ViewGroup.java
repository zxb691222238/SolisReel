package android.view;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;

public class ViewGroup extends View {
    private final List<View> children = new ArrayList<>();

    public ViewGroup(Context context) {
        super(context);
    }

    public void addView(View child) {
        if (child != null) children.add(child);
    }

    public void addView(View child, LayoutParams params) {
        if (child != null) {
            child.setLayoutParams(params);
            children.add(child);
        }
    }

    public void addView(View child, int index) {
        if (child != null) {
            int pos = Math.max(0, Math.min(index, children.size()));
            children.add(pos, child);
        }
    }

    public void addView(View child, int index, LayoutParams params) {
        if (child != null) {
            child.setLayoutParams(params);
            int pos = Math.max(0, Math.min(index, children.size()));
            children.add(pos, child);
        }
    }

    public void addView(View child, int width, int height) {
        addView(child, new LayoutParams(width, height));
    }

    public void removeView(View child) { children.remove(child); }
    public void removeAllViews() { children.clear(); }
    public int getChildCount() { return children.size(); }
    public View getChildAt(int index) {
        return (index >= 0 && index < children.size()) ? children.get(index) : null;
    }

    @Override
    public View findViewById(int id) {
        View self = super.findViewById(id);
        if (self != null) return self;
        for (View child : children) {
            View found = child.findViewById(id);
            if (found != null) return found;
        }
        return null;
    }

    public static class LayoutParams {
        public static final int MATCH_PARENT = -1;
        public static final int WRAP_CONTENT = -2;
        public int width;
        public int height;

        public LayoutParams(int width, int height) {
            this.width = width;
            this.height = height;
        }
    }

    public static class MarginLayoutParams extends LayoutParams {
        public int leftMargin;
        public int topMargin;
        public int rightMargin;
        public int bottomMargin;

        public MarginLayoutParams(int width, int height) {
            super(width, height);
        }

        public void setMargins(int left, int top, int right, int bottom) {
            this.leftMargin = left;
            this.topMargin = top;
            this.rightMargin = right;
            this.bottomMargin = bottom;
        }
    }
}
