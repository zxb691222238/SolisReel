package com.solisreel.android

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class CastAvatar(
    val name: String,
    val role: String = "演员",
    val avatarUrl: String = ""
)

data class ScrapedMeta(
    val rating: String = "",
    val year: String = "",
    val area: String = "",
    val genres: List<String> = emptyList(),
    val summary: String = "",
    val cast: List<CastAvatar> = emptyList()
)

object MetadataScraper {
    private const val MAX_CACHE_SIZE = 120
    private const val TIMEOUT_MS = 2500
    private const val DOUBAN_HOST = "m.douban.com"
    private const val SCHEME = "https://"
    private const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

    private val cache = ConcurrentHashMap<String, ScrapedMeta>()

    private val BRACKET_NOISE_REGEX = Regex(
        """[\(\[（【][^)\]）】]*(?:臻彩|4K|2160[Pp]|1080[Pp]|720[Pp]|HDR\d*\+?|杜比|Dolby|60帧|高帧率|高码率|国语|粤语|中字|双语|字幕|更新至|全\d+集|第[一二三四五六七八九十\d]+季|未删减|导演剪辑|重映|IMAX|REMUX|BluRay|WEB-DL|HEVC|H\.?265|H\.?264|x265|x264)[^)\]）】]*[\)\]）】]""",
        RegexOption.IGNORE_CASE
    )
    private val STANDALONE_NOISE_REGEX = Regex(
        """\b(?:4K|2160[Pp]|1080[Pp]|720[Pp]|HDR10\+?|HDR|Dolby\s*Vision|HEVC|BluRay|WEB-DL|REMUX|IMAX|H\.?265|H\.?264|x265|x264)\b""",
        RegexOption.IGNORE_CASE
    )
    private val CN_NOISE_REGEX = Regex(
        """(?:臻彩|杜比视界|60帧|高帧率|高码率|更新至\s*\d+\s*[集话期]?|全\s*\d+\s*[集话期]|第[一二三四五六七八九十\d]+季)"""
    )
    private val EMPTY_BRACKETS_REGEX = Regex("""[\(\[（【]\s*[\)\]）】]""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    fun cleanTitleForSearch(raw: String): String {
        var cleaned = raw.trim()
        if (cleaned.isEmpty()) return ""
        cleaned = BRACKET_NOISE_REGEX.replace(cleaned, " ")
        cleaned = STANDALONE_NOISE_REGEX.replace(cleaned, " ")
        cleaned = CN_NOISE_REGEX.replace(cleaned, " ")
        cleaned = EMPTY_BRACKETS_REGEX.replace(cleaned, " ")
        cleaned = MULTI_SPACE_REGEX.replace(cleaned, " ").trim()
        return cleaned.ifEmpty { raw.trim() }
    }

    fun fetchMetadata(rawTitle: String): ScrapedMeta? {
        return try {
            val queryTitle = cleanTitleForSearch(rawTitle)
            if (queryTitle.isEmpty()) return null
            cache[queryTitle]?.let { return it }

            val baseUrl = "$SCHEME$DOUBAN_HOST"
            val encoded = URLEncoder.encode(queryTitle, "UTF-8")
            val searchUrl = "$baseUrl/rexxar/api/v2/search/weixin?q=$encoded&start=0&count=5"
            val searchJsonStr = httpGet(searchUrl, "$baseUrl/search/") ?: return null
            val searchJson = JSONObject(searchJsonStr)

            val (type, id) = extractFirstSubject(searchJson) ?: return null
            val detailUrl = "$baseUrl/rexxar/api/v2/$type/$id"
            val creditsUrl = "$baseUrl/rexxar/api/v2/$type/$id/credits"

            val detailStr = httpGet(detailUrl, "$baseUrl/") ?: return null
            val detailJson = JSONObject(detailStr)

            val rating = parseRating(detailJson)
            val year = detailJson.optString("year", "").trim()
            val area = parseFirstCountry(detailJson)
            val genres = parseGenres(detailJson)
            val summary = detailJson.optString("intro", detailJson.optString("summary", "")).trim()

            val creditsStr = httpGet(creditsUrl, "$baseUrl/$type/$id/")
            val cast = if (creditsStr != null) {
                parseCast(JSONObject(creditsStr))
            } else {
                emptyList()
            }

            val meta = ScrapedMeta(
                rating = rating,
                year = year,
                area = area,
                genres = genres,
                summary = summary,
                cast = cast
            )
            if (cache.size >= MAX_CACHE_SIZE) {
                cache.clear()
            }
            cache[queryTitle] = meta
            meta
        } catch (_: Throwable) {
            null
        }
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
            if (conn.responseCode !in 200..299) {
                null
            } else {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        } catch (_: Throwable) {
            null
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    private fun extractFirstSubject(searchJson: JSONObject): Pair<String, String>? {
        val items = searchJson.optJSONArray("items") ?: searchJson.optJSONArray("subjects") ?: return null
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val target = item.optJSONObject("target")
            val rawType = item.optString("target_type")
                .ifEmpty { target?.optString("type").orEmpty() }
                .ifEmpty { item.optString("type") }
                .lowercase(Locale.ROOT)
                .trim()
            val type = when (rawType) {
                "movie", "tv" -> rawType
                else -> continue
            }
            val id = item.optString("target_id")
                .ifEmpty { target?.optString("id").orEmpty() }
                .ifEmpty { item.optString("id") }
                .trim()
            if (id.isNotEmpty()) {
                return type to id
            }
        }
        return null
    }

    private fun parseRating(detailJson: JSONObject): String {
        val ratingObj = detailJson.optJSONObject("rating") ?: return ""
        val value = ratingObj.optDouble("value", 0.0)
        if (value.isNaN() || value <= 0.0) return ""
        return String.format(Locale.US, "%.1f", value)
    }

    private fun parseFirstCountry(detailJson: JSONObject): String {
        val countries = detailJson.optJSONArray("countries") ?: return ""
        if (countries.length() == 0) return ""
        return countries.optString(0, "").trim()
    }

    private fun parseGenres(detailJson: JSONObject): List<String> {
        val arr = detailJson.optJSONArray("genres") ?: return emptyList()
        val list = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val g = arr.optString(i, "").trim()
            if (g.isNotEmpty()) list.add(g)
        }
        return list
    }

    private fun parseCast(creditsJson: JSONObject): List<CastAvatar> {
        val result = ArrayList<CastAvatar>(12)

        fun appendPeople(arr: JSONArray?, isDirector: Boolean) {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                if (result.size >= 12) break
                val person = arr.optJSONObject(i) ?: continue
                val name = person.optString("name", "").trim()
                if (name.isEmpty()) continue
                val avatarObj = person.optJSONObject("avatar")
                val avatarUrl = avatarObj?.optString("normal", "")?.trim()
                    ?.ifEmpty { avatarObj.optString("large", "").trim() }
                    .orEmpty()
                    .ifEmpty { person.optString("cover_url", "").trim() }
                val role = if (isDirector) {
                    "导演"
                } else {
                    val character = person.optString("character", "").trim()
                    when {
                        character.isEmpty() -> "演员"
                        character.startsWith("饰") -> character
                        else -> "饰 $character"
                    }
                }
                result.add(CastAvatar(name = name, role = role, avatarUrl = avatarUrl))
            }
        }

        appendPeople(creditsJson.optJSONArray("directors"), isDirector = true)
        appendPeople(creditsJson.optJSONArray("actors"), isDirector = false)

        if (result.isEmpty()) {
            val items = creditsJson.optJSONArray("items")
            if (items != null) {
                for (i in 0 until items.length()) {
                    if (result.size >= 12) break
                    val person = items.optJSONObject(i) ?: continue
                    val name = person.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    val category = person.optString("category", "").lowercase(Locale.ROOT)
                    val isDirector = category == "director" || person.optString("role", "") == "导演"
                    val avatarObj = person.optJSONObject("avatar")
                    val avatarUrl = avatarObj?.optString("normal", "")?.trim()
                        ?.ifEmpty { avatarObj.optString("large", "").trim() }
                        .orEmpty()
                        .ifEmpty { person.optString("cover_url", "").trim() }
                    val role = if (isDirector) {
                        "导演"
                    } else {
                        val character = person.optString("character", "").trim()
                        when {
                            character.isEmpty() -> "演员"
                            character.startsWith("饰") -> character
                            else -> "饰 $character"
                        }
                    }
                    result.add(CastAvatar(name = name, role = role, avatarUrl = avatarUrl))
                }
            }
        }
        return result
    }
}
