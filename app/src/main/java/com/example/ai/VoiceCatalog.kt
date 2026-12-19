package com.example.ai

import com.example.model.VoiceInfo

object VoiceCatalog {
    val presetCategories = listOf(
        "All",
        "Adult Male",
        "Adult Female",
        "Mature Male",
        "Mature Female",
        "Elderly",
        "Youthful",
        "Documentary Narrator",
        "Podcast Host",
        "Dramatic"
    )

    val genderFilters = listOf("All", "Male", "Female")

    val emotionalStyles = listOf(
        "Natural",
        "Warm",
        "Dramatic",
        "Calm",
        "Suspense",
        "Whispered",
        "Cheerful",
        "Melancholic",
        "Authoritative",
        "Urgent"
    )

    // Authentic Google Gemini prebuilt voice identifiers (never invented IDs).
    val voices: List<VoiceInfo> = listOf(
        VoiceInfo(
            id = "Kore", displayName = "Kore", gender = "Female",
            pitchProfile = "Mid", style = "Firm & Clear", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Podcast co-host, news anchor, articulate protagonist",
            presetCategory = "Podcast Host", pitchFactor = 1.0f
        ),
        VoiceInfo(
            id = "Charon", displayName = "Charon", gender = "Male",
            pitchProfile = "Low-Mid", style = "Informative & Calm", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Documentary narrator, mentor, authoritative host",
            presetCategory = "Documentary Narrator", pitchFactor = 0.88f
        ),
        VoiceInfo(
            id = "Aoede", displayName = "Aoede", gender = "Female",
            pitchProfile = "Mid-High", style = "Breezy & Warm", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Storyteller, warm conversational host, romantic lead",
            presetCategory = "Adult Female", pitchFactor = 1.04f
        ),
        VoiceInfo(
            id = "Orus", displayName = "Orus", gender = "Male",
            pitchProfile = "Low", style = "Firm & Grounded", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Dramatic lead, serious investigator, elder brother",
            presetCategory = "Mature Male", pitchFactor = 0.84f
        ),
        VoiceInfo(
            id = "Puck", displayName = "Puck", gender = "Male",
            pitchProfile = "Mid-High", style = "Upbeat & Lively", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Youthful friend, energetic podcast host, comedy",
            presetCategory = "Youthful", pitchFactor = 1.08f
        ),
        VoiceInfo(
            id = "Fenrir", displayName = "Fenrir", gender = "Male",
            pitchProfile = "Low", style = "Excitable & Bold", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Action hero, intense drama antagonist, trailer voice",
            presetCategory = "Dramatic", pitchFactor = 0.82f
        ),
        VoiceInfo(
            id = "Leda", displayName = "Leda", gender = "Female",
            pitchProfile = "High", style = "Youthful & Bright", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Young student, curious listener, light fiction",
            presetCategory = "Youthful", pitchFactor = 1.12f
        ),
        VoiceInfo(
            id = "Zephyr", displayName = "Zephyr", gender = "Female",
            pitchProfile = "Mid", style = "Bright & Crisp", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Tech podcast host, modern explainer, upbeat narrator",
            presetCategory = "Podcast Host", pitchFactor = 1.02f
        ),
        VoiceInfo(
            id = "Gacrux", displayName = "Gacrux", gender = "Female",
            pitchProfile = "Low-Mid", style = "Mature & Composed", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Mature female lead, mother, seasoned advisor",
            presetCategory = "Mature Female", pitchFactor = 0.92f
        ),
        VoiceInfo(
            id = "Schedar", displayName = "Schedar", gender = "Male",
            pitchProfile = "Low-Mid", style = "Even & Measured", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Long-form audiobook narrator, historical commentary",
            presetCategory = "Documentary Narrator", pitchFactor = 0.87f
        ),
        VoiceInfo(
            id = "Sadaltager", displayName = "Sadaltager", gender = "Male",
            pitchProfile = "Low", style = "Knowledgeable & Deep", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Elderly scholar, grandfather, philosophical narrator",
            presetCategory = "Elderly", pitchFactor = 0.78f
        ),
        VoiceInfo(
            id = "Vindemiatrix", displayName = "Vindemiatrix", gender = "Female",
            pitchProfile = "Mid-Low", style = "Gentle & Wise", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Grandmother, calm guide, reflective drama scenes",
            presetCategory = "Elderly", pitchFactor = 0.89f
        ),
        VoiceInfo(
            id = "Sulafat", displayName = "Sulafat", gender = "Female",
            pitchProfile = "Mid", style = "Warm & Expressive", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Emotional drama, literary fiction, heartfelt Bangla stories",
            presetCategory = "Dramatic", pitchFactor = 0.98f
        ),
        VoiceInfo(
            id = "Achird", displayName = "Achird", gender = "Male",
            pitchProfile = "Mid", style = "Friendly & Natural", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Everyday adult male, interview guest, casual dialogue",
            presetCategory = "Adult Male", pitchFactor = 0.96f
        ),
        VoiceInfo(
            id = "Enceladus", displayName = "Enceladus", gender = "Male",
            pitchProfile = "Low-Mid", style = "Breathy & Intimate", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Suspenseful thriller, whispered monologue, nocturnal story",
            presetCategory = "Dramatic", pitchFactor = 0.85f
        ),
        VoiceInfo(
            id = "Despina", displayName = "Despina", gender = "Female",
            pitchProfile = "Mid", style = "Smooth & Polished", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Audiobook narration, calm corporate/editorial voice",
            presetCategory = "Mature Female", pitchFactor = 0.97f
        ),
        VoiceInfo(
            id = "Iapetus", displayName = "Iapetus", gender = "Male",
            pitchProfile = "Mid", style = "Clear & Direct", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Explainer series, educational content, adult male lead",
            presetCategory = "Adult Male", pitchFactor = 0.94f
        ),
        VoiceInfo(
            id = "Callirrhoe", displayName = "Callirrhoe", gender = "Female",
            pitchProfile = "Mid", style = "Easy-going & Conversational", accentHint = "Neutral / Multilingual (BN, EN)",
            supportedLanguages = listOf("BN", "EN", "BILINGUAL"),
            characterSuitability = "Lifestyle podcast, friendly dialogue, adult female",
            presetCategory = "Adult Female", pitchFactor = 1.01f
        ),
    )

    fun byId(id: String): VoiceInfo = voices.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: voices.first()

    fun assignDefaultVoice(index: Int, roleOrDesc: String): VoiceInfo {
        val lower = roleOrDesc.lowercase()
        val inferredNarrator = listOf("narrat", "documentary", "সূত্রধার", "কথক", "বর্ণনাকারী").any { it in lower }
        val inferredGender = when {
            listOf("female", "woman", "girl", "mother", "grandmother", "নারী", "মহিলা", "মেয়ে", "মা", "দিদিমা", "নানি", "বৃদ্ধা", "তরুণী").any { it in lower } -> "FEMALE"
            listOf("male", "man", "boy", "father", "grandfather", "পুরুষ", "ছেলে", "বাবা", "দাদু", "বৃদ্ধ", "তরুণ").any { it in lower } -> "MALE"
            else -> "NEUTRAL"
        }
        val inferredAge = when {
            listOf("elder", "grandfather", "grandmother", "old", "বৃদ্ধ", "বৃদ্ধা", "দাদু", "নানি", "দিদিমা").any { it in lower } -> "ELDERLY"
            listOf("mature", "seasoned", "mother", "father", "মা", "বাবা").any { it in lower } -> "MATURE"
            listOf("youth", "young", "child", "student", "ছেলে", "মেয়ে", "তরুণ", "তরুণী", "শিশু").any { it in lower } -> "YOUTHFUL"
            else -> "ADULT"
        }
        return rankVoices(
            genderHint = inferredGender,
            ageCategory = inferredAge,
            isNarrator = inferredNarrator,
            styleText = roleOrDesc
        ).let { ranked ->
            val topScore = scoreVoice(
                ranked.first(),
                genderHint = inferredGender,
                ageCategory = inferredAge,
                isNarrator = inferredNarrator,
                styleText = roleOrDesc
            )
            val bestPool = ranked.filter { v ->
                scoreVoice(v, inferredGender, inferredAge, inferredNarrator, roleOrDesc) >= topScore - 10
            }.ifEmpty { ranked.take(1) }
            bestPool[index % bestPool.size]
        }
    }

    /**
     * Casts distinct authentic Gemini voices across a detected character roster.
     * Guarantees no two characters share a voice ID until all 18 authentic voices are exhausted.
     */
    fun assignDistinctVoices(characters: List<AnalyzedCharacterDto>): Map<String, VoiceInfo> {
        val usedIds = mutableSetOf<String>()
        val result = LinkedHashMap<String, VoiceInfo>()

        // Cast narrators and sharply defined roles (elderly/child/gendered) first for best fit
        val ordered = characters.sortedByDescending { ch ->
            var priority = 0
            if (ch.isNarrator) priority += 5
            if (ch.ageCategory in setOf("ELDERLY", "CHILD", "YOUTHFUL")) priority += 3
            if (ch.genderHint != "NEUTRAL") priority += 2
            priority
        }

        for (ch in ordered) {
            val styleBlob = "${ch.role} ${ch.personality} ${ch.speakingStyle} ${ch.emotionProfile} ${ch.suggestedPreset} ${ch.description}"
            val ranked = rankVoices(
                genderHint = ch.genderHint,
                ageCategory = ch.ageCategory,
                isNarrator = ch.isNarrator,
                styleText = styleBlob
            )
            val chosen = ranked.firstOrNull { it.id !in usedIds } ?: ranked.first()
            usedIds.add(chosen.id)
            result[ch.name] = chosen
        }
        return result
    }

    /**
     * Re-casts distinct voices for existing Firestore Character entities (used by one-tap Auto-Assign).
     */
    fun assignDistinctVoicesForCharacters(characters: List<com.example.model.Character>): Map<String, VoiceInfo> {
        val dtos = characters.map {
            AnalyzedCharacterDto(
                name = it.id, // keyed by document id to avoid name collisions
                role = it.role,
                isNarrator = it.isNarrator,
                genderHint = it.genderHint,
                ageCategory = it.ageCategory,
                personality = it.personality,
                speakingStyle = it.speakingStyle,
                description = it.description,
                language = it.language,
                emotionProfile = it.emotionProfile,
                suggestedPreset = it.presetCategory
            )
        }
        return assignDistinctVoices(dtos)
    }

    private fun rankVoices(
        genderHint: String,
        ageCategory: String,
        isNarrator: Boolean,
        styleText: String
    ): List<VoiceInfo> = voices.sortedByDescending { v ->
        scoreVoice(v, genderHint, ageCategory, isNarrator, styleText)
    }

    private fun scoreVoice(
        v: VoiceInfo,
        genderHint: String,
        ageCategory: String,
        isNarrator: Boolean,
        styleText: String
    ): Int {
        val lower = styleText.lowercase()
        val isDramatic = listOf("dramatic", "intense", "suspense", "dark", "thriller", "mystery", "grave", "stern", "whisper", "তীব্র", "রহস্য", "গম্ভীর").any { it in lower }
        val isWarm = listOf("warm", "gentle", "soft", "kind", "emotional", "calm", "romantic", "কোমল", "উষ্ণ", "শান্ত", "আবেগ").any { it in lower }
        val isHost = listOf("host", "podcast", "anchor", "upbeat", "energetic", "উপস্থাপক").any { it in lower }

        var score = 0
        // Gender alignment
        when (genderHint.uppercase()) {
            "MALE" -> score += if (v.gender.equals("Male", ignoreCase = true)) 40 else -30
            "FEMALE" -> score += if (v.gender.equals("Female", ignoreCase = true)) 40 else -30
            else -> score += 0
        }
        // Narrator preference
        if (isNarrator) {
            score += when (v.presetCategory) {
                "Documentary Narrator" -> 35
                "Mature Female" -> 12
                else -> if (v.id in setOf("Charon", "Schedar", "Despina", "Sadaltager")) 25 else 0
            }
        }
        // Age category matching
        when (ageCategory.uppercase()) {
            "ELDERLY" -> score += when (v.presetCategory) {
                "Elderly" -> 30
                "Mature Male", "Mature Female" -> 12
                else -> -10
            }
            "MATURE" -> score += when (v.presetCategory) {
                "Mature Male", "Mature Female" -> 26
                "Documentary Narrator", "Elderly" -> 12
                "Youthful" -> -15
                else -> 4
            }
            "CHILD", "YOUTHFUL" -> score += when (v.presetCategory) {
                "Youthful" -> 32
                "Adult Female", "Adult Male" -> 6
                "Elderly", "Mature Male", "Mature Female" -> -18
                else -> 0
            }
            "YOUNG_ADULT", "ADULT" -> score += when (v.presetCategory) {
                "Adult Male", "Adult Female", "Podcast Host", "Dramatic" -> 14
                "Elderly" -> -12
                else -> 4
            }
            "TIMELESS" -> if (v.presetCategory == "Documentary Narrator") score += 20
        }
        // Style & personality alignment
        if (isDramatic && v.presetCategory == "Dramatic") score += 16
        if (isDramatic && v.id in setOf("Fenrir", "Enceladus", "Sulafat", "Orus")) score += 12
        if (isWarm && v.id in setOf("Aoede", "Sulafat", "Despina", "Vindemiatrix", "Achird")) score += 12
        if (isHost && v.presetCategory == "Podcast Host") score += 16
        if (v.presetCategory.equals(lower.trim(), ignoreCase = true)) score += 10
        return score
    }

    // Dedicated Bangla & Bilingual audio test suite (natural Bangladeshi pronunciation checks)
    val banglaTestSamples = listOf(
        "ঢাকার সকালের বৃষ্টিতে চায়ের কাপ হাতে বসে গল্প শোনা এক অদ্ভুত সুন্দর অনুভূতি।" to "Natural Dhaka conversational prosody & vowel clarity",
        "নমস্কার ও আসসালামু আলাইকুম! আজকের অডিওভার্স পডকাস্টে আপনাদের সবাইকে স্বাগতম।" to "Formal bilingual greeting & nasalization accuracy",
        "আমি আজ office থেকে একটু তাড়াতাড়ি বের হবো, কারণ সন্ধ্যায় আমাদের গুরুত্বপূর্ণ meeting আছে।" to "Code-switched Bangla-English mixed dialogue test",
        "রাত গভীর হচ্ছে... হঠাৎ পুরনো বাড়ির দরজায় কেউ কড়া নাড়ল! কে হতে পারে এত রাতে?" to "Dramatic suspense pacing, emotion & pause timing",
        "পদ্মা সেতুর ওপর দিয়ে সূর্যোদয় দেখার অভিজ্ঞতা সত্যিই অবিস্মরণীয় ও গর্বের।" to "Proper noun & conjunct consonant (যুক্তবর্ণ) precision",
    )
}
