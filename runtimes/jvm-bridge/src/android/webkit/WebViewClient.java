package android.webkit;

public class WebViewClient {
    public void onPageFinished(WebView view, String url) {}
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) { return false; }
    public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) { return null; }
}
