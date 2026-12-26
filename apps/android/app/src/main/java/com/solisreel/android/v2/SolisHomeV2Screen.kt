package com.solisreel.android.v2

import android.widget.Toast
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import com.solisreel.android.LocalHistoryItem
import com.solisreel.android.PlayerPrefs
import com.solisreel.android.PlayerSession
import com.solisreel.android.VodDetail
import com.solisreel.android.VodEpisode
import com.solisreel.android.VodItem
import com.solisreel.android.VodRoute
import com.solisreel.android.buildPosterRequest
import com.solisreel.android.core.SolisNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class HomeSourceEntry(
    val key: String,
    val name: String
)

private data class HomeCategoryEntry(
    val id: String,
    val name: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolisHomeV2Screen(
    posterColumns: Int,
    onPlayVod: (PlayerSession) -> Unit,
    onNavigateToSearch: (String) -> Unit,
    onOpenDetail: (VodDetail) -> Unit,
    onDetailLoadingChange: (Boolean) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var sources by remember { mutableStateOf<List<HomeSourceEntry>>(emptyList()) }
    var currentSource by remember { mutableStateOf<HomeSourceEntry?>(null) }
    var categories by remember { mutableStateOf<List<HomeCategoryEntry>>(emptyList()) }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var vodItems by remember { mutableStateOf<List<VodItem>>(emptyList()) }
    var currentPage by remember { mutableIntStateOf(1) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var showSourceSheet by remember { mutableStateOf(false) }
    var heroIndex by remember { mutableIntStateOf(0) }
    var watchHistory by remember { mutableStateOf<List<LocalHistoryItem>>(emptyList()) }

    fun refreshHistory() {
        watchHistory = runCatching { PlayerPrefs.listWatchHistory(ctx).take(12) }.getOrDefault(emptyList())
    }

    fun parseVodList(arr: JSONArray?, sourceKey: String, sourceName: String): List<VodItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<VodItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("vod_id", o.optString("id", "")).trim()
            val title = o.optString("vod_name", o.optString("title", "")).trim()
            if (id.isBlank() || title.isBlank()) continue
            val poster = o.optString("vod_pic", o.optString("poster", "")).trim()
            val remarks = o.optString("vod_remarks", o.optString("remarks", "")).trim()
            val tag = o.optString("vod_tag", "").trim()
            list.add(VodItem(id, title, poster, remarks, sourceKey, sourceName, tag))
        }
        return list
    }

    fun parseDetailFromJson(raw: Any?, fallback: VodDetail): VodDetail {
        val obj: JSONObject? = when (raw) {
            is JSONObject -> raw
            is String -> runCatching { JSONObject(raw) }.getOrNull()
            else -> null
        }
        val itemObj = obj?.optJSONArray("list")?.optJSONObject(0) ?: obj ?: return fallback
        val title = itemObj.optString("vod_name", fallback.title).ifBlank { fallback.title }
        val poster = itemObj.optString("vod_pic", fallback.poster).ifBlank { fallback.poster }
        val desc = itemObj.optString("vod_content", itemObj.optString("vod_blurb", fallback.description))
            .replace(Regex("<[^>]*>"), "").trim()

        val routes = mutableListOf<VodRoute>()
        val routesArr = itemObj.optJSONArray("routes")
        if (routesArr != null && routesArr.length() > 0) {
            for (i in 0 until routesArr.length()) {
                val r = routesArr.optJSONObject(i) ?: continue
                val rName = r.optString("name", "线路 ${i + 1}")
                val epsArr = r.optJSONArray("episodes")
                val eps = mutableListOf<VodEpisode>()
                if (epsArr != null) {
                    for (j in 0 until epsArr.length()) {
                        val e = epsArr.optJSONObject(j) ?: continue
                        val eName = e.optString("name", "第 ${j + 1} 集")
                        val eUrl = e.optString("url", "")
                        if (eUrl.isNotBlank()) eps.add(VodEpisode(eName, eUrl))
                    }
                }
                if (eps.isNotEmpty()) routes.add(VodRoute(rName, eps))
            }
        } else {
            val playFrom = itemObj.optString("vod_play_from", "").split("$$$").map { it.trim() }
            val playUrl = itemObj.optString("vod_play_url", "").split("$$$")
            for (i in playUrl.indices) {
                val rName = playFrom.getOrNull(i)?.ifBlank { "线路 ${i + 1}" } ?: "线路 ${i + 1}"
                val eps = playUrl[i].split("#").mapNotNull { seg ->
                    val parts = seg.split("$", limit = 2)
                    if (parts.size == 2 && parts[1].isNotBlank()) {
                        VodEpisode(parts[0].trim().ifBlank { "正片" }, parts[1].trim())
                    } else if (parts.size == 1 && parts[0].startsWith("http")) {
                        VodEpisode("正片", parts[0].trim())
                    } else null
                }
                if (eps.isNotEmpty()) routes.add(VodRoute(rName, eps))
            }
        }
        return VodDetail(
            id = fallback.id,
            title = title,
            poster = poster,
            description = desc,
            sourceKey = fallback.sourceKey,
            routes = routes
        )
    }

    fun openVodDetail(item: VodItem) {
        val placeholder = VodDetail(
            id = item.id,
            title = item.title,
            poster = item.poster,
            description = "",
            sourceKey = item.sourceKey,
            routes = emptyList()
        )
        onOpenDetail(placeholder)
        onDetailLoadingChange(true)
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = JSONObject().apply {
                        put("source_key", item.sourceKey)
                        put("vod_id", item.id)
                    }
                    val raw = SolisNative.call("cms_detail", payload)
                    parseDetailFromJson(raw, placeholder)
                }.getOrDefault(placeholder)
            }
            onOpenDetail(loaded)
            onDetailLoadingChange(false)
        }
    }

    fun loadSourceHome(src: HomeSourceEntry) {
        currentSource = src
        PlayerPrefs.setLastSourceKey(ctx, src.key)
        selectedCategoryId = null
        currentPage = 1
        isLoading = true
        vodItems = emptyList()
        categories = emptyList()
        heroIndex = 0
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = SolisNative.call("cms_home", JSONObject().put("source_key", src.key))
                    val obj = when (raw) {
                        is JSONObject -> raw
                        is String -> runCatching { JSONObject(raw) }.getOrNull()
                        else -> null
                    }
                    val cats = mutableListOf<HomeCategoryEntry>()
                    val catArr = obj?.optJSONArray("class") ?: obj?.optJSONArray("categories")
                    if (catArr != null) {
                        for (i in 0 until catArr.length()) {
                            val c = catArr.optJSONObject(i) ?: continue
                            val cid = c.optString("type_id", c.optString("id", "")).trim()
                            val cname = c.optString("type_name", c.optString("name", "")).trim()
                            if (cid.isNotBlank() && cname.isNotBlank()) cats.add(HomeCategoryEntry(cid, cname))
                        }
                    }
                    val listArr = obj?.optJSONArray("list") ?: obj?.optJSONArray("items")
                    val items = parseVodList(listArr, src.key, src.name)
                    cats to items
                }.getOrNull()
            }
            categories = result?.first.orEmpty()
            vodItems = result?.second.orEmpty()
            isLoading = false
        }
    }

    fun loadCategory(catId: String?, page: Int = 1) {
        val src = currentSource ?: return
        selectedCategoryId = catId
        if (catId == null) {
            loadSourceHome(src)
            return
        }
        if (page == 1) {
            isLoading = true
            vodItems = emptyList()
        } else {
            isLoadingMore = true
        }
        scope.launch {
            val fetched = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = JSONObject().apply {
                        put("source_key", src.key)
                        put("type_id", catId)
                        put("page", page)
                    }
                    val raw = SolisNative.call("cms_category", payload)
                    val obj = when (raw) {
                        is JSONObject -> raw
                        is String -> runCatching { JSONObject(raw) }.getOrNull()
                        else -> null
                    }
                    parseVodList(obj?.optJSONArray("list") ?: obj?.optJSONArray("items"), src.key, src.name)
                }.getOrDefault(emptyList())
            }
            if (page == 1) {
                vodItems = fetched
                isLoading = false
            } else {
                vodItems = (vodItems + fetched).distinctBy { it.id }
                isLoadingMore = false
            }
            currentPage = page
        }
    }

    LaunchedEffect(Unit) {
        refreshHistory()
        val loadedSources = withContext(Dispatchers.IO) {
            runCatching {
                val raw = SolisNative.call("list_sources")
                val arr: JSONArray? = when (raw) {
                    is JSONArray -> raw
                    is JSONObject -> raw.optJSONArray("sources") ?: raw.optJSONArray("list")
                    is String -> runCatching { JSONArray(raw) }.getOrNull()
                    else -> null
                }
                val list = mutableListOf<HomeSourceEntry>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val k = o.optString("key", o.optString("id", "")).trim()
                        val n = o.optString("name", k).trim()
                        val enabled = o.optBoolean("enabled", true)
                        if (k.isNotBlank() && enabled) list.add(HomeSourceEntry(k, n))
                    }
                }
                list
            }.getOrDefault(emptyList())
        }
        sources = loadedSources
        val lastKey = PlayerPrefs.getLastSourceKey(ctx)
        val initial = loadedSources.firstOrNull { it.key == lastKey } ?: loadedSources.firstOrNull()
        if (initial != null) {
            loadSourceHome(initial)
        } else {
            isLoading = false
        }
    }

    val heroItems = remember(vodItems) {
        vodItems.filter { it.poster.isNotBlank() }.take(6)
    }

    // Auto-rotate Hero banner
    LaunchedEffect(heroItems.size) {
        if (heroItems.size > 1) {
            while (true) {
                delay(6500L)
                heroIndex = (heroIndex + 1) % heroItems.size
            }
        }
    }

    // Ken Burns breathing animation
    val kenBurnsTransition = rememberInfiniteTransition(label = "hero_ken_burns")
    val kenBurnsScale by kenBurnsTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ken_burns_scale"
    )

    val heroParallax by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                (listState.firstVisibleItemScrollOffset * 0.42f).coerceIn(0f, 380f)
            } else 380f
        }
    }

    val safeCols = posterColumns.coerceIn(2, 5)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SolisV2Colors.PureBlack)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 116.dp)
        ) {
            // 1. CINEMA HERO STAGE (OR SHIMMER SKELETON)
            item(key = "home_cinema_hero") {
                if (isLoading && heroItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(455.dp)
                    ) {
                        SolisShimmerBox(modifier = Modifier.fillMaxSize(), cornerRadius = 0.dp)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 42.dp)
                        ) {
                            SolisCinemaLoadingPill(text = "正在加载影院片单…")
                        }
                    }
                } else if (heroItems.isNotEmpty()) {
                    val activeHero = heroItems[heroIndex.coerceIn(0, heroItems.lastIndex)]
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(470.dp)
                    ) {
                        Crossfade(
                            targetState = activeHero,
                            animationSpec = tween(620),
                            label = "hero_backdrop_crossfade",
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationY = heroParallax
                                    scaleX = kenBurnsScale
                                    scaleY = kenBurnsScale
                                }
                        ) { item ->
                            val req = remember(item.poster) { buildPosterRequest(ctx, item.poster) }
                            AsyncImage(
                                model = req,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // 4-stop Cinema Vignette + Ambient Glow
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.56f),
                                        0.30f to Color.Black.copy(alpha = 0.12f),
                                        0.68f to Color(0xFF06070B).copy(alpha = 0.80f),
                                        0.92f to SolisV2Colors.PureBlack.copy(alpha = 0.97f),
                                        1.0f to SolisV2Colors.PureBlack
                                    )
                                )
                        )

                        // Bottom Hero Content Overlay
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SolisV2Colors.AccentCyan.copy(alpha = 0.22f),
                                    border = BorderStroke(0.8.dp, SolisV2Colors.AccentCyan.copy(alpha = 0.6f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = SolisV2Colors.AccentCyan,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "精选推荐",
                                            color = SolisV2Colors.AccentCyan,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (activeHero.remarks.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = activeHero.remarks,
                                            color = Color.White.copy(alpha = 0.92f),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            Text(
                                text = activeHero.title,
                                color = Color.White,
                                fontSize = 27.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            // Hero CTA Row
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HomeBounceTile(
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(46.dp),
                                    onClick = { openVodDetail(activeHero) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(15.dp))
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(SolisV2Colors.AccentCyan, Color(0xFF4F8BFF))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                tint = Color(0xFF04101C),
                                                modifier = Modifier.size(21.dp)
                                            )
                                            Text(
                                                text = "立即观看",
                                                color = Color(0xFF04101C),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }

                                HomeBounceTile(
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .height(46.dp),
                                    onClick = { onNavigateToSearch(activeHero.title) }
                                ) {
                                    SolisLiquidGlassSurface(
                                        modifier = Modifier.fillMaxSize(),
                                        cornerRadius = 15.dp
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.Search,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = "全网搜",
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            // Animated Indicator Dots
                            if (heroItems.size > 1) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    heroItems.indices.forEach { idx ->
                                        val isCurr = idx == heroIndex.coerceIn(0, heroItems.lastIndex)
                                        val width by animateDpAsState(
                                            targetValue = if (isCurr) 24.dp else 6.dp,
                                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                            label = "hero_dot_w"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .height(5.dp)
                                                .width(width)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isCurr) SolisV2Colors.AccentCyan
                                                    else Color.White.copy(alpha = 0.34f)
                                                )
                                                .clickable { heroIndex = idx }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.statusBarsPadding().height(64.dp))
                }
            }

            // 2. FLOATING SOURCE SWITCHER + CATEGORY RIBBON (NO CLUNKY MID-PAGE BAR)
            item(key = "source_and_category_ribbon") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Compact Liquid Glass Source Switcher Pill
                        item(key = "source_switcher_chip") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SolisV2Colors.AccentCyan.copy(alpha = 0.16f),
                                border = BorderStroke(0.9.dp, SolisV2Colors.AccentCyan.copy(alpha = 0.55f)),
                                modifier = Modifier.clickable { showSourceSheet = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = currentSource?.name ?: "选择片源",
                                        color = SolisV2Colors.AccentCyan,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = "切换片源",
                                        tint = SolisV2Colors.AccentCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // Recommended chip
                        item(key = "cat_all") {
                            val active = selectedCategoryId == null
                            CategoryGlassPill(
                                label = "推荐",
                                active = active,
                                onClick = { loadCategory(null) }
                            )
                        }

                        items(categories, key = { it.id }) { cat ->
                            CategoryGlassPill(
                                label = cat.name,
                                active = selectedCategoryId == cat.id,
                                onClick = { loadCategory(cat.id, 1) }
                            )
                        }
                    }
                }
            }

            // 3. CONTINUE WATCHING (16:9 CINEMA CARDS, CLEAN TITLES, RE-RESOLVES FRESH URLS)
            if (watchHistory.isNotEmpty() && selectedCategoryId == null) {
                item(key = "continue_watching_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "继续观看",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "点击智能续播",
                                color = SolisV2Colors.TextMuted,
                                fontSize = 11.5.sp
                            )
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(watchHistory, key = { "${it.sourceKey}_${it.vodId}" }) { item ->
                                val cleanTitle = remember(item.title) {
                                    SolisMediaEnricher.cleanContinueTitle(item.title)
                                }
                                val cleanSub = remember(item.episodeName) {
                                    SolisMediaEnricher.cleanContinueSubtitle(item.episodeName)
                                }
                                val progress = if (item.durationMs > 0L) {
                                    (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0.03f, 1f)
                                } else 0.15f

                                HomeBounceTile(
                                    modifier = Modifier
                                        .width(214.dp)
                                        .height(122.dp),
                                    onClick = {
                                        openVodDetail(
                                            VodItem(
                                                id = item.vodId,
                                                title = cleanTitle,
                                                poster = item.poster,
                                                remarks = cleanSub,
                                                sourceKey = item.sourceKey,
                                                sourceName = ""
                                            )
                                        )
                                    }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(0.9.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
                                            .background(Color(0xFF141824))
                                    ) {
                                        if (item.poster.isNotBlank()) {
                                            val req = remember(item.poster) { buildPosterRequest(ctx, item.poster) }
                                            AsyncImage(
                                                model = req,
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
                                                        0.45f to Color.Black.copy(alpha = 0.35f),
                                                        1.0f to Color.Black.copy(alpha = 0.88f)
                                                    )
                                                )
                                        )
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .fillMaxWidth()
                                                .padding(horizontal = 11.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = cleanTitle,
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = cleanSub,
                                                color = SolisV2Colors.AccentCyan.copy(alpha = 0.9f),
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(3.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.22f))
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(progress)
                                                        .height(3.dp)
                                                        .background(SolisV2Colors.AccentCyan)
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

            // 4. POSTER GRID SECTION (OR SHIMMER SKELETON)
            if (isLoading && vodItems.isEmpty()) {
                items(3, key = { "shimmer_row_$it" }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        repeat(safeCols) {
                            SolisShimmerBox(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(2f / 3f),
                                cornerRadius = 14.dp
                            )
                        }
                    }
                }
            } else if (vodItems.isEmpty()) {
                item(key = "home_empty_state") {
                    SolisLiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        cornerRadius = 20.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("当前片源暂无内容", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("可点击上方片源胶囊切换其他线路，或直接全网搜索", color = SolisV2Colors.TextMuted, fontSize = 12.sp)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SolisV2Colors.AccentCyan.copy(alpha = 0.2f),
                                modifier = Modifier.clickable {
                                    currentSource?.let { loadSourceHome(it) }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, tint = SolisV2Colors.AccentCyan, modifier = Modifier.size(16.dp))
                                    Text("重新加载", color = SolisV2Colors.AccentCyan, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                val rows = vodItems.chunked(safeCols)
                itemsIndexed(rows, key = { idx, _ -> "vod_grid_row_${selectedCategoryId}_$idx" }) { _, rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            HomePosterCard(
                                modifier = Modifier.weight(1f),
                                item = item,
                                onClick = { openVodDetail(item) }
                            )
                        }
                        repeat(safeCols - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                if (selectedCategoryId != null) {
                    item(key = "load_more_btn") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLoadingMore) {
                                SolisCinemaLoadingPill(text = "正在加载更多…")
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.08f),
                                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
                                    modifier = Modifier.clickable {
                                        loadCategory(selectedCategoryId, currentPage + 1)
                                    }
                                ) {
                                    Text(
                                        text = "加载更多片单",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Source Switcher Bottom Sheet
        if (showSourceSheet) {
            ModalBottomSheet(
                onDismissRequest = { showSourceSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color(0xFF0E121C),
                contentColor = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "切换首页片源 (${sources.size})",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    LazyColumn(
                        modifier = Modifier.height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(sources, key = { it.key }) { src ->
                            val selected = currentSource?.key == src.key
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) SolisV2Colors.AccentCyan.copy(alpha = 0.18f)
                                else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    width = if (selected) 1.1.dp else 0.7.dp,
                                    color = if (selected) SolisV2Colors.AccentCyan.copy(alpha = 0.75f)
                                    else Color.White.copy(alpha = 0.1f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showSourceSheet = false
                                        loadSourceHome(src)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = src.name,
                                        color = if (selected) SolisV2Colors.AccentCyan else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (selected) {
                                        Icon(
                                            Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = SolisV2Colors.AccentCyan,
                                            modifier = Modifier.size(18.dp)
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

@Composable
private fun HomePosterCard(
    modifier: Modifier = Modifier,
    item: VodItem,
    onClick: () -> Unit
) {
    val ctx = LocalContext.current
    HomeBounceTile(modifier = modifier, onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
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

                if (item.remarks.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = item.remarks,
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
}

@Composable
private fun CategoryGlassPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            width = if (active) 1.dp else 0.7.dp,
            color = if (active) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.1f)
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (active) Color.White else SolisV2Colors.TextSecondary,
            fontSize = 12.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun HomeBounceTile(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "home_bounce"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        content()
    }
}
