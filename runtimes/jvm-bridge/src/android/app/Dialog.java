package android.app;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;

public class Dialog implements DialogInterface {
    private final Context context;

    public Dialog(Context context) {
        this.context = context;
    }

    public Dialog(Context context, int themeResId) {
        this.context = context;
    }

    public Context getContext() { return context; }
    public void show() {}
    @Override public void dismiss() {}
    @Override public void cancel() {}
    public boolean isShowing() { return false; }
    public void setCancelable(boolean flag) {}
    public void setCanceledOnTouchOutside(boolean cancel) {}
    public void setTitle(CharSequence title) {}
    public void setContentView(View view) {}
    public void setOnDismissListener(OnDismissListener listener) {}
    public void setOnCancelListener(OnCancelListener listener) {}
    public void setOnShowListener(OnShowListener listener) {}
    public void setOnKeyListener(OnKeyListener listener) {}
}
