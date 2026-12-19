package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.TtsProviderMode
import com.example.ai.VoiceCatalog
import com.example.audio.MasteringTelemetry
import com.example.audio.PlaybackState
import com.example.localization.LocalStudioStrings
import com.example.model.Character
import com.example.model.DialogueSegment
import com.example.model.ExportFormat
import com.example.model.MusicTrack
import com.example.model.ProductionMode
import com.example.model.Project
import com.example.model.Scene
import com.example.model.SceneTransitionStyle
import com.example.model.SegmentStatus
import com.example.model.SfxCue
import com.example.model.VoiceInfo
import com.example.ui.components.StudioStatusBadge
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.MasteringAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioIndigo
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.bodyFontForText
import com.example.viewmodel.EditorTrackControl
import com.example.viewmodel.UiState
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioWorkspaceScreen(
    project: Project,
    scenesState: UiState<List<Scene>>,
    charactersState: UiState<List<Character>>,
    segmentsState: UiState<List<DialogueSegment>>,
    musicTracks: List<MusicTrack>,
    sfxCues: List<SfxCue>,
    playbackState: PlaybackState,
    trackControls: Map<String, EditorTrackControl>,
    lastTelemetry: MasteringTelemetry?,
    ttsMode: TtsProviderMode,
    isProductionRunning: Boolean,
    productionStatusText: String,
    busySegmentId: String?,
    previewingVoiceId: String?,
    onBack: () -> Unit,
    onChangeTtsMode: (TtsProviderMode) -> Unit,
    onRunProduction: (useLite: Boolean) -> Unit,
    onCancelJob: () -> Unit,
    onPlayAudio: (path: String, label: String) -> Unit,
    onPlayFileAt: (path: String, label: String, startMs: Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStopAudio: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleLoop: () -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackSolo: (String) -> Unit,
    onSetTrackVolume: (String, Double) -> Unit,
    onRegenerateSegment: (DialogueSegment, Character?) -> Unit,
    onUpdateSegmentText: (segId: String, text: String, emotion: String, direction: String, pauseTag: String, character: Character?, segmentType: String?) -> Unit,
    onSaveClipDsp: (segId: String, trimStartMs: Long, trimEndMs: Long, clipGainDb: Double, fadeInMs: Long, fadeOutMs: Long, pauseTag: String) -> Unit,
    onSaveMastering: (MasteringFormState) -> Unit,
    onRestitchMix: (overrideFormat: ExportFormat?) -> Unit,
    onReplaceCharacterVoice: (
        character: Character,
        voice: VoiceInfo,
        speechRate: Double,
        pitchShift: Double,
        emotionProfile: String,
        speakingStyle: String,
        regenerateImmediately: Boolean
    ) -> Unit,
    onUpdateCharacterProfile: (original: Character, updated: Character) -> Unit,
    onAutoAssignDistinctVoices: () -> Unit,
    onPreviewVoice: (
        voice: VoiceInfo,
        sampleText: String,
        languageCode: String,
        speechRate: Double,
        pitchShift: Double,
        emotion: String,
        direction: String,
        speakingStyle: String,
        speakerName: String
    ) -> Unit,
    onPreviewMusic: (MusicTrack) -> Unit,
    onPreviewSfx: (SfxCue) -> Unit,
    onPreviewTransition: (SceneTransitionStyle) -> Unit,
    onAutoAssignSceneSoundDesign: () -> Unit,
    onUpdateSceneSoundDesign: (sceneId: String, musicTrackId: String?, sfxCueId: String?) -> Unit,
    onSaveMixing: (SoundMixSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val strings = LocalStudioStrings.current

    var selectedTab by remember { mutableIntStateOf(0) }
    val scenes = (scenesState as? UiState.Success)?.data.orEmpty()
    val characters = (charactersState as? UiState.Success)?.data.orEmpty()
    val segments = (segmentsState as? UiState.Success)?.data.orEmpty()
    val charById = remember(characters) { characters.associateBy { it.id } }

    var editingCharacterForVoice by remember { mutableStateOf<Character?>(null) }
    var editingCharacterProfile by remember { mutableStateOf<Character?>(null) }
    var editingSegment by remember { mutableStateOf<DialogueSegment?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        // Top Header Bar
        Surface(color = StudioSurface, tonalElevation = 4.dp) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("workspace_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = project.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = bodyFontForText(project.title)),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${project.modeEnum().label} • ${project.language} • ${segments.size} lines • ${formatDurationMs(project.totalDurationMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    StudioStatusBadge(status = project.statusEnum())
                    Spacer(Modifier.width(8.dp))
                }

                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = StudioSurface,
                    contentColor = ElectricCyan
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Script", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_timeline")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Editor", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_editor")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Cast (${characters.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_characters")
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("Sound", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.testTag("tab_mastering")
                    )
                }
            }
        }

        // Live Job Progress Bar
        if (isProductionRunning) {
            Surface(color = CyanContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = ElectricCyan, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = productionStatusText.ifBlank { "Rendering studio master..." },
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCancelJob) {
                        Icon(Icons.Filled.Stop, contentDescription = null, tint = MasteringAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cancel", color = MasteringAmber)
                    }
                }
            }
        }

        // Main Tab Body
        when (selectedTab) {
            0 -> TimelineTab(
                project = project,
                scenes = scenes,
                segments = segments,
                charById = charById,
                ttsMode = ttsMode,
                isProductionRunning = isProductionRunning,
                busySegmentId = busySegmentId,
                onChangeTtsMode = onChangeTtsMode,
                onRunProduction = onRunProduction,
                onPlayAudio = onPlayAudio,
                onRegenerateSegment = { seg -> onRegenerateSegment(seg, charById[seg.characterId]) },
                onEditSegment = { editingSegment = it }
            )
            1 -> MultitrackEditorTab(
                project = project,
                scenes = scenes,
                characters = characters,
                segments = segments,
                musicTracks = musicTracks,
                sfxCues = sfxCues,
                playbackState = playbackState,
                trackControls = trackControls,
                lastTelemetry = lastTelemetry,
                isProductionRunning = isProductionRunning,
                busySegmentId = busySegmentId,
                onPlayFile = onPlayFileAt,
                onTogglePlayPause = onTogglePlayPause,
                onStop = onStopAudio,
                onSeekTo = onSeekTo,
                onSeekBy = onSeekBy,
                onSetSpeed = onSetSpeed,
                onToggleLoop = onToggleLoop,
                onToggleTrackMute = onToggleTrackMute,
                onToggleTrackSolo = onToggleTrackSolo,
                onSetTrackVolume = onSetTrackVolume,
                onRegenerateSegment = onRegenerateSegment,
                onEditSegment = { editingSegment = it },
                onSaveClipDsp = onSaveClipDsp,
                onSaveMastering = onSaveMastering,
                onRestitchMix = onRestitchMix
            )
            2 -> CharactersTab(
                characters = characters,
                segments = segments,
                previewingVoiceId = previewingVoiceId,
                onAutoAssignDistinctVoices = onAutoAssignDistinctVoices,
                onEditProfileClick = { editingCharacterProfile = it },
                onChangeVoiceClick = { editingCharacterForVoice = it },
                onPreviewCharacter = { ch ->
                    val firstSeg = segments.firstOrNull { it.characterId == ch.id }
                    val sampleLine = firstSeg?.text
                        ?: if (ch.language == "BN") "নমস্কার, আমি ${ch.name}।" else "Hello, I am ${ch.name} speaking in AudioVerse AI."
                    onPreviewVoice(
                        VoiceCatalog.byId(ch.voiceId),
                        sampleLine,
                        ch.language,
                        ch.speechRate,
                        ch.pitchShift,
                        ch.emotionProfile.ifBlank { "Natural" },
                        firstSeg?.direction ?: "Clear studio reading",
                        ch.speakingStyle,
                        ch.name
                    )
                }
            )
            3 -> SoundDesignStudioTab(
                project = project,
                scenes = scenes,
                musicTracks = musicTracks,
                sfxCues = sfxCues,
                isProductionRunning = isProductionRunning,
                onPreviewMusic = onPreviewMusic,
                onPreviewSfx = onPreviewSfx,
                onPreviewTransition = onPreviewTransition,
                onPlayAudio = onPlayAudio,
                onAutoAssignSceneSoundDesign = onAutoAssignSceneSoundDesign,
                onUpdateSceneSoundDesign = onUpdateSceneSoundDesign,
                onSaveMixing = onSaveMixing,
                onRunProduction = onRunProduction
            )
        }
    }

    // Modular Professional Voice Replacement Sheet (Preserves exact dialogue & other characters' cached audio!)
    val targetChar = editingCharacterForVoice
    if (targetChar != null) {
        VoiceReplacementSheet(
            character = targetChar,
            allSegments = segments,
            previewingVoiceId = previewingVoiceId,
            isBusy = isProductionRunning,
            onDismiss = { editingCharacterForVoice = null },
            onPreviewVoice = onPreviewVoice,
            onApply = { pickedVoice, rate, pitch, emotionProfile, speakingStyle, regenerateImmediately ->
                onReplaceCharacterVoice(
                    targetChar,
                    pickedVoice,
                    rate,
                    pitch,
                    emotionProfile,
                    speakingStyle,
                    regenerateImmediately
                )
                editingCharacterForVoice = null
            }
        )
    }

    // Editable Character Profile Sheet
    val profileChar = editingCharacterProfile
    if (profileChar != null) {
        CharacterProfileEditSheet(
            character = profileChar,
            onDismiss = { editingCharacterProfile = null },
            onSave = { updated ->
                onUpdateCharacterProfile(profileChar, updated)
                editingCharacterProfile = null
            }
        )
    }

    // Segment Edit Dialog (includes Dialogue Ownership & Narration/Dialogue classification)
    val editSeg = editingSegment
    if (editSeg != null) {
        var text by remember(editSeg) { mutableStateOf(editSeg.text) }
        var emotion by remember(editSeg) { mutableStateOf(editSeg.emotion) }
        var direction by remember(editSeg) { mutableStateOf(editSeg.direction) }
        var pauseTag by remember(editSeg) { mutableStateOf(editSeg.pauseTag) }
        var pickedChar by remember(editSeg) { mutableStateOf(charById[editSeg.characterId]) }
        var segType by remember(editSeg) { mutableStateOf(editSeg.segmentType.ifBlank { "DIALOGUE" }) }

        AlertDialog(
            onDismissRequest = { editingSegment = null },
            containerColor = StudioSurfaceElevated,
            title = { Text("Edit Line • ${pickedChar?.name ?: editSeg.characterName}", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (characters.isNotEmpty()) {
                        Text("Speaker Ownership", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            characters.forEach { ch ->
                                FilterChip(
                                    selected = pickedChar?.id == ch.id,
                                    onClick = {
                                        pickedChar = ch
                                        if (ch.isNarrator) segType = "NARRATION"
                                    },
                                    label = { Text(ch.name, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CyanContainer,
                                        selectedLabelColor = ElectricCyan
                                    )
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("DIALOGUE" to "Dialogue", "NARRATION" to "Narration").forEach { (code, label) ->
                            FilterChip(
                                selected = segType == code,
                                onClick = { segType = code },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = text, onValueChange = { text = it },
                        label = { Text("Exact Spoken Text") }, minLines = 2
                    )
                    OutlinedTextField(
                        value = emotion, onValueChange = { emotion = it },
                        label = { Text("Emotion Metadata") }, singleLine = true
                    )
                    OutlinedTextField(
                        value = direction, onValueChange = { direction = it },
                        label = { Text("Acting Direction (not spoken)") }, singleLine = true
                    )
                    OutlinedTextField(
                        value = pauseTag, onValueChange = { pauseTag = it },
                        label = { Text("Pause Tag (e.g. [pause:450ms])") }, singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSegmentText(editSeg.id, text, emotion, direction, pauseTag, pickedChar, segType)
                        editingSegment = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioVoid)
                ) { Text(strings.saveLabel) }
            },
            dismissButton = {
                TextButton(onClick = { editingSegment = null }) { Text(strings.cancelLabel) }
            }
        )
    }
}

@Composable
private fun TimelineTab(
    project: Project,
    scenes: List<Scene>,
    segments: List<DialogueSegment>,
    charById: Map<String, Character>,
    ttsMode: TtsProviderMode,
    isProductionRunning: Boolean,
    busySegmentId: String?,
    onChangeTtsMode: (TtsProviderMode) -> Unit,
    onRunProduction: (useLite: Boolean) -> Unit,
    onPlayAudio: (path: String, label: String) -> Unit,
    onRegenerateSegment: (DialogueSegment) -> Unit,
    onEditSegment: (DialogueSegment) -> Unit
) {
    val strings = LocalStudioStrings.current

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Synthesis Controls Card
        item {
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TtsProviderMode.entries.forEach { mode ->
                            FilterChip(
                                selected = ttsMode == mode,
                                onClick = { onChangeTtsMode(mode) },
                                label = { Text(mode.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = ElectricCyan
                                ),
                                modifier = Modifier.testTag("tts_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onRunProduction(false) },
                            enabled = !isProductionRunning && segments.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioVoid),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("synthesize_all_button")
                        ) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.synthesizeAll, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        if (!project.lastExportPath.isNullOrBlank() && File(project.lastExportPath).exists()) {
                            OutlinedButton(
                                onClick = { onPlayAudio(project.lastExportPath, "${project.title} (Master)") },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.cd_play_pause))
                                Spacer(Modifier.width(4.dp))
                                Text("Play")
                            }
                        }
                    }
                    val readyCount = segments.count { it.statusEnum() == SegmentStatus.READY }
                    val progress = if (segments.isNotEmpty()) readyCount.toFloat() / segments.size else 0f
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = SignalEmerald,
                        trackColor = StudioOutline
                    )
                    Text(
                        text = "$readyCount/${segments.size} segments cached • ${if (project.characterCount >= 3) "Turn-by-turn multi-speaker synthesis" else "Studio synthesis"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        // Scenes & Dialogue Segments
        scenes.forEach { scene ->
            item(key = "scene_${scene.id}") {
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "SCENE ${scene.orderIndex + 1} • ${scene.title}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = bodyFontForText(scene.title)),
                                color = MasteringAmber
                            )
                            Text(
                                text = "${scene.emotion} • Intensity ${scene.intensity}/10 • ${scene.setting} • Mood: ${scene.recommendedMusicMood}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            if (scene.directions.isNotBlank()) {
                                Text(
                                    text = "Direction: ${scene.directions}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = bodyFontForText(scene.directions)),
                                    color = ElectricCyan.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
            val sceneSegs = segments.filter { it.sceneOrder == scene.orderIndex }
            items(sceneSegs, key = { it.id }) { seg ->
                val ch = charById[seg.characterId]
                val hasAudio = !seg.localAudioPath.isNullOrBlank() && File(seg.localAudioPath).exists()
                val isReady = seg.statusEnum() == SegmentStatus.READY && hasAudio
                val isBusy = busySegmentId == seg.id

                Surface(
                    color = StudioSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        when {
                            seg.statusEnum() == SegmentStatus.ERROR -> AlertCoral.copy(alpha = 0.5f)
                            isReady -> SignalEmerald.copy(alpha = 0.3f)
                            else -> StudioOutline
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (seg.isNarration()) MasteringAmber.copy(alpha = 0.2f)
                                        else StudioIndigo.copy(alpha = 0.25f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = seg.characterName.take(1).uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (seg.isNarration()) MasteringAmber else ElectricCyan
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "${seg.characterName} • ${ch?.voiceName ?: seg.voiceId}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = bodyFontForText(seg.characterName)),
                                        color = TextPrimary
                                    )
                                    Surface(
                                        color = if (seg.isNarration()) MasteringAmber.copy(alpha = 0.16f) else CyanContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (seg.isNarration()) "NARRATION" else "DIALOGUE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (seg.isNarration()) MasteringAmber else ElectricCyan,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${seg.emotion} • ${seg.direction} • ${seg.pauseTag}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isReady) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Cached", tint = SignalEmerald, modifier = Modifier.size(16.dp))
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = seg.text,
                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = bodyFontForText(seg.text)),
                            color = TextPrimary
                        )

                        if (!seg.errorMessage.isNullOrBlank() && seg.statusEnum() == SegmentStatus.ERROR) {
                            Spacer(Modifier.height(6.dp))
                            Text(seg.errorMessage, style = MaterialTheme.typography.labelSmall, color = AlertCoral)
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${seg.language} • ${formatDurationMs(seg.durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Row {
                                IconButton(onClick = { onEditSegment(seg) }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit line", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                }
                                if (hasAudio) {
                                    val path = seg.localAudioPath
                                    if (!path.isNullOrBlank()) {
                                        IconButton(onClick = { onPlayAudio(path, "${seg.characterName} • Line ${seg.orderIndex + 1}") }) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.cd_play_pause), tint = ElectricCyan)
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { onRegenerateSegment(seg) },
                                    enabled = !isBusy && !isProductionRunning,
                                    modifier = Modifier.testTag("regen_segment_${seg.orderIndex}")
                                ) {
                                    if (isBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MasteringAmber)
                                    } else {
                                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.cd_regenerate), tint = MasteringAmber)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharactersTab(
    characters: List<Character>,
    segments: List<DialogueSegment>,
    previewingVoiceId: String?,
    onAutoAssignDistinctVoices: () -> Unit,
    onEditProfileClick: (Character) -> Unit,
    onChangeVoiceClick: (Character) -> Unit,
    onPreviewCharacter: (Character) -> Unit
) {
    val strings = LocalStudioStrings.current
    val voiceUsageCounts = remember(characters) { characters.groupingBy { it.voiceId.lowercase() }.eachCount() }
    val hasDuplicates = voiceUsageCounts.values.any { it > 1 }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (characters.size > 1) {
            item(key = "cast_header") {
                Surface(
                    color = if (hasDuplicates) MasteringAmber.copy(alpha = 0.12f) else StudioSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, if (hasDuplicates) MasteringAmber.copy(alpha = 0.5f) else StudioOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasDuplicates) "Shared Voice Detected" else "${characters.size} Distinct Voices Cast",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (hasDuplicates) MasteringAmber else SignalEmerald
                            )
                            Text(
                                text = if (hasDuplicates) "Auto-assign unique voices matched by age, gender & role."
                                else "Each character has an independent Gemini voice identity.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onAutoAssignDistinctVoices,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("auto_assign_distinct_voices")
                        ) {
                            Text("Auto-Cast", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        items(characters, key = { it.id }) { ch ->
            val lineCount = segments.count { it.characterId == ch.id }
            val readyCount = segments.count { it.characterId == ch.id && it.statusEnum() == SegmentStatus.READY }
            val isDuplicateVoice = (voiceUsageCounts[ch.voiceId.lowercase()] ?: 0) > 1
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, if (isDuplicateVoice) MasteringAmber.copy(alpha = 0.5f) else StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (ch.isNarrator) MasteringAmber.copy(alpha = 0.2f) else CyanContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.RecordVoiceOver,
                                contentDescription = null,
                                tint = if (ch.isNarrator) MasteringAmber else ElectricCyan
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ch.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = bodyFontForText(ch.name)),
                                color = TextPrimary
                            )
                            Text(
                                text = "${ch.role} • ${ch.presetCategory}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = bodyFontForText(ch.role)),
                                color = TextSecondary
                            )
                        }
                        IconButton(
                            onClick = { onEditProfileClick(ch) },
                            modifier = Modifier.testTag("edit_profile_${ch.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit character profile",
                                tint = ElectricCyan
                            )
                        }
                    }

                    // Detected Metadata Chips (Narrator, Age, Gender, Language)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (ch.isNarrator) {
                            Surface(color = MasteringAmber.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "Narrator",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MasteringAmber,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Surface(color = StudioSurfaceElevated, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                ch.ageCategory.replace('_', ' '),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(color = StudioSurfaceElevated, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                ch.genderHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(color = CyanContainer, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                ch.language,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (ch.personality.isNotBlank()) {
                        Text(
                            text = "Personality: ${ch.personality}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = bodyFontForText(ch.personality)),
                            color = TextSecondary
                        )
                    }
                    if (ch.speakingStyle.isNotBlank()) {
                        Text(
                            text = "Speaking Style: ${ch.speakingStyle}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = bodyFontForText(ch.speakingStyle)),
                            color = ElectricCyan.copy(alpha = 0.9f)
                        )
                    }
                    if (ch.emotionProfile.isNotBlank()) {
                        Text(
                            text = "Emotions: ${ch.emotionProfile}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    if (ch.description.isNotBlank()) {
                        Text(
                            text = ch.description,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = bodyFontForText(ch.description)),
                            color = TextMuted
                        )
                    }

                    Surface(color = StudioSurfaceElevated, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Voice Locked: ${ch.voiceName}${if (isDuplicateVoice) " (shared)" else ""}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isDuplicateVoice) MasteringAmber else ElectricCyan
                                )
                                Text(
                                    "${ch.voiceStyle} • Rate ${"%.2f".format(ch.speechRate)}x • Pitch ${"%+.1f".format(ch.pitchShift)} st",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Surface(
                                color = if (readyCount == lineCount && lineCount > 0) EmeraldContainer else CyanContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "$readyCount/$lineCount cached",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (readyCount == lineCount && lineCount > 0) SignalEmerald else ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onPreviewCharacter(ch) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            if (previewingVoiceId == ch.voiceId) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MasteringAmber)
                            } else {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.previewVoice)
                            }
                        }
                        Button(
                            onClick = { onChangeVoiceClick(ch) },
                            colors = ButtonDefaults.buttonColors(containerColor = MasteringAmber, contentColor = StudioVoid),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("change_voice_${ch.id}")
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = stringResource(R.string.cd_change_voice), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.changeVoice, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

