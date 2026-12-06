package android.widget;

import android.content.Context;
import android.view.ViewGroup;

public class AbsListView extends ViewGroup {
    public AbsListView(Context context) {
        super(context);
    }

    public static class LayoutParams extends ViewGroup.LayoutParams {
        public LayoutParams(int width, int height) {
            super(width, height);
        }

        public LayoutParams(int width, int height, int viewType) {
            super(width, height);
        }

        public LayoutParams(ViewGroup.LayoutParams source) {
            super(source != null ? source.width : MATCH_PARENT, source != null ? source.height : WRAP_CONTENT);
        }
    }
}
