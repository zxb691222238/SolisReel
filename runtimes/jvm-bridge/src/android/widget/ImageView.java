package android.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.view.View;

public class ImageView extends View {
    private Bitmap imageBitmap;
    private Drawable imageDrawable;

    public ImageView(Context context) {
        super(context);
    }

    public void setImageBitmap(Bitmap bm) {
        this.imageBitmap = bm;
    }

    public Bitmap getImageBitmap() {
        return imageBitmap;
    }

    public void setImageDrawable(Drawable drawable) {
        this.imageDrawable = drawable;
        if (drawable instanceof android.graphics.drawable.BitmapDrawable) {
            this.imageBitmap = ((android.graphics.drawable.BitmapDrawable) drawable).getBitmap();
        }
    }

    public Drawable getDrawable() {
        return imageDrawable;
    }

    public void setScaleType(ScaleType scaleType) {}

    public enum ScaleType {
        MATRIX, FIT_XY, FIT_START, FIT_CENTER, FIT_END, CENTER, CENTER_CROP, CENTER_INSIDE
    }
}
