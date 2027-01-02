package com.solisreel.android.v2

import android.content.Context
import com.solisreel.android.CastAvatar
import com.solisreel.android.MetadataScraper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore

data class EnrichedMediaMeta(
    val rating: String = "",
    val year: String = "",
    val area: String = "",
    val genres: List<String> = emptyList(),
    val summary: String = "",
    val cast: List<CastAvatar> = emptyList(),
    val backdropUrl: String = "",
    val posterUrl: String = "",
    val stills: List<String> = emptyList(),
    val logoUrl: String = "",
    val tmdbRating: String = ""
)

data class TmdbConfig(
    val apiKey: String = "",
    val apiBase: String = "api.tmdb.org",
    val imageBase: String = "image.tmdb.org",
val preferredIpWifi: String = "",
val preferredIpMobile: String = ""
)

data class CleanEpisodeLabel(
    val title: String,
    val badge: String
)

object SolisMediaEnricher {
    private const val DOUBAN_HOST = "https://m.douban.com"
    private const val WECHAT_HOST = "servicewechat.com"
    private const val TMDB_PREFS = "solis_tmdb_prefs"
    private const val KEY_TMDB_API_KEY = "tmdb_api_key"
    private const val KEY_TMDB_API_BASE = "tmdb_api_base"
    private const val KEY_TMDB_IMAGE_BASE = "tmdb_image_base"
    private const val KEY_TMDB_IP_WIFI = "tmdb_preferred_ip_wifi"
    private const val KEY_TMDB_IP_MOBILE = "tmdb_preferred_ip_mobile"
    const val DEFAULT_TMDB_API_BASE = "api.tmdb.org"
    const val DEFAULT_TMDB_IMAGE_BASE = "image.tmdb.org"

    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    private const val WECHAT_UA =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 MicroMessenger/8.0.47(0x18002f2c) NetType/WIFI Language/zh_CN"
    private const val TIMEOUT_MS = 4500
    private const val MISS_TTL_MS = 30_000L
    private val cache = ConcurrentHashMap<String, EnrichedMediaMeta>()
    private val fastPosterCache = ConcurrentHashMap<String, EnrichedMediaMeta>()
    private val workingPosterByTitle = ConcurrentHashMap<String, String>()
    val workingPosterVersion = androidx.compose.runtime.mutableIntStateOf(0)
    private val missCache = ConcurrentHashMap<String, Long>()
    private val logoCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val tmdbBundleCache = ConcurrentHashMap<String, TmdbBundle>()
    private val tmdbMissSet = ConcurrentHashMap.newKeySet<String>()
    private const val DISK_CACHE_PREFS = "solis_media_enrich_disk_v18"
    private const val DISK_TTL_MS = 7L * 24L * 3600L * 1000L
    @Volatile private var appCtx: Context? = null
    @Volatile private var diskLoaded = false
    private val doubanSemaphore = Semaphore(2)
    private val directCdnSemaphore = Semaphore(4)
    private val doubanGridSemaphore = Semaphore(1)
    private val directMissSet = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var lastDoubanReqAt = 0L
    @Volatile private var doubanCooldownUntil = 0L

    private fun buildHttps(host: String, path: String) = "https" + "://" + host + path

    private fun builtinTmdbKey(): String = com.solisreel.android.BuildConfig.DEFAULT_TMDB_KEY.trim()
    private fun builtinTmdbApiBase(): String = normalizeHost(com.solisreel.android.BuildConfig.DEFAULT_TMDB_API_BASE, DEFAULT_TMDB_API_BASE)
    private fun builtinTmdbImageBase(): String = normalizeHost(com.solisreel.android.BuildConfig.DEFAULT_TMDB_IMAGE_BASE, DEFAULT_TMDB_IMAGE_BASE)

    @Volatile
    private var tmdbApiKey: String = builtinTmdbKey()

    @Volatile
    private var tmdbApiBase: String = builtinTmdbApiBase()

    @Volatile
    private var tmdbImageBase: String = builtinTmdbImageBase()
    @Volatile private var tmdbPreferredIpWifi: String = ""
    @Volatile private var tmdbPreferredIpMobile: String = ""
    @Volatile private var externalImagePool: okhttp3.ConnectionPool? = null

    fun registerImageConnectionPool(pool: okhttp3.ConnectionPool) {
        externalImagePool = pool
    }

    private fun isCellularNetwork(): Boolean {
        val ctx = appCtx ?: return false
        return runCatching {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return@runCatching false
            val net = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(net) ?: return@runCatching false
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) &&
                !caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) &&
                !caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
        }.getOrDefault(false)
    }

    private fun parsePreferredIps(raw: String): List<java.net.InetAddress> {
        if (raw.isBlank()) return emptyList()
        val ipRegex = Regex("""^[0-9a-fA-F:.]+$""")
        return raw.split(Regex("""[\s,;，；]+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() && ipRegex.matches(it) }
            .distinct()
            .mapNotNull { ip -> runCatching { java.net.InetAddress.getByName(ip) }.getOrNull() }
    }

    val tmdbDns: okhttp3.Dns = object : okhttp3.Dns {
        override fun lookup(hostname: String): List<java.net.InetAddress> {
            val h = hostname.trim().lowercase(Locale.ROOT)
            val apiH = normalizeHost(tmdbApiBase, DEFAULT_TMDB_API_BASE).lowercase(Locale.ROOT)
            val imgH = normalizeHost(tmdbImageBase, DEFAULT_TMDB_IMAGE_BASE).lowercase(Locale.ROOT)
            if (h != apiH && h != imgH) {
                return okhttp3.Dns.SYSTEM.lookup(hostname)
            }
            val rawIps = if (isCellularNetwork()) tmdbPreferredIpMobile else tmdbPreferredIpWifi
            val preferred = parsePreferredIps(rawIps)
            if (preferred.isEmpty()) {
                return okhttp3.Dns.SYSTEM.lookup(hostname)
            }
            val fallback = runCatching { okhttp3.Dns.SYSTEM.lookup(hostname) }.getOrDefault(emptyList())
            return (preferred + fallback).distinctBy { it.hostAddress }
        }
    }

    private val tmdbOkHttp: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .dns(tmdbDns)
            .connectTimeout(TIMEOUT_MS.toLong(), java.util.concurrent.TimeUnit.MILLISECONDS)
            .readTimeout(TIMEOUT_MS.toLong(), java.util.concurrent.TimeUnit.MILLISECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val SIZE_TAG_REGEX = Regex("""^\s*[\[\(【（]\s*(\d+(?:\.\d+)?\s*[KMGT]?B)\s*[\]\)】）]\s*""", RegexOption.IGNORE_CASE)
    private val INLINE_SIZE_REGEX = Regex("""[\[\(【（]\s*(\d+(?:\.\d+)?\s*[KMGT]?B)\s*[\]\)】）]""", RegexOption.IGNORE_CASE)
    private val QUALITY_REGEX = Regex("""\b(8K|4K|2160P|1080P|720P|HDR10\+?|HDR|DV|Dolby|HEVC|REMUX|BluRay|60FPS|60帧)\b""", RegexOption.IGNORE_CASE)
    private val EXT_REGEX = Regex("""\.(mp4|mkv|avi|mov|ts|flv|m3u8|webm)$""", RegexOption.IGNORE_CASE)
    private val TRAILING_BRACKET_NOISE = Regex("""\s*[\[\(【（][^\]\)】）]{2,40}[\]\)】）]\s*$""")
    private val LEADING_SITE_TAG = Regex("""^\s*[\[\(【（][^\]\)】）]{1,18}[\]\)】）]\s*""")

    private data class TmdbBundle(
        val posterUrl: String = "",
        val backdropUrl: String = "",
        val logoUrl: String = "",
        val rating: String = "",
        val summary: String = "",
        val year: String = ""
    )

    private fun normalizeHost(raw: String, fallback: String): String {
        val cleaned = raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
        return cleaned.ifBlank { fallback }
    }

    fun init(context: Context) {
        val ctx = context.applicationContext
        appCtx = ctx
        if (!diskLoaded) {
            synchronized(this) {
                if (!diskLoaded) {
                    runCatching {
                        val prefs = ctx.getSharedPreferences(DISK_CACHE_PREFS, Context.MODE_PRIVATE)
                        prefs.all.forEach { (k, v) ->
                            if (k.startsWith("wp_") && v is String && v.startsWith("http")) {
                                val key = k.removePrefix("wp_")
                                if (key.isNotBlank()) workingPosterByTitle[key] = v
                            }
                        }
                    }
                    diskLoaded = true
                }
            }
        }
    }

    fun hasTmdbConfig(): Boolean = tmdbApiKey.isNotBlank()

    fun loadTmdbConfig(context: Context) {
        init(context)
        val prefs = context.applicationContext.getSharedPreferences(TMDB_PREFS, Context.MODE_PRIVATE)
       val userKey = prefs.getString(KEY_TMDB_API_KEY, "").orEmpty().trim()
        tmdbApiKey = userKey.ifBlank { builtinTmdbKey() }
        val rawApiBase = prefs.getString(KEY_TMDB_API_BASE, "").orEmpty().trim()
        tmdbApiBase = if (rawApiBase.isBlank() || rawApiBase.equals("api.themoviedb.org", ignoreCase = true) || rawApiBase.equals(DEFAULT_TMDB_API_BASE, ignoreCase = true)) builtinTmdbApiBase() else normalizeHost(rawApiBase, builtinTmdbApiBase())
        val rawImageBase = prefs.getString(KEY_TMDB_IMAGE_BASE, "").orEmpty().trim()
        tmdbImageBase = if (rawImageBase.isBlank() || rawImageBase.equals(DEFAULT_TMDB_IMAGE_BASE, ignoreCase = true)) builtinTmdbImageBase() else normalizeHost(rawImageBase, builtinTmdbImageBase())
        tmdbPreferredIpWifi = prefs.getString(KEY_TMDB_IP_WIFI, "").orEmpty().trim()
        tmdbPreferredIpMobile = prefs.getString(KEY_TMDB_IP_MOBILE, "").orEmpty().trim()
    }

    fun saveTmdbConfig(
        context: Context,
        apiKey: String,
        apiBase: String = DEFAULT_TMDB_API_BASE,
        imageBase: String = DEFAULT_TMDB_IMAGE_BASE,
        preferredIpWifi: String = "",
        preferredIpMobile: String = ""
    ) {
       val cleanKey = apiKey.trim()
        val rawApiBase = apiBase.trim()
        val rawImageBase = imageBase.trim()
        val cleanIpWifi = preferredIpWifi.trim()
        val cleanIpMobile = preferredIpMobile.trim()
        context.applicationContext.getSharedPreferences(TMDB_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TMDB_API_KEY, cleanKey)
            .putString(KEY_TMDB_API_BASE, rawApiBase)
            .putString(KEY_TMDB_IMAGE_BASE, rawImageBase)
            .putString(KEY_TMDB_IP_WIFI, cleanIpWifi)
            .putString(KEY_TMDB_IP_MOBILE, cleanIpMobile)
            .apply()
        tmdbApiKey = cleanKey.ifBlank { builtinTmdbKey() }
        tmdbApiBase = if (rawApiBase.isBlank() || rawApiBase.equals("api.themoviedb.org", ignoreCase = true) || rawApiBase.equals(DEFAULT_TMDB_API_BASE, ignoreCase = true)) builtinTmdbApiBase() else normalizeHost(rawApiBase, builtinTmdbApiBase())
        tmdbImageBase = if (rawImageBase.isBlank() || rawImageBase.equals(DEFAULT_TMDB_IMAGE_BASE, ignoreCase = true)) builtinTmdbImageBase() else normalizeHost(rawImageBase, builtinTmdbImageBase())
        tmdbPreferredIpWifi = cleanIpWifi
        tmdbPreferredIpMobile = cleanIpMobile
        cache.clear()
        fastPosterCache.clear()
        missCache.clear()
        logoCache.clear()
        tmdbBundleCache.clear()
        tmdbMissSet.clear()
        workingPosterByTitle.clear()
        directMissSet.clear()
        runCatching {
            context.applicationContext.getSharedPreferences(DISK_CACHE_PREFS, Context.MODE_PRIVATE)
                .edit().clear().apply()
        }
        runCatching { tmdbOkHttp.connectionPool.evictAll() }
        runCatching { externalImagePool?.evictAll() }
    }

    fun getTmdbConfig(context: Context): TmdbConfig {
        val prefs = context.applicationContext.getSharedPreferences(TMDB_PREFS, Context.MODE_PRIVATE)
        return TmdbConfig(
            apiKey = prefs.getString(KEY_TMDB_API_KEY, "").orEmpty().trim(),
            apiBase = normalizeHost(
                prefs.getString(KEY_TMDB_API_BASE, DEFAULT_TMDB_API_BASE).orEmpty(),
                DEFAULT_TMDB_API_BASE
            ),
            imageBase = normalizeHost(
                prefs.getString(KEY_TMDB_IMAGE_BASE, DEFAULT_TMDB_IMAGE_BASE).orEmpty(),
                DEFAULT_TMDB_IMAGE_BASE
            ),
            preferredIpWifi = prefs.getString(KEY_TMDB_IP_WIFI, "").orEmpty().trim(),
            preferredIpMobile = prefs.getString(KEY_TMDB_IP_MOBILE, "").orEmpty().trim()
        )
    }

    fun cleanEpisodeLabel(raw: String, index: Int): CleanEpisodeLabel {
        var text = raw.trim()
        var badge = ""
        SIZE_TAG_REGEX.find(text)?.let { m ->
            badge = m.groupValues[1].uppercase().replace(" ", "")
            text = text.removeRange(m.range).trim()
        }
        if (badge.isEmpty()) {
            INLINE_SIZE_REGEX.find(text)?.let { m ->
                badge = m.groupValues[1].uppercase().replace(" ", "")
                text = text.replace(m.value, " ").trim()
            }
        }
        if (badge.isEmpty()) {
            QUALITY_REGEX.find(text)?.let { m ->
                badge = m.groupValues[1].uppercase()
            }
        }
        text = LEADING_SITE_TAG.replace(text, "").trim()
        text = EXT_REGEX.replace(text, "").trim()
        text = TRAILING_BRACKET_NOISE.replace(text, "").trim()
        text = text.replace(Regex("""\s+"""), " ").trim()
        if (text.isBlank()) {
            text = "第 ${index + 1} 集"
        } else if (text.all { it.isDigit() } && text.length <= 3) {
            text = "第 ${text.toIntOrNull() ?: (index + 1)} 集"
        }
        return CleanEpisodeLabel(title = text, badge = badge)
    }

    fun cleanContinueSubtitle(rawEpisode: String): String {
        val cleaned = cleanEpisodeLabel(rawEpisode, 0)
        return if (cleaned.title.isBlank()) "继续播放" else cleaned.title
    }

    fun cleanContinueTitle(rawTitle: String): String {
        var t = rawTitle.trim()
        t = t.substringBefore(" · [").substringBefore("·[").substringBefore(" · 4K").substringBefore(" · 1080")
        t = INLINE_SIZE_REGEX.replace(t, " ").trim()
        t = EXT_REGEX.replace(t, "").trim()
        t = TRAILING_BRACKET_NOISE.replace(t, "").trim()
        t = t.replace(Regex("""[\s·\-]+$"""), "").trim()
        return t.ifBlank { rawTitle.trim() }
    }

    private fun sanitizeTitleForSearch(rawTitle: String): String {
        return rawTitle
            .replace(Regex("""[（(\[【][^）)\]】]{1,18}[）)\]】]"""), " ")
            .replace(Regex("""(真彩|臻彩|杜比视界|4K|60HZ|高码|HDR|SDR)""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s*(?:19|20)\d{2}\s*$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun canonicalPosterKey(rawTitle: String): String {
        val sanitized = sanitizeTitleForSearch(rawTitle)
        return MetadataScraper.cleanTitleForSearch(sanitized)
            .replace(Regex("""[\s\p{P}]+"""), "")
            .lowercase(Locale.ROOT)
    }

    fun rememberWorkingPoster(rawTitle: String, url: String) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http")) return
        val key = canonicalPosterKey(rawTitle)
        if (key.isBlank()) return
        if (workingPosterByTitle.size >= 1200) workingPosterByTitle.clear()
        workingPosterByTitle[key] = cleanUrl
        android.os.Handler(android.os.Looper.getMainLooper()).post { runCatching { workingPosterVersion.intValue += 1 } }
        runCatching {
            appCtx?.getSharedPreferences(DISK_CACHE_PREFS, Context.MODE_PRIVATE)
                ?.edit()?.putString("wp_" + key, cleanUrl)?.apply()
        }
    }

    fun lookupWorkingPoster(rawTitle: String): String? {
        val key = canonicalPosterKey(rawTitle)
        if (key.isBlank()) return null
        return workingPosterByTitle[key]?.takeIf { it.startsWith("http") } ?: cache[key]?.posterUrl?.takeIf { it.startsWith("http") } ?: cache[MetadataScraper.cleanTitleForSearch(sanitizeTitleForSearch(rawTitle))]?.posterUrl?.takeIf { it.startsWith("http") }
    }

    private fun serializeMeta(meta: EnrichedMediaMeta): String {
        val obj = JSONObject()
        obj.put("ts", System.currentTimeMillis())
        obj.put("rating", meta.rating)
        obj.put("year", meta.year)
        obj.put("area", meta.area)
        val genresArr = JSONArray()
        meta.genres.forEach { if (it.isNotBlank()) genresArr.put(it) }
        obj.put("genres", genresArr)
        obj.put("summary", meta.summary)
        obj.put("backdropUrl", meta.backdropUrl)
        obj.put("posterUrl", meta.posterUrl)
        obj.put("logoUrl", meta.logoUrl)
        obj.put("tmdbRating", meta.tmdbRating)
        val stillsArr = JSONArray()
        meta.stills.forEach { if (it.isNotBlank()) stillsArr.put(it) }
        obj.put("stills", stillsArr)
        val castArr = JSONArray()
        meta.cast.forEach { c ->
            val cObj = JSONObject()
            cObj.put("name", c.name)
            cObj.put("role", c.role)
            cObj.put("avatarUrl", c.avatarUrl)
            castArr.put(cObj)
        }
        obj.put("cast", castArr)
        return obj.toString()
    }

    private fun deserializeMeta(jsonStr: String): EnrichedMediaMeta? {
        return runCatching {
            val obj = JSONObject(jsonStr)
            val ts = obj.optLong("ts", 0L)
            if (ts <= 0L || System.currentTimeMillis() - ts > DISK_TTL_MS) return null
            val genres = mutableListOf<String>()
            val genresArr = obj.optJSONArray("genres")
            if (genresArr != null) {
                for (i in 0 until genresArr.length()) {
                    val g = genresArr.optString(i)
                    if (g.isNotBlank()) genres.add(g)
                }
            }
            val stills = mutableListOf<String>()
            val stillsArr = obj.optJSONArray("stills")
            if (stillsArr != null) {
                for (i in 0 until stillsArr.length()) {
                    val s = stillsArr.optString(i)
                    if (s.isNotBlank()) stills.add(s)
                }
            }
            val cast = mutableListOf<CastAvatar>()
            val castArr = obj.optJSONArray("cast")
            if (castArr != null) {
                for (i in 0 until castArr.length()) {
                    val cObj = castArr.optJSONObject(i) ?: continue
                    val cName = cObj.optString("name")
                    if (cName.isBlank()) continue
                    cast.add(
                        CastAvatar(
                            name = cName,
                            avatarUrl = cObj.optString("avatarUrl"),
                            role = cObj.optString("role")
                        )
                    )
                }
            }
            EnrichedMediaMeta(
                rating = obj.optString("rating"),
                year = obj.optString("year"),
                area = obj.optString("area"),
                genres = genres,
                summary = obj.optString("summary"),
                cast = cast,
                backdropUrl = obj.optString("backdropUrl"),
                posterUrl = obj.optString("posterUrl"),
                stills = stills,
                logoUrl = obj.optString("logoUrl"),
                tmdbRating = obj.optString("tmdbRating")
            )
        }.getOrNull()
    }

    private fun readDiskMeta(prefix: String, key: String): EnrichedMediaMeta? {
        if (key.isBlank()) return null
        val raw = runCatching {
            appCtx?.getSharedPreferences(DISK_CACHE_PREFS, Context.MODE_PRIVATE)
                ?.getString(prefix + key, null)
        }.getOrNull() ?: return null
        return deserializeMeta(raw)
    }

    private fun writeDiskMeta(prefix: String, key: String, meta: EnrichedMediaMeta) {
        if (key.isBlank()) return
        runCatching {
            appCtx?.getSharedPreferences(DISK_CACHE_PREFS, Context.MODE_PRIVATE)
                ?.edit()?.putString(prefix + key, serializeMeta(meta))?.apply()
        }
    }

    private fun extractCoreTitle(query: String): String {
        return query
            .substringBefore(":")
            .substringBefore("：")
            .replace(Regex("""\s*第[一二三四五六七八九十百0-9]+[季部].*"""), "")
            .replace(Regex("""\s+Season\s+\d+.*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""(动画版|动漫版|动画|动漫|年番|番剧|剧场版|电影版|真人版|国语版|粤语版|未删减版?)$"""), "")
            .trim()
    }

    private fun extractSequelNum(s: String): String {
        val mSeason = Regex("""第([0-9一二三四五六七八九十]{1,2})[季部辑篇]""").find(s)
        if (mSeason != null) {
            val raw = mSeason.groupValues[1]
            return mapOf("一" to "1", "二" to "2", "三" to "3", "四" to "4", "五" to "5", "六" to "6", "七" to "7", "八" to "8", "九" to "9", "十" to "10")[raw] ?: raw
        }
        val mTail = Regex("""(?:^|[^0-9])([1-9]|1[0-9]|20)$""").find(s)
        return mTail?.groupValues?.get(1).orEmpty()
    }

    private fun isTitleRelevant(candidate: String, query: String): Boolean {
        val htmlTagRegex = Regex("""<[^>]+>""")
        val stripRegex = Regex("""[\s\p{P}]+""")
        val c = candidate.replace(htmlTagRegex, "").replace(stripRegex, "").lowercase(Locale.ROOT)
        val q = query.replace(htmlTagRegex, "").replace(stripRegex, "").lowercase(Locale.ROOT)
        if (c.isBlank() || q.isBlank()) return false
        // 严格续集数字校验：防止「复仇者联盟5」错配成第1部「复仇者联盟」或第4部，反之亦然
        if (extractSequelNum(q) != extractSequelNum(c)) return false
       if (c == q) return true
        val cCore = extractCoreTitle(candidate).replace(htmlTagRegex, "").replace(stripRegex, "").lowercase(Locale.ROOT)
        val qCore = extractCoreTitle(query).replace(htmlTagRegex, "").replace(stripRegex, "").lowercase(Locale.ROOT)
        if (cCore.isNotBlank() && qCore.isNotBlank() && cCore == qCore) return true
        // 正向包含：候选标题以查询标题开头或高度覆盖，防止极短词泛匹配
        if (q.length >= 2 && c.startsWith(q) && c.length <= maxOf(q.length * 2 + 4, q.length + 8)) return true
        if (qCore.length >= 3 && cCore.startsWith(qCore) && cCore.length <= qCore.length * 2 + 4) return true
        if (qCore.length >= 4 && cCore.contains(qCore) && qCore.length * 10 >= cCore.length * 6) return true
        // 严格反向包含：禁止长片名反向匹配 2 字泛词（要求候选核心标题 >= 3 字且占查询核心长度 >= 60%）
        if (cCore.length >= 3 && qCore.startsWith(cCore) && cCore.length * 10 >= qCore.length * 6) return true
        if (c.length >= 4 && q.contains(c) && c.length * 10 >= q.length * 7) return true
        return false
    }

    private fun extractSeasonNumber(text: String): Int? {
        val t = text.trim()
        if (t.isBlank()) return null
        val cnMap = mapOf(
            "一" to 1, "二" to 2, "三" to 3, "四" to 4, "五" to 5,
            "六" to 6, "七" to 7, "八" to 8, "九" to 9, "十" to 10,
            "十一" to 11, "十二" to 12, "十三" to 13, "十四" to 14, "十五" to 15,
            "十六" to 16, "十七" to 17, "十八" to 18, "十九" to 19, "二十" to 20
        )
        Regex("""第([一二三四五六七八九十\d]+)[季部]""").find(t)?.let { m ->
            val raw = m.groupValues[1]
            raw.toIntOrNull()?.let { if (it in 1..99) return it }
            cnMap[raw]?.let { return it }
        }
        Regex("""Season\s*(\d+)""", RegexOption.IGNORE_CASE).find(t)?.let { m ->
            m.groupValues[1].toIntOrNull()?.let { if (it in 1..99) return it }
        }
        Regex("""\bS0?(\d{1,2})\b""", RegexOption.IGNORE_CASE).find(t)?.let { m ->
            m.groupValues[1].toIntOrNull()?.let { if (it in 1..99) return it }
        }
        return null
    }

    private fun stripSeasonSuffix(text: String): String {
        return text
            .replace(Regex("""\s*第[一二三四五六七八九十\d]+[季部]\s*"""), " ")
            .replace(Regex("""\s*Season\s*\d+\s*""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s*\bS0?\d{1,2}\b\s*""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun scoreDoubanCandidate(obj: JSONObject, target: JSONObject, reqSeason: Int?, preferAnime: Boolean, query: String = ""): Int {
        var score = 0
        if (preferAnime && isAnimeDoubanItem(obj, target)) score += 50
        val candTitle = target.optString("title", obj.optString("title", "")).trim()
        val candSeason = extractSeasonNumber(candTitle)
        if (reqSeason == null) {
            score += when {
                candSeason != null && candSeason > 1 -> -120
                candSeason == null || candSeason == 1 -> 60
                else -> 0
            }
            val stripRegex = Regex("""[\s\p{P}]+""")
            val normCand = candTitle.replace(stripRegex, "").lowercase(Locale.ROOT)
            val normQuery = query.replace(stripRegex, "").lowercase(Locale.ROOT)
            if (normQuery.isNotBlank() && normCand == normQuery) {
                score += 80
            }
        } else {
            score += when {
                candSeason == reqSeason -> 120
                candSeason != null && candSeason != reqSeason -> -120
                candSeason == null && reqSeason == 1 -> 40
                candSeason == null && reqSeason > 1 -> -60
                else -> 0
            }
        }
        return score
    }

    private fun fetchPosterFromDoubanWeixin(title: String, preferAnime: Boolean = false): Pair<String, String> {
        val q = title.trim()
        if (q.isBlank()) return "" to ""
        return runCatching {
            val reqSeason = extractSeasonNumber(q)
            val referer = DOUBAN_HOST + "/search/"
            val queryAttempts = mutableListOf<String>(); if (preferAnime && !q.contains("动画") && !q.contains("动漫")) { queryAttempts.add("$q 动画") }; queryAttempts.add(q)
            val stripped = stripSeasonSuffix(q)
            if (reqSeason != null && stripped.isNotBlank() && stripped != q) {
                queryAttempts.add(stripped)
            }
            for ((attemptIdx, attemptQ) in queryAttempts.withIndex()) {
                val encoded = URLEncoder.encode(attemptQ, "UTF-8")
                val url = DOUBAN_HOST + "/rexxar/api/v2/search/weixin?q=" + encoded + "&start=0&count=10"
                val searchStr = httpGet(url, referer, null, MOBILE_UA) ?: continue
                val items = JSONObject(searchStr).let {
                    it.optJSONObject("subjects")?.optJSONArray("items") ?: it.optJSONArray("items") ?: it.optJSONArray("subjects")
                } ?: continue
                var bestScore = Int.MIN_VALUE
                var bestResult: Pair<String, String>? = null
                val scoreSeason = if (attemptQ == q || attemptQ == "$q 动画") reqSeason else null
                for (i in 0 until items.length()) {
                    val obj = items.optJSONObject(i) ?: continue
                    val target = obj.optJSONObject("target") ?: obj
                    val type = target.optString("type", obj.optString("target_type", ""))
                    if (type == "movie" || type == "tv") {
                        val pic = target.optJSONObject("pic") ?: obj.optJSONObject("pic")
                        val img = pic?.optString("large").orEmpty()
                            .ifBlank { pic?.optString("normal").orEmpty() }
                            .ifBlank { target.optString("cover_url", obj.optString("cover_url", "")) }
                            .trim()
                        if (!img.startsWith("http") || isDoubanDefaultPlaceholder(img)) continue
                        val ratingVal = target.optJSONObject("rating")?.optDouble("value", 0.0)
                            ?: obj.optJSONObject("rating")?.optDouble("value", 0.0)
                            ?: 0.0
                        val ratingStr = if (ratingVal > 0.0) String.format(Locale.US, "%.1f", ratingVal) else ""
                        val score = scoreDoubanCandidate(obj, target, scoreSeason, preferAnime, attemptQ)
                        if (score > bestScore) {
                            bestScore = score
                            bestResult = img to ratingStr
                        }
                    }
                }
                if (bestResult != null) return@runCatching bestResult
            }
            "" to ""
        }.getOrDefault("" to "")
    }

    private fun fetchPosterFromMaoyan(title: String): Pair<String, String> {
        val q = title.trim()
        if (q.isBlank()) return "" to ""
        return runCatching {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val url = buildHttps("i.maoyan.com", "/apollo/ajax/search?kw=" + encoded + "&cityId=1&stype=-1")
            val referer = buildHttps("i.maoyan.com", "/")
            val str = httpGet(url, referer) ?: return@runCatching "" to ""
            val list = JSONObject(str).optJSONObject("movies")?.optJSONArray("list")
                ?: return@runCatching "" to ""
            for (i in 0 until list.length()) {
                val obj = list.optJSONObject(i) ?: continue
                val nm = obj.optString("nm", "").trim()
                if (nm.isNotBlank() && !isTitleRelevant(nm, q)) continue
                var img = obj.optString("img", "").trim()
                if (img.isBlank()) continue
                img = when {
                    img.startsWith("//") -> "https:$img"
                    img.startsWith("http://") -> "https://" + img.removePrefix("http://")
                    else -> img
                }.replace("/w.h/", "/").replace("/464.644/", "/")
                if (!img.startsWith("https://")) continue
                val sc = obj.optDouble("sc", 0.0)
                val ratingStr = if (sc > 0.0) String.format(Locale.US, "%.1f", sc) else ""
                return@runCatching img to ratingStr
            }
            "" to ""
        }.getOrDefault("" to "")
    }

    private fun fetchPosterFromIqiyi(title: String): String {
        val q = title.trim()
        if (q.isBlank()) return ""
        return runCatching {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val url = buildHttps("search.video.iqiyi.com", "/o?if=html5&key=" + encoded + "&pageNum=1&pageSize=4&limit=4")
            val referer = buildHttps("www.iqiyi.com", "/")
            val str = httpGet(url, referer) ?: return@runCatching ""
            val docs = JSONObject(str).optJSONObject("data")?.optJSONArray("docinfos")
                ?: return@runCatching ""
            for (i in 0 until docs.length()) {
                val info = docs.optJSONObject(i)?.optJSONObject("albumDocInfo") ?: continue
                val albumTitle = info.optString("albumTitle", "").trim()
                if (!isTitleRelevant(albumTitle, q)) continue
                val ch = info.optString("channel", "").trim()
                val allowedChannels = listOf("电影", "电视剧", "动漫", "综艺", "纪录片", "儿童", "少儿")
                if (ch.isNotBlank() && allowedChannels.none { ch.contains(it) }) continue
                var img = info.optString("albumVImage", "").trim()
                if (img.isBlank()) continue
                img = when {
                    img.startsWith("//") -> "https:$img"
                    img.startsWith("http://") -> "https://" + img.removePrefix("http://")
                    else -> img
                }
                if (img.startsWith("https://")) return@runCatching img
            }
            ""
        }.getOrDefault("")
    }

    private fun fetchPosterFromBilibili(title: String): Pair<String, String> {
        val q = title.trim()
        if (q.isBlank()) return "" to ""
        val searchTypes = listOf("media_bangumi", "media_ft")
        val referer = buildHttps("www.bilibili.com", "/")
        return runCatching {
            val encoded = URLEncoder.encode(q, "UTF-8")
            for (st in searchTypes) {
                val url = buildHttps("api.bilibili.com", "/x/web-interface/search/type?search_type=" + st + "&keyword=" + encoded)
                val str = httpGet(url, referer) ?: continue
                val results = JSONObject(str).optJSONObject("data")?.optJSONArray("result") ?: continue
                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val candTitle = obj.optString("title", "").trim()
                    if (!isTitleRelevant(candTitle, q)) continue
                    var cover = obj.optString("cover", "").trim()
                    if (cover.isBlank()) continue
                    cover = when {
                        cover.startsWith("//") -> "https:$cover"
                        cover.startsWith("http://") -> "https://" + cover.removePrefix("http://")
                        else -> cover
                    }
                    if (!cover.startsWith("https://")) continue
                    val score = obj.optJSONObject("media_score")?.optDouble("score", 0.0) ?: 0.0
                    val ratingStr = if (score > 0.0) String.format(Locale.US, "%.1f", score) else ""
                    return@runCatching cover to ratingStr
                }
            }
            "" to ""
        }.getOrDefault("" to "")
    }

    private fun fetchTmdbEpisodeStills(query: String, preferAnime: Boolean): List<String> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        val reqSeason = extractSeasonNumber(q)
        val encoded = URLEncoder.encode(q, "UTF-8")
        val key = tmdbApiKey.trim()
        val tmdbReferer = buildHttps("www.themoviedb.org", "/")
        return if (key.isNotBlank()) {
            runCatching {
                val isBearer = key.startsWith("eyJ")
                val apiBase = normalizeHost(tmdbApiBase, DEFAULT_TMDB_API_BASE)
                val imgBase = buildHttps(normalizeHost(tmdbImageBase, DEFAULT_TMDB_IMAGE_BASE), "/t/p")
                val keyQuery = if (isBearer) "" else "&api_key=${URLEncoder.encode(key, "UTF-8")}"
                val bearer = if (isBearer) key else null
                val searchUrl = buildHttps(apiBase, "/3/search/tv?language=zh-CN&query=$encoded$keyQuery")
                val searchStr = httpGet(searchUrl, tmdbReferer, bearer) ?: return emptyList()
                val results = JSONObject(searchStr).optJSONArray("results") ?: return emptyList()
                if (results.length() == 0) return emptyList()
                var chosenId = 0
                if (preferAnime) {
                    for (i in 0 until results.length()) {
                        val obj = results.optJSONObject(i) ?: continue
                        val genreIds = obj.optJSONArray("genre_ids")
                        var isAnim = false
                        if (genreIds != null) {
                            for (g in 0 until genreIds.length()) {
                                if (genreIds.optInt(g) == 16) {
                                    isAnim = true
                                    break
                                }
                            }
                        }
                        if (isAnim) {
                            val id = obj.optInt("id", 0)
                            if (id > 0) {
                                chosenId = id
                                break
                            }
                        }
                    }
                }
                if (chosenId <= 0) {
                    for (i in 0 until results.length()) {
                        val obj = results.optJSONObject(i) ?: continue
                        val id = obj.optInt("id", 0)
                        if (id > 0) {
                            chosenId = id
                            break
                        }
                    }
                }
                if (chosenId <= 0) return emptyList()
                val detailUrl = buildHttps(apiBase, "/3/tv/$chosenId?language=zh-CN$keyQuery")
                val detailStr = httpGet(detailUrl, tmdbReferer, bearer) ?: return emptyList()
                val seasonsArr = JSONObject(detailStr).optJSONArray("seasons") ?: return emptyList()
                val validSeasons = mutableListOf<Int>()
                for (i in 0 until seasonsArr.length()) {
                    val s = seasonsArr.optJSONObject(i) ?: continue
                    val sNum = s.optInt("season_number", 0)
                    if (sNum > 0) validSeasons.add(sNum)
                }
                val targetSeasons = if (reqSeason != null && validSeasons.contains(reqSeason)) listOf(reqSeason) else validSeasons.take(3)
                val out = LinkedHashSet<String>()
                for (seasonNum in targetSeasons) {
                    val seasonUrl = buildHttps(apiBase, "/3/tv/$chosenId/season/$seasonNum?language=zh-CN$keyQuery")
                    val seasonStr = httpGet(seasonUrl, tmdbReferer, bearer) ?: continue
                    val episodes = JSONObject(seasonStr).optJSONArray("episodes") ?: continue
                    for (i in 0 until episodes.length()) {
                        val ep = episodes.optJSONObject(i) ?: continue
                        val stillPath = ep.optString("still_path", "").trim()
                        if (stillPath.isNotBlank() && stillPath != "null") out.add("$imgBase/w500$stillPath")
                    }
                }
                out.toList()
            }.getOrDefault(emptyList())
        } else {
            runCatching {
                val searchUrl = buildHttps("www.themoviedb.org", "/search/tv?query=$encoded&language=zh-CN")
                val searchHtml = httpGet(searchUrl, tmdbReferer) ?: return emptyList()
                val tvIdMatch = Regex("""href=["']/tv/(\d+)[^"']*["'][^>]*>(?:<[^>]+>)*([^<]{1,120})""").findAll(searchHtml).firstOrNull { val near = it.groupValues[2].replace(Regex("""<[^>]+>"""), " ").trim(); val end = minOf(searchHtml.length, it.range.last + 300); val ctx = searchHtml.substring(it.range.first, end).replace(Regex("""<[^>]+>"""), " ").trim(); (near.isNotBlank() && isTitleRelevant(near, q)) || isTitleRelevant(ctx, q) } ?: Regex("""/tv/(\d+)""").findAll(searchHtml).firstOrNull { val s = maxOf(0, it.range.first - 160); val e = minOf(searchHtml.length, it.range.last + 260); isTitleRelevant(searchHtml.substring(s, e).replace(Regex("""<[^>]+>"""), " ").trim(), q) } ?: return emptyList()
                val tvId = tvIdMatch.groupValues[1]
                val seasonNum = reqSeason ?: 1
                val seasonUrl = buildHttps("www.themoviedb.org", "/tv/$tvId/season/$seasonNum?language=zh-CN")
                val seasonHtml = httpGet(seasonUrl, tmdbReferer) ?: return emptyList()
                val imgRegex = Regex("""/t/p/w\d+_and_h\d+_[^"'\s]+?/([^/"'\s]+\.(?:jpg|jpeg|png|webp))""", RegexOption.IGNORE_CASE)
                val host = normalizeHost(tmdbImageBase, DEFAULT_TMDB_IMAGE_BASE)
                val out = LinkedHashSet<String>()
                for (m in imgRegex.findAll(seasonHtml)) {
                    val fileName = m.groupValues[1]
                    if (fileName.isNotBlank()) out.add(buildHttps(host, "/t/p/w500/$fileName"))
                }
                out.toList()
            }.getOrDefault(emptyList())
        }
    }

    private fun fetchBilibiliEpisodeStills(query: String, preferAnime: Boolean): List<String> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        val reqSeason = extractSeasonNumber(q)
        val searchTypes = if (preferAnime) listOf("media_bangumi") else listOf("media_ft", "media_bangumi")
        val referer = buildHttps("www.bilibili.com", "/")
        return runCatching {
            val encoded = URLEncoder.encode(q, "UTF-8")
            var bestScore = Int.MIN_VALUE
            var bestSeasonId = ""
            for (st in searchTypes) {
                val url = buildHttps("api.bilibili.com", "/x/web-interface/search/type?search_type=" + st + "&keyword=" + encoded)
                val str = httpGet(url, referer) ?: continue
                val results = JSONObject(str).optJSONObject("data")?.optJSONArray("result") ?: continue
                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val rawCandTitle = obj.optString("title", "").replace(Regex("""<[^>]+>"""), "").trim()
                    if (!isTitleRelevant(rawCandTitle, q)) continue
                    if (q.contains("3D", ignoreCase = true) && !rawCandTitle.contains("3D", ignoreCase = true) && !rawCandTitle.contains("年番")) continue
                    val seasonId = obj.optLong("season_id", 0L).takeIf { it > 0L }?.toString()
                        ?: obj.optString("season_id", "").trim()
                    if (seasonId.isBlank() || seasonId == "0") continue
                    var score = 0
                    if (preferAnime && st == "media_bangumi") score += 30; if (preferAnime && reqSeason == null && rawCandTitle.contains("年番")) score += 25
                    val candNorm = rawCandTitle.replace(Regex("""[\s\p{P}]+"""), "").lowercase(Locale.ROOT)
                    val qNorm = q.replace(Regex("""[\s\p{P}]+"""), "").lowercase(Locale.ROOT)
                    if (candNorm == qNorm) score += 60
                    else if (candNorm.contains(qNorm) || qNorm.contains(candNorm)) score += 30
                    if (reqSeason != null) {
                        val candSeason = extractSeasonNumber(rawCandTitle)
                        score += when {
                            candSeason == reqSeason -> 100
                            candSeason != null && candSeason != reqSeason -> -80
                            reqSeason > 1 && candSeason == null -> -40
                            reqSeason == 1 && candSeason == null -> 20
                            else -> 0
                        }
                    }
                    if (score > bestScore) {
                        bestScore = score
                        bestSeasonId = seasonId
                    }
                }
            }
            if (bestSeasonId.isBlank()) return@runCatching emptyList()
            val detailUrl = buildHttps("api.bilibili.com", "/pgc/view/web/season?season_id=" + bestSeasonId)
            val detailStr = httpGet(detailUrl, referer) ?: return@runCatching emptyList()
            val episodes = JSONObject(detailStr).optJSONObject("result")?.optJSONArray("episodes") ?: return@runCatching emptyList()
            val covers = mutableListOf<String>()
            for (i in 0 until episodes.length()) {
                val ep = episodes.optJSONObject(i) ?: continue
                val badge = ep.optString("badge", "").trim()
                if (badge.contains("预告") || badge.contains("PV", ignoreCase = true)) continue
                var cover = ep.optString("cover", "").trim()
                if (cover.isBlank()) continue
                cover = when {
                    cover.startsWith("//") -> "https:$cover"
                    cover.startsWith("http://") -> "https://" + cover.removePrefix("http://")
                    else -> cover
                }
                if (cover.startsWith("https://")) covers.add(cover)
            }
            covers
        }.getOrDefault(emptyList())
    }

    private fun fetchTencentEpisodeStills(query: String, preferAnime: Boolean): List<String> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        val reqSeason = extractSeasonNumber(q)
        val candidates = linkedSetOf(q)
        for (suffix in listOf("动画版", "动画", "动漫")) {
            if (q.endsWith(suffix) && q.length > suffix.length) {
                val stripped = q.removeSuffix(suffix).trim()
                if (stripped.isNotBlank()) candidates.add(stripped)
            }
        }
        val headers = mapOf(
            "Origin" to "https://v.qq.com",
            "Referer" to "https://v.qq.com/",
            "User-Agent" to MOBILE_UA,
            "H38" to "220496a1fb1498325e9be6d938",
            "H42" to "335a00a80ab9bbbef56793d8e7a97e87b9341dee34ebd83d61afc0cdb303214caaece3",
            "Uk" to "8e91af25d3af99d0f0640327e7307666",
            "Cookie" to "tvfe_boss_uuid=ee8f05103d59226f; pgv_pvid=3155633511; video_platform=2; ptag=v_qq_com; main_login=qq"
        )
        val searchUrl = buildHttps("pbaccess.video.qq.com", "/trpc.videosearch.mobile_search.MultiTerminalSearch/MbSearch?vplatform=2")
        val pageUrl = buildHttps("pbaccess.video.qq.com", "/trpc.universal_backend_service.page_server_rpc.PageServer/GetPageData?video_appid=3000010&vversion_name=8.2.96&vversion_platform=2")
        return runCatching {
            var bestScore = Int.MIN_VALUE
            var bestCid = ""
            for (kw in candidates) {
                val body = JSONObject().apply {
                    put("version", "25071701")
                    put("clientType", 1)
                    put("filterValue", "")
                    put("uuid", "0379274D-05A0-4EB6-A89C-878C9A460426")
                    put("query", kw)
                    put("retry", 0)
                    put("pagenum", 0)
                    put("isPrefetch", true)
                    put("pagesize", 20)
                    put("queryFrom", 0)
                    put("isneedQc", true)
                    put("extraInfo", JSONObject().apply {
                        put("multi_terminal_pc", "1")
                        put("themeType", "1")
                        put("sugRelatedIds", "{}")
                        put("appVersion", "")
                    })
                }.toString()
                val str = httpPostJson(searchUrl, body, headers) ?: continue
                val data = JSONObject(str).optJSONObject("data") ?: continue
                var itemList: org.json.JSONArray? = null
                val areaBoxes = data.optJSONArray("areaBoxList")
                if (areaBoxes != null) {
                    for (i in 0 until areaBoxes.length()) {
                        val box = areaBoxes.optJSONObject(i) ?: continue
                        if (box.optString("boxId") == "MainNeed") {
                            itemList = box.optJSONArray("itemList")
                            break
                        }
                    }
                }
                if (itemList == null || itemList.length() == 0) {
                    itemList = data.optJSONObject("normalList")?.optJSONArray("itemList")
                }
                if (itemList == null) continue
                for (i in 0 until itemList.length()) {
                    val item = itemList.optJSONObject(i) ?: continue
                    val doc = item.optJSONObject("doc") ?: continue
                    val cid = doc.optString("id", "").trim()
                    if (cid.isBlank()) continue
                    val videoInfo = item.optJSONObject("videoInfo")
                    val subTitle = videoInfo?.optString("subTitle", "").orEmpty().trim()
                    val playFlag = videoInfo?.optInt("playFlag", -1) ?: -1
                    val typeName = videoInfo?.optString("typeName", "").orEmpty().trim()
                    val title = videoInfo?.optString("title", "").orEmpty().replace(Regex("""<[^>]+>"""), "").trim()
                    if (subTitle == "全网搜" || playFlag == 2) continue
                    if (typeName.contains("短剧") || subTitle.contains("短剧") || title.contains("短剧")) continue
                    if (title.isBlank() || !isTitleRelevant(title, q)) continue
                    if (q.contains("3D", ignoreCase = true) && !title.contains("3D", ignoreCase = true) && !title.contains("年番") && !subTitle.contains("3D", ignoreCase = true)) continue
                    var score = 0
                    val candSeason = extractSeasonNumber(title)
                    if (reqSeason != null) {
                        score += when {
                            candSeason == reqSeason -> 120
                            candSeason != null && candSeason != reqSeason -> -120
                            reqSeason > 1 && candSeason == null -> -60
                            else -> 0
                        }
                    } else {
                        score += when {
                            candSeason != null && candSeason > 1 -> -120
                            candSeason == null || candSeason == 1 -> 60
                            else -> 0
                        }
                    }
                    if (preferAnime && typeName.isNotBlank() && !typeName.contains("动漫") && !typeName.contains("动画") && !typeName.contains("少儿") && !typeName.contains("番剧")) {
                        continue
                    }
                    if (preferAnime && (typeName.contains("动漫") || typeName.contains("动画"))) {
                        score += 80
                    }
                    val candNorm = title.replace(Regex("""[\s\p{P}]+"""), "").lowercase(Locale.ROOT)
                    val kwNorm = kw.replace(Regex("""[\s\p{P}]+"""), "").lowercase(Locale.ROOT)
                    if (candNorm == kwNorm) score += 60
                    else if (candNorm.contains(kwNorm) || kwNorm.contains(candNorm)) score += 30
                    if (score > bestScore && score > 0) {
                        bestScore = score
                        bestCid = cid
                    }
                }
                if (bestCid.isNotBlank()) break
            }
            if (bestCid.isBlank()) return@runCatching emptyList()
            fun fetchPage(pageCtx: String): JSONObject? {
                val payload = JSONObject().apply {
                    put("has_cache", 1)
                    put("page_params", JSONObject().apply {
                        put("req_from", "web_vsite")
                        put("page_id", "vsite_episode_list")
                        put("page_type", "detail_operation")
                        put("id_type", "1")
                        put("cid", bestCid)
                        put("page_context", pageCtx)
                        put("detail_page_type", "1")
                    })
                }.toString()
                val res = httpPostJson(pageUrl, payload, headers) ?: return null
                return runCatching { JSONObject(res) }.getOrNull()
            }
            val seenVids = linkedSetOf<String>()
            val covers = mutableListOf<String>()
            fun collectCovers(root: JSONObject) {
                val modules = root.optJSONObject("data")?.optJSONArray("module_list_datas") ?: return
                for (i in 0 until modules.length()) {
                    val mDatas = modules.optJSONObject(i)?.optJSONArray("module_datas") ?: continue
                    for (j in 0 until mDatas.length()) {
                        val items = mDatas.optJSONObject(j)?.optJSONObject("item_data_lists")?.optJSONArray("item_datas") ?: continue
                        for (k in 0 until items.length()) {
                            val p = items.optJSONObject(k)?.optJSONObject("item_params") ?: continue
                            val vid = p.optString("vid", "").trim()
                            if (vid.isBlank() || p.optString("is_trailer", "").trim() == "1") continue
                            if (!seenVids.add(vid)) continue
                            var img = p.optString("image_url").ifBlank { p.optString("pic_url") }.trim()
                            img = when {
                                img.startsWith("//") -> "https:$img"
                                img.startsWith("http://") -> "https://" + img.removePrefix("http://")
                                else -> img
                            }
                            if (img.isBlank() || !img.startsWith("https://")) {
                                img = buildHttps("puui.qpic.cn", "/vpic_cover/$vid/${vid}_hz.jpg/640")
                            }
                            covers.add(img)
                        }
                    }
                }
            }
            val firstCtx = "cid=$bestCid&detail_page_type=1&req_from=web_vsite&req_from_second_type=&req_type=0"
            val firstResp = fetchPage(firstCtx) ?: return@runCatching emptyList()
            var tabsArr: org.json.JSONArray? = null
            val firstModules = firstResp.optJSONObject("data")?.optJSONArray("module_list_datas")
            if (firstModules != null) {
                outer@ for (i in 0 until firstModules.length()) {
                    val mDatas = firstModules.optJSONObject(i)?.optJSONArray("module_datas") ?: continue
                    for (j in 0 until mDatas.length()) {
                        val rawTabs = mDatas.optJSONObject(j)?.optJSONObject("module_params")?.optString("tabs", "").orEmpty().trim()
                        if (rawTabs.startsWith("[")) {
                            tabsArr = runCatching { org.json.JSONArray(rawTabs) }.getOrNull()
                            if (tabsArr != null && tabsArr.length() > 0) break@outer
                        }
                    }
                }
            }
            if (tabsArr != null && tabsArr.length() > 0) {
                val maxTabs = minOf(tabsArr.length(), 10)
                for (t in 0 until maxTabs) {
                    val tabCtx = tabsArr.optJSONObject(t)?.optString("page_context", "").orEmpty().trim()
                    if (tabCtx.isBlank()) continue
                    val tabResp = fetchPage(tabCtx) ?: continue
                    collectCovers(tabResp)
                }
            }
            if (covers.isEmpty()) {
                collectCovers(firstResp)
            }
            covers
        }.getOrDefault(emptyList())
    }

    private fun fetchYoukuEpisodeStills(query: String, preferAnime: Boolean): List<String> { val q = query.trim(); if (q.isBlank()) return emptyList(); val candidates = LinkedHashSet<String>(); candidates.add(q); val stripped = q.replace(Regex("""(动画版|动画|动漫)$"""), "").trim(); if (stripped.isNotBlank() && stripped != q) candidates.add(stripped); val trailerRegex = Regex("""(预告|花絮|先导|特辑|彩蛋|幕后|混剪|片花|看点|抢先|直拍|PV|MV|OP|ED)""", RegexOption.IGNORE_CASE); val searchReferer = buildHttps("so.youku.com", "/"); val apiReferer = buildHttps("v.youku.com", "/"); var showId = ""; var bestScore = Int.MIN_VALUE; for (kw in candidates) { val resp = runCatching { val encoded = URLEncoder.encode(kw, "UTF-8"); val url = buildHttps("search.youku.com", "/api/search?keyword=$encoded&site=1&categories=0&ftype=0&ob=0&pg=1"); httpGet(url, searchReferer) }.getOrNull() ?: continue; val arr = runCatching { JSONObject(resp).optJSONArray("pageComponentList") }.getOrNull() ?: continue; for (i in 0 until arr.length()) { val common = arr.optJSONObject(i)?.optJSONObject("commonData") ?: continue; val sid = common.optString("showId", "").trim(); if (sid.isBlank()) continue; val title = common.optJSONObject("titleDTO")?.optString("displayName", "").orEmpty().ifBlank { common.optString("title", "") }.trim(); if (title.isBlank() || trailerRegex.containsMatchIn(title)) continue; val feature = common.optString("feature", ""); val cat = common.optString("cat", ""); if (feature.contains("短剧") || cat.contains("短剧") || title.contains("短剧")) continue; val isYoukuAnime = feature.contains("动漫") || feature.contains("动画") || cat.contains("动漫") || cat.contains("动画") || cat.contains("少儿"); if (preferAnime && !isYoukuAnime) continue; val relevant = isTitleRelevant(title, q) || (stripped.isNotBlank() && isTitleRelevant(title, stripped)); if (!relevant) continue; var score = 100; if (title.equals(q, ignoreCase = true) || (stripped.isNotBlank() && title.equals(stripped, ignoreCase = true))) score += 50; if (preferAnime && (feature.contains("动漫") || feature.contains("动画") || cat.contains("动漫") || cat.contains("动画"))) score += 30; if (score > bestScore) { bestScore = score; showId = sid } }; if (showId.isNotBlank()) break }; if (showId.isBlank()) return emptyList(); val out = LinkedHashSet<String>(); for (page in 1..3) { val resp = runCatching { val url = buildHttps("openapi.youku.com", "/v2/shows/videos.json?client_id=53e6cc67237fc59a&package=com.huawei.hwvplayer.youku&ext=show&show_id=$showId&page=$page&count=100"); httpGet(url, apiReferer) }.getOrNull() ?: break; val videos = runCatching { JSONObject(resp).optJSONArray("videos") }.getOrNull() ?: break; if (videos.length() == 0) break; for (i in 0 until videos.length()) { val v = videos.optJSONObject(i) ?: continue; val vTitle = v.optString("title", "").trim(); val vType = v.optString("category", "").trim(); if (trailerRegex.containsMatchIn(vTitle) || trailerRegex.containsMatchIn(vType)) continue; val rawImg = v.optString("bigThumbnail", "").trim().ifBlank { v.optString("thumbnail", "").trim() }; if (rawImg.isBlank()) continue; val norm = when { rawImg.startsWith("https://") -> rawImg; rawImg.startsWith("http://") -> "https://" + rawImg.removePrefix("http://"); rawImg.startsWith("//") -> "https:$rawImg"; else -> rawImg }; out.add(norm) }; if (videos.length() < 100) break }; return out.toList() } private fun fetchAiyouTengEpisodeMeta(query: String, preferAnime: Boolean): Pair<String, List<String>> {
        val q = query.trim()
        if (q.isBlank()) return "" to emptyList()
        val reqSeason = extractSeasonNumber(q)
        val want3d = q.contains("3D", ignoreCase = true)
        val candidates = linkedSetOf(q)
        val stripped = q.replace(Regex("""(?i)\s*(?:3D版?|2D版?|动画版?|动漫版?)+$"""), "").trim()
        if (stripped.isNotBlank() && stripped != q) candidates.add(stripped)
        return runCatching {
            val referer = buildHttps("www.iqiyi.com", "/")
            var bestScore = Int.MIN_VALUE
            var bestPoster = ""
            var bestAlbumId = ""
            var bestStills: List<String> = emptyList()
            for (kw in candidates) {
                val encoded = URLEncoder.encode(kw, "UTF-8")
                val url = buildHttps("search.video.iqiyi.com", "/o?if=html5&key=" + encoded + "&pageNum=1&pageSize=6")
                val str = httpGet(url, referer) ?: continue
                val docs = JSONObject(str).optJSONObject("data")?.optJSONArray("docinfos") ?: continue
                for (i in 0 until docs.length()) {
                    val info = docs.optJSONObject(i)?.optJSONObject("albumDocInfo") ?: continue
                    val albumTitle = info.optString("albumTitle", "").trim()
                    if (albumTitle.isBlank() || !isTitleRelevant(albumTitle, kw)) continue
                val ugcKeywords = listOf("解说", "深度解析", "深度解说", "一口气", "盘点", "速看", "讲解", "吐槽", "订阅", "复播", "开播", "花絮", "预告", "抢先", "片段", "名场面")
                if (ugcKeywords.any { albumTitle.contains(it) } || Regex("""第\s*\d+\s*集|EP\s*\d+""", RegexOption.IGNORE_CASE).containsMatchIn(albumTitle)) continue
                var score = 0
                val candSeason = extractSeasonNumber(albumTitle)
                if (reqSeason != null) {
                    score += when {
                        candSeason == reqSeason -> 120
                        candSeason != null && candSeason != reqSeason -> -120
                        else -> 0
                    }
                } else {
                    score += when {
                        candSeason != null && candSeason > 1 -> -120
                        candSeason == null || candSeason == 1 -> 60
                        else -> 0
                    }
                }
                val ch = info.optString("channel", "").trim()
                if (ch.isNotBlank() && !listOf("动漫", "电视剧", "电影", "综艺", "纪录片", "儿童", "少儿", "剧集", "番剧", "动画").any { ch.contains(it) }) continue
                if (preferAnime && (ch.contains("电视剧") || ch.contains("电影") || ch.contains("综艺") || (!ch.contains("动漫") && !ch.contains("动画") && !ch.contains("少儿")))) continue
                if (preferAnime && (ch.contains("动漫") || ch.contains("动画"))) {
                    score += 60
                }
                    if (preferAnime && reqSeason == null && albumTitle.contains("年番")) score += 25
                    if (want3d && (albumTitle.contains("3D", ignoreCase = true) || albumTitle.contains("年番"))) score += 40
                if (ch.contains("电影")) {
                    score -= 40
                }
                if ((albumTitle.contains("动态漫画") || albumTitle.contains("合集") || albumTitle.contains("精编")) && !q.contains("动态漫画") && !q.contains("合集")) {
                    score -= 80
                }
                val videos = info.optJSONArray("videoinfos")
                val epItems = mutableListOf<Pair<Int, String>>()
                if (videos != null) {
                    for (j in 0 until videos.length()) {
                        val v = videos.optJSONObject(j) ?: continue
                        var hImg = v.optString("itemHImage", "").trim()
                        if (hImg.isBlank()) continue
                        hImg = when {
                            hImg.startsWith("//") -> "https:" + hImg
                            hImg.startsWith("http://") -> "https://" + hImg.removePrefix("http://")
                            else -> hImg
                        }
                        if (!hImg.startsWith("https://")) continue
                        val epNum = v.optInt("itemNumber", j + 1)
                        epItems.add(epNum to hImg)
                    }
                }
                if (epItems.size >= 2) {
                    score += 40
                }
                if (score > bestScore && score > 0) {
                    bestScore = score
                    var vImg = info.optString("albumVImage", "").trim()
                    vImg = when {
                        vImg.startsWith("//") -> "https:" + vImg
                        vImg.startsWith("http://") -> "https://" + vImg.removePrefix("http://")
                        else -> vImg
                    }
                    bestAlbumId = info.optString("albumId", "").trim()
                    bestPoster = if (vImg.startsWith("https://")) vImg else ""
                    bestStills = epItems.sortedBy { it.first }.map { it.second }
                }
            }
            if (bestScore > 0) break
            }
            if (bestScore > 0 && bestAlbumId.isNotBlank()) {
                val fullEps = mutableListOf<Pair<Int, String>>()
                val seenOrders = HashSet<Int>()
                val skipRe = Regex("""(预告|花絮|先导|特辑|彩蛋|幕后|抢先|片段)""")
                for (page in 1..3) {
                    val avUrl = buildHttps("pcw-api.iqiyi.com", "/albums/album/avlistinfo?aid=$bestAlbumId&page=$page&size=100")
                    val avStr = runCatching { httpGet(avUrl, referer) }.getOrNull() ?: break
                    val epsArr = runCatching { JSONObject(avStr).optJSONObject("data")?.optJSONArray("epsodelist") }.getOrNull() ?: break
                    if (epsArr.length() == 0) break
                    for (k in 0 until epsArr.length()) {
                        val ep = epsArr.optJSONObject(k) ?: continue
                        val epName = ep.optString("name", "")
                        if (skipRe.containsMatchIn(epName)) continue
                        var img = ep.optString("imageUrl", "").trim()
                        if (img.isBlank()) continue
                        img = when {
                            img.startsWith("//") -> "https:$img"
                            img.startsWith("http://") -> "https://${img.removePrefix("http://")}"
                            else -> img
                        }
                        if (!img.startsWith("https://")) continue
                        val ord = ep.optInt("order", (page - 1) * 100 + k + 1)
                        if (seenOrders.add(ord)) fullEps.add(ord to img)
                    }
                    if (epsArr.length() < 100) break
                }
                if (fullEps.size > bestStills.size) {
                    bestStills = fullEps.sortedBy { it.first }.map { it.second }
                }
            }
            if (bestScore > 0) bestPoster to bestStills else "" to emptyList()
        }.getOrDefault("" to emptyList())
    }

    private fun fetchPosterFromDoubanSuggest(title: String, preferAnime: Boolean = false): String {
        val q = title.trim()
        if (q.isBlank()) return ""
        val encoded = URLEncoder.encode(q, "UTF-8")
        val host = "movie.douban.com"
        val queryAttempts = if (preferAnime && !q.contains("动画") && !q.contains("动漫")) listOf("$q 动画", q) else listOf(q); var suggestStr: String? = null; for (attemptQ in queryAttempts) { val attemptEncoded = URLEncoder.encode(attemptQ, "UTF-8"); val resp = httpGet("https://" + host + "/j/subject_suggest?q=" + attemptEncoded, "https://" + host + "/"); if (!resp.isNullOrBlank()) { val arr = JSONArray(resp); var found = false; for (i in 0 until arr.length()) { val obj = arr.optJSONObject(i) ?: continue; val img = obj.optString("img", "").trim(); if (img.startsWith("http") && !isDoubanDefaultPlaceholder(img)) { found = true; break } }; if (found) { suggestStr = resp; break } } }
        if (!suggestStr.isNullOrBlank()) {
            val arr = JSONArray(suggestStr)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val img = obj.optString("img", "").trim()
                if (img.startsWith("http") && !isDoubanDefaultPlaceholder(img)) return img
            }
        }
        return ""
    }

    private fun fetchTmdbBundle(cleanTitle: String): TmdbBundle? {
        val key = tmdbApiKey.trim()
        if (key.isBlank() || cleanTitle.isBlank()) return null
        tmdbBundleCache[cleanTitle]?.let { return it }
        if (tmdbMissSet.contains(cleanTitle)) return null

        val isBearer = key.startsWith("eyJ")
        val apiBase = normalizeHost(tmdbApiBase, DEFAULT_TMDB_API_BASE)
        val imgBase = "https://${normalizeHost(tmdbImageBase, DEFAULT_TMDB_IMAGE_BASE)}/t/p"
        val keyQuery = if (isBearer) "" else "&api_key=${URLEncoder.encode(key, "UTF-8")}"
        val bearer = if (isBearer) key else null

        val queryAttempts = LinkedHashSet<String>()
        queryAttempts.add(cleanTitle)
        val noYear = cleanTitle.replace(Regex("""[\s\-·]*(?:19|20)\d{2}$"""), "").trim()
        if (noYear.length >= 2) queryAttempts.add(noYear)
        val splitParts = (if (noYear.length >= 2) noYear else cleanTitle).split(Regex("""[:：·\-—]""")).map { it.trim() }.filter { it.length >= 2 }
        if (splitParts.size > 1) {
            queryAttempts.add(splitParts.joinToString(" "))
            queryAttempts.add(splitParts.last())
            queryAttempts.add(splitParts.first())
        }

        var mediaType = ""
        var mediaId = 0
        for (q in queryAttempts) {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val searchUrl = "https://$apiBase/3/search/multi?language=zh-CN&query=$encoded$keyQuery"
            val searchStr = httpGet(searchUrl, "https://www.themoviedb.org/", bearer) ?: continue
            val results = JSONObject(searchStr).optJSONArray("results") ?: continue
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val mt = obj.optString("media_type", "")
                val id = obj.optInt("id", 0)
                if ((mt == "movie" || mt == "tv") && id > 0) {
                    val candTitles = listOf(obj.optString("title", ""), obj.optString("name", ""), obj.optString("original_title", ""), obj.optString("original_name", "")).filter { it.isNotBlank() }
                    if (candTitles.none { isTitleRelevant(it, q) || isTitleRelevant(it, cleanTitle) }) continue
                    mediaType = mt
                    mediaId = id
                    break
                }
            }
            if (mediaType.isNotBlank() && mediaId > 0) break
        }
        if (mediaType.isBlank() || mediaId <= 0) {
            if (tmdbMissSet.size >= 600) tmdbMissSet.clear()
            tmdbMissSet.add(cleanTitle)
            return null
        }

        val detailUrl =
            "https://$apiBase/3/$mediaType/$mediaId?language=zh-CN&append_to_response=images&include_image_language=zh,zh-CN,zh-TW,en,null$keyQuery"
        val detailStr = httpGet(detailUrl, "https://www.themoviedb.org/", bearer) ?: return null
        val dj = JSONObject(detailStr)

        val posterPath = dj.optString("poster_path", "").trim()
        val posterUrl = if (posterPath.isNotBlank() && posterPath != "null") "$imgBase/w780$posterPath" else ""

        val backdropPath = dj.optString("backdrop_path", "").trim()
        val backdropUrl = if (backdropPath.isNotBlank() && backdropPath != "null") "$imgBase/w1280$backdropPath" else ""

        val voteAvg = dj.optDouble("vote_average", 0.0)
        val ratingStr = if (voteAvg > 0.0) String.format(Locale.US, "%.1f", voteAvg) else ""

        val summary = dj.optString("overview", "").trim()
        val rawDate = dj.optString("release_date", dj.optString("first_air_date", "")).trim()
        val year = if (rawDate.length >= 4) rawDate.substring(0, 4) else ""

        var logoUrl = ""
        val logosArr = dj.optJSONObject("images")?.optJSONArray("logos")
        if (logosArr != null && logosArr.length() > 0) {
            val priority = listOf("zh", "zh-CN", "zh-TW", "en", "null")
            var chosenPath = ""
            for (lang in priority) {
                for (i in 0 until logosArr.length()) {
                    val logoObj = logosArr.optJSONObject(i) ?: continue
                    val filePath = logoObj.optString("file_path", "").trim()
                    if (filePath.isBlank() || filePath == "null") continue
                    val isoRaw = if (logoObj.isNull("iso_639_1")) "null" else logoObj.optString("iso_639_1", "").trim()
                    val iso = isoRaw.ifBlank { "null" }
                    if (iso.equals(lang, ignoreCase = true)) {
                        chosenPath = filePath
                        break
                    }
                }
                if (chosenPath.isNotBlank()) break
            }
            if (chosenPath.isBlank()) {
                val firstPath = logosArr.optJSONObject(0)?.optString("file_path", "").orEmpty().trim()
                if (firstPath.isNotBlank() && firstPath != "null") chosenPath = firstPath
            }
            if (chosenPath.isNotBlank()) {
                val pngPath = if (chosenPath.endsWith(".svg", true)) chosenPath.dropLast(4) + ".png" else chosenPath; logoUrl = "$imgBase/w500$pngPath"
            }
        }

        val bundle = TmdbBundle(
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            logoUrl = logoUrl,
            rating = ratingStr,
            summary = summary,
            year = year
        )
        if (tmdbBundleCache.size >= 300) tmdbBundleCache.clear()
        tmdbBundleCache[cleanTitle] = bundle
        return bundle
    }

    fun enrichPosterDirectOnly(rawTitle: String, preferAnime: Boolean = false): String? {
        val sanitized = sanitizeTitleForSearch(rawTitle)
        val query = MetadataScraper.cleanTitleForSearch(sanitized)
        if (query.isBlank()) return null
        val cacheKey = if (preferAnime) "$query#anime" else query; lookupWorkingPoster(rawTitle)?.let { return it }
        cache[cacheKey]?.posterUrl?.takeIf { it.isNotBlank() }?.let { return it }
        fastPosterCache[cacheKey]?.posterUrl?.takeIf { it.isNotBlank() }?.let { return it }
        readDiskMeta("fp_", cacheKey)?.let {
            if (fastPosterCache.size >= 240) fastPosterCache.clear()
            fastPosterCache[cacheKey] = it
            if (it.posterUrl.isNotBlank()) return it.posterUrl
        }
        if (directMissSet.contains(query)) return null

        val isAnime = isLikelyAnimeTitle(rawTitle, preferAnime)
        var poster = ""
        var ratingStr = ""
      

        if (poster.isBlank()) {
            var acquired = false
            try {
                directCdnSemaphore.acquire()
                acquired = true
                val (bp, br) = runCatching { fetchPosterFromBilibili(query) }.getOrDefault("" to "")
                if (bp.isNotBlank()) {
                    poster = bp
                    ratingStr = br
                } else {
                    val ap = runCatching { fetchAiyouTengEpisodeMeta(query, isAnime).first }.getOrDefault("")
                    if (ap.isNotBlank()) {
                        poster = ap
                    } else {
                        val (mp, mr) = runCatching { fetchPosterFromMaoyan(query) }.getOrDefault("" to "")
                        if (mp.isNotBlank()) {
                            poster = mp
                            ratingStr = mr
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                if (acquired) directCdnSemaphore.release()
            }
        }

        if (poster.isNotBlank()) {
            val finalPoster = upgradePosterUrl(poster)
            val result = EnrichedMediaMeta(posterUrl = finalPoster, rating = ratingStr)
            if (fastPosterCache.size >= 240) fastPosterCache.clear()
            fastPosterCache[cacheKey] = result
            writeDiskMeta("fp_", cacheKey, result)
            rememberWorkingPoster(rawTitle, finalPoster)
            return finalPoster
        }
        if (directMissSet.size >= 600) directMissSet.clear()
        directMissSet.add(query)
        return null
    }

    fun enrichPosterFast(rawTitle: String, preferAnime: Boolean = false): EnrichedMediaMeta? {
        val sanitized = sanitizeTitleForSearch(rawTitle)
        val query = MetadataScraper.cleanTitleForSearch(sanitized)
        if (query.isBlank()) return null
        val cacheKey = if (preferAnime) "$query#anime" else query
        if (tmdbApiKey.isBlank()) { lookupWorkingPoster(rawTitle)?.let { return EnrichedMediaMeta(posterUrl = it) } }
        cache[cacheKey]?.let { return it }
        fastPosterCache[cacheKey]?.let { return it }
        readDiskMeta("fp_", cacheKey)?.let {
            if (fastPosterCache.size >= 240) fastPosterCache.clear()
            fastPosterCache[cacheKey] = it
            return it
        }
        val now = System.currentTimeMillis()
        val missedAt = missCache[query]
        if (missedAt != null && now - missedAt < MISS_TTL_MS) return null

        val tmdbBundle = if (tmdbApiKey.isNotBlank()) {
            runCatching { fetchTmdbBundle(query) }.getOrNull()
        } else null

        var poster = ""
        var ratingStr = ""
        if (tmdbBundle == null || (tmdbBundle.posterUrl.isBlank() && tmdbBundle.backdropUrl.isBlank())) {
            val coreTitle = extractCoreTitle(query)
            val isAnime = isLikelyAnimeTitle(rawTitle, preferAnime)
            val queryCandidates = if (coreTitle.isNotBlank() && coreTitle != query) listOf(query, coreTitle) else listOf(query)
            fun tryBilibili() { if (poster.isNotBlank()) return; for (q in queryCandidates) { val (bp, br) = fetchPosterFromBilibili(q); if (bp.isNotBlank()) { poster = bp; ratingStr = br; return } } }
            fun tryIqiyi() { if (poster.isNotBlank()) return; for (q in queryCandidates) { val ip = fetchPosterFromIqiyi(q); if (ip.isNotBlank()) { poster = ip; return } } }
            fun tryMaoyan() { if (poster.isNotBlank()) return; for (q in queryCandidates) { val (mp, mr) = fetchPosterFromMaoyan(q); if (mp.isNotBlank()) { poster = mp; ratingStr = mr; return } } }
            if (isAnime) { tryBilibili() } else { tryMaoyan(); tryBilibili() }

          






            if (poster.isBlank()) {
                var acquired = false
                if (System.currentTimeMillis() >= doubanCooldownUntil)
                try {
                    doubanSemaphore.acquire()
                    acquired = true
                    runCatching {
                        poster = fetchPosterFromDoubanSuggest(query, isAnime)
                    }
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                } finally {
                    if (acquired) doubanSemaphore.release()
                }
            }
            if (poster.isBlank() && System.currentTimeMillis() >= doubanCooldownUntil) {
                var acquired = false
                try {
                    doubanSemaphore.acquire()
                    acquired = true
                    val gap = 250L - (System.currentTimeMillis() - lastDoubanReqAt)
                    if (gap > 0L) Thread.sleep(gap)
                    lastDoubanReqAt = System.currentTimeMillis()
                    runCatching {
                        val (wp, wr) = fetchPosterFromDoubanWeixin(query, isAnime)
                        if (wp.isNotBlank()) {
                            poster = wp
                            if (ratingStr.isBlank()) ratingStr = wr
                        }
                    }
                    lastDoubanReqAt = System.currentTimeMillis()
                    Thread.sleep(250L)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                } finally {
                    if (acquired) doubanSemaphore.release()
                }
            }
        }

        val finalPoster = tmdbBundle?.posterUrl?.ifBlank { upgradePosterUrl(poster) } ?: upgradePosterUrl(poster)
        if (finalPoster.isBlank() && tmdbBundle?.backdropUrl.isNullOrBlank() && tmdbBundle?.logoUrl.isNullOrBlank()) {
            if (missCache.size >= 300) missCache.clear()
            missCache[query] = System.currentTimeMillis()
            return null
        }

        val result = EnrichedMediaMeta(
            rating = ratingStr,
            year = tmdbBundle?.year.orEmpty(),
            summary = tmdbBundle?.summary.orEmpty(),
            backdropUrl = tmdbBundle?.backdropUrl.orEmpty(),
            posterUrl = finalPoster,
            logoUrl = tmdbBundle?.logoUrl.orEmpty(),
            tmdbRating = tmdbBundle?.rating.orEmpty()
        )
        if (fastPosterCache.size >= 240) fastPosterCache.clear()
        fastPosterCache[cacheKey] = result
        writeDiskMeta("fp_", cacheKey, result)
        if (finalPoster.isNotBlank()) rememberWorkingPoster(rawTitle, finalPoster)
        missCache.remove(query)
        return result
    }

    fun enrich(rawTitle: String, preferAnime: Boolean = false, platformHint: String = ""): EnrichedMediaMeta? {
        val sanitized = sanitizeTitleForSearch(rawTitle)
        val query = MetadataScraper.cleanTitleForSearch(sanitized)
        if (query.isBlank()) return null
        val cacheKey = if (preferAnime) "$query#anime" else query; cache[cacheKey]?.let { if (it.cast.isNotEmpty()) return it }
        readDiskMeta("dt2_", cacheKey)?.let {
            if (it.cast.isNotEmpty() || it.stills.isNotEmpty()) {
                if (cache.size >= 120) cache.clear()
                cache[cacheKey] = it
                return it
            }
        }
        val isAnime = isLikelyAnimeTitle(rawTitle, preferAnime)
        
        val tmdbBundle = if (tmdbApiKey.isNotBlank()) {
            runCatching { fetchTmdbBundle(query) }.getOrNull()
        } else null

        // 延迟到豆瓣主流程结束后仅在 enrichedCast.isEmpty() 时回退调用 MetadataScraper.fetchMetadata
        var backdrop = ""
        var poster = ""
        val stills = mutableListOf<String>()
        val enrichedCast = mutableListOf<CastAvatar>()
        val coreTitle = extractCoreTitle(query)
        val wechatReferer = buildHttps(WECHAT_HOST, "/wx2f9b06c1de1ccfca/91/page-frame.html")

        runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            var subject: Pair<String, String>? = null
            val reqSeason = extractSeasonNumber(query)
            val strippedQuery = stripSeasonSuffix(query)
            if (isAnime && !query.contains("动画") && !query.contains("动漫")) { val animeQuery = "$query 动画"; val animeEncoded = URLEncoder.encode(animeQuery, "UTF-8"); val animeSearchStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/search/weixin?q=$animeEncoded&start=0&count=10", "$DOUBAN_HOST/search/"); if (animeSearchStr != null) { subject = extractSubject(JSONObject(animeSearchStr), isAnime, animeQuery) }; if (subject == null) { subject = fetchSubjectFromSuggest(animeEncoded) } }; val searchStr = if (subject == null) httpGet("$DOUBAN_HOST/rexxar/api/v2/search/weixin?q=$encoded&start=0&count=10", "$DOUBAN_HOST/search/") else null
            if (searchStr != null) {
                subject = extractSubject(JSONObject(searchStr), isAnime, query)
            }
            if (subject == null && reqSeason != null && strippedQuery.isNotBlank() && strippedQuery != query) {
                val strippedEncoded = URLEncoder.encode(strippedQuery, "UTF-8")
                val strippedSearchStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/search/weixin?q=$strippedEncoded&start=0&count=10", "$DOUBAN_HOST/search/")
                if (strippedSearchStr != null) {
                    subject = extractSubject(JSONObject(strippedSearchStr), isAnime, "")
                }
            }
            if (subject == null) {
                subject = fetchSubjectFromSuggest(encoded)
            }
            if (subject == null && coreTitle.isNotBlank() && coreTitle != query) {
                val coreEncoded = URLEncoder.encode(coreTitle, "UTF-8")
                val coreSearchStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/search/weixin?q=$coreEncoded&start=0&count=5", "$DOUBAN_HOST/search/")
                if (coreSearchStr != null) {
                    subject = extractSubject(JSONObject(coreSearchStr), isAnime)
                }
                if (subject == null) {
                    subject = fetchSubjectFromSuggest(coreEncoded)
                }
            }
            if (subject != null) {
                var (type, id) = subject
                var detailJson: JSONObject? = null
                var detailStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/$type/$id", "$DOUBAN_HOST/"); if (detailStr == null) { type = if (type == "movie") "tv" else "movie"; detailStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/$type/$id", "$DOUBAN_HOST/") }
                if (detailStr != null) {
                    val dj = JSONObject(detailStr)
                    detailJson = dj
                    val pic = dj.optJSONObject("pic")
                    poster = pic?.optString("large").orEmpty().ifBlank { pic?.optString("normal").orEmpty() }
                    val coverUrl = dj.optString("cover_url", "")
                    if (poster.isBlank()) poster = coverUrl
                    val photosArr = dj.optJSONArray("photos")
                    if (photosArr != null) {
                        for (i in 0 until photosArr.length()) {
                            val u = photosArr.optString(i, "")
                            if (u.startsWith("http")) stills.add(u)
                        }
                    }
                }
                val photosStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/$type/$id/photos?count=20&type=S", "$DOUBAN_HOST/$type/$id/")
                if (photosStr != null) {
                    val arr = JSONObject(photosStr).optJSONArray("photos")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val pObj = arr.optJSONObject(i) ?: continue
                            val img = pObj.optJSONObject("image")
                            val largeUrl = img?.optJSONObject("large")?.optString("url").orEmpty()
                            val normalUrl = img?.optJSONObject("normal")?.optString("url").orEmpty()
                            val url = largeUrl.ifBlank { normalUrl }
                            val w = img?.optJSONObject("large")?.optInt("width", 0) ?: 0
                            val h = img?.optJSONObject("large")?.optInt("height", 0) ?: 0
                            if (url.startsWith("http")) {
                                if (backdrop.isBlank() && (w > h || w == 0)) {
                                    backdrop = url
                                }
                                if (!stills.contains(url)) stills.add(url)
                            }
                        }
                    }
                }
                val creditsStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/$type/$id/credits", "$DOUBAN_HOST/$type/$id/")
                if (creditsStr != null) {
                    val cArr = JSONObject(creditsStr).optJSONArray("items")
                    if (cArr != null) {
                        for (i in 0 until minOf(cArr.length(), 16)) {
                            val cObj = cArr.optJSONObject(i) ?: continue
                            val cName = cObj.optString("name", "").trim()
                            if (cName.isBlank()) continue
                            val cAvatar = cObj.optString("cover_url", "").ifBlank {
                                cObj.optJSONObject("avatar")?.optString("normal").orEmpty()
                            }
                            val charRaw = cObj.optString("character", "").trim()
                            val rolesArr = cObj.optJSONArray("roles")
                            val rolesList = mutableListOf<String>()
                            if (rolesArr != null) {
                                for (j in 0 until rolesArr.length()) {
                                    val r = rolesArr.optString(j, "").trim()
                                    if (r.isNotBlank()) rolesList.add(r)
                                }
                            }
                            val titleField = cObj.optString("title", "").trim()
                            val roleText = when {
                                charRaw.isNotBlank() -> charRaw
                                rolesList.isNotEmpty() -> rolesList.firstOrNull { it.contains("饰") } ?: rolesList.joinToString(" / ")
                                titleField.isNotBlank() -> titleField
                                else -> cObj.optString("abstract", "").trim()
                            }
                            enrichedCast.add(CastAvatar(name = cName, avatarUrl = cAvatar, role = roleText))
                        }
                    }
                }
                if (enrichedCast.isEmpty() && detailJson != null) {
                    appendDetailCast(detailJson.optJSONArray("directors"), "导演", enrichedCast)
                    appendDetailCast(detailJson.optJSONArray("actors"), "主演", enrichedCast)
                }
            }
        }

        if ((enrichedCast.isEmpty() || stills.isEmpty()) && coreTitle.isNotBlank() && coreTitle != query) {
            runCatching {
                val coreEncoded = URLEncoder.encode(coreTitle, "UTF-8")
                var coreSubject: Pair<String, String>? = null
                val coreSearchStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/search/weixin?q=$coreEncoded&start=0&count=5", "$DOUBAN_HOST/search/")
                if (coreSearchStr != null) {
                    coreSubject = extractSubject(JSONObject(coreSearchStr), isAnime)
                }
                if (coreSubject == null) {
                    coreSubject = fetchSubjectFromSuggest(coreEncoded)
                }
                if (coreSubject != null) {
                    val (cType, cId) = coreSubject
                    var coreDetailJson: JSONObject? = null
                    val coreDetailStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/$cType/$cId", "$DOUBAN_HOST/")
                    if (coreDetailStr != null) {
                        val dj = JSONObject(coreDetailStr)
                        coreDetailJson = dj
                        if (poster.isBlank()) {
                            val pic = dj.optJSONObject("pic")
                            poster = pic?.optString("large").orEmpty().ifBlank { pic?.optString("normal").orEmpty() }
                            if (poster.isBlank()) poster = dj.optString("cover_url", "")
                        }
                        if (stills.isEmpty()) {
                            val photosArr = dj.optJSONArray("photos")
                            if (photosArr != null) {
                                for (i in 0 until photosArr.length()) {
                                    val u = photosArr.optString(i, "")
                                    if (u.startsWith("http")) stills.add(u)
                                }
                            }
                        }
                    }
                    if (stills.isEmpty()) {
                        val photosStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/$cType/$cId/photos?count=20&type=S", "$DOUBAN_HOST/$cType/$cId/")
                        if (photosStr != null) {
                            val arr = JSONObject(photosStr).optJSONArray("photos")
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    val pObj = arr.optJSONObject(i) ?: continue
                                    val img = pObj.optJSONObject("image")
                                    val largeUrl = img?.optJSONObject("large")?.optString("url").orEmpty()
                                    val normalUrl = img?.optJSONObject("normal")?.optString("url").orEmpty()
                                    val url = largeUrl.ifBlank { normalUrl }
                                    val w = img?.optJSONObject("large")?.optInt("width", 0) ?: 0
                                    val h = img?.optJSONObject("large")?.optInt("height", 0) ?: 0
                                    if (url.startsWith("http")) {
                                        if (backdrop.isBlank() && (w > h || w == 0)) {
                                            backdrop = url
                                        }
                                        if (!stills.contains(url)) stills.add(url)
                                    }
                                }
                            }
                        }
                    }
                    if (enrichedCast.isEmpty()) {
                        val creditsStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/$cType/$cId/credits", "$DOUBAN_HOST/$cType/$cId/")
                        if (creditsStr != null) {
                            val cArr = JSONObject(creditsStr).optJSONArray("items")
                            if (cArr != null) {
                                for (i in 0 until minOf(cArr.length(), 16)) {
                                    val cObj = cArr.optJSONObject(i) ?: continue
                                    val cName = cObj.optString("name", "").trim()
                                    if (cName.isBlank()) continue
                                    val cAvatar = cObj.optString("cover_url", "").ifBlank {
                                        cObj.optJSONObject("avatar")?.optString("normal").orEmpty()
                                    }
                                    val charRaw = cObj.optString("character", "").trim()
                                    val rolesArr = cObj.optJSONArray("roles")
                                    val rolesList = mutableListOf<String>()
                                    if (rolesArr != null) {
                                        for (j in 0 until rolesArr.length()) {
                                            val r = rolesArr.optString(j, "").trim()
                                            if (r.isNotBlank()) rolesList.add(r)
                                        }
                                    }
                                    val titleField = cObj.optString("title", "").trim()
                                    val roleText = when {
                                        charRaw.isNotBlank() -> charRaw
                                        rolesList.isNotEmpty() -> rolesList.firstOrNull { it.contains("饰") } ?: rolesList.joinToString(" / ")
                                        titleField.isNotBlank() -> titleField
                                        else -> cObj.optString("abstract", "").trim()
                                    }
                                    enrichedCast.add(CastAvatar(name = cName, avatarUrl = cAvatar, role = roleText))
                                }
                            }
                        }
                        if (enrichedCast.isEmpty() && coreDetailJson != null) {
                            appendDetailCast(coreDetailJson.optJSONArray("directors"), "导演", enrichedCast)
                            appendDetailCast(coreDetailJson.optJSONArray("actors"), "主演", enrichedCast)
                        }
                    }
                }
            }
        }

        if (poster.isBlank() && tmdbBundle?.posterUrl.isNullOrBlank()) {
            val fastMeta = runCatching { enrichPosterFast(rawTitle, preferAnime) }.getOrNull()
            if (fastMeta != null && fastMeta.posterUrl.isNotBlank()) {
                poster = fastMeta.posterUrl
            }
        }

        if (backdrop.isBlank() && stills.isNotEmpty()) {
            backdrop = stills.first()
        }

        val baseMeta = if (enrichedCast.isEmpty()) runCatching { MetadataScraper.fetchMetadata(rawTitle) }.getOrNull() else null; 
        val preferIqiyi = platformHint.contains("爱奇艺") || platformHint.contains("iQIYI", ignoreCase = true)
        val iqiyiFirst = if (preferIqiyi) runCatching { fetchAiyouTengEpisodeMeta(query, isAnime) }.getOrDefault("" to emptyList()) else "" to emptyList()
        val biliEpisodeStills = if (iqiyiFirst.second.size < 2) runCatching { fetchBilibiliEpisodeStills(query, isAnime) }.getOrDefault(emptyList()) else emptyList()
        val tencentEpisodeStills = if (iqiyiFirst.second.size < 2 && biliEpisodeStills.size < 2) runCatching { fetchTencentEpisodeStills(query, isAnime) }.getOrDefault(emptyList()) else emptyList()
        val youkuEpisodeStills = if (iqiyiFirst.second.size < 2 && biliEpisodeStills.size < 2 && tencentEpisodeStills.size < 2) runCatching { fetchYoukuEpisodeStills(query, isAnime) }.getOrDefault(emptyList()) else emptyList()
        val aiyouTeng = if (iqiyiFirst.second.size >= 2) {
            iqiyiFirst
        } else if (!preferIqiyi && biliEpisodeStills.size < 2 && tencentEpisodeStills.size < 2 && youkuEpisodeStills.size < 2) {
            runCatching { fetchAiyouTengEpisodeMeta(query, isAnime) }.getOrDefault("" to emptyList())
        } else {
            iqiyiFirst
        }
        val tmdbEpisodeStills = if (biliEpisodeStills.size < 2 && tencentEpisodeStills.size < 2 && youkuEpisodeStills.size < 2 && aiyouTeng.second.size < 2) runCatching { fetchTmdbEpisodeStills(query, isAnime) }.getOrDefault(emptyList()) else emptyList()
        val safePoster = if (isDoubanDefaultPlaceholder(poster)) "" else poster; val rawFinalPoster = tmdbBundle?.posterUrl?.ifBlank { upgradePosterUrl(safePoster) } ?: upgradePosterUrl(safePoster)
        val finalPoster = if (rawFinalPoster.isBlank() && aiyouTeng.first.isNotBlank()) {
            upgradePosterUrl(aiyouTeng.first)
        } else {
            rawFinalPoster
        }
        if (finalPoster.isNotBlank()) {
            rememberWorkingPoster(rawTitle, finalPoster)
        }
        val finalStills = when {
            aiyouTeng.second.size >= 2 -> aiyouTeng.second
            biliEpisodeStills.size >= 2 -> biliEpisodeStills
            tencentEpisodeStills.size >= 2 -> tencentEpisodeStills
            youkuEpisodeStills.size >= 2 -> youkuEpisodeStills
            tmdbEpisodeStills.size >= 2 -> tmdbEpisodeStills
            else -> emptyList()
        }
        val finalBackdrop = tmdbBundle?.backdropUrl?.ifBlank { backdrop } ?: backdrop
        val finalSummary = tmdbBundle?.summary?.ifBlank { baseMeta?.summary.orEmpty() } ?: baseMeta?.summary.orEmpty()
        val finalYear = baseMeta?.year?.ifBlank { tmdbBundle?.year.orEmpty() } ?: tmdbBundle?.year.orEmpty()
        val finalCast = if (enrichedCast.isNotEmpty()) enrichedCast.take(14) else baseMeta?.cast.orEmpty()

        val result = EnrichedMediaMeta(
            rating = baseMeta?.rating.orEmpty(),
            year = finalYear,
            area = baseMeta?.area.orEmpty(),
            genres = baseMeta?.genres.orEmpty(),
            summary = finalSummary,
            cast = finalCast,
            backdropUrl = finalBackdrop,
            posterUrl = finalPoster,
            stills = finalStills,
            logoUrl = tmdbBundle?.logoUrl.orEmpty(),
            tmdbRating = tmdbBundle?.rating.orEmpty()
        )
        val existing = cache[cacheKey]
        val shouldCache = finalCast.isNotEmpty() || (existing == null && (finalBackdrop.isNotBlank() || finalPoster.isNotBlank() || result.logoUrl.isNotBlank()))
        if (shouldCache) {
            if (cache.size >= 120) cache.clear()
            cache[cacheKey] = result
            if (finalCast.isNotEmpty() || stills.isNotEmpty() || result.logoUrl.isNotBlank()) {
                writeDiskMeta("dt2_", cacheKey, result)
            }
        }
        return result
    }

    private fun fetchSubjectFromSuggest(encodedQuery: String): Pair<String, String>? {
        val host = "movie.douban.com"
        val suggestStr = httpGet("https://$host/j/subject_suggest?q=$encodedQuery", "https://$host/")
        if (suggestStr.isNullOrBlank()) return null
        val arr = JSONArray(suggestStr)
        val first = arr.optJSONObject(0) ?: return null
        val rawId = first.optString("id", "").trim()
        val id = if (rawId.isNotBlank()) {
            rawId
        } else {
            val url = first.optString("url", "")
            Regex("""/subject/(\d+)""").find(url)?.groupValues?.getOrNull(1).orEmpty()
        }
        if (id.isBlank()) return null
        val type = if (first.optString("episode", "").trim().isNotEmpty()) "tv" else "movie"
        return type to id
    }

    private fun appendDetailCast(arr: JSONArray?, roleLabel: String, out: MutableList<CastAvatar>) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            if (out.size >= 16) break
            val obj = arr.optJSONObject(i) ?: continue
            val cName = obj.optString("name", "").trim()
            if (cName.isBlank()) continue
            val cAvatar = obj.optJSONObject("avatar")?.optString("normal").orEmpty()
                .ifBlank { obj.optString("cover_url", "") }
            out.add(CastAvatar(name = cName, avatarUrl = cAvatar, role = roleLabel))
        }
    }

    private fun isDoubanDefaultPlaceholder(url: String): Boolean { return url.contains("default_large", ignoreCase = true) || url.contains("default_medium", ignoreCase = true) || url.contains("tv_default", ignoreCase = true) || url.contains("movie_default", ignoreCase = true) || url.contains("subject_default", ignoreCase = true) }; private fun upgradePosterUrl(url: String): String {
        if (url.isBlank() || isDoubanDefaultPlaceholder(url)) return ""
        if (url.contains("meituan.net") && (url.contains("/w.h/") || url.contains("/464.644/"))) {
            return url.replace("/w.h/", "/").replace("/464.644/", "/")
        }
        if (url.contains("doubanio.com")) {
            val m = Regex("""/(p\d+\.(?:jpg|jpeg|webp|png))""", RegexOption.IGNORE_CASE).find(url)
            if (url.contains("/view/photo/") && m != null) {
                val isNativeHost = Regex("""https?://img[1239]\.doubanio\.com/""", RegexOption.IGNORE_CASE).containsMatchIn(url)
                if (!isNativeHost) return "https://img2.doubanio.com/view/photo/l_ratio_poster/public/${m.groupValues[1]}"
            }
            if (url.contains("imageView2")) {
                return url.substringBefore("?imageView2")
                    .replace(Regex("""[?&]imageView2[^&]*"""), "")
                    .trimEnd('?', '&')
                    .replace("/s_ratio_poster/", "/l_ratio_poster/")
                    .replace("/m_ratio_poster/", "/l_ratio_poster/")
                    .replace("/view/photo/s/", "/view/photo/l/")
                    .replace("/view/photo/m/", "/view/photo/l/")
            }
        }
        return url
            .replace("/s_ratio_poster/", "/l_ratio_poster/")
            .replace("/m_ratio_poster/", "/l_ratio_poster/")
            .replace("/view/photo/s/", "/view/photo/l/")
            .replace("/view/photo/m/", "/view/photo/l/")
    }
    private fun isLikelyAnimeTitle(rawTitle: String, preferAnime: Boolean): Boolean = preferAnime || Regex("""(动画|动漫|番剧|年番|剧场版|慕兰之战)""").containsMatchIn(rawTitle)
        private fun isAnimeDoubanItem(obj: JSONObject, target: JSONObject): Boolean { val s = listOf(target.optString("card_subtitle", obj.optString("card_subtitle", "")), target.optString("abstract", obj.optString("abstract", "")), target.optString("title", obj.optString("title", "")), target.optJSONArray("genres")?.toString().orEmpty()).joinToString(" "); return s.contains("动画") || s.contains("动漫") }
        
    private fun extractSubject(searchJson: JSONObject, preferAnime: Boolean = false, query: String = ""): Pair<String, String>? {
        val items = searchJson.optJSONObject("subjects")?.optJSONArray("items") ?: searchJson.optJSONArray("items") ?: searchJson.optJSONArray("subjects") ?: return null
        val reqSeason = if (query.isNotBlank()) extractSeasonNumber(query) else null
        var bestScore = Int.MIN_VALUE
        var best: Pair<String, String>? = null
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val target = obj.optJSONObject("target") ?: obj
            val type = target.optString("type", obj.optString("target_type", ""))
            val id = target.optString("id", obj.optString("target_id", ""))
            if ((type == "movie" || type == "tv") && id.isNotBlank()) {
                val score = scoreDoubanCandidate(obj, target, reqSeason, preferAnime, query)
                if (score > bestScore) {
                    bestScore = score
                    best = type to id
                }
            }
        }
        return best
    }

    fun fetchClearLogo(rawTitle: String): String? {
        val sanitized = sanitizeTitleForSearch(rawTitle)
        val query = MetadataScraper.cleanTitleForSearch(sanitized)
        if (query.isBlank()) return null

        logoCache[query]?.let { cached ->
            return cached.ifBlank { null }
        }

        val diskUrl = runCatching {
            appCtx?.getSharedPreferences(DISK_CACHE_PREFS, Context.MODE_PRIVATE)
                ?.getString("lg_$query", null)
        }.getOrNull()
        if (!diskUrl.isNullOrBlank()) {
            logoCache[query] = diskUrl
            return diskUrl
        }

        var url = if (tmdbApiKey.isNotBlank()) {
            runCatching { fetchTmdbBundle(query)?.logoUrl }.getOrNull()?.takeIf { it.isNotBlank() }
        } else null

        if (url.isNullOrBlank() && tmdbApiKey.isBlank()) {
            url = runCatching {
                val tmdbWebHost = "www.themoviedb.org"
                val searchUrl = buildHttps(
                    tmdbWebHost,
                    "/search?query=${URLEncoder.encode(query, "UTF-8")}&language=zh-CN"
                )
                val searchHtml = httpGet(searchUrl, buildHttps(tmdbWebHost, "/")) ?: return@runCatching null
                val firstMatch = Regex("""href="/(movie|tv)/(\d+)"""").find(searchHtml) ?: return@runCatching null
                val mediaType = firstMatch.groupValues[1]
                val mediaId = firstMatch.groupValues[2]

                val logosUrl = buildHttps(
                    tmdbWebHost,
                    "/$mediaType/$mediaId/images/logos?image_language=zh,zh-CN,zh-TW,en"
                )
                val logosHtml = httpGet(logosUrl, searchUrl) ?: return@runCatching null
                val pathRegex = Regex("""/t/p/[^"'\s]+?\.(?:png|svg)""", RegexOption.IGNORE_CASE)
                val candidates = pathRegex.findAll(logosHtml).map { it.value }.toList()
                val chosen = candidates.firstOrNull { it.endsWith(".png", ignoreCase = true) }
                    ?: candidates.firstOrNull()?.replace(Regex("""\.svg$""", RegexOption.IGNORE_CASE), ".png")
                    ?: return@runCatching null
                val fileName = Regex("""/([^/]+\.png)$""", RegexOption.IGNORE_CASE)
                    .find(chosen)?.groupValues?.get(1) ?: return@runCatching null
                "https://${normalizeHost(tmdbImageBase, DEFAULT_TMDB_IMAGE_BASE)}/t/p/w500/$fileName"
            }.getOrNull()?.takeIf { it.isNotBlank() }
        }

        return if (!url.isNullOrBlank()) {
            logoCache[query] = url
            runCatching {
                appCtx?.getSharedPreferences(DISK_CACHE_PREFS, Context.MODE_PRIVATE)
                    ?.edit()?.putString("lg_$query", url)?.apply()
            }
            url
        } else {
            logoCache[query] = ""
            null
        }
    }

    private fun httpGet(
        urlStr: String,
        referer: String = "",
        bearerToken: String? = null,
        userAgent: String = MOBILE_UA
    ): String? {
        val hasPreferredIp = tmdbPreferredIpWifi.isNotBlank() || tmdbPreferredIpMobile.isNotBlank()
        val reqHost = runCatching { URL(urlStr).host?.trim()?.lowercase(Locale.ROOT) }.getOrNull().orEmpty()
        val tmdbApiHost = normalizeHost(tmdbApiBase, DEFAULT_TMDB_API_BASE).lowercase(Locale.ROOT)
        val tmdbImgHost = normalizeHost(tmdbImageBase, DEFAULT_TMDB_IMAGE_BASE).lowercase(Locale.ROOT)
        if (hasPreferredIp && (reqHost == tmdbApiHost || reqHost == tmdbImgHost)) {
            return try {
                val reqBuilder = okhttp3.Request.Builder()
                    .url(urlStr)
                    .get()
                    .header("User-Agent", userAgent)
                    .header("Accept", "application/json, text/plain, */*")
                if (referer.isNotBlank()) reqBuilder.header("Referer", referer)
                if (!bearerToken.isNullOrBlank()) reqBuilder.header("Authorization", "Bearer $bearerToken")
                tmdbOkHttp.newCall(reqBuilder.build()).execute().use { resp ->
                    if (resp.code in 200..299) resp.body?.string() else null
                }
            } catch (_: Throwable) {
                null
            }
        }
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent)
                if (referer.isNotBlank()) setRequestProperty("Referer", referer)
                if (urlStr.contains("bilibili.com", ignoreCase = true)) {
                    setRequestProperty("Cookie", "buvid3=7064307C-9CF6-82C1-034D-EB590CB30A5A46441infoc; innersign=0; b_ut=7")
                }
                if (!bearerToken.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $bearerToken")
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            val code = conn.responseCode
            if (urlStr.contains("douban.com") && (code == 403 || code == 418 || code == 429)) {
                doubanCooldownUntil = System.currentTimeMillis() + 25_000L
            }
            if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

private fun httpPostJson(urlStr: String, jsonBody: String, headers: Map<String, String> = emptyMap()): String? {
var conn: HttpURLConnection? = null
return try {
val bytes = jsonBody.toByteArray(Charsets.UTF_8)
conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
requestMethod = "POST"
connectTimeout = TIMEOUT_MS
readTimeout = TIMEOUT_MS
instanceFollowRedirects = true
doOutput = true
setRequestProperty("Content-Type", "application/json; charset=UTF-8")
setRequestProperty("Accept", "application/json, text/plain, */*")
headers.forEach { (k, v) -> setRequestProperty(k, v) }
outputStream.use { it.write(bytes) }
}
val code = conn.responseCode
if (code in 200..299) {
conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
} else null
} catch (_: Throwable) {
null
} finally {
runCatching { conn?.disconnect() }
}
}
}
