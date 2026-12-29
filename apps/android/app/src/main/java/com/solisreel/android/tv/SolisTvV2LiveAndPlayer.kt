package com.solisreel.android.tv

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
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
import com.solisreel.android.v2.LocalSolisV2Theme
import com.solisreel.android.v2.SolisVideoLaunchOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * TV 2.0 极简全屏直播台（对标并超越 CatTV TV 直播 OSD）
 * - 进入即全屏秒播上次观看的频道（ExoPlayer 优先，失败自动切换 MPV 双核）
 * - 透明无框左边缘双栏选台 OSD（分组列 + 三位编号频道列，5 秒无操作自动淡出）
 * - 隐藏 OSD 时：方向键上/下直接秒切台并弹出右上角换台横幅；确定键唤出/收起选台 OSD
 */
@Composable
fun SolisTvV2LiveScreen(
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    val scope = rememberCoroutineScope()
    val livePrefs = remember(ctx) { ctx.getSharedPreferences("solis_live_prefs", Context.MODE_PRIVATE) }

    var sources by remember { mutableStateOf<List<LiveSource>>(emptyList()) }
    var activeSourceIdx by remember { mutableIntStateOf(0) }
    var globalLiveUa by remember { mutableStateOf("") }
    var allChannels by remember { mutableStateOf<List<LiveChannel>>(emptyList()) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var currentChannel by remember { mutableStateOf<LiveChannel?>(null) }
    var useMpv by remember { mutableStateOf(false) }
    var playNonce by remember { mutableIntStateOf(0) }
    var isBuffering by remember { mutableStateOf(true) }
    var resolutionLabel by remember { mutableStateOf("") }
    var isLoadingList by remember { mutableStateOf(true) }

    var osdVisible by remember { mutableStateOf(true) }
    var osdPing by remember { mutableIntStateOf(0) }
    var zapBannerVisible by remember { mutableStateOf(false) }
    var zapBannerPing by remember { mutableIntStateOf(0) }

    val stageFocus = remember { FocusRequester() }

    fun parseSources(raw: Any?): List<LiveSource> {
        val arr: JSONArray? = when (raw) {
            is JSONArray -> raw
            is JSONObject -> raw.optJSONArray("lives") ?: raw.optJSONArray("list")
            is String -> runCatching { JSONArray(raw) }.getOrNull()
            else -> null
        }
        val out = mutableListOf<LiveSource>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val key = o.optString("key", o.optString("id", "")).trim()
                val name = o.optString("name", key).trim()
                val url = o.optString("url", "").trim()
                if (key.isNotBlank()) out.add(LiveSource(key, name, url))
            }
        }
        return out
    }

    fun parseChannels(raw: Any?): List<LiveChannel> {
        val arr: JSONArray? = when (raw) {
            is JSONArray -> raw
            is JSONObject -> raw.optJSONArray("channels") ?: raw.optJSONArray("list")
            is String -> runCatching { JSONArray(raw) }.getOrNull()
            else -> null
        }
        val out = mutableListOf<LiveChannel>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim()
                val url = o.optString("url", "").trim()
                if (name.isBlank() || url.isBlank()) continue
                val group = o.optString("group", "默认分组").trim().ifBlank { "默认分组" }
                val logo = o.optString("logo", "").trim()
                val ua = o.optString("ua", o.optString("user_agent", "")).trim()
                out.add(LiveChannel(name = name, url = url, group = group, logo = logo, ua = ua))
            }
        }
        return out
    }

    // 1. 拉取直播源列表
    LaunchedEffect(Unit) {
        isLoadingList = true
        val loaded = withContext(Dispatchers.IO) {
            parseSources(runCatching { SolisNative.call("list_live_sources") }.getOrNull())
        }
        sources = loaded
        val savedKey = livePrefs.getString("last_live_source_key", "").orEmpty()
        val savedName = livePrefs.getString("last_live_source_name", "").orEmpty()
        val idx = loaded.indexOfFirst { savedKey.isNotBlank() && it.key == savedKey }
            .takeIf { it >= 0 }
            ?: loaded.indexOfFirst { savedName.isNotBlank() && it.name == savedName }.coerceAtLeast(0)
        activeSourceIdx = idx
        if (loaded.isEmpty()) isLoadingList = false
    }

    val activeSource = sources.getOrNull(activeSourceIdx)

    // 2. 拉取当前直播源的频道列表并自动全屏起播
    LaunchedEffect(activeSource?.key) {
        val src = activeSource ?: return@LaunchedEffect
        isLoadingList = true
        livePrefs.edit()
            .putString("last_live_source_key", src.key)
            .putString("last_live_source_name", src.name)
            .commit()
        val res = withContext(Dispatchers.IO) {
            runCatching {
                SolisNative.call("load_live_channels", JSONObject().apply {
                    put("key", src.key)
                    put("source_key", src.key)
                    put("url", src.url)
                })
            }.getOrNull()
        }
        val ua = (res as? JSONObject)?.optString("ua", "").orEmpty()
        globalLiveUa = ua
        val list = parseChannels(res)
        allChannels = list
        val groups = list.map { it.group.ifBlank { "默认分组" } }.distinct()
        val lastChName = livePrefs.getString("last_live_channel_name", "").orEmpty()
        val initialCh = list.firstOrNull { it.name == lastChName } ?: list.firstOrNull()
        selectedGroup = initialCh?.group?.ifBlank { "默认分组" } ?: groups.firstOrNull()
        currentChannel = initialCh
        useMpv = false
        playNonce++
        isLoadingList = false
    }

    val groups = remember(allChannels) {
        allChannels.map { it.group.ifBlank { "默认分组" } }.distinct()
    }
    val visibleChannels = remember(allChannels, selectedGroup) {
        val grp = selectedGroup
        val list = if (grp == null) allChannels else allChannels.filter { it.group.ifBlank { "默认分组" } == grp }
        list.distinctBy { it.name.trim() }
    }

    fun selectChannel(ch: LiveChannel, showBanner: Boolean = false) {
        currentChannel = ch
        useMpv = false
        isBuffering = true
        resolutionLabel = ""
        playNonce++
        livePrefs.edit()
            .putString("last_live_channel_name", ch.name)
            .putString("last_live_group", ch.group)
            .commit()
        if (showBanner) {
            zapBannerVisible = true
            zapBannerPing++
        }
    }

    fun zapChannel(delta: Int) {
        val pool = if (visibleChannels.isNotEmpty()) visibleChannels else allChannels
        if (pool.isEmpty()) return
        val curIdx = pool.indexOfFirst { it.name == currentChannel?.name }.let { if (it < 0) 0 else it }
        val nextIdx = (curIdx + delta + pool.size) % pool.size
        selectChannel(pool[nextIdx], showBanner = true)
    }

    // OSD 6 秒无操作自动淡出
    LaunchedEffect(osdVisible, osdPing) {
        if (osdVisible) {
            delay(6500)
            osdVisible = false
            runCatching { stageFocus.requestFocus() }
        }
    }

    // 换台横幅 3 秒自动淡出
    LaunchedEffect(zapBannerVisible, zapBannerPing) {
        if (zapBannerVisible) {
            delay(3200)
            zapBannerVisible = false
        }
    }

    BackHandler {
        if (osdVisible) {
            osdVisible = false
            runCatching { stageFocus.requestFocus() }
        } else {
            onBack()
        }
    }

    val activeUrl = currentChannel?.url.orEmpty()
    val activeUa = currentChannel?.ua?.ifBlank { globalLiveUa }?.ifBlank { "Mozilla/5.0" } ?: "Mozilla/5.0"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(stageFocus)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionCenter, Key.Enter, Key.Menu -> {
                        if (!osdVisible) {
                            osdVisible = true
                            osdPing++
                            true
                        } else {
                            osdPing++
                            false
                        }
                    }
                    Key.DirectionUp -> {
                        if (!osdVisible) {
                            zapChannel(-1)
                            true
                        } else {
                            osdPing++
                            false
                        }
                    }
                    Key.DirectionDown -> {
                        if (!osdVisible) {
                            zapChannel(1)
                            true
                        } else {
                            osdPing++
                            false
                        }
                    }
                    Key.DirectionLeft, Key.DirectionRight -> {
                        if (osdVisible) osdPing++
                        false
                    }
                    else -> false
                }
            }
    ) {
        // 1. 全屏双核直播渲染层（ExoPlayer 优先，遇解码或协议错误自动切 MPV）
        if (activeUrl.isNotBlank()) {
            if (!useMpv) {
                val exoPlayer = remember(activeUrl, playNonce) {
                    val factory = DefaultHttpDataSource.Factory()
                        .setUserAgent(activeUa)
                        .setAllowCrossProtocolRedirects(true)
                        .setConnectTimeoutMs(10000)
                        .setReadTimeoutMs(12000)
                    ExoPlayer.Builder(ctx)
                        .setMediaSourceFactory(DefaultMediaSourceFactory(factory))
                        .build().apply {
                            playWhenReady = true
                            setMediaItem(MediaItem.fromUri(activeUrl))
                            prepare()
                        }
                }
                DisposableEffect(exoPlayer) {
                    val listener = object : Player.Listener {
                        override fun onPlaybackStateChanged(state: Int) {
                            isBuffering = state == Player.STATE_BUFFERING
                        }
                        override fun onVideoSizeChanged(videoSize: VideoSize) {
                            if (videoSize.width > 0 && videoSize.height > 0) {
                                resolutionLabel = "${videoSize.width}×${videoSize.height}"
                            }
                        }
                        override fun onPlayerError(error: PlaybackException) {
                            useMpv = true
                        }
                    }
                    exoPlayer.addListener(listener)
                    onDispose {
                        exoPlayer.removeListener(listener)
                        exoPlayer.release()
                    }
                }
                AndroidView(
                    factory = { c ->
                        PlayerView(c).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            player = exoPlayer
                        }
                    },
                    update = { it.player = exoPlayer },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AndroidView(
                    factory = { c ->
                        SolisMpvView(c).apply {
                            initializeSafe()
                            setResizeMode(0)
                        }
                    },
                    update = { view ->
                        view.setVolumePercent(100f)
                        view.loadMediaIfChanged(
                            nonce = playNonce,
                            url = activeUrl,
                            userAgent = activeUa,
                            headers = emptyMap(),
                            preferDvMapping = false,
                            preferSwDecode = false,
                            startPositionMs = 0L
                        )
                    },
                    onRelease = { it.destroySafe() },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 2. 缓冲提示
        if (isBuffering) {
            SolisVideoLaunchOverlay(
                title = currentChannel?.name ?: "正在连接直播流",
                subtitle = "正在缓冲高清流...",
                modifier = Modifier.fillMaxSize()
            )
        } else if (isLoadingList) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    CircularProgressIndicator(color = v2Theme.accentPrimary, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                    Text(
                        text = "正在加载直播频道...",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 3. 隐藏 OSD 时的右上角极简换台横幅
        AnimatedVisibility(
            visible = zapBannerVisible && !osdVisible && currentChannel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(28.dp)
        ) {
            val ch = currentChannel
            val chIdx = visibleChannels.indexOfFirst { it.name == ch?.name }.coerceAtLeast(0) + 1
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF060B14).copy(alpha = 0.78f),
                border = BorderStroke(1.dp, v2Theme.accentPrimary.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = String.format("%03d", chIdx),
                        color = v2Theme.accentPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Column {
                        Text(ch?.name.orEmpty(), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${ch?.group.orEmpty()} · ${if (useMpv) "MPV" else "ExoPlayer"}${if (resolutionLabel.isNotBlank()) " · $resolutionLabel" else ""}",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // 4. 透明无框左边缘双栏选台 OSD（对标并超越 CatTV TV 直播 OSD）
        AnimatedVisibility(
            visible = osdVisible,
            enter = slideInHorizontally { -it / 2 } + fadeIn(),
            exit = slideOutHorizontally { -it / 2 } + fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xFF04070E).copy(alpha = 0.88f),
                            0.46f to Color(0xFF04070E).copy(alpha = 0.64f),
                            0.72f to Color.Transparent
                        )
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.56f)
                        .padding(start = 24.dp, top = 20.dp, bottom = 20.dp, end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 顶部轻量化控制栏（返回 + 切换直播源 + 切换内核）
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TvLiveMiniPill("退出直播", Icons.AutoMirrored.Rounded.ArrowBack, onBack)
                        if (sources.size > 1) {
                            TvLiveMiniPill(
                                text = activeSource?.name ?: "直播源",
                                icon = Icons.Rounded.SwapHoriz,
                                onClick = {
                                    activeSourceIdx = (activeSourceIdx + 1) % sources.size
                                    osdPing++
                                }
                            )
                        }
                        TvLiveMiniPill(
                            text = if (useMpv) "内核: MPV" else "内核: Exo",
                            icon = Icons.Rounded.Refresh,
                            onClick = {
                                useMpv = !useMpv
                                playNonce++
                                osdPing++
                                Toast.makeText(ctx, "已切换为 ${if (useMpv) "MPV" else "ExoPlayer"} 内核", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    // 左边缘透明双栏：分组列 + 编号频道列
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 分组列
                        LazyColumn(
                            modifier = Modifier
                                .width(156.dp)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(groups, key = { it }) { grp ->
                                val active = grp == selectedGroup
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) v2Theme.accentPrimary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (active) v2Theme.accentPrimary.copy(alpha = 0.85f) else Color.Transparent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvFocusHighlight(cornerRadius = 10.dp, focusedScale = 1.04f)
                                        .clickable {
                                            selectedGroup = grp
                                            osdPing++
                                        }
                                ) {
                                    Text(
                                        text = grp,
                                        color = if (active) Color.White else Color.White.copy(alpha = 0.82f),
                                        fontSize = 14.sp,
                                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        // 编号频道列（001 CCTV-1 ...）
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            itemsIndexed(visibleChannels, key = { idx, ch -> "${idx}_${ch.name}" }) { idx, ch ->
                                val playing = ch.name == currentChannel?.name
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (playing) v2Theme.accentPrimary.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.05f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (playing) v2Theme.accentPrimary else Color.Transparent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvFocusHighlight(cornerRadius = 10.dp, focusedScale = 1.04f)
                                        .clickable {
                                            selectChannel(ch, showBanner = false)
                                            osdPing++
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = String.format("%03d", idx + 1),
                                            color = if (playing) v2Theme.accentPrimary else Color.White.copy(alpha = 0.55f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = ch.name,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = if (playing) FontWeight.ExtraBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (playing) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(v2Theme.accentPrimary)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 底部快捷键提示
                    Text(
                        text = "遥控器：确定键呼出/隐藏频道单 · 上下键直接切台 · 返回键收起/退出",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TvLiveMiniPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
        modifier = Modifier
            .tvFocusHighlight(cornerRadius = 999.dp, focusedScale = 1.07f)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(15.dp))
            Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}
