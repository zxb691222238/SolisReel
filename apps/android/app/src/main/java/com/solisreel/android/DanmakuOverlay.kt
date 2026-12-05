package com.solisreel.android

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class DanmakuItem(
    val timeMs: Long,
    val text: String,
    val colorInt: Int = 0xFFFFFFFF.toInt()
)

object DanmakuFetcher {
    private const val MAX_CACHE_EPISODES = 30
    private const val MAX_DANMAKU_COUNT = 1500
    private const val TIMEOUT_MS = 3000
    private const val BASE_URL = "https://" + "api.dandanplay.net/api/v2"
    private val EPISODE_NUMBER_REGEX = Regex("""\d+""")
    private val cache = ConcurrentHashMap<String, List<DanmakuItem>>()

    fun fetchDanmaku(rawTitle: String, episodeTitle: String): List<DanmakuItem> {
        return try {
            val cleanTitle = MetadataScraper.cleanTitleForSearch(rawTitle).trim()
            if (cleanTitle.isEmpty()) return emptyList()

            val episodeNum = EPISODE_NUMBER_REGEX.find(episodeTitle)?.value ?: "1"
            val cacheKey = "$cleanTitle#$episodeNum"
            cache[cacheKey]?.let { return it }

            val episodeId = searchEpisodeId(cleanTitle, episodeNum)
            if (episodeId <= 0L) {
                putCache(cacheKey, emptyList())
                return emptyList()
            }

            val items = fetchComments(episodeId)
            putCache(cacheKey, items)
            items
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun putCache(key: String, value: List<DanmakuItem>) {
        if (cache.size >= MAX_CACHE_EPISODES && !cache.containsKey(key)) {
            cache.keys.firstOrNull()?.let { cache.remove(it) }
        }
        cache[key] = value
    }

    private fun searchEpisodeId(animeTitle: String, episodeNum: String): Long {
        val encodedAnime = URLEncoder.encode(animeTitle, "UTF-8")
        val encodedEpisode = URLEncoder.encode(episodeNum, "UTF-8")
        val url = "$BASE_URL/search/episodes?anime=$encodedAnime&episode=$encodedEpisode"
        val body = httpGet(url) ?: return 0L
        val root = JSONObject(body)
        val animes = root.optJSONArray("animes") ?: return 0L
        if (animes.length() == 0) return 0L
        val firstAnime = animes.optJSONObject(0) ?: return 0L
        val episodes = firstAnime.optJSONArray("episodes") ?: return 0L
        if (episodes.length() == 0) return 0L
        return episodes.optJSONObject(0)?.optLong("episodeId", 0L) ?: 0L
    }

    private fun fetchComments(episodeId: Long): List<DanmakuItem> {
        val url = "$BASE_URL/comment/$episodeId?withRelated=true"
        val body = httpGet(url) ?: return emptyList()
        val root = JSONObject(body)
        val comments = root.optJSONArray("comments") ?: return emptyList()
        val result = ArrayList<DanmakuItem>(minOf(comments.length(), MAX_DANMAKU_COUNT))
        for (i in 0 until comments.length()) {
            val obj = comments.optJSONObject(i) ?: continue
            val text = obj.optString("m", "").trim()
            if (text.isEmpty()) continue
            val p = obj.optString("p", "")
            val parts = p.split(",")
            val timeSec = parts.getOrNull(0)?.toDoubleOrNull() ?: continue
            val timeMs = (timeSec * 1000.0).toLong().coerceAtLeast(0L)
            val rawColor = parts.getOrNull(2)?.toLongOrNull()
            val colorInt = if (rawColor != null) {
                (0xFF000000L or (rawColor and 0xFFFFFFL)).toInt()
            } else {
                0xFFFFFFFF.toInt()
            }
            result.add(DanmakuItem(timeMs = timeMs, text = text, colorInt = colorInt))
        }
        return result.sortedBy { it.timeMs }.take(MAX_DANMAKU_COUNT)
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "SolisReel/1.0")
            }
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }
}

@Composable
fun PlayerDanmakuLayer(
    items: List<DanmakuItem>,
    positionMs: Long,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled || items.isEmpty()) return

    val windowMs = 7000L
    val trackCount = 6
    val trackHeight = 26.dp
    val windowStart = positionMs - windowMs

    val activeItems = remember(items, positionMs) {
        items.asSequence()
            .filter { it.timeMs in windowStart..positionMs }
            .take(18)
            .toList()
    }

    if (activeItems.isEmpty()) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        val density = LocalDensity.current
        val containerWidthPx = constraints.maxWidth.toFloat()
        if (containerWidthPx <= 0f) return@BoxWithConstraints

        val trackHeightPx = with(density) { trackHeight.toPx() }
        val charWidthPx = with(density) { 16.sp.toPx() }
        val horizontalPaddingPx = with(density) { 24.dp.toPx() }

        activeItems.forEach { item ->
            val progress = ((positionMs - item.timeMs).toFloat() / windowMs.toFloat()).coerceIn(0f, 1f)
            val estimatedWidthPx = item.text.length * charWidthPx + horizontalPaddingPx
            val totalDistance = containerWidthPx + estimatedWidthPx
            val xPx = containerWidthPx - progress * totalDistance
            val trackHash = ((item.timeMs * 31L) + item.text.hashCode().toLong()) and 0x7FFFFFFFL
            val trackIndex = (trackHash % trackCount).toInt()
            val yPx = trackIndex * trackHeightPx

            Text(
                text = item.text,
                color = Color(item.colorInt),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(
                    shadow = Shadow(
                        color = Color.Black,
                        offset = Offset(1.5f, 1.5f),
                        blurRadius = 3f
                    )
                ),
                modifier = Modifier.graphicsLayer {
                    translationX = xPx
                    translationY = yPx
                }
            )
        }
    }
}
