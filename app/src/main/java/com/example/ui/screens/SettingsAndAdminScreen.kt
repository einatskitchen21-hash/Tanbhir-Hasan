package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import com.example.BuildConfig
import com.example.R
import com.example.firebase.ensureAndReadAppCheckDebugToken
import com.example.localization.LocalStudioStrings
import com.example.model.AppConfig
import com.example.model.AudioLanguage
import com.example.model.BackendApiSpec
import com.example.model.PronunciationEntry
import com.example.model.UiLanguage
import com.example.model.UsageRecord
import com.example.model.UserProfile
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MasteringAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.bodyFontForText
import com.example.viewmodel.UiState

@Composable
fun SettingsAndAdminScreen(
    profileState: UiState<UserProfile?>,
    pronunciationState: UiState<List<PronunciationEntry>>,
    usageState: UiState<List<UsageRecord>>,
    uiLanguage: UiLanguage,
    appConfig: AppConfig,
    isAdmin: Boolean,
    onSetUiLanguage: (UiLanguage) -> Unit,
    onAddPronunciation: (term: String, hint: String, lang: AudioLanguage, notes: String) -> Unit,
    onDeletePronunciation: (String) -> Unit,
    onSaveAdminConfig: (AppConfig) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStudioStrings.current
    val profile = (profileState as? UiState.Success)?.data
    val entries = (pronunciationState as? UiState.Success)?.data.orEmpty()
    val usage = (usageState as? UiState.Success)?.data.orEmpty()

    var newTerm by remember { mutableStateOf("") }
    var newHint by remember { mutableStateOf("") }
    var newLang by remember { mutableStateOf(AudioLanguage.BN) }

    var adminPrimaryAnalysis by remember(appConfig) { mutableStateOf(appConfig.primaryAnalysisModel) }
    var adminPrimaryTts by remember(appConfig) { mutableStateOf(appConfig.primaryTtsModel) }
    var adminSecondaryTts by remember(appConfig) { mutableStateOf(appConfig.secondaryTtsModel) }
    var adminRegion by remember(appConfig) { mutableStateOf(appConfig.defaultCloudRegion) }
    val context = LocalContext.current
    var debugAppCheckToken by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isAdmin) {
        if (isAdmin && BuildConfig.DEBUG) {
            ensureAndReadAppCheckDebugToken(context) { token ->
                debugAppCheckToken = token
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings & Account", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
        }

        // Account & Credit Card
        item {
            Surface(color = StudioSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(profile?.displayName ?: "Creator", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Plan: ${if (isAdmin) "ADMIN" else (profile?.plan ?: "FREE")}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        Text(
                            text = if (isAdmin) "Credits: ∞ Unlimited" else "Credits: ${profile?.credits ?: 0}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isAdmin) SignalEmerald else MasteringAmber
                        )
                        if (!isAdmin) {
                            Text("Used: ${profile?.totalCreditsUsed ?: 0}", style = MaterialTheme.typography.labelMedium, color = SignalEmerald)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.uiLanguageLabel, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        FilterChip(
                            selected = uiLanguage == UiLanguage.EN,
                            onClick = { onSetUiLanguage(UiLanguage.EN) },
                            label = { Text("English") }
                        )
                        FilterChip(
                            selected = uiLanguage == UiLanguage.BN,
                            onClick = { onSetUiLanguage(UiLanguage.BN) },
                            label = { Text("বাংলা") }
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = stringResource(R.string.cd_sign_out), tint = AlertCoral)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.signOutLabel, color = AlertCoral)
                    }
                }
            }
        }

        // Pronunciation Dictionary
        item {
            Surface(color = StudioSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.pronunciationDict, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Applied before synthesis without altering original script text.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newTerm, onValueChange = { newTerm = it },
                            label = { Text("Word") }, singleLine = true, modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newHint, onValueChange = { newHint = it },
                            label = { Text("Pronunciation") }, singleLine = true, modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = newLang == AudioLanguage.BN, onClick = { newLang = AudioLanguage.BN }, label = { Text("BN") })
                            FilterChip(selected = newLang == AudioLanguage.EN, onClick = { newLang = AudioLanguage.EN }, label = { Text("EN") })
                        }
                        Button(
                            onClick = {
                                onAddPronunciation(newTerm, newHint, newLang, "")
                                newTerm = ""
                                newHint = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioVoid)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_add_entry))
                            Text(strings.saveLabel)
                        }
                    }
                }
            }
        }

        items(entries, key = { it.id }) { entry ->
            Surface(color = StudioSurfaceElevated, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${entry.term} → ${entry.phoneticHint}", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = bodyFontForText(entry.term)), color = TextPrimary)
                        Text(entry.language, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    IconButton(onClick = { onDeletePronunciation(entry.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.cd_delete), tint = AlertCoral)
                    }
                }
            }
        }

        // Admin Dashboard (owner role only)
        if (isAdmin) {
            item {
                Surface(
                    color = StudioSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MasteringAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MasteringAmber)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.adminDashboard, style = MaterialTheme.typography.titleMedium, color = MasteringAmber)
                        }
                        OutlinedTextField(value = adminPrimaryAnalysis, onValueChange = { adminPrimaryAnalysis = it }, label = { Text("Primary Analysis Model") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = adminPrimaryTts, onValueChange = { adminPrimaryTts = it }, label = { Text("Primary TTS Model") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = adminSecondaryTts, onValueChange = { adminSecondaryTts = it }, label = { Text("Secondary Lite TTS Model") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = adminRegion, onValueChange = { adminRegion = it }, label = { Text("Target Cloud Run Region (Bangladesh latency)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        if (BuildConfig.DEBUG) {
                            Surface(
                                color = StudioSurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("App Check Debug Token (for Gemini AI)", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                                    Text(
                                        text = debugAppCheckToken ?: "Generating token...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Add this token in Firebase Console → App Check → Apps → Manage debug tokens.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val tok = debugAppCheckToken
                                            if (!tok.isNullOrBlank()) {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("App Check Debug Token", tok))
                                                Toast.makeText(context, "App Check token copied!", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        enabled = !debugAppCheckToken.isNullOrBlank(),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("copy_appcheck_token_button")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = ElectricCyan)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Copy Debug Token", color = ElectricCyan)
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = {
                                onSaveAdminConfig(
                                    appConfig.copy(
                                        primaryAnalysisModel = adminPrimaryAnalysis.trim(),
                                        primaryTtsModel = adminPrimaryTts.trim(),
                                        secondaryTtsModel = adminSecondaryTts.trim(),
                                        defaultCloudRegion = adminRegion.trim()
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MasteringAmber, contentColor = StudioVoid),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("Update Backend Config", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        // Backend REST API Architecture Contract
        item {
            Surface(color = StudioSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, StudioOutline)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Architecture & API Contract", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Cloud Region Target: ${appConfig.defaultCloudRegion} (low latency to Bangladesh)", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Spacer(Modifier.height(4.dp))
                    BackendApiSpec.endpoints.forEach { ep ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${ep.method} ${ep.path}", style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.weight(1f))
                            Text(ep.status, style = MaterialTheme.typography.labelSmall, color = SignalEmerald)
                        }
                    }
                }
            }
        }

        // Recent Credit Ledger
        if (usage.isNotEmpty()) {
            item { Text("Credit & Refund Ledger", style = MaterialTheme.typography.titleMedium, color = TextPrimary) }
            items(usage.take(15), key = { it.id }) { rec ->
                Surface(color = StudioSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.reason, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            Text("${rec.action} • ${rec.modelId}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Text(
                            text = if (rec.creditsDelta >= 0) "+${rec.creditsDelta}" else "${rec.creditsDelta}",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (rec.creditsDelta >= 0) SignalEmerald else MasteringAmber
                        )
                    }
                }
            }
        }
    }
}
