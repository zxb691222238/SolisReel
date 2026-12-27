package com.solisreel.android.tv

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import com.solisreel.android.v2.HomeCategoryV2
import com.solisreel.android.v2.LocalSolisV2Theme
import com.solisreel.android.v2.SOLIS_V2_DARK_THEME_IDS
import com.solisreel.android.v2.SOLIS_V2_LIGHT_THEME_IDS
import com.solisreel.android.v2.SolisPosterEntrance
import com.solisreel.android.v2.SolisV2Prefs
import com.solisreel.android.v2.buildHighResImageRequest
import com.solisreel.android.v2.fetchCategoryPageV2
import com.solisreel.android.v2.fetchHomeBundleV2
import com.solisreel.android.v2.fetchVodDetailV2
import com.solisreel.android.v2.fetchVodSourcesV2
import com.solisreel.android.v2.resolveSolisV2VisualTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * TV 2.0 全幅影院主页（对标并超越 CatTV TV 版与 Apple TV+）
 * - 无常驻左侧边栏，整屏 100% 电影画幅
 * - 左上角毛玻璃双联胶囊 [曜影 · 当前站点 ▾ | LIVE]，右上角圆润毛玻璃功能按钮组
 * - 遥控器焦点滑过底部 16:9 电影宽卡与 2:3 海报卡时，上方全幅高清剧照实时丝滑 Crossfade 切换
 */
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
    var focusedItem by remember { mutableStateOf<VodItem?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var currentPage by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showSitePicker by remember { mutableStateOf(false) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    val historyItems = remember(refreshNonce) {
        runCatching { PlayerPrefs.listWatchHistory(context).take(8) }.getOrDefault(emptyList())
    }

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
            errorMsg = "暂无可用片源，请按右上角「推源」按钮手机扫码导入订阅"
        }
    }

    LaunchedEffect(activeSource?.key, selectedCategoryId, refreshNonce) {
        val src = activeSource ?: return@LaunchedEffect
        isLoading = true
        errorMsg = null
        currentPage = 1
        hasMore = true
        PlayerPrefs.setLastSourceKey(context, src.key)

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
        focusedItem = result.second.firstOrNull()
        errorMsg = result.third
        hasMore = result.second.size >= 8
        isLoading = false
    }

    fun openVodItem(vod: VodItem, autoPlay: Boolean = false) {
        scope.launch {
            onDetailLoadingChange(true)
            val detail = withContext(Dispatchers.IO) { fetchVodDetailV2(vod) }
            onDetailLoadingChange(false)
            if (detail != null) {
                if (autoPlay && detail.routes.isNotEmpty() && detail.routes.first().episodes.isNotEmpty()) {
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

    val stageItem = focusedItem ?: items.firstOrNull()
    val isLight = v2Theme.isLight
    val stageOverlayColor = if (isLight) Color(0xFF0A0F1A) else v2Theme.bgBase

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(v2Theme.bgBase)
    ) {
        // 1. 全幅动态高清剧照舞台背景（占上方 72% 视野，随焦点丝滑 Crossfade）
        Crossfade(
            targetState = stageItem?.poster.orEmpty(),
            animationSpec = tween(420),
            label = "tv_stage_backdrop",
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.76f)
        ) { posterUrl ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (posterUrl.isNotBlank()) {
                    AsyncImage(
                        model = buildHighResImageRequest(context, posterUrl, isHero = true),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        v2Theme.accentPrimary.copy(alpha = 0.28f),
                                        stageOverlayColor
                                    )
                                )
                            )
                    )
                }
                // 左侧影院暗角（保证片名与按钮极高对比度）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to stageOverlayColor.copy(alpha = 0.94f),
                                0.42f to stageOverlayColor.copy(alpha = 0.68f),
                                0.72f to stageOverlayColor.copy(alpha = 0.22f),
                                1.0f to stageOverlayColor.copy(alpha = 0.12f)
                            )
                        )
                )
                // 底部丝滑融入底色
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to stageOverlayColor.copy(alpha = 0.36f),
                                0.48f to Color.Transparent,
                                0.80f to v2Theme.bgBase.copy(alpha = 0.88f),
                                1.0f to v2Theme.bgBase
                            )
                        )
                )
            }
        }

        // 2. 主体纵列：悬浮顶栏 + 影院 Hero 信息 + 分类胶囊 + 横向宽幅片单与经典海报墙
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 20.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // A. 极简悬浮顶栏（左：[曜影 · 站点 ▾ | LIVE]，右：圆润毛玻璃功能按钮）
            item(key = "tv_topbar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 36.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // 左上角双联毛玻璃胶囊
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvGlassPill(
                            text = "曜影 · ${activeSource?.name ?: "选择片源"}",
                            icon = Icons.Rounded.KeyboardArrowDown,
                            accent = v2Theme.accentPrimary,
                            highlighted = true,
                            onClick = { showSitePicker = true }
                        )
                        TvGlassPill(
                            text = "LIVE 直播",
                            icon = Icons.Rounded.LiveTv,
                            accent = Color(0xFFFB7185),
                            highlighted = false,
                            onClick = onOpenLive
                        )
                    }

                    // 右上角圆润毛玻璃功能区
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvGlassActionChip("发现", Icons.Rounded.Explore, onOpenDiscover)
                        TvGlassActionChip("音乐", Icons.Rounded.MusicNote, onOpenMusic)
                        TvGlassActionChip("搜索", Icons.Rounded.Search) { onOpenSearch(null) }
                        TvGlassActionChip("历史", Icons.Rounded.History, onOpenHistory)
                        TvGlassActionChip("推源", Icons.Rounded.QrCode2, onOpenQrPush)
                        TvGlassActionChip("设置", Icons.Rounded.Settings, onOpenSettings)
                    }
                }
            }

            // B. 悬浮分类胶囊条
            if (categories.isNotEmpty()) {
                item(key = "tv_categories") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "cat_recommend") {
                            TvCategoryCapsule(
                                label = "影院推荐",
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

            // C. 全幅影院 Hero 焦点影片详情带
            item(key = "tv_hero_stage") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(216.dp)
                        .padding(horizontal = 36.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    if (stageItem != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(0.58f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = v2Theme.accentPrimary.copy(alpha = 0.24f),
                                    border = BorderStroke(1.dp, v2Theme.accentPrimary.copy(alpha = 0.65f))
                                ) {
                                    Text(
                                        text = stageItem.sourceName.ifBlank { activeSource?.name ?: "4K 影院" },
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                if (stageItem.remarks.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFF0F172A).copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                                    ) {
                                        Text(
                                            text = stageItem.remarks,
                                            color = Color(0xFFFDE68A),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.White.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "HDR · 杜比视界",
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Text(
                                text = stageItem.title,
                                color = Color.White,
                                fontSize = 34.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = "移动遥控器切换片单即可实时预览剧照 · 按确定键进入沉浸影院选集播放",
                                color = Color.White.copy(alpha = 0.76f),
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                // 主操作：发光立即播放按钮
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = v2Theme.accentPrimary,
                                    modifier = Modifier
                                        .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.07f)
                                        .clickable { openVodItem(stageItem, autoPlay = true) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = Color(0xFF04101B),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "立即播放",
                                            color = Color(0xFF04101B),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }

                                // 副操作：详情与选集
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFF0F172A).copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    modifier = Modifier
                                        .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.06f)
                                        .clickable { openVodItem(stageItem, autoPlay = false) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Info,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "详情与选集",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    } else if (isLoading) {
                        Row(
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
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else if (errorMsg != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = errorMsg!!,
                                color = Color.White,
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
                }
            }

            // D. 继续观看（16:9 宽幅带进度条）
            if (selectedCategoryId == null && historyItems.isNotEmpty()) {
                item(key = "tv_continue_watching") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "继续观看",
                            color = v2Theme.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 36.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 36.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(historyItems, key = { "${it.sourceKey}_${it.vodId}_${it.watchedAt}" }) { h ->
                                val ratio = if (h.durationMs > 0L) (h.positionMs.toFloat() / h.durationMs.toFloat()).coerceIn(0.05f, 1f) else 0.3f
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = v2Theme.cardBg,
                                    border = BorderStroke(1.dp, v2Theme.borderColor),
                                    modifier = Modifier
                                        .width(220.dp)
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
                                    Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                                        if (h.poster.isNotBlank()) {
                                            AsyncImage(
                                                model = buildHighResImageRequest(context, h.poster, isHero = false),
                                                contentDescription = h.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        0.35f to Color.Transparent,
                                                        1.0f to Color.Black.copy(alpha = 0.88f)
                                                    )
                                                )
                                        )
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = h.title,
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = h.episodeName.ifBlank { "继续播放" },
                                                color = Color.White.copy(alpha = 0.72f),
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .background(Color.White.copy(alpha = 0.25f))
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(ratio)
                                                        .fillMaxHeight()
                                                        .background(v2Theme.accentPrimary)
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

            // E. 首行：16:9 宽幅影院焦点卡片带（对标 CatTV TV 版底部宽幅行，实时联动全屏剧照）
            if (items.isNotEmpty()) {
                val wideRow = items.take(12)
                item(key = "tv_wide_shelf") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (selectedCategoryId == null) "正在热映 · 16:9 宽幅精选" else "分类精选",
                            color = v2Theme.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 36.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 36.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(wideRow, key = { "wide_${it.sourceKey}_${it.id}" }) { vod ->
                                TvLandscapeCinemaCard(
                                    vod = vod,
                                    onFocused = { focusedItem = vod },
                                    onClick = { openVodItem(vod, autoPlay = false) }
                                )
                            }
                        }
                    }
                }
            }

            // F. 后续行：2:3 高清海报大屏货架（每行 6 张，完整浏览全部片单）
            val remaining = if (items.size > 12) items.drop(12) else emptyList()
            if (remaining.isNotEmpty()) {
                val rows = remaining.chunked(6)
                item(key = "tv_more_header") {
                    Text(
                        text = "更多推荐片单",
                        color = v2Theme.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 36.dp)
                    )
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
                                    onFocused = { focusedItem = vod },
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

        // 3. 大屏毛玻璃选源弹窗
        if (showSitePicker) {
            TvSitePickerDialog(
                sources = sources,
                activeSourceKey = activeSource?.key,
                onSelect = { src ->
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
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (highlighted) accent.copy(alpha = 0.24f) else Color(0xFF0A101D).copy(alpha = 0.72f),
        border = BorderStroke(
            1.dp,
            if (highlighted) accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.22f)
        ),
        modifier = Modifier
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
                tint = if (highlighted) Color.White else accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                color = Color.White,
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
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xFF0A101D).copy(alpha = 0.68f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        modifier = Modifier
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
                model = buildHighResImageRequest(context, vod.poster, isHero = false),
                contentDescription = vod.title,
                contentScale = ContentScale.Crop,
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
                model = buildHighResImageRequest(context, vod.poster, isHero = false),
                contentDescription = vod.title,
                contentScale = ContentScale.Crop,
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
    var selectedGroup by remember { mutableStateOf("全部") }
    val filtered = remember(sources, selectedGroup) {
        if (selectedGroup == "全部") sources else sources.filter { it.group.ifBlank { "默认分组" } == selectedGroup }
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
                    TvGlassActionChip("关闭", Icons.Rounded.Close, onDismiss)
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
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.key }) { src ->
                        val active = src.key == activeSourceKey
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) v2Theme.accentPrimary.copy(alpha = 0.24f) else v2Theme.cardBg,
                            border = BorderStroke(
                                1.dp,
                                if (active) v2Theme.accentPrimary else v2Theme.borderColor
                            ),
                            modifier = Modifier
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
@Composable
fun SolisTvV2DiscoverScreen(
    onBack: () -> Unit,
    onSearchKeyword: (String) -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current
    BackHandler(onBack = onBack)

    val platforms = remember {
        listOf(
            Triple("Netflix 原创", "怪奇物语 · 黑镜 · 鱿鱼游戏", Color(0xFFE50914)),
            Triple("Apple TV+", "人生切割术 · 基地 · 浩瀚苍穹", Color(0xFF38BDF8)),
            Triple("Disney+ 精选", "曼达洛人 · 漫威宇宙 · 皮克斯", Color(0xFF2563EB)),
            Triple("HBO 剧场", "权力的游戏 · 最后生还者 · 龙之家族", Color(0xFF9333EA)),
            Triple("豆瓣高分电影", "评分 8.5+ 影史经典口碑佳作", Color(0xFF10B981)),
            Triple("国漫高燃番剧", "凡人修仙传 · 斗破苍穹 · 吞噬星空", Color(0xFFF59E0B))
        )
    }

    val studios = remember {
        listOf(
            "A24" to "独立艺术与先锋电影",
            "华纳兄弟" to "DC / 沙丘 / 哈利波特",
            "环球影业" to "奥本海默 / 速度与激情",
            "吉卜力" to "宫崎骏治愈动画殿堂",
            "皮克斯" to "寻梦环游记 / 头脑特工队",
            "漫威影业" to "复仇者联盟超级英雄",
            "索尼影业" to "蜘蛛侠纵横宇宙",
            "派拉蒙" to "星际穿越 / 碟中谍"
        )
    }

    val hotKeywords = remember {
        listOf("沙丘", "奥本海默", "庆余年", "繁花", "人生切割术", "凡人修仙传", "黑神话", "进击的巨人", "星际穿越", "流浪地球")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(v2Theme.bgBase),
        contentPadding = PaddingValues(horizontal = 36.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TvGlassActionChip("返回首页", Icons.AutoMirrored.Rounded.ArrowBack, onBack)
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("流媒体殿堂", color = v2Theme.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(platforms) { (title, sub, color) ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = color.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .width(260.dp)
                                .height(132.dp)
                                .tvFocusHighlight(cornerRadius = 18.dp, focusedScale = 1.07f)
                                .clickable { onSearchKeyword(title.substringBefore(" ")) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(color.copy(alpha = 0.42f), v2Theme.cardBg.copy(alpha = 0.92f))
                                        )
                                    )
                                    .padding(18.dp)
                            ) {
                                Column(
                                    modifier = Modifier.align(Alignment.BottomStart),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                    Text(sub, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("全球传奇影业片厂", color = v2Theme.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(studios) { (name, desc) ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = v2Theme.cardBg,
                            border = BorderStroke(1.dp, v2Theme.borderColor),
                            modifier = Modifier
                                .width(210.dp)
                                .tvFocusHighlight(cornerRadius = 16.dp, focusedScale = 1.07f)
                                .clickable { onSearchKeyword(name) }
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(name, color = v2Theme.accentPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                Text(desc, color = v2Theme.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    var isFav by remember(detail.id, detail.sourceKey) {
        mutableStateOf(PlayerPrefs.isFavorite(context, detail.sourceKey, detail.id))
    }

    val safeRouteIndex = selectedRouteIndex.coerceIn(0, (detail.routes.size - 1).coerceAtLeast(0))
    val activeRoute = detail.routes.getOrNull(safeRouteIndex)
    val allEpisodes = activeRoute?.episodes ?: emptyList()
    val pageSize = 40
    val totalPages = ((allEpisodes.size + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = episodePageIndex.coerceIn(0, totalPages - 1)
    val pageStart = safePage * pageSize
    val pageEpisodes = allEpisodes.drop(pageStart).take(pageSize)

    val playFocus = remember { FocusRequester() }
    LaunchedEffect(detail.id) {
        runCatching { playFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060911))
    ) {
        // 全屏高清剧照背景
        if (detail.poster.isNotBlank()) {
            AsyncImage(
                model = buildHighResImageRequest(context, detail.poster, isHero = true),
                contentDescription = detail.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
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
                .padding(horizontal = 40.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 顶部返回与换源
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvGlassActionChip("返回", Icons.AutoMirrored.Rounded.ArrowBack, onBack)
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
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(pageEpisodes) { localIdx, ep ->
                            val realIdx = pageStart + localIdx
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF0F172A).copy(alpha = 0.82f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier
                                    .widthIn(min = 108.dp, max = 180.dp)
                                    .tvFocusHighlight(cornerRadius = 12.dp, focusedScale = 1.08f)
                                    .clickable {
                                        if (activeRoute != null) {
                                            onPlayEpisode(activeRoute.name, allEpisodes, realIdx)
                                        }
                                    }
                            ) {
                                Text(
                                    text = ep.name.ifBlank { "第${realIdx + 1}集" },
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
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
 * TV 2.0 液态玻璃设置中心（零 TextField 焦点陷阱，100% 遥控器 D-pad 顺畅操作）
 */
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
    val appVer = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }.getOrDefault("2.0")
    }

    LaunchedEffect(Unit) {
        sourceCount = withContext(Dispatchers.IO) { fetchVodSourcesV2().size }
    }

    val allThemes = remember {
        (SOLIS_V2_DARK_THEME_IDS + SOLIS_V2_LIGHT_THEME_IDS).map { resolveSolisV2VisualTheme(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(v2Theme.bgBase)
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
                TvGlassActionChip("返回首页", Icons.AutoMirrored.Rounded.ArrowBack, onBack)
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
                    onClick = { activeSection = idx }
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
                        Text("海报入场动效（复刻升级 CatTV 6 种入场动画）", color = v2Theme.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            TvToggleSettingCard(
                                title = "液态玻璃材质",
                                subtitle = if (SolisV2Prefs.liquidGlassEnabled) "已开启 · 镜面微光通透" else "已关闭 · 极致流畅省电",
                                checked = SolisV2Prefs.liquidGlassEnabled,
                                onToggle = { SolisV2Prefs.setLiquidGlassEnabled(context, !SolisV2Prefs.liquidGlassEnabled) },
                                modifier = Modifier.weight(1f)
                            )
                            TvToggleSettingCard(
                                title = "OLED 纯黑视界",
                                subtitle = if (SolisV2Prefs.oledPureBlack) "已开启 · 深黑高对比" else "已关闭 · 极光氛围底色",
                                checked = SolisV2Prefs.oledPureBlack,
                                onToggle = { SolisV2Prefs.setOledPureBlack(context, !SolisV2Prefs.oledPureBlack) },
                                modifier = Modifier.weight(1f)
                            )
                            TvToggleSettingCard(
                                title = "字号缩放",
                                subtitle = "当前 ${String.format("%.1fx", fontScale)}（点击循环切换）",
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
                }

                1 -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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

                2 -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
                }

                else -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                        }
                    }
                }
            }
        }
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
                color = if (checked) v2Theme.accentPrimary else Color.White.copy(alpha = 0.14f)
            ) {
                Text(
                    text = if (checked) "开启" else "关闭",
                    color = if (checked) Color(0xFF04101B) else v2Theme.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}
