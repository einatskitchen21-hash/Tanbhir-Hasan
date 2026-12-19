package com.example.ai

import android.graphics.BitmapFactory
import android.util.Log
import com.example.model.AudioLanguage
import com.example.model.ProjectMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiAIProvider"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class GeminiAIModelProvider : AIModelProvider {

    private val scriptSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.enumeration(
                values = listOf("BN", "EN", "BILINGUAL"),
                description = "Detected primary language of the script"
            ),
            "title" to Schema.string(description = "Concise title for the audio production"),
            "summary" to Schema.string(description = "Brief 1-2 sentence production summary"),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "orderIndex" to Schema.integer(),
                        "title" to Schema.string(description = "Scene title preserving script language"),
                        "summary" to Schema.string(description = "Brief dramatic action summary"),
                        "emotion" to Schema.string(description = "Dominant scene emotion"),
                        "intensity" to Schema.integer(description = "1 to 10 dramatic intensity"),
                        "setting" to Schema.string(description = "Physical location and time of day"),
                        "directions" to Schema.string(description = "Stage, SFX, ambience, and audio directions extracted from scene headings or brackets — never spoken dialogue"),
                        "recommendedMusicMood" to Schema.string(description = "e.g., Suspense, Warm Ambient, Emotional Piano, Documentary Pulse, Lo-Fi")
                    )
                )
            ),
            "characters" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Exact character or narrator name as written in the script (without trailing colon or parentheticals)"),
                        "role" to Schema.string(description = "Narrative role, e.g., Protagonist, Narrator / সূত্রধার, Stationmaster, Host"),
                        "isNarrator" to Schema.boolean(description = "True only for narrator/কথক/সূত্রধার/voiceover lines"),
                        "genderHint" to Schema.enumeration(
                            values = listOf("MALE", "FEMALE", "NEUTRAL"),
                            description = "Voice casting gender inferred from name, pronouns, or context"
                        ),
                        "ageCategory" to Schema.enumeration(
                            values = listOf("CHILD", "YOUTHFUL", "YOUNG_ADULT", "ADULT", "MATURE", "ELDERLY", "TIMELESS"),
                            description = "Age category inferred from script cues (e.g., বৃদ্ধ -> ELDERLY, তরুণী -> YOUTHFUL/YOUNG_ADULT)"
                        ),
                        "personality" to Schema.string(description = "2-4 concise personality traits inferred strictly from the script"),
                        "speakingStyle" to Schema.string(description = "Vocal cadence, formality, accent/register, and energy (e.g., Measured authoritative Dhaka Bangla, anxious fast-paced whisper)"),
                        "description" to Schema.string(description = "Short character bio grounded in the script"),
                        "language" to Schema.enumeration(listOf("BN", "EN", "BILINGUAL")),
                        "emotionProfile" to Schema.string(description = "Dominant emotional range across the script"),
                        "suggestedPreset" to Schema.string(
                            description = "One of: Adult Male, Adult Female, Mature Male, Mature Female, Elderly, Youthful, Documentary Narrator, Podcast Host, Dramatic"
                        )
                    )
                )
            ),
            "segments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneOrder" to Schema.integer(description = "Zero-based index referencing scenes array"),
                        "orderIndex" to Schema.integer(description = "Zero-based chronological segment order"),
                        "segmentType" to Schema.enumeration(
                            values = listOf("DIALOGUE", "NARRATION"),
                            description = "NARRATION for narrator/সূত্রধার/descriptive storytelling voiceover; DIALOGUE for spoken character lines"
                        ),
                        "characterName" to Schema.string(description = "Must EXACTLY match a name in the characters array"),
                        "text" to Schema.string(description = "EXACT spoken dialogue or narration only. NEVER include speaker names, stage directions, SFX tags, or parenthetical acting cues here"),
                        "emotion" to Schema.string(description = "Specific emotion for this line"),
                        "direction" to Schema.string(description = "Performance/acting direction and nearby stage/SFX cue metadata"),
                        "pauseTag" to Schema.string(description = "Pause after line: [pause:350ms], [pause:700ms], [breath], or [dramatic]"),
                        "language" to Schema.enumeration(listOf("BN", "EN", "BILINGUAL"))
                    )
                )
            )
        )
    )

    private val systemPrompt = content("system") {
        text(
            """
            You are AudioVerse AI, a principal audio drama director and bilingual (Bangla & English) script analyst.
            Your job is to extract real, script-grounded characters, scenes, narration, stage directions, dialogue ownership,
            age categories, personality traits, emotions, and speaking styles into strict JSON matching the schema.

            CRITICAL RULES:
            1. NEVER invent placeholder characters (like "Speaker 1", "Character A", "Unknown") when real names, roles, or narrators exist in the script.
            2. Recognize Bangla and English script conventions:
               - Bangla speaker labels: "আরিফ:", "মীরাঃ", "সূত্রধার:", "কথক:", "বৃদ্ধ স্টেশনমাস্টার:"
               - English speaker labels: "ARIF:", "NARRATOR:", "HOST (smiling):"
               - Stage/audio directions: "[দৃশ্য ১: ...]", "[SFX: ...]", "(ঝুম বৃষ্টি পড়ছে)", "(নীরবে)", "(whispers)"
            3. Separate narration cleanly from dialogue: assign descriptive storytelling/সূত্রধার/কথক lines to a Narrator character with isNarrator=true and segmentType="NARRATION".
            4. Put ALL stage directions, ambience, SFX, whispers, laughs, and parenthetical cues into `scenes[].directions` and `segments[].direction` — NEVER inside `segments[].text`.
            5. Every `segments[].characterName` MUST match a `characters[].name` string identically.
            6. Deduplicate speakers: strip trailing colons/visargas/parentheticals from `characters[].name`.
            7. Ground `ageCategory`, `genderHint`, `personality`, `emotionProfile`, and `speakingStyle` strictly in textual evidence from the script.
            """.trimIndent()
        )
    }

    private fun thinkingLevelFor(modelName: String): ThinkingLevel =
        if (modelName.contains("flash-lite", ignoreCase = true)) {
            ThinkingLevel.MINIMAL
        } else {
            // gemini-4-hydrogen and gemini-3.8-flash reject MINIMAL with HTTP 400.
            ThinkingLevel.LOW
        }

    private fun buildStructuredModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scriptSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = thinkingLevelFor(modelName)
                }
            }
        )

    private fun buildOcrModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = thinkingLevelFor(modelName)
                }
            }
        )

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamJson(
        model: GenerativeModel,
        prompt: String,
        onStreamChunk: (String) -> Unit
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onStreamChunk(buffer.toString())
            }
        }
        return buffer.toString()
    }

    override suspend fun analyzeOrCreateScript(
        sourceText: String,
        mode: ProjectMode,
        requestedLanguage: AudioLanguage,
        primaryModel: String,
        fallbackModel: String,
        onStreamChunk: (String) -> Unit
    ): Result<AnalyzedScriptResult> = try {
        val safePrimary = primaryModel.ifBlank { "gemini-4-hydrogen" }
        val safeFallback = fallbackModel.ifBlank { "gemini-3.5-flash-lite" }
        val primary = buildStructuredModel(safePrimary)
        val fallback = buildStructuredModel(safeFallback)

        val modeDirective = when (mode) {
            ProjectMode.SCRIPT -> """
                MODE: SCRIPT-TO-AUDIO.
                STRICT VERBATIM RULE: Preserve EVERY spoken dialogue and narration sentence from the source script EXACTLY word-for-word.
                Do NOT rewrite, translate, summarize, paraphrase, or drop ANY spoken line.
                Extract stage directions, SFX, and parentheticals into `scenes[].directions` and `segments[].direction` — NOT inside `segments[].text`.
            """.trimIndent()
            ProjectMode.PODCAST -> """
                MODE: PODCAST CREATION.
                Create an engaging, natural 2-host or 3-speaker studio podcast script (8-16 turns) exploring the topic deeply.
                Give each host a distinct name, personality, age category, and speaking style.
            """.trimIndent()
            ProjectMode.DRAMA -> """
                MODE: AUDIO DRAMA.
                Preserve any named characters and quoted/labeled dialogue from the input, and structure dramatic scenes (2-4 scenes if appropriate).
                Extract scene directions, sound/atmosphere cues, emotional arcs, and distinct speaking styles for every character.
            """.trimIndent()
            ProjectMode.STORY -> """
                MODE: NARRATED STORY.
                Assign descriptive prose to a Narrator character (isNarrator=true, segmentType="NARRATION") and every quoted/spoken line
                to its actual character with distinct age, personality, emotion, and speaking style.
            """.trimIndent()
        }

        val langDirective = when (requestedLanguage) {
            AudioLanguage.BN -> "OUTPUT LANGUAGE: Natural Bangladeshi Bangla (বাংলা লিপি). Preserve Bangla spelling, names, and Dhaka prosody."
            AudioLanguage.EN -> "OUTPUT LANGUAGE: Clear international English."
            AudioLanguage.BILINGUAL -> "OUTPUT LANGUAGE: Preserve mixed Bangla (বাংলা) and English dialogue and names verbatim without translating either."
        }

        val prompt = """
            Analyze the input script/brief below and output strict structured JSON matching the response schema.

            $modeDirective
            $langDirective

            INPUT MATERIAL:
            ${sourceText.take(24_000)}
        """.trimIndent()

        val rawJson = runWithFallback(primary, fallback) { model ->
            streamJson(model, prompt, onStreamChunk)
        }

        val validated = try {
            ScriptAnalysisValidator.parseAndValidate(rawJson, mode, sourceText)
        } catch (validationError: Exception) {
            // One targeted recovery retry on fallback model if the first structured output failed validation
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "First structured JSON failed validation; retrying once on $safeFallback", validationError)
            val retryPrompt = """
                $prompt

                CORRECTION REQUIRED:
                Your previous JSON failed strict validation with: ${validationError.message}
                Fix the error carefully: ensure every speaker in `segments[].characterName` matches a unique entry in `characters[].name`,
                never use placeholder names, preserve EVERY exact spoken line verbatim, and separate stage directions into metadata only.
            """.trimIndent()
            val retryJson = withTimeout(FALLBACK_TIMEOUT_MS) {
                streamJson(fallback, retryPrompt, onStreamChunk)
            }
            ScriptAnalysisValidator.parseAndValidate(retryJson, mode, sourceText)
        }

        Result.success(validated)
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Script analysis timed out", e)
        Result.failure(Exception("Gemini analysis timed out. Please try a shorter excerpt or retry."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Script analysis failed", e)
        Result.failure(e)
    }

    override suspend fun extractTextFromPageImage(
        jpegBytes: ByteArray,
        pageNumber: Int,
        primaryModel: String,
        fallbackModel: String
    ): Result<String> = try {
        val bitmap = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
            ?: return Result.failure(Exception("Could not decode PDF page $pageNumber image."))
        val extracted = try {
            val primary = buildOcrModel(primaryModel.ifBlank { "gemini-4-hydrogen" })
            val fallback = buildOcrModel(fallbackModel.ifBlank { "gemini-3.5-flash-lite" })

            val prompt = content {
                image(bitmap)
                text(
                    "Perform exact OCR transcription of page $pageNumber. Preserve ALL Bangla (বাংলা) and English text verbatim, " +
                        "including speaker names, colons, stage directions, and punctuation. Output only the extracted text with no commentary."
                )
            }

            runWithFallback(primary, fallback) { model ->
                model.generateContent(prompt).text.orEmpty()
            }
        } finally {
            bitmap.recycle()
        }
        Result.success(extracted.trim())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "OCR failed on page $pageNumber", e)
        Result.failure(e)
    }
}
