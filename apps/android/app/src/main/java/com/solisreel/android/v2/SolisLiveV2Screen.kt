package com.solisreel.android.v2

import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.solisreel.android.LiveChannel
import com.solisreel.android.LiveSource
import com.solisreel.android.core.SolisNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private fun v2ParseLiveSources(raw: Any?): List<LiveSource> {
    val array = when (raw) {
        is JSONArray -> raw
        is JSONObject -> raw.optJSONArray("list") ?: raw.optJSONArray("lives") ?: JSONArray()
        else -> JSONArray()
    }
    return buildList {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val key = obj.optString("key").ifBlank { obj.optString("name") }
            val name = obj.optString("name", key)
            val url = obj.optString("url")
            if (key.isNotBlank()) add(LiveSource(key, name, url))
        }
    }
}

private fun v2ParseLiveChannels(raw: Any?): List<LiveChannel> {
    val array = when (raw) {
        is JSONArray -> raw
        is JSONObject -> raw.optJSONArray("list") ?: raw.optJSONArray("channels") ?: JSONArray()
        else -> JSONArray()
    }
    return buildList {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name")
            val url = obj.optString("url")
            val ua = obj.optString("ua").ifBlank { obj.optString("user_agent") }
            if (name.isNotBlank() && url.isNotBlank()) {
                add(LiveChannel(name, url, obj.optString("group"), obj.optString("logo"), ua))
            }
        }
    }
}

/**
 * SolisReel 2.0 直播分屏秒切中心：
 * 上屏 16:9 预热内嵌小窗（点击频道 <1s 瞬切，带实时画质徽标与一键全屏）+ 下屏双列（左分组 / 右频道列表）
 */
@OptIn(UnstableApi::class)
@Composable
fun SolisLiveV2Screen(
    onPlayChannelFullscreen: (LiveChannel, List<LiveChannel>, String, List<LiveChannel>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val livePrefs = remember(context) { context.getSharedPreferences("solis_live_prefs", Context.MODE_PRIVATE) }

    var liveSources by remember { mutableStateOf<List<LiveSource>>(emptyList()) }
    var selectedSourceKey by remember { mutableStateOf("") }
    var channels by remember { mutableStateOf<List<LiveChannel>>(emptyList()) }
    var globalLiveUa by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var activeChannel by remember { mutableStateOf<LiveChannel?>(null) }
    var loading by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showSourcePicker by remember { mutableStateOf(false) }

    // 预热内嵌小窗 ExoPlayer
    val previewPlayer = remember { SolisEnginePrewarm.acquire(context, isLive = true) }
    var isMuted by remember { mutableStateOf(false) }
    var videoW by remember { mutableIntStateOf(0) }
    var videoH by remember { mutableIntStateOf(0) }
    var previewBuffering by remember { mutableStateOf(false) }

    DisposableEffect(previewPlayer) {
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                videoW = videoSize.width
                videoH = videoSize.height
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                previewBuffering = (playbackState == Player.STATE_BUFFERING)
            }
        }
        previewPlayer.addListener(listener)
        onDispose {
            previewPlayer.removeListener(listener)
            runCatching { previewPlayer.stop(); previewPlayer.release() }
        }
    }

    fun zapToChannel(ch: LiveChannel) {
        activeChannel = ch
        videoW = 0
        videoH = 0
        previewBuffering = true
        val ua = ch.ua.ifBlank { globalLiveUa }.ifBlank { "okhttp/4.12.0" }
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(ua)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(6_000)
            .setReadTimeoutMs(8_000)
        val mediaSource = DefaultMediaSourceFactory(httpFactory).createMediaSource(MediaItem.fromUri(ch.url))
        previewPlayer.setMediaSource(mediaSource)
        previewPlayer.volume = if (isMuted) 0f else 1f
        previewPlayer.prepare()
        previewPlayer.playWhenReady = true
    }

    fun loadLiveSource(src: LiveSource) {
        selectedSourceKey = src.key
        livePrefs.edit().putString("last_live_key", src.key).apply()
        scope.launch {
            loading = true
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val chRes = SolisNative.call("live_fetch_channels", JSONObject().apply {
                        put("key", src.key)
                        put("url", src.url)
                        put("live_id", src.key)
                    })
                    v2ParseLiveChannels(chRes)
                }.getOrDefault(emptyList())
            }
            channels = loaded
            selectedGroup = null
            loading = false
            loaded.firstOrNull()?.let { zapToChannel(it) }
        }
    }

    LaunchedEffect(Unit) {
        loading = true
        runCatching {
            val (ua, list) = withContext(Dispatchers.IO) {
                val settingsObj = SolisNative.call("get_settings") as? JSONObject
                val gUa = settingsObj?.optString("live_user_agent").orEmpty().trim()
                val res = SolisNative.call("list_lives")
                gUa to v2ParseLiveSources(res)
            }
            globalLiveUa = ua
            liveSources = list
            if (list.isNotEmpty()) {
                val saved = livePrefs.getString("last_live_key", "").orEmpty()
                val chosen = list.firstOrNull { it.key == saved } ?: list.first()
                loadLiveSource(chosen)
            } else {
                loading = false
            }
        }.onFailure {
            Toast.makeText(context, "加载直播源失败: ${it.message}", Toast.LENGTH_SHORT).show()
            loading = false
        }
    }

    if (showSourcePicker) {
        AlertDialog(
            onDismissRequest = { showSourcePicker = false },
            title = { Text("切换直播源 (${liveSources.size})", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(liveSources, key = { it.key }) { src ->
                        val active = src.key == selectedSourceKey
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) cs.primary.copy(alpha = 0.2f) else cs.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth().clickable {
                                showSourcePicker = false
                                loadLiveSource(src)
                            }
                        ) {
                            Text(
                                text = src.name,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) cs.primary else cs.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSourcePicker = false }) { Text("关闭") } }
        )
    }

    val routeSuffixRegex = remember { Regex("\\s*[\\(（]线路\\d+[\\)）]$") }
    fun normName(raw: String): String = raw.trim().replace(routeSuffixRegex, "").trim().ifBlank { raw.trim() }

    val uniqueAll = remember(channels) { channels.distinctBy { normName(it.name) } }
    val routeCounts = remember(channels) { channels.groupingBy { normName(it.name) }.eachCount() }
    val groups = remember(channels) {
        channels.map { it.group.ifBlank { "默认分组" } }.distinct()
    }
    val filteredChannels = remember(channels, uniqueAll, selectedGroup, query) {
        val base = if (selectedGroup == null) uniqueAll else channels.filter { it.group.ifBlank { "默认分组" } == selectedGroup }.distinctBy { normName(it.name) }
        val q = query.trim().lowercase()
        if (q.isEmpty()) base else base.filter { it.name.lowercase().contains(q) }
    }
    val activeSourceName = liveSources.firstOrNull { it.key == selectedSourceKey }?.name ?: "选择直播源"

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 56.dp, bottom = 84.dp)
    ) {
        // 1. 顶部 16:9 实时直播预览小窗
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black)
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = previewPlayer
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        keepScreenOn = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (previewBuffering) {
                CircularProgressIndicator(
                    color = cs.primary,
                    modifier = Modifier.size(32.dp).align(Alignment.Center)
                )
            }

            // 顶部画质徽标
            val badges = remember(videoW, videoH, activeChannel?.name) {
                if (SolisV2Prefs.showMediaBadges) {
                    SolisMediaBadgeExtractor.extract(previewPlayer.currentTracks, videoW, videoH, activeChannel?.name.orEmpty())
                } else emptyList()
            }
            if (badges.isNotEmpty()) {
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    badges.forEach { b ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (b.highlight) cs.primary.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = b.label,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // 底部控制渐变条
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFEF4444)))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = activeChannel?.name ?: "点击下方频道秒开直播",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        isMuted = !isMuted
                        previewPlayer.volume = if (isMuted) 0f else 1f
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        contentDescription = "静音",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        val ch = activeChannel ?: return@IconButton
                        previewPlayer.pause()
                        val targetNorm = normName(ch.name)
                        val backups = channels.filter { it !== ch && normName(it.name) == targetNorm }
                        onPlayChannelFullscreen(ch, backups, globalLiveUa, channels)
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = "全屏播放",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 2. 直播源切换 + 频道快搜条
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SolisLiquidGlassSurface(
                shape = RoundedCornerShape(16.dp),
                elevation = 4.dp,
                modifier = Modifier.clickable { showSourcePicker = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                    Text(activeSourceName, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜频道（CCTV / 卫视）", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).height(46.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        // 3. 下屏双列：左侧分组栏 + 右侧频道列表
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = cs.primary)
            }
        } else if (channels.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无直播频道，请先导入含直播源的订阅", color = cs.onSurfaceVariant, fontSize = 13.sp)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 左分组
                LazyColumn(
                    modifier = Modifier.width(104.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item {
                        val active = selectedGroup == null
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) cs.primary else cs.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth().clickable { selectedGroup = null }
                        ) {
                            Text(
                                text = "全部 (${uniqueAll.size})",
                                color = if (active) cs.onPrimary else cs.onSurface,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                            )
                        }
                    }
                    items(groups, key = { it }) { g ->
                        val active = selectedGroup == g
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) cs.primary else cs.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth().clickable { selectedGroup = g }
                        ) {
                            Text(
                                text = g,
                                color = if (active) cs.onPrimary else cs.onSurface,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                // 右频道列表
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(filteredChannels, key = { "${it.group}_${it.name}_${it.url}" }) { ch ->
                        val isPlayingCh = activeChannel?.url == ch.url
                        val routesNum = routeCounts[normName(ch.name)] ?: 1
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isPlayingCh) cs.primary.copy(alpha = 0.2f) else cs.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (isPlayingCh) cs.primary else Color.White.copy(alpha = 0.1f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { zapToChannel(ch) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LiveTv,
                                    contentDescription = null,
                                    tint = if (isPlayingCh) cs.primary else cs.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = ch.name,
                                    fontSize = 13.sp,
                                    fontWeight = if (isPlayingCh) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isPlayingCh) cs.primary else cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (routesNum > 1) {
                                    Surface(shape = CircleShape, color = cs.primary.copy(alpha = 0.16f)) {
                                        Text(
                                            text = "${routesNum}源",
                                            color = cs.primary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
