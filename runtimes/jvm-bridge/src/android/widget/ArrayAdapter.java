package android.widget;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import java.util.List;

public class ArrayAdapter<T> implements ListAdapter {
    private final Context context;

    public ArrayAdapter(Context context, int resource) {
        this.context = context;
    }

    public ArrayAdapter(Context context, int resource, T[] objects) {
        this.context = context;
    }

    public ArrayAdapter(Context context, int resource, List<T> objects) {
        this.context = context;
    }

    public Context getContext() { return context; }
    @Override public int getCount() { return 0; }
    @Override public Object getItem(int position) { return null; }
    @Override public long getItemId(int position) { return position; }
    @Override public View getView(int position, View convertView, ViewGroup parent) { return convertView; }
    @Override public boolean areAllItemsEnabled() { return true; }
    @Override public boolean isEnabled(int position) { return true; }
}
