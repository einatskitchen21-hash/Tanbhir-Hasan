package com.example.ai

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.audio.AudioProcessingService
import com.example.model.PronunciationEntry
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.MultiSpeakerVoiceConfig
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeakerVoiceConfig
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

private const val TAG = "TtsEngine"

enum class TtsProviderMode(val label: String, val bnLabel: String) {
    GEMINI_CLOUD("Gemini Studio TTS", "Gemini স্টুডিও TTS"),
    DEVICE_LOCAL("On-Device Preview TTS", "ডিভাইস লোকাল TTS")
}

data class TtsSynthesisRequest(
    val text: String,
    val voiceId: String,
    val languageCode: String,
    val emotion: String,
    val direction: String,
    val pauseTag: String,
    val speechRate: Double = 1.0,
    val pitchShift: Double = 0.0,
    val sampleRateHz: Int = 24000,
    val modelId: String = "gemini-3.1-flash-tts-preview",
    val providerMode: TtsProviderMode = TtsProviderMode.GEMINI_CLOUD,
    val pronunciationRules: List<PronunciationEntry> = emptyList(),
    val speakingStyle: String = "",
    val personality: String = "",
    val speakerName: String = "Speaker",
)

data class TwoSpeakerTurn(
    val speakerName: String,
    val voiceId: String,
    val text: String,
    val emotion: String = "Natural",
    val direction: String = ""
)

data class TtsSynthesisResult(
    val wavFile: File,
    val durationMs: Long,
    val sampleRateHz: Int,
    val cacheKey: String,
    val fromCache: Boolean,
    val engineUsed: String
)

class TtsEngine(
    private val context: Context,
    private val audioProcessor: AudioProcessingService
) {
    private val cacheDir: File by lazy {
        File(context.filesDir, "audioverse/segment_cache").apply { mkdirs() }
    }

    fun computeCacheKey(req: TtsSynthesisRequest): String {
        val raw = listOf(
            req.providerMode.name,
            req.modelId,
            req.voiceId,
            req.languageCode,
            req.emotion,
            req.direction,
            req.speakingStyle,
            req.personality,
            req.speakerName,
            "%.2f".format(Locale.US, req.speechRate),
            "%.2f".format(Locale.US, req.pitchShift),
            req.sampleRateHz.toString(),
            req.text,
            req.pronunciationRules.joinToString("|") { "${it.term}=${it.phoneticHint}" }
        ).joinToString("::")
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun applyPronunciationDictionary(text: String, rules: List<PronunciationEntry>): String {
        var result = text
        for (rule in rules) {
            if (rule.term.isNotBlank() && rule.phoneticHint.isNotBlank()) {
                result = result.replace(rule.term, rule.phoneticHint, ignoreCase = true)
            }
        }
        return result
    }

    fun resolveBcp47Language(languageCode: String, text: String): String = when {
        languageCode.equals("BN", ignoreCase = true) -> "bn-BD"
        languageCode.equals("EN", ignoreCase = true) -> "en-US"
        text.any { it.code in 0x0980..0x09FF } -> "bn-BD"
        else -> "en-US"
    }

    /**
     * Builds the structured acting/style metadata directive passed via SpeechMetadata.style
     * so emotional cues, pace, and delivery guidance stay strictly separate from spoken dialogue.
     */
    fun buildStyleMetadataDirective(req: TtsSynthesisRequest): String = buildList {
        if (req.emotion.isNotBlank()) add("emotion: ${req.emotion}")
        if (req.speakingStyle.isNotBlank()) add("speaking style: ${req.speakingStyle}")
        if (req.personality.isNotBlank()) add("character personality: ${req.personality}")
        if (req.direction.isNotBlank()) add("delivery: ${req.direction}")
        when {
            req.speechRate <= 0.85 -> add("pace: slow and deliberate")
            req.speechRate >= 1.18 -> add("pace: brisk and energetic")
            else -> add("pace: natural steady")
        }
        when {
            req.pitchShift <= -1.5 -> add("vocal register: deeper and lower")
            req.pitchShift >= 1.5 -> add("vocal register: lighter and brighter")
        }
    }.joinToString("; ")

    suspend fun synthesizeSegment(
        request: TtsSynthesisRequest,
        forceRegenerate: Boolean = false
    ): Result<TtsSynthesisResult> = withContext(Dispatchers.IO) {
        val cacheKey = computeCacheKey(request)
        val cachedFile = File(cacheDir, "$cacheKey.wav")
        if (!forceRegenerate && cachedFile.exists() && cachedFile.length() > 44L) {
            val info = audioProcessor.inspectWavFile(cachedFile)
            if (info != null && info.durationMs > 0L) {
                return@withContext Result.success(
                    TtsSynthesisResult(
                        wavFile = cachedFile,
                        durationMs = info.durationMs,
                        sampleRateHz = info.sampleRateHz,
                        cacheKey = cacheKey,
                        fromCache = true,
                        engineUsed = "Cache (${request.modelId})"
                    )
                )
            }
        }

        val spokenText = applyPronunciationDictionary(request.text, request.pronunciationRules)
        return@withContext when (request.providerMode) {
            TtsProviderMode.GEMINI_CLOUD -> synthesizeWithGemini(request, spokenText, cacheKey, cachedFile)
            TtsProviderMode.DEVICE_LOCAL -> synthesizeWithDeviceTts(request, spokenText, cacheKey, cachedFile)
        }
    }

    /**
     * Synthesizes a native Gemini two-speaker dialogue exchange using MultiSpeakerVoiceConfig.
     * Enforces the strict Gemini TTS rule: exactly two distinct speakers.
     * For 3+ characters or single-character voice replacement, use turn-by-turn synthesizeSegment().
     */
    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeTwoSpeakerScene(
        turns: List<TwoSpeakerTurn>,
        languageCode: String,
        sampleRateHz: Int = 24000,
        modelId: String = "gemini-3.1-flash-tts-preview",
        pronunciationRules: List<PronunciationEntry> = emptyList()
    ): Result<TtsSynthesisResult> = withContext(Dispatchers.IO) {
        try {
            val distinctSpeakers = turns.associate { it.speakerName to it.voiceId }
            require(distinctSpeakers.size == 2) {
                "Gemini MultiSpeakerVoiceConfig requires exactly 2 speakers (found ${distinctSpeakers.size})."
            }
            val speakerConfigs = distinctSpeakers.entries.map { (name, voiceId) ->
                SpeakerVoiceConfig(speaker = name, voice = Voice(voiceName = voiceId))
            }
            val joinedText = turns.joinToString(" ") { it.text }
            val bcp47 = resolveBcp47Language(languageCode, joinedText)

            val model = Firebase.ai.generativeModel(
                modelName = modelId.ifBlank { "gemini-3.1-flash-tts-preview" },
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(
                        multiSpeakerVoiceConfig = MultiSpeakerVoiceConfig(speakerConfigs),
                        languageCode = bcp47
                    )
                }
            )

            val requestContent = content("user") {
                turns.forEach { turn ->
                    val spoken = applyPronunciationDictionary(turn.text, pronunciationRules)
                    val style = listOfNotNull(
                        turn.emotion.takeIf { it.isNotBlank() }?.let { "emotion: $it" },
                        turn.direction.takeIf { it.isNotBlank() }?.let { "delivery: $it" }
                    ).joinToString("; ")
                    text(
                        spoken,
                        SpeechMetadata(
                            speaker = turn.speakerName,
                            style = style.ifBlank { "natural conversational studio delivery" }
                        )
                    )
                }
            }

            val response = withTimeout(45_000L) {
                model.generateContent(requestContent)
            }
            val audioPart = response.candidates
                .flatMap { it.content.parts }
                .filterIsInstance<InlineDataPart>()
                .firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) }
                ?: return@withContext Result.failure(
                    IllegalStateException("Gemini multi-speaker TTS returned no audio bytes.")
                )

            val rawBytes = audioPart.inlineData
            val parsedRate = Regex("rate=(\\d+)").find(audioPart.mimeType.lowercase())
                ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
            val wavBytes = if (audioProcessor.hasWavHeader(rawBytes)) {
                audioProcessor.resampleWavBytesIfNeeded(rawBytes, sampleRateHz)
            } else {
                audioProcessor.wrapPcm16ToWav(rawBytes, parsedRate, 1, sampleRateHz)
            }
            val key = MessageDigest.getInstance("SHA-256")
                .digest("multi::$modelId::$distinctSpeakers::$joinedText".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }.take(32)
            val outFile = File(cacheDir, "$key.wav")
            outFile.writeBytes(wavBytes)
            val info = audioProcessor.inspectWavFile(outFile)
                ?: return@withContext Result.failure(IllegalStateException("Invalid multi-speaker WAV output."))

            Result.success(
                TtsSynthesisResult(
                    wavFile = outFile,
                    durationMs = info.durationMs,
                    sampleRateHz = info.sampleRateHz,
                    cacheKey = key,
                    fromCache = false,
                    engineUsed = "$modelId (2-speaker)"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini two-speaker TTS failed", e)
            Result.failure(e)
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeWithGemini(
        req: TtsSynthesisRequest,
        spokenText: String,
        cacheKey: String,
        outputFile: File
    ): Result<TtsSynthesisResult> = try {
        val voice = Voice(voiceName = req.voiceId)
        val bcp47 = resolveBcp47Language(req.languageCode, spokenText)
        val modelName = req.modelId.ifBlank { "gemini-3.1-flash-tts-preview" }

        val model = Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = voice, languageCode = bcp47)
            }
        )

        // Strict Gemini TTS rule: put acting/emotion/delivery cues inside SpeechMetadata, NOT inside spoken text.
        val styleDirective = buildStyleMetadataDirective(req)
        val requestContent = content("user") {
            text(
                spokenText,
                SpeechMetadata(
                    speaker = req.speakerName.ifBlank { req.voiceId },
                    style = styleDirective.ifBlank { "natural studio delivery" }
                )
            )
        }

        val response = withTimeout(35_000L) {
            model.generateContent(requestContent)
        }

        val audioPart = response.candidates
            .flatMap { it.content.parts }
            .filterIsInstance<InlineDataPart>()
            .firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) }

        if (audioPart == null || audioPart.inlineData.isEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "Model '$modelName' returned no inline audio bytes. " +
                        "Verify AI Logic TTS availability or switch to On-Device Preview TTS for instant local audition."
                )
            )
        }

        val rawBytes = audioPart.inlineData
        val mime = audioPart.mimeType.lowercase()
        val parsedSampleRate = Regex("rate=(\\d+)").find(mime)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24000
        val baseWav = if (audioProcessor.hasWavHeader(rawBytes)) {
            audioProcessor.resampleWavBytesIfNeeded(rawBytes, req.sampleRateHz)
        } else {
            audioProcessor.wrapPcm16ToWav(rawBytes, parsedSampleRate, 1, req.sampleRateHz)
        }
        // Apply fine-grained studio speed/pitch DSP when sliders move off neutral
        val shapedWav = audioProcessor.applyPitchAndSpeedToWav(
            wavBytes = baseWav,
            targetSampleRate = req.sampleRateHz,
            speechRate = req.speechRate,
            pitchShiftSemitones = req.pitchShift
        )

        outputFile.writeBytes(shapedWav)
        val info = audioProcessor.inspectWavFile(outputFile)
            ?: return Result.failure(IllegalStateException("Synthesized audio WAV header could not be verified."))

        Result.success(
            TtsSynthesisResult(
                wavFile = outputFile,
                durationMs = info.durationMs,
                sampleRateHz = info.sampleRateHz,
                cacheKey = cacheKey,
                fromCache = false,
                engineUsed = "$modelName (${req.voiceId})"
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Gemini TTS failed for voice=${req.voiceId}, model=${req.modelId}", e)
        Result.failure(e)
    }

    private suspend fun synthesizeWithDeviceTts(
        req: TtsSynthesisRequest,
        spokenText: String,
        cacheKey: String,
        outputFile: File
    ): Result<TtsSynthesisResult> = try {
        val tempFile = File(cacheDir, "${cacheKey}_raw.wav")
        val synthOk = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Result<Unit>> { cont ->
                var ttsRef: TextToSpeech? = null
                ttsRef = TextToSpeech(context.applicationContext) { status ->
                    if (status != TextToSpeech.SUCCESS) {
                        if (cont.isActive) cont.resume(Result.failure(IllegalStateException("Android TextToSpeech initialization failed.")))
                        ttsRef?.shutdown()
                        return@TextToSpeech
                    }
                    val engine = ttsRef ?: return@TextToSpeech
                    val locale = if (req.languageCode.equals("BN", ignoreCase = true) ||
                        spokenText.any { it.code in 0x0980..0x09FF }
                    ) {
                        Locale.forLanguageTag("bn-BD")
                    } else {
                        Locale.US
                    }
                    engine.language = locale
                    val voiceInfo = VoiceCatalog.byId(req.voiceId)
                    val pitch = (voiceInfo.pitchFactor + (req.pitchShift.toFloat() * 0.04f)).coerceIn(0.6f, 1.5f)
                    engine.setPitch(pitch)
                    engine.setSpeechRate(req.speechRate.toFloat().coerceIn(0.6f, 1.8f))

                    val utteranceId = UUID.randomUUID().toString()
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) = Unit
                        override fun onDone(id: String?) {
                            if (cont.isActive) cont.resume(Result.success(Unit))
                            engine.shutdown()
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) {
                            if (cont.isActive) cont.resume(Result.failure(IllegalStateException("On-device TTS synthesis error.")))
                            engine.shutdown()
                        }
                        override fun onError(id: String?, errorCode: Int) {
                            if (cont.isActive) cont.resume(Result.failure(IllegalStateException("On-device TTS error code $errorCode.")))
                            engine.shutdown()
                        }
                    })
                    val res = engine.synthesizeToFile(spokenText, Bundle(), tempFile, utteranceId)
                    if (res != TextToSpeech.SUCCESS && cont.isActive) {
                        cont.resume(Result.failure(IllegalStateException("On-device TTS rejected synthesis request.")))
                        engine.shutdown()
                    }
                }
                cont.invokeOnCancellation {
                    ttsRef.stop()
                    ttsRef.shutdown()
                }
            }
        }
        synthOk.getOrThrow()
        if (!tempFile.exists() || tempFile.length() <= 44L) {
            return Result.failure(IllegalStateException("On-device TTS produced an empty audio file."))
        }
        val normalized = audioProcessor.resampleWavBytesIfNeeded(tempFile.readBytes(), req.sampleRateHz)
        outputFile.writeBytes(normalized)
        tempFile.delete()
        val info = audioProcessor.inspectWavFile(outputFile)
            ?: return Result.failure(IllegalStateException("Invalid WAV output from on-device TTS."))
        Result.success(
            TtsSynthesisResult(
                wavFile = outputFile,
                durationMs = info.durationMs,
                sampleRateHz = info.sampleRateHz,
                cacheKey = cacheKey,
                fromCache = false,
                engineUsed = "On-Device TTS (${req.voiceId})"
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Device TTS failed", e)
        Result.failure(e)
    }

    fun deleteCachedAudioForVoice(cacheKey: String) {
        if (cacheKey.isBlank()) return
        File(cacheDir, "$cacheKey.wav").delete()
    }
}
