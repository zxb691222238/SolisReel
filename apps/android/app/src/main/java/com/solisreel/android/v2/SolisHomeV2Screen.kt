package com.solisreel.android.v2

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.solisreel.android.LocalHistoryItem
import com.solisreel.android.PlayerPrefs
import com.solisreel.android.PlayerSession
import com.solisreel.android.VodDetail
import com.solisreel.android.VodEpisode
import com.solisreel.android.VodItem
import com.solisreel.android.VodRoute
import com.solisreel.android.VodSource
import com.solisreel.android.core.SolisNative
import com.solisreel.android.isAudioMusicSource
import com.solisreel.android.tv.TvMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class V2VodClass(val typeId: String, val typeName: String)

private fun v2CleanPoster(raw: String): String = raw.substringBefore("@").trim()

private suspend fun v2LoadSources(): List<VodSource> = withContext(Dispatchers.IO) {
    val raw = runCatching { SolisNative.call("list_sources") }.getOrNull() ?: return@withContext emptyList()
    val array = when (raw) {
        is JSONArray -> raw
        is JSONObject -> raw.optJSONArray("list") ?: raw.optJSONArray("sources") ?: JSONArray()
        else -> JSONArray()
    }
    buildList {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (!obj.optBoolean("enabled", true)) continue
            val key = obj.optString("key").ifBlank { obj.optString("id") }
            val name = obj.optString("name", key)
            if (key.isNotBlank()) {
                val type = obj.optString("source_type").ifBlank { obj.optString("type") }
                val group = obj.optString("group_name").trim().ifBlank { "默认线路" }
                if (isAudioMusicSource(name, group, key, type)) continue
                add(VodSource(key = key, name = name, type = type, group = group))
            }
        }
    }
}

private fun v2ParseClasses(raw: Any?): List<V2VodClass> {
    val parsed = when (raw) {
        is JSONObject -> raw
        is String -> runCatching { JSONObject(raw) }.getOrNull()
        else -> null
    } ?: return emptyList()
    val array = parsed.optJSONArray("classes") ?: parsed.optJSONArray("class") ?: JSONArray()
    return buildList {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("type_id").ifBlank { obj.optString("id") }
            val name = obj.optString("type_name").ifBlank { obj.optString("name") }
            if (id.isNotBlank() && name.isNotBlank()) add(V2VodClass(id, name))
        }
    }
}

private fun v2ParseItems(raw: Any?, sourceKey: String, sourceName: String): List<VodItem> {
    val array = when (raw) {
        is JSONArray -> raw
        is JSONObject -> raw.optJSONArray("list") ?: raw.optJSONArray("items") ?: JSONArray()
        is String -> runCatching {
            val o = JSONObject(raw)
            o.optJSONArray("list") ?: o.optJSONArray("items") ?: JSONArray()
        }.getOrDefault(JSONArray())
        else -> JSONArray()
    }
    return buildList {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("vod_id").ifBlank { obj.optString("id") }
            val title = obj.optString("vod_name").ifBlank { obj.optString("title") }
            val poster = obj.optString("vod_pic").ifBlank { obj.optString("poster") }
            val remarks = obj.optString("vod_remarks").ifBlank { obj.optString("remarks") }
            val vodTag = obj.optString("vod_tag")
            if (id.isNotBlank() && title.isNotBlank()) {
                add(VodItem(id, title, poster, remarks, sourceKey, sourceName, vodTag))
            }
        }
    }
}

private fun v2ParseDetail(raw: Any?, fallback: VodItem): VodDetail {
    val obj = when (raw) {
        is JSONObject -> raw.optJSONArray("list")?.optJSONObject(0) ?: raw
        is JSONArray -> raw.optJSONObject(0) ?: JSONObject()
        is String -> runCatching {
            val o = JSONObject(raw)
            o.optJSONArray("list")?.optJSONObject(0) ?: o
        }.getOrDefault(JSONObject())
        else -> JSONObject()
    }
    val title = obj.optString("vod_name").ifBlank { fallback.title }
    val poster = obj.optString("vod_pic").ifBlank { fallback.poster }
    val desc = obj.optString("vod_content").ifBlank { obj.optString("vod_blurb") }
    val routes = mutableListOf<VodRoute>()
    val routesArray = obj.optJSONArray("routes")
    if (routesArray != null) {
        for (i in 0 until routesArray.length()) {
            val r = routesArray.optJSONObject(i) ?: continue
            val rName = r.optString("name", "线路${i + 1}")
            val epsArr = r.optJSONArray("episodes") ?: JSONArray()
            val eps = buildList {
                for (j in 0 until epsArr.length()) {
                    val e = epsArr.optJSONObject(j) ?: continue
                    add(VodEpisode(e.optString("name", "第${j + 1}集"), e.optString("url")))
                }
            }
            if (eps.isNotEmpty()) routes.add(VodRoute(rName, eps))
        }
    } else {
        val playFrom = obj.optString("vod_play_from").split("$$$")
        val playUrl = obj.optString("vod_play_url").split("$$$")
        playFrom.forEachIndexed { idx, rName ->
            val segment = playUrl.getOrNull(idx).orEmpty()
            val eps = segment.split("#").mapNotNull { entry ->
                val parts = entry.split("$", limit = 2)
                if (parts.size == 2 && parts[1].isNotBlank()) {
                    VodEpisode(parts[0].ifBlank { "正片" }, parts[1])
                } else null
            }
            if (eps.isNotEmpty()) routes.add(VodRoute(rName.ifBlank { "线路${idx + 1}" }, eps))
        }
    }
    return VodDetail(fallback.id, title, poster, desc, fallback.sourceKey, routes)
}

/**
 * SolisReel 2.0 沉浸式影院首页：
 * 全出血 Hero 轮播 + 历史续播进度条 + 双列并发测速切源抽屉 + 液态玻璃分类胶囊 + 动效海报墙
 */
@Composable
fun SolisHomeV2Screen(
    posterColumns: Int,
    onPlayVod: (PlayerSession) -> Unit,
    onNavigateToSearch: (String) -> Unit,
    onOpenDetail: (VodDetail) -> Unit,
    onDetailLoadingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val isTv = remember { TvMode.isTv(context) }

    var sources by remember { mutableStateOf<List<VodSource>>(emptyList()) }
    var selectedSourceKey by remember { mutableStateOf("") }
    var classes by remember { mutableStateOf<List<V2VodClass>>(emptyList()) }
    var selectedTypeId by remember { mutableStateOf<String?>(null) }
    var vodItems by remember { mutableStateOf<List<VodItem>>(emptyList()) }
    var historyItems by remember { mutableStateOf<List<LocalHistoryItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var currentPage by remember { mutableIntStateOf(1) }
    var showSourceSwitcher by remember { mutableStateOf(false) }
    val latencyMap = remember { mutableStateMapOf<String, Long>() }
    var testingLatency by remember { mutableStateOf(false) }
    var sourceQuery by remember { mutableStateOf("") }

    fun loadSourceHome(sid: String, forceRefresh: Boolean = false) {
        if (sid.isBlank()) return
        val sname = sources.firstOrNull { it.key == sid }?.name ?: sid
        selectedTypeId = null
        currentPage = 1
        scope.launch {
            if (!forceRefresh) {
                val snap = withContext(Dispatchers.IO) { PlayerPrefs.loadHomeSnapshot(context, sid) }
                if (!snap.isNullOrBlank()) {
                    val sc = v2ParseClasses(snap)
                    val si = v2ParseItems(snap, sid, sname)
                    if (si.isNotEmpty() || sc.isNotEmpty()) {
                        classes = sc
                        vodItems = si
                    }
                }
            }
            if (vodItems.isEmpty() || forceRefresh) loading = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    SolisNative.call("cms_home_bundle", JSONObject().apply {
                        put("source_id", sid)
                        put("page", 1)
                    })
                }.getOrNull() ?: runCatching {
                    SolisNative.call("cms_home", JSONObject().apply {
                        put("source_id", sid)
                        put("sourceKey", sid)
                    })
                }.getOrNull()
            }
            if (res != null) {
                val rawStr = (res as? String) ?: res.toString()
                if (rawStr.isNotBlank()) {
                    withContext(Dispatchers.IO) { PlayerPrefs.saveHomeSnapshot(context, sid, rawStr) }
                }
                val newClasses = v2ParseClasses(res)
                val newItems = v2ParseItems(res, sid, sname)
                if (newClasses.isNotEmpty()) classes = newClasses
                if (newItems.isNotEmpty()) vodItems = newItems
            }
            loading = false
        }
    }

    fun loadCategory(typeId: String, page: Int, append: Boolean) {
        val sid = selectedSourceKey
        if (sid.isBlank()) return
        val sname = sources.firstOrNull { it.key == sid }?.name ?: sid
        scope.launch {
            if (append) loadingMore = true else loading = true
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    SolisNative.call("cms_category", JSONObject().apply {
                        put("sourceKey", sid)
                        put("source_id", sid)
                        put("typeId", typeId)
                        put("type_id", typeId)
                        put("page", page)
                    })
                }.getOrNull()
            }
            val parsed = v2ParseItems(res, sid, sname)
            if (append) {
                val existingIds = vodItems.mapTo(HashSet()) { it.id }
                vodItems = vodItems + parsed.filter { existingIds.add(it.id) }
            } else {
                vodItems = parsed
            }
            currentPage = page
            loading = false
            loadingMore = false
        }
    }

    fun openVodDetail(item: VodItem) {
        onOpenDetail(VodDetail(item.id, item.title, item.poster, "", item.sourceKey, emptyList()))
        onDetailLoadingChange(true)
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    SolisNative.call("cms_detail", JSONObject().apply {
                        put("source_id", item.sourceKey)
                        put("sourceKey", item.sourceKey)
                        put("vod_id", item.id)
                        put("id", item.id)
                    })
                }.getOrNull()
            }
            onOpenDetail(v2ParseDetail(res, item))
            onDetailLoadingChange(false)
        }
    }

    LaunchedEffect(Unit) {
        historyItems = withContext(Dispatchers.IO) { PlayerPrefs.listWatchHistory(context).take(10) }
        val loaded = v2LoadSources()
        sources = loaded
        if (loaded.isNotEmpty()) {
            val last = PlayerPrefs.getLastSourceKey(context)
            val chosen = if (!last.isNullOrBlank() && loaded.any { it.key == last }) last else loaded.first().key
            selectedSourceKey = chosen
            loadSourceHome(chosen)
        }
    }

    // 底部双列并发测速切源弹窗
    if (showSourceSwitcher) {
        val filtered = remember(sources, sourceQuery) {
            val q = sourceQuery.trim().lowercase()
            if (q.isEmpty()) sources else sources.filter {
                it.name.lowercase().contains(q) || it.group.lowercase().contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = { showSourceSwitcher = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("资源线路切换 (${sources.size})", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Surface(
                        shape = CircleShape,
                        color = cs.primary.copy(alpha = 0.16f),
                        modifier = Modifier.clickable(enabled = !testingLatency) {
                            scope.launch {
                                testingLatency = true
                                val batch = filtered.take(16)
                                withContext(Dispatchers.IO) {
                                    coroutineScope {
                                        batch.map { src ->
                                            async {
                                                val t0 = System.currentTimeMillis()
                                                val ok = runCatching {
                                                    val r = SolisNative.call("cms_home", JSONObject().apply {
                                                        put("source_id", src.key)
                                                        put("sourceKey", src.key)
                                                    })
                                                    r != null && r.toString().length > 20
                                                }.getOrDefault(false)
                                                val dt = if (ok) (System.currentTimeMillis() - t0).coerceAtLeast(1L) else -1L
                                                withContext(Dispatchers.Main) { latencyMap[src.key] = dt }
                                            }
                                        }.awaitAll()
                                    }
                                }
                                testingLatency = false
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = cs.primary, modifier = Modifier.size(14.dp))
                            Text(if (testingLatency) "测速中..." else "并发测速", color = cs.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = sourceQuery,
                        onValueChange = { sourceQuery = it },
                        placeholder = { Text("筛选线路名称或分组", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier.height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val rows = filtered.chunked(2)
                        items(rows) { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { src ->
                                    val active = src.key == selectedSourceKey
                                    val ms = latencyMap[src.key]
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (active) cs.primary.copy(alpha = 0.22f) else cs.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, if (active) cs.primary else cs.outline.copy(alpha = 0.2f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                selectedSourceKey = src.key
                                                PlayerPrefs.setLastSourceKey(context, src.key)
                                                showSourceSwitcher = false
                                                vodItems = emptyList()
                                                loadSourceHome(src.key)
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = src.name,
                                                fontSize = 13.sp,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (active) cs.primary else cs.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(src.group, fontSize = 10.sp, color = cs.onSurfaceVariant, maxLines = 1, modifier = Modifier.weight(1f))
                                                if (ms != null) {
                                                    val col = when {
                                                        ms < 0 -> Color(0xFFEF4444)
                                                        ms < 450 -> Color(0xFF10B981)
                                                        else -> Color(0xFFF59E0B)
                                                    }
                                                    Text(if (ms < 0) "超时" else "${ms}ms", fontSize = 10.sp, color = col, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSourceSwitcher = false }) { Text("关闭") }
            }
        )
    }

    val heroItems = remember(vodItems) { vodItems.filter { it.poster.isNotBlank() }.take(6) }
    val activeSourceName = sources.firstOrNull { it.key == selectedSourceKey }?.name ?: "暂无订阅源"
    val cols = posterColumns.coerceIn(2, 6)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. 全出血沉浸式 Hero 轮播
        if (heroItems.isNotEmpty() && selectedTypeId == null) {
            item(key = "v2_hero_banner") {
                val pagerState = rememberPagerState(pageCount = { heroItems.size })
                LaunchedEffect(heroItems.size) {
                    if (heroItems.size > 1) {
                        while (true) {
                            delay(6000L)
                            val next = (pagerState.currentPage + 1) % heroItems.size
                            pagerState.animateScrollToPage(next)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isTv) 290.dp else 356.dp)
                ) {
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                        val item = heroItems[page]
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { openVodDetail(item) }
                        ) {
                            AsyncImage(
                                model = v2CleanPoster(item.poster),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.45f),
                                                Color.Transparent,
                                                cs.background.copy(alpha = 0.85f),
                                                cs.background
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 18.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (item.remarks.isNotBlank()) {
                                        Surface(shape = CircleShape, color = cs.primary.copy(alpha = 0.88f)) {
                                            Text(
                                                text = item.remarks,
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.52f)) {
                                        Text(
                                            text = activeSourceName,
                                            color = Color.White.copy(alpha = 0.9f),
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = cs.primary,
                                        modifier = Modifier.clickable { openVodDetail(item) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("立即观看", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                    }
                                    SolisLiquidGlassSurface(
                                        shape = CircleShape,
                                        elevation = 4.dp,
                                        modifier = Modifier.clickable { onNavigateToSearch(item.title) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.Search, contentDescription = null, tint = cs.onSurface, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("全网搜", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 指示器胶囊
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 18.dp, bottom = 22.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        repeat(heroItems.size) { idx ->
                            val sel = pagerState.currentPage == idx
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(if (sel) 18.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (sel) cs.primary else Color.White.copy(alpha = 0.45f))
                            )
                        }
                    }
                }
            }
        } else {
            item { Spacer(Modifier.height(54.dp)) }
        }

        // 2. 线路快捷控制条（支持一键并发测速换源）
        item(key = "v2_source_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SolisLiquidGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    elevation = 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showSourceSwitcher = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "当前线路：$activeSourceName",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text("切源/测速", fontSize = 11.sp, color = cs.primary, fontWeight = FontWeight.Bold)
                    }
                }
                SolisLiquidGlassSurface(
                    shape = CircleShape,
                    elevation = 4.dp,
                    modifier = Modifier
                        .size(40.dp)
                        .clickable {
                            if (selectedSourceKey.isNotBlank()) {
                                loadSourceHome(selectedSourceKey, forceRefresh = true)
                                Toast.makeText(context, "正在刷新线路内容...", Toast.LENGTH_SHORT).show()
                            }
                        }
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = cs.primary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 3. 继续观看（带真实进度条）
        if (historyItems.isNotEmpty() && selectedTypeId == null) {
            item(key = "v2_continue_watching") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                        Text("继续观看", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(historyItems, key = { "${it.sourceKey}_${it.vodId}_${it.watchedAt}" }) { h ->
                            val frac = if (h.durationMs > 0L) (h.positionMs.toFloat() / h.durationMs.toFloat()).coerceIn(0.04f, 1f) else 0.12f
                            SolisLiquidGlassSurface(
                                shape = RoundedCornerShape(16.dp),
                                elevation = 4.dp,
                                modifier = Modifier
                                    .width(188.dp)
                                    .clickable {
                                        onPlayVod(
                                            PlayerSession(
                                                title = if (h.episodeName.isNotBlank()) "${h.title} - ${h.episodeName}" else h.title,
                                                isLive = false,
                                                sourceKey = h.sourceKey,
                                                vodId = h.vodId,
                                                routeName = h.routeName,
                                                episodes = listOf(VodEpisode(h.episodeName.ifBlank { "正片" }, h.episodeUrl)),
                                                currentIndex = 0,
                                                directUrl = h.episodeUrl,
                                                poster = h.poster
                                            )
                                        )
                                    }
                            ) {
                                Column {
                                    Box(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                                        AsyncImage(
                                            model = v2CleanPoster(h.poster),
                                            contentDescription = h.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                                        )
                                        if (h.episodeName.isNotBlank()) {
                                            Text(
                                                text = h.episodeName,
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(8.dp)
                                            )
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { frac },
                                        modifier = Modifier.fillMaxWidth().height(3.dp),
                                        color = cs.primary,
                                        trackColor = cs.surfaceVariant
                                    )
                                    Text(
                                        text = h.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. 分类胶囊条
        if (classes.isNotEmpty()) {
            item(key = "v2_category_chips") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        val active = selectedTypeId == null
                        Surface(
                            shape = CircleShape,
                            color = if (active) cs.primary else cs.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.clickable {
                                if (selectedTypeId != null) loadSourceHome(selectedSourceKey)
                            }
                        ) {
                            Text(
                                text = "精选推荐",
                                color = if (active) cs.onPrimary else cs.onSurface,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                    items(classes, key = { it.typeId }) { cls ->
                        val active = selectedTypeId == cls.typeId
                        Surface(
                            shape = CircleShape,
                            color = if (active) cs.primary else cs.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.clickable {
                                selectedTypeId = cls.typeId
                                loadCategory(cls.typeId, page = 1, append = false)
                            }
                        ) {
                            Text(
                                text = cls.typeName,
                                color = if (active) cs.onPrimary else cs.onSurface,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5. 海报墙（支持 6 种原创海报进场特效）
        if (loading && vodItems.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = cs.primary)
                }
            }
        } else if (vodItems.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (sources.isEmpty()) "请点击右上角「+ 订阅」导入 TVBox 接口或连接 Emby/网盘" else "该分类暂无内容，可点击上方切源",
                        color = cs.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            val rows = vodItems.chunked(cols)
            itemsIndexed(rows, key = { idx, row -> "${selectedSourceKey}_${selectedTypeId}_${idx}_${row.firstOrNull()?.id}" }) { rowIdx, rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEachIndexed { colIdx, item ->
                        V2PosterCard(
                            item = item,
                            staggerIndex = (rowIdx * cols + colIdx) % 8,
                            onClick = { openVodDetail(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(cols - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }

            if (selectedTypeId != null) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = CircleShape,
                            color = cs.primary.copy(alpha = 0.16f),
                            modifier = Modifier.clickable(enabled = !loadingMore) {
                                loadCategory(selectedTypeId!!, page = currentPage + 1, append = true)
                            }
                        ) {
                            Text(
                                text = if (loadingMore) "正在加载更多..." else "加载下一页",
                                color = cs.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun V2PosterCard(
    item: VodItem,
    staggerIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = SolisV2Prefs.posterEntrance
    val anim = remember(item.id, style) { Animatable(if (style == SolisPosterEntrance.NONE) 1f else 0f) }
    LaunchedEffect(item.id, style) {
        if (style != SolisPosterEntrance.NONE) {
            delay((staggerIndex * 28L).coerceAtMost(180L))
            anim.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
    }
    val t = anim.value
    val cs = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .graphicsLayer {
                when (style) {
                    SolisPosterEntrance.NONE -> {}
                    SolisPosterEntrance.LUMEN_RISE -> {
                        alpha = t
                        translationY = (1f - t) * 28f
                    }
                    SolisPosterEntrance.AURORA_CASCADE -> {
                        alpha = t
                        translationY = (1f - t) * 42f
                        translationX = (1f - t) * 12f
                    }
                    SolisPosterEntrance.CINEMA_ZOOM -> {
                        alpha = t
                        scaleX = 0.86f + 0.14f * t
                        scaleY = 0.86f + 0.14f * t
                    }
                    SolisPosterEntrance.OBSIDIAN_FLIP -> {
                        alpha = t
                        rotationY = (1f - t) * 28f
                    }
                    SolisPosterEntrance.SPRING_WAVE -> {
                        alpha = t
                        scaleX = 0.82f + 0.18f * t
                        scaleY = 0.82f + 0.18f * t
                        translationY = (1f - t) * 18f
                    }
                }
            }
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(RoundedCornerShape(15.dp))
                .background(cs.surfaceVariant.copy(alpha = 0.45f))
                .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(15.dp))
        ) {
            AsyncImage(
                model = v2CleanPoster(item.poster),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (item.remarks.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.remarks,
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Text(
            text = item.title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = cs.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
