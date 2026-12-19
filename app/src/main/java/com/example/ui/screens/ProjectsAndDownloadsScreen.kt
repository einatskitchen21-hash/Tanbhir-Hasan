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
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.LocalStudioStrings
import com.example.model.ExportRecord
import com.example.model.Project
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MasteringAmber
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.bodyFontForText
import com.example.viewmodel.UiState

@Composable
fun ProjectsAndDownloadsScreen(
    projectsState: UiState<List<Project>>,
    exportsState: UiState<List<ExportRecord>>,
    onOpenProject: (Project) -> Unit,
    onDeleteProject: (String) -> Unit,
    onPlayExport: (ExportRecord) -> Unit,
    onDeleteExport: (ExportRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStudioStrings.current
    var tab by remember { mutableIntStateOf(0) }
    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val exports = (exportsState as? UiState.Success)?.data.orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBackground)
    ) {
        PrimaryTabRow(selectedTabIndex = tab, containerColor = StudioSurface, contentColor = ElectricCyan) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = { Text("My Projects (${projects.size})") },
                modifier = Modifier.testTag("projects_tab")
            )
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = { Text("${strings.downloadCenter} (${exports.size})") },
                modifier = Modifier.testTag("downloads_tab")
            )
        }

        if (tab == 0) {
            if (projects.isEmpty()) {
                StudioEmptyState(
                    icon = Icons.Filled.FolderOpen,
                    title = strings.noProjectsYet,
                    subtitle = strings.noProjectsTip
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(projects, key = { it.id }) { proj ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProjectRowCard(
                                project = proj,
                                onClick = { onOpenProject(proj) },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteProject(proj.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.cd_delete), tint = AlertCoral)
                            }
                        }
                    }
                }
            }
        } else {
            if (exports.isEmpty()) {
                StudioEmptyState(
                    icon = Icons.Filled.AudioFile,
                    title = "No exports yet",
                    subtitle = "Master a project to save WAV, M4A, or MP3 studio files here."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(exports, key = { it.id }) { exp ->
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
                                Icon(Icons.Filled.AudioFile, contentDescription = null, tint = MasteringAmber)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = exp.projectTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = bodyFontForText(exp.projectTitle)),
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${exp.format} • ${exp.sampleRate / 1000} kHz • ${formatDurationMs(exp.durationMs)} • ${exp.fileSizeBytes / 1024} KB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                                IconButton(onClick = { onPlayExport(exp) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.cd_play_pause), tint = ElectricCyan)
                                }
                                IconButton(onClick = { onDeleteExport(exp) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.cd_delete), tint = AlertCoral)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
