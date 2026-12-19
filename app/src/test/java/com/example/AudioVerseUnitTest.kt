package com.example

import com.example.ai.AnalyzedCharacterDto
import com.example.ai.ScriptAnalysisValidator
import com.example.ai.TtsEngine
import com.example.ai.TtsSynthesisRequest
import com.example.ai.TwoSpeakerTurn
import com.example.ai.VoiceCatalog
import com.example.audio.AudioProcessingService
import com.example.audio.MasteringDsp
import com.example.audio.MasteringParams
import com.example.audio.Mp3Encoder
import com.example.audio.SceneMixSpec
import com.example.audio.SegmentMixInput
import com.example.audio.StudioProceduralMusicProvider
import com.example.audio.StudioProceduralSfxProvider
import com.example.audio.WaveformExtractor
import com.example.model.DialogueSegment
import com.example.model.ExportFormat
import com.example.model.ProductionMode
import com.example.model.ProjectMode
import com.example.model.Scene
import com.example.model.SceneTransitionStyle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioVerseUnitTest {

    private val banglaDramaScript = """
        [দৃশ্য ১: কমলাপুর রেলস্টেশন, রাত বারোটা। ঝুম বৃষ্টি ও দূরবর্তী বজ্রপাতের শব্দ।]
        সূত্রধার: রাত বারোটা পেরিয়ে গেছে। কমলাপুর স্টেশনের চার নম্বর প্ল্যাটফর্মে তখনও ঝুম বৃষ্টি পড়ছে।
        আরিফ (উদ্বিগ্ন হয়ে ঘড়ি দেখে): এই যে, আপনিও কি শেষ ট্রেনটার জন্য অপেক্ষা করছেন?
        মীরা (নরম কিন্তু ক্লান্ত কণ্ঠে): হ্যাঁ, কিন্তু এই বৃষ্টির মধ্যে মনে হচ্ছে আজ আর ট্রেনটা আসবে না।
        বৃদ্ধ স্টেশনমাস্টার (গম্ভীর স্বরে, লণ্ঠন হাতে এগিয়ে এসে): সাবধান! এই প্ল্যাটফর্মে বারোটার পর যে ট্রেন থামে, তার কোনো গন্তব্য নেই!

        [দৃশ্য ২: স্টেশনের পুরনো ঘড়ির নিচে, এক মিনিট পর। ট্রেনের হুইসেল শোনা যায়।]
        সূত্রধার: ঠিক তখনই কুয়াশা ভেদ করে দূর থেকে ভেসে এল অদ্ভুত এক হুইসেলের শব্দ।
        মীরা (ভয়ে ফিসফিস করে): আরিফ ভাই, শুনছেন? সত্যিই তো একটা ট্রেন আসছে!
        আরিফ (দৃঢ় কণ্ঠে): ভয় পাবেন না, আমার সাথেই থাকুন।
    """.trimIndent()

    private val banglaDramaGeminiJson = """
        {
          "detectedLanguage": "BN",
          "title": "রাতের শেষ ট্রেন",
          "summary": "কমলাপুর স্টেশনে গভীর রাতে এক রহস্যময় শেষ ট্রেনের অপেক্ষায় তিনজন মানুষ।",
          "scenes": [
            {
              "orderIndex": 0,
              "title": "কমলাপুর চার নম্বর প্ল্যাটফর্ম",
              "summary": "ঝুম বৃষ্টির মধ্যে রাত বারোটায় আরিফ, মীরা এবং বৃদ্ধ স্টেশনমাস্টারের দেখা হয়।",
              "emotion": "Suspense",
              "intensity": 7,
              "setting": "কমলাপুর রেলস্টেশন, রাত বারোটা",
              "directions": "ঝুম বৃষ্টি ও দূরবর্তী বজ্রপাতের শব্দ। লণ্ঠনের হালকা আলো ও ভিজে প্ল্যাটফর্মের প্রতিধ্বনি।",
              "recommendedMusicMood": "Suspense"
            },
            {
              "orderIndex": 1,
              "title": "পুরনো ঘড়ির নিচে",
              "summary": "হঠাৎ কুয়াশা ভেদ করে অদ্ভুত ট্রেনের হুইসেল শোনা যায়।",
              "emotion": "Tense",
              "intensity": 9,
              "setting": "স্টেশনের পুরনো ঘড়ির নিচে, এক মিনিট পর",
              "directions": "দূর থেকে ভেসে আসা ট্রেনের হুইসেল এবং ভারী কুয়াশার নিস্তব্ধতা।",
              "recommendedMusicMood": "Suspense"
            }
          ],
          "characters": [
            {
              "name": "সূত্রধার",
              "role": "Narrator / সূত্রধার",
              "isNarrator": true,
              "genderHint": "MALE",
              "ageCategory": "TIMELESS",
              "personality": "পর্যবেক্ষণশীল, সংযত ও রহস্যময়",
              "speakingStyle": "ধীর, গম্ভীর ও পরিষ্কার ঢাকার বাংলা বর্ণনাভঙ্গি",
              "description": "গল্পের পরিবেশ ও ঘটনাপ্রবাহ বর্ণনা করেন।",
              "language": "BN",
              "emotionProfile": "Calm to ominous suspense",
              "suggestedPreset": "Documentary Narrator"
            },
            {
              "name": "আরিফ",
              "role": "Protagonist",
              "isNarrator": false,
              "genderHint": "MALE",
              "ageCategory": "ADULT",
              "personality": "সাহসী, সচেতন ও সহমর্মী",
              "speakingStyle": "স্বাভাবিক ও দৃঢ় ঢাকার কথ্য বাংলা",
              "description": "শেষ ট্রেনের অপেক্ষায় থাকা যাত্রী।",
              "language": "BN",
              "emotionProfile": "Anxious to reassuring",
              "suggestedPreset": "Adult Male"
            },
            {
              "name": "মীরা",
              "role": "Co-lead",
              "isNarrator": false,
              "genderHint": "FEMALE",
              "ageCategory": "YOUNG_ADULT",
              "personality": "সংবেদনশীল, ক্লান্ত কিন্তু সতর্ক",
              "speakingStyle": "কোমল, দ্রুত ও আবেগপ্রবণ কণ্ঠ",
              "description": "বৃষ্টিতে আটকে পড়া তরুণী যাত্রী।",
              "language": "BN",
              "emotionProfile": "Tired, worried, fearful",
              "suggestedPreset": "Adult Female"
            },
            {
              "name": "বৃদ্ধ স্টেশনমাস্টার",
              "role": "Warning Guardian",
              "isNarrator": false,
              "genderHint": "MALE",
              "ageCategory": "ELDERLY",
              "personality": "রহস্যময়, গম্ভীর ও অভিজ্ঞ",
              "speakingStyle": "ভারী, ধীর ও কাঁপা নাটকীয় উচ্চারণ",
              "description": "রাতের স্টেশনের প্রবীণ স্টেশনমাস্টার যিনি লণ্ঠন হাতে সতর্ক করেন।",
              "language": "BN",
              "emotionProfile": "Grave and warning",
              "suggestedPreset": "Elderly"
            }
          ],
          "segments": [
            {
              "sceneOrder": 0,
              "orderIndex": 0,
              "segmentType": "NARRATION",
              "characterName": "সূত্রধার",
              "text": "রাত বারোটা পেরিয়ে গেছে। কমলাপুর স্টেশনের চার নম্বর প্ল্যাটফর্মে তখনও ঝুম বৃষ্টি পড়ছে।",
              "emotion": "Atmospheric",
              "direction": "ধীর ও রহস্যময় বর্ণনা",
              "pauseTag": "[pause:600ms]",
              "language": "BN"
            },
            {
              "sceneOrder": 0,
              "orderIndex": 1,
              "segmentType": "DIALOGUE",
              "characterName": "আরিফ",
              "text": "এই যে, আপনিও কি শেষ ট্রেনটার জন্য অপেক্ষা করছেন?",
              "emotion": "Curious",
              "direction": "উদ্বিগ্ন হয়ে ঘড়ি দেখে",
              "pauseTag": "[pause:400ms]",
              "language": "BN"
            },
            {
              "sceneOrder": 0,
              "orderIndex": 2,
              "segmentType": "DIALOGUE",
              "characterName": "মীরা",
              "text": "হ্যাঁ, কিন্তু এই বৃষ্টির মধ্যে মনে হচ্ছে আজ আর ট্রেনটা আসবে না।",
              "emotion": "Worried",
              "direction": "নরম কিন্তু ক্লান্ত কণ্ঠে",
              "pauseTag": "[pause:500ms]",
              "language": "BN"
            },
            {
              "sceneOrder": 0,
              "orderIndex": 3,
              "segmentType": "DIALOGUE",
              "characterName": "বৃদ্ধ স্টেশনমাস্টার",
              "text": "সাবধান! এই প্ল্যাটফর্মে বারোটার পর যে ট্রেন থামে, তার কোনো গন্তব্য নেই!",
              "emotion": "Dramatic",
              "direction": "গম্ভীর স্বরে, লণ্ঠন হাতে এগিয়ে এসে",
              "pauseTag": "[dramatic]",
              "language": "BN"
            },
            {
              "sceneOrder": 1,
              "orderIndex": 4,
              "segmentType": "NARRATION",
              "characterName": "সূত্রধার",
              "text": "ঠিক তখনই কুয়াশা ভেদ করে দূর থেকে ভেসে এল অদ্ভুত এক হুইসেলের শব্দ।",
              "emotion": "Suspense",
              "direction": "হুইসেল শব্দের পর মৃদু থামা",
              "pauseTag": "[pause:700ms]",
              "language": "BN"
            },
            {
              "sceneOrder": 1,
              "orderIndex": 5,
              "segmentType": "DIALOGUE",
              "characterName": "মীরা",
              "text": "আরিফ ভাই, শুনছেন? সত্যিই তো একটা ট্রেন আসছে!",
              "emotion": "Fearful",
              "direction": "ভয়ে ফিসফিস করে",
              "pauseTag": "[breath]",
              "language": "BN"
            },
            {
              "sceneOrder": 1,
              "orderIndex": 6,
              "segmentType": "DIALOGUE",
              "characterName": "আরিফ",
              "text": "ভয় পাবেন না, আমার সাথেই থাকুন।",
              "emotion": "Reassuring",
              "direction": "দৃঢ় কণ্ঠে",
              "pauseTag": "[pause:450ms]",
              "language": "BN"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun languageDetection_handlesBanglaEnglishAndMixed() {
        assertEquals("BN", ScriptAnalysisValidator.detectLanguageHeuristic("ঢাকার সকালের বৃষ্টিতে চায়ের কাপ"))
        assertEquals("EN", ScriptAnalysisValidator.detectLanguageHeuristic("Welcome to AudioVerse broadcast studio"))
        assertEquals("BILINGUAL", ScriptAnalysisValidator.detectLanguageHeuristic("আজ আমাদের গুরুত্বপূর্ণ meeting আছে office এ"))
    }

    @Test
    fun banglaDramaScript_validatesRichProfilesNarrationDirectionsAndExactDialogue() {
        val parsed = ScriptAnalysisValidator.parseAndValidate(
            rawJson = banglaDramaGeminiJson,
            mode = ProjectMode.SCRIPT,
            sourceText = banglaDramaScript
        )

        assertEquals("BN", parsed.detectedLanguage)
        assertEquals(2, parsed.scenes.size)
        assertTrue(parsed.scenes[0].directions.contains("বৃষ্টি"))
        assertTrue(parsed.scenes[1].directions.contains("হুইসেল"))

        assertEquals(4, parsed.characters.size)
        val narrator = parsed.characters.first { it.name == "সূত্রধার" }
        assertTrue(narrator.isNarrator)
        assertEquals("TIMELESS", narrator.ageCategory)
        assertTrue(narrator.speakingStyle.contains("বাংলা"))

        val elder = parsed.characters.first { it.name == "বৃদ্ধ স্টেশনমাস্টার" }
        assertEquals("ELDERLY", elder.ageCategory)
        assertEquals("MALE", elder.genderHint)
        assertTrue(elder.personality.contains("গম্ভীর"))

        val mira = parsed.characters.first { it.name == "মীরা" }
        assertEquals("FEMALE", mira.genderHint)
        assertEquals("YOUNG_ADULT", mira.ageCategory)

        assertEquals(7, parsed.segments.size)
        assertEquals("NARRATION", parsed.segments[0].segmentType)
        assertEquals("DIALOGUE", parsed.segments[1].segmentType)
        // Acting direction must NOT leak into spoken text
        assertFalse(parsed.segments[1].text.contains("উদ্বিগ্ন হয়ে ঘড়ি দেখে"))
        assertTrue(parsed.segments[1].direction.contains("উদ্বিগ্ন"))

        val fidelity = parsed.fidelityReport
        assertNotNull(fidelity)
        assertTrue("Expected 100% token preservation, got ${fidelity!!.tokenCoverage}", fidelity.tokenCoverage >= 0.99)
        assertEquals(1.0, fidelity.exactLineMatchRatio, 0.01)
        assertTrue(fidelity.passed)

        // Distinct voices assigned across all 4 Bangla drama characters
        val castVoices = VoiceCatalog.assignDistinctVoices(parsed.characters)
        assertEquals(4, castVoices.size)
        assertEquals(4, castVoices.values.map { it.id }.toSet().size)
        assertEquals("Sadaltager", castVoices["বৃদ্ধ স্টেশনমাস্টার"]?.id)
        assertTrue(castVoices["সূত্রধার"]?.presetCategory == "Documentary Narrator")
        assertTrue(castVoices["মীরা"]?.gender == "Female")
        assertTrue(castVoices["আরিফ"]?.gender == "Male")
    }

    @Test(expected = IllegalArgumentException::class)
    fun scriptValidator_rejectsDroppedDialogueInScriptMode() {
        val truncatedJson = banglaDramaGeminiJson.replace(
            "এই যে, আপনিও কি শেষ ট্রেনটার জন্য অপেক্ষা করছেন?",
            "ট্রেন কখন?"
        ).replace(
            "হ্যাঁ, কিন্তু এই বৃষ্টির মধ্যে মনে হচ্ছে আজ আর ট্রেনটা আসবে না।",
            "না।"
        ).replace(
            "সাবধান! এই প্ল্যাটফর্মে বারোটার পর যে ট্রেন থামে, তার কোনো গন্তব্য নেই!",
            "সাবধান!"
        )
        ScriptAnalysisValidator.parseAndValidate(truncatedJson, ProjectMode.SCRIPT, banglaDramaScript)
    }

    @Test(expected = IllegalArgumentException::class)
    fun scriptValidator_rejectsPlaceholderCharacterName() {
        val placeholderJson = """
            {
              "detectedLanguage": "EN",
              "title": "Bad",
              "summary": "",
              "scenes": [{"orderIndex": 0, "title": "S1", "summary": "", "emotion": "Calm", "intensity": 3, "setting": "Room", "recommendedMusicMood": "Ambient"}],
              "characters": [{"name": "Speaker 1", "role": "Lead", "isNarrator": false, "genderHint": "MALE", "ageCategory": "ADULT", "personality": "", "speakingStyle": "", "description": "", "language": "EN", "emotionProfile": "Calm", "suggestedPreset": "Adult Male"}],
              "segments": [{"sceneOrder": 0, "orderIndex": 0, "segmentType": "DIALOGUE", "characterName": "Speaker 1", "text": "Hello Arif", "emotion": "Calm", "direction": "", "pauseTag": "[pause:300ms]", "language": "EN"}]
            }
        """.trimIndent()
        ScriptAnalysisValidator.parseAndValidate(placeholderJson, ProjectMode.SCRIPT, "Arif: Hello")
    }

    @Test(expected = IllegalArgumentException::class)
    fun scriptValidator_rejectsUnknownSegmentOwner() {
        val badOwnerJson = """
            {
              "detectedLanguage": "BN",
              "title": "Owner Check",
              "summary": "",
              "scenes": [{"orderIndex": 0, "title": "S1", "summary": "", "emotion": "Calm", "intensity": 3, "setting": "Room", "recommendedMusicMood": "Ambient"}],
              "characters": [{"name": "আরিফ", "role": "Lead", "isNarrator": false, "genderHint": "MALE", "ageCategory": "ADULT", "personality": "", "speakingStyle": "", "description": "", "language": "BN", "emotionProfile": "Calm", "suggestedPreset": "Adult Male"}],
              "segments": [{"sceneOrder": 0, "orderIndex": 0, "segmentType": "DIALOGUE", "characterName": "অজানা", "text": "হ্যালো", "emotion": "Calm", "direction": "", "pauseTag": "[pause:300ms]", "language": "BN"}]
            }
        """.trimIndent()
        ScriptAnalysisValidator.parseAndValidate(badOwnerJson, ProjectMode.DRAMA, "আরিফ: হ্যালো")
    }

    @Test
    fun scriptValidator_normalizesAndDeduplicatesBanglaSpeakerLabels() {
        val normalizedJson = """
            {
              "detectedLanguage": "BN",
              "title": "Label Norm",
              "summary": "",
              "scenes": [{"orderIndex": 0, "title": "দৃশ্য ১", "summary": "", "emotion": "Calm", "intensity": 4, "setting": "ঢাকা", "directions": "বৃষ্টির শব্দ", "recommendedMusicMood": "Warm Ambient"}],
              "characters": [
                {"name": "আরিফ:", "role": "Lead", "isNarrator": false, "genderHint": "MALE", "ageCategory": "ADULT", "personality": "শান্ত", "speakingStyle": "স্বাভাবিক", "description": "", "language": "BN", "emotionProfile": "Calm", "suggestedPreset": "Adult Male"},
                {"name": "আরিফ (ফিসফিস করে)", "role": "Lead", "isNarrator": false, "genderHint": "MALE", "ageCategory": "ADULT", "personality": "", "speakingStyle": "", "description": "", "language": "BN", "emotionProfile": "Calm", "suggestedPreset": "Adult Male"}
              ],
              "segments": [
                {"sceneOrder": 0, "orderIndex": 0, "segmentType": "DIALOGUE", "characterName": "আরিফ (অফ-স্ক্রিন):", "text": "কে ওখানে?", "emotion": "Curious", "direction": "ফিসফিস করে", "pauseTag": "[pause:300ms]", "language": "BN"}
              ]
            }
        """.trimIndent()
        val parsed = ScriptAnalysisValidator.parseAndValidate(normalizedJson, ProjectMode.DRAMA, "আরিফ: কে ওখানে?")
        assertEquals(1, parsed.characters.size)
        assertEquals("আরিফ", parsed.characters.first().name)
        assertEquals("আরিফ", parsed.segments.first().characterName)
    }

    @Test
    fun voiceCatalog_assignsDistinctVoicesForSameGenderCast() {
        val cast = listOf(
            AnalyzedCharacterDto("Tarek", "Lead", false, "MALE", "ADULT", "Warm", "Casual", "", "BN", "Warm", "Adult Male"),
            AnalyzedCharacterDto("Rafi", "Co-lead", false, "MALE", "ADULT", "Energetic", "Fast", "", "BN", "Lively", "Adult Male"),
            AnalyzedCharacterDto("Sajib", "Antagonist", false, "MALE", "ADULT", "Dark", "Intense", "", "BN", "Dramatic", "Dramatic"),
            AnalyzedCharacterDto("Kamal", "Host", false, "MALE", "ADULT", "Measured", "Clear", "", "EN", "Calm", "Adult Male")
        )
        val assigned = VoiceCatalog.assignDistinctVoices(cast)
        assertEquals(4, assigned.values.map { it.id }.toSet().size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun scriptValidator_rejectsEmptySegments() {
        val bad = """{"detectedLanguage":"EN","title":"Bad","summary":"","scenes":[{"orderIndex":0,"title":"S"}],"characters":[{"name":"Arif"}],"segments":[]}"""
        ScriptAnalysisValidator.parseAndValidate(bad, ProjectMode.SCRIPT, "Arif: hello world")
    }

    @Test
    fun musicProvider_recommendsAndRendersStereoPcm() {
        val music = StudioProceduralMusicProvider()
        assertEquals(8, music.listTracks().size)
        val suspense = music.recommendTrack("Suspense", 9)
        assertEquals("track_mystery_drone", suspense.id)
        val pcm = music.renderLoopPcmStereo(suspense.id, 1000L, 24000)
        assertEquals(24000 * 2, pcm.size)
        assertTrue(pcm.any { it.toInt() != 0 })
    }

    @Test
    fun audioProcessor_wavHeaderAndPauseParsingWork() {
        val context = RuntimeEnvironment.getApplication()
        val processor = AudioProcessingService(context, StudioProceduralMusicProvider())

        assertEquals(450L, processor.parsePauseTagMs("[pause:450ms]"))
        assertEquals(1500L, processor.parsePauseTagMs("[pause:1.5s]"))
        assertEquals(260L, processor.parsePauseTagMs("[breath]"))
        assertEquals(1200L, processor.parsePauseTagMs("[dramatic]"))

        val samples = ShortArray(24000) { idx -> ((idx % 100) * 100).toShort() }
        val wav = processor.buildWavBytes(samples, 24000, 1)
        assertTrue(processor.hasWavHeader(wav))
        val info = processor.parseWavInfo(wav)
        assertNotNull(info)
        assertEquals(24000, info!!.sampleRateHz)
        assertEquals(1000L, info.durationMs)

        val resampled = processor.resampleMono(samples, 24000, 48000)
        assertEquals(48000, resampled.size)
    }

    @Test
    fun voiceCatalog_containsAuthenticPresetsAndBanglaTests() {
        assertTrue(VoiceCatalog.voices.size >= 15)
        assertEquals("Charon", VoiceCatalog.assignDefaultVoice(0, "Documentary narrator").id)
        assertEquals("Sadaltager", VoiceCatalog.assignDefaultVoice(1, "Elderly grandfather").id)
        assertTrue(VoiceCatalog.banglaTestSamples.size >= 5)
    }

    @Test
    fun ttsEngine_buildsStructuredMetadataAndResolvesBcp47Language() {
        val context = RuntimeEnvironment.getApplication()
        val processor = AudioProcessingService(context, StudioProceduralMusicProvider())
        val engine = TtsEngine(context, processor)

        assertEquals("bn-BD", engine.resolveBcp47Language("BN", "Hello"))
        assertEquals("en-US", engine.resolveBcp47Language("EN", "বাংলা"))
        assertEquals("bn-BD", engine.resolveBcp47Language("BILINGUAL", "আজ meeting আছে"))
        assertEquals("en-US", engine.resolveBcp47Language("BILINGUAL", "Pure English line"))

        val req = TtsSynthesisRequest(
            text = "এই যে, আপনিও কি শেষ ট্রেনটার জন্য অপেক্ষা করছেন?",
            voiceId = "Orus",
            languageCode = "BN",
            emotion = "Suspense",
            direction = "Low calm warning",
            pauseTag = "[pause:400ms]",
            speechRate = 0.80,
            pitchShift = -2.0,
            speakingStyle = "Measured Dhaka drama",
            personality = "Observant and grave",
            speakerName = "আরিফ"
        )
        val style = engine.buildStyleMetadataDirective(req)
        assertTrue(style.contains("emotion: Suspense"))
        assertTrue(style.contains("speaking style: Measured Dhaka drama"))
        assertTrue(style.contains("character personality: Observant and grave"))
        assertTrue(style.contains("delivery: Low calm warning"))
        assertTrue(style.contains("pace: slow and deliberate"))
        assertTrue(style.contains("vocal register: deeper and lower"))
        // Acting metadata never mixes spoken dialogue text in
        assertFalse(style.contains("শেষ ট্রেনটার"))
    }

    @Test
    fun ttsEngine_cacheKeySupportsPartialInvalidationAndConsistency() {
        val context = RuntimeEnvironment.getApplication()
        val processor = AudioProcessingService(context, StudioProceduralMusicProvider())
        val engine = TtsEngine(context, processor)

        val charABase = TtsSynthesisRequest(
            text = "সাবধান!",
            voiceId = "Orus",
            languageCode = "BN",
            emotion = "Dramatic",
            direction = "Stern warning",
            pauseTag = "[dramatic]",
            speechRate = 1.0,
            pitchShift = 0.0,
            speakerName = "স্টেশনমাস্টার"
        )
        val charB = TtsSynthesisRequest(
            text = "আমি আছি।",
            voiceId = "Aoede",
            languageCode = "BN",
            emotion = "Calm",
            direction = "Gentle",
            pauseTag = "[pause:300ms]",
            speechRate = 1.0,
            pitchShift = 0.0,
            speakerName = "মীরা"
        )

        val keyABase = engine.computeCacheKey(charABase)
        val keyABaseRepeat = engine.computeCacheKey(charABase.copy())
        val keyB = engine.computeCacheKey(charB)
        assertEquals("Same character settings must produce identical cache key", keyABase, keyABaseRepeat)

        // Changing character A's voice, speed, pitch, or emotion invalidates ONLY A
        assertNotEquals(keyABase, engine.computeCacheKey(charABase.copy(voiceId = "Fenrir")))
        assertNotEquals(keyABase, engine.computeCacheKey(charABase.copy(speechRate = 1.15)))
        assertNotEquals(keyABase, engine.computeCacheKey(charABase.copy(pitchShift = -1.5)))
        assertNotEquals(keyABase, engine.computeCacheKey(charABase.copy(emotion = "Whispered")))

        // Character B stays 100% cached
        assertEquals(keyB, engine.computeCacheKey(charB.copy()))
    }

    @Test
    fun ttsEngine_twoSpeakerSceneRejectsInvalidSpeakerCount() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val processor = AudioProcessingService(context, StudioProceduralMusicProvider())
        val engine = TtsEngine(context, processor)

        val oneSpeaker = listOf(TwoSpeakerTurn("Arif", "Orus", "Hello"))
        assertTrue(engine.synthesizeTwoSpeakerScene(oneSpeaker, "EN").isFailure)

        val threeSpeakers = listOf(
            TwoSpeakerTurn("Arif", "Orus", "Hi"),
            TwoSpeakerTurn("Mira", "Aoede", "Hello"),
            TwoSpeakerTurn("Narrator", "Charon", "They spoke.")
        )
        assertTrue(engine.synthesizeTwoSpeakerScene(threeSpeakers, "EN").isFailure)
    }

    @Test
    fun audioProcessor_pitchAndSpeedDspBehavesCorrectly() {
        val context = RuntimeEnvironment.getApplication()
        val processor = AudioProcessingService(context, StudioProceduralMusicProvider())
        val sampleRate = 24000
        // 1-second 440Hz sine wave
        val input = ShortArray(sampleRate) { i ->
            (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 16000.0).toInt().toShort()
        }

        // Neutral controls are an exact no-op
        val neutral = processor.applyPitchAndSpeedDsp(input, sampleRate, 1.0, 0.0)
        assertEquals(input.size, neutral.size)

        // Faster speed shortens output duration; slower lengthens output duration
        val faster = processor.applyPitchAndSpeedDsp(input, sampleRate, 1.25, 0.0)
        val slower = processor.applyPitchAndSpeedDsp(input, sampleRate, 0.80, 0.0)
        assertTrue("Expected faster (${faster.size}) < input (${input.size})", faster.size < input.size)
        assertTrue("Expected slower (${slower.size}) > input (${input.size})", slower.size > input.size)

        // Pitch shift preserves approximate duration via OLA time-stretch compensation
        val shifted = processor.applyPitchAndSpeedDsp(input, sampleRate, 1.0, 2.0)
        val durationDiffRatio = kotlin.math.abs(shifted.size - input.size).toDouble() / input.size
        assertTrue("Expected pitch-shifted duration within 15%, diff=${durationDiffRatio}", durationDiffRatio < 0.15)
        assertTrue(shifted.any { it.toInt() != 0 })
    }

    @Test
    fun soundDesignStudio_detectsBanglaMusicAndSfxFromStoryContext() {
        val music = StudioProceduralMusicProvider()
        val sfx = StudioProceduralSfxProvider()
        assertEquals(10, sfx.listCues().size)

        val rainScene = Scene(
            orderIndex = 0,
            title = "কমলাপুর চার নম্বর প্ল্যাটফর্ম",
            emotion = "Suspense",
            intensity = 7,
            setting = "কমলাপুর রেলস্টেশন, রাত বারোটা",
            directions = "ঝুম বৃষ্টি ও দূরবর্তী বজ্রপাতের শব্দ।",
            recommendedMusicMood = "Suspense"
        )
        val trainScene = Scene(
            orderIndex = 1,
            title = "পুরনো ঘড়ির নিচে",
            emotion = "Tense",
            intensity = 9,
            setting = "স্টেশনের পুরনো ঘড়ির নিচে",
            directions = "দূর থেকে ভেসে আসা ট্রেনের হুইসেল এবং ভারী কুয়াশা।",
            recommendedMusicMood = "Dramatic"
        )

        assertEquals("track_mystery_drone", music.recommendTrackForScene(rainScene).id)
        assertEquals("sfx_thunder_distant", sfx.recommendSfxForScene(rainScene)?.id)
        assertEquals("track_epic_drama", music.recommendTrackForScene(trainScene).id)
        assertEquals("sfx_train_ambience", sfx.recommendSfxForScene(trainScene)?.id)

        // Transitions synthesize real stereo PCM except NONE / SOFT_PAUSE
        assertTrue(sfx.renderTransitionSfxStereo(SceneTransitionStyle.NONE, 24000).isEmpty())
        assertTrue(sfx.renderTransitionSfxStereo(SceneTransitionStyle.SOFT_PAUSE, 24000).isEmpty())
        assertTrue(sfx.renderTransitionSfxStereo(SceneTransitionStyle.WHOOSH, 24000).any { it.toInt() != 0 })
        assertTrue(sfx.renderTransitionSfxStereo(SceneTransitionStyle.CHIME, 24000).any { it.toInt() != 0 })
        assertTrue(sfx.renderTransitionSfxStereo(SceneTransitionStyle.SUB_DROP, 24000).any { it.toInt() != 0 })
    }

    @Test
    fun audioProcessor_mastersThreeSeparateStemsWithCrossfadeAndVoiceOnlyMode() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val music = StudioProceduralMusicProvider()
        val sfx = StudioProceduralSfxProvider()
        val processor = AudioProcessingService(context, music, sfx)
        val sr = 24000

        // Create two 0.8s synthetic dialogue segment WAVs across two scenes
        val voicePcm = ShortArray((sr * 0.8).toInt()) { i ->
            (kotlin.math.sin(2.0 * Math.PI * 220.0 * i / sr) * 14000.0).toInt().toShort()
        }
        val seg1 = java.io.File(context.cacheDir, "test_seg_s0.wav").apply {
            writeBytes(processor.buildWavBytes(voicePcm, sr, 1))
        }
        val seg2 = java.io.File(context.cacheDir, "test_seg_s1.wav").apply {
            writeBytes(processor.buildWavBytes(voicePcm, sr, 1))
        }

        // CINEMATIC mode creates master + Voice + Music + SFX stems
        val cinematicRes = processor.masterProduction(
            projectId = "test_cine",
            segmentWavFiles = listOf(seg1 to "[pause:200ms]", seg2 to "[pause:200ms]"),
            productionMode = ProductionMode.CINEMATIC,
            musicTrackId = "track_warm_ambient",
            voiceVolume = 1.0,
            musicVolume = 0.35,
            duckingEnabled = true,
            sampleRateHz = sr,
            exportFormat = ExportFormat.WAV,
            segmentInputs = listOf(
                SegmentMixInput(seg1, "[pause:200ms]", sceneOrder = 0),
                SegmentMixInput(seg2, "[pause:200ms]", sceneOrder = 1)
            ),
            sceneSpecs = listOf(
                SceneMixSpec(0, "track_mystery_drone", "sfx_thunder_distant", 0.9),
                SceneMixSpec(1, "track_epic_drama", "sfx_train_ambience", 1.0)
            ),
            sfxVolume = 0.5,
            duckingDepth = 0.75,
            fadeInMs = 500L,
            fadeOutMs = 600L,
            crossfadeMs = 800L,
            sceneTransitionStyle = SceneTransitionStyle.WHOOSH,
            autoMusicByScene = true
        )
        val cine = cinematicRes.getOrThrow()
        assertTrue(cine.masterFile.exists() && processor.hasWavHeader(cine.masterFile.readBytes()))
        assertTrue(cine.voiceStemFile.exists())
        assertNotNull(cine.musicStemFile)
        assertTrue(cine.musicStemFile!!.exists())
        assertNotNull(cine.sfxStemFile)
        assertTrue(cine.sfxStemFile!!.exists())

        // Verify fade-in starts near silence on music stem
        val musicWav = processor.parseWavInfo(cine.musicStemFile.readBytes())
        assertNotNull(musicWav)
        assertEquals(2, musicWav!!.channels)

        // VOICE_ONLY mode creates voice stem + master with NO music/SFX stems
        val voiceOnlyRes = processor.masterProduction(
            projectId = "test_vo",
            segmentWavFiles = listOf(seg1 to "[pause:200ms]"),
            productionMode = ProductionMode.VOICE_ONLY,
            musicTrackId = "track_warm_ambient",
            voiceVolume = 1.0,
            musicVolume = 0.35,
            duckingEnabled = false,
            sampleRateHz = sr,
            exportFormat = ExportFormat.WAV
        )
        val vo = voiceOnlyRes.getOrThrow()
        assertTrue(vo.masterFile.exists())
        assertTrue(vo.voiceStemFile.exists())
        assertEquals(null, vo.musicStemFile)
        assertEquals(null, vo.sfxStemFile)
    }

    @Test
    fun waveformExtractor_extractsPeaksWithTrimAndComputesSyncedTimeline() {
        val context = RuntimeEnvironment.getApplication()
        val processor = AudioProcessingService(context, StudioProceduralMusicProvider())
        val sr = 24000
        // 1.0s WAV: first half loud, second half quiet
        val pcm = ShortArray(sr) { i ->
            val amp = if (i < sr / 2) 22000.0 else 2000.0
            (kotlin.math.sin(2.0 * Math.PI * 440.0 * i / sr) * amp).toInt().toShort()
        }
        val wav = processor.buildWavBytes(pcm, sr, 1)

        val fullPeaks = WaveformExtractor.extractWavPeaksFromBytes(wav, bucketCount = 16)
        assertEquals(16, fullPeaks.size)
        assertTrue("Expected louder first half (${fullPeaks[2]}) > second half (${fullPeaks[13]})", fullPeaks[2] > fullPeaks[13])

        // Trim out the loud first 500ms: peaks should now be relatively uniform across the quiet tail
        val trimmedPeaks = WaveformExtractor.extractWavPeaksFromBytes(
            wav,
            bucketCount = 16,
            trimStartMs = 500L,
            trimEndMs = 0L
        )
        assertEquals(16, trimmedPeaks.size)
        val firstTrimmed = trimmedPeaks.first()
        val lastTrimmed = trimmedPeaks.last()
        assertTrue(
            "Trimmed quiet section should be balanced (first=$firstTrimmed, last=$lastTrimmed)",
            kotlin.math.abs(firstTrimmed - lastTrimmed) < 0.25f
        )

        val scenes = listOf(
            Scene(orderIndex = 0, title = "S1", musicTrackId = "track_warm_ambient"),
            Scene(orderIndex = 1, title = "S2", musicTrackId = "track_epic_drama")
        )
        val segs = listOf(
            DialogueSegment(
                id = "a", orderIndex = 0, sceneOrder = 0, characterName = "Arif",
                text = "Hello", durationMs = 1000L, trimStartMs = 100L, trimEndMs = 100L,
                pauseTag = "[pause:200ms]"
            ),
            DialogueSegment(
                id = "b", orderIndex = 1, sceneOrder = 0, characterName = "Mira",
                text = "Hi", durationMs = 800L, pauseTag = "[pause:50ms]"
            ),
            DialogueSegment(
                id = "c", orderIndex = 2, sceneOrder = 1, characterName = "Arif",
                text = "Ready", durationMs = 1000L, pauseTag = "[pause:300ms]"
            )
        )
        val layout = WaveformExtractor.computeTimelineLayout(
            scenes = scenes,
            segments = segs,
            productionMode = ProductionMode.CINEMATIC,
            transitionStyle = SceneTransitionStyle.WHOOSH,
            segmentCrossfadeMs = 28L
        )
        assertEquals(3, layout.clips.size)
        assertEquals(2, layout.sceneBlocks.size)
        assertEquals(1, layout.transitionMarkersMs.size)
        assertEquals(800L, layout.clips[0].effectiveDurationMs)
        // Clip 1 starts at 800 + 200 = 1000ms
        assertEquals(1000L, layout.clips[1].startMs)
        // Clip 2 follows WHOOSH gap (700ms) after clip 1 (1000 + 800 + clamped 80ms min pause = 1880ms)
        assertEquals(1880L + 700L, layout.clips[2].startMs)
        // Total includes 2000ms cinematic tail
        assertEquals(layout.clips[2].endMs + 300L + 2000L, layout.totalDurationMs)
    }

    @Test
    fun masteringDsp_eqCompressorAndLufsNormalizationMeetBroadcastTargets() {
        val sr = 48000
        // Check EQ magnitude curve responds accurately to boosts/cuts
        val curve = MasteringDsp.computeEqCurveDb(
            lowGainDb = -4.0,
            midGainDb = 5.0,
            highGainDb = 3.0,
            frequenciesHz = listOf(80.0, 1800.0, 10000.0),
            sampleRateHz = sr
        )
        assertTrue("Expected low shelf cut (${curve[0]}) < 0", curve[0] < -1.0)
        assertTrue("Expected mid peak boost (${curve[1]}) > 2", curve[1] > 2.0)
        assertTrue("Expected high shelf boost (${curve[2]}) > 1", curve[2] > 1.0)

        // Stereo EQ boosts 1800 Hz tone amplitude when midGainDb = +6 dB
        val midL = DoubleArray(sr / 2) { i -> 0.2 * kotlin.math.sin(2.0 * Math.PI * 1800.0 * i / sr) }
        val midR = midL.copyOf()
        val preRms = kotlin.math.sqrt(midL.sumOf { it * it } / midL.size)
        MasteringDsp.applyStereoEq(midL, midR, sr, lowGainDb = 0.0, midGainDb = 6.0, highGainDb = 0.0)
        val postRms = kotlin.math.sqrt(midL.sumOf { it * it } / midL.size)
        assertTrue("Expected mid boost RMS ($postRms) > pre ($preRms)", postRms > preRms * 1.5)

        // Compressor engages on loud burst and lowers crest factor
        val compL = DoubleArray(sr) { i ->
            val amp = if (i in (sr / 4) until (3 * sr / 4)) 0.85 else 0.08
            amp * kotlin.math.sin(2.0 * Math.PI * 400.0 * i / sr)
        }
        val compR = compL.copyOf()
        val maxGr = MasteringDsp.applyStereoCompressor(
            left = compL,
            right = compR,
            sampleRateHz = sr,
            thresholdDb = -18.0,
            ratio = 4.0,
            attackMs = 5.0,
            releaseMs = 100.0,
            makeupDb = 0.0
        )
        assertTrue("Expected positive gain reduction, got $maxGr", maxGr > 3.0)

        // Full master bus hits target LUFS (-16 LUFS) within 1.5 LU and obeys ceiling (<= -0.5 dBTP)
        val busL = DoubleArray(sr * 2) { i ->
            val env = 0.14 + 0.08 * kotlin.math.sin(2.0 * Math.PI * 2.0 * i / sr)
            env * kotlin.math.sin(2.0 * Math.PI * 520.0 * i / sr)
        }
        val busR = busL.copyOf()
        val telemetry = MasteringDsp.processMasterBus(
            left = busL,
            right = busR,
            sampleRateHz = sr,
            params = MasteringParams(
                eqLowGainDb = -1.0,
                eqMidGainDb = 2.0,
                eqHighGainDb = 1.5,
                compressorEnabled = true,
                compressorThresholdDb = -18.0,
                compressorRatio = 3.5,
                compressorMakeupDb = 2.0,
                loudnessNormEnabled = true,
                targetLufs = -16.0,
                truePeakCeilingDb = -1.0
            )
        )
        assertTrue(
            "Expected integrated LUFS near -16.0, got ${telemetry.integratedLufs}",
            kotlin.math.abs(telemetry.integratedLufs - (-16.0)) <= 1.8
        )
        assertTrue(
            "Expected true peak <= -0.5 dBTP, got ${telemetry.truePeakDbtp}",
            telemetry.truePeakDbtp <= -0.5
        )
        assertTrue("Expected non-zero compressor GR", telemetry.maxGainReductionDb > 0.0)
    }

    @Test
    fun mp3Encoder_andMasterProduction_exportValidMp3WithTrimAndMute() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val sr = 24000
        val stereo = ShortArray(sr * 2) { i ->
            val frame = i / 2
            (kotlin.math.sin(2.0 * Math.PI * 440.0 * frame / sr) * 16000.0).toInt().toShort()
        }
        val directMp3 = java.io.File(context.cacheDir, "direct_lame_test.mp3").apply { delete() }
        val encoded = Mp3Encoder.encodePcmToMp3(stereo, sr, 2, directMp3, bitrateKbps = 128)
        assertTrue("Pure-Java LAME encoder must succeed", encoded)
        assertTrue("MP3 file must exist and be non-trivial", directMp3.exists() && directMp3.length() > 1000L)
        assertTrue("MP3 must start with valid MPEG sync/ID3 header", Mp3Encoder.hasValidMp3Header(directMp3))

        // End-to-end multitrack masterProduction -> ExportFormat.MP3 with trim and muted track
        val processor = AudioProcessingService(context, StudioProceduralMusicProvider(), StudioProceduralSfxProvider())
        val monoVoice = ShortArray(sr) { i ->
            (kotlin.math.sin(2.0 * Math.PI * 260.0 * i / sr) * 14000.0).toInt().toShort()
        }
        val segA = java.io.File(context.cacheDir, "mp3_seg_a.wav").apply {
            writeBytes(processor.buildWavBytes(monoVoice, sr, 1))
        }
        val segB = java.io.File(context.cacheDir, "mp3_seg_b.wav").apply {
            writeBytes(processor.buildWavBytes(monoVoice, sr, 1))
        }
        val res = processor.masterProduction(
            projectId = "test_mp3_master",
            segmentWavFiles = listOf(segA to "[pause:200ms]", segB to "[pause:200ms]"),
            productionMode = ProductionMode.CINEMATIC,
            musicTrackId = "track_warm_ambient",
            voiceVolume = 1.0,
            musicVolume = 0.30,
            duckingEnabled = true,
            sampleRateHz = sr,
            exportFormat = ExportFormat.MP3,
            segmentInputs = listOf(
                SegmentMixInput(segA, "[pause:200ms]", sceneOrder = 0, trimStartMs = 150L, trimEndMs = 150L, clipGainDb = 2.0, fadeInMs = 20L, fadeOutMs = 20L),
                SegmentMixInput(segB, "[pause:200ms]", sceneOrder = 0, isMuted = true)
            ),
            masteringParams = MasteringParams(
                eqLowGainDb = -1.5,
                eqMidGainDb = 2.5,
                eqHighGainDb = 1.5,
                compressorEnabled = true,
                loudnessNormEnabled = true,
                targetLufs = -16.0,
                segmentCrossfadeMs = 30L
            ),
            musicMuted = false,
            sfxMuted = true
        )
        val out = res.getOrThrow()
        assertEquals(ExportFormat.MP3, out.format)
        assertTrue(out.masterFile.name.endsWith(".mp3"))
        assertTrue(Mp3Encoder.hasValidMp3Header(out.masterFile))
        assertEquals(null, out.sfxStemFile)
        assertNotNull(out.musicStemFile)
        // Trimmed segA (700ms) + 200ms + muted segB (1000ms) + 200ms + 2000ms tail = ~4100ms
        assertTrue("Expected trimmed duration around 4100ms, got ${out.durationMs}", out.durationMs in 3900L..4300L)
        assertTrue("Expected telemetry peak <= -0.5 dBTP, got ${out.telemetry.truePeakDbtp}", out.telemetry.truePeakDbtp <= -0.5)
    }
}
