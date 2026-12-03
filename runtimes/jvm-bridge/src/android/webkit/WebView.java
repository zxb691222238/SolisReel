package android.webkit;

import android.content.Context;
import android.view.ViewGroup;

public class WebView extends ViewGroup {
    private final WebSettings settings = new WebSettings();

    public WebView(Context context) {
        super(context);
    }

    public WebSettings getSettings() { return settings; }
    public void setWebViewClient(WebViewClient client) {}
    public void loadUrl(String url) {}
    public void loadUrl(String url, java.util.Map<String, String> additionalHttpHeaders) {}
    public void evaluateJavascript(String script, Object resultCallback) {}
    public void stopLoading() {}
    public void destroy() {}
}
