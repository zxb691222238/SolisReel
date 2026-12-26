package com.solisreel.android.v2

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private data class EditorialFeature(
    val tag: String,
    val title: String,
    val subtitle: String,
    val query: String,
    val colors: List<Color>
)

private data class HotRankingTile(
    val title: String,
    val subtitle: String,
    val query: String,
    val icon: ImageVector,
    val accent: Color
)

private data class StudioTile(
    val name: String,
    val sub: String,
    val query: String,
    val accent: Color
)

@Composable
fun SolisDiscoverScreen(
    onSearchKeyword: (String) -> Unit
) {
    val features = remember {
        listOf(
            EditorialFeature(
                tag = "杜比视界 · 4K 蓝光",
                title = "周末必看科幻史诗",
                subtitle = "一键全网聚搜高码率 HDR / 4K 蓝光原盘",
                query = "科幻 4K",
                colors = listOf(Color(0xFF0E2A47), Color(0xFF1D1542), Color(0xFF090D16))
            ),
            EditorialFeature(
                tag = "豆瓣高分 9.0+",
                title = "口碑神作殿堂榜",
                subtitle = "精选影史高分悬疑、剧情与治愈佳作",
                query = "豆瓣高分",
                colors = listOf(Color(0xFF3A240D), Color(0xFF28122E), Color(0xFF090D16))
            ),
            EditorialFeature(
                tag = "热播新剧追踪",
                title = "当下全网热议剧集",
                subtitle = "网盘原画直链与极速线路同步更新",
                query = "2026 热播剧",
                colors = listOf(Color(0xFF0B322B), Color(0xFF12203A), Color(0xFF090D16))
            )
        )
    }

    val rankings = remember {
        listOf(
            HotRankingTile("全网热播榜", "每日实时热度飙升", "热播", Icons.Rounded.LocalFireDepartment, Color(0xFFFF6B6B)),
            HotRankingTile("豆瓣高分榜", "8.5+ 口碑严选", "高分电影", Icons.Rounded.Star, Color(0xFFFBBF24)),
            HotRankingTile("4K 杜比专区", "原盘高码率视觉盛宴", "4K 杜比", Icons.Rounded.AutoAwesome, Color(0xFF38BDF8)),
            HotRankingTile("海外新剧榜", "美剧 · 韩剧 · 日剧", "美剧", Icons.Rounded.Public, Color(0xFFA78BFA))
        )
    }

    val studios = remember {
        listOf(
            StudioTile("Netflix", "原创剧集", "Netflix", Color(0xFFE50914)),
            StudioTile("Apple TV+", "质感美剧", "Apple TV", Color(0xFF94A3B8)),
            StudioTile("HBO", "史诗神剧", "HBO", Color(0xFF6366F1)),
            StudioTile("Disney+", "合家欢大作", "迪士尼", Color(0xFF38BDF8)),
            StudioTile("A24", "独立影展", "A24", Color(0xFFF59E0B)),
            StudioTile("Pixar", "动画经典", "皮克斯", Color(0xFF60A5FA)),
            StudioTile("Ghibli", "吉卜力", "宫崎骏", Color(0xFF34D399)),
            StudioTile("Marvel", "漫威宇宙", "漫威", Color(0xFFEF4444)),
            StudioTile("DC", "暗黑英雄", "DC", Color(0xFF3B82F6)),
            StudioTile("BBC", "王牌纪录片", "BBC", Color(0xFFF472B6)),
            StudioTile("IMAX", "视听大片", "IMAX", Color(0xFF22D3EE)),
            StudioTile("华语经典", "口碑佳作", "华语经典", Color(0xFFFB923C)),
            StudioTile("悬疑烧脑", "高能反转", "悬疑", Color(0xFFC084FC)),
            StudioTile("动作大片", "肾上腺素", "动作", Color(0xFFF87171)),
            StudioTile("动漫番剧", "高燃新番", "动漫", Color(0xFF4ADE80)),
            StudioTile("纪录片", "探索世界", "纪录片", Color(0xFF2DD4BF))
        )
    }

    var featureIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5500L)
            featureIdx = (featureIdx + 1) % features.size
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SolisV2Colors.PureBlack)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. HEADER
        item(key = "discover_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "发现影单",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "精选榜单 · 全球厂牌 · 一键全网聚搜",
                        color = SolisV2Colors.TextMuted,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = SolisV2Colors.AccentCyan.copy(alpha = 0.85f),
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        // 2. ROTATING FEATURED EDITORIAL HERO BANNER
        item(key = "discover_editorial_banner") {
            val active = features[featureIdx]
            DiscoverBounceBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp),
                onClick = { onSearchKeyword(active.query) }
            ) {
                Crossfade(
                    targetState = active,
                    animationSpec = tween(520),
                    label = "discover_hero_fade"
                ) { feat ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(feat.colors))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
                            .padding(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.align(Alignment.CenterStart),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = feat.tag,
                                    color = SolisV2Colors.AccentCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = feat.title,
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = feat.subtitle,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.5.sp
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = SolisV2Colors.AccentCyan,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(38.dp)
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color(0xFF04101C),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.BottomStart),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            features.indices.forEach { i ->
                                val w by animateDpAsState(
                                    targetValue = if (i == featureIdx) 20.dp else 6.dp,
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                    label = "disc_dot"
                                )
                                Box(
                                    modifier = Modifier
                                        .height(4.dp)
                                        .width(w)
                                        .clip(CircleShape)
                                        .background(if (i == featureIdx) SolisV2Colors.AccentCyan else Color.White.copy(alpha = 0.3f))
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. HOT RANKINGS BENTO (2x2)
        item(key = "discover_rankings") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("热门榜单", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                rankings.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { tile ->
                            DiscoverBounceBox(
                                modifier = Modifier.weight(1f),
                                onClick = { onSearchKeyword(tile.query) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(tile.accent.copy(alpha = 0.2f), Color(0xFF10131C))
                                            )
                                        )
                                        .border(0.9.dp, tile.accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                                        .padding(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(tile.accent.copy(alpha = 0.22f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(tile.icon, null, tint = tile.accent, modifier = Modifier.size(19.dp))
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(tile.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                                            Text(tile.subtitle, color = SolisV2Colors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. 16 ICONIC STUDIOS & GENRES (4x4 LIQUID GLASS GRID)
        item(key = "discover_studios") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("全球厂牌与题材", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                studios.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { st ->
                            DiscoverBounceBox(
                                modifier = Modifier.weight(1f),
                                onClick = { onSearchKeyword(st.query) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(Color.White.copy(alpha = 0.055f))
                                        .border(0.8.dp, st.accent.copy(alpha = 0.28f), RoundedCornerShape(15.dp))
                                        .padding(horizontal = 13.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(st.accent)
                                    )
                                    Column {
                                        Text(st.name, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                        Text(st.sub, color = SolisV2Colors.TextMuted, fontSize = 10.5.sp, maxLines = 1)
                                    }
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
private fun DiscoverBounceBox(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "disc_bounce"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    ) {
        content()
    }
}
