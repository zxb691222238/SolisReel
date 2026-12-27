package com.solisreel.android.v2

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

enum class SolisPosterEntrance(val id: String, val label: String, val desc: String) {
    NONE("none", "关闭", "无动画，极致省电"),
    LUMEN_RISE("lumen_rise", "流光上浮", "丝滑上浮伴随柔光渐显"),
    AURORA_CASCADE("aurora_cascade", "极光瀑布", "错落交错的流式入场"),
    CINEMA_ZOOM("cinema_zoom", "影院微缩", "胶片景深缩放聚焦"),
    OBSIDIAN_FLIP("obsidian_flip", "曜石翻转", "轻盈 3D 透视翻转"),
    SPRING_WAVE("spring_wave", "弹性涌动", "弹簧物理律动弹出");

    companion object {
        fun fromId(id: String?): SolisPosterEntrance =
            entries.firstOrNull { it.id == id } ?: LUMEN_RISE
    }
}

enum class SolisLaunchTransition(val id: String, val label: String, val desc: String) {
    NONE("none", "瞬时直出", "无过渡，直接进入画面"),
    PRISM_IRIS("prism_iris", "棱镜光圈", "中心流光扩散展开"),
    CINEMA_CURTAIN("cinema_curtain", "影院银幕", "上下帷幕拉开入场"),
    WARP_ZOOM("warp_zoom", "星际跃迁", "景深推进瞬间切入"),
    LUMEN_SHUTTER("lumen_shutter", "流光快门", "快门闪光无缝衔接"),
    ORBIT_FADE("orbit_fade", "星轨融显", "高雅暗场呼吸渐显"),
    DIAGONAL_WIPE("diagonal_wipe", "斜切光刃", "对角线流光扫屏"),
    LIQUID_RIPPLE("liquid_ripple", "液态涟漪", "玻璃波纹扩散开启");

    companion object {
        fun fromId(id: String?): SolisLaunchTransition =
            entries.firstOrNull { it.id == id } ?: PRISM_IRIS
    }
}

object SolisV2Prefs {
    private const val PREF = "solis_v2_prefs"

    var oledPureBlack by mutableStateOf(false)
        private set
    var liquidGlassEnabled by mutableStateOf(true)
        private set
    var glassOpacity by mutableFloatStateOf(0.76f)
        private set
    var glassRefraction by mutableFloatStateOf(0.32f)
        private set
    var posterEntrance by mutableStateOf(SolisPosterEntrance.LUMEN_RISE)
        private set
    var launchTransition by mutableStateOf(SolisLaunchTransition.PRISM_IRIS)
        private set
    var prewarmEnabled by mutableStateOf(true)
        private set
    var tunnelingEnabled by mutableStateOf(false)
        private set
    var m3u8AdFilterEnabled by mutableStateOf(true)
        private set
    var showMediaBadges by mutableStateOf(true)
        private set

    fun init(context: Context) {
        val sp = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        oledPureBlack = sp.getBoolean("oled_pure_black", false)
        liquidGlassEnabled = sp.getBoolean("liquid_glass_enabled", true)
        glassOpacity = sp.getFloat("glass_opacity", 0.76f).coerceIn(0.45f, 0.94f)
        glassRefraction = sp.getFloat("glass_refraction", 0.32f).coerceIn(0.08f, 0.65f)
        posterEntrance = SolisPosterEntrance.fromId(sp.getString("poster_entrance", SolisPosterEntrance.LUMEN_RISE.id))
        launchTransition = SolisLaunchTransition.fromId(sp.getString("launch_transition", SolisLaunchTransition.PRISM_IRIS.id))
        prewarmEnabled = sp.getBoolean("prewarm_enabled", true)
        tunnelingEnabled = sp.getBoolean("tunneling_enabled", false)
        m3u8AdFilterEnabled = sp.getBoolean("m3u8_ad_filter", true)
        showMediaBadges = sp.getBoolean("show_media_badges", true)
    }

    private fun edit(context: Context, block: android.content.SharedPreferences.Editor.() -> Unit) {
        context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().apply(block).apply()
    }

    fun setOledPureBlack(context: Context, value: Boolean) {
        oledPureBlack = value
        edit(context) { putBoolean("oled_pure_black", value) }
    }

    fun setLiquidGlassEnabled(context: Context, value: Boolean) {
        liquidGlassEnabled = value
        edit(context) { putBoolean("liquid_glass_enabled", value) }
    }

    fun setGlassOpacity(context: Context, value: Float) {
        val v = value.coerceIn(0.45f, 0.94f)
        glassOpacity = v
        edit(context) { putFloat("glass_opacity", v) }
    }

    fun setGlassRefraction(context: Context, value: Float) {
        val v = value.coerceIn(0.08f, 0.65f)
        glassRefraction = v
        edit(context) { putFloat("glass_refraction", v) }
    }

    fun setPosterEntrance(context: Context, style: SolisPosterEntrance) {
        posterEntrance = style
        edit(context) { putString("poster_entrance", style.id) }
    }

    fun setLaunchTransition(context: Context, style: SolisLaunchTransition) {
        launchTransition = style
        edit(context) { putString("launch_transition", style.id) }
    }

    fun setPrewarmEnabled(context: Context, value: Boolean) {
        prewarmEnabled = value
        edit(context) { putBoolean("prewarm_enabled", value) }
        if (value) SolisEnginePrewarm.warmUp(context) else SolisEnginePrewarm.releasePool()
    }

    fun setTunnelingEnabled(context: Context, value: Boolean) {
        tunnelingEnabled = value
        edit(context) { putBoolean("tunneling_enabled", value) }
    }

    fun setM3u8AdFilterEnabled(context: Context, value: Boolean) {
        m3u8AdFilterEnabled = value
        edit(context) { putBoolean("m3u8_ad_filter", value) }
    }

    fun setShowMediaBadges(context: Context, value: Boolean) {
        showMediaBadges = value
        edit(context) { putBoolean("show_media_badges", value) }
    }
}

@Composable
fun SolisLiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    elevation: Dp = 12.dp,
    accentTint: Color = MaterialTheme.colorScheme.primary,
    content: @Composable BoxScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val v2Theme = LocalSolisV2Theme.current; val isDark = !v2Theme.isLight
    val glassOn = SolisV2Prefs.liquidGlassEnabled
    val alpha = if (glassOn) SolisV2Prefs.glassOpacity else 0.96f
    val refraction = if (glassOn) SolisV2Prefs.glassRefraction else 0.14f

    val baseBg = if (SolisV2Prefs.oledPureBlack && isDark) Color(0xFF06070A).copy(alpha = (alpha + 0.10f).coerceAtMost(0.96f)) else v2Theme.dockBg

    val specularBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) refraction else refraction * 1.15f),
            accentTint.copy(alpha = refraction * 0.72f),
            Color.White.copy(alpha = if (isDark) refraction * 0.25f else refraction * 0.4f)
        )
    )

    val innerGlowBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark && glassOn) 0.08f else 0.03f),
            Color.Transparent,
            accentTint.copy(alpha = if (glassOn) 0.05f else 0.0f)
        )
    )

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = accentTint.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.45f)
            )
            .clip(shape)
            .background(baseBg)
            .background(innerGlowBrush)
            .border(width = 1.dp, brush = specularBrush, shape = shape),
        content = content
    )
}

@Composable
fun SolisV2AmbientBackdrop(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val v2Theme = LocalSolisV2Theme.current; val isDark = !v2Theme.isLight
    if (SolisV2Prefs.oledPureBlack && isDark) {
        Box(modifier = modifier.fillMaxSize().background(Color.Black))
        return
    }
    val infinite = rememberInfiniteTransition(label = "solis_v2_ambient")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(14_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient_drift"
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(cs.background)
            .drawBehind {
                val p1 = Offset(size.width * (0.15f + 0.2f * drift), size.height * 0.12f)
                val p2 = Offset(size.width * (0.85f - 0.18f * drift), size.height * 0.36f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            cs.primary.copy(alpha = if (isDark) 0.18f else 0.10f),
                            Color.Transparent
                        ),
                        center = p1,
                        radius = size.width * 0.78f
                    ),
                    center = p1,
                    radius = size.width * 0.78f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            cs.tertiary.copy(alpha = if (isDark) 0.14f else 0.08f),
                            Color.Transparent
                        ),
                        center = p2,
                        radius = size.width * 0.68f
                    ),
                    center = p2,
                    radius = size.width * 0.68f
                )
            }
    )
}

data class SolisDockItem(
    val tabIndex: Int,
    val label: String,
    val icon: ImageVector
)

@Composable
fun SolisV2FloatingDock(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenMusic: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme; val dockTheme = LocalSolisV2Theme.current
    val items = remember {
        listOf(
            SolisDockItem(0, "首页", Icons.Filled.Home),
            SolisDockItem(5, "发现", Icons.Filled.Explore),
            SolisDockItem(2, "直播", Icons.Filled.LiveTv),
            SolisDockItem(3, "记录", Icons.Filled.History),
            SolisDockItem(4, "我的", Icons.Filled.Person)
        )
    }
    Box(modifier = modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, dockTheme.bgBase.copy(alpha = if (dockTheme.isLight) 0.85f else 0.72f))))) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SolisLiquidGlassSurface(
            modifier = Modifier
                .weight(1f)
                .height(62.dp),
            shape = RoundedCornerShape(32.dp),
            elevation = 16.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                items.forEach { item ->
                    val selected = selectedTab == item.tabIndex
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "dock_scale_${item.tabIndex}"
                    )
                    val pillAlpha by animateFloatAsState(
                        targetValue = if (selected) 1f else 0f,
                        animationSpec = tween(220),
                        label = "dock_alpha_${item.tabIndex}"
                    )

                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                if (pillAlpha > 0.02f) {
                                    Brush.horizontalGradient(
                                        listOf(
                                            cs.primary.copy(alpha = 0.26f * pillAlpha),
                                            cs.tertiary.copy(alpha = 0.20f * pillAlpha)
                                        )
                                    )
                                } else {
                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                }
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) { onSelectTab(item.tabIndex) }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) dockTheme.accentPrimary else dockTheme.dockIconInactive,
                            modifier = Modifier
                                .size(21.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) dockTheme.accentPrimary else dockTheme.dockIconInactive,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                if (item.tabIndex == 2) {
run {
    val musicInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = musicInteraction,
                indication = null
            ) { onOpenMusic() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(modifier = Modifier.size(21.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "♪",
                fontSize = 18.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
                color = dockTheme.accentPrimary
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "音乐",
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = dockTheme.dockIconInactive,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
}
run {
    val searchSelected = selectedTab == 1
    val searchScale by animateFloatAsState(
        targetValue = if (searchSelected) 1.08f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "dock_scale_search"
    )
    val searchPillAlpha by animateFloatAsState(
        targetValue = if (searchSelected) 1f else 0f,
        animationSpec = tween(220),
        label = "dock_alpha_search"
    )
    val searchInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (searchPillAlpha > 0.02f) {
                    Brush.horizontalGradient(
                        listOf(
                            cs.primary.copy(alpha = 0.26f * searchPillAlpha),
                            cs.tertiary.copy(alpha = 0.20f * searchPillAlpha)
                        )
                    )
                } else {
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                }
            )
            .clickable(
                interactionSource = searchInteraction,
                indication = null
            ) { onOpenSearch() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = "搜索",
            tint = if (searchSelected) dockTheme.accentPrimary else dockTheme.dockIconInactive,
            modifier = Modifier
                .size(21.dp)
                .graphicsLayer {
                    scaleX = searchScale
                    scaleY = searchScale
                }
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "搜索",
            fontSize = 10.sp,
            fontWeight = if (searchSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (searchSelected) dockTheme.accentPrimary else dockTheme.dockIconInactive,
            maxLines = 1,
            overflow = TextOverflow.Clip
        )
    }
} } }
            }
        }

 
    }
    }
}

@Composable
fun SolisLaunchTransitionOverlay(
    triggerKey: Any?,
    style: SolisLaunchTransition = SolisV2Prefs.launchTransition,
    modifier: Modifier = Modifier
) {
    if (style == SolisLaunchTransition.NONE) return
    var visible by remember(triggerKey, style) { mutableStateOf(true) }
    val progress = remember(triggerKey, style) { Animatable(0f) }

    LaunchedEffect(triggerKey, style) {
        visible = true
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
        )
        visible = false
    }

    val p = progress.value
    val cs = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(60)),
        exit = fadeOut(tween(140)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    when (style) {
                        SolisLaunchTransition.PRISM_IRIS -> {
                            scaleX = 0.85f + 0.55f * p
                            scaleY = 0.85f + 0.55f * p
                            alpha = (1f - p).coerceIn(0f, 1f)
                        }
                        SolisLaunchTransition.CINEMA_CURTAIN -> {
                            scaleY = (1f - p * 0.9f).coerceAtLeast(0.05f)
                            alpha = (1f - p).coerceIn(0f, 1f)
                        }
                        SolisLaunchTransition.WARP_ZOOM -> {
                            scaleX = 1f + 0.85f * p
                            scaleY = 1f + 0.85f * p
                            alpha = (1f - p).coerceIn(0f, 1f)
                        }
                        SolisLaunchTransition.LUMEN_SHUTTER -> {
                            alpha = if (p < 0.35f) 0.92f else (1f - (p - 0.35f) / 0.65f).coerceIn(0f, 1f)
                        }
                        SolisLaunchTransition.ORBIT_FADE -> {
                            rotationZ = p * 12f
                            scaleX = 1f + 0.18f * p
                            scaleY = 1f + 0.18f * p
                            alpha = (1f - p).coerceIn(0f, 1f)
                        }
                        SolisLaunchTransition.DIAGONAL_WIPE -> {
                            translationX = size.width * p * 0.85f
                            translationY = -size.height * p * 0.45f
                            alpha = (1f - p).coerceIn(0f, 1f)
                        }
                        SolisLaunchTransition.LIQUID_RIPPLE -> {
                            scaleX = 0.65f + 1.1f * p
                            scaleY = 0.65f + 1.1f * p
                            alpha = (1f - p * 1.1f).coerceIn(0f, 1f)
                        }
                        SolisLaunchTransition.NONE -> alpha = 0f
                    }
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            cs.primary.copy(alpha = 0.48f),
                            Color(0xFF05070D).copy(alpha = 0.92f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(cs.primary.copy(alpha = 0.24f))
                    .border(1.5.dp, cs.primary.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
    }
}

@Composable
fun SolisEffectPreviewDialog(
    title: String,
    effectLabel: String,
    effectDesc: String,
    isLaunchTransition: Boolean,
    launchStyle: SolisLaunchTransition = SolisV2Prefs.launchTransition,
    posterStyle: SolisPosterEntrance = SolisV2Prefs.posterEntrance,
    onDismiss: () -> Unit
) {
    var replayTick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1650L)
            replayTick++
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$title · $effectLabel", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(effectDesc, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0A0D16)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLaunchTransition) {
                        Text("视频正片画面", color = Color.White.copy(alpha = 0.75f), fontSize = 14.sp)
                        SolisLaunchTransitionOverlay(
                            triggerKey = replayTick,
                            style = launchStyle,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val anim = remember(replayTick, posterStyle) { Animatable(0f) }
                        LaunchedEffect(replayTick, posterStyle) {
                            anim.snapTo(0f)
                            anim.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
                        }
                        val t = anim.value
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(3) { idx ->
                                val localT = ((t * 1.4f) - idx * 0.18f).coerceIn(0f, 1f)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f + idx * 0.12f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                    modifier = Modifier
                                        .width(66.dp)
                                        .height(98.dp)
                                        .graphicsLayer {
                                            when (posterStyle) {
                                                SolisPosterEntrance.NONE -> {}
                                                SolisPosterEntrance.LUMEN_RISE -> {
                                                    alpha = localT
                                                    translationY = (1f - localT) * 36f
                                                }
                                                SolisPosterEntrance.AURORA_CASCADE -> {
                                                    alpha = localT
                                                    translationY = (1f - localT) * 52f
                                                    translationX = (1f - localT) * 16f
                                                }
                                                SolisPosterEntrance.CINEMA_ZOOM -> {
                                                    alpha = localT
                                                    scaleX = 0.78f + 0.22f * localT
                                                    scaleY = 0.78f + 0.22f * localT
                                                }
                                                SolisPosterEntrance.OBSIDIAN_FLIP -> {
                                                    alpha = localT
                                                    rotationY = (1f - localT) * 42f
                                                }
                                                SolisPosterEntrance.SPRING_WAVE -> {
                                                    alpha = localT
                                                    scaleX = 0.7f + 0.3f * localT
                                                    scaleY = 0.7f + 0.3f * localT
                                                    translationY = (1f - localT) * 24f
                                                }
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("海报 ${idx + 1}", fontSize = 11.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("确定") }
        }
    )
}
@Composable
fun SolisShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp)
) {
    val infinite = rememberInfiniteTransition(label = "solis_shimmer")
    val shift by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val base = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    val highlight = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    val specular = Color.White.copy(alpha = 0.12f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, specular, highlight, base),
                    start = Offset(shift * 420f, 0f),
                    end = Offset((shift + 0.9f) * 420f, 240f)
                )
            )
            .border(0.6.dp, Color.White.copy(alpha = 0.08f), shape)
    )
}

@Composable
fun SolisCinemaLoadingPill(
    text: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val infinite = rememberInfiniteTransition(label = "solis_loading_pill")
    val pulse by infinite.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pill_pulse"
    )
    SolisLiquidGlassSurface(
        shape = CircleShape,
        elevation = 10.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(cs.primary.copy(alpha = pulse))
            )
            Text(
                text = text,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface
            )
        }
    }
}
object SolisV2Colors {
    val PureBlack = Color(0xFF05070C)
    val AccentCyan = Color(0xFF38BDF8)
    val TextSecondary = Color(0xFFB8C2D4)
    val TextMuted = Color(0xFF7D89A0)
}

@Composable
fun SolisLiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp,
    content: @Composable BoxScope.() -> Unit
) {
    SolisLiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        content = content
    )
}

@Composable
fun SolisShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp
) {
    SolisShimmerBox(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius)
    )
}
