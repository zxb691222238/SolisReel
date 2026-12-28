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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.solisreel.android.SearchVodItem

private val SOLIS_HOT_SEARCHES = listOf(
    "镖人", "凡人修仙传", "庆余年", "流浪地球",
    "沙丘", "进击的巨人", "黑神话", "唐朝诡事录",
    "奥本海默", "星际穿越", "三体", "周处除三害"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SolisSearchV2Content(
    query: String,
    onQueryChange: (String) -> Unit,
    history: List<String>,
    onClearHistory: () -> Unit,
    results: List<SearchVodItem>,
    isSearching: Boolean,
    searchDoneCount: Int,
    searchTotalCount: Int,
    searchAllGroups: Boolean,
    onToggleSearchAllGroups: () -> Unit,
    selectedSourceFilter: String?,
    onSelectSourceFilter: (String?) -> Unit,
    errorMessage: String?,
    posterColumns: Int,
    onBack: (() -> Unit)?,
    onRunSearch: (String) -> Unit,
    onOpenResult: (SearchVodItem) -> Unit
) {
    val ctx = LocalContext.current
    val focusManager = LocalFocusManager.current
    val theme = LocalSolisV2Theme.current
    var qualityFilter by remember(query) { mutableStateOf(0) } // 0=全部 1=4K/原画 2=秒播/高码

    val sourceCounts = remember(results) {
        results.groupingBy { it.sourceName.ifBlank { it.sourceKey } }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
    }

    val filteredResults = remember(results, selectedSourceFilter, qualityFilter) {
        val bySource = if (selectedSourceFilter == null) results
        else results.filter { it.sourceName.ifBlank { it.sourceKey } == selectedSourceFilter }
        when (qualityFilter) {
            1 -> bySource.filter {
                val hay = "${it.sourceName} ${it.remarks} ${it.title}"
                hay.contains("4K", true) || hay.contains("原画") || hay.contains("2160") || hay.contains("蓝光") || hay.contains("HDR", true)
            }
            2 -> bySource.filter {
                val hay = "${it.sourceName} ${it.remarks}"
                hay.contains("秒播") || hay.contains("极速") || hay.contains("高码") || hay.contains("1080")
            }
            else -> bySource
        }
    }

    val cardBg = if (theme.isLight) Color.White.copy(alpha = 0.78f) else Color(0xFF101626).copy(alpha = 0.78f)
    val cardBorder = if (theme.isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp)
    ) {
        Spacer(Modifier.height(10.dp))

        // 1. 顶部液态玻璃聚搜栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onBack != null) {
                Surface(
                    shape = CircleShape,
                    color = cardBg,
                    border = BorderStroke(0.9.dp, cardBorder),
                    modifier = Modifier
                        .size(44.dp)
                        .clickable { onBack() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = theme.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(cardBg)
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            listOf(
                                theme.accentPrimary.copy(alpha = 0.55f),
                                cardBorder,
                                theme.accentSecondary.copy(alpha = 0.45f)
                            )
                        ),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .padding(start = 14.dp, end = 5.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = theme.accentPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "全网聚搜影片、剧集、演员…",
                                color = theme.textTertiary,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            textStyle = TextStyle(
                                color = theme.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(theme.accentPrimary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    onRunSearch(query)
                                }
                            )
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(theme.textPrimary.copy(alpha = 0.10f))
                                .clickable { onQueryChange("") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清除",
                                tint = theme.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(theme.accentPrimary, theme.accentSecondary)
                                )
                            )
                            .clickable {
                                focusManager.clearFocus()
                                onRunSearch(query)
                            }
                            .padding(horizontal = 15.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "搜索",
                            color = Color(0xFF050B14),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 2. 聚搜状态栏 + 订阅范围切换 + 动态进度条
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isSearching || results.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isSearching) theme.accentPrimary else Color(0xFF22C55E))
                    )
                    Text(
                        text = if (isSearching) {
                            "聚搜中 $searchDoneCount/$searchTotalCount · 命中 ${sourceCounts.size} 源 / ${results.size} 条"
                        } else {
                            "共命中 ${sourceCounts.size} 源 · ${filteredResults.size} 部影片"
                        },
                        color = theme.textSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                } else {
                    Text(
                        text = "多源并发极速聚搜",
                        color = theme.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (searchAllGroups) theme.accentPrimary.copy(alpha = 0.18f) else cardBg,
                border = BorderStroke(
                    0.8.dp,
                    if (searchAllGroups) theme.accentPrimary.copy(alpha = 0.6f) else cardBorder
                ),
                modifier = Modifier.clickable { onToggleSearchAllGroups() }
            ) {
                Text(
                    text = if (searchAllGroups) "全部分组" else "当前订阅",
                    color = if (searchAllGroups) theme.accentPrimary else theme.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (isSearching && searchTotalCount > 0) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (searchDoneCount.toFloat() / searchTotalCount.coerceAtLeast(1)).coerceIn(0.04f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(CircleShape),
                color = theme.accentPrimary,
                trackColor = theme.textPrimary.copy(alpha = 0.10f)
            )
        }

        // 3. 空闲态：搜索历史 + 全网热搜榜
        if (results.isEmpty() && !isSearching) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 14.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFEF4444).copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, Color(0xFFEF4444).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            color = theme.textPrimary,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                if (history.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = theme.accentPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "最近搜索",
                                    color = theme.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onClearHistory() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "清空",
                                    tint = theme.textTertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text("清空", color = theme.textTertiary, fontSize = 11.5.sp)
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            history.forEach { kw ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = cardBg,
                                    border = BorderStroke(0.8.dp, cardBorder),
                                    modifier = Modifier.clickable {
                                        onQueryChange(kw)
                                        onRunSearch(kw)
                                    }
                                ) {
                                    Text(
                                        text = kw,
                                        color = theme.textPrimary,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = Color(0xFFFF6B4A),
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "全网热搜精选",
                            color = theme.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        SOLIS_HOT_SEARCHES.forEachIndexed { idx, kw ->
                            val rankColor = when (idx) {
                                0 -> Color(0xFFFF4D6D)
                                1 -> Color(0xFFFF9F1C)
                                2 -> Color(0xFF38BDF8)
                                else -> theme.textTertiary
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cardBg,
                                border = BorderStroke(
                                    0.8.dp,
                                    if (idx < 3) rankColor.copy(alpha = 0.42f) else cardBorder
                                ),
                                modifier = Modifier.clickable {
                                    onQueryChange(kw)
                                    onRunSearch(kw)
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        color = rankColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = kw,
                                        color = theme.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (idx < 3) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }
            return
        }

        // 4. 结果态：横向片源过滤条 + 画质快捷筛选 + 全宽 3 列高清海报网格
        if (sourceCounts.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 6.dp)
            ) {
                item(key = "src_all") {
                    val active = selectedSourceFilter == null
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) theme.accentPrimary else cardBg,
                        border = if (active) null else BorderStroke(0.8.dp, cardBorder),
                        modifier = Modifier.clickable { onSelectSourceFilter(null) }
                    ) {
                        Text(
                            text = "全部 ${results.size}",
                            color = if (active) Color(0xFF04101C) else theme.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                items(sourceCounts, key = { it.key }) { entry ->
                    val srcName = entry.key
                    val cnt = entry.value
                    val active = selectedSourceFilter == srcName
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) theme.accentPrimary else cardBg,
                        border = if (active) null else BorderStroke(0.8.dp, cardBorder),
                        modifier = Modifier.clickable { onSelectSourceFilter(if (active) null else srcName) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = srcName,
                                color = if (active) Color(0xFF04101C) else theme.textPrimary,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$cnt",
                                color = if (active) Color(0xFF04101C).copy(alpha = 0.78f) else theme.accentPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(0 to "综合排序", 1 to "4K / 原画", 2 to "秒播 / 高码").forEach { (id, label) ->
                    val sel = qualityFilter == id
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (sel) theme.accentSecondary.copy(alpha = 0.22f) else Color.Transparent,
                        border = BorderStroke(
                            0.7.dp,
                            if (sel) theme.accentSecondary.copy(alpha = 0.65f) else cardBorder
                        ),
                        modifier = Modifier.clickable { qualityFilter = id }
                    ) {
                        Text(
                            text = label,
                            color = if (sel) theme.accentSecondary else theme.textTertiary,
                            fontSize = 10.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        val siblingPosterMap = remember(filteredResults) { filteredResults.filter { it.poster.isNotBlank() }.groupBy { it.title.lowercase().replace(Regex("[\\s\\p{P}]+"), "") }.mapValues { it.value.first().poster } }; val cols = posterColumns.coerceIn(2, 3)
        LazyVerticalGrid(
            columns = GridCells.Fixed(cols),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(
                items = filteredResults,
                key = { idx, item -> "${item.sourceKey}_${item.id}_$idx" }
            ) { index, item ->
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val pressScale by animateFloatAsState(
                    targetValue = if (pressed) 0.95f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                    label = "searchCardScale"
                )
                val normTitle = item.title.lowercase().replace(Regex("[\\s\\p{P}]+"), ""); var loadFailed by remember(item.poster, item.title) { mutableStateOf(false) }; var fallbackPoster by remember(item.title, item.poster) { mutableStateOf("") }; val activePoster = if (fallbackPoster.isNotBlank()) fallbackPoster else if (!loadFailed && item.poster.isNotBlank()) item.poster else ""; androidx.compose.runtime.LaunchedEffect(item.title, item.poster, loadFailed) { if ((item.poster.isBlank() || loadFailed) && fallbackPoster.isBlank() && item.title.isNotBlank()) { val sibling = siblingPosterMap[normTitle]?.takeIf { it.isNotBlank() && it != item.poster }; if (sibling != null) { fallbackPoster = sibling; loadFailed = false } else { val enriched = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.solisreel.android.v2.SolisMediaEnricher.enrichPosterFast(item.title)?.posterUrl }.getOrNull() }; if (!enriched.isNullOrBlank() && enriched != item.poster) { fallbackPoster = enriched; loadFailed = false } } } }; val posterReq = remember(activePoster) { buildHighResImageRequest(ctx, activePoster, isHero = false) }
                val radius = theme.cardRadius

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .solisPosterEntrance(index = index, columns = cols, triggerKey = "${query}_${selectedSourceFilter}_$qualityFilter")
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) { onOpenResult(item) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.70f)
                            .clip(RoundedCornerShape(radius))
                            .background(cardBg)
                            .border(0.8.dp, cardBorder, RoundedCornerShape(radius))
                    ) {
                        Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF312E81)))), contentAlignment = Alignment.Center) { androidx.compose.material3.Icon(imageVector = androidx.compose.material.icons.Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(34.dp)) }; if (activePoster.isNotBlank() && !loadFailed) {
                            AsyncImage(
                                model = posterReq,
                                contentDescription = item.title, onError = { if (fallbackPoster.isNotBlank() && fallbackPoster == activePoster) { fallbackPoster = "" }; loadFailed = true },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(theme.accentPrimary.copy(alpha = 0.25f), theme.bgElevated)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item.title.take(2),
                                    color = theme.textPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(56.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                    )
                                )
                        )

                        if (item.sourceName.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = Color.Black.copy(alpha = 0.58f),
                                border = BorderStroke(0.6.dp, theme.accentPrimary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = item.sourceName,
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (item.remarks.isNotBlank()) {
                            Text(
                                text = item.remarks,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 7.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        color = theme.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
