package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.TtsProviderMode
import com.example.ai.VoiceCatalog
import com.example.localization.LocalStudioStrings
import com.example.model.AppConfig
import com.example.model.VoiceInfo
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MasteringAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.bodyFontForText
import java.util.Locale

@Composable
fun VoiceLibraryScreen(
    appConfig: AppConfig,
    ttsMode: TtsProviderMode,
    previewingVoiceId: String?,
    onChangeTtsMode: (TtsProviderMode) -> Unit,
    onPreviewVoice: (
        voice: VoiceInfo,
        sampleText: String,
        languageCode: String,
        speechRate: Double,
        pitchShift: Double,
        emotion: String,
        direction: String,
        useLiteModel: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStudioStrings.current
    var selectedGender by remember { mutableStateOf("All") }
    var selectedPreset by remember { mutableStateOf("All") }
    var testLanguage by remember { mutableStateOf("BN") }
    var selectedSampleIdx by remember { mutableIntStateOf(0) }
    var useCustomText by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf("") }
    var useLiteModel by remember { mutableStateOf(false) }

    var selectedEmotion by remember { mutableStateOf("Warm") }
    var deliveryDirection by remember { mutableStateOf("Clear studio broadcast delivery") }
    var speechRate by remember { mutableDoubleStateOf(1.0) }
    var pitchShift by remember { mutableDoubleStateOf(0.0) }

    val activeSamplePair = VoiceCatalog.banglaTestSamples[selectedSampleIdx]
    val englishSample = "Welcome to AudioVerse AI Studio. Listen carefully to pacing, warmth, and broadcast clarity."
    val auditionText = when {
        useCustomText && customText.isNotBlank() -> customText.trim()
        testLanguage == "BN" -> activeSamplePair.first
        else -> englishSample
    }

    val filteredVoices = remember(selectedGender, selectedPreset) {
        VoiceCatalog.voices.filter { v ->
            val genderOk = selectedGender == "All" || v.gender.equals(selectedGender, ignoreCase = true)
            val presetOk = selectedPreset == "All" || v.presetCategory.equals(selectedPreset, ignoreCase = true)
            genderOk && presetOk
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Professional Voice Studio",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
                Text(
                    text = "${VoiceCatalog.voices.size} authentic Gemini prebuilt voices • Bangla & English • Pitch, speed & acting metadata",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Engine & Model Tier Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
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
                            modifier = Modifier.testTag("studio_engine_${mode.name.lowercase()}")
                        )
                    }
                }
                if (ttsMode == TtsProviderMode.GEMINI_CLOUD) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !useLiteModel,
                            onClick = { useLiteModel = false },
                            label = { Text("Studio: ${appConfig.primaryTtsModel}", maxLines = 1) },
                            leadingIcon = { Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            ),
                            modifier = Modifier.testTag("studio_model_primary")
                        )
                        FilterChip(
                            selected = useLiteModel,
                            onClick = { useLiteModel = true },
                            label = { Text("Lite: ${appConfig.secondaryTtsModel}", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            ),
                            modifier = Modifier.testTag("studio_model_lite")
                        )
                    }
                }
            }
        }

        // Interactive Voice Audition Lab Card
        item {
            Surface(
                color = StudioSurfaceElevated,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MasteringAmber.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = MasteringAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.banglaTestSuite, style = MaterialTheme.typography.titleSmall, color = MasteringAmber)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = testLanguage == "BN",
                                onClick = { testLanguage = "BN" },
                                label = { Text("বাংলা") },
                                modifier = Modifier.testTag("audition_lang_bn")
                            )
                            FilterChip(
                                selected = testLanguage == "EN",
                                onClick = { testLanguage = "EN" },
                                label = { Text("EN") },
                                modifier = Modifier.testTag("audition_lang_en")
                            )
                        }
                    }

                    // Sample Selector or Custom Audition Text
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (testLanguage == "BN") {
                            VoiceCatalog.banglaTestSamples.indices.forEach { idx ->
                                FilterChip(
                                    selected = !useCustomText && selectedSampleIdx == idx,
                                    onClick = {
                                        useCustomText = false
                                        selectedSampleIdx = idx
                                    },
                                    label = { Text("Test ${idx + 1}") },
                                    modifier = Modifier.testTag("audition_sample_${idx + 1}")
                                )
                            }
                        } else {
                            FilterChip(
                                selected = !useCustomText,
                                onClick = { useCustomText = false },
                                label = { Text("Broadcast Sample") }
                            )
                        }
                        FilterChip(
                            selected = useCustomText,
                            onClick = { useCustomText = true },
                            label = { Text("Custom Text") },
                            modifier = Modifier.testTag("audition_custom_toggle")
                        )
                    }

                    if (useCustomText) {
                        OutlinedTextField(
                            value = customText,
                            onValueChange = { customText = it },
                            label = { Text("Custom Audition Script (Bangla or English)") },
                            placeholder = { Text("Type any line to test voices with live controls...") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("audition_custom_input")
                        )
                    } else {
                        Text(
                            text = auditionText,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = bodyFontForText(auditionText)),
                            color = TextPrimary
                        )
                        Text(
                            text = if (testLanguage == "BN") activeSamplePair.second else "English broadcast clarity & warmth check",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    // Emotional Style & Delivery Controls (Gemini SpeechMetadata)
                    Text(
                        text = "Emotional Style & Delivery (Gemini SpeechMetadata)",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VoiceCatalog.emotionalStyles.forEach { emo ->
                            FilterChip(
                                selected = selectedEmotion == emo,
                                onClick = { selectedEmotion = emo },
                                label = { Text(emo, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = ElectricCyan
                                ),
                                modifier = Modifier.testTag("audition_emotion_${emo.lowercase()}")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = deliveryDirection,
                        onValueChange = { deliveryDirection = it },
                        label = { Text("Delivery Direction (metadata only, not spoken)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audition_direction_input")
                    )

                    // Speed & Pitch Sliders (Studio DSP / Device TTS)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Speed: ${String.format(Locale.US, "%.2fx", speechRate)}  •  Pitch: ${String.format(Locale.US, "%+.1f st", pitchShift)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                            if (speechRate != 1.0 || pitchShift != 0.0 || selectedEmotion != "Warm") {
                                TextButton(
                                    onClick = {
                                        speechRate = 1.0
                                        pitchShift = 0.0
                                        selectedEmotion = "Warm"
                                        deliveryDirection = "Clear studio broadcast delivery"
                                    }
                                ) {
                                    Text("Reset", color = MasteringAmber)
                                }
                            }
                        }
                        Text(
                            text = "Applied via studio DSP on Gemini TTS audio or natively on Device Preview TTS.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Slider(
                            value = speechRate.toFloat(),
                            onValueChange = { speechRate = it.toDouble() },
                            valueRange = 0.7f..1.4f,
                            colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
                            modifier = Modifier.testTag("audition_speed_slider")
                        )
                        Slider(
                            value = pitchShift.toFloat(),
                            onValueChange = { pitchShift = it.toDouble() },
                            valueRange = -4f..4f,
                            colors = SliderDefaults.colors(thumbColor = MasteringAmber, activeTrackColor = MasteringAmber),
                            modifier = Modifier.testTag("audition_pitch_slider")
                        )
                    }
                }
            }
        }

        // Gender & Preset Category Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceCatalog.genderFilters.forEach { gender ->
                        FilterChip(
                            selected = selectedGender == gender,
                            onClick = { selectedGender = gender },
                            label = { Text(gender, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            ),
                            modifier = Modifier.testTag("voice_filter_gender_${gender.lowercase()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceCatalog.presetCategories.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = { selectedPreset = preset },
                            label = { Text(preset, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            ),
                            modifier = Modifier.testTag("voice_filter_preset_${preset.lowercase().replace(' ', '_')}")
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Showing ${filteredVoices.size} of ${VoiceCatalog.voices.size} voices",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        items(filteredVoices, key = { it.id }) { voice ->
            val previewText = when {
                useCustomText && customText.isNotBlank() -> customText.trim()
                testLanguage == "BN" -> activeSamplePair.first
                else -> "Welcome to AudioVerse AI Studio. I am ${voice.displayName}, ready for your next podcast or drama."
            }
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = ElectricCyan)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${voice.displayName} • ${voice.gender} • ${voice.pitchProfile}",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(color = CyanContainer, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = voice.presetCategory,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = voice.style,
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalEmerald
                            )
                        }
                        Text(
                            text = voice.characterSuitability,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "${voice.accentHint} • ${voice.supportedLanguages.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    IconButton(
                        onClick = {
                            onPreviewVoice(
                                voice,
                                previewText,
                                testLanguage,
                                speechRate,
                                pitchShift,
                                selectedEmotion,
                                deliveryDirection,
                                useLiteModel
                            )
                        },
                        enabled = previewingVoiceId == null,
                        modifier = Modifier.testTag("preview_voice_${voice.id.lowercase()}")
                    ) {
                        if (previewingVoiceId == voice.id) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MasteringAmber)
                        } else {
                            Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.cd_preview_voice), tint = MasteringAmber)
                        }
                    }
                }
            }
        }
    }
}
