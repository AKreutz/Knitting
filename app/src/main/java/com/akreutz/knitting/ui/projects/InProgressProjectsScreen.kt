package com.akreutz.knitting.ui.projects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akreutz.knitting.R
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.ProjectTracking
import com.akreutz.knitting.ui.theme.Spacing

@Composable
fun InProgressProjectsScreen(
    modifier: Modifier = Modifier,
    viewModel: ProjectsViewModel = viewModel(),
) {
    val projects by viewModel.projects.collectAsState()
    val trackingByProject by viewModel.trackingByProject.collectAsState()
    val inProgress = projects.filter { it.status == ProjectStatus.InProgress }
    var projectToResetId by rememberSaveable { mutableStateOf<Long?>(null) }
    val projectToReset = inProgress.firstOrNull { it.id == projectToResetId }

    var projectToFinishId by rememberSaveable { mutableStateOf<Long?>(null) }
    val projectToFinish = inProgress.firstOrNull { it.id == projectToFinishId }

    if (projectToFinish != null) {
        FinishProjectDialog(
            projectName = projectToFinish.name,
            onDismiss = { projectToFinishId = null },
            onConfirm = {
                viewModel.setStatus(projectToFinish, ProjectStatus.Finished)
                projectToFinishId = null
            },
        )
    }

    if (projectToReset != null) {
        ResetProjectDialog(
            projectName = projectToReset.name,
            onDismiss = { projectToResetId = null },
            onConfirm = {
                viewModel.setStatus(projectToReset, ProjectStatus.Created)
                projectToResetId = null
            },
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (inProgress.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.FormatListNumbered,
                title = stringResource(R.string.in_progress_empty),
                hint = stringResource(R.string.in_progress_empty_hint),
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                items(inProgress, key = { it.id }) { project ->
                    InProgressProjectCard(
                        tracking = trackingByProject[project.id] ?: ProjectTracking(project, emptyList()),
                        modifier = Modifier.animateItem(),
                        onCountStep = viewModel::stepCount,
                        onPatternRowStep = viewModel::stepPatternRow,
                        onSelectPart = { viewModel.selectPart(project, it) },
                        onResetClick = { projectToResetId = project.id },
                        onFinishClick = { projectToFinishId = project.id },
                    )
                }
            }
        }
    }
}
