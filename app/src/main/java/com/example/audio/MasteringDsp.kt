package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class MasteringParams(
    val eqLowGainDb: Double = -1.0,
    val eqMidGainDb: Double = 2.5,
    val eqHighGainDb: Double = 1.5,
    val compressorEnabled: Boolean = true,
    val compressorThresholdDb: Double = -18.0,
    val compressorRatio: Double = 3.5,
    val compressorAttackMs: Double = 8.0,
    val compressorReleaseMs: Double = 140.0,
    val compressorMakeupDb: Double = 3.0,
    val loudnessNormEnabled: Boolean = true,
    val targetLufs: Double = -16.0,
    val truePeakCeilingDb: Double = -1.0,
    val segmentCrossfadeMs: Long = 28L
)

data class MasteringTelemetry(
    val integratedLufs: Double,
    val truePeakDbtp: Double,
    val rmsDb: Double,
    val maxGainReductionDb: Double,
    val appliedGainDb: Double
)

/**
 * Pure Kotlin broadcast DSP rack:
 * - Biquad IIR 3-band Equalizer (Low Shelf 120 Hz, Mid Peak 1.8 kHz, High Shelf 7.5 kHz) + 80 Hz HPF
 * - Soft-knee feed-forward Dynamic Range Compressor with attack/release & makeup gain
 * - ITU-R BS.1770 K-weighted integrated LUFS measurement & normalization
 * - Soft-knee true-peak ceiling limiter
 */
object MasteringDsp {

    private const val EPS = 1e-12

    fun dbToLinear(db: Double): Double = 10.0.pow(db / 20.0)

    fun linearToDb(linear: Double): Double = 20.0 * log10(max(abs(linear), EPS))

    /**
     * Direct Form I Biquad filter (Audio EQ Cookbook, Robert Bristow-Johnson).
     */
    class Biquad(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double
    ) {
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        fun processSample(x: Double): Double {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            return y
        }

        fun magnitudeDbAt(freqHz: Double, sampleRateHz: Int): Double {
            val w = 2.0 * PI * freqHz / sampleRateHz
            val cosW = cos(w)
            val cos2W = cos(2.0 * w)
            val sinW = sin(w)
            val sin2W = sin(2.0 * w)

            val numRe = b0 + b1 * cosW + b2 * cos2W
            val numIm = -(b1 * sinW + b2 * sin2W)
            val denRe = 1.0 + a1 * cosW + a2 * cos2W
            val denIm = -(a1 * sinW + a2 * sin2W)

            val numMagSq = numRe * numRe + numIm * numIm
            val denMagSq = max(denRe * denRe + denIm * denIm, EPS)
            return 10.0 * log10(max(numMagSq / denMagSq, EPS))
        }

        companion object {
            fun highPass(freqHz: Double, sampleRateHz: Int, q: Double = 0.707): Biquad {
                val w0 = 2.0 * PI * (freqHz / sampleRateHz).coerceIn(0.001, 0.45)
                val cosW = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha
                return Biquad(
                    b0 = ((1.0 + cosW) / 2.0) / a0,
                    b1 = (-(1.0 + cosW)) / a0,
                    b2 = ((1.0 + cosW) / 2.0) / a0,
                    a1 = (-2.0 * cosW) / a0,
                    a2 = (1.0 - alpha) / a0
                )
            }

            fun lowShelf(freqHz: Double, sampleRateHz: Int, gainDb: Double, slope: Double = 0.9): Biquad {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * (freqHz / sampleRateHz).coerceIn(0.001, 0.45)
                val cosW = cos(w0)
                val sinW = sin(w0)
                val alpha = sinW / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                val a0 = (a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha
                return Biquad(
                    b0 = (a * ((a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha)) / a0,
                    b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW)) / a0,
                    b2 = (a * ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha)) / a0,
                    a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW)) / a0,
                    a2 = ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha) / a0
                )
            }

            fun peakingEq(freqHz: Double, sampleRateHz: Int, gainDb: Double, q: Double = 1.0): Biquad {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * (freqHz / sampleRateHz).coerceIn(0.001, 0.45)
                val cosW = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha / a
                return Biquad(
                    b0 = (1.0 + alpha * a) / a0,
                    b1 = (-2.0 * cosW) / a0,
                    b2 = (1.0 - alpha * a) / a0,
                    a1 = (-2.0 * cosW) / a0,
                    a2 = (1.0 - alpha / a) / a0
                )
            }

            fun highShelf(freqHz: Double, sampleRateHz: Int, gainDb: Double, slope: Double = 0.9): Biquad {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * (freqHz / sampleRateHz).coerceIn(0.001, 0.45)
                val cosW = cos(w0)
                val sinW = sin(w0)
                val alpha = sinW / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                val a0 = (a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha
                return Biquad(
                    b0 = (a * ((a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha)) / a0,
                    b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW)) / a0,
                    b2 = (a * ((a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha)) / a0,
                    a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW)) / a0,
                    a2 = ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha) / a0
                )
            }
        }
    }

    /**
     * Computes composite EQ magnitude response in dB for UI curve visualization.
     */
    fun computeEqCurveDb(
        lowGainDb: Double,
        midGainDb: Double,
        highGainDb: Double,
        frequenciesHz: List<Double>,
        sampleRateHz: Int = 48_000
    ): List<Double> {
        val low = Biquad.lowShelf(120.0, sampleRateHz, lowGainDb.coerceIn(-12.0, 12.0))
        val mid = Biquad.peakingEq(1800.0, sampleRateHz, midGainDb.coerceIn(-12.0, 12.0), q = 1.0)
        val high = Biquad.highShelf(7500.0, sampleRateHz, highGainDb.coerceIn(-12.0, 12.0))
        return frequenciesHz.map { f ->
            (low.magnitudeDbAt(f, sampleRateHz) +
                mid.magnitudeDbAt(f, sampleRateHz) +
                high.magnitudeDbAt(f, sampleRateHz))
                .coerceIn(-14.0, 14.0)
        }
    }

    /**
     * Applies 80 Hz HPF + 3-band EQ in place on interleaved stereo float buffers.
     */
    fun applyStereoEq(
        left: DoubleArray,
        right: DoubleArray,
        sampleRateHz: Int,
        lowGainDb: Double,
        midGainDb: Double,
        highGainDb: Double
    ) {
        val hpfL = Biquad.highPass(80.0, sampleRateHz)
        val hpfR = Biquad.highPass(80.0, sampleRateHz)
        val applyLow = abs(lowGainDb) > 0.05
        val applyMid = abs(midGainDb) > 0.05
        val applyHigh = abs(highGainDb) > 0.05
        val lowL = if (applyLow) Biquad.lowShelf(120.0, sampleRateHz, lowGainDb.coerceIn(-12.0, 12.0)) else null
        val lowR = if (applyLow) Biquad.lowShelf(120.0, sampleRateHz, lowGainDb.coerceIn(-12.0, 12.0)) else null
        val midL = if (applyMid) Biquad.peakingEq(1800.0, sampleRateHz, midGainDb.coerceIn(-12.0, 12.0), q = 1.0) else null
        val midR = if (applyMid) Biquad.peakingEq(1800.0, sampleRateHz, midGainDb.coerceIn(-12.0, 12.0), q = 1.0) else null
        val highL = if (applyHigh) Biquad.highShelf(7500.0, sampleRateHz, highGainDb.coerceIn(-12.0, 12.0)) else null
        val highR = if (applyHigh) Biquad.highShelf(7500.0, sampleRateHz, highGainDb.coerceIn(-12.0, 12.0)) else null

        for (i in left.indices) {
            var l = hpfL.processSample(left[i])
            var r = hpfR.processSample(right[i])
            if (lowL != null && lowR != null) {
                l = lowL.processSample(l)
                r = lowR.processSample(r)
            }
            if (midL != null && midR != null) {
                l = midL.processSample(l)
                r = midR.processSample(r)
            }
            if (highL != null && highR != null) {
                l = highL.processSample(l)
                r = highR.processSample(r)
            }
            left[i] = l
            right[i] = r
        }
    }

    /**
     * Stereo-linked soft-knee feed-forward dynamic range compressor.
     * Returns peak gain reduction in dB (positive number, e.g. 4.2 means -4.2 dB GR).
     */
    fun applyStereoCompressor(
        left: DoubleArray,
        right: DoubleArray,
        sampleRateHz: Int,
        thresholdDb: Double,
        ratio: Double,
        attackMs: Double = 8.0,
        releaseMs: Double = 140.0,
        makeupDb: Double = 0.0,
        kneeWidthDb: Double = 6.0
    ): Double {
        val safeRatio = ratio.coerceIn(1.0, 12.0)
        if (safeRatio <= 1.02) return 0.0
        val attackCoeff = kotlin.math.exp(-1.0 / max((attackMs / 1000.0) * sampleRateHz, 1.0))
        val releaseCoeff = kotlin.math.exp(-1.0 / max((releaseMs / 1000.0) * sampleRateHz, 1.0))
        val makeupLin = dbToLinear(makeupDb.coerceIn(-6.0, 12.0))
        val halfKnee = kneeWidthDb / 2.0

        var env = 0.0
        var maxGrDb = 0.0
        for (i in left.indices) {
            val peak = max(abs(left[i]), abs(right[i]))
            env = if (peak > env) {
                attackCoeff * env + (1.0 - attackCoeff) * peak
            } else {
                releaseCoeff * env + (1.0 - releaseCoeff) * peak
            }
            val envDb = linearToDb(env)
            val diff = envDb - thresholdDb
            val grDb = when {
                diff <= -halfKnee -> 0.0
                diff >= halfKnee -> diff * (1.0 - 1.0 / safeRatio)
                else -> {
                    val x = diff + halfKnee
                    ((1.0 - 1.0 / safeRatio) * x * x) / (2.0 * kneeWidthDb)
                }
            }
            if (grDb > maxGrDb) maxGrDb = grDb
            val gainLin = dbToLinear(-grDb) * makeupLin
            left[i] *= gainLin
            right[i] *= gainLin
        }
        return maxGrDb
    }

    /**
     * ITU-R BS.1770 K-weighted integrated loudness approximation in LUFS with -70 LUFS absolute gate.
     */
    fun measureIntegratedLufs(
        left: DoubleArray,
        right: DoubleArray,
        sampleRateHz: Int
    ): Double {
        if (left.isEmpty()) return -70.0
        // Stage 1: +4 dB high-shelf pre-filter modeling acoustic head effect (~1681 Hz)
        val hsL = Biquad.highShelf(1681.0, sampleRateHz, 4.0, slope = 0.707)
        val hsR = Biquad.highShelf(1681.0, sampleRateHz, 4.0, slope = 0.707)
        // Stage 2: RLB high-pass weighting (~38 Hz)
        val hpL = Biquad.highPass(38.0, sampleRateHz, q = 0.5)
        val hpR = Biquad.highPass(38.0, sampleRateHz, q = 0.5)

        val blockFrames = (sampleRateHz * 0.4).toInt().coerceAtLeast(256)
        val hopFrames = (blockFrames / 4).coerceAtLeast(64)
        val blockEnergies = mutableListOf<Double>()

        val kL = DoubleArray(left.size)
        val kR = DoubleArray(right.size)
        for (i in left.indices) {
            kL[i] = hpL.processSample(hsL.processSample(left[i]))
            kR[i] = hpR.processSample(hsR.processSample(right[i]))
        }

        var pos = 0
        while (pos < kL.size) {
            val end = min(pos + blockFrames, kL.size)
            val len = end - pos
            if (len < hopFrames) break
            var sumSq = 0.0
            for (i in pos until end) {
                sumSq += kL[i] * kL[i] + kR[i] * kR[i]
            }
            val meanSq = sumSq / len
            val blockLufs = -0.691 + 10.0 * log10(max(meanSq, EPS))
            if (blockLufs > -70.0) {
                blockEnergies.add(meanSq)
            }
            pos += hopFrames
        }

        if (blockEnergies.isEmpty()) return -70.0
        val avgAbs = blockEnergies.average()
        val relGateLufs = (-0.691 + 10.0 * log10(max(avgAbs, EPS))) - 10.0
        val gated = blockEnergies.filter { (-0.691 + 10.0 * log10(max(it, EPS))) >= relGateLufs }
        val finalMeanSq = if (gated.isNotEmpty()) gated.average() else avgAbs
        return (-0.691 + 10.0 * log10(max(finalMeanSq, EPS))).coerceIn(-70.0, 0.0)
    }

    /**
     * Full mastering chain on stereo float buffers:
     * EQ -> Compressor -> K-weighted LUFS normalization -> Soft-knee true-peak ceiling limiter.
     */
    fun processMasterBus(
        left: DoubleArray,
        right: DoubleArray,
        sampleRateHz: Int,
        params: MasteringParams
    ): MasteringTelemetry {
        // 1. Broadcast 3-Band EQ + 80 Hz HPF
        applyStereoEq(left, right, sampleRateHz, params.eqLowGainDb, params.eqMidGainDb, params.eqHighGainDb)

        // 2. Dynamic Range Compression
        val maxGrDb = if (params.compressorEnabled) {
            applyStereoCompressor(
                left = left,
                right = right,
                sampleRateHz = sampleRateHz,
                thresholdDb = params.compressorThresholdDb,
                ratio = params.compressorRatio,
                attackMs = params.compressorAttackMs,
                releaseMs = params.compressorReleaseMs,
                makeupDb = params.compressorMakeupDb
            )
        } else {
            0.0
        }

        // 3. K-weighted Loudness Normalization (LUFS)
        var appliedGainDb = 0.0
        if (params.loudnessNormEnabled) {
            val preLufs = measureIntegratedLufs(left, right, sampleRateHz)
            if (preLufs > -60.0) {
                appliedGainDb = (params.targetLufs.coerceIn(-24.0, -10.0) - preLufs).coerceIn(-12.0, 18.0)
                val normLin = dbToLinear(appliedGainDb)
                for (i in left.indices) {
                    left[i] *= normLin
                    right[i] *= normLin
                }
            }
        }

        // 4. Soft-knee peak ceiling limiter (-1.0 dBTP default)
        val ceilingLin = dbToLinear(params.truePeakCeilingDb.coerceIn(-6.0, -0.1))
        val kneeStart = ceilingLin * 0.85
        var maxPeak = 0.0
        var sumSq = 0.0
        for (i in left.indices) {
            val outL = softLimitSample(left[i], kneeStart, ceilingLin)
            val outR = softLimitSample(right[i], kneeStart, ceilingLin)
            left[i] = outL
            right[i] = outR
            maxPeak = max(maxPeak, max(abs(outL), abs(outR)))
            sumSq += 0.5 * (outL * outL + outR * outR)
        }

        val finalLufs = measureIntegratedLufs(left, right, sampleRateHz)
        val rmsDb = linearToDb(sqrt(sumSq / left.size.coerceAtLeast(1)))
        val peakDb = linearToDb(maxPeak)

        return MasteringTelemetry(
            integratedLufs = finalLufs,
            truePeakDbtp = peakDb,
            rmsDb = rmsDb,
            maxGainReductionDb = maxGrDb,
            appliedGainDb = appliedGainDb
        )
    }

    private fun softLimitSample(sample: Double, kneeStart: Double, ceiling: Double): Double {
        val mag = abs(sample)
        if (mag <= kneeStart) return sample
        val sign = if (sample >= 0.0) 1.0 else -1.0
        val excess = mag - kneeStart
        val headroom = max(ceiling - kneeStart, 0.001)
        val compressed = kneeStart + headroom * tanh(excess / headroom)
        return sign * min(compressed, ceiling)
    }
}
