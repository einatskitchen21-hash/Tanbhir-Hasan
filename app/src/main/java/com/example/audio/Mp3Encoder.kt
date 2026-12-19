package com.example.audio

import android.util.Log
import de.sciss.jump3r.mp3.BitStream
import de.sciss.jump3r.mp3.GainAnalysis
import de.sciss.jump3r.mp3.ID3Tag
import de.sciss.jump3r.mp3.Lame
import de.sciss.jump3r.mp3.MPEGMode
import de.sciss.jump3r.mp3.Presets
import de.sciss.jump3r.mp3.PsyModel
import de.sciss.jump3r.mp3.Quantize
import de.sciss.jump3r.mp3.QuantizePVT
import de.sciss.jump3r.mp3.Reservoir
import de.sciss.jump3r.mp3.Takehiro
import de.sciss.jump3r.mp3.VBRTag
import de.sciss.jump3r.mp3.VbrMode
import de.sciss.jump3r.mp3.Version
import de.sciss.jump3r.mpg.Common
import de.sciss.jump3r.mpg.Interface
import de.sciss.jump3r.mpg.MPGLib
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

private const val MP3_TAG = "Mp3Encoder"

/**
 * Pure-Java LAME (jump3r) MP3 encoder with zero javax.sound / java.beans / NDK dependencies.
 * Encodes interleaved 16-bit PCM stereo/mono directly to standard MPEG-1/2 Layer III (.mp3).
 */
object Mp3Encoder {

    fun encodePcmToMp3(
        interleavedPcm: ShortArray,
        sampleRateHz: Int,
        channels: Int,
        outputFile: File,
        bitrateKbps: Int = 128,
        quality: Int = 4
    ): Boolean {
        if (interleavedPcm.isEmpty() || channels < 1) return false
        return try {
            val lame = Lame()
            val ga = GainAnalysis()
            val bs = BitStream()
            val presets = Presets()
            val qupvt = QuantizePVT()
            val qu = Quantize()
            val vbr = VBRTag()
            val ver = Version()
            val id3 = ID3Tag()
            val mpglib = MPGLib()
            val res = Reservoir()
            val tak = Takehiro()
            val psy = PsyModel()
            val mpgInterface = Interface()
            val common = Common()

            lame.setModules(ga, bs, presets, qupvt, qu, vbr, ver, id3, mpglib)
            bs.setModules(ga, mpglib, ver, vbr)
            id3.setModules(bs, ver)
            presets.setModules(lame)
            qu.setModules(bs, res, qupvt, tak)
            qupvt.setModules(tak, res, psy)
            res.setModules(bs)
            tak.setModules(qupvt)
            vbr.setModules(lame, bs, ver)
            mpglib.setModules(mpgInterface, common)

            val gfp = lame.lame_init() ?: return false
            val safeChannels = if (channels == 1) 1 else 2
            val safeRate = when (sampleRateHz) {
                24000, 22050, 32000, 44100, 48000 -> sampleRateHz
                else -> 44100
            }
            val safeBitrate = if (safeRate < 32000) bitrateKbps.coerceIn(64, 160) else bitrateKbps.coerceIn(96, 320)

            gfp.num_channels = safeChannels
            gfp.in_samplerate = safeRate
            gfp.out_samplerate = safeRate
            gfp.brate = safeBitrate
            gfp.mode = if (safeChannels == 1) MPEGMode.MONO else MPEGMode.JOINT_STEREO
            gfp.quality = quality.coerceIn(2, 7)
            gfp.VBR = VbrMode.vbr_off
            gfp.bWriteVbrTag = false
            gfp.write_id3tag_automatic = false

            if (lame.lame_init_params(gfp) < 0) {
                lame.lame_close(gfp)
                return false
            }

            val totalFrames = interleavedPcm.size / safeChannels
            val chunkFrames = 4096
            val leftBuf = IntArray(chunkFrames)
            val rightBuf = IntArray(chunkFrames)
            // LAME worst-case output buffer size formula: 1.25 * nsamples + 7200
            val mp3Buf = ByteArray((chunkFrames * 1.25).toInt() + 7200)

            BufferedOutputStream(FileOutputStream(outputFile)).use { out ->
                var frameOffset = 0
                while (frameOffset < totalFrames) {
                    val count = min(chunkFrames, totalFrames - frameOffset)
                    for (i in 0 until count) {
                        val base = (frameOffset + i) * safeChannels
                        // jump3r lame_encode_buffer_int divides by 65536 (1 << 16)
                        leftBuf[i] = interleavedPcm[base].toInt() shl 16
                        rightBuf[i] = if (safeChannels == 2) {
                            interleavedPcm[base + 1].toInt() shl 16
                        } else {
                            leftBuf[i]
                        }
                    }
                    val written = lame.lame_encode_buffer_int(gfp, leftBuf, rightBuf, count, mp3Buf, 0, mp3Buf.size)
                    if (written < 0) {
                        lame.lame_close(gfp)
                        outputFile.delete()
                        return false
                    }
                    if (written > 0) {
                        out.write(mp3Buf, 0, written)
                    }
                    frameOffset += count
                }
                val flushed = lame.lame_encode_flush(gfp, mp3Buf, 0, mp3Buf.size)
                if (flushed > 0) {
                    out.write(mp3Buf, 0, flushed)
                }
                out.flush()
            }

            lame.lame_close(gfp)
            outputFile.exists() && outputFile.length() > 128L
        } catch (e: Exception) {
            Log.e(MP3_TAG, "Pure-Java MP3 encode failed", e)
            outputFile.delete()
            false
        }
    }

    /**
     * Checks that a file begins with an ID3 tag or valid MPEG audio sync word (0xFFE0 mask).
     */
    fun hasValidMp3Header(file: File): Boolean {
        if (!file.exists() || file.length() < 16L) return false
        val head = ByteArray(4)
        file.inputStream().use { it.read(head) }
        val isId3 = head[0] == 'I'.code.toByte() && head[1] == 'D'.code.toByte() && head[2] == '3'.code.toByte()
        val isSync = (head[0].toInt() and 0xFF) == 0xFF && (head[1].toInt() and 0xE0) == 0xE0
        return isId3 || isSync
    }
}
