package com.solisreel.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
data class SolisThemeSpec(
    val id: String,
    val name: String,
    val isDark: Boolean,
    val previewColor: Color,
    val accentEnd: Color,
    val scheme: ColorScheme
)

val SOLIS_THEMES: List<SolisThemeSpec> = listOf(
    SolisThemeSpec(
        id = "frost",
        name = "晨雾琉璃",
        isDark = false,
        previewColor = Color(0xFF2563EB),
        accentEnd = Color(0xFF4F46E5),
        scheme = lightColorScheme(
            primary = Color(0xFF2563EB),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFDBEAFE),
            onPrimaryContainer = Color(0xFF1E3A8A),
            secondary = Color(0xFFF59E0B),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFEF3C7),
            onSecondaryContainer = Color(0xFF78350F),
            tertiary = Color(0xFF4F46E5),
            onTertiary = Color.White,
            background = Color(0xFFF5F7FC),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFEEF2FA),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFFE3E9F4),
            outlineVariant = Color(0xFFE3E9F4)
        )
    ),
    SolisThemeSpec(
        id = "mint",
        name = "晴空薄荷",
        isDark = false,
        previewColor = Color(0xFF0D9488),
        accentEnd = Color(0xFF059669),
        scheme = lightColorScheme(
            primary = Color(0xFF0D9488),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFCCFBF1),
            onPrimaryContainer = Color(0xFF134E4A),
            secondary = Color(0xFF059669),
            onSecondary = Color.White,
            tertiary = Color(0xFF059669),
            onTertiary = Color.White,
            background = Color(0xFFF3FAF8),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE8F5F1),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFFDDF0EA),
            outlineVariant = Color(0xFFDDF0EA)
        )
    ),
    SolisThemeSpec(
        id = "linen",
        name = "暖阳米白",
        isDark = false,
        previewColor = Color(0xFFD97706),
        accentEnd = Color(0xFFEA580C),
        scheme = lightColorScheme(
            primary = Color(0xFFD97706),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFEF3C7),
            onPrimaryContainer = Color(0xFF78350F),
            secondary = Color(0xFFEA580C),
            onSecondary = Color.White,
            tertiary = Color(0xFFEA580C),
            onTertiary = Color.White,
            background = Color(0xFFFAF7F2),
            onBackground = Color(0xFF1C1917),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF1C1917),
            surfaceVariant = Color(0xFFF3ECE1),
            onSurfaceVariant = Color(0xFF57534E),
            outline = Color(0xFFEFE6D8),
            outlineVariant = Color(0xFFEFE6D8)
        )
    ),
    SolisThemeSpec(
        id = "iris",
        name = "樱云浅紫",
        isDark = false,
        previewColor = Color(0xFF7C3AED),
        accentEnd = Color(0xFFEC4899),
        scheme = lightColorScheme(
            primary = Color(0xFF7C3AED),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFEDE9FE),
            onPrimaryContainer = Color(0xFF4C1D95),
            secondary = Color(0xFFEC4899),
            onSecondary = Color.White,
            tertiary = Color(0xFFEC4899),
            onTertiary = Color.White,
            background = Color(0xFFF7F5FC),
            onBackground = Color(0xFF1E1B4B),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF1E1B4B),
            surfaceVariant = Color(0xFFF0ECF9),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFFE9E3F5),
            outlineVariant = Color(0xFFE9E3F5)
        )
    ),
    SolisThemeSpec(
        id = "paper",
        name = "极简纯白",
        isDark = false,
        previewColor = Color(0xFF18181B),
        accentEnd = Color(0xFF3F3F46),
        scheme = lightColorScheme(
            primary = Color(0xFF18181B),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE4E4E7),
            onPrimaryContainer = Color(0xFF18181B),
            secondary = Color(0xFF3F3F46),
            onSecondary = Color.White,
            tertiary = Color(0xFF3F3F46),
            onTertiary = Color.White,
            background = Color(0xFFF8F9FA),
            onBackground = Color(0xFF18181B),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF18181B),
            surfaceVariant = Color(0xFFF1F2F4),
            onSurfaceVariant = Color(0xFF52525B),
            outline = Color(0xFFE4E4E7),
            outlineVariant = Color(0xFFE4E4E7)
        )
    ),
    SolisThemeSpec(
        id = "obsidian",
        name = "曜石金辉",
        isDark = true,
        previewColor = Color(0xFFF5B841),
        accentEnd = Color(0xFFF97316),
        scheme = darkColorScheme(
            primary = Color(0xFFF5B841),
            onPrimary = Color(0xFF0D1117),
            primaryContainer = Color(0xFF3B2D12),
            onPrimaryContainer = Color(0xFFFDE68A),
            secondary = Color(0xFFF97316),
            onSecondary = Color.White,
            tertiary = Color(0xFFF97316),
            onTertiary = Color.White,
            background = Color(0xFF0D1117),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF161B24),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF1E2532),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF262F3F),
            outlineVariant = Color(0xFF262F3F)
        )
    ),
    SolisThemeSpec(
        id = "abyss",
        name = "深海极光",
        isDark = true,
        previewColor = Color(0xFF38BDF8),
        accentEnd = Color(0xFF6366F1),
        scheme = darkColorScheme(
            primary = Color(0xFF38BDF8),
            onPrimary = Color(0xFF0B1220),
            primaryContainer = Color(0xFF14314B),
            onPrimaryContainer = Color(0xFFBAE6FD),
            secondary = Color(0xFF6366F1),
            onSecondary = Color.White,
            tertiary = Color(0xFF6366F1),
            onTertiary = Color.White,
            background = Color(0xFF0B1220),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF131E33),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF1A2842),
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = Color(0xFF22324F),
            outlineVariant = Color(0xFF22324F)
        )
    )
)

fun resolveSolisTheme(id: String): SolisThemeSpec {
    val normalized = when (id.trim().lowercase()) {
        "frost", "light", "blue" -> "frost"
        "mint", "green" -> "mint"
        "linen" -> "linen"
        "iris", "purple" -> "iris"
        "paper" -> "paper"
        "obsidian", "dark" -> "obsidian"
        "abyss" -> "abyss"
        else -> "frost"
    }
    return SOLIS_THEMES.firstOrNull { it.id == normalized } ?: SOLIS_THEMES.first()
}

@Composable
fun SolisPillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    accentEnd: Color = MaterialTheme.colorScheme.tertiary,
    leadingCheck: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(50)
    val baseModifier = modifier
        .clip(shape)
        .then(
            if (selected) {
                Modifier.background(
                    Brush.horizontalGradient(
                        listOf(MaterialTheme.colorScheme.primary, accentEnd)
                    )
                )
            } else {
                Modifier
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                    .border(
                        width = 0.8.dp,
                        color = MaterialTheme.colorScheme.outline,
                        shape = shape
                    )
            }
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 7.dp)

    Row(
        modifier = baseModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingCheck && selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = text,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SolisGradientCtaButton(
    text: String,
    onClick: () -> Unit,
    accentEnd: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(25.dp)
    Box(
        modifier = modifier
            .height(50.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(MaterialTheme.colorScheme.primary, accentEnd)
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SolisGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 0.8.dp,
            color = MaterialTheme.colorScheme.outline
        ),
        shadowElevation = 2.dp,
        tonalElevation = 0.dp
    ) {
        Column(content = content)
    }
}
