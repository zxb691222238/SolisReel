package com.solisreel.android.v2

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import java.util.concurrent.ConcurrentHashMap

@OptIn(UnstableApi::class)
object SolisEnginePrewarm {

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var warmedVodPlayer: ExoPlayer? = null
    @Volatile
    private var warmedLivePlayer: ExoPlayer? = null

    private fun buildCodecSelector(): MediaCodecSelector =
        MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val primary = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            if (primary.isNotEmpty()) {
                primary
            } else if (mimeType == MimeTypes.VIDEO_DOLBY_VISION) {
                MediaCodecSelector.DEFAULT.getDecoderInfos(
                    MimeTypes.VIDEO_H265,
                    requiresSecureDecoder,
                    requiresTunnelingDecoder
                )
            } else {
                emptyList()
            }
        }

    fun buildFreshPlayer(
        context: Context,
        isLive: Boolean,
        enableTunneling: Boolean = false
    ): ExoPlayer {
        val appCtx = context.applicationContext
        val loadControl = if (isLive) {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(10_000, 26_000, 280, 1_200)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        } else {
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(25_000, 110_000, 650, 3_000)
                .setPrioritizeTimeOverSizeThresholds(true)
                .build()
        }
        val renderersFactory = DefaultRenderersFactory(appCtx)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)
            .setMediaCodecSelector(buildCodecSelector())

        val trackSelector = DefaultTrackSelector(appCtx).apply {
            if (enableTunneling) {
                setParameters(buildUponParameters().setTunnelingEnabled(true))
            }
        }
        return ExoPlayer.Builder(appCtx, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
    }

    fun warmUp(context: Context) {
        if (!SolisV2Prefs.prewarmEnabled) return
        val appCtx = context.applicationContext
        val tunneling = SolisV2Prefs.tunnelingEnabled
        mainHandler.post {
            runCatching {
                if (warmedVodPlayer == null) {
                    warmedVodPlayer = buildFreshPlayer(appCtx, isLive = false, enableTunneling = tunneling)
                }
            }
        }
        mainHandler.postDelayed({
            runCatching {
                if (warmedLivePlayer == null) {
                    warmedLivePlayer = buildFreshPlayer(appCtx, isLive = true, enableTunneling = tunneling)
                }
            }
        }, 450L)
    }

    fun acquire(context: Context, isLive: Boolean): ExoPlayer {
        val tunneling = SolisV2Prefs.tunnelingEnabled
        val existing = if (SolisV2Prefs.prewarmEnabled) {
            if (isLive) {
                val p = warmedLivePlayer
                warmedLivePlayer = null
                p
            } else {
                val p = warmedVodPlayer
                warmedVodPlayer = null
                p
            }
        } else {
            null
        }
        if (SolisV2Prefs.prewarmEnabled) {
            val appCtx = context.applicationContext
            mainHandler.postDelayed({
                runCatching {
                    if (isLive && warmedLivePlayer == null) {
                        warmedLivePlayer = buildFreshPlayer(appCtx, isLive = true, enableTunneling = tunneling)
                    } else if (!isLive && warmedVodPlayer == null) {
                        warmedVodPlayer = buildFreshPlayer(appCtx, isLive = false, enableTunneling = tunneling)
                    }
                }
            }, 600L)
        }
        return existing ?: buildFreshPlayer(context, isLive = isLive, enableTunneling = tunneling)
    }

    fun releasePool() {
        mainHandler.post {
            runCatching { warmedVodPlayer?.release() }
            runCatching { warmedLivePlayer?.release() }
            warmedVodPlayer = null
            warmedLivePlayer = null
        }
    }
}

object SolisNextEpPreloader {
    data class CachedResolved(
        val url: String,
        val headers: Map<String, String>,
        val timestampMs: Long = System.currentTimeMillis()
    )

    private const val TTL_MS = 15 * 60 * 1000L
    private val cache = ConcurrentHashMap<String, CachedResolved>()

    fun put(key: String, url: String, headers: Map<String, String>) {
        if (key.isBlank() || url.isBlank()) return
        if (cache.size > 64) cache.clear()
        cache[key] = CachedResolved(url, headers)
    }

    fun get(key: String): CachedResolved? {
        val hit = cache[key] ?: return null
        if (System.currentTimeMillis() - hit.timestampMs > TTL_MS) {
            cache.remove(key)
            return null
        }
        return hit
    }

    fun clear() = cache.clear()
}

object SolisM3u8Purifier {
    private val adHostKeywords = listOf(
        "/ad/", "/ads/", "adts", "advert", "guanggao", "promo", "sponsor"
    )

    fun purify(m3u8Text: String): String {
        if (!SolisV2Prefs.m3u8AdFilterEnabled) return m3u8Text
        if (!m3u8Text.contains("#EXT-X-DISCONTINUITY")) return m3u8Text
        val lines = m3u8Text.lines()
        val out = ArrayList<String>(lines.size)
        var i = 0
        var skippingAdBlock = false
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            if (trimmed == "#EXT-X-DISCONTINUITY") {
                val lookahead = lines.subList((i + 1).coerceAtMost(lines.size), (i + 10).coerceAtMost(lines.size))
                val hasAdUrl = lookahead.any { l ->
                    val lower = l.lowercase()
                    !lower.startsWith("#") && adHostKeywords.any { lower.contains(it) }
                }
                if (hasAdUrl) {
                    skippingAdBlock = true
                    i++
                    continue
                } else if (skippingAdBlock) {
                    skippingAdBlock = false
                    i++
                    continue
                }
            }
            if (!skippingAdBlock) {
                out.add(line)
            }
            i++
        }
        return out.joinToString("\n")
    }
}

object SolisMediaBadgeExtractor {

    data class SpecBadge(
        val label: String,
        val highlight: Boolean = false
    )

    @OptIn(UnstableApi::class)
    fun extract(tracks: Tracks?, width: Int, height: Int, titleHint: String = ""): List<SpecBadge> {
        val result = mutableListOf<SpecBadge>()
        val maxDim = maxOf(width, height)
        when {
            maxDim >= 7000 -> result.add(SpecBadge("8K UHD", highlight = true))
            maxDim >= 3500 -> result.add(SpecBadge("4K UHD", highlight = true))
            maxDim >= 2400 -> result.add(SpecBadge("2K QHD", highlight = true))
            maxDim >= 1800 -> result.add(SpecBadge("1080P"))
            maxDim >= 1200 -> result.add(SpecBadge("720P"))
        }

        var hasDv = false
        var hasHdr = false
        var videoCodec = ""
        var audioBadge = ""
        var fpsBadge = ""

        tracks?.groups?.forEach { group ->
            if (!group.isSelected) return@forEach
            for (idx in 0 until group.length) {
                if (!group.isTrackSelected(idx)) continue
                val fmt = group.getTrackFormat(idx)
                val mime = fmt.sampleMimeType.orEmpty().lowercase()
                val codecs = fmt.codecs.orEmpty().lowercase()

                if (group.type == C.TRACK_TYPE_VIDEO) {
                    if (mime == MimeTypes.VIDEO_DOLBY_VISION || codecs.startsWith("dvhe") || codecs.startsWith("dvh1")) {
                        hasDv = true
                    }
                    val colorTransfer = fmt.colorInfo?.colorTransfer ?: C.INDEX_UNSET
                    if (colorTransfer == C.COLOR_TRANSFER_ST2084 || colorTransfer == C.COLOR_TRANSFER_HLG) {
                        hasHdr = true
                    }
                    videoCodec = when {
                        mime.contains("av01") || codecs.startsWith("av01") -> "AV1"
                        mime.contains("hevc") || codecs.startsWith("hvc1") || codecs.startsWith("hev1") -> "HEVC"
                        mime.contains("avc") || codecs.startsWith("avc1") -> "H.264"
                        mime.contains("vp9") -> "VP9"
                        else -> videoCodec
                    }
                    if (fmt.frameRate >= 58f) {
                        fpsBadge = "${fmt.frameRate.toInt()}fps"
                    }
                } else if (group.type == C.TRACK_TYPE_AUDIO) {
                    audioBadge = when {
                        mime.contains("eac3-joc") || codecs.contains("ec+3") -> "Atmos"
                        mime.contains("truehd") -> "TrueHD"
                        mime.contains("dts") -> "DTS"
                        mime.contains("eac3") || mime.contains("ac3") -> "Dolby"
                        mime.contains("flac") -> "FLAC"
                        mime.contains("opus") -> "Opus"
                        mime.contains("mp4a") -> "AAC"
                        else -> audioBadge
                    }
                }
            }
        }

        val hintLower = titleHint.lowercase()
        if (!hasDv && (hintLower.contains("dolby vision") || hintLower.contains("杜比视界"))) {
            hasDv = true
        }
        if (hasDv) result.add(SpecBadge("Dolby Vision", highlight = true))
        else if (hasHdr) result.add(SpecBadge("HDR", highlight = true))

        if (videoCodec.isNotBlank()) result.add(SpecBadge(videoCodec))
        if (fpsBadge.isNotBlank()) result.add(SpecBadge(fpsBadge))
        if (audioBadge.isNotBlank()) result.add(SpecBadge(audioBadge, highlight = audioBadge == "Atmos" || audioBadge == "TrueHD"))

        return result.distinctBy { it.label }.take(5)
    }
}
