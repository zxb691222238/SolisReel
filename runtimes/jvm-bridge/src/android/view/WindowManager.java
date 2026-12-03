package android.view;

public interface WindowManager {
    class LayoutParams extends ViewGroup.LayoutParams {
        public static final int FLAG_FULLSCREEN = 1024;
        public static final int FLAG_KEEP_SCREEN_ON = 128;
        public static final int SOFT_INPUT_STATE_ALWAYS_VISIBLE = 5;

        public int x;
        public int y;
        public int gravity;
        public float alpha = 1.0f;
        public float dimAmount = 0.5f;
        public int flags;
        public int type;

        public LayoutParams() {
            super(MATCH_PARENT, WRAP_CONTENT);
        }

        public LayoutParams(int w, int h) {
            super(w, h);
        }
    }
}
