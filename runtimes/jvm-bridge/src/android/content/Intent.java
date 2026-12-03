package android.content;

import android.net.Uri;
import android.os.Bundle;

public class Intent {
    private String action;
    private Uri data;
    private ComponentName component;
    private int flags;

    public Intent() {}
    public Intent(String action) { this.action = action; }
    public Intent(String action, Uri uri) { this.action = action; this.data = uri; }
    public Intent(Context packageContext, Class<?> cls) {
        if (packageContext != null && cls != null) {
            this.component = new ComponentName(packageContext.getPackageName(), cls.getName());
        }
    }

    public Intent setAction(String action) { this.action = action; return this; }
    public String getAction() { return action; }
    public Intent setData(Uri data) { this.data = data; return this; }
    public Uri getData() { return data; }
    public Intent setComponent(ComponentName component) { this.component = component; return this; }
    public ComponentName getComponent() { return component; }
    public Intent addFlags(int flags) { this.flags |= flags; return this; }
    public Intent setFlags(int flags) { this.flags = flags; return this; }
    public int getFlags() { return flags; }
    public Intent putExtra(String name, String value) { return this; }
    public Intent putExtra(String name, boolean value) { return this; }
    public Intent putExtra(String name, int value) { return this; }
    public Intent putExtra(String name, Bundle value) { return this; }
    public Intent setPackage(String packageName) { return this; }
    public Intent setType(String type) { return this; }
    public Intent setDataAndType(Uri data, String type) { this.data = data; return this; }
    public String getStringExtra(String name) { return null; }
}
