package com.solisreel.android.v2

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * SolisReel 曜影光轮 · 全端统一动态个性动画图标（随当前 10 套深浅主题实时变色）
 */
@Composable
fun SolisAnimatedBrandLogo(
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val v2Theme = LocalSolisV2Theme.current
    val infinite = rememberInfiniteTransition(label = "solis_brand_logo")
    val cwAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_cw"
    )
    val ccwAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_ccw"
    )
    val playPulse by infinite.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "play_pulse"
    )

    val accent1 = v2Theme.accentPrimary
    val accent2 = v2Theme.accentSecondary
    val accent3 = Color(0xFFF472B6)

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = w / 64f
        val center = Offset(w / 2f, h / 2f)

        val gradBrush = Brush.linearGradient(
            colors = listOf(accent1, accent2, accent3),
            start = Offset(6f * s, 6f * s),
            end = Offset(58f * s, 58f * s)
        )

        // 超椭圆深琉璃底框 + 主题极光描边
        drawRoundRect(
            color = Color(0xEB0A0E1A),
            topLeft = Offset(4f * s, 4f * s),
            size = Size(56f * s, 56f * s),
            cornerRadius = CornerRadius(18f * s, 18f * s)
        )
        drawRoundRect(
            brush = gradBrush,
            topLeft = Offset(4f * s, 4f * s),
            size = Size(56f * s, 56f * s),
            cornerRadius = CornerRadius(18f * s, 18f * s),
            style = Stroke(width = 1.6f * s)
        )

        // 外层顺时针极光断环 + 星点
        rotate(degrees = cwAngle, pivot = center) {
            val r1 = 20f * s
            val arcTopLeft = Offset(center.x - r1, center.y - r1)
            val arcSize = Size(r1 * 2f, r1 * 2f)
            val stroke1 = Stroke(width = 2.4f * s, cap = StrokeCap.Round)
            drawArc(brush = gradBrush, startAngle = -85f, sweepAngle = 78f, useCenter = false, topLeft = arcTopLeft, size = arcSize, style = stroke1)
            drawArc(brush = gradBrush, startAngle = 22f, sweepAngle = 95f, useCenter = false, topLeft = arcTopLeft, size = arcSize, style = stroke1)
            drawArc(brush = gradBrush, startAngle = 142f, sweepAngle = 92f, useCenter = false, topLeft = arcTopLeft, size = arcSize, style = stroke1)
            drawCircle(color = accent1, radius = 2.6f * s, center = Offset(center.x + r1, center.y))
        }

        // 内层逆时针微光细轨 + 绯红星点
        rotate(degrees = ccwAngle, pivot = center) {
            val r2 = 14.5f * s
            val arcTopLeft = Offset(center.x - r2, center.y - r2)
            val arcSize = Size(r2 * 2f, r2 * 2f)
            val stroke2 = Stroke(width = 1.5f * s, cap = StrokeCap.Round)
            drawArc(color = Color.White.copy(alpha = 0.45f), startAngle = -65f, sweepAngle = 190f, useCenter = false, topLeft = arcTopLeft, size = arcSize, style = stroke2)
            drawArc(color = Color.White.copy(alpha = 0.45f), startAngle = 165f, sweepAngle = 70f, useCenter = false, topLeft = arcTopLeft, size = arcSize, style = stroke2)
            drawCircle(color = accent3, radius = 2.0f * s, center = Offset(center.x - r2, center.y))
        }

        // 中心呼吸微光播放棱镜
        scale(scale = playPulse, pivot = center) {
            val path = Path().apply {
                moveTo(27.5f * s, 23.0f * s)
                lineTo(43.2f * s, 32.0f * s)
                lineTo(27.5f * s, 41.0f * s)
                close()
            }
            val coreBrush = Brush.linearGradient(
                colors = listOf(Color.White, accent1),
                start = Offset(26f * s, 22f * s),
                end = Offset(44f * s, 42f * s)
            )
            drawPath(path = path, brush = coreBrush)
            drawPath(
                path = path,
                brush = coreBrush,
                style = Stroke(width = 2.0f * s, join = StrokeJoin.Round)
            )
        }
    }
}
