package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

// --- Enums (Safe Deserialization Helpers) ---
enum class UserPlan { FREE, PREMIUM, ADMIN }
enum class UiLanguage { EN, BN }
enum class AudioLanguage(val label: String, val bnLabel: String) {
    BN("Bangla", "বাংলা"),
    EN("English", "ইংরেজি"),
    BILINGUAL("Bilingual (BN+EN)", "দ্বিভাষিক (বাংলা+ইংরেজি)")
}
enum class ProjectMode(val label: String, val bnLabel: String) {
    PODCAST("Podcast", "পডকাস্ট"),
    DRAMA("Audio Drama", "অডিও নাটক"),
    STORY("Story", "গল্প"),
    SCRIPT("Script-to-Audio", "স্ক্রিপ্ট-টু-অডিও")
}
enum class ProductionMode(val label: String, val bnLabel: String) {
    VOICE_ONLY("Voice Only", "শুধু কণ্ঠ"),
    CINEMATIC("Cinematic", "সিনেমাটিক")
}
enum class SceneTransitionStyle(val label: String, val bnLabel: String) {
    NONE("Clean Cut", "সরাসরি পরিবর্তন"),
    SOFT_PAUSE("Soft Breath", "হালকা বিরতি"),
    WHOOSH("Whoosh", "সিনেমাটিক হুশ"),
    CHIME("Chime", "স্টুডিও চাইম"),
    SUB_DROP("Drama Boom", "ড্রামাটিক বুম")
}
enum class SourceType { TEXT, PDF, TXT, DOCX }
enum class ExportFormat(val extension: String, val mimeType: String, val onDeviceReady: Boolean) {
    WAV("wav", "audio/wav", true),
    M4A("m4a", "audio/mp4", true),
    MP3("mp3", "audio/mpeg", true) // Pure-Java LAME (jump3r) on-device encoder
}
enum class EqPreset(
    val label: String,
    val lowDb: Double,
    val midDb: Double,
    val highDb: Double
) {
    FLAT("Flat", 0.0, 0.0, 0.0),
    BROADCAST_VOICE("Broadcast", -1.0, 2.5, 1.5),
    WARM_STORY("Warm Story", 2.5, 0.5, -1.0),
    CRISP_PODCAST("Crisp Pod", -1.5, 2.0, 3.0),
    CINEMA_DRAMA("Cinema", 3.0, 1.0, 2.0),
    CUSTOM("Custom", 0.0, 0.0, 0.0)
}
enum class LoudnessPreset(val label: String, val targetLufs: Double) {
    STREAMING("-14 LUFS", -14.0),
    PODCAST_STEREO("-16 LUFS", -16.0),
    SPOKEN_MONO("-19 LUFS", -19.0),
    BROADCAST_EBU("-23 LUFS", -23.0)
}
enum class JobStatus(val displayLabel: String) {
    DRAFT("Draft"),
    QUEUED("Queued"),
    ANALYZING("Analyzing Script"),
    SCRIPT_READY("Script Ready"),
    VOICE_ASSIGNMENT("Voice Assignment"),
    GENERATING_AUDIO("Generating Audio"),
    MIXING("Mixing Stems"),
    MASTERING("Mastering"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}
enum class SegmentStatus { PENDING, SYNTHESIZING, READY, ERROR }
enum class CharacterGender(val label: String, val bnLabel: String) {
    MALE("Male", "পুরুষ"),
    FEMALE("Female", "নারী"),
    NEUTRAL("Neutral", "নিরপেক্ষ")
}
enum class CharacterAgeCategory(val label: String, val bnLabel: String) {
    CHILD("Child", "শিশু"),
    YOUTHFUL("Youthful", "কিশোর/তরুণ"),
    YOUNG_ADULT("Young Adult", "যুবক/যুবতী"),
    ADULT("Adult", "প্রাপ্তবয়স্ক"),
    MATURE("Mature", "পরিণত"),
    ELDERLY("Elderly", "বৃদ্ধ/বৃদ্ধা"),
    TIMELESS("Timeless", "কথক/সর্বকালীন")
}
enum class ScriptSegmentType(val label: String, val bnLabel: String) {
    DIALOGUE("Dialogue", "সংলাপ"),
    NARRATION("Narration", "বর্ণনা")
}

inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default

// --- Firestore Domain Models ---
@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "Creator",
    val photoUrl: String? = null,
    val plan: String = UserPlan.FREE.name,
    val credits: Long = 500L,
    val totalCreditsUsed: Long = 0L,
    val preferredUiLang: String = UiLanguage.EN.name,
    val preferredAudioLang: String = AudioLanguage.BILINGUAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun planEnum(): UserPlan = enumOrDefault(plan, UserPlan.FREE)
    fun uiLangEnum(): UiLanguage = enumOrDefault(preferredUiLang, UiLanguage.EN)
    fun audioLangEnum(): AudioLanguage = enumOrDefault(preferredAudioLang, AudioLanguage.BILINGUAL)
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "default",
    val primaryAnalysisModel: String = "gemini-4-hydrogen",
    val fallbackAnalysisModel: String = "gemini-3.5-flash-lite",
    val primaryTtsModel: String = "gemini-3.1-flash-tts-preview",
    val secondaryTtsModel: String = "gemini-3.1-flash-tts-preview",
    val analysisCostCredits: Long = 10L,
    val ttsCostPer100Chars: Long = 4L,
    val freeStarterCredits: Long = 500L,
    val premiumMonthlyCredits: Long = 5000L,
    val defaultCloudRegion: String = "asia-south1",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String? = null,
    val mode: String = ProjectMode.PODCAST.name,
    val language: String = AudioLanguage.BILINGUAL.name,
    val productionMode: String = ProductionMode.CINEMATIC.name,
    val sourceType: String = SourceType.TEXT.name,
    val sourceText: String = "",
    val status: String = JobStatus.DRAFT.name,
    val selectedMusicTrackId: String? = null,
    val activeJobId: String? = null,
    val lastExportPath: String? = null,
    val voiceVolume: Double = 1.0,
    val musicVolume: Double = 0.28,
    val sfxVolume: Double = 0.45,
    val duckingEnabled: Boolean = true,
    val duckingDepth: Double = 0.72,
    val fadeInMs: Long = 2000L,
    val fadeOutMs: Long = 3000L,
    val crossfadeMs: Long = 1200L,
    val sceneTransitionStyle: String = SceneTransitionStyle.WHOOSH.name,
    val autoMusicByScene: Boolean = true,
    val lastVoiceStemPath: String? = null,
    val lastMusicStemPath: String? = null,
    val lastSfxStemPath: String? = null,
    val eqPreset: String = EqPreset.BROADCAST_VOICE.name,
    val eqLowGainDb: Double = -1.0,
    val eqMidGainDb: Double = 2.5,
    val eqHighGainDb: Double = 1.5,
    val compressorEnabled: Boolean = true,
    val compressorThresholdDb: Double = -18.0,
    val compressorRatio: Double = 3.5,
    val compressorMakeupDb: Double = 3.0,
    val loudnessNormEnabled: Boolean = true,
    val targetLufs: Double = -16.0,
    val segmentCrossfadeMs: Long = 28L,
    val lastMasterLufs: Double? = null,
    val lastMasterPeakDb: Double? = null,
    val masterSampleRate: Long = 48000L,
    val exportFormat: String = ExportFormat.WAV.name,
    val sceneCount: Long = 0L,
    val characterCount: Long = 0L,
    val segmentCount: Long = 0L,
    val totalDurationMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun modeEnum(): ProjectMode = enumOrDefault(mode, ProjectMode.PODCAST)
    fun languageEnum(): AudioLanguage = enumOrDefault(language, AudioLanguage.BILINGUAL)
    fun productionModeEnum(): ProductionMode = enumOrDefault(productionMode, ProductionMode.CINEMATIC)
    fun sceneTransitionEnum(): SceneTransitionStyle = enumOrDefault(sceneTransitionStyle, SceneTransitionStyle.WHOOSH)
    fun eqPresetEnum(): EqPreset = enumOrDefault(eqPreset, EqPreset.BROADCAST_VOICE)
    fun sourceTypeEnum(): SourceType = enumOrDefault(sourceType, SourceType.TEXT)
    fun statusEnum(): JobStatus = enumOrDefault(status, JobStatus.DRAFT)
    fun exportFormatEnum(): ExportFormat = enumOrDefault(exportFormat, ExportFormat.WAV)

    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "title" to title.trim().take(160),
        "description" to description?.take(1000),
        "mode" to mode,
        "language" to language,
        "productionMode" to productionMode,
        "sourceType" to sourceType,
        "sourceText" to sourceText.take(120_000),
        "status" to status,
        "selectedMusicTrackId" to selectedMusicTrackId?.take(128),
        "activeJobId" to activeJobId?.take(128),
        "lastExportPath" to lastExportPath?.take(500),
        "voiceVolume" to voiceVolume.coerceIn(0.0, 2.0),
        "musicVolume" to musicVolume.coerceIn(0.0, 2.0),
        "sfxVolume" to sfxVolume.coerceIn(0.0, 2.0),
        "duckingEnabled" to duckingEnabled,
        "duckingDepth" to duckingDepth.coerceIn(0.1, 0.95),
        "fadeInMs" to fadeInMs.coerceIn(0L, 10_000L),
        "fadeOutMs" to fadeOutMs.coerceIn(0L, 12_000L),
        "crossfadeMs" to crossfadeMs.coerceIn(0L, 5_000L),
        "sceneTransitionStyle" to sceneTransitionStyle,
        "autoMusicByScene" to autoMusicByScene,
        "eqPreset" to eqPreset,
        "eqLowGainDb" to eqLowGainDb.coerceIn(-12.0, 12.0),
        "eqMidGainDb" to eqMidGainDb.coerceIn(-12.0, 12.0),
        "eqHighGainDb" to eqHighGainDb.coerceIn(-12.0, 12.0),
        "compressorEnabled" to compressorEnabled,
        "compressorThresholdDb" to compressorThresholdDb.coerceIn(-36.0, 0.0),
        "compressorRatio" to compressorRatio.coerceIn(1.0, 12.0),
        "compressorMakeupDb" to compressorMakeupDb.coerceIn(0.0, 12.0),
        "loudnessNormEnabled" to loudnessNormEnabled,
        "targetLufs" to targetLufs.coerceIn(-24.0, -10.0),
        "segmentCrossfadeMs" to segmentCrossfadeMs.coerceIn(0L, 150L),
        "masterSampleRate" to if (masterSampleRate == 24000L) 24000L else 48000L,
        "exportFormat" to exportFormat,
        "sceneCount" to sceneCount,
        "characterCount" to characterCount,
        "segmentCount" to segmentCount,
        "totalDurationMs" to totalDurationMs,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class Scene(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val orderIndex: Long = 0L,
    val title: String = "",
    val summary: String = "",
    val emotion: String = "Neutral",
    val intensity: Long = 5L,
    val setting: String = "Studio",
    val directions: String = "",
    val recommendedMusicMood: String = "Warm Ambient",
    val musicTrackId: String? = null,
    val sfxCueId: String? = null,
    val sfxVolumeOverride: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Character(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val name: String = "",
    val role: String = "Speaker",
    val isNarrator: Boolean = false,
    val genderHint: String = "NEUTRAL",
    val ageCategory: String = "ADULT",
    val personality: String = "",
    val speakingStyle: String = "",
    val description: String = "",
    val language: String = AudioLanguage.BILINGUAL.name,
    val emotionProfile: String = "Expressive",
    val voiceId: String = "Kore",
    val voiceName: String = "Kore",
    val voiceStyle: String = "Warm Narrative",
    val speechRate: Double = 1.0,
    val pitchShift: Double = 0.0,
    val presetCategory: String = "Adult Female",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DialogueSegment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val sceneId: String = "",
    val sceneOrder: Long = 0L,
    val orderIndex: Long = 0L,
    val segmentType: String = "DIALOGUE",
    val characterId: String = "",
    val characterName: String = "",
    val text: String = "",
    val emotion: String = "Neutral",
    val direction: String = "",
    val pauseTag: String = "[pause:350ms]",
    val language: String = AudioLanguage.EN.name,
    val voiceId: String = "Kore",
    val audioCacheKey: String = "",
    val localAudioPath: String? = null,
    val errorMessage: String? = null,
    val durationMs: Long = 0L,
    val sampleRate: Long = 24000L,
    val status: String = SegmentStatus.PENDING.name,
    val costCredits: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val clipGainDb: Double = 0.0,
    val fadeInMs: Long = 16L,
    val fadeOutMs: Long = 16L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): SegmentStatus = enumOrDefault(status, SegmentStatus.PENDING)
    fun isNarration(): Boolean = segmentType.equals("NARRATION", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class GenerationJob(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val jobType: String = "FULL_PRODUCTION",
    val status: String = JobStatus.QUEUED.name,
    val progressPercent: Long = 0L,
    val completedSegments: Long = 0L,
    val totalSegments: Long = 0L,
    val estimatedCredits: Long = 0L,
    val actualCredits: Long = 0L,
    val refundedCredits: Long = 0L,
    val idempotencyKey: String = "",
    val stageMessage: String? = null,
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): JobStatus = enumOrDefault(status, JobStatus.QUEUED)
}

@Keep
@IgnoreExtraProperties
data class PronunciationEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val term: String = "",
    val phoneticHint: String = "",
    val language: String = AudioLanguage.BN.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExportRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val projectTitle: String = "",
    val format: String = ExportFormat.WAV.name,
    val sampleRate: Long = 48000L,
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val productionMode: String = ProductionMode.CINEMATIC.name,
    val localFilePath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UsageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val jobId: String = "",
    val action: String = "",
    val modelId: String = "",
    val creditsDelta: Long = 0L,
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- Voice & Music Metadata ---
data class VoiceInfo(
    val id: String,
    val displayName: String,
    val gender: String,
    val pitchProfile: String,
    val style: String,
    val accentHint: String,
    val supportedLanguages: List<String>,
    val characterSuitability: String,
    val presetCategory: String,
    val sampleRateHz: Int = 24000,
    val pitchFactor: Float = 1.0f,
)

data class MusicTrack(
    val id: String,
    val title: String,
    val mood: String,
    val intensityRange: IntRange,
    val bpm: Int,
    val baseFreqHz: Double,
    val chordRatios: List<Double>,
    val description: String,
    val keywords: List<String> = emptyList(),
    val licenseNote: String = "AudioVerse Royalty-Free Procedural Instrumental (Commercial Safe)"
)

data class SfxCue(
    val id: String,
    val title: String,
    val category: String,
    val defaultDurationMs: Long,
    val description: String,
    val isLooping: Boolean = true,
    val keywords: List<String> = emptyList(),
    val licenseNote: String = "AudioVerse Royalty-Free Procedural Sound Design"
)

data class BackendEndpointSpec(
    val method: String,
    val path: String,
    val purpose: String,
    val status: String
)

object BackendApiSpec {
    val endpoints = listOf(
        BackendEndpointSpec("POST", "/v1/projects", "Create project metadata", "Firestore live"),
        BackendEndpointSpec("POST", "/v1/projects/{projectId}/upload", "Upload source doc", "Local OpenDocument + OCR"),
        BackendEndpointSpec("POST", "/v1/projects/{projectId}/analyze", "Gemini script analysis", "Firebase AI Logic live"),
        BackendEndpointSpec("POST", "/v1/projects/{projectId}/script", "Generate/update script", "Firestore live"),
        BackendEndpointSpec("POST", "/v1/projects/{projectId}/voices/preview", "Synthesize voice preview", "Gemini TTS / Device TTS"),
        BackendEndpointSpec("POST", "/v1/projects/{projectId}/jobs", "Enqueue async job", "In-app worker + Firestore"),
        BackendEndpointSpec("GET", "/v1/jobs/{jobId}", "Poll job status", "Firestore snapshots live"),
        BackendEndpointSpec("POST", "/v1/jobs/{jobId}/cancel", "Cancel active job", "Coroutine + Firestore live"),
        BackendEndpointSpec("PATCH", "/v1/projects/{projectId}/characters/{characterId}", "Replace character voice", "Cached rebuild live"),
        BackendEndpointSpec("POST", "/v1/projects/{projectId}/segments/{segmentId}/regenerate", "Regenerate single line", "Live"),
        BackendEndpointSpec("GET", "/v1/projects/{projectId}/export", "Download mastered audio", "On-device WAV / M4A / MP3"),
    )
}
