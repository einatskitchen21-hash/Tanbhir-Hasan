package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firebase.signOut
import com.example.localization.BanglaStrings
import com.example.localization.EnglishStrings
import com.example.localization.LocalStudioStrings
import com.example.model.ProjectMode
import com.example.model.UiLanguage
import com.example.ui.components.StudioBannerToast
import com.example.ui.components.StudioMiniPlayerBar
import com.example.ui.screens.CreateProjectScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ProjectsAndDownloadsScreen
import com.example.ui.screens.SettingsAndAdminScreen
import com.example.ui.screens.StudioWorkspaceScreen
import com.example.ui.screens.VoiceLibraryScreen
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextMuted
import com.example.viewmodel.StudioViewModel
import com.example.viewmodel.UiState

enum class StudioDestination(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    CREATE("create", Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
    VOICES("voices", Icons.Filled.RecordVoiceOver, Icons.Outlined.RecordVoiceOver),
    LIBRARY("library", Icons.Filled.Folder, Icons.Outlined.FolderOpen),
    SETTINGS("settings", Icons.Filled.Settings, Icons.Outlined.Settings),
}

@Composable
fun MainApp(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiLanguage by viewModel.uiLanguage.collectAsStateWithLifecycle()
    val strings = if (uiLanguage == UiLanguage.BN) BanglaStrings else EnglishStrings

    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val ttsMode by viewModel.ttsProviderMode.collectAsStateWithLifecycle()
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val projectsState by viewModel.projects.collectAsStateWithLifecycle()
    val jobsState by viewModel.jobs.collectAsStateWithLifecycle()
    val exportsState by viewModel.exports.collectAsStateWithLifecycle()
    val pronunciationState by viewModel.pronunciationEntries.collectAsStateWithLifecycle()
    val usageState by viewModel.usageRecords.collectAsStateWithLifecycle()
    val selectedProjectId by viewModel.selectedProjectId.collectAsStateWithLifecycle()
    val scenesState by viewModel.selectedScenes.collectAsStateWithLifecycle()
    val charactersState by viewModel.selectedCharacters.collectAsStateWithLifecycle()
    val segmentsState by viewModel.selectedSegments.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzing.collectAsStateWithLifecycle()
    val analysisStream by viewModel.analysisStreamPreview.collectAsStateWithLifecycle()
    val isExtractingDoc by viewModel.isExtractingDoc.collectAsStateWithLifecycle()
    val previewingVoiceId by viewModel.isGeneratingVoicePreview.collectAsStateWithLifecycle()
    val busySegmentId by viewModel.busySegmentId.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isProductionRunning by viewModel.isProductionRunning.collectAsStateWithLifecycle()
    val productionStatusText by viewModel.productionStatusText.collectAsStateWithLifecycle()
    val trackControls by viewModel.trackControls.collectAsStateWithLifecycle()
    val lastTelemetry by viewModel.lastTelemetry.collectAsStateWithLifecycle()

    var currentDest by remember { mutableStateOf(StudioDestination.HOME) }
    var createInitialMode by remember { mutableStateOf(ProjectMode.PODCAST) }

    val projectsList = (projectsState as? UiState.Success)?.data.orEmpty()
    val activeProject = remember(selectedProjectId, projectsList) {
        selectedProjectId?.let { id -> projectsList.firstOrNull { it.id == id } }
    }

    fun destLabel(dest: StudioDestination): String = when (dest) {
        StudioDestination.HOME -> strings.navHome
        StudioDestination.CREATE -> strings.navCreate
        StudioDestination.VOICES -> strings.navVoices
        StudioDestination.LIBRARY -> strings.navLibrary
        StudioDestination.SETTINGS -> strings.navSettings
    }

    CompositionLocalProvider(LocalStudioStrings provides strings) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = StudioBackground,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useRail) {
                        Column {
                            StudioMiniPlayerBar(
                                playbackState = playbackState,
                                onTogglePlay = { viewModel.player.togglePlayPause() },
                                onStop = {
                                    viewModel.player.stop()
                                    viewModel.player.clearError()
                                }
                            )
                            NavigationBar(containerColor = StudioSurface) {
                                StudioDestination.entries.forEach { dest ->
                                    val selected = activeProject == null && currentDest == dest
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            viewModel.selectProject(null)
                                            currentDest = dest
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = destLabel(dest)
                                            )
                                        },
                                        label = { Text(destLabel(dest), maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ElectricCyan,
                                            selectedTextColor = ElectricCyan,
                                            indicatorColor = CyanContainer,
                                            unselectedIconColor = TextMuted,
                                            unselectedTextColor = TextMuted
                                        ),
                                        modifier = Modifier.testTag("nav_${dest.route}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = StudioSurface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            StudioDestination.entries.forEach { dest ->
                                val selected = activeProject == null && currentDest == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        viewModel.selectProject(null)
                                        currentDest = dest
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = destLabel(dest)
                                        )
                                    },
                                    label = { Text(destLabel(dest), maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = ElectricCyan,
                                        selectedTextColor = ElectricCyan,
                                        indicatorColor = CyanContainer,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    ),
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            bannerMessage?.let { msg ->
                                StudioBannerToast(
                                    text = msg.text,
                                    isError = msg.isError,
                                    onDismiss = { viewModel.clearBanner() }
                                )
                            }

                            if (activeProject != null) {
                                StudioWorkspaceScreen(
                                    project = activeProject,
                                    scenesState = scenesState,
                                    charactersState = charactersState,
                                    segmentsState = segmentsState,
                                    musicTracks = viewModel.musicTracks,
                                    sfxCues = viewModel.sfxCues,
                                    playbackState = playbackState,
                                    trackControls = trackControls,
                                    lastTelemetry = lastTelemetry,
                                    ttsMode = ttsMode,
                                    isProductionRunning = isProductionRunning,
                                    productionStatusText = productionStatusText,
                                    busySegmentId = busySegmentId,
                                    previewingVoiceId = previewingVoiceId,
                                    onBack = { viewModel.selectProject(null) },
                                    onChangeTtsMode = { viewModel.setTtsProviderMode(it) },
                                    onRunProduction = { useLite ->
                                        val chars = (charactersState as? UiState.Success)?.data.orEmpty()
                                        val segs = (segmentsState as? UiState.Success)?.data.orEmpty()
                                        viewModel.runFullProductionJob(activeProject, chars, segs, useLite)
                                    },
                                    onCancelJob = { viewModel.cancelActiveJob() },
                                    onPlayAudio = { path, label -> viewModel.player.playFile(path, label) },
                                    onPlayFileAt = { path, label, startMs -> viewModel.player.playFile(path, label, startMs) },
                                    onTogglePlayPause = { viewModel.player.togglePlayPause() },
                                    onStopAudio = { viewModel.player.stop() },
                                    onSeekTo = { ms -> viewModel.player.seekTo(ms) },
                                    onSeekBy = { delta -> viewModel.player.seekBy(delta) },
                                    onSetSpeed = { spd -> viewModel.player.setPlaybackSpeed(spd) },
                                    onToggleLoop = { viewModel.player.toggleLooping() },
                                    onToggleTrackMute = { id -> viewModel.toggleTrackMute(id) },
                                    onToggleTrackSolo = { id -> viewModel.toggleTrackSolo(id) },
                                    onSetTrackVolume = { id, vol -> viewModel.setTrackVolume(id, vol) },
                                    onRegenerateSegment = { seg, ch -> viewModel.regenerateSingleSegment(activeProject, seg, ch) },
                                    onUpdateSegmentText = { segId, text, emotion, dir, pause, ch, segType ->
                                        viewModel.updateSegmentContent(activeProject.id, segId, text, emotion, dir, pause, ch, segType)
                                    },
                                    onSaveClipDsp = { segId, trimS, trimE, gainDb, fIn, fOut, pause ->
                                        viewModel.updateSegmentClipDsp(activeProject.id, segId, trimS, trimE, gainDb, fIn, fOut, pause)
                                    },
                                    onSaveMastering = { form ->
                                        viewModel.updateProjectMastering(
                                            projectId = activeProject.id,
                                            eqPreset = form.eqPreset,
                                            eqLowGainDb = form.eqLowGainDb,
                                            eqMidGainDb = form.eqMidGainDb,
                                            eqHighGainDb = form.eqHighGainDb,
                                            compressorEnabled = form.compressorEnabled,
                                            compressorThresholdDb = form.compressorThresholdDb,
                                            compressorRatio = form.compressorRatio,
                                            compressorMakeupDb = form.compressorMakeupDb,
                                            loudnessNormEnabled = form.loudnessNormEnabled,
                                            targetLufs = form.targetLufs,
                                            segmentCrossfadeMs = form.segmentCrossfadeMs,
                                            sampleRate = form.sampleRate,
                                            exportFormat = form.exportFormat
                                        )
                                    },
                                    onRestitchMix = { overrideFmt ->
                                        val scenes = (scenesState as? UiState.Success)?.data.orEmpty()
                                        val segs = (segmentsState as? UiState.Success)?.data.orEmpty()
                                        viewModel.restitchMultitrackMix(activeProject, scenes, segs, overrideFormat = overrideFmt)
                                    },
                                    onReplaceCharacterVoice = { ch, voice, rate, pitch, emotionProfile, speakingStyle, regenNow ->
                                        val segs = (segmentsState as? UiState.Success)?.data.orEmpty()
                                        viewModel.replaceCharacterVoice(
                                            project = activeProject,
                                            character = ch,
                                            newVoice = voice,
                                            speechRate = rate,
                                            pitchShift = pitch,
                                            emotionProfile = emotionProfile,
                                            speakingStyle = speakingStyle,
                                            allSegments = segs,
                                            regenerateImmediately = regenNow
                                        )
                                    },
                                    onUpdateCharacterProfile = { original, updated ->
                                        val segs = (segmentsState as? UiState.Success)?.data.orEmpty()
                                        viewModel.updateCharacterProfile(activeProject.id, original, updated, segs)
                                    },
                                    onAutoAssignDistinctVoices = {
                                        val chars = (charactersState as? UiState.Success)?.data.orEmpty()
                                        val segs = (segmentsState as? UiState.Success)?.data.orEmpty()
                                        viewModel.autoAssignDistinctVoices(activeProject.id, chars, segs)
                                    },
                                    onPreviewVoice = { voice, sample, lang, rate, pitch, emotion, direction, style, speakerName ->
                                        viewModel.previewVoice(
                                            voice = voice,
                                            sampleText = sample,
                                            languageCode = lang,
                                            speechRate = rate,
                                            pitchShift = pitch,
                                            emotion = emotion,
                                            direction = direction,
                                            speakingStyle = style,
                                            speakerName = speakerName
                                        )
                                    },
                                    onPreviewMusic = { track -> viewModel.previewMusicTrack(track) },
                                    onPreviewSfx = { cue -> viewModel.previewSfxCue(cue) },
                                    onPreviewTransition = { style -> viewModel.previewTransition(style) },
                                    onAutoAssignSceneSoundDesign = {
                                        val scenes = (scenesState as? UiState.Success)?.data.orEmpty()
                                        viewModel.autoAssignSceneSoundDesign(activeProject.id, scenes)
                                    },
                                    onUpdateSceneSoundDesign = { sceneId, trackId, cueId ->
                                        viewModel.updateSceneSoundDesign(activeProject.id, sceneId, trackId, cueId)
                                    },
                                    onSaveMixing = { settings ->
                                        viewModel.updateMixingSettings(activeProject.id, settings)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                when (currentDest) {
                                    StudioDestination.HOME -> HomeDashboardScreen(
                                        userProfileState = profileState,
                                        projectsState = projectsState,
                                        jobsState = jobsState,
                                        exportsState = exportsState,
                                        uiLanguage = uiLanguage,
                                        isProductionRunning = isProductionRunning,
                                        productionStatusText = productionStatusText,
                                        isUnlimitedCredits = viewModel.isOwnerAdmin,
                                        onToggleLanguage = {
                                            viewModel.setUiLanguage(if (uiLanguage == UiLanguage.EN) UiLanguage.BN else UiLanguage.EN)
                                        },
                                        onQuickCreate = { mode ->
                                            createInitialMode = mode
                                            currentDest = StudioDestination.CREATE
                                        },
                                        onOpenProject = { proj -> viewModel.selectProject(proj.id) },
                                        onCancelJob = { viewModel.cancelActiveJob() },
                                        modifier = Modifier.weight(1f)
                                    )
                                    StudioDestination.CREATE -> CreateProjectScreen(
                                        initialMode = createInitialMode,
                                        appConfig = appConfig,
                                        isAnalyzing = isAnalyzing,
                                        analysisStreamPreview = analysisStream,
                                        isExtractingDoc = isExtractingDoc,
                                        isUnlimitedCredits = viewModel.isOwnerAdmin,
                                        onDetectLanguage = { viewModel.detectLanguage(it) },
                                        onExtractDocument = { uri, cb -> viewModel.extractDocument(uri, cb) },
                                        onAnalyzeAndCreate = { title, mode, lang, prodMode, srcType, text ->
                                            viewModel.createAndAnalyzeProject(title, mode, lang, prodMode, srcType, text) { newProjectId ->
                                                viewModel.selectProject(newProjectId)
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    StudioDestination.VOICES -> VoiceLibraryScreen(
                                        appConfig = appConfig,
                                        ttsMode = ttsMode,
                                        previewingVoiceId = previewingVoiceId,
                                        onChangeTtsMode = { viewModel.setTtsProviderMode(it) },
                                        onPreviewVoice = { voice, sample, lang, rate, pitch, emotion, direction, useLite ->
                                            viewModel.previewVoice(
                                                voice = voice,
                                                sampleText = sample,
                                                languageCode = lang,
                                                speechRate = rate,
                                                pitchShift = pitch,
                                                emotion = emotion,
                                                direction = direction,
                                                useLiteModel = useLite
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    StudioDestination.LIBRARY -> ProjectsAndDownloadsScreen(
                                        projectsState = projectsState,
                                        exportsState = exportsState,
                                        onOpenProject = { proj -> viewModel.selectProject(proj.id) },
                                        onDeleteProject = { id -> viewModel.deleteProject(id) },
                                        onPlayExport = { exp -> viewModel.player.playFile(exp.localFilePath, exp.projectTitle) },
                                        onDeleteExport = { exp -> viewModel.deleteExport(exp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    StudioDestination.SETTINGS -> SettingsAndAdminScreen(
                                        profileState = profileState,
                                        pronunciationState = pronunciationState,
                                        usageState = usageState,
                                        uiLanguage = uiLanguage,
                                        appConfig = appConfig,
                                        isAdmin = viewModel.isOwnerAdmin,
                                        onSetUiLanguage = { viewModel.setUiLanguage(it) },
                                        onAddPronunciation = { term, hint, lang, notes ->
                                            viewModel.addPronunciation(term, hint, lang, notes)
                                        },
                                        onDeletePronunciation = { id -> viewModel.deletePronunciation(id) },
                                        onSaveAdminConfig = { updated -> viewModel.saveAdminConfig(updated) },
                                        onSignOut = {
                                            viewModel.player.stop()
                                            signOut(credentialManager, scope)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (useRail) {
                                StudioMiniPlayerBar(
                                    playbackState = playbackState,
                                    onTogglePlay = { viewModel.player.togglePlayPause() },
                                    onStop = {
                                        viewModel.player.stop()
                                        viewModel.player.clearError()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
