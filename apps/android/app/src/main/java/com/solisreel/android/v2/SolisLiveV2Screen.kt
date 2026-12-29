package com.solisreel.android.v2

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.solisreel.android.LiveChannel
import com.solisreel.android.LiveSource
import com.solisreel.android.SolisMpvView
import com.solisreel.android.core.SolisNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolisLiveV2Screen(
    onPlayChannelFullscreen: (
        channel: LiveChannel,
        backupChannels: List<LiveChannel>,
        globalLiveUa: String,
        allChannels: List<LiveChannel>
    ) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val livePrefs = remember(ctx) { ctx.getSharedPreferences("solis_live_prefs", Context.MODE_PRIVATE) }

    var sources by remember { mutableStateOf<List<LiveSource>>(emptyList()) }
    var activeSource by remember { mutableStateOf<LiveSource?>(null) }
    var globalLiveUa by remember { mutableStateOf("") }
    var allChannels by remember { mutableStateOf<List<LiveChannel>>(emptyList()) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var showSourceSheet by remember { mutableStateOf(false) }

    var previewChannel by remember { mutableStateOf<LiveChannel?>(null) }
    var previewMuted by remember { mutableStateOf(false) }
    var previewUseMpv by remember { mutableStateOf(false) }
    var previewNonce by remember { mutableIntStateOf(0) }
    var previewBuffering by remember { mutableStateOf(false) }
    var previewResolution by remember { mutableStateOf("") }
    var previewPausedForFullscreen by remember { mutableStateOf(false) }

    fun parseSources(raw: Any?): List<LiveSource> {
        val arr: JSONArray? = when (raw) {
            is JSONArray -> raw
            is JSONObject -> raw.optJSONArray("lives") ?: raw.optJSONArray("list")
            is String -> runCatching { JSONArray(raw) }.getOrNull()
            else -> null
        }
        val result = mutableListOf<LiveSource>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val key = o.optString("key", o.optString("id", "")).trim()
                val name = o.optString("name", key).trim()
                val url = o.optString("url", "").trim()
                if (key.isNotBlank()) result.add(LiveSource(key, name, url))
            }
        }
        return result
    }

    fun parseChannels(raw: Any?): List<LiveChannel> {
        val arr: JSONArray? = when (raw) {
            is JSONArray -> raw
            is JSONObject -> raw.optJSONArray("channels") ?: raw.optJSONArray("list")
            is String -> runCatching { JSONArray(raw) }.getOrNull()
            else -> null
        }
        val result = mutableListOf<LiveChannel>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim()
                val url = o.optString("url", "").trim()
                if (name.isBlank() || url.isBlank()) continue
                val group = o.optString("group", "默认分组").trim().ifBlank { "默认分组" }
                val logo = o.optString("logo", "").trim()
                val ua = o.optString("ua", "").trim()
                result.add(LiveChannel(name, url, group, logo, ua))
            }
        }
        return result
    }

    fun loadSourceChannels(src: LiveSource) {
        activeSource = src
        livePrefs.edit().putString("last_live_key", src.key).apply()
        isLoading = true
        allChannels = emptyList()
        selectedGroup = null
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val res = SolisNative.call(
                        "live_fetch_channels",
                        JSONObject().apply {
                            put("key", src.key)
                            put("url", src.url)
                            put("live_id", src.key)
                        }
                    )
                    parseChannels(res)
                }.getOrDefault(emptyList())
            }
            allChannels = loaded
            if (previewChannel == null || loaded.none { it.url == previewChannel?.url }) {
                previewChannel = loaded.firstOrNull()
                previewUseMpv = false
                previewPausedForFullscreen = false
                previewResolution = ""
                previewNonce += 1
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        val (ua, srcs) = withContext(Dispatchers.IO) {
            val sObj = runCatching { SolisNative.call("get_settings") as? JSONObject }.getOrNull()
            val liveUa = sObj?.optString("live_user_agent").orEmpty().trim()
            val list = runCatching { parseSources(SolisNative.call("list_lives")) }.getOrDefault(emptyList())
            liveUa to list
        }
        globalLiveUa = ua
        sources = srcs
        val savedKey = livePrefs.getString("last_live_key", "").orEmpty()
        val chosen = srcs.firstOrNull { it.key == savedKey } ?: srcs.firstOrNull()
        if (chosen != null) {
            loadSourceChannels(chosen)
        } else {
            isLoading = false
        }
    }

    val groups = remember(allChannels) {
        allChannels.map { it.group.ifBlank { "默认分组" } }.distinct()
    }

    val groupedByName = remember(allChannels) {
        allChannels.groupBy { it.name.trim() }
    }

    val filteredUniqueChannels = remember(allChannels, selectedGroup, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allChannels
            .asSequence()
            .filter { ch ->
                val groupOk = selectedGroup == null || ch.group.ifBlank { "默认分组" } == selectedGroup
                val searchOk = q.isBlank() || ch.name.lowercase().contains(q) || ch.group.lowercase().contains(q)
                groupOk && searchOk
            }
            .distinctBy { it.name.trim() }
            .toList()
    }

    val exoPlayer = remember(ctx) {
        ExoPlayer.Builder(ctx).build().apply {
            playWhenReady = true
        }
    }

    fun launchFullscreenCleanly(ch: LiveChannel) {
        // Immediately stop both ExoPlayer & MPV preview so ZERO dual-audio conflict occurs!
        previewPausedForFullscreen = true
        runCatching { exoPlayer.stop() }
        val backups = groupedByName[ch.name.trim()].orEmpty()
        onPlayChannelFullscreen(ch, backups, globalLiveUa, allChannels)
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                previewBuffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    previewResolution = "${videoSize.width} × ${videoSize.height}"
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (!previewPausedForFullscreen && previewChannel != null && !previewUseMpv) {
                    previewUseMpv = true
                    previewNonce += 1
                    previewBuffering = false
                    exoPlayer.stop()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            runCatching { exoPlayer.release() }
        }
    }

    LaunchedEffect(previewChannel?.url, previewUseMpv, previewNonce, previewPausedForFullscreen) {
        val ch = previewChannel
        if (previewPausedForFullscreen || ch == null || ch.url.isBlank()) {
            exoPlayer.stop()
            previewBuffering = false
            return@LaunchedEffect
        }
        if (previewUseMpv) {
            exoPlayer.stop()
            previewBuffering = false
            return@LaunchedEffect
        }
        previewBuffering = true
        previewResolution = ""
        runCatching {
            val ua = ch.ua.ifBlank { globalLiveUa.ifBlank { "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36" } }
            val httpFactory = DefaultHttpDataSource.Factory()
                .setUserAgent(ua)
                .setAllowCrossProtocolRedirects(true)
            val mediaSource = DefaultMediaSourceFactory(httpFactory)
                .createMediaSource(MediaItem.fromUri(ch.url))
            exoPlayer.setMediaSource(mediaSource)
            exoPlayer.volume = if (previewMuted) 0f else 1f
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }.onFailure {
            previewUseMpv = true
            previewNonce += 1
            previewBuffering = false
        }

        delay(2400L)
        if (!previewPausedForFullscreen && !previewUseMpv && previewChannel?.url == ch.url && exoPlayer.videoSize.width == 0) {
            previewUseMpv = true
            previewNonce += 1
            previewBuffering = false
            exoPlayer.stop()
        }
    }

    LaunchedEffect(previewMuted, previewUseMpv) {
        if (!previewUseMpv) exoPlayer.volume = if (previewMuted) 0f else 1f
    }

    val pulseTransition = rememberInfiniteTransition(label = "live_dot_pulse")
    val v2Theme = LocalSolisV2Theme.current; val liveDotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "live_dot_alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(v2Theme.bgBase)
            .statusBarsPadding()
    ) {
        // 1. TOP BROADCAST HEADER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.LiveTv, null, tint = Color(0xFFFF4D6D), modifier = Modifier.size(21.dp))
                Text("直播演播厅", color = v2Theme.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.08f),
                border = BorderStroke(0.8.dp, v2Theme.borderColor),
                modifier = Modifier.clickable { showSourceSheet = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = activeSource?.name ?: "选择直播源",
                        color = SolisV2Colors.AccentCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Icon(Icons.Rounded.ExpandMore, null, tint = SolisV2Colors.AccentCyan, modifier = Modifier.size(16.dp))
                }
            }
        }

        // 2. 16:9 LIVE PLAYER (Auto MPV fallback + Clean Fullscreen Audio Stop)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                .background(Color.Black)
        ) {
            val activeCh = previewChannel
            if (activeCh != null) {
                if (previewPausedForFullscreen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                previewPausedForFullscreen = false
                                previewNonce += 1
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SolisV2Colors.AccentCyan.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, SolisV2Colors.AccentCyan),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = SolisV2Colors.AccentCyan, modifier = Modifier.size(28.dp))
                                }
                            }
                            Text("点击恢复小窗播放 · ${activeCh.name}", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else if (previewUseMpv) {
                    val effectiveUa = activeCh.ua.ifBlank { globalLiveUa.ifBlank { null } }
                    AndroidView(
                        factory = { context ->
                            SolisMpvView(context).apply {
                                initializeSafe()
                                setResizeMode(0)
                            }
                        },
                        update = { view ->
                            view.setVolumePercent(if (previewMuted) 0f else 100f)
                            view.loadMediaIfChanged(
                                nonce = previewNonce,
                                url = activeCh.url,
                                userAgent = effectiveUa,
                                headers = emptyMap(),
                                preferDvMapping = false,
                                preferSwDecode = false,
                                startPositionMs = 0L
                            )
                        },
                        onRelease = { it.destroySafe() },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AndroidView(
                        factory = { context ->
                            PlayerView(context).apply {
                                useController = false
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                player = exoPlayer
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        border = BorderStroke(0.7.dp, Color(0xFFFF4D6D).copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(liveDotAlpha)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF4D6D))
                            )
                            Text("LIVE", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        modifier = Modifier.clickable {
                            previewPausedForFullscreen = false
                            previewUseMpv = !previewUseMpv
                            previewNonce += 1
                        }
                    ) {
                        Text(
                            text = if (previewUseMpv) "MPV" else "EXO",
                            color = SolisV2Colors.AccentCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (previewResolution.isNotBlank() && !previewPausedForFullscreen) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.56f)
                        ) {
                            Text(
                                text = previewResolution,
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f),
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { previewMuted = !previewMuted }
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (previewMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = "静音",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = SolisV2Colors.AccentCyan.copy(alpha = 0.92f),
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { launchFullscreenCleanly(activeCh) }
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = "全屏播放",
                                tint = Color(0xFF04101C),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .clickable { launchFullscreenCleanly(activeCh) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeCh.name,
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "全屏播放",
                        color = SolisV2Colors.AccentCyan,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (previewBuffering && !previewPausedForFullscreen) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        SolisCinemaLoadingPill(text = "正在连接直播流…")
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isLoading) SolisCinemaLoadingPill(text = "正在加载频道列表…")
                    else Text("暂无可预览频道", color = SolisV2Colors.TextMuted, fontSize = 13.sp)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 3. COMPACT GLASS SEARCH BAR
        SolisLiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(40.dp),
            cornerRadius = 13.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Search, null, tint = SolisV2Colors.TextMuted, modifier = Modifier.size(17.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text("搜频道（CCTV / 卫视 / 4K）", color = SolisV2Colors.TextMuted, fontSize = 13.sp, maxLines = 1)
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = v2Theme.textPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(SolisV2Colors.AccentCyan),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "清空",
                        tint = SolisV2Colors.TextMuted,
                        modifier = Modifier.size(17.dp).clickable { searchQuery = "" }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // 4. 2-COLUMN SPLIT GROUP + NUMBERED CHANNEL LIST (CatTV-style ultra-fast zapping!)
        if (isLoading && allChannels.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(5) {
                    SolisShimmerBox(modifier = Modifier.fillMaxWidth().height(50.dp), cornerRadius = 13.dp)
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // LEFT COLUMN: GROUPS (32%)
                LazyColumn(
                    modifier = Modifier
                        .weight(0.34f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item(key = "grp_all") {
                        LiveLeftGroupTile(
                            label = "全部 (${groupedByName.size})",
                            selected = selectedGroup == null,
                            onClick = { selectedGroup = null }
                        )
                    }
                    items(groups, key = { it }) { grp ->
                        LiveLeftGroupTile(
                            label = grp,
                            selected = selectedGroup == grp,
                            onClick = { selectedGroup = grp }
                        )
                    }
                }

                // RIGHT COLUMN: NUMBERED CHANNELS (66%)
                LazyColumn(
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    itemsIndexed(filteredUniqueChannels, key = { _, ch -> "${ch.group}_${ch.name}_${ch.url}" }) { idx, ch ->
                        val isSelected = previewChannel?.name == ch.name
                        val backupCount = groupedByName[ch.name.trim()]?.size ?: 1
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = if (isSelected) SolisV2Colors.AccentCyan.copy(alpha = 0.18f)
                            else if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else v2Theme.cardBg,
                            border = BorderStroke(
                                width = if (isSelected) 1.1.dp else 0.7.dp,
                                color = if (isSelected) SolisV2Colors.AccentCyan.copy(alpha = 0.78f)
                                else v2Theme.borderColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isSelected && !previewPausedForFullscreen) {
                                        launchFullscreenCleanly(ch)
                                    } else {
                                        previewChannel = ch
                                        previewPausedForFullscreen = false
                                        previewUseMpv = false
                                        previewResolution = ""
                                        previewNonce += 1
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 11.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = if (isSelected) SolisV2Colors.AccentCyan else SolisV2Colors.TextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.name,
                                        color = if (isSelected) SolisV2Colors.AccentCyan else v2Theme.textPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (backupCount > 1) {
                                        Text(
                                            text = "$backupCount 路信号",
                                            color = SolisV2Colors.TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = "全屏",
                                    tint = if (isSelected) SolisV2Colors.AccentCyan else v2Theme.textSecondary,
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clickable { launchFullscreenCleanly(ch) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSourceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSourceSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = if (v2Theme.isLight) v2Theme.cardBg else Color(0xFF0E121C),
            contentColor = v2Theme.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("切换直播源 (${sources.size})", color = v2Theme.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(sources, key = { it.key }) { src ->
                        val selected = activeSource?.key == src.key
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) SolisV2Colors.AccentCyan.copy(alpha = 0.18f) else if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.06f),
                            border = BorderStroke(
                                if (selected) 1.dp else 0.7.dp,
                                if (selected) SolisV2Colors.AccentCyan else v2Theme.borderColor
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showSourceSheet = false
                                    loadSourceChannels(src)
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = src.name,
                                    color = if (selected) SolisV2Colors.AccentCyan else v2Theme.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                                if (selected) {
                                    Icon(Icons.Rounded.Check, null, tint = SolisV2Colors.AccentCyan, modifier = Modifier.size(18.dp))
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
private fun LiveLeftGroupTile(label: String, selected: Boolean, onClick: () -> Unit) { val v2Theme = LocalSolisV2Theme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SolisV2Colors.AccentCyan.copy(alpha = 0.22f) else if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.05f),
        border = BorderStroke(
            width = if (selected) 1.dp else 0.6.dp,
            color = if (selected) SolisV2Colors.AccentCyan.copy(alpha = 0.8f) else v2Theme.borderColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            color = if (selected) SolisV2Colors.AccentCyan else v2Theme.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp)
        )
    }
}
