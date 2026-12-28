package com.solisreel.android.v2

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
    val stills: List<String> = emptyList()
)

data class CleanEpisodeLabel(
    val title: String,
    val badge: String
)

object SolisMediaEnricher {
    private const val DOUBAN_HOST = "https://m.douban.com"
    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    private const val TIMEOUT_MS = 2800
    private const val MISS_TTL_MS = 10 * 60 * 1000L
    private val cache = ConcurrentHashMap<String, EnrichedMediaMeta>()
    private val fastPosterCache = ConcurrentHashMap<String, EnrichedMediaMeta>()
    private val missCache = ConcurrentHashMap<String, Long>()
    private val doubanSemaphore = Semaphore(3)

    private val SIZE_TAG_REGEX = Regex("""^\s*[\[\(【（]\s*(\d+(?:\.\d+)?\s*[KMGT]?B)\s*[\]\)】）]\s*""", RegexOption.IGNORE_CASE)
    private val INLINE_SIZE_REGEX = Regex("""[\[\(【（]\s*(\d+(?:\.\d+)?\s*[KMGT]?B)\s*[\]\)】）]""", RegexOption.IGNORE_CASE)
    private val QUALITY_REGEX = Regex("""\b(8K|4K|2160P|1080P|720P|HDR10\+?|HDR|DV|Dolby|HEVC|REMUX|BluRay|60FPS|60帧)\b""", RegexOption.IGNORE_CASE)
    private val EXT_REGEX = Regex("""\.(mp4|mkv|avi|mov|ts|flv|m3u8|webm)$""", RegexOption.IGNORE_CASE)
    private val TRAILING_BRACKET_NOISE = Regex("""\s*[\[\(【（][^\]\)】）]{2,40}[\]\)】）]\s*$""")
    private val LEADING_SITE_TAG = Regex("""^\s*[\[\(【（][^\]\)】）]{1,18}[\]\)】）]\s*""")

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
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun enrichPosterFast(rawTitle: String): EnrichedMediaMeta? {
        val sanitized = sanitizeTitleForSearch(rawTitle)
        val query = MetadataScraper.cleanTitleForSearch(sanitized)
        if (query.isBlank()) return null
        cache[query]?.let { return it }
        fastPosterCache[query]?.let { return it }
        val now = System.currentTimeMillis()
        val missedAt = missCache[query]
        if (missedAt != null && now - missedAt < MISS_TTL_MS) return null

        var poster = ""
        var ratingStr = ""
        var acquired = false
        try {
            doubanSemaphore.acquire()
            acquired = true
            runCatching {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val searchStr = httpGet(
                    "$DOUBAN_HOST/rexxar/api/v2/search/weixin?q=$encoded&start=0&count=5",
                    "$DOUBAN_HOST/search/"
                )
                if (searchStr != null) {
                    val items = JSONObject(searchStr).let {
                        it.optJSONArray("items") ?: it.optJSONArray("subjects")
                    }
                    if (items != null) {
                        for (i in 0 until items.length()) {
                            val obj = items.optJSONObject(i) ?: continue
                            val target = obj.optJSONObject("target") ?: obj
                            val type = target.optString("type", obj.optString("target_type", ""))
                            if (type == "movie" || type == "tv") {
                                val pic = target.optJSONObject("pic") ?: obj.optJSONObject("pic")
                                poster = pic?.optString("large").orEmpty()
                                    .ifBlank { pic?.optString("normal").orEmpty() }
                                    .ifBlank { target.optString("cover_url", obj.optString("cover_url", "")) }
                                val ratingVal = target.optJSONObject("rating")?.optDouble("value", 0.0)
                                    ?: obj.optJSONObject("rating")?.optDouble("value", 0.0)
                                    ?: 0.0
                                if (ratingVal > 0.0) {
                                    ratingStr = String.format(Locale.US, "%.1f", ratingVal)
                                }
                                break
                            }
                        }
                    }
                }
            }
            if (poster.isBlank()) {
                runCatching {
                    val encoded = URLEncoder.encode(query, "UTF-8")
                    val host = "movie.douban.com"
                    val suggestStr = httpGet("https://$host/j/subject_suggest?q=$encoded", "https://$host/")
                    if (!suggestStr.isNullOrBlank()) {
                        val arr = JSONArray(suggestStr)
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val img = obj.optString("img", "").trim()
                            if (img.startsWith("http")) {
                                poster = img
                                break
                            }
                        }
                    }
                }
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } finally {
            if (acquired) doubanSemaphore.release()
        }

        if (poster.isBlank()) {
            if (missCache.size >= 300) missCache.clear()
            missCache[query] = System.currentTimeMillis()
            return null
        }
        val hdPoster = upgradePosterUrl(poster)
        val result = EnrichedMediaMeta(rating = ratingStr, posterUrl = hdPoster)
        if (fastPosterCache.size >= 240) fastPosterCache.clear()
        fastPosterCache[query] = result
        missCache.remove(query)
        return result
    }

    fun enrich(rawTitle: String): EnrichedMediaMeta? {
        val sanitized = sanitizeTitleForSearch(rawTitle)
        val query = MetadataScraper.cleanTitleForSearch(sanitized)
        if (query.isBlank()) return null
        cache[query]?.let { if (it.cast.isNotEmpty()) return it }

        val baseMeta = runCatching { MetadataScraper.fetchMetadata(rawTitle) }.getOrNull()
        var backdrop = ""
        var poster = ""
        val stills = mutableListOf<String>()
        val enrichedCast = mutableListOf<CastAvatar>()

        runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            var subject: Pair<String, String>? = null
            val searchStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/search/weixin?q=$encoded&start=0&count=5", "$DOUBAN_HOST/search/")
            if (searchStr != null) {
                subject = extractSubject(JSONObject(searchStr))
            }
            if (subject == null) {
                subject = fetchSubjectFromSuggest(encoded)
            }
            if (subject != null) {
                val (type, id) = subject
                var detailJson: JSONObject? = null
                val detailStr = httpGet("$DOUBAN_HOST/rexxar/api/v2/$type/$id", "$DOUBAN_HOST/")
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

        if (backdrop.isBlank() && stills.isNotEmpty()) {
            backdrop = stills.first()
        }

        val finalCast = if (enrichedCast.isNotEmpty()) enrichedCast.take(14) else baseMeta?.cast.orEmpty()
        val result = EnrichedMediaMeta(
            rating = baseMeta?.rating.orEmpty(),
            year = baseMeta?.year.orEmpty(),
            area = baseMeta?.area.orEmpty(),
            genres = baseMeta?.genres.orEmpty(),
            summary = baseMeta?.summary.orEmpty(),
            cast = finalCast,
            backdropUrl = backdrop,
            posterUrl = poster,
            stills = stills.take(20)
        )
        val existing = cache[query]
        val shouldCache = finalCast.isNotEmpty() || (existing == null && (backdrop.isNotBlank() || poster.isNotBlank()))
        if (shouldCache) {
            if (cache.size >= 120) cache.clear()
            cache[query] = result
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

    private fun upgradePosterUrl(url: String): String {
        if (url.isBlank()) return url
        if (url.contains("doubanio.com")) {
            val m = Regex("""/(p\d+\.(?:jpg|jpeg|webp|png))""", RegexOption.IGNORE_CASE).find(url)
            if (url.contains("/view/photo/") && m != null) {
                return "https://img9.doubanio.com/view/photo/l_ratio_poster/public/${m.groupValues[1]}"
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

    private fun extractSubject(searchJson: JSONObject): Pair<String, String>? {
        val items = searchJson.optJSONArray("items") ?: searchJson.optJSONArray("subjects") ?: return null
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val target = obj.optJSONObject("target") ?: obj
            val type = target.optString("type", obj.optString("target_type", ""))
            val id = target.optString("id", obj.optString("target_id", ""))
            if ((type == "movie" || type == "tv") && id.isNotBlank()) {
                return type to id
            }
        }
        return null
    }

    private fun httpGet(urlStr: String, referer: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", MOBILE_UA)
                setRequestProperty("Referer", referer)
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}
