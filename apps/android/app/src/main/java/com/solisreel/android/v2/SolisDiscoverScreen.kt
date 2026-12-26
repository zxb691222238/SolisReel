package com.solisreel.android.v2

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.solisreel.android.buildPosterRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

private data class DoubanCollectionTab(
    val id: String,
    val label: String
)

private data class DiscoverMediaItem(
    val id: String,
    val title: String,
    val poster: String,
    val rating: String,
    val subtitle: String
)

private object DiscoverDoubanFetcher {
    private const val SCHEME = "https://"
    private const val HOST = "m.douban.com"
    private const val UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    private val cache = ConcurrentHashMap<String, List<DiscoverMediaItem>>()

    fun fetchCollection(collectionId: String, forceRefresh: Boolean = false): List<DiscoverMediaItem> {
        if (!forceRefresh) {
            cache[collectionId]?.takeIf { it.isNotEmpty() }?.let { return it }
        }
        val base = "$SCHEME$HOST"
        val urlStr = "$base/rexxar/api/v2/subject_collection/$collectionId/items?start=0&count=24&for_mobile=1"
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Referer", "$base/subject_collection/$collectionId/")
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            if (conn.responseCode !in 200..299) return emptyList()
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONObject(body).optJSONArray("subject_collection_items") ?: return emptyList()
            val out = mutableListOf<DiscoverMediaItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val title = obj.optString("title", "").trim()
                if (title.isBlank()) continue
                val cover = obj.optJSONObject("cover")
                val pic = obj.optJSONObject("pic")
                val poster = cover?.optString("url").orEmpty()
                    .ifBlank { pic?.optString("large").orEmpty() }
                    .ifBlank { pic?.optString("normal").orEmpty() }
                val ratingObj = obj.optJSONObject("rating")
                val score = ratingObj?.optDouble("value", 0.0) ?: 0.0
                val ratingStr = if (score > 0.1) String.format("%.1f", score) else ""
                val sub = obj.optString("card_subtitle", obj.optString("info", "")).trim()
                out.add(DiscoverMediaItem(id = id.ifBlank { "$collectionId-$i" }, title = title, poster = poster, rating = ratingStr, subtitle = sub))
            }
            if (out.isNotEmpty()) cache[collectionId] = out
            out
        } catch (_: Throwable) {
            emptyList()
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}

@Composable
fun SolisDiscoverScreen(
    onSearchKeyword: (String) -> Unit
) {
    val scope = rememberCoroutineScope()

    val tabs = remember {
        listOf(
            DoubanCollectionTab("movie_showing", "院线热映"),
            DoubanCollectionTab("movie_hot_gaia", "豆瓣热门电影"),
            DoubanCollectionTab("tv_hot", "热播剧集"),
            DoubanCollectionTab("tv_american", "高分美剧"),
            DoubanCollectionTab("tv_korean", "热门韩剧"),
            DoubanCollectionTab("tv_animation", "热门动漫"),
            DoubanCollectionTab("tv_variety_show", "热门综艺"),
            DoubanCollectionTab("tv_documentary", "高分纪录片")
        )
    }

    var selectedTabIdx by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<DiscoverMediaItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    fun loadTab(idx: Int, force: Boolean = false) {
        selectedTabIdx = idx
        isLoading = true
        val tabId = tabs[idx].id
        scope.launch {
            val fetched = withContext(Dispatchers.IO) {
                DiscoverDoubanFetcher.fetchCollection(tabId, forceRefresh = force)
            }
            if (selectedTabIdx == idx) {
                items = fetched
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadTab(0)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SolisV2Colors.PureBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "discover_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.LocalFireDepartment, null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(22.dp))
                        Text(
                            text = "豆瓣实时片单",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "点击任意电影或剧集海报，直达全网 4K / 网盘片源",
                        color = SolisV2Colors.TextMuted,
                        fontSize = 12.sp
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.15f)),
                    modifier = Modifier.clickable { loadTab(selectedTabIdx, force = true) }
                ) {
                    Box(Modifier.padding(9.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = SolisV2Colors.AccentCyan, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        item(key = "discover_tabs") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(tabs) { idx, tab ->
                    val selected = idx == selectedTabIdx
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) SolisV2Colors.AccentCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(
                            width = if (selected) 1.1.dp else 0.7.dp,
                            color = if (selected) SolisV2Colors.AccentCyan.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.1f)
                        ),
                        modifier = Modifier.clickable { loadTab(idx) }
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) SolisV2Colors.AccentCyan else SolisV2Colors.TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        if (isLoading) {
            item(key = "discover_loading_pill") {
                Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                    SolisCinemaLoadingPill(text = "正在同步豆瓣实时榜单…")
                }
            }
            items(3, key = { "disc_shimmer_$it" }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(3) {
                        SolisShimmerBox(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(2f / 3f),
                            cornerRadius = 14.dp
                        )
                    }
                }
            }
        } else if (items.isEmpty()) {
            item(key = "discover_empty") {
                SolisLiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    cornerRadius = 20.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("暂时无法连接豆瓣实时榜单", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("请检查网络后点击重试", color = SolisV2Colors.TextMuted, fontSize = 12.sp)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SolisV2Colors.AccentCyan.copy(alpha = 0.2f),
                            modifier = Modifier.clickable { loadTab(selectedTabIdx, force = true) }
                        ) {
                            Text(
                                text = "重新加载",
                                color = SolisV2Colors.AccentCyan,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        } else {
            val rows = items.chunked(3)
            itemsIndexed(rows, key = { rIdx, _ -> "disc_row_${selectedTabIdx}_$rIdx" }) { _, rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { media ->
                        DiscoverPosterCard(
                            modifier = Modifier.weight(1f),
                            item = media,
                            onClick = { onSearchKeyword(media.title) }
                        )
                    }
                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun DiscoverPosterCard(
    modifier: Modifier = Modifier,
    item: DiscoverMediaItem,
    onClick: () -> Unit
) {
    val ctx = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "disc_poster_bounce"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .background(Color(0xFF141824))
        ) {
            if (item.poster.isNotBlank()) {
                val req = remember(item.poster) { buildPosterRequest(ctx, item.poster) }
                AsyncImage(
                    model = req,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                SolisShimmerBox(modifier = Modifier.fillMaxSize(), cornerRadius = 14.dp)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.65f)
                        )
                    )
            )

            if (item.rating.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    border = BorderStroke(0.6.dp, Color(0xFFFFD54F).copy(alpha = 0.55f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "★ ${item.rating}",
                        color = Color(0xFFFFDF7E),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Text(
            text = item.title,
            color = Color.White.copy(alpha = 0.94f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}
