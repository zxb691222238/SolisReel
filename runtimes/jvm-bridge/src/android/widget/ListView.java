package android.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;

public class ListView extends AbsListView {
    public ListView(Context context) {
        super(context);
    }

    public void setAdapter(ListAdapter adapter) {}
    public void setDivider(Drawable divider) {}
    public void setDividerHeight(int height) {}
    public void setChoiceMode(int choiceMode) {}
    public void setSelection(int position) {}
    public void addHeaderView(View v) {}
    public void addFooterView(View v) {}
    public void setOnItemClickListener(OnItemClickListener listener) {}

    public interface OnItemClickListener {
        void onItemClick(Object parent, View view, int position, long id);
    }
}
