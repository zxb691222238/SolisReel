package com.solisreel.android.v2

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.foundation.horizontalScroll; import androidx.compose.foundation.rememberScrollState
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.solisreel.android.SolisBgPrefs
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Speed

import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


import com.solisreel.android.PlayerPrefs
import com.solisreel.android.core.SolisNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class CinemaThemeOrbSpec(
    val id: String,
    val name: String,
    val primary: Color,
    val secondary: Color
)

private val DARK_THEME_ORBS = listOf(
    CinemaThemeOrbSpec("obsidian", "曜石黑", Color(0xFF38BDF8), Color(0xFF0F172A)),
    CinemaThemeOrbSpec("abyss", "深海渊", Color(0xFF22D3EE), Color(0xFF0B253B)),
    CinemaThemeOrbSpec("neon_cyber", "赛博霓虹", Color(0xFF06B6D4), Color(0xFFEC4899)),
    CinemaThemeOrbSpec("neon_violet", "极光紫", Color(0xFFA78BFA), Color(0xFF312E81)),
    CinemaThemeOrbSpec("emerald_night", "翡翠夜", Color(0xFF34D399), Color(0xFF064E3B)),
    CinemaThemeOrbSpec("crimson_noir", "绯红影院", Color(0xFFFB7185), Color(0xFF4C0519)),
    CinemaThemeOrbSpec("amoled_void", "纯黑视界", Color(0xFFE2E8F0), Color(0xFF020408))
)

@Composable
fun SolisV2SettingsHub(
    themeName: String,
    fontScale: Float,
    posterColumns: Int,
    onThemeChange: (String) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onPosterColumnsChange: (Int) -> Unit,
    customBgPath: String = "",
    bgScrimAlpha: Float = 0.76f,
    onCustomBgPathChange: (String) -> Unit = {},
    onBgScrimAlphaChange: (Float) -> Unit = {}, requestedPanel: Int? = null, openMediaServerNonce: Int = 0, onPanelRequestHandled: () -> Unit = {},
    onRefreshSources: () -> Unit = {},
    settingsSectionContent: @Composable (section: Int, onBack: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    val scope = rememberCoroutineScope()

    var activePanel by remember { mutableIntStateOf(0) }; LaunchedEffect(requestedPanel, openMediaServerNonce) { if (requestedPanel != null) { activePanel = requestedPanel.coerceIn(0, 4); onPanelRequestHandled() } } // 0:外观手感 1:播放引擎 2:片源网盘 3:同步系统
    

    // 实时状态遥测
    var sourceCount by remember { mutableIntStateOf(0) }
    var driveLoggedMap by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var cacheSizeLabel by remember { mutableStateOf("计算中...") }
    val appVersion = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }.getOrDefault("2.0")
    }

    // 播放引擎与动效本地实时状态
    var playerEngine by remember { mutableStateOf(PlayerPrefs.getPlayerEngine(context)) }
    var defaultSpeed by remember { mutableFloatStateOf(PlayerPrefs.getDefaultSpeed(context)) }
    var skipIntroSec by remember { mutableIntStateOf(PlayerPrefs.getSkipIntroSec(context)) }
    var autoNext by remember { mutableStateOf(PlayerPrefs.getAutoNext(context)) }
    var gesturesEnabled by remember { mutableStateOf(PlayerPrefs.getGesturesEnabled(context)) }
    var danmakuEnabled by remember { mutableStateOf(PlayerPrefs.isDanmakuEnabled(context)) }

    val motionPrefs = remember { context.getSharedPreferences("solis_v2_motion_prefs", Context.MODE_PRIVATE) }
    var motionMode by remember { mutableStateOf(motionPrefs.getString("motion_mode", "fluid") ?: "fluid") }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val res = runCatching { SolisNative.call("list_sources") }.getOrNull()
            val arr = when (res) {
                is JSONArray -> res
                is JSONObject -> res.optJSONArray("sources") ?: res.optJSONArray("list")
                else -> null
            }
            val count = arr?.length() ?: 0

            val cookiesRes = runCatching { SolisNative.call("get_drive_cookies") }.getOrNull()
            val cObj = (cookiesRes as? JSONObject)?.optJSONObject("cookies") ?: (cookiesRes as? JSONObject)
            val dMap = linkedMapOf(
                "夸克" to !cObj?.optString("quark", "").isNullOrBlank(),
                "UC" to (!cObj?.optString("uc", "").isNullOrBlank() || !cObj?.optString("uc_tv", "").isNullOrBlank()),
                "百度" to !cObj?.optString("baidu", "").isNullOrBlank(),
                "阿里" to !cObj?.optString("aliyun", "").isNullOrBlank(),
                "115" to !cObj?.optString("115", "").isNullOrBlank()
            )
            val cacheMb = runCatching { PlayerPrefs.computeCacheSizeMb(context) }.getOrDefault("0 MB")
            withContext(Dispatchers.Main) {
                sourceCount = count
                driveLoggedMap = dMap
                cacheSizeLabel = cacheMb
            }
        }
    }

    

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 114.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. 顶部极光影院控制台卡片
                    item(key = "hero_control_deck") {
                        CinemaControlDeckHero(
                            appVersion = appVersion,
                            engineLabel = when (playerEngine) {
                                "exo" -> "EXO 硬解"
                                "mpv" -> "MPV 全能"
                                else -> "智能双核"
                            },
                            sourceCount = sourceCount,
                            loggedDriveCount = driveLoggedMap.values.count { it },
                            cacheSize = cacheSizeLabel,
                            onQuickCleanCache = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { PlayerPrefs.clearAppCache(context) }
                                    cacheSizeLabel = withContext(Dispatchers.IO) {
                                        runCatching { PlayerPrefs.computeCacheSizeMb(context) }.getOrDefault("0 MB")
                                    }
                                    Toast.makeText(context, "缓存已清理", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }

                    // 2. 四合一液态玻璃分段切换器（彻底告别老设置菜单）
                    item(key = "segmented_switcher") {
                        val tabs = listOf(
                            Pair("外观手感", Icons.Rounded.Palette),
                            Pair("播放引擎", Icons.Rounded.PlayCircle),
                            Pair("订阅片源", Icons.Rounded.RssFeed), Pair("网盘配置", Icons.Rounded.Cloud),
                            Pair("同步系统", Icons.Rounded.CloudSync)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(v2Theme.cardRadius))
                                .background(if (v2Theme.isLight) Color.White.copy(alpha = 0.86f) else Color.White.copy(alpha = 0.06f))
                                .border(0.8.dp, if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp)).horizontalScroll(rememberScrollState())
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            tabs.forEachIndexed { idx, (label, icon) ->
                                val selected = activePanel == idx; val tabScale by animateFloatAsState(targetValue = if (selected) 1.03f else 0.97f, animationSpec = tween(220), label = "tabScale")
                                val bg by animateColorAsState(
                                    targetValue = if (selected) (if (v2Theme.isLight) v2Theme.accentPrimary.copy(alpha = 0.14f) else v2Theme.accentPrimary.copy(alpha = 0.24f)) else Color.Transparent,
                                    animationSpec = tween(220),
                                    label = "tabBg"
                                )
                                val contentColor by animateColorAsState(
                                    targetValue = if (selected) { if (v2Theme.isLight) v2Theme.accentPrimary else Color.White } else v2Theme.textSecondary,
                                    animationSpec = tween(220),
                                    label = "tabColor"
                                )
                                Box(
                                    modifier = Modifier
                                        .graphicsLayer { scaleX = tabScale; scaleY = tabScale }.width(74.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(bg)
                                        .then(
                                            if (selected) Modifier.border(
                                                0.9.dp,
                                                Brush.linearGradient(listOf(v2Theme.accentPrimary.copy(alpha = 0.72f), v2Theme.accentSecondary.copy(alpha = 0.52f))),
                                                RoundedCornerShape(16.dp)
                                            ) else Modifier
                                        )
                                        .clickable { activePanel = idx }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = label,
                                            color = contentColor,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. 当前面板的原生液态玻璃设置模块
                    item(key = "active_panel_content") {
                        AnimatedContent(
                            targetState = activePanel,
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { if (targetState > initialState) it / 14 else -it / 14 }) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { if (targetState > initialState) -it / 14 else it / 14 })
                            },
                            label = "settingsTabSwitch"
                        ) { panel ->
                            when (panel) {
                                0 -> AppearanceStudioPanel(
                                    themeName = themeName,
                                    posterColumns = posterColumns,
                                    fontScale = fontScale,
                                    motionMode = motionMode,
                                    onThemeChange = onThemeChange,
                                    onPosterColumnsChange = onPosterColumnsChange,
                                    onFontScaleChange = onFontScaleChange,
                                    onMotionModeChange = { mode ->
                                        motionMode = mode
                                        motionPrefs.edit().putString("motion_mode", mode).commit(); com.solisreel.android.SolisMotionPrefs.setEnabled(context, mode != "minimal")
                                    },
                                    customBgPath = customBgPath,
                                    bgScrimAlpha = bgScrimAlpha,
                                    onCustomBgPathChange = onCustomBgPathChange,
                                    onBgScrimAlphaChange = onBgScrimAlphaChange
                                )

                                1 -> PlaybackEnginePanel(
                                    engine = playerEngine,
                                    speed = defaultSpeed,
                                    skipIntroSec = skipIntroSec,
                                    autoNext = autoNext,
                                    gesturesEnabled = gesturesEnabled,
                                    danmakuEnabled = danmakuEnabled,
                                    onEngineChange = {
                                        playerEngine = it
                                        PlayerPrefs.setPlayerEngine(context, it)
                                    },
                                    onSpeedChange = {
                                        defaultSpeed = it
                                        PlayerPrefs.setDefaultSpeed(context, it)
                                    },
                                    onSkipIntroChange = {
                                        skipIntroSec = it
                                        PlayerPrefs.setSkipIntroSec(context, it)
                                    },
                                    onAutoNextChange = {
                                        autoNext = it
                                        PlayerPrefs.setAutoNext(context, it)
                                    },
                                    onGesturesChange = {
                                        gesturesEnabled = it
                                        PlayerPrefs.setGesturesEnabled(context, it)
                                    },
                                    onDanmakuChange = {
                                        danmakuEnabled = it
                                        PlayerPrefs.setDanmakuEnabled(context, it)
                                    }
                                )

                                2 -> SourcesAndDrivesPanel(
                                    onRefreshSources = onRefreshSources,
                                    settingsSectionContent = settingsSectionContent
                                )
                                3 -> DrivesAndMediaServerPanel(openMediaServerNonce = openMediaServerNonce, settingsSectionContent = settingsSectionContent)
                                else -> SyncAndSystemPanel(
                                    cacheSizeMb = cacheSizeLabel.replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0,
                                    onCleanCache = {
                                        scope.launch {
                                            withContext(Dispatchers.IO) { PlayerPrefs.clearAppCache(context) }
                                            cacheSizeLabel = withContext(Dispatchers.IO) {
                                                runCatching { PlayerPrefs.computeCacheSizeMb(context) }.getOrDefault("0 MB")
                                            }
                                            Toast.makeText(context, "缓存已清理", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    settingsSectionContent = settingsSectionContent
                                )
                            }
                        }
                    }
                }
    }
}

@Composable
private fun CinemaControlDeckHero(
    appVersion: String,
    engineLabel: String,
    sourceCount: Int,
    loggedDriveCount: Int,
    cacheSize: String,
    onQuickCleanCache: () -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(v2Theme.heroRadius))
            .background(
                Brush.linearGradient(
                    listOf(
                        if (v2Theme.isLight) Color.White.copy(alpha = 0.94f) else v2Theme.bgElevated.copy(alpha = 0.96f),
                        if (v2Theme.isLight) v2Theme.accentPrimary.copy(alpha = 0.10f) else v2Theme.accentPrimary.copy(alpha = 0.18f),
                        if (v2Theme.isLight) v2Theme.accentSecondary.copy(alpha = 0.12f) else v2Theme.bgBase
                    )
                )
            )
            .border(
                width = v2Theme.activeBorderWidth,
                brush = if (v2Theme.isLight) Brush.linearGradient(listOf(Color.White, v2Theme.accentPrimary.copy(alpha = 0.36f))) else v2Theme.activeBorderBrush,
                shape = RoundedCornerShape(v2Theme.heroRadius)
            )
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SolisAnimatedBrandLogo(size = 40.dp)
                        Text(
                            text = "SolisReel 曜影",
                            color = v2Theme.textPrimary,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (v2Theme.isLight) v2Theme.accentPrimary.copy(alpha = 0.14f) else Color(0xFF38BDF8).copy(alpha = 0.22f))
                                .border(0.7.dp, if (v2Theme.isLight) v2Theme.accentPrimary.copy(alpha = 0.35f) else Color(0xFF38BDF8).copy(alpha = 0.55f), CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "v$appVersion",
                                color = if (v2Theme.isLight) v2Theme.accentPrimary else Color(0xFF7DD3FC),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = "全原生液态玻璃控制台 · 本地优先隐私安全",
                        color = v2Theme.textSecondary,
                        fontSize = 12.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (v2Theme.isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f))
                        .border(0.8.dp, if (v2Theme.isLight) v2Theme.accentPrimary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.20f), CircleShape)
                        .clickable(onClick = onQuickCleanCache),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.CleaningServices,
                        contentDescription = "清理缓存",
                        tint = if (v2Theme.isLight) v2Theme.accentPrimary else Color(0xFF7DD3FC),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // 实时遥测状态条
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryChip("解码引擎", engineLabel, Color(0xFF38BDF8), Modifier.weight(1f))
                TelemetryChip("影视片源", "$sourceCount 站", Color(0xFFA78BFA), Modifier.weight(1f))
                TelemetryChip("已绑网盘", "$loggedDriveCount/5", Color(0xFF34D399), Modifier.weight(1f))
                TelemetryChip("本地缓存", cacheSize, Color(0xFFFBBF24), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TelemetryChip(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val v2Theme = LocalSolisV2Theme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (v2Theme.isLight) Color.White.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.08f))
            .border(0.7.dp, if (v2Theme.isLight) accent.copy(alpha = 0.32f) else accent.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = value,
            color = LocalSolisV2Theme.current.textPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            color = LocalSolisV2Theme.current.textSecondary,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun AppearanceStudioPanel(
    themeName: String,
    posterColumns: Int,
    fontScale: Float,
    motionMode: String,
    onThemeChange: (String) -> Unit,
    onPosterColumnsChange: (Int) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onMotionModeChange: (String) -> Unit,
    customBgPath: String = "",
    bgScrimAlpha: Float = 0.76f,
    onCustomBgPathChange: (String) -> Unit = {},
    onBgScrimAlphaChange: (Float) -> Unit = {}
) {
    val ctx = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    val bgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val savedPath = SolisBgPrefs.copyUriToCustomBg(ctx, uri)
            if (!savedPath.isNullOrBlank()) {
                SolisBgPrefs.setCustomBgPath(ctx, savedPath)
                onCustomBgPathChange(savedPath)
                Toast.makeText(ctx, "已应用自定义相册背景", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(ctx, "读取图片失败，请重试", Toast.LENGTH_SHORT).show()
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
       val darkThemes = remember { SOLIS_V2_DARK_THEME_IDS.map { resolveSolisV2VisualTheme(it) } }
val lightThemes = remember { SOLIS_V2_LIGHT_THEME_IDS.map { resolveSolisV2VisualTheme(it) } }
SettingsGlassCard(
title = "多维主题与特效工坊",
subtitle = "深色影院 6 款 · 浅色雅致 4 款，切换同步布局、质感与起播特效"
) {
Row(
modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(v2Theme.capsuleRadius)).background(v2Theme.capsuleBg).border(v2Theme.borderWidth, v2Theme.accentPrimary.copy(alpha = 0.45f), RoundedCornerShape(v2Theme.capsuleRadius)).padding(horizontal = 12.dp, vertical = 9.dp),
verticalAlignment = Alignment.CenterVertically,
horizontalArrangement = Arrangement.SpaceBetween
) {
Text(text = "${v2Theme.name} · ${v2Theme.layoutLabel} · ${v2Theme.textureLabel}", color = v2Theme.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
val launchEffectVer = SolisLaunchEffectPrefs.version; val activeLaunchLabel = remember(launchEffectVer, v2Theme.id) { SolisLaunchEffectPrefs.resolveEffectiveLabel(ctx, v2Theme) }; Text(text = "起播:$activeLaunchLabel", color = v2Theme.accentPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
}
Text(text = "🌙 深色影院 6 款", color = v2Theme.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
items(darkThemes, key = { it.id }) { item ->
val active = themeName == item.id
Column(
modifier = Modifier.width(96.dp).clip(RoundedCornerShape(v2Theme.cardRadius)).background(if (active) item.accentPrimary.copy(alpha = 0.16f) else v2Theme.capsuleBg).border(width = if (active) 1.6.dp else v2Theme.borderWidth, color = if (active) item.accentPrimary else v2Theme.borderColor, shape = RoundedCornerShape(v2Theme.cardRadius)).clickable { onThemeChange(item.id) }.padding(10.dp),
verticalArrangement = Arrangement.spacedBy(4.dp)
) {
Box(modifier = Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(6.dp)).background(Brush.horizontalGradient(listOf(item.accentPrimary, item.accentSecondary))), contentAlignment = Alignment.CenterEnd) {
if (active) { Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.padding(end = 4.dp).size(14.dp)) }
}
Text(text = item.name, color = v2Theme.textPrimary, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
Text(text = item.styleTag, color = if (active) item.accentPrimary else v2Theme.textSecondary, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
}
}
Text(text = "☀️ 浅色雅致 4 款", color = v2Theme.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
items(lightThemes, key = { it.id }) { item ->
val active = themeName == item.id
Column(
modifier = Modifier.width(96.dp).clip(RoundedCornerShape(v2Theme.cardRadius)).background(if (active) item.accentPrimary.copy(alpha = 0.16f) else v2Theme.capsuleBg).border(width = if (active) 1.6.dp else v2Theme.borderWidth, color = if (active) item.accentPrimary else v2Theme.borderColor, shape = RoundedCornerShape(v2Theme.cardRadius)).clickable { onThemeChange(item.id) }.padding(10.dp),
verticalArrangement = Arrangement.spacedBy(4.dp)
) {
Box(modifier = Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(6.dp)).background(Brush.horizontalGradient(listOf(item.accentPrimary, item.accentSecondary))), contentAlignment = Alignment.CenterEnd) {
if (active) { Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.padding(end = 4.dp).size(14.dp)) }
}
Text(text = item.name, color = v2Theme.textPrimary, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
Text(text = item.styleTag, color = if (active) item.accentPrimary else v2Theme.textSecondary, fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
}
}
}

        SettingsGlassCard(title = "海报网格密度", subtitle = "自由调整首页与分类页每行显示列数") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2 to "2 列大海报", 3 to "3 列经典", 4 to "4 列高密").forEach { (col, label) ->
                    SettingsOptionPill(
                        label = label,
                        selected = posterColumns == col,
                        modifier = Modifier.weight(1f),
                        onClick = { onPosterColumnsChange(col) }
                    )
                }
            }
        }

        SettingsGlassCard(title = "字体缩放与动效手感", subtitle = "微调视觉字号与弹簧阻尼曲线") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.9f to "紧凑", 1.0f to "标准", 1.12f to "舒适", 1.25f to "大号").forEach { (sc, label) ->
                        SettingsOptionPill(
                            label = label,
                            selected = kotlin.math.abs(fontScale - sc) < 0.05f,
                            modifier = Modifier.weight(1f),
                            onClick = { onFontScaleChange(sc) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("fluid" to "灵动弹簧", "standard" to "均衡过渡", "minimal" to "极简省电").forEach { (id, label) ->
                        SettingsOptionPill(
                            label = label,
                            selected = motionMode == id,
                            modifier = Modifier.weight(1f),
                            onClick = { onMotionModeChange(id) }
                        )
                    }
                }
            }
        }

        val entranceCtx = LocalContext.current
        var entranceStyle by remember (themeName){ mutableStateOf(SolisEntrancePrefs.getStyle(entranceCtx)) }
        var entranceDurationMs by remember { mutableIntStateOf(SolisEntrancePrefs.getDurationMs(entranceCtx)) }
        var previewNonce by remember { mutableIntStateOf(0) }
        val previewGradients = remember {
            listOf(
                listOf(Color(0xFF0EA5E9), Color(0xFF1E3A8A)),
                listOf(Color(0xFF8B5CF6), Color(0xFF3B0764)),
                listOf(Color(0xFF10B981), Color(0xFF064E3B)),
                listOf(Color(0xFFF59E0B), Color(0xFF78350F)),
                listOf(Color(0xFFEC4899), Color(0xFF831843)),
                listOf(Color(0xFF6366F1), Color(0xFF1E1B4B))
            )
        }

        SettingsGlassCard(title = "海报入场特效", subtitle = "6 种海报网格入场动效，修改后即时生效") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF070B14).copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "实时预览 · ${entranceStyle.label}",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "重播",
                                color = LocalSolisV2Theme.current.accentPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(LocalSolisV2Theme.current.accentPrimary.copy(alpha = 0.16f))
                                    .border(
                                        1.dp,
                                        LocalSolisV2Theme.current.accentPrimary.copy(alpha = 0.45f),
                                        RoundedCornerShape(999.dp)
                                    )
                                    .clickable { previewNonce += 1 }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (row in 0..1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    for (col in 0..2) {
                                        val idx = row * 3 + col
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1.45f)
                                                .solisPosterEntrance(
                                                    index = idx,
                                                    columns = 3,
                                                    triggerKey = previewNonce,
                                                    overrideStyle = entranceStyle,
                                                    overrideDurationMs = entranceDurationMs
                                                )
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Brush.linearGradient(previewGradients[idx]))
                                                .border(
                                                    0.75.dp,
                                                    Color.White.copy(alpha = 0.22f),
                                                    RoundedCornerShape(8.dp)
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SolisPosterEntranceStyle.entries.chunked(3).forEach { rowStyles ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowStyles.forEach { styleItem ->
                                SettingsOptionPill(
                                    label = styleItem.label,
                                    selected = entranceStyle == styleItem,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        entranceStyle = styleItem
                                        SolisEntrancePrefs.setStyle(entranceCtx, styleItem)
                                        previewNonce += 1
                                    }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "动画时长",
                        color = LocalSolisV2Theme.current.textSecondary,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = entranceDurationMs.toFloat(),
                        onValueChange = { raw ->
                            val snapped = ((raw / 50f).toInt() * 50).coerceIn(300, 1000)
                            if (snapped != entranceDurationMs) {
                                entranceDurationMs = snapped
                                SolisEntrancePrefs.setDurationMs(entranceCtx, snapped)
                            }
                        },
                        valueRange = 300f..1000f,
                        steps = 13,
                        colors = SliderDefaults.colors(
                            thumbColor = LocalSolisV2Theme.current.accentPrimary,
                            activeTrackColor = LocalSolisV2Theme.current.accentPrimary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$entranceDurationMs ms",
                        color = LocalSolisV2Theme.current.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(54.dp)
                    )
                }
            }
        }

       var selectedLaunchEffect by remember(SolisLaunchEffectPrefs.version) {
            mutableStateOf(SolisLaunchEffectPrefs.getEffectId(ctx))
        }
        SettingsGlassCard(
            title = "起播加载特效",
            subtitle = "自定义视频起播缓冲动画，可跟随当前主题或单独指定"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SolisLaunchEffectOption.entries.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { opt ->
                            SettingsOptionPill(
                                label = opt.label,
                                selected = selectedLaunchEffect == opt.id,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    selectedLaunchEffect = opt.id
                                    SolisLaunchEffectPrefs.setEffectId(ctx, opt.id)
                                    Toast.makeText(
                                        ctx,
                                        if (opt.id == SolisLaunchEffectOption.FOLLOW_THEME.id) {
                                            "起播特效已设为跟随主题"
                                        } else {
                                            "起播特效已切换为 ${opt.label}"
                                        },
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        }
                    }
                }
            }
        }
        SettingsGlassCard(
            title = "自定义相册背景与通透度",
subtitle = if (customBgPath.isNotBlank()) "已启用本地相册背景，可随时切换或恢复动态特效" else "挑选本地图片作为背景，或微调动态极光蒙版浓度"
) {
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
SettingsOptionPill(label = "选择相册背景", selected = customBgPath.isNotBlank(), modifier = Modifier.weight(1f), onClick = { bgPickerLauncher.launch("image/*") })
SettingsOptionPill(label = "恢复动态特效", selected = customBgPath.isBlank(), modifier = Modifier.weight(1f), onClick = { SolisBgPrefs.setCustomBgPath(ctx, ""); onCustomBgPathChange(""); Toast.makeText(ctx, "已恢复动态特效背景", Toast.LENGTH_SHORT).show() })
}
Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
listOf(0.58f to "通透 58%", 0.76f to "均衡 76%", 0.88f to "沉浸 88%").forEach { (alpha, label) ->
SettingsOptionPill(label = label, selected = kotlin.math.abs(bgScrimAlpha - alpha) < 0.04f, modifier = Modifier.weight(1f), onClick = { SolisBgPrefs.setBgScrimAlpha(ctx, alpha); onBgScrimAlphaChange(alpha) })
}
}
       }
        var immersiveHome by remember { mutableStateOf(PlayerPrefs.isImmersiveHomeEnabled(ctx)) }
        SettingsGlassCard(title = "首页布局", subtitle = "控制首页顶部视觉模块") {
            SettingsGlassSwitchRow("沉浸式首页轮播", "首页顶部显示 Hero 轮播大卡与热播推荐条", immersiveHome) {
                immersiveHome = it
                PlayerPrefs.setImmersiveHomeEnabled(ctx, it)
                        SolisHomeLayoutState.version += 1
            }
        }

        val initialTmdb = remember { SolisMediaEnricher.getTmdbConfig(ctx) }
        var tmdbApiKeyInput by remember { mutableStateOf(initialTmdb.apiKey) }
        var tmdbApiBaseInput by remember { mutableStateOf(initialTmdb.apiBase) }
        var tmdbImageBaseInput by remember { mutableStateOf(initialTmdb.imageBase) }
        var tmdbIpWifiInput by remember { mutableStateOf(initialTmdb.preferredIpWifi) }
        var tmdbIpMobileInput by remember { mutableStateOf(initialTmdb.preferredIpMobile) }
        SettingsGlassCard(
            title = "TMDB 高清海报与艺术标题 Logo",
            subtitle = "配置 v3 API Key 或 v4 Bearer Token，开启官方透明艺术标题 Logo 与 TMDB 评分"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.OutlinedTextField(
                    value = tmdbApiKeyInput,
                    onValueChange = { tmdbApiKeyInput = it },
                    singleLine = true,
                    label = { Text("TMDB API Key / Bearer Token", fontSize = 11.sp) },
                    placeholder = { Text("填写 v3 Key 或 eyJ... Token", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                androidx.compose.material3.OutlinedTextField(
                    value = tmdbApiBaseInput,
                    onValueChange = { tmdbApiBaseInput = it },
                    singleLine = true,
                    label = { Text("API 加速反代域名（可选）", fontSize = 11.sp) },
                    placeholder = { Text("api.themoviedb.org", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                androidx.compose.material3.OutlinedTextField(
                    value = tmdbImageBaseInput,
                    onValueChange = { tmdbImageBaseInput = it },
                    singleLine = true,
                    label = { Text("图片加速域名（可选）", fontSize = 11.sp) },
                    placeholder = { Text("image.tmdb.org", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                androidx.compose.material3.OutlinedTextField(
                    value = tmdbIpWifiInput,
                    onValueChange = { tmdbIpWifiInput = it },
                    singleLine = true,
                    label = { Text("Wi-Fi 优选 IP（可选，支持逗号填多个）", fontSize = 11.sp) },
                    placeholder = { Text("例如：172.64.145.10（留空走系统 DNS）", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                androidx.compose.material3.OutlinedTextField(
                    value = tmdbIpMobileInput,
                    onValueChange = { tmdbIpMobileInput = it },
                    singleLine = true,
                    label = { Text("手机流量优选 IP（可选，切 4G/5G 自动切换）", fontSize = 11.sp) },
                    placeholder = { Text("例如：104.21.85.181（留空走系统 DNS）", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    SettingsOptionPill(
                        label = "保存并立即生效",
                        selected = true,
                        onClick = {
                            SolisMediaEnricher.saveTmdbConfig(
                                context = ctx,
                                apiKey = tmdbApiKeyInput.trim(),
                                apiBase = tmdbApiBaseInput.trim(),
                                imageBase = tmdbImageBaseInput.trim(),
                                preferredIpWifi = tmdbIpWifiInput.trim(),
                                preferredIpMobile = tmdbIpMobileInput.trim()
                            )
                            Toast.makeText(ctx, "TMDB 配置已保存并立即生效", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackEnginePanel(
    engine: String,
    speed: Float,
    skipIntroSec: Int,
    autoNext: Boolean,
    gesturesEnabled: Boolean,
    danmakuEnabled: Boolean,
    onEngineChange: (String) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSkipIntroChange: (Int) -> Unit,
    onAutoNextChange: (Boolean) -> Unit,
    onGesturesChange: (Boolean) -> Unit,
    onDanmakuChange: (Boolean) -> Unit
) {
    val ctx = LocalContext.current
    var audioPassthrough by remember { mutableStateOf(PlayerPrefs.getAudioPassthrough(ctx)) }
    var autoPip by remember { mutableStateOf(PlayerPrefs.isAutoPipEnabled(ctx)) }
    var danmakuApi by remember { mutableStateOf(PlayerPrefs.getDanmakuApiUrl(ctx)) }
    var longPressSpeed by remember { mutableStateOf(PlayerPrefs.getLongPressSpeed(ctx)) }
    var seekStepSec by remember { mutableIntStateOf(PlayerPrefs.getSeekStepSec(ctx)) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingsGlassCard(title = "核心解码引擎", subtitle = "智能切换优先 EXO 硬解，遇复杂编码自动接管 MPV") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("auto" to "智能双核", "exo" to "EXO 硬解", "mpv" to "MPV 全能").forEach { (id, label) ->
                    SettingsOptionPill(
                        label = label,
                        selected = engine == id,
                        modifier = Modifier.weight(1f),
                        onClick = { onEngineChange(id) }
                    )
                }
            }
        }

        SettingsGlassCard(title = "默认倍速与跳过片头", subtitle = "全局生效，播放器内随时可微调") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1.0f to "1.0x", 1.25f to "1.25x", 1.5f to "1.5x", 2.0f to "2.0x").forEach { (sp, label) ->
                        SettingsOptionPill(
                            label = label,
                            selected = kotlin.math.abs(speed - sp) < 0.05f,
                            modifier = Modifier.weight(1f),
                            onClick = { onSpeedChange(sp) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "不跳过", 60 to "跳 60s", 90 to "跳 90s", 120 to "跳 120s").forEach { (sec, label) ->
                        SettingsOptionPill(
                            label = label,
                            selected = skipIntroSec == sec,
                            modifier = Modifier.weight(1f),
                            onClick = { onSkipIntroChange(sec) }
                        )
                    }
                }
            }
        }

        SettingsGlassCard(title = "播放手势与步长", subtitle = "长按屏幕加速倍速与双击/滑动快进步长") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1.5f to "1.5x", 2.0f to "2.0x", 2.5f to "2.5x", 3.0f to "3.0x").forEach { (sp, label) ->
                        SettingsOptionPill(
                            label = label,
                            selected = kotlin.math.abs(longPressSpeed - sp) < 0.05f,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                longPressSpeed = sp
                                PlayerPrefs.setLongPressSpeed(ctx, sp)
                            }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5 to "5s", 10 to "10s", 15 to "15s", 30 to "30s").forEach { (sec, label) ->
                        SettingsOptionPill(
                            label = label,
                            selected = seekStepSec == sec,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                seekStepSec = sec
                                PlayerPrefs.setSeekStepSec(ctx, sec)
                            }
                        )
                    }
                }
            }
        }

        SettingsGlassCard(title = "播放体验开关", subtitle = "实时写入播放偏好配置") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SettingsGlassSwitchRow("自动连播下一集", "当前剧集播放完毕无缝衔接下一集", autoNext, onAutoNextChange)
                SettingsGlassSwitchRow("手势快进与亮度音量调节", "全屏滑动即可精准控制进度、亮度与音量", gesturesEnabled, onGesturesChange)
                SettingsGlassSwitchRow("开启实时弹幕渲染", "播放时自动拉取匹配剧集弹幕", danmakuEnabled, onDanmakuChange)
                SettingsGlassSwitchRow("音频源码直通（Atmos / TrueHD / DTS-HD）", "MPV 透传多声道原盘音轨至功放或回音壁", audioPassthrough) {
                    audioPassthrough = it
                    PlayerPrefs.setAudioPassthrough(ctx, it)
                }
                SettingsGlassSwitchRow("退出自动画中画（小窗播放）", "切回桌面时自动缩小为悬浮小窗继续播放", autoPip) {
                    autoPip = it
                    PlayerPrefs.setAutoPipEnabled(ctx, it)
                }
            }
        }

        SettingsGlassCard(title = "自定义弹幕插件 API", subtitle = "留空使用内置腾讯 / B 站弹幕，可填写自建 danmu_api 地址") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                androidx.compose.material3.OutlinedTextField(
                    value = danmakuApi,
                    onValueChange = { danmakuApi = it },
                    singleLine = true,
                    placeholder = { Text("https://your-danmu-api...", fontSize = 12.sp) },
                    modifier = Modifier.weight(1f)
                )
                SettingsOptionPill(
                    label = "保存",
                    selected = true,
                    onClick = {
                        PlayerPrefs.setDanmakuApiUrl(ctx, danmakuApi.trim())
                        Toast.makeText(ctx, "弹幕插件接口已保存", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
}

@Composable
private fun SourcesAndDrivesPanel(
    onRefreshSources: () -> Unit = {},
    settingsSectionContent: @Composable (section: Int, onBack: () -> Unit) -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var syncingSubs by remember { mutableStateOf(false) }
    var subSyncTick by remember { mutableIntStateOf(0) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        DirectActionGlassRow(
            icon = Icons.Rounded.CloudSync,
            accent = LocalSolisV2Theme.current.accentPrimary,
            title = if (syncingSubs) "正在同步在线订阅..." else "同步全部在线订阅",
            subtitle = "拉取源作者最新线路与配置，保留个人禁用状态",
            onClick = {
                if (syncingSubs) return@DirectActionGlassRow
                syncingSubs = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        runCatching {
                            SolisNative.call("refresh_subscriptions", JSONObject().put("min_interval_secs", 0)) as? JSONObject
                        }.getOrNull()
                    }
                    syncingSubs = false
                    val synced = res?.optInt("synced", 0) ?: 0
                    val msg = res?.optString("message").orEmpty().ifBlank { "在线订阅同步失败，请检查网络" }
                    if (synced > 0) {
                        subSyncTick += 1
                        onRefreshSources()
                    }
                    Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                }
            }
        )

        androidx.compose.runtime.key("embed_sec_1", subSyncTick) {
            settingsSectionContent(1) {}
        }

        if (false) androidx.compose.runtime.key("embed_sec_2") {
            settingsSectionContent(2) {}
        }
    }
}

@Composable
private fun DrivesAndMediaServerPanel(openMediaServerNonce: Int = 0, settingsSectionContent: @Composable (section: Int, onBack: () -> Unit) -> Unit) { val ctx = LocalContext.current; var mediaServerKindToAdd by remember { mutableStateOf<String?>(null) }; var mediaServerRefreshTick by remember { mutableIntStateOf(0) }; LaunchedEffect(openMediaServerNonce) { if (openMediaServerNonce > 0) { mediaServerKindToAdd = "emby" } }; Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { SettingsGlassCard(title = "私人媒体库直连", subtitle = "点击下方品牌图标一键挂载 Emby / Jellyfin / Plex / WebDAV") { Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(Triple("emby", "Emby", Color(0xFF52B54B)), Triple("jellyfin", "Jellyfin", Color(0xFFAA5CC3)), Triple("plex", "Plex", Color(0xFFE5A00D)), Triple("webdav", "WebDAV", Color(0xFF38BDF8))).forEach { (kindKey, label, brandColor) -> Column(modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(brandColor.copy(alpha = 0.14f)).border(0.9.dp, brandColor.copy(alpha = 0.52f), RoundedCornerShape(14.dp)).clickable { mediaServerKindToAdd = kindKey }.padding(vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) { Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(brandColor.copy(alpha = 0.25f)).border(1.dp, brandColor.copy(alpha = 0.7f), CircleShape), contentAlignment = Alignment.Center) { Text(text = label.take(1), color = brandColor, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }; Text(text = label, color = LocalSolisV2Theme.current.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1); Text(text = "一键直连", color = brandColor.copy(alpha = 0.9f), fontSize = 9.5.sp) } } } }; androidx.compose.runtime.key("embed_sec_2", mediaServerRefreshTick) { settingsSectionContent(2) {} }; mediaServerKindToAdd?.let { initKind -> com.solisreel.android.MediaServerAddDialog(initialKind = initKind, onDismiss = { mediaServerKindToAdd = null }, onAdded = { addedName -> mediaServerKindToAdd = null; mediaServerRefreshTick += 1; Toast.makeText(ctx, "已添加私人媒体库：$addedName", Toast.LENGTH_SHORT).show() }) } } } @Composable private fun SyncAndSystemPanel(
    cacheSizeMb: Double,
    onCleanCache: () -> Unit,
    settingsSectionContent: @Composable (section: Int, onBack: () -> Unit) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        DirectActionGlassRow(
            icon = Icons.Rounded.CleaningServices,
            accent = Color(0xFF34D399),
            title = "清理图片与临时缓存",
            subtitle = "当前占用 %.1f MB · 清理不会删除片源与观看记录".format(cacheSizeMb),
            onClick = onCleanCache
        )

        androidx.compose.runtime.key("embed_sec_3") {
            settingsSectionContent(3) {}
        }

        androidx.compose.runtime.key("embed_sec_4") {
            settingsSectionContent(4) {}
        }
    }
}

@Composable
private fun SettingsGlassCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(v2Theme.cardRadius))
            .background(
                Brush.verticalGradient(
                    if (v2Theme.isLight) listOf(Color.White.copy(alpha = 0.95f), v2Theme.cardBg)
                    else listOf(v2Theme.bgElevated.copy(alpha = 0.88f), v2Theme.cardBg)
                )
            )
            .border(
                width = v2Theme.borderWidth,
                brush = Brush.linearGradient(
                    if (v2Theme.isLight) listOf(Color.White, v2Theme.borderColor)
                    else listOf(Color.White.copy(alpha = 0.14f), v2Theme.borderColor)
                ),
                shape = RoundedCornerShape(v2Theme.cardRadius)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(15.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(v2Theme.accentPrimary, v2Theme.accentSecondary)))
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(text = title, color = v2Theme.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                Text(text = subtitle, color = v2Theme.textSecondary, fontSize = 11.5.sp)
            }
        }
        content()
    }
}

@Composable
private fun SettingsOptionPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "optPillScale"
    )
    val v2Theme = LocalSolisV2Theme.current
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(v2Theme.cardRadius))
            .background(
                if (selected) v2Theme.activeFillBrush else Brush.horizontalGradient(
                    listOf(v2Theme.capsuleBg, v2Theme.capsuleBg)
                )
            )
            .border(
                width = if (selected) v2Theme.activeBorderWidth else v2Theme.borderWidth,
                color = if (selected) v2Theme.accentPrimary else v2Theme.borderColor,
                shape = RoundedCornerShape(v2Theme.cardRadius)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) (if (v2Theme.isLight) v2Theme.accentPrimary else Color.White) else v2Theme.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SettingsGlassSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, color = LocalSolisV2Theme.current.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = LocalSolisV2Theme.current.textSecondary, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = v2Theme.accentPrimary,
                uncheckedThumbColor = if (v2Theme.isLight) Color.White else Color.White.copy(alpha = 0.82f),
                uncheckedTrackColor = if (v2Theme.isLight) v2Theme.textTertiary.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.16f)
            )
        )
    }
}

@Composable
private fun DirectActionGlassRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "actionRowScale"
    )
    val v2Theme = LocalSolisV2Theme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(v2Theme.cardRadius))
            .background(
                Brush.horizontalGradient(
                    if (v2Theme.isLight) listOf(accent.copy(alpha = 0.12f), Color.White.copy(alpha = 0.86f))
                    else listOf(accent.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f))
                )
            )
            .border(
                v2Theme.borderWidth,
                if (v2Theme.isLight) accent.copy(alpha = 0.36f) else accent.copy(alpha = 0.30f),
                RoundedCornerShape(v2Theme.cardRadius)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = 0.20f))
                .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(text = title, color = v2Theme.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                text = subtitle,
                color = v2Theme.textSecondary,
                fontSize = 11.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = v2Theme.textTertiary,
            modifier = Modifier.size(20.dp)
        )
    }
}
