package com.example.audio

import com.example.model.MusicTrack
import com.example.model.Scene
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

interface MusicProvider {
    fun listTracks(): List<MusicTrack>
    fun byId(trackId: String?): MusicTrack
    fun recommendTrack(mood: String, intensity: Int): MusicTrack
    fun recommendTrackForScene(scene: Scene): MusicTrack
    fun renderLoopPcmStereo(trackId: String, durationMs: Long, sampleRateHz: Int): ShortArray
}

/**
 * Royalty-free built-in procedural instrumental MusicProvider.
 * Designed behind MusicProvider so a licensed asset library or authorized music generation API
 * (e.g., Google Lyria) can be plugged in later without altering mixing or UI code.
 */
class StudioProceduralMusicProvider : MusicProvider {
    private val catalog = listOf(
        MusicTrack(
            id = "track_warm_ambient",
            title = "Velvet Studio Horizon",
            mood = "Warm Ambient",
            intensityRange = 1..5,
            bpm = 72,
            baseFreqHz = 130.81, // C3
            chordRatios = listOf(1.0, 1.25, 1.5, 1.875),
            description = "Lush warm synth pad ideal for intimate podcasts and thoughtful storytelling.",
            keywords = listOf("warm", "ambient", "calm", "soft", "gentle", "peace", "শান্ত", "উষ্ণ", "সকাল")
        ),
        MusicTrack(
            id = "track_lofi_pulse",
            title = "Dhaka Dusk Lo-Fi",
            mood = "Conversational",
            intensityRange = 2..6,
            bpm = 84,
            baseFreqHz = 146.83, // D3
            chordRatios = listOf(1.0, 1.189, 1.498, 1.782),
            description = "Gentle rhythmic pulse with soft harmonic swells for modern bilingual podcasts.",
            keywords = listOf("casual", "podcast", "chat", "talk", "modern", "cafe", "tea", "আড্ডা", "পডকাস্ট", "চা")
        ),
        MusicTrack(
            id = "track_mystery_drone",
            title = "Midnight Rain Suspense",
            mood = "Suspense",
            intensityRange = 5..10,
            bpm = 64,
            baseFreqHz = 110.0, // A2
            chordRatios = listOf(1.0, 1.189, 1.498, 1.587),
            description = "Deep atmospheric tension drone crafted for mystery dramas and thrillers.",
            keywords = listOf("suspense", "dark", "thrill", "fear", "tension", "mystery", "rain", "night", "রহস্য", "ভয়", "রাত", "বৃষ্টি", "সাবধান", "ট্রেন")
        ),
        MusicTrack(
            id = "track_hopeful_rise",
            title = "Sunrise Over Padma",
            mood = "Hopeful",
            intensityRange = 3..7,
            bpm = 90,
            baseFreqHz = 164.81, // E3
            chordRatios = listOf(1.0, 1.26, 1.498, 2.0),
            description = "Bright uplifting harmonic shimmer for inspiring narratives and finales.",
            keywords = listOf("hope", "joy", "inspir", "bright", "sunrise", "victory", "আশা", "আনন্দ", "সূর্যোদয়", "ভোর")
        ),
        MusicTrack(
            id = "track_doc_bed",
            title = "Chronicle Tension Bed",
            mood = "Documentary",
            intensityRange = 4..8,
            bpm = 78,
            baseFreqHz = 123.47, // B2
            chordRatios = listOf(1.0, 1.335, 1.498, 1.782),
            description = "Subtle pulsing underscore tailored for documentary narration and explainers.",
            keywords = listOf("doc", "news", "history", "explain", "science", "report", "ইতিহাস", "তথ্য", "সংবাদ")
        ),
        MusicTrack(
            id = "track_melancholic_strings",
            title = "Monsoon Letters",
            mood = "Melancholic",
            intensityRange = 2..6,
            bpm = 62,
            baseFreqHz = 116.54, // Bb2
            chordRatios = listOf(1.0, 1.189, 1.498, 1.888),
            description = "Expressive minor harmonic swell for emotional farewells, memories, and loss.",
            keywords = listOf("sad", "melanchol", "grief", "memory", "lonely", "farewell", "বর্ষা", "মন খারাপ", "স্মৃতি", "বিদায়", "দুঃখ", "ক্লান্ত")
        ),
        MusicTrack(
            id = "track_epic_drama",
            title = "Crimson Finale",
            mood = "Dramatic",
            intensityRange = 7..10,
            bpm = 96,
            baseFreqHz = 98.0, // G2
            chordRatios = listOf(1.0, 1.26, 1.498, 2.0),
            description = "Rich layered dramatic pulse designed for climaxes, reveals, and intense finales.",
            keywords = listOf("epic", "climax", "reveal", "intense", "danger", "drama", "তীব্র", "নাটকীয়", "বিপদ", "চূড়ান্ত")
        ),
        MusicTrack(
            id = "track_night_reflection",
            title = "Lanterns by the River",
            mood = "Reflective",
            intensityRange = 1..4,
            bpm = 68,
            baseFreqHz = 138.59, // C#3
            chordRatios = listOf(1.0, 1.26, 1.498, 1.682),
            description = "Delicate airy harmonics suited for bedtime stories, poetry, and quiet endings.",
            keywords = listOf("reflect", "quiet", "poetry", "river", "dream", "নদী", "কবিতা", "স্বপ্ন", "নীরব")
        ),
    )

    override fun listTracks(): List<MusicTrack> = catalog

    override fun byId(trackId: String?): MusicTrack =
        catalog.firstOrNull { it.id == trackId } ?: catalog.first()

    override fun recommendTrack(mood: String, intensity: Int): MusicTrack {
        val m = mood.lowercase()
        return when {
            "suspense" in m || "dark" in m || "thrill" in m || "fear" in m || "tension" in m || "mystery" in m -> catalog[2]
            "epic" in m || "climax" in m || "action" in m -> catalog[6]
            "sad" in m || "melanchol" in m || "grief" in m -> catalog[5]
            "reflect" in m || "quiet" in m || "poetry" in m -> catalog[7]
            "hope" in m || "joy" in m || "inspir" in m || "warm" in m -> if (intensity >= 5) catalog[3] else catalog[0]
            "doc" in m || "news" in m || "history" in m -> catalog[4]
            "casual" in m || "pod" in m || "chat" in m -> catalog[1]
            else -> catalog.firstOrNull { intensity in it.intensityRange } ?: catalog.first()
        }
    }

    override fun recommendTrackForScene(scene: Scene): MusicTrack {
        val textBlob = "${scene.recommendedMusicMood} ${scene.emotion} ${scene.title} ${scene.summary} ${scene.setting} ${scene.directions}".lowercase()
        val intensity = scene.intensity.toInt().coerceIn(1, 10)
        val scored = catalog.map { track ->
            var score = 0
            if (scene.recommendedMusicMood.equals(track.mood, ignoreCase = true)) score += 30
            if (scene.recommendedMusicMood.lowercase() in track.mood.lowercase()) score += 18
            if (intensity in track.intensityRange) score += 10
            track.keywords.forEach { kw -> if (kw in textBlob) score += 7 }
            track to score
        }.maxByOrNull { it.second }

        return if (scored != null && scored.second >= 10) {
            scored.first
        } else {
            recommendTrack(scene.recommendedMusicMood, intensity)
        }
    }

    override fun renderLoopPcmStereo(trackId: String, durationMs: Long, sampleRateHz: Int): ShortArray {
        val track = byId(trackId)
        val totalFrames = ((durationMs / 1000.0) * sampleRateHz).toInt().coerceAtLeast(sampleRateHz)
        val out = ShortArray(totalFrames * 2)
        val beatHz = track.bpm / 60.0
        val barSec = 4.0 / beatHz

        val isPulseStyle = track.id in setOf("track_lofi_pulse", "track_doc_bed", "track_epic_drama")
        val isDarkStyle = track.id in setOf("track_mystery_drone", "track_melancholic_strings")

        for (i in 0 until totalFrames) {
            val t = i.toDouble() / sampleRateHz
            // Slow evolving 4-bar chord progression for cinematic movement
            val barIdx = (t / barSec).toInt() % 4
            val rootShift = when (barIdx) {
                0 -> 1.0
                1 -> if (isDarkStyle) 0.9438743 else 0.8908987
                2 -> 0.7491535
                else -> if (isDarkStyle) 0.8408964 else 0.9438743
            }
            val lfo = 0.78 + 0.22 * sin(2.0 * PI * (beatHz * 0.25) * t)
            val pulse = 0.88 + 0.12 * sin(2.0 * PI * (beatHz * 0.5) * t)

            var left = 0.0
            var right = 0.0
            track.chordRatios.forEachIndexed { idx, ratio ->
                val f = track.baseFreqHz * rootShift * ratio
                val detune = if (idx % 2 == 0) 0.24 else -0.20
                val wL = sin(2.0 * PI * (f + detune) * t) + 0.14 * sin(2.0 * PI * (f * 2.0 + detune) * t)
                val wR = sin(2.0 * PI * (f - detune) * t) + 0.14 * sin(2.0 * PI * (f * 2.0 - detune) * t)
                val weight = if (idx == 0) 0.36 else 0.16
                left += wL * weight
                right += wR * weight
            }

            // Soft rhythmic bass/mallet articulation on pulsing tracks
            val beatPhase = (t * beatHz) % 1.0
            val arp = if (isPulseStyle) {
                exp(-beatPhase * 6.0) * sin(2.0 * PI * (track.baseFreqHz * 2.0 * rootShift) * t) * 0.14
            } else {
                0.0
            }

            val sub = sin(2.0 * PI * (track.baseFreqHz * 0.5 * rootShift) * t) * (if (isDarkStyle) 0.26 else 0.20) * pulse
            val mixedL = tanh((left * lfo + sub + arp) * 0.85) * 0.52
            val mixedR = tanh((right * lfo + sub + arp * 0.85) * 0.85) * 0.52

            out[i * 2] = (mixedL * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            out[i * 2 + 1] = (mixedR * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }
}
