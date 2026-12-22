package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.LocalStudioStrings
import com.example.model.ExportRecord
import com.example.model.GenerationJob
import com.example.model.JobStatus
import com.example.model.Project
import com.example.model.ProjectMode
import com.example.model.UiLanguage
import com.example.model.UserProfile
import com.example.ui.components.BilingualLanguageChip
import com.example.ui.components.LiveWaveformBars
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioStatusBadge
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.ElectricCyan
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
import com.example.viewmodel.UiState

@Composable
fun HomeDashboardScreen(
    userProfileState: UiState<UserProfile?>,
    projectsState: UiState<List<Project>>,
    jobsState: UiState<List<GenerationJob>>,
    exportsState: UiState<List<ExportRecord>>,
    uiLanguage: UiLanguage,
    isProductionRunning: Boolean,
    productionStatusText: String,
    isUnlimitedCredits: Boolean = false,
    onToggleLanguage: () -> Unit,
    onQuickCreate: (ProjectMode) -> Unit,
    onOpenProject: (Project) -> Unit,
    onCancelJob: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStudioStrings.current
    val profile = (userProfileState as? UiState.Success)?.data
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val exports = (exportsState as? UiState.Success)?.data.orEmpty()
    val jobs = (jobsState as? UiState.Success)?.data.orEmpty()
    val activeJob = jobs.firstOrNull {
        it.statusEnum() in setOf(JobStatus.QUEUED, JobStatus.ANALYZING, JobStatus.GENERATING_AUDIO, JobStatus.MIXING, JobStatus.MASTERING)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = strings.studioHomeSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = bodyFontForText(strings.studioHomeSubtitle)),
                        color = TextSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                BilingualLanguageChip(
                    currentIsBangla = uiLanguage == UiLanguage.BN,
                    onToggle = onToggleLanguage
                )
            }
        }

        // Studio Hero Card with Metrics
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(StudioVoid.copy(alpha = 0.9f), StudioBackground.copy(alpha = 0.55f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = strings.studioHomeTitle.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                            Text(
                                text = profile?.displayName?.let { "Welcome, $it" } ?: "Ready to produce",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        LiveWaveformBars(
                            isPlaying = isProductionRunning,
                            modifier = Modifier
                                .width(64.dp)
                                .height(28.dp),
                            barCount = 9
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricGlassPill(
                            label = strings.creditsLabel,
                            value = if (isUnlimitedCredits) "∞" else (profile?.credits ?: 0L).toString(),
                            accent = if (isUnlimitedCredits) SignalEmerald else MasteringAmber,
                            modifier = Modifier.weight(1f)
                        )
                        MetricGlassPill(
                            label = strings.projectsLabel,
                            value = projects.size.toString(),
                            accent = ElectricCyan,
                            modifier = Modifier.weight(1f)
                        )
                        MetricGlassPill(
                            label = strings.exportsLabel,
                            value = exports.size.toString(),
                            accent = SignalEmerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Active Pipeline Job Banner
        if (isProductionRunning || activeJob != null) {
            item {
                Surface(
                    color = StudioSurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = productionStatusText.ifBlank { activeJob?.stageMessage ?: "Processing job..." },
                                style = MaterialTheme.typography.titleSmall,
                                color = ElectricCyan,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = onCancelJob,
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = MasteringAmber),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("cancel_active_job_button")
                            ) {
                                Text("Cancel", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        val pct = (activeJob?.progressPercent?.toFloat() ?: 35f) / 100f
                        LinearProgressIndicator(
                            progress = { pct.coerceIn(0.05f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = ElectricCyan,
                            trackColor = StudioOutline
                        )
                    }
                }
            }
        }

        // Quick Create Studio Tiles (2x2 with studio photography)
        item {
            Text(
                text = strings.quickCreateTitle,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = bodyFontForText(strings.quickCreateTitle)),
                color = TextPrimary
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PhotoActionCard(
                    title = strings.createPodcast,
                    subtitle = strings.createPodcastDesc,
                    icon = Icons.Filled.Mic,
                    imageRes = R.drawable.img_podcast_banner,
                    accent = ElectricCyan,
                    testTag = "quick_create_podcast",
                    onClick = { onQuickCreate(ProjectMode.PODCAST) },
                    modifier = Modifier.weight(1f)
                )
                PhotoActionCard(
                    title = strings.createDrama,
                    subtitle = strings.createDramaDesc,
                    icon = Icons.Filled.TheaterComedy,
                    imageRes = R.drawable.img_drama_banner,
                    accent = MasteringAmber,
                    testTag = "quick_create_drama",
                    onClick = { onQuickCreate(ProjectMode.DRAMA) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CompactActionCard(
                    title = strings.createStory,
                    subtitle = strings.createStoryDesc,
                    icon = Icons.Filled.AutoStories,
                    accent = StudioIndigo,
                    testTag = "quick_create_story",
                    onClick = { onQuickCreate(ProjectMode.STORY) },
                    modifier = Modifier.weight(1f)
                )
                CompactActionCard(
                    title = strings.createScript,
                    subtitle = strings.createScriptDesc,
                    icon = Icons.Filled.Description,
                    accent = SignalEmerald,
                    testTag = "quick_create_script",
                    onClick = { onQuickCreate(ProjectMode.SCRIPT) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recent Projects
        item {
            Text(
                text = strings.recentProjects,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = bodyFontForText(strings.recentProjects)),
                color = TextPrimary
            )
        }

        when (projectsState) {
            is UiState.Loading -> item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ElectricCyan)
            }
            is UiState.Error -> item {
                StudioEmptyState(
                    icon = Icons.Filled.GraphicEq,
                    title = "Sync notice",
                    subtitle = projectsState.message
                )
            }
            is UiState.Success -> {
                if (projects.isEmpty()) {
                    item {
                        StudioEmptyState(
                            icon = Icons.Filled.GraphicEq,
                            title = strings.noProjectsYet,
                            subtitle = strings.noProjectsTip,
                            action = {
                                Button(
                                    onClick = { onQuickCreate(ProjectMode.PODCAST) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = StudioVoid),
                                    modifier = Modifier.testTag("empty_create_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.createPodcast)
                                }
                            }
                        )
                    }
                } else {
                    items(projects.take(6), key = { it.id }) { project ->
                        ProjectRowCard(
                            project = project,
                            onClick = { onOpenProject(project) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricGlassPill(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = StudioVoid.copy(alpha = 0.65f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(text = value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = bodyFontForText(label)),
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PhotoActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    imageRes: Int,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(148.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, StudioVoid.copy(alpha = 0.92f))
                    )
                )
        )
        Surface(
            modifier = Modifier
                .padding(10.dp)
                .align(Alignment.TopStart),
            color = StudioVoid.copy(alpha = 0.68f),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(7.dp)
                    .size(18.dp)
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = bodyFontForText(title)),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = bodyFontForText(subtitle)),
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .testTag(testTag),
        color = StudioSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, StudioOutline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = bodyFontForText(title)),
                color = TextPrimary,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = bodyFontForText(subtitle)),
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ProjectRowCard(
    project: Project,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .testTag("project_item_${project.id}"),
        color = StudioSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, StudioOutline)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (project.modeEnum()) {
                        ProjectMode.PODCAST -> Icons.Filled.Mic
                        ProjectMode.DRAMA -> Icons.Filled.TheaterComedy
                        ProjectMode.STORY -> Icons.Filled.AutoStories
                        ProjectMode.SCRIPT -> Icons.Filled.Description
                    },
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = bodyFontForText(project.title)),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${project.modeEnum().label} • ${project.language} • ${project.characterCount} voices • ${formatDurationMs(project.totalDurationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1
                )
                Spacer(Modifier.height(6.dp))
                StudioStatusBadge(status = project.statusEnum())
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
