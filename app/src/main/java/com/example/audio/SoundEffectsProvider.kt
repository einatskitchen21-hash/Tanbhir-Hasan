package com.example.audio

import com.example.model.Scene
import com.example.model.SceneTransitionStyle
import com.example.model.SfxCue
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

interface SoundEffectsProvider {
    fun listCues(): List<SfxCue>
    fun byId(cueId: String?): SfxCue?
    fun recommendSfxForScene(scene: Scene): SfxCue?
    fun renderCuePcmStereo(cueId: String, durationMs: Long, sampleRateHz: Int): ShortArray
    fun renderTransitionSfxStereo(style: SceneTransitionStyle, sampleRateHz: Int): ShortArray
}

/**
 * Royalty-free procedural Sound Effects & Transition Provider.
 * Designed behind SoundEffectsProvider so licensed Foley libraries can be plugged in later
 * without changing mixing or UI code.
 */
class StudioProceduralSfxProvider : SoundEffectsProvider {
    private val catalog = listOf(
        SfxCue(
            id = "sfx_rain_light",
            title = "Monsoon Rain",
            category = "Weather",
            defaultDurationMs = 6000L,
            description = "Gentle filtered stereo rainfall bed for night streets, stations, and cozy indoors.",
            isLooping = true,
            keywords = listOf("rain", "drizzle", "monsoon", "wet", "shower", "বৃষ্টি", "ঝুম", "বর্ষা")
        ),
        SfxCue(
            id = "sfx_thunder_distant",
            title = "Rain & Distant Thunder",
            category = "Weather",
            defaultDurationMs = 7000L,
            description = "Monsoon rain paired with rolling low-frequency distant thunder swells.",
            isLooping = true,
            keywords = listOf("thunder", "storm", "lightning", "বজ্র", "ঝড়", "মেঘ")
        ),
        SfxCue(
            id = "sfx_train_ambience",
            title = "Night Train & Whistle",
            category = "Ambience",
            defaultDurationMs = 7000L,
            description = "Atmospheric distant railway clatter with classic dual-tone fog whistle.",
            isLooping = true,
            keywords = listOf("train", "whistle", "rail", "station", "platform", "ট্রেন", "হুইসেল", "স্টেশন", "প্ল্যাটফর্ম")
        ),
        SfxCue(
            id = "sfx_forest_night",
            title = "Night Breeze & Crickets",
            category = "Ambience",
            defaultDurationMs = 6000L,
            description = "Soft nocturnal wind with rhythmic distant crickets for suspense or rural scenes.",
            isLooping = true,
            keywords = listOf("forest", "cricket", "fog", "breeze", "wind", "night", "জঙ্গল", "কুয়াশা", "বাতাস", "রাত", "ঝিঁঝি")
        ),
        SfxCue(
            id = "sfx_city_dusk",
            title = "Dhaka Evening Hum",
            category = "Urban",
            defaultDurationMs = 6000L,
            description = "Subtle warm distant city traffic bed suited for urban stories and intros.",
            isLooping = true,
            keywords = listOf("city", "dhaka", "street", "traffic", "market", "road", "ঢাকা", "শহর", "রাস্তা", "বাজার")
        ),
        SfxCue(
            id = "sfx_cafe_murmur",
            title = "Tea Stall Room Tone",
            category = "Ambience",
            defaultDurationMs = 6000L,
            description = "Cozy interior warmth with faint ambient air and gentle ceramic cup taps.",
            isLooping = true,
            keywords = listOf("tea", "cafe", "coffee", "restaurant", "chat", "চা", "ক্যাফে", "আড্ডা", "দোকান")
        ),
        SfxCue(
            id = "sfx_heartbeat_tension",
            title = "Suspense Heartbeat",
            category = "Foley",
            defaultDurationMs = 5000L,
            description = "Low cinematic lub-dub pulse heightening fear, reveals, and thriller tension.",
            isLooping = true,
            keywords = listOf("heart", "pulse", "fear", "panic", "terrified", "ভয়", "হৃদস্পন্দন", "আতঙ্ক", "ফিসফিস")
        ),
        SfxCue(
            id = "sfx_clock_tick",
            title = "Antique Clock Tick",
            category = "Foley",
            defaultDurationMs = 5000L,
            description = "Crisp steady pendulum ticks evoking suspense, waiting, or midnight stillness.",
            isLooping = true,
            keywords = listOf("clock", "tick", "midnight", "watch", "time", "ঘড়ি", "বারোটা", "সময়")
        ),
        SfxCue(
            id = "sfx_door_knock",
            title = "Wooden Door Knock",
            category = "Foley",
            defaultDurationMs = 2600L,
            description = "Three resonant wooden door knocks with gentle room decay.",
            isLooping = false,
            keywords = listOf("door", "knock", "enter", "দরজা", "কড়া", "নক")
        ),
        SfxCue(
            id = "sfx_room_tone",
            title = "Studio Room Tone",
            category = "Ambience",
            defaultDurationMs = 5000L,
            description = "Ultra-subtle warm broadcast room floor so pauses stay smooth and natural.",
            isLooping = true,
            keywords = listOf("studio", "office", "room", "quiet", "স্টুডিও", "ঘর", "নিস্তব্ধতা")
        ),
    )

    override fun listCues(): List<SfxCue> = catalog

    override fun byId(cueId: String?): SfxCue? =
        if (cueId.isNullOrBlank()) null else catalog.firstOrNull { it.id == cueId }

    override fun recommendSfxForScene(scene: Scene): SfxCue? {
        val textBlob = "${scene.directions} ${scene.setting} ${scene.summary} ${scene.title} ${scene.emotion}".lowercase()
        // Prioritize unmistakable signature SFX cues first
        val scored = catalog.map { cue ->
            var score = 0
            cue.keywords.forEach { kw ->
                if (kw in textBlob) {
                    score += if (cue.id == "sfx_room_tone") 2 else 10
                }
            }
            if (cue.id == "sfx_thunder_distant" && ("thunder" in textBlob || "বজ্র" in textBlob)) score += 14
            if (cue.id == "sfx_train_ambience" && ("হুইসেল" in textBlob || "whistle" in textBlob)) score += 14
            cue to score
        }.maxByOrNull { it.second }

        return if (scored != null && scored.second >= 6) scored.first else null
    }

    override fun renderCuePcmStereo(cueId: String, durationMs: Long, sampleRateHz: Int): ShortArray {
        val frames = ((durationMs / 1000.0) * sampleRateHz).toInt().coerceAtLeast(sampleRateHz / 2)
        val out = ShortArray(frames * 2)
        val rng = Random(cueId.hashCode())

        when (cueId) {
            "sfx_rain_light" -> renderRainBed(out, frames, sampleRateHz, rng, withThunder = false)
            "sfx_thunder_distant" -> renderRainBed(out, frames, sampleRateHz, rng, withThunder = true)
            "sfx_train_ambience" -> renderTrainAmbience(out, frames, sampleRateHz, rng)
            "sfx_forest_night" -> renderForestNight(out, frames, sampleRateHz, rng)
            "sfx_city_dusk" -> renderCityDusk(out, frames, sampleRateHz, rng)
            "sfx_cafe_murmur" -> renderCafeMurmur(out, frames, sampleRateHz, rng)
            "sfx_heartbeat_tension" -> renderHeartbeat(out, frames, sampleRateHz)
            "sfx_clock_tick" -> renderClockTick(out, frames, sampleRateHz)
            "sfx_door_knock" -> renderDoorKnock(out, frames, sampleRateHz, rng)
            else -> renderRoomTone(out, frames, rng)
        }
        return out
    }

    override fun renderTransitionSfxStereo(style: SceneTransitionStyle, sampleRateHz: Int): ShortArray {
        return when (style) {
            SceneTransitionStyle.NONE, SceneTransitionStyle.SOFT_PAUSE -> ShortArray(0)
            SceneTransitionStyle.WHOOSH -> {
                val frames = (sampleRateHz * 0.95).toInt()
                val out = ShortArray(frames * 2)
                val rng = Random(101)
                var lpL = 0.0
                var lpR = 0.0
                for (i in 0 until frames) {
                    val p = i.toDouble() / frames
                    val env = sin(PI * p) * sin(PI * p)
                    val alpha = 0.04 + 0.30 * sin(PI * p)
                    val nL = rng.nextDouble(-1.0, 1.0)
                    val nR = rng.nextDouble(-1.0, 1.0)
                    lpL += alpha * (nL - lpL)
                    lpR += alpha * (nR - lpR)
                    val panL = (1.0 - p * 0.65)
                    val panR = (0.35 + p * 0.65)
                    setStereo(out, i, lpL * env * panL * 0.42, lpR * env * panR * 0.42)
                }
                out
            }
            SceneTransitionStyle.CHIME -> {
                val frames = (sampleRateHz * 1.4).toInt()
                val out = ShortArray(frames * 2)
                val freqs = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
                for (i in 0 until frames) {
                    val t = i.toDouble() / sampleRateHz
                    var l = 0.0
                    var r = 0.0
                    freqs.forEachIndexed { idx, f ->
                        val localT = t - idx * 0.09
                        if (localT >= 0.0) {
                            val env = exp(-localT * 3.4) * (1.0 - exp(-localT * 90.0))
                            val sig = sin(2.0 * PI * f * localT) * env * 0.18
                            l += sig * (if (idx % 2 == 0) 0.9 else 0.5)
                            r += sig * (if (idx % 2 == 0) 0.5 else 0.9)
                        }
                    }
                    setStereo(out, i, l, r)
                }
                out
            }
            SceneTransitionStyle.SUB_DROP -> {
                val frames = (sampleRateHz * 1.25).toInt()
                val out = ShortArray(frames * 2)
                var phase = 0.0
                for (i in 0 until frames) {
                    val t = i.toDouble() / sampleRateHz
                    val freq = 115.0 * exp(-t * 2.1) + 36.0
                    phase += 2.0 * PI * freq / sampleRateHz
                    val env = exp(-t * 2.6) * (1.0 - exp(-t * 80.0))
                    val s = tanh(sin(phase) * 1.6) * env * 0.45
                    setStereo(out, i, s, s)
                }
                out
            }
        }
    }

    private fun renderRainBed(out: ShortArray, frames: Int, sr: Int, rng: Random, withThunder: Boolean) {
        var bL = 0.0
        var bR = 0.0
        var tRumble = 0.0
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val nL = rng.nextDouble(-1.0, 1.0)
            val nR = rng.nextDouble(-1.0, 1.0)
            bL = 0.92 * bL + 0.08 * nL
            bR = 0.92 * bR + 0.08 * nR
            val dropletL = if (rng.nextInt(900) == 0) rng.nextDouble(0.18, 0.35) else 0.0
            val dropletR = if (rng.nextInt(900) == 0) rng.nextDouble(0.18, 0.35) else 0.0
            var thunder = 0.0
            if (withThunder) {
                val cycle = t % 6.5
                if (cycle in 1.1..4.2) {
                    val env = sin(PI * ((cycle - 1.1) / 3.1)).let { it * it }
                    tRumble = 0.985 * tRumble + 0.015 * rng.nextDouble(-1.0, 1.0)
                    thunder = tRumble * env * 1.9
                }
            }
            setStereo(out, i, (bL * 0.55 + dropletL + thunder) * 0.65, (bR * 0.55 + dropletR + thunder * 0.95) * 0.65)
        }
    }

    private fun renderTrainAmbience(out: ShortArray, frames: Int, sr: Int, rng: Random) {
        var rumble = 0.0
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            // Rhythmic track clatter (da-dum ... da-dum)
            val bar = t % 1.4
            val clatter1 = exp(-((bar - 0.05) * 28.0).let { it * it })
            val clatter2 = exp(-((bar - 0.24) * 28.0).let { it * it })
            rumble = 0.95 * rumble + 0.05 * rng.nextDouble(-1.0, 1.0)
            val rail = rumble * (0.20 + 0.65 * (clatter1 + clatter2))

            // Classic dual-tone distant train whistle every 5.5 seconds
            val wCycle = t % 5.5
            val whistleEnv = when {
                wCycle in 0.8..2.6 -> sin(PI * ((wCycle - 0.8) / 1.8))
                else -> 0.0
            }
            val whistle = (sin(2.0 * PI * 311.13 * t) * 0.55 + sin(2.0 * PI * 370.0 * t) * 0.45) * whistleEnv * 0.16
            setStereo(out, i, rail * 0.5 + whistle * 0.85, rail * 0.5 + whistle * 1.0)
        }
    }

    private fun renderForestNight(out: ShortArray, frames: Int, sr: Int, rng: Random) {
        var windL = 0.0
        var windR = 0.0
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val sway = 0.45 + 0.55 * sin(2.0 * PI * 0.12 * t)
            windL = 0.985 * windL + 0.015 * rng.nextDouble(-1.0, 1.0)
            windR = 0.985 * windR + 0.015 * rng.nextDouble(-1.0, 1.0)

            val chirpGate = if ((t % 1.3) < 0.28) sin(2.0 * PI * 28.0 * t).coerceAtLeast(0.0) else 0.0
            val cricket = sin(2.0 * PI * 4250.0 * t) * chirpGate * 0.035
            setStereo(out, i, windL * sway * 0.8 + cricket, windR * sway * 0.8 + cricket * 0.45)
        }
    }

    private fun renderCityDusk(out: ShortArray, frames: Int, sr: Int, rng: Random) {
        var humL = 0.0
        var humR = 0.0
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            humL = 0.975 * humL + 0.025 * rng.nextDouble(-1.0, 1.0)
            humR = 0.975 * humR + 0.025 * rng.nextDouble(-1.0, 1.0)
            val hornCycle = t % 6.0
            val hornEnv = if (hornCycle in 2.6..3.05) sin(PI * ((hornCycle - 2.6) / 0.45)) else 0.0
            val horn = (sin(2.0 * PI * 415.0 * t) + 0.4 * sin(2.0 * PI * 523.0 * t)) * hornEnv * 0.045
            val drone = sin(2.0 * PI * 68.0 * t) * 0.05
            setStereo(out, i, humL * 0.9 + drone + horn * 0.6, humR * 0.9 + drone + horn)
        }
    }

    private fun renderCafeMurmur(out: ShortArray, frames: Int, sr: Int, rng: Random) {
        var murmurL = 0.0
        var murmurR = 0.0
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            murmurL = 0.96 * murmurL + 0.04 * rng.nextDouble(-1.0, 1.0)
            murmurR = 0.96 * murmurR + 0.04 * rng.nextDouble(-1.0, 1.0)
            val mod = 0.55 + 0.45 * sin(2.0 * PI * 0.35 * t)
            // Subtle ceramic cup clink every ~4.2 seconds
            val cCycle = t % 4.2
            val clink = if (cCycle in 1.5..1.8) {
                val lt = cCycle - 1.5
                sin(2.0 * PI * 2850.0 * lt) * exp(-lt * 22.0) * 0.06
            } else 0.0
            setStereo(out, i, murmurL * mod * 0.42 + clink * 0.8, murmurR * mod * 0.42 + clink)
        }
    }

    private fun renderHeartbeat(out: ShortArray, frames: Int, sr: Int) {
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val cycle = t % 0.95
            val lub = if (cycle < 0.16) exp(-cycle * 28.0) * sin(2.0 * PI * 58.0 * cycle) else 0.0
            val dub = if (cycle in 0.20..0.34) {
                val dt = cycle - 0.20
                exp(-dt * 32.0) * sin(2.0 * PI * 48.0 * dt) * 0.72
            } else 0.0
            val s = tanh((lub + dub) * 1.4) * 0.45
            setStereo(out, i, s, s)
        }
    }

    private fun renderClockTick(out: ShortArray, frames: Int, sr: Int) {
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            val beat = t % 1.0
            val tick = if (beat < 0.045) exp(-beat * 120.0) * sin(2.0 * PI * 1900.0 * beat) * 0.22 else 0.0
            val tock = if (beat in 0.5..0.545) {
                val dt = beat - 0.5
                exp(-dt * 120.0) * sin(2.0 * PI * 1550.0 * dt) * 0.18
            } else 0.0
            setStereo(out, i, tick + tock, (tick + tock) * 0.92)
        }
    }

    private fun renderDoorKnock(out: ShortArray, frames: Int, sr: Int, rng: Random) {
        val knockTimes = doubleArrayOf(0.25, 0.58, 0.90)
        for (i in 0 until frames) {
            val t = i.toDouble() / sr
            var sig = 0.0
            for (kt in knockTimes) {
                val dt = t - kt
                if (dt in 0.0..0.28) {
                    val body = sin(2.0 * PI * 145.0 * dt) * exp(-dt * 24.0)
                    val tap = rng.nextDouble(-1.0, 1.0) * exp(-dt * 95.0) * 0.35
                    sig += (body * 0.55 + tap)
                }
            }
            val s = tanh(sig * 1.1) * 0.52
            setStereo(out, i, s * 0.95, s * 0.85)
        }
    }

    private fun renderRoomTone(out: ShortArray, frames: Int, rng: Random) {
        var rL = 0.0
        var rR = 0.0
        for (i in 0 until frames) {
            rL = 0.97 * rL + 0.03 * rng.nextDouble(-1.0, 1.0)
            rR = 0.97 * rR + 0.03 * rng.nextDouble(-1.0, 1.0)
            setStereo(out, i, rL * 0.06, rR * 0.06)
        }
    }

    private fun setStereo(out: ShortArray, frame: Int, left: Double, right: Double) {
        out[frame * 2] = (left * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        out[frame * 2 + 1] = (right * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
}
