package android.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;

public class ListView extends AbsListView {
    public static final int CHOICE_MODE_NONE = 0;
    public static final int CHOICE_MODE_SINGLE = 1;
    public static final int CHOICE_MODE_MULTIPLE = 2;

    private ListAdapter adapter;
    private OnItemClickListener itemClickListener;
    private int checkedItemPosition = -1;

    public ListView(Context context) {
        super(context);
    }

    public void setAdapter(ListAdapter adapter) { this.adapter = adapter; }
    public ListAdapter getAdapter() { return adapter; }
    public void setDivider(Drawable divider) {}
    public void setDividerHeight(int height) {}
    public void setChoiceMode(int choiceMode) {}
    public void setSelection(int position) {}
    public void setItemChecked(int position, boolean value) {
        if (value) {
            this.checkedItemPosition = position;
        } else if (this.checkedItemPosition == position) {
            this.checkedItemPosition = -1;
        }
    }
    public int getCheckedItemPosition() { return checkedItemPosition; }
    public void addHeaderView(View v) {}
    public void addFooterView(View v) {}
    public void setOnItemClickListener(OnItemClickListener listener) { this.itemClickListener = listener; }
    public OnItemClickListener getOnItemClickListener() { return itemClickListener; }
    public void performItemClick(int position) {
        if (itemClickListener != null) {
            itemClickListener.onItemClick(this, null, position, position);
        }
    }

    public interface OnItemClickListener {
        void onItemClick(Object parent, View view, int position, long id);
    }
}
