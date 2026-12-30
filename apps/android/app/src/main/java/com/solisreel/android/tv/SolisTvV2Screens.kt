package com.solisreel.android.tv

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import coil.request.ImageRequest
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.solisreel.android.FavoriteVod
import com.solisreel.android.PlayerPrefs
import com.solisreel.android.PlayerSession
import com.solisreel.android.VodDetail
import com.solisreel.android.VodEpisode
import com.solisreel.android.VodItem
import com.solisreel.android.VodSource
import com.solisreel.android.MediaServerAddDialog
import com.solisreel.android.core.SolisNative
import com.solisreel.android.v2.EnrichedMediaMeta
import com.solisreel.android.SolisBgPrefs
import com.solisreel.android.v2.SolisMediaEnricher
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONObject
import com.solisreel.android.v2.HomeCategoryV2
import com.solisreel.android.v2.LocalSolisV2Theme
import com.solisreel.android.v2.SOLIS_V2_DARK_THEME_IDS
import com.solisreel.android.v2.SOLIS_V2_LIGHT_THEME_IDS
import com.solisreel.android.v2.SolisLaunchTransition
import com.solisreel.android.v2.SolisPosterEntrance
import com.solisreel.android.v2.SolisV2Prefs
import com.solisreel.android.v2.buildHighResImageRequest
import com.solisreel.android.v2.fetchCategoryPageV2
import com.solisreel.android.v2.fetchHomeBundleV2
import com.solisreel.android.v2.fetchVodDetailV2
import com.solisreel.android.v2.fetchVodSourcesV2
import androidx.compose.foundation.basicMarquee
import com.solisreel.android.v2.SolisEntrancePrefs
import com.solisreel.android.v2.SolisHomeLayoutState
import com.solisreel.android.v2.SolisLaunchEffectOption
import com.solisreel.android.v2.SolisLaunchEffectPrefs
import com.solisreel.android.v2.resolveSolisV2VisualTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
/**
 * TV 2.0 全幅影院主页（对标并超越 CatTV TV 版与 Apple TV+）
 * - 无常驻左侧边栏，整屏 100% 电影画幅
 * - 左上角毛玻璃双联胶囊 [曜影 · 当前站点 ▾ | LIVE]，右上角圆润毛玻璃功能按钮组
 * - 遥控器焦点滑过底部 16:9 电影宽卡与 2:3 海报卡时，上方全幅高清剧照实时丝滑 Crossfade 切换
 */
private fun tvExtractHeroSeedArgb(bitmap: Bitmap): Int? {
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

private fun tvSurfaceFromSeed(seedArgb: Int, isLight: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(seedArgb, hsv)
    hsv[1] = hsv[1].coerceAtMost(0.26f)
    hsv[2] = if (isLight) 0.18f else 0.16f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun tvCleanHeroDisplayTitle(raw: String): String {
    return raw
        .replace(Regex("[（(\\[【](真彩|臻彩|杜比视界|4K|60HZ|HDR|高码|SDR|蓝光|原盘)[^）)\\]】]*[）)\\]】]"), "")
        .replace(Regex("\\s*(真彩|臻彩|杜比视界|4K|60HZ|高码|HDR|SDR)\\s*"), " ")
        .trim()
        .ifBlank { raw.trim() }
}

private fun tvFormatContinueTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}

@Composable
private fun TvFloatingTopCapsuleBar(
    sourceName: String,
    sourceCount: Int,
    onOpenSourcePicker: () -> Unit,
    onOpenQrPush: () -> Unit,
    modifier: Modifier = Modifier
) {
    val v2Theme = LocalSolisV2Theme.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // 左侧选源胶囊（与手机端一致：状态点 + 片源名 + 数量徽章 + 下拉箭头）
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xCC0A101D),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
            modifier = Modifier
                .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.07f)
                .clickable(onClick = onOpenSourcePicker)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(v2Theme.accentPrimary)
                )
                Text(
                    text = sourceName,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 200.dp)
                )
                if (sourceCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = v2Theme.accentPrimary.copy(alpha = 0.24f)
                    ) {
                        Text(
                            text = "$sourceCount",
                            color = Color(0xFFFDE68A),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 右侧订阅/推源胶囊（与手机端「+ 订阅」位置与样式一致）
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xCC0A101D),
            border = BorderStroke(1.dp, v2Theme.accentPrimary.copy(alpha = 0.55f)),
            modifier = Modifier
                .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.07f)
                .clickable(onClick = onOpenQrPush)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = v2Theme.accentPrimary,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = "订阅",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
@Composable
fun SolisTvV2HomeScreen(
    onOpenLive: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenSearch: (String?) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQrPush: () -> Unit,
    onOpenDetail: (VodDetail) -> Unit,
    onPlayVod: (PlayerSession) -> Unit,
    onDetailLoadingChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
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
    var showSitePicker by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    val historyItems = remember(refreshNonce) {
        runCatching { PlayerPrefs.listWatchHistory(context).take(10) }.getOrDefault(emptyList())
    }

    val tvPinPrefs = remember(context) { context.getSharedPreferences("solis_tv_pin_prefs", android.content.Context.MODE_PRIVATE) }
    val heroEnrichCache = remember { mutableStateMapOf<String, EnrichedMediaMeta>() }
    val tvHomeLayoutVer = SolisHomeLayoutState.version
    val tvImmersiveHomeEnabled = remember(tvHomeLayoutVer) { PlayerPrefs.isImmersiveHomeEnabled(context) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { runCatching { SolisMediaEnricher.loadTmdbConfig(context) } }
    }

    fun persistPinnedSource(src: VodSource) {
        PlayerPrefs.setLastSourceKey(context, src.key)
        tvPinPrefs.edit()
            .putString("pinned_source_key", src.key)
            .putString("pinned_source_name", src.name)
            .putString("pinned_source_group", src.group)
            .commit()
    }

    LaunchedEffect(refreshNonce) {
        val loaded = withContext(Dispatchers.IO) { fetchVodSourcesV2() }
        sources = loaded
        val pinnedKey = tvPinPrefs.getString("pinned_source_key", "").orEmpty().ifBlank { PlayerPrefs.getLastSourceKey(context) }
        val pinnedName = tvPinPrefs.getString("pinned_source_name", "").orEmpty()
        val pinnedGroup = tvPinPrefs.getString("pinned_source_group", "").orEmpty()
        val picked = loaded.firstOrNull { pinnedKey.isNotBlank() && it.key == pinnedKey }
            ?: loaded.firstOrNull { pinnedName.isNotBlank() && it.name == pinnedName && (pinnedGroup.isBlank() || it.group == pinnedGroup) }
            ?: loaded.firstOrNull { pinnedName.isNotBlank() && it.name == pinnedName }
            ?: loaded.firstOrNull()
        if (activeSource == null || loaded.none { it.key == activeSource?.key }) {
            activeSource = picked
        }
        if (loaded.isEmpty()) {
            isLoading = false
            errorMsg = "暂无可用片源，请点击右上角「+ 订阅」扫码导入订阅"
        }
    }

    LaunchedEffect(activeSource?.key, selectedCategoryId, refreshNonce) {
        val src = activeSource ?: return@LaunchedEffect
        isLoading = true
        errorMsg = null
        currentPage = 1
        hasMore = true
        items = emptyList()
        if (selectedCategoryId == null) {
            categories = emptyList()
        }
        persistPinnedSource(src)

        val result = withContext(Dispatchers.IO) {
            if (selectedCategoryId == null) {
                fetchHomeBundleV2(src)
            } else {
                val catItems = fetchCategoryPageV2(src, selectedCategoryId!!, 1)
                Triple(categories, catItems, if (catItems.isEmpty()) "该分类暂无内容" else null)
            }
        }
        if (selectedCategoryId == null) {
            categories = result.first
        }
        items = result.second
        errorMsg = result.third
        hasMore = result.second.size >= 8
        isLoading = false
    }

    val heroItems = remember(items, activeSource?.key, refreshNonce) {
        items.filter { it.poster.isNotBlank() }.take(8).ifEmpty { items.take(8) }
    }

    // 预加载轮播大屏海报的 TMDB 剧照/艺术片名/评分
    LaunchedEffect(heroItems) {
        heroItems.forEach { vod ->
            val title = vod.title.trim()
            if (title.isNotBlank() && !heroEnrichCache.containsKey(title)) {
                val meta = withContext(Dispatchers.IO) { runCatching { SolisMediaEnricher.enrich(title) }.getOrNull() }
                if (meta != null) heroEnrichCache[title] = meta
            }
        }
    }

    val heroPagerState = rememberPagerState(pageCount = { heroItems.size.coerceAtLeast(1) })
    var heroFocused by remember { mutableStateOf(false) }
    var focusedPosterItem by remember(activeSource?.key, selectedCategoryId, refreshNonce) { mutableStateOf<VodItem?>(null) }
    LaunchedEffect(focusedPosterItem?.title) {
        val title = focusedPosterItem?.title?.trim().orEmpty()
        if (title.isNotBlank() && !heroEnrichCache.containsKey(title)) {
            val meta = withContext(Dispatchers.IO) { runCatching { SolisMediaEnricher.enrich(title) }.getOrNull() }
            if (meta != null) heroEnrichCache[title] = meta
        }
    }

    LaunchedEffect(heroItems.size, heroFocused, tvImmersiveHomeEnabled) {
        if (!tvImmersiveHomeEnabled || heroItems.size <= 1 || heroFocused) return@LaunchedEffect
        while (true) {
            delay(5500L)
            if (!heroFocused && heroItems.size > 1) {
                val next = (heroPagerState.currentPage + 1) % heroItems.size
                runCatching { heroPagerState.animateScrollToPage(next) }
            }
        }
    }

    fun openVodItem(vod: VodItem, autoPlay: Boolean = false) {
        val isDoubanOrSearchOnly = activeSource?.name?.contains("豆瓣") == true ||
            vod.id.isBlank() ||
            vod.id.startsWith("msearch:", ignoreCase = true) ||
            vod.id == "no_data"
        if (isDoubanOrSearchOnly) {
            Toast.makeText(context, "正在全站搜索《${vod.title}》...", Toast.LENGTH_SHORT).show()
            onOpenSearch(vod.title)
            return
        }
        scope.launch {
            onDetailLoadingChange(true)
            val detail = withContext(Dispatchers.IO) { fetchVodDetailV2(vod) }
            onDetailLoadingChange(false)
            if (detail != null && detail.routes.isNotEmpty()) {
                if (autoPlay && detail.routes.first().episodes.isNotEmpty()) {
                    val r = detail.routes.first()
                    val ep = r.episodes.first()
                    onPlayVod(
                        PlayerSession(
                            title = if (ep.name.isNotBlank()) "${detail.title} - ${ep.name}" else detail.title,
                            isLive = false,
                            sourceKey = detail.sourceKey,
                            vodId = detail.id,
                            routeName = r.name,
                            episodes = r.episodes,
                            currentIndex = 0,
                            directUrl = ep.url,
                            poster = detail.poster,
                            routes = detail.routes
                        )
                    )
                } else {
                    onOpenDetail(detail)
                }
            } else {
                Toast.makeText(context, "未能获取片源详情，尝试搜索同名片源", Toast.LENGTH_SHORT).show()
                onOpenSearch(vod.title)
            }
        }
    }

    fun loadMore() {
        val src = activeSource ?: return
        val catId = selectedCategoryId ?: return
        if (isLoadingMore || !hasMore) return
        scope.launch {
            isLoadingMore = true
            val nextPage = currentPage + 1
            val more = withContext(Dispatchers.IO) { fetchCategoryPageV2(src, catId, nextPage) }
            if (more.isEmpty()) {
                hasMore = false
            } else {
                val seen = items.mapTo(HashSet()) { it.id }
                val fresh = more.filter { seen.add(it.id) }
                if (fresh.isEmpty()) hasMore = false
                else {
                    items = items + fresh
                    currentPage = nextPage
                }
            }
            isLoadingMore = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 42.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. 大屏自动滚动海报轮播 + 顶部悬浮胶囊（位置与手机端完全一致）
            item(key = "tv_hero_section") {
                if (tvImmersiveHomeEnabled) {
                    Box(
                        modifier = Modifier
                            .fillParentMaxSize()
                            .onFocusChanged { heroFocused = it.hasFocus }
                    ) {
                        if (heroItems.isNotEmpty()) {
                            HorizontalPager(
                                state = heroPagerState,
                                modifier = Modifier.fillMaxSize()
                            ) { pageIdx ->
                                val slideItem = focusedPosterItem ?: heroItems[pageIdx % heroItems.size]
                                val slideEnriched = heroEnrichCache[slideItem.title]
                                val hdStills = remember(slideEnriched) {
                                    buildList {
                                        slideEnriched?.backdropUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
                                        slideEnriched?.stills.orEmpty().filter { it.isNotBlank() }.forEach { s ->
                                            if (!contains(s)) add(s)
                                        }
                                    }
                                }
                                var stillIdx by remember(slideItem.id, hdStills.size) { mutableIntStateOf(0) }
                                LaunchedEffect(slideItem.id, hdStills.size) {
                                    if (hdStills.size > 1) {
                                        while (true) {
                                            delay(4500L)
                                            stillIdx = (stillIdx + 1) % hdStills.size
                                        }
                                    }
                                }
                                val slideHeroUrl = hdStills.getOrNull(stillIdx % hdStills.size.coerceAtLeast(1))
                                    ?: slideEnriched?.posterUrl?.takeIf { it.isNotBlank() }
                                    ?: slideItem.poster
                                val kenBurnsTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "tv_hero_kb")
                                val kenBurnsScale by kenBurnsTransition.animateFloat(
                                    initialValue = 1.00f,
                                    targetValue = 1.07f,
                                    animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                        animation = tween(12000, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                        repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                                    ),
                                    label = "tv_hero_kb_scale"
                                )

                                Box(modifier = Modifier.fillMaxSize()) {
                                    // 底部透明羽化背景图，自然融入动态主题光晕
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        Crossfade(targetState = slideHeroUrl, animationSpec = tween(750), label = "tv_hero_xfade") { targetUrl ->
                                        if (targetUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = buildHighResImageRequest(context, targetUrl, isHero = true),
                                                contentDescription = slideItem.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        scaleX = kenBurnsScale
                                                        scaleY = kenBurnsScale
                                                    }
                                            )
                                        }
                                    }
                                        // 左侧影院暗角（保证艺术片名与按钮高对比度）
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.horizontalGradient(
                                                        0.0f to Color(0xE0050812),
                                        0.46f to Color(0x8A050812),
                                        0.78f to Color(0x20050812),
                                        1.0f to Color.Transparent
                                                    )
                                                )
                                        )
                                        // 顶部微暗角保护悬浮胶囊可读性
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(100.dp)
                                                .align(Alignment.TopCenter)
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(Color(0x88060A14), Color.Transparent)
                                                    )
                                                )
                                        )
                                    }

                                    // 左下角剧目信息与操作按钮
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(start = 40.dp, end = 40.dp, bottom = 248.dp)
                                            .widthIn(max = 640.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (slideEnriched != null && slideEnriched.rating.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = Color(0xCC090D16),
                                                    border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.72f))
                                                ) {
                                                    Text(
                                                        text = "★ ${slideEnriched.rating}",
                                                        color = Color(0xFFFDE68A),
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            if (slideEnriched != null && slideEnriched.year.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = Color(0xB8090D16),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                                                ) {
                                                    Text(
                                                        text = slideEnriched.year,
                                                        color = Color.White,
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            if (slideItem.remarks.isNotBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = Color(0xCC090D16),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                                                ) {
                                                    Text(
                                                        text = slideItem.remarks,
                                                        color = Color(0xFFFDE68A),
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }

                                        val logoUrl = slideEnriched?.logoUrl?.trim().orEmpty()
                                        if (logoUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(logoUrl)
                                                    .crossfade(400)
                                                    .build(),
                                                contentDescription = slideItem.title,
                                                contentScale = ContentScale.Fit,
                                                alignment = Alignment.CenterStart,
                                                modifier = Modifier
                                                    .heightIn(max = 76.dp)
                                                    .widthIn(max = 380.dp)
                                            )
                                        } else {
                                            val displayTitle = tvCleanHeroDisplayTitle(slideItem.title)
                                            Box {
                                                Text(
                                                    text = displayTitle,
                                                    style = TextStyle(
                                                        color = Color(0xDE080C16),
                                                        fontFamily = FontFamily.Serif,
                                                        fontSize = 36.sp,
                                                        fontWeight = FontWeight.Black,
                                                        letterSpacing = 1.6.sp,
                                                        drawStyle = Stroke(width = 6f, join = StrokeJoin.Round)
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = displayTitle,
                                                    style = TextStyle(
                                                        brush = Brush.linearGradient(
                                                            colors = listOf(Color.White, Color(0xFFF1F5F9))
                                                        ),
                                                        fontFamily = FontFamily.Serif,
                                                        fontSize = 36.sp,
                                                        fontWeight = FontWeight.Black,
                                                        letterSpacing = 1.6.sp,
                                                        shadow = Shadow(
                                                            color = Color.Black.copy(alpha = 0.72f),
                                                            offset = Offset(0f, 4f),
                                                            blurRadius = 12f
                                                        )
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        val heroSummary = slideEnriched?.summary?.takeIf { it.isNotBlank() }
                                        if (heroSummary != null) {
                                            Text(
                                                text = heroSummary,
                                                color = Color.White.copy(alpha = 0.88f),
                                                fontSize = 13.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(top = 6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = v2Theme.accentPrimary,
                                                modifier = Modifier
                                                    .heightIn(min = 46.dp)
                                                    .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.09f)
                                                    .clickable { openVodItem(slideItem, autoPlay = true) }
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 11.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PlayArrow,
                                                        contentDescription = null,
                                                        tint = Color(0xFF04101B),
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                    Text(
                                                        text = "立即观看",
                                                        color = Color(0xFF04101B),
                                                        fontSize = 15.5.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color(0xD20F172A),
                                                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.42f)),
                                                modifier = Modifier
                                                    .heightIn(min = 46.dp)
                                                    .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.08f)
                                                    .clickable { openVodItem(slideItem, autoPlay = false) }
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Info,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Text(
                                                        text = "详情",
                                                        color = Color.White,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 底部悬浮分类胶囊 + 横向海报带（直接浮在 100% 满屏剧照下半部，焦点扫过实时切换全屏背景）
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0x99050812), Color(0xEB050812))
                                        )
                                    )
                                    .padding(top = 18.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (categories.isNotEmpty()) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 36.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        item(key = "stage_cat_recommend") {
                                            TvCategoryCapsule(
                                                label = "推荐",
                                                selected = selectedCategoryId == null,
                                                onClick = { selectedCategoryId = null }
                                            )
                                        }
                                        items(categories, key = { "stage_${it.id}" }) { cat ->
                                            TvCategoryCapsule(
                                                label = cat.name,
                                                selected = selectedCategoryId == cat.id,
                                                onClick = { selectedCategoryId = cat.id }
                                            )
                                        }
                                    }
                                }
                                if (items.isNotEmpty()) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 36.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(items.take(18), key = { "stage_poster_${it.id}" }) { vod ->
                                            Box(modifier = Modifier.width(118.dp)) {
                                                TvPortraitPosterCard(
                                                    vod = vod,
                                                    onFocused = { focusedPosterItem = vod },
                                                    onClick = { openVodItem(vod, autoPlay = false) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (isLoading) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = v2Theme.accentPrimary,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "正在加载高清影院片单...",
                                    color = v2Theme.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else if (errorMsg != null) {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = errorMsg!!,
                                    color = v2Theme.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TvGlassPill("切换片源", Icons.Rounded.KeyboardArrowDown, v2Theme.accentPrimary, true) {
                                        showSitePicker = true
                                    }
                                    TvGlassPill("刷新重试", Icons.Rounded.Refresh, v2Theme.accentSecondary, false) {
                                        refreshNonce++
                                    }
                                }
                            }
                        }

                        // 顶部悬浮胶囊栏（左选源 + 右订阅，与手机端一致）
                        TvFloatingTopCapsuleBar(
                            sourceName = activeSource?.name ?: "选择片源",
                            sourceCount = sources.size,
                            onOpenSourcePicker = { showSitePicker = true },
                            onOpenQrPush = onOpenQrPush,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 20.dp, start = 36.dp, end = 36.dp)
                        )
                    }
                } else {
                    TvFloatingTopCapsuleBar(
                        sourceName = activeSource?.name ?: "选择片源",
                        sourceCount = sources.size,
                        onOpenSourcePicker = { showSitePicker = true },
                        onOpenQrPush = onOpenQrPush,
                        modifier = Modifier.padding(top = 20.dp, start = 36.dp, end = 36.dp)
                    )
                }
            }

            // 2. 继续观看（显眼播放进度胶囊 + 时间戳 + 加粗高亮进度条）
            if (selectedCategoryId == null && historyItems.isNotEmpty()) {
                item(key = "tv_continue_watching") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 36.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "继续观看",
                                color = v2Theme.textPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 36.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(historyItems, key = { "${it.sourceKey}_${it.vodId}_${it.watchedAt}" }) { h ->
                                val hasDuration = h.durationMs > 0L
                                val pct = if (hasDuration) {
                                    ((h.positionMs.toFloat() / h.durationMs.toFloat()) * 100f).toInt().coerceIn(1, 100)
                                } else 0
                                val ratio = when {
                                    hasDuration -> (h.positionMs.toFloat() / h.durationMs.toFloat()).coerceIn(0.06f, 1f)
                                    h.positionMs > 0L -> 0.18f
                                    else -> 0.06f
                                }
                                val progressBadge = when {
                                    hasDuration && pct >= 98 -> "已看完"
                                    hasDuration -> "已看 ${pct}%"
                                    h.positionMs > 0L -> "已看 ${tvFormatContinueTimeMs(h.positionMs)}"
                                    else -> "刚开始"
                                }
                                val timeText = when {
                                    hasDuration && h.positionMs > 0L -> "${tvFormatContinueTimeMs(h.positionMs)} / ${tvFormatContinueTimeMs(h.durationMs)}"
                                    h.positionMs > 0L -> tvFormatContinueTimeMs(h.positionMs)
                                    else -> ""
                                }
                                val cleanTitle = remember(h.title) { SolisMediaEnricher.cleanContinueTitle(h.title).ifBlank { h.title } }
                                val cleanSub = remember(h.episodeName) { SolisMediaEnricher.cleanContinueSubtitle(h.episodeName).ifBlank { "继续播放" } }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = v2Theme.cardBg,
                                    border = BorderStroke(1.dp, v2Theme.borderColor),
                                    modifier = Modifier
                                        .width(228.dp)
                                        .height(176.dp)
                                        .tvFocusHighlight(cornerRadius = 14.dp, focusedScale = 1.07f)
                                        .clickable {
                                            onPlayVod(
                                                PlayerSession(
                                                    title = if (h.episodeName.isNotBlank()) "${h.title} - ${h.episodeName}" else h.title,
                                                    isLive = false,
                                                    sourceKey = h.sourceKey,
                                                    vodId = h.vodId,
                                                    routeName = h.routeName,
                                                    episodes = listOf(VodEpisode(h.episodeName.ifBlank { "正片" }, h.episodeUrl)),
                                                    currentIndex = 0,
                                                    directUrl = h.episodeUrl,
                                                    poster = h.poster
                                                )
                                            )
                                        }
                                ) {
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Box(modifier = Modifier.fillMaxWidth().weight(3f)) {
                                            if (h.poster.isNotBlank()) {
                                                AsyncImage(
                                                    model = buildHighResImageRequest(context, h.poster, isHero = false),
                                                    contentDescription = cleanTitle,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            0.0f to Color.Transparent,
                                                            0.42f to Color.Transparent,
                                                            1.0f to Color(0xD4060912)
                                                        )
                                                    )
                                            )
                                            // 右上角高对比度进度胶囊
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color(0xDE090D16),
                                                border = BorderStroke(1.dp, v2Theme.accentPrimary.copy(alpha = 0.85f)),
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(7.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(v2Theme.accentPrimary)
                                                    )
                                                    Text(
                                                        text = progressBadge,
                                                        color = Color(0xFFFDE68A),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                            // 底部时间戳 + 加粗高亮渐变进度条
                                            Column(
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (timeText.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = Color(0xCC090D16)
                                                    ) {
                                                        Text(
                                                            text = timeText,
                                                            color = Color.White,
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                                        )
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(6.dp)
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(Color.Black.copy(alpha = 0.65f))
                                                        .border(0.7.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(999.dp))
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(ratio)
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
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(1f)
                                                .background(v2Theme.cardBg)
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = cleanTitle,
                                                color = v2Theme.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                            )
                                            Text(
                                                text = cleanSub,
                                                color = v2Theme.accentPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. 分类胶囊条（紧贴精选片库上方，位置与手机端完全一致）
            if (!tvImmersiveHomeEnabled && categories.isNotEmpty()) {
                item(key = "tv_categories") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "cat_recommend") {
                            TvCategoryCapsule(
                                label = "推荐",
                                selected = selectedCategoryId == null,
                                onClick = { selectedCategoryId = null }
                            )
                        }
                        items(categories, key = { it.id }) { cat ->
                            TvCategoryCapsule(
                                label = cat.name,
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id }
                            )
                        }
                    }
                }
            }

            // 4. 精选片库：统一 6 列高清竖版海报墙（展示全部片单）
            if (items.isNotEmpty()) {
                val rows = items.chunked(6)
                val gridTitle = categories.firstOrNull { it.id == selectedCategoryId }?.name ?: "精选片库"
                item(key = "tv_grid_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 36.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = gridTitle,
                            color = v2Theme.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${items.size} 部影片",
                            color = v2Theme.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                itemsIndexed(rows, key = { idx, _ -> "tv_grid_row_$idx" }) { rowIdx, rowItems ->
                    if (rowIdx >= rows.size - 2 && selectedCategoryId != null && hasMore && !isLoadingMore) {
                        LaunchedEffect(rowIdx, items.size) { loadMore() }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        rowItems.forEach { vod ->
                            Box(modifier = Modifier.weight(1f)) {
                                TvPortraitPosterCard(
                                    vod = vod,
                                    onFocused = { focusedPosterItem = vod },
                                    onClick = { openVodItem(vod, autoPlay = false) }
                                )
                            }
                        }
                        repeat((6 - rowItems.size).coerceAtLeast(0)) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 大屏毛玻璃选源弹窗
        if (showSitePicker) {
            TvSitePickerDialog(
                sources = sources,
                activeSourceKey = activeSource?.key,
                onSelect = { src ->
                    persistPinnedSource(src)
                    activeSource = src
                    selectedCategoryId = null
                    showSitePicker = false
                },
                onDismiss = { showSitePicker = false }
            )
        }
    }
}


@Composable
private fun TvGlassPill(
    text: String,
    icon: ImageVector,
    accent: Color,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current
    val pillBg = when {
        highlighted && v2Theme.isLight -> accent
        highlighted -> accent.copy(alpha = 0.24f)
        else -> Color(0xFF0A101D).copy(alpha = 0.72f)
    }
    val pillText = Color.White
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = pillBg,
        border = BorderStroke(
            1.dp,
            if (highlighted) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f)
        ),
        modifier = modifier
            .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.07f)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) pillText else accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                color = pillText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 220.dp)
            )
        }
    }
}

@Composable
private fun TvGlassActionChip(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF0A101D).copy(alpha = 0.68f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        modifier = modifier
            .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.08f)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun TvCategoryCapsule(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) v2Theme.accentPrimary else Color(0xFF0A101D).copy(alpha = 0.62f),
        border = BorderStroke(
            1.dp,
            if (selected) v2Theme.accentPrimary else Color.White.copy(alpha = 0.18f)
        ),
        modifier = Modifier
            .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.07f)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) Color(0xFF04101B) else Color.White.copy(alpha = 0.9f),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun TvLandscapeCinemaCard(
    vod: VodItem,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    var focused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var resolvedPoster by remember(vod.id, vod.poster) { mutableStateOf(vod.poster) }
    var triedPosterFallback by remember(vod.id) { mutableStateOf(false) }
    LaunchedEffect(vod.id, resolvedPoster) {
        if (resolvedPoster.isBlank() && !triedPosterFallback && vod.title.isNotBlank()) {
            triedPosterFallback = true
            val meta = withContext(Dispatchers.IO) { runCatching { SolisMediaEnricher.enrichPosterFast(vod.title) }.getOrNull() }
            val next = meta?.backdropUrl?.takeIf { it.isNotBlank() } ?: meta?.posterUrl?.takeIf { it.isNotBlank() }
            if (next != null) resolvedPoster = next
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = v2Theme.cardBg,
        border = BorderStroke(1.dp, if (focused) v2Theme.accentPrimary else v2Theme.borderColor),
        modifier = Modifier
            .width(236.dp)
            .tvFocusHighlight(cornerRadius = 14.dp, focusedScale = 1.07f)
            .onFocusChanged {
                focused = it.isFocused || it.hasFocus
                if (focused) onFocused()
            }
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            AsyncImage(
                model = buildHighResImageRequest(context, resolvedPoster, isHero = false),
                contentDescription = vod.title,
                contentScale = ContentScale.Crop,
                onError = {
                    if (!triedPosterFallback && vod.title.isNotBlank()) {
                        triedPosterFallback = true
                        scope.launch {
                            val meta = withContext(Dispatchers.IO) { runCatching { SolisMediaEnricher.enrichPosterFast(vod.title) }.getOrNull() }
                            val next = meta?.posterUrl?.takeIf { it.isNotBlank() } ?: meta?.backdropUrl?.takeIf { it.isNotBlank() }
                            if (next != null && next != resolvedPoster) resolvedPoster = next
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.42f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.88f)
                        )
                    )
            )
            if (vod.remarks.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = vod.remarks,
                        color = Color(0xFFFDE68A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = vod.title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun TvPortraitPosterCard(
    vod: VodItem,
    onFocused: () -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    var focused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var resolvedPoster by remember(vod.id, vod.poster) { mutableStateOf(vod.poster) }
    var triedPosterFallback by remember(vod.id) { mutableStateOf(false) }
    LaunchedEffect(vod.id, resolvedPoster) {
        if (resolvedPoster.isBlank() && !triedPosterFallback && vod.title.isNotBlank()) {
            triedPosterFallback = true
            val meta = withContext(Dispatchers.IO) { runCatching { SolisMediaEnricher.enrichPosterFast(vod.title) }.getOrNull() }
            val next = meta?.posterUrl?.takeIf { it.isNotBlank() } ?: meta?.backdropUrl?.takeIf { it.isNotBlank() }
            if (next != null) resolvedPoster = next
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(cornerRadius = 12.dp, focusedScale = 1.06f)
            .onFocusChanged {
                focused = it.isFocused || it.hasFocus
                if (focused) onFocused()
            }
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(v2Theme.cardBg)
                .border(
                    1.dp,
                    if (focused) v2Theme.accentPrimary else v2Theme.borderColor,
                    RoundedCornerShape(12.dp)
                )
        ) {
            AsyncImage(
                model = buildHighResImageRequest(context, resolvedPoster, isHero = false),
                contentDescription = vod.title,
                contentScale = ContentScale.Crop,
                onError = {
                    if (!triedPosterFallback && vod.title.isNotBlank()) {
                        triedPosterFallback = true
                        scope.launch {
                            val meta = withContext(Dispatchers.IO) { runCatching { SolisMediaEnricher.enrichPosterFast(vod.title) }.getOrNull() }
                            val next = meta?.posterUrl?.takeIf { it.isNotBlank() } ?: meta?.backdropUrl?.takeIf { it.isNotBlank() }
                            if (next != null && next != resolvedPoster) resolvedPoster = next
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (vod.remarks.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = vod.remarks,
                        color = Color(0xFFFDE68A),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Text(
            text = vod.title,
            color = v2Theme.textPrimary,
            fontSize = 12.sp,
            fontWeight = if (focused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun TvSitePickerDialog(
    sources: List<VodSource>,
    activeSourceKey: String?,
    onSelect: (VodSource) -> Unit,
    onDismiss: () -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current
    val groups = remember(sources) {
        listOf("全部") + sources.map { it.group.ifBlank { "默认分组" } }.distinct()
    }
    // 自动记住并定位到当前正在使用的源所在分组
    val initialGroup = remember(sources, activeSourceKey) {
        val cur = sources.firstOrNull { it.key == activeSourceKey }
        cur?.group?.ifBlank { "默认分组" }?.takeIf { it in groups } ?: "全部"
    }
    var selectedGroup by remember(initialGroup) { mutableStateOf(initialGroup) }
    val filtered = remember(sources, selectedGroup) {
        if (selectedGroup == "全部") sources else sources.filter { it.group.ifBlank { "默认分组" } == selectedGroup }
    }
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val activeItemFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val activeIndexInFiltered = remember(filtered, activeSourceKey) {
        filtered.indexOfFirst { it.key == activeSourceKey }.coerceAtLeast(0)
    }

    LaunchedEffect(Unit) {
        if (filtered.isNotEmpty()) {
            runCatching { gridState.scrollToItem(activeIndexInFiltered) }
            kotlinx.coroutines.delay(90)
            runCatching { activeItemFocusRequester.requestFocus() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = v2Theme.bgElevated.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, v2Theme.borderColor),
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.82f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "切换影院站点（共 ${sources.size} 条）",
                        color = v2Theme.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    TvGlassActionChip("关闭", Icons.Rounded.Close, onClick = onDismiss)
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(groups) { grp ->
                        TvCategoryCapsule(
                            label = grp,
                            selected = selectedGroup == grp,
                            onClick = { selectedGroup = grp }
                        )
                    }
                }

                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered.size, key = { idx -> filtered[idx].key }) { idx ->
                        val src = filtered[idx]
                        val active = src.key == activeSourceKey
                        val isFocusTarget = idx == activeIndexInFiltered
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) v2Theme.accentPrimary.copy(alpha = 0.24f) else v2Theme.cardBg,
                            border = BorderStroke(
                                1.dp,
                                if (active) v2Theme.accentPrimary else v2Theme.borderColor
                            ),
                            modifier = Modifier
                                .then(if (isFocusTarget) Modifier.focusRequester(activeItemFocusRequester) else Modifier)
                                .tvFocusHighlight(cornerRadius = 12.dp, focusedScale = 1.05f)
                                .clickable { onSelect(src) }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = src.name,
                                    color = if (active) v2Theme.accentPrimary else v2Theme.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = src.group.ifBlank { "默认分组" },
                                    color = v2Theme.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * TV 2.0 大屏发现与片厂画廊（流媒体平台 + 全球片厂 + 热门豆瓣关键词，全遥控器 D-pad 友好）
 */
private data class TvStudioCardItem(val name: String, val subtitle: String, val sampleTitle: String, val color: Color)

@Composable
fun SolisTvV2DiscoverScreen(
    onBack: () -> Unit,
    onSearchKeyword: (String) -> Unit
) {
    val context = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    BackHandler(onBack = onBack)

    val studioItems = remember {
        listOf(
            TvStudioCardItem("Netflix", "怪奇物语 · 黑镜 · 鱿鱼游戏", "怪奇物语", Color(0xFFE50914)),
            TvStudioCardItem("Apple TV+", "人生切割术 · 基地 · 浩瀚苍穹", "人生切割术", Color(0xFF38BDF8)),
            TvStudioCardItem("Disney+", "曼达洛人 · 冰雪奇缘 · 疯狂动物城", "疯狂动物城", Color(0xFF2563EB)),
            TvStudioCardItem("HBO", "权力的游戏 · 最后生还者 · 龙之家族", "权力的游戏", Color(0xFF9333EA)),
            TvStudioCardItem("华纳兄弟", "沙丘 · 哈利波特 · 盗梦空间", "沙丘", Color(0xFF1D4ED8)),
            TvStudioCardItem("环球影业", "奥本海默 · 速度与激情 · 侏罗纪", "奥本海默", Color(0xFF0EA5E9)),
            TvStudioCardItem("皮克斯", "寻梦环游记 · 头脑特工队 · 飞屋环游记", "寻梦环游记", Color(0xFFF59E0B)),
            TvStudioCardItem("吉卜力", "千与千寻 · 龙猫 · 哈尔的移动城堡", "千与千寻", Color(0xFF10B981)),
            TvStudioCardItem("A24", "瞬息全宇宙 · 遗传厄运 · 月光男孩", "瞬息全宇宙", Color(0xFF64748B)),
            TvStudioCardItem("漫威影业", "复仇者联盟 · 钢铁侠 · 银河护卫队", "复仇者联盟", Color(0xFFDC2626)),
            TvStudioCardItem("DC 影业", "蝙蝠侠 · 小丑 · 正义联盟", "蝙蝠侠", Color(0xFF0284C7)),
            TvStudioCardItem("索尼影业", "蜘蛛侠：纵横宇宙 · 毒液", "蜘蛛侠：纵横宇宙", Color(0xFF4F46E5)),
            TvStudioCardItem("派拉蒙", "星际穿越 · 碟中谍 · 教父", "星际穿越", Color(0xFF0369A1)),
            TvStudioCardItem("腾讯视频", "庆余年 · 三体 · 繁花", "庆余年", Color(0xFF14B8A6)),
            TvStudioCardItem("爱奇艺", "狂飙 · 隐秘的角落 · 莲花楼", "狂飙", Color(0xFF22C55E)),
            TvStudioCardItem("哔哩哔哩", "凡人修仙传 · 灵笼 · 雾山五行", "凡人修仙传", Color(0xFFFB7299))
        )
    }

    val studioCovers = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(Unit) {
        studioItems.forEachIndexed { idx, studio ->
            launch(Dispatchers.IO) {
                if (idx > 0) kotlinx.coroutines.delay(idx * 120L)
                val meta = runCatching { SolisMediaEnricher.enrich(studio.sampleTitle) }.getOrNull()
                val poster = meta?.backdropUrl?.takeIf { it.isNotBlank() } ?: meta?.posterUrl?.takeIf { it.isNotBlank() }
                if (poster != null) {
                    withContext(Dispatchers.Main) {
                        studioCovers[studio.name] = poster
                    }
                }
            }
        }
    }

    val hotKeywords = remember {
        listOf("沙丘", "奥本海默", "庆余年", "繁花", "人生切割术", "凡人修仙传", "黑神话", "进击的巨人", "星际穿越", "流浪地球")
    }
    val discoverFirstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(90)
        runCatching { discoverFirstFocus.requestFocus() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(horizontal = 36.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TvGlassActionChip("返回首页", Icons.AutoMirrored.Rounded.ArrowBack, modifier = Modifier.focusRequester(discoverFirstFocus), onClick = onBack)
                Column {
                    Text(
                        text = "大屏发现 · 全球流媒体与影业片厂",
                        color = v2Theme.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "点选任意流媒体专区、传奇片厂或热搜词，一键聚合全站高清片源",
                        color = v2Theme.textSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("流媒体殿堂与热门片厂（16 大精选）", color = v2Theme.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                val topRow = studioItems.take(8)
                val bottomRow = studioItems.drop(8)
                listOf(topRow, bottomRow).forEach { rowItems ->
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(rowItems, key = { it.name }) { studio ->
                            val coverUrl = studioCovers[studio.name].orEmpty()
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = studio.color.copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, studio.color.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .width(248.dp)
                                    .height(134.dp)
                                    .tvFocusHighlight(cornerRadius = 18.dp, focusedScale = 1.07f)
                                    .clickable { onSearchKeyword(studio.name.substringBefore(" ")) }
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (coverUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = buildHighResImageRequest(context, coverUrl, isHero = true),
                                            contentDescription = studio.name,
                                            contentScale = ContentScale.Crop,
                                            alpha = 0.42f,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.horizontalGradient(
                                                    0.0f to studio.color.copy(alpha = 0.68f),
                                                    0.58f to v2Theme.cardBg.copy(alpha = 0.72f),
                                                    1.0f to Color(0xFF050810).copy(alpha = 0.88f)
                                                )
                                            )
                                    )
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(start = 16.dp, bottom = 14.dp, end = 92.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = studio.name,
                                            color = Color.White,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = studio.subtitle,
                                            color = Color.White.copy(alpha = 0.80f),
                                            fontSize = 11.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (coverUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = buildHighResImageRequest(context, coverUrl, isHero = false),
                                            contentDescription = studio.sampleTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .padding(end = 14.dp)
                                                .width(66.dp)
                                                .height(96.dp)
                                                .rotate(6f)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("大家都在搜", color = v2Theme.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(hotKeywords) { kw ->
                        TvCategoryCapsule(
                            label = "# $kw",
                            selected = false,
                            onClick = { onSearchKeyword(kw) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * TV 2.0 全幅剧照影院详情页（对标并超越 CatTV TV 详情页）
 * - 全屏高清剧照背景 + 发光主播放按钮 + 线路切换 + 50集分页横排选集带，100% 遥控器无障碍导航
 */
@Composable
fun SolisTvV2DetailScreen(
    detail: VodDetail,
    isLoadingRoutes: Boolean,
    onBack: () -> Unit,
    onPlayEpisode: (routeName: String, episodes: List<VodEpisode>, episodeIndex: Int) -> Unit,
    onQuickSearch: (String) -> Unit
) {
    val context = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    BackHandler(onBack = onBack)

    var selectedRouteIndex by remember(detail.id) { mutableIntStateOf(0) }
    var episodePageIndex by remember(detail.id, selectedRouteIndex) { mutableIntStateOf(0) }
    var episodeReversed by remember(detail.id, selectedRouteIndex) { mutableStateOf(false) }
    var isFav by remember(detail.id, detail.sourceKey) {
        mutableStateOf(PlayerPrefs.isFavorite(context, detail.sourceKey, detail.id))
    }
    val isShortDrama = remember(detail.sourceKey, detail.title, detail.routes, detail.description) {
        val shortRe = Regex("""(短剧|红果|微剧|河马剧场|点众|番茄短剧|快手短剧|抖音短剧|星芽|九州短剧|麦芽短剧)""")
        shortRe.containsMatchIn(detail.sourceKey) ||
            shortRe.containsMatchIn(detail.title) ||
            detail.routes.any { shortRe.containsMatchIn(it.name) } ||
            ((detail.routes.maxOfOrNull { it.episodes.size } ?: 0) >= 60 && detail.routes.any { it.name.contains("短") })
    }
    val detailPreferAnime = !isShortDrama && ((detail.routes.maxOfOrNull { it.episodes.size } ?: 0) > 45 || detail.title.contains("动画") || detail.title.contains("动漫") || detail.description.contains("动画") || detail.description.contains("动漫") || Regex("""(番剧|年番|慕兰之战)""").containsMatchIn(detail.title))
    var enriched by remember(detail.id) { mutableStateOf<EnrichedMediaMeta?>(null) }
    LaunchedEffect(detail.id, detail.title, detailPreferAnime, isShortDrama) {
        if (detail.title.isBlank() || isShortDrama) {
            enriched = null
            return@LaunchedEffect
        }
        enriched = withContext(Dispatchers.IO) { SolisMediaEnricher.enrich(detail.title, preferAnime = detailPreferAnime) }
    }

    val safeRouteIndex = selectedRouteIndex.coerceIn(0, (detail.routes.size - 1).coerceAtLeast(0))
    val activeRoute = detail.routes.getOrNull(safeRouteIndex)
    val rawEpisodes = activeRoute?.episodes ?: emptyList()
    val allEpisodes = remember(rawEpisodes, episodeReversed) { if (episodeReversed) rawEpisodes.reversed() else rawEpisodes }
    val colsPerRow = 6
    val rowsPerPage = 10
    val pageSize = colsPerRow * rowsPerPage // 6 列 × 10 行 = 60 集/页
    val totalPages = ((allEpisodes.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = episodePageIndex.coerceIn(0, totalPages - 1)
    val pageStart = safePage * pageSize
    val pageEpisodes = allEpisodes.drop(pageStart).take(pageSize)

    val playFocus = remember { FocusRequester() }
    val pageFirstEpFocus = remember { FocusRequester() }
    var focusFirstEpAfterPageChange by remember { mutableStateOf(false) }
    LaunchedEffect(detail.id) {
        runCatching { playFocus.requestFocus() }
    }
    LaunchedEffect(safePage, focusFirstEpAfterPageChange) {
        if (focusFirstEpAfterPageChange) {
            focusFirstEpAfterPageChange = false
            kotlinx.coroutines.delay(80)
            runCatching { pageFirstEpFocus.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(v2Theme.bgBase)
    ) {
        // 全屏高清剧照背景
        val detailBackdrops = remember(enriched, detail.poster) {
            buildList {
                enriched?.backdropUrl?.takeIf { it.isNotBlank() }?.let { add(it) }
                enriched?.stills.orEmpty().filter { it.isNotBlank() }.forEach { s ->
                    if (!contains(s)) add(s)
                }
                if (isEmpty() && detail.poster.isNotBlank()) add(detail.poster)
            }
        }
        var detailBgIdx by remember(detail.id, detailBackdrops.size) { mutableIntStateOf(0) }
        LaunchedEffect(detail.id, detailBackdrops.size) {
            if (detailBackdrops.size > 1) {
                while (true) {
                    delay(6000L)
                    detailBgIdx = (detailBgIdx + 1) % detailBackdrops.size
                }
            }
        }
        val activeDetailBg = detailBackdrops.getOrNull(detailBgIdx % detailBackdrops.size.coerceAtLeast(1)).orEmpty()
        Crossfade(targetState = activeDetailBg, animationSpec = tween(800), label = "tv_detail_bg_xfade") { targetBg ->
            if (targetBg.isNotBlank()) {
                AsyncImage(
                    model = buildHighResImageRequest(context, targetBg, isHero = true),
                    contentDescription = detail.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        // 双层暗角遮罩
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xFF050810).copy(alpha = 0.94f),
                        0.55f to Color(0xFF050810).copy(alpha = 0.72f),
                        1.0f to Color(0xFF050810).copy(alpha = 0.45f)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0xFF050810).copy(alpha = 0.45f),
                        0.55f to Color(0xFF050810).copy(alpha = 0.65f),
                        1.0f to Color(0xFF050810).copy(alpha = 0.96f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 40.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // 顶部返回与换源
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvGlassActionChip("返回", Icons.AutoMirrored.Rounded.ArrowBack, onClick = onBack)
                TvGlassActionChip("全站换源搜索", Icons.Rounded.Search) { onQuickSearch(detail.title) }
            }

            // 中部：左（片名 + 操作按钮）+ 右（毛玻璃剧情简介卡）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier.weight(1.15f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = detail.title,
                        color = Color.White,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = enriched
                    if (meta != null) {
                        val pills = buildList {
                            if (meta.rating.isNotBlank()) add("★ ${meta.rating}" to true)
                            if (meta.year.isNotBlank()) add(meta.year to false)
                            if (meta.area.isNotBlank()) add(meta.area to false)
                            meta.genres.take(3).forEach { g -> if (g.isNotBlank()) add(g to false) }
                        }
                        if (pills.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(pills) { (label, isRating) ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isRating) Color(0xFFF59E0B).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, if (isRating) Color(0xFFFBBF24).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.22f))
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (isRating) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.90f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = if (detail.routes.isNotEmpty()) {
                            "共 ${detail.routes.size} 条播放线路 · 当前「${activeRoute?.name ?: "默认"}」共 ${allEpisodes.size} 集"
                        } else if (isLoadingRoutes) {
                            "正在解析高清播放线路..."
                        } else {
                            "暂无可播线路，可点击右上角全站换源"
                        },
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 14.sp
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = v2Theme.accentPrimary,
                            modifier = Modifier
                                .focusRequester(playFocus)
                                .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.08f)
                                .clickable(enabled = activeRoute != null && allEpisodes.isNotEmpty()) {
                                    if (activeRoute != null && allEpisodes.isNotEmpty()) {
                                        onPlayEpisode(activeRoute.name, allEpisodes, 0)
                                    }
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = Color(0xFF04101B), modifier = Modifier.size(22.dp))
                                Text("立即播放", color = Color(0xFF04101B), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.07f)
                                .clickable {
                                    val nowFav = PlayerPrefs.toggleFavorite(
                                        context,
                                        FavoriteVod(
                                            id = detail.id,
                                            sourceKey = detail.sourceKey,
                                            title = detail.title,
                                            poster = detail.poster,
                                            savedAt = System.currentTimeMillis()
                                        )
                                    )
                                    isFav = nowFav
                                    Toast.makeText(context, if (nowFav) "已加入收藏" else "已取消收藏", Toast.LENGTH_SHORT).show()
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                    tint = if (isFav) Color(0xFFFB7185) else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isFav) "已收藏" else "收藏",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // 右侧毛玻璃简介卡
                val cleanDesc = remember(detail.description) {
                    detail.description.replace(Regex("<[^>]+>"), "").trim().ifBlank { "暂无剧情简介，点击立即播放畅享高清影院体验。" }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0A101D).copy(alpha = 0.66f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.weight(0.85f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("剧情简介", color = v2Theme.accentPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = cleanDesc,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (enriched?.cast?.isNotEmpty() == true) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("演职员表", color = v2Theme.accentPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(enriched!!.cast.take(16)) { actor ->
                            val rawRole = actor.role.trim()
                            val cleanRole = rawRole
                                .replace(Regex("^饰\\s*" + Regex.escape(actor.name) + "\\s*饰\\s*"), "饰 ")
                                .trim()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF0F172A).copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .tvFocusHighlight(cornerRadius = 14.dp, focusedScale = 1.06f)
                                    .clickable { onQuickSearch(actor.name) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    if (actor.avatarUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = buildHighResImageRequest(context, actor.avatarUrl, isHero = false),
                                            contentDescription = actor.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(v2Theme.accentPrimary.copy(alpha = 0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = actor.name.take(1),
                                                color = Color.White,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = actor.name,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (cleanRole.isNotBlank()) {
                                            Text(
                                                text = cleanRole,
                                                color = Color.White.copy(alpha = 0.68f),
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 下部：线路切换 + 40集分段 + 横向剧集卡片带
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (detail.routes.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(detail.routes) { idx, route ->
                            TvCategoryCapsule(
                                label = "${route.name} (${route.episodes.size})",
                                selected = idx == safeRouteIndex,
                                onClick = {
                                    selectedRouteIndex = idx
                                    episodePageIndex = 0
                                }
                            )
                        }
                    }
                }

                if (totalPages > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(totalPages) { p ->
                            val start = p * pageSize + 1
                            val end = ((p + 1) * pageSize).coerceAtMost(allEpisodes.size)
                            TvCategoryCapsule(
                                label = "$start-$end",
                                selected = p == safePage,
                                onClick = { episodePageIndex = p }
                            )
                        }
                    }
                }

                if (pageEpisodes.isNotEmpty()) {
                    var epThumbMode by remember {
                        mutableStateOf(
                            context.getSharedPreferences("solis_tv_pin_prefs", android.content.Context.MODE_PRIVATE)
                                .getBoolean("tv_ep_thumb_mode", true)
                        )
                    }
                    val detailStills = remember(enriched) { enriched?.stills.orEmpty().filter { it.isNotBlank() } }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(16.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(v2Theme.accentPrimary)
                                )
                                Text(
                            text = "选集列表（共 ${allEpisodes.size} 集）",
                            color = v2Theme.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TvCategoryCapsule(
                                    label = if (episodeReversed) "倒序" else "正序",
                                    selected = episodeReversed,
                                    onClick = {
                                        episodeReversed = !episodeReversed
                                        episodePageIndex = 0
                                    }
                                )
                                TvCategoryCapsule(
                            label = if (epThumbMode) "缩略图模式" else "精简网格",
                            selected = epThumbMode,
                            onClick = {
                                epThumbMode = !epThumbMode
                                context.getSharedPreferences("solis_tv_pin_prefs", android.content.Context.MODE_PRIVATE)
                                    .edit().putBoolean("tv_ep_thumb_mode", epThumbMode).apply()
                            }
                        )
                            }
                    }
                    val epRows = remember(pageEpisodes) { pageEpisodes.chunked(colsPerRow) }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        epRows.forEachIndexed { rowIdx, rowItems ->
                            val isLastRow = rowIdx == epRows.lastIndex
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEachIndexed { colIdx, ep ->
                                    val localIdx = rowIdx * colsPerRow + colIdx
                                    val realIdx = pageStart + localIdx
                                    val isFirstItem = localIdx == 0
                                    val isLastItem = localIdx == pageEpisodes.lastIndex
                                    val pageNavModifier = Modifier
                                        .then(if (isFirstItem) Modifier.focusRequester(pageFirstEpFocus) else Modifier)
                                        .onPreviewKeyEvent { keyEvent ->
                                            if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                            when (keyEvent.key) {
                                                Key.DirectionDown -> {
                                                    if (isLastRow && safePage < totalPages - 1) {
                                                        focusFirstEpAfterPageChange = true
                                                        episodePageIndex = safePage + 1
                                                        true
                                                    } else false
                                                }
                                                Key.DirectionRight -> {
                                                    if (isLastItem && safePage < totalPages - 1) {
                                                        focusFirstEpAfterPageChange = true
                                                        episodePageIndex = safePage + 1
                                                        true
                                                    } else false
                                                }
                                                Key.DirectionLeft -> {
                                                    if (isFirstItem && safePage > 0) {
                                                        focusFirstEpAfterPageChange = true
                                                        episodePageIndex = safePage - 1
                                                        true
                                                    } else false
                                                }
                                                else -> false
                                            }
                                        }

                                    if (epThumbMode) {
                                        val thumbUrl = detailStills.getOrNull(realIdx)?.takeIf { it.isNotBlank() } ?: (enriched?.backdropUrl?.takeIf { it.isNotBlank() } ?: detail.poster)
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = v2Theme.cardBg,
                                            border = BorderStroke(1.dp, v2Theme.borderColor),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(94.dp)
                                                .then(pageNavModifier)
                                                .tvFocusHighlight(cornerRadius = 14.dp, focusedScale = 1.06f)
                                                .clickable {
                                                    if (activeRoute != null) {
                                                        onPlayEpisode(activeRoute.name, allEpisodes, realIdx)
                                                    }
                                                }
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize()) {
                                                if (thumbUrl.isNotBlank()) {
                                                    AsyncImage(
                                                        model = buildHighResImageRequest(context, thumbUrl, isHero = false),
                                                        contentDescription = ep.name,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                0.0f to Color.Transparent,
                                                                0.45f to Color(0x55060912),
                                                                1.0f to Color(0xE6050810)
                                                            )
                                                        )
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = Color(0xAA080D18),
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PlayArrow,
                                                        contentDescription = null,
                                                        tint = v2Theme.accentPrimary,
                                                        modifier = Modifier.padding(3.dp).size(13.dp)
                                                    )
                                                }
                                                Text(
                                                    text = ep.name.ifBlank { "第 ${realIdx + 1} 集" },
                                                    color = Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFF0F172A).copy(alpha = 0.82f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .then(pageNavModifier)
                                                .tvFocusHighlight(cornerRadius = 12.dp, focusedScale = 1.06f)
                                                .clickable {
                                                    if (activeRoute != null) {
                                                        onPlayEpisode(activeRoute.name, allEpisodes, realIdx)
                                                    }
                                                }
                                        ) {
                                            val (epLabel, badge) = remember(ep.name, realIdx) { SolisMediaEnricher.cleanEpisodeLabel(ep.name, realIdx) }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)
                                            ) {
                                                Text(
                                                    text = epLabel,
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (badge.isNotBlank()) {
                                                    Spacer(Modifier.width(4.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = v2Theme.accentPrimary.copy(alpha = 0.25f)
                                                    ) {
                                                        Text(
                                                            text = badge,
                                                            color = v2Theme.accentPrimary,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                repeat(colsPerRow - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * TV 2.0 液态玻璃设置中心（零 TextField 焦点陷阱，100% 遥控器 D-pad 顺畅操作）
 */
object SolisTvPageTransitionPrefs {
    private const val PREFS_NAME = "solis_tv_pin_prefs"
    private const val KEY_TX = "tv_page_transition"
    var version by mutableIntStateOf(0)

    fun get(ctx: android.content.Context): String =
        ctx.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getString(KEY_TX, "follow_theme")
            ?.takeIf { it in setOf("follow_theme", "slide_fade", "scale_bloom", "cyber_snap", "editorial_dissolve") }
            ?: "follow_theme"

    fun set(ctx: android.content.Context, value: String) {
        ctx.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit().putString(KEY_TX, value).apply()
        version += 1
    }
}

@Composable
fun SolisTvV2SettingsScreen(
    themeName: String,
    fontScale: Float,
    onThemeChange: (String) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onOpenQrPush: () -> Unit,
    onRefreshSources: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)

    var activeSection by remember { mutableIntStateOf(0) } // 0:外观 1:播放 2:订阅推源 3:系统
    var sourceCount by remember { mutableIntStateOf(0) }
    var mediaServerKindToAdd by remember { mutableStateOf<String?>(null) }
    var audioPassthrough by remember { mutableStateOf(PlayerPrefs.getAudioPassthrough(context)) }
    var playerEngine by remember { mutableStateOf(PlayerPrefs.getPlayerEngine(context)) }
    var defaultSpeed by remember { mutableStateOf(PlayerPrefs.getDefaultSpeed(context)) }
    var skipIntroSec by remember { mutableIntStateOf(PlayerPrefs.getSkipIntroSec(context)) }
    var skipOutroSec by remember { mutableIntStateOf(PlayerPrefs.getSkipOutroSec(context)) }
    var autoNextEp by remember { mutableStateOf(PlayerPrefs.getAutoNext(context)) }
    var bgScrimAlpha by remember { mutableStateOf(SolisBgPrefs.getBgScrimAlpha(context)) }
    var runtimeSummary by remember { mutableStateOf("正在检测运行组件...") }
    val appVer = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }.getOrDefault("2.0")
    }
    val settingsFirstTabFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(90)
        runCatching { settingsFirstTabFocus.requestFocus() }
    }

    LaunchedEffect(Unit) {
        sourceCount = withContext(Dispatchers.IO) { fetchVodSourcesV2().size }
        runtimeSummary = withContext(Dispatchers.IO) {
            runCatching {
                val raw = SolisNative.call("list_runtime_components", JSONObject())
                val root = (raw as? JSONObject) ?: runCatching { JSONObject(raw?.toString().orEmpty()) }.getOrNull() ?: JSONObject()
                val arr = root.optJSONArray("bridges") ?: root.optJSONArray("components") ?: root.optJSONArray("items")
                if (arr != null) {
                    var ready = 0
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val ok = obj.optBoolean("installed", false) || obj.optBoolean("ready", false) || obj.optString("status") == "ready"
                        if (ok) ready++
                    }
                    "已就绪 $ready / ${arr.length()} 个核心运行组件"
                } else {
                    "运行组件状态已同步"
                }
            }.getOrDefault("暂未获取到运行组件状态")
        }
    }

    val allThemes = remember {
        (SOLIS_V2_DARK_THEME_IDS + SOLIS_V2_LIGHT_THEME_IDS).map { resolveSolisV2VisualTheme(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(horizontal = 36.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 顶栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TvGlassActionChip("返回首页", Icons.AutoMirrored.Rounded.ArrowBack, onClick = onBack)
                Text(
                    text = "曜影 TV 2.0 设置中心",
                    color = v2Theme.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Text(
                text = "v$appVer · 已载入 $sourceCount 条片源",
                color = v2Theme.textSecondary,
                fontSize = 13.sp
            )
        }

        // 4 分区遥控器胶囊导航
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(
                Triple(0, "外观与主题", Icons.Rounded.Palette),
                Triple(1, "播放与引擎", Icons.Rounded.Tune),
                Triple(2, "订阅与推源", Icons.Rounded.QrCode2),
                Triple(3, "系统与缓存", Icons.Rounded.CleaningServices)
            ).forEach { (idx, title, icon) ->
                TvGlassPill(
                    text = title,
                    icon = icon,
                    accent = v2Theme.accentPrimary,
                    highlighted = activeSection == idx,
                    onClick = { activeSection = idx },
                    modifier = if (idx == 0) Modifier.focusRequester(settingsFirstTabFocus) else Modifier
                )
            }
        }

        // 分区内容
        AnimatedContent(
            targetState = activeSection,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "tv_settings_panel",
            modifier = Modifier.weight(1f)
        ) { section ->
            when (section) {
                0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item {
                        Text("全维度影院主题（6 深色 + 4 浅色 · 即时生效）", color = v2Theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(allThemes, key = { it.id }) { spec ->
                                val selected = spec.id == themeName
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = spec.cardBg,
                                    border = BorderStroke(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) spec.accentPrimary else spec.borderColor
                                    ),
                                    modifier = Modifier
                                        .width(156.dp)
                                        .tvFocusHighlight(cornerRadius = 16.dp, focusedScale = 1.07f)
                                        .clickable { onThemeChange(spec.id) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.linearGradient(listOf(spec.accentPrimary, spec.accentSecondary))
                                                    )
                                            )
                                            if (selected) {
                                                Icon(Icons.Rounded.Check, null, tint = spec.accentPrimary, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        Text(spec.name, color = spec.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        Text(spec.styleTag, color = spec.textSecondary, fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("动态极光背景通透度", color = v2Theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(
                                    0.58f to "58% 极致通透",
                                    0.76f to "76% 均衡磨砂",
                                    0.88f to "88% 深邃沉浸"
                                ).forEach { (alpha, label) ->
                                    TvCategoryCapsule(
                                        label = label,
                                        selected = kotlin.math.abs(bgScrimAlpha - alpha) < 0.05f,
                                        onClick = {
                                            bgScrimAlpha = alpha
                                            SolisBgPrefs.setBgScrimAlpha(context, alpha)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text("海报入场动效", color = v2Theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(SolisPosterEntrance.entries) { style ->
                                TvCategoryCapsule(
                                    label = style.label,
                                    selected = SolisV2Prefs.posterEntrance == style,
                                    onClick = { SolisV2Prefs.setPosterEntrance(context, style) }
                                )
                            }
                        }
                    }

                    item {
                        Text("入场动画时长", color = v2Theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    item {
                        val entranceVer = SolisEntrancePrefs.version
                        val currentDurationMs = remember(entranceVer) { SolisEntrancePrefs.getDurationMs(context) }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(listOf(300, 500, 600, 800, 1000)) { ms ->
                                TvCategoryCapsule(
                                    label = "${ms}ms",
                                    selected = currentDurationMs == ms,
                                    onClick = { SolisEntrancePrefs.setDurationMs(context, ms) }
                                )
                            }
                        }
                    }

                    item {
                        Text("起播加载特效（跟随主题 + 8 款手选特效）", color = v2Theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    item {
                        val launchEffectVer = SolisLaunchEffectPrefs.version
                        val currentEffectId = remember(launchEffectVer) { SolisLaunchEffectPrefs.getEffectId(context) }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(SolisLaunchEffectOption.entries) { opt ->
                                TvCategoryCapsule(
                                    label = opt.label,
                                    selected = currentEffectId == opt.id,
                                    onClick = { SolisLaunchEffectPrefs.setEffectId(context, opt.id) }
                                )
                            }
                        }
                    }

                    item {
                        val tvTxVer = SolisTvPageTransitionPrefs.version
                        val curTvTx = remember(tvTxVer) { SolisTvPageTransitionPrefs.get(context) }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("页面过渡特效（切换页面动效 · 即时生效）", color = v2Theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(
                                    listOf(
                                        "follow_theme" to "跟随主题",
                                        "slide_fade" to "丝滑推移",
                                        "scale_bloom" to "景深绽放",
                                        "cyber_snap" to "赛博瞬切",
                                        "editorial_dissolve" to "胶片溶入"
                                    )
                                ) { (tid, tlabel) ->
                                    TvCategoryCapsule(
                                        label = tlabel,
                                        selected = curTvTx == tid,
                                        onClick = { SolisTvPageTransitionPrefs.set(context, tid) }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            TvToggleSettingCard(
                                title = "液态玻璃材质",
                                subtitle = if (SolisV2Prefs.liquidGlassEnabled) {
                                    val tier = when {
                                        SolisV2Prefs.glassOpacity <= 0.62f -> "通透"
                                        SolisV2Prefs.glassOpacity <= 0.80f -> "适中"
                                        else -> "浓郁"
                                    }
                                    "已开启 · $tier（低配盒子可关闭提速）"
                                } else "已关闭 · 极致流畅省电",
                                checked = SolisV2Prefs.liquidGlassEnabled,
                                onToggle = { SolisV2Prefs.setLiquidGlassEnabled(context, !SolisV2Prefs.liquidGlassEnabled) },
                                modifier = Modifier.weight(1f)
                            )
                            TvToggleSettingCard(
                                title = "玻璃通透档位",
                                subtitle = when {
                                    SolisV2Prefs.glassOpacity <= 0.62f -> "当前：通透（点击循环切换）"
                                    SolisV2Prefs.glassOpacity <= 0.80f -> "当前：适中（点击循环切换）"
                                    else -> "当前：浓郁（点击循环切换）"
                                },
                                checked = SolisV2Prefs.liquidGlassEnabled,
                                onToggle = {
                                    val nextAlpha = when {
                                        SolisV2Prefs.glassOpacity <= 0.62f -> 0.76f
                                        SolisV2Prefs.glassOpacity <= 0.80f -> 0.90f
                                        else -> 0.56f
                                    }
                                    SolisV2Prefs.setGlassOpacity(context, nextAlpha)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            TvToggleSettingCard(
                                title = "OLED 纯黑视界",
                                subtitle = if (SolisV2Prefs.oledPureBlack) "已开启 · 关闭动态背景更省电" else "已关闭 · 10 套极光氛围动态背景",
                                checked = SolisV2Prefs.oledPureBlack,
                                onToggle = { SolisV2Prefs.setOledPureBlack(context, !SolisV2Prefs.oledPureBlack) },
                                modifier = Modifier.weight(1f)
                            )
                            TvToggleSettingCard(
                                title = "字号缩放",
                                subtitle = "当前 ${String.format("%.1fx", fontScale)}（点击切换）",
                                checked = fontScale > 1.01f,
                                onToggle = {
                                    val next = when {
                                        fontScale < 1.05f -> 1.1f
                                        fontScale < 1.15f -> 1.2f
                                        else -> 1.0f
                                    }
                                    onFontScaleChange(next)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        val homeLayoutVer = SolisHomeLayoutState.version
                        val immersiveHomeEnabled = remember(homeLayoutVer) { PlayerPrefs.isImmersiveHomeEnabled(context) }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            TvToggleSettingCard(
                                title = "沉浸式首页轮播",
                                subtitle = if (immersiveHomeEnabled) "已开启 · 首页顶部展示巨幕轮播大图" else "已关闭 · 收起大卡直接展示继续观看与片库",
                                checked = immersiveHomeEnabled,
                                onToggle = {
                                    PlayerPrefs.setImmersiveHomeEnabled(context, !immersiveHomeEnabled)
                                    SolisHomeLayoutState.version += 1
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                1 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        val engineLabel = when (playerEngine) {
                            "exo" -> "ExoPlayer 硬件优先"
                            "mpv" -> "MPV 全格式软硬解"
                            else -> "智能切换（推荐）"
                        }
                        TvToggleSettingCard(
                            title = "默认播放解码引擎",
                            subtitle = "当前：$engineLabel（点击循环切换）",
                            checked = playerEngine != "auto",
                            onToggle = {
                                val next = when (playerEngine) {
                                    "auto" -> "exo"
                                    "exo" -> "mpv"
                                    else -> "auto"
                                }
                                playerEngine = next
                                PlayerPrefs.setPlayerEngine(context, next)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TvToggleSettingCard(
                            title = "默认播放倍速",
                            subtitle = "当前：${String.format("%.2fx", defaultSpeed).replace(".00x", ".0x")}（点击循环切换）",
                            checked = defaultSpeed > 1.01f,
                            onToggle = {
                                val next = when {
                                    defaultSpeed < 1.15f -> 1.25f
                                    defaultSpeed < 1.4f -> 1.5f
                                    defaultSpeed < 1.8f -> 2.0f
                                    else -> 1.0f
                                }
                                defaultSpeed = next
                                PlayerPrefs.setDefaultSpeed(context, next)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvToggleSettingCard(
                            title = "自动跳过片头",
                            subtitle = if (skipIntroSec > 0) "当前：跳过前 ${skipIntroSec} 秒（点击切换）" else "已关闭（点击设为 60 / 90 / 120 秒）",
                            checked = skipIntroSec > 0,
                            onToggle = {
                                val next = when (skipIntroSec) {
                                    0 -> 60
                                    60 -> 90
                                    90 -> 120
                                    else -> 0
                                }
                                skipIntroSec = next
                                PlayerPrefs.setSkipIntroSec(context, next)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TvToggleSettingCard(
                            title = "自动跳过片尾",
                            subtitle = if (skipOutroSec > 0) "当前：提前 ${skipOutroSec} 秒切集（点击切换）" else "已关闭（点击设为 60 / 90 / 120 秒）",
                            checked = skipOutroSec > 0,
                            onToggle = {
                                val next = when (skipOutroSec) {
                                    0 -> 60
                                    60 -> 90
                                    90 -> 120
                                    else -> 0
                                }
                                skipOutroSec = next
                                PlayerPrefs.setSkipOutroSec(context, next)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvToggleSettingCard(
                            title = "剧集自动连播下一集",
                            subtitle = if (autoNextEp) "已开启 · 当前集播完自动衔接下一集" else "已关闭 · 播完后停留在当前集",
                            checked = autoNextEp,
                            onToggle = {
                                val next = !autoNextEp
                                autoNextEp = next
                                PlayerPrefs.setAutoNext(context, next)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TvToggleSettingCard(
                            title = "音频源码直通（Audio Passthrough）",
                            subtitle = if (audioPassthrough) "已开启 · 杜比/DTS 源码直通功放输出" else "已关闭 · 由电视/系统本地解码",
                            checked = audioPassthrough,
                            onToggle = {
                                val next = !audioPassthrough
                                audioPassthrough = next
                                PlayerPrefs.setAudioPassthrough(context, next)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvToggleSettingCard(
                            title = "播放器池预热（秒开引擎）",
                            subtitle = if (SolisV2Prefs.prewarmEnabled) "已开启 · 后台常驻热启 ExoPlayer" else "已关闭 · 按需初始化",
                            checked = SolisV2Prefs.prewarmEnabled,
                            onToggle = { SolisV2Prefs.setPrewarmEnabled(context, !SolisV2Prefs.prewarmEnabled) },
                            modifier = Modifier.weight(1f)
                        )
                        TvToggleSettingCard(
                            title = "4K 硬件隧道解码",
                            subtitle = if (SolisV2Prefs.tunnelingEnabled) "已开启 · 低抖动 4K HDR 硬件直通" else "已关闭 · 标准硬件解码",
                            checked = SolisV2Prefs.tunnelingEnabled,
                            onToggle = { SolisV2Prefs.setTunnelingEnabled(context, !SolisV2Prefs.tunnelingEnabled) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        TvToggleSettingCard(
                            title = "M3U8 智能去广告",
                            subtitle = if (SolisV2Prefs.m3u8AdFilterEnabled) "已开启 · 自动剔除切片插播广告" else "已关闭",
                            checked = SolisV2Prefs.m3u8AdFilterEnabled,
                            onToggle = { SolisV2Prefs.setM3u8AdFilterEnabled(context, !SolisV2Prefs.m3u8AdFilterEnabled) },
                            modifier = Modifier.weight(1f)
                        )
                        TvToggleSettingCard(
                            title = "影院媒体技术徽章",
                            subtitle = if (SolisV2Prefs.showMediaBadges) "已开启 · 显示 4K / HDR / 杜比标识" else "已关闭",
                            checked = SolisV2Prefs.showMediaBadges,
                            onToggle = { SolisV2Prefs.setShowMediaBadges(context, !SolisV2Prefs.showMediaBadges) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                2 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("私有媒体库（Emby / Jellyfin / Plex / WebDAV）", color = v2Theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(
                            Triple("emby", "Emby", Color(0xFF22C55E)),
                            Triple("jellyfin", "Jellyfin", Color(0xFF9333EA)),
                            Triple("plex", "Plex", Color(0xFFF59E0B)),
                            Triple("webdav", "WebDAV", Color(0xFF3B82F6))
                        ).forEach { (kind, label, color) ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (v2Theme.isLight) color.copy(alpha = 0.14f) else color.copy(alpha = 0.18f),
                                border = BorderStroke(1.2.dp, color.copy(alpha = if (v2Theme.isLight) 0.55f else 0.65f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .tvFocusHighlight(cornerRadius = 16.dp, focusedScale = 1.05f)
                                    .clickable { mediaServerKindToAdd = kind }
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(label, color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                                    Text("点击添加服务器", color = if (v2Theme.isLight) v2Theme.textSecondary else Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = v2Theme.accentPrimary.copy(alpha = 0.16f),
                        border = BorderStroke(1.5.dp, v2Theme.accentPrimary.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusHighlight(cornerRadius = 18.dp, focusedScale = 1.03f)
                            .clickable(onClick = onOpenQrPush)
                    ) {
                        Row(
                            modifier = Modifier.padding(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            Icon(Icons.Rounded.QrCode2, null, tint = v2Theme.accentPrimary, modifier = Modifier.size(44.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("手机扫码推送订阅源 / 恢复云备份", color = v2Theme.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                Text("免遥控器打字！同一局域网下手机浏览器扫码即可一键推送 TVBox 订阅链接与网盘 Cookie", color = v2Theme.textSecondary, fontSize = 13.sp)
                            }
                        }
                    }

                    TvToggleSettingCard(
                        title = "刷新全部已导入片源（当前 $sourceCount 条）",
                        subtitle = "重新读取本地与订阅仓库配置并刷新首页",
                        checked = sourceCount > 0,
                        onToggle = {
                            onRefreshSources()
                            scope.launch {
                                sourceCount = withContext(Dispatchers.IO) { fetchVodSourcesV2().size }
                                Toast.makeText(context, "已刷新片源，共 $sourceCount 条可用", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // TV 版订阅源管理：按分组/订阅源折叠展示全部源（默认全部收起，按需点击展开，支持整组删除与单条删除）
                    var managedSources by remember { mutableStateOf<List<List<String>>>(emptyList()) } // [id, name, kind, group]
                    var sourceFilter by remember { mutableStateOf("vod") } // all / vod / live / music
                    var expandedGroups by remember { mutableStateOf<Set<String>>(emptySet()) }
                    var manageReloadTick by remember { mutableIntStateOf(0) }
                    LaunchedEffect(manageReloadTick) {
                        managedSources = withContext(Dispatchers.IO) {
                            val out = ArrayList<List<String>>()
                            runCatching {
                                val raw = SolisNative.call("list_sources")
                                val arr = (raw as? org.json.JSONArray)
                                    ?: (raw as? JSONObject)?.optJSONArray("sources")
                                    ?: (raw as? JSONObject)?.optJSONArray("items")
                                    ?: runCatching { org.json.JSONArray(raw?.toString().orEmpty()) }.getOrNull()
                                    ?: org.json.JSONArray()
                                for (i in 0 until arr.length()) {
                                    val obj = arr.optJSONObject(i) ?: continue
                                    val id = obj.optString("id").ifBlank { obj.optString("key") }
                                    val name = obj.optString("name").ifBlank { id }
                                    val group = obj.optString("group_name").ifBlank { obj.optString("group").ifBlank { "默认订阅" } }
                                    val stype = obj.optString("source_type").ifBlank { obj.optString("kind").ifBlank { obj.optString("type", "vod") } }
                                    val isMusic = com.solisreel.android.isAudioMusicSource(name, group, id, stype)
                                    val kind = if (isMusic) "music" else "vod"
                                    if (id.isNotBlank()) out.add(listOf(id, name, kind, group))
                                }
                            }
                            runCatching {
                                val rawL = SolisNative.call("list_lives")
                                val arrL = (rawL as? org.json.JSONArray)
                                    ?: (rawL as? JSONObject)?.optJSONArray("lives")
                                    ?: (rawL as? JSONObject)?.optJSONArray("items")
                                    ?: runCatching { org.json.JSONArray(rawL?.toString().orEmpty()) }.getOrNull()
                                    ?: org.json.JSONArray()
                                for (i in 0 until arrL.length()) {
                                    val obj = arrL.optJSONObject(i) ?: continue
                                    val id = obj.optString("id").ifBlank { obj.optString("key") }
                                    val name = obj.optString("name").ifBlank { id }
                                    val group = obj.optString("group_name").ifBlank { "IPTV 直播源" }
                                    if (id.isNotBlank()) out.add(listOf(id, name, "live", group))
                                }
                            }
                            out
                        }
                        sourceCount = managedSources.size
                    }
                    val filteredManaged = remember(managedSources, sourceFilter) {
                        when (sourceFilter) {
                            "live" -> managedSources.filter { it[2] == "live" }
                            "music" -> managedSources.filter { it[2] == "music" }
                            "vod" -> managedSources.filter { it[2] == "vod" }
                            else -> managedSources
                        }
                    }
                    val groupedManaged = remember(filteredManaged) {
                        filteredManaged.groupBy { it[3] }.entries.toList()
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "已导入订阅管理（${groupedManaged.size} 个订阅源 · 共 ${filteredManaged.size} 条线路）",
                            color = v2Theme.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Triple("vod", "影视", Icons.Rounded.Explore),
                                Triple("live", "直播", Icons.Rounded.LiveTv),
                                Triple("music", "音乐", Icons.Rounded.MusicNote),
                                Triple("all", "全部", Icons.Rounded.Home)
                            ).forEach { (k, lbl, ic) ->
                                TvGlassPill(
                                    text = lbl,
                                    icon = ic,
                                    accent = v2Theme.accentPrimary,
                                    highlighted = sourceFilter == k,
                                    onClick = {
                                        sourceFilter = k
                                        expandedGroups = emptySet()
                                    }
                                )
                            }
                        }
                    }

                    if (groupedManaged.isEmpty()) {
                        Text(
                            text = "当前分类暂无已导入订阅源，可点击上方「手机扫码推送订阅源」导入。",
                            color = v2Theme.textSecondary,
                            fontSize = 13.sp
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            groupedManaged.forEach { (grpName, grpItems) ->
                                val isExpanded = grpName in expandedGroups
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isExpanded) v2Theme.accentPrimary.copy(alpha = 0.12f) else v2Theme.cardBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isExpanded) v2Theme.accentPrimary.copy(alpha = 0.55f) else v2Theme.borderColor
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.Transparent,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 12.dp)
                                                .tvFocusHighlight(cornerRadius = 10.dp, focusedScale = 1.02f)
                                                .clickable {
                                                    expandedGroups = if (isExpanded) expandedGroups - grpName else expandedGroups + grpName
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text(
                                                    text = if (isExpanded) "▾" else "▸",
                                                    color = v2Theme.accentPrimary,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                Column {
                                                    Text(
                                                        text = grpName,
                                                        color = v2Theme.textPrimary,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "包含 ${grpItems.size} 条线路 · 点击${if (isExpanded) "收起" else "展开查看"}",
                                                        color = v2Theme.textSecondary,
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color(0xFFEF4444).copy(alpha = 0.22f),
                                            border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.65f)),
                                            modifier = Modifier
                                                .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.08f)
                                                .clickable {
                                                    scope.launch {
                                                        withContext(Dispatchers.IO) {
                                                            grpItems.forEach { item ->
                                                                runCatching {
                                                                    val cmd = if (item[2] == "live") "remove_live" else "remove_source"
                                                                    SolisNative.call(cmd, JSONObject().put("id", item[0]))
                                                                }
                                                            }
                                                        }
                                                        expandedGroups = expandedGroups - grpName
                                                        manageReloadTick++
                                                        onRefreshSources()
                                                        Toast.makeText(context, "已删除整个订阅：$grpName（${grpItems.size} 条）", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                        ) {
                                            Text(
                                                text = "整组删除",
                                                color = if (v2Theme.isLight) Color(0xFFB91C1C) else Color(0xFFFCA5A5),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }

                                if (isExpanded) {
                                    Column(
                                        modifier = Modifier.padding(start = 24.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        grpItems.forEach { item ->
                                            val sid = item[0]
                                            val sname = item[1]
                                            val skind = item[2]
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = v2Theme.cardBg.copy(alpha = 0.78f),
                                                border = BorderStroke(1.dp, v2Theme.borderColor),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = sname,
                                                        color = v2Theme.textPrimary,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = Color(0xFFEF4444).copy(alpha = 0.18f),
                                                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.55f)),
                                                        modifier = Modifier
                                                            .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.08f)
                                                            .clickable {
                                                                scope.launch {
                                                                    withContext(Dispatchers.IO) {
                                                                        runCatching {
                                                                            val cmd = if (skind == "live") "remove_live" else "remove_source"
                                                                            SolisNative.call(cmd, JSONObject().put("id", sid))
                                                                        }
                                                                    }
                                                                    manageReloadTick++
                                                                    onRefreshSources()
                                                                    Toast.makeText(context, "已删除：$sname", Toast.LENGTH_SHORT).show()
                                                                }
                                                            }
                                                    ) {
                                                        Text(
                                                            text = "删除",
                                                            color = if (v2Theme.isLight) Color(0xFFB91C1C) else Color(0xFFFCA5A5),
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    TvToggleSettingCard(
                        title = "清理图片与临时缓存",
                        subtitle = "释放 Coil 海报磁盘缓存与临时解析文件（不影响订阅与收藏）",
                        checked = false,
                        onToggle = {
                            scope.launch(Dispatchers.IO) {
                                runCatching { context.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(context, "缓存已清理完成", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = v2Theme.cardBg,
                        border = BorderStroke(1.dp, v2Theme.borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("SolisReel 曜影 TV 2.0", color = v2Theme.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("版本号：v$appVer · 全幅影院架构 · 双核 ExoPlayer / MPV 引擎", color = v2Theme.textSecondary, fontSize = 13.sp)
                            Text("运行组件：$runtimeSummary", color = v2Theme.accentPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
    mediaServerKindToAdd?.let { initKind ->
        MediaServerAddDialog(
            initialKind = initKind,
            onDismiss = { mediaServerKindToAdd = null },
            onAdded = {
                mediaServerKindToAdd = null
                onRefreshSources()
            }
        )
    }
}

@Composable
private fun TvToggleSettingCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val v2Theme = LocalSolisV2Theme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = v2Theme.cardBg,
        border = BorderStroke(1.dp, if (checked) v2Theme.accentPrimary.copy(alpha = 0.55f) else v2Theme.borderColor),
        modifier = modifier
            .tvFocusHighlight(cornerRadius = 16.dp, focusedScale = 1.04f)
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(title, color = v2Theme.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = v2Theme.textSecondary, fontSize = 12.sp, maxLines = 2)
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (checked) v2Theme.accentPrimary else if (v2Theme.isLight) Color(0xFF0F172A).copy(alpha = 0.10f) else Color.White.copy(alpha = 0.14f)
            ) {
                Text(
                    text = if (checked) "开启" else "关闭",
                    color = if (checked) (if (v2Theme.isLight) Color.White else Color(0xFF04101B)) else v2Theme.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/**
 * TV 2.0 透明背景悬浮侧边栏（绝对浮于页面上方，不挤压内容区；遥控器无操作 4 秒自动隐藏，按菜单/左键或获得焦点自动弹出）
 */
@Composable
fun SolisTvV2FloatingRail(
    visible: Boolean,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenMusic: () -> Unit,
    onOpenQrPush: () -> Unit,
    onInteraction: () -> Unit,
    onRequestShow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val v2Theme = LocalSolisV2Theme.current
    val navItems = remember {
        listOf(
            Triple(0, "首页", Icons.Rounded.Home),
            Triple(5, "发现", Icons.Rounded.Explore),
            Triple(1, "搜索", Icons.Rounded.Search),
            Triple(2, "直播", Icons.Rounded.LiveTv),
            Triple(3, "历史", Icons.Rounded.History),
            Triple(-1, "音乐", Icons.Rounded.MusicNote),
            Triple(-2, "推源", Icons.Rounded.QrCode2),
            Triple(4, "设置", Icons.Rounded.Settings)
        )
    }
    val railRequesters = remember { navItems.associate { it.first to FocusRequester() } }
    LaunchedEffect(visible) {
        if (visible) {
            kotlinx.coroutines.delay(70)
            runCatching { (railRequesters[selectedTab] ?: railRequesters[0])?.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(start = 10.dp, top = 16.dp, bottom = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        // 收起态：左边缘极细微光提示条（遥控器移到最左即可唤醒弹出）
        if (!visible) {
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(84.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(v2Theme.accentPrimary.copy(alpha = 0.55f))
                    .onFocusChanged { if (it.isFocused || it.hasFocus) onRequestShow() }
                    .clickable { onRequestShow() }
            )
        }
             androidx.compose.animation.AnimatedVisibility(
            visible = visible,
            enter = androidx.compose.animation.slideInHorizontally { -it } + fadeIn(tween(200)),
            exit = androidx.compose.animation.slideOutHorizontally { -it } + fadeOut(tween(180))
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF070D1A).copy(alpha = 0.86f),
                border = BorderStroke(
                    1.2.dp,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.28f),
                            v2Theme.accentPrimary.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    )
                ),
                shadowElevation = 18.dp
            ) {
                Column(
                    modifier = Modifier
                        .width(72.dp)
                        .padding(vertical = 10.dp, horizontal = 6.dp)
                        .onFocusChanged { if (it.hasFocus) onInteraction() },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                com.solisreel.android.v2.SolisAnimatedBrandLogo(
                    size = 34.dp,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.16f))
                )
                navItems.forEach { (tabId, label, icon) ->
                    val active = tabId >= 0 && selectedTab == tabId
                    var isFocused by remember { mutableStateOf(false) }
                    val cardSlideX by animateFloatAsState(
                        targetValue = if (isFocused) 4f else 0f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "rail_slide_$tabId"
                    )
                    // 8 个独立按钮专属微动画
                    val homeScale by animateFloatAsState(
                        targetValue = if (tabId == 0 && isFocused) 1.28f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow),
                        label = "rail_home_scale"
                    )
                    val homeLiftY by animateFloatAsState(
                        targetValue = if (tabId == 0 && isFocused) -6f else 0f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow),
                        label = "rail_home_y"
                    )
                    val exploreSpin by animateFloatAsState(
                        targetValue = if (tabId == 5 && isFocused) 360f else 0f,
                        animationSpec = tween(durationMillis = 520, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                        label = "rail_explore_spin"
                    )
                    val searchScale by animateFloatAsState(
                        targetValue = if (tabId == 1 && isFocused) 1.28f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "rail_search_scale"
                    )
                    val searchTilt by animateFloatAsState(
                        targetValue = if (tabId == 1 && isFocused) -22f else 0f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "rail_search_tilt"
                    )
                    val historySpin by animateFloatAsState(
                        targetValue = if (tabId == 3 && isFocused) -360f else 0f,
                        animationSpec = tween(durationMillis = 540, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                        label = "rail_history_spin"
                    )
                    val qrFlipY by animateFloatAsState(
                        targetValue = if (tabId == -2 && isFocused) 360f else 0f,
                        animationSpec = tween(durationMillis = 560, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                        label = "rail_qr_flip"
                    )
                    val settingsGear by animateFloatAsState(
                        targetValue = if (tabId == 4 && isFocused) 180f else 0f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                        label = "rail_settings_gear"
                    )
                    val livePulse = if (tabId == 2 && isFocused) {
                        val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "rail_live_inf")
                        val p by inf.animateFloat(
                            initialValue = 1.04f,
                            targetValue = 1.26f,
                            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                animation = tween(560, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                            ),
                            label = "rail_live_pulse"
                        )
                        p
                    } else 1f
                    val musicSway = if (tabId == -1 && isFocused) {
                        val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "rail_music_inf")
                        val s by inf.animateFloat(
                            initialValue = -16f,
                            targetValue = 16f,
                            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                animation = tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                            ),
                            label = "rail_music_sway"
                        )
                        s
                    } else 0f
                    val musicBob = if (tabId == -1 && isFocused) {
                        val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "rail_music_bob_inf")
                        val b by inf.animateFloat(
                            initialValue = -5f,
                            targetValue = 2f,
                            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                                animation = tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                            ),
                            label = "rail_music_bob"
                        )
                        b
                    } else 0f

                    Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = when {
                                isFocused -> v2Theme.accentPrimary.copy(alpha = 0.34f)
                                active -> v2Theme.accentPrimary.copy(alpha = 0.22f)
                                else -> Color.Transparent
                            },
                            border = if (isFocused || active) {
                                BorderStroke(
                                    width = if (isFocused) 1.4.dp else 1.dp,
                                    color = if (isFocused) v2Theme.accentPrimary else v2Theme.accentPrimary.copy(alpha = 0.65f)
                                )
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(railRequesters[tabId]!!)
                                .graphicsLayer {
                                    translationX = cardSlideX
                                }
                                .tvFocusHighlight(cornerRadius = 16.dp, focusedScale = 1.06f)
                            .onFocusChanged {
                                isFocused = it.isFocused
                                if (it.isFocused) onInteraction()
                            }
                            .clickable {
                                onInteraction()
                                when (tabId) {
                                    -1 -> onOpenMusic()
                                    -2 -> onOpenQrPush()
                                    else -> onSelectTab(tabId)
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (active || isFocused) v2Theme.accentPrimary else Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer {
                                            cameraDistance = 12f * density
                                            when (tabId) {
                                                0 -> { scaleX = homeScale; scaleY = homeScale; translationY = homeLiftY }
                                                5 -> { rotationZ = exploreSpin; if (isFocused) { scaleX = 1.16f; scaleY = 1.16f } }
                                                1 -> { scaleX = searchScale; scaleY = searchScale; rotationZ = searchTilt }
                                                2 -> { scaleX = livePulse; scaleY = livePulse }
                                                3 -> { rotationZ = historySpin; if (isFocused) { scaleX = 1.15f; scaleY = 1.15f } }
                                                -1 -> { rotationZ = musicSway; translationY = musicBob; if (isFocused) { scaleX = 1.18f; scaleY = 1.18f } }
                                                -2 -> { rotationY = qrFlipY; if (isFocused) { scaleX = 1.16f; scaleY = 1.16f } }
                                                4 -> { rotationZ = settingsGear; if (isFocused) { scaleX = 1.16f; scaleY = 1.16f } }
                                            }
                                        }
                                )
                                if (tabId == 2 && (isFocused || active)) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFF4D6D))
                                    )
                                }
                            }
                            Text(
                                text = label,
                                color = if (active || isFocused) Color.White else Color.White.copy(alpha = 0.86f),
                                fontSize = 10.sp,
                                fontWeight = if (active || isFocused) FontWeight.ExtraBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            }
        }
    }
} 

    
