package com.solisreel.android.v2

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

private data class V2BentoModule(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun SolisV2SettingsHub(
    themeName: String = "dark",
    fontScale: Float = 1.0f,
    posterColumns: Int = 3,
    onThemeChange: (String) -> Unit = {},
    onFontScaleChange: (Float) -> Unit = {},
    onPosterColumnsChange: (Int) -> Unit = {},
    legacySettingsContent: @Composable () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeSubSheetTitle by remember { mutableStateOf<String?>(null) }
    var cacheSizeText by remember { mutableStateOf("计算中…") }
    var playerEngine by remember { mutableStateOf(PlayerPrefs.getPlayerEngine(ctx)) }
    var defaultSpeed by remember { mutableFloatStateOf(PlayerPrefs.getDefaultSpeed(ctx)) }
    var skipIntroSec by remember { mutableIntStateOf(PlayerPrefs.getSkipIntroSec(ctx)) }
    var skipOutroSec by remember { mutableIntStateOf(PlayerPrefs.getSkipOutroSec(ctx)) }
    var autoNext by remember { mutableStateOf(PlayerPrefs.getAutoNext(ctx)) }
    var gesturesEnabled by remember { mutableStateOf(PlayerPrefs.getGesturesEnabled(ctx)) }
    var danmakuEnabled by remember { mutableStateOf(PlayerPrefs.isDanmakuEnabled(ctx)) }
    var selectedPosterAnim by remember { mutableIntStateOf(0) }
    var selectedLaunchAnim by remember { mutableIntStateOf(0) }
    var animPreviewPulse by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cacheSizeText = withContext(Dispatchers.IO) {
            runCatching { PlayerPrefs.computeCacheSizeMb(ctx) }.getOrDefault("0 MB")
        }
    }

    val themeOrbs = remember {
        listOf(
            V2ThemeOrb("dark", "曜影黑", Color(0xFF38BDF8), Color(0xFF0F172A)),
            V2ThemeOrb("midnight", "午夜蓝", Color(0xFF6366F1), Color(0xFF0B1026)),
            V2ThemeOrb("twilight", "暮光紫", Color(0xFFA855F7), Color(0xFF1A0F2E)),
            V2ThemeOrb("emerald", "深林翠", Color(0xFF10B981), Color(0xFF081F1A)),
            V2ThemeOrb("sakura", "樱雾粉", Color(0xFFF472B6), Color(0xFF2D1524)),
            V2ThemeOrb("light", "晴空瓷", Color(0xFF0EA5E9), Color(0xFFE2E8F0)),
            V2ThemeOrb("paper", "暖纸墨", Color(0xFFD97706), Color(0xFFF5EFE6))
        )
    }

    val bentoModules = remember {
        listOf(
            V2BentoModule("sources", "片源与订阅", "TVBox · CatVod · JS/PY", Icons.Rounded.Extension, Color(0xFF38BDF8)),
            V2BentoModule("netdisk", "网盘挂载中心", "夸克 · UC · 阿里 · 115 · 百度", Icons.Rounded.CloudQueue, Color(0xFF818CF8)),
            V2BentoModule("media_server", "私有媒体库", "Emby · Jellyfin · Plex", Icons.Rounded.Dns, Color(0xFF34D399)),
            V2BentoModule("webdav", "多端云同步", "WebDAV 四端备份与恢复", Icons.Rounded.Sync, Color(0xFFFBBF24)),
            V2BentoModule("advanced", "背景与高级项", "自定义背景 · 弹幕源 · 嗅探", Icons.Rounded.Tune, Color(0xFFF472B6)),
            V2BentoModule("updater", "高速更新检测", "国内极速加速下载通道", Icons.Rounded.SystemUpdateAlt, Color(0xFF60A5FA))
        )
    }

    val posterAnimNames = remember { listOf("浮光跃升", "胶片缩放", "液态滑入", "丝滑淡现", "视差层叠", "极简直出") }
    val launchAnimNames = remember { listOf("影院幕布", "中心缩放", "径向光晕", "暗场渐入", "滑动展开", "极速直达") }

    AnimatedContent(
        targetState = activeSubSheetTitle,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(tween(280)) { it / 5 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 8 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(tween(260)) { -it / 5 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(220)) { it / 6 } + fadeOut(tween(180)))
            }
        },
        label = "settings_subsheet_transition"
    ) { subTitle ->
        if (subTitle != null) {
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
                            .clickable { activeSubSheetTitle = null }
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
                            text = subTitle,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "完整高级配置面板 · 所有功能实时生效",
                            color = SolisV2Colors.TextMuted,
                            fontSize = 11.5.sp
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
                // 1. CINEMA CONTROL CENTER HEADER + TELEMETRY HERO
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

                        // Live Status Glass Banner
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF132238),
                                            Color(0xFF1A1432),
                                            Color(0xFF0B111E)
                                        )
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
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
                                StatusMetricCell(
                                    label = "海报密度",
                                    value = "${posterColumns} 列"
                                )
                                StatusMetricCell(
                                    label = "默认倍速",
                                    value = "${defaultSpeed}x"
                                )
                                StatusMetricCell(
                                    label = "弹幕状态",
                                    value = if (danmakuEnabled) "已开启" else "已关闭"
                                )
                            }
                        }
                    }
                }

                // 2. BENTO CONTROL CENTER (6 CORE SOLISREEL ENGINES)
                item(key = "settings_bento_grid") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "核心扩展与云端服务",
                            color = Color.White,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        bentoModules.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { mod ->
                                    BentoEngineCard(
                                        modifier = Modifier.weight(1f),
                                        module = mod,
                                        onClick = { activeSubSheetTitle = mod.title }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. VISUAL THEME & LAYOUT STUDIO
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
                                Text("视觉主题与排版工坊", color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(themeOrbs) { orb ->
                                    val selected = themeName.equals(orb.key, ignoreCase = true)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.clickable { onThemeChange(orb.key) }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(listOf(orb.primary, orb.secondary))
                                                )
                                                .border(
                                                    width = if (selected) 2.2.dp else 1.dp,
                                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.22f),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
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

                            // Poster Columns Live Picker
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

                            // Font Scale Live Picker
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

                // 4. MOTION & TRANSITION STUDIO
                item(key = "settings_motion_studio") {
                    val previewScale by animateFloatAsState(
                        targetValue = if (animPreviewPulse) 1.05f else 1f,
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
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFC084FC), modifier = Modifier.size(19.dp))
                                    Text("动效与转场实验室", color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFC084FC).copy(alpha = 0.2f),
                                    modifier = Modifier.clickable {
                                        scope.launch {
                                            animPreviewPulse = true
                                            delay(280)
                                            animPreviewPulse = false
                                        }
                                    }
                                ) {
                                    Text(
                                        text = "实时预览",
                                        color = Color(0xFFE9D5FF),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .graphicsLayer {
                                        scaleX = previewScale
                                        scaleY = previewScale
                                    }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                SolisV2Colors.AccentCyan.copy(alpha = 0.22f),
                                                Color(0xFFA855F7).copy(alpha = 0.22f)
                                            )
                                        )
                                    )
                                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "当前效果：${posterAnimNames[selectedPosterAnim]} · ${launchAnimNames[selectedLaunchAnim]}",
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
                                            scope.launch {
                                                animPreviewPulse = true
                                                delay(240)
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
                                            scope.launch {
                                                animPreviewPulse = true
                                                delay(240)
                                                animPreviewPulse = false
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. PLAYBACK & DECODING ENGINE (NATIVE PLAYERPREFS CONTROLS)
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
            }
        }
    }
}

@Composable
private fun StatusMetricCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = SolisV2Colors.TextMuted,
            fontSize = 10.5.sp
        )
    }
}

@Composable
private fun BentoEngineCard(
    modifier: Modifier = Modifier,
    module: V2BentoModule,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bento_scale"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        module.accent.copy(alpha = 0.16f),
                        Color(0xFF10131C)
                    )
                )
            )
            .border(0.9.dp, module.accent.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(module.accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = module.icon,
                    contentDescription = module.title,
                    tint = module.accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = module.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = module.subtitle,
                    color = SolisV2Colors.TextMuted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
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
