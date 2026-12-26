package com.solisreel.android.v2

import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.solisreel.android.FavoriteVod
import com.solisreel.android.PlayerPrefs
import com.solisreel.android.VodDetail
import com.solisreel.android.VodEpisode
import com.solisreel.android.core.SolisNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val sizeOrQualityRegex = Regex("(\\d+(?:\\.\\d+)?\\s*(?:GB|MB)|4K|8K|2160P|1080P|HDR|DV|杜比|蓝光|原画)", RegexOption.IGNORE_CASE)

private fun extractEpTag(name: String): String? =
    sizeOrQualityRegex.find(name)?.value?.uppercase()

/**
 * SolisReel 2.0 沉浸影院详情页：
 * - 模糊海报环境光头图 + 一键「小窗预览 / 封面模式」切换（使用预热 ExoPlayer 内联直播）
 * - 多线路胶囊 + 200+ 剧集分段分页（1-50, 51-100...）+ 正序/倒序 + 快速跳集 + 体积/画质标签识别
 * - 一键收藏 + 换源全网聚搜 + 展开简介
 */
@OptIn(UnstableApi::class)
@Composable
fun SolisDetailV2Screen(
    detail: VodDetail,
    isLoadingRoutes: Boolean,
    onBack: () -> Unit,
    onPlayEpisode: (String, List<VodEpisode>, Int) -> Unit,
    onQuickSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme

    var selectedRouteIdx by remember(detail.id, detail.routes.size) { mutableIntStateOf(0) }
    var reverseOrder by remember { mutableStateOf(false) }
    var selectedChunkIdx by remember(selectedRouteIdx, reverseOrder) { mutableIntStateOf(0) }
    var expandDesc by remember { mutableStateOf(false) }
    var isFav by remember(detail.sourceKey, detail.id) {
        mutableStateOf(PlayerPrefs.isFavorite(context, detail.sourceKey, detail.id))
    }
    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpInput by remember { mutableStateOf("") }

    // 封面 <-> 内联小窗预览切换
    var inlinePreviewMode by remember { mutableStateOf(false) }
    var inlineResolving by remember { mutableStateOf(false) }
    var inlinePlayer by remember { mutableStateOf<ExoPlayer?>(null) }
    var inlineEpIndex by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { inlinePlayer?.stop(); inlinePlayer?.release() }
            inlinePlayer = null
        }
    }

    val safeRouteIdx = selectedRouteIdx.coerceIn(0, (detail.routes.size - 1).coerceAtLeast(0))
    val currentRoute = detail.routes.getOrNull(safeRouteIdx)
    val rawEpisodes = currentRoute?.episodes.orEmpty()
    val displayEpisodes = remember(rawEpisodes, reverseOrder) {
        if (reverseOrder) rawEpisodes.reversed() else rawEpisodes
    }

    fun startInlinePreview(epIdx: Int) {
        val route = currentRoute ?: return
        val ep = route.episodes.getOrNull(epIdx) ?: return
        inlineEpIndex = epIdx
        inlinePreviewMode = true
        inlineResolving = true
        scope.launch {
            val resolved = withContext(Dispatchers.IO) {
                runCatching {
                    val res = SolisNative.call("cms_play", JSONObject().apply {
                        put("source_id", detail.sourceKey)
                        put("sourceKey", detail.sourceKey)
                        put("flag", route.name)
                        put("id", ep.url)
                        put("url", ep.url)
                    }) as? JSONObject
                    res?.optString("url").orEmpty().ifBlank { ep.url }
                }.getOrDefault(ep.url)
            }
            inlineResolving = false
            if (resolved.startsWith("http", ignoreCase = true)) {
                val player = inlinePlayer ?: SolisEnginePrewarm.acquire(context, isLive = false).also { inlinePlayer = it }
                val httpFactory = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
                val src = DefaultMediaSourceFactory(httpFactory).createMediaSource(MediaItem.fromUri(resolved))
                player.setMediaSource(src)
                player.prepare()
                player.playWhenReady = true
            } else {
                Toast.makeText(context, "该线路需全屏解码，已为你直接全屏起播", Toast.LENGTH_SHORT).show()
                inlinePreviewMode = false
                onPlayEpisode(route.name, route.episodes, epIdx)
            }
        }
    }

    if (showJumpDialog && rawEpisodes.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text("快速跳集（共 ${rawEpisodes.size} 集）", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = jumpInput,
                    onValueChange = { jumpInput = it.filter { c -> c.isDigit() } },
                    label = { Text("输入集数序号（1 ~ ${rawEpisodes.size}）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val n = jumpInput.toIntOrNull()
                        if (n != null && n in 1..rawEpisodes.size && currentRoute != null) {
                            showJumpDialog = false
                            jumpInput = ""
                            onPlayEpisode(currentRoute.name, rawEpisodes, n - 1)
                        } else {
                            Toast.makeText(context, "请输入 1 ~ ${rawEpisodes.size} 之间的数字", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("立即跳转播放") }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) { Text("取消") }
            }
        )
    }

    val cleanPoster = detail.poster.substringBefore("@").trim()
    val chunkSize = 50
    val chunks = remember(displayEpisodes) { displayEpisodes.chunked(chunkSize) }
    val safeChunkIdx = selectedChunkIdx.coerceIn(0, (chunks.size - 1).coerceAtLeast(0))
    val visibleEpisodes = chunks.getOrNull(safeChunkIdx).orEmpty()

    Box(modifier = modifier.fillMaxSize().background(if (SolisV2Prefs.oledPureBlack) Color.Black else cs.background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. 顶部沉浸头图 / 内联小窗切换区
            item(key = "detail_hero") {
                if (inlinePreviewMode && inlinePlayer != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.Black)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = inlinePlayer
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    keepScreenOn = true
                                }
                            },
                            update = { it.player = inlinePlayer },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (inlineResolving) {
                            CircularProgressIndicator(color = cs.primary, modifier = Modifier.align(Alignment.Center))
                        }
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rawEpisodes.getOrNull(inlineEpIndex)?.name ?: detail.title,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            TextButton(onClick = {
                                runCatching { inlinePlayer?.pause() }
                                inlinePreviewMode = false
                            }) {
                                Icon(Icons.Filled.Image, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("回封面", color = Color.White, fontSize = 12.sp)
                            }
                            IconButton(onClick = {
                                runCatching { inlinePlayer?.pause() }
                                inlinePreviewMode = false
                                currentRoute?.let { onPlayEpisode(it.name, rawEpisodes, inlineEpIndex) }
                            }) {
                                Icon(Icons.Filled.Fullscreen, contentDescription = "全屏", tint = Color.White)
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(295.dp)
                    ) {
                        AsyncImage(
                            model = cleanPoster,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().blur(22.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.42f),
                                            Color.Black.copy(alpha = 0.65f),
                                            if (SolisV2Prefs.oledPureBlack) Color.Black else cs.background
                                        )
                                    )
                                )
                        )

                        // 顶部返回与小窗切换按钮
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SolisLiquidGlassSurface(
                                shape = CircleShape,
                                elevation = 4.dp,
                                modifier = Modifier.size(40.dp).clickable { onBack() }
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = cs.onSurface, modifier = Modifier.size(20.dp))
                                }
                            }
                            if (rawEpisodes.isNotEmpty()) {
                                SolisLiquidGlassSurface(
                                    shape = CircleShape,
                                    elevation = 4.dp,
                                    modifier = Modifier.clickable { startInlinePreview(0) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Filled.VideoLibrary, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                        Text("小窗预览", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.primary)
                                    }
                                }
                            }
                        }

                        // 封面海报 + 片名信息
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            AsyncImage(
                                model = cleanPoster,
                                contentDescription = detail.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(106.dp)
                                    .height(152.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = detail.title,
                                    color = Color.White,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isLoadingRoutes) "正在解析多线路片源..." else "${detail.routes.size} 条线路 · 共 ${rawEpisodes.size} 集",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 12.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = cs.primary,
                                        modifier = Modifier.clickable(enabled = rawEpisodes.isNotEmpty()) {
                                            currentRoute?.let { onPlayEpisode(it.name, rawEpisodes, 0) }
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("立即播放", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                    }
                                    SolisLiquidGlassSurface(
                                        shape = CircleShape,
                                        elevation = 4.dp,
                                        modifier = Modifier.size(36.dp).clickable {
                                            isFav = PlayerPrefs.toggleFavorite(
                                                context,
                                                FavoriteVod(detail.id, detail.sourceKey, detail.title, detail.poster, System.currentTimeMillis())
                                            )
                                            Toast.makeText(context, if (isFav) "已加入收藏" else "已取消收藏", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                contentDescription = "收藏",
                                                tint = if (isFav) Color(0xFFEF4444) else cs.onSurface,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    SolisLiquidGlassSurface(
                                        shape = CircleShape,
                                        elevation = 4.dp,
                                        modifier = Modifier.size(36.dp).clickable { onQuickSearch(detail.title) }
                                    ) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.Search, contentDescription = "换源聚搜", tint = cs.onSurface, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. 剧情简介（可折叠展开）
            if (detail.description.isNotBlank()) {
                item(key = "detail_desc") {
                    SolisLiquidGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        elevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable { expandDesc = !expandDesc }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("剧情简介", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = cs.primary)
                            Text(
                                text = detail.description.replace(Regex("<[^>]*>"), "").trim(),
                                fontSize = 13.sp,
                                color = cs.onSurfaceVariant,
                                maxLines = if (expandDesc) 20 else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 3. 多线路选择条
            if (detail.routes.isNotEmpty()) {
                item(key = "detail_routes") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("播放线路 (${detail.routes.size})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (rawEpisodes.size > 12) {
                                    Surface(
                                        shape = CircleShape,
                                        color = cs.primary.copy(alpha = 0.14f),
                                        modifier = Modifier.clickable { showJumpDialog = true }
                                    ) {
                                        Text(
                                            text = "跳集",
                                            color = cs.primary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = cs.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.clickable { reverseOrder = !reverseOrder }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Filled.SwapVert, contentDescription = null, modifier = Modifier.size(13.dp))
                                        Text(if (reverseOrder) "倒序" else "正序", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(detail.routes) { idx, route ->
                                val active = idx == safeRouteIdx
                                Surface(
                                    shape = CircleShape,
                                    color = if (active) cs.primary else cs.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.clickable { selectedRouteIdx = idx }
                                ) {
                                    Text(
                                        text = "${route.name} (${route.episodes.size})",
                                        color = if (active) cs.onPrimary else cs.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. 超过 50 集时自动展示分段胶囊（1-50, 51-100...）
            if (chunks.size > 1) {
                item(key = "detail_ep_chunks") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(chunks) { cIdx, list ->
                            val start = cIdx * chunkSize + 1
                            val end = start + list.size - 1
                            val active = cIdx == safeChunkIdx
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) cs.tertiary else cs.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.clickable { selectedChunkIdx = cIdx }
                            ) {
                                Text(
                                    text = "$start-$end",
                                    color = if (active) Color.White else cs.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 5. 选集网格（自动高亮 4K / HDR / 杜比 / 文件大小徽标）
            if (isLoadingRoutes && rawEpisodes.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = cs.primary)
                    }
                }
            } else if (visibleEpisodes.isNotEmpty() && currentRoute != null) {
                val epRows = visibleEpisodes.chunked(3)
                itemsIndexed(epRows) { rIdx, rowEps ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowEps.forEachIndexed { cIdx, ep ->
                            val displayPos = safeChunkIdx * chunkSize + rIdx * 3 + cIdx
                            val originalIdx = if (reverseOrder) (rawEpisodes.size - 1 - displayPos).coerceAtLeast(0) else displayPos
                            val tag = remember(ep.name) { extractEpTag(ep.name) }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cs.surfaceVariant.copy(alpha = 0.52f),
                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        if (inlinePreviewMode) {
                                            startInlinePreview(originalIdx)
                                        } else {
                                            onPlayEpisode(currentRoute.name, rawEpisodes, originalIdx)
                                        }
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = ep.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (tag != null) {
                                        Text(
                                            text = tag,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.primary
                                        )
                                    }
                                }
                            }
                        }
                        repeat(3 - rowEps.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
