package com.solisreel.android.v2

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.solisreel.android.HistoryScreen
import com.solisreel.android.HomeScreen
import com.solisreel.android.LiveChannel
import com.solisreel.android.LiveScreen
import com.solisreel.android.Media3PlayerOverlay
import com.solisreel.android.MusicHubScreen
import com.solisreel.android.MusicMiniPlayerBar
import com.solisreel.android.MusicPlaybackManager
import com.solisreel.android.MusicPlayerScreen
import com.solisreel.android.PlayerSession
import com.solisreel.android.SearchScreen
import com.solisreel.android.SettingsScreen
import com.solisreel.android.SolisAmbientBackdrop
import com.solisreel.android.SolisBgPrefs
import com.solisreel.android.VodDetail
import com.solisreel.android.VodDetailFullScreen
import com.solisreel.android.VodEpisode
import com.solisreel.android.VodRoute
import com.solisreel.android.core.SolisNative
import com.solisreel.android.isAudioMusicSource
import com.solisreel.android.isMusicSession
import com.solisreel.android.resolveSolisTheme
import com.solisreel.android.spider.AndroidSpiderBridge
import com.solisreel.android.tv.SolisTvV2DetailScreen
import com.solisreel.android.tv.SolisTvV2DiscoverScreen
import com.solisreel.android.tv.SolisTvV2FloatingRail
import com.solisreel.android.tv.SolisTvV2HomeScreen
import com.solisreel.android.tv.SolisTvV2LiveScreen
import com.solisreel.android.tv.SolisTvV2SettingsScreen
import com.solisreel.android.tv.TvMode
import com.solisreel.android.tv.TvQrPushDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SolisV2App(
    themeName: String,
    fontScale: Float,
    posterColumns: Int,
    onThemeChange: (String) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onPosterColumnsChange: (Int) -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        SolisV2Prefs.init(context)
        SolisEnginePrewarm.warmUp(context)
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingSearchQuery by remember { mutableStateOf<String?>(null) }
    var activeDetail by remember { mutableStateOf<VodDetail?>(null) }
    var activeDetailLoadingRoutes by remember { mutableStateOf(false) }
    var activePlayer by remember { mutableStateOf<PlayerSession?>(null) }
    var showMusicPlayer by remember { mutableStateOf(false) }
    var showMusicHub by remember { mutableStateOf(false) }
    var forceVideoForNextSession by remember { mutableStateOf(false) }

    val musicAutoVideoState by MusicPlaybackManager.state.collectAsState()
    LaunchedEffect(musicAutoVideoState.autoSwitchToVideoSession) {
        val videoSess = musicAutoVideoState.autoSwitchToVideoSession
        if (videoSess != null) {
            MusicPlaybackManager.clearAutoSwitchToVideo()
            showMusicPlayer = false
            forceVideoForNextSession = true
            activePlayer = videoSess
        }
    }
    LaunchedEffect(activePlayer) {
        val sess = activePlayer
        if (sess != null) {
            if (!forceVideoForNextSession && isMusicSession(sess)) {
                MusicPlaybackManager.startSession(context, sess, forceAudio = false)
                activePlayer = null
                showMusicPlayer = true
            } else if (MusicPlaybackManager.state.value.isPlaying) {
                MusicPlaybackManager.togglePlayPause()
            }
        } else {
            forceVideoForNextSession = false
        }
    }

    val activeTheme = remember(themeName) { resolveSolisTheme(themeName) }
    val visualTheme = remember(themeName) { resolveSolisV2VisualTheme(themeName) }
    var customBgPath by remember { mutableStateOf(SolisBgPrefs.getCustomBgPath(context)) }
    var bgScrimAlpha by remember { mutableStateOf(SolisBgPrefs.getBgScrimAlpha(context)) }
    val scope = rememberCoroutineScope()

    var showQuickSubDialog by remember { mutableStateOf(false) }; var requestedSettingsPanel by remember { mutableStateOf<Int?>(null) }; var openMediaServerNonce by remember { mutableIntStateOf(0) }
    var quickSubName by remember { mutableStateOf("") }
    var quickSubUrl by remember { mutableStateOf("") }
    var importingQuickSub by remember { mutableStateOf(false) }
    var showMusicImportDialog by remember { mutableStateOf(false) }
    var musicImportName by remember { mutableStateOf("") }
    var musicImportUrl by remember { mutableStateOf("") }
    var importingMusicSub by remember { mutableStateOf(false) }
    var homeRefreshTick by remember { mutableIntStateOf(0) }
    var musicRefreshTick by remember { mutableIntStateOf(0) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    // 启动 15 秒后后台低并发静默同步在线订阅（30 分钟防抖；若正在播片则不打断当前页面刷新）
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(15000L)
        val syncRes = withContext(Dispatchers.IO) {
            runCatching {
                SolisNative.call("refresh_subscriptions", JSONObject().put("min_interval_secs", 1800)) as? JSONObject
            }.getOrNull()
        }
        val synced = syncRes?.optInt("synced", 0) ?: 0
        if (synced > 0) {
            if (activePlayer == null) {
                homeRefreshTick++
                musicRefreshTick++
            }
            val msg = syncRes?.optString("message").orEmpty().ifBlank { "已自动同步 $synced 个在线订阅" }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val isTvLayout = remember { TvMode.isWideRailLayout(context) }
    var showTvQrPushDialog by remember { mutableStateOf(false) }
    var tvRailVisible by remember { mutableStateOf(false) }
    var tvRailPing by remember { mutableIntStateOf(0) }

    BackHandler(enabled = activePlayer == null && activeDetail == null && !showMusicHub && !showMusicPlayer) {
        if (isTvLayout && tvRailVisible) {
            tvRailVisible = false
        } else if (selectedTab != 0) {
            selectedTab = 0
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackPressMs <= 2000L) {
                (context as? com.solisreel.android.MainActivity)?.finishByUser() ?: (context as? Activity)?.finish()
            } else {
                lastBackPressMs = now
                Toast.makeText(context, "再按一次返回键退出曜影 2.0", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val tvAppVer = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }.getOrDefault("2.0")
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalSolisV2Theme provides visualTheme) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (isTvLayout && (SolisV2Prefs.oledPureBlack || customBgPath.isBlank())) {
            // TV 端精简为静态影院渐变底图，免除 60fps 全屏粒子重绘，显著提升电视盒子遥控流畅度
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (SolisV2Prefs.oledPureBlack) {
                            Brush.verticalGradient(listOf(Color.Black, Color.Black))
                        } else {
                            Brush.verticalGradient(
                                listOf(
                                    visualTheme.bgBase,
                                    visualTheme.bgElevated,
                                    visualTheme.bgBase
                                )
                            )
                        }
                    )
            )
        } else {
            SolisV2DynamicBackdrop(theme = visualTheme, customBgPath = if (SolisV2Prefs.oledPureBlack) "" else customBgPath, bgScrimAlpha = bgScrimAlpha, modifier = Modifier.fillMaxSize())
        }

        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                if (selectedTab == 0 && !isTvLayout) {
                    val cs = MaterialTheme.colorScheme
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                       Spacer(modifier = Modifier.weight(1f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (selectedTab == 0) {
                                val v2Theme = LocalSolisV2Theme.current
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (v2Theme.isLight) Color.White.copy(alpha = 0.40f) else Color(0xFF0B1222).copy(alpha = 0.28f))
                                        .border(0.85.dp, if (v2Theme.isLight) v2Theme.accentPrimary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.24f), CircleShape)
                                        .clickable { showQuickSubDialog = true }
                                ) {
                                    Text(
                                        text = "+ 订阅",
                                        color = cs.primary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!isTvLayout) {
                    val baseDensity = androidx.compose.ui.platform.LocalDensity.current
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                            density = baseDensity.density,
                            fontScale = baseDensity.fontScale.coerceAtMost(1.06f)
                        )
                    ) {
                        SolisV2FloatingDock(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            onOpenSearch = { selectedTab = 1 },
                            onOpenMusic = { showMusicHub = true }
                        )
                    }
                }
            }
        ) { innerPadding ->
            if (showTvQrPushDialog) {
                TvQrPushDialog(
                    onPushSubscription = { pushedName, pushedUrl ->
                        try {
                            val res = runBlocking {
                                SolisNative.call("import_subscription", JSONObject().apply {
                                    put("url", pushedUrl)
                                    if (pushedName.isNotBlank()) put("name", pushedName)
                                })
                            }
                            val obj = res as? JSONObject ?: JSONObject()
                            val count = obj.optInt("source_count", obj.optInt("imported_count", obj.optInt("sources_count", 0)))
                            val liveCount = obj.optInt("live_count", 0)
                            val summary = if (liveCount > 0) "共 $count 个线路 / $liveCount 个直播源" else "共 $count 个线路"
                            Handler(Looper.getMainLooper()).post {
                                homeRefreshTick++
                                Toast.makeText(context, "扫码推源成功，$summary", Toast.LENGTH_LONG).show()
                            }
                            true to "导入成功（$summary）"
                        } catch (t: Throwable) {
                            false to (t.message ?: "订阅解析失败")
                        }
                    },
                    onPushBackup = { rawJson ->
                        try {
                            val res = runBlocking {
                                SolisNative.call("import_backup", JSONObject().apply {
                                    put("raw_json", rawJson)
                                    put("data", rawJson)
                                })
                            }
                            runCatching {
                                val cookieRes = runBlocking { SolisNative.call("get_drive_cookies") } as? JSONObject
                                if (cookieRes != null) {
                                    val synced = mutableMapOf<String, String>()
                                    val keys = cookieRes.keys()
                                    while (keys.hasNext()) {
                                        val k = keys.next()
                                        val v = cookieRes.optString(k, "")
                                        if (v.isNotBlank()) synced[k] = v
                                    }
                                    if (synced.isNotEmpty()) AndroidSpiderBridge.writeDriveCookiesToDisk(context, synced)
                                }
                            }
                            val summary = (res as? JSONObject)?.optString("message")?.takeIf { it.isNotBlank() } ?: "配置与网盘 Cookie 已恢复"
                            Handler(Looper.getMainLooper()).post {
                                homeRefreshTick++
                                Toast.makeText(context, "扫码恢复成功：$summary", Toast.LENGTH_LONG).show()
                            }
                            true to summary
                        } catch (t: Throwable) {
                            false to (t.message ?: "恢复失败")
                        }
                    },
                    onDismiss = { showTvQrPushDialog = false }
                )
            }

            LaunchedEffect(tvRailVisible, tvRailPing) {
                if (tvRailVisible) {
                    kotlinx.coroutines.delay(5000L)
                    tvRailVisible = false
                }
            }
            val tvHasModalOverlay = isTvLayout && (activeDetail != null || activePlayer != null || showMusicHub || showMusicPlayer)
            LaunchedEffect(tvHasModalOverlay) {
                if (tvHasModalOverlay && tvRailVisible) {
                    tvRailVisible = false
                }
            }

            val tvFocusManager = LocalFocusManager.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isTvLayout) Modifier.padding(innerPadding) else Modifier)
                    .focusProperties {
                        if (tvHasModalOverlay) {
                            canFocus = false
                            enter = { FocusRequester.Cancel }
                        }
                    }
                    .focusGroup()
                    .then(
                        if (isTvLayout && selectedTab != 2 && activePlayer == null && activeDetail == null && !showMusicHub) {
                            Modifier.onPreviewKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.Menu) {
                                    tvRailVisible = !tvRailVisible
                                    if (tvRailVisible) tvRailPing++
                                    return@onPreviewKeyEvent true
                                }
                                // 仅当焦点已在最左侧（moveFocus(Left) 返回 false，无法继续左移）时，再按一下左键呼出左侧栏
                                if (ev.type == KeyEventType.KeyDown && ev.key == Key.DirectionLeft && !tvRailVisible) {
                                    val movedLeft = runCatching { tvFocusManager.moveFocus(FocusDirection.Left) }.getOrDefault(false)
                                    if (!movedLeft) {
                                        tvRailVisible = true
                                        tvRailPing++
                                    }
                                    return@onPreviewKeyEvent true
                                }
                                false
                            }
                        } else Modifier
                    )
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val tvTxVer = com.solisreel.android.tv.SolisTvPageTransitionPrefs.version
                    val effectivePageTx = remember(visualTheme.pageTransition, tvTxVer, isTvLayout) {
                        if (isTvLayout) {
                            val override = com.solisreel.android.tv.SolisTvPageTransitionPrefs.get(context)
                            if (override == "follow_theme") visualTheme.pageTransition else override
                        } else visualTheme.pageTransition
                    }
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            if (isTvLayout) {
                                fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                            } else {
                                val dir = if (targetState >= initialState) 1 else -1
                                when (effectivePageTx) {
                                    "none" -> fadeIn(tween(1)) togetherWith fadeOut(tween(1))
                                    "scale_bloom" -> (fadeIn(tween(340)) + scaleIn(tween(360), initialScale = 0.90f)) togetherWith (fadeOut(tween(220)) + androidx.compose.animation.scaleOut(tween(240), targetScale = 1.05f))
                                    "cyber_snap" -> (fadeIn(tween(180)) + slideInHorizontally(tween(190)) { -it / 10 * dir }) togetherWith fadeOut(tween(130))
                                    "editorial_dissolve" -> (fadeIn(tween(420)) + scaleIn(tween(420), initialScale = 1.025f)) togetherWith fadeOut(tween(300))
                                    else -> (fadeIn(tween(320)) + slideInHorizontally(tween(340)) { it / 6 * dir } + scaleIn(tween(340), initialScale = 0.97f)) togetherWith (fadeOut(tween(200)) + slideOutHorizontally(tween(240)) { -it / 10 * dir })
                                }
                            }
                        },
                        label = "solis_v2_tab"
                    ) { tabIdx ->
                        when (tabIdx) {
                            0 -> key(homeRefreshTick) {
                                if (isTvLayout) {
                                    SolisTvV2HomeScreen(
                                        onOpenLive = { selectedTab = 2 },
                                        onOpenDiscover = { selectedTab = 5 },
                                        onOpenMusic = { showMusicHub = true },
                                        onOpenSearch = { kw -> pendingSearchQuery = kw; selectedTab = 1 },
                                        onOpenHistory = { selectedTab = 3 },
                                        onOpenSettings = { selectedTab = 4 },
                                        onOpenQrPush = { showTvQrPushDialog = true },
                                        onOpenDetail = { detail -> activeDetail = detail },
                                        onPlayVod = { session -> activePlayer = session },
                                        onDetailLoadingChange = { activeDetailLoadingRoutes = it },
                                        onRequestOpenLeftRail = {
                                            if (activeDetail == null && activePlayer == null && !showMusicHub && !showMusicPlayer) {
                                                tvRailVisible = true
                                                tvRailPing++
                                            }
                                        }
                                    )
                                } else {
                                    SolisHomeV2Screen(
                                        posterColumns = posterColumns,
                                        onPlayVod = { session -> activePlayer = session },
                                        onNavigateToSearch = { kw -> pendingSearchQuery = kw; selectedTab = 1 },
                                        onOpenDetail = { detail -> activeDetail = detail },
                                        onDetailLoadingChange = { activeDetailLoadingRoutes = it }
                                    )
                                }
                            }
                            1 -> Box(Modifier.fillMaxSize().statusBarsPadding().padding(bottom = if (isTvLayout) 16.dp else 86.dp)) { SearchScreen(
                                posterColumns = posterColumns,
                                initialQuery = pendingSearchQuery,
                                onConsumeInitialQuery = { pendingSearchQuery = null },
                                onPlayVod = { session -> activePlayer = session },
                                isPlayerActive = (activePlayer != null),
                                onOpenDetail = { detail -> activeDetail = detail }
                            ) }
                            2 -> if (isTvLayout) {
                                SolisTvV2LiveScreen(onBack = { selectedTab = 0 })
                            } else {
                                SolisLiveV2Screen(
                                    onPlayChannelFullscreen = { channel, backupChannels, globalLiveUa, allChannels ->
                                        val initialHeaders = when {
                                            channel.ua.isNotBlank() -> mapOf("User-Agent" to channel.ua)
                                            globalLiveUa.isNotBlank() -> mapOf("User-Agent" to globalLiveUa)
                                            else -> emptyMap()
                                        }
                                        val groupedRoutes = allChannels
                                            .groupBy { it.group.ifBlank { "默认分组" } }
                                            .map { (grpName, chList) ->
                                                val uniqueEps = chList.distinctBy { it.name.trim() }
                                                    .map { ch -> VodEpisode(name = ch.name.trim(), url = ch.url) }
                                                VodRoute(name = grpName, episodes = uniqueEps)
                                            }
                                            .filter { it.episodes.isNotEmpty() }
                                        val activeGroupName = channel.group.ifBlank { "默认分组" }
                                        val activeRoute = groupedRoutes.firstOrNull { it.name == activeGroupName } ?: groupedRoutes.firstOrNull()
                                        val activeEpisodes = activeRoute?.episodes ?: listOf(VodEpisode(channel.name.trim(), channel.url))
                                        val activeIdx = activeEpisodes.indexOfFirst { it.name == channel.name.trim() }.coerceAtLeast(0)
                                        activePlayer = PlayerSession(
                                            title = channel.name,
                                            isLive = true,
                                            routeName = activeRoute?.name ?: activeGroupName,
                                            episodes = activeEpisodes,
                                            currentIndex = activeIdx,
                                            directUrl = channel.url,
                                            headers = initialHeaders,
                                            liveCandidates = listOf(channel) + backupChannels,
                                            liveDefaultUa = globalLiveUa,
                                            routes = groupedRoutes,
                                            liveAllChannels = allChannels
                                        )
                                    }
                                )
                            }
                            3 -> Box(Modifier.fillMaxSize().statusBarsPadding().padding(bottom = if (isTvLayout) 16.dp else 86.dp)) { HistoryScreen(
                                onResumeVod = { entry ->
                                    activePlayer = PlayerSession(
                                        title = if (entry.episodeName.isNotBlank()) "${entry.title} - ${entry.episodeName}" else entry.title,
                                        isLive = false,
                                        sourceKey = entry.sourceKey,
                                        vodId = entry.id,
                                        episodes = listOf(VodEpisode(entry.episodeName.ifBlank { "正片" }, entry.playUrl)),
                                        currentIndex = 0,
                                        directUrl = entry.playUrl
                                    )
                                },
                                onNavigateToSearch = { kw -> pendingSearchQuery = kw; selectedTab = 1 }
                            ) }
                            4 -> if (isTvLayout) {
                                SolisTvV2SettingsScreen(
                                    themeName = themeName,
                                    fontScale = fontScale,
                                    onThemeChange = onThemeChange,
                                    onFontScaleChange = onFontScaleChange,
                                    onOpenQrPush = { showTvQrPushDialog = true },
                                    onRefreshSources = { homeRefreshTick++ },
                                    onBack = { selectedTab = 0 }
                                )
                            } else {
                                SolisV2SettingsHub(
                                    themeName = themeName,
                                    fontScale = fontScale,
                                    posterColumns = posterColumns,
                                    onThemeChange = onThemeChange,
                                    onFontScaleChange = onFontScaleChange,
                                    onPosterColumnsChange = onPosterColumnsChange, customBgPath = customBgPath, bgScrimAlpha = bgScrimAlpha, onCustomBgPathChange = { customBgPath = it }, onBgScrimAlphaChange = { bgScrimAlpha = it; SolisBgPrefs.setBgScrimAlpha(context, it) }, requestedPanel = requestedSettingsPanel, openMediaServerNonce = openMediaServerNonce, onPanelRequestHandled = { requestedSettingsPanel = null },
                                    onRefreshSources = { homeRefreshTick++; musicRefreshTick++ },
                                    settingsSectionContent = { section, onBack ->
                                        SettingsScreen(
                                            themeName = themeName,
                                            fontScale = fontScale,
                                            posterColumns = posterColumns,
                                            onThemeChange = onThemeChange,
                                            onFontScaleChange = onFontScaleChange,
                                            onPosterColumnsChange = onPosterColumnsChange,
                                            customBgPath = customBgPath,
                                            bgScrimAlpha = bgScrimAlpha,
                                            onCustomBgPathChange = { customBgPath = it },
                                            onBgScrimAlphaChange = { bgScrimAlpha = it; SolisBgPrefs.setBgScrimAlpha(context, it) },
                                            onSourcesUpdated = { homeRefreshTick++ },
                                            forcedSection = section,
                                            onBackFromForcedSection = onBack, embedded = true
                                        )
                                    }
                                )
                            }
                            5 -> if (isTvLayout) {
                                SolisTvV2DiscoverScreen(
                                    onBack = { selectedTab = 0 },
                                    onSearchKeyword = { kw -> pendingSearchQuery = kw; selectedTab = 1 }
                                )
                            } else {
                                SolisDiscoverScreen(
                                    onSearchKeyword = { kw -> pendingSearchQuery = kw; selectedTab = 1 }
                                )
                            }
                        }
                    }

                    if (!showMusicPlayer && activePlayer == null) {
                        MusicMiniPlayerBar(
                            onExpand = { showMusicPlayer = true },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }

                // TV 2.0 透明悬浮侧边栏：绝对浮于页面上方，不挤压内容，4.2 秒无操作自动隐藏
                if (isTvLayout && selectedTab != 2 && activePlayer == null && activeDetail == null && !showMusicHub) {
                    SolisTvV2FloatingRail(
                        visible = tvRailVisible,
                        selectedTab = selectedTab,
                        onSelectTab = { tab ->
                            if (showMusicHub || MusicPlaybackManager.state.value.active) {
                                MusicPlaybackManager.stopAndDismiss()
                                showMusicPlayer = false
                            }
                            showMusicHub = false
                            selectedTab = tab
                            tvRailVisible = false
                        },
                        onOpenMusic = {
                            tvRailVisible = false
                            showMusicHub = true
                        },
                        onOpenQrPush = {
                            tvRailVisible = false
                            showTvQrPushDialog = true
                        },
                        onInteraction = { tvRailPing++ },
                        onRequestShow = {
                            tvRailVisible = true
                            tvRailPing++
                        },
                        onRequestDismiss = {
                            tvRailVisible = false
                        },
                        modifier = Modifier.align(Alignment.CenterStart)
                    )
                }
            }
        }

        val quickLocalFilePicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    importingQuickSub = true
                    runCatching {
                        val copiedPath = withContext(Dispatchers.IO) {
                            val dir = java.io.File(context.filesDir, "local_imports").apply { mkdirs() }
                            var displayName = ""
                            runCatching {
                                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                                    if (c.moveToFirst()) displayName = c.getString(0).orEmpty()
                                }
                            }
                            val safeExt = displayName.substringAfterLast('.', "").lowercase().takeIf {
                                it in setOf("zip", "json", "js", "m3u", "m3u8", "txt", "jar", "py")
                            } ?: "json"
                            val fileName = "sub_${System.currentTimeMillis()}.$safeExt"
                            val outFile = java.io.File(dir, fileName)
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                outFile.outputStream().use { output -> input.copyTo(output) }
                            }
                            if (safeExt == "zip") { val extractDir = java.io.File(dir, "quick_pkg_${System.currentTimeMillis()}").apply { mkdirs() }; val baseCanonical = extractDir.canonicalPath; val unzipCharset: (java.nio.charset.Charset) -> Unit = { cs -> java.util.zip.ZipFile(outFile, cs).use { zf -> val entries = zf.entries(); while (entries.hasMoreElements()) { val entry = entries.nextElement(); val dest = java.io.File(extractDir, entry.name); if (dest.canonicalPath.startsWith(baseCanonical + java.io.File.separator)) { if (entry.isDirectory) { dest.mkdirs() } else { dest.parentFile?.mkdirs(); zf.getInputStream(entry).use { input -> dest.outputStream().use { out -> input.copyTo(out) } } } } } } }; val ok = runCatching { unzipCharset(Charsets.UTF_8) }.isSuccess; if (!ok) { extractDir.deleteRecursively(); extractDir.mkdirs(); runCatching { unzipCharset(java.nio.charset.Charset.forName("GBK")) } }; val files = extractDir.walkTopDown().filter { it.isFile && !it.path.contains("__MACOSX") && !it.name.startsWith("._") }.toList(); val hasJs = files.any { it.extension.equals("js", ignoreCase = true) }; val hasJson = files.any { it.extension.equals("json", ignoreCase = true) }; if (hasJs && !hasJson) extractDir.absolutePath else outFile.absolutePath } else outFile.absolutePath
                        }
                        val res = withContext(Dispatchers.IO) {
                            SolisNative.call("import_subscription", JSONObject().apply {
                                put("url", copiedPath)
                                if (quickSubName.isNotBlank()) put("name", quickSubName.trim())
                            }) as? JSONObject
                        }
                        val cnt = res?.optInt("source_count", res.optInt("sources_added", res.optInt("imported_count", 0))) ?: 0
                        Toast.makeText(context, "本地订阅导入成功（共 $cnt 个线路）", Toast.LENGTH_LONG).show()
                        showQuickSubDialog = false
                        musicRefreshTick++
                        homeRefreshTick++
                    }.onFailure {
                        Toast.makeText(context, "本地导入失败: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
                    importingQuickSub = false
                }
            }
        }

        if (showQuickSubDialog) {
            val isLightDlg = visualTheme.isLight
            val dlgBg = if (isLightDlg) Color(0xFFFCFBF8) else Color(0xFF0E1525).copy(alpha = 0.96f)
            val dlgBorder = if (isLightDlg) visualTheme.borderColor else visualTheme.accentPrimary.copy(alpha = 0.42f)
            val fieldBgFocused = if (isLightDlg) Color.White else Color(0xFF0A1020).copy(alpha = 0.78f)
            val fieldBgUnfocused = if (isLightDlg) Color(0xFFF3F4F8) else Color(0xFF0A1020).copy(alpha = 0.56f)
            val fieldBorderUnfocused = if (isLightDlg) Color(0xFF0F172A).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.14f)
            val dlgTextPrimary = if (isLightDlg) Color(0xFF0F172A) else Color.White
            val dlgTextSecondary = if (isLightDlg) Color(0xFF475569) else Color.White.copy(alpha = 0.68f)
            Dialog(
                onDismissRequest = { if (!importingQuickSub) showQuickSubDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(26.dp),
                    color = dlgBg,
                    shadowElevation = 18.dp,
                    border = BorderStroke(1.dp, dlgBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                        .size(40.dp)
                                        .background(
                                            brush = Brush.linearGradient(
                                                listOf(visualTheme.accentPrimary, visualTheme.accentSecondary)
                                            ),
                                            shape = RoundedCornerShape(14.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "添加片源与订阅",
                                        color = dlgTextPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "TVBox 多仓 · M3U 直播 · 私人媒体库",
                                        color = dlgTextSecondary,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clickable(enabled = !importingQuickSub) { showQuickSubDialog = false },
                                shape = CircleShape,
                                color = if (isLightDlg) Color(0xFF0F172A).copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(0.8.dp, if (isLightDlg) Color(0xFF0F172A).copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "关闭",
                                        tint = dlgTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = quickSubName,
                                onValueChange = { quickSubName = it },
                                label = { Text("订阅名称（可选）", color = dlgTextSecondary, fontSize = 13.sp, maxLines = 1) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = fieldBgFocused,
                                    unfocusedContainerColor = fieldBgUnfocused,
                                    focusedBorderColor = visualTheme.accentPrimary,
                                    unfocusedBorderColor = fieldBorderUnfocused,
                                    focusedTextColor = dlgTextPrimary,
                                    unfocusedTextColor = dlgTextPrimary,
                                    cursorColor = visualTheme.accentPrimary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = quickSubUrl,
                                onValueChange = { quickSubUrl = it },
                                label = { Text("订阅链接（TVBox / 多仓 / M3U）", color = dlgTextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = fieldBgFocused,
                                    unfocusedContainerColor = fieldBgUnfocused,
                                    focusedBorderColor = visualTheme.accentPrimary,
                                    unfocusedBorderColor = fieldBorderUnfocused,
                                    focusedTextColor = dlgTextPrimary,
                                    unfocusedTextColor = dlgTextPrimary,
                                    cursorColor = visualTheme.accentPrimary
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !importingQuickSub) { quickLocalFilePicker.launch(arrayOf("*/*")) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isLightDlg) Color(0xFF0284C7).copy(alpha = 0.08f) else Color(0xFF0EA5E9).copy(alpha = 0.12f),
                                border = BorderStroke(0.9.dp, if (isLightDlg) Color(0xFF0284C7).copy(alpha = 0.28f) else Color(0xFF38BDF8).copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text("本地文件", color = if (isLightDlg) Color(0xFF0369A1) else Color(0xFF7DD3FC), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("ZIP · JSON · M3U", color = dlgTextSecondary, fontSize = 10.5.sp, maxLines = 1)
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !importingQuickSub) {
                                        showQuickSubDialog = false
                                        selectedTab = 4
                                        requestedSettingsPanel = 3; openMediaServerNonce += 1
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isLightDlg) Color(0xFF7C3AED).copy(alpha = 0.08f) else Color(0xFF8B5CF6).copy(alpha = 0.12f),
                                border = BorderStroke(0.9.dp, if (isLightDlg) Color(0xFF7C3AED).copy(alpha = 0.28f) else Color(0xFFA78BFA).copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text("私人媒体库", color = if (isLightDlg) Color(0xFF6D28D9) else Color(0xFFC4B5FD), fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("Emby · Jellyfin · DAV", color = dlgTextSecondary, fontSize = 10.5.sp, maxLines = 1)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(44.dp)
                                    .clickable(enabled = !importingQuickSub) { showQuickSubDialog = false },
                                shape = RoundedCornerShape(999.dp),
                                color = if (isLightDlg) Color(0xFFF1F5F9) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(0.9.dp, if (isLightDlg) Color(0xFF0F172A).copy(alpha = 0.10f) else Color.White.copy(alpha = 0.16f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("取消", color = dlgTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            val canSubmit = !importingQuickSub && quickSubUrl.isNotBlank()
                            Box(
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(44.dp)
                                    .background(
                                        brush = Brush.horizontalGradient(
                                            listOf(
                                                visualTheme.accentPrimary.copy(alpha = if (canSubmit) 1f else 0.28f),
                                                visualTheme.accentSecondary.copy(alpha = if (canSubmit) 0.95f else 0.24f)
                                            )
                                        ),
                                        shape = RoundedCornerShape(999.dp)
                                    )
                                    .clickable(enabled = canSubmit) {
                                        val urlText = quickSubUrl.trim()
                                        val nameText = quickSubName.trim()
                                        scope.launch {
                                            importingQuickSub = true
                                            runCatching {
                                                val res = withContext(Dispatchers.IO) {
                                                    SolisNative.call("import_subscription", JSONObject().apply {
                                                        put("url", urlText)
                                                        if (nameText.isNotBlank()) put("name", nameText)
                                                    }) as? JSONObject
                                                }
                                                val cnt = res?.optInt("source_count", res.optInt("imported_count", res.optInt("sources_count", 0))) ?: 0
                                                val liveCnt = res?.optInt("live_count", 0) ?: 0
                                                val msg = if (liveCnt > 0) "订阅导入成功（$cnt 个线路 / $liveCnt 个直播源）" else "订阅导入成功（共 $cnt 个线路）"
                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                quickSubName = ""
                                                quickSubUrl = ""
                                                showQuickSubDialog = false
                                                homeRefreshTick++
                                            }.onFailure {
                                                Toast.makeText(context, "导入失败: ${it.message}", Toast.LENGTH_SHORT).show()
                                            }
                                            importingQuickSub = false
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (importingQuickSub) "导入中..." else "立即导入",
                                    color = if (canSubmit) Color.White else (if (isLightDlg) visualTheme.accentPrimary.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.58f)),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = activeDetail,
            transitionSpec = {
                if (isTvLayout) {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                } else {
                    (slideInVertically(tween(340)) { it / 10 } + scaleIn(tween(340), initialScale = 0.96f) + fadeIn(tween(260))) togetherWith (slideOutVertically(tween(240)) { it / 12 } + fadeOut(tween(200)))
                }
            },
            label = "detail_sheet_anim"
        ) { detail -> if (detail != null) {
            val tvDetailBlockedByOverlay = isTvLayout && (activePlayer != null || showMusicHub || showMusicPlayer)
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .focusProperties {
                        if (tvDetailBlockedByOverlay) {
                            canFocus = false
                            enter = { FocusRequester.Cancel }
                        }
                    }
                    .focusGroup(),
                color = visualTheme.bgBase
            ) {
                BackHandler { activeDetail = null; activeDetailLoadingRoutes = false }
                val onPlayDetailEp: (String, List<VodEpisode>, Int) -> Unit = { routeName, eps, idx ->
                    val epName = eps.getOrNull(idx)?.name.orEmpty()
                    val playTitle = if (epName.isNotBlank()) "${detail.title} - $epName" else detail.title
                    activePlayer = PlayerSession(
                        title = playTitle,
                        isLive = false,
                        sourceKey = detail.sourceKey,
                        vodId = detail.id,
                        routeName = routeName,
                        episodes = eps,
                        currentIndex = idx,
                        directUrl = eps.getOrNull(idx)?.url.orEmpty(),
                        poster = detail.poster,
                        routes = detail.routes
                    )
                }
                val onQuickSearchDetail: (String) -> Unit = { kw ->
                    val cleaned = kw
                        .replace(Regex("""[（(\[【]\s*(?:19|20)\d{2}\s*[）)\]】]"""), "")
                        .replace(Regex("""[（(\[【][^）)\]】]*(?:真彩|臻彩|杜比|HDR|4K|1080|2160|蓝光|原盘|国语|粤语|中字)[^）)\]】]*[）)\]】]""", RegexOption.IGNORE_CASE), "")
                        .trim()
                        .let { s ->
                            val stripped = s.replace(Regex("""[\s\-·]*(?:19|20)\d{2}$"""), "").trim()
                            if (stripped.length >= 2) stripped else s
                        }
                    activeDetail = null
                    pendingSearchQuery = cleaned.ifBlank { kw }
                    selectedTab = 1
                }
                if (isTvLayout) {
                    SolisTvV2DetailScreen(
                        detail = detail,
                        isLoadingRoutes = activeDetailLoadingRoutes,
                        isTopmost = !tvDetailBlockedByOverlay,
                        onBack = { activeDetail = null; activeDetailLoadingRoutes = false },
                        onPlayEpisode = onPlayDetailEp,
                        onQuickSearch = onQuickSearchDetail
                    )
                } else {
                    SolisDetailV2Screen(
                        detail = detail,
                        isLoadingRoutes = activeDetailLoadingRoutes,
                        onBack = { activeDetail = null; activeDetailLoadingRoutes = false },
                        onPlayEpisode = onPlayDetailEp,
                        onQuickSearch = onQuickSearchDetail
                    )
                }
            }
        } }

        SolisDynamicIslandLoader(
            visible = activeDetailLoadingRoutes && activeDetail == null,
            text = "正在解析高清片源...",
            modifier = Modifier.align(Alignment.TopCenter)
        )

        AnimatedContent(
            targetState = activePlayer,
            contentKey = { it != null },
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.96f)) togetherWith
                    (fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.96f))
            },
            label = "v2_player_transition"
        ) { currentPlayer ->
            currentPlayer?.let { session ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isTvLayout) {
                                Modifier
                                    .focusProperties { exit = { FocusRequester.Cancel } }
                                    .focusGroup()
                            } else Modifier
                        )
                ) {
                    Media3PlayerOverlay(
                        session = session,
                        onClose = { activePlayer = null },
                        onSwitchEpisode = { newIndex ->
                            if (newIndex in session.episodes.indices) {
                                val ep = session.episodes[newIndex]
                                if (session.isLive) {
                                    val targetName = ep.name.trim()
                                    val pool = session.liveAllChannels
                                    val primary = pool.firstOrNull {
                                        it.name.trim() == targetName && it.group.ifBlank { "默认分组" } == session.routeName
                                    } ?: pool.firstOrNull { it.name.trim() == targetName }
                                        ?: LiveChannel(name = targetName, url = ep.url, group = session.routeName)
                                    val sameGrp = pool.filter {
                                        it !== primary && it.name.trim() == targetName &&
                                            it.group == primary.group && (it.url != primary.url || it.ua != primary.ua)
                                    }
                                    val otherGrp = pool.filter {
                                        it !== primary && it.name.trim() == targetName &&
                                            it.group != primary.group && (it.url != primary.url || it.ua != primary.ua)
                                    }
                                    val hdrs = when {
                                        primary.ua.isNotBlank() -> mapOf("User-Agent" to primary.ua)
                                        session.liveDefaultUa.isNotBlank() -> mapOf("User-Agent" to session.liveDefaultUa)
                                        else -> emptyMap()
                                    }
                                    activePlayer = session.copy(
                                        title = primary.name,
                                        currentIndex = newIndex,
                                        directUrl = primary.url,
                                        headers = hdrs,
                                        liveCandidates = listOf(primary) + sameGrp + otherGrp
                                    )
                                } else {
                                    activePlayer = session.copy(
                                        title = "${session.title.substringBefore(" - ")} - ${ep.name}",
                                        currentIndex = newIndex,
                                        directUrl = ep.url
                                    )
                                }
                            }
                        },
                        onSwitchRoute = { newRoute, epIdx ->
                            val safeIdx = epIdx.coerceIn(0, (newRoute.episodes.size - 1).coerceAtLeast(0))
                            val ep = newRoute.episodes.getOrNull(safeIdx)
                            if (ep != null) {
                                activePlayer = session.copy(
                                    title = if (session.isLive) ep.name else "${session.title.substringBefore(" - ")} - ${ep.name}",
                                    routeName = newRoute.name,
                                    episodes = newRoute.episodes,
                                    currentIndex = safeIdx,
                                    directUrl = ep.url
                                )
                            }
                        },
                        allowAutoMusicSwitch = !forceVideoForNextSession,
                        onSwitchToMusicMode = { musicSess, manual ->
                            activePlayer = null
                            forceVideoForNextSession = false
                            MusicPlaybackManager.startSession(context, musicSess, forceAudio = manual)
                            showMusicPlayer = true
                        }
                    )
                    SolisCinemaLaunchOverlay(theme = visualTheme)
                }
            }
        }

        if (showMusicHub || showMusicPlayer) {
            val isTvMusicWindow = remember(context) { TvMode.isTv(context) }
            val musicOverlayBody: @Composable () -> Unit = {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (showMusicHub) {
                        MusicHubScreen(
                            onBack = {
                                MusicPlaybackManager.stopAndDismiss()
                                showMusicPlayer = false
                                showMusicHub = false
                            },
                            onOpenImport = { showMusicImportDialog = true },
                            onStartMusicSession = { showMusicPlayer = true },
                            onOpenMiniPlayer = { showMusicPlayer = true },
                            onSourcesChanged = { musicRefreshTick++; homeRefreshTick++ },
                            refreshKey = musicRefreshTick,
                            isFullPlayerOpen = showMusicPlayer
                        )
                    }
                    if (showMusicPlayer) {
                        MusicPlayerScreen(
                            onMinimize = { showMusicPlayer = false },
                            onSwitchToVideoMode = { sess ->
                                MusicPlaybackManager.stopAndDismiss()
                                showMusicPlayer = false
                                showMusicHub = false
                                forceVideoForNextSession = true
                                activePlayer = sess
                            }
                        )
                    }
                    val musicLocalFilePicker = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocument()
                    ) { uri ->
                        if (uri != null) {
                            scope.launch {
                                importingMusicSub = true
                                runCatching {
                                    val copiedPath = withContext(Dispatchers.IO) {
                                        val dir = java.io.File(context.filesDir, "local_music_imports").apply { mkdirs() }
                                        var displayName = ""
                                        runCatching {
                                            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                                                if (c.moveToFirst()) displayName = c.getString(0).orEmpty()
                                            }
                                        }
                                        val safeExt = displayName.substringAfterLast('.', "").lowercase().takeIf {
                                            it in setOf("zip", "js", "json", "txt")
                                        } ?: "zip"
                                        val outFile = java.io.File(dir, "music_${System.currentTimeMillis()}.$safeExt")
                                        context.contentResolver.openInputStream(uri)?.use { input ->
                                            outFile.outputStream().use { output -> input.copyTo(output) }
                                        }
                                        if (safeExt == "zip") {
                                            val extractDir = java.io.File(dir, "music_pkg_${System.currentTimeMillis()}").apply { mkdirs() }
                                            val baseCanonical = extractDir.canonicalPath
                                            val unzipCharset: (java.nio.charset.Charset) -> Unit = { cs -> java.util.zip.ZipFile(outFile, cs).use { zf ->
                                                val entries = zf.entries()
                                                while (entries.hasMoreElements()) {
                                                    val entry = entries.nextElement()
                                                    val dest = java.io.File(extractDir, entry.name)
                                                    if (dest.canonicalPath.startsWith(baseCanonical + java.io.File.separator)) {
                                                        if (entry.isDirectory) {
                                                            dest.mkdirs()
                                                        } else {
                                                            dest.parentFile?.mkdirs()
                                                            zf.getInputStream(entry).use { input ->
                                                                dest.outputStream().use { out -> input.copyTo(out) }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            }; runCatching { unzipCharset(Charsets.UTF_8) }.onFailure { extractDir.deleteRecursively(); extractDir.mkdirs(); unzipCharset(java.nio.charset.Charset.forName("GBK")) }; extractDir.absolutePath
                                        } else {
                                            outFile.absolutePath
                                        }
                                    }
                                    val groupLabel = musicImportName.trim().let {
                                        if (it.isBlank()) "音乐音源" else if (isAudioMusicSource(it)) it else "音乐·$it"
                                    }
                                    val res = withContext(Dispatchers.IO) {
                                        SolisNative.call("import_subscription", JSONObject().apply {
                                            put("url", copiedPath)
                                            put("name", groupLabel)
                                        }) as? JSONObject
                                    }
                                    val cnt = res?.optInt("source_count", res.optInt("sources_added", res.optInt("imported_count", 0))) ?: 0
                                    Toast.makeText(context, "本地音源包导入成功：共 $cnt 条", Toast.LENGTH_LONG).show()
                                    showMusicImportDialog = false
                                    musicRefreshTick++
                                    homeRefreshTick++
                                }.onFailure {
                                    Toast.makeText(context, "本地导入失败: ${it.message}", Toast.LENGTH_SHORT).show()
                                }
                                importingMusicSub = false
                            }
                        }
                    }
                    if (showMusicImportDialog) {
                        val isLightMusicDlg = visualTheme.isLight
                        val mDlgBg = if (isLightMusicDlg) Color(0xFFFCFBF8) else Color(0xFF0E1525).copy(alpha = 0.96f)
                        val mDlgBorder = if (isLightMusicDlg) visualTheme.borderColor else visualTheme.accentPrimary.copy(alpha = 0.42f)
                        val mFieldBgFocused = if (isLightMusicDlg) Color.White else Color(0xFF0A1020).copy(alpha = 0.78f)
                        val mFieldBgUnfocused = if (isLightMusicDlg) Color(0xFFF3F4F8) else Color(0xFF0A1020).copy(alpha = 0.56f)
                        val mFieldBorderUnfocused = if (isLightMusicDlg) Color(0xFF0F172A).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.14f)
                        val mDlgTextPrimary = if (isLightMusicDlg) Color(0xFF0F172A) else Color.White
                        val mDlgTextSecondary = if (isLightMusicDlg) Color(0xFF475569) else Color.White.copy(alpha = 0.68f)
                        Dialog(
                            onDismissRequest = { if (!importingMusicSub) showMusicImportDialog = false },
                            properties = DialogProperties(usePlatformDefaultWidth = false)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                shape = RoundedCornerShape(26.dp),
                                color = mDlgBg,
                                shadowElevation = 18.dp,
                                border = BorderStroke(1.dp, mDlgBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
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
                                                    .size(40.dp)
                                                    .background(
                                                        brush = Brush.linearGradient(
                                                            listOf(visualTheme.accentPrimary, visualTheme.accentSecondary)
                                                        ),
                                                        shape = RoundedCornerShape(14.dp)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "♪",
                                                    color = Color.White,
                                                    fontSize = 21.sp,
                                                    fontWeight = FontWeight.Black
                                                )
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "导入音乐音源",
                                                    color = mDlgTextPrimary,
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "洛雪 .js · .zip 音源包 · 在线订阅",
                                                    color = mDlgTextSecondary,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clickable(enabled = !importingMusicSub) { showMusicImportDialog = false },
                                            shape = CircleShape,
                                            color = if (isLightMusicDlg) Color(0xFF0F172A).copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f),
                                            border = BorderStroke(0.8.dp, if (isLightMusicDlg) Color(0xFF0F172A).copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f))
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "关闭",
                                                    tint = mDlgTextSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = musicImportName,
                                            onValueChange = { musicImportName = it },
                                            label = { Text("分组名称（可选）", color = mDlgTextSecondary, fontSize = 13.sp, maxLines = 1) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedContainerColor = mFieldBgFocused,
                                                unfocusedContainerColor = mFieldBgUnfocused,
                                                focusedBorderColor = visualTheme.accentPrimary,
                                                unfocusedBorderColor = mFieldBorderUnfocused,
                                                focusedTextColor = mDlgTextPrimary,
                                                unfocusedTextColor = mDlgTextPrimary,
                                                cursorColor = visualTheme.accentPrimary
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = musicImportUrl,
                                            onValueChange = { musicImportUrl = it },
                                            label = { Text("在线音源链接（.js / .zip）", color = mDlgTextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedContainerColor = mFieldBgFocused,
                                                unfocusedContainerColor = mFieldBgUnfocused,
                                                focusedBorderColor = visualTheme.accentPrimary,
                                                unfocusedBorderColor = mFieldBorderUnfocused,
                                                focusedTextColor = mDlgTextPrimary,
                                                unfocusedTextColor = mDlgTextPrimary,
                                                cursorColor = visualTheme.accentPrimary
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !importingMusicSub) { musicLocalFilePicker.launch(arrayOf("*/*")) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isLightMusicDlg) Color(0xFF0284C7).copy(alpha = 0.08f) else Color(0xFF0EA5E9).copy(alpha = 0.12f),
                                        border = BorderStroke(0.9.dp, if (isLightMusicDlg) Color(0xFF0284C7).copy(alpha = 0.28f) else Color(0xFF38BDF8).copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "选择本地 .js / .zip 文件",
                                                    color = if (isLightMusicDlg) Color(0xFF0369A1) else Color(0xFF7DD3FC),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "支持单脚本或 ZIP 批量导入",
                                                    color = mDlgTextSecondary,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (isLightMusicDlg) Color(0xFF0284C7).copy(alpha = 0.12f) else Color.White.copy(alpha = 0.10f),
                                                border = BorderStroke(0.8.dp, if (isLightMusicDlg) Color(0xFF0284C7).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.18f))
                                            ) {
                                                Text(
                                                    text = "浏览",
                                                    color = if (isLightMusicDlg) Color(0xFF0369A1) else Color.White.copy(alpha = 0.90f),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            modifier = Modifier
                                                .weight(0.9f)
                                                .height(44.dp)
                                                .clickable(enabled = !importingMusicSub) { showMusicImportDialog = false },
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (isLightMusicDlg) Color(0xFFF1F5F9) else Color.White.copy(alpha = 0.08f),
                                            border = BorderStroke(0.9.dp, if (isLightMusicDlg) Color(0xFF0F172A).copy(alpha = 0.10f) else Color.White.copy(alpha = 0.16f))
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("取消", color = mDlgTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                        val canSubmitMusic = !importingMusicSub && musicImportUrl.isNotBlank()
                                        Box(
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .height(44.dp)
                                                .background(
                                                    brush = Brush.horizontalGradient(
                                                        listOf(
                                                            visualTheme.accentPrimary.copy(alpha = if (canSubmitMusic) 1f else 0.28f),
                                                            visualTheme.accentSecondary.copy(alpha = if (canSubmitMusic) 0.95f else 0.24f)
                                                        )
                                                    ),
                                                    shape = RoundedCornerShape(999.dp)
                                                )
                                                .clickable(enabled = canSubmitMusic) {
                                                    val urlText = musicImportUrl.trim()
                                                    val groupLabel = musicImportName.trim().let {
                                                        if (it.isBlank()) "音乐音源" else if (isAudioMusicSource(it)) it else "音乐·$it"
                                                    }
                                                    scope.launch {
                                                        importingMusicSub = true
                                                        runCatching {
                                                            val res = withContext(Dispatchers.IO) {
                                                                SolisNative.call("import_subscription", JSONObject().apply {
                                                                    put("url", urlText)
                                                                    put("name", groupLabel)
                                                                }) as? JSONObject
                                                            }
                                                            val cnt = res?.optInt("source_count", res.optInt("sources_added", 0)) ?: 0
                                                            Toast.makeText(context, "音源导入成功：共 $cnt 条", Toast.LENGTH_LONG).show()
                                                            musicImportName = ""
                                                            musicImportUrl = ""
                                                            showMusicImportDialog = false
                                                            musicRefreshTick++
                                                            homeRefreshTick++
                                                        }.onFailure {
                                                            Toast.makeText(context, "导入失败: ${it.message}", Toast.LENGTH_SHORT).show()
                                                        }
                                                        importingMusicSub = false
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (importingMusicSub) "导入中..." else "立即导入",
                                                color = if (canSubmitMusic) Color.White else (if (isLightMusicDlg) visualTheme.accentPrimary.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.58f)),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (isTvMusicWindow) {
                Dialog(
                    onDismissRequest = {
                        if (showMusicPlayer) showMusicPlayer = false
                        else {
                            MusicPlaybackManager.stopAndDismiss()
                            showMusicHub = false
                        }
                    },
                    properties = DialogProperties(
                        dismissOnBackPress = false,
                        dismissOnClickOutside = false,
                        usePlatformDefaultWidth = false,
                        decorFitsSystemWindows = false
                    )
                ) { musicOverlayBody() }
            } else {
                musicOverlayBody()
            }
        }
    }
    }
}
