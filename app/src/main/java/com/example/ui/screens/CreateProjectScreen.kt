package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.LocalStudioStrings
import com.example.model.AppConfig
import com.example.model.AudioLanguage
import com.example.model.ProductionMode
import com.example.model.ProjectMode
import com.example.model.SourceType
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MasteringAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.bodyFontForText

@Composable
fun CreateProjectScreen(
    initialMode: ProjectMode,
    appConfig: AppConfig,
    isAnalyzing: Boolean,
    analysisStreamPreview: String,
    isExtractingDoc: Boolean,
    isUnlimitedCredits: Boolean = false,
    onDetectLanguage: (String) -> AudioLanguage,
    onExtractDocument: (Uri, (String, SourceType, String) -> Unit) -> Unit,
    onAnalyzeAndCreate: (
        title: String,
        mode: ProjectMode,
        language: AudioLanguage,
        productionMode: ProductionMode,
        sourceType: SourceType,
        sourceText: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStudioStrings.current
    var title by remember { mutableStateOf("") }
    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var language by remember { mutableStateOf(AudioLanguage.BILINGUAL) }
    var productionMode by remember { mutableStateOf(ProductionMode.CINEMATIC) }
    var sourceType by remember { mutableStateOf(SourceType.TEXT) }
    var sourceText by remember { mutableStateOf("") }

    // Zero-permission Android document picker (Play Policy compliant).
    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onExtractDocument(uri) { extractedText, type, inferredTitle ->
                sourceText = extractedText
                sourceType = type
                if (title.isBlank()) title = inferredTitle
                language = onDetectLanguage(extractedText)
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ElectricCyan,
        unfocusedBorderColor = StudioOutline,
        focusedContainerColor = StudioSurface,
        unfocusedContainerColor = StudioSurface,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = ElectricCyan,
        unfocusedLabelColor = TextMuted
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = strings.quickCreateTitle,
            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = bodyFontForText(strings.quickCreateTitle)),
            color = TextPrimary
        )

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Production Title") },
            placeholder = { Text("e.g., Dhaka Midnight Mystery Ep. 1") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("create_title_input")
        )

        // Production Type Selector
        Text("Format", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ProjectMode.entries.forEach { option ->
                FilterChip(
                    selected = mode == option,
                    onClick = { mode = option },
                    label = { Text(option.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("mode_chip_${option.name.lowercase()}")
                )
            }
        }

        // Language Selection + Auto-detect
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Audio Language", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            OutlinedButton(
                onClick = {
                    if (sourceText.isNotBlank()) language = onDetectLanguage(sourceText)
                },
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("auto_detect_lang_button")
            ) {
                Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Auto-detect", style = MaterialTheme.typography.labelSmall)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AudioLanguage.entries.forEach { option ->
                FilterChip(
                    selected = language == option,
                    onClick = { language = option },
                    label = { Text(option.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("lang_chip_${option.name.lowercase()}")
                )
            }
        }

        // Output Mode: Voice Only vs Cinematic
        Text("Audio Mode", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProductionMode.entries.forEach { option ->
                FilterChip(
                    selected = productionMode == option,
                    onClick = { productionMode = option },
                    label = {
                        Text(if (option == ProductionMode.VOICE_ONLY) strings.voiceOnlyMode else strings.cinematicMode)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = ElectricCyan
                    ),
                    modifier = Modifier.testTag("prod_mode_${option.name.lowercase()}")
                )
            }
        }

        // Document Import (TXT, PDF OCR, DOCX)
        OutlinedButton(
            onClick = {
                docPicker.launch(
                    arrayOf(
                        "text/plain",
                        "application/pdf",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    )
                )
            },
            enabled = !isExtractingDoc && !isAnalyzing,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MasteringAmber.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("import_document_button")
        ) {
            if (isExtractingDoc) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MasteringAmber, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Extracting / OCR...", color = MasteringAmber)
            } else {
                Icon(Icons.Filled.UploadFile, contentDescription = stringResource(R.string.cd_pick_document), tint = MasteringAmber)
                Spacer(Modifier.width(8.dp))
                Text(strings.importDocument, color = MasteringAmber)
            }
        }

        OutlinedTextField(
            value = sourceText,
            onValueChange = {
                sourceText = it
                sourceType = SourceType.TEXT
            },
            label = {
                Text(
                    when (mode) {
                        ProjectMode.PODCAST -> "Podcast Topic or Outline (Bangla / English)"
                        ProjectMode.DRAMA -> "Story or Scene Brief (Bangla / English)"
                        ProjectMode.STORY -> "Story Text or Extracted Document"
                        ProjectMode.SCRIPT -> "Dialogue Script (Exact Lines Preserved)"
                    }
                )
            },
            placeholder = {
                Text("Paste Bangla (বাংলা), English, or mixed dialogue here — or load a sample below.")
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = bodyFontForText(sourceText)),
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            minLines = 6,
            maxLines = 14,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("source_text_input")
        )

        // Helpful bilingual quick-start sample chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    title = "রাতের শেষ ট্রেন"
                    mode = ProjectMode.SCRIPT
                    language = AudioLanguage.BN
                    sourceType = SourceType.TEXT
                    sourceText = """
                        [দৃশ্য ১: কমলাপুর রেলস্টেশন, রাত বারোটা। ঝুম বৃষ্টি ও দূরবর্তী বজ্রপাতের শব্দ।]
                        সূত্রধার: রাত বারোটা পেরিয়ে গেছে। কমলাপুর স্টেশনের চার নম্বর প্ল্যাটফর্মে তখনও ঝুম বৃষ্টি পড়ছে।
                        আরিফ (উদ্বিগ্ন হয়ে ঘড়ি দেখে): এই যে, আপনিও কি শেষ ট্রেনটার জন্য অপেক্ষা করছেন?
                        মীরা (নরম কিন্তু ক্লান্ত কণ্ঠে): হ্যাঁ, কিন্তু এই বৃষ্টির মধ্যে মনে হচ্ছে আজ আর ট্রেনটা আসবে না।
                        বৃদ্ধ স্টেশনমাস্টার (গম্ভীর স্বরে, লণ্ঠন হাতে এগিয়ে এসে): সাবধান! এই প্ল্যাটফর্মে বারোটার পর যে ট্রেন থামে, তার কোনো গন্তব্য নেই!

                        [দৃশ্য ২: স্টেশনের পুরনো ঘড়ির নিচে, এক মিনিট পর। ট্রেনের হুইসেল শোনা যায়।]
                        সূত্রধার: ঠিক তখনই কুয়াশা ভেদ করে দূর থেকে ভেসে এল অদ্ভুত এক হুইসেলের শব্দ।
                        মীরা (ভয়ে ফিসফিস করে): আরিফ ভাই, শুনছেন? সত্যিই তো একটা ট্রেন আসছে!
                        আরিফ (দৃঢ় কণ্ঠে): ভয় পাবেন না, আমার সাথেই থাকুন।
                    """.trimIndent()
                },
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("sample_bn_drama_button")
            ) {
                Text("Sample: বাংলা নাটক", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(
                onClick = {
                    title = "Future of AI Voices"
                    mode = ProjectMode.PODCAST
                    language = AudioLanguage.BILINGUAL
                    sourceType = SourceType.TEXT
                    sourceText = "A friendly bilingual podcast between Rafi and Tanha discussing how AI voice technology helps creators in Bangladesh produce audiobooks and podcasts in natural Bangla and English."
                },
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("sample_bilingual_podcast_button")
            ) {
                Text("Sample: Bilingual Podcast", style = MaterialTheme.typography.labelSmall)
            }
        }

        // Credit estimate & Gemini model pill
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, StudioOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "Engine: ${appConfig.primaryAnalysisModel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = if (isUnlimitedCredits) {
                            "Failover: ${appConfig.fallbackAnalysisModel} • Owner Unlimited"
                        } else {
                            "Failover: ${appConfig.fallbackAnalysisModel} • Auto-refund on error"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Text(
                    text = if (isUnlimitedCredits) "∞ Free" else "${appConfig.analysisCostCredits} cr",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isUnlimitedCredits) SignalEmerald else MasteringAmber,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Button(
            onClick = { onAnalyzeAndCreate(title, mode, language, productionMode, sourceType, sourceText) },
            enabled = !isAnalyzing && sourceText.isNotBlank(),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioVoid),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("analyze_script_button")
        ) {
            if (isAnalyzing) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = StudioVoid, strokeWidth = 2.5.dp)
                Spacer(Modifier.width(10.dp))
                Text("Analyzing with Gemini...", fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.analyzeWithGemini, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }

        if (isAnalyzing && analysisStreamPreview.isNotBlank()) {
            Surface(
                color = StudioVoid,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("LIVE STRUCTURED STREAM", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = analysisStreamPreview.takeLast(320),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
