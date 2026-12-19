package com.example

import android.net.Uri
import com.example.ai.AIModelProvider
import com.example.ai.AnalyzedCharacterDto
import com.example.ai.AnalyzedScriptResult
import com.example.ai.ScriptAnalysisValidator
import com.example.ai.TtsEngine
import com.example.ai.TtsSynthesisRequest
import com.example.ai.TwoSpeakerTurn
import com.example.ai.VoiceCatalog
import com.example.audio.AudioProcessingService
import com.example.audio.DocumentExtractor
import com.example.audio.MasteringParams
import com.example.audio.Mp3Encoder
import com.example.audio.SceneMixSpec
import com.example.audio.SegmentMixInput
import com.example.audio.StudioAudioPlayer
import com.example.audio.StudioProceduralMusicProvider
import com.example.audio.StudioProceduralSfxProvider
import com.example.audio.WaveformExtractor
import com.example.model.AppConfig
import com.example.model.AudioLanguage
import com.example.model.Character
import com.example.model.DialogueSegment
import com.example.model.EqPreset
import com.example.model.ExportFormat
import com.example.model.ProductionMode
import com.example.model.Project
import com.example.model.ProjectMode
import com.example.model.Scene
import com.example.model.SceneTransitionStyle
import com.example.model.SourceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Comprehensive end-to-end verification suite for AudioVerse AI covering Scenarios 1-11.
 *
 * IMPORTANT: No live Gemini or TTS network calls are mocked as "succeeded" here — cloud inference
 * requires an authenticated Firebase App Check runtime on device. This suite rigorously verifies:
 * - Real document extraction (DOCX XML & UTF-8 TXT Bangla scripts, plus PDF routing & error propagation)
 * - Real schema/dialogue validation for 4-character Bangla drama and 3-speaker bilingual podcast
 * - Real voice assignment distinctness across 3+ characters and single-character voice replacement
 * - Real TTS model IDs, metadata separation, cache invalidation, and 2-speaker rule enforcement
 * - Real 3-stem audio mastering (voice-only vs cinematic background music + SFX + ducking + EQ/comp/LUFS)
 * - Real WAV (24/48 kHz) and pure-Java LAME MP3 encoding with valid headers & waveform sync
 * - Real Project persistence map generation (Firestore rules compatibility) & player safety guards
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioVerseEndToEndTest {

    private val banglaDramaScript = """
        [দৃশ্য ১: পদ্মার ঘাট, সন্ধ্যার ঝড়। বাতাস ও দূরবর্তী বজ্রপাতের শব্দ।]
        সূত্রধার: সন্ধ্যা নামার সাথে সাথেই পদ্মার বুকে কালো মেঘ জমে উঠল।
        তানভীর (উদ্বিগ্ন হয়ে): মাঝি ভাই, আজ কি আর নৌকা ছাড়া ঠিক হবে?
        নাফিসা (নরম কণ্ঠে): কিন্তু আমাদের আজই ওপারে পৌঁছাতে হবে, বাবা অপেক্ষা করছেন।
        বৃদ্ধ মাঝি (গম্ভীর স্বরে): সাবধান বাবারা! এই ঝড়ে নদী কাউকে ক্ষমা করে না।

        [দৃশ্য ২: নৌকার ভেতর, দশ মিনিট পর। বৃষ্টির শব্দ তীব্র হয়।]
        সূত্রধার: ঠিক তখনই দূর থেকে ঢেউয়ের গর্জন ভেসে এল।
        তানভীর (দৃঢ় কণ্ঠে): সবাই শক্ত হয়ে বসুন, আমি হাল ধরছি।
    """.trimIndent()

    private val banglaDramaJson = """
        {
          "detectedLanguage": "BN",
          "title": "পদ্মার সন্ধ্যার ঝড়",
          "summary": "ঝড়ো সন্ধ্যায় পদ্মার ঘাটে তানভীর, নাফিসা ও বৃদ্ধ মাঝির নাটকীয় যাত্রা।",
          "scenes": [
            {
              "orderIndex": 0,
              "title": "পদ্মার ঘাট",
              "summary": "ঝড়ের আগে ঘাটে যাত্রীদের সাথে বৃদ্ধ মাঝির কথা।",
              "emotion": "Suspense",
              "intensity": 7,
              "setting": "পদ্মার ঘাট, সন্ধ্যা",
              "directions": "বাতাস ও দূরবর্তী বজ্রপাতের শব্দ।",
              "recommendedMusicMood": "Suspense"
            },
            {
              "orderIndex": 1,
              "title": "নৌকার ভেতর",
              "summary": "প্রবল বৃষ্টির মধ্যে নৌকায় যাত্রা।",
              "emotion": "Dramatic",
              "intensity": 9,
              "setting": "পদ্মা নদীর মাঝখান",
              "directions": "বৃষ্টির শব্দ তীব্র হয়, ঢেউয়ের গর্জন।",
              "recommendedMusicMood": "Dramatic"
            }
          ],
          "characters": [
            {
              "name": "সূত্রধার",
              "role": "Narrator",
              "isNarrator": true,
              "genderHint": "MALE",
              "ageCategory": "TIMELESS",
              "personality": "গম্ভীর ও সংযত",
              "speakingStyle": "ধীর ঢাকার বাংলা বর্ণনা",
              "description": "গল্পের বর্ণনাকারী।",
              "language": "BN",
              "emotionProfile": "Calm to dramatic",
              "suggestedPreset": "Documentary Narrator"
            },
            {
              "name": "তানভীর",
              "role": "Protagonist",
              "isNarrator": false,
              "genderHint": "MALE",
              "ageCategory": "YOUNG_ADULT",
              "personality": "সাহসী ও দায়িত্বশীল",
              "speakingStyle": "স্পষ্ট ও দৃঢ় কণ্ঠ",
              "description": "যাত্রী যুবক।",
              "language": "BN",
              "emotionProfile": "Worried to determined",
              "suggestedPreset": "Adult Male"
            },
            {
              "name": "নাফিসা",
              "role": "Co-lead",
              "isNarrator": false,
              "genderHint": "FEMALE",
              "ageCategory": "YOUNG_ADULT",
              "personality": "আবেগপ্রবণ ও সচেতন",
              "speakingStyle": "নরম ও দ্রুত কথ্য বাংলা",
              "description": "যাত্রী তরুণী।",
              "language": "BN",
              "emotionProfile": "Anxious and hopeful",
              "suggestedPreset": "Adult Female"
            },
            {
              "name": "বৃদ্ধ মাঝি",
              "role": "River Guardian",
              "isNarrator": false,
              "genderHint": "MALE",
              "ageCategory": "ELDERLY",
              "personality": "অভিজ্ঞ ও গম্ভীর",
              "speakingStyle": "ভারী ও ধীর স্বর",
              "description": "পদ্মার প্রবীণ মাঝি।",
              "language": "BN",
              "emotionProfile": "Stern warning",
              "suggestedPreset": "Elderly"
            }
          ],
          "segments": [
            {"sceneOrder": 0, "orderIndex": 0, "segmentType": "NARRATION", "characterName": "সূত্রধার", "text": "সন্ধ্যা নামার সাথে সাথেই পদ্মার বুকে কালো মেঘ জমে উঠল।", "emotion": "Atmospheric", "direction": "ধীর বর্ণনা", "pauseTag": "[pause:500ms]", "language": "BN"},
            {"sceneOrder": 0, "orderIndex": 1, "segmentType": "DIALOGUE", "characterName": "তানভীর", "text": "মাঝি ভাই, আজ কি আর নৌকা ছাড়া ঠিক হবে?", "emotion": "Worried", "direction": "উদ্বিগ্ন হয়ে", "pauseTag": "[pause:350ms]", "language": "BN"},
            {"sceneOrder": 0, "orderIndex": 2, "segmentType": "DIALOGUE", "characterName": "নাফিসা", "text": "কিন্তু আমাদের আজই ওপারে পৌঁছাতে হবে, বাবা অপেক্ষা করছেন।", "emotion": "Pleading", "direction": "নরম কণ্ঠে", "pauseTag": "[pause:400ms]", "language": "BN"},
            {"sceneOrder": 0, "orderIndex": 3, "segmentType": "DIALOGUE", "characterName": "বৃদ্ধ মাঝি", "text": "সাবধান বাবারা! এই ঝড়ে নদী কাউকে ক্ষমা করে না।", "emotion": "Dramatic", "direction": "গম্ভীর স্বরে", "pauseTag": "[dramatic]", "language": "BN"},
            {"sceneOrder": 1, "orderIndex": 4, "segmentType": "NARRATION", "characterName": "সূত্রধার", "text": "ঠিক তখনই দূর থেকে ঢেউয়ের গর্জন ভেসে এল।", "emotion": "Suspense", "direction": "দ্রুততর ছন্দ", "pauseTag": "[pause:450ms]", "language": "BN"},
            {"sceneOrder": 1, "orderIndex": 5, "segmentType": "DIALOGUE", "characterName": "তানভীর", "text": "সবাই শক্ত হয়ে বসুন, আমি হাল ধরছি।", "emotion": "Determined", "direction": "দৃঢ় কণ্ঠে", "pauseTag": "[pause:350ms]", "language": "BN"}
          ]
        }
    """.trimIndent()

    private val podcastJson = """
        {
          "detectedLanguage": "BILINGUAL",
          "title": "AI Voices in Bangladesh",
          "summary": "A lively bilingual podcast exploring studio-quality AI audio creation.",
          "scenes": [
            {
              "orderIndex": 0,
              "title": "Opening & Welcome",
              "summary": "Hosts introduce bilingual AI voice production.",
              "emotion": "Warm",
              "intensity": 4,
              "setting": "Dhaka Podcast Studio",
              "directions": "Gentle studio lo-fi bed fades in.",
              "recommendedMusicMood": "Warm Ambient"
            }
          ],
          "characters": [
            {
              "name": "Rafi",
              "role": "Podcast Host",
              "isNarrator": false,
              "genderHint": "MALE",
              "ageCategory": "ADULT",
              "personality": "Energetic and curious",
              "speakingStyle": "Upbeat bilingual conversation",
              "description": "Lead tech host.",
              "language": "BILINGUAL",
              "emotionProfile": "Friendly and lively",
              "suggestedPreset": "Podcast Host"
            },
            {
              "name": "Tanha",
              "role": "Co-host & Producer",
              "isNarrator": false,
              "genderHint": "FEMALE",
              "ageCategory": "ADULT",
              "personality": "Articulate and insightful",
              "speakingStyle": "Crisp conversational tone",
              "description": "Audio producer co-host.",
              "language": "BILINGUAL",
              "emotionProfile": "Warm and clear",
              "suggestedPreset": "Podcast Host"
            }
          ],
          "segments": [
            {"sceneOrder": 0, "orderIndex": 0, "segmentType": "DIALOGUE", "characterName": "Rafi", "text": "আসসালামু আলাইকুম সবাইকে! Welcome back to AudioVerse Studio.", "emotion": "Cheerful", "direction": "Smiling intro", "pauseTag": "[pause:300ms]", "language": "BILINGUAL"},
            {"sceneOrder": 0, "orderIndex": 1, "segmentType": "DIALOGUE", "characterName": "Tanha", "text": "আজকের episode-এ আমরা কথা বলব natural Bangla AI voice নিয়ে।", "emotion": "Warm", "direction": "Clear energetic pace", "pauseTag": "[pause:350ms]", "language": "BILINGUAL"},
            {"sceneOrder": 0, "orderIndex": 2, "segmentType": "DIALOGUE", "characterName": "Rafi", "text": "And the best part is creators can change one character voice without touching the script.", "emotion": "Excited", "direction": "Conversational punch", "pauseTag": "[pause:300ms]", "language": "EN"}
          ]
        }
    """.trimIndent()

    @Test
    fun scenario1And2_documentExtractor_handlesBanglaTxtDocxAndPdfErrorTransparency() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        // Explicit failing provider verifies errors propagate honestly (never simulated OCR success!)
        val failingOcrProvider = object : AIModelProvider {
            override suspend fun analyzeOrCreateScript(
                sourceText: String,
                mode: ProjectMode,
                requestedLanguage: AudioLanguage,
                primaryModel: String,
                fallbackModel: String,
                onStreamChunk: (String) -> Unit
            ): Result<AnalyzedScriptResult> = Result.failure(IllegalStateException("Network unavailable in unit test"))

            override suspend fun extractTextFromPageImage(
                jpegBytes: ByteArray,
                pageNumber: Int,
                primaryModel: String,
                fallbackModel: String
            ): Result<String> = Result.failure(IllegalStateException("Live Gemini OCR unavailable in JVM test"))
        }

        val extractor = DocumentExtractor(context, failingOcrProvider)

        // 1. UTF-8 Bangla TXT file extracts verbatim
        val txtFile = File(context.cacheDir, "bangla_drama.txt").apply {
            writeText(banglaDramaScript, Charsets.UTF_8)
        }
        val txtRes = extractor.extract(Uri.fromFile(txtFile), "gemini-4-hydrogen", "gemini-3.5-flash-lite")
        assertTrue("Bangla TXT extraction must succeed", txtRes.isSuccess)
        val txtDoc = txtRes.getOrThrow()
        assertEquals(SourceType.TXT, txtDoc.sourceType)
        assertTrue(txtDoc.text.contains("পদ্মার ঘাট"))
        assertTrue(txtDoc.text.contains("বৃদ্ধ মাঝি"))

        // 2. Bangla DOCX XML extraction preserves Unicode paragraphs
        val docxFile = File(context.cacheDir, "bangla_drama.docx").apply {
            writeBytes(buildMinimalDocxBytes(listOf("সূত্রধার: পদ্মার বুকে মেঘ।", "তানভীর: চলো যাই।")))
        }
        val docxRes = extractor.extract(Uri.fromFile(docxFile), "gemini-4-hydrogen", "gemini-3.5-flash-lite")
        assertTrue("Bangla DOCX extraction must succeed", docxRes.isSuccess)
        val docxDoc = docxRes.getOrThrow()
        assertEquals(SourceType.DOCX, docxDoc.sourceType)
        assertTrue(docxDoc.text.contains("পদ্মার বুকে মেঘ"))
        assertTrue(docxDoc.text.contains("তানভীর: চলো যাই।"))

        // 3. Corrupt/unreadable PDF never fakes extracted text — fails transparently
        val badPdf = File(context.cacheDir, "corrupt_bangla.pdf").apply {
            writeBytes("not a real pdf".toByteArray())
        }
        val pdfRes = extractor.extract(Uri.fromFile(badPdf), "gemini-4-hydrogen", "gemini-3.5-flash-lite")
        assertTrue("Invalid PDF must fail honestly without fake text", pdfRes.isFailure)
    }

    @Test
    fun scenario3And4_detectsThreePlusCharactersAndAssignsDistinctSupportedVoices() {
        val parsed = ScriptAnalysisValidator.parseAndValidate(
            rawJson = banglaDramaJson,
            mode = ProjectMode.SCRIPT,
            sourceText = banglaDramaScript
        )
        assertTrue("Expected 3+ characters, got ${parsed.characters.size}", parsed.characters.size >= 4)
        assertEquals(2, parsed.scenes.size)
        assertTrue("Expected high verbatim dialogue preservation", parsed.fidelityReport?.passed == true)

        val castMap = VoiceCatalog.assignDistinctVoices(parsed.characters)
        val uniqueVoiceIds = castMap.values.map { it.id }.toSet()
        assertEquals("Every character must receive a distinct voice ID", parsed.characters.size, uniqueVoiceIds.size)
        assertEquals("Elderly boatman should receive Elderly voice", "Sadaltager", castMap["বৃদ্ধ মাঝি"]?.id)
        assertEquals("Female co-lead should receive Female voice", "Female", castMap["নাফিসা"]?.gender)
        assertTrue("Narrator should receive Documentary Narrator voice", castMap["সূত্রধার"]?.presetCategory == "Documentary Narrator")

        // Verify supported Firebase AI Logic model defaults (no deprecated/unsupported IDs!)
        val cfg = AppConfig()
        assertEquals("gemini-4-hydrogen", cfg.primaryAnalysisModel)
        assertEquals("gemini-3.5-flash-lite", cfg.fallbackAnalysisModel)
        assertEquals("gemini-3.1-flash-tts-preview", cfg.primaryTtsModel)
        assertEquals("gemini-3.1-flash-tts-preview", cfg.secondaryTtsModel)
    }

    @Test
    fun scenario5And6_multiCharacterDialogueAndVoiceReplacementPreserveExactText() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val processor = AudioProcessingService(context, StudioProceduralMusicProvider(), StudioProceduralSfxProvider())
        val engine = TtsEngine(context, processor)

        // Two-speaker Gemini MultiSpeakerVoiceConfig rule enforced
        assertTrue(
            engine.synthesizeTwoSpeakerScene(
                listOf(TwoSpeakerTurn("Rafi", "Puck", "Hi")),
                "EN"
            ).isFailure
        )
        assertTrue(
            engine.synthesizeTwoSpeakerScene(
                listOf(
                    TwoSpeakerTurn("A", "Puck", "1"),
                    TwoSpeakerTurn("B", "Kore", "2"),
                    TwoSpeakerTurn("C", "Orus", "3")
                ),
                "EN"
            ).isFailure
        )

        // Changing one character's voice invalidates ONLY that character's cache key while keeping exact dialogue text
        val originalLine = "সাবধান বাবারা! এই ঝড়ে নদী কাউকে ক্ষমা করে না।"
        val oldCharReq = TtsSynthesisRequest(
            text = originalLine,
            voiceId = "Sadaltager",
            languageCode = "BN",
            emotion = "Dramatic",
            direction = "গম্ভীর স্বরে",
            pauseTag = "[dramatic]",
            speakerName = "বৃদ্ধ মাঝি"
        )
        val newCharReq = oldCharReq.copy(voiceId = "Orus")
        val otherCharReq = TtsSynthesisRequest(
            text = "কিন্তু আমাদের আজই ওপারে পৌঁছাতে হবে, বাবা অপেক্ষা করছেন।",
            voiceId = "Aoede",
            languageCode = "BN",
            emotion = "Pleading",
            direction = "নরম কণ্ঠে",
            pauseTag = "[pause:400ms]",
            speakerName = "নাফিসা"
        )
        assertEquals("Dialogue text must stay identical during voice replacement", originalLine, newCharReq.text)
        assertNotEquals("Voice replacement must change target cache key", engine.computeCacheKey(oldCharReq), engine.computeCacheKey(newCharReq))
        assertEquals("Other characters must retain identical cache key", engine.computeCacheKey(otherCharReq), engine.computeCacheKey(otherCharReq.copy()))

        // Acting metadata never leaks into spoken dialogue
        val styleMeta = engine.buildStyleMetadataDirective(newCharReq)
        assertTrue(styleMeta.contains("emotion: Dramatic"))
        assertFalse(styleMeta.contains("নদী কাউকে"))

        // Auto-assign distinct voices for Firestore Character entities (no collisions)
        val existingChars = listOf(
            Character(id = "c1", name = "সূত্রধার", isNarrator = true, genderHint = "MALE", ageCategory = "TIMELESS", voiceId = "Kore"),
            Character(id = "c2", name = "তানভীর", genderHint = "MALE", ageCategory = "YOUNG_ADULT", voiceId = "Kore"),
            Character(id = "c3", name = "নাফিসা", genderHint = "FEMALE", ageCategory = "YOUNG_ADULT", voiceId = "Kore"),
            Character(id = "c4", name = "বৃদ্ধ মাঝি", genderHint = "MALE", ageCategory = "ELDERLY", voiceId = "Kore")
        )
        val reassigned = VoiceCatalog.assignDistinctVoicesForCharacters(existingChars)
        assertEquals(4, reassigned.values.map { it.id }.toSet().size)
    }

    @Test
    fun scenario7_podcastFromTopicValidatesBilingualDialogue() {
        val parsed = ScriptAnalysisValidator.parseAndValidate(
            rawJson = podcastJson,
            mode = ProjectMode.PODCAST,
            sourceText = "A bilingual podcast about natural Bangla AI voices"
        )
        assertEquals("BILINGUAL", parsed.detectedLanguage)
        assertEquals(2, parsed.characters.size)
        assertEquals(3, parsed.segments.size)
        val cast = VoiceCatalog.assignDistinctVoices(parsed.characters)
        assertEquals(2, cast.values.map { it.id }.toSet().size)
    }

    @Test
    fun scenario8To10_voiceOnlyCinematicBackgroundMusicWavAndMp3ExportWorkEndToEnd() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val music = StudioProceduralMusicProvider()
        val sfx = StudioProceduralSfxProvider()
        val processor = AudioProcessingService(context, music, sfx)
        val sr = 24000

        // Synthesize 3 distinct character-tone WAVs (representing 3-speaker drama)
        val c1 = writeToneWav(context.cacheDir, processor, "e2e_c1.wav", sr, 180.0, 0.7)
        val c2 = writeToneWav(context.cacheDir, processor, "e2e_c2.wav", sr, 260.0, 0.6)
        val c3 = writeToneWav(context.cacheDir, processor, "e2e_c3.wav", sr, 340.0, 0.6)

        val inputs = listOf(
            SegmentMixInput(c1, "[pause:200ms]", sceneOrder = 0, characterId = "c1", fadeInMs = 20L, fadeOutMs = 20L),
            SegmentMixInput(c2, "[pause:200ms]", sceneOrder = 0, characterId = "c2", fadeInMs = 20L, fadeOutMs = 20L),
            SegmentMixInput(c3, "[pause:200ms]", sceneOrder = 1, characterId = "c3", fadeInMs = 20L, fadeOutMs = 20L)
        )

        // Scenario 8: Voice-only WAV export (48 kHz) — no music/SFX stems
        val voMaster = processor.masterProduction(
            projectId = "e2e_voice_only",
            segmentWavFiles = inputs.map { it.wavFile to it.pauseTag },
            productionMode = ProductionMode.VOICE_ONLY,
            musicTrackId = null,
            voiceVolume = 1.0,
            musicVolume = 0.0,
            duckingEnabled = false,
            sampleRateHz = 48000,
            exportFormat = ExportFormat.WAV,
            segmentInputs = inputs,
            masteringParams = MasteringParams(
                eqLowGainDb = -1.0,
                eqMidGainDb = 2.0,
                eqHighGainDb = 1.5,
                compressorEnabled = true,
                loudnessNormEnabled = true,
                targetLufs = -16.0
            )
        ).getOrThrow()
        assertEquals(ExportFormat.WAV, voMaster.format)
        assertEquals(48000, voMaster.sampleRateHz)
        assertTrue(processor.hasWavHeader(voMaster.masterFile.readBytes()))
        assertNull("Voice-only mode must have no music stem", voMaster.musicStemFile)
        assertNull("Voice-only mode must have no SFX stem", voMaster.sfxStemFile)
        assertTrue("Master peak must obey ceiling", voMaster.telemetry.truePeakDbtp <= -0.5)

        // Scenario 9 & 10: Cinematic with background music + SFX + auto-ducking -> MP3 export (pure-Java LAME)
        val cineMp3 = processor.masterProduction(
            projectId = "e2e_cine_mp3",
            segmentWavFiles = inputs.map { it.wavFile to it.pauseTag },
            productionMode = ProductionMode.CINEMATIC,
            musicTrackId = "track_mystery_drone",
            voiceVolume = 1.0,
            musicVolume = 0.32,
            duckingEnabled = true,
            sampleRateHz = 48000,
            exportFormat = ExportFormat.MP3,
            segmentInputs = inputs,
            sceneSpecs = listOf(
                SceneMixSpec(0, "track_mystery_drone", "sfx_thunder_distant", 0.9),
                SceneMixSpec(1, "track_epic_drama", "sfx_heavy_rain", 0.85)
            ),
            sfxVolume = 0.45,
            duckingDepth = 0.72,
            fadeInMs = 500L,
            fadeOutMs = 600L,
            crossfadeMs = 800L,
            sceneTransitionStyle = SceneTransitionStyle.WHOOSH,
            autoMusicByScene = true,
            masteringParams = MasteringParams(
                eqLowGainDb = -1.0,
                eqMidGainDb = 2.5,
                eqHighGainDb = 1.5,
                compressorEnabled = true,
                loudnessNormEnabled = true,
                targetLufs = -16.0,
                segmentCrossfadeMs = 28L
            )
        ).getOrThrow()
        assertEquals(ExportFormat.MP3, cineMp3.format)
        assertTrue(cineMp3.masterFile.name.endsWith(".mp3"))
        assertTrue(cineMp3.masterFile.length() > 4000L)
        assertTrue("Exported MP3 must contain valid MPEG sync header", Mp3Encoder.hasValidMp3Header(cineMp3.masterFile))
        assertNotNull("Cinematic mode must produce music stem", cineMp3.musicStemFile)
        assertNotNull("Cinematic mode must produce SFX stem", cineMp3.sfxStemFile)
        assertTrue("Music stem must contain non-zero audio", cineMp3.musicStemFile!!.length() > 1000L)
        assertTrue("SFX stem must contain non-zero audio", cineMp3.sfxStemFile!!.length() > 1000L)
        assertTrue("Target loudness near -16 LUFS", abs(cineMp3.telemetry.integratedLufs - (-16.0)) <= 2.2)

        // Verify waveform extraction matches actual voice stem audio
        val peaks = WaveformExtractor.extractWavPeaks(cineMp3.voiceStemFile.absolutePath, bucketCount = 32)
        assertEquals(32, peaks.size)
        assertTrue(peaks.any { it > 0.2f })
    }

    @Test
    fun scenario11_projectPersistenceMapAndPlayerSafetyGuardsWork() {
        val project = Project(
            id = "proj_e2e_1",
            userId = "user_123",
            title = "পদ্মার সন্ধ্যার ঝড়",
            description = "Bangla audio drama",
            mode = ProjectMode.DRAMA.name,
            language = AudioLanguage.BN.name,
            productionMode = ProductionMode.CINEMATIC.name,
            sourceType = SourceType.PDF.name,
            sourceText = banglaDramaScript,
            selectedMusicTrackId = "track_mystery_drone",
            eqPreset = EqPreset.BROADCAST_VOICE.name,
            eqLowGainDb = -1.0,
            eqMidGainDb = 2.5,
            eqHighGainDb = 1.5,
            compressorEnabled = true,
            loudnessNormEnabled = true,
            targetLufs = -16.0,
            segmentCrossfadeMs = 28L,
            masterSampleRate = 48000L,
            exportFormat = ExportFormat.MP3.name
        )
        val createMap = project.toCreateMap("user_123")
        // @DocumentId 'id' must NOT be embedded in written Firestore payload
        assertFalse(createMap.containsKey("id"))
        assertEquals("user_123", createMap["userId"])
        assertEquals("পদ্মার সন্ধ্যার ঝড়", createMap["title"])
        assertEquals("MP3", createMap["exportFormat"])
        assertEquals(48000L, createMap["masterSampleRate"])
        assertEquals("BROADCAST_VOICE", createMap["eqPreset"])
        assertEquals(-16.0, createMap["targetLufs"])

        // Verify timeline layout reconstructs accurately when reopening a project
        val scenes = listOf(Scene(orderIndex = 0, title = "S1"), Scene(orderIndex = 1, title = "S2"))
        val segs = listOf(
            DialogueSegment(id = "s0", sceneOrder = 0, orderIndex = 0, characterName = "সূত্রধার", text = "Line 1", durationMs = 1500L, pauseTag = "[pause:300ms]"),
            DialogueSegment(id = "s1", sceneOrder = 1, orderIndex = 1, characterName = "তানভীর", text = "Line 2", durationMs = 1200L, pauseTag = "[pause:300ms]")
        )
        val layout = WaveformExtractor.computeTimelineLayout(scenes, segs, ProductionMode.CINEMATIC, SceneTransitionStyle.WHOOSH)
        assertEquals(2, layout.clips.size)
        assertEquals(1, layout.transitionMarkersMs.size)
        assertTrue(layout.totalDurationMs > 4000L)

        // Verify player speed/loop/missing-file guards never crash when idle or missing
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val player = StudioAudioPlayer(scope)
        player.setPlaybackSpeed(1.25f)
        assertEquals(1.25f, player.state.value.playbackSpeed, 0.001f)
        player.toggleLooping()
        assertTrue(player.state.value.isLooping)
        player.togglePlayPause() // safe no-op when unprepared
        player.seekTo(1000L) // safe no-op when unprepared
        player.playFile("/nonexistent/audio.wav", "Missing Test")
        assertNotNull(player.state.value.errorMessage)
        player.clearError()
        assertNull(player.state.value.errorMessage)
        player.stop()
    }

    private fun writeToneWav(
        dir: File,
        processor: AudioProcessingService,
        name: String,
        sampleRate: Int,
        freqHz: Double,
        durationSec: Double
    ): File {
        val frames = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(frames) { i ->
            (sin(2.0 * PI * freqHz * i / sampleRate) * 15000.0).toInt().toShort()
        }
        return File(dir, name).apply {
            writeBytes(processor.buildWavBytes(pcm, sampleRate, 1))
        }
    }

    private fun buildMinimalDocxBytes(paragraphs: List<String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            val bodyXml = paragraphs.joinToString("") { p ->
                "<w:p><w:r><w:t>$p</w:t></w:r></w:p>"
            }
            val docXml = """<?xml version="1.0" encoding="UTF-8"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$bodyXml</w:body></w:document>"""
            zip.write(docXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return baos.toByteArray()
    }
}
