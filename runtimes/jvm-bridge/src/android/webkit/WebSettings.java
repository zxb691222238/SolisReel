package android.webkit;

import java.util.Collections;
import java.util.Map;

public class WebSettings {
    public static final int LOAD_DEFAULT = -1;
    public static String getDefaultUserAgent(android.content.Context context) {
        return "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";
    }
    public void setJavaScriptEnabled(boolean flag) {}
    public void setDomStorageEnabled(boolean flag) {}
    public void setUserAgentString(String ua) {}
    public String getUserAgentString() { return getDefaultUserAgent(null); }
    public void setCacheMode(int mode) {}
    public void setAllowFileAccess(boolean allow) {}
    public void setMixedContentMode(int mode) {}
}
