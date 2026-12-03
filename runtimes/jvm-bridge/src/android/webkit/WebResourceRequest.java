package android.webkit;

import android.net.Uri;
import java.util.Collections;
import java.util.Map;

public interface WebResourceRequest {
    Uri getUrl();
    Map<String, String> getRequestHeaders();
    String getMethod();
}
