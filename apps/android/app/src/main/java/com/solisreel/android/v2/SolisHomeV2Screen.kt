package com.solisreel.android.v2

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width; import androidx.compose.foundation.layout.widthIn; import androidx.compose.foundation.lazy.rememberLazyListState; import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.solisreel.android.LocalHistoryItem
import com.solisreel.android.PlayerPrefs
import com.solisreel.android.PlayerSession
import com.solisreel.android.VodDetail
import com.solisreel.android.VodEpisode
import com.solisreel.android.VodItem
import com.solisreel.android.VodRoute
import com.solisreel.android.VodSource
import com.solisreel.android.buildPosterRequest
import com.solisreel.android.core.SolisNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import coil.request.ImageRequest
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.absoluteValue

fun isExcludedFromHeroCarousel(title: String, remarks: String = "", categoryName: String = ""): Boolean {
    val cat = categoryName.trim().lowercase()
    val t = title.trim().lowercase()
    val r = remarks.trim().lowercase()
    val catBlocked = listOf(
        "综艺", "音乐", "演唱会", "歌会", "mv", "ktv", "听书", "相声", "小品", "脱口秀", "晚会", "戏曲", "广场舞",
        "原声", "歌曲", "专辑", "音频", "广播剧", "有声", "无损"
        )    
        if (cat.isNotBlank() && catBlocked.any { cat.contains(it) }) return true
    val text = "$t $r"
    val exactKeywords = listOf(
        "综艺", "真人秀", "脱口秀", "晚会", "春晚", "跨年", "盛典", "颁奖礼", "选秀",
        "演唱会", "歌会", "歌友会", "音乐节", "音乐会", "演奏会", "交响乐", "纯音乐", "轻音乐", "钢琴曲",
        "音乐", "原声带", "影视原声", "原声大碟", "原声专辑", "原声碟", "配乐", "专辑", "大碟", "精选集", "金曲",
        "歌曲", "单曲", "歌单", "主题曲", "片尾曲", "片头曲", "插曲", "推广曲", "概念曲", "翻唱", "伴奏",
        "说唱", "摇滚", "民谣", "电音", "舞曲", "儿歌", "白噪音", "助眠", "无损", "高音质", "母带",
        "听书", "有声书", "广播剧", "音频", "电台", "播客", "相声", "小品", "戏曲", "京剧", "越剧", "黄梅戏", "评书", "广场舞",
        "团综", "恋综", "音综", "公演", "直拍", "先导片", "纯享版"
    )
    if (exactKeywords.any { text.contains(it) }) return true
    if (Regex("""(?<![a-z0-9])(mv|mtv|ktv|dj|hifi|flac|ost|bgm|soundtrack|album|mp3|wav|ape|dsd|aac|lossless|concert|remix|asmr)(?![a-z0-9])""", RegexOption.IGNORE_CASE).containsMatchIn(text)) return true
    if (Regex("""(更新至|第|共|全)\s*\d{1,8}\s*期|\b20[12]\d{5}\s*期""").containsMatchIn(r)) return true
    return false
}

private val heroSeedCache = ConcurrentHashMap<String, Int>()

internal fun extractHeroSeedArgb(bitmap: Bitmap): Int? {
    return runCatching {
        val safeBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else bitmap
        if (safeBmp == null) return@runCatching null
        val scaled = Bitmap.createScaledBitmap(safeBmp, 24, 24, true)
        if (safeBmp !== bitmap) safeBmp.recycle()
        val pixels = IntArray(24 * 24)
        scaled.getPixels(pixels, 0, 24, 0, 0, 24, 24)
        if (scaled !== safeBmp) scaled.recycle()
        val bucketWeights = FloatArray(36)
        val bucketR = FloatArray(36)
        val bucketG = FloatArray(36)
        val bucketB = FloatArray(36)
        val hsv = FloatArray(3)
        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 180) continue
            android.graphics.Color.colorToHSV(px, hsv)
            val sat = hsv[1]
            val bri = hsv[2]
            if (sat < 0.14f || bri < 0.12f || bri > 0.96f) continue
            val bucket = ((hsv[0] / 10f).toInt()).coerceIn(0, 35)
            val weight = sat * (0.4f + bri * 0.6f)
            bucketWeights[bucket] += weight
            bucketR[bucket] += ((px shr 16) and 0xFF) * weight
            bucketG[bucket] += ((px shr 8) and 0xFF) * weight
            bucketB[bucket] += (px and 0xFF) * weight
        }
        var bestBucket = -1
        var bestWeight = 0f
        for (i in 0 until 36) {
            if (bucketWeights[i] > bestWeight) {
                bestWeight = bucketWeights[i]
                bestBucket = i
            }
        }
        if (bestBucket < 0 || bestWeight <= 0f) return@runCatching null
        val r = (bucketR[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        val g = (bucketG[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        val b = (bucketB[bestBucket] / bestWeight).toInt().coerceIn(0, 255)
        android.graphics.Color.rgb(r, g, b)
    }.getOrNull()
}

internal fun heroSurfaceFromSeed(seedArgb: Int, isLight: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(seedArgb, hsv)
    hsv[1] = hsv[1].coerceAtMost(0.24f)
    hsv[2] = if (isLight) 0.95f else 0.20f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun cleanHeroDisplayTitle(raw: String): String {
    return raw
        .replace(Regex("[（(\\[【](真彩|臻彩|杜比视界|4K|60HZ|HDR|高码|SDR|蓝光|原盘)[^）)\\]】]*[）)\\]】]"), "")
        .replace(Regex("\\s*(真彩|臻彩|杜比视界|4K|60HZ|高码|HDR|SDR)\\s*"), " ")
        .trim()
        .ifBlank { raw.trim() }
}

internal data class HomeCategoryV2(
    val id: String,
    val name: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SolisHomeV2Screen(
    posterColumns: Int,
    onPlayVod: (PlayerSession) -> Unit,
    onNavigateToSearch: (String) -> Unit,
    onOpenDetail: (VodDetail) -> Unit,
    onDetailLoadingChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    remember(context) { SolisMediaEnricher.init(context); true }
    val v2Theme = LocalSolisV2Theme.current
    val scope = rememberCoroutineScope()

    var sources by remember { mutableStateOf<List<VodSource>>(emptyList()) }
    var activeSource by remember { mutableStateOf<VodSource?>(null) }
    var categories by remember { mutableStateOf<List<HomeCategoryV2>>(emptyList()) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<VodItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var currentPage by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableIntStateOf(0) }
var lastRefreshNonce by remember { mutableIntStateOf(0) }
    val historyItems = remember(refreshNonce) {
        runCatching { PlayerPrefs.listWatchHistory(context).take(10) }.getOrDefault(emptyList())
    }

    val heroMetaCache = remember { mutableStateMapOf<String, EnrichedMediaMeta>() }
    var heroAmbientSeed by remember { mutableStateOf<Int?>(null) }
    val targetDynamicBg = if (v2Theme.isLight) {
        v2Theme.bgBase
    } else {
        heroAmbientSeed?.let {
            lerp(v2Theme.bgBase, heroSurfaceFromSeed(it, false), 0.26f)
        } ?: v2Theme.bgBase
    }
    val dynamicPageBg by animateColorAsState(
        targetValue = targetDynamicBg,
        animationSpec = tween(550),
        label = "dynamicPageBg"
    )
    LaunchedEffect(Unit) {
        SolisMediaEnricher.loadTmdbConfig(context)
    }

    // 1. 加载片源列表
    LaunchedEffect(refreshNonce) {
        val loaded = withContext(Dispatchers.IO) { fetchVodSourcesV2() }
        sources = loaded
        val savedKey = PlayerPrefs.getLastSourceKey(context)
        val picked = loaded.firstOrNull { it.key == savedKey } ?: loaded.firstOrNull()
        if (activeSource == null || loaded.none { it.key == activeSource?.key }) {
            activeSource = picked
        }
        if (loaded.isEmpty()) {
            isLoading = false
            errorMsg = "暂无可用片源，请在「我的 -> 片源与订阅」中导入订阅"
        }
    }

    // 2. 加载当前片源的首页或分类内容
    LaunchedEffect(activeSource?.key, selectedCategoryId, refreshNonce) {
        val src = activeSource ?: return@LaunchedEffect
        val forceRefresh = refreshNonce != lastRefreshNonce
        lastRefreshNonce = refreshNonce
        val cachedCat = if (!forceRefresh && selectedCategoryId != null) getCachedCategoryPage1V2(src.key, selectedCategoryId!!) else null
        val cachedHome = if (!forceRefresh && selectedCategoryId == null) getCachedHomeBundleV2(src.key) else null
        if (cachedHome != null) {
            if (cachedHome.first.isNotEmpty()) categories = cachedHome.first
            items = cachedHome.second
            errorMsg = cachedHome.third
            currentPage = 1
            hasMore = cachedHome.second.size >= 8
            isLoading = false
            return@LaunchedEffect
        }
        if (cachedCat != null) {
            items = cachedCat
            errorMsg = null
            currentPage = 1
            hasMore = cachedCat.size >= 8
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        items = emptyList()
        errorMsg = null
        currentPage = 1
        hasMore = true
        PlayerPrefs.setLastSourceKey(context, src.key)

        val result = withContext(Dispatchers.IO) {
            if (selectedCategoryId == null) {
                fetchHomeBundleV2(src, forceRefresh)
            } else {
                val catItems = fetchCategoryPageV2(src, selectedCategoryId!!, 1, forceRefresh)
                Triple(categories, catItems, if (catItems.isEmpty()) "该分类暂无内容" else null)
            }
        }
        if (selectedCategoryId == null && result.first.isNotEmpty()) {
            categories = result.first
        }
        items = result.second
        errorMsg = result.third
        hasMore = result.second.size >= 8
        isLoading = false
    }

    val trailerBlockRegex = remember {
        Regex("(预告|先导|花絮|特辑|彩蛋|幕后|抢先看|片段|解说|\\bPV\\b|\\bTrailer\\b|\\bTeaser\\b)", RegexOption.IGNORE_CASE)
    }
    val activeCategoryName = categories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty()
    val heroItems = remember(items, activeSource?.key, selectedCategoryId, activeCategoryName, refreshNonce) {
        val isExplicitVarietyOrMusicCat = activeCategoryName.isNotBlank() &&
            isExcludedFromHeroCarousel("", "", activeCategoryName)
        val eligible = if (isExplicitVarietyOrMusicCat) {
            items.filterNot { trailerBlockRegex.containsMatchIn("${it.title} ${it.remarks} ${it.vodTag}") }
        } else {
            items.filterNot {
                isExcludedFromHeroCarousel(it.title, it.remarks, activeCategoryName) ||
                    trailerBlockRegex.containsMatchIn("${it.title} ${it.remarks} ${it.vodTag}")
            }
        }
        val withPoster = eligible.filter { it.poster.isNotBlank() }
        val tailPool = if (withPoster.size > 16) withPoster.drop(6) else withPoster
        tailPool.shuffled().take(10).ifEmpty { eligible.shuffled().take(10) }
    }

    // 预加载 Hero 豆瓣高清海报与背景（并发分批极速增强）
    LaunchedEffect(heroItems) {
        val targets = heroItems.take(10).filter { vod -> !heroMetaCache.containsKey(vod.title) && (SolisMediaEnricher.hasTmdbConfig() || vod.poster.isBlank() || (!vod.poster.contains("doubanio.com") && !vod.poster.contains("tmdb.org") && !vod.poster.contains("hdslb.com"))) }
        targets.chunked(4).forEach { batch ->
            val results = withContext(Dispatchers.IO) {
                coroutineScope {
                    batch.map { vod ->
                        async { vod.title to runCatching { SolisMediaEnricher.enrichPosterFast(vod.title, preferAnime = (Regex("""(\d+)\s*集""").find(vod.remarks)?.groupValues?.get(1)?.toIntOrNull()?.let { it > 45 } == true || categories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty().let { it.contains("动漫") || it.contains("番剧") || it.contains("动画") })) }.getOrNull() }
                    }.awaitAll()
                }
            }
            results.forEach { (title, meta) ->
                if (meta != null && !heroMetaCache.containsKey(title)) {
                    heroMetaCache[title] = meta
                        if (meta.logoUrl.isNotBlank()) { coil.Coil.imageLoader(context).enqueue(ImageRequest.Builder(context).data(meta.logoUrl).build()) }
                }
            }
        }
      
    }

    // 已移除切分类时对前 80 部影片批量请求豆瓣的逻辑，避免触发豆瓣限流

    fun openVodDetail(vod: VodItem) {
        scope.launch {
            onDetailLoadingChange(true)
            val detail = withContext(Dispatchers.IO) { fetchVodDetailV2(vod) }
            onDetailLoadingChange(false)
            if (detail != null) {
                onOpenDetail(detail)
            } else {
                onOpenDetail(VodDetail(id = vod.id, title = vod.title, poster = vod.poster, description = "", sourceKey = vod.sourceKey, routes = emptyList()))
            }
        }
    }

    fun loadMoreCategory() {
        val src = activeSource ?: return
        val catId = selectedCategoryId ?: return
        if (isLoadingMore || !hasMore) return
        scope.launch {
            isLoadingMore = true
            val nextPage = currentPage + 1
            val more = withContext(Dispatchers.IO) { fetchCategoryPageV2(src, catId, nextPage) }
            if (more.isNotEmpty()) {
                val existingIds = items.map { it.id }.toSet()
                val appended = more.filter { it.id !in existingIds }
                if (appended.isNotEmpty()) {
                    items = items + appended
                    currentPage = nextPage
                } else {
                    hasMore = false
                }
            } else {
                hasMore = false
            }
            isLoadingMore = false
        }
    }

    val homeLayoutVersion = SolisHomeLayoutState.version
    val immersiveHomeEnabled = remember(homeLayoutVersion) { PlayerPrefs.isImmersiveHomeEnabled(context) }
    val isShortDramaFeed = remember(activeSource?.name, selectedCategoryId, categories) {
        val shortRe = Regex("""(短剧|红果|微剧|河马剧场|点众)""")
        shortRe.containsMatchIn(activeSource?.name.orEmpty()) ||
            shortRe.containsMatchIn(categories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty())
    }
    val cols = posterColumns.coerceIn(2, 4)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        PullToRefreshBox(
            isRefreshing = isLoading && items.isNotEmpty(),
            onRefresh = { refreshNonce++ },
            modifier = Modifier.fillMaxSize()
        ) {
        val listState = rememberLazyListState(); LaunchedEffect(listState, selectedCategoryId, hasMore, isLoading, isLoadingMore) { snapshotFlow { val info = listState.layoutInfo; val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0; info.totalItemsCount > 0 && last >= info.totalItemsCount - 3 }.collect { shouldLoad -> if (shouldLoad && selectedCategoryId != null && hasMore && !isLoading && !isLoadingMore) loadMoreCategory() } }; LazyColumn(state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp)
        ) {
            // 1. 沉浸式可手动左右滑动 Hero 轮播画廊
            item(key = "hero_section") {
                if (immersiveHomeEnabled) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (heroItems.isNotEmpty()) {
                        SwipeableCinemaHeroCarousel(
                            heroItems = heroItems,
                            metaCache = heroMetaCache,
                            dynamicBg = dynamicPageBg,
                            onAmbientSeed = { heroAmbientSeed = it }, preferAnime = categories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty().let { it.contains("动漫") || it.contains("番剧") || it.contains("动画") },
                            onPlay = { openVodDetail(it) },
                            onDetail = { openVodDetail(it) }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(v2Theme.bgElevated, v2Theme.bgBase)
                                    )
                                ),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (isLoading) {
                                CinemaShimmerBox(modifier = Modifier.fillMaxWidth().height(420.dp), cornerRadius = 0.dp)
                            }
                        }
                    }

                    // 顶部悬浮流光胶囊栏
                    FloatingTopSourceBar(
                        sourceName = activeSource?.name ?: "选择片源",
                        sourceCount = sources.size,
                        onOpenSourcePicker = { showSourceSheet = true },
                        onRefresh = { refreshNonce++ },
                        onSearch = { onNavigateToSearch("") },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .statusBarsPadding()
                            .padding(top = 10.dp, start = 16.dp, end = 165.dp)
                    )
                }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 10.dp, bottom = 10.dp, start = 16.dp, end = 165.dp)
                    ) {
                        FloatingTopSourceBar(
                            sourceName = activeSource?.name ?: "选择片源",
                            sourceCount = sources.size,
                            onOpenSourcePicker = { showSourceSheet = true },
                            onRefresh = { refreshNonce++ },
                            onSearch = { onNavigateToSearch("") }
                        )
                    }
                }
            }

      

            // 3. 继续观看（仅在推荐首页且有观看记录时展示）
            if (selectedCategoryId == null && historyItems.isNotEmpty()) {
                item(key = "continue_watching") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "继续观看",
                                color = v2Theme.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(historyItems, key = { "${it.sourceKey}_${it.vodId}_${it.watchedAt}" }) { hist ->
                                ContinueWatchingGlassCard(
                                    item = hist,
                                    onClick = {
                                        openVodDetail(
                                            VodItem(
                                                id = hist.vodId,
                                                title = hist.title,
                                                poster = hist.poster,
                                                remarks = hist.episodeName,
                                                sourceKey = hist.sourceKey,
                                                sourceName = activeSource?.name.orEmpty()
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. 动态流光分类胶囊栏
            if (categories.isNotEmpty()) {
                item(key = "category_pills") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 8.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "cat_all") {
                            DynamicLiquidCapsule(
                                label = "推荐",
                                selected = selectedCategoryId == null,
                                onClick = { selectedCategoryId = null }
                            )
                        }
                        items(categories, key = { it.id }) { cat ->
                            DynamicLiquidCapsule(
                                label = cat.name,
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id }
                            )
                        }
                    }
                }
            }

                        // 4. 列表区标题
            item(key = "grid_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val sectionTitle = categories.firstOrNull { it.id == selectedCategoryId }?.name ?: "精选片库"
                    Text(
                        text = sectionTitle,
                        color = v2Theme.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (items.isNotEmpty()) {
                        Text(
                            text = "${items.size} 部影片",
                            color = v2Theme.textTertiary,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // 5. 加载 / 错误 / 海报网格
            if (isLoading && items.isEmpty()) {
                item(key = "loading_state") {
                    CinemaShimmerPosterGrid(columns = cols, rows = 3, modifier = Modifier.padding(top = 8.dp))
                }
            } else if (items.isEmpty()) {
                item(key = "empty_state") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = errorMsg ?: "当前片源暂无数据",
                                color = LocalSolisV2Theme.current.textSecondary,
                                fontSize = 14.sp
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DynamicLiquidCapsule(
                                    label = "切换片源",
                                    selected = true,
                                    onClick = { showSourceSheet = true }
                                )
                                DynamicLiquidCapsule(
                                    label = "重新加载",
                                    selected = false,
                                    onClick = { refreshNonce++ }
                                )
                            }
                        }
                    }
                }
            } else {
                val rows = items.chunked(cols)
                items(rows.size, key = { idx -> "row_$idx" }) { rowIdx ->
                    val rowItems = rows[rowIdx]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEachIndexed { colIdx, vod ->
                        val itemIndex = rowIdx * cols + colIdx
                            CinemaPosterCardV2(
                                item = vod,
                                hdPosterOverride = heroMetaCache[vod.title]?.posterUrl, preferAnime = !isShortDramaFeed && (categories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty().let { it.contains("动漫") || it.contains("番剧") || it.contains("动画") } || Regex("""(\d+)\s*集""").find(vod.remarks)?.groupValues?.get(1)?.toIntOrNull()?.let { it > 45 } == true || vod.title.contains("动画") || vod.title.contains("动漫")),
                                modifier = Modifier.weight(1f).solisPosterEntrance(index = itemIndex, columns = cols, triggerKey = "${activeSource?.key}_${selectedCategoryId}_$refreshNonce"),
                                onClick = { openVodDetail(vod) }
                            )
                        }
                        repeat(cols - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                if (selectedCategoryId != null) { item(key = "load_more") { Box(modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) { if (isLoadingMore) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { CircularProgressIndicator(color = v2Theme.accentPrimary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp)); Text(text = "正在加载下一页...", color = v2Theme.textSecondary, fontSize = 12.sp) } } else if (!hasMore && items.isNotEmpty()) { Text(text = "— 已加载全部影片 —", color = v2Theme.textTertiary, fontSize = 12.sp) } } } }
            }
        }
        }

        // 全新液态玻璃片源切换抽屉（告别土气平灰条）
        if (showSourceSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showSourceSheet = false },
                sheetState = sheetState,
                containerColor = v2Theme.bgBase.copy(alpha = if (v2Theme.isLight) 0.96f else 0.94f),
                contentColor = v2Theme.textPrimary,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(top = 12.dp, bottom = 6.dp)
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        v2Theme.accentPrimary.copy(alpha = 0.45f),
                                        v2Theme.accentSecondary.copy(alpha = 0.72f), v2Theme.accentPrimary.copy(alpha = 0.45f)
                                    )
                                )
                            )
                    )
                }
            ) {
                SolisSourceDrawerV2(
                    sources = sources,
                    activeSource = activeSource,
                    onSelect = { chosen ->
                        activeSource = chosen
                        PlayerPrefs.setLastSourceKey(context, chosen.key)
                        selectedCategoryId = null
                            categories = emptyList()
                            items = emptyList()
                            isLoading = true
                            android.widget.Toast.makeText(context, "已切换：${chosen.name}", android.widget.Toast.LENGTH_SHORT).show()
                        showSourceSheet = false
                    },
                    onDismiss = { showSourceSheet = false },
                    onReordered = { sources = it }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SwipeableCinemaHeroCarousel(
    heroItems: List<VodItem>,
    metaCache: Map<String, EnrichedMediaMeta>,
    dynamicBg: Color,
    onAmbientSeed: (Int?) -> Unit,
    onPlay: (VodItem) -> Unit,
    onDetail: (VodItem) -> Unit, preferAnime: Boolean = false
) {
    val context = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { heroItems.size })
    LaunchedEffect(pagerState.currentPage, heroItems, metaCache.size) {
        val currentVod = heroItems.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
        val currentMeta = metaCache[currentVod.title]
        val currentUrl = currentMeta?.posterUrl?.takeIf { it.isNotBlank() }
            ?: currentVod.poster.takeIf { it.isNotBlank() }
            ?: currentMeta?.backdropUrl.orEmpty()
        heroSeedCache[currentUrl]?.let { onAmbientSeed(it) }
    }

    // 自动轮播，手指滑动时自动暂停
    LaunchedEffect(heroItems.size, pagerState.isScrollInProgress) {
        if (heroItems.size <= 1 || pagerState.isScrollInProgress) return@LaunchedEffect
        while (true) {
            delay(6200L)
            if (!pagerState.isScrollInProgress && heroItems.size > 1) {
                val next = (pagerState.currentPage + 1) % heroItems.size
                pagerState.animateScrollToPage(
                    page = next,
                    animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(v2Theme.heroHeightDp.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val vod = heroItems[page]
            val meta = metaCache[vod.title]
           val wpVer = SolisMediaEnricher.workingPosterVersion.intValue; val workingCached = remember(vod.title, wpVer) { SolisMediaEnricher.lookupWorkingPoster(vod.title)?.takeIf { it.isNotBlank() } }; var heroHealedPoster by remember(vod.title) { mutableStateOf<String?>(null) }; var needsHdUpgrade by remember(vod.title, vod.poster) { mutableStateOf(false) }; val heroCandidates = remember(vod.title, vod.poster, meta?.posterUrl, meta?.backdropUrl, workingCached, heroHealedPoster) { val re = Regex("""https?://img[1239]\.doubanio\.com""", RegexOption.IGNORE_CASE); val szRe = Regex("""/(l|l_ratio_poster|s_ratio_poster|m_ratio_poster)/""", RegexOption.IGNORE_CASE); val verified = listOfNotNull(heroHealedPoster, workingCached).filter { it.isNotBlank() }.distinct(); val addWithDouban = fun(list: MutableList<String>, sources: List<String>) { sources.forEach { list.add(it) }; val d = sources.filter { it.contains("doubanio.com", ignoreCase = true) }; d.forEach { u -> list.add(u.replace(re, "https://img3.doubanio.com")); list.add(u.replace(re, "https://img1.doubanio.com")); list.add(u.replace(re, "https://img2.doubanio.com")); list.add(u.replace(re, "https://img9.doubanio.com")) }; d.forEach { u -> if (u.contains("/l/", ignoreCase = true) || u.contains("/l_ratio_poster/", ignoreCase = true) || u.contains("view/photo/", ignoreCase = true)) { val l = u.replace(szRe, "/l/"); if (l != u) { list.add(l.replace(re, "https://img3.doubanio.com")); list.add(l.replace(re, "https://img1.doubanio.com")) } } }; d.forEach { u -> if (u.contains("/l/", ignoreCase = true) || u.contains("/l_ratio_poster/", ignoreCase = true) || u.contains("view/photo/", ignoreCase = true)) { val m = u.replace(szRe, "/m_ratio_poster/"); if (m != u) { list.add(m.replace(re, "https://img3.doubanio.com")); list.add(m.replace(re, "https://img1.doubanio.com")) } } } }; buildList { addWithDouban(this, verified); if (vod.poster.isNotBlank() && !isPlaceholderPoster(vod.poster)) addWithDouban(this, listOf(vod.poster)); meta?.posterUrl?.takeIf { it.isNotBlank() }?.let { add(it) }; meta?.backdropUrl?.takeIf { it.isNotBlank() }?.let { add(it) }; if (vod.poster.isNotBlank() && isPlaceholderPoster(vod.poster)) add(vod.poster) }.distinct() }
            var heroCandidateIdx by remember(vod.title, vod.poster, meta?.posterUrl, meta?.backdropUrl, workingCached, heroHealedPoster) { mutableIntStateOf(0) }
            val heroPreferAnime = preferAnime || Regex("""(\d+)\s*集""").find(vod.remarks)?.groupValues?.get(1)?.toIntOrNull()?.let { it > 45 } == true || vod.title.contains("动画") || vod.title.contains("动漫"); val imageUrl = heroCandidates.getOrNull(heroCandidateIdx).orEmpty(); val heroLoadFailed = heroCandidateIdx >= heroCandidates.size; LaunchedEffect(vod.title, heroLoadFailed, needsHdUpgrade, heroPreferAnime, workingCached, meta?.posterUrl) { if (heroHealedPoster == null && workingCached == null && vod.title.isNotBlank() && (vod.poster.isBlank() || isPlaceholderPoster(vod.poster) || !isOfficialPosterHost(vod.poster) || heroLoadFailed || needsHdUpgrade)) { val healed = withContext(Dispatchers.IO) { runCatching { SolisMediaEnricher.enrichPosterFast(vod.title, preferAnime = heroPreferAnime)?.posterUrl }.getOrNull()?.takeIf { it.isNotBlank() && it != imageUrl && it != vod.poster } }; if (healed != null) { heroHealedPoster = healed; heroCandidateIdx = 0 } } }
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1f + (pageOffset * 0.045f).coerceAtMost(0.06f)
                        scaleX = scale
                        scaleY = scale
                        alpha = (1f - pageOffset * 0.35f).coerceIn(0.6f, 1f)
                    }
                    .clickable { onDetail(vod) }
            ) {
                AsyncImage(
                    model = buildHighResImageRequest(context, imageUrl, isHero = true, skipUrlUpgrade = imageUrl.contains("/m_ratio_poster/", ignoreCase = true) || imageUrl.contains("/view/photo/l/", ignoreCase = true)),
                    contentDescription = vod.title,
                    onError = { if (heroCandidateIdx + 1 < heroCandidates.size) heroCandidateIdx += 1 },
                    contentScale = ContentScale.Crop,
                    onSuccess = { state ->
                        val cached = heroSeedCache[imageUrl]
                        if (cached != null) {
                            if (page == pagerState.currentPage) onAmbientSeed(cached)
                        } else {
                            val drawable = state.result.drawable
                            val bmp = (drawable as? BitmapDrawable)?.bitmap
                            if (bmp != null) { if (heroHealedPoster == null && (isLowResOrTextPlaceholderBitmap(bmp, 360, 480))) { needsHdUpgrade = true }; 
                                scope.launch {
                                    val seed = withContext(Dispatchers.Default) {
                                        extractHeroSeedArgb(bmp)
                                    }
                                    if (seed != null) {
                                        heroSeedCache[imageUrl] = seed
                                        if (page == pagerState.currentPage) {
                                            onAmbientSeed(seed)
                                        }
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.Black,
                                    0.58f to Color.Black,
                                    0.82f to Color.Black.copy(alpha = 0.42f),
                                    1.0f to Color.Transparent
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                )

                // 顶部暗角，衬托悬浮胶囊
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    v2Theme.bgBase.copy(alpha = if (v2Theme.isLight) 0.26f else 0.48f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // 底部 6 段平滑渐变遮罩无缝融进 dynamicPageBg
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.48f to Color.Black.copy(alpha = 0.34f),
                                0.82f to Color.Black.copy(alpha = 0.18f),
                                1.0f to Color.Transparent
                                
                            )
                        )
                )

                // 底部居中影院级排版（CatTV 风格）
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(start = 22.dp, end = 22.dp, bottom = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    var heroLogoUrl by remember(vod.title) { mutableStateOf(meta?.logoUrl?.trim().orEmpty()) }; LaunchedEffect(vod.title, meta?.logoUrl) { val fromMeta = meta?.logoUrl?.trim().orEmpty(); if (fromMeta.isNotBlank()) { heroLogoUrl = fromMeta } else if (meta == null && heroLogoUrl.isBlank() && vod.title.isNotBlank()) { val fetched = withContext(Dispatchers.IO) { runCatching { SolisMediaEnricher.fetchClearLogo(vod.title) }.getOrNull().orEmpty() }; if (fetched.isNotBlank()) heroLogoUrl = fetched } }; val logoUrl = heroLogoUrl; var logoLoadFailed by remember(logoUrl) { mutableStateOf(false) }; var logoLoaded by remember(logoUrl) { mutableStateOf(false) }
                    Box(contentAlignment = Alignment.Center) {
                    val showArtTitle = logoUrl.isBlank() || logoLoadFailed || !logoLoaded
                    if (logoUrl.isNotBlank() && !logoLoadFailed) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(logoUrl)
                                .crossfade(420)
                                .build(),
                            contentDescription = vod.title,
                            contentScale = ContentScale.Fit, onSuccess = { logoLoaded = true }, onError = { logoLoadFailed = true },
                            modifier = Modifier
                                .heightIn(max = 80.dp)
                                .widthIn(max = 280.dp)
                                .padding(bottom = 8.dp)
                                .graphicsLayer { alpha = if (logoLoaded) 1f else 0f }
                        )
                    }
                    if (showArtTitle) {
                        val displayTitle = cleanHeroDisplayTitle(vod.title)
                       val artFontSize = if (displayTitle.length > 9) 24.sp else 30.sp
Box(contentAlignment = Alignment.Center) {
    // 底层深色圆角描边轮廓（保证在纯白雪景或纯黑海报上都清晰锐利，绝不冲突）
    Text(
        text = displayTitle,
        style = TextStyle(
            color = Color(0xE0090D16),
            fontFamily = FontFamily.Serif,
            fontSize = artFontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.6.sp,
            drawStyle = Stroke(width = 6.5f, join = StrokeJoin.Round)
        ),
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
    // 顶层珍珠白→香槟金影院海报艺术渐变字
    Text(
        text = displayTitle,
        style = TextStyle(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White,
                    Color(0xFFFFF8E7),
                    Color(0xFFE2E8F0)
                )
            ),
            fontFamily = FontFamily.Serif,
            fontSize = artFontSize,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.6.sp,
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.82f),
                offset = Offset(0f, 4f),
                blurRadius = 14f
            )
        ),
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}
                    }

                    }

                    Spacer(Modifier.height(8.dp))

                    // 居中评分与画质徽章行
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        val tmdbRating = meta?.tmdbRating?.takeIf { it.isNotBlank() && it != "0.0" }
                        if (tmdbRating != null) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF01B4E4).copy(alpha = 0.22f),
                                border = BorderStroke(0.8.dp, Color(0xFF90CEA1).copy(alpha = 0.60f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "TMDB",
                                        color = Color(0xFF90CEA1),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = tmdbRating,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        val rating = meta?.rating?.takeIf { it.isNotBlank() && it != "0.0" }
                        if (rating != null) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF59E0B).copy(alpha = 0.22f),
                                border = BorderStroke(0.8.dp, Color(0xFFFBBF24).copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFBBF24),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = rating,
                                        color = Color(0xFFFDE68A),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (vod.remarks.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xB8090D16),
                                border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.24f))
                            ) {
                                Text(
                                    text = vod.remarks,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    val summaryText = meta?.summary?.trim().orEmpty()
                    if (summaryText.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = summaryText,
                            color = if (v2Theme.isLight) v2Theme.textSecondary else Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedHeroActionPill(
                            label = "立即观看",
                            icon = Icons.Rounded.PlayArrow,
                            primary = true,
                            onClick = { onPlay(vod) }
                        )
                        AnimatedHeroActionPill(
                            label = "详情",
                            icon = Icons.Rounded.Info,
                            primary = false,
                            onClick = { onDetail(vod) }
                        )
                    }

                    if (heroItems.size > 1) {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(heroItems.size) { idx ->
                                val isCurrent = pagerState.currentPage == idx
                                val dotWidth by animateDpAsState(
                                    targetValue = if (isCurrent) 22.dp else 6.dp,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                    label = "dotWidth"
                                )
                                val dotColor by animateColorAsState(
                                    targetValue = if (isCurrent) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.34f),
                                    animationSpec = tween(240),
                                    label = "dotColor"
                                )
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .width(dotWidth)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                        .clickable {
                                            scope.launch {
                                                pagerState.animateScrollToPage(idx)
                                            }
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedHeroActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "ctaScale"
    )
    val v2Theme = LocalSolisV2Theme.current; val infinite = rememberInfiniteTransition(label = "ctaShimmer")
    val shimmerX by infinite.animateFloat(
        initialValue = -120f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerX"
    )

    val bgBrush = if (primary) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF38BDF8), Color(0xFF6366F1)),
            start = Offset(shimmerX - 120f, 0f),
            end = Offset(shimmerX + 140f, 80f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.16f), if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.08f)
            )
        )
    }

    val borderColor = if (primary) {
        Color(0xFF7DD3FC).copy(alpha = 0.72f)
    } else {
        if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.24f)
    }

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bgBrush)
            .border(0.9.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = if (primary) 18.dp else 14.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (!primary && v2Theme.isLight) v2Theme.textPrimary else Color.White, modifier = Modifier.size(18.dp)); Text(text = label, color = if (!primary && v2Theme.isLight) v2Theme.textPrimary else Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun FloatingTopSourceBar(
    sourceName: String,
    sourceCount: Int,
    onOpenSourcePicker: () -> Unit,
    onRefresh: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "sourceCapsuleScale"
    )
    val v2Theme = LocalSolisV2Theme.current; val infinite = rememberInfiniteTransition(label = "sourceGlow")
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // 动态流光片源胶囊
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            if (v2Theme.isLight) Color.White.copy(alpha = 0.40f) else Color(0xFF0B1222).copy(alpha = 0.30f),
                            if (v2Theme.isLight) Color.White.copy(alpha = 0.26f) else Color(0xFF14223B).copy(alpha = 0.22f)
                        )
                    )
                )
                .border(
                    width = 0.9.dp,
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color(0xFF38BDF8).copy(alpha = 0.55f),
                            Color.White.copy(alpha = 0.22f),
                            Color(0xFFA78BFA).copy(alpha = 0.45f)
                        )
                    ),
                    shape = CircleShape
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onOpenSourcePicker
                )
                .height(38.dp).widthIn(min = 108.dp, max = 228.dp).padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF38BDF8).copy(alpha = glowAlpha))
                )
                Text(
                    text = sourceName,
                    color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false, modifier = Modifier.weight(1f, fill = false)
                )
                if (sourceCount > 0) {
                    Text(
                        text = "$sourceCount", maxLines = 1, softWrap = false,
                        color = if (v2Theme.isLight) v2Theme.accentPrimary else Color(0xFF7DD3FC),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF38BDF8).copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "切换片源",
                    tint = if (v2Theme.isLight) v2Theme.textPrimary else Color.White.copy(alpha = 0.82f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        
    }
}

@Composable
private fun GlassCircleAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current; val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "orbScale"
    )
    Box(
        modifier = Modifier
            .size(38.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(if (v2Theme.isLight) Color.White.copy(alpha = 0.40f) else Color(0xFF0B1222).copy(alpha = 0.30f))
            .border(0.85.dp, if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.22f), CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (v2Theme.isLight) v2Theme.textPrimary else Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun DynamicLiquidCapsule(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "pillScale"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) LocalSolisV2Theme.current.textPrimary else LocalSolisV2Theme.current.textSecondary,
        animationSpec = tween(200),
        label = "pillText"
    )
    val v2Theme = LocalSolisV2Theme.current; val pillShape = RoundedCornerShape(v2Theme.capsuleRadius); val borderBrush = if (selected) {
        Brush.horizontalGradient(
            listOf(Color(0xFF38BDF8), Color(0xFF818CF8))
        )
    } else {
        Brush.horizontalGradient(
            listOf(if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.16f), if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.08f))
        )
    }
    val bgBrush = if (selected) {
        Brush.horizontalGradient(
            listOf(
                Color(0xFF38BDF8).copy(alpha = 0.30f),
                Color(0xFF6366F1).copy(alpha = 0.28f)
            )
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                Color.White.copy(alpha = 0.07f),
                Color.White.copy(alpha = 0.04f)
            )
        )
    }

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(pillShape)
            .background(if (selected) v2Theme.activeFillBrush else SolidColor(v2Theme.capsuleBg))
            .border(if (selected) v2Theme.activeBorderWidth else v2Theme.borderWidth, if (selected) v2Theme.activeBorderBrush else v2Theme.posterBorderBrush, pillShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun LiquidGlassSourcePickerContent(
    sources: List<VodSource>,
    activeSource: VodSource?,
    onSelect: (VodSource) -> Unit,
    onDismiss: () -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current; var query by remember { mutableStateOf("") }
    val groups = remember(sources) {
        listOf("全部") + sources.map { it.group.ifBlank { "默认" } }.distinct()
    }
    var selectedGroup by remember { mutableStateOf("全部") }

    val filtered = remember(sources, query, selectedGroup) {
        sources.filter { src ->
            val groupMatch = selectedGroup == "全部" || src.group.ifBlank { "默认" } == selectedGroup
            val queryMatch = query.isBlank() ||
                src.name.contains(query.trim(), ignoreCase = true) ||
                src.group.contains(query.trim(), ignoreCase = true)
            groupMatch && queryMatch
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(v2Theme.accentPrimary.copy(alpha = if (v2Theme.isLight) 0.12f else 0.18f), v2Theme.accentSecondary.copy(alpha = if (v2Theme.isLight) 0.06f else 0.10f), Color.Transparent))
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp)
        ) {
            // 顶部极光标题栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF38BDF8).copy(alpha = 0.28f),
                                        Color(0xFF818CF8).copy(alpha = 0.25f)
                                    )
                                )
                            )
                            .border(0.8.dp, Color(0xFF7DD3FC).copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "切换影视片源",
                            color = v2Theme.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "共 ${sources.size} 个站点 · 点击卡片即刻切换",
                            color = v2Theme.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                GlassCircleAction(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭",
                    onClick = onDismiss
                )
            }

            Spacer(Modifier.height(14.dp))

            // 磨砂玻璃搜索胶囊
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(v2Theme.cardBg, v2Theme.accentPrimary.copy(alpha = if (v2Theme.isLight) 0.08f else 0.14f)))) .border(1.dp, v2Theme.posterBorderBrush, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = v2Theme.accentPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "搜索站点名称或订阅分组...",
                            color = v2Theme.textTertiary,
                            fontSize = 13.sp
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = v2Theme.textPrimary, fontSize = 13.sp), cursorBrush = SolidColor(v2Theme.accentPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                AnimatedVisibility(visible = query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "清空",
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { query = "" }
                    )
                }
            }

            // 订阅分组流光胶囊
            if (groups.size > 2) {
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(groups, key = { it }) { g ->
                        DynamicLiquidCapsule(
                            label = g,
                            selected = selectedGroup == g,
                            onClick = { selectedGroup = g }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 双列液态玻璃站点卡片网格
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "未找到匹配的站点",
                        color = Color.White.copy(alpha = 0.55f),
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.key }) { src ->
                        val isActive = src.key == activeSource?.key
                        SourceGlassGridCard(
                            source = src,
                            selected = isActive,
                            onClick = { onSelect(src) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceGlassGridCard(
    source: VodSource,
    selected: Boolean,
    onClick: () -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) v2Theme.pressScale else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "sourceCardScale"
    )
    val cardBrush = if (selected) {
        Brush.linearGradient(
            listOf(
                v2Theme.accentPrimary.copy(alpha = if (v2Theme.isLight) 0.22f else 0.34f),
                v2Theme.accentSecondary.copy(alpha = if (v2Theme.isLight) 0.16f else 0.26f),
                v2Theme.cardBg
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                v2Theme.cardBg,
                v2Theme.accentPrimary.copy(alpha = if (v2Theme.isLight) 0.05f else 0.10f)
            )
        )
    }
    val borderBrush = if (selected) v2Theme.activeBorderBrush else v2Theme.posterBorderBrush

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(v2Theme.cardRadius),
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(cardBrush)
            .border(if (selected) 1.4.dp else 0.95.dp, borderBrush, RoundedCornerShape(16.dp))
            .padding(horizontal = 13.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (selected) v2Theme.accentPrimary else v2Theme.accentSecondary.copy(alpha = 0.72f)))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = source.group.ifBlank { "默认" },
                        color = if (selected) v2Theme.accentPrimary else v2Theme.textSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (selected) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "当前使用",
                        tint = v2Theme.accentPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = source.name,
                color = v2Theme.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp
            )
        }
        }
    }
}

private fun formatContinueTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ContinueWatchingGlassCard(
    item: LocalHistoryItem,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    val cleanTitle = remember(item.title) { SolisMediaEnricher.cleanContinueTitle(item.title) }
    val cleanSub = remember(item.routeName, item.episodeName) {
        SolisMediaEnricher.cleanContinueSubtitle(item.episodeName)
    }
    val hasDuration = item.durationMs > 0L
    val progressPct = remember(item.positionMs, item.durationMs) {
        if (hasDuration) ((item.positionMs.toFloat() / item.durationMs.toFloat()) * 100f).toInt().coerceIn(1, 100) else 0
    }
    val progress = remember(item.positionMs, item.durationMs) {
        when {
            hasDuration -> (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0.06f, 1f)
            item.positionMs > 0L -> 0.18f
            else -> 0.06f
        }
    }
    val progressBadgeText = remember(item.positionMs, item.durationMs, progressPct) {
        when {
            hasDuration && progressPct >= 98 -> "已看完"
            hasDuration -> "已看 ${progressPct}%"
            item.positionMs > 0L -> "已看 ${formatContinueTimeMs(item.positionMs)}"
            else -> "刚开始"
        }
    }
    val timeBadgeText = remember(item.positionMs, item.durationMs) {
        if (hasDuration && item.positionMs > 0L) formatContinueTimeMs(item.positionMs) else ""
    }

    Box(
        modifier = Modifier
            .width(126.dp).height(150.dp)
            .clip(RoundedCornerShape(LocalSolisV2Theme.current.cardRadius))
            .background(v2Theme.cardBg)
            .border(v2Theme.borderWidth, v2Theme.posterBorderBrush, RoundedCornerShape(v2Theme.cardRadius))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(3f)
            ) {
                AsyncImage(
                    model = buildHighResImageRequest(context, item.poster, isHero = false),
                    contentDescription = cleanTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.45f to Color.Transparent,
                                1.0f to Color(0xCC060912)
                            )
                        )
                )
                // 右上角高对比度播放进度胶囊（深浅主题通用醒目）
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xDE090D16),
                    border = BorderStroke(1.dp, v2Theme.accentPrimary.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(v2Theme.accentPrimary)
                        )
                        Text(
                            text = progressBadgeText,
                            color = Color(0xFFFDE68A),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                // 底部时间戳 + 加粗高亮圆角进度条
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (timeBadgeText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xC8090D16)
                        ) {
                            Text(
                                text = timeBadgeText,
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(999.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(v2Theme.accentPrimary, v2Theme.accentSecondary)
                                    )
                                )
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 7.dp, vertical = 3.dp), verticalArrangement = Arrangement.Center) {
                Text(
                    text = cleanTitle,
                    color = v2Theme.textPrimary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200, velocity = 28.dp)
                )
                if (cleanSub.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = cleanSub,
                        color = v2Theme.accentPrimary,
                        fontSize = 9.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1500, velocity = 24.dp)
                    )
                }
            }
        }
    }
}
private fun isLowResOrTextPlaceholderBitmap(bmp: android.graphics.Bitmap?, minW: Int, minH: Int): Boolean { if (bmp == null) return false; if (bmp.width < minW || bmp.height < minH) return true; if (bmp.config != android.graphics.Bitmap.Config.HARDWARE && bmp.width >= 16 && bmp.height >= 16) { return runCatching { val w = bmp.width; val h = bmp.height; val pts = arrayOf(Pair(6, 6), Pair(w - 7, 6), Pair(6, h - 7), Pair(w - 7, h - 7), Pair(w / 2, 6), Pair(w / 2, h - 7), Pair(6, h / 2), Pair(w - 7, h / 2)); var minR = 255; var maxR = 0; var minG = 255; var maxG = 0; var minB = 255; var maxB = 0; for ((x, y) in pts) { val px = bmp.getPixel(x, y); val r = (px shr 16) and 0xFF; val g = (px shr 8) and 0xFF; val b = px and 0xFF; if (r < minR) minR = r; if (r > maxR) maxR = r; if (g < minG) minG = g; if (g > maxG) maxG = g; if (b < minB) minB = b; if (b > maxB) maxB = b }; (maxR - minR) < 22 && (maxG - minG) < 22 && (maxB - minB) < 22 }.getOrDefault(false) }; return false }; private fun isOfficialPosterHost(url: String): Boolean { val u = url.lowercase(); return listOf("doubanio.com", "tmdb.org", "hdslb.com", "meituan.net", "iqiyipic.com", "qpic.cn", "ykimg.com", "gtimg.com", "mgtv.com").any { u.contains(it) } }; private fun isPlaceholderPoster(url: String): Boolean { val u = url.lowercase(); return listOf("default_large", "default_medium", "tv_default", "movie_default", "nopic", "no_pic", "noposter", "placeholder", "default.png", "default.jpg", "cover_default", "pic.php", "text_cover", "noimage").any { u.contains(it) } }

@Composable
private fun CinemaPosterCardV2(
    item: VodItem,
    hdPosterOverride: String? = null, preferAnime: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "posterScale"
    )
    // displayPoster moved above
    var healedPoster by remember(item.title) { mutableStateOf<String?>(null) }; var needsGridUpgrade by remember(item.title, item.poster) { mutableStateOf(false) }
    val wpVer = SolisMediaEnricher.workingPosterVersion.intValue; val workingCached = remember(item.title, wpVer) { SolisMediaEnricher.lookupWorkingPoster(item.title)?.takeIf { it.isNotBlank() } }
    val candidates = remember(item.poster, hdPosterOverride, healedPoster, workingCached) {
        buildList {
            val primary = hdPosterOverride?.takeIf { it.isNotBlank() }
            val healed = healedPoster?.takeIf { it.isNotBlank() }
            val rawIsPlaceholder = isPlaceholderPoster(item.poster)
            val verified = listOfNotNull(workingCached, healed, primary).distinct(); val shardRegex = Regex("""https?://img[1239]\.doubanio\.com""", RegexOption.IGNORE_CASE); val szRe = Regex("""/(l|l_ratio_poster|s_ratio_poster|m_ratio_poster)/""", RegexOption.IGNORE_CASE)
            verified.forEach { add(it) }
            verified.filter { it.contains("doubanio.com", ignoreCase = true) }.forEach { u ->
                // shardRegex hoisted above
               add(u.replace(shardRegex, "https://img3.doubanio.com"))
               add(u.replace(shardRegex, "https://img1.doubanio.com"))
               add(u.replace(shardRegex, "https://img2.doubanio.com"))
               add(u.replace(shardRegex, "https://img9.doubanio.com"))
            }
            verified.filter { it.contains("doubanio.com", ignoreCase = true) && (it.contains("/l/", ignoreCase = true) || it.contains("/l_ratio_poster/", ignoreCase = true) || it.contains("view/photo/", ignoreCase = true)) }.forEach { u -> val l = u.replace(szRe, "/l/"); if (l != u) { add(l); add(l.replace(shardRegex, "https://img3.doubanio.com")); add(l.replace(shardRegex, "https://img1.doubanio.com")) }; val m = u.replace(szRe, "/m_ratio_poster/"); if (m != u) { add(m); add(m.replace(shardRegex, "https://img3.doubanio.com")); add(m.replace(shardRegex, "https://img1.doubanio.com")) } }; if (item.poster.isNotBlank() && !rawIsPlaceholder) { add(item.poster); if (item.poster.contains("doubanio.com", ignoreCase = true)) { add(item.poster.replace(shardRegex, "https://img3.doubanio.com")); add(item.poster.replace(shardRegex, "https://img1.doubanio.com")); val l = item.poster.replace(szRe, "/l/"); if (l != item.poster) { add(l); add(l.replace(shardRegex, "https://img3.doubanio.com")); add(l.replace(shardRegex, "https://img1.doubanio.com")) }; val m = item.poster.replace(szRe, "/m_ratio_poster/"); if (m != item.poster) { add(m); add(m.replace(shardRegex, "https://img3.doubanio.com")); add(m.replace(shardRegex, "https://img1.doubanio.com")) } } }
        if (item.poster.isNotBlank() && rawIsPlaceholder) add(item.poster) }.filter { it.isNotBlank() }.distinct()
    }
    var candidateIdx by remember(item.title, item.poster, hdPosterOverride, healedPoster, workingCached) { mutableIntStateOf(0) }
    val activePoster = candidates.getOrNull(candidateIdx)
    val loadFailed = candidateIdx >= candidates.size
    val isShortDramaItem = item.title.contains("短剧") || item.remarks.contains("短剧") || item.title.contains("红果"); val cardPreferAnime = !isShortDramaItem && (preferAnime || Regex("""(\d+)\s*集""").find(item.remarks)?.groupValues?.get(1)?.toIntOrNull()?.let { it > 45 } == true || item.title.contains("动画") || item.title.contains("动漫")); LaunchedEffect(item.title, loadFailed, needsGridUpgrade, cardPreferAnime, workingCached) {
        if ((item.poster.isBlank() || isPlaceholderPoster(item.poster) || !isOfficialPosterHost(item.poster) || loadFailed || needsGridUpgrade) && workingCached == null && healedPoster == null && item.title.isNotBlank()) {
            kotlinx.coroutines.delay((item.title.hashCode().and(7)) * 120L)
            val meta = withContext(Dispatchers.IO) {
                runCatching { SolisMediaEnricher.enrichPosterFast(item.title, preferAnime = cardPreferAnime)?.takeIf { it.posterUrl.isNotBlank() } }.getOrNull()
            }
            val found = meta?.posterUrl?.takeIf { it.isNotBlank() } ?: meta?.backdropUrl?.takeIf { it.isNotBlank() }
            if (!found.isNullOrBlank()) {
                healedPoster = found
                candidateIdx = 0
            }
        }
    }
    // displayPoster moved above
    

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(LocalSolisV2Theme.current.cardRadius))
                .background(v2Theme.cardBg)
                .border(v2Theme.borderWidth, v2Theme.posterBorderBrush, RoundedCornerShape(v2Theme.cardRadius))
        ) {
            if (activePoster != null) {
                AsyncImage(
                    model = buildHighResImageRequest(context, activePoster, isHero = false, skipUrlUpgrade = activePoster.contains("/m_ratio_poster/", ignoreCase = true) || activePoster.contains("/view/photo/l/", ignoreCase = true)),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { state -> val bmp = (state.result.drawable as? BitmapDrawable)?.bitmap; val isBad = isLowResOrTextPlaceholderBitmap(bmp, 220, 300); if (healedPoster == null && isBad) { needsGridUpgrade = true }; if (activePoster != item.poster && !isBad && (isOfficialPosterHost(activePoster) || activePoster == healedPoster)) SolisMediaEnricher.rememberWorkingPoster(item.title, activePoster) },
                    onError = { candidateIdx += 1 },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0F172A),
                                    Color(0xFF1E293B),
                                    Color(0xFF312E81)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.title.take(12).ifBlank { "SolisReel" },
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (item.remarks.isNotBlank()) {
                val isUltra = item.remarks.contains("4K", ignoreCase = true) || item.remarks.contains("原画") || item.remarks.contains("蓝光")
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xBC090D16))
                        .border(0.6.dp, if (isUltra) Color(0xFFFBBF24).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.remarks,
                        color = if (isUltra) Color(0xFFFDE68A) else Color.White,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            color = v2Theme.textPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal suspend fun fetchVodSourcesV2(): List<VodSource> {
    val res = runCatching { SolisNative.call("list_sources") }.getOrNull()
    val arr = when (res) {
        is JSONArray -> res
        is JSONObject -> res.optJSONArray("sources") ?: res.optJSONArray("list") ?: res.optJSONArray("items")
        else -> null
    } ?: return emptyList()
    val out = mutableListOf<VodSource>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        if (!o.optBoolean("enabled", true)) continue
        val key = o.optString("key").ifBlank { o.optString("id") }
        val name = o.optString("name").ifBlank { key }
        if (key.isBlank()) continue
        val explicitGroup = o.optString("group_name").trim()
        val baseUrl = o.optString("base_url").trim()
        val inferredGroup = when {
            explicitGroup.isNotBlank() -> explicitGroup
            baseUrl.contains("127.0.0.1") || baseUrl.contains("localhost") || baseUrl.startsWith("file:") -> "本地源"
            baseUrl.contains("王二小") || baseUrl.contains("wex") -> "王二小"
            baseUrl.contains("饭太硬") || baseUrl.contains("fty") || baseUrl.contains("fantaiying") -> "饭太硬"
            baseUrl.contains("肥猫") || baseUrl.contains("feimao") -> "肥猫"
            baseUrl.contains("摸鱼儿") || baseUrl.contains("moyu") -> "摸鱼儿"
            baseUrl.contains("潇洒") || baseUrl.contains("xiaosa") -> "潇洒"
            baseUrl.startsWith("http") -> runCatching { android.net.Uri.parse(baseUrl).host.orEmpty() }.getOrDefault("").ifBlank { "默认分组" }
            else -> o.optString("group").ifBlank { o.optString("sub_name").ifBlank { "默认分组" } }
        }
        out.add(
            VodSource(
                key = key,
                name = name,
                type = o.optString("type"),
                group = inferredGroup
            )
        )
    }
    return out
}

private fun parseVodListV2(arr: JSONArray?, src: VodSource): List<VodItem> {
    if (arr == null) return emptyList()
    val out = mutableListOf<VodItem>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optString("vod_id").ifBlank { o.optString("id") }
        val title = o.optString("vod_name").ifBlank { o.optString("title").ifBlank { o.optString("name") } }
        if (id.isBlank() || title.isBlank()) continue
        if (id.trim().startsWith("{") || title.contains("免费分享") || title.contains("切勿上当") || title.contains("更新日期")) continue
        out.add(
            VodItem(
                id = id,
                title = title,
                poster = o.optString("vod_pic").ifBlank { o.optString("poster").ifBlank { o.optString("pic") } },
                remarks = o.optString("vod_remarks").ifBlank { o.optString("remarks") },
                sourceKey = src.key,
                sourceName = src.name,
                vodTag = o.optString("vod_tag")
            )
        )
    }
    return out
}

private fun coerceJsonObjectV2(raw: Any?): JSONObject? = when (raw) {
    is JSONObject -> raw
    is String -> runCatching {
        val t = raw.trim()
        if (t.startsWith("{")) JSONObject(t) else null
    }.getOrNull()
    else -> null
}

private const val V2_LIST_CACHE_TTL_MS = 5L * 60L * 1000L
private val v2HomeBundleCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Triple<List<HomeCategoryV2>, List<VodItem>, String?>>>()
private val v2CategoryPage1Cache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<VodItem>>>()

internal fun getCachedHomeBundleV2(sourceKey: String): Triple<List<HomeCategoryV2>, List<VodItem>, String?>? {
    val entry = v2HomeBundleCache[sourceKey] ?: return null
    if (System.currentTimeMillis() - entry.first > V2_LIST_CACHE_TTL_MS) return null
    return if (entry.second.second.isNotEmpty()) entry.second else null
}

internal fun getCachedCategoryPage1V2(sourceKey: String, typeId: String): List<VodItem>? {
    val key = "$sourceKey|$typeId"
    val entry = v2CategoryPage1Cache[key] ?: return null
    if (System.currentTimeMillis() - entry.first > V2_LIST_CACHE_TTL_MS) return null
    return if (entry.second.isNotEmpty()) entry.second else null
}

internal suspend fun fetchHomeBundleV2(src: VodSource, forceRefresh: Boolean = false): Triple<List<HomeCategoryV2>, List<VodItem>, String?> {
    if (!forceRefresh) {
        getCachedHomeBundleV2(src.key)?.let { return it }
    }
    val payload = JSONObject().apply {
        put("source_id", src.key)
        put("sourceKey", src.key)
        put("page", 1)
    }
    var raw = coerceJsonObjectV2(runCatching { SolisNative.call("cms_home_bundle", payload) }.getOrNull())
        ?: coerceJsonObjectV2(runCatching { SolisNative.call("cms_home", payload) }.getOrNull())
    // 电视盒子首次冷启动 JAR Spider（如王二小玩偶）时允许自动重试一次
    if (raw == null) {
        kotlinx.coroutines.delay(500L)
        raw = coerceJsonObjectV2(runCatching { SolisNative.call("cms_home_bundle", payload) }.getOrNull())
            ?: coerceJsonObjectV2(runCatching { SolisNative.call("cms_home", payload) }.getOrNull())
    }
    if (raw == null) {
        return Triple(emptyList(), emptyList(), "片源连接失败，请切换其他片源或稍后重试")
    }

    val cats = mutableListOf<HomeCategoryV2>()
    val catArr = raw.optJSONArray("categories") ?: raw.optJSONArray("class") ?: raw.optJSONArray("classes")
    if (catArr != null) {
        for (i in 0 until catArr.length()) {
            val o = catArr.optJSONObject(i) ?: continue
            val cid = o.optString("type_id").ifBlank { o.optString("id") }
            val cname = o.optString("type_name").ifBlank { o.optString("name") }
            if (cid.isNotBlank() && cname.isNotBlank()) {
                cats.add(HomeCategoryV2(cid, cname))
            }
        }
    }

    var list = parseVodListV2(
        raw.optJSONArray("items") ?: raw.optJSONArray("list") ?: raw.optJSONArray("vods"),
        src
    )

    // 若首页返回过少，自动补齐前两个分类内容
    if (list.size < 6 && cats.isNotEmpty()) {
        val merged = LinkedHashMap<String, VodItem>()
        list.forEach { merged[it.id] = it }
        cats.take(2).forEach { c ->
            fetchCategoryPageV2(src, c.id, 1).forEach { vod ->
                if (!merged.containsKey(vod.id)) merged[vod.id] = vod
            }
        }
        list = merged.values.toList()
    }

    val err = if (list.isEmpty()) "该片源首页暂无推荐，请尝试切换分类或站点" else null
    if (list.isNotEmpty()) {
        v2HomeBundleCache[src.key] = System.currentTimeMillis() to Triple(cats, list, err)
    }
    return Triple(cats, list, err)
}

internal suspend fun fetchCategoryPageV2(src: VodSource, typeId: String, page: Int, forceRefresh: Boolean = false): List<VodItem> {
    if (page == 1 && !forceRefresh) {
        getCachedCategoryPage1V2(src.key, typeId)?.let { return it }
    }
    val payload = JSONObject().apply {
        put("sourceKey", src.key)
        put("source_id", src.key)
        put("typeId", typeId)
        put("type_id", typeId)
        put("page", page)
    }
    fun parseRaw(r: Any?): List<VodItem> {
        val a = when (r) {
            is JSONArray -> r
            is JSONObject -> r.optJSONArray("list") ?: r.optJSONArray("items") ?: r.optJSONArray("vods")
            else -> null
        }
        return parseVodListV2(a, src)
    }
    val raw = runCatching { SolisNative.call("cms_category", payload) }.getOrNull()
    var list = parseRaw(raw)
    if (list.isEmpty()) {
        kotlinx.coroutines.delay(500L)
        val retryRaw = runCatching { SolisNative.call("cms_category", payload) }.getOrNull()
        list = parseRaw(retryRaw)
    }
    if (page == 1 && list.isNotEmpty()) {
        v2CategoryPage1Cache["${src.key}|$typeId"] = System.currentTimeMillis() to list
    }
    return list
}

internal suspend fun fetchVodDetailV2(vod: VodItem): VodDetail? {
    val payload = JSONObject().apply {
        put("sourceKey", vod.sourceKey)
        put("source_id", vod.sourceKey)
        put("id", vod.id)
        put("vod_id", vod.id)
        put("vodId", vod.id)
    }
    var raw = coerceJsonObjectV2(runCatching { SolisNative.call("cms_detail", payload) }.getOrNull())
    if (raw == null) {
        kotlinx.coroutines.delay(450L)
        raw = coerceJsonObjectV2(runCatching { SolisNative.call("cms_detail", payload) }.getOrNull())
    }
    if (raw == null) return null
    val item = raw.optJSONArray("list")?.optJSONObject(0) ?: raw.optJSONObject("item") ?: raw.optJSONObject("detail") ?: raw
    val routes = mutableListOf<VodRoute>()
    val routesArr = item.optJSONArray("routes")
    if (routesArr != null) {
        for (i in 0 until routesArr.length()) {
            val r = routesArr.optJSONObject(i) ?: continue
            val rName = r.optString("name").ifBlank { "线路 ${i + 1}" }
            val epsArr = r.optJSONArray("episodes") ?: continue
            val eps = mutableListOf<VodEpisode>()
            for (j in 0 until epsArr.length()) {
                val e = epsArr.optJSONObject(j) ?: continue
                val eName = e.optString("name").ifBlank { "第${j + 1}集" }
                val eUrl = e.optString("url")
                if (eUrl.isNotBlank()) eps.add(VodEpisode(eName, eUrl))
            }
            if (eps.isNotEmpty()) routes.add(VodRoute(rName, eps))
        }
    } else {
        val playFrom = item.optString("vod_play_from").split("$$$").filter { it.isNotBlank() }
        val playUrl = item.optString("vod_play_url").split("$$$")
        playFrom.forEachIndexed { idx, rName ->
            val rawEps = playUrl.getOrNull(idx).orEmpty()
            val eps = rawEps.split("#").mapNotNull { seg ->
                val parts = seg.split("$")
                if (parts.size >= 2 && parts[1].isNotBlank()) {
                    VodEpisode(parts[0].ifBlank { "播放" }, parts[1])
                } else if (seg.startsWith("http")) {
                    VodEpisode("正片", seg)
                } else null
            }
            if (eps.isNotEmpty()) routes.add(VodRoute(rName, eps))
        }
    }

    return VodDetail(
        id = item.optString("vod_id").ifBlank { vod.id },
        title = item.optString("vod_name").ifBlank { vod.title },
        poster = item.optString("vod_pic").ifBlank { vod.poster },
        description = item.optString("vod_content").ifBlank { item.optString("description") }.ifBlank { item.optString("vod_blurb") },
        sourceKey = vod.sourceKey,
        routes = routes
    )
}
