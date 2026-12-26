package com.solisreel.android.v2

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import kotlin.math.cos
import kotlin.math.sin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

enum class SolisBackdropEffect {
    AURORA_DUAL,
    DEEP_OCEAN,
    CYBER_GRID,
    NEBULA_PRISM,
    EMERALD_MIST,
    CINEMA_SPOTLIGHT,
    OLED_PURE
}

data class SolisV2VisualTheme(
    val id: String,
    val name: String,
    val styleTag: String,
    val bgBase: Color,
    val bgElevated: Color,
    val cardBg: Color,
    val capsuleBg: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val borderColor: Color,
    val activeBorderPrimary: Color,
    val activeBorderSecondary: Color,
    val borderWidth: Dp,
    val activeBorderWidth: Dp,
    val cardRadius: Dp,
    val heroRadius: Dp,
    val capsuleRadius: Dp,
    val effect: SolisBackdropEffect
) {
    val activeBorderBrush: Brush
        get() = Brush.linearGradient(listOf(activeBorderPrimary, activeBorderSecondary))

    val activeFillBrush: Brush
        get() = Brush.horizontalGradient(
            listOf(accentPrimary.copy(alpha = 0.30f), accentSecondary.copy(alpha = 0.26f))
        )

    val cardBrush: Brush
        get() = Brush.linearGradient(
            listOf(accentPrimary.copy(alpha = 0.09f), cardBg)
        )
}

fun resolveSolisV2VisualTheme(themeId: String): SolisV2VisualTheme = when (themeId) {
    "abyss" -> SolisV2VisualTheme(
        id = "abyss",
        name = "深海渊",
        styleTag = "幽蓝水波",
        bgBase = Color(0xFF030A14),
        bgElevated = Color(0xFF071526),
        cardBg = Color(0xFF0A1B30).copy(alpha = 0.84f),
        capsuleBg = Color(0xFF091B33).copy(alpha = 0.82f),
        accentPrimary = Color(0xFF22D3EE),
        accentSecondary = Color(0xFF0EA5E9),
        borderColor = Color(0xFF38BDF8).copy(alpha = 0.22f),
        activeBorderPrimary = Color(0xFF22D3EE),
        activeBorderSecondary = Color(0xFF38BDF8),
        borderWidth = 0.9.dp,
        activeBorderWidth = 1.3.dp,
        cardRadius = 20.dp,
        heroRadius = 26.dp,
        capsuleRadius = 999.dp,
        effect = SolisBackdropEffect.DEEP_OCEAN
    )

    "neon_cyber" -> SolisV2VisualTheme(
        id = "neon_cyber",
        name = "赛博霓虹",
        styleTag = "锐角光栅",
        bgBase = Color(0xFF080314),
        bgElevated = Color(0xFF130826),
        cardBg = Color(0xFF150A2B).copy(alpha = 0.86f),
        capsuleBg = Color(0xFF170B2E).copy(alpha = 0.88f),
        accentPrimary = Color(0xFF06B6D4),
        accentSecondary = Color(0xFFEC4899),
        borderColor = Color(0xFFEC4899).copy(alpha = 0.34f),
        activeBorderPrimary = Color(0xFF22D3EE),
        activeBorderSecondary = Color(0xFFF43F5E),
        borderWidth = 1.15.dp,
        activeBorderWidth = 1.65.dp,
        cardRadius = 10.dp,
        heroRadius = 14.dp,
        capsuleRadius = 10.dp,
        effect = SolisBackdropEffect.CYBER_GRID
    )

    "neon_violet" -> SolisV2VisualTheme(
        id = "neon_violet",
        name = "极光紫",
        styleTag = "星云柔光",
        bgBase = Color(0xFF0B061A),
        bgElevated = Color(0xFF160E2E),
        cardBg = Color(0xFF1A1136).copy(alpha = 0.82f),
        capsuleBg = Color(0xFF1E133D).copy(alpha = 0.82f),
        accentPrimary = Color(0xFFA78BFA),
        accentSecondary = Color(0xFFF472B6),
        borderColor = Color(0xFFC4B5FD).copy(alpha = 0.24f),
        activeBorderPrimary = Color(0xFFA78BFA),
        activeBorderSecondary = Color(0xFFF472B6),
        borderWidth = 0.95.dp,
        activeBorderWidth = 1.35.dp,
        cardRadius = 24.dp,
        heroRadius = 28.dp,
        capsuleRadius = 999.dp,
        effect = SolisBackdropEffect.NEBULA_PRISM
    )

    "emerald_night" -> SolisV2VisualTheme(
        id = "emerald_night",
        name = "翡翠夜",
        styleTag = "鎏金秘境",
        bgBase = Color(0xFF04100C),
        bgElevated = Color(0xFF091E17),
        cardBg = Color(0xFF0B221B).copy(alpha = 0.86f),
        capsuleBg = Color(0xFF0D261E).copy(alpha = 0.84f),
        accentPrimary = Color(0xFF34D399),
        accentSecondary = Color(0xFFFBBF24),
        borderColor = Color(0xFF6EE7B7).copy(alpha = 0.22f),
        activeBorderPrimary = Color(0xFF34D399),
        activeBorderSecondary = Color(0xFFFBBF24),
        borderWidth = 0.9.dp,
        activeBorderWidth = 1.3.dp,
        cardRadius = 15.dp,
        heroRadius = 22.dp,
        capsuleRadius = 16.dp,
        effect = SolisBackdropEffect.EMERALD_MIST
    )

    "crimson_noir" -> SolisV2VisualTheme(
        id = "crimson_noir",
        name = "绯红影院",
        styleTag = "IMAX聚光",
        bgBase = Color(0xFF100408),
        bgElevated = Color(0xFF1F0A11),
        cardBg = Color(0xFF210B13).copy(alpha = 0.88f),
        capsuleBg = Color(0xFF240D15).copy(alpha = 0.86f),
        accentPrimary = Color(0xFFFB7185),
        accentSecondary = Color(0xFFF59E0B),
        borderColor = Color(0xFFFDA4AF).copy(alpha = 0.24f),
        activeBorderPrimary = Color(0xFFFB7185),
        activeBorderSecondary = Color(0xFFF59E0B),
        borderWidth = 1.0.dp,
        activeBorderWidth = 1.4.dp,
        cardRadius = 12.dp,
        heroRadius = 18.dp,
        capsuleRadius = 14.dp,
        effect = SolisBackdropEffect.CINEMA_SPOTLIGHT
    )

    "amoled_void" -> SolisV2VisualTheme(
        id = "amoled_void",
        name = "纯黑视界",
        styleTag = "OLED极简",
        bgBase = Color(0xFF000000),
        bgElevated = Color(0xFF09090B),
        cardBg = Color(0xFF0C0C0F).copy(alpha = 0.94f),
        capsuleBg = Color(0xFF111114).copy(alpha = 0.94f),
        accentPrimary = Color(0xFFF8FAFC),
        accentSecondary = Color(0xFF94A3B8),
        borderColor = Color.White.copy(alpha = 0.14f),
        activeBorderPrimary = Color.White,
        activeBorderSecondary = Color(0xFF94A3B8),
        borderWidth = 0.65.dp,
        activeBorderWidth = 1.0.dp,
        cardRadius = 12.dp,
        heroRadius = 16.dp,
        capsuleRadius = 12.dp,
        effect = SolisBackdropEffect.OLED_PURE
    )

    else -> SolisV2VisualTheme(
        id = "obsidian",
        name = "曜石黑",
        styleTag = "液态极光",
        bgBase = Color(0xFF070A12),
        bgElevated = Color(0xFF0E1424),
        cardBg = Color(0xFF101626).copy(alpha = 0.84f),
        capsuleBg = Color(0xFF0E1629).copy(alpha = 0.82f),
        accentPrimary = Color(0xFF38BDF8),
        accentSecondary = Color(0xFF818CF8),
        borderColor = Color.White.copy(alpha = 0.14f),
        activeBorderPrimary = Color(0xFF38BDF8),
        activeBorderSecondary = Color(0xFF818CF8),
        borderWidth = 0.85.dp,
        activeBorderWidth = 1.2.dp,
        cardRadius = 18.dp,
        heroRadius = 24.dp,
        capsuleRadius = 999.dp,
        effect = SolisBackdropEffect.AURORA_DUAL
    )
}

val LocalSolisV2Theme = staticCompositionLocalOf { resolveSolisV2VisualTheme("obsidian") }

@Composable
fun SolisV2DynamicBackdrop(
    theme: SolisV2VisualTheme,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "backdropMotion")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.bgBase)
    ) {
        if (theme.effect == SolisBackdropEffect.OLED_PURE) return@Box

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (theme.effect) {
                SolisBackdropEffect.CYBER_GRID -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentPrimary.copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(w * (0.2f + drift * 0.15f), h * 0.12f),
                            radius = w * 0.85f
                        ),
                        radius = w * 0.85f,
                        center = Offset(w * (0.2f + drift * 0.15f), h * 0.12f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentSecondary.copy(alpha = 0.20f), Color.Transparent),
                            center = Offset(w * (0.85f - drift * 0.12f), h * 0.68f),
                            radius = w * 0.90f
                        ),
                        radius = w * 0.90f,
                        center = Offset(w * (0.85f - drift * 0.12f), h * 0.68f)
                    )
                    // 赛博霓虹细微光栅线
                    val step = 64f
                    var y = (drift * step)
                    while (y < h) {
                        drawLine(
                            color = theme.accentPrimary.copy(alpha = 0.045f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f
                        )
                        y += step
                    }
                }

                SolisBackdropEffect.CINEMA_SPOTLIGHT -> {
                    // IMAX 顶部影院聚光灯晕
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                theme.accentPrimary.copy(alpha = 0.24f),
                                theme.accentSecondary.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.5f, h * 0.05f),
                            radius = w * 1.05f
                        ),
                        radius = w * 1.05f,
                        center = Offset(w * 0.5f, h * 0.05f)
                    )
                }

                else -> {
                    // 双极光呼吸晕染
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentPrimary.copy(alpha = 0.19f), Color.Transparent),
                            center = Offset(w * (0.18f + drift * 0.22f), h * 0.10f),
                            radius = w * 0.92f
                        ),
                        radius = w * 0.92f,
                        center = Offset(w * (0.18f + drift * 0.22f), h * 0.10f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentSecondary.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(w * (0.86f - drift * 0.20f), h * 0.72f),
                            radius = w * 0.95f
                        ),
                        radius = w * 0.95f,
                        center = Offset(w * (0.86f - drift * 0.20f), h * 0.72f)
                    )
                }
            }
        }
    }
}

@Composable
fun CinemaShimmerBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = LocalSolisV2Theme.current.cardRadius
) {
    val theme = LocalSolisV2Theme.current
    val infinite = rememberInfiniteTransition(label = "shimmerSkeleton")
    val progress by infinite.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerProgress"
    )

    val brush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.035f),
            Color.White.copy(alpha = 0.105f),
            Color.White.copy(alpha = 0.035f)
        ),
        start = Offset(progress * 600f - 220f, 0f),
        end = Offset(progress * 600f + 220f, 360f)
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
    )
}

@Composable
fun CinemaShimmerPosterGrid(
    columns: Int,
    rows: Int = 3,
    modifier: Modifier = Modifier
) {
    val cols = columns.coerceIn(2, 4)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(cols) {
                    Column(modifier = Modifier.weight(1f)) {
                        CinemaShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                        )
                        Spacer(Modifier.height(7.dp))
                        CinemaShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .height(11.dp),
                            cornerRadius = 6.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SolisDynamicIslandLoader(
    visible: Boolean,
    text: String = "正在解析高清片源...",
    modifier: Modifier = Modifier
) {
    val theme = LocalSolisV2Theme.current
    val infinite = rememberInfiniteTransition(label = "islandBar")
    val barShift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "barShift"
    )

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(220)),
        exit = slideOutVertically(tween(220)) { -it } + fadeOut(tween(180)),
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(theme.bgElevated.copy(alpha = 0.94f))
                .border(1.dp, theme.activeBorderBrush, RoundedCornerShape(999.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(theme.accentPrimary.copy(alpha = 0.45f + 0.55f * barShift))
                )
                Text(
                    text = text,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f + 0.35f * barShift)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(theme.activeBorderBrush)
                )
            }
        }
    }
}

@Composable
fun SolisCinemaLaunchOverlay(
    theme: SolisV2VisualTheme,
    onFinished: () -> Unit = {}
) {
    var visible by remember { mutableStateOf(true) }
    var flareExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        flareExpanded = true
        delay(560L)
        visible = false
        delay(260L)
        onFinished()
    }

    val flareScale by animateFloatAsState(
        targetValue = if (flareExpanded) 1.15f else 0.72f,
        animationSpec = tween(520, easing = FastOutSlowInEasing),
        label = "launchFlare"
    )

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(260, easing = FastOutSlowInEasing)) + scaleOut(tween(260), targetScale = 1.05f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(theme.bgBase),
            contentAlignment = Alignment.Center
        ) {
            // 电影级柔和光晕幕布（借鉴 Apple TV+ / Infuse 极简开屏）
            Box(
                modifier = Modifier
                    .size(260.dp)
                    .graphicsLayer {
                        scaleX = flareScale
                        scaleY = flareScale
                    }
                    .background(
                        Brush.radialGradient(
                            listOf(
                                theme.accentPrimary.copy(alpha = 0.28f),
                                theme.accentSecondary.copy(alpha = 0.12f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "SOLISREEL",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = 8.sp
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(2.dp)
                        .clip(CircleShape)
                        .background(theme.activeBorderBrush)
                )
            }
        }
    }
}    

data class SolisPosterEntranceStyle(val id: String, val label: String) {
    companion object {
        val STAR_RING = SolisPosterEntranceStyle("star_ring", "星环汇聚")
        val CARD_DROP = SolisPosterEntranceStyle("card_drop", "落卡展开")
val WAVE_FLIP = SolisPosterEntranceStyle("wave_flip", "波浪翻牌")
val FAN_SPREAD = SolisPosterEntranceStyle("fan_spread", "扇形展开")
val DUAL_SLIDE = SolisPosterEntranceStyle("dual_slide", "两侧滑入")
val NONE = SolisPosterEntranceStyle("none", "关闭")
val entries = listOf(STAR_RING, CARD_DROP, WAVE_FLIP, FAN_SPREAD, DUAL_SLIDE, NONE)
    }
}

object SolisEntrancePrefs {
private const val PREF_NAME = "solis_v2_entrance_prefs"
private const val KEY_STYLE = "style"
private const val KEY_DURATION_MS = "duration_ms"

var version by mutableStateOf(0)
private set

fun getStyle(context: Context): SolisPosterEntranceStyle {
val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
return fromId(sp.getString(KEY_STYLE, SolisPosterEntranceStyle.STAR_RING.id))
}

fun fromId(id: String?): SolisPosterEntranceStyle {
return when (id) {
"star_ring" -> SolisPosterEntranceStyle.STAR_RING
"card_drop" -> SolisPosterEntranceStyle.CARD_DROP
"wave_flip" -> SolisPosterEntranceStyle.WAVE_FLIP
"fan_spread" -> SolisPosterEntranceStyle.FAN_SPREAD
"dual_slide" -> SolisPosterEntranceStyle.DUAL_SLIDE
"none" -> SolisPosterEntranceStyle.NONE
else -> SolisPosterEntranceStyle.STAR_RING
}
}

fun setStyle(context: Context, style: SolisPosterEntranceStyle) {
context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
.edit()
.putString(KEY_STYLE, style.id)
.apply()
version += 1
}

fun getDurationMs(context: Context): Int {
val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
return sp.getInt(KEY_DURATION_MS, 600).coerceIn(300, 1000)
}

fun setDurationMs(context: Context, durationMs: Int) {
context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
.edit()
.putInt(KEY_DURATION_MS, durationMs.coerceIn(300, 1000))
.apply()
version += 1
}
}

fun Modifier.solisPosterEntrance(
index: Int,
columns: Int = 3,
triggerKey: Any = Unit,
overrideStyle: SolisPosterEntranceStyle? = null,
overrideDurationMs: Int? = null
): Modifier = composed {
val context = LocalContext.current
val ver = SolisEntrancePrefs.version
val style = overrideStyle ?: remember(ver) { SolisEntrancePrefs.getStyle(context) }
val durationMs = (overrideDurationMs ?: remember(ver) { SolisEntrancePrefs.getDurationMs(context) }).coerceIn(300, 1000)

if (style == SolisPosterEntranceStyle.NONE) {
return@composed this
}

val progress = remember(triggerKey, style, durationMs, index) { Animatable(0f) }
LaunchedEffect(triggerKey, style, durationMs, index) {
progress.snapTo(0f)
val staggerMs = index.coerceAtMost(14) * 28L
if (staggerMs > 0L) delay(staggerMs)
progress.animateTo(
targetValue = 1f,
animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
)
}

val p = progress.value
val inv = 1f - p
val safeCols = columns.coerceAtLeast(1)
val col = index % safeCols

this.graphicsLayer {
when (style) {
SolisPosterEntranceStyle.STAR_RING -> {
val angleRad = Math.toRadians(((index % 12) * 30f).toDouble())
val radius = 170f * inv
translationX = (cos(angleRad) * radius).toFloat()
translationY = (sin(angleRad) * radius).toFloat()
val s = 0.28f + 0.72f * p
scaleX = s
scaleY = s
rotationZ = -40f * inv
alpha = (p * 1.15f).coerceIn(0f, 1f)
}
SolisPosterEntranceStyle.CARD_DROP -> {
translationY = -110f * inv
rotationX = 32f * inv
val s = 0.86f + 0.14f * p
scaleX = s
scaleY = s
cameraDistance = 12f * density
alpha = p.coerceIn(0f, 1f)
}
SolisPosterEntranceStyle.WAVE_FLIP -> {
rotationY = 76f * inv
cameraDistance = 14f * density
val s = 0.9f + 0.1f * p
scaleX = s
scaleY = s
alpha = (p * 1.1f).coerceIn(0f, 1f)
}
SolisPosterEntranceStyle.FAN_SPREAD -> {
val ratio = if (safeCols <= 1) 0f else (col.toFloat() / (safeCols - 1).toFloat()) * 2f - 1f
rotationZ = ratio * 22f * inv
translationX = -ratio * 48f * inv
translationY = 120f * inv
val s = 0.84f + 0.16f * p
scaleX = s
scaleY = s
alpha = p.coerceIn(0f, 1f)
}
SolisPosterEntranceStyle.DUAL_SLIDE -> {
val isLeft = col < (safeCols + 1) / 2
translationX = (if (isLeft) -150f else 150f) * inv
val s = 0.92f + 0.08f * p
scaleX = s
scaleY = s
alpha = p.coerceIn(0f, 1f)
}
SolisPosterEntranceStyle.NONE -> Unit
else -> Unit
}
}
}

@Composable
fun SolisVideoLaunchOverlay(
title: String,
subtitle: String = "正在缓冲高清流...",
modifier: Modifier = Modifier
) {
val infiniteTransition = rememberInfiniteTransition(label = "video_launch_overlay")
val outerRotation by infiniteTransition.animateFloat(
initialValue = 0f,
targetValue = 360f,
animationSpec = infiniteRepeatable(
animation = tween(durationMillis = 1800, easing = LinearEasing),
repeatMode = RepeatMode.Restart
),
label = "outer_ring_rotation"
)
val innerRotation by infiniteTransition.animateFloat(
initialValue = 360f,
targetValue = 0f,
animationSpec = infiniteRepeatable(
animation = tween(durationMillis = 1300, easing = LinearEasing),
repeatMode = RepeatMode.Restart
),
label = "inner_ring_rotation"
)
val pulseScale by infiniteTransition.animateFloat(
initialValue = 0.78f,
targetValue = 1.24f,
animationSpec = infiniteRepeatable(
animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
repeatMode = RepeatMode.Reverse
),
label = "core_pulse_scale"
)

Box(
modifier = modifier
.fillMaxSize()
.background(Color(0xD605070F)),
contentAlignment = Alignment.Center
) {
Column(
horizontalAlignment = Alignment.CenterHorizontally,
verticalArrangement = Arrangement.spacedBy(16.dp),
modifier = Modifier.padding(horizontal = 32.dp)
) {
Box(
modifier = Modifier.size(92.dp),
contentAlignment = Alignment.Center
) {
Canvas(
modifier = Modifier
.fillMaxSize()
.graphicsLayer { rotationZ = outerRotation }
) {
val strokePx = 3.5.dp.toPx()
val inset = strokePx / 2f
drawArc(
brush = Brush.sweepGradient(
listOf(
Color(0x0022D3EE),
Color(0xFF22D3EE),
Color(0xFF8B5CF6),
Color(0x008B5CF6)
)
),
startAngle = 0f,
sweepAngle = 250f,
useCenter = false,
topLeft = Offset(inset, inset),
size = Size(size.width - strokePx, size.height - strokePx),
style = Stroke(width = strokePx, cap = StrokeCap.Round)
)
}

Canvas(
modifier = Modifier
.size(64.dp)
.graphicsLayer { rotationZ = innerRotation }
) {
val strokePx = 2.5.dp.toPx()
val inset = strokePx / 2f
drawArc(
brush = Brush.sweepGradient(
listOf(
Color(0x00A855F7),
Color(0xFFA855F7),
Color(0xFF38BDF8),
Color(0x0038BDF8)
)
),
startAngle = 45f,
sweepAngle = 210f,
useCenter = false,
topLeft = Offset(inset, inset),
size = Size(size.width - strokePx, size.height - strokePx),
style = Stroke(width = strokePx, cap = StrokeCap.Round)
)
}

Box(
modifier = Modifier
.size(16.dp)
.graphicsLayer {
scaleX = pulseScale
scaleY = pulseScale
}
.clip(CircleShape)
.background(
Brush.radialGradient(
listOf(
Color(0xFFFFFFFF),
Color(0xFF38BDF8),
Color(0x008B5CF6)
)
)
)
)
}

if (title.isNotBlank()) {
Text(
text = title,
color = Color.White,
fontSize = 18.sp,
fontWeight = FontWeight.SemiBold
)
}
Text(
text = subtitle.ifBlank { "正在缓冲高清流..." },
color = Color(0xCC94A3B8),
fontSize = 13.sp,
fontWeight = FontWeight.Medium
)
}
}
}

private data class SolisMediaBadgeSpec(
val text: String,
val borderColor: Color,
val textColor: Color,
val rainbowBar: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SolisPlayerMediaBadges(
width: Int,
height: Int,
videoMime: String?,
videoCodecs: String?,
frameRate: Float,
audioMime: String?,
channelCount: Int,
isHdr: Boolean,
isDolbyVision: Boolean,
bitDepth: Int,
titleHint: String,
modifier: Modifier = Modifier
) {
val hint = titleHint.uppercase()
val vMime = (videoMime ?: "").uppercase()
val vCodec = (videoCodecs ?: "").uppercase()
val aMime = (audioMime ?: "").uppercase()

val badges = remember(width, height, vMime, vCodec, frameRate, aMime, channelCount, isHdr, isDolbyVision, bitDepth, hint) {
buildList {
val resolutionLabel = when {
width >= 3800 || height >= 2000 || hint.contains("4K") || hint.contains("2160P") || hint.contains("UHD") -> "4K UHD"
width >= 1900 || height >= 1000 || hint.contains("1080P") -> "1080p FULL HD"
width >= 1200 || height >= 700 || hint.contains("720P") -> "720p HD"
else -> null
}
if (resolutionLabel != null) {
add(SolisMediaBadgeSpec(resolutionLabel, Color(0xFF38BDF8), Color(0xFFE0F2FE)))
}

val dvHit = isDolbyVision || vMime.contains("DOLBY-VISION") || vCodec.contains("DVHE") || vCodec.contains("DVH1") || hint.contains("DOLBY VISION") || hint.contains("DOVI") || Regex("\\bDV\\b").containsMatchIn(hint)
val hdrHit = isHdr || hint.contains("HDR10") || hint.contains("HDR")
when {
dvHit -> add(SolisMediaBadgeSpec("DOLBY VISION", Color(0xFFA855F7), Color(0xFFF3E8FF)))
hdrHit -> add(SolisMediaBadgeSpec("HDR10", Color(0xFFF59E0B), Color(0xFFFEF3C7)))
else -> add(SolisMediaBadgeSpec("SDR", Color(0xFF64748B), Color(0xFFCBD5E1)))
}

val videoCodecLabel = when {
vMime.contains("HEVC") || vCodec.contains("HVC") || vCodec.contains("HEV") || hint.contains("HEVC") || hint.contains("H265") || hint.contains("H.265") || hint.contains("X265") -> "HEVC H.265"
vMime.contains("AVC") || vCodec.contains("AVC") || hint.contains("H264") || hint.contains("H.264") || hint.contains("X264") -> "AVC H.264"
vMime.contains("AV01") || vCodec.contains("AV01") || hint.contains("AV1") -> "AV1"
vMime.contains("VP9") || vCodec.contains("VP09") || hint.contains("VP9") -> "VP9"
else -> null
}
if (videoCodecLabel != null) {
add(SolisMediaBadgeSpec(videoCodecLabel, Color(0xFF22D3EE), Color(0xFFCFFAFE)))
}

val audioCodecLabel = when {
hint.contains("ATMOS") || aMime.contains("JOC") -> "DOLBY ATMOS"
aMime.contains("EAC3") || aMime.contains("EC-3") || hint.contains("DDP") || hint.contains("EAC3") -> "DOLBY DIGITAL PLUS"
aMime.contains("DTS") || hint.contains("DTS") -> "DTS"
aMime.contains("FLAC") || hint.contains("FLAC") -> "FLAC"
aMime.contains("AAC") || aMime.contains("MP4A") || hint.contains("AAC") -> "AAC"
else -> null
}
if (audioCodecLabel != null) {
add(SolisMediaBadgeSpec(audioCodecLabel, Color(0xFF818CF8), Color(0xFFE0E7FF)))
}

val bitDepthLabel = when {
bitDepth >= 10 || hint.contains("10BIT") || hint.contains("10-BIT") || hint.contains("10 BIT") -> "10 BIT"
bitDepth in 1..9 || hint.contains("8BIT") || hint.contains("8-BIT") -> "8 BIT"
else -> null
}
if (bitDepthLabel != null) {
add(SolisMediaBadgeSpec(bitDepthLabel, Color(0xFF34D399), Color(0xFFD1FAE5), rainbowBar = true))
}

val fpsLabel = when {
frameRate >= 55f || hint.contains("60FPS") || hint.contains("60 FPS") -> "60 FPS"
frameRate >= 29f || hint.contains("30FPS") || hint.contains("30 FPS") -> "30 FPS"
frameRate >= 24.5f || hint.contains("25FPS") || hint.contains("25 FPS") -> "25 FPS"
frameRate > 0f || hint.contains("24FPS") || hint.contains("24 FPS") -> "24 FPS"
else -> null
}
if (fpsLabel != null) {
add(SolisMediaBadgeSpec(fpsLabel, Color(0xFFF472B6), Color(0xFFFCE7F3)))
}

val channelLabel = when {
channelCount >= 8 -> "7.1 CH"
channelCount >= 6 -> "5.1 CH"
channelCount >= 2 -> "2.0 CH"
else -> null
}
if (channelLabel != null) {
add(SolisMediaBadgeSpec(channelLabel, Color(0xFF94A3B8), Color(0xFFE2E8F0)))
}
}
}

FlowRow(
modifier = modifier,
horizontalArrangement = Arrangement.spacedBy(6.dp),
verticalArrangement = Arrangement.spacedBy(6.dp)
) {
badges.forEach { badge ->
Column(
modifier = Modifier
.clip(RoundedCornerShape(6.dp))
.background(Color(0x990A0F1C))
.border(0.75.dp, badge.borderColor.copy(alpha = 0.65f), RoundedCornerShape(6.dp)),
horizontalAlignment = Alignment.CenterHorizontally
) {
Text(
text = badge.text,
color = badge.textColor,
fontSize = 10.sp,
fontWeight = FontWeight.Bold,
letterSpacing = 0.6.sp,
modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
)
if (badge.rainbowBar) {
Box(
modifier = Modifier
.fillMaxWidth()
.height(2.dp)
.background(
Brush.horizontalGradient(
listOf(
Color(0xFFEF4444),
Color(0xFFF59E0B),
Color(0xFF10B981),
Color(0xFF3B82F6)
)
)
)
)
}
}
}
}
}
