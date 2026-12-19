package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.LocalStudioStrings
import com.example.model.ExportFormat
import com.example.model.MusicTrack
import com.example.model.ProductionMode
import com.example.model.Project
import com.example.model.Scene
import com.example.model.SceneTransitionStyle
import com.example.model.SfxCue
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.MasteringAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.bodyFontForText
import java.io.File
import java.util.Locale

data class SoundMixSettings(
    val productionMode: ProductionMode,
    val selectedMusicTrackId: String?,
    val voiceVolume: Double,
    val musicVolume: Double,
    val sfxVolume: Double,
    val duckingEnabled: Boolean,
    val duckingDepth: Double,
    val fadeInMs: Long,
    val fadeOutMs: Long,
    val crossfadeMs: Long,
    val sceneTransitionStyle: SceneTransitionStyle,
    val autoMusicByScene: Boolean,
    val sampleRate: Long,
    val exportFormat: ExportFormat
)

@Composable
fun SoundDesignStudioTab(
    project: Project,
    scenes: List<Scene>,
    musicTracks: List<MusicTrack>,
    sfxCues: List<SfxCue>,
    isProductionRunning: Boolean,
    onPreviewMusic: (MusicTrack) -> Unit,
    onPreviewSfx: (SfxCue) -> Unit,
    onPreviewTransition: (SceneTransitionStyle) -> Unit,
    onPlayAudio: (path: String, label: String) -> Unit,
    onAutoAssignSceneSoundDesign: () -> Unit,
    onUpdateSceneSoundDesign: (sceneId: String, musicTrackId: String?, sfxCueId: String?) -> Unit,
    onSaveMixing: (SoundMixSettings) -> Unit,
    onRunProduction: (useLite: Boolean) -> Unit
) {
    val strings = LocalStudioStrings.current

    var prodMode by remember(project) { mutableStateOf(project.productionModeEnum()) }
    var selectedTrackId by remember(project) { mutableStateOf(project.selectedMusicTrackId ?: musicTracks.firstOrNull()?.id) }
    var voiceVol by remember(project) { mutableDoubleStateOf(project.voiceVolume) }
    var musicVol by remember(project) { mutableDoubleStateOf(project.musicVolume) }
    var sfxVol by remember(project) { mutableDoubleStateOf(project.sfxVolume) }
    var ducking by remember(project) { mutableStateOf(project.duckingEnabled) }
    var duckDepth by remember(project) { mutableDoubleStateOf(project.duckingDepth) }
    var fadeInMs by remember(project) { mutableLongStateOf(project.fadeInMs) }
    var fadeOutMs by remember(project) { mutableLongStateOf(project.fadeOutMs) }
    var crossfadeMs by remember(project) { mutableLongStateOf(project.crossfadeMs) }
    var transitionStyle by remember(project) { mutableStateOf(project.sceneTransitionEnum()) }
    var autoMusicByScene by remember(project) { mutableStateOf(project.autoMusicByScene) }
    var sampleRate by remember(project) { mutableLongStateOf(project.masterSampleRate) }
    var format by remember(project) { mutableStateOf(project.exportFormatEnum()) }

    fun currentSettings() = SoundMixSettings(
        productionMode = prodMode,
        selectedMusicTrackId = selectedTrackId,
        voiceVolume = voiceVol,
        musicVolume = musicVol,
        sfxVolume = sfxVol,
        duckingEnabled = ducking,
        duckingDepth = duckDepth,
        fadeInMs = fadeInMs,
        fadeOutMs = fadeOutMs,
        crossfadeMs = crossfadeMs,
        sceneTransitionStyle = transitionStyle,
        autoMusicByScene = autoMusicByScene,
        sampleRate = sampleRate,
        exportFormat = format
    )

    val voiceStemReady = !project.lastVoiceStemPath.isNullOrBlank() && File(project.lastVoiceStemPath).exists()
    val musicStemReady = !project.lastMusicStemPath.isNullOrBlank() && File(project.lastMusicStemPath).exists()
    val sfxStemReady = !project.lastSfxStemPath.isNullOrBlank() && File(project.lastSfxStemPath).exists()

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Production Mode & Auto-Score Card
        item {
            Surface(color = StudioSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Production Mode", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = if (prodMode == ProductionMode.CINEMATIC) {
                                    "3-stem mix: Voice + Background Music + Sound Effects"
                                } else {
                                    "Pure broadcast dialogue master (no music or SFX)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        if (prodMode == ProductionMode.CINEMATIC && scenes.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onAutoAssignSceneSoundDesign,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("auto_score_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = MasteringAmber)
                                Spacer(Modifier.width(6.dp))
                                Text("Auto-Score", style = MaterialTheme.typography.labelSmall, color = MasteringAmber)
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProductionMode.entries.forEach { pm ->
                            FilterChip(
                                selected = prodMode == pm,
                                onClick = { prodMode = pm },
                                label = { Text(if (pm == ProductionMode.VOICE_ONLY) strings.voiceOnlyMode else strings.cinematicMode) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanContainer, selectedLabelColor = ElectricCyan),
                                modifier = Modifier.testTag("prod_mode_${pm.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // 2. 3-Stem Mixer Console Card
        item {
            Surface(color = StudioSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("3-Stem Mixing Console", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }

                    StemTrackControl(
                        label = strings.voiceVolumeLabel,
                        icon = Icons.Filled.RecordVoiceOver,
                        accent = ElectricCyan,
                        value = voiceVol,
                        range = 0.2f..1.6f,
                        stemReady = voiceStemReady,
                        onValueChange = { voiceVol = it },
                        onPlayStem = {
                            project.lastVoiceStemPath?.let { path -> onPlayAudio(path, "${project.title} (Voice Stem)") }
                        },
                        sliderTag = "mixer_voice_slider",
                        stemTag = "play_voice_stem_button"
                    )

                    if (prodMode == ProductionMode.CINEMATIC) {
                        StemTrackControl(
                            label = strings.musicVolumeLabel,
                            icon = Icons.Filled.MusicNote,
                            accent = MasteringAmber,
                            value = musicVol,
                            range = 0.0f..1.0f,
                            stemReady = musicStemReady,
                            onValueChange = { musicVol = it },
                            onPlayStem = {
                                project.lastMusicStemPath?.let { path -> onPlayAudio(path, "${project.title} (Music Stem)") }
                            },
                            sliderTag = "mixer_music_slider",
                            stemTag = "play_music_stem_button"
                        )

                        StemTrackControl(
                            label = "Sound Effects Track",
                            icon = Icons.Filled.SurroundSound,
                            accent = SignalEmerald,
                            value = sfxVol,
                            range = 0.0f..1.2f,
                            stemReady = sfxStemReady,
                            onValueChange = { sfxVol = it },
                            onPlayStem = {
                                project.lastSfxStemPath?.let { path -> onPlayAudio(path, "${project.title} (SFX Stem)") }
                            },
                            sliderTag = "mixer_sfx_slider",
                            stemTag = "play_sfx_stem_button"
                        )
                    }
                }
            }
        }

        // 3. Fades, Crossfade, Ducking & Scene Transitions Card
        if (prodMode == ProductionMode.CINEMATIC) {
            item {
                Surface(color = StudioSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, StudioOutline)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Dynamics & Scene Transitions", style = MaterialTheme.typography.titleMedium, color = TextPrimary)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.duckingLabel, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("Dips music & lightly ducks SFX under dialogue", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            Switch(
                                checked = ducking,
                                onCheckedChange = { ducking = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = StudioVoid, checkedTrackColor = ElectricCyan),
                                modifier = Modifier.testTag("mixer_ducking_switch")
                            )
                        }
                        if (ducking) {
                            Text(
                                text = "Ducking Depth: ${(duckDepth * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                            Slider(
                                value = duckDepth.toFloat(),
                                onValueChange = { duckDepth = it.toDouble() },
                                valueRange = 0.2f..0.9f,
                                colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
                                modifier = Modifier.testTag("mixer_duck_depth_slider")
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Fade In: ${String.format(Locale.US, "%.1fs", fadeInMs / 1000.0)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                                Slider(
                                    value = fadeInMs.toFloat(),
                                    onValueChange = { fadeInMs = it.toLong() },
                                    valueRange = 0f..6000f,
                                    colors = SliderDefaults.colors(thumbColor = MasteringAmber, activeTrackColor = MasteringAmber),
                                    modifier = Modifier.testTag("mixer_fade_in_slider")
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Fade Out: ${String.format(Locale.US, "%.1fs", fadeOutMs / 1000.0)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                                Slider(
                                    value = fadeOutMs.toFloat(),
                                    onValueChange = { fadeOutMs = it.toLong() },
                                    valueRange = 0f..8000f,
                                    colors = SliderDefaults.colors(thumbColor = MasteringAmber, activeTrackColor = MasteringAmber),
                                    modifier = Modifier.testTag("mixer_fade_out_slider")
                                )
                            }
                        }

                        Text(
                            text = "Music Crossfade Between Scenes: ${String.format(Locale.US, "%.1fs", crossfadeMs / 1000.0)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Slider(
                            value = crossfadeMs.toFloat(),
                            onValueChange = { crossfadeMs = it.toLong() },
                            valueRange = 0f..4000f,
                            colors = SliderDefaults.colors(thumbColor = SignalEmerald, activeTrackColor = SignalEmerald),
                            modifier = Modifier.testTag("mixer_crossfade_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto Music by Scene", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text("Switches & crossfades score based on story context", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            Switch(
                                checked = autoMusicByScene,
                                onCheckedChange = { autoMusicByScene = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = StudioVoid, checkedTrackColor = SignalEmerald),
                                modifier = Modifier.testTag("auto_music_scene_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Scene Transition", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            if (transitionStyle != SceneTransitionStyle.NONE && transitionStyle != SceneTransitionStyle.SOFT_PAUSE) {
                                OutlinedButton(
                                    onClick = { onPreviewTransition(transitionStyle) },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("preview_transition_button")
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp), tint = MasteringAmber)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Preview", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SceneTransitionStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = transitionStyle == st,
                                    onClick = { transitionStyle = st },
                                    label = { Text(st.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanContainer, selectedLabelColor = ElectricCyan),
                                    modifier = Modifier.testTag("transition_${st.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // 4. Per-Scene Sound Design Timeline
            if (scenes.isNotEmpty()) {
                item {
                    Text("Per-Scene Sound Design (${scenes.size} scenes)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                items(scenes, key = { "sd_scene_${it.id}" }) { scene ->
                    val assignedTrack = musicTracks.firstOrNull { it.id == scene.musicTrackId }
                        ?: musicTracks.firstOrNull { it.id == selectedTrackId }
                        ?: musicTracks.first()
                    val assignedSfx = sfxCues.firstOrNull { it.id == scene.sfxCueId }

                    Surface(
                        color = StudioSurfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, StudioOutline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "SCENE ${scene.orderIndex + 1} • ${scene.title}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = bodyFontForText(scene.title)),
                                    color = MasteringAmber
                                )
                                Text(
                                    text = "${scene.emotion} • Intensity ${scene.intensity}/10 • ${scene.recommendedMusicMood}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                                if (scene.directions.isNotBlank()) {
                                    Text(
                                        text = scene.directions,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = bodyFontForText(scene.directions)),
                                        color = ElectricCyan.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Music: ${assignedTrack.title}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                IconButton(onClick = { onPreviewMusic(assignedTrack) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Preview scene music", tint = MasteringAmber, modifier = Modifier.size(18.dp))
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                musicTracks.forEach { track ->
                                    FilterChip(
                                        selected = assignedTrack.id == track.id,
                                        onClick = { onUpdateSceneSoundDesign(scene.id, track.id, scene.sfxCueId) },
                                        label = { Text(track.mood, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanContainer, selectedLabelColor = ElectricCyan)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("SFX: ${assignedSfx?.title ?: "None"}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                if (assignedSfx != null) {
                                    IconButton(onClick = { onPreviewSfx(assignedSfx) }) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = "Preview scene SFX", tint = SignalEmerald, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = assignedSfx == null,
                                    onClick = { onUpdateSceneSoundDesign(scene.id, assignedTrack.id, "") },
                                    label = { Text("None") },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanContainer, selectedLabelColor = ElectricCyan)
                                )
                                sfxCues.forEach { cue ->
                                    FilterChip(
                                        selected = assignedSfx?.id == cue.id,
                                        onClick = { onUpdateSceneSoundDesign(scene.id, assignedTrack.id, cue.id) },
                                        label = { Text(cue.title, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldContainer, selectedLabelColor = SignalEmerald)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Licensed Background Music Library
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Royalty-Free Music Library (${musicTracks.size} tracks)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Built-in procedural instrumentals behind a licensed MusicProvider interface.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
            items(musicTracks, key = { it.id }) { track ->
                val selected = selectedTrackId == track.id
                Surface(
                    color = if (selected) CyanContainer else StudioSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (selected) ElectricCyan else StudioOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { selectedTrackId = track.id }
                        .testTag("music_track_${track.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = if (selected) ElectricCyan else MasteringAmber)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(track.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("${track.mood} • ${track.bpm} BPM • Intensity ${track.intensityRange.first}-${track.intensityRange.last}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            Text(track.description, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onPreviewMusic(track) }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Preview track", tint = MasteringAmber)
                        }
                    }
                }
            }

            // 6. Licensed Sound Effects Library
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Sound Effects & Ambience (${sfxCues.size} cues)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Royalty-free procedural ambience, foley & transition beds.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
            items(sfxCues, key = { it.id }) { cue ->
                Surface(
                    color = StudioSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sfx_cue_${cue.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.SurroundSound, contentDescription = null, tint = SignalEmerald)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(cue.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Surface(color = EmeraldContainer, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = if (cue.isLooping) cue.category else "${cue.category} • One-shot",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalEmerald,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(cue.description, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onPreviewSfx(cue) }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Preview SFX", tint = SignalEmerald)
                        }
                    }
                }
            }
        }

        // 7. Mastering & Export Card
        item {
            Surface(color = StudioSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Master & Export", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }

                    Text(strings.sampleRateLabel, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(24000L, 48000L).forEach { rate ->
                            FilterChip(
                                selected = sampleRate == rate,
                                onClick = { sampleRate = rate },
                                label = { Text("${rate / 1000} kHz PCM") },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CyanContainer, selectedLabelColor = ElectricCyan)
                            )
                        }
                    }

                    Text(strings.exportFormatLabel, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExportFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = format == fmt,
                                onClick = { if (fmt.onDeviceReady) format = fmt },
                                enabled = fmt.onDeviceReady,
                                label = { Text(if (fmt == ExportFormat.MP3) "MP3 (LAME)" else fmt.name) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = EmeraldContainer, selectedLabelColor = SignalEmerald)
                            )
                        }
                    }

                    Text(
                        text = "Exports verified stereo WAV, AAC/M4A, or MP3 (pure-Java LAME) master plus isolated Voice, Music & SFX stems with EQ, compression & LUFS normalization.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onSaveMixing(currentSettings()) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_mix_button")
                        ) { Text(strings.saveLabel) }
                        Button(
                            onClick = {
                                onSaveMixing(currentSettings())
                                onRunProduction(false)
                            },
                            enabled = !isProductionRunning,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioVoid),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("master_and_export_button")
                        ) { Text(strings.mixAndExport, fontWeight = FontWeight.Bold) }
                    }

                    if (!project.lastExportPath.isNullOrBlank() && File(project.lastExportPath).exists()) {
                        OutlinedButton(
                            onClick = { onPlayAudio(project.lastExportPath, "${project.title} (Master)") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("play_last_master_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Play Last Master (${formatDurationMs(project.totalDurationMs)})")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StemTrackControl(
    label: String,
    icon: ImageVector,
    accent: Color,
    value: Double,
    range: ClosedFloatingPointRange<Float>,
    stemReady: Boolean,
    onValueChange: (Double) -> Unit,
    onPlayStem: () -> Unit,
    sliderTag: String,
    stemTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "$label: ${(value * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
            }
            if (stemReady) {
                OutlinedButton(
                    onClick = onPlayStem,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(stemTag)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("Stem", style = MaterialTheme.typography.labelSmall, color = accent)
                }
            } else {
                Text("Not rendered", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
        Slider(
            value = value.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = { onValueChange(it.toDouble()) },
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.testTag(sliderTag)
        )
    }
}
