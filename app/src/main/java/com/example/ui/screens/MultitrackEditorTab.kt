package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.MasteringTelemetry
import com.example.audio.PlaybackState
import com.example.audio.TimelineClip
import com.example.audio.WaveformExtractor
import com.example.model.Character
import com.example.model.DialogueSegment
import com.example.model.ExportFormat
import com.example.model.MusicTrack
import com.example.model.ProductionMode
import com.example.model.Project
import com.example.model.Scene
import com.example.model.SegmentStatus
import com.example.model.SfxCue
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
import com.example.ui.theme.StudioOutlineSubtle
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.bodyFontForText
import com.example.viewmodel.EditorTrackControl
import com.example.viewmodel.TRACK_ID_MUSIC
import com.example.viewmodel.TRACK_ID_SFX
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private val TrackPalette = listOf(
    ElectricCyan,
    MasteringAmber,
    SignalEmerald,
    StudioIndigo,
    AlertCoral,
    Color(0xFF4DD0E1)
)

private val TRACK_HEADER_WIDTH = 94.dp
private val LANE_HEIGHT = 64.dp
private val RULER_HEIGHT = 32.dp

private fun formatTimecodePrecise(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val mins = safe / 60_000L
    val secs = (safe % 60_000L) / 1000L
    val tenths = (safe % 1000L) / 100L
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

@Composable
fun MultitrackEditorTab(
    project: Project,
    scenes: List<Scene>,
    characters: List<Character>,
    segments: List<DialogueSegment>,
    musicTracks: List<MusicTrack>,
    sfxCues: List<SfxCue>,
    playbackState: PlaybackState,
    trackControls: Map<String, EditorTrackControl>,
    lastTelemetry: MasteringTelemetry?,
    isProductionRunning: Boolean,
    busySegmentId: String?,
    onPlayFile: (path: String, label: String, startMs: Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleLoop: () -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackSolo: (String) -> Unit,
    onSetTrackVolume: (String, Double) -> Unit,
    onRegenerateSegment: (DialogueSegment, Character?) -> Unit,
    onEditSegment: (DialogueSegment) -> Unit,
    onSaveClipDsp: (
        segmentId: String,
        trimStartMs: Long,
        trimEndMs: Long,
        clipGainDb: Double,
        fadeInMs: Long,
        fadeOutMs: Long,
        pauseTag: String
    ) -> Unit,
    onSaveMastering: (MasteringFormState) -> Unit,
    onRestitchMix: (overrideFormat: ExportFormat?) -> Unit
) {
    val layout = remember(scenes, segments, project.productionMode, project.sceneTransitionStyle, project.segmentCrossfadeMs) {
        WaveformExtractor.computeTimelineLayout(
            scenes = scenes,
            segments = segments,
            productionMode = project.productionModeEnum(),
            transitionStyle = project.sceneTransitionEnum(),
            segmentCrossfadeMs = project.segmentCrossfadeMs
        )
    }

    var zoomDpPerSec by remember { mutableFloatStateOf(46f) }
    var selectedSegmentId by remember { mutableStateOf<String?>(null) }
    var showMasteringRack by remember { mutableStateOf(false) }
    var selectedExportFormat by remember(project.exportFormat) { mutableStateOf(project.exportFormatEnum()) }

    val charById = remember(characters) { characters.associateBy { it.id } }
    val selectedClip = remember(layout.clips, selectedSegmentId) {
        layout.clips.firstOrNull { it.segment.id == selectedSegmentId } ?: layout.clips.firstOrNull()
    }
    val orderedCharacters = remember(characters, segments) {
        if (characters.isNotEmpty()) characters else {
            segments.distinctBy { it.characterId }.map {
                Character(id = it.characterId, name = it.characterName, voiceId = it.voiceId)
            }
        }
    }

    // Load real PCM peak waveform for the master file on IO thread
    var masterPeaks by remember(project.lastExportPath) { mutableStateOf(FloatArray(0)) }
    LaunchedEffect(project.lastExportPath) {
        masterPeaks = withContext(Dispatchers.IO) {
            WaveformExtractor.extractWavPeaks(project.lastExportPath, bucketCount = 128)
        }
    }

    // Load real PCM peak waveforms for every synthesized dialogue clip on IO thread
    var clipPeaksMap by remember(segments) { mutableStateOf<Map<String, FloatArray>>(emptyMap()) }
    LaunchedEffect(segments) {
        clipPeaksMap = withContext(Dispatchers.IO) {
            segments.mapNotNull { seg ->
                val path = seg.localAudioPath?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val peaks = WaveformExtractor.extractWavPeaks(
                    filePath = path,
                    bucketCount = 48,
                    trimStartMs = seg.trimStartMs,
                    trimEndMs = seg.trimEndMs
                )
                if (peaks.isNotEmpty()) seg.id to peaks else null
            }.toMap()
        }
    }

    val totalSec = (layout.totalDurationMs / 1000f).coerceAtLeast(6f)
    val timelineWidthDp: Dp = (totalSec * zoomDpPerSec).coerceAtLeast(320f).dp
    val density = LocalDensity.current
    val timelineScrollState = rememberScrollState()

    val isMasterActive = !project.lastExportPath.isNullOrBlank() && playbackState.activePath == project.lastExportPath
    val masterExists = !project.lastExportPath.isNullOrBlank() && File(project.lastExportPath).exists()
    val playheadMs = if (isMasterActive) playbackState.positionMs else 0L
    val readyCount = segments.count { !it.localAudioPath.isNullOrBlank() && File(it.localAudioPath).exists() }
    val anySolo = trackControls.values.any { it.solo }

    val displayLufs = lastTelemetry?.integratedLufs ?: project.lastMasterLufs
    val displayPeak = lastTelemetry?.truePeakDbtp ?: project.lastMasterPeakDb

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        // 1. Broadcast Transport Deck
        item {
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${formatTimecodePrecise(playheadMs)} / ${formatTimecodePrecise(layout.totalDurationMs)}",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = ElectricCyan,
                                modifier = Modifier.testTag("editor_timecode")
                            )
                            Text(
                                text = "$readyCount/${segments.size} clips cached • ${orderedCharacters.size} voice tracks",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (displayLufs != null) {
                                Surface(color = EmeraldContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = "${"%.1f".format(Locale.US, displayLufs)} LUFS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalEmerald,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (displayPeak != null) {
                                Surface(color = CyanContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = "${"%.1f".format(Locale.US, displayPeak)} dB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Transport Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val prev = layout.clips.lastOrNull { it.startMs < playheadMs - 400L } ?: layout.clips.firstOrNull()
                                if (prev != null) {
                                    selectedSegmentId = prev.segment.id
                                    if (isMasterActive) onSeekTo(prev.startMs)
                                }
                            },
                            modifier = Modifier.testTag("transport_prev_clip")
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous clip", tint = TextPrimary)
                        }
                        IconButton(
                            onClick = { if (isMasterActive) onSeekBy(-5000L) },
                            modifier = Modifier.testTag("transport_rewind")
                        ) {
                            Icon(Icons.Filled.FastRewind, contentDescription = "Rewind 5s", tint = TextSecondary)
                        }
                        Surface(
                            color = ElectricCyan,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (isMasterActive) {
                                        onTogglePlayPause()
                                    } else if (masterExists) {
                                        onPlayFile(project.lastExportPath, "${project.title} (Master)", 0L)
                                    } else {
                                        onRestitchMix(null)
                                    }
                                }
                                .testTag("transport_play_master")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isMasterActive && playbackState.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isMasterActive && playbackState.playing) "Pause master" else "Play master",
                                    tint = StudioVoid,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onStop,
                            modifier = Modifier.testTag("transport_stop")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = "Stop playback", tint = TextSecondary)
                        }
                        IconButton(
                            onClick = { if (isMasterActive) onSeekBy(5000L) },
                            modifier = Modifier.testTag("transport_forward")
                        ) {
                            Icon(Icons.Filled.FastForward, contentDescription = "Forward 5s", tint = TextSecondary)
                        }
                        IconButton(
                            onClick = {
                                val next = layout.clips.firstOrNull { it.startMs > playheadMs + 300L } ?: layout.clips.lastOrNull()
                                if (next != null) {
                                    selectedSegmentId = next.segment.id
                                    if (isMasterActive) onSeekTo(next.startMs)
                                }
                            },
                            modifier = Modifier.testTag("transport_next_clip")
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Next clip", tint = TextPrimary)
                        }
                        IconButton(
                            onClick = onToggleLoop,
                            modifier = Modifier.testTag("transport_loop")
                        ) {
                            Icon(
                                Icons.Filled.Loop,
                                contentDescription = "Toggle loop",
                                tint = if (playbackState.isLooping) SignalEmerald else TextMuted
                            )
                        }
                    }

                    // Speed & Timeline Zoom Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
                                val active = kotlin.math.abs(playbackState.playbackSpeed - spd) < 0.05f
                                Surface(
                                    color = if (active) CyanContainer else StudioSurfaceElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (active) ElectricCyan else StudioOutlineSubtle),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onSetSpeed(spd) }
                                        .testTag("speed_${spd}")
                                ) {
                                    Text(
                                        text = "${spd}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) ElectricCyan else TextSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { zoomDpPerSec = (zoomDpPerSec / 1.35f).coerceAtLeast(18f) },
                                modifier = Modifier.testTag("timeline_zoom_out")
                            ) {
                                Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                            Text("${zoomDpPerSec.roundToInt()}dp/s", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            IconButton(
                                onClick = { zoomDpPerSec = (zoomDpPerSec * 1.35f).coerceAtMost(140f) },
                                modifier = Modifier.testTag("timeline_zoom_in")
                            ) {
                                Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in", tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // 2. Synchronized Multitrack Timeline View
        item {
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    // Fixed Left Track Headers Rail
                    Column(
                        modifier = Modifier
                            .width(TRACK_HEADER_WIDTH)
                            .background(StudioSurfaceElevated)
                    ) {
                        // Ruler spacer
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(RULER_HEIGHT)
                                .border(0.5.dp, StudioOutlineSubtle),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("TRACKS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextMuted)
                        }

                        // Master track header
                        TrackHeaderCell(
                            title = "MASTER",
                            subtitle = project.exportFormat,
                            accent = ElectricCyan,
                            isMuted = false,
                            isSolo = false,
                            showMuteSolo = false,
                            onToggleMute = {},
                            onToggleSolo = {}
                        )

                        // Character track headers
                        orderedCharacters.forEachIndexed { idx, ch ->
                            val accent = TrackPalette[idx % TrackPalette.size]
                            val ctrl = trackControls[ch.id] ?: EditorTrackControl()
                            TrackHeaderCell(
                                title = ch.name,
                                subtitle = ch.voiceName,
                                accent = accent,
                                isMuted = ctrl.muted || (anySolo && !ctrl.solo),
                                isSolo = ctrl.solo,
                                showMuteSolo = true,
                                onToggleMute = { onToggleTrackMute(ch.id) },
                                onToggleSolo = { onToggleTrackSolo(ch.id) },
                                trackIdTag = ch.id
                            )
                        }

                        // Music & SFX track headers (when cinematic or present)
                        if (project.productionModeEnum() == ProductionMode.CINEMATIC) {
                            val mCtrl = trackControls[TRACK_ID_MUSIC] ?: EditorTrackControl()
                            TrackHeaderCell(
                                title = "MUSIC",
                                subtitle = "${(project.musicVolume * mCtrl.volume * 100).roundToInt()}%",
                                accent = MasteringAmber,
                                isMuted = mCtrl.muted || (anySolo && !mCtrl.solo),
                                isSolo = mCtrl.solo,
                                showMuteSolo = true,
                                onToggleMute = { onToggleTrackMute(TRACK_ID_MUSIC) },
                                onToggleSolo = { onToggleTrackSolo(TRACK_ID_MUSIC) },
                                trackIdTag = "music"
                            )
                            val sCtrl = trackControls[TRACK_ID_SFX] ?: EditorTrackControl()
                            TrackHeaderCell(
                                title = "SFX",
                                subtitle = "${(project.sfxVolume * sCtrl.volume * 100).roundToInt()}%",
                                accent = SignalEmerald,
                                isMuted = sCtrl.muted || (anySolo && !sCtrl.solo),
                                isSolo = sCtrl.solo,
                                showMuteSolo = true,
                                onToggleMute = { onToggleTrackMute(TRACK_ID_SFX) },
                                onToggleSolo = { onToggleTrackSolo(TRACK_ID_SFX) },
                                trackIdTag = "sfx"
                            )
                        }
                    }

                    // Horizontally Scrollable Synced Lanes + Playhead
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(timelineScrollState)
                    ) {
                        val widthPx = with(density) { timelineWidthDp.toPx() }
                        val playheadFrac = if (layout.totalDurationMs > 0L) {
                            (playheadMs.toFloat() / layout.totalDurationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        Column(modifier = Modifier.width(timelineWidthDp)) {
                            // Time Ruler (tap to scrub playhead!)
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(RULER_HEIGHT)
                                    .background(StudioVoid)
                                    .pointerInput(layout.totalDurationMs) {
                                        detectTapGestures { tapOffset ->
                                            val ratio = (tapOffset.x / widthPx).coerceIn(0f, 1f)
                                            val targetMs = (ratio * layout.totalDurationMs).toLong()
                                            if (isMasterActive) {
                                                onSeekTo(targetMs)
                                            } else if (masterExists) {
                                                onPlayFile(project.lastExportPath, "${project.title} (Master)", targetMs)
                                            }
                                        }
                                    }
                            ) {
                                val stepSec = when {
                                    zoomDpPerSec >= 60f -> 1
                                    zoomDpPerSec >= 32f -> 2
                                    else -> 5
                                }
                                var sec = 0
                                while (sec * 1000L <= layout.totalDurationMs + 1000L) {
                                    val x = (sec * zoomDpPerSec).dp.toPx()
                                    if (x <= size.width) {
                                        drawLine(
                                            color = StudioOutline,
                                            start = Offset(x, size.height * 0.45f),
                                            end = Offset(x, size.height),
                                            strokeWidth = 1.5f
                                        )
                                    }
                                    sec += stepSec
                                }
                                // Scene boundary ticks
                                layout.sceneBlocks.forEach { sb ->
                                    val sx = ((sb.startMs / 1000f) * zoomDpPerSec).dp.toPx()
                                    drawLine(
                                        color = MasteringAmber.copy(alpha = 0.85f),
                                        start = Offset(sx, 0f),
                                        end = Offset(sx, size.height),
                                        strokeWidth = 2.5f
                                    )
                                }
                            }

                            // Master Output Waveform Lane
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(LANE_HEIGHT)
                                    .background(StudioBackground)
                                    .border(0.5.dp, StudioOutlineSubtle)
                                    .padding(vertical = 6.dp, horizontal = 2.dp)
                            ) {
                                if (masterPeaks.isNotEmpty()) {
                                    PeakWaveformCanvas(
                                        peaks = masterPeaks,
                                        color = ElectricCyan.copy(alpha = 0.85f),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                                        Text(
                                            text = "  Tap Re-Stitch Mix to render master waveform",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                }
                            }

                            // Character Dialogue Lanes with Real Clip Waveforms
                            orderedCharacters.forEachIndexed { idx, ch ->
                                val accent = TrackPalette[idx % TrackPalette.size]
                                val charClips = layout.clips.filter { it.segment.characterId == ch.id }
                                val ctrl = trackControls[ch.id] ?: EditorTrackControl()
                                val dimmed = ctrl.muted || (anySolo && !ctrl.solo)

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(LANE_HEIGHT)
                                        .background(if (idx % 2 == 0) StudioVoid.copy(alpha = 0.35f) else StudioBackground)
                                        .border(0.5.dp, StudioOutlineSubtle)
                                ) {
                                    charClips.forEach { clip ->
                                        val startDp = ((clip.startMs / 1000f) * zoomDpPerSec).dp
                                        val clipWidthDp = ((clip.effectiveDurationMs / 1000f) * zoomDpPerSec).coerceAtLeast(34f).dp
                                        val selected = selectedClip?.segment?.id == clip.segment.id
                                        val peaks = clipPeaksMap[clip.segment.id] ?: FloatArray(0)

                                        TimelineClipBlock(
                                            clip = clip,
                                            peaks = peaks,
                                            accent = accent,
                                            selected = selected,
                                            dimmed = dimmed,
                                            modifier = Modifier
                                                .offset(x = startDp, y = 5.dp)
                                                .width(clipWidthDp)
                                                .height(LANE_HEIGHT - 10.dp)
                                                .clickable {
                                                    selectedSegmentId = clip.segment.id
                                                    if (isMasterActive) onSeekTo(clip.startMs)
                                                }
                                                .testTag("timeline_clip_${clip.segment.orderIndex}")
                                        )
                                    }
                                }
                            }

                            // Background Music Track Lane
                            if (project.productionModeEnum() == ProductionMode.CINEMATIC) {
                                val mCtrl = trackControls[TRACK_ID_MUSIC] ?: EditorTrackControl()
                                val mDimmed = mCtrl.muted || (anySolo && !mCtrl.solo)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(LANE_HEIGHT)
                                        .background(StudioVoid.copy(alpha = 0.45f))
                                        .border(0.5.dp, StudioOutlineSubtle)
                                ) {
                                    layout.sceneBlocks.forEach { sb ->
                                        val xDp = ((sb.startMs / 1000f) * zoomDpPerSec).dp
                                        val wDp = (((sb.endMs - sb.startMs) / 1000f) * zoomDpPerSec).coerceAtLeast(48f).dp
                                        val track = musicTracks.firstOrNull { it.id == sb.musicTrackId }
                                            ?: musicTracks.firstOrNull { it.id == project.selectedMusicTrackId }
                                            ?: musicTracks.first()
                                        val env = remember(track.id) { WaveformExtractor.generateMusicPreviewEnvelope(track.id, 40) }

                                        Surface(
                                            color = MasteringAmber.copy(alpha = if (mDimmed) 0.08f else 0.16f),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, MasteringAmber.copy(alpha = if (mDimmed) 0.25f else 0.65f)),
                                            modifier = Modifier
                                                .offset(x = xDp, y = 6.dp)
                                                .width(wDp)
                                                .height(LANE_HEIGHT - 12.dp)
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize()) {
                                                PeakWaveformCanvas(
                                                    peaks = env,
                                                    color = MasteringAmber.copy(alpha = if (mDimmed) 0.22f else 0.55f),
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 4.dp, vertical = 8.dp)
                                                )
                                                Text(
                                                    text = "♪ ${track.mood}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = MasteringAmber,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .align(Alignment.TopStart)
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // SFX & Transition Markers Lane
                                val sCtrl = trackControls[TRACK_ID_SFX] ?: EditorTrackControl()
                                val sDimmed = sCtrl.muted || (anySolo && !sCtrl.solo)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(LANE_HEIGHT)
                                        .background(StudioBackground)
                                        .border(0.5.dp, StudioOutlineSubtle)
                                ) {
                                    layout.sceneBlocks.forEach { sb ->
                                        val cue = sfxCues.firstOrNull { it.id == sb.sfxCueId } ?: return@forEach
                                        val xDp = ((sb.startMs / 1000f) * zoomDpPerSec).dp
                                        val wDp = (((sb.endMs - sb.startMs) / 1000f) * zoomDpPerSec).coerceAtLeast(48f).dp
                                        Surface(
                                            color = SignalEmerald.copy(alpha = if (sDimmed) 0.06f else 0.14f),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, SignalEmerald.copy(alpha = if (sDimmed) 0.25f else 0.55f)),
                                            modifier = Modifier
                                                .offset(x = xDp, y = 10.dp)
                                                .width(wDp)
                                                .height(LANE_HEIGHT - 20.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Filled.SurroundSound, contentDescription = null, tint = SignalEmerald, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = cue.title,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = SignalEmerald,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    // Transition diamonds between scenes
                                    layout.transitionMarkersMs.forEach { tMs ->
                                        val txDp = ((tMs / 1000f) * zoomDpPerSec).dp - 7.dp
                                        Canvas(
                                            modifier = Modifier
                                                .offset(x = txDp, y = (LANE_HEIGHT / 2) - 7.dp)
                                                .size(14.dp)
                                        ) {
                                            val p = Path().apply {
                                                moveTo(size.width / 2f, 0f)
                                                lineTo(size.width, size.height / 2f)
                                                lineTo(size.width / 2f, size.height)
                                                lineTo(0f, size.height / 2f)
                                                close()
                                            }
                                            drawPath(p, color = MasteringAmber)
                                        }
                                    }
                                }
                            }
                        }

                        // Glowing Vertical Synchronized Playhead Line
                        if (isMasterActive || playheadMs > 0L) {
                            val totalPx = with(density) { timelineWidthDp.toPx() }
                            val playheadOffsetPx = (playheadFrac * totalPx).roundToInt()
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(playheadOffsetPx, 0) }
                                    .width(2.dp)
                                    .height(
                                        RULER_HEIGHT +
                                            LANE_HEIGHT * (1 + orderedCharacters.size + if (project.productionModeEnum() == ProductionMode.CINEMATIC) 2 else 0)
                                    )
                                    .background(ElectricCyan)
                            )
                        }
                    }
                }
            }
        }

        // 3. Selected Clip Inspector & Single-Segment Replacement
        if (selectedClip != null) {
            item(key = "inspector_${selectedClip.segment.id}") {
                ClipInspectorCard(
                    clip = selectedClip,
                    character = charById[selectedClip.segment.characterId],
                    peaks = clipPeaksMap[selectedClip.segment.id] ?: FloatArray(0),
                    isBusy = busySegmentId == selectedClip.segment.id,
                    isGlobalBusy = isProductionRunning,
                    onPlayClip = {
                        selectedClip.segment.localAudioPath?.let { path ->
                            onPlayFile(path, "${selectedClip.segment.characterName} • Line ${selectedClip.segment.orderIndex + 1}", 0L)
                        }
                    },
                    onRegenClip = {
                        onRegenerateSegment(selectedClip.segment, charById[selectedClip.segment.characterId])
                    },
                    onEditClip = { onEditSegment(selectedClip.segment) },
                    onSaveDsp = { trimS, trimE, gainDb, fIn, fOut, pause ->
                        onSaveClipDsp(selectedClip.segment.id, trimS, trimE, gainDb, fIn, fOut, pause)
                    }
                )
            }
        }

        // 4. Compact Per-Track Volume Mixer Strip
        if (orderedCharacters.isNotEmpty()) {
            item {
                Surface(
                    color = StudioSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Track Mixer & Gain Levels", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                        orderedCharacters.forEachIndexed { idx, ch ->
                            val accent = TrackPalette[idx % TrackPalette.size]
                            val ctrl = trackControls[ch.id] ?: EditorTrackControl()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ch.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = bodyFontForText(ch.name)),
                                    color = if (ctrl.muted) TextMuted else accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(84.dp)
                                )
                                Slider(
                                    value = ctrl.volume.toFloat().coerceIn(0f, 1.8f),
                                    onValueChange = { onSetTrackVolume(ch.id, it.toDouble()) },
                                    valueRange = 0f..1.8f,
                                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("track_vol_${ch.id}")
                                )
                                Text(
                                    text = "${(ctrl.volume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    modifier = Modifier.width(40.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Mastering Rack Trigger & Fast Re-Stitch Export Bar (WAV / M4A / MP3)
        item {
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Mastering & Export", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "EQ: ${project.eqPresetEnum().label} • Comp: ${if (project.compressorEnabled) "${"%.1f".format(Locale.US, project.compressorRatio)}:1" else "Off"} • ${if (project.loudnessNormEnabled) "${"%.0f".format(Locale.US, project.targetLufs)} LUFS" else "Raw"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                        OutlinedButton(
                            onClick = { showMasteringRack = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_mastering_rack_button")
                        ) {
                            Icon(Icons.Filled.Equalizer, contentDescription = null, modifier = Modifier.size(18.dp), tint = MasteringAmber)
                            Spacer(Modifier.width(6.dp))
                            Text("EQ / Comp", style = MaterialTheme.typography.labelSmall, color = MasteringAmber)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = selectedExportFormat == fmt,
                                onClick = { selectedExportFormat = fmt },
                                label = {
                                    Text(
                                        when (fmt) {
                                            ExportFormat.WAV -> "WAV"
                                            ExportFormat.M4A -> "M4A"
                                            ExportFormat.MP3 -> "MP3"
                                        },
                                        maxLines = 1
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = SignalEmerald
                                ),
                                modifier = Modifier.testTag("editor_format_${fmt.name.lowercase()}")
                            )
                        }
                    }

                    Button(
                        onClick = { onRestitchMix(selectedExportFormat) },
                        enabled = !isProductionRunning && readyCount > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioVoid),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("restitch_mix_button")
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (readyCount == 0) "Synthesize Clips First" else "Re-Stitch & Export ${selectedExportFormat.name} (No TTS Cost)",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    if (showMasteringRack) {
        MasteringRackSheet(
            project = project,
            telemetry = lastTelemetry,
            isBusy = isProductionRunning,
            onDismiss = { showMasteringRack = false },
            onSave = { form ->
                selectedExportFormat = form.exportFormat
                onSaveMastering(form)
            },
            onSaveAndExport = { form ->
                selectedExportFormat = form.exportFormat
                onSaveMastering(form)
                onRestitchMix(form.exportFormat)
            }
        )
    }
}

@Composable
private fun TrackHeaderCell(
    title: String,
    subtitle: String,
    accent: Color,
    isMuted: Boolean,
    isSolo: Boolean,
    showMuteSolo: Boolean,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    trackIdTag: String = ""
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(LANE_HEIGHT)
            .border(0.5.dp, StudioOutlineSubtle)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .background(accent, RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.width(5.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = bodyFontForText(title),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isMuted) TextMuted else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showMuteSolo) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    color = if (isMuted) AlertCoral.copy(alpha = 0.25f) else StudioSurface,
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(1.dp, if (isMuted) AlertCoral else StudioOutline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(5.dp))
                        .clickable { onToggleMute() }
                        .testTag("mute_track_$trackIdTag")
                ) {
                    Text(
                        text = "M",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = if (isMuted) AlertCoral else TextSecondary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    color = if (isSolo) MasteringAmber.copy(alpha = 0.25f) else StudioSurface,
                    shape = RoundedCornerShape(5.dp),
                    border = BorderStroke(1.dp, if (isSolo) MasteringAmber else StudioOutline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(5.dp))
                        .clickable { onToggleSolo() }
                        .testTag("solo_track_$trackIdTag")
                ) {
                    Text(
                        text = "S",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = if (isSolo) MasteringAmber else TextSecondary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelineClipBlock(
    clip: TimelineClip,
    peaks: FloatArray,
    accent: Color,
    selected: Boolean,
    dimmed: Boolean,
    modifier: Modifier = Modifier
) {
    val seg = clip.segment
    val borderColor = when {
        selected -> Color.White
        seg.statusEnum() == SegmentStatus.ERROR -> AlertCoral
        else -> accent.copy(alpha = if (dimmed) 0.25f else 0.72f)
    }
    Surface(
        color = accent.copy(alpha = when {
            dimmed -> 0.06f
            clip.hasRealAudio -> 0.18f
            else -> 0.09f
        }),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (peaks.isNotEmpty()) {
                PeakWaveformCanvas(
                    peaks = peaks,
                    color = accent.copy(alpha = if (dimmed) 0.22f else 0.88f),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 3.dp, end = 3.dp, top = 14.dp, bottom = 3.dp)
                )
            }
            Text(
                text = seg.text.take(28),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = bodyFontForText(seg.text),
                    fontSize = 9.sp
                ),
                color = if (dimmed) TextMuted else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
            if (!clip.hasRealAudio) {
                Text(
                    text = "PENDING",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = MasteringAmber,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
private fun PeakWaveformCanvas(
    peaks: FloatArray,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (peaks.isEmpty()) return@Canvas
        val count = peaks.size
        val step = size.width / count.toFloat()
        val barWidth = (step * 0.68f).coerceAtLeast(1.5f)
        val centerY = size.height / 2f
        for (i in 0 until count) {
            val amp = peaks[i].coerceIn(0.05f, 1f)
            val barHeight = (size.height * amp).coerceAtLeast(3f)
            drawRoundRect(
                color = color,
                topLeft = Offset(x = i * step, y = centerY - barHeight / 2f),
                size = Size(width = barWidth, height = barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun ClipInspectorCard(
    clip: TimelineClip,
    character: Character?,
    peaks: FloatArray,
    isBusy: Boolean,
    isGlobalBusy: Boolean,
    onPlayClip: () -> Unit,
    onRegenClip: () -> Unit,
    onEditClip: () -> Unit,
    onSaveDsp: (Long, Long, Double, Long, Long, String) -> Unit
) {
    val seg = clip.segment
    var trimStartMs by remember(seg.id, seg.trimStartMs) { mutableLongStateOf(seg.trimStartMs) }
    var trimEndMs by remember(seg.id, seg.trimEndMs) { mutableLongStateOf(seg.trimEndMs) }
    var gainDb by remember(seg.id, seg.clipGainDb) { mutableDoubleStateOf(seg.clipGainDb) }
    var fadeInMs by remember(seg.id, seg.fadeInMs) { mutableLongStateOf(seg.fadeInMs) }
    var fadeOutMs by remember(seg.id, seg.fadeOutMs) { mutableLongStateOf(seg.fadeOutMs) }
    var pauseMs by remember(seg.id, seg.pauseTag) { mutableLongStateOf(WaveformExtractor.parsePauseMs(seg.pauseTag)) }

    val maxTrim = ((seg.durationMs.takeIf { it > 600L } ?: 4000L) * 0.4f).coerceAtMost(5000f)

    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("clip_inspector_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${seg.characterName} • Line ${seg.orderIndex + 1} (${character?.voiceName ?: seg.voiceId})",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = bodyFontForText(seg.characterName)),
                        color = ElectricCyan
                    )
                    Text(
                        text = "${formatDurationMs(clip.startMs)} → ${formatDurationMs(clip.endMs)} • ${clip.effectiveDurationMs} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                if (clip.hasRealAudio) {
                    Surface(color = EmeraldContainer, shape = RoundedCornerShape(6.dp)) {
                        Text("CACHED", style = MaterialTheme.typography.labelSmall, color = SignalEmerald, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }

            Text(
                text = seg.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = bodyFontForText(seg.text)),
                color = TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            // Large zoomed clip waveform preview
            if (peaks.isNotEmpty()) {
                Surface(color = StudioVoid, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().height(54.dp)) {
                    PeakWaveformCanvas(
                        peaks = peaks,
                        color = ElectricCyan,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            // Single-Segment Action Strip (NO full podcast regeneration needed!)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onPlayClip,
                    enabled = clip.hasRealAudio,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("inspector_play_clip")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onEditClip,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("inspector_edit_clip")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Replace", maxLines = 1)
                }
                Button(
                    onClick = onRegenClip,
                    enabled = !isBusy && !isGlobalBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MasteringAmber, contentColor = StudioVoid),
                    modifier = Modifier.weight(1.1f).height(48.dp).testTag("inspector_regen_clip")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = StudioVoid)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Regen", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            // Non-destructive clip DSP sliders
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                InspectorSlider("Clip Gain", "%+.1f dB".format(Locale.US, gainDb), gainDb.toFloat(), -12f..6f, ElectricCyan) { gainDb = it.toDouble() }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        InspectorSlider("Trim Start", "${trimStartMs}ms", trimStartMs.toFloat(), 0f..maxTrim, MasteringAmber) { trimStartMs = it.toLong() }
                    }
                    Column(Modifier.weight(1f)) {
                        InspectorSlider("Trim End", "${trimEndMs}ms", trimEndMs.toFloat(), 0f..maxTrim, MasteringAmber) { trimEndMs = it.toLong() }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        InspectorSlider("Fade In", "${fadeInMs}ms", fadeInMs.toFloat(), 0f..350f, SignalEmerald) { fadeInMs = it.toLong() }
                    }
                    Column(Modifier.weight(1f)) {
                        InspectorSlider("Fade Out", "${fadeOutMs}ms", fadeOutMs.toFloat(), 0f..350f, SignalEmerald) { fadeOutMs = it.toLong() }
                    }
                }
                InspectorSlider("Pause Gap After Clip", "${pauseMs}ms", pauseMs.toFloat(), 0f..2500f, TextSecondary) { pauseMs = it.toLong() }
            }

            OutlinedButton(
                onClick = {
                    onSaveDsp(trimStartMs, trimEndMs, gainDb, fadeInMs, fadeOutMs, "[pause:${pauseMs}ms]")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_clip_dsp_button")
            ) {
                Text("Save Clip Trim / Gain / Fade")
            }
        }
    }
}

@Composable
private fun InspectorSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}
