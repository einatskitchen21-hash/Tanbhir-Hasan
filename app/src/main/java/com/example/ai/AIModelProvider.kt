package com.example.ai

import com.example.model.AudioLanguage
import com.example.model.ProjectMode
import org.json.JSONObject

data class AnalyzedSceneDto(
    val orderIndex: Int,
    val title: String,
    val summary: String,
    val emotion: String,
    val intensity: Int,
    val setting: String,
    val directions: String = "",
    val recommendedMusicMood: String
)

data class AnalyzedCharacterDto(
    val name: String,
    val role: String,
    val isNarrator: Boolean = false,
    val genderHint: String = "NEUTRAL",
    val ageCategory: String = "ADULT",
    val personality: String = "",
    val speakingStyle: String = "",
    val description: String,
    val language: String,
    val emotionProfile: String,
    val suggestedPreset: String
)

data class AnalyzedSegmentDto(
    val sceneOrder: Int,
    val orderIndex: Int,
    val segmentType: String = "DIALOGUE", // DIALOGUE | NARRATION
    val characterName: String,
    val text: String,
    val emotion: String,
    val direction: String,
    val pauseTag: String,
    val language: String
)

data class DialogueFidelityReport(
    val tokenCoverage: Double,
    val exactLineMatchRatio: Double,
    val totalSourceTokens: Int,
    val preservedTokens: Int,
    val missingSampleTokens: List<String>,
    val passed: Boolean
)

data class AnalyzedScriptResult(
    val detectedLanguage: String,
    val title: String,
    val summary: String,
    val scenes: List<AnalyzedSceneDto>,
    val characters: List<AnalyzedCharacterDto>,
    val segments: List<AnalyzedSegmentDto>,
    val fidelityReport: DialogueFidelityReport? = null
)

interface AIModelProvider {
    suspend fun analyzeOrCreateScript(
        sourceText: String,
        mode: ProjectMode,
        requestedLanguage: AudioLanguage,
        primaryModel: String,
        fallbackModel: String,
        onStreamChunk: (String) -> Unit = {}
    ): Result<AnalyzedScriptResult>

    suspend fun extractTextFromPageImage(
        jpegBytes: ByteArray,
        pageNumber: Int,
        primaryModel: String,
        fallbackModel: String
    ): Result<String>
}

object ScriptAnalysisValidator {
    private val VALID_LANGS = setOf("BN", "EN", "BILINGUAL")
    private val VALID_GENDERS = setOf("MALE", "FEMALE", "NEUTRAL")
    private val VALID_AGES = setOf("CHILD", "YOUTHFUL", "YOUNG_ADULT", "ADULT", "MATURE", "ELDERLY", "TIMELESS")
    private val VALID_SEG_TYPES = setOf("DIALOGUE", "NARRATION")

    // Matches speaker prefixes like "আরিফ:", "মীরাঃ", "ARIF:", "ARIF (whispering) —", "Narrator -"
    private val SPEAKER_LINE_REGEX = Regex(
        """^\s*([^:ঃ\n—–\-()\[\]]{1,48}?)(?:\s*\([^)\n]{0,80}\))?\s*[:ঃ]\s*(.+)$"""
    )
    private val BRACKET_STAGE_CUE_REGEX = Regex("""\[[^\]]{1,240}\]|\([^)]{1,240}\)""")
    // Keeps Bangla Unicode block (U+0980..U+09FF), letters, and digits; splits on punctuation/spaces/danda
    private val TOKEN_REGEX = Regex("""[\u0980-\u09FFA-Za-z0-9']+""")

    private val PLACEHOLDER_NAME_REGEX = Regex(
        """^(speaker\s*\d*|character\s*\d*|unknown|placeholder|tbd|n/a|test)$""",
        RegexOption.IGNORE_CASE
    )

    private val NARRATOR_HINTS = listOf(
        "narrator", "সূত্রধার", "কথক", "বর্ণনাকারী", "নেপথ্য", "কণ্ঠস্বর", "voiceover", "voice over"
    )

    fun normalizeSpeakerName(raw: String): String {
        val cleaned = raw
            .replace(Regex("""\([^)]*\)"""), " ")
            .replace(Regex("""\[[^\]]*]"""), " ")
            .trim()
            .trimEnd(':', 'ঃ', '—', '–', '-', '.')
            .replace(Regex("""\s+"""), " ")
            .trim()
        return cleaned
    }

    private fun speakerLookupKey(raw: String): String =
        normalizeSpeakerName(raw).lowercase()

    fun isPlaceholderName(name: String): Boolean = PLACEHOLDER_NAME_REGEX.matches(name.trim())

    fun looksLikeNarrator(name: String, role: String): Boolean {
        val combined = "$name $role".lowercase()
        return NARRATOR_HINTS.any { it in combined }
    }

    private fun normalizeGender(raw: String?): String {
        val upper = raw?.trim()?.uppercase().orEmpty()
        return when {
            upper in VALID_GENDERS -> upper
            upper.startsWith("M") -> "MALE"
            upper.startsWith("F") -> "FEMALE"
            else -> "NEUTRAL"
        }
    }

    private fun normalizeAgeCategory(raw: String?): String {
        val normalized = raw?.trim()?.uppercase()?.replace('-', '_')?.replace(' ', '_').orEmpty()
        return when {
            normalized in VALID_AGES -> normalized
            "CHILD" in normalized || "KID" in normalized -> "CHILD"
            "YOUTH" in normalized || "TEEN" in normalized -> "YOUTHFUL"
            "YOUNG" in normalized -> "YOUNG_ADULT"
            "ELDER" in normalized || "OLD" in normalized || "SENIOR" in normalized -> "ELDERLY"
            "MATURE" in normalized || "MIDDLE" in normalized -> "MATURE"
            "TIME" in normalized || "NARRAT" in normalized -> "TIMELESS"
            else -> "ADULT"
        }
    }

    fun parseAndValidate(
        rawJson: String,
        mode: ProjectMode,
        sourceText: String
    ): AnalyzedScriptResult {
        require(rawJson.isNotBlank()) { "AI returned an empty response." }
        val root = JSONObject(rawJson)

        val detectedLang = root.optString("detectedLanguage", "").uppercase().let {
            if (it in VALID_LANGS) it else detectLanguageHeuristic(sourceText)
        }
        val title = root.optString("title").trim().ifBlank { "Untitled Production" }.take(160)
        val summary = root.optString("summary").trim().take(1000)

        val scenesArr = root.optJSONArray("scenes")
            ?: throw IllegalArgumentException("Validation error: missing 'scenes' array.")
        require(scenesArr.length() > 0) { "Validation error: at least 1 scene is required." }

        val scenes = buildList {
            for (i in 0 until scenesArr.length()) {
                val obj = scenesArr.getJSONObject(i)
                add(
                    AnalyzedSceneDto(
                        orderIndex = i,
                        title = obj.optString("title", "Scene ${i + 1}").trim().ifBlank { "Scene ${i + 1}" }.take(200),
                        summary = obj.optString("summary", "").trim().take(1500),
                        emotion = obj.optString("emotion", "Neutral").trim().take(80),
                        intensity = obj.optInt("intensity", 5).coerceIn(1, 10),
                        setting = obj.optString("setting", "Studio").trim().take(300),
                        directions = obj.optString("directions", "").trim().take(1000),
                        recommendedMusicMood = obj.optString("recommendedMusicMood", "Warm Ambient").trim().take(120)
                    )
                )
            }
        }

        val charsArr = root.optJSONArray("characters")
            ?: throw IllegalArgumentException("Validation error: missing 'characters' array.")
        require(charsArr.length() > 0) { "Validation error: at least 1 character is required." }

        // Deduplicate characters by normalized lookup key while preserving rich attributes
        val seenChars = LinkedHashMap<String, AnalyzedCharacterDto>()
        for (i in 0 until charsArr.length()) {
            val obj = charsArr.getJSONObject(i)
            val rawName = obj.optString("name", "").trim()
            val cleanedName = normalizeSpeakerName(rawName).take(120)
            require(cleanedName.isNotBlank()) { "Validation error: character #${i + 1} has an empty name." }
            require(!isPlaceholderName(cleanedName) || sourceText.contains(cleanedName, ignoreCase = true)) {
                "Validation error: rejected placeholder character name '$cleanedName'."
            }
            val key = speakerLookupKey(cleanedName)
            val lang = obj.optString("language", detectedLang).uppercase()
            val role = obj.optString("role", "Speaker").trim().ifBlank { "Speaker" }.take(120)
            val isNarrator = obj.optBoolean("isNarrator", false) || looksLikeNarrator(cleanedName, role)
            val candidate = AnalyzedCharacterDto(
                name = cleanedName,
                role = role,
                isNarrator = isNarrator,
                genderHint = normalizeGender(obj.optString("genderHint", "")),
                ageCategory = if (isNarrator && !obj.has("ageCategory")) {
                    "TIMELESS"
                } else {
                    normalizeAgeCategory(obj.optString("ageCategory", "ADULT"))
                },
                personality = obj.optString("personality", "").trim().take(500),
                speakingStyle = obj.optString("speakingStyle", "").trim().take(300),
                description = obj.optString("description", "").trim().take(1000),
                language = if (lang in VALID_LANGS) lang else detectedLang,
                emotionProfile = obj.optString("emotionProfile", "Natural").trim().ifBlank { "Natural" }.take(200),
                suggestedPreset = obj.optString("suggestedPreset", if (isNarrator) "Documentary Narrator" else "Adult Male")
                    .trim()
                    .take(100)
            )
            if (key !in seenChars) {
                seenChars[key] = candidate
            }
        }
        val characters = seenChars.values.toList()
        require(characters.isNotEmpty()) { "Validation error: no valid characters remained after normalization." }

        val segsArr = root.optJSONArray("segments")
            ?: throw IllegalArgumentException("Validation error: missing 'segments' array.")
        require(segsArr.length() > 0) { "Validation error: at least 1 dialogue segment is required." }

        val segments = buildList {
            for (i in 0 until segsArr.length()) {
                val obj = segsArr.getJSONObject(i)
                val text = obj.optString("text", "").trim()
                if (text.isBlank()) continue

                val rawSpeaker = obj.optString("characterName", "").trim()
                val speakerKey = speakerLookupKey(rawSpeaker)
                val resolvedChar = seenChars[speakerKey]
                    ?: throw IllegalArgumentException(
                        "Validation error: segment #${i + 1} references unknown speaker '$rawSpeaker'."
                    )

                val rawSegType = obj.optString("segmentType", "").trim().uppercase()
                val segmentType = when {
                    rawSegType in VALID_SEG_TYPES -> rawSegType
                    resolvedChar.isNarrator -> "NARRATION"
                    else -> "DIALOGUE"
                }

                val segLang = obj.optString("language", detectedLang).uppercase()
                add(
                    AnalyzedSegmentDto(
                        sceneOrder = obj.optInt("sceneOrder", 0).coerceIn(0, scenes.lastIndex),
                        orderIndex = size,
                        segmentType = segmentType,
                        characterName = resolvedChar.name,
                        text = text.take(10_000),
                        emotion = obj.optString("emotion", "Neutral").trim().ifBlank { "Neutral" }.take(80),
                        direction = obj.optString("direction", "Natural delivery").trim().take(300),
                        pauseTag = obj.optString("pauseTag", "[pause:350ms]").trim().ifBlank { "[pause:350ms]" }.take(60),
                        language = if (segLang in VALID_LANGS) segLang else detectedLang
                    )
                )
            }
        }
        require(segments.isNotEmpty()) { "Validation error: no valid dialogue segments remained after parsing." }

        // Strict exact-dialogue fidelity check for Script-to-Audio mode
        val fidelity = if (mode == ProjectMode.SCRIPT) {
            verifyExactDialoguePreservation(sourceText, segments).also { report ->
                require(report.passed) {
                    val pct = (report.tokenCoverage * 100).toInt()
                    val sample = report.missingSampleTokens.take(5).joinToString(", ")
                    "Validation error: Script-to-Audio dropped or altered source dialogue ($pct% preserved; missing: $sample)."
                }
            }
        } else {
            verifyExactDialoguePreservation(sourceText, segments)
        }

        return AnalyzedScriptResult(
            detectedLanguage = detectedLang,
            title = title,
            summary = summary,
            scenes = scenes,
            characters = characters,
            segments = segments,
            fidelityReport = fidelity
        )
    }

    /**
     * Checks how accurately spoken segment text preserves original spoken lines from the source script.
     * Strips bracketed/parenthetical stage cues and speaker prefixes (`আরিফ:`, `ARIF:`) before tokenizing
     * so pure acting directions are not counted as missing spoken dialogue.
     */
    fun verifyExactDialoguePreservation(
        sourceText: String,
        segments: List<AnalyzedSegmentDto>,
        minCoverageThreshold: Double = 0.78
    ): DialogueFidelityReport {
        val expectedLines = sourceText.lines().mapNotNull { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isBlank()) return@mapNotNull null
            // Skip pure bracketed stage-direction lines like "[দৃশ্য ১: কমলাপুর স্টেশন]"
            val withoutCues = BRACKET_STAGE_CUE_REGEX.replace(trimmed, " ").trim()
            if (withoutCues.isBlank()) return@mapNotNull null
            val match = SPEAKER_LINE_REGEX.matchEntire(withoutCues)
            val spokenPart = match?.groupValues?.getOrNull(2)?.trim() ?: withoutCues
            spokenPart.takeIf { it.isNotBlank() }
        }

        val sourceTokens = expectedLines
            .flatMap { tokenize(it) }
            .map { it.lowercase() }
        if (sourceTokens.isEmpty()) {
            return DialogueFidelityReport(1.0, 1.0, 0, 0, emptyList(), true)
        }

        val outputTokens = segments
            .flatMap { tokenize(it.text) }
            .map { it.lowercase() }

        // Multiset overlap preserves repeated lines/words accurately
        val outCounts = mutableMapOf<String, Int>()
        outputTokens.forEach { tok -> outCounts[tok] = (outCounts[tok] ?: 0) + 1 }

        var preserved = 0
        val missing = mutableListOf<String>()
        for (tok in sourceTokens) {
            val avail = outCounts[tok] ?: 0
            if (avail > 0) {
                preserved++
                outCounts[tok] = avail - 1
            } else if (missing.size < 12) {
                missing.add(tok)
            }
        }

        val coverage = preserved.toDouble() / sourceTokens.size.toDouble()
        val normalizedOutputJoined = segments.joinToString(" ") { normalizeForComparison(it.text) }
        val exactLines = expectedLines.count { line ->
            val norm = normalizeForComparison(line)
            norm.isNotEmpty() && normalizedOutputJoined.contains(norm)
        }
        val exactRatio = if (expectedLines.isNotEmpty()) exactLines.toDouble() / expectedLines.size.toDouble() else 1.0

        return DialogueFidelityReport(
            tokenCoverage = coverage.coerceIn(0.0, 1.0),
            exactLineMatchRatio = exactRatio.coerceIn(0.0, 1.0),
            totalSourceTokens = sourceTokens.size,
            preservedTokens = preserved,
            missingSampleTokens = missing,
            passed = coverage >= minCoverageThreshold
        )
    }

    private fun tokenize(text: String): List<String> =
        TOKEN_REGEX.findAll(text).map { it.value }.toList()

    private fun normalizeForComparison(text: String): String =
        text.replace(Regex("""\s+"""), " ")
            .replace(Regex("""[“”"'‘’]"""), "")
            .trim()
            .lowercase()

    fun detectLanguageHeuristic(text: String): String {
        val bnCount = text.count { it.code in 0x0980..0x09FF }
        val enCount = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        val total = (bnCount + enCount).coerceAtLeast(1)
        val bnRatio = bnCount.toDouble() / total
        return when {
            bnRatio >= 0.72 -> "BN"
            bnRatio <= 0.12 -> "EN"
            else -> "BILINGUAL"
        }
    }
}
