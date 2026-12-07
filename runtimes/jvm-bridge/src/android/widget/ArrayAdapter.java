package android.widget;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

public class ArrayAdapter<T> implements ListAdapter {
    private final Context context;
    private final List<T> items = new ArrayList<>();

    public ArrayAdapter(Context context, int resource) {
        this.context = context;
    }

    public ArrayAdapter(Context context, int resource, T[] objects) {
        this.context = context;
        if (objects != null) {
            this.items.addAll(Arrays.asList(objects));
        }
    }

    public ArrayAdapter(Context context, int resource, List<T> objects) {
        this.context = context;
        if (objects != null) {
            this.items.addAll(objects);
        }
    }

    public void add(T object) { items.add(object); }
    public void addAll(Collection<? extends T> collection) { if (collection != null) items.addAll(collection); }
    public void clear() { items.clear(); }
    public void notifyDataSetChanged() {}
    public Context getContext() { return context; }
    @Override public int getCount() { return items.size(); }
    @Override public Object getItem(int position) { return (position >= 0 && position < items.size()) ? items.get(position) : null; }
    @Override public long getItemId(int position) { return position; }
    @Override public View getView(int position, View convertView, ViewGroup parent) { return convertView; }
    @Override public boolean areAllItemsEnabled() { return true; }
    @Override public boolean isEnabled(int position) { return true; }
}
