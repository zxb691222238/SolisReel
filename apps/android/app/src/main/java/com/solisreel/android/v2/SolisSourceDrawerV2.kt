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
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solisreel.android.VodSource
import com.solisreel.android.core.SolisNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun SolisSourceDrawerV2(
    sources: List<VodSource>,
    activeSource: VodSource?,
    onSelect: (VodSource) -> Unit,
    onDismiss: () -> Unit,
    onReordered: (List<VodSource>) -> Unit = {}
) {
    val v2Theme = LocalSolisV2Theme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var orderedSources by remember(sources) { mutableStateOf(sources) }
    var sortMode by remember { mutableStateOf(false) }
    var orderDirty by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val groups = remember(orderedSources) {
        val raw = orderedSources.map { it.group.ifBlank { "默认" } }.distinct()
        listOf("全部") + raw
    }
    val activeGroup = remember(activeSource?.key, groups) {
        activeSource?.group?.ifBlank { "默认" }?.takeIf { it in groups } ?: "全部"
    }
    var selectedGroup by remember(activeGroup) { mutableStateOf(activeGroup) }
    val groupRowState = rememberLazyListState()
var draggingGroup by remember { mutableStateOf<String?>(null) }
var groupDragOffsetX by remember { mutableStateOf(0f) }
val haptic = LocalHapticFeedback.current
    val gridState = rememberLazyGridState()
        LaunchedEffect(activeGroup) {
        if (!sortMode) {
            val idx = groups.indexOf(activeGroup)
            if (idx >= 0) {
                groupRowState.scrollToItem(idx)
            }
        }
        }

    val filtered = remember(orderedSources, query, selectedGroup) {
        val q = query.trim().lowercase()
        orderedSources.filter { s ->
            val g = s.group.ifBlank { "默认" }
            val matchGroup = selectedGroup == "全部" || g == selectedGroup
            val matchQuery = q.isEmpty() || s.name.lowercase().contains(q) || g.lowercase().contains(q)
            matchGroup && matchQuery
        }
    }

    fun moveGroupToRawIndex(groupName: String, targetRawIdx: Int) {
        if (groupName == "全部") return
        val curRawGroups = orderedSources.map { it.group.ifBlank { "默认" } }.distinct().toMutableList()
        val fromIdx = curRawGroups.indexOf(groupName)
        if (fromIdx < 0) return
        val toIdx = targetRawIdx.coerceIn(0, curRawGroups.lastIndex)
        if (fromIdx == toIdx) return
        curRawGroups.removeAt(fromIdx)
        curRawGroups.add(toIdx, groupName)
        val byGroup = orderedSources.groupBy { it.group.ifBlank { "默认" } }
        orderedSources = curRawGroups.flatMap { g -> byGroup[g].orEmpty() }
        orderDirty = true
    }

    fun moveGroupByDelta(groupName: String, delta: Int) {
        if (groupName == "全部") return
        val curRawGroups = orderedSources.map { it.group.ifBlank { "默认" } }.distinct()
        val fromIdx = curRawGroups.indexOf(groupName)
        if (fromIdx < 0) return
        val target = if (delta == Int.MIN_VALUE) 0 else (fromIdx + delta).coerceIn(0, curRawGroups.lastIndex)
        moveGroupToRawIndex(groupName, target)
    }

    fun moveSource(srcKey: String, delta: Int) {
        val visibleIdx = filtered.indexOfFirst { it.key == srcKey }
        if (visibleIdx < 0) return
        val targetVisibleIdx = when (delta) {
            Int.MIN_VALUE -> 0
            else -> (visibleIdx + delta).coerceIn(0, filtered.lastIndex)
        }
        if (targetVisibleIdx == visibleIdx) return

        val newFiltered = filtered.toMutableList()
        val item = newFiltered.removeAt(visibleIdx)
        newFiltered.add(targetVisibleIdx, item)

        val visibleKeys = filtered.map { it.key }.toSet()
        var cursor = 0
        orderedSources = orderedSources.map { src ->
            if (src.key in visibleKeys) newFiltered[cursor++] else src
        }
        orderDirty = true
    }

    fun saveOrderIfNeeded() {
        if (!orderDirty) return
        val snapshot = orderedSources.toList()
        orderDirty = false
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    SolisNative.call(
                        "reorder_sources",
                        JSONObject().put("ids", JSONArray(snapshot.map { it.key }))
                    )
                }.isSuccess
            }
            if (ok) {
                onReordered(snapshot)
                android.widget.Toast.makeText(
                    context,
                    "已保存片源顺序",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            } else {
                orderDirty = true
            }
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "切换片源站",
                        color = v2Theme.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (sortMode) {
                           "排序模式：长按横排源分组左右拖动排序（或点下方按钮），点「完成」保存"
                        } else {
                            "当前：${activeSource?.name ?: "未选择"} · 共 ${orderedSources.size} 个站点"
                        },
                        color = v2Theme.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val sortShape = RoundedCornerShape(v2Theme.capsuleRadius)
                    Row(
                        modifier = Modifier
                            .clip(sortShape)
                            .background(
                                if (sortMode) v2Theme.activeFillBrush
                                else Brush.horizontalGradient(listOf(v2Theme.capsuleBg, v2Theme.capsuleBg))
                            )
                            .border(
                                width = if (sortMode) v2Theme.activeBorderWidth else 0.9.dp,
                                brush = if (sortMode) v2Theme.activeBorderBrush else v2Theme.posterBorderBrush,
                                shape = sortShape
                            )
                            .clickable {
                                if (sortMode) {
                                    saveOrderIfNeeded()
                                    sortMode = false
                                    draggingGroup = null
                                    groupDragOffsetX = 0f
                                } else {
                                    sortMode = true
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val sortTint = if (sortMode) {
                            if (v2Theme.isLight) v2Theme.accentPrimary else Color.White
                        } else {
                            v2Theme.textPrimary
                        }
                        Icon(
                            imageVector = if (sortMode) Icons.Rounded.Check else Icons.Rounded.SwapVert,
                            contentDescription = if (sortMode) "完成" else "排序",
                            tint = sortTint,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (sortMode) "完成" else "排序",
                            color = sortTint,
                            fontSize = 12.sp,
                            fontWeight = if (sortMode) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(v2Theme.capsuleBg)
                            .border(0.9.dp, v2Theme.posterBorderBrush, CircleShape)
                            .clickable {
                                if (orderDirty) saveOrderIfNeeded()
                                onDismiss()
                            },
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
              LazyRow(
                    state = groupRowState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (sortMode) {
                                Modifier.pointerInput(sortMode) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { startOffset ->
                                            val hit = groupRowState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                                startOffset.x >= info.offset && startOffset.x <= info.offset + info.size
                                            }
                                            val hitKey = hit?.key as? String
                                            if (hitKey != null && hitKey != "全部") {
                                                draggingGroup = hitKey
                                                selectedGroup = hitKey
                                                groupDragOffsetX = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                        },
                                        onDrag = { change, dragAmount ->
                                            val activeKey = draggingGroup ?: return@detectDragGesturesAfterLongPress
                                            change.consume()
                                            groupDragOffsetX += dragAmount.x
                                            val visible = groupRowState.layoutInfo.visibleItemsInfo
                                            val draggedInfo = visible.firstOrNull { it.key == activeKey }
                                                ?: return@detectDragGesturesAfterLongPress
                                            val centerX = draggedInfo.offset + draggedInfo.size / 2f + groupDragOffsetX
                                            val targetInfo = visible.firstOrNull { info ->
                                                info.key != activeKey && info.key != "全部" &&
                                                    centerX >= info.offset && centerX <= info.offset + info.size
                                            }
                                            if (targetInfo != null && targetInfo.index >= 1) {
                                                moveGroupToRawIndex(activeKey, targetInfo.index - 1)
                                                groupDragOffsetX -= (targetInfo.offset - draggedInfo.offset).toFloat()
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            val vpEnd = groupRowState.layoutInfo.viewportEndOffset.toFloat()
                                            if (centerX < 72f) {
                                                scope.launch { groupRowState.scrollBy(-22f) }
                                            } else if (centerX > vpEnd - 72f) {
                                                scope.launch { groupRowState.scrollBy(22f) }
                                            }
                                        },
                                        onDragEnd = {
                                            draggingGroup = null
                                            groupDragOffsetX = 0f
                                        },
                                        onDragCancel = {
                                            draggingGroup = null
                                            groupDragOffsetX = 0f
                                        }
                                    )
                                }
                            } else Modifier
                        )
                ) {
                    items(groups, key = { it }) { g ->
                        val active = selectedGroup == g
                        val isDraggingPill = draggingGroup == g
                        val pillShape = RoundedCornerShape(v2Theme.capsuleRadius)
                        Box(
                            modifier = Modifier
                                .zIndex(if (isDraggingPill) 10f else 0f)
                                .graphicsLayer {
                                    if (isDraggingPill) {
                                        translationX = groupDragOffsetX
                                        scaleX = 1.06f
                                        scaleY = 1.06f
                                    }
                                }
                                .clip(pillShape)
                                .background(
                                    if (active || isDraggingPill) v2Theme.activeFillBrush
                                    else Brush.horizontalGradient(listOf(v2Theme.capsuleBg, v2Theme.capsuleBg))
                                )
                                .border(
                                    width = if (active || isDraggingPill) v2Theme.activeBorderWidth else v2Theme.borderWidth,
                                    brush = if (active || isDraggingPill) v2Theme.activeBorderBrush else v2Theme.posterBorderBrush,
                                    shape = pillShape
                                )
                                .clickable { selectedGroup = g }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = g,
                                color = if (active || isDraggingPill) {
                                    if (v2Theme.isLight) v2Theme.accentPrimary else Color.White
                                } else v2Theme.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active || isDraggingPill) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                if (sortMode && selectedGroup != "全部") {
                    Spacer(Modifier.height(8.dp))
                    val rawGroups = remember(orderedSources) {
                        orderedSources.map { it.group.ifBlank { "默认" } }.distinct()
                    }
                    val selIdx = rawGroups.indexOf(selectedGroup)
                    val canMoveLeft = selIdx > 0
                    val canMoveRight = selIdx >= 0 && selIdx < rawGroups.lastIndex
                    val btnShape = RoundedCornerShape(v2Theme.capsuleRadius)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(btnShape)
                                .background(if (canMoveLeft) v2Theme.activeFillBrush else Brush.horizontalGradient(listOf(v2Theme.capsuleBg, v2Theme.capsuleBg)))
                                .border(
                                    width = v2Theme.borderWidth,
                                    brush = if (canMoveLeft) v2Theme.activeBorderBrush else v2Theme.posterBorderBrush,
                                    shape = btnShape
                                )
                                .clickable(enabled = canMoveLeft) { moveGroupByDelta(selectedGroup, Int.MIN_VALUE) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "置顶最前",
                                color = if (canMoveLeft) (if (v2Theme.isLight) v2Theme.accentPrimary else Color.White) else v2Theme.textSecondary.copy(alpha = 0.45f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(btnShape)
                                .background(v2Theme.capsuleBg)
                                .border(
                                    width = v2Theme.borderWidth,
                                    brush = v2Theme.posterBorderBrush,
                                    shape = btnShape
                                )
                                .clickable(enabled = canMoveLeft) { moveGroupByDelta(selectedGroup, -1) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "← 左移",
                                color = if (canMoveLeft) v2Theme.textPrimary else v2Theme.textSecondary.copy(alpha = 0.45f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(btnShape)
                                .background(v2Theme.capsuleBg)
                                .border(
                                    width = v2Theme.borderWidth,
                                    brush = v2Theme.posterBorderBrush,
                                    shape = btnShape
                                )
                                .clickable(enabled = canMoveRight) { moveGroupByDelta(selectedGroup, 1) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "右移 →",
                                color = if (canMoveRight) v2Theme.textPrimary else v2Theme.textSecondary.copy(alpha = 0.45f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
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
                            sortMode = sortMode,
                            canMoveUp = idx > 0,
                            canMoveDown = idx < filtered.lastIndex,
                            onMoveTop = { moveSource(src.key, Int.MIN_VALUE) },
                            onMoveUp = { moveSource(src.key, -1) },
                            onMoveDown = { moveSource(src.key, 1) },
                            modifier = Modifier.solisPosterEntrance(
                                index = idx,
                                columns = 2,
                                triggerKey = "src_drawer_${selectedGroup}_${query}"
                            ),
                            onClick = { if (!sortMode) onSelect(src) }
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
    sortMode: Boolean = false,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveTop: () -> Unit = {},
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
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
                if (sortMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(v2Theme.capsuleBg)
                                .border(0.8.dp, v2Theme.posterBorderBrush, CircleShape)
                                .clickable(enabled = canMoveUp, onClick = onMoveTop),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.VerticalAlignTop,
                                contentDescription = "置顶",
                                tint = if (canMoveUp) v2Theme.textPrimary else v2Theme.textTertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(v2Theme.capsuleBg)
                                .border(0.8.dp, v2Theme.posterBorderBrush, CircleShape)
                                .clickable(enabled = canMoveUp, onClick = onMoveUp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.ArrowUpward,
                                contentDescription = "上移",
                                tint = if (canMoveUp) v2Theme.textPrimary else v2Theme.textTertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(v2Theme.capsuleBg)
                                .border(0.8.dp, v2Theme.posterBorderBrush, CircleShape)
                                .clickable(enabled = canMoveDown, onClick = onMoveDown),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.ArrowDownward,
                                contentDescription = "下移",
                                tint = if (canMoveDown) v2Theme.textPrimary else v2Theme.textTertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
