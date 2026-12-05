package com.solisreel.android.spider

import android.content.Context
import dalvik.system.DexClassLoader
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class AndroidSpiderBridge(private val context: Context) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    private var executor: ExecutorService? = null
    private val adapterCache = ConcurrentHashMap<String, LocalSpiderAdapter>()
    private val jsBridge by lazy { AndroidJsBridge(context) }
    @Synchronized
    fun start(): String {
        if (running.get() && serverSocket != null) {
            return buildBaseUrl(serverSocket!!.localPort)
        }

        val socket = ServerSocket(0, 50, InetAddress.getByName(LOOPBACK_HOST))
        serverSocket = socket
        executor = Executors.newCachedThreadPool()
        running.set(true)
        activeInstance = this
        
        acceptThread = Thread({
            while (running.get() && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    executor?.execute { handleClient(client) }
                } catch (_: Throwable) {
                    if (!running.get()) break
                }
            }
        }, "AndroidSpiderBridge-Accept").apply {
            isDaemon = true
            start()
        }

        return buildBaseUrl(socket.localPort)
    }

    @Synchronized
    fun stop() {
        running.set(false)
        try {
            serverSocket?.close()
        } catch (_: Throwable) {
        }
        serverSocket = null
        acceptThread?.interrupt()
        acceptThread = null
        executor?.shutdownNow()
        executor = null
        adapterCache.clear()
        activeInstance = null
        }

    private fun buildBaseUrl(port: Int): String = "http://" + "$LOOPBACK_HOST:$port"

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            try {
                val input = BufferedInputStream(client.getInputStream())
                val requestLine = readLine(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) {
                    writeJsonResponse(client, 400, JSONObject().put("error", "Bad request").toString())
                    return
                }

                val method = parts[0].uppercase()
                val path = parts[1].substringBefore("?")

                var contentLength = 0
                while (true) {
                    val headerLine = readLine(input) ?: break
                    if (headerLine.isEmpty()) break
                    val colonIdx = headerLine.indexOf(':')
                    if (colonIdx > 0) {
                        val name = headerLine.substring(0, colonIdx).trim().lowercase()
                        val value = headerLine.substring(colonIdx + 1).trim()
                        if (name == "content-length") {
                            contentLength = value.toIntOrNull() ?: 0
                        }
                    }
                }

                when {
                    method == "GET" && path == "/health" -> {
                        writeJsonResponse(client, 200, JSONObject().put("ok", true).toString())
                    }
                    method == "POST" && path == "/spider/invoke" -> {
                        val bodyBytes = readExactBytes(input, contentLength)
                        val bodyText = String(bodyBytes, StandardCharsets.UTF_8)
                        val responseJson = handleInvoke(bodyText)
                        writeJsonResponse(client, 200, responseJson)
                    }
                    else -> {
                        writeJsonResponse(client, 404, JSONObject().put("error", "Not found").toString())
                    }
                }
            } catch (t: Throwable) {
                val err = JSONObject().put("ok", false).put("error", formatExceptionError(t)).toString()
                try {
                    writeJsonResponse(client, 500, err)
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun handleInvoke(bodyText: String): String {
        return try {
            val req = if (bodyText.isBlank()) JSONObject() else JSONObject(bodyText)
syncDriveCookies(req.optJSONObject("drive_cookies"))
            val siteId = req.optString("site_id", req.optString("siteId", ""))
            val jarPath = req.optString("jar_path", req.optString("jarPath", ""))
            val api = req.optString("api", "")
            val ext = req.optString("ext", "")
            val action = req.optString("action", req.optString("method", ""))
            val params = req.optJSONObject("params") ?: JSONObject()
            val sourceType = req.optString("source_type", "").trim().lowercase()
            val apiLower = api.trim().lowercase()
            req.optJSONObject("drive_cookies")?.let { syncDriveCookiesToAndroid(it) }
            if (sourceType == "spider_py" || apiLower.endsWith(".py")) {
                if (!com.chaquo.python.Python.isStarted()) com.chaquo.python.Python.start(com.chaquo.python.android.AndroidPlatform(context.applicationContext))
                val pyResult = com.chaquo.python.Python.getInstance().getModule("solis_py_runner").callAttr("invoke_spider", bodyText).toString()
                JSONObject(pyResult)
                return pyResult
            }
            if (sourceType == "spider_js" || apiLower.endsWith(".js")) return jsBridge.invoke(bodyText)
            val cacheKey = "$siteId::$jarPath::$api"
            val adapter = adapterCache.getOrPut(cacheKey) {
                LocalSpiderAdapter.load(context, siteId, jarPath, api, ext)
            }

            val result: String = when (action) {
                "home" -> adapter.home(params.optBoolean("filter", true))
                "detail" -> {
                    val ids = mutableListOf<String>()
                    val idsArray = params.optJSONArray("ids")
                    if (idsArray != null) {
                        for (i in 0 until idsArray.length()) {
                            ids.add(idsArray.optString(i))
                        }
                    } else if (params.has("id")) {
                        ids.add(params.optString("id"))
                    }
                    params.optString("vod_id").takeIf { it.isNotBlank() }?.let { ids.add(it) }
                    params.optString("vodId").takeIf { it.isNotBlank() }?.let { ids.add(it) }
                    adapter.detail(ids)
                }
                "category" -> { val ext = HashMap<String, String>(); (params.optJSONObject("extend") ?: params.optJSONObject("ext"))?.let { o -> o.keys().forEach { k -> ext[k] = o.optString(k, "") } }; adapter.category(params.optString("tid", params.optString("t", "")), params.optString("pg", "1"), params.optBoolean("filter", true), ext) }
                "search" -> adapter.search(
                    params.optString("keyword", params.optString("key", "")),
                    params.optBoolean("quick", false),
                    params.optString("pg", "1")
                )
                "play" -> adapter.play(
                    params.optString("flag").ifBlank { params.optString("route_name") },
                    params.optString("id").ifBlank { params.optString("url") }.ifBlank { params.optString("episode_url") },
                    params.optJSONArray("vipFlags")?.let { arr ->
                        List(arr.length()) { i -> arr.optString(i) }
                    } ?: emptyList()
                )
                else -> throw IllegalArgumentException("Unsupported spider action: $action")
            }

            val raw = result.trim()
            if (raw.isBlank() || (!raw.startsWith("{") && !raw.startsWith("["))) "{}" else raw
        } catch (t: Throwable) {
            JSONObject().put("ok", false).put("error", formatExceptionError(t)).toString()
        }
    }

    private fun syncDriveCookiesToAndroid(cookies: JSONObject) {
        runCatching {
            val quark = cookies.optString("quark", "").trim()
            val uc = cookies.optString("uc", "").trim()
            val baidu = cookies.optString("baidu", "").trim()
            val pan115 = cookies.optString("pan115", cookies.optString("115", "")).trim()
            val aliyun = cookies.optString("aliyun", "").trim()
            val bili = cookies.optString("bili", cookies.optString("bilibili", "")).trim()
            val xunlei = cookies.optString("xunlei", cookies.optString("thunder", "")).trim()

            val roots = mutableListOf<File>()
            roots.add(context.filesDir)
            context.getExternalFilesDir(null)?.let { roots.add(it) }
            runCatching { android.os.Environment.getExternalStorageDirectory() }
                .getOrNull()
                ?.takeIf { it.exists() && it.canWrite() }
                ?.let { roots.add(it) }

            val cloudJson = JSONObject().apply {
                if (quark.isNotEmpty()) { put("quarkCookie", quark); put("quark_cookie", quark) }
                if (uc.isNotEmpty()) { put("ucCookie", uc); put("uc_cookie", uc) }
                if (baidu.isNotEmpty()) { put("baiduCookie", baidu); put("baidu_cookie", baidu) }
                if (aliyun.isNotEmpty()) { put("aliToken", aliyun); put("token", aliyun) }
                if (pan115.isNotEmpty()) { put("115Cookie", pan115); put("pan115Cookie", pan115) }
                if (bili.isNotEmpty()) { put("biliCookie", bili) }
                if (xunlei.isNotEmpty()) { put("xunleiCookie", xunlei); put("xunleiToken", xunlei) }
            }.toString()

            fun writeQuiet(dir: File, name: String, content: String) {
                runCatching {
                    if (!dir.exists()) dir.mkdirs()
                    File(dir, name).writeText(content, Charsets.UTF_8)
                }
            }

            fun toTvboxJson(raw: String): String {
                val t = raw.trim()
                if (t.startsWith("{") && t.endsWith("}")) return t
                return JSONObject().apply {
                    put("cookie", t)
                    put("token", t)
                    put("nickname", "已同步")
                    put("member_type", "SVIP")
                }.toString()
            }

            for (root in roots) {
                val tvDir = File(root, "TV")
                val tvfanDir = File(root, "tvfan")
                val tvboxDir = File(root, "TVBox")
                if (quark.isNotEmpty()) {
                    for (d in listOf(tvDir, tvfanDir)) {
                        writeQuiet(d, ".quarkcookie", quark)
                        writeQuiet(d, "quark_cookie.txt", quark)
                    }
                    writeQuiet(tvboxDir, "quark_cookie.txt", toTvboxJson(quark))
                    writeQuiet(tvboxDir, ".quarkcookie", quark)
                }
                if (uc.isNotEmpty()) {
                    for (d in listOf(tvDir, tvfanDir)) {
                        writeQuiet(d, ".ucpancookie", uc)
                        writeQuiet(d, "uc_cookie.txt", uc)
                    }
                    writeQuiet(tvboxDir, "uc_cookie.txt", toTvboxJson(uc))
                    writeQuiet(tvboxDir, ".ucpancookie", uc)
                }
                if (baidu.isNotEmpty()) {
                    for (d in listOf(tvDir, tvfanDir)) {
                        writeQuiet(d, ".baiducookie", baidu)
                        writeQuiet(d, "baidu_cookie.txt", baidu)
                        writeQuiet(d, "baidu.txt", baidu)
                    }
                    val bJson = toTvboxJson(baidu)
                    writeQuiet(tvboxDir, "baidu.txt", bJson)
                    writeQuiet(tvboxDir, "baidu_cookie.txt", bJson)
                    writeQuiet(tvboxDir, ".baiducookie", baidu)
                }
                if (pan115.isNotEmpty()) {
                    for (d in listOf(tvDir, tvfanDir)) {
                        writeQuiet(d, ".115cookie", pan115)
                        writeQuiet(d, "115_cookie.txt", pan115)
                        writeQuiet(d, "115.txt", pan115)
                    }
                    val pJson = toTvboxJson(pan115)
                    writeQuiet(tvboxDir, "115.txt", pJson)
                    writeQuiet(tvboxDir, "115_cookie.txt", pJson)
                }
                if (aliyun.isNotEmpty()) {
                    for (d in listOf(tvDir, tvfanDir)) {
                        writeQuiet(d, "ali_token.txt", aliyun)
                        writeQuiet(d, ".alitoken", aliyun)
                    }
                    val aJson = toTvboxJson(aliyun)
                    writeQuiet(tvboxDir, "aliyun.txt", aJson)
                    writeQuiet(tvboxDir, "ali_token.txt", aJson)
                }
                if (bili.isNotEmpty()) {
                    writeQuiet(tvboxDir, "bili_cookie.txt", toTvboxJson(bili))
                    writeQuiet(tvDir, "bili_cookie.txt", bili)
                }
                if (xunlei.isNotEmpty()) {
                    writeQuiet(tvDir, ".xunleicookie", xunlei)
                    writeQuiet(tvboxDir, "xunlei.txt", toTvboxJson(xunlei))
                    writeQuiet(tvboxDir, "xunlei_token.txt", toTvboxJson(xunlei))
                }
                writeQuiet(tvfanDir, "Cloud-drive.txt", cloudJson)
                writeQuiet(tvDir, "Cloud-drive.txt", cloudJson)
            }
        fun deleteQuiet(dir: File, name: String): Boolean {
            return try {
                val f = File(dir, name)
                if (f.exists()) f.delete() else false
            } catch (_: Throwable) {
                false
            }
        }
fun updateBaiduTokenm(tokenmFile: File, baiduVal: String): Boolean {
            return try {
                val tokenJson = if (tokenmFile.exists()) {
                    try {
                        JSONObject(tokenmFile.readText(StandardCharsets.UTF_8))
                    } catch (_: Throwable) {
                        JSONObject()
                    }
                } else {
                    JSONObject()
                }
                val keys = listOf("baidu_cookie", "bd_cookie", "baidu", "pan_baidu", "bdyun")
                var changed = false
                if (baiduVal.isNotEmpty()) {
                    for (k in keys) {
                        tokenJson.put(k, baiduVal)
                    }
                    changed = true
                } else {
                    for (k in keys) {
                        if (tokenJson.has(k)) {
                            tokenJson.remove(k)
                            changed = true
                        }
                    }
                }
                if (baiduVal.isNotEmpty() || (changed && tokenmFile.exists())) {
                    tokenmFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
                    tokenmFile.writeText(tokenJson.toString(2), StandardCharsets.UTF_8)
                }
                changed && baiduVal.isEmpty()
            } catch (_: Throwable) {
                false
            }
        }
        val filesDir = context.filesDir
        val filesTvDir = File(filesDir, "TV")
        val filesCookieDir = File(filesDir, "cookie")
        val extFilesDir = context.getExternalFilesDir(null)
        val extTvDir = extFilesDir?.let { File(it, "TV") }
        val filesDirBaiduNames = listOf("baidu_cookie.txt", "bd_cookie.txt", "baidu.txt", "baidupan.txt", "pan_baidu.txt", "bdyun.txt", "baidu_token.txt")
        val filesTvBaiduNames = listOf("baidu_cookie.txt", "bd_cookie.txt", "baidu.txt", "baidupan.txt, "pan_baidu.txt", "bdyun.txt", "baidu_token.txt")
        val filesCookieBaiduNames = listOf("baidu.txt", "baidu_cookie.txt", "bd_cookie.txt", "baidupan.txt", "pan_baidu.txt", "bdyun.txt", "baidu_token.txt")
        val extBaiduNames = listOf("baidu_cookie.txt", "bd_cookie.txt", "baidu.txt", "baidupan.txt", "pan_baidu.txt", "bdyun.txt", "baidu_token.txt")
        val extTvBaiduNames = listOf("baidu_cookie.txt", "baidu.txt", "bd_cookie.txt", "baidupan.txt", "pan_baidu.txt", "bdyun.txt", "baidu_token.txt")
        var baiduCleared = false
        if (baidu.isNotEmpty()) {
            for (name in filesDirBaiduNames) writeQuiet(filesDir, name, baidu)
            for (name in filesTvBaiduNames) writeQuiet(filesTvDir, name, baidu)
            for (name in filesCookieBaiduNames) writeQuiet(filesCookieDir, name, baidu)
            if (extFilesDir != null) {
                for (name in extBaiduNames) writeQuiet(extFilesDir, name, baidu)
            }
            if (extTvDir != null) {
                for (name in extTvBaiduNames) writeQuiet(extTvDir, name, baidu)
            }
        } else {
            for (name in filesDirBaiduNames) if (deleteQuiet(filesDir, name)) baiduCleared = true
            for (name in filesTvBaiduNames) if (deleteQuiet(filesTvDir, name)) baiduCleared = true
            for (name in filesCookieBaiduNames) if (deleteQuiet(filesCookieDir, name)) baiduCleared = true
            if (extFilesDir != null) {
                for (name in extBaiduNames) if (deleteQuiet(extFilesDir, name)) baiduCleared = true
            }
            if (extTvDir != null) {
                for (name in extTvBaiduNames) if (deleteQuiet(extTvDir, name)) baiduCleared = true
            }
            for (root in roots) {
                for (d in listOf(File(root, "TV"), File(root, "tvfan"), File(root, "TVBox"))) {
                    if (deleteQuiet(d, ".baiducookie")) baiduCleared = true
                    if (deleteQuiet(d, "baidu_cookie.txt")) baiduCleared = true
                }
            }
        }
        if (updateBaiduTokenm(File(filesDir, "tokenm.json"), baidu)) baiduCleared = true
        if (updateBaiduTokenm(File(filesTvDir, "tokenm.json"), baidu)) baiduCleared = true
            extFilesDir?.let { if (updateBaiduTokenm(File(it, "tokenm.json"), baidu)) baiduCleared = true }
            extTvDir?.let { if (updateBaiduTokenm(File(it, "tokenm.json"), baidu)) baiduCleared = true }
            
            val wexPrefs = context.getSharedPreferences("NewWexFnw_preferences", Context.MODE_PRIVATE).edit()
            val defPrefs = context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE).edit()
            if (quark.isNotEmpty()) {
                wexPrefs.putString("Wex_quark_cookie", quark)
                defPrefs.putString("quark_cookie", quark)
                defPrefs.putString("Wex_quark_cookie", quark)
            }
            if (uc.isNotEmpty()) {
                wexPrefs.putString("Wex_ucpan_cookie", uc)
                defPrefs.putString("uc_cookie", uc)
                defPrefs.putString("Wex_ucpan_cookie", uc)
            }
            if (baidu.isNotEmpty()) {
                wexPrefs.putString("Wex_baidu_cookie", baidu)
                defPrefs.putString("baidu_cookie", baidu)
                defPrefs.putString("Wex_baidu_cookie", baidu)
            }
            if (pan115.isNotEmpty()) {
                wexPrefs.putString("Wex_pan115_cookie", pan115)
                wexPrefs.putString("Wex_115_cookie", pan115)
                defPrefs.putString("115_cookie", pan115)
            }
            if (aliyun.isNotEmpty()) defPrefs.putString("ali_token", aliyun)
            if (bili.isNotEmpty()) defPrefs.putString("bili_cookie", bili)
            wexPrefs.apply()
            defPrefs.apply()
            val tvboxPrefs = context.getSharedPreferences("tvbox_cookie", Context.MODE_PRIVATE)
            val tvboxEdit = tvboxPrefs.edit()
            val defRawPrefs = context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)
            if (baidu.isNotEmpty()) {
                defPrefs.putString("bd_cookie", baidu).putString("baidu", baidu).apply()
                tvboxEdit.putString("baidu_cookie", baidu)
                    .putString("bd_cookie", baidu)
                    .putString("baidu", baidu)
                    .apply()
            } else {
                if (defRawPrefs.contains("baidu_cookie") || defRawPrefs.contains("bd_cookie") ||
                    defRawPrefs.contains("baidu") || defRawPrefs.contains("Wex_baidu_cookie") ||
                    tvboxPrefs.contains("baidu_cookie") || tvboxPrefs.contains("bd_cookie") ||
                    tvboxPrefs.contains("baidu")
                ) {
                    baiduCleared = true
                }
                wexPrefs.remove("Wex_baidu_cookie").apply()
                defPrefs.remove("baidu_cookie")
                    .remove("bd_cookie")
                    .remove("baidu")
                    .remove("Wex_baidu_cookie")
                    .apply()
                tvboxEdit.remove("baidu_cookie")
                    .remove("bd_cookie")
                    .remove("baidu")
                    .apply()
            }
            if (baidu.isEmpty() && baiduCleared) {
                syncedDriveCookiesCache.remove("baidu_cookie.txt")
                resetCachedAdapters()
            }
        }
    }
    private fun formatExceptionError(e: Throwable): String {
        val main = "${e.javaClass.name}: ${e.message ?: "unknown error"}"
        val cause = e.cause?.let { " | cause: ${it.javaClass.name}: ${it.message ?: "unknown"}" } ?: ""
        return main + cause
    }
        
    private fun readLine(input: BufferedInputStream): String? {
        val sb = StringBuilder()
        var b = input.read()
        if (b == -1) return null
        while (b != -1) {
            if (b == '\n'.code) break
            if (b != '\r'.code) sb.append(b.toChar())
            b = input.read()
        }
        return sb.toString()
    }

    private fun readExactBytes(input: BufferedInputStream, length: Int): ByteArray {
        if (length <= 0) return ByteArray(0)
        val buffer = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(buffer, offset, length - offset)
            if (read == -1) break
            offset += read
        }
        return if (offset == length) buffer else buffer.copyOf(offset)
    }

    private fun writeJsonResponse(socket: Socket, statusCode: Int, body: String) {
        val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
        val statusText = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            404 -> "Not Found"
            else -> "Internal Server Error"
        }
        val headers = buildString {
            append("HTTP/1.1 ").append(statusCode).append(' ').append(statusText).append("\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ").append(bodyBytes.size).append("\r\n")
            append("Connection: close\r\n\r\n")
        }
        val out = socket.getOutputStream()
        out.write(headers.toByteArray(StandardCharsets.UTF_8))
        out.write(bodyBytes)
        out.flush()
    }

    private fun syncDriveCookies(driveCookies: JSONObject?) {
        if (driveCookies == null) return
        runCatching {
            val targetDirs = mutableListOf(
                context.filesDir,
                File(context.filesDir, "TV")
            )
            context.getExternalFilesDir(null)?.let { targetDirs.add(File(it, "TV")) }
            val mapping = listOf(
                "quark" to listOf("quark_cookie.txt"),
                "uc" to listOf("uc_cookie.txt"),
                "aliyun" to listOf("ali_token.txt", "token.txt"),
                "baidu" to listOf("baidu_cookie.txt"),
                "pan115" to listOf("115_cookie.txt"),
                "pan123" to listOf("123_cookie.txt"),
                "guangya" to listOf("123_cookie.txt"),
                "xunlei" to listOf("xunlei_cookie.txt")
            )
            for ((key, fileNames) in mapping) {
                val value = driveCookies.optString(key, "").trim()
                if (value.isEmpty()) continue
                for (fileName in fileNames) {
                    if (syncedDriveCookiesCache[fileName] == value) continue
                    var allOk = true
                    for (dir in targetDirs) {
                        val ok = runCatching {
                            if (!dir.exists()) dir.mkdirs()
                            File(dir, fileName).writeText(value)
                            true
                        }.getOrDefault(false)
                        if (!ok) allOk = false
                    }
                    if (allOk) {
                        syncedDriveCookiesCache[fileName] = value
                    }
                }
            }
        }
    }

    companion object {
        private val loaderCache = ConcurrentHashMap<String, DexClassLoader>()
        private val initializedJars = ConcurrentHashMap.newKeySet<String>()
        private val jarLoadLock = Any()
        private val syncedDriveCookiesCache = ConcurrentHashMap<String, String>()

        @Volatile
        private var currentActivityRef: java.lang.ref.WeakReference<android.app.Activity>? = null
        @Volatile private var activeInstance: AndroidSpiderBridge? = null
        fun resetCachedAdapters() { activeInstance?.adapterCache?.clear() }
        
        @JvmStatic
        fun updateCurrentActivity(activity: android.app.Activity?) {
            currentActivityRef = activity?.let { java.lang.ref.WeakReference(it) }
            for (loader in loaderCache.values) {
                runCatching {
                    val initClass = loader.loadClass("com.github.catvod.spider.Init")
                    val setActivityMethod = initClass.getMethod("setActivity", android.app.Activity::class.java)
                    setActivityMethod.invoke(null, activity)
                }
            }
        }
        fun writeDriveCookiesToDisk(context: Context, cookies: Map<String, String>) {
            runCatching {
                val roots = mutableListOf<File>()
                roots.add(context.filesDir)
                roots.add(context.cacheDir)
                context.getExternalFilesDir(null)?.let { roots.add(it) }
                runCatching { android.os.Environment.getExternalStorageDirectory() }
                    .getOrNull()
                    ?.takeIf { it.exists() && it.canWrite() }
                    ?.let { roots.add(it) }

                val dirs = mutableListOf<File>()
                for (r in roots) {
                    dirs.add(r)
                    dirs.add(File(r, "TV"))
                    dirs.add(File(r, "TVBox"))
                    dirs.add(File(r, "tvfan"))
                }

                val fileMap = mapOf(
                    "quark" to listOf("quark_cookie.txt", ".quarkcookie"),
                    "uc" to listOf("uc_cookie.txt", ".ucpancookie"),
                    "aliyun" to listOf("ali_token.txt", "aliyun.txt", ".alitoken", "token.txt"),
                    "baidu" to listOf("baidu.txt", "baidu_cookie.txt", ".baiducookie"),
                    "pan115" to listOf("115_cookie.txt", "115.txt", ".115cookie"),
                    "pan123" to listOf("123_cookie.txt", "cloud123.txt"),
                    "guangya" to listOf("guangya.txt", "123_cookie.txt"),
                    "bili" to listOf("bili_cookie.txt"),
                    "bilibili" to listOf("bili_cookie.txt"),
                    "xunlei" to listOf("xunlei.txt", "xunlei_cookie.txt", "xunlei_token.txt", ".xunleicookie")
                )
                val toTvboxJson = { v: String ->
                    if (v.startsWith("{") && v.endsWith("}")) v
                    else JSONObject().apply { put("cookie", v); put("token", v); put("nickname", "已同步") }.toString()
                }
                for ((key, raw) in cookies) {
                    val value = raw.trim()
                    if (value.isEmpty()) continue
                    val names = fileMap[key] ?: continue
                    val jsonVal = toTvboxJson(value)
                    for (dir in dirs) {
                        val isTvbox = dir.name.equals("TVBox", ignoreCase = true)
                        runCatching {
                            if (!dir.exists()) dir.mkdirs()
                            names.forEach { n ->
                                val content = if (isTvbox && !n.startsWith(".")) jsonVal else value
                                File(dir, n).writeText(content, Charsets.UTF_8)
                            }
                        }
                    }
                }
            }
            resetCachedAdapters()
        }
        fun readDriveCookiesFromDisk(context: Context): Map<String, String> =
            runCatching {
                val dirs = listOfNotNull(context.filesDir, File(context.filesDir, "TV"), context.getExternalFilesDir(null)?.let { File(it, "TV") })
                val reverseMap = mapOf("quark" to listOf("quark_cookie.txt"), "uc" to listOf("uc_cookie.txt"), "aliyun" to listOf("ali_token.txt", "token.txt"), "baidu" to listOf("baidu_cookie.txt"), "pan115" to listOf("115_cookie.txt"), "pan123" to listOf("123_cookie.txt"), "xunlei" to listOf("xunlei_cookie.txt"))
                val result = linkedMapOf<String, String>()
                for ((key, names) in reverseMap) {
                    var bestTime = -1L
                    var bestVal = ""
                    for (dir in dirs) { for (name in names) { runCatching { val f = File(dir, name); if (f.exists() && f.isFile) { val t = f.readText().trim(); val m = f.lastModified(); if (t.isNotEmpty() && m >= bestTime) { bestTime = m; bestVal = t } } } } }
                    if (bestVal.isNotEmpty()) result[key] = bestVal
                }
                result
            }.getOrElse { emptyMap() }
        private const val LOOPBACK_HOST = "127.0.0.1"
    }

    private class LocalSpiderAdapter(
        private val instance: Any,
        private val clazz: Class<*>
    ) {
        fun home(filter: Boolean): String {
            return mergeHomeVideo(invokeString("homeContent", arrayOf(Boolean::class.javaPrimitiveType!!), arrayOf(filter)))
        }
        private fun mergeHomeVideo(raw: String): String = runCatching { val json = JSONObject(raw); val list = json.optJSONArray("list"); if (list == null || list.length() == 0) { val v = runCatching { invokeString("homeVideoContent", emptyArray(), emptyArray()) }.getOrNull(); if (!v.isNullOrBlank()) { val vl = JSONObject(v).optJSONArray("list"); if (vl != null && vl.length() > 0) json.put("list", vl) } }; json.toString() }.getOrDefault(raw)
                fun category(tid: String, pg: String, filter: Boolean, extend: HashMap<String, String>): String = invokeString("categoryContent", arrayOf(String::class.java, String::class.java, Boolean::class.javaPrimitiveType!!, HashMap::class.java), arrayOf(tid, pg, filter, extend))
                
        fun detail(ids: List<String>): String {
            return invokeString("detailContent", arrayOf(List::class.java), arrayOf(ArrayList(ids)))
        }

        fun search(keyword: String, quick: Boolean, pg: String): String {
            return try {
                invokeString(
                    "searchContent",
                    arrayOf(String::class.java, Boolean::class.javaPrimitiveType!!, String::class.java),
                    arrayOf(keyword, quick, pg)
                )
            } catch (_: NoSuchMethodException) {
                invokeString(
                    "searchContent",
                    arrayOf(String::class.java, Boolean::class.javaPrimitiveType!!),
                    arrayOf(keyword, quick)
                )
            }
        }

        fun play(flag: String, id: String, vipFlags: List<String>): String {
            return invokeString(
                "playerContent",
                arrayOf(String::class.java, String::class.java, List::class.java),
                arrayOf(flag, id, vipFlags)
            )
        }

        private fun invokeString(name: String, paramTypes: Array<Class<*>>, args: Array<Any>): String {
            val method = try { clazz.getMethod(name, *paramTypes) } catch (_: NoSuchMethodException) { clazz.methods.firstOrNull { it.name == name && it.parameterTypes.size == args.size } ?: throw NoSuchMethodException(name) }
            val res = method.invoke(instance, *args)
            return res?.toString() ?: JSONObject().toString()
        }

        companion object {
            fun load(
                context: Context,
                siteId: String,
                jarPath: String,
                api: String,
                ext: String
            ): LocalSpiderAdapter {
                require(jarPath.isNotBlank()) { "jar_path is required for site $siteId" }
                require(api.isNotBlank()) { "api is required for site $siteId" }

               fun prepareReadOnlyJar(rawPath: String): File {
                val src = File(rawPath)
                require(src.exists()) { "Spider jar not found: $rawPath" }
                val target = File(context.codeCacheDir, "spider_jars/${src.name}_${src.length()}.jar")
                target.parentFile?.mkdirs()
                if (target.exists() && target.length() == src.length()) {
                    if (target.canWrite()) {
                        target.setWritable(false, false)
                        target.setReadOnly()
                    }
                    return target
                }
                if (target.exists() && !target.canWrite()) {
                    target.setWritable(true, false)
                }
                src.copyTo(target, overwrite = true)
                target.setWritable(false, false)
                target.setReadOnly()
                return target
            }

            val classLoader = synchronized(jarLoadLock) {
                loaderCache.getOrPut(jarPath) {
                    val target = prepareReadOnlyJar(jarPath)
                    val optimizedDir = File(context.codeCacheDir, "spider_opt").apply { mkdirs() }
                    DexClassLoader(
                        target.absolutePath,
                        optimizedDir.absolutePath,
                        null,
                        context.classLoader
                    )
                }
            }
           if (!initializedJars.contains(jarPath)) {
               runCatching {
                   val initClass = classLoader.loadClass("com.github.catvod.spider.Init")
                   initClass.getMethod("init", Context::class.java).invoke(null, context.applicationContext)
                   initializedJars.add(jarPath)
                   currentActivityRef?.get()?.let { activity ->
                       runCatching {
                           initClass.getMethod("setActivity", android.app.Activity::class.java).invoke(null, activity)
                       }
                   }
               }
           }
                val className = if (api.startsWith("csp_")) {
                    "com.github.catvod.spider.${api.removePrefix("csp_")}"
                } else {
                    api
                }

                val clazz = classLoader.loadClass(className)
                val instance = clazz.getDeclaredConstructor().newInstance()
                runCatching { (runCatching { clazz.getField("siteKey") }.getOrNull() ?: clazz.getDeclaredField("siteKey")).apply { isAccessible = true }.set(instance, siteId) }

                try {
                    clazz.getMethod("init", Context::class.java, String::class.java)
                        .invoke(instance, context, ext)
                } catch (_: NoSuchMethodException) {
                    try {
                        clazz.getMethod("init", Context::class.java).invoke(instance, context)
                    } catch (_: NoSuchMethodException) {
                    }
                }

                return LocalSpiderAdapter(instance, clazz)
            }
        }
    }

   
}
