package android.graphics;

public class Typeface {
    public static final Typeface DEFAULT = new Typeface(0);
    public static final Typeface DEFAULT_BOLD = new Typeface(1);
    public static final Typeface SANS_SERIF = new Typeface(0);
    public static final Typeface SERIF = new Typeface(0);
    public static final Typeface MONOSPACE = new Typeface(0);

    public static final int NORMAL = 0;
    public static final int BOLD = 1;
    public static final int ITALIC = 2;
    public static final int BOLD_ITALIC = 3;

    private final int style;

    public Typeface() {
        this(NORMAL);
    }

    private Typeface(int style) {
        this.style = style;
    }

    public static Typeface create(Typeface family, int style) {
        return style == BOLD ? DEFAULT_BOLD : new Typeface(style);
    }

    public static Typeface create(String familyName, int style) {
        return style == BOLD ? DEFAULT_BOLD : new Typeface(style);
    }

    public static Typeface defaultFromStyle(int style) {
        return style == BOLD ? DEFAULT_BOLD : new Typeface(style);
    }

    public int getStyle() { return style; }
    public boolean isBold() { return (style & BOLD) != 0; }
    public boolean isItalic() { return (style & ITALIC) != 0; }
}
