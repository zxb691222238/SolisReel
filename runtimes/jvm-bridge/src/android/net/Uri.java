package android.net;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public class Uri {
    private final String raw;
    private final URI parsed;

    private Uri(String raw) {
        this.raw = raw == null ? "" : raw;
        URI u = null;
        try { u = URI.create(this.raw); } catch (Exception ignored) {}
        this.parsed = u;
    }

    public static Uri parse(String uriString) { return new Uri(uriString); }
    public static String encode(String s) { return s == null ? "" : URLEncoder.encode(s, StandardCharsets.UTF_8); }
    public static String encode(String s, String allow) { return encode(s); }
    public static String decode(String s) { return s == null ? "" : URLDecoder.decode(s, StandardCharsets.UTF_8); }

    public String getScheme() { return parsed != null ? parsed.getScheme() : null; }
    public String getHost() { return parsed != null ? parsed.getHost() : null; }
    public int getPort() { return parsed != null ? parsed.getPort() : -1; }
    public String getPath() { return parsed != null ? parsed.getPath() : null; }
    public String getQuery() { return parsed != null ? parsed.getRawQuery() : null; }

    public String getQueryParameter(String key) {
        String q = getQuery();
        if (q == null || key == null) return null;
        for (String pair : q.split("&")) {
            int idx = pair.indexOf('=');
            String k = idx >= 0 ? decode(pair.substring(0, idx)) : decode(pair);
            if (key.equals(k)) {
                return idx >= 0 ? decode(pair.substring(idx + 1)) : "";
            }
        }
        return null;
    }

    public Builder buildUpon() { return new Builder(raw); }

    @Override
    public String toString() { return raw; }

    public static class Builder {
        private final String base;
        private final Map<String, String> params = new LinkedHashMap<>();

        public Builder() { this.base = ""; }
        public Builder(String base) { this.base = base == null ? "" : base; }

        public Builder appendQueryParameter(String key, String value) {
            if (key != null && value != null) params.put(key, value);
            return this;
        }

        public Uri build() {
            if (params.isEmpty()) return new Uri(base);
            StringBuilder sb = new StringBuilder(base);
            sb.append(base.contains("?") ? '&' : '?');
            boolean first = true;
            for (Map.Entry<String, String> e : params.entrySet()) {
                if (!first) sb.append('&');
                first = false;
                sb.append(encode(e.getKey())).append('=').append(encode(e.getValue()));
            }
            return new Uri(sb.toString());
        }
    }
}
