package android.content.res;

public class Configuration {
    public static final int UI_MODE_NIGHT_MASK = 0x30;
    public static final int UI_MODE_NIGHT_NO = 0x10;
    public static final int UI_MODE_NIGHT_YES = 0x20;
    public static final int ORIENTATION_UNDEFINED = 0;
    public static final int ORIENTATION_PORTRAIT = 1;
    public static final int ORIENTATION_LANDSCAPE = 2;

    public int screenLayout = 0;
    public int orientation = ORIENTATION_LANDSCAPE;
    public int uiMode = UI_MODE_NIGHT_YES;
    public int screenWidthDp = 1280;
    public int screenHeightDp = 720;
}
