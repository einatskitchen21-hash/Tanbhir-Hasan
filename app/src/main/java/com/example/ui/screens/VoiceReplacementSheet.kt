package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import com.example.ai.VoiceCatalog
import com.example.localization.LocalStudioStrings
import com.example.model.Character
import com.example.model.DialogueSegment
import com.example.model.VoiceInfo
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
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceReplacementSheet(
    character: Character,
    allSegments: List<DialogueSegment>,
    previewingVoiceId: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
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
    onApply: (
        voice: VoiceInfo,
        speechRate: Double,
        pitchShift: Double,
        emotionProfile: String,
        speakingStyle: String,
        regenerateImmediately: Boolean
    ) -> Unit
) {
    val strings = LocalStudioStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var pickedVoice by remember(character) { mutableStateOf(VoiceCatalog.byId(character.voiceId)) }
    var genderFilter by remember { mutableStateOf("All") }
    var presetFilter by remember { mutableStateOf("All") }
    var speechRate by remember(character) { mutableDoubleStateOf(character.speechRate) }
    var pitchShift by remember(character) { mutableDoubleStateOf(character.pitchShift) }
    var emotionProfile by remember(character) {
        mutableStateOf(
            VoiceCatalog.emotionalStyles.firstOrNull {
                character.emotionProfile.contains(it, ignoreCase = true)
            } ?: character.emotionProfile.ifBlank { "Natural" }
        )
    }
    var deliveryStyle by remember(character) { mutableStateOf(character.speakingStyle) }

    val characterSegments = remember(character, allSegments) {
        allSegments.filter { it.characterId == character.id }.sortedBy { it.orderIndex }
    }
    val affectedCount = characterSegments.size
    val preservedCount = (allSegments.size - affectedCount).coerceAtLeast(0)
    val previewSampleLine = remember(character, characterSegments) {
        characterSegments.firstOrNull()?.text
            ?: if (character.language == "BN") "নমস্কার, আমি ${character.name}। অডিওভার্স স্টুডিওতে আপনাকে স্বাগতম।"
            else "Hello, I am ${character.name}, auditioning in AudioVerse AI Studio."
    }

    val filteredVoices = remember(genderFilter, presetFilter) {
        VoiceCatalog.voices.filter { v ->
            val genderOk = genderFilter == "All" || v.gender.equals(genderFilter, ignoreCase = true)
            val presetOk = presetFilter == "All" || v.presetCategory.equals(presetFilter, ignoreCase = true)
            genderOk && presetOk
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurfaceElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Voice Studio • ${character.name}",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = bodyFontForText(character.name)),
                color = TextPrimary
            )

            // Guarantee banner: exact dialogue preserved + selective regeneration
            Surface(
                color = EmeraldContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = SignalEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Preserves exact dialogue & scene order. Regenerates $affectedCount line(s) for ${character.name}; keeps $preservedCount other line(s) cached.",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = bodyFontForText(character.name)),
                        color = SignalEmerald
                    )
                }
            }

            // Gender Filter Chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceCatalog.genderFilters.forEach { g ->
                    FilterChip(
                        selected = genderFilter == g,
                        onClick = { genderFilter = g },
                        label = { Text(g, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("replace_gender_${g.lowercase()}")
                    )
                }
            }

            // Preset Category Filter Chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceCatalog.presetCategories.forEach { preset ->
                    FilterChip(
                        selected = presetFilter == preset,
                        onClick = { presetFilter = preset },
                        label = { Text(preset, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("replace_preset_${preset.lowercase().replace(' ', '_')}")
                    )
                }
            }

            // Authentic Gemini Voice List
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredVoices, key = { it.id }) { voice ->
                    val selected = pickedVoice.id == voice.id
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { pickedVoice = voice }
                            .testTag("replace_voice_item_${voice.id.lowercase()}"),
                        color = if (selected) CyanContainer else StudioSurface,
                        border = BorderStroke(1.dp, if (selected) ElectricCyan else StudioOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${voice.displayName} • ${voice.gender} (${voice.pitchProfile})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) ElectricCyan else TextPrimary
                                )
                                Text(
                                    text = "${voice.style} • ${voice.presetCategory}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Text(
                                    text = voice.characterSuitability,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    onPreviewVoice(
                                        voice,
                                        previewSampleLine,
                                        character.language,
                                        speechRate,
                                        pitchShift,
                                        emotionProfile,
                                        characterSegments.firstOrNull()?.direction ?: "Natural studio reading",
                                        deliveryStyle,
                                        character.name
                                    )
                                },
                                enabled = previewingVoiceId == null,
                                modifier = Modifier.testTag("replace_preview_${voice.id.lowercase()}")
                            ) {
                                if (previewingVoiceId == voice.id) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MasteringAmber
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_preview_voice),
                                        tint = MasteringAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Emotional Style & Delivery (Gemini SpeechMetadata)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            selected = emotionProfile.equals(emo, ignoreCase = true),
                            onClick = { emotionProfile = emo },
                            label = { Text(emo, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = deliveryStyle,
                    onValueChange = { deliveryStyle = it },
                    label = { Text("Delivery / Speaking Style (never spoken aloud)") },
                    placeholder = { Text("e.g., Measured Dhaka narration with calm warmth") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("replace_delivery_input")
                )
            }

            // Speaking Speed & Pitch Shift (Studio DSP / Device TTS)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Speaking Speed: ${String.format(Locale.US, "%.2fx", speechRate)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Studio DSP / Device TTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Slider(
                    value = speechRate.toFloat(),
                    onValueChange = { speechRate = it.toDouble() },
                    valueRange = 0.7f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = ElectricCyan, activeTrackColor = ElectricCyan),
                    modifier = Modifier.testTag("replace_speed_slider")
                )

                Text(
                    text = "Pitch Shift: ${String.format(Locale.US, "%+.1f st", pitchShift)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Slider(
                    value = pitchShift.toFloat(),
                    onValueChange = { pitchShift = it.toDouble() },
                    valueRange = -4f..4f,
                    colors = SliderDefaults.colors(thumbColor = MasteringAmber, activeTrackColor = MasteringAmber),
                    modifier = Modifier.testTag("replace_pitch_slider")
                )
            }

            // Preview Selected Voice on Character's Real Line
            OutlinedButton(
                onClick = {
                    onPreviewVoice(
                        pickedVoice,
                        previewSampleLine,
                        character.language,
                        speechRate,
                        pitchShift,
                        emotionProfile,
                        characterSegments.firstOrNull()?.direction ?: "Natural studio reading",
                        deliveryStyle,
                        character.name
                    )
                },
                enabled = previewingVoiceId == null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("replace_preview_selected_button")
            ) {
                if (previewingVoiceId == pickedVoice.id) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MasteringAmber)
                    Spacer(Modifier.width(8.dp))
                    Text("Generating preview...")
                } else {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MasteringAmber)
                    Spacer(Modifier.width(6.dp))
                    Text("Preview ${pickedVoice.displayName} on ${character.name}'s Line", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Two clear actions: Queue Only vs Apply & Regenerate Affected Lines
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        onApply(pickedVoice, speechRate, pitchShift, emotionProfile, deliveryStyle, false)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("apply_voice_queue_button")
                ) {
                    Text(strings.applyVoice, maxLines = 1)
                }
                Button(
                    onClick = {
                        onApply(pickedVoice, speechRate, pitchShift, emotionProfile, deliveryStyle, true)
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioVoid),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("apply_voice_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Apply & Regen ($affectedCount)", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}
