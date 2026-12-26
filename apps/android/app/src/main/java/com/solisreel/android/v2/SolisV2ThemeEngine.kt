package com.solisreel.android.v2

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
            animation = tween(1350, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerProgress"
    )

    val brush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.045f),
            theme.accentPrimary.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.045f)
        ),
        start = Offset(progress * 600f - 220f, 0f),
        end = Offset(progress * 600f + 220f, 360f)
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(brush)
            .border(0.6.dp, theme.borderColor.copy(alpha = 0.55f), RoundedCornerShape(cornerRadius))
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
