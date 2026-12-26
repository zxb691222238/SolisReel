package com.solisreel.android.v2

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solisreel.android.PlayerPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class V2ThemeOrb(
    val key: String,
    val label: String,
    val primary: Color,
    val secondary: Color
)

@Composable
fun SolisV2SettingsHub(
    themeName: String = "obsidian",
    fontScale: Float = 1.0f,
    posterColumns: Int = 3,
    onThemeChange: (String) -> Unit = {},
    onFontScaleChange: (Float) -> Unit = {},
    onPosterColumnsChange: (Int) -> Unit = {},
    legacySettingsContent: @Composable () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val motionPrefs = remember(ctx) { ctx.getSharedPreferences("solis_v2_motion", Context.MODE_PRIVATE) }

    var showAdvancedManager by remember { mutableStateOf(false) }
    var cacheSizeText by remember { mutableStateOf("计算中…") }
    var playerEngine by remember { mutableStateOf(PlayerPrefs.getPlayerEngine(ctx)) }
    var defaultSpeed by remember { mutableFloatStateOf(PlayerPrefs.getDefaultSpeed(ctx)) }
    var skipIntroSec by remember { mutableIntStateOf(PlayerPrefs.getSkipIntroSec(ctx)) }
    var skipOutroSec by remember { mutableIntStateOf(PlayerPrefs.getSkipOutroSec(ctx)) }
    var autoNext by remember { mutableStateOf(PlayerPrefs.getAutoNext(ctx)) }
    var gesturesEnabled by remember { mutableStateOf(PlayerPrefs.getGesturesEnabled(ctx)) }
    var danmakuEnabled by remember { mutableStateOf(PlayerPrefs.isDanmakuEnabled(ctx)) }
    var selectedPosterAnim by remember { mutableIntStateOf(motionPrefs.getInt("poster_anim", 0)) }
    var selectedLaunchAnim by remember { mutableIntStateOf(motionPrefs.getInt("launch_anim", 0)) }
    var animPreviewPulse by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cacheSizeText = withContext(Dispatchers.IO) {
            runCatching { PlayerPrefs.computeCacheSizeMb(ctx) }.getOrDefault("0 MB")
        }
    }

    // Verified dark cinema theme IDs from SolisTheme.kt (zero white flash!)
    val themeOrbs = remember {
        listOf(
            V2ThemeOrb("obsidian", "曜影黑", Color(0xFF38BDF8), Color(0xFF0F172A)),
            V2ThemeOrb("abyss", "深渊蓝", Color(0xFF60A5FA), Color(0xFF08142B)),
            V2ThemeOrb("neon_cyber", "赛博青", Color(0xFF22D3EE), Color(0xFF091B26)),
            V2ThemeOrb("neon_violet", "霓虹紫", Color(0xFFC084FC), Color(0xFF1E1035)),
            V2ThemeOrb("emerald_night", "暗夜翠", Color(0xFF34D399), Color(0xFF08221A)),
            V2ThemeOrb("crimson_noir", "绯红影院", Color(0xFFF43F5E), Color(0xFF2B0B14)),
            V2ThemeOrb("amoled_void", "纯黑OLED", Color(0xFF94A3B8), Color(0xFF000000))
        )
    }

    val posterAnimNames = remember { listOf("浮光跃升", "胶片缩放", "液态滑入", "丝滑淡现", "视差层叠", "极简直出") }
    val launchAnimNames = remember { listOf("影院幕布", "中心缩放", "径向光晕", "暗场渐入", "滑动展开", "极速直达") }

    AnimatedContent(
        targetState = showAdvancedManager,
        transitionSpec = {
            if (targetState) {
                (slideInHorizontally(tween(260)) { it / 5 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(200)) { -it / 8 } + fadeOut(tween(160)))
            } else {
                (slideInHorizontally(tween(240)) { -it / 5 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(200)) { it / 6 } + fadeOut(tween(160)))
            }
        },
        label = "settings_manager_transition"
    ) { inManager ->
        if (inManager) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SolisV2Colors.PureBlack)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.09f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .size(38.dp)
                            .clickable { showAdvancedManager = false }
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回控制台",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "片源、网盘、同步与更新管理",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "订阅接口 · 五大网盘 · Emby/Jellyfin · WebDAV · 在线更新",
                            color = SolisV2Colors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 86.dp)
                ) {
                    legacySettingsContent()
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SolisV2Colors.PureBlack)
                    .statusBarsPadding(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 118.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. HEADER + LIVE TELEMETRY
                item(key = "settings_hero") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "曜影控制台",
                                    color = Color.White,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "SolisReel 2.0 · Liquid Cinema Engine",
                                    color = SolisV2Colors.AccentCyan.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) { PlayerPrefs.clearAppCache(ctx) }
                                        cacheSizeText = withContext(Dispatchers.IO) { PlayerPrefs.computeCacheSizeMb(ctx) }
                                        Toast.makeText(ctx, if (ok) "缓存已清空" else "缓存清理完成", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "清理缓存",
                                        tint = SolisV2Colors.AccentCyan,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = cacheSizeText,
                                        color = Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF132238), Color(0xFF1A1432), Color(0xFF0B111E))
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusMetricCell(
                                    label = "解码内核",
                                    value = when (playerEngine.lowercase()) {
                                        "mpv" -> "MPV 专业"
                                        "exo" -> "Exo 极速"
                                        else -> "智能双核"
                                    }
                                )
                                StatusMetricCell(label = "海报密度", value = "${posterColumns} 列")
                                StatusMetricCell(label = "默认倍速", value = "${defaultSpeed}x")
                                StatusMetricCell(label = "弹幕状态", value = if (danmakuEnabled) "已开启" else "已关闭")
                            }
                        }
                    }
                }

                // 2. HONEST SINGLE ENTRY FOR SOURCES / NETDISKS / WEBDAV / UPDATER
                item(key = "settings_sources_entry") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(SolisV2Colors.AccentCyan.copy(alpha = 0.18f), Color(0xFF15192B))
                                )
                            )
                            .border(1.dp, SolisV2Colors.AccentCyan.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
                            .clickable { showAdvancedManager = true }
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(SolisV2Colors.AccentCyan.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Extension, null, tint = SolisV2Colors.AccentCyan, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "订阅源、网盘、WebDAV 与在线更新",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "TVBox/CatVod 订阅 · 五大网盘登录 · Emby · 四端同步 · 国内高速更新",
                                    color = SolisV2Colors.TextSecondary,
                                    fontSize = 11.5.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = SolisV2Colors.AccentCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // 3. VISUAL THEME & LAYOUT STUDIO (VERIFIED DARK THEMES ONLY)
                item(key = "settings_appearance_studio") {
                    SolisLiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Palette, null, tint = SolisV2Colors.AccentCyan, modifier = Modifier.size(19.dp))
                                Text("暗夜影院配色与排版", color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(themeOrbs) { orb ->
                                    val selected = themeName.equals(orb.key, ignoreCase = true) ||
                                        (orb.key == "obsidian" && themeName.equals("dark", ignoreCase = true))
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable { onThemeChange(orb.key) }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(Brush.linearGradient(listOf(orb.primary, orb.secondary)))
                                                .border(
                                                    width = if (selected) 2.2.dp else 1.dp,
                                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.22f),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = orb.label,
                                            color = if (selected) SolisV2Colors.AccentCyan else SolisV2Colors.TextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("首页海报墙列数", color = SolisV2Colors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(2, 3, 4, 5).forEach { cols ->
                                        SettingsOptionPill(
                                            label = "${cols} 列",
                                            selected = posterColumns == cols,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onPosterColumnsChange(cols) }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("全局字体缩放", color = SolisV2Colors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0.9f to "紧凑", 1.0f to "标准", 1.1f to "舒适", 1.2f to "大字").forEach { (sc, name) ->
                                        SettingsOptionPill(
                                            label = name,
                                            selected = kotlin.math.abs(fontScale - sc) < 0.05f,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onFontScaleChange(sc) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. PLAYBACK & DECODING ENGINE (NATIVE PLAYERPREFS CONTROLS)
                item(key = "settings_playback_engine") {
                    SolisLiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.PlayCircleOutline, null, tint = Color(0xFF34D399), modifier = Modifier.size(19.dp))
                                Text("播放与解码引擎", color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("默认播放内核", color = SolisV2Colors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("auto" to "智能双核", "exo" to "Exo 极速", "mpv" to "MPV 杜比").forEach { (k, label) ->
                                        SettingsOptionPill(
                                            label = label,
                                            selected = playerEngine.equals(k, ignoreCase = true) || (k == "auto" && playerEngine.isBlank()),
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                playerEngine = k
                                                PlayerPrefs.setPlayerEngine(ctx, k)
                                            }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("默认播放倍速", color = SolisV2Colors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                                        SettingsOptionPill(
                                            label = "${spd}x",
                                            selected = kotlin.math.abs(defaultSpeed - spd) < 0.05f,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                defaultSpeed = spd
                                                PlayerPrefs.setDefaultSpeed(ctx, spd)
                                            }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("全局跳过片头", color = SolisV2Colors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0 to "关", 30 to "30s", 60 to "60s", 90 to "90s", 120 to "120s").forEach { (sec, label) ->
                                        SettingsOptionPill(
                                            label = label,
                                            selected = skipIntroSec == sec,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                skipIntroSec = sec
                                                PlayerPrefs.setSkipIntroSec(ctx, sec)
                                            }
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("全局跳过片尾", color = SolisV2Colors.TextSecondary, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(0 to "关", 30 to "30s", 60 to "60s", 90 to "90s").forEach { (sec, label) ->
                                        SettingsOptionPill(
                                            label = label,
                                            selected = skipOutroSec == sec,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                skipOutroSec = sec
                                                PlayerPrefs.setSkipOutroSec(ctx, sec)
                                            }
                                        )
                                    }
                                }
                            }

                            SettingsToggleRow(
                                title = "自动连播下一集",
                                subtitle = "剧集播放结束自动无缝切入下集",
                                checked = autoNext,
                                onCheckedChange = {
                                    autoNext = it
                                    PlayerPrefs.setAutoNext(ctx, it)
                                }
                            )
                            SettingsToggleRow(
                                title = "手势调节亮度、音量与进度",
                                subtitle = "播放器左右滑动快进、上下滑动调光与音量",
                                checked = gesturesEnabled,
                                onCheckedChange = {
                                    gesturesEnabled = it
                                    PlayerPrefs.setGesturesEnabled(ctx, it)
                                }
                            )
                            SettingsToggleRow(
                                title = "弹幕引擎",
                                subtitle = "自动匹配并渲染全网云端弹幕",
                                checked = danmakuEnabled,
                                onCheckedChange = {
                                    danmakuEnabled = it
                                    PlayerPrefs.setDanmakuEnabled(ctx, it)
                                }
                            )
                        }
                    }
                }

                // 5. PERSISTED MOTION & TRANSITION STUDIO
                item(key = "settings_motion_studio") {
                    val previewScale by animateFloatAsState(
                        targetValue = if (animPreviewPulse) 1.04f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
                        label = "motion_preview_pulse"
                    )
                    SolisLiquidGlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFC084FC), modifier = Modifier.size(19.dp))
                                Text("动效与转场偏好（自动保存）", color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .graphicsLayer {
                                        scaleX = previewScale
                                        scaleY = previewScale
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(SolisV2Colors.AccentCyan.copy(alpha = 0.2f), Color(0xFFA855F7).copy(alpha = 0.2f))
                                        )
                                    )
                                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "已保存：${posterAnimNames[selectedPosterAnim.coerceIn(0, 5)]} · ${launchAnimNames[selectedLaunchAnim.coerceIn(0, 5)]}",
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Text("海报入场动效", color = SolisV2Colors.TextSecondary, fontSize = 12.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(posterAnimNames.indices.toList()) { idx ->
                                    SettingsOptionPill(
                                        label = posterAnimNames[idx],
                                        selected = selectedPosterAnim == idx,
                                        onClick = {
                                            selectedPosterAnim = idx
                                            motionPrefs.edit().putInt("poster_anim", idx).apply()
                                            scope.launch {
                                                animPreviewPulse = true
                                                delay(220)
                                                animPreviewPulse = false
                                            }
                                        }
                                    )
                                }
                            }

                            Text("起播转场特效", color = SolisV2Colors.TextSecondary, fontSize = 12.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(launchAnimNames.indices.toList()) { idx ->
                                    SettingsOptionPill(
                                        label = launchAnimNames[idx],
                                        selected = selectedLaunchAnim == idx,
                                        onClick = {
                                            selectedLaunchAnim = idx
                                            motionPrefs.edit().putInt("launch_anim", idx).apply()
                                            scope.launch {
                                                animPreviewPulse = true
                                                delay(220)
                                                animPreviewPulse = false
                                            }
                                        }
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

@Composable
private fun StatusMetricCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(2.dp))
        Text(text = label, color = SolisV2Colors.TextMuted, fontSize = 10.5.sp)
    }
}

@Composable
private fun SettingsOptionPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SolisV2Colors.AccentCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
        border = BorderStroke(
            width = if (selected) 1.1.dp else 0.7.dp,
            color = if (selected) SolisV2Colors.AccentCyan.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.12f)
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) SolisV2Colors.AccentCyan else Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = SolisV2Colors.TextMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF04101C),
                checkedTrackColor = SolisV2Colors.AccentCyan,
                uncheckedThumbColor = Color.White.copy(alpha = 0.7f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
            )
        )
    }
}
