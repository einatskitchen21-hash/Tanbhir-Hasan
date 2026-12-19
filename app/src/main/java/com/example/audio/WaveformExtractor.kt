package com.example.audio

import com.example.model.DialogueSegment
import com.example.model.ProductionMode
import com.example.model.Scene
import com.example.model.SceneTransitionStyle
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Deterministic timeline placement for a single dialogue segment, computed identically
 * for both the multitrack UI timeline and the audio stitcher so playhead sync is frame-accurate.
 */
data class TimelineClip(
    val segment: DialogueSegment,
    val startMs: Long,
    val endMs: Long,
    val effectiveDurationMs: Long,
    val gapAfterMs: Long,
    val hasRealAudio: Boolean
)

data class TimelineSceneBlock(
    val sceneOrder: Int,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val transitionAfterMs: Long,
    val musicTrackId: String?,
    val sfxCueId: String?
)

data class TimelineLayout(
    val clips: List<TimelineClip>,
    val sceneBlocks: List<TimelineSceneBlock>,
    val transitionMarkersMs: List<Long>,
    val totalDurationMs: Long
)

object WaveformExtractor {
    private val cache = ConcurrentHashMap<String, FloatArray>()

    fun transitionGapMs(style: SceneTransitionStyle): Long = when (style) {
        SceneTransitionStyle.NONE -> 0L
        SceneTransitionStyle.SOFT_PAUSE -> 850L
        SceneTransitionStyle.WHOOSH -> 700L
        SceneTransitionStyle.CHIME -> 900L
        SceneTransitionStyle.SUB_DROP -> 850L
    }

    fun parsePauseMs(tag: String): Long {
        val lower = tag.lowercase()
        val msMatch = Regex("(\\d+)\\s*ms").find(lower)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (msMatch != null) return msMatch.coerceIn(80L, 4000L)
        val secMatch = Regex("(\\d+(?:\\.\\d+)?)\\s*s").find(lower)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        if (secMatch != null) return (secMatch * 1000.0).toLong().coerceIn(80L, 4000L)
        return when {
            "breath" in lower -> 260L
            "long" in lower -> 900L
            "dramatic" in lower -> 1200L
            else -> 360L
        }
    }

    /**
     * Reads actual 16-bit PCM amplitudes from a WAV file and buckets them into normalized
     * peak bars (0f..1f) for crisp broadcast waveform rendering. Thread-safe and cached.
     */
    fun extractWavPeaks(
        filePath: String?,
        bucketCount: Int = 64,
        trimStartMs: Long = 0L,
        trimEndMs: Long = 0L
    ): FloatArray {
        if (filePath.isNullOrBlank()) return FloatArray(0)
        val file = File(filePath)
        if (!file.exists() || file.length() < 44L) return FloatArray(0)
        val key = "${file.absolutePath}|${file.lastModified()}|${file.length()}|$bucketCount|$trimStartMs|$trimEndMs"
        cache[key]?.let { return it }

        val peaks = try {
            extractWavPeaksFromBytes(file.readBytes(), bucketCount, trimStartMs, trimEndMs)
        } catch (_: Exception) {
            FloatArray(0)
        }
        if (peaks.isNotEmpty()) {
            if (cache.size > 160) cache.clear()
            cache[key] = peaks
        }
        return peaks
    }

    fun extractWavPeaksFromBytes(
        wavBytes: ByteArray,
        bucketCount: Int,
        trimStartMs: Long = 0L,
        trimEndMs: Long = 0L
    ): FloatArray {
        if (wavBytes.size < 44 || bucketCount <= 0) return FloatArray(0)
        if (wavBytes[0] != 'R'.code.toByte() || wavBytes[1] != 'I'.code.toByte()) return FloatArray(0)

        val buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
        val channels = buf.getShort(22).toInt().coerceAtLeast(1)
        val sampleRate = buf.getInt(24).coerceAtLeast(8000)
        val bitsPerSample = buf.getShort(34).toInt().coerceAtLeast(8)
        val bytesPerSample = (bitsPerSample / 8).coerceAtLeast(1)
        val frameBytes = channels * bytesPerSample

        var offset = 12
        var dataOffset = -1
        var dataSize = 0
        while (offset + 8 <= wavBytes.size) {
            val id = String(wavBytes, offset, 4, Charsets.US_ASCII)
            val size = buf.getInt(offset + 4).coerceAtLeast(0)
            if (id == "data") {
                dataOffset = offset + 8
                dataSize = min(size, wavBytes.size - dataOffset).coerceAtLeast(0)
                break
            }
            offset += 8 + size
            if (size % 2 == 1) offset++
        }
        if (dataOffset < 0 || dataSize <= 0) return FloatArray(0)

        val totalFrames = dataSize / frameBytes
        if (totalFrames <= 0) return FloatArray(0)

        val startFrame = ((trimStartMs / 1000.0) * sampleRate).toInt().coerceIn(0, (totalFrames - 1).coerceAtLeast(0))
        val endTrimFrames = ((trimEndMs / 1000.0) * sampleRate).toInt().coerceAtLeast(0)
        val endFrame = (totalFrames - endTrimFrames).coerceIn(startFrame + 1, totalFrames)
        val activeFrames = (endFrame - startFrame).coerceAtLeast(1)

        val peaks = FloatArray(bucketCount)
        var maxPeak = 0.001f

        for (b in 0 until bucketCount) {
            val f0 = startFrame + ((b.toLong() * activeFrames) / bucketCount).toInt()
            val f1 = startFrame + ((((b + 1).toLong() * activeFrames) / bucketCount).toInt()).coerceAtLeast(f0 + 1)
            val step = max(1, (f1 - f0) / 32)
            var peak = 0f
            var f = f0
            while (f < f1 && f < endFrame) {
                val pos = dataOffset + f * frameBytes
                if (pos + 1 < wavBytes.size && bytesPerSample == 2) {
                    val sample = buf.getShort(pos).toInt()
                    val mag = abs(sample) / 32768f
                    if (mag > peak) peak = mag
                }
                f += step
            }
            peaks[b] = peak
            if (peak > maxPeak) maxPeak = peak
        }

        // Light display normalization so quiet spoken whispers remain readable
        val scale = if (maxPeak > 0.05f) (0.94f / maxPeak).coerceAtMost(1.8f) else 1f
        for (i in peaks.indices) {
            peaks[i] = (peaks[i] * scale).coerceIn(0.04f, 1f)
        }
        return peaks
    }

    /**
     * Generates a lightweight deterministic envelope for unrendered music preview lanes.
     */
    fun generateMusicPreviewEnvelope(trackId: String, bucketCount: Int): FloatArray {
        if (bucketCount <= 0) return FloatArray(0)
        val seed = abs(trackId.hashCode()) % 17
        return FloatArray(bucketCount) { i ->
            val t = i.toFloat() / bucketCount.coerceAtLeast(1)
            val swell = 0.45f + 0.35f * kotlin.math.sin((t * 14f + seed) * Math.PI / 4.0).toFloat().let { abs(it) }
            val shimmer = 0.12f * abs(kotlin.math.sin(i * 1.3 + seed).toFloat())
            (swell + shimmer).coerceIn(0.15f, 0.92f)
        }
    }

    /**
     * Builds the exact synchronized multitrack timeline matching AudioProcessingService.
     */
    fun computeTimelineLayout(
        scenes: List<Scene>,
        segments: List<DialogueSegment>,
        productionMode: ProductionMode,
        transitionStyle: SceneTransitionStyle,
        segmentCrossfadeMs: Long = 28L
    ): TimelineLayout {
        val sortedSegs = segments.sortedBy { it.orderIndex }
        if (sortedSegs.isEmpty()) {
            return TimelineLayout(emptyList(), emptyList(), emptyList(), 0L)
        }
        val sceneByOrder = scenes.associateBy { it.orderIndex.toInt() }
        val transGap = transitionGapMs(transitionStyle)
        val clips = mutableListOf<TimelineClip>()
        val sceneBlocks = mutableListOf<TimelineSceneBlock>()
        val transitionMarkers = mutableListOf<Long>()

        var cursorMs = 0L
        var currentSceneOrder = sortedSegs.first().sceneOrder.toInt()
        var currentSceneStart = 0L

        for ((idx, seg) in sortedSegs.withIndex()) {
            val segSceneOrder = seg.sceneOrder.toInt()
            if (segSceneOrder != currentSceneOrder) {
                val prevScene = sceneByOrder[currentSceneOrder]
                val gapToInsert = if (productionMode == ProductionMode.CINEMATIC && transGap > 0) {
                    transitionMarkers.add(cursorMs + transGap / 2)
                    transGap
                } else if (transitionStyle == SceneTransitionStyle.SOFT_PAUSE) {
                    transGap
                } else {
                    0L
                }
                sceneBlocks.add(
                    TimelineSceneBlock(
                        sceneOrder = currentSceneOrder,
                        title = prevScene?.title ?: "Scene ${currentSceneOrder + 1}",
                        startMs = currentSceneStart,
                        endMs = cursorMs + gapToInsert,
                        transitionAfterMs = gapToInsert,
                        musicTrackId = prevScene?.musicTrackId,
                        sfxCueId = prevScene?.sfxCueId
                    )
                )
                cursorMs += gapToInsert
                currentSceneOrder = segSceneOrder
                currentSceneStart = cursorMs
            }

            val hasAudio = !seg.localAudioPath.isNullOrBlank() && File(seg.localAudioPath).exists()
            val rawDuration = if (seg.durationMs > 0L) {
                seg.durationMs
            } else {
                // Estimate spoken duration when pending (~14 chars/sec) so layout stays legible
                ((seg.text.length / 14.0) * 1000.0).toLong().coerceIn(1200L, 12_000L)
            }
            val effectiveDur = (rawDuration - seg.trimStartMs - seg.trimEndMs).coerceAtLeast(180L)
            val pauseMs = parsePauseMs(seg.pauseTag)
            val start = cursorMs
            val end = start + effectiveDur
            clips.add(
                TimelineClip(
                    segment = seg,
                    startMs = start,
                    endMs = end,
                    effectiveDurationMs = effectiveDur,
                    gapAfterMs = pauseMs,
                    hasRealAudio = hasAudio
                )
            )
            val nextSameScene = sortedSegs.getOrNull(idx + 1)?.sceneOrder?.toInt() == segSceneOrder
            val overlap = if (nextSameScene && pauseMs <= 120L) min(segmentCrossfadeMs, effectiveDur / 4) else 0L
            cursorMs = end + pauseMs - overlap
        }

        val tailMs = if (productionMode == ProductionMode.CINEMATIC) 2000L else 500L
        val totalMs = cursorMs + tailMs
        val lastScene = sceneByOrder[currentSceneOrder]
        sceneBlocks.add(
            TimelineSceneBlock(
                sceneOrder = currentSceneOrder,
                title = lastScene?.title ?: "Scene ${currentSceneOrder + 1}",
                startMs = currentSceneStart,
                endMs = totalMs,
                transitionAfterMs = 0L,
                musicTrackId = lastScene?.musicTrackId,
                sfxCueId = lastScene?.sfxCueId
            )
        )

        return TimelineLayout(
            clips = clips,
            sceneBlocks = sceneBlocks,
            transitionMarkersMs = transitionMarkers,
            totalDurationMs = totalMs
        )
    }

    fun invalidateCache() {
        cache.clear()
    }
}
