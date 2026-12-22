package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AIModelProvider
import com.example.ai.GeminiAIModelProvider
import com.example.ai.ScriptAnalysisValidator
import com.example.ai.TtsEngine
import com.example.ai.TtsProviderMode
import com.example.ai.TtsSynthesisRequest
import com.example.ai.VoiceCatalog
import com.example.audio.AudioProcessingService
import com.example.audio.DocumentExtractor
import com.example.audio.MasteringParams
import com.example.audio.MasteringTelemetry
import com.example.audio.MusicProvider
import com.example.audio.PlaybackState
import com.example.audio.SceneMixSpec
import com.example.audio.SegmentMixInput
import com.example.audio.SoundEffectsProvider
import com.example.audio.StudioAudioPlayer
import com.example.audio.StudioProceduralMusicProvider
import com.example.audio.StudioProceduralSfxProvider
import com.example.audio.WaveformExtractor
import com.example.data.AudioVerseRepository
import com.example.data.PreferencesRepository
import com.example.firebase.friendlyFirestoreMessage
import com.example.model.AppConfig
import com.example.model.AudioLanguage
import com.example.model.Character
import com.example.model.DialogueSegment
import com.example.model.EqPreset
import com.example.model.ExportFormat
import com.example.model.ExportRecord
import com.example.model.GenerationJob
import com.example.model.JobStatus
import com.example.model.MusicTrack
import com.example.model.ProductionMode
import com.example.model.Project
import com.example.model.ProjectMode
import com.example.model.PronunciationEntry
import com.example.model.Scene
import com.example.model.SceneTransitionStyle
import com.example.model.SegmentStatus
import com.example.model.SfxCue
import com.example.model.SourceType
import com.example.model.UiLanguage
import com.example.model.UsageRecord
import com.example.model.UserProfile
import com.example.model.VoiceInfo
import com.example.ui.screens.SoundMixSettings
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "StudioViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StudioBannerMessage(
    val text: String,
    val isError: Boolean = false
)

data class EditorTrackControl(
    val volume: Double = 1.0,
    val muted: Boolean = false,
    val solo: Boolean = false
)

const val TRACK_ID_MUSIC = "__music__"
const val TRACK_ID_SFX = "__sfx__"

@OptIn(ExperimentalCoroutinesApi::class)
class StudioViewModel(
    private val app: Application,
    private val db: FirebaseFirestore,
    val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String,
    private val userPhotoUrl: String?
) : ViewModel() {

    val repository = AudioVerseRepository(db)
    private val prefsRepo = PreferencesRepository(app)
    private val aiProvider: AIModelProvider = GeminiAIModelProvider()
    val musicProvider: MusicProvider = StudioProceduralMusicProvider()
    val sfxProvider: SoundEffectsProvider = StudioProceduralSfxProvider()
    private val audioProcessor = AudioProcessingService(app, musicProvider, sfxProvider)
    private val ttsEngine = TtsEngine(app, audioProcessor)
    private val documentExtractor = DocumentExtractor(app, aiProvider)
    val player = StudioAudioPlayer(viewModelScope)

    private var activeProductionJob: Job? = null
    private var activeJobFirestoreId: String? = null

    val isOwnerAdmin: Boolean
        get() = userEmail.equals("einatskitchen21@gmail.com", ignoreCase = true)

    val musicTracks: List<MusicTrack> = musicProvider.listTracks()
    val sfxCues: List<SfxCue> = sfxProvider.listCues()
    val playbackState: StateFlow<PlaybackState> = player.state

    val uiLanguage: StateFlow<UiLanguage> = prefsRepo.uiLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiLanguage.EN)

    val ttsProviderMode: StateFlow<TtsProviderMode> = prefsRepo.ttsProviderMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TtsProviderMode.GEMINI_CLOUD)

    val appConfig: StateFlow<AppConfig> = repository.observeAppConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppConfig())

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .asUiState("Failed to load user profile")

    val projects: StateFlow<UiState<List<Project>>> = repository.observeProjects(currentUserId)
        .asUiState("Failed to load projects")

    val jobs: StateFlow<UiState<List<GenerationJob>>> = repository.observeJobs(currentUserId)
        .asUiState("Failed to load generation jobs")

    val exports: StateFlow<UiState<List<ExportRecord>>> = repository.observeExports(currentUserId)
        .asUiState("Failed to load exports")

    val pronunciationEntries: StateFlow<UiState<List<PronunciationEntry>>> =
        repository.observePronunciation(currentUserId)
            .asUiState("Failed to load pronunciation dictionary")

    val usageRecords: StateFlow<UiState<List<UsageRecord>>> =
        repository.observeUsage(currentUserId)
            .asUiState("Failed to load usage ledger")

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    val selectedScenes: StateFlow<UiState<List<Scene>>> = _selectedProjectId
        .flatMapLatest { pid -> if (pid == null) flowOf(emptyList()) else repository.observeScenes(currentUserId, pid) }
        .asUiState("Failed to load scenes")

    val selectedCharacters: StateFlow<UiState<List<Character>>> = _selectedProjectId
        .flatMapLatest { pid -> if (pid == null) flowOf(emptyList()) else repository.observeCharacters(currentUserId, pid) }
        .asUiState("Failed to load characters")

    val selectedSegments: StateFlow<UiState<List<DialogueSegment>>> = _selectedProjectId
        .flatMapLatest { pid -> if (pid == null) flowOf(emptyList()) else repository.observeSegments(currentUserId, pid) }
        .asUiState("Failed to load dialogue segments")

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _analysisStreamPreview = MutableStateFlow("")
    val analysisStreamPreview: StateFlow<String> = _analysisStreamPreview.asStateFlow()

    private val _isExtractingDoc = MutableStateFlow(false)
    val isExtractingDoc: StateFlow<Boolean> = _isExtractingDoc.asStateFlow()

    private val _isGeneratingVoicePreview = MutableStateFlow<String?>(null)
    val isGeneratingVoicePreview: StateFlow<String?> = _isGeneratingVoicePreview.asStateFlow()

    private val _busySegmentId = MutableStateFlow<String?>(null)
    val busySegmentId: StateFlow<String?> = _busySegmentId.asStateFlow()

    private val _bannerMessage = MutableStateFlow<StudioBannerMessage?>(null)
    val bannerMessage: StateFlow<StudioBannerMessage?> = _bannerMessage.asStateFlow()

    private val _isProductionRunning = MutableStateFlow(false)
    val isProductionRunning: StateFlow<Boolean> = _isProductionRunning.asStateFlow()

    private val _productionStatusText = MutableStateFlow("")
    val productionStatusText: StateFlow<String> = _productionStatusText.asStateFlow()

    private val _trackControls = MutableStateFlow<Map<String, EditorTrackControl>>(emptyMap())
    val trackControls: StateFlow<Map<String, EditorTrackControl>> = _trackControls.asStateFlow()

    private val _lastTelemetry = MutableStateFlow<MasteringTelemetry?>(null)
    val lastTelemetry: StateFlow<MasteringTelemetry?> = _lastTelemetry.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, userEmail, userDisplayName, userPhotoUrl)
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    private fun <T> Flow<T>.asUiState(fallback: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, fallback, root)
                emit(UiState.Error(friendlyFirestoreMessage(root).ifBlank { fallback }))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun selectProject(projectId: String?) {
        if (_selectedProjectId.value != projectId) {
            _lastTelemetry.value = null
            _trackControls.value = emptyMap()
        }
        _selectedProjectId.value = projectId
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    private fun postMessage(text: String, isError: Boolean = false) {
        _bannerMessage.value = StudioBannerMessage(text, isError)
    }

    fun setUiLanguage(lang: UiLanguage) {
        viewModelScope.launch {
            prefsRepo.setUiLanguage(lang)
            repository.updateUserPreferences(
                currentUserId,
                userDisplayName,
                lang.name,
                (userProfile.value as? UiState.Success)?.data?.preferredAudioLang ?: AudioLanguage.BILINGUAL.name
            )
        }
    }

    fun setTtsProviderMode(mode: TtsProviderMode) {
        viewModelScope.launch { prefsRepo.setTtsProviderMode(mode) }
    }

    fun detectLanguage(text: String): AudioLanguage {
        return when (ScriptAnalysisValidator.detectLanguageHeuristic(text)) {
            "BN" -> AudioLanguage.BN
            "EN" -> AudioLanguage.EN
            else -> AudioLanguage.BILINGUAL
        }
    }

    fun extractDocument(uri: Uri, onExtracted: (String, SourceType, String) -> Unit) {
        viewModelScope.launch {
            _isExtractingDoc.value = true
            val cfg = appConfig.value
            val result = documentExtractor.extract(
                uri = uri,
                primaryModel = cfg.primaryAnalysisModel,
                fallbackModel = cfg.fallbackAnalysisModel,
                onProgress = { msg -> postMessage(msg, isError = false) }
            )
            _isExtractingDoc.value = false
            result.onSuccess { doc ->
                postMessage("Extracted ${doc.fileName} (${doc.pageCount} page(s)${if (doc.usedOcr) ", OCR" else ""}).")
                onExtracted(doc.text, doc.sourceType, doc.fileName.substringBeforeLast('.'))
            }.onFailure { err ->
                postMessage(err.localizedMessage ?: "Document extraction failed.", isError = true)
            }
        }
    }

    fun createAndAnalyzeProject(
        title: String,
        mode: ProjectMode,
        language: AudioLanguage,
        productionMode: ProductionMode,
        sourceType: SourceType,
        sourceText: String,
        onCreated: (String) -> Unit
    ) {
        if (sourceText.isBlank()) {
            postMessage("Please enter a topic, script, or import a document first.", isError = true)
            return
        }
        viewModelScope.launch {
            _isAnalyzing.value = true
            _analysisStreamPreview.value = ""
            val cfg = appConfig.value
            val safeTitle = title.trim().ifBlank {
                "${mode.label} • ${sourceText.trim().take(28)}"
            }

            val projectRes = repository.createProject(
                currentUserId,
                Project(
                    title = safeTitle,
                    mode = mode.name,
                    language = language.name,
                    productionMode = productionMode.name,
                    sourceType = sourceType.name,
                    sourceText = sourceText,
                    status = JobStatus.ANALYZING.name,
                    selectedMusicTrackId = musicTracks.first().id
                )
            )
            val projectId = projectRes.getOrElse {
                _isAnalyzing.value = false
                postMessage(friendlyFirestoreMessage(it), isError = true)
                return@launch
            }

            val analysisCreditCost = if (isOwnerAdmin) 0L else cfg.analysisCostCredits
            val jobId = repository.createJob(
                userId = currentUserId,
                projectId = projectId,
                jobType = "SCRIPT_ANALYSIS",
                totalSegments = 1,
                estimatedCredits = analysisCreditCost
            ).getOrNull().orEmpty()

            if (jobId.isNotBlank()) {
                repository.updateJob(currentUserId, jobId, JobStatus.ANALYZING, 20, stageMessage = "Analyzing with ${cfg.primaryAnalysisModel}...")
            }

            // Deduct estimated credit up front for non-owner accounts; owner has unlimited credits
            if (!isOwnerAdmin && analysisCreditCost > 0L) {
                repository.recordCreditDelta(
                    currentUserId, projectId, jobId, "ANALYSIS_CHARGE", cfg.primaryAnalysisModel,
                    -analysisCreditCost, "Script analysis (${mode.label})"
                )
            }

            val analysisRes = aiProvider.analyzeOrCreateScript(
                sourceText = sourceText,
                mode = mode,
                requestedLanguage = language,
                primaryModel = cfg.primaryAnalysisModel,
                fallbackModel = cfg.fallbackAnalysisModel,
                onStreamChunk = { partial -> _analysisStreamPreview.value = partial }
            )

            analysisRes.onSuccess { analyzed ->
                val leadScene = analyzed.scenes.firstOrNull()
                val recommendedTrack = musicProvider.recommendTrack(
                    leadScene?.recommendedMusicMood ?: "Warm Ambient",
                    leadScene?.intensity ?: 4
                )
                val saveRes = repository.saveAnalyzedScript(
                    userId = currentUserId,
                    projectId = projectId,
                    title = title.trim().ifBlank { analyzed.title },
                    summary = analyzed.summary,
                    detectedLanguage = analyzed.detectedLanguage,
                    scenes = analyzed.scenes,
                    characters = analyzed.characters,
                    segments = analyzed.segments,
                    recommendedMusicTrackId = recommendedTrack.id
                )
                saveRes.onSuccess {
                    val fidelityLabel = analyzed.fidelityReport?.let { rep ->
                        " • ${(rep.tokenCoverage * 100).toInt()}% dialogue preserved"
                    }.orEmpty()
                    if (jobId.isNotBlank()) {
                        repository.updateJob(
                            currentUserId, jobId, JobStatus.COMPLETED, 100,
                            completedSegments = 1, actualCredits = analysisCreditCost,
                            stageMessage = "Script structured: ${analyzed.scenes.size} scenes, ${analyzed.characters.size} characters, ${analyzed.segments.size} lines$fidelityLabel."
                        )
                    }
                    _selectedProjectId.value = projectId
                    _isAnalyzing.value = false
                    postMessage("Script ready: ${analyzed.characters.size} distinct characters, ${analyzed.segments.size} lines$fidelityLabel.")
                    onCreated(projectId)
                }.onFailure { err ->
                    _isAnalyzing.value = false
                    postMessage(friendlyFirestoreMessage(err), isError = true)
                }
            }.onFailure { err ->
                // Failed-job automatic refund policy (for non-owner accounts)
                if (!isOwnerAdmin && analysisCreditCost > 0L) {
                    repository.recordCreditDelta(
                        currentUserId, projectId, jobId, "ANALYSIS_REFUND", cfg.primaryAnalysisModel,
                        analysisCreditCost, "Automatic refund: failed script analysis"
                    )
                }
                if (jobId.isNotBlank()) {
                    repository.updateJob(
                        currentUserId, jobId, JobStatus.FAILED, 0,
                        refundedCredits = analysisCreditCost,
                        errorMessage = err.localizedMessage ?: "Script analysis failed"
                    )
                }
                repository.updateProjectStatus(currentUserId, projectId, JobStatus.FAILED)
                _isAnalyzing.value = false
                val failFallback = if (isOwnerAdmin) "Gemini analysis failed." else "Gemini analysis failed. Credits refunded."
                postMessage(err.localizedMessage ?: failFallback, isError = true)
            }
        }
    }

    fun replaceCharacterVoice(
        project: Project,
        character: Character,
        newVoice: VoiceInfo,
        speechRate: Double,
        pitchShift: Double,
        emotionProfile: String,
        speakingStyle: String,
        allSegments: List<DialogueSegment>,
        regenerateImmediately: Boolean = false,
        useLiteModel: Boolean = false
    ) {
        viewModelScope.launch {
            val affectedSegments = allSegments
                .filter { it.characterId == character.id }
                .sortedBy { it.orderIndex }
            val affectedIds = affectedSegments.map { it.id }
            val cleanEmotion = emotionProfile.trim().ifBlank { character.emotionProfile }
            val cleanStyle = speakingStyle.trim()

            val res = repository.updateCharacterVoice(
                userId = currentUserId,
                projectId = project.id,
                characterId = character.id,
                voiceId = newVoice.id,
                voiceName = newVoice.displayName,
                voiceStyle = newVoice.style,
                speechRate = speechRate,
                pitchShift = pitchShift,
                affectedSegmentIds = affectedIds,
                emotionProfile = cleanEmotion,
                speakingStyle = cleanStyle
            )
            res.onSuccess {
                val otherCount = (allSegments.size - affectedSegments.size).coerceAtLeast(0)
                if (regenerateImmediately && affectedSegments.isNotEmpty()) {
                    val updatedChar = character.copy(
                        voiceId = newVoice.id,
                        voiceName = newVoice.displayName,
                        voiceStyle = newVoice.style,
                        speechRate = speechRate,
                        pitchShift = pitchShift,
                        emotionProfile = cleanEmotion,
                        speakingStyle = cleanStyle
                    )
                    regenerateCharacterSegments(project, updatedChar, affectedSegments, otherCount, useLiteModel)
                } else {
                    postMessage("Assigned ${newVoice.displayName} to ${character.name}. ${affectedIds.size} line(s) queued; $otherCount other line(s) remain cached.")
                }
            }.onFailure {
                postMessage(friendlyFirestoreMessage(it), isError = true)
            }
        }
    }

    private fun regenerateCharacterSegments(
        project: Project,
        character: Character,
        affectedSegments: List<DialogueSegment>,
        preservedOtherCount: Int,
        useLiteModel: Boolean
    ) {
        if (_isProductionRunning.value) {
            postMessage("Voice saved & queued. Wait for the active job to finish before regenerating.")
            return
        }
        activeProductionJob = viewModelScope.launch {
            _isProductionRunning.value = true
            val cfg = appConfig.value
            val modelId = if (useLiteModel) cfg.secondaryTtsModel else cfg.primaryTtsModel
            val pronRules = (pronunciationEntries.value as? UiState.Success)?.data.orEmpty()
            var succeeded = 0
            var failedMsg: String? = null

            try {
                for ((idx, seg) in affectedSegments.withIndex()) {
                    _busySegmentId.value = seg.id
                    _productionStatusText.value = "Replacing ${character.name} (${idx + 1}/${affectedSegments.size})..."
                    val req = TtsSynthesisRequest(
                        text = seg.text,
                        voiceId = character.voiceId,
                        languageCode = seg.language,
                        emotion = seg.emotion.ifBlank { character.emotionProfile },
                        direction = seg.direction,
                        pauseTag = seg.pauseTag,
                        speechRate = character.speechRate,
                        pitchShift = character.pitchShift,
                        sampleRateHz = project.masterSampleRate.toInt(),
                        modelId = modelId,
                        providerMode = ttsProviderMode.value,
                        pronunciationRules = pronRules,
                        speakingStyle = character.speakingStyle,
                        personality = character.personality,
                        speakerName = character.name
                    )
                    val synthRes = ttsEngine.synthesizeSegment(req, forceRegenerate = true)
                    synthRes.onSuccess { audio ->
                        WaveformExtractor.invalidateCache()
                        repository.updateSegmentAudio(
                            currentUserId, project.id, seg.id,
                            character.voiceId, audio.cacheKey, audio.wavFile.absolutePath,
                            audio.durationMs, audio.sampleRateHz, SegmentStatus.READY
                        )
                        succeeded++
                    }.onFailure { err ->
                        failedMsg = err.localizedMessage ?: "Failed to regenerate line ${seg.orderIndex + 1}"
                        repository.updateSegmentAudio(
                            currentUserId, project.id, seg.id,
                            character.voiceId, seg.audioCacheKey, seg.localAudioPath.orEmpty(),
                            seg.durationMs, seg.sampleRate.toInt(), SegmentStatus.ERROR, failedMsg
                        )
                    }
                    if (failedMsg != null) break
                }
                if (failedMsg != null) {
                    postMessage("Updated ${character.name} ($succeeded/${affectedSegments.size} regenerated). Error: $failedMsg", isError = true)
                } else {
                    postMessage("Replaced ${character.name}'s voice with ${character.voiceName}. Regenerated $succeeded line(s); $preservedOtherCount other line(s) stayed cached. Re-stitch Mix to update master file.")
                }
            } finally {
                _busySegmentId.value = null
                _isProductionRunning.value = false
                _productionStatusText.value = ""
                activeProductionJob = null
            }
        }
    }

    fun updateCharacterProfile(
        projectId: String,
        original: Character,
        updated: Character,
        allSegments: List<DialogueSegment>
    ) {
        viewModelScope.launch {
            val affectedIds = allSegments.filter { it.characterId == original.id }.map { it.id }
            val renamed = !original.name.trim().equals(updated.name.trim(), ignoreCase = false)
            repository.updateCharacterProfile(
                userId = currentUserId,
                projectId = projectId,
                character = updated,
                affectedSegmentIds = affectedIds,
                renamed = renamed
            ).onSuccess {
                postMessage("Saved profile for ${updated.name}.")
            }.onFailure {
                postMessage(friendlyFirestoreMessage(it), isError = true)
            }
        }
    }

    fun autoAssignDistinctVoices(
        projectId: String,
        characters: List<Character>,
        allSegments: List<DialogueSegment>
    ) {
        if (characters.isEmpty()) return
        viewModelScope.launch {
            val mapping = VoiceCatalog.assignDistinctVoicesForCharacters(characters)
            val updates = characters.mapNotNull { ch -> mapping[ch.id]?.let { ch to it } }
            repository.batchAssignVoices(currentUserId, projectId, updates, allSegments)
                .onSuccess { changed ->
                    if (changed == 0) {
                        postMessage("All characters already have distinct matched voices.")
                    } else {
                        postMessage("Assigned distinct voices to $changed character(s). Unchanged speakers remain cached.")
                    }
                }
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    fun updateSegmentContent(
        projectId: String,
        segmentId: String,
        text: String,
        emotion: String,
        direction: String,
        pauseTag: String,
        character: Character? = null,
        segmentType: String? = null
    ) {
        viewModelScope.launch {
            repository.updateSegmentTextAndDirection(
                userId = currentUserId,
                projectId = projectId,
                segmentId = segmentId,
                text = text,
                emotion = emotion,
                direction = direction,
                pauseTag = pauseTag,
                characterId = character?.id,
                characterName = character?.name,
                voiceId = character?.voiceId,
                segmentType = segmentType
            )
                .onSuccess { postMessage("Dialogue segment saved and marked for regeneration.") }
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    fun regenerateSingleSegment(
        project: Project,
        segment: DialogueSegment,
        character: Character?
    ) {
        viewModelScope.launch {
            _busySegmentId.value = segment.id
            val cfg = appConfig.value
            val pronRules = (pronunciationEntries.value as? UiState.Success)?.data.orEmpty()
            val req = TtsSynthesisRequest(
                text = segment.text,
                voiceId = character?.voiceId ?: segment.voiceId,
                languageCode = segment.language,
                emotion = segment.emotion,
                direction = segment.direction,
                pauseTag = segment.pauseTag,
                speechRate = character?.speechRate ?: 1.0,
                pitchShift = character?.pitchShift ?: 0.0,
                sampleRateHz = project.masterSampleRate.toInt(),
                modelId = cfg.primaryTtsModel,
                providerMode = ttsProviderMode.value,
                pronunciationRules = pronRules,
                speakingStyle = character?.speakingStyle.orEmpty(),
                personality = character?.personality.orEmpty(),
                speakerName = character?.name ?: segment.characterName
            )
            val res = ttsEngine.synthesizeSegment(req, forceRegenerate = true)
            _busySegmentId.value = null
            res.onSuccess { audio ->
                WaveformExtractor.invalidateCache()
                repository.updateSegmentAudio(
                    currentUserId, project.id, segment.id,
                    req.voiceId, audio.cacheKey, audio.wavFile.absolutePath,
                    audio.durationMs, audio.sampleRateHz, SegmentStatus.READY
                )
                player.playFile(audio.wavFile.absolutePath, "${segment.characterName} • Line ${segment.orderIndex + 1}")
                postMessage("Regenerated via ${audio.engineUsed}.")
            }.onFailure { err ->
                repository.updateSegmentAudio(
                    currentUserId, project.id, segment.id,
                    req.voiceId, segment.audioCacheKey, segment.localAudioPath.orEmpty(),
                    segment.durationMs, segment.sampleRate.toInt(), SegmentStatus.ERROR, err.localizedMessage
                )
                postMessage(err.localizedMessage ?: "Segment synthesis failed.", isError = true)
            }
        }
    }

    fun runFullProductionJob(
        project: Project,
        characters: List<Character>,
        segments: List<DialogueSegment>,
        useLiteModel: Boolean = false
    ) {
        if (_isProductionRunning.value) {
            postMessage("A production job is already running.")
            return
        }
        if (segments.isEmpty()) {
            postMessage("No dialogue segments available to synthesize.", isError = true)
            return
        }
        activeProductionJob = viewModelScope.launch {
            _isProductionRunning.value = true
            _productionStatusText.value = "Queueing audio pipeline..."
            val cfg = appConfig.value
            val modelId = if (useLiteModel) cfg.secondaryTtsModel else cfg.primaryTtsModel
            val estCredits = if (isOwnerAdmin) {
                0L
            } else {
                segments.sumOf { ((it.text.length / 100L).coerceAtLeast(1L) * cfg.ttsCostPer100Chars) }
            }
            val jobId = repository.createJob(currentUserId, project.id, "FULL_PRODUCTION", segments.size, estCredits).getOrNull().orEmpty()
            activeJobFirestoreId = jobId

            if (jobId.isNotBlank()) {
                repository.updateProjectStatus(currentUserId, project.id, JobStatus.GENERATING_AUDIO, activeJobId = jobId)
                if (!isOwnerAdmin && estCredits > 0L) {
                    repository.recordCreditDelta(
                        currentUserId, project.id, jobId, "TTS_CHARGE", modelId,
                        -estCredits, "Audio synthesis (${segments.size} segments)"
                    )
                }
            }

            val charById = characters.associateBy { it.id }
            val currentScenes = (selectedScenes.value as? UiState.Success)?.data.orEmpty().sortedBy { it.orderIndex }
            val pronRules = (pronunciationEntries.value as? UiState.Success)?.data.orEmpty()
            val wavPairs = mutableListOf<Pair<File, String>>()
            val mixInputs = mutableListOf<SegmentMixInput>()
            var completed = 0
            var failedError: String? = null

            try {
                for (seg in segments.sortedBy { it.orderIndex }) {
                    val ch = charById[seg.characterId]
                    val voiceId = ch?.voiceId ?: seg.voiceId
                    _productionStatusText.value = "Synthesizing ${completed + 1}/${segments.size} (${seg.characterName})..."
                    if (jobId.isNotBlank()) {
                        val pct = ((completed.toFloat() / segments.size) * 75f).toInt().coerceIn(5, 75)
                        repository.updateJob(
                            currentUserId, jobId, JobStatus.GENERATING_AUDIO, pct,
                            completedSegments = completed, stageMessage = _productionStatusText.value
                        )
                    }

                    val req = TtsSynthesisRequest(
                        text = seg.text,
                        voiceId = voiceId,
                        languageCode = seg.language,
                        emotion = seg.emotion,
                        direction = seg.direction,
                        pauseTag = seg.pauseTag,
                        speechRate = ch?.speechRate ?: 1.0,
                        pitchShift = ch?.pitchShift ?: 0.0,
                        sampleRateHz = project.masterSampleRate.toInt(),
                        modelId = modelId,
                        providerMode = ttsProviderMode.value,
                        pronunciationRules = pronRules,
                        speakingStyle = ch?.speakingStyle.orEmpty(),
                        personality = ch?.personality.orEmpty(),
                        speakerName = ch?.name ?: seg.characterName
                    )

                    val synthRes = ttsEngine.synthesizeSegment(req, forceRegenerate = false)
                    synthRes.onSuccess { audio ->
                        wavPairs.add(audio.wavFile to seg.pauseTag)
                        val trackCtrl = _trackControls.value[seg.characterId] ?: EditorTrackControl()
                        val anySolo = _trackControls.value.values.any { it.solo }
                        val effectiveMute = trackCtrl.muted || (anySolo && !trackCtrl.solo)
                        mixInputs.add(
                            SegmentMixInput(
                                wavFile = audio.wavFile,
                                pauseTag = seg.pauseTag,
                                sceneOrder = seg.sceneOrder.toInt(),
                                characterId = seg.characterId,
                                trimStartMs = seg.trimStartMs,
                                trimEndMs = seg.trimEndMs,
                                clipGainDb = seg.clipGainDb,
                                fadeInMs = seg.fadeInMs,
                                fadeOutMs = seg.fadeOutMs,
                                trackGain = trackCtrl.volume,
                                isMuted = effectiveMute
                            )
                        )
                        repository.updateSegmentAudio(
                            currentUserId, project.id, seg.id, voiceId, audio.cacheKey,
                            audio.wavFile.absolutePath, audio.durationMs, audio.sampleRateHz, SegmentStatus.READY
                        )
                        completed++
                    }.onFailure { err ->
                        failedError = err.localizedMessage ?: "Synthesis error on segment ${seg.orderIndex + 1}"
                        repository.updateSegmentAudio(
                            currentUserId, project.id, seg.id, voiceId, seg.audioCacheKey,
                            seg.localAudioPath.orEmpty(), seg.durationMs, seg.sampleRate.toInt(), SegmentStatus.ERROR, failedError
                        )
                    }
                    if (failedError != null) break
                }

                if (failedError != null) {
                    throw IllegalStateException(failedError)
                }

                // 3-Stem Multitrack Mixing & Broadcast Mastering
                _productionStatusText.value = "Stitching, EQ, Compressing & LUFS Mastering..."
                if (jobId.isNotBlank()) {
                    repository.updateJob(currentUserId, jobId, JobStatus.MIXING, 84, completedSegments = completed, stageMessage = _productionStatusText.value)
                }
                repository.updateProjectStatus(currentUserId, project.id, JobStatus.MIXING)

                val sceneSpecs = buildSceneSpecs(project, currentScenes)
                val masteringParams = buildMasteringParams(project)
                val anySolo = _trackControls.value.values.any { it.solo }
                val musicCtrl = _trackControls.value[TRACK_ID_MUSIC] ?: EditorTrackControl()
                val sfxCtrl = _trackControls.value[TRACK_ID_SFX] ?: EditorTrackControl()

                val masterRes = audioProcessor.masterProduction(
                    projectId = project.id,
                    segmentWavFiles = wavPairs,
                    productionMode = project.productionModeEnum(),
                    musicTrackId = project.selectedMusicTrackId,
                    voiceVolume = project.voiceVolume,
                    musicVolume = project.musicVolume * musicCtrl.volume,
                    duckingEnabled = project.duckingEnabled,
                    sampleRateHz = project.masterSampleRate.toInt(),
                    exportFormat = project.exportFormatEnum(),
                    segmentInputs = mixInputs,
                    sceneSpecs = sceneSpecs,
                    sfxVolume = project.sfxVolume * sfxCtrl.volume,
                    duckingDepth = project.duckingDepth,
                    fadeInMs = project.fadeInMs,
                    fadeOutMs = project.fadeOutMs,
                    crossfadeMs = project.crossfadeMs,
                    sceneTransitionStyle = project.sceneTransitionEnum(),
                    autoMusicByScene = project.autoMusicByScene,
                    masteringParams = masteringParams,
                    musicMuted = musicCtrl.muted || (anySolo && !musicCtrl.solo),
                    sfxMuted = sfxCtrl.muted || (anySolo && !sfxCtrl.solo)
                )

                val mastered = masterRes.getOrThrow()
                _lastTelemetry.value = mastered.telemetry
                val lufsText = "%.1f LUFS".format(mastered.telemetry.integratedLufs)
                if (jobId.isNotBlank()) {
                    repository.updateJob(
                        currentUserId, jobId, JobStatus.COMPLETED, 100,
                        completedSegments = segments.size, actualCredits = estCredits,
                        stageMessage = "Master ready (${mastered.format.name} ${mastered.sampleRateHz / 1000} kHz • $lufsText)"
                    )
                }
                repository.updateProjectStatus(
                    currentUserId, project.id, JobStatus.COMPLETED,
                    totalDurationMs = mastered.durationMs,
                    lastExportPath = mastered.masterFile.absolutePath,
                    lastVoiceStemPath = mastered.voiceStemFile.absolutePath,
                    lastMusicStemPath = mastered.musicStemFile?.absolutePath,
                    lastSfxStemPath = mastered.sfxStemFile?.absolutePath,
                    lastMasterLufs = mastered.telemetry.integratedLufs,
                    lastMasterPeakDb = mastered.telemetry.truePeakDbtp
                )
                repository.saveExportRecord(
                    currentUserId, project.id, project.title, mastered.format,
                    mastered.sampleRateHz, mastered.durationMs, mastered.fileSizeBytes,
                    project.productionModeEnum(), mastered.masterFile.absolutePath
                )
                player.playFile(mastered.masterFile.absolutePath, "${project.title} (Master)")
                postMessage("Master complete: ${mastered.format.name} • ${mastered.sampleRateHz / 1000} kHz • $lufsText (${mastered.fileSizeBytes / 1024} KB).")
            } catch (e: CancellationException) {
                if (jobId.isNotBlank()) {
                    repository.updateJob(currentUserId, jobId, JobStatus.CANCELLED, 0, refundedCredits = estCredits, stageMessage = "Cancelled by user")
                    if (!isOwnerAdmin && estCredits > 0L) {
                        repository.recordCreditDelta(currentUserId, project.id, jobId, "CANCEL_REFUND", modelId, estCredits, "Refund for cancelled job")
                    }
                }
                repository.updateProjectStatus(currentUserId, project.id, JobStatus.CANCELLED)
                postMessage(if (isOwnerAdmin) "Job cancelled." else "Job cancelled. Reserved credits refunded.")
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Production job failed", e)
                if (jobId.isNotBlank()) {
                    repository.updateJob(
                        currentUserId, jobId, JobStatus.FAILED, 0,
                        completedSegments = completed, refundedCredits = estCredits,
                        errorMessage = e.localizedMessage ?: "Audio pipeline failed"
                    )
                    if (!isOwnerAdmin && estCredits > 0L) {
                        repository.recordCreditDelta(currentUserId, project.id, jobId, "FAILURE_REFUND", modelId, estCredits, "Automatic refund for failed job")
                    }
                }
                repository.updateProjectStatus(currentUserId, project.id, JobStatus.FAILED)
                val failMsg = if (isOwnerAdmin) "Production failed." else "Production failed. Credits refunded."
                postMessage(e.localizedMessage ?: failMsg, isError = true)
            } finally {
                _isProductionRunning.value = false
                _productionStatusText.value = ""
                activeJobFirestoreId = null
            }
        }
    }

    fun cancelActiveJob() {
        activeProductionJob?.cancel()
    }

    // --- Multitrack Editor Actions ---
    fun toggleTrackMute(trackId: String) {
        val current = _trackControls.value[trackId] ?: EditorTrackControl()
        _trackControls.value = _trackControls.value + (trackId to current.copy(muted = !current.muted))
    }

    fun toggleTrackSolo(trackId: String) {
        val current = _trackControls.value[trackId] ?: EditorTrackControl()
        _trackControls.value = _trackControls.value + (trackId to current.copy(solo = !current.solo))
    }

    fun setTrackVolume(trackId: String, volume: Double) {
        val current = _trackControls.value[trackId] ?: EditorTrackControl()
        _trackControls.value = _trackControls.value + (trackId to current.copy(volume = volume.coerceIn(0.0, 1.8)))
    }

    fun updateSegmentClipDsp(
        projectId: String,
        segmentId: String,
        trimStartMs: Long,
        trimEndMs: Long,
        clipGainDb: Double,
        fadeInMs: Long,
        fadeOutMs: Long,
        pauseTag: String
    ) {
        viewModelScope.launch {
            WaveformExtractor.invalidateCache()
            repository.updateSegmentClipDsp(
                userId = currentUserId,
                projectId = projectId,
                segmentId = segmentId,
                trimStartMs = trimStartMs,
                trimEndMs = trimEndMs,
                clipGainDb = clipGainDb,
                fadeInMs = fadeInMs,
                fadeOutMs = fadeOutMs,
                pauseTag = pauseTag
            ).onSuccess {
                postMessage("Clip trim, gain & fade saved. Tap Re-Stitch Mix to hear in master.")
            }.onFailure {
                postMessage(friendlyFirestoreMessage(it), isError = true)
            }
        }
    }

    fun updateProjectMastering(
        projectId: String,
        eqPreset: EqPreset,
        eqLowGainDb: Double,
        eqMidGainDb: Double,
        eqHighGainDb: Double,
        compressorEnabled: Boolean,
        compressorThresholdDb: Double,
        compressorRatio: Double,
        compressorMakeupDb: Double,
        loudnessNormEnabled: Boolean,
        targetLufs: Double,
        segmentCrossfadeMs: Long,
        sampleRate: Long,
        exportFormat: ExportFormat
    ) {
        viewModelScope.launch {
            repository.updateProjectMastering(
                userId = currentUserId,
                projectId = projectId,
                eqPreset = eqPreset,
                eqLowGainDb = eqLowGainDb,
                eqMidGainDb = eqMidGainDb,
                eqHighGainDb = eqHighGainDb,
                compressorEnabled = compressorEnabled,
                compressorThresholdDb = compressorThresholdDb,
                compressorRatio = compressorRatio,
                compressorMakeupDb = compressorMakeupDb,
                loudnessNormEnabled = loudnessNormEnabled,
                targetLufs = targetLufs,
                segmentCrossfadeMs = segmentCrossfadeMs,
                sampleRate = sampleRate,
                exportFormat = exportFormat
            ).onSuccess {
                postMessage("Mastering rack settings saved (${eqPreset.label} • ${exportFormat.name}).")
            }.onFailure {
                postMessage(friendlyFirestoreMessage(it), isError = true)
            }
        }
    }

    /**
     * Re-stitches & masters the entire multitrack project immediately from cached segment WAVs.
     * Zero TTS API calls and zero credits spent!
     */
    fun restitchMultitrackMix(
        project: Project,
        scenes: List<Scene>,
        segments: List<DialogueSegment>,
        overrideFormat: ExportFormat? = null,
        autoPlay: Boolean = true
    ) {
        if (_isProductionRunning.value) {
            postMessage("Wait for the active audio job to finish before re-stitching.")
            return
        }
        val sorted = segments.sortedBy { it.orderIndex }
        val readyInputs = sorted.mapNotNull { seg ->
            val path = seg.localAudioPath?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val f = File(path)
            if (!f.exists()) return@mapNotNull null
            val trackCtrl = _trackControls.value[seg.characterId] ?: EditorTrackControl()
            val anySolo = _trackControls.value.values.any { it.solo }
            SegmentMixInput(
                wavFile = f,
                pauseTag = seg.pauseTag,
                sceneOrder = seg.sceneOrder.toInt(),
                characterId = seg.characterId,
                trimStartMs = seg.trimStartMs,
                trimEndMs = seg.trimEndMs,
                clipGainDb = seg.clipGainDb,
                fadeInMs = seg.fadeInMs,
                fadeOutMs = seg.fadeOutMs,
                trackGain = trackCtrl.volume,
                isMuted = trackCtrl.muted || (anySolo && !trackCtrl.solo)
            )
        }
        if (readyInputs.isEmpty()) {
            postMessage("No cached audio clips ready to stitch yet. Generate segments first.", isError = true)
            return
        }
        val missingCount = sorted.size - readyInputs.size
        val targetFormat = overrideFormat ?: project.exportFormatEnum()

        activeProductionJob = viewModelScope.launch {
            _isProductionRunning.value = true
            _productionStatusText.value = if (targetFormat == ExportFormat.MP3) {
                "Stitching, EQ, LUFS & encoding MP3..."
            } else {
                "Re-stitching ${readyInputs.size} clips -> ${targetFormat.name}..."
            }
            try {
                val sceneSpecs = buildSceneSpecs(project, scenes)
                val masteringParams = buildMasteringParams(project)
                val anySolo = _trackControls.value.values.any { it.solo }
                val musicCtrl = _trackControls.value[TRACK_ID_MUSIC] ?: EditorTrackControl()
                val sfxCtrl = _trackControls.value[TRACK_ID_SFX] ?: EditorTrackControl()

                val masterRes = audioProcessor.masterProduction(
                    projectId = project.id,
                    segmentWavFiles = readyInputs.map { it.wavFile to it.pauseTag },
                    productionMode = project.productionModeEnum(),
                    musicTrackId = project.selectedMusicTrackId,
                    voiceVolume = project.voiceVolume,
                    musicVolume = project.musicVolume * musicCtrl.volume,
                    duckingEnabled = project.duckingEnabled,
                    sampleRateHz = project.masterSampleRate.toInt(),
                    exportFormat = targetFormat,
                    segmentInputs = readyInputs,
                    sceneSpecs = sceneSpecs,
                    sfxVolume = project.sfxVolume * sfxCtrl.volume,
                    duckingDepth = project.duckingDepth,
                    fadeInMs = project.fadeInMs,
                    fadeOutMs = project.fadeOutMs,
                    crossfadeMs = project.crossfadeMs,
                    sceneTransitionStyle = project.sceneTransitionEnum(),
                    autoMusicByScene = project.autoMusicByScene,
                    masteringParams = masteringParams,
                    musicMuted = musicCtrl.muted || (anySolo && !musicCtrl.solo),
                    sfxMuted = sfxCtrl.muted || (anySolo && !sfxCtrl.solo)
                )

                val mastered = masterRes.getOrThrow()
                _lastTelemetry.value = mastered.telemetry
                repository.updateProjectStatus(
                    currentUserId, project.id, JobStatus.COMPLETED,
                    totalDurationMs = mastered.durationMs,
                    lastExportPath = mastered.masterFile.absolutePath,
                    lastVoiceStemPath = mastered.voiceStemFile.absolutePath,
                    lastMusicStemPath = mastered.musicStemFile?.absolutePath,
                    lastSfxStemPath = mastered.sfxStemFile?.absolutePath,
                    lastMasterLufs = mastered.telemetry.integratedLufs,
                    lastMasterPeakDb = mastered.telemetry.truePeakDbtp
                )
                repository.saveExportRecord(
                    currentUserId, project.id, project.title, mastered.format,
                    mastered.sampleRateHz, mastered.durationMs, mastered.fileSizeBytes,
                    project.productionModeEnum(), mastered.masterFile.absolutePath
                )
                if (autoPlay) {
                    player.playFile(mastered.masterFile.absolutePath, "${project.title} (${mastered.format.name})")
                }
                val lufsStr = "%.1f LUFS".format(mastered.telemetry.integratedLufs)
                val peakStr = "%.1f dBTP".format(mastered.telemetry.truePeakDbtp)
                val partialNote = if (missingCount > 0) " • $missingCount pending skipped" else ""
                postMessage("Stitched ${readyInputs.size} clips • ${mastered.format.name} • $lufsStr • Peak $peakStr$partialNote")
            } catch (e: Exception) {
                Log.e(TAG, "Re-stitch failed", e)
                postMessage(e.localizedMessage ?: "Audio stitch failed.", isError = true)
            } finally {
                _isProductionRunning.value = false
                _productionStatusText.value = ""
                activeProductionJob = null
            }
        }
    }

    private fun buildSceneSpecs(project: Project, scenes: List<Scene>): List<SceneMixSpec> =
        scenes.sortedBy { it.orderIndex }.map { sc ->
            val resolvedTrack = sc.musicTrackId?.takeIf { it.isNotBlank() }
                ?: if (project.autoMusicByScene) musicProvider.recommendTrackForScene(sc).id else project.selectedMusicTrackId
            val resolvedSfx = sc.sfxCueId?.takeIf { it.isNotBlank() }
                ?: sfxProvider.recommendSfxForScene(sc)?.id
            SceneMixSpec(
                orderIndex = sc.orderIndex.toInt(),
                musicTrackId = resolvedTrack,
                sfxCueId = resolvedSfx,
                sfxVolumeMultiplier = sc.sfxVolumeOverride ?: 1.0
            )
        }

    private fun buildMasteringParams(project: Project): MasteringParams = MasteringParams(
        eqLowGainDb = project.eqLowGainDb,
        eqMidGainDb = project.eqMidGainDb,
        eqHighGainDb = project.eqHighGainDb,
        compressorEnabled = project.compressorEnabled,
        compressorThresholdDb = project.compressorThresholdDb,
        compressorRatio = project.compressorRatio,
        compressorMakeupDb = project.compressorMakeupDb,
        loudnessNormEnabled = project.loudnessNormEnabled,
        targetLufs = project.targetLufs,
        segmentCrossfadeMs = project.segmentCrossfadeMs
    )

    fun updateMixingSettings(projectId: String, settings: SoundMixSettings) {
        viewModelScope.launch {
            repository.updateProjectMixing(
                userId = currentUserId,
                projectId = projectId,
                productionMode = settings.productionMode,
                musicTrackId = settings.selectedMusicTrackId,
                voiceVolume = settings.voiceVolume,
                musicVolume = settings.musicVolume,
                duckingEnabled = settings.duckingEnabled,
                sampleRate = settings.sampleRate,
                exportFormat = settings.exportFormat,
                sfxVolume = settings.sfxVolume,
                duckingDepth = settings.duckingDepth,
                fadeInMs = settings.fadeInMs,
                fadeOutMs = settings.fadeOutMs,
                crossfadeMs = settings.crossfadeMs,
                sceneTransitionStyle = settings.sceneTransitionStyle,
                autoMusicByScene = settings.autoMusicByScene
            )
                .onSuccess { postMessage("Mix & sound design settings saved.") }
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    fun updateSceneSoundDesign(projectId: String, sceneId: String, musicTrackId: String?, sfxCueId: String?) {
        viewModelScope.launch {
            repository.updateSceneSoundDesign(currentUserId, projectId, sceneId, musicTrackId, sfxCueId)
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    fun autoAssignSceneSoundDesign(projectId: String, scenes: List<Scene>) {
        if (scenes.isEmpty()) return
        viewModelScope.launch {
            val assignments = scenes.map { sc ->
                val trackId = musicProvider.recommendTrackForScene(sc).id
                val cueId = sfxProvider.recommendSfxForScene(sc)?.id.orEmpty()
                Triple(sc.id, trackId, cueId)
            }
            repository.batchUpdateSceneSoundDesign(currentUserId, projectId, assignments)
                .onSuccess {
                    val sfxCount = assignments.count { it.third.isNotBlank() }
                    postMessage("Auto-scored ${scenes.size} scene(s) with matching music and $sfxCount SFX bed(s).")
                }
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    fun previewVoice(
        voice: VoiceInfo,
        sampleText: String,
        languageCode: String,
        speechRate: Double = 1.0,
        pitchShift: Double = 0.0,
        emotion: String = "Warm",
        direction: String = "Clear studio preview reading",
        speakingStyle: String = "",
        speakerName: String = voice.displayName,
        useLiteModel: Boolean = false
    ) {
        viewModelScope.launch {
            _isGeneratingVoicePreview.value = voice.id
            val cfg = appConfig.value
            val modelId = if (useLiteModel) cfg.secondaryTtsModel else cfg.primaryTtsModel
            val pronRules = (pronunciationEntries.value as? UiState.Success)?.data.orEmpty()
            val res = ttsEngine.synthesizeSegment(
                TtsSynthesisRequest(
                    text = sampleText,
                    voiceId = voice.id,
                    languageCode = languageCode,
                    emotion = emotion.ifBlank { "Natural" },
                    direction = direction.ifBlank { "Clear studio preview reading" },
                    pauseTag = "[pause:200ms]",
                    speechRate = speechRate,
                    pitchShift = pitchShift,
                    sampleRateHz = 24000,
                    modelId = modelId,
                    providerMode = ttsProviderMode.value,
                    pronunciationRules = pronRules,
                    speakingStyle = speakingStyle,
                    speakerName = speakerName
                )
            )
            _isGeneratingVoicePreview.value = null
            res.onSuccess {
                player.playFile(it.wavFile.absolutePath, "Preview • ${voice.displayName} (${it.engineUsed})")
            }.onFailure { err ->
                postMessage(err.localizedMessage ?: "Voice preview failed.", isError = true)
            }
        }
    }

    fun previewMusicTrack(track: MusicTrack) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val previewDir = File(app.cacheDir, "music_previews").apply { mkdirs() }
                val file = File(previewDir, "${track.id}_v2.wav")
                if (!file.exists()) {
                    val pcm = musicProvider.renderLoopPcmStereo(track.id, 6_000L, 48_000)
                    file.writeBytes(audioProcessor.buildWavBytes(pcm, 48_000, 2))
                }
                withContext(Dispatchers.Main) {
                    player.playFile(file.absolutePath, "Music • ${track.title}")
                }
            } catch (e: Exception) {
                postMessage(e.localizedMessage ?: "Music preview failed.", isError = true)
            }
        }
    }

    fun previewSfxCue(cue: SfxCue) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val previewDir = File(app.cacheDir, "sfx_previews").apply { mkdirs() }
                val file = File(previewDir, "${cue.id}.wav")
                if (!file.exists()) {
                    val pcm = sfxProvider.renderCuePcmStereo(cue.id, cue.defaultDurationMs, 48_000)
                    file.writeBytes(audioProcessor.buildWavBytes(pcm, 48_000, 2))
                }
                withContext(Dispatchers.Main) {
                    player.playFile(file.absolutePath, "SFX • ${cue.title}")
                }
            } catch (e: Exception) {
                postMessage(e.localizedMessage ?: "SFX preview failed.", isError = true)
            }
        }
    }

    fun previewTransition(style: SceneTransitionStyle) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val pcm = sfxProvider.renderTransitionSfxStereo(style, 48_000)
                if (pcm.isEmpty()) return@launch
                val previewDir = File(app.cacheDir, "sfx_previews").apply { mkdirs() }
                val file = File(previewDir, "trans_${style.name.lowercase()}.wav")
                if (!file.exists()) {
                    file.writeBytes(audioProcessor.buildWavBytes(pcm, 48_000, 2))
                }
                withContext(Dispatchers.Main) {
                    player.playFile(file.absolutePath, "Transition • ${style.label}")
                }
            } catch (e: Exception) {
                postMessage(e.localizedMessage ?: "Transition preview failed.", isError = true)
            }
        }
    }

    fun addPronunciation(term: String, phoneticHint: String, language: AudioLanguage, notes: String) {
        if (term.isBlank() || phoneticHint.isBlank()) {
            postMessage("Enter both the original word and pronunciation hint.", isError = true)
            return
        }
        viewModelScope.launch {
            repository.addPronunciationEntry(currentUserId, term, phoneticHint, language, notes)
                .onSuccess { postMessage("Pronunciation rule saved.") }
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    fun deletePronunciation(entryId: String) {
        viewModelScope.launch {
            repository.deletePronunciationEntry(currentUserId, entryId)
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(currentUserId, projectId)
                .onSuccess {
                    if (_selectedProjectId.value == projectId) _selectedProjectId.value = null
                    postMessage("Project removed.")
                }
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    fun deleteExport(record: ExportRecord) {
        viewModelScope.launch {
            File(record.localFilePath).delete()
            repository.deleteExportRecord(currentUserId, record.id)
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    fun saveAdminConfig(updated: AppConfig) {
        viewModelScope.launch {
            repository.updateAppConfig(updated)
                .onSuccess { postMessage("Backend model & pricing configuration saved.") }
                .onFailure { postMessage(friendlyFirestoreMessage(it), isError = true) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeProductionJob?.cancel()
        player.stop()
    }
}
