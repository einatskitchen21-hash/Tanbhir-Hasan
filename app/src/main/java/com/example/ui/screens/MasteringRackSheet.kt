package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.MasteringDsp
import com.example.audio.MasteringTelemetry
import com.example.model.EqPreset
import com.example.model.ExportFormat
import com.example.model.LoudnessPreset
import com.example.model.Project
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
import java.util.Locale
import kotlin.math.pow

data class MasteringFormState(
    val eqPreset: EqPreset,
    val eqLowGainDb: Double,
    val eqMidGainDb: Double,
    val eqHighGainDb: Double,
    val compressorEnabled: Boolean,
    val compressorThresholdDb: Double,
    val compressorRatio: Double,
    val compressorMakeupDb: Double,
    val loudnessNormEnabled: Boolean,
    val targetLufs: Double,
    val segmentCrossfadeMs: Long,
    val sampleRate: Long,
    val exportFormat: ExportFormat
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasteringRackSheet(
    project: Project,
    telemetry: MasteringTelemetry?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (MasteringFormState) -> Unit,
    onSaveAndExport: (MasteringFormState) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var eqPreset by remember(project) { mutableStateOf(project.eqPresetEnum()) }
    var lowDb by remember(project) { mutableDoubleStateOf(project.eqLowGainDb) }
    var midDb by remember(project) { mutableDoubleStateOf(project.eqMidGainDb) }
    var highDb by remember(project) { mutableDoubleStateOf(project.eqHighGainDb) }
    var compEnabled by remember(project) { mutableStateOf(project.compressorEnabled) }
    var compThresh by remember(project) { mutableDoubleStateOf(project.compressorThresholdDb) }
    var compRatio by remember(project) { mutableDoubleStateOf(project.compressorRatio) }
    var compMakeup by remember(project) { mutableDoubleStateOf(project.compressorMakeupDb) }
    var normEnabled by remember(project) { mutableStateOf(project.loudnessNormEnabled) }
    var targetLufs by remember(project) { mutableDoubleStateOf(project.targetLufs) }
    var segCrossfadeMs by remember(project) { mutableLongStateOf(project.segmentCrossfadeMs) }
    var sampleRate by remember(project) { mutableLongStateOf(project.masterSampleRate) }
    var format by remember(project) { mutableStateOf(project.exportFormatEnum()) }

    fun currentForm() = MasteringFormState(
        eqPreset = eqPreset,
        eqLowGainDb = lowDb,
        eqMidGainDb = midDb,
        eqHighGainDb = highDb,
        compressorEnabled = compEnabled,
        compressorThresholdDb = compThresh,
        compressorRatio = compRatio,
        compressorMakeupDb = compMakeup,
        loudnessNormEnabled = normEnabled,
        targetLufs = targetLufs,
        segmentCrossfadeMs = segCrossfadeMs,
        sampleRate = sampleRate,
        exportFormat = format
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Equalizer, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Broadcast Mastering Rack", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text("EQ • Soft-Knee Compression • LUFS • Export", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_mastering_sheet")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close mastering rack", tint = TextSecondary)
                }
            }

            // Telemetry banner
            val displayLufs = telemetry?.integratedLufs ?: project.lastMasterLufs
            val displayPeak = telemetry?.truePeakDbtp ?: project.lastMasterPeakDb
            if (displayLufs != null || displayPeak != null) {
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TelemetryReadout("LUFS", displayLufs?.let { "%.1f".format(Locale.US, it) } ?: "--", SignalEmerald)
                        TelemetryReadout("TRUE PEAK", displayPeak?.let { "%.1f dB".format(Locale.US, it) } ?: "--", ElectricCyan)
                        TelemetryReadout("MAX GR", telemetry?.let { "-%.1f dB".format(Locale.US, it.maxGainReductionDb) } ?: "--", MasteringAmber)
                    }
                }
            }

            // 1. 3-Band Biquad EQ Section + Real Curve
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("3-Band Parametric EQ (80 Hz HPF Active)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)

                    EqCurveCanvas(
                        lowDb = lowDb,
                        midDb = midDb,
                        highDb = highDb,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EqPreset.entries.filter { it != EqPreset.CUSTOM }.forEach { preset ->
                            FilterChip(
                                selected = eqPreset == preset,
                                onClick = {
                                    eqPreset = preset
                                    lowDb = preset.lowDb
                                    midDb = preset.midDb
                                    highDb = preset.highDb
                                },
                                label = { Text(preset.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = ElectricCyan
                                ),
                                modifier = Modifier.testTag("eq_preset_${preset.name.lowercase()}")
                            )
                        }
                    }

                    DspSliderRow("Low Shelf (120 Hz)", "%+.1f dB".format(Locale.US, lowDb), lowDb.toFloat(), -12f..12f, MasteringAmber, "eq_low_slider") {
                        lowDb = it.toDouble()
                        eqPreset = EqPreset.CUSTOM
                    }
                    DspSliderRow("Mid Presence (1.8 kHz)", "%+.1f dB".format(Locale.US, midDb), midDb.toFloat(), -12f..12f, ElectricCyan, "eq_mid_slider") {
                        midDb = it.toDouble()
                        eqPreset = EqPreset.CUSTOM
                    }
                    DspSliderRow("High Air (7.5 kHz)", "%+.1f dB".format(Locale.US, highDb), highDb.toFloat(), -12f..12f, SignalEmerald, "eq_high_slider") {
                        highDb = it.toDouble()
                        eqPreset = EqPreset.CUSTOM
                    }
                }
            }

            // 2. Dynamic Range Compressor
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Soft-Knee Compressor", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("Evens quiet whispers & loud dramatic peaks", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Switch(
                            checked = compEnabled,
                            onCheckedChange = { compEnabled = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = StudioVoid, checkedTrackColor = MasteringAmber),
                            modifier = Modifier.testTag("compressor_switch")
                        )
                    }
                    if (compEnabled) {
                        CompressorCurveCanvas(
                            thresholdDb = compThresh,
                            ratio = compRatio,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                        )
                        DspSliderRow("Threshold", "%.1f dB".format(Locale.US, compThresh), compThresh.toFloat(), -36f..0f, MasteringAmber, "comp_threshold_slider") {
                            compThresh = it.toDouble()
                        }
                        DspSliderRow("Ratio", "%.1f:1".format(Locale.US, compRatio), compRatio.toFloat(), 1f..12f, MasteringAmber, "comp_ratio_slider") {
                            compRatio = it.toDouble()
                        }
                        DspSliderRow("Makeup Gain", "+%.1f dB".format(Locale.US, compMakeup), compMakeup.toFloat(), 0f..12f, ElectricCyan, "comp_makeup_slider") {
                            compMakeup = it.toDouble()
                        }
                    }
                }
            }

            // 3. Loudness Normalization & Segment Crossfade
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("LUFS Loudness Normalization", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text("ITU-R BS.1770 K-weighted • -1.0 dBTP ceiling", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Switch(
                            checked = normEnabled,
                            onCheckedChange = { normEnabled = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = StudioVoid, checkedTrackColor = SignalEmerald),
                            modifier = Modifier.testTag("lufs_norm_switch")
                        )
                    }
                    if (normEnabled) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LoudnessPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = kotlin.math.abs(targetLufs - preset.targetLufs) < 0.6,
                                    onClick = { targetLufs = preset.targetLufs },
                                    label = { Text(preset.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldContainer,
                                        selectedLabelColor = SignalEmerald
                                    ),
                                    modifier = Modifier.testTag("lufs_preset_${preset.name.lowercase()}")
                                )
                            }
                        }
                    }
                    DspSliderRow(
                        label = "Tight-Join Crossfade",
                        valueText = "${segCrossfadeMs} ms",
                        value = segCrossfadeMs.toFloat(),
                        range = 0f..150f,
                        accent = ElectricCyan,
                        tag = "seg_crossfade_slider"
                    ) { segCrossfadeMs = it.toLong() }
                }
            }

            // 4. Sample Rate & Export Format (WAV / M4A / MP3)
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Master Export Format", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = format == fmt,
                                onClick = { format = fmt },
                                label = {
                                    Text(
                                        when (fmt) {
                                            ExportFormat.WAV -> "WAV • Lossless"
                                            ExportFormat.M4A -> "M4A • AAC"
                                            ExportFormat.MP3 -> "MP3 • LAME"
                                        },
                                        maxLines = 1
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = SignalEmerald
                                ),
                                modifier = Modifier.testTag("rack_format_${fmt.name.lowercase()}")
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(24000L, 48000L).forEach { rate ->
                            FilterChip(
                                selected = sampleRate == rate,
                                onClick = { sampleRate = rate },
                                label = { Text("${rate / 1000} kHz PCM") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = ElectricCyan
                                )
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        onSave(currentForm())
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_mastering_button")
                ) {
                    Text("Save Rack")
                }
                Button(
                    onClick = {
                        onSaveAndExport(currentForm())
                        onDismiss()
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioVoid),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("restitch_export_from_rack_button")
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Re-Stitch & Export", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TelemetryReadout(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DspSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    tag: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun EqCurveCanvas(
    lowDb: Double,
    midDb: Double,
    highDb: Double,
    modifier: Modifier = Modifier
) {
    val freqs = remember {
        List(48) { idx ->
            val t = idx.toDouble() / 47.0
            20.0 * (1000.0).pow(t) // 20 Hz .. 20 kHz log scale
        }
    }
    val responseDb = remember(lowDb, midDb, highDb) {
        MasteringDsp.computeEqCurveDb(lowDb, midDb, highDb, freqs)
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val zeroY = h / 2f

        // Background grid lines (+6, 0, -6 dB)
        listOf(0.25f, 0.5f, 0.75f).forEachIndexed { idx, frac ->
            drawLine(
                color = if (idx == 1) StudioOutline else StudioOutline.copy(alpha = 0.45f),
                start = Offset(0f, h * frac),
                end = Offset(w, h * frac),
                strokeWidth = if (idx == 1) 2f else 1f
            )
        }
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            drawLine(
                color = StudioOutline.copy(alpha = 0.35f),
                start = Offset(w * frac, 0f),
                end = Offset(w * frac, h),
                strokeWidth = 1f
            )
        }

        val linePath = Path()
        val fillPath = Path()
        responseDb.forEachIndexed { idx, db ->
            val x = (idx.toFloat() / (responseDb.size - 1)) * w
            val y = (zeroY - (db.toFloat() / 14f) * (h * 0.44f)).coerceIn(4f, h - 4f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, zeroY)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, zeroY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(ElectricCyan.copy(alpha = 0.28f), Color.Transparent, MasteringAmber.copy(alpha = 0.14f))
            )
        )
        drawPath(
            path = linePath,
            color = ElectricCyan,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun CompressorCurveCanvas(
    thresholdDb: Double,
    ratio: Double,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Reference 1:1 diagonal
        drawLine(
            color = StudioOutline,
            start = Offset(0f, h),
            end = Offset(w, 0f),
            strokeWidth = 1.5f
        )
        val path = Path()
        val steps = 40
        for (i in 0..steps) {
            val inDb = -40.0 + (i.toDouble() / steps) * 40.0 // -40..0 dB
            val outDb = if (inDb <= thresholdDb) {
                inDb
            } else {
                thresholdDb + (inDb - thresholdDb) / ratio.coerceAtLeast(1.0)
            }
            val x = ((inDb + 40.0) / 40.0).toFloat() * w
            val y = (1.0 - (outDb + 40.0) / 40.0).toFloat() * h
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = MasteringAmber,
            style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
