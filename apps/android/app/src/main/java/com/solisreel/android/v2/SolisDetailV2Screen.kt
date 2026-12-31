package com.solisreel.android.v2

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.solisreel.android.FavoriteVod
import com.solisreel.android.PlayerPrefs
import com.solisreel.android.SolisMpvView
import com.solisreel.android.VodDetail
import com.solisreel.android.VodEpisode
import com.solisreel.android.buildPosterRequest
import com.solisreel.android.core.SolisNative
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject; private fun computeCommonEpisodePrefix(names: List<String>): String { if (names.size < 3) return ""; val first = names.first(); var prefixLen = first.length; for (i in 1 until names.size) { val other = names[i]; val maxLen = minOf(prefixLen, other.length); var j = 0; while (j < maxLen && first[j] == other[j]) { j++ }; prefixLen = j; if (prefixLen == 0) return "" }; val rawPrefix = first.substring(0, prefixLen); val sepIdx = rawPrefix.indexOfLast { it == ' ' || it == '-' || it == '_' || it == '/' || it == 92.toChar() || it == ')' || it == '）' || it == ']' || it == '】' }; return if (sepIdx >= 0) rawPrefix.substring(0, sepIdx + 1) else "" }; private fun extractEpisodeNumber(rawTitle: String, fallbackIndex: Int, commonPrefix: String = ""): Int { var core = if (commonPrefix.isNotEmpty() && rawTitle.startsWith(commonPrefix)) rawTitle.removePrefix(commonPrefix) else rawTitle; val beforeBrackets = core; core = core.replace(Regex("""\[[^\]]*\]"""), " ").replace(Regex("""【[^】]*】"""), " ").replace(Regex("""\([^)]*\)"""), " ").replace(Regex("""（[^）]*）"""), " ").replace(Regex("""【[^】]*$"""), " ").replace(Regex("""\[[^\]]*$"""), " ").trim(); if (core.contains('/') || core.contains(92.toChar())) { core = core.substringAfterLast('/').substringAfterLast(92.toChar()) }; core = core.replace(Regex("""(?:全|共|更新至第?|更至第?|连载至第?)\s*0*\d{1,4}\s*[集话話期回]"""), " ").trim(); if (core.isBlank()) { core = beforeBrackets.replace('[', ' ').replace(']', ' ').replace('【', ' ').replace('】', ' ').replace('(', ' ').replace(')', ' ').replace('（', ' ').replace('）', ' ').trim() }; val headPatterns = listOf(Regex("""S\d{1,2}\s*E0*(\d{1,4})(?!\d)""", RegexOption.IGNORE_CASE), Regex("""^\s*E[Pp]?0*(\d{1,4})(?=\.(?:mp4|mkv|avi|ts|flv|mov|webm|rmvb|m4v|wmv)\b|[\s._\-]|$)""", RegexOption.IGNORE_CASE), Regex("""^\s*0*(\d{1,4})(?=\.(?:mp4|mkv|avi|ts|flv|mov|webm|rmvb|m4v|wmv)\b)""", RegexOption.IGNORE_CASE)); for (p in headPatterns) { val n = p.find(core)?.groupValues?.getOrNull(1)?.toIntOrNull(); if (n != null && n > 0) return n }; core = core.replace(Regex("""\.(?:mp4|mkv|avi|ts|flv|mov|webm|rmvb|m4v|wmv)\b""", RegexOption.IGNORE_CASE), " ").replace('_', ' ').trim(); val noiseSpec = """4K|2K|8K|2160P|1080P|720P|480P|60FPS|120FPS|HDR10|HDR|HEVC|H265|H264|X265|X264|10BIT|8BIT|DDP5\.1|5\.1|7\.1"""; val beforeNoise = core; core = core.replace(Regex("""(?<!\d)\d{1,4}\s*-\s*(?:$noiseSpec)\b""", RegexOption.IGNORE_CASE), " ").replace(Regex("""\d+(?:\.\d+)?\s*(?:TB|GB|MB|KB|G|M)\b""", RegexOption.IGNORE_CASE), " ").replace(Regex("""\b(?:$noiseSpec)\b""", RegexOption.IGNORE_CASE), " ").replace(Regex("""(?<!\d)\d{1,4}\s*[-~～]\s*\d{1,4}(?!\d)"""), " ").replace(Regex("""(?<!\d)(?:19|20)\d{2}[.\-/年]\d{1,2}[.\-/月]\d{1,2}日?(?!\d)"""), " ").replace(Regex("""(?<!\d)\d{1,2}[.\-]\d{1,2}(?!\d)"""), " ").replace(Regex("""(?<!\d)(?:19|20)\d{2}(?!\d)"""), " ").replace(Regex("""第\s*\d{1,2}\s*季"""), " ").replace(Regex("""\bS0*\d{1,2}(?!\s*E\d)\b""", RegexOption.IGNORE_CASE), " ").trim(); if (core.isBlank()) { core = beforeNoise }; val patterns = listOf(Regex("""第\s*0*(\d{1,4})\s*[集话話期回]"""), Regex("""(?:^|[^A-Za-z])E[Pp]?0*(\d{1,4})(?!\d)""", RegexOption.IGNORE_CASE), Regex("""(?<!\d)0*(\d{1,4})\s*[集话話期回]""")); for (p in patterns) { val n = p.find(core)?.groupValues?.getOrNull(1)?.toIntOrNull(); if (n != null && n > 0) return n }; val bare = Regex("""(?<!\d)0*(\d{1,4})(?!\d)""").findAll(core).mapNotNull { it.groupValues[1].toIntOrNull() }.filter { it > 0 }.lastOrNull(); return bare ?: (fallbackIndex + 1) }; private fun extractEpisodeBadge(rawTitle: String, fallbackIndex: Int, commonPrefix: String = ""): String { val core = rawTitle.replace(Regex("""[\[\【][^\]\】]*[\]\】]"""), " ").trim().ifBlank { rawTitle.trim() }; val special = listOf("预告", "先导", "番外", "特辑", "彩蛋", "花絮", "片花", "特别篇", "剧场版", "总集篇", "特典", "前传", "电影版", "OVA", "SP").firstOrNull { core.contains(it, ignoreCase = true) }; if (special != null) return special; val epNum = extractEpisodeNumber(rawTitle, fallbackIndex, commonPrefix); return "第${epNum}集" }

@Composable
fun SolisDetailV2Screen(
    detail: VodDetail,
    isLoadingRoutes: Boolean,
    onBack: () -> Unit,
    onPlayEpisode: (routeName: String, episodes: List<VodEpisode>, episodeIndex: Int) -> Unit,
    onQuickSearch: (String) -> Unit
) {
    val ctx = LocalContext.current
    remember(ctx) { SolisMediaEnricher.init(ctx); true }
    val v2Theme = LocalSolisV2Theme.current; val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var enriched by remember(detail.title) { mutableStateOf<EnrichedMediaMeta?>(null) }
    var selectedRouteIndex by remember(detail.id) { mutableIntStateOf(0) }
    var isThumbMode by remember(detail.id) { mutableStateOf(true) }
    var reverseOrder by remember(detail.id) { mutableStateOf(false) }
    var plotExpanded by remember(detail.id) { mutableStateOf(false) }
    var isFav by remember(detail.id, detail.sourceKey) {
        mutableStateOf(PlayerPrefs.isFavorite(ctx, detail.sourceKey, detail.id))
    }

    val historyItem = remember(detail.id, detail.sourceKey) {
        runCatching {
            PlayerPrefs.listWatchHistory(ctx).firstOrNull {
                it.vodId == detail.id && it.sourceKey == detail.sourceKey
            }
        }.getOrNull()
    }

    var isInlinePreviewActive by remember(detail.id) { mutableStateOf(false) }
    var previewLoading by remember(detail.id) { mutableStateOf(false) }
    var previewUrl by remember(detail.id) { mutableStateOf("") }
    var previewHeaders by remember(detail.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var previewMuted by remember(detail.id) { mutableStateOf(false) }
    var previewUseMpv by remember(detail.id) { mutableStateOf(false) }
    var previewNonce by remember(detail.id) { mutableIntStateOf(0) }
    var activeEpisodeIdx by remember(detail.id) { mutableIntStateOf(0) }; var previewClipIndex by remember(detail.id) { mutableIntStateOf(0) }; var previewClipRemainingSec by remember(detail.id) { mutableIntStateOf(60) }; var previewSeekDone by remember(detail.id) { mutableStateOf(false) }

    val isShortDrama = remember(detail.sourceKey, detail.title, detail.routes, detail.description) {
        val shortRe = Regex("""(短剧|红果|微剧|河马剧场|点众|番茄短剧|快手短剧|抖音短剧|星芽|九州短剧|麦芽短剧)""")
        shortRe.containsMatchIn(detail.sourceKey) ||
            shortRe.containsMatchIn(detail.title) ||
            detail.routes.any { shortRe.containsMatchIn(it.name) } ||
            ((detail.routes.maxOfOrNull { it.episodes.size } ?: 0) >= 60 && detail.routes.any { it.name.contains("短") })
    }
    val detailPreferAnime = !isShortDrama && ((detail.routes.maxOfOrNull { it.episodes.size } ?: 0) > 45 || detail.title.contains("动画") || detail.title.contains("动漫") || detail.description.contains("动画") || detail.description.contains("动漫") || Regex("""(番剧|年番|慕兰之战)""").containsMatchIn(detail.title))
    LaunchedEffect(detail.title, detailPreferAnime, isShortDrama) {
        if (detail.title.isBlank() || isShortDrama) {
            enriched = null
            return@LaunchedEffect
        }
        val fetched = withContext(Dispatchers.IO) {
            var res = runCatching { SolisMediaEnricher.enrich(detail.title, preferAnime = detailPreferAnime, platformHint = detail.description) }.getOrNull()
            if (res == null || (res.cast.isEmpty() && res.stills.isEmpty())) {
                kotlinx.coroutines.delay(700L)
                res = runCatching { SolisMediaEnricher.enrich(detail.title, preferAnime = detailPreferAnime, platformHint = detail.description) }.getOrNull() ?: res
            }
            res
        }
        if (fetched != null) {
            enriched = fetched
        }
    }

    val safeRouteIndex = selectedRouteIndex.coerceIn(0, (detail.routes.size - 1).coerceAtLeast(0))
    val currentRoute = detail.routes.getOrNull(safeRouteIndex)
    val rawEpisodes = currentRoute?.episodes.orEmpty()
    val displayEpisodes = remember(rawEpisodes, reverseOrder) {
        if (reverseOrder) rawEpisodes.reversed() else rawEpisodes
    }

    val workingPoster = remember(detail.title, isShortDrama) { if (isShortDrama) "" else SolisMediaEnricher.lookupWorkingPoster(detail.title).orEmpty() }
    val backdropCandidates = remember(enriched?.backdropUrl, enriched?.posterUrl, workingPoster, detail.poster) {
        val doubanRe = Regex("""https?://img[1239]\.doubanio\.com""", RegexOption.IGNORE_CASE)
        buildList {
            listOf(enriched?.backdropUrl.orEmpty(), enriched?.posterUrl.orEmpty(), workingPoster, detail.poster)
                .filter { it.isNotBlank() }
                .forEach { raw ->
                    add(raw)
                    if (raw.contains("doubanio.com", ignoreCase = true) && doubanRe.containsMatchIn(raw)) {
                        listOf("img3", "img1", "img2", "img9").forEach { host -> add(raw.replace(doubanRe, "https://" + host + ".doubanio.com")) }; val szRe = Regex("""/(l|l_ratio_poster|s_ratio_poster|m_ratio_poster)/""", RegexOption.IGNORE_CASE); if (raw.contains("/l/", ignoreCase = true) || raw.contains("/l_ratio_poster/", ignoreCase = true) || raw.contains("view/photo/", ignoreCase = true)) { val l = raw.replace(szRe, "/l/"); if (l != raw) { listOf("img3", "img1").forEach { host -> add(l.replace(doubanRe, "https://" + host + ".doubanio.com")) } }; val m = raw.replace(szRe, "/m_ratio_poster/"); if (m != raw) { listOf("img3", "img1").forEach { host -> add(m.replace(doubanRe, "https://" + host + ".doubanio.com")) } } }
                    }
                }
        }.distinct()
    }
    val posterCandidates = remember(enriched?.posterUrl, workingPoster, detail.poster, enriched?.backdropUrl) {
        val doubanRe = Regex("""https?://img[1239]\.doubanio\.com""", RegexOption.IGNORE_CASE)
        buildList {
            listOf(enriched?.posterUrl.orEmpty(), workingPoster, detail.poster, enriched?.backdropUrl.orEmpty())
                .filter { it.isNotBlank() }
                .forEach { raw ->
                    add(raw)
                    if (raw.contains("doubanio.com", ignoreCase = true) && doubanRe.containsMatchIn(raw)) {
                        listOf("img3", "img1", "img2", "img9").forEach { host -> add(raw.replace(doubanRe, "https://" + host + ".doubanio.com")) }; val szRe = Regex("""/(l|l_ratio_poster|s_ratio_poster|m_ratio_poster)/""", RegexOption.IGNORE_CASE); if (raw.contains("/l/", ignoreCase = true) || raw.contains("/l_ratio_poster/", ignoreCase = true) || raw.contains("view/photo/", ignoreCase = true)) { val l = raw.replace(szRe, "/l/"); if (l != raw) { listOf("img3", "img1").forEach { host -> add(l.replace(doubanRe, "https://" + host + ".doubanio.com")) } }; val m = raw.replace(szRe, "/m_ratio_poster/"); if (m != raw) { listOf("img3", "img1").forEach { host -> add(m.replace(doubanRe, "https://" + host + ".doubanio.com")) } } }
                    }
                }
        }.distinct()
    }
    var backdropIdx by remember(backdropCandidates) { mutableIntStateOf(0) }
    var posterIdx by remember(posterCandidates) { mutableIntStateOf(0) }
    val effectiveBackdrop = backdropCandidates.getOrNull(backdropIdx).orEmpty()
    val effectivePoster = posterCandidates.getOrNull(posterIdx).orEmpty()
    val effectivePlot = remember(enriched?.summary, detail.description) { val raw = enriched?.summary.orEmpty().ifBlank { detail.description }; raw.replace(Regex("<[^>]*>"), "").replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace(Regex("\\s+"), " ").trim() }
    val stills = enriched?.stills.orEmpty(); var episodePage by remember(selectedRouteIndex, reverseOrder) { mutableIntStateOf(0) }; val pageSize = 50; val pageCount = (displayEpisodes.size + pageSize - 1) / pageSize; val safePage = episodePage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)); val pageEpisodes = displayEpisodes.drop(safePage * pageSize).take(pageSize); val commonEpPrefix = remember(rawEpisodes) { computeCommonEpisodePrefix(rawEpisodes.mapIndexed { idx, ep -> SolisMediaEnricher.cleanEpisodeLabel(ep.name, idx).title }) }

    val heroParallax by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                (listState.firstVisibleItemScrollOffset * 0.42f).coerceIn(0f, 360f)
            } else 360f
        }
    }

    val exoPlayer = remember(ctx) {
        ExoPlayer.Builder(ctx).build().apply {
            playWhenReady = true
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (previewUrl.isNotBlank() && !previewUseMpv) {
                    previewUseMpv = true
                    previewNonce += 1
                    exoPlayer.stop()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            runCatching { exoPlayer.release() }
        }
    }

    LaunchedEffect(isInlinePreviewActive, previewUrl, previewHeaders, previewUseMpv) {
        if (!isInlinePreviewActive || previewUrl.isBlank()) {
            exoPlayer.stop()
            return@LaunchedEffect
        }
        if (previewUseMpv) {
            exoPlayer.stop()
            return@LaunchedEffect
        }
        runCatching {
            val ua = previewHeaders["User-Agent"] ?: previewHeaders["user-agent"]
                ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36"
            val httpFactory = DefaultHttpDataSource.Factory()
                .setUserAgent(ua)
                .setAllowCrossProtocolRedirects(true)
                .setDefaultRequestProperties(previewHeaders)
            val mediaSource = DefaultMediaSourceFactory(httpFactory)
                .createMediaSource(MediaItem.fromUri(previewUrl))
            exoPlayer.setMediaSource(mediaSource)
            exoPlayer.volume = if (previewMuted) 0f else 1f
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }.onFailure {
            previewUseMpv = true
            previewNonce += 1
        }
        delay(3200L)
        if (isInlinePreviewActive && !previewUseMpv && exoPlayer.videoSize.width == 0 && previewUrl.isNotBlank()) {
            previewUseMpv = true
            previewNonce += 1
            exoPlayer.stop()
        }
    }

    LaunchedEffect(previewMuted, previewUseMpv) {
        if (!previewUseMpv) exoPlayer.volume = if (previewMuted) 0f else 1f
    }

    LaunchedEffect(isInlinePreviewActive, previewUrl, previewUseMpv, previewClipIndex) { if (!isInlinePreviewActive || previewUrl.isBlank() || previewUseMpv) return@LaunchedEffect; previewSeekDone = false; val fracs = listOf(0.28f, 0.48f, 0.66f); repeat(25) { if (!isInlinePreviewActive || previewUseMpv || previewSeekDone) return@LaunchedEffect; val dur = exoPlayer.duration; if (dur > 300_000L) { val targetMs = (dur * fracs[previewClipIndex % fracs.size]).toLong().coerceIn(90_000L, dur - 65_000L); exoPlayer.seekTo(targetMs); previewSeekDone = true; return@LaunchedEffect } else if (dur > 180_000L) { exoPlayer.seekTo((dur * 0.25f).toLong()); previewSeekDone = true; return@LaunchedEffect }; delay(300L) } }; LaunchedEffect(isInlinePreviewActive, previewLoading, previewClipIndex) { if (!isInlinePreviewActive || previewLoading) return@LaunchedEffect; previewClipRemainingSec = 60; while (isInlinePreviewActive && previewClipRemainingSec > 0) { delay(1000L); previewClipRemainingSec -= 1 }; if (isInlinePreviewActive && previewClipRemainingSec <= 0) { isInlinePreviewActive = false; previewUrl = ""; exoPlayer.stop() } }; fun startInlinePreview(epIndex: Int) {
        val route = currentRoute ?: return
        val ep = route.episodes.getOrNull(epIndex) ?: return
        activeEpisodeIdx = epIndex
        isInlinePreviewActive = true
        previewLoading = true
        previewUseMpv = false; previewClipRemainingSec = 60; previewSeekDone = false
        scope.launch {
            val resolved = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = JSONObject().apply {
                        put("sourceKey", detail.sourceKey)
                        put("vodId", detail.id)
                        put("flag", route.name)
                        put("url", ep.url)
                    }
                    val raw = SolisNative.call("resolve_play", payload)
                    val obj: JSONObject? = when (raw) {
                        is JSONObject -> raw
                        is String -> {
                            val trimmed = raw.trim()
                            if (trimmed.startsWith("{")) runCatching { JSONObject(trimmed) }.getOrNull()
                            else if (trimmed.startsWith("http")) JSONObject().put("url", trimmed)
                            else null
                        }
                        else -> null
                    }
                    val url = obj?.optString("url").orEmpty().ifBlank {
                        if (ep.url.startsWith("http")) ep.url else ""
                    }
                    val headers = mutableMapOf<String, String>()
                    val hObj = obj?.optJSONObject("header") ?: obj?.optJSONObject("headers")
                    if (hObj != null) {
                        val keys = hObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = hObj.optString(k, "")
                            if (v.isNotBlank()) headers[k] = v
                        }
                    }
                    val ua = obj?.optString("ua", "").orEmpty()
                    if (ua.isNotBlank() && !headers.containsKey("User-Agent")) {
                        headers["User-Agent"] = ua
                    }
                    url to headers.toMap()
                }.getOrNull()
            }
            previewLoading = false
            val u = resolved?.first.orEmpty()
            if (u.isNotBlank()) {
                previewUrl = u
                previewHeaders = resolved?.second.orEmpty()
                previewNonce += 1
            } else {
                isInlinePreviewActive = false
                Toast.makeText(ctx, "当前线路暂不支持内嵌片段预览，可切换线路或点击立即播放", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val favScale by animateFloatAsState(
        targetValue = if (isFav) 1.16f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "fav_bounce"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(v2Theme.bgBase)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
            item(key = "cinema_hero_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(430.dp)
                ) {
                    if (isInlinePreviewActive) { Box(modifier = Modifier.fillMaxSize().background(Color.Black)) { if (previewUseMpv && previewUrl.isNotBlank()) { AndroidView(factory = { context -> SolisMpvView(context).apply { initializeSafe(); setResizeMode(0) } }, update = { view -> view.setVolumePercent(if (previewMuted) 0f else 100f); view.loadMediaIfChanged(nonce = previewNonce, url = previewUrl, userAgent = previewHeaders["User-Agent"], headers = previewHeaders, preferDvMapping = false, preferSwDecode = false, startPositionMs = listOf(360_000L, 780_000L, 1_260_000L)[previewClipIndex % 3]) }, onRelease = { it.destroySafe() }, modifier = Modifier.fillMaxSize()) } else { AndroidView(factory = { context -> PlayerView(context).apply { useController = false; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT; player = exoPlayer } }, modifier = Modifier.fillMaxSize()) }; Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.65f), modifier = Modifier.align(Alignment.TopStart).padding(16.dp)) { Text("● 片段预览 · 剩余 ${previewClipRemainingSec}s", color = SolisV2Colors.AccentCyan, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) }; Row(modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.72f), border = BorderStroke(0.8.dp, SolisV2Colors.AccentCyan.copy(alpha = 0.55f)), modifier = Modifier.clickable { previewClipIndex += 1; previewClipRemainingSec = 60; if (previewUseMpv) previewNonce += 1 }) { Text("换个片段", color = SolisV2Colors.AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) }; Surface(shape = RoundedCornerShape(999.dp), color = SolisV2Colors.AccentCyan.copy(alpha = 0.9f), modifier = Modifier.clickable { isInlinePreviewActive = false; previewUrl = ""; exoPlayer.stop(); currentRoute?.let { r -> onPlayEpisode(r.name, r.episodes, activeEpisodeIdx) } }) { Text("全屏看全片", color = Color(0xFF04101C), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) }; Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.72f), border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.3f)), modifier = Modifier.clickable { isInlinePreviewActive = false; previewUrl = ""; exoPlayer.stop() }) { Text("停止", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) } }; if (previewLoading) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { SolisCinemaLoadingPill(text = "正在缓冲预览…") } } } } else Crossfade(
                        targetState = effectiveBackdrop,
                        animationSpec = tween(520),
                        label = "detail_backdrop_fade",
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationY = heroParallax
                                val s = 1f + (heroParallax / 2400f)
                                scaleX = s
                                scaleY = s
                            }
                    ) { bgUrl ->
                        if (bgUrl.isNotBlank()) {
                            val req = remember(bgUrl) { buildHighResImageRequest(ctx, bgUrl, isHero = true, skipUrlUpgrade = bgUrl.contains("/m_ratio_poster/", ignoreCase = true) || bgUrl.contains("/view/photo/l/", ignoreCase = true)) }
                            AsyncImage(
                                model = req,
                                contentDescription = detail.title,
                                contentScale = ContentScale.Crop,
                                onError = { if (backdropIdx + 1 < backdropCandidates.size) backdropIdx += 1 },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF1D2436), Color(0xFF0A0D14))
                                        )
                                    )
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = if (v2Theme.isLight) 0.32f else 0.45f),
                                    0.28f to Color.Black.copy(alpha = 0.14f),
                                    0.64f to (if (v2Theme.isLight) Color.Black.copy(alpha = 0.42f) else Color(0xFF06070B).copy(alpha = 0.78f)),
                                    0.88f to v2Theme.bgBase.copy(alpha = 0.94f),
                                    1.0f to v2Theme.bgBase
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        SolisV2Colors.AccentCyan.copy(alpha = 0.16f),
                                        Color.Transparent
                                    ),
                                    radius = 700f
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(108.dp)
                                .height(156.dp)
                                .shadow(18.dp, RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    1.dp,
                                    Brush.verticalGradient(
                                        listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.08f))
                                    ),
                                    RoundedCornerShape(14.dp)
                                )
                                .background(Color(0xFF161A24))
                        ) {
                            if (effectivePoster.isNotBlank()) {
                                val posterReq = remember(effectivePoster) { buildHighResImageRequest(ctx, effectivePoster, isHero = false, skipUrlUpgrade = effectivePoster.contains("/m_ratio_poster/", ignoreCase = true) || effectivePoster.contains("/view/photo/l/", ignoreCase = true)) }
                                AsyncImage(
                                    model = posterReq,
                                    contentDescription = detail.title,
                                    contentScale = ContentScale.Crop,
                                    onSuccess = { if ((effectivePoster.contains("doubanio.com", ignoreCase = true) || effectivePoster.contains("tmdb.org", ignoreCase = true) || effectivePoster.contains("meituan.net", ignoreCase = true)) && !effectivePoster.contains("default_large", ignoreCase = true) && !effectivePoster.contains("tv_default", ignoreCase = true)) SolisMediaEnricher.rememberWorkingPoster(detail.title, effectivePoster) },
                                    onError = { if (posterIdx + 1 < posterCandidates.size) posterIdx += 1 },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                SolisShimmerBox(modifier = Modifier.fillMaxSize(), cornerRadius = 14.dp)
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = detail.title,
                                color = Color.White,
                                fontSize = 22.sp,
                                lineHeight = 27.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val rating = enriched?.rating.orEmpty()
                                if (rating.isNotBlank() && rating != "0" && rating != "0.0") {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFFFC107).copy(alpha = 0.22f),
                                        border = BorderStroke(0.8.dp, Color(0xFFFFD54F).copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = "★ $rating",
                                            color = Color(0xFFFFDF7E),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                enriched?.year?.takeIf { it.isNotBlank() }?.let { y ->
                                    DetailMetaChip(y)
                                }
                                enriched?.area?.takeIf { it.isNotBlank() }?.let { a ->
                                    DetailMetaChip(a)
                                }
                            }

                            val genres = enriched?.genres.orEmpty().take(3)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                genres.forEach { g -> DetailMetaChip(g) }
                                if (genres.isEmpty() && !isLoadingRoutes) {
                                    DetailMetaChip("${detail.routes.size} 条线路 · 共 ${rawEpisodes.size} 集")
                                }
                            } 
if (effectivePlot.isNotBlank()) { Column(modifier = Modifier.fillMaxWidth().animateContentSize(animationSpec = tween(220)).clickable { plotExpanded = !plotExpanded }, verticalArrangement = Arrangement.spacedBy(2.dp)) { Text(text = effectivePlot, color = SolisV2Colors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, maxLines = if (plotExpanded) 12 else 3, overflow = TextOverflow.Ellipsis); Text(text = if (plotExpanded) "收起" else "展开", color = SolisV2Colors.AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.End)) } }
                        }
                    }
                }
            }

            item(key = "cinema_action_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hasPlayable = currentRoute != null && currentRoute.episodes.isNotEmpty()
                    val resumeLabel = if (historyItem != null) {
                        "继续 · ${SolisMediaEnricher.cleanContinueSubtitle(historyItem.episodeName)}"
                    } else {
                        "立即播放"
                    }

                    CinemaBounceButton(
                        modifier = Modifier
                            .weight(1.45f)
                            .height(48.dp),
                        enabled = hasPlayable || !isLoadingRoutes,
                        onClick = {
                            if (hasPlayable && currentRoute != null) {
                                val targetIdx = if (historyItem != null) {
                                    currentRoute.episodes.indexOfFirst { it.name == historyItem.episodeName }.takeIf { it >= 0 } ?: 0
                                } else 0
                                isInlinePreviewActive = false; previewUrl = ""; exoPlayer.stop(); onPlayEpisode(currentRoute.name, currentRoute.episodes, targetIdx)
                            } else {
                                onQuickSearch(detail.title)
                            }
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(v2Theme.accentPrimary, v2Theme.accentSecondary)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasPlayable) Icons.Rounded.PlayArrow else Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = if (v2Theme.isLight) Color.White else Color(0xFF04101C),
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (hasPlayable) resumeLabel else "全网聚搜",
                                    color = if (v2Theme.isLight) Color.White else Color(0xFF04101C),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (hasPlayable) {
                        CinemaBounceButton(
                            modifier = Modifier
                                .weight(0.95f)
                                .height(48.dp),
                            onClick = {
                                if (isInlinePreviewActive) isInlinePreviewActive = false
                                else startInlinePreview(activeEpisodeIdx)
                            }
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(16.dp),
                                color = if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(0.9.dp, if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.20f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (isInlinePreviewActive) Icons.Rounded.Close else Icons.Rounded.VideoLibrary,
                                        contentDescription = null,
                                        tint = if (v2Theme.isLight) v2Theme.textPrimary else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = if (isInlinePreviewActive) "停止" else "预览",
                                        color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    CinemaBounceButton(
                        modifier = Modifier.size(48.dp),
                        onClick = { onQuickSearch(detail.title) }
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(16.dp),
                            color = if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(0.9.dp, if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.20f))
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "全网聚搜",
                                    tint = if (v2Theme.isLight) v2Theme.textPrimary else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            val castList = enriched?.cast.orEmpty(); if (castList.isNotEmpty()) { item(key = "cast_avatar_strip") { Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(text = "演职员", color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold); Text(text = "点击搜同演员作品", color = SolisV2Colors.TextMuted, fontSize = 11.sp) }; LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(castList.take(12)) { member -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp).clickable { onQuickSearch(member.name) }) { Box(modifier = Modifier.size(62.dp).clip(CircleShape).border(1.2.dp, if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.24f), CircleShape).background(if (v2Theme.isLight) v2Theme.cardBg else Color(0xFF1A202E)), contentAlignment = Alignment.Center) { if (member.avatarUrl.isNotBlank()) { val req = remember(member.avatarUrl) { buildHighResImageRequest(ctx, member.avatarUrl, isHero = false) }; AsyncImage(model = req, contentDescription = member.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) } else { Text(text = member.name.take(1), color = SolisV2Colors.AccentCyan, fontSize = 20.sp, fontWeight = FontWeight.Bold) } }; Spacer(Modifier.height(6.dp)); Text(text = member.name, color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center); val cleanRole = remember(member.role) { val raw = member.role.replace(Regex("\\b(Director|Actor|Actress|Voice|Writer|Producer)\\b", RegexOption.IGNORE_CASE), "").replace(Regex("[()（）/·,，]+"), " ").replace(Regex("\\s+"), " ").trim(); val shiIdx = raw.indexOf("饰"); when { shiIdx >= 0 -> { val charPart = raw.substring(shiIdx + 1).trim(); if (charPart.isNotBlank()) "饰 $charPart" else "演员" }; raw in listOf("导演", "演员", "配音", "编剧", "主演", "制片", "制片人", "监制", "原创", "特别出演", "友情出演") -> raw; raw.isBlank() -> ""; else -> "饰 $raw" } }; Text(text = cleanRole, color = SolisV2Colors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) } } } } } } 
item(key = "inline_preview_card") {
                AnimatedVisibility(
                    visible = false,
                    enter = expandVertically(tween(300)) + fadeIn(tween(240)),
                    exit = shrinkVertically(tween(220)) + fadeOut(tween(180))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                            .background(Color.Black)
                    ) {
                        if (previewUseMpv && previewUrl.isNotBlank()) {
                            AndroidView(
                                factory = { context ->
                                    SolisMpvView(context).apply {
                                        initializeSafe()
                                        setResizeMode(0)
                                    }
                                },
                                update = { view ->
                                    view.setVolumePercent(if (previewMuted) 0f else 100f)
                                    view.loadMediaIfChanged(
                                        nonce = previewNonce,
                                        url = previewUrl,
                                        userAgent = previewHeaders["User-Agent"],
                                        headers = previewHeaders,
                                        preferDvMapping = false,
                                        preferSwDecode = false,
                                        startPositionMs = listOf(360_000L, 780_000L, 1_260_000L)[previewClipIndex % 3]
                                    )
                                },
                                onRelease = { it.destroySafe() },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            AndroidView(
                                factory = { context ->
                                    PlayerView(context).apply {
                                        useController = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                        player = exoPlayer
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.65f), modifier = Modifier.align(Alignment.TopStart).padding(10.dp)) { Text("● 片段预览 · 剩余 ${previewClipRemainingSec}s", color = SolisV2Colors.AccentCyan, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) }; Row(modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.72f), border = BorderStroke(0.8.dp, SolisV2Colors.AccentCyan.copy(alpha = 0.55f)), modifier = Modifier.clickable { previewClipIndex += 1; previewClipRemainingSec = 60; if (previewUseMpv) previewNonce += 1 }) { Text("换个片段", color = SolisV2Colors.AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) }; Surface(shape = RoundedCornerShape(999.dp), color = SolisV2Colors.AccentCyan.copy(alpha = 0.9f), modifier = Modifier.clickable { isInlinePreviewActive = false; previewUrl = ""; exoPlayer.stop(); currentRoute?.let { r -> onPlayEpisode(r.name, r.episodes, activeEpisodeIdx) } }) { Text("全屏看全片", color = Color(0xFF04101C), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) }; Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.72f), border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.3f)), modifier = Modifier.clickable { isInlinePreviewActive = false; previewUrl = ""; exoPlayer.stop() }) { Text("停止", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) } }; if (previewLoading) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                SolisCinemaLoadingPill(text = "正在缓冲预览…")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (previewUseMpv) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.Black.copy(alpha = 0.6f)
                                ) {
                                    Text(
                                        "MPV",
                                        color = SolisV2Colors.AccentCyan,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .size(32.dp)
                                    .clickable { previewMuted = !previewMuted }
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (previewMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                        contentDescription = "静音切换",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .size(32.dp)
                                    .clickable {
                                        isInlinePreviewActive = false
                                        currentRoute?.let { r ->
                                            onPlayEpisode(r.name, r.episodes, activeEpisodeIdx)
                                        }
                                    }
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Fullscreen,
                                        contentDescription = "全屏播放",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isLoadingRoutes) {
                item(key = "routes_shimmer_loading") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SolisCinemaLoadingPill(text = "正在解析线路与剧集…")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(3) {
                                SolisShimmerBox(
                                    modifier = Modifier
                                        .width(88.dp)
                                        .height(34.dp),
                                    cornerRadius = 12.dp
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(2) {
                                SolisShimmerBox(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(16f / 9f),
                                    cornerRadius = 14.dp
                                )
                            }
                        }
                    }
                }
            } else if (detail.routes.isEmpty()) {
                item(key = "zero_route_smart_fallback") {
                    SolisLiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        cornerRadius = 20.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "当前推荐源暂无可播直链",
                                color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "豆瓣推荐或分享类片单通常仅提供影片信息，点击下方一键聚搜全网 4K / 网盘 / 高清直链",
                                color = SolisV2Colors.TextSecondary,
                                fontSize = 12.5.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 18.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            CinemaBounceButton(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                onClick = { onQuickSearch(detail.title) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(SolisV2Colors.AccentCyan, Color(0xFF4F8BFF))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = Color(0xFF04101C),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "一键全网聚搜可播片源",
                                            color = Color(0xFF04101C),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "route_selector_strip") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "播放线路 (${detail.routes.size})",
                                color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "共 ${rawEpisodes.size} 集",
                                color = SolisV2Colors.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(detail.routes) { idx, route ->
                                val selected = idx == safeRouteIndex
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) v2Theme.accentPrimary.copy(alpha = 0.18f)
                                    else (if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.08f)),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) v2Theme.accentPrimary.copy(alpha = 0.78f)
                                        else (if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.12f))
                                    ),
                                    modifier = Modifier.clickable { selectedRouteIndex = idx }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = route.name,
                                            color = if (selected) v2Theme.accentPrimary else (if (v2Theme.isLight) v2Theme.textPrimary else Color.White.copy(alpha = 0.86f)),
                                            fontSize = 12.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                        Text(
                                            text = "${route.episodes.size}",
                                            color = if (selected) SolisV2Colors.AccentCyan.copy(alpha = 0.8f) else SolisV2Colors.TextMuted,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "episode_section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "选集",
                            color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (v2Theme.isLight) v2Theme.cardBg else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(0.8.dp, if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.12f)),
                                modifier = Modifier.clickable { isThumbMode = !isThumbMode }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isThumbMode) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                        contentDescription = null,
                                        tint = SolisV2Colors.AccentCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isThumbMode) "缩略图" else "网格",
                                        color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (v2Theme.isLight) v2Theme.cardBg else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(0.8.dp, if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.12f)),
                                modifier = Modifier.clickable { reverseOrder = !reverseOrder }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = null,
                                        tint = if (v2Theme.isLight) v2Theme.textPrimary else Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (reverseOrder) "倒序" else "正序",
                                        color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White.copy(alpha = 0.9f),
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                if (displayEpisodes.size > 50) { item(key = "ep_page_bar_$safeRouteIndex-$reverseOrder") { LazyRow(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(pageCount) { pIdx -> val start = pIdx * pageSize + 1; val end = ((pIdx + 1) * pageSize).coerceAtMost(displayEpisodes.size); val selected = pIdx == safePage; Surface(shape = RoundedCornerShape(999.dp), color = if (selected) v2Theme.accentPrimary.copy(alpha = 0.18f) else (if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.08f)), border = BorderStroke(0.8.dp, if (selected) v2Theme.accentPrimary else (if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.14f))), modifier = Modifier.clickable { episodePage = pIdx }) { Text(text = "$start-$end", color = if (selected) v2Theme.accentPrimary else (if (v2Theme.isLight) v2Theme.textPrimary else Color.White.copy(alpha = 0.85f)), fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)) } } } } }; if (isThumbMode) {
                    val thumbRows = pageEpisodes.chunked(2)
                    itemsIndexed(thumbRows, key = { rIdx, _ -> "ep_thumb_row_$safeRouteIndex-$reverseOrder-$rIdx" }) { rIdx, pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEachIndexed { cIdx, ep ->
                                val dispIdx = safePage * pageSize + rIdx * 2 + cIdx
                                val origIdx = if (reverseOrder) (rawEpisodes.size - 1 - dispIdx) else dispIdx
                                val cleaned = remember(ep.name, origIdx) {
                                    SolisMediaEnricher.cleanEpisodeLabel(ep.name, origIdx)
                                }
                                val thumbUrl = remember(stills, effectiveBackdrop, effectivePoster, origIdx, cleaned.title, commonEpPrefix) {
                                    val epIdx = (extractEpisodeNumber(cleaned.title, origIdx, commonEpPrefix) - 1).takeIf { it >= 0 } ?: origIdx
                                    stills.getOrNull(epIdx)?.takeIf { it.isNotBlank() } ?: effectiveBackdrop.ifBlank { effectivePoster }
                                }
                                val isWatched = historyItem?.episodeName == ep.name

                                EpisodeThumbCard(
                                    modifier = Modifier.weight(1f).solisPosterEntrance(index = rIdx * 2 + cIdx, columns = 2, triggerKey = "${selectedRouteIndex}_${safePage}_$reverseOrder"),
                                    epNumber = extractEpisodeBadge(cleaned.title, origIdx, commonEpPrefix),
                                    title = cleaned.title,
                                    badge = cleaned.badge,
                                    thumbUrl = thumbUrl,
                                    fallbackUrls = remember(effectiveBackdrop, effectivePoster, workingPoster, detail.poster) {
                                        listOf(effectiveBackdrop, effectivePoster, workingPoster, detail.poster).filter { it.isNotBlank() }.distinct()
                                    },
                                    isActive = isWatched || (isInlinePreviewActive && activeEpisodeIdx == origIdx),
                                    onClick = {
                                        currentRoute?.let { r ->
                                            onPlayEpisode(r.name, r.episodes, origIdx)
                                        }
                                    }
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    val gridRows = pageEpisodes.chunked(3)
                    itemsIndexed(gridRows, key = { rIdx, _ -> "ep_grid_row_$safeRouteIndex-$reverseOrder-$rIdx" }) { rIdx, row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            row.forEachIndexed { cIdx, ep ->
                                val dispIdx = safePage * pageSize + rIdx * 3 + cIdx
                                val origIdx = if (reverseOrder) (rawEpisodes.size - 1 - dispIdx) else dispIdx
                                val cleaned = remember(ep.name, origIdx) {
                                    SolisMediaEnricher.cleanEpisodeLabel(ep.name, origIdx)
                                }
                                val isWatched = historyItem?.episodeName == ep.name

                                Surface(
                                    shape = RoundedCornerShape(13.dp),
                                    color = if (isWatched) v2Theme.accentPrimary.copy(alpha = 0.18f)
                                    else (if (v2Theme.isLight) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.08f)),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isWatched) v2Theme.accentPrimary.copy(alpha = 0.72f)
                                        else (if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.12f))
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            currentRoute?.let { r ->
                                                onPlayEpisode(r.name, r.episodes, origIdx)
                                            }
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = cleaned.title,
                                            color = if (isWatched) v2Theme.accentPrimary else (if (v2Theme.isLight) v2Theme.textPrimary else Color.White),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (cleaned.badge.isNotBlank()) {
                                            Text(
                                                text = cleaned.badge,
                                                color = SolisV2Colors.AccentCyan.copy(alpha = 0.85f),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            

            
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier
                    .size(40.dp)
                    .clickable { onBack() }
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                border = BorderStroke(
                    0.9.dp,
                    if (isFav) Color(0xFFFF5E7E).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .size(40.dp)
                    .graphicsLayer {
                        scaleX = favScale
                        scaleY = favScale
                    }
                    .clickable {
                        val nowFav = PlayerPrefs.toggleFavorite(
                            ctx,
                            FavoriteVod(
                                id = detail.id,
                                sourceKey = detail.sourceKey,
                                title = detail.title,
                                poster = effectivePoster,
                                savedAt = System.currentTimeMillis()
                            )
                        )
                        isFav = nowFav
                        Toast.makeText(ctx, if (nowFav) "已加入收藏" else "已取消收藏", Toast.LENGTH_SHORT).show()
                    }
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "收藏",
                        tint = if (isFav) Color(0xFFFF5E7E) else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeThumbCard(
    modifier: Modifier = Modifier,
    epNumber: String,
    title: String,
    badge: String,
    thumbUrl: String,
    fallbackUrls: List<String> = emptyList(),
    isActive: Boolean,
    onClick: () -> Unit
) {
    val ctx = LocalContext.current
    val v2Theme = LocalSolisV2Theme.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "ep_thumb_scale"
    )

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (isActive) 1.6.dp else 0.9.dp,
                    color = if (isActive) v2Theme.accentPrimary else (if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.14f)),
                    shape = RoundedCornerShape(14.dp)
                )
                .background(if (v2Theme.isLight) v2Theme.cardBg else Color(0xFF141822))
        ) {
            val thumbCandidates = remember(thumbUrl, fallbackUrls) {
                val doubanRe = Regex("""https?://img[1239]\.doubanio\.com""", RegexOption.IGNORE_CASE)
                buildList {
                    (listOf(thumbUrl) + fallbackUrls)
                        .filter { it.isNotBlank() }
                        .forEach { raw ->
                            add(raw)
                            if (raw.contains("doubanio.com", ignoreCase = true) && doubanRe.containsMatchIn(raw)) {
                                listOf("img3", "img1").forEach { host ->
                                    add(raw.replace(doubanRe, "https://" + host + ".doubanio.com"))
                                }
                            }
                        }
                }.distinct()
            }
            var thumbIdx by remember(thumbCandidates) { mutableIntStateOf(0) }
            val activeThumb = thumbCandidates.getOrNull(thumbIdx).orEmpty()
            if (activeThumb.isNotBlank()) {
                val req = remember(activeThumb) { buildHighResImageRequest(ctx, activeThumb, isHero = false) }
                AsyncImage(
                    model = req,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    onError = { if (thumbIdx + 1 < thumbCandidates.size) thumbIdx += 1 },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                SolisShimmerBox(modifier = Modifier.fillMaxSize(), cornerRadius = 14.dp)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.25f),
                            0.45f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.72f)
                        )
                    )
            )

            if (epNumber.isNotBlank()) {Surface(
                shape = RoundedCornerShape(7.dp),
                color = if (isActive) SolisV2Colors.AccentCyan.copy(alpha = 0.9f)
                else Color.Black.copy(alpha = 0.58f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
            ) {
                Text(
                    text = epNumber,
                    color = if (isActive) Color(0xFF04101C) else Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            } }

            if (badge.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color.Black.copy(alpha = 0.58f),
                    border = BorderStroke(0.6.dp, SolisV2Colors.AccentCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                ) {
                    Text(
                        text = badge,
                        color = SolisV2Colors.AccentCyan,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.45f),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.35f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(30.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(SolisV2Colors.AccentCyan)
                )
            }
        }

        Text(
            text = title,
            color = if (isActive) v2Theme.accentPrimary else (if (v2Theme.isLight) v2Theme.textPrimary else Color.White.copy(alpha = 0.92f)),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun DetailMetaChip(text: String) { val v2Theme = LocalSolisV2Theme.current;
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (v2Theme.isLight) v2Theme.cardBg else Color.White.copy(alpha = 0.12f),
        border = BorderStroke(0.6.dp, if (v2Theme.isLight) v2Theme.borderColor else Color.White.copy(alpha = 0.16f))
    ) {
        Text(
            text = text,
            color = if (v2Theme.isLight) v2Theme.textPrimary else Color.White.copy(alpha = 0.9f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun CinemaBounceButton(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "cinema_btn_bounce"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        content()
    }
}
