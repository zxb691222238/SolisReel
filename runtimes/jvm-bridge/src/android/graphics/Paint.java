package android.graphics;

public class Paint {
    public static final int ANTI_ALIAS_FLAG = 1;
    public static final int FILTER_BITMAP_FLAG = 2;

    public enum Style { FILL, STROKE, FILL_AND_STROKE }
    public enum Align { LEFT, CENTER, RIGHT }
    public enum Cap { BUTT, ROUND, SQUARE }
    public enum Join { MITER, ROUND, BEVEL }

    public static class FontMetrics {
        public float top = -16f;
        public float ascent = -14f;
        public float descent = 4f;
        public float bottom = 6f;
        public float leading = 0f;
    }

    private float textSize = 14f;
    private int color = 0xFFFFFFFF;
    private Style style = Style.FILL;
    private Align align = Align.LEFT;
    private Typeface typeface = Typeface.DEFAULT;
    private Shader shader = null;

    public Paint() {}
    public Paint(int flags) {}
    public Paint(Paint paint) {}

    public void reset() {}
    public void set(Paint src) {}
    public void setFlags(int flags) {}
    public int getFlags() { return 0; }
    public void setAntiAlias(boolean aa) {}
    public void setFilterBitmap(boolean filter) {}
    public void setDither(boolean dither) {}
    public void setSubpixelText(boolean subpixelText) {}
    public void setUnderlineText(boolean underlineText) {}
    public void setStrikeThruText(boolean strikeThruText) {}
    public void setColor(int color) { this.color = color; }
    public int getColor() { return color; }
    public void setAlpha(int a) {}
    public int getAlpha() { return (color >>> 24) & 0xFF; }
    public void setARGB(int a, int r, int g, int b) { this.color = (a << 24) | (r << 16) | (g << 8) | b; }
    public void setStyle(Style style) { this.style = style; }
    public Style getStyle() { return style; }
    public void setStrokeWidth(float width) {}
    public float getStrokeWidth() { return 1f; }
    public void setStrokeMiter(float miter) {}
    public void setStrokeCap(Cap cap) {}
    public void setStrokeJoin(Join join) {}
    public Shader setShader(Shader shader) { this.shader = shader; return shader; }
    public Shader getShader() { return shader; }
    public void setTextSize(float textSize) { this.textSize = textSize; }
    public float getTextSize() { return textSize; }
    public void setTextAlign(Align align) { this.align = align; }
    public Align getTextAlign() { return align; }
    public Typeface setTypeface(Typeface typeface) { this.typeface = typeface; return typeface; }
    public Typeface getTypeface() { return typeface; }
    public void setFakeBoldText(boolean fakeBoldText) {}
    public void setShadowLayer(float radius, float dx, float dy, int shadowColor) {}
    public float measureText(String text) { return text == null ? 0f : text.length() * textSize * 0.6f; }
    public void getTextBounds(String text, int start, int end, Rect bounds) {
        if (bounds != null) {
            int len = text == null ? 0 : Math.max(0, Math.min(end, text.length()) - Math.max(0, start));
            bounds.left = 0;
            bounds.top = -(int) textSize;
            bounds.right = (int) (len * textSize * 0.6f);
            bounds.bottom = 4;
        }
    }
    public FontMetrics getFontMetrics() { return new FontMetrics(); }
    public float ascent() { return -textSize * 0.85f; }
    public float descent() { return textSize * 0.2f; }
}
