package com.solisreel.bridge;

import android.content.Context;
import com.github.catvod.crawler.Spider;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class BridgeServer {
    private static final int DEFAULT_PORT = 19801;
    private static final Map<String, Spider> SPIDER_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, URLClassLoader> LOADER_CACHE = new ConcurrentHashMap<>();
    private static File cacheDir = new File(System.getProperty("java.io.tmpdir"), "solisreel-jvm-cache");

    public static void main(String[] args) throws Exception {
        int port = DEFAULT_PORT;
        for (int i = 0; i < args.length; i++) {
            if ("--port".equals(args[i]) && i + 1 < args.length) {
                port = Integer.parseInt(args[++i]);
            } else if ("--cache".equals(args[i]) && i + 1 < args.length) {
                cacheDir = new File(args[++i]);
            }
        }
        if (!cacheDir.exists() && !cacheDir.mkdirs()) {
            throw new IOException("Failed to create cache directory: " + cacheDir.getAbsolutePath());
        }

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/health", BridgeServer::handleHealth);
        server.createContext("/spider/invoke", BridgeServer::handleInvoke);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("SolisReel JVM BridgeServer listening on 127.0.0.1:" + port);
    }

    private static void handleHealth(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        String javaVersion = System.getProperty("java.version", "unknown");
        String body = "{\"ok\":true,\"kind\":\"jvm\",\"java\":\"" + escapeJson(javaVersion) + "\"}";
        sendJson(exchange, 200, body);
    }

    private static void handleInvoke(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
        }
        try {
            String requestBody = readAll(exchange.getRequestBody());
            Object parsed = new JsonParser(requestBody).parse();
            if (!(parsed instanceof Map)) {
                sendJson(exchange, 400, "{\"error\":\"Request body must be a JSON object\"}");
                return;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> req = (Map<String, Object>) parsed;
            String action = asString(req.get("action"));
            String siteId = asString(req.get("site_id"));
            String api = asString(req.get("api"));
            String ext = asString(req.get("ext"));
            String jarPath = asString(req.get("jar_path"));
            @SuppressWarnings("unchecked")
            Map<String, Object> params = req.get("params") instanceof Map
                    ? (Map<String, Object>) req.get("params")
                    : Collections.emptyMap();

            if (action.isEmpty() || api.isEmpty() || jarPath.isEmpty()) {
                sendJson(exchange, 400, "{\"error\":\"Missing required fields: action, api, jar_path\"}");
                return;
            }

            Spider spider = getOrCreateSpider(siteId, jarPath, api, ext);
            String result = dispatch(spider, action, params);
            if (result == null || result.trim().isEmpty()) {
                result = "{}";
            }
            sendJson(exchange, 200, result);
        } catch (Throwable t) {
            Throwable root = unwrapThrowable(t);
            String msg = root.getMessage();
            String full = (msg != null && !msg.isEmpty())
                    ? root.getClass().getName() + ": " + msg
                    : root.getClass().getName();
            sendJson(exchange, 500, "{\"error\":\"" + escapeJson(full) + "\"}");
        }
    }

    private static Throwable unwrapThrowable(Throwable t) {
        Throwable cur = t;
        int depth = 0;
        while (cur != null && cur.getCause() != null && depth < 8
                && (cur instanceof java.lang.reflect.InvocationTargetException
                || cur instanceof ExceptionInInitializerError)) {
            cur = cur.getCause();
            depth++;
        }
        return cur != null ? cur : t;
    }

    private static Spider getOrCreateSpider(String siteId, String jarPath, String api, String ext) throws Exception {
        String cacheKey = siteId + "::" + jarPath + "::" + api;
        Spider existing = SPIDER_CACHE.get(cacheKey);
        if (existing != null) {
            return existing;
        }
        synchronized (SPIDER_CACHE) {
            existing = SPIDER_CACHE.get(cacheKey);
            if (existing != null) {
                return existing;
            }
            File jvmJar = ensureJvmJar(new File(jarPath));
            URLClassLoader loader = LOADER_CACHE.get(jvmJar.getAbsolutePath());
            if (loader == null) {
                loader = new URLClassLoader(
                        new URL[]{jvmJar.toURI().toURL()},
                        BridgeServer.class.getClassLoader()
                );
                LOADER_CACHE.put(jvmJar.getAbsolutePath(), loader);
            }
            String simpleName = api.startsWith("csp_") ? api.substring(4) : api;
            String className = simpleName.contains(".")
                    ? simpleName
                    : "com.github.catvod.spider." + simpleName;
            Class<?> clazz = Class.forName(className, true, loader);
            Spider spider = (Spider) clazz.getDeclaredConstructor().newInstance();
            spider.siteKey = siteId;
            spider.init(new Context(), ext);
            SPIDER_CACHE.put(cacheKey, spider);
            return spider;
        }
    }

    private static File ensureJvmJar(File jarFile) throws Exception {
        if (!jarFile.exists() || !jarFile.isFile()) {
            throw new IOException("Jar file not found: " + jarFile.getAbsolutePath());
        }
        boolean hasDex = false;
        try (ZipFile zip = new ZipFile(jarFile)) {
            ZipEntry dexEntry = zip.getEntry("classes.dex");
            hasDex = (dexEntry != null);
        }
        if (!hasDex) {
            return jarFile;
        }

        String hash = sha256Hex(jarFile.getAbsolutePath() + ":" + jarFile.length() + ":" + jarFile.lastModified());
        File cachedJar = new File(cacheDir, hash + ".jar");
        if (cachedJar.exists() && cachedJar.length() > 0) {
            return cachedJar;
        }

        String d2jCmd = findDex2JarCommand();
        ProcessBuilder pb = new ProcessBuilder(
                d2jCmd,
                "-f",
                "-o",
                cachedJar.getAbsolutePath(),
                jarFile.getAbsolutePath()
        );
        pb.redirectErrorStream(true);
        Process process = pb.start();
        String output = readAll(process.getInputStream());
        int exitCode = process.waitFor();
        if (exitCode != 0 || !cachedJar.exists()) {
            throw new IOException("dex2jar failed (exit " + exitCode + "): " + output);
        }
        return cachedJar;
    }

    private static String findDex2JarCommand() throws IOException {
        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String[] candidates = isWindows
                ? new String[]{"d2j-dex2jar.bat", "d2j-dex2jar"}
                : new String[]{"d2j-dex2jar.sh", "d2j-dex2jar"};
        for (String cmd : candidates) {
            if (isCommandAvailable(cmd)) {
                return cmd;
            }
        }
        throw new IOException("dex2jar executable not found in PATH (tried d2j-dex2jar.bat / d2j-dex2jar.sh)");
    }

    private static boolean isCommandAvailable(String cmd) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) {
            return false;
        }
        for (String dir : pathEnv.split(File.pathSeparator)) {
            File f = new File(dir, cmd);
            if (f.exists() && f.isFile()) {
                return true;
            }
        }
        return false;
    }

    private static String dispatch(Spider spider, String action, Map<String, Object> params) throws Exception {
        switch (action) {
            case "home": {
                boolean filter = asBoolean(params.get("filter"), true);
                return spider.homeContent(filter);
            }
            case "category": {
                String tid = asString(params.get("tid"));
                if (tid.isEmpty()) {
                    tid = asString(params.get("t"));
                }
                String pg = asString(params.get("pg"));
                if (pg.isEmpty()) {
                    pg = "1";
                }
                boolean filter = asBoolean(params.get("filter"), true);
                HashMap<String, String> extend = new HashMap<>();
                Object extObj = params.get("extend");
                if (extObj instanceof Map) {
                    for (Map.Entry<?, ?> entry : ((Map<?, ?>) extObj).entrySet()) {
                        if (entry.getKey() != null && entry.getValue() != null) {
                            extend.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
                        }
                    }
                }
                return spider.categoryContent(tid, pg, filter, extend);
            }
            case "detail": {
                List<String> ids = asStringList(params.get("ids"));
                if (ids.isEmpty()) {
                    String singleId = asString(params.get("id"));
                    if (!singleId.isEmpty()) {
                        ids.add(singleId);
                    }
                }
                return spider.detailContent(ids);
            }
            case "search": {
                String wd = asString(params.get("wd"));
                boolean quick = asBoolean(params.get("quick"), false);
                String pg = asString(params.get("pg"));
                if (!pg.isEmpty()) {
                    return spider.searchContent(wd, quick, pg);
                }
                return spider.searchContent(wd, quick);
            }
            case "play": {
                String flag = asString(params.get("flag"));
                String id = asString(params.get("id"));
                List<String> vipFlags = asStringList(params.get("vipFlags"));
                return spider.playerContent(flag, id, vipFlags);
            }
            default:
                throw new IllegalArgumentException("Unsupported action: " + action);
        }
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String readAll(InputStream is) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) != -1) {
            baos.write(buf, 0, n);
        }
        return new String(baos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String sha256Hex(String input) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static String asString(Object obj) {
        return obj == null ? "" : String.valueOf(obj);
    }

    private static boolean asBoolean(Object obj, boolean defaultVal) {
        if (obj instanceof Boolean) {
            return (Boolean) obj;
        }
        if (obj instanceof String) {
            return Boolean.parseBoolean((String) obj);
        }
        return defaultVal;
    }

    private static List<String> asStringList(Object obj) {
        List<String> list = new ArrayList<>();
        if (obj instanceof List) {
            for (Object item : (List<?>) obj) {
                if (item != null) {
                    list.add(String.valueOf(item));
                }
            }
        } else if (obj instanceof String) {
            String s = ((String) obj).trim();
            if (!s.isEmpty()) {
                for (String part : s.split(",")) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty()) {
                        list.add(trimmed);
                    }
                }
            }
        }
        return list;
    }

    private static String escapeJson(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    private static final class JsonParser {
        private final String src;
        private int pos;

        JsonParser(String src) {
            this.src = src != null ? src : "";
        }

        Object parse() {
            skipWhitespace();
            if (pos >= src.length()) {
                throw new IllegalArgumentException("Empty JSON");
            }
            Object val = parseValue();
            skipWhitespace();
            return val;
        }

        private Object parseValue() {
            skipWhitespace();
            if (pos >= src.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON");
            }
            char c = src.charAt(pos);
            switch (c) {
                case '{': return parseObject();
                case '[': return parseArray();
                case '"': return parseString();
                case 't': expect("true"); return Boolean.TRUE;
                case 'f': expect("false"); return Boolean.FALSE;
                case 'n': expect("null"); return null;
                default:
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        return parseNumber();
                    }
                    throw new IllegalArgumentException("Unexpected char at " + pos + ": " + c);
            }
        }

        private Map<String, Object> parseObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++;
            skipWhitespace();
            if (pos < src.length() && src.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (pos < src.length()) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                if (pos >= src.length() || src.charAt(pos) != ':') {
                    throw new IllegalArgumentException("Expected ':' at " + pos);
                }
                pos++;
                Object val = parseValue();
                map.put(key, val);
                skipWhitespace();
                if (pos < src.length() && src.charAt(pos) == ',') {
                    pos++;
                } else if (pos < src.length() && src.charAt(pos) == '}') {
                    pos++;
                    return map;
                } else {
                    throw new IllegalArgumentException("Expected ',' or '}' at " + pos);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON object");
        }

        private List<Object> parseArray() {
            List<Object> list = new ArrayList<>();
            pos++;
            skipWhitespace();
            if (pos < src.length() && src.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (pos < src.length()) {
                list.add(parseValue());
                skipWhitespace();
                if (pos < src.length() && src.charAt(pos) == ',') {
                    pos++;
                } else if (pos < src.length() && src.charAt(pos) == ']') {
                    pos++;
                    return list;
                } else {
                    throw new IllegalArgumentException("Expected ',' or ']' at " + pos);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON array");
        }

        private String parseString() {
            if (src.charAt(pos) != '"') {
                throw new IllegalArgumentException("Expected '\"' at " + pos);
            }
            pos++;
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= src.length()) {
                        throw new IllegalArgumentException("Unterminated escape");
                    }
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            String hex = src.substring(pos, pos + 4);
                            sb.append((char) Integer.parseInt(hex, 16));
                            pos += 4;
                            break;
                        default:
                            throw new IllegalArgumentException("Invalid escape: \\" + esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated string");
        }

        private Number parseNumber() {
            int start = pos;
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') {
                    pos++;
                } else {
                    break;
                }
            }
            String numStr = src.substring(start, pos);
            if (numStr.contains(".") || numStr.contains("e") || numStr.contains("E")) {
                return Double.parseDouble(numStr);
            }
            return Long.parseLong(numStr);
        }

        private void expect(String literal) {
            if (!src.startsWith(literal, pos)) {
                throw new IllegalArgumentException("Expected " + literal + " at " + pos);
            }
            pos += literal.length();
        }

        private void skipWhitespace() {
            while (pos < src.length()) {
                char c = src.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }
    }
}
