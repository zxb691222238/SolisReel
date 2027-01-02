package com.solisreel.android.v2

import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.TextStyle
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SolisBackdropEffect {
    AURORA_DUAL,
    DEEP_OCEAN,
    CYBER_GRID,
    NEBULA_PRISM,
    EMERALD_MIST,
    CINEMA_SPOTLIGHT,
    OLED_PURE,
    SUNLIGHT_MIST,
    SAKURA_PETALS,
    MINT_RIPPLE,
    WARM_PAPER_GRAIN
}

val SOLIS_V2_DARK_THEME_IDS = listOf(
    "obsidian",
    "abyss",
    "neon_cyber",
    "neon_violet",
    "crimson_noir",
    "amoled_void"
)

val SOLIS_V2_LIGHT_THEME_IDS = listOf(
    "porcelain_mist",
    "sakura_silk",
    "mint_breeze",
    "warm_paper"
)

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
    val effect: SolisBackdropEffect,
    val isLight: Boolean = false,
    val textPrimary: Color = if (isLight) Color(0xFF0F172A) else Color.White,
    val textSecondary: Color = if (isLight) Color(0xFF475569) else Color.White.copy(alpha = 0.72f),
    val textTertiary: Color = if (isLight) Color(0xFF64748B) else Color.White.copy(alpha = 0.50f),
    val dockBg: Color = if (isLight) Color(0xFFFCFDFF).copy(alpha = 0.92f) else bgElevated.copy(alpha = 0.90f),
    val dockBorder: Color = if (isLight) Color(0xFF0F172A).copy(alpha = 0.12f) else borderColor,
    val dockIconInactive: Color = if (isLight) Color(0xFF475569) else Color.White.copy(alpha = 0.65f),
    val layoutMode: String = "gallery",
    val layoutLabel: String = "画廊舒展",
    val surfaceTexture: String = "liquid_glass",
    val textureLabel: String = "液态玻璃",
    val pageTransition: String = "slide_fade",
    val transitionLabel: String = "流体滑移",
    val launchEffect: String = "aurora_rings",
    val launchLabel: String = "极光星环",
    val defaultEntranceId: String = "orbital",
    val heroHeightDp: Int = 416,
    val gridGapDp: Int = 10,
    val pressScale: Float = 0.95f
) {
    val activeBorderBrush: Brush
        get() = Brush.linearGradient(listOf(activeBorderPrimary, activeBorderSecondary))

    val activeFillBrush: Brush
        get() = if (isLight) {
            Brush.horizontalGradient(
                listOf(accentPrimary.copy(alpha = 0.16f), accentSecondary.copy(alpha = 0.12f))
            )
        } else {
            Brush.horizontalGradient(
                listOf(accentPrimary.copy(alpha = 0.30f), accentSecondary.copy(alpha = 0.26f))
            )
        }

    val cardBrush: Brush
        get() = if (isLight) {
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.96f), accentPrimary.copy(alpha = 0.05f), cardBg)
            )
        } else {
            Brush.linearGradient(
                listOf(accentPrimary.copy(alpha = 0.09f), cardBg)
            )
        }

    val posterBorderBrush: Brush
        get() = when (surfaceTexture) {
            "neon_edge" -> Brush.linearGradient(
                listOf(accentPrimary.copy(alpha = 0.85f), accentSecondary.copy(alpha = 0.80f))
            )
            "editorial_frame" -> Brush.verticalGradient(
                listOf(activeBorderPrimary.copy(alpha = 0.55f), activeBorderSecondary.copy(alpha = 0.28f))
            )
            "porcelain" -> Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.92f), accentPrimary.copy(alpha = 0.26f))
            )
            "hairline_metal" -> Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.26f), Color(0xFF94A3B8).copy(alpha = 0.14f))
            )
            else -> Brush.linearGradient(
                listOf(
                    if (isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f),
                    accentPrimary.copy(alpha = if (isLight) 0.22f else 0.14f)
                )
            )
        }
}

fun resolveSolisV2VisualTheme(themeId: String): SolisV2VisualTheme = when (themeId) {
    "porcelain_mist" -> SolisV2VisualTheme(
        id = "porcelain_mist",
        name = "晨雾白瓷",
        styleTag = "柔光白瓷",
        bgBase = Color(0xFFF3F6FB),
        bgElevated = Color(0xFFFFFFFF),
        cardBg = Color(0xFFFCFDFF).copy(alpha = 0.94f),
        capsuleBg = Color(0xFFEAF0F8).copy(alpha = 0.92f),
        accentPrimary = Color(0xFF2563EB),
        accentSecondary = Color(0xFF0EA5E9),
        borderColor = Color(0xFF0F172A).copy(alpha = 0.10f),
        activeBorderPrimary = Color(0xFF2563EB),
        activeBorderSecondary = Color(0xFF38BDF8),
        borderWidth = 0.85.dp,
        activeBorderWidth = 1.25.dp,
        cardRadius = 18.dp,
        heroRadius = 24.dp,
        capsuleRadius = 999.dp,
        effect = SolisBackdropEffect.SUNLIGHT_MIST,
        isLight = true,
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF334155),
        textTertiary = Color(0xFF64748B),
        dockBg = Color(0xFFFCFDFF).copy(alpha = 0.94f),
        dockBorder = Color(0xFF0F172A).copy(alpha = 0.12f),
        dockIconInactive = Color(0xFF475569),
        layoutMode = "gallery",
        layoutLabel = "画廊舒展",
        surfaceTexture = "porcelain",
        textureLabel = "晨雾白瓷",
        pageTransition = "scale_bloom",
        transitionLabel = "晨雾绽放",
        launchEffect = "sunlight_bloom",
        launchLabel = "日光绽放",
        defaultEntranceId = "cascade",
        heroHeightDp = 420,
        gridGapDp = 12,
        pressScale = 0.96f
    )

    "sakura_silk" -> SolisV2VisualTheme(
        id = "sakura_silk",
        name = "樱云绯雪",
        styleTag = "绯樱轻纱",
        bgBase = Color(0xFFFDF4F7),
        bgElevated = Color(0xFFFFFAFC),
        cardBg = Color(0xFFFFF8FA).copy(alpha = 0.94f),
        capsuleBg = Color(0xFFFBE9F0).copy(alpha = 0.92f),
        accentPrimary = Color(0xFFE11D48),
        accentSecondary = Color(0xFFEC4899),
        borderColor = Color(0xFF9F1239).copy(alpha = 0.12f),
        activeBorderPrimary = Color(0xFFE11D48),
        activeBorderSecondary = Color(0xFFF472B6),
        borderWidth = 0.85.dp,
        activeBorderWidth = 1.25.dp,
        cardRadius = 20.dp,
        heroRadius = 26.dp,
        capsuleRadius = 999.dp,
        effect = SolisBackdropEffect.SAKURA_PETALS,
        isLight = true,
        textPrimary = Color(0xFF2B1220),
        textSecondary = Color(0xFF6B2D47),
        textTertiary = Color(0xFF9B5A73),
        dockBg = Color(0xFFFFF9FB).copy(alpha = 0.94f),
        dockBorder = Color(0xFF9F1239).copy(alpha = 0.12f),
        dockIconInactive = Color(0xFF7A3B54),
        layoutMode = "gallery",
        layoutLabel = "画廊舒展",
        surfaceTexture = "porcelain",
        textureLabel = "樱云绸面",
        pageTransition = "editorial_dissolve",
        transitionLabel = "落樱溶映",
        launchEffect = "sakura_vortex",
        launchLabel = "樱瓣旋涡",
        defaultEntranceId = "fan",
        heroHeightDp = 424,
        gridGapDp = 11,
        pressScale = 0.95f
    )

    "mint_breeze" -> SolisV2VisualTheme(
        id = "mint_breeze",
        name = "晴空薄荷",
        styleTag = "清透水波",
        bgBase = Color(0xFFEFFAF7),
        bgElevated = Color(0xFFF7FEFC),
        cardBg = Color(0xFFF8FFFD).copy(alpha = 0.94f),
        capsuleBg = Color(0xFFDFF4EE).copy(alpha = 0.92f),
        accentPrimary = Color(0xFF0D9488),
        accentSecondary = Color(0xFF06B6D4),
        borderColor = Color(0xFF0F766E).copy(alpha = 0.12f),
        activeBorderPrimary = Color(0xFF0D9488),
        activeBorderSecondary = Color(0xFF22D3EE),
        borderWidth = 0.85.dp,
        activeBorderWidth = 1.25.dp,
        cardRadius = 18.dp,
        heroRadius = 24.dp,
        capsuleRadius = 999.dp,
        effect = SolisBackdropEffect.MINT_RIPPLE,
        isLight = true,
        textPrimary = Color(0xFF0C2623),
        textSecondary = Color(0xFF1F544E),
        textTertiary = Color(0xFF4F7D77),
        dockBg = Color(0xFFF7FEFC).copy(alpha = 0.94f),
        dockBorder = Color(0xFF0F766E).copy(alpha = 0.12f),
        dockIconInactive = Color(0xFF2C6660),
        layoutMode = "gallery",
        layoutLabel = "清透舒展",
        surfaceTexture = "liquid_glass",
        textureLabel = "薄荷琉璃",
        pageTransition = "slide_fade",
        transitionLabel = "流体滑移",
        launchEffect = "sonar_pulse",
        launchLabel = "清波声呐",
        defaultEntranceId = "wave",
        heroHeightDp = 416,
        gridGapDp = 10,
        pressScale = 0.96f
    )

    "warm_paper" -> SolisV2VisualTheme(
        id = "warm_paper",
        name = "暖阳纸墨",
        styleTag = "复古书刊",
        bgBase = Color(0xFFF6F1E7),
        bgElevated = Color(0xFFFCF9F2),
        cardBg = Color(0xFFFBF7EE).copy(alpha = 0.96f),
        capsuleBg = Color(0xFFECE4D3).copy(alpha = 0.94f),
        accentPrimary = Color(0xFFB45309),
        accentSecondary = Color(0xFFD97706),
        borderColor = Color(0xFF451A03).copy(alpha = 0.14f),
        activeBorderPrimary = Color(0xFFB45309),
        activeBorderSecondary = Color(0xFFD97706),
        borderWidth = 0.9.dp,
        activeBorderWidth = 1.3.dp,
        cardRadius = 8.dp,
        heroRadius = 12.dp,
        capsuleRadius = 10.dp,
        effect = SolisBackdropEffect.WARM_PAPER_GRAIN,
        isLight = true,
        textPrimary = Color(0xFF1F160E),
        textSecondary = Color(0xFF574433),
        textTertiary = Color(0xFF816B57),
        dockBg = Color(0xFFFAF5EA).copy(alpha = 0.95f),
        dockBorder = Color(0xFF451A03).copy(alpha = 0.14f),
        dockIconInactive = Color(0xFF6B5340),
        layoutMode = "cinema",
        layoutLabel = "杂志画幅",
        surfaceTexture = "editorial_frame",
        textureLabel = "纸墨画框",
        pageTransition = "editorial_dissolve",
        transitionLabel = "纸页溶映",
        launchEffect = "film_clapper",
        launchLabel = "胶片打板",
        defaultEntranceId = "slide",
        heroHeightDp = 408,
        gridGapDp = 11,
        pressScale = 0.97f
    )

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
        effect = SolisBackdropEffect.DEEP_OCEAN,
        layoutMode = "gallery",
        layoutLabel = "深海舒展",
        surfaceTexture = "liquid_glass",
        textureLabel = "水波琉璃",
        pageTransition = "slide_fade",
        transitionLabel = "潮汐滑移",
        launchEffect = "sonar_pulse",
        launchLabel = "深海声呐",
        defaultEntranceId = "wave",
        heroHeightDp = 420,
        gridGapDp = 11,
        pressScale = 0.95f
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
        effect = SolisBackdropEffect.CYBER_GRID,
        layoutMode = "compact",
        layoutLabel = "紧凑矩阵",
        surfaceTexture = "neon_edge",
        textureLabel = "霓虹切边",
        pageTransition = "cyber_snap",
        transitionLabel = "赛博瞬切",
        launchEffect = "cyber_radar",
        launchLabel = "赛博雷达",
        defaultEntranceId = "slide",
        heroHeightDp = 392,
        gridGapDp = 8,
        pressScale = 0.93f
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
        effect = SolisBackdropEffect.NEBULA_PRISM,
        layoutMode = "gallery",
        layoutLabel = "星云舒展",
        surfaceTexture = "liquid_glass",
        textureLabel = "星云棱镜",
        pageTransition = "scale_bloom",
        transitionLabel = "星云绽放",
        launchEffect = "aurora_rings",
        launchLabel = "极光星环",
        defaultEntranceId = "fan",
        heroHeightDp = 428,
        gridGapDp = 12,
        pressScale = 0.95f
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
        effect = SolisBackdropEffect.EMERALD_MIST,
        layoutMode = "gallery",
        layoutLabel = "秘境画廊",
        surfaceTexture = "editorial_frame",
        textureLabel = "鎏金细框",
        pageTransition = "editorial_dissolve",
        transitionLabel = "翡翠溶映",
        launchEffect = "aurora_rings",
        launchLabel = "极光星环",
        defaultEntranceId = "cascade",
        heroHeightDp = 414,
        gridGapDp = 10,
        pressScale = 0.95f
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
        effect = SolisBackdropEffect.CINEMA_SPOTLIGHT,
        layoutMode = "cinema",
        layoutLabel = "影院宽幕",
        surfaceTexture = "editorial_frame",
        textureLabel = "影院画框",
        pageTransition = "editorial_dissolve",
        transitionLabel = "幕布溶映",
        launchEffect = "imax_spotlight",
        launchLabel = "IMAX聚光",
        defaultEntranceId = "cascade",
        heroHeightDp = 432,
        gridGapDp = 9,
        pressScale = 0.94f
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
        effect = SolisBackdropEffect.OLED_PURE,
        layoutMode = "compact",
        layoutLabel = "极简紧凑",
        surfaceTexture = "hairline_metal",
        textureLabel = "拉丝微边",
        pageTransition = "cyber_snap",
        transitionLabel = "极速直切",
        launchEffect = "minimal_dot",
        launchLabel = "极简光点",
        defaultEntranceId = "none",
        heroHeightDp = 396,
        gridGapDp = 8,
        pressScale = 0.96f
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
        effect = SolisBackdropEffect.AURORA_DUAL,
        layoutMode = "gallery",
        layoutLabel = "画廊舒展",
        surfaceTexture = "liquid_glass",
        textureLabel = "液态玻璃",
        pageTransition = "slide_fade",
        transitionLabel = "流体滑移",
        launchEffect = "aurora_rings",
        launchLabel = "极光星环",
        defaultEntranceId = "orbital",
        heroHeightDp = 416,
        gridGapDp = 10,
        pressScale = 0.95f
    )
}

fun upgradePosterUrl(rawUrl: String, isHero: Boolean = false): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return trimmed
    val atIdx = trimmed.indexOf('@')
    var base = if (atIdx >= 0) trimmed.substring(0, atIdx) else trimmed
    val rawSuffix = if (atIdx >= 0) trimmed.substring(atIdx) else ""; val isHdrSuffix = Regex("^@(?:Referer|User-Agent|UA|Cookie|Headers|Origin)=", RegexOption.IGNORE_CASE).containsMatchIn(rawSuffix); val suffix = if (base.contains("hdslb.com", ignoreCase = true) && rawSuffix.isNotEmpty() && !isHdrSuffix) { val hm = Regex("@(?:Referer|User-Agent|UA|Cookie|Headers|Origin)=", RegexOption.IGNORE_CASE).find(rawSuffix); if (hm != null) rawSuffix.substring(hm.range.first) else rawSuffix.replace(Regex("""@\d+w.*$"""), "") } else rawSuffix
    if (base.startsWith("http://", ignoreCase = true) && listOf("doubanio.com", "image.tmdb.org", "gtimg.com", "qpic.cn", "ykimg.com", "meituan.net", "iqiyipic.com", "hdslb.com").any { base.contains(it, ignoreCase = true) }) {
        base = "https://" + base.substring(7)
    }
    if (base.contains("meituan.net", ignoreCase = true)) { base = base.replace("/w.h/", "/").replace("/960.1344/", "/").replace("/464.644/", "/"); if (!isHdrSuffix && Regex("^@\\d+w", RegexOption.IGNORE_CASE).containsMatchIn(suffix)) { val hm = Regex("@(?:Referer|User-Agent|UA|Cookie|Headers|Origin)=", RegexOption.IGNORE_CASE).find(suffix); return base + (if (hm != null) suffix.substring(hm.range.first) else "") } }; if (base.contains("iqiyipic.com", ignoreCase = true)) { base = if (isHero) base.replace(Regex("""_(180_236|220_300|260_360|300_400|480_640)(?=\.(jpg|jpeg|webp|png))""", RegexOption.IGNORE_CASE), "") else base.replace("_180_236.", "_480_640.").replace("_220_300.", "_480_640.").replace("_260_360.", "_480_640.").replace("_300_400.", "_480_640.") }
    if (base.contains("/t/p/", ignoreCase = true)) {
        val targetWidth = if (isHero) "original" else "w780"
        base = base.replace(Regex("/t/p/w(92|154|185|200|300|342|500|780|1280)/", RegexOption.IGNORE_CASE), "/t/p/$targetWidth/")
    } else if (base.contains("doubanio.com", ignoreCase = true) || base.contains("douban.com", ignoreCase = true)) {
        // 卡片使用兼容性 100% 的 m_ratio_poster（540px 已满足 TV 卡片 3x 清晰度，避免冷门片 l_ratio_poster 404）；大屏 Hero 使用 l_ratio_poster
        val qIdx = base.indexOf("?imageView2", ignoreCase = true); if (qIdx >= 0) { base = base.substring(0, qIdx) }; val targetRatio = "/l_ratio_poster/"
        val targetPhoto = "/view/photo/l/"
        base = base
            .replace("/s_ratio_poster/", targetRatio)
            .replace("/xs_ratio_poster/", targetRatio)
            .replace("/sqxs_ratio_poster/", targetRatio)
            .replace("/view/photo/sqxs/", targetPhoto)
            .replace("/view/photo/xs/", targetPhoto)
            .replace("/view/photo/s/", targetPhoto)
        run {
            base = base
                .replace("/m_ratio_poster/", "/l_ratio_poster/")
                .replace("/view/photo/m/", "/view/photo/l/").replace("/view/subject/s/", "/view/subject/l/").replace("/view/subject/m/", "/view/subject/l/")
        }
    }
    return base + suffix
}

fun buildHighResImageRequest(
    context: Context,
    rawUrl: String,
    isHero: Boolean = false,
    skipUrlUpgrade: Boolean = false
): coil.request.ImageRequest {
    val isTv = com.solisreel.android.tv.TvMode.isTv(context)
    val upgraded = if (skipUrlUpgrade) rawUrl.trim() else upgradePosterUrl(rawUrl, isHero = isHero)
    val cacheTag = when {
        isTv && isHero -> "${upgraded}#hd14_tv_1080_hero"
        isTv -> "${upgraded}#hd14_tv_card_360"
        isHero -> "${upgraded}#hd11_hero"
        else -> "${upgraded}#hd11_card"
    }
    val targetSize = when {
        // TV 1080p 原生帧缓冲 1:1 解码大屏（免除 4K 原图 33MB 软解爆显存），卡片按 360x540 解码（显存占用直降 7 倍，清晰度仍高于 270x405 实际显示尺寸）
        isTv && isHero -> coil.size.Size(1920, 1080)
        isTv -> coil.size.Size(360, 540)
        isHero -> coil.size.Size(1920, 1080)
        else -> coil.size.Size(720, 1080)
    }
    return com.solisreel.android.buildPosterRequest(context, upgraded)
        .newBuilder()
        .size(targetSize)
        .precision(coil.size.Precision.INEXACT)
        .allowRgb565(false)
        .allowHardware(isTv)
        .apply {
            if (!rawUrl.contains("@User-Agent=", ignoreCase = true) && !rawUrl.contains("@UA=", ignoreCase = true)) {
                setHeader("User-Agent", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36")
            }
            val lower = upgraded.lowercase()
            if (lower.contains("doubanio.com") || lower.contains("douban.com")) {
                setHeader("Referer", "https://movie.douban.com/")
            }
            if (isHero || isTv) crossfade(false) else crossfade(160)
        }
        .memoryCacheKey(cacheTag)
        .diskCacheKey(cacheTag)
        .build()
}

val LocalSolisV2Theme = staticCompositionLocalOf { resolveSolisV2VisualTheme("obsidian") }

@Composable
fun SolisV2DynamicBackdrop(
    theme: SolisV2VisualTheme,
    customBgPath: String = "",
    bgScrimAlpha: Float = 0.76f,
    modifier: Modifier = Modifier
) {
    val customBitmap = remember(customBgPath) {
        if (customBgPath.isNotBlank()) {
            runCatching {
                val file = File(customBgPath)
                if (file.exists() && file.isFile) {
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                } else null
            }.getOrNull()
        } else null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(theme.bgBase)
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.bgBase.copy(alpha = bgScrimAlpha.coerceIn(0.15f, 0.96f)))
            )
            return@Box
        }

        if (theme.effect == SolisBackdropEffect.OLED_PURE) return@Box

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
        val slowSpin by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "slowSpin"
        )

        val backdropCtx = androidx.compose.ui.platform.LocalContext.current
        val isTvBackdrop = remember(backdropCtx) { com.solisreel.android.tv.TvMode.isTv(backdropCtx) }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (theme.effect) {
                SolisBackdropEffect.CYBER_GRID -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentPrimary.copy(alpha = 0.29f), Color.Transparent),
                            center = Offset(w * (0.2f + drift * 0.15f), h * 0.12f),
                            radius = w * 0.85f
                        ),
                        radius = w * 0.85f,
                        center = Offset(w * (0.2f + drift * 0.15f), h * 0.12f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentSecondary.copy(alpha = 0.26f), Color.Transparent),
                            center = Offset(w * (0.85f - drift * 0.12f), h * 0.68f),
                            radius = w * 0.90f
                        ),
                        radius = w * 0.90f,
                        center = Offset(w * (0.85f - drift * 0.12f), h * 0.68f)
                    )
                    val step = 64f
                    var y = drift * step
                    if (!isTvBackdrop) {
                    while (y < h) {
                        drawLine(
                            color = theme.accentPrimary.copy(alpha = 0.065f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f
                        )
                        y += step
                    }
                    }
                }

                SolisBackdropEffect.CINEMA_SPOTLIGHT -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                theme.accentPrimary.copy(alpha = 0.32f),
                                theme.accentSecondary.copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.5f, h * 0.05f),
                            radius = w * 1.05f
                        ),
                        radius = w * 1.05f,
                        center = Offset(w * 0.5f, h * 0.05f)
                    )
                }

                SolisBackdropEffect.SUNLIGHT_MIST -> { drawLine(brush = Brush.linearGradient(colors = listOf(Color(0xFFFFFFFF).copy(alpha = 0.34f), theme.accentPrimary.copy(alpha = 0.26f), Color.Transparent)), start = Offset(w * 0.14f, 0f), end = Offset(w * 0.78f, h * 0.88f), strokeWidth = w * 0.28f);
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFFFFF).copy(alpha = 0.90f),
                                theme.accentPrimary.copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            center = Offset(w * (0.22f + drift * 0.18f), h * 0.08f),
                            radius = w * 0.95f
                        ),
                        radius = w * 0.95f,
                        center = Offset(w * (0.22f + drift * 0.18f), h * 0.08f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                theme.accentSecondary.copy(alpha = 0.32f),
                                Color.Transparent
                            ),
                            center = Offset(w * (0.86f - drift * 0.16f), h * 0.58f),
                            radius = w * 0.85f
                        ),
                        radius = w * 0.85f,
                        center = Offset(w * (0.86f - drift * 0.16f), h * 0.58f)
                    )
                }

                SolisBackdropEffect.SAKURA_PETALS -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentSecondary.copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(w * (0.20f + drift * 0.20f), h * 0.14f),
                            radius = w * 0.85f
                        ),
                        radius = w * 0.85f,
                        center = Offset(w * (0.20f + drift * 0.20f), h * 0.14f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentPrimary.copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(w * (0.82f - drift * 0.18f), h * 0.72f),
                            radius = w * 0.90f
                        ),
                        radius = w * 0.90f,
                        center = Offset(w * (0.82f - drift * 0.18f), h * 0.72f)
                    )
                    for (i in 0 until 16) {
                        val px = ((i * 0.13f + slowSpin * (0.25f + (i % 3) * 0.08f)) % 1.1f) * w
                        val py = ((i * 0.19f + slowSpin * (0.65f + (i % 4) * 0.12f)) % 1.1f) * h
                        val r = 6f + (i % 3) * 3f
                        drawOval(
                            color = Color(0xFFF472B6).copy(alpha = 0.32f + (i % 3) * 0.07f),
                            topLeft = Offset(px, py),
                            size = Size(r * 1.4f, r * 0.85f)
                        )
                    }
                }

                SolisBackdropEffect.MINT_RIPPLE -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentPrimary.copy(alpha = 0.26f), Color.Transparent),
                            center = Offset(w * 0.18f, h * (0.14f + drift * 0.08f)),
                            radius = w * 0.90f
                        ),
                        radius = w * 0.90f,
                        center = Offset(w * 0.18f, h * (0.14f + drift * 0.08f))
                    )
                    for (ring in 0 until 4) {
                        val phase = (slowSpin + ring * 0.25f) % 1f
                        drawCircle(
                            color = theme.accentSecondary.copy(alpha = (1f - phase) * 0.28f),
                            radius = w * (0.18f + phase * 0.72f),
                            center = Offset(w * 0.78f, h * 0.26f),
                            style = Stroke(width = 2.8f)
                        )
                    }
                }

                SolisBackdropEffect.WARM_PAPER_GRAIN -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentSecondary.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(w * (0.25f + drift * 0.10f), h * 0.10f),
                            radius = w * 0.95f
                        ),
                        radius = w * 0.95f,
                        center = Offset(w * (0.25f + drift * 0.10f), h * 0.10f)
                    )
                    if (!isTvBackdrop) {
                    var gy = 18f
                    while (gy < h) {
                        drawLine(
                            color = Color(0xFF78350F).copy(alpha = 0.025f),
                            start = Offset(0f, gy),
                            end = Offset(w, gy),
                            strokeWidth = 1f
                        )
                        gy += 26f
                    }
                    }
                }

                else -> {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentPrimary.copy(alpha = 0.25f), Color.Transparent),
                            center = Offset(w * (0.18f + drift * 0.22f), h * 0.10f),
                            radius = w * 0.92f
                        ),
                        radius = w * 0.92f,
                        center = Offset(w * (0.18f + drift * 0.22f), h * 0.10f)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(theme.accentSecondary.copy(alpha = 0.21f), Color.Transparent),
                            center = Offset(w * (0.86f - drift * 0.20f), h * 0.72f),
                            radius = w * 0.95f
                        ),
                        radius = w * 0.95f,
                        center = Offset(w * (0.86f - drift * 0.20f), h * 0.72f)
                    )
                }
            }
        }
        if (bgScrimAlpha <= 0.65f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to theme.accentPrimary.copy(alpha = if (theme.isLight) 0.16f else 0.24f),
                            0.55f to Color.Transparent,
                            1.0f to theme.accentSecondary.copy(alpha = if (theme.isLight) 0.14f else 0.20f)
                        )
                    )
            )
        } else if (bgScrimAlpha >= 0.82f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.bgBase.copy(alpha = if (theme.isLight) 0.52f else 0.68f))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(theme.bgBase.copy(alpha = if (theme.isLight) 0.16f else 0.24f))
            )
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

    val tint = if (theme.isLight) Color(0xFF0F172A) else Color.White
    val brush = Brush.linearGradient(
        colors = listOf(
            tint.copy(alpha = 0.035f),
            tint.copy(alpha = 0.105f),
            tint.copy(alpha = 0.035f)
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
                    color = theme.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .height(2.5.dp)
                    .clip(CircleShape)
                    .background(theme.textPrimary.copy(alpha = 0.12f))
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
                    color = theme.textPrimary,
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
            "star_ring", "orbital" -> SolisPosterEntranceStyle.STAR_RING
            "card_drop", "cascade" -> SolisPosterEntranceStyle.CARD_DROP
            "wave_flip", "wave" -> SolisPosterEntranceStyle.WAVE_FLIP
            "fan_spread", "fan" -> SolisPosterEntranceStyle.FAN_SPREAD
            "dual_slide", "slide" -> SolisPosterEntranceStyle.DUAL_SLIDE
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

object SolisHomeLayoutState {
    var version by mutableStateOf(0)
}

data class SolisLaunchEffectOption(val id: String, val label: String) {
    companion object {
        val FOLLOW_THEME = SolisLaunchEffectOption("follow_theme", "跟随主题")
        val AURORA_RINGS = SolisLaunchEffectOption("aurora_rings", "极光星环")
        val SUNLIGHT_BLOOM = SolisLaunchEffectOption("sunlight_bloom", "日光绽放")
        val SAKURA_VORTEX = SolisLaunchEffectOption("sakura_vortex", "樱瓣旋涡")
        val SONAR_PULSE = SolisLaunchEffectOption("sonar_pulse", "清波声呐")
        val FILM_CLAPPER = SolisLaunchEffectOption("film_clapper", "胶片场记")
        val CYBER_RADAR = SolisLaunchEffectOption("cyber_radar", "赛博雷达")
        val IMAX_SPOTLIGHT = SolisLaunchEffectOption("imax_spotlight", "IMAX聚光")
        val MINIMAL_DOT = SolisLaunchEffectOption("minimal_dot", "极简光点")
        val entries = listOf(
            FOLLOW_THEME, AURORA_RINGS, SUNLIGHT_BLOOM,
            SAKURA_VORTEX, SONAR_PULSE, FILM_CLAPPER,
            CYBER_RADAR, IMAX_SPOTLIGHT, MINIMAL_DOT
        )
    }
}

object SolisLaunchEffectPrefs {
    private const val PREF_NAME = "solis_v2_launch_effect_prefs"
    private const val KEY_EFFECT = "effect_id"

    var version by mutableStateOf(0)
        private set

    fun getEffectId(context: Context): String {
        val sp = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return sp.getString(KEY_EFFECT, SolisLaunchEffectOption.FOLLOW_THEME.id)
            ?: SolisLaunchEffectOption.FOLLOW_THEME.id
    }

    fun setEffectId(context: Context, effectId: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_EFFECT, effectId)
            .apply()
        version += 1
    }

    fun resolveEffectiveId(context: Context, theme: SolisV2VisualTheme): String {
        val saved = getEffectId(context)
        return if (saved == SolisLaunchEffectOption.FOLLOW_THEME.id || saved.isBlank()) {
            theme.launchEffect
        } else {
            saved
        }
    }

    fun resolveEffectiveLabel(context: Context, theme: SolisV2VisualTheme): String {
        val saved = getEffectId(context)
        if (saved == SolisLaunchEffectOption.FOLLOW_THEME.id || saved.isBlank()) {
            return theme.launchLabel
        }
        return SolisLaunchEffectOption.entries.firstOrNull { it.id == saved }?.label ?: theme.launchLabel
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

    val safeColsInit = columns.coerceAtLeast(1)
    val isBelowFold = index >= safeColsInit * 3
    val progress = remember(triggerKey, style, durationMs, index) { Animatable(if (isBelowFold) 0.22f else 0f) }
    LaunchedEffect(triggerKey, style, durationMs, index) {
        progress.snapTo(if (isBelowFold) 0.22f else 0f)
        val staggerMs = if (isBelowFold) (index % safeColsInit) * 20L else index.coerceAtMost(8) * 16L
        if (staggerMs > 0L) delay(staggerMs)
        val effectiveDur = if (isBelowFold) durationMs.coerceAtMost(280) else durationMs
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = effectiveDur, easing = FastOutSlowInEasing)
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
        }
    }
}

@Composable
fun SolisVideoLaunchOverlay(
    title: String,
    subtitle: String = "正在缓冲高清流...",
    modifier: Modifier = Modifier,
    theme: SolisV2VisualTheme = LocalSolisV2Theme.current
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
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_progress"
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

    val launchCtx = LocalContext.current
    val launchVer = SolisLaunchEffectPrefs.version
    val effectiveLaunchEffect = remember(launchVer, theme.launchEffect) {
        SolisLaunchEffectPrefs.resolveEffectiveId(launchCtx, theme)
    }
    val overlayBg = if (theme.isLight) theme.bgBase.copy(alpha = 0.90f) else Color(0xD605070F)
    val titleColor = if (theme.isLight) theme.textPrimary else Color.White
    val subtitleColor = if (theme.isLight) theme.textSecondary else Color(0xCC94A3B8)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(overlayBg),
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
                when (effectiveLaunchEffect) {
                    "sonar_pulse" -> {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            for (i in 0 until 3) {
                                val p = (pulse + i * 0.33f) % 1f
                                drawCircle(
                                    color = theme.accentPrimary.copy(alpha = (1f - p) * 0.85f),
                                    radius = size.minDimension * 0.48f * p,
                                    center = c,
                                    style = Stroke(width = 2.6.dp.toPx())
                                )
                            }
                            drawCircle(
                                color = theme.accentSecondary,
                                radius = 7.dp.toPx(),
                                center = c
                            )
                        }
                    }

                    "cyber_radar" -> {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = outerRotation }
                        ) {
                            val r = size.minDimension * 0.46f
                            val c = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(
                                color = theme.accentPrimary.copy(alpha = 0.35f),
                                radius = r,
                                center = c,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(
                                        Color.Transparent,
                                        theme.accentPrimary.copy(alpha = 0.72f),
                                        theme.accentSecondary.copy(alpha = 0.90f),
                                        Color.Transparent
                                    )
                                ),
                                startAngle = 0f,
                                sweepAngle = 110f,
                                useCenter = true,
                                topLeft = Offset(c.x - r, c.y - r),
                                size = Size(r * 2f, r * 2f)
                            )
                        }
                    }

                    "sakura_vortex" -> {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = outerRotation }
                        ) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val orbit = size.minDimension * 0.30f
                            for (i in 0 until 6) {
                                val rad = (i * 60.0) * PI / 180.0
                                val px = c.x + cos(rad).toFloat() * orbit
                                val py = c.y + sin(rad).toFloat() * orbit
                                drawCircle(
                                    color = if (i % 2 == 0) theme.accentPrimary.copy(alpha = 0.85f) else theme.accentSecondary.copy(alpha = 0.85f),
                                    radius = 6.dp.toPx(),
                                    center = Offset(px, py)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .graphicsLayer {
                                    scaleX = pulseScale
                                    scaleY = pulseScale
                                }
                                .clip(CircleShape)
                                .background(theme.accentPrimary)
                        )
                    }

                    "imax_spotlight" -> {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val spread = 0.25f + pulseScale * 0.14f
                            val leftBeam = Path().apply {
                                moveTo(w * 0.5f, h * 0.08f)
                                lineTo(w * (0.5f - spread), h * 0.92f)
                                lineTo(w * (0.5f + spread), h * 0.92f)
                                close()
                            }
                            drawPath(
                                path = leftBeam,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        theme.accentPrimary.copy(alpha = 0.75f),
                                        theme.accentSecondary.copy(alpha = 0.20f),
                                        Color.Transparent
                                    )
                                ),
                                style = Fill
                            )
                            drawRoundRect(
                                color = theme.accentSecondary,
                                topLeft = Offset(w * 0.18f, h * 0.34f),
                                size = Size(w * 0.64f, h * 0.36f),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }

                    "film_clapper" -> {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val left = w * 0.14f
                            val top = h * 0.30f
                            val rectW = w * 0.72f
                            val rectH = h * 0.48f
                            drawRoundRect(
                                color = theme.accentPrimary,
                                topLeft = Offset(left, top),
                                size = Size(rectW, rectH),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                style = Stroke(width = 2.5.dp.toPx())
                            )
                            val barY = top + rectH * 0.28f
                            drawLine(
                                color = theme.accentSecondary,
                                start = Offset(left, barY),
                                end = Offset(left + rectW, barY),
                                strokeWidth = 2.dp.toPx()
                            )
                            val dotX = left + rectW * (0.2f + 0.6f * pulse)
                            drawCircle(
                                color = theme.accentPrimary,
                                radius = 4.dp.toPx(),
                                center = Offset(dotX, top + rectH * 0.64f)
                            )
                        }
                    }

                    "sunlight_bloom" -> {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = outerRotation * 0.35f }
                        ) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        theme.accentPrimary.copy(alpha = 0.45f),
                                        theme.accentSecondary.copy(alpha = 0.18f),
                                        Color.Transparent
                                    )
                                ),
                                radius = size.minDimension * 0.48f * (0.85f + 0.15f * pulseScale),
                                center = c
                            )
                            drawCircle(
                                color = theme.accentPrimary,
                                radius = size.minDimension * 0.26f,
                                center = c,
                                style = Stroke(width = 2.4.dp.toPx())
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 9.dp.toPx() * pulseScale,
                                center = c
                            )
                        }
                    }

                    "minimal_dot" -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(3) { idx ->
                                val phase = ((pulse + idx * 0.22f) % 1f)
                                val scale = 0.65f + 0.65f * sin(phase * PI).toFloat()
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                            alpha = 0.4f + 0.6f * scale
                                        }
                                        .clip(CircleShape)
                                        .background(theme.accentPrimary)
                                )
                            }
                        }
                    }

                    else -> {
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
                                        theme.accentPrimary.copy(alpha = 0f),
                                        theme.accentPrimary,
                                        theme.accentSecondary,
                                        theme.accentSecondary.copy(alpha = 0f)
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
                                        theme.accentSecondary.copy(alpha = 0f),
                                        theme.accentSecondary,
                                        theme.accentPrimary,
                                        theme.accentPrimary.copy(alpha = 0f)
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
                                            Color.White,
                                            theme.accentPrimary,
                                            theme.accentSecondary.copy(alpha = 0f)
                                        )
                                    )
                                )
                        )
                    }
                }
            }

            if (title.isNotBlank()) {
                Text(
                    text = title,
                    color = titleColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = subtitle.ifBlank { "正在缓冲高清流..." },
                color = subtitleColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun DolbyDoubleDIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(width = 16.dp, height = 10.dp)) {
        val w = size.width
        val h = size.height
        val half = w / 2f - 0.8f
        val leftD = Path().apply {
            moveTo(0f, 0f)
            lineTo(half * 0.42f, 0f)
            cubicTo(half, 0f, half, h, half * 0.42f, h)
            lineTo(0f, h)
            close()
        }
        val rightD = Path().apply {
            moveTo(w, 0f)
            lineTo(w - half * 0.42f, 0f)
            cubicTo(w - half, 0f, w - half, h, w - half * 0.42f, h)
            lineTo(w, h)
            close()
        }
        drawPath(leftD, color = color, style = Fill)
        drawPath(rightD, color = color, style = Fill)
    }
}

@Composable
private fun CompactHardwareBadge(
    text: String,
    borderColor: Color,
    textColor: Color,
    bgColor: Color = Color(0xCC0B101B)
) {
    val brush = Brush.linearGradient(
        colors = listOf(
            borderColor.copy(alpha = 0.24f),
            bgColor.copy(alpha = 0.90f),
            borderColor.copy(alpha = 0.14f)
        )
    )
    Row(
        modifier = Modifier
            .height(23.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(brush)
            .border(
                width = 0.9.dp,
                brush = Brush.linearGradient(listOf(borderColor.copy(alpha = 0.92f), Color.White.copy(alpha = 0.35f), borderColor.copy(alpha = 0.65f))),
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(borderColor)
        )
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun DualSegmentGoldBadge(left: String, right: String) {
    Row(
        modifier = Modifier
            .height(23.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xEE181207), Color(0xEE2B1F0B))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(listOf(Color(0xFFFDE047), Color(0xFFF59E0B), Color(0xFFFEF08A))),
                shape = RoundedCornerShape(6.dp)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .background(
                    Brush.linearGradient(listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFD97706)))
                )
                .padding(horizontal = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = left,
                color = Color(0xFF1A1002),
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.4.sp,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = right,
                color = Color(0xFFFEF08A),
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DolbyBadge(label: String, accent: Color) {
    Row(
        modifier = Modifier
            .height(23.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.34f), Color(0xE60D0A1B), accent.copy(alpha = 0.22f))
                )
            )
            .border(
                width = 0.95.dp,
                brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.55f), accent.copy(alpha = 0.95f))),
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DolbyDoubleDIcon(color = Color.White)
        Text(
            text = label,
            color = Color.White,
            fontSize = 9.5.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun BitDepthBadge(text: String) {
    Column(
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .height(23.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xE60A101C))
            .border(0.9.dp, Color(0xFF34D399).copy(alpha = 0.78f), RoundedCornerShape(6.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = Color(0xFFD1FAE5),
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                maxLines = 1
            )
        }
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
                            Color(0xFF3B82F6),
                            Color(0xFF8B5CF6)
                        )
                    )
                )
        )
    }
}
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
    modifier: Modifier = Modifier,
    containerHint: String = ""
) {
    val hint = titleHint.uppercase()
    val cHint = "$containerHint $titleHint".uppercase()
    val vMime = (videoMime ?: "").uppercase()
    val vCodec = (videoCodecs ?: "").uppercase()
    val aMime = (audioMime ?: "").uppercase()

    val is4k = width >= 3800 || height >= 2000 || hint.contains("4K") || hint.contains("2160P") || hint.contains("UHD")
    val is1080p = !is4k && (width >= 1900 || height >= 1000 || hint.contains("1080P"))
    val is720p = !is4k && !is1080p && (width >= 1200 || height >= 700 || hint.contains("720P"))

    val dvHit = isDolbyVision || vMime.contains("DOLBY-VISION") || vCodec.contains("DVHE") || vCodec.contains("DVH1") || hint.contains("DOLBY VISION") || hint.contains("DOVI") || Regex("\\bDV\\b").containsMatchIn(hint)
    val hdrHit = isHdr || hint.contains("HDR10") || hint.contains("HDR")

    val videoCodecPair = when {
        vMime.contains("HEVC") || vCodec.contains("HVC") || vCodec.contains("HEV") || hint.contains("HEVC") || hint.contains("H265") || hint.contains("H.265") || hint.contains("X265") -> "HEVC" to "H.265"
        vMime.contains("AVC") || vCodec.contains("AVC") || hint.contains("H264") || hint.contains("H.264") || hint.contains("X264") -> "H.264" to "AVC"
        vMime.contains("AV01") || vCodec.contains("AV01") || hint.contains("AV1") -> "AV1" to "CODEC"
        vMime.contains("VP9") || vCodec.contains("VP09") || hint.contains("VP9") -> "VP9" to "CODEC"
        else -> null
    }

    val isAtmos = hint.contains("ATMOS") || aMime.contains("JOC")
    val audioCodecLabel = when {
        isAtmos -> null
        aMime.contains("EAC3") || aMime.contains("EC-3") || hint.contains("DDP") || hint.contains("EAC3") || hint.contains("DD+") -> "DD+"
        aMime.contains("DTS") || hint.contains("DTS") -> "DTS"
        aMime.contains("FLAC") || hint.contains("FLAC") -> "FLAC"
        aMime.contains("AAC") || aMime.contains("MP4A") || hint.contains("AAC") -> "AAC"
        else -> null
    }

    val bitDepthLabel = when {
        bitDepth >= 10 || hint.contains("10BIT") || hint.contains("10-BIT") || hint.contains("10 BIT") -> "10BIT"
        bitDepth in 1..9 || hint.contains("8BIT") || hint.contains("8-BIT") || hint.contains("8 BIT") -> "8BIT"
        else -> null
    }

    val fpsValue = when {
        frameRate >= 55f || hint.contains("60FPS") || hint.contains("60 FPS") -> "60"
        frameRate >= 29f || hint.contains("30FPS") || hint.contains("30 FPS") -> "30"
        frameRate >= 24.5f || hint.contains("25FPS") || hint.contains("25 FPS") -> "25"
        frameRate > 0f || hint.contains("24FPS") || hint.contains("24 FPS") -> "24"
        else -> null
    }

    val channelLabel = when {
        channelCount >= 8 -> "7.1"
        channelCount >= 6 -> "5.1"
        channelCount >= 2 -> "2.0"
        else -> null
    }

    val containerLabel = when {
        cHint.contains(".MKV") || Regex("\\bMKV\\b").containsMatchIn(cHint) || cHint.contains("MATROSKA") -> "MKV"
        cHint.contains(".MP4") || Regex("\\bMP4\\b").containsMatchIn(cHint) || cHint.contains("MPEG-4") -> "MP4"
        cHint.contains(".M3U8") || Regex("\\bM3U8\\b").containsMatchIn(cHint) || Regex("\\bHLS\\b").containsMatchIn(cHint) || cHint.contains("MPEGURL") -> "HLS"
        cHint.contains(".TS") || Regex("\\bTS\\b").containsMatchIn(cHint) || cHint.contains("MP2T") -> "TS"
        cHint.contains(".WEBM") || Regex("\\bWEBM\\b").containsMatchIn(cHint) -> "WEBM"
        cHint.contains(".FLV") || Regex("\\bFLV\\b").containsMatchIn(cHint) -> "FLV"
        cHint.contains(".MOV") || Regex("\\bMOV\\b").containsMatchIn(cHint) -> "MOV"
        else -> null
    }

    val primaryColor = Color.White.copy(alpha = 0.94f)
    val secondaryColor = Color.White.copy(alpha = 0.68f)
    val emblemShadow = Shadow(
        color = Color.Black.copy(alpha = 0.72f),
        offset = Offset(0f, 1.5f),
        blurRadius = 4f
    )

    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            is4k -> CinemaStackedBadge(
                top = "4K",
                bottom = "ULTRA HD",
                shadow = emblemShadow,
                topColor = Color.White,
                bottomColor = Color(0xFFF5B731),
                topFontSize = 14.5f,
                topFontWeight = FontWeight.Black,
                topLetterSpacing = 0.6f,
                bottomFontSize = 5.5f,
                bottomLetterSpacing = 0.9f
            )
            is1080p -> CinemaStackedBadge(
                top = "1080P",
                bottom = "FULL HD",
                shadow = emblemShadow,
                topColor = Color.White,
                bottomColor = Color(0xFF7DD3FC),
                topFontSize = 12.5f,
                topFontWeight = FontWeight.Black,
                bottomFontSize = 5.5f,
                bottomLetterSpacing = 0.8f
            )
            is720p -> CinemaStackedBadge(
                top = "720P",
                bottom = "HD",
                shadow = emblemShadow,
                topColor = Color.White,
                bottomColor = Color(0xFFCBD5E1),
                topFontSize = 12.5f
            )
        }

        when {
            dvHit -> CinemaDolbyBadge(
                label = "VISION",
                shadow = emblemShadow,
                accentColor = Color(0xFFFDE68A)
            )
            hdrHit -> CinemaDynamicRangeBadge(
                top = "HDR",
                bottom = if (bitDepthLabel == "10BIT") "HIGH DYNAMIC · 10BIT" else "HIGH DYNAMIC RANGE",
                topColor = Color(0xFFFBBF24),
                lineColor = Color(0xFFF59E0B),
                shadow = emblemShadow
            )
            else -> CinemaDynamicRangeBadge(
                top = "SDR",
                bottom = "STANDARD DYNAMIC RANGE",
                topColor = Color.White,
                lineColor = Color.White.copy(alpha = 0.78f),
                shadow = emblemShadow
            )
        }

        if (videoCodecPair != null) {
            CinemaCornerBracketBadge(
                top = videoCodecPair.first,
                bottom = videoCodecPair.second,
                shadow = emblemShadow
            )
        }

        if (isAtmos) {
            CinemaDolbyBadge(
                label = "ATMOS",
                shadow = emblemShadow,
                accentColor = Color.White
            )
        } else if (audioCodecLabel != null) {
            CinemaAudioWaveBadge(
                label = audioCodecLabel,
                shadow = emblemShadow
            )
        }

        if (channelLabel != null) {
            CinemaStackedBadge(
                top = channelLabel,
                bottom = "CH",
                shadow = emblemShadow,
                topColor = primaryColor,
                bottomColor = Color(0xFF94A3B8)
            )
        }

        if (fpsValue != null) {
            CinemaStackedBadge(
                top = fpsValue,
                bottom = "FPS",
                shadow = emblemShadow,
                topColor = primaryColor,
                bottomColor = Color(0xFF94A3B8)
            )
        }

        if (containerLabel != null) {
            CinemaContainerBadge(
                label = containerLabel,
                shadow = emblemShadow
            )
        }
    }
}

@Composable
private fun CinemaStackedBadge(
    top: String,
    bottom: String,
    shadow: Shadow,
    topColor: Color = Color.White.copy(alpha = 0.94f),
    bottomColor: Color = Color.White.copy(alpha = 0.68f),
    topFontSize: Float = 12f,
    topFontWeight: FontWeight = FontWeight.ExtraBold,
    topLetterSpacing: Float = -0.3f,
    bottomFontSize: Float = 5.5f,
    bottomLetterSpacing: Float = 0.8f
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Text(
            text = top,
            style = TextStyle(
                color = topColor,
                fontSize = topFontSize.sp,
                fontWeight = topFontWeight,
                letterSpacing = topLetterSpacing.sp,
                lineHeight = (topFontSize + 1f).sp,
                shadow = shadow
            ),
            maxLines = 1
        )
        Text(
            text = bottom,
            style = TextStyle(
                color = bottomColor,
                fontSize = bottomFontSize.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = bottomLetterSpacing.sp,
                lineHeight = (bottomFontSize + 1.5f).sp,
                shadow = shadow
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CinemaDolbyBadge(
    label: String,
    shadow: Shadow,
    accentColor: Color = Color.White.copy(alpha = 0.94f)
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(modifier = Modifier.size(width = 16.dp, height = 11.dp)) {
            val w = size.width
            val h = size.height
            val barW = w * 0.44f
            val r = h / 2f
            val shadowColor = Color.Black.copy(alpha = 0.55f)

            val leftPath = Path().apply {
                moveTo(0f, 0f)
                lineTo(barW - r * 0.55f, 0f)
                cubicTo(barW + 0.5f, 0f, barW + 0.5f, h, barW - r * 0.55f, h)
                lineTo(0f, h)
                close()
            }
            val rightPath = Path().apply {
                moveTo(w, 0f)
                lineTo(w - barW + r * 0.55f, 0f)
                cubicTo(w - barW - 0.5f, 0f, w - barW - 0.5f, h, w - barW + r * 0.55f, h)
                lineTo(w, h)
                close()
            }

            drawPath(path = leftPath, color = shadowColor, style = Fill)
            drawPath(path = rightPath, color = shadowColor, style = Fill)
            drawPath(path = leftPath, color = accentColor, style = Fill)
            drawPath(path = rightPath, color = accentColor, style = Fill)
        }
        Text(
            text = label,
            style = TextStyle(
                color = accentColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.0.sp,
                shadow = shadow
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CinemaDynamicRangeBadge(
    top: String,
    bottom: String,
    topColor: Color,
    lineColor: Color,
    shadow: Shadow
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = top,
            style = TextStyle(
                color = topColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Black,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                letterSpacing = 0.8.sp,
                lineHeight = 14.sp,
                shadow = shadow
            ),
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(1.dp)
                .background(lineColor)
        )
        Text(
            text = bottom,
            style = TextStyle(
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 4.2.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.35.sp,
                lineHeight = 5.sp,
                shadow = shadow
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CinemaCornerBracketBadge(
    top: String,
    bottom: String,
    shadow: Shadow,
    accentColor: Color = Color(0xFF38BDF8)
) {
    Box(
        modifier = Modifier
            .drawBehind {
                val sw = 1.4.dp.toPx()
                val arm = 4.2.dp.toPx()
                val w = size.width
                val h = size.height
                // 左上
                drawLine(accentColor, Offset(0f, 0f), Offset(arm, 0f), sw, StrokeCap.Square)
                drawLine(accentColor, Offset(0f, 0f), Offset(0f, arm), sw, StrokeCap.Square)
                // 右上
                drawLine(accentColor, Offset(w - arm, 0f), Offset(w, 0f), sw, StrokeCap.Square)
                drawLine(accentColor, Offset(w, 0f), Offset(w, arm), sw, StrokeCap.Square)
                // 左下
                drawLine(accentColor, Offset(0f, h), Offset(arm, h), sw, StrokeCap.Square)
                drawLine(accentColor, Offset(0f, h - arm), Offset(0f, h), sw, StrokeCap.Square)
                // 右下
                drawLine(accentColor, Offset(w - arm, h), Offset(w, h), sw, StrokeCap.Square)
                drawLine(accentColor, Offset(w, h - arm), Offset(w, h), sw, StrokeCap.Square)
            }
            .padding(horizontal = 5.5.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Text(
                text = top,
                style = TextStyle(
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.3.sp,
                    lineHeight = 11.sp,
                    shadow = shadow
                ),
                maxLines = 1
            )
            Text(
                text = bottom,
                style = TextStyle(
                    color = accentColor,
                    fontSize = 6.8.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    lineHeight = 7.5.sp,
                    shadow = shadow
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CinemaAudioWaveBadge(
    label: String,
    shadow: Shadow,
    waveColor: Color = Color(0xFF2DD4BF)
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(modifier = Modifier.size(width = 14.dp, height = 13.dp)) {
            val ratios = listOf(0.36f, 0.72f, 1.0f, 0.68f, 0.34f)
            val barW = 1.6.dp.toPx()
            val gap = (size.width - barW * ratios.size) / (ratios.size - 1).coerceAtLeast(1)
            val cy = size.height / 2f
            ratios.forEachIndexed { idx, r ->
                val x = idx * (barW + gap) + barW / 2f
                val halfH = (size.height * r) / 2f
                drawLine(
                    color = waveColor,
                    start = Offset(x, cy - halfH),
                    end = Offset(x, cy + halfH),
                    strokeWidth = barW,
                    cap = StrokeCap.Round
                )
            }
        }
        Text(
            text = label,
            style = TextStyle(
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.4.sp,
                shadow = shadow
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CinemaContainerBadge(
    label: String,
    shadow: Shadow
) {
    val subLabel = when (label.uppercase()) {
        "MKV" -> "MATROSKA"
        "MP4" -> "MPEG-4"
        "HLS" -> "M3U8"
        "TS" -> "MPEG-TS"
        else -> "MEDIA"
    }
    CinemaStackedBadge(
        top = label,
        bottom = subLabel,
        shadow = shadow,
        topColor = Color.White,
        bottomColor = Color(0xFF38BDF8),
        topFontSize = 11.5f,
        topFontWeight = FontWeight.Black,
        topLetterSpacing = 0.4f,
        bottomFontSize = 5.2f,
        bottomLetterSpacing = 0.7f
    )
}
data class SolisPlayerStatsSnapshot(
    val engineName: String = "ExoPlayer · Media3",
    val videoInfo: String = "-",
    val decoderInfo: String = "硬解",
    val audioInfo: String = "-",
    val networkSpeed: String = "0B/s",
    val bitrateLabel: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val droppedFrames: Int = 0,
    val renderedFrames: Int = 0
)

private fun formatSolisHudTime(ms: Long): String {
    val totalSec = ms.coerceAtLeast(0L) / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }
}

private fun sampleSolisNetworkEnv(context: Context): String {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            ?: return@runCatching "在线"
        val active = cm.activeNetwork ?: return@runCatching "离线"
        val caps = cm.getNetworkCapabilities(active) ?: return@runCatching "在线"
        val transport = when {
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "WiFi"
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "蜂窝网络"
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "以太网"
            else -> "在线"
        }
        val flags = mutableListOf<String>()
        if (caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
            flags.add("validated")
        }
        if (caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) {
            flags.add("unmetered")
        }
        if (flags.isEmpty()) transport else "$transport (${flags.joinToString(", ")})"
    }.getOrDefault("在线")
}

private fun sampleSolisScreenInfo(context: Context): String {
    return runCatching {
        val dm = context.resources.displayMetrics
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager
        val hz = if (android.os.Build.VERSION.SDK_INT >= 30) {
            runCatching { context.display?.refreshRate }.getOrNull()
        } else {
            @Suppress("DEPRECATION")
            wm?.defaultDisplay?.refreshRate
        } ?: 0f
        if (hz > 0f) {
            "${dm.widthPixels}x${dm.heightPixels} @ ${String.format(java.util.Locale.US, "%.0f", hz)}Hz"
        } else {
            "${dm.widthPixels}x${dm.heightPixels}"
        }
    }.getOrDefault("-")
}

@Composable
private fun SolisPlayerStatsRow(
    label: String,
    value: String,
    valueColor: Color = Color.White.copy(alpha = 0.94f)
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.5.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.56f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(56.dp),
            maxLines = 1
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SolisPlayerStatsHud(
    snapshot: SolisPlayerStatsSnapshot,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pssMb by remember { mutableStateOf(0L) }
    var heapUsedMb by remember { mutableStateOf(0L) }
    var heapMaxMb by remember { mutableStateOf(0L) }
    var networkEnv by remember { mutableStateOf("在线") }

    val deviceInfo = remember {
        "${android.os.Build.MODEL} / ${android.os.Build.DEVICE} / ${android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}"
    }
    val systemInfo = remember {
        "Android ${android.os.Build.VERSION.RELEASE} / SDK ${android.os.Build.VERSION.SDK_INT}"
    }
    val chipInfo = remember {
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            "${android.os.Build.SOC_MODEL} / ${android.os.Build.HARDWARE} / ${android.os.Build.BOARD}"
        } else {
            "${android.os.Build.HARDWARE} / ${android.os.Build.BOARD}"
        }
    }
    val screenInfo = remember { sampleSolisScreenInfo(context) }

    LaunchedEffect(Unit) {
        while (true) {
            pssMb = runCatching { android.os.Debug.getPss() / 1024L }.getOrDefault(0L)
            val rt = Runtime.getRuntime()
            heapUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
            heapMaxMb = rt.maxMemory() / (1024L * 1024L)
            networkEnv = sampleSolisNetworkEnv(context)
            delay(1000L)
        }
    }

    val totalFrames = snapshot.renderedFrames + snapshot.droppedFrames
    val dropRate = if (totalFrames > 0) snapshot.droppedFrames * 100f / totalFrames else 0f
    val dropRateLabel = String.format(java.util.Locale.US, "%.2f%%", dropRate)
    val bufferAheadSec = ((snapshot.bufferedMs - snapshot.positionMs).coerceAtLeast(0L)) / 1000L
    val progressLabel = "${formatSolisHudTime(snapshot.positionMs)} / ${formatSolisHudTime(snapshot.durationMs)} · 丢帧 ${snapshot.droppedFrames} ($dropRateLabel) · 缓冲 ${bufferAheadSec}s"
    val networkLabel = if (snapshot.bitrateLabel.isNotBlank()) {
        "${snapshot.networkSpeed} · ${snapshot.bitrateLabel}"
    } else {
        snapshot.networkSpeed
    }

    val (statusLabel, statusColor) = when {
        snapshot.isBuffering -> "缓冲中 · 关注网络波动" to Color(0xFFFBBF24)
        dropRate >= 5f -> "丢帧偏高 · 建议降码率" to Color(0xFFF87171)
        dropRate >= 1f -> "轻微丢帧 · 基本稳定" to Color(0xFFFBBF24)
        snapshot.isPlaying -> "流畅播放 · 状态健康" to Color(0xFF4ADE80)
        else -> "已暂停 · 就绪" to Color(0xFF4ADE80)
    }

    Box(
        modifier = modifier
            .fillMaxWidth(0.76f)
            .background(Color.Black.copy(alpha = 0.62f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "播放详情 · 实时统计",
                        color = Color.White.copy(alpha = 0.90f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "×",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Light
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1.35f)) {
                        SolisPlayerStatsRow(label = "内核", value = snapshot.engineName)
                        SolisPlayerStatsRow(label = "视频", value = snapshot.videoInfo)
                        SolisPlayerStatsRow(label = "解码器", value = snapshot.decoderInfo)
                        SolisPlayerStatsRow(label = "音频", value = snapshot.audioInfo)
                        SolisPlayerStatsRow(label = "网络", value = networkLabel)
                        SolisPlayerStatsRow(label = "PSS", value = "${pssMb} MB")
                        SolisPlayerStatsRow(label = "Java 堆", value = "${heapUsedMb} / ${heapMaxMb} MB")
                        SolisPlayerStatsRow(label = "播放", value = progressLabel)
                        SolisPlayerStatsRow(label = "结论", value = statusLabel, valueColor = statusColor)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        SolisPlayerStatsRow(label = "设备", value = deviceInfo)
                        SolisPlayerStatsRow(label = "系统", value = systemInfo)
                        SolisPlayerStatsRow(label = "芯片", value = chipInfo)
                        SolisPlayerStatsRow(label = "屏幕", value = screenInfo)
                        SolisPlayerStatsRow(label = "网络环境", value = networkEnv)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(0.75.dp)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.12f))
            )
        }
    }
}
