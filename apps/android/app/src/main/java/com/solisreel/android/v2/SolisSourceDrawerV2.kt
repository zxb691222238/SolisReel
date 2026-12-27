package com.solisreel.android.v2

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solisreel.android.VodSource

@Composable
fun SolisSourceDrawerV2(
    sources: List<VodSource>,
    activeSource: VodSource?,
    onSelect: (VodSource) -> Unit,
    onDismiss: () -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current
    var query by remember { mutableStateOf("") }
    val groups = remember(sources) {
        val raw = sources.map { it.group.ifBlank { "默认" } }.distinct()
        listOf("全部") + raw
    }
    val activeGroup = remember(activeSource?.key, groups) {
        activeSource?.group?.ifBlank { "默认" }?.takeIf { it in groups } ?: "全部"
    }
    var selectedGroup by remember(activeGroup) { mutableStateOf(activeGroup) }
    val groupRowState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    LaunchedEffect(activeGroup, groups) {
        val idx = groups.indexOf(activeGroup)
        if (idx >= 0) {
            groupRowState.scrollToItem(idx)
        }
    }

    val filtered = remember(sources, query, selectedGroup) {
        val q = query.trim().lowercase()
        sources.filter { s ->
            val g = s.group.ifBlank { "默认" }
            val matchGroup = selectedGroup == "全部" || g == selectedGroup
            val matchQuery = q.isEmpty() || s.name.lowercase().contains(q) || g.lowercase().contains(q)
            matchGroup && matchQuery
        }
    }

    LaunchedEffect(activeSource?.key, selectedGroup, filtered.size) {
        val idx = filtered.indexOfFirst { it.key == activeSource?.key }
        if (idx >= 0) {
            gridState.scrollToItem(idx)
        }
    }

    // 展开入场弹性光晕特效
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }
    val revealAlpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "drawerRevealAlpha"
    )
    val revealScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "drawerRevealScale"
    )
    val infinite = rememberInfiniteTransition(label = "drawerAura")
    val shimmerShift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(5400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerShift"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = revealAlpha
                scaleX = revealScale
                scaleY = revealScale
            }
            .background(v2Theme.bgBase)
    ) {
        // 动态主题极光漫射背景（彻底告别灰扑扑纯色底）
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val c1 = Offset(w * (0.18f + 0.18f * shimmerShift), h * 0.08f)
            val c2 = Offset(w * (0.86f - 0.16f * shimmerShift), h * 0.42f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        v2Theme.accentPrimary.copy(alpha = if (v2Theme.isLight) 0.18f else 0.28f),
                        Color.Transparent
                    ),
                    center = c1,
                    radius = w * 0.82f
                ),
                center = c1,
                radius = w * 0.82f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        v2Theme.accentSecondary.copy(alpha = if (v2Theme.isLight) 0.14f else 0.22f),
                        Color.Transparent
                    ),
                    center = c2,
                    radius = w * 0.72f
                ),
                center = c2,
                radius = w * 0.72f
            )
        }

        // 顶部 1dp 主题流光折射高光线
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            v2Theme.accentPrimary.copy(alpha = 0.75f),
                            v2Theme.accentSecondary.copy(alpha = 0.65f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "切换片源站",
                        color = v2Theme.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "当前：${activeSource?.name ?: "未选择"} · 共 ${sources.size} 个站点",
                        color = v2Theme.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(v2Theme.capsuleBg)
                        .border(0.9.dp, v2Theme.posterBorderBrush, CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "关闭",
                        tint = v2Theme.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // 流光玻璃搜索胶囊
            val searchShape = RoundedCornerShape(v2Theme.capsuleRadius.coerceAtMost(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(searchShape)
                    .background(v2Theme.capsuleBg)
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            listOf(
                                v2Theme.accentPrimary.copy(alpha = 0.50f),
                                v2Theme.borderColor,
                                v2Theme.accentSecondary.copy(alpha = 0.42f)
                            )
                        ),
                        shape = searchShape
                    )
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = v2Theme.accentPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "搜索站点名称或订阅分组...",
                            color = v2Theme.textTertiary,
                            fontSize = 13.sp
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = v2Theme.textPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(v2Theme.accentPrimary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                AnimatedVisibility(visible = query.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "清空",
                        tint = v2Theme.textSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { query = "" }
                    )
                }
            }

            // 订阅分组流光胶囊栏
            if (groups.size > 2) {
                Spacer(Modifier.height(12.dp))
                LazyRow(state = groupRowState, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(groups, key = { it }) { g ->
                        val active = selectedGroup == g
                        val pillShape = RoundedCornerShape(v2Theme.capsuleRadius)
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(
                                    if (active) v2Theme.activeFillBrush
                                    else Brush.horizontalGradient(listOf(v2Theme.capsuleBg, v2Theme.capsuleBg))
                                )
                                .border(
                                    width = if (active) v2Theme.activeBorderWidth else v2Theme.borderWidth,
                                    brush = if (active) v2Theme.activeBorderBrush else v2Theme.posterBorderBrush,
                                    shape = pillShape
                                )
                                .clickable { selectedGroup = g }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = g,
                                color = if (active) {
                                    if (v2Theme.isLight) v2Theme.accentPrimary else Color.White
                                } else v2Theme.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "未找到匹配的站点",
                        color = v2Theme.textSecondary,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    state = gridState, columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(filtered, key = { _, it -> it.key }) { idx, src ->
                        val isActive = src.key == activeSource?.key
                        SourceGlassCardV2(
                            source = src,
                            selected = isActive,
                            modifier = Modifier.solisPosterEntrance(
                                index = idx,
                                columns = 2,
                                triggerKey = "src_drawer_${selectedGroup}_${query}"
                            ),
                            onClick = { onSelect(src) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceGlassCardV2(
    source: VodSource,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val v2Theme = LocalSolisV2Theme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) v2Theme.pressScale else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
        label = "srcCardScale"
    )
    val cardShape = RoundedCornerShape(v2Theme.cardRadius)
    val bgBrush = if (selected) {
        Brush.linearGradient(
            listOf(
                v2Theme.accentPrimary.copy(alpha = if (v2Theme.isLight) 0.20f else 0.34f),
                v2Theme.accentSecondary.copy(alpha = if (v2Theme.isLight) 0.12f else 0.22f)
            )
        )
    } else {
        v2Theme.cardBrush
    }

    Surface(
        onClick = onClick,
        shape = cardShape,
        color = Color.Transparent,
        interactionSource = interactionSource,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(cardShape)
                .background(bgBrush)
                .border(
                    width = if (selected) v2Theme.activeBorderWidth else v2Theme.borderWidth,
                    brush = if (selected) v2Theme.activeBorderBrush else v2Theme.posterBorderBrush,
                    shape = cardShape
                )
                .padding(horizontal = 13.dp, vertical = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) v2Theme.accentPrimary
                                    else v2Theme.accentPrimary.copy(alpha = 0.45f)
                                )
                        )
                        Text(
                            text = source.group.ifBlank { "默认" },
                            color = if (selected) v2Theme.accentPrimary else v2Theme.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(v2Theme.accentPrimary.copy(alpha = if (selected) 0.18f else 0.10f))
                                .padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    if (selected) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "当前使用",
                            tint = v2Theme.accentPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = source.name,
                    color = v2Theme.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
