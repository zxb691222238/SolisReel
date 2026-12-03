package com.solisreel.bridge;

import android.app.Application;
import android.content.Context;
import com.github.catvod.crawler.Spider;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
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
            @SuppressWarnings("unchecked")
            Map<String, Object> driveCookies = req.get("drive_cookies") instanceof Map
                    ? (Map<String, Object>) req.get("drive_cookies")
                    : null;

            if (action.isEmpty() || api.isEmpty() || jarPath.isEmpty()) {
                sendJson(exchange, 400, "{\"error\":\"Missing required fields: action, api, jar_path\"}");
                return;
            }

            if (driveCookies != null && !driveCookies.isEmpty()) {
                syncDriveCookiesToRuntime(driveCookies);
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

    private static volatile String lastDriveCookiesSig = "";

    private static void syncDriveCookiesToRuntime(Map<String, Object> rawCookies) {
        try {
            String quark = asString(rawCookies.get("quark")).trim();
            String uc = asString(rawCookies.get("uc")).trim();
            String baidu = asString(rawCookies.get("baidu")).trim();
            String pan115 = asString(rawCookies.get("pan115")).trim();
            String aliyun = asString(rawCookies.get("aliyun")).trim();
            String bili = asString(rawCookies.get("bili")).trim();
            String sig = quark + "|" + uc + "|" + baidu + "|" + pan115 + "|" + aliyun + "|" + bili;
            if (sig.equals(lastDriveCookiesSig)) {
                return;
            }
            lastDriveCookiesSig = sig;

            File sdcard = android.os.Environment.getExternalStorageDirectory();
            File tvDir = new File(sdcard, "TV");
            File tvfanDir = new File(sdcard, "tvfan");
            File[] dirs = {sdcard, tvDir, tvfanDir};
            for (File d : dirs) {
                if (!d.exists()) d.mkdirs();
            }

            if (!quark.isEmpty()) {
                writeUtf8Quietly(new File(tvDir, "quark_cookie.txt"), quark);
                writeUtf8Quietly(new File(tvfanDir, "quark_cookie.txt"), quark);
                writeUtf8Quietly(new File(sdcard, "quark_cookie.txt"), quark);
            }
            if (!uc.isEmpty()) {
                writeUtf8Quietly(new File(tvDir, "uc_cookie.txt"), uc);
                writeUtf8Quietly(new File(tvfanDir, "uc_cookie.txt"), uc);
                writeUtf8Quietly(new File(sdcard, "uc_cookie.txt"), uc);
            }
            if (!baidu.isEmpty()) {
                writeUtf8Quietly(new File(tvDir, "baidu_cookie.txt"), baidu);
                writeUtf8Quietly(new File(tvfanDir, "baidu_cookie.txt"), baidu);
            }
            if (!pan115.isEmpty()) {
                writeUtf8Quietly(new File(tvDir, "115_cookie.txt"), pan115);
                writeUtf8Quietly(new File(tvfanDir, "115_cookie.txt"), pan115);
            }
            if (!aliyun.isEmpty()) {
                writeUtf8Quietly(new File(tvDir, "ali_token.txt"), aliyun);
                writeUtf8Quietly(new File(tvfanDir, "ali_token.txt"), aliyun);
                writeUtf8Quietly(new File(sdcard, "ali_token.txt"), aliyun);
            }
            if (!bili.isEmpty()) {
                writeUtf8Quietly(new File(tvDir, "bili_cookie.txt"), bili);
                writeUtf8Quietly(new File(tvfanDir, "bili_cookie.txt"), bili);
            }

            StringBuilder cloudTxt = new StringBuilder();
            cloudTxt.append("ali$$$").append(aliyun).append("\n");
            cloudTxt.append("quark$$$").append(quark).append("\n");
            cloudTxt.append("uc$$$").append(uc).append("\n");
            cloudTxt.append("baidu$$$").append(baidu).append("\n");
            cloudTxt.append("115$$$").append(pan115).append("\n");
            String cloudStr = cloudTxt.toString();
            writeUtf8Quietly(new File(tvfanDir, "Cloud-drive.txt"), cloudStr);
            writeUtf8Quietly(new File(tvDir, "Cloud-drive.txt"), cloudStr);

            android.content.SharedPreferences.Editor ed =
                    android.preference.PreferenceManager.getDefaultSharedPreferences(new Application()).edit();
            if (!quark.isEmpty()) ed.putString("quark_cookie", quark);
            if (!uc.isEmpty()) ed.putString("uc_cookie", uc);
            if (!baidu.isEmpty()) ed.putString("baidu_cookie", baidu);
            if (!pan115.isEmpty()) ed.putString("115_cookie", pan115);
            if (!aliyun.isEmpty()) ed.putString("ali_token", aliyun);
            if (!bili.isEmpty()) ed.putString("bili_cookie", bili);
            ed.apply();
        } catch (Throwable ignored) {
        }
    }

    private static void writeUtf8Quietly(File file, String content) {
        try {
            java.nio.file.Files.writeString(file.toPath(), content, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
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
            File rawJarFile = new File(jarPath);
            File jvmJar = ensureJvmJar(rawJarFile);
            URLClassLoader loader = LOADER_CACHE.get(jvmJar.getAbsolutePath());
            Application appCtx = new Application();
            if (loader == null) {
                loader = new URLClassLoader(
                        new URL[]{jvmJar.toURI().toURL()},
                        BridgeServer.class.getClassLoader()
                );
                LOADER_CACHE.put(jvmJar.getAbsolutePath(), loader);
                initSpiderGlobals(loader, appCtx, rawJarFile);
            } else {
                com.github.catvod.spider.DexNative.bindJar(rawJarFile);
            }
            String simpleName = api.startsWith("csp_") ? api.substring(4) : api;
            Class<?> clazz = resolveSpiderClass(loader, simpleName);
            Spider spider = (Spider) clazz.getDeclaredConstructor().newInstance();
            spider.siteKey = siteId;
            spider.init(appCtx, ext);
            SPIDER_CACHE.put(cacheKey, spider);
            return spider;
        }
    }

    private static void initSpiderGlobals(URLClassLoader loader, Context ctx, File sourceJar) {
        com.github.catvod.spider.DexNative.bindJar(sourceJar);
        for (String initClsName : new String[]{"com.github.catvod.spider.InitOrigin", "com.github.catvod.spider.Init"}) {
            try {
                Class<?> initCls = Class.forName(initClsName, true, loader);
                try {
                    Method setCls = initCls.getMethod("setClass", Class.class);
                    setCls.invoke(null, com.github.catvod.spider.DexNative.class);
                } catch (Throwable ignored) {
                }
                Method m = initCls.getMethod("init", Context.class);
                m.invoke(null, ctx);
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    private static Class<?> resolveSpiderClass(URLClassLoader loader, String simpleName) throws ClassNotFoundException {
        if (!simpleName.contains(".") && simpleName.endsWith("Guard") && simpleName.length() > 5) {
            String stripped = simpleName.substring(0, simpleName.length() - 5);
            try {
                return Class.forName("com.github.catvod.spider." + stripped, true, loader);
            } catch (ClassNotFoundException ignored) {
            }
        }
        String className = simpleName.contains(".")
                ? simpleName
                : "com.github.catvod.spider." + simpleName;
        return Class.forName(className, true, loader);
    }

    private static boolean hasGuardEntries(File jarFile) {
        try (ZipFile zip = new ZipFile(jarFile)) {
            Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                String name = en.nextElement().getName().toLowerCase();
                if (name.endsWith(".guard")) {
                    return true;
                }
            }
        } catch (IOException ignored) {
        }
        return false;
    }

    private static boolean isUnidbgAvailable() {
        try {
            Class.forName("com.github.unidbg.AndroidEmulator", false, BridgeServer.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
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

        boolean guarded = hasGuardEntries(jarFile);
        boolean preferDex2Jar = hasFtyGuardEntries(jarFile);
        String hash = sha256Hex(jarFile.getAbsolutePath() + ":" + jarFile.length() + ":" + jarFile.lastModified());
        String suffix = preferDex2Jar ? "_fty_d2j_v5.jar" : (guarded ? "_unpacked_v4.jar" : "_v4.jar");
        File cachedJar = new File(cacheDir, hash + suffix);
        if (cachedJar.exists() && cachedJar.length() > 0) {
            return cachedJar;
        }

        File dexSourceFile = jarFile;
        if (guarded) {
            if (!isUnidbgAvailable()) {
                throw new IOException("未安装加固壳支持组件（Unidbg 0.9.9 · Dynarmic），请前往「设置 -> 蜘蛛组件」一键安装「加固壳支持」。");
            }
            File unpackedDex = new File(cacheDir, hash + "_unpacked.dex");
            if (!unpackedDex.exists() || unpackedDex.length() == 0) {
                Class<?> unpackerCls = Class.forName("com.solisreel.bridge.UnidbgGuardUnpacker", true, BridgeServer.class.getClassLoader());
                Method unpackMethod = unpackerCls.getMethod("unpackToDex", File.class, File.class);
                dexSourceFile = (File) unpackMethod.invoke(null, jarFile, unpackedDex);
            } else {
                dexSourceFile = unpackedDex;
            }
        }

        if (preferDex2Jar) {
            if (runDex2Jar(dexSourceFile, cachedJar)) {
                return cachedJar;
            }
            if (runEnjarify(dexSourceFile, cachedJar)) {
                return cachedJar;
            }
        } else {
            if (runEnjarify(dexSourceFile, cachedJar)) {
                return cachedJar;
            }
            if (runDex2Jar(dexSourceFile, cachedJar)) {
                return cachedJar;
            }
        }

        throw new IOException("Neither dex2jar nor enjarify is available to translate DEX");
    }

    private static boolean hasFtyGuardEntries(File jarFile) {
        try (ZipFile zip = new ZipFile(jarFile)) {
            Enumeration<? extends ZipEntry> en = zip.entries();
            while (en.hasMoreElements()) {
                String name = en.nextElement().getName().toLowerCase();
                if (name.contains("ftyguard") || name.contains("ftyshinidie")) {
                    return true;
                }
            }
        } catch (IOException ignored) {
        }
        return false;
    }

    private static boolean runDex2Jar(File dexSourceFile, File cachedJar) throws IOException, InterruptedException {
        String d2jCmd = findDex2JarCommand();
        if (d2jCmd == null) {
            return false;
        }
        ProcessBuilder pb = new ProcessBuilder(
                d2jCmd,
                "-f",
                "-o",
                cachedJar.getAbsolutePath(),
                dexSourceFile.getAbsolutePath()
        );
        String javaHome = System.getProperty("java.home");
        if (javaHome != null && !javaHome.isEmpty()) {
            Map<String, String> env = pb.environment();
            env.put("JAVA_HOME", javaHome);
            String javaBin = new File(javaHome, "bin").getAbsolutePath();
            String pathKey = "PATH";
            for (String k : env.keySet()) {
                if ("path".equalsIgnoreCase(k)) {
                    pathKey = k;
                    break;
                }
            }
            String oldPath = env.get(pathKey);
            env.put(pathKey, oldPath == null || oldPath.isEmpty() ? javaBin : javaBin + File.pathSeparator + oldPath);
        }
        pb.redirectErrorStream(true);
        Process process = pb.start();
        String output = readAll(process.getInputStream());
        int exitCode = process.waitFor();
        if (exitCode == 0 && cachedJar.exists() && cachedJar.length() > 0) {
            int fixed = D2jFix.patchJar(cachedJar);
            if (fixed > 0) {
                System.err.println("[BridgeServer] D2jFix patched " + fixed + " classes in " + cachedJar.getName());
            }
            return true;
        }
        System.err.println("[BridgeServer] dex2jar failed (exit=" + exitCode + "): " + output);
        return false;
    }

    private static boolean runEnjarify(File dexSourceFile, File cachedJar) throws IOException, InterruptedException {
        File enjarifyCli = findEnjarifyCli();
        String pythonExe = enjarifyCli != null ? findPythonExecutable() : null;
        if (enjarifyCli == null || pythonExe == null) {
            return false;
        }
        ProcessBuilder pb = new ProcessBuilder(
                pythonExe,
                enjarifyCli.getAbsolutePath(),
                "--fast",
                "-f",
                "-o",
                cachedJar.getAbsolutePath(),
                dexSourceFile.getAbsolutePath()
        );
        pb.redirectErrorStream(true);
        Process process = pb.start();
        String output = readAll(process.getInputStream());
        int exitCode = process.waitFor();
        if (exitCode == 0 && cachedJar.exists() && cachedJar.length() > 0) {
            int fixed = D2jFix.patchJar(cachedJar);
            if (fixed > 0) {
                System.err.println("[BridgeServer] D2jFix patched " + fixed + " classes in " + cachedJar.getName());
            }
            return true;
        }
        System.err.println("[BridgeServer] enjarify failed (exit=" + exitCode + "): " + output);
        return false;
    }

    private static File getBridgeBaseDir() {
        try {
            File loc = new File(BridgeServer.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return loc.isFile() ? loc.getParentFile() : loc;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static File findEnjarifyCli() {
        List<File> candidates = new ArrayList<>();
        File baseDir = getBridgeBaseDir();
        if (baseDir != null) {
            candidates.add(new File(baseDir, "enjarify_cli.py"));
            if (baseDir.getParentFile() != null) {
                candidates.add(new File(baseDir.getParentFile(), "enjarify_cli.py"));
            }
        }
        String envCli = System.getenv("SOLISREEL_ENJARIFY_CLI");
        if (envCli != null && !envCli.trim().isEmpty()) {
            candidates.add(new File(envCli.trim()));
        }
        candidates.add(new File("runtimes/jvm/enjarify_cli.py"));
        candidates.add(new File("runtimes/jvm-bridge/enjarify_cli.py"));
        for (File f : candidates) {
            if (f.exists() && f.isFile()) {
                return f;
            }
        }
        return null;
    }

    private static String findPythonExecutable() {
        List<String> explicit = new ArrayList<>();
        String envPy = System.getenv("SOLISREEL_PYTHON");
        if (envPy != null && !envPy.trim().isEmpty()) {
            explicit.add(envPy.trim());
        }
        File baseDir = getBridgeBaseDir();
        if (baseDir != null) {
            if (baseDir.getParentFile() != null) {
                explicit.add(new File(baseDir.getParentFile(), "python/python.exe").getAbsolutePath());
                explicit.add(new File(baseDir.getParentFile(), "python/python3").getAbsolutePath());
            }
            explicit.add(new File(baseDir, "python/python.exe").getAbsolutePath());
        }
        for (String path : explicit) {
            File f = new File(path);
            if (f.exists() && f.isFile()) {
                return f.getAbsolutePath();
            }
        }
        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String[] names = isWindows ? new String[]{"python.exe", "python3.exe"} : new String[]{"python3", "python"};
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            for (String dir : pathEnv.split(File.pathSeparator)) {
                if (isWindows && dir.toLowerCase().contains("windowsapps")) {
                    continue;
                }
                for (String name : names) {
                    File f = new File(dir, name);
                    if (f.exists() && f.isFile()) {
                        return f.getAbsolutePath();
                    }
                }
            }
        }
        return null;
    }

    private static String findDex2JarCommand() {
        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        String targetName = isWindows ? "d2j-dex2jar.bat" : "d2j-dex2jar.sh";
        File baseDir = getBridgeBaseDir();
        if (baseDir != null) {
            File found = findFileInSubdir(new File(baseDir, "dex2jar"), targetName, 3);
            if (found != null) {
                return found.getAbsolutePath();
            }
            if (baseDir.getParentFile() != null) {
                found = findFileInSubdir(new File(baseDir.getParentFile(), "dex2jar"), targetName, 3);
                if (found != null) {
                    return found.getAbsolutePath();
                }
            }
        }
        String[] candidates = isWindows
                ? new String[]{"d2j-dex2jar.bat", "d2j-dex2jar"}
                : new String[]{"d2j-dex2jar.sh", "d2j-dex2jar"};
        for (String cmd : candidates) {
            if (isCommandAvailable(cmd)) {
                return cmd;
            }
        }
        return null;
    }

    private static File findFileInSubdir(File dir, String targetName, int maxDepth) {
        if (dir == null || !dir.isDirectory() || maxDepth < 0) {
            return null;
        }
        File direct = new File(dir, targetName);
        if (direct.isFile()) {
            return direct;
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return null;
        }
        for (File child : children) {
            if (child.isDirectory()) {
                File found = findFileInSubdir(child, targetName, maxDepth - 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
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
                String raw = spider.homeContent(filter);
                return enrichHomeResult(spider, raw);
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
                    if (singleId.isEmpty()) {
                        singleId = asString(params.get("vod_id"));
                    }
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
                skipDriveLoginGuard(spider, flag);
                return spider.playerContent(flag, id, vipFlags);
            }
            default:
                throw new IllegalArgumentException("Unsupported action: " + action);
        }
    }

    private static void skipDriveLoginGuard(Spider spider, String flag) {
        try {
            List<ClassLoader> loaders = new ArrayList<>();
            if (spider != null && spider.getClass().getClassLoader() != null) {
                loaders.add(spider.getClass().getClassLoader());
            }
            ClassLoader tc = Thread.currentThread().getContextClassLoader();
            if (tc != null && !loaders.contains(tc)) {
                loaders.add(tc);
            }
            String[] guardClasses = {
                    "com.github.catvod.spider.Cloud_quark",
                    "com.github.catvod.spider.Cloud_uc",
                    "com.github.catvod.spider.Cloud_ucpan",
                    "com.github.catvod.spider.Cloud_baidu",
                    "com.github.catvod.spider.Cloud_115",
                    "com.github.catvod.spider.Cloud_ali",
                    "com.github.catvod.spider.Cloud_thunder",
                    "com.github.catvod.spider.Cloud_guangya"
            };
            for (String clsName : guardClasses) {
                for (ClassLoader cl : loaders) {
                    try {
                        Class<?> cq = Class.forName(clsName, true, cl);
                        java.lang.reflect.Field f = cq.getDeclaredField("tF");
                        if (f.getType() != boolean.class) {
                            continue;
                        }
                        f.setAccessible(true);
                        f.setBoolean(null, true);
                        break;
                    } catch (Throwable ignored) {
                    }
                }
            }
            if (flag == null || flag.isEmpty()) {
                return;
            }
            String[] owners = {
                    "com.github.catvod.spider.Cloud_quark",
                    "com.github.catvod.spider.merge.QB",
                    "com.github.catvod.spider.Cloud_uc",
                    "com.github.catvod.spider.Cloud_ucpan",
                    "com.github.catvod.spider.Cloud_baidu"
            };
            String[] fields = {"N", "G4", "N", "N", "N"};
            for (int i = 0; i < owners.length; i++) {
                for (ClassLoader cl : loaders) {
                    try {
                        Class<?> c = Class.forName(owners[i], true, cl);
                        java.lang.reflect.Field f = c.getDeclaredField(fields[i]);
                        if (f.getType() != String.class) {
                            continue;
                        }
                        f.setAccessible(true);
                        f.set(null, flag);
                        break;
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static String enrichHomeResult(Spider spider, String rawHome) {
        JsonObject root = tryParseJsonObject(rawHome);
        if (root == null) {
            root = new JsonObject();
        }
        JsonElement listEl = root.get("list");
        boolean hasList = listEl != null && listEl.isJsonArray() && listEl.getAsJsonArray().size() > 0;
        if (hasList) {
            return root.toString();
        }
        try {
            String hvRaw = spider.homeVideoContent();
            JsonObject hvObj = tryParseJsonObject(hvRaw);
            if (hvObj != null && hvObj.has("list") && hvObj.get("list").isJsonArray()
                    && hvObj.getAsJsonArray("list").size() > 0) {
                root.add("list", hvObj.get("list"));
                return root.toString();
            }
        } catch (Throwable ignored) {
        }
        try {
            JsonElement clsEl = root.get("class");
            if (clsEl != null && clsEl.isJsonArray()) {
                JsonArray classes = clsEl.getAsJsonArray();
                if (classes.size() > 0 && classes.get(0).isJsonObject()) {
                    JsonObject firstCls = classes.get(0).getAsJsonObject();
                    String tid = firstCls.has("type_id") ? firstCls.get("type_id").getAsString() : "";
                    if (!tid.isEmpty()) {
                        String catRaw = spider.categoryContent(tid, "1", false, new HashMap<>());
                        JsonObject catObj = tryParseJsonObject(catRaw);
                        if (catObj != null && catObj.has("list") && catObj.get("list").isJsonArray()
                                && catObj.getAsJsonArray("list").size() > 0) {
                            root.add("list", catObj.get("list"));
                            return root.toString();
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return rawHome != null && !rawHome.trim().isEmpty() ? rawHome : root.toString();
    }

    private static JsonObject tryParseJsonObject(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            JsonElement el = com.google.gson.JsonParser.parseString(json.trim());
            return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
        } catch (Throwable t) {
            return null;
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
