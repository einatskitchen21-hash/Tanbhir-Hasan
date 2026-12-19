package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import com.example.model.ExportFormat
import com.example.model.ProductionMode
import com.example.model.SceneTransitionStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

private const val TAG = "AudioProcessor"

data class WavInfo(
    val sampleRateHz: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val dataOffset: Int,
    val dataSizeBytes: Int,
    val durationMs: Long
)

data class SegmentMixInput(
    val wavFile: File,
    val pauseTag: String,
    val sceneOrder: Int = 0,
    val characterId: String = "",
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val clipGainDb: Double = 0.0,
    val fadeInMs: Long = 16L,
    val fadeOutMs: Long = 16L,
    val trackGain: Double = 1.0,
    val isMuted: Boolean = false
)

data class SceneMixSpec(
    val orderIndex: Int,
    val musicTrackId: String?,
    val sfxCueId: String?,
    val sfxVolumeMultiplier: Double = 1.0
)

data class MasterOutputResult(
    val masterFile: File,
    val voiceStemFile: File,
    val musicStemFile: File?,
    val sfxStemFile: File?,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val sampleRateHz: Int,
    val format: ExportFormat,
    val telemetry: MasteringTelemetry = MasteringTelemetry(-16.0, -1.0, -18.0, 0.0, 0.0)
)

class AudioProcessingService(
    private val context: Context,
    private val musicProvider: MusicProvider,
    private val sfxProvider: SoundEffectsProvider = StudioProceduralSfxProvider()
) {
    private val exportsDir: File by lazy {
        File(context.filesDir, "audioverse/exports").apply { mkdirs() }
    }
    private val stemsDir: File by lazy {
        File(context.filesDir, "audioverse/stems").apply { mkdirs() }
    }

    fun hasWavHeader(bytes: ByteArray): Boolean =
        bytes.size >= 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()

    fun parseWavInfo(bytes: ByteArray): WavInfo? {
        if (!hasWavHeader(bytes)) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val channels = buf.getShort(22).toInt().coerceAtLeast(1)
        val sampleRate = buf.getInt(24).coerceAtLeast(8000)
        val bitsPerSample = buf.getShort(34).toInt().coerceAtLeast(8)
        var offset = 12
        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(offset + 4).coerceAtLeast(0)
            if (chunkId == "data") {
                val dataOffset = offset + 8
                val safeSize = min(chunkSize, bytes.size - dataOffset).coerceAtLeast(0)
                val bytesPerSec = sampleRate * channels * (bitsPerSample / 8)
                val durationMs = if (bytesPerSec > 0) (safeSize.toLong() * 1000L) / bytesPerSec else 0L
                return WavInfo(sampleRate, channels, bitsPerSample, dataOffset, safeSize, durationMs)
            }
            offset += 8 + chunkSize
            if (chunkSize % 2 == 1) offset++
        }
        return null
    }

    fun inspectWavFile(file: File): WavInfo? {
        if (!file.exists() || file.length() < 44L) return null
        return parseWavInfo(file.readBytes())
    }

    fun extractMonoSamples(wavBytes: ByteArray, targetSampleRate: Int): ShortArray {
        val info = parseWavInfo(wavBytes) ?: return ShortArray(0)
        val buf = ByteBuffer.wrap(wavBytes, info.dataOffset, info.dataSizeBytes).order(ByteOrder.LITTLE_ENDIAN)
        val frameCount = info.dataSizeBytes / (info.channels * (info.bitsPerSample / 8))
        val mono = ShortArray(frameCount)
        for (i in 0 until frameCount) {
            var sum = 0
            for (c in 0 until info.channels) {
                if (buf.remaining() >= 2) {
                    sum += buf.short.toInt()
                }
            }
            mono[i] = (sum / info.channels).toShort()
        }
        return if (info.sampleRateHz == targetSampleRate) {
            mono
        } else {
            resampleMono(mono, info.sampleRateHz, targetSampleRate)
        }
    }

    fun resampleMono(input: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        if (input.isEmpty() || fromRate == toRate) return input
        val ratio = fromRate.toDouble() / toRate.toDouble()
        val outLen = ((input.size / ratio)).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val idx = pos.toInt().coerceIn(0, input.lastIndex)
            val next = (idx + 1).coerceIn(0, input.lastIndex)
            val frac = pos - idx
            out[i] = (input[idx] * (1.0 - frac) + input[next] * frac).toInt().toShort()
        }
        return out
    }

    fun wrapPcm16ToWav(
        rawPcm: ByteArray,
        sourceSampleRate: Int,
        channels: Int,
        targetSampleRate: Int
    ): ByteArray {
        val buf = ByteBuffer.wrap(rawPcm).order(ByteOrder.LITTLE_ENDIAN)
        val frames = rawPcm.size / (channels * 2)
        val mono = ShortArray(frames)
        for (i in 0 until frames) {
            var acc = 0
            for (c in 0 until channels) {
                if (buf.remaining() >= 2) acc += buf.short.toInt()
            }
            mono[i] = (acc / channels).toShort()
        }
        val resampled = resampleMono(mono, sourceSampleRate, targetSampleRate)
        return buildWavBytes(resampled, targetSampleRate, 1)
    }

    fun resampleWavBytesIfNeeded(wavBytes: ByteArray, targetSampleRate: Int): ByteArray {
        val info = parseWavInfo(wavBytes) ?: return wavBytes
        if (info.sampleRateHz == targetSampleRate && info.channels == 1) return wavBytes
        val mono = extractMonoSamples(wavBytes, targetSampleRate)
        return buildWavBytes(mono, targetSampleRate, 1)
    }

    /**
     * Applies pitch shifting (in semitones) and speaking speed scaling (0.6x..1.8x)
     * using linear resampling for pitch and Hann-windowed overlap-add (OLA) for tempo preservation.
     * No-op when rate is ~1.0 and pitchShift is ~0.0 so pristine Gemini TTS audio stays untouched.
     */
    fun applyPitchAndSpeedDsp(
        input: ShortArray,
        sampleRateHz: Int,
        speechRate: Double,
        pitchShiftSemitones: Double
    ): ShortArray {
        if (input.isEmpty()) return input
        val clampedRate = speechRate.coerceIn(0.6, 1.8)
        val clampedSemitones = pitchShiftSemitones.coerceIn(-6.0, 6.0)
        val needsPitch = abs(clampedSemitones) > 0.08
        val needsRate = abs(clampedRate - 1.0) > 0.02
        if (!needsPitch && !needsRate) return input

        // Pitch factor > 1 raises pitch (shortens wave); tempo compensation restores target duration.
        val pitchFactor = Math.pow(2.0, clampedSemitones / 12.0)
        val timeStretchRate = clampedRate / pitchFactor

        val stretched = if (abs(timeStretchRate - 1.0) > 0.015) {
            olaTimeStretch(input, sampleRateHz, timeStretchRate)
        } else {
            input
        }
        return if (needsPitch) {
            resampleByFactor(stretched, pitchFactor)
        } else {
            stretched
        }
    }

    fun applyPitchAndSpeedToWav(
        wavBytes: ByteArray,
        targetSampleRate: Int,
        speechRate: Double,
        pitchShiftSemitones: Double
    ): ByteArray {
        val mono = extractMonoSamples(wavBytes, targetSampleRate)
        if (mono.isEmpty()) return wavBytes
        val shaped = applyPitchAndSpeedDsp(mono, targetSampleRate, speechRate, pitchShiftSemitones)
        return buildWavBytes(shaped, targetSampleRate, 1)
    }

    private fun resampleByFactor(input: ShortArray, factor: Double): ShortArray {
        if (input.isEmpty() || abs(factor - 1.0) < 0.001) return input
        val outLen = (input.size / factor).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * factor
            val idx = pos.toInt().coerceIn(0, input.lastIndex)
            val next = (idx + 1).coerceIn(0, input.lastIndex)
            val frac = pos - idx
            val sample = input[idx] * (1.0 - frac) + input[next] * frac
            out[i] = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun olaTimeStretch(input: ShortArray, sampleRateHz: Int, rate: Double): ShortArray {
        // Window ~32ms with 50% Hann overlap for smooth speech preservation
        val windowSize = ((sampleRateHz * 0.032).toInt() / 2 * 2).coerceIn(256, 2048)
        if (input.size < windowSize * 2) return resampleByFactor(input, rate)
        val synthesisHop = windowSize / 2
        val analysisHop = (synthesisHop * rate).coerceAtLeast(1.0)
        val window = DoubleArray(windowSize) { i ->
            0.5 * (1.0 - kotlin.math.cos((2.0 * Math.PI * i) / (windowSize - 1)))
        }
        val estimatedOutFrames = (input.size / rate).toInt().coerceAtLeast(windowSize)
        val acc = DoubleArray(estimatedOutFrames + windowSize)
        val norm = DoubleArray(estimatedOutFrames + windowSize)

        var inPos = 0.0
        var outPos = 0
        while (inPos.toInt() + windowSize < input.size && outPos + windowSize < acc.size) {
            val startIn = inPos.toInt()
            for (i in 0 until windowSize) {
                val w = window[i]
                acc[outPos + i] += input[startIn + i] * w
                norm[outPos + i] += w
            }
            inPos += analysisHop
            outPos += synthesisHop
        }

        val finalLen = outPos.coerceAtLeast(1)
        val out = ShortArray(finalLen)
        for (i in 0 until finalLen) {
            val value = if (norm[i] > 0.01) acc[i] / norm[i] else acc[i]
            out[i] = value.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun buildWavBytes(samples: ShortArray, sampleRateHz: Int, channels: Int): ByteArray {
        val dataSize = samples.size * 2
        val totalSize = 44 + dataSize
        val out = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        out.put("RIFF".toByteArray(Charsets.US_ASCII))
        out.putInt(totalSize - 8)
        out.put("WAVE".toByteArray(Charsets.US_ASCII))
        out.put("fmt ".toByteArray(Charsets.US_ASCII))
        out.putInt(16)
        out.putShort(1) // PCM
        out.putShort(channels.toShort())
        out.putInt(sampleRateHz)
        out.putInt(sampleRateHz * channels * 2)
        out.putShort((channels * 2).toShort())
        out.putShort(16)
        out.put("data".toByteArray(Charsets.US_ASCII))
        out.putInt(dataSize)
        for (s in samples) out.putShort(s)
        return out.array()
    }

    fun parsePauseTagMs(tag: String): Long {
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
     * Full studio 3-stem multitrack stitching & broadcast mastering pipeline:
     * synchronized frame-accurate clip stitching (trim, clip gain, track mute/gain, Hann fades & overlap crossfades)
     * -> scene-aware music stem (equal-power crossfades & fade in/out)
     * -> SFX ambience & scene transition stem
     * -> envelope-following auto-ducking
     * -> MasteringDsp bus (80 Hz HPF + 3-band Biquad EQ + soft-knee compressor + ITU-R BS.1770 LUFS norm + true-peak limiter)
     * -> isolated Voice/Music/SFX stems + verified WAV, AAC/M4A, or pure-Java LAME MP3 master.
     */
    suspend fun masterProduction(
        projectId: String,
        segmentWavFiles: List<Pair<File, String>>, // (wavFile, pauseTag)
        productionMode: ProductionMode,
        musicTrackId: String?,
        voiceVolume: Double,
        musicVolume: Double,
        duckingEnabled: Boolean,
        sampleRateHz: Int,
        exportFormat: ExportFormat,
        segmentInputs: List<SegmentMixInput>? = null,
        sceneSpecs: List<SceneMixSpec> = emptyList(),
        sfxVolume: Double = 0.45,
        duckingDepth: Double = 0.72,
        fadeInMs: Long = 2000L,
        fadeOutMs: Long = 3000L,
        crossfadeMs: Long = 1200L,
        sceneTransitionStyle: SceneTransitionStyle = SceneTransitionStyle.WHOOSH,
        autoMusicByScene: Boolean = true,
        masteringParams: MasteringParams = MasteringParams(),
        musicMuted: Boolean = false,
        sfxMuted: Boolean = false
    ): Result<MasterOutputResult> = withContext(Dispatchers.IO) {
        try {
            val resolvedInputs = segmentInputs?.takeIf { it.isNotEmpty() }
                ?: segmentWavFiles.map { (file, pause) -> SegmentMixInput(file, pause, sceneOrder = 0) }
            require(resolvedInputs.isNotEmpty()) { "No synthesized audio segments available to master." }
            val safeRate = if (sampleRateHz == 24000) 24000 else 48000

            // 1. Frame-accurate synchronized voice stem stitching with trim, gain, fades & crossfades
            val sceneBoundaries = mutableListOf<Int>()
            val sceneRanges = mutableListOf<Triple<Int, Int, Int>>() // (sceneOrder, startFrame, endFrame)
            var currentSceneOrder = resolvedInputs.first().sceneOrder
            var currentSceneStart = 0
            val transitionGapFrames = ((WaveformExtractor.transitionGapMs(sceneTransitionStyle) / 1000.0) * safeRate).toInt()
            val segCrossfadeFrames = ((masteringParams.segmentCrossfadeMs.coerceIn(0L, 150L) / 1000.0) * safeRate).toInt()

            data class PlacedClip(val startFrame: Int, val samples: DoubleArray)
            val placedClips = ArrayList<PlacedClip>()
            var cursorFrame = 0
            var hasAnyAudio = false

            for ((idx, seg) in resolvedInputs.withIndex()) {
                if (!seg.wavFile.exists()) continue
                val rawMono = extractMonoSamples(seg.wavFile.readBytes(), safeRate)
                if (rawMono.isEmpty()) continue

                if (seg.sceneOrder != currentSceneOrder) {
                    sceneRanges.add(Triple(currentSceneOrder, currentSceneStart, cursorFrame))
                    if (productionMode == ProductionMode.CINEMATIC && transitionGapFrames > 0) {
                        sceneBoundaries.add(cursorFrame + transitionGapFrames / 2)
                        cursorFrame += transitionGapFrames
                    } else if (transitionGapFrames > 0 && sceneTransitionStyle == SceneTransitionStyle.SOFT_PAUSE) {
                        cursorFrame += transitionGapFrames
                    }
                    currentSceneOrder = seg.sceneOrder
                    currentSceneStart = cursorFrame
                }

                // Non-destructive clip trim
                val startTrimFrames = ((seg.trimStartMs.coerceAtLeast(0L) / 1000.0) * safeRate).toInt()
                    .coerceIn(0, (rawMono.size - 1).coerceAtLeast(0))
                val endTrimFrames = ((seg.trimEndMs.coerceAtLeast(0L) / 1000.0) * safeRate).toInt().coerceAtLeast(0)
                val endIdx = (rawMono.size - endTrimFrames).coerceIn(startTrimFrames + 1, rawMono.size)
                val trimmedLen = (endIdx - startTrimFrames).coerceAtLeast(1)

                val clipGain = if (seg.isMuted) {
                    0.0
                } else {
                    MasteringDsp.dbToLinear(seg.clipGainDb.coerceIn(-12.0, 6.0)) * seg.trackGain.coerceIn(0.0, 2.0)
                }

                val fiFrames = ((seg.fadeInMs.coerceIn(0L, 500L) / 1000.0) * safeRate).toInt().coerceIn(0, trimmedLen / 2)
                val foFrames = ((seg.fadeOutMs.coerceIn(0L, 500L) / 1000.0) * safeRate).toInt().coerceIn(0, trimmedLen / 2)
                val shaped = DoubleArray(trimmedLen) { i ->
                    val raw = rawMono[startTrimFrames + i].toDouble() / Short.MAX_VALUE
                    var g = clipGain
                    if (fiFrames > 0 && i < fiFrames) {
                        val p = i.toDouble() / fiFrames.toDouble()
                        g *= 0.5 * (1.0 - cos(PI * p)) // Raised-cosine fade-in
                    }
                    val rem = trimmedLen - 1 - i
                    if (foFrames > 0 && rem < foFrames) {
                        val p = rem.toDouble() / foFrames.toDouble()
                        g *= 0.5 * (1.0 - cos(PI * p)) // Raised-cosine fade-out
                    }
                    raw * g
                }

                placedClips.add(PlacedClip(cursorFrame, shaped))
                hasAnyAudio = true

                val pauseMs = parsePauseTagMs(seg.pauseTag)
                val gapFrames = ((pauseMs / 1000.0) * safeRate).toInt().coerceAtLeast(0)
                val nextSameScene = resolvedInputs.getOrNull(idx + 1)?.sceneOrder == seg.sceneOrder
                val overlap = if (nextSameScene && pauseMs <= 120L && segCrossfadeFrames > 0) {
                    min(segCrossfadeFrames, trimmedLen / 4)
                } else {
                    0
                }
                cursorFrame += trimmedLen + gapFrames - overlap
            }
            require(hasAnyAudio && cursorFrame > 0) { "All dialogue segments produced empty PCM data." }

            val tailFrames = if (productionMode == ProductionMode.CINEMATIC) safeRate * 2 else safeRate / 2
            val totalFrames = cursorFrame + tailFrames
            sceneRanges.add(Triple(currentSceneOrder, currentSceneStart, totalFrames))

            val voiceDouble = DoubleArray(totalFrames)
            for (clip in placedClips) {
                val samples = clip.samples
                val start = clip.startFrame
                for (i in samples.indices) {
                    val idx = start + i
                    if (idx in 0 until totalFrames) voiceDouble[idx] += samples[i]
                }
            }

            // Light DC / rumble cleanup & gentle voice-stem leveling before mixing
            val voiceHpf = MasteringDsp.Biquad.highPass(75.0, safeRate)
            var vSumSq = 0.0
            for (i in 0 until totalFrames) {
                val y = voiceHpf.processSample(voiceDouble[i])
                voiceDouble[i] = y
                vSumSq += y * y
            }
            val vRms = sqrt(vSumSq / totalFrames.coerceAtLeast(1))
            val preLevelGain = if (vRms > 0.008) (0.17 / vRms).coerceIn(0.45, 2.8) else 1.0
            val voiceStereo = ShortArray(totalFrames * 2)
            val voiceMixL = DoubleArray(totalFrames)
            val voiceMixR = DoubleArray(totalFrames)
            for (i in 0 until totalFrames) {
                val v = (voiceDouble[i] * preLevelGain * voiceVolume).coerceIn(-1.5, 1.5)
                voiceMixL[i] = v
                voiceMixR[i] = v
                val s = (tanh(v) * 0.96 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                voiceStereo[i * 2] = s
                voiceStereo[i * 2 + 1] = s
            }
            val voiceStemFile = File(stemsDir, "${projectId}_voice_${safeRate}.wav")
            voiceStemFile.writeBytes(buildWavBytes(voiceStereo, safeRate, 2))

            // 2. Optional scene-aware background music stem with equal-power crossfades & fade in/out
            val durationMs = (totalFrames.toLong() * 1000L) / safeRate
            val fadeInFrames = ((fadeInMs / 1000.0) * safeRate).toInt().coerceAtLeast(0)
            val fadeOutFrames = ((fadeOutMs / 1000.0) * safeRate).toInt().coerceAtLeast(0)
            val crossfadeFrames = ((crossfadeMs / 1000.0) * safeRate).toInt().coerceAtLeast(0)
            val specByOrder = sceneSpecs.associateBy { it.orderIndex }

            var musicStereo: ShortArray? = null
            var musicStemFile: File? = null
            var sfxStereo: ShortArray? = null
            var sfxStemFile: File? = null

            if (productionMode == ProductionMode.CINEMATIC) {
                val hasSceneMusic = autoMusicByScene && sceneSpecs.any { !it.musicTrackId.isNullOrBlank() }
                if (!musicMuted && musicVolume > 0.005 && (hasSceneMusic || !musicTrackId.isNullOrBlank())) {
                    musicStereo = buildSceneAwareMusicStem(
                        totalFrames = totalFrames,
                        sampleRateHz = safeRate,
                        sceneRanges = sceneRanges,
                        specByOrder = specByOrder,
                        fallbackTrackId = musicTrackId,
                        autoMusicByScene = hasSceneMusic,
                        crossfadeFrames = crossfadeFrames
                    )
                    applyStereoFades(musicStereo, fadeInFrames = fadeInFrames, fadeOutFrames = fadeOutFrames)
                    musicStemFile = File(stemsDir, "${projectId}_music_${safeRate}.wav")
                    musicStemFile.writeBytes(buildWavBytes(musicStereo, safeRate, 2))
                }

                // 3. Optional SFX stem: per-scene ambience/foley + scene transitions
                val hasAnySfx = sceneSpecs.any { !it.sfxCueId.isNullOrBlank() } ||
                    (sceneBoundaries.isNotEmpty() && sceneTransitionStyle != SceneTransitionStyle.NONE && sceneTransitionStyle != SceneTransitionStyle.SOFT_PAUSE)
                if (!sfxMuted && hasAnySfx && sfxVolume > 0.005) {
                    sfxStereo = buildSfxStem(
                        totalFrames = totalFrames,
                        sampleRateHz = safeRate,
                        sceneRanges = sceneRanges,
                        specByOrder = specByOrder,
                        sceneBoundaries = sceneBoundaries,
                        transitionStyle = sceneTransitionStyle
                    )
                    applyStereoFades(sfxStereo, fadeInFrames = min(fadeInFrames, safeRate), fadeOutFrames = min(fadeOutFrames, safeRate * 2))
                    sfxStemFile = File(stemsDir, "${projectId}_sfx_${safeRate}.wav")
                    sfxStemFile.writeBytes(buildWavBytes(sfxStereo, safeRate, 2))
                }
            }

            // 4. Sum multitrack bus with envelope-following auto-ducking
            val masterL = DoubleArray(totalFrames)
            val masterR = DoubleArray(totalFrames)
            var env = 0.0
            val attack = 0.008
            val release = 0.00025
            val clampedDuckDepth = duckingDepth.coerceIn(0.15, 0.92)

            for (i in 0 until totalFrames) {
                val absV = abs(voiceMixL[i])
                env = if (absV > env) env + attack * (absV - env) else env + release * (absV - env)

                val musicDuckGain = if (duckingEnabled && musicStereo != null) {
                    (1.0 - (env * 2.8).coerceIn(0.0, clampedDuckDepth))
                } else {
                    1.0
                }
                val sfxDuckGain = if (duckingEnabled && sfxStereo != null) {
                    (1.0 - (env * 2.2).coerceIn(0.0, clampedDuckDepth * 0.4))
                } else {
                    1.0
                }

                val mL = if (musicStereo != null) (musicStereo[i * 2].toDouble() / Short.MAX_VALUE) * musicVolume * musicDuckGain else 0.0
                val mR = if (musicStereo != null) (musicStereo[i * 2 + 1].toDouble() / Short.MAX_VALUE) * musicVolume * musicDuckGain else 0.0
                val sL = if (sfxStereo != null) (sfxStereo[i * 2].toDouble() / Short.MAX_VALUE) * sfxVolume * sfxDuckGain else 0.0
                val sR = if (sfxStereo != null) (sfxStereo[i * 2 + 1].toDouble() / Short.MAX_VALUE) * sfxVolume * sfxDuckGain else 0.0

                masterL[i] = voiceMixL[i] + mL + sL
                masterR[i] = voiceMixR[i] + mR + sR
            }

            // 5. Broadcast Mastering DSP Bus: 3-Band Biquad EQ -> Soft-Knee Compressor -> LUFS Norm -> True-Peak Limiter
            val telemetry = MasteringDsp.processMasterBus(masterL, masterR, safeRate, masteringParams)

            val masterStereo = ShortArray(totalFrames * 2)
            for (i in 0 until totalFrames) {
                masterStereo[i * 2] = (masterL[i] * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                masterStereo[i * 2 + 1] = (masterR[i] * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }

            val stamp = System.currentTimeMillis()
            val wavFile = File(exportsDir, "${projectId}_${safeRate}_${stamp}.wav")
            wavFile.writeBytes(buildWavBytes(masterStereo, safeRate, 2))
            WaveformExtractor.invalidateCache()

            val finalFile: File
            val resolvedFormat: ExportFormat
            when (exportFormat) {
                ExportFormat.M4A -> {
                    val m4aFile = File(exportsDir, "${projectId}_${safeRate}_${stamp}.m4a")
                    val encoded = encodePcmToM4a(masterStereo, safeRate, 2, m4aFile)
                    if (encoded && m4aFile.exists() && m4aFile.length() > 100L) {
                        finalFile = m4aFile
                        resolvedFormat = ExportFormat.M4A
                        wavFile.delete()
                    } else {
                        Log.w(TAG, "AAC/M4A encoder unavailable on device; falling back to verified WAV master.")
                        finalFile = wavFile
                        resolvedFormat = ExportFormat.WAV
                    }
                }
                ExportFormat.MP3 -> {
                    val mp3File = File(exportsDir, "${projectId}_${safeRate}_${stamp}.mp3")
                    val encoded = Mp3Encoder.encodePcmToMp3(masterStereo, safeRate, 2, mp3File, bitrateKbps = 128)
                    if (encoded && Mp3Encoder.hasValidMp3Header(mp3File)) {
                        finalFile = mp3File
                        resolvedFormat = ExportFormat.MP3
                        wavFile.delete()
                    } else {
                        Log.w(TAG, "MP3 encoder failed; falling back to verified WAV master.")
                        finalFile = wavFile
                        resolvedFormat = ExportFormat.WAV
                    }
                }
                ExportFormat.WAV -> {
                    finalFile = wavFile
                    resolvedFormat = ExportFormat.WAV
                }
            }

            require(finalFile.exists() && finalFile.length() > 44L) { "Master export verification failed." }

            Result.success(
                MasterOutputResult(
                    masterFile = finalFile,
                    voiceStemFile = voiceStemFile,
                    musicStemFile = musicStemFile,
                    sfxStemFile = sfxStemFile,
                    durationMs = durationMs,
                    fileSizeBytes = finalFile.length(),
                    sampleRateHz = safeRate,
                    format = resolvedFormat,
                    telemetry = telemetry
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Mastering pipeline failed", e)
            Result.failure(e)
        }
    }

    /**
     * Renders a stereo music stem across scene boundaries using smooth equal-power crossfades.
     */
    fun buildSceneAwareMusicStem(
        totalFrames: Int,
        sampleRateHz: Int,
        sceneRanges: List<Triple<Int, Int, Int>>,
        specByOrder: Map<Int, SceneMixSpec>,
        fallbackTrackId: String?,
        autoMusicByScene: Boolean,
        crossfadeFrames: Int
    ): ShortArray {
        val out = ShortArray(totalFrames * 2)
        if (!autoMusicByScene || sceneRanges.size <= 1) {
            val singleTrack = (sceneRanges.firstOrNull()?.let { specByOrder[it.first]?.musicTrackId }
                ?.takeIf { autoMusicByScene && it.isNotBlank() }
                ?: fallbackTrackId
                ?: musicProvider.listTracks().first().id)
            val durationMs = (totalFrames.toLong() * 1000L) / sampleRateHz
            val rendered = musicProvider.renderLoopPcmStereo(singleTrack, durationMs, sampleRateHz)
            rendered.copyInto(out, endIndex = min(rendered.size, out.size))
            return out
        }

        val accL = DoubleArray(totalFrames)
        val accR = DoubleArray(totalFrames)
        val safeXfade = crossfadeFrames.coerceIn(0, sampleRateHz * 4)

        for ((idx, range) in sceneRanges.withIndex()) {
            val (sceneOrder, startFrame, endFrame) = range
            val trackId = specByOrder[sceneOrder]?.musicTrackId?.takeIf { it.isNotBlank() }
                ?: fallbackTrackId
                ?: musicProvider.listTracks().first().id

            val padBefore = if (idx > 0) safeXfade / 2 else 0
            val padAfter = if (idx < sceneRanges.lastIndex) safeXfade / 2 else 0
            val segStart = (startFrame - padBefore).coerceAtLeast(0)
            val segEnd = (endFrame + padAfter).coerceAtMost(totalFrames)
            val segFrames = (segEnd - segStart).coerceAtLeast(1)
            val segDurationMs = (segFrames.toLong() * 1000L) / sampleRateHz
            val rendered = musicProvider.renderLoopPcmStereo(trackId, max(segDurationMs, 250L), sampleRateHz)
            val availableFrames = rendered.size / 2

            for (local in 0 until segFrames) {
                val gFrame = segStart + local
                if (gFrame >= totalFrames) break
                val srcFrame = local % max(availableFrames, 1)

                var gain = 1.0
                if (padBefore > 0 && local < safeXfade) {
                    val p = (local.toDouble() / safeXfade.coerceAtLeast(1)).coerceIn(0.0, 1.0)
                    gain *= sin(p * PI * 0.5) // Equal-power fade-in
                }
                if (padAfter > 0 && local >= segFrames - safeXfade) {
                    val rem = (segFrames - 1 - local).coerceAtLeast(0)
                    val p = (rem.toDouble() / safeXfade.coerceAtLeast(1)).coerceIn(0.0, 1.0)
                    gain *= sin(p * PI * 0.5) // Equal-power fade-out
                }

                accL[gFrame] += (rendered[srcFrame * 2].toDouble() / Short.MAX_VALUE) * gain
                accR[gFrame] += (rendered[srcFrame * 2 + 1].toDouble() / Short.MAX_VALUE) * gain
            }
        }

        for (i in 0 until totalFrames) {
            out[i * 2] = (accL[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            out[i * 2 + 1] = (accR[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    /**
     * Renders a stereo SFX stem combining per-scene ambience/foley cues with scene transition effects.
     */
    fun buildSfxStem(
        totalFrames: Int,
        sampleRateHz: Int,
        sceneRanges: List<Triple<Int, Int, Int>>,
        specByOrder: Map<Int, SceneMixSpec>,
        sceneBoundaries: List<Int>,
        transitionStyle: SceneTransitionStyle
    ): ShortArray {
        val accL = DoubleArray(totalFrames)
        val accR = DoubleArray(totalFrames)
        val sceneFade = (sampleRateHz * 0.45).toInt()

        for ((sceneOrder, startFrame, endFrame) in sceneRanges) {
            val spec = specByOrder[sceneOrder] ?: continue
            val cueId = spec.sfxCueId?.takeIf { it.isNotBlank() } ?: continue
            val cueInfo = sfxProvider.byId(cueId) ?: continue
            val segFrames = (endFrame - startFrame).coerceAtLeast(1)
            val cueDurationMs = if (cueInfo.isLooping) {
                (segFrames.toLong() * 1000L) / sampleRateHz
            } else {
                cueInfo.defaultDurationMs
            }
            val rendered = sfxProvider.renderCuePcmStereo(cueId, max(cueDurationMs, 500L), sampleRateHz)
            val availFrames = rendered.size / 2
            val mult = spec.sfxVolumeMultiplier.coerceIn(0.0, 2.0)

            val placeLen = if (cueInfo.isLooping) segFrames else min(segFrames, availFrames)
            for (local in 0 until placeLen) {
                val gFrame = startFrame + local
                if (gFrame >= totalFrames) break
                val srcFrame = local % max(availFrames, 1)
                var env = 1.0
                if (cueInfo.isLooping) {
                    val fi = min(sceneFade, placeLen / 3)
                    if (local < fi && fi > 0) env *= local.toDouble() / fi
                    val rem = placeLen - 1 - local
                    if (rem < fi && fi > 0) env *= rem.toDouble() / fi
                }
                accL[gFrame] += (rendered[srcFrame * 2].toDouble() / Short.MAX_VALUE) * mult * env
                accR[gFrame] += (rendered[srcFrame * 2 + 1].toDouble() / Short.MAX_VALUE) * mult * env
            }
        }

        // Layer transition SFX centered at each scene boundary
        val transPcm = sfxProvider.renderTransitionSfxStereo(transitionStyle, sampleRateHz)
        if (transPcm.isNotEmpty()) {
            val transFrames = transPcm.size / 2
            for (boundary in sceneBoundaries) {
                val start = (boundary - transFrames / 2).coerceAtLeast(0)
                for (i in 0 until transFrames) {
                    val gFrame = start + i
                    if (gFrame >= totalFrames) break
                    accL[gFrame] += (transPcm[i * 2].toDouble() / Short.MAX_VALUE) * 0.85
                    accR[gFrame] += (transPcm[i * 2 + 1].toDouble() / Short.MAX_VALUE) * 0.85
                }
            }
        }

        val out = ShortArray(totalFrames * 2)
        for (i in 0 until totalFrames) {
            out[i * 2] = (tanh(accL[i]) * 0.92 * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            out[i * 2 + 1] = (tanh(accR[i]) * 0.92 * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun applyMicroFades(samples: ShortArray, fadeLen: Int) {
        val len = min(fadeLen, samples.size / 2)
        for (i in 0 until len) {
            val g = i.toDouble() / len.toDouble()
            samples[i] = (samples[i] * g).toInt().toShort()
            val tailIdx = samples.lastIndex - i
            samples[tailIdx] = (samples[tailIdx] * g).toInt().toShort()
        }
    }

    private fun applyStereoFades(stereo: ShortArray, fadeInFrames: Int, fadeOutFrames: Int) {
        val frames = stereo.size / 2
        val fi = min(fadeInFrames, frames / 3)
        val fo = min(fadeOutFrames, frames / 3)
        for (i in 0 until fi) {
            val g = i.toDouble() / fi.toDouble()
            stereo[i * 2] = (stereo[i * 2] * g).toInt().toShort()
            stereo[i * 2 + 1] = (stereo[i * 2 + 1] * g).toInt().toShort()
        }
        for (i in 0 until fo) {
            val g = i.toDouble() / fo.toDouble()
            val f = frames - 1 - i
            stereo[f * 2] = (stereo[f * 2] * g).toInt().toShort()
            stereo[f * 2 + 1] = (stereo[f * 2 + 1] * g).toInt().toShort()
        }
    }

    private fun applyGentleHighPass(samples: ShortArray) {
        // Simple 1-pole DC blocker / low-rumble filter (~80 Hz)
        var prevX = 0.0
        var prevY = 0.0
        val alpha = 0.992
        for (i in samples.indices) {
            val x = samples[i].toDouble()
            val y = alpha * (prevY + x - prevX)
            prevX = x
            prevY = y
            samples[i] = y.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun normalizeAndCompressMono(samples: ShortArray, targetRms: Double) {
        var sumSq = 0.0
        for (s in samples) {
            val v = s.toDouble() / Short.MAX_VALUE
            sumSq += v * v
        }
        val rms = sqrt(sumSq / samples.size.coerceAtLeast(1))
        val gain = if (rms > 0.005) (targetRms / rms).coerceIn(0.4, 3.0) else 1.0
        for (i in samples.indices) {
            val x = (samples[i].toDouble() / Short.MAX_VALUE) * gain
            val compressed = tanh(x * 1.15) * 0.94
            samples[i] = (compressed * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun encodePcmToM4a(
        stereoPcm: ShortArray,
        sampleRateHz: Int,
        channels: Int,
        outputFile: File
    ): Boolean {
        return try {
            val pcmBytes = ByteArray(stereoPcm.size * 2)
            ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(stereoPcm)

            val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRateHz, channels).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            var muxerStarted = false
            val bufferInfo = MediaCodec.BufferInfo()
            var inputOffset = 0
            var inputDone = false
            var outputDone = false
            val bytesPerSec = sampleRateHz * channels * 2

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        inBuf.clear()
                        val remaining = pcmBytes.size - inputOffset
                        if (remaining <= 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, (inputOffset.toLong() * 1_000_000L) / bytesPerSec, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val chunk = min(inBuf.capacity(), remaining)
                            inBuf.put(pcmBytes, inputOffset, chunk)
                            val ptsUs = (inputOffset.toLong() * 1_000_000L) / bytesPerSec
                            codec.queueInputBuffer(inIdx, 0, chunk, ptsUs, 0)
                            inputOffset += chunk
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        trackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && muxerStarted && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }
            codec.stop()
            codec.release()
            if (muxerStarted) muxer.stop()
            muxer.release()
            true
        } catch (e: Exception) {
            Log.w(TAG, "M4A encode error", e)
            outputFile.delete()
            false
        }
    }
}
