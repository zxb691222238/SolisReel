package com.solisreel.android.v2

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.solisreel.android.buildPosterRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private data class DiscoverCollectionSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val accent: Color,
    val doubanType: String,
    val doubanTag: String,
    val fallbackTag: String = "热门"
)

private data class DiscoverRankingCardSpec(
    val spec: DiscoverCollectionSpec,
    val icon: ImageVector
)

private data class DoubanPosterItem(
    val id: String,
    val title: String,
    val rate: String,
    val cover: String
)

private object DiscoverDoubanFetcher {
    private const val SCHEME = "https://"
    private const val HOST = "movie.douban.com"
    private const val PATH = "/j/search_subjects"

    suspend fun fetch(type: String, tag: String, fallbackTag: String = "热门", limit: Int = 30, pageStart: Int = 0): List<DoubanPosterItem> =
        withContext(Dispatchers.IO) {
            val primary = queryOnce(type, tag, limit, pageStart)
            if (primary.isNotEmpty()) return@withContext primary
            if (fallbackTag != tag) {
                val second = queryOnce(type, fallbackTag, limit, pageStart)
                if (second.isNotEmpty()) return@withContext second
            }
            if (tag != "热门" && fallbackTag != "热门") {
                val third = queryOnce(type, "热门", limit, pageStart)
                if (third.isNotEmpty()) return@withContext third
            }
            queryOnce(type, "豆瓣高分", limit, pageStart)
        }

    private fun queryOnce(type: String, tag: String, limit: Int, pageStart: Int = 0): List<DoubanPosterItem> {
        return runCatching {
            val encodedTag = URLEncoder.encode(tag, "UTF-8")
            val endpoint = "$SCHEME$HOST$PATH?type=$type&tag=$encodedTag&sort=recommend&page_limit=$limit&page_start=$pageStart"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 8000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
                setRequestProperty("Referer", "$SCHEME$HOST/")
                setRequestProperty("Accept", "application/json, text/plain, */*")
            }
            if (conn.responseCode != 200) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONObject(body).optJSONArray("subjects") ?: return emptyList()
            val list = mutableListOf<DoubanPosterItem>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title").trim()
                val cover = o.optString("cover").trim()
                if (title.isBlank() || cover.isBlank()) continue
                list.add(
                    DoubanPosterItem(
                        id = o.optString("id").ifBlank { "$type-$i" },
                        title = title,
                        rate = o.optString("rate").trim(),
                        cover = cover
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

private val HERO_COLLECTIONS = listOf(
    DiscoverCollectionSpec(
        id = "hero_scifi",
        title = "周末必看科幻史诗",
        subtitle = "一键全网聚搜高码率 HDR / 4K 蓝光原盘",
        badge = "杜比视界 · 4K 蓝光",
        accent = Color(0xFF38BDF8),
        doubanType = "movie",
        doubanTag = "科幻",
        fallbackTag = "豆瓣高分"
    ),
    DiscoverCollectionSpec(
        id = "hero_top",
        title = "年度高分口碑神作",
        subtitle = "豆瓣 8.5+ 影迷严选，每一部都值得收藏",
        badge = "豆瓣高分 · 口碑严选",
        accent = Color(0xFFF59E0B),
        doubanType = "movie",
        doubanTag = "豆瓣高分",
        fallbackTag = "热门"
    ),
    DiscoverCollectionSpec(
        id = "hero_series",
        title = "全球爆款海外新剧",
        subtitle = "同步追更美剧、韩剧、日剧高能新作",
        badge = "海外新剧 · 实时同步",
        accent = Color(0xFFA78BFA),
        doubanType = "tv",
        doubanTag = "美剧",
        fallbackTag = "热门"
    )
)

private val HOT_RANKING_CARDS = listOf(
    DiscoverRankingCardSpec(
        spec = DiscoverCollectionSpec(
            id = "rank_hot",
            title = "全网热播榜",
            subtitle = "每日实时热度飙升",
            badge = "热度飙升",
            accent = Color(0xFFFB7185),
            doubanType = "tv",
            doubanTag = "热门",
            fallbackTag = "国产剧"
        ),
        icon = Icons.Rounded.LocalFireDepartment
    ),
    DiscoverRankingCardSpec(
        spec = DiscoverCollectionSpec(
            id = "rank_high",
            title = "豆瓣高分榜",
            subtitle = "8.5+ 口碑严选",
            badge = "高分殿堂",
            accent = Color(0xFFFBBF24),
            doubanType = "movie",
            doubanTag = "豆瓣高分",
            fallbackTag = "经典"
        ),
        icon = Icons.Rounded.Star
    ),
    DiscoverRankingCardSpec(
        spec = DiscoverCollectionSpec(
            id = "rank_4k",
            title = "4K 杜比专区",
            subtitle = "原盘高码率视觉盛宴",
            badge = "视听盛宴",
            accent = Color(0xFF38BDF8),
            doubanType = "movie",
            doubanTag = "科幻",
            fallbackTag = "动作"
        ),
        icon = Icons.Rounded.AutoAwesome
    ),
    DiscoverRankingCardSpec(
        spec = DiscoverCollectionSpec(
            id = "rank_overseas",
            title = "海外新剧榜",
            subtitle = "美剧 · 韩剧 · 日剧",
            badge = "全球同步",
            accent = Color(0xFFA78BFA),
            doubanType = "tv",
            doubanTag = "美剧",
            fallbackTag = "韩剧"
        ),
        icon = Icons.Rounded.Public
    )
)

private val STUDIO_TILES = listOf(
    DiscoverCollectionSpec("studio_netflix", "Netflix", "原创剧集 · 全球爆款", "Netflix", Color(0xFFE50914), "tv", "美剧", "热门"),
    DiscoverCollectionSpec("studio_hbo", "HBO", "质感美剧 · 艾美常客", "HBO", Color(0xFF93C5FD), "tv", "英剧", "美剧"),
    DiscoverCollectionSpec("studio_disney", "Disney+", "漫威星战 · 阖家欢", "Disney+", Color(0xFF38BDF8), "movie", "科幻", "热门"),
    DiscoverCollectionSpec("studio_apple", "Apple TV+", "极简美学 · 科幻悬疑", "Apple TV+", Color(0xFFE2E8F0), "tv", "美剧", "热门"),
    DiscoverCollectionSpec("studio_a24", "A24 影业", "先锋独立 · 艺术口碑", "A24", Color(0xFFFBBF24), "movie", "冷门佳片", "豆瓣高分"),
    DiscoverCollectionSpec("studio_ghibli", "吉卜力", "治愈动画 · 永恒经典", "Ghibli", Color(0xFF34D399), "movie", "日本", "经典"),
    DiscoverCollectionSpec("studio_suspense", "高分悬疑", "反转烧脑 · 全程高能", "悬疑", Color(0xFFC084FC), "movie", "悬疑", "热门"),
    DiscoverCollectionSpec("studio_scifi", "硬核科幻", "星际穿越 · 未来视界", "科幻", Color(0xFF22D3EE), "movie", "科幻", "热门"),
    DiscoverCollectionSpec("studio_anime", "经典日漫", "高燃番剧 · 评分天花板", "日漫", Color(0xFFF472B6), "tv", "日本动画", "日剧"),
    DiscoverCollectionSpec("studio_kr", "口碑韩剧", "细腻叙事 · 年度黑马", "韩剧", Color(0xFFFB7185), "tv", "韩剧", "热门"),
    DiscoverCollectionSpec("studio_jp", "质感日剧", "治愈深夜 · 社会洞察", "日剧", Color(0xFF60A5FA), "tv", "日剧", "热门"),
    DiscoverCollectionSpec("studio_cn", "华语精选", "国产高分 · 实力口碑", "华语", Color(0xFFF59E0B), "movie", "华语", "豆瓣高分"),
    DiscoverCollectionSpec("studio_doc", "高分纪录", "自然人文 · 4K 实拍", "纪录片", Color(0xFF2DD4BF), "tv", "纪录片", "热门"),
    DiscoverCollectionSpec("studio_action", "动作大片", "肾上腺素 · 硬派爽片", "动作", Color(0xFFFB923C), "movie", "动作", "热门"),
    DiscoverCollectionSpec("studio_comedy", "喜剧解压", "轻松下饭 · 爆笑推荐", "喜剧", Color(0xFFFACC15), "movie", "喜剧", "热门"),
    DiscoverCollectionSpec("studio_classic", "影史经典", "必看百大 · 历久弥新", "经典", Color(0xFFA3E635), "movie", "经典", "豆瓣高分")
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SolisDiscoverScreen(
    onSearchKeyword: (String) -> Unit
) {
    var activeCollection by remember { mutableStateOf<DiscoverCollectionSpec?>(null) }

    BackHandler(enabled = activeCollection != null) {
        activeCollection = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        AnimatedContent(
            targetState = activeCollection,
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(260)) { -it / 6 } + fadeOut(tween(200)))
                } else {
                    (slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { -it / 4 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally(tween(240)) { it / 3 } + fadeOut(tween(180)))
                }
            },
            label = "discoverDrillDown"
        ) { opened ->
            if (opened == null) {
                DiscoverMagazineCoverFront(
                    onOpenCollection = { activeCollection = it }
                )
            } else {
                DiscoverCollectionPosterPage(
                    spec = opened,
                    onBack = { activeCollection = null },
                    onSelectPosterTitle = { title -> onSearchKeyword(title) }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiscoverMagazineCoverFront(
    onOpenCollection: (DiscoverCollectionSpec) -> Unit
) {
    val scope = rememberCoroutineScope()
    val v2Theme = LocalSolisV2Theme.current
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { HERO_COLLECTIONS.size })
    val coverMap = remember { mutableStateMapOf<String, List<String>>() }

    LaunchedEffect(Unit) {
        val primarySpecs = HERO_COLLECTIONS + HOT_RANKING_CARDS.map { it.spec }
        primarySpecs.forEach { spec ->
            launch {
                val items = DiscoverDoubanFetcher.fetch(type = spec.doubanType, tag = spec.doubanTag, fallbackTag = spec.fallbackTag, limit = 6)
                val covers = items.map { it.cover }.filter { it.isNotBlank() }.take(3)
                if (covers.isNotEmpty()) coverMap[spec.id] = covers
            }
        }
        STUDIO_TILES.forEachIndexed { idx, spec ->
            launch {
                delay(180L + idx * 120L)
                val items = DiscoverDoubanFetcher.fetch(type = spec.doubanType, tag = spec.doubanTag, fallbackTag = spec.fallbackTag, limit = 4)
                val covers = items.map { it.cover }.filter { it.isNotBlank() }.take(2)
                if (covers.isNotEmpty()) coverMap[spec.id] = covers
            }
        }
    }

    LaunchedEffect(pagerState.isScrollInProgress) {
        if (pagerState.isScrollInProgress) return@LaunchedEffect
        while (true) {
            delay(5600L)
            if (!pagerState.isScrollInProgress) {
                pagerState.animateScrollToPage((pagerState.currentPage + 1) % HERO_COLLECTIONS.size)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. 杂志大标题
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "发现影单",
                    color = v2Theme.textPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "精选榜单 · 全球厂牌 · 一键全网聚搜",
                    color = v2Theme.textSecondary,
                    fontSize = 13.sp
                )
            }
        }

        // 2. 可手动滑动的杂志感 Hero 封面卡片
        item(key = "hero_banner") {
            HorizontalPager(
                state = pagerState,
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val spec = HERO_COLLECTIONS[page]
                DiscoverEditorialHeroCard(
                    spec = spec,
                    covers = coverMap[spec.id].orEmpty(),
                    currentIndex = pagerState.currentPage,
                    totalCount = HERO_COLLECTIONS.size,
                    onSelectIndicator = { idx ->
                        scope.launch { pagerState.animateScrollToPage(idx) }
                    },
                    onClick = { onOpenCollection(spec) }
                )
            }
        }

        // 3. 热门榜单 2x2 流光 Bento 卡片
        item(key = "hot_rankings") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "热门榜单",
                    color = v2Theme.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                HOT_RANKING_CARDS.chunked(2).forEach { rowCards ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowCards.forEach { card ->
                            DiscoverRankingBentoCard(
                                card = card,
                                covers = coverMap[card.spec.id].orEmpty(),
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenCollection(card.spec) }
                            )
                        }
                    }
                }
            }
        }

        // 4. 全球厂牌与题材 2 列流光玻璃磁贴
        item(key = "studios_header") {
            Text(
                text = "全球厂牌与题材",
                color = v2Theme.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        val studioRows = STUDIO_TILES.chunked(2)
        items(studioRows.size, key = { "studio_row_$it" }) { rowIdx ->
            val pair = studioRows[rowIdx]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { tile ->
                    DiscoverStudioGlassTile(
                        spec = tile, covers = coverMap[tile.id].orEmpty(),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenCollection(tile) }
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DiscoverEditorialHeroCard(
    spec: DiscoverCollectionSpec,
    covers: List<String> = emptyList(),
    currentIndex: Int,
    totalCount: Int,
    onSelectIndicator: (Int) -> Unit,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "editorialScale"
    )
    val context = LocalContext.current
    val primaryCover = covers.firstOrNull()
    val secondaryCovers = covers.drop(1).take(2)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(LocalSolisV2Theme.current.heroRadius))
            .background(
                Brush.linearGradient(
                    listOf(
                        spec.accent.copy(alpha = 0.24f),
                        Color(0xFF12182D).copy(alpha = 0.94f),
                        Color(0xFF0B0F1C)
                    )
                )
            )
            .border(
                width = LocalSolisV2Theme.current.activeBorderWidth,
                brush = Brush.linearGradient(
                    listOf(
                        spec.accent.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.14f)
                    )
                ),
                shape = RoundedCornerShape(LocalSolisV2Theme.current.heroRadius)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
                ) {
        if (!primaryCover.isNullOrBlank()) {
            AsyncImage(
                model = buildHighResImageRequest(context, primaryCover, isHero = true),
                contentDescription = spec.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF0B0F1C).copy(alpha = 0.94f),
                                Color(0xFF12182D).copy(alpha = 0.78f),
                                spec.accent.copy(alpha = 0.25f)
                            )
                        )
                    )
            )
        }
        if (secondaryCovers.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp)
                    .size(width = 96.dp, height = 84.dp)
            ) {
                secondaryCovers.getOrNull(1)?.let { cover ->
                    AsyncImage(
                        model = buildHighResImageRequest(context, cover, isHero = false),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(width = 50.dp, height = 72.dp)
                            .rotate(12f)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    )
                }
                secondaryCovers.getOrNull(0)?.let { cover ->
                    AsyncImage(
                        model = buildHighResImageRequest(context, cover, isHero = false),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 6.dp, start = 14.dp)
                            .size(width = 52.dp, height = 76.dp)
                            .rotate(-8f)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                    )
                }
            }
        }
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(spec.accent.copy(alpha = 0.18f))
                    .border(0.7.dp, spec.accent.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = spec.badge,
                    color = spec.accent,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = spec.title,
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = spec.subtitle,
                        color = Color.White.copy(alpha = 0.66f),
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(totalCount) { idx ->
                            val active = idx == currentIndex
                            val w by animateDpAsState(
                                targetValue = if (active) 24.dp else 6.dp,
                                animationSpec = spring(dampingRatio = 0.7f),
                                label = "heroDotW"
                            )
                            val c by animateColorAsState(
                                targetValue = if (active) spec.accent else Color.White.copy(alpha = 0.28f),
                                label = "heroDotC"
                            )
                            Box(
                                modifier = Modifier
                                    .height(5.dp)
                                    .width(w)
                                    .clip(CircleShape)
                                    .background(c)
                                    .clickable { onSelectIndicator(idx) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(spec.accent)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "进入影单",
                        tint = LocalSolisV2Theme.current.bgBase,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverRankingBentoCard(
    card: DiscoverRankingCardSpec,
    covers: List<String> = emptyList(),
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "bentoScale"
    )
    val accent = card.spec.accent
    val context = LocalContext.current
    val primaryCover = covers.firstOrNull()
    val secondaryCovers = covers.drop(1).take(2)

    Box(
        modifier = modifier
            .height(148.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(LocalSolisV2Theme.current.cardRadius))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.22f),
                        Color(0xFF101522).copy(alpha = 0.92f)
                    )
                )
            )
            .border(
                width = LocalSolisV2Theme.current.activeBorderWidth,
                brush = Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.50f),
                        accent.copy(alpha = 0.14f)
                    )
                ),
                shape = RoundedCornerShape(LocalSolisV2Theme.current.cardRadius)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
                ) {
        if (!primaryCover.isNullOrBlank()) {
            AsyncImage(
                model = buildHighResImageRequest(context, primaryCover, isHero = false),
                contentDescription = card.spec.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                accent.copy(alpha = 0.22f),
                                Color(0xFF101522).copy(alpha = 0.80f),
                                Color(0xFF0A0D16).copy(alpha = 0.96f)
                            )
                        )
                    )
            )
        }
        if (secondaryCovers.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .size(width = 68.dp, height = 64.dp)
            ) {
                secondaryCovers.getOrNull(1)?.let { cover ->
                    AsyncImage(
                        model = buildHighResImageRequest(context, cover, isHero = false),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(width = 38.dp, height = 54.dp)
                            .rotate(14f)
                            .clip(RoundedCornerShape(6.dp))
                            .border(0.8.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                    )
                }
                secondaryCovers.getOrNull(0)?.let { cover ->
                    AsyncImage(
                        model = buildHighResImageRequest(context, cover, isHero = false),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 4.dp, start = 6.dp)
                            .size(width = 40.dp, height = 56.dp)
                            .rotate(-9f)
                            .clip(RoundedCornerShape(6.dp))
                            .border(0.8.dp, Color.White.copy(alpha = 0.50f), RoundedCornerShape(6.dp))
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.20f))
                    .border(0.8.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = card.icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = card.spec.title,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = card.spec.subtitle,
                    color = Color.White.copy(alpha = 0.58f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DiscoverStudioGlassTile(
    covers: List<String> = emptyList(),
    spec: DiscoverCollectionSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "studioScale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(LocalSolisV2Theme.current.cardRadius))
            .background(
                Brush.linearGradient(
                    listOf(
                        spec.accent.copy(alpha = 0.12f),
                        Color(0xFF101522).copy(alpha = 0.88f)
                    )
                )
            )
            .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(LocalSolisV2Theme.current.cardRadius))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .height(84.dp)
    ) {
        val ctx = LocalContext.current
        val bgCover = covers.firstOrNull().orEmpty()
        if (bgCover.isNotBlank()) {
            val bgReq = remember(bgCover) { buildHighResImageRequest(ctx, bgCover, isHero = false) }
            AsyncImage(
                model = bgReq,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 0.42f }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xFF0B101D).copy(alpha = 0.90f),
                            0.55f to Color(0xFF0E1525).copy(alpha = 0.72f),
                            1.0f to spec.accent.copy(alpha = 0.28f)
                        )
                    )
            )
        }
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(spec.accent)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = spec.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec.subtitle,
                    color = Color.White.copy(alpha = 0.52f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val miniCover = covers.getOrNull(1) ?: bgCover
            if (miniCover.isNotBlank()) {
                val miniReq = remember(miniCover) { buildHighResImageRequest(ctx, miniCover, isHero = false) }
                AsyncImage(
                    model = miniReq,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(42.dp)
                        .height(58.dp)
                        .graphicsLayer { rotationZ = 6f }
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.8.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(8.dp))
                )
            }
        }
    }
}

@Composable
private fun DiscoverCollectionPosterPage(
    spec: DiscoverCollectionSpec,
    onBack: () -> Unit,
    onSelectPosterTitle: (String) -> Unit
) {
    val context = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    val gridState = rememberLazyGridState()
    var posters by remember(spec.id) { mutableStateOf<List<DoubanPosterItem>>(emptyList()) }
    var loading by remember(spec.id) { mutableStateOf(true) }
    var loadingMore by remember(spec.id) { mutableStateOf(false) }
    var hasMore by remember(spec.id) { mutableStateOf(true) }
    var pageStart by remember(spec.id) { mutableIntStateOf(0) }
    var reloadNonce by remember(spec.id) { mutableIntStateOf(0) }

    LaunchedEffect(spec.id, reloadNonce) {
        loading = true
        loadingMore = false
        hasMore = true
        pageStart = 0
        val firstPage = DiscoverDoubanFetcher.fetch(spec.doubanType, spec.doubanTag, spec.fallbackTag, limit = 24, pageStart = 0)
        posters = firstPage
        hasMore = firstPage.size >= 24
        loading = false
    }

    LaunchedEffect(spec.id, reloadNonce, gridState) {
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 6
        }.collect { nearEnd ->
            if (nearEnd && !loading && !loadingMore && hasMore) {
                loadingMore = true
                val nextStart = pageStart + 24
                val more = DiscoverDoubanFetcher.fetch(spec.doubanType, spec.doubanTag, spec.fallbackTag, limit = 24, pageStart = nextStart)
                if (more.isEmpty()) {
                    hasMore = false
                } else {
                    pageStart = nextStart
                    val existingIds = posters.map { it.id }.toHashSet()
                    val uniqueMore = more.filter { existingIds.add(it.id) }
                    if (uniqueMore.isEmpty()) {
                        hasMore = false
                    } else {
                        posters = posters + uniqueMore
                        hasMore = more.size >= 24
                    }
                }
                loadingMore = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        spec.accent.copy(alpha = 0.16f),
                        LocalSolisV2Theme.current.bgBase,
                        LocalSolisV2Theme.current.bgBase
                    )
                )
            )
            .statusBarsPadding()
    ) {
        // 顶部液态玻璃返回头
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.ArrowBack,
                        contentDescription = "返回发现",
                        tint = v2Theme.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = spec.title,
                        color = v2Theme.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${spec.subtitle} · 点击海报一键全网搜源",
                        color = v2Theme.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .clickable { reloadNonce++ },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "刷新",
                    tint = v2Theme.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (loading) {
            CinemaShimmerPosterGrid(columns = 3, rows = 4, modifier = Modifier.padding(top = 8.dp))
        } else if (posters.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "影单加载失败，请检查网络后重试",
                        color = LocalSolisV2Theme.current.textSecondary,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(spec.accent.copy(alpha = 0.25f))
                            .border(1.dp, spec.accent, CircleShape)
                            .clickable { reloadNonce++ }
                            .padding(horizontal = 18.dp, vertical = 9.dp)
                    ) {
                        Text("重新加载", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(posters, key = { _, it -> it.id }) { idx, item ->
                    Column(
                        modifier = Modifier
                            .solisPosterEntrance(index = idx, columns = 3, triggerKey = "${spec.id}_$reloadNonce")
                            .clickable { onSelectPosterTitle(item.title) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF131929))
                                .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                        ) {
                            AsyncImage(
                                model = buildHighResImageRequest(context, item.cover, isHero = false),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (item.rate.isNotBlank() && item.rate != "0.0") {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(5.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(LocalSolisV2Theme.current.bgBase.copy(alpha = 0.78f))
                                        .border(0.6.dp, Color(0xFFFBBF24).copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFBBF24),
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Text(
                                        text = item.rate,
                                        color = Color(0xFFFDE68A),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = item.title,
                            color = v2Theme.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (loadingMore) {
                    item(span = { GridItemSpan(3) }, key = "loading_more_footer") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                color = spec.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "正在加载更多...",
                                color = v2Theme.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
