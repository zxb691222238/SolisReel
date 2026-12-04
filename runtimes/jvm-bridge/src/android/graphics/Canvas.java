package android.graphics;

public class Canvas {
    private Bitmap bitmap;

    public Canvas() {}
    public Canvas(Bitmap bitmap) {
        this.bitmap = bitmap;
    }

    public void setBitmap(Bitmap bitmap) { this.bitmap = bitmap; }
    public int getWidth() { return bitmap != null ? bitmap.getWidth() : 1; }
    public int getHeight() { return bitmap != null ? bitmap.getHeight() : 1; }
    public void drawColor(int color) {}
    public void drawRGB(int r, int g, int b) {}
    public void drawARGB(int a, int r, int g, int b) {}
    public void drawRect(float left, float top, float right, float bottom, Paint paint) {}
    public void drawRect(RectF rect, Paint paint) {}
    public void drawRect(Rect r, Paint paint) {}
    public void drawRoundRect(RectF rect, float rx, float ry, Paint paint) {}
    public void drawRoundRect(float left, float top, float right, float bottom, float rx, float ry, Paint paint) {}
    public void drawCircle(float cx, float cy, float radius, Paint paint) {}
    public void drawOval(RectF oval, Paint paint) {}
    public void drawOval(float left, float top, float right, float bottom, Paint paint) {}
    public void drawArc(RectF oval, float startAngle, float sweepAngle, boolean useCenter, Paint paint) {}
    public void drawArc(float left, float top, float right, float bottom, float startAngle, float sweepAngle, boolean useCenter, Paint paint) {}
    public void drawPaint(Paint paint) {}
    public void drawPoint(float x, float y, Paint paint) {}
    public void drawPoints(float[] pts, Paint paint) {}
    public void drawLine(float startX, float startY, float stopX, float stopY, Paint paint) {}
    public void drawLines(float[] pts, Paint paint) {}
    public void drawPath(Path path, Paint paint) {}
    public void drawText(String text, float x, float y, Paint paint) {}
    public void drawText(String text, int start, int end, float x, float y, Paint paint) {}
    public void drawText(CharSequence text, int start, int end, float x, float y, Paint paint) {}
    public void drawBitmap(Bitmap bitmap, float left, float top, Paint paint) {}
    public void drawBitmap(Bitmap bitmap, Rect src, Rect dst, Paint paint) {}
    public void drawBitmap(Bitmap bitmap, Rect src, RectF dst, Paint paint) {}
    public int save() { return 1; }
    public int saveLayer(RectF bounds, Paint paint) { return 1; }
    public int saveLayer(float left, float top, float right, float bottom, Paint paint) { return 1; }
    public void restore() {}
    public void restoreToCount(int saveCount) {}
    public void translate(float dx, float dy) {}
    public void scale(float sx, float sy) {}
    public void scale(float sx, float sy, float px, float py) {}
    public void rotate(float degrees) {}
    public void rotate(float degrees, float px, float py) {}
    public boolean clipRect(RectF rect) { return true; }
    public boolean clipRect(Rect rect) { return true; }
    public boolean clipRect(float left, float top, float right, float bottom) { return true; }
    public boolean clipRect(int left, int top, int right, int bottom) { return true; }
    public boolean clipPath(Path path) { return true; }
}
