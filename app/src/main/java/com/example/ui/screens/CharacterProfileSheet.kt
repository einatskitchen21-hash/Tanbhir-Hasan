package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.VoiceCatalog
import com.example.localization.LocalStudioStrings
import com.example.model.AudioLanguage
import com.example.model.Character
import com.example.model.CharacterAgeCategory
import com.example.model.CharacterGender
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MasteringAmber
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.bodyFontForText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterProfileEditSheet(
    character: Character,
    onDismiss: () -> Unit,
    onSave: (Character) -> Unit
) {
    val strings = LocalStudioStrings.current
    var name by remember(character) { mutableStateOf(character.name) }
    var role by remember(character) { mutableStateOf(character.role) }
    var isNarrator by remember(character) { mutableStateOf(character.isNarrator) }
    var genderHint by remember(character) { mutableStateOf(character.genderHint) }
    var ageCategory by remember(character) { mutableStateOf(character.ageCategory) }
    var language by remember(character) { mutableStateOf(character.language) }
    var personality by remember(character) { mutableStateOf(character.personality) }
    var speakingStyle by remember(character) { mutableStateOf(character.speakingStyle) }
    var emotionProfile by remember(character) { mutableStateOf(character.emotionProfile) }
    var description by remember(character) { mutableStateOf(character.description) }
    var presetCategory by remember(character) { mutableStateOf(character.presetCategory) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = StudioSurfaceElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Edit Character Profile",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
            Text(
                text = "Updates apply to voice casting & speech metadata without altering exact spoken dialogue.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Character Name") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = bodyFontForText(name)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_char_name")
            )

            OutlinedTextField(
                value = role,
                onValueChange = { role = it },
                label = { Text("Role (e.g., Protagonist, সূত্রধার, Stationmaster)") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = bodyFontForText(role)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_char_role")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Narrator / Voiceover", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text("Marks this character for narration segments", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
                Switch(
                    checked = isNarrator,
                    onCheckedChange = { isNarrator = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = StudioVoid, checkedTrackColor = MasteringAmber),
                    modifier = Modifier.testTag("edit_char_narrator_switch")
                )
            }

            Text("Gender Hint", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CharacterGender.entries.forEach { g ->
                    FilterChip(
                        selected = genderHint.equals(g.name, ignoreCase = true),
                        onClick = { genderHint = g.name },
                        label = { Text(g.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        )
                    )
                }
            }

            Text("Age Category", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CharacterAgeCategory.entries.forEach { age ->
                    FilterChip(
                        selected = ageCategory.equals(age.name, ignoreCase = true),
                        onClick = { ageCategory = age.name },
                        label = { Text(age.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        )
                    )
                }
            }

            Text("Primary Language", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AudioLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = language.equals(lang.name, ignoreCase = true),
                        onClick = { language = lang.name },
                        label = { Text(lang.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        )
                    )
                }
            }

            OutlinedTextField(
                value = personality,
                onValueChange = { personality = it },
                label = { Text("Personality Traits") },
                placeholder = { Text("e.g., Cautious, empathetic, sharp observer") },
                maxLines = 2,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = bodyFontForText(personality)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_char_personality")
            )

            OutlinedTextField(
                value = speakingStyle,
                onValueChange = { speakingStyle = it },
                label = { Text("Speaking Style & Cadence") },
                placeholder = { Text("e.g., Measured theatrical Dhaka Bangla, calm whisper") },
                maxLines = 2,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = bodyFontForText(speakingStyle)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_char_speaking_style")
            )

            OutlinedTextField(
                value = emotionProfile,
                onValueChange = { emotionProfile = it },
                label = { Text("Emotion Range") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Character Bio / Context") },
                minLines = 2,
                maxLines = 3,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = bodyFontForText(description)),
                modifier = Modifier.fillMaxWidth()
            )

            Text("Voice Preset Category", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceCatalog.presetCategories.filter { it != "All" }.forEach { preset ->
                    FilterChip(
                        selected = presetCategory.equals(preset, ignoreCase = true),
                        onClick = { presetCategory = preset },
                        label = { Text(preset) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = ElectricCyan
                        )
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) { Text(strings.cancelLabel) }
                Button(
                    onClick = {
                        onSave(
                            character.copy(
                                name = name.trim().ifBlank { character.name },
                                role = role.trim().ifBlank { "Speaker" },
                                isNarrator = isNarrator,
                                genderHint = genderHint,
                                ageCategory = ageCategory,
                                language = language,
                                personality = personality.trim(),
                                speakingStyle = speakingStyle.trim(),
                                emotionProfile = emotionProfile.trim().ifBlank { "Natural" },
                                description = description.trim(),
                                presetCategory = presetCategory
                            )
                        )
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioVoid),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_char_profile_button")
                ) { Text(strings.saveLabel, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
