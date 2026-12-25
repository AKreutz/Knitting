package com.akreutz.knitting.ui.projects

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.lifecycle.viewmodel.compose.viewModel
import com.akreutz.knitting.R
import com.akreutz.knitting.data.FormStep
import com.akreutz.knitting.data.NewPart
import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.ProjectStatus
import com.akreutz.knitting.data.MAX_PROJECT_COLORS
import com.akreutz.knitting.data.projectRevision
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.stitchCounts
import com.akreutz.knitting.ui.theme.KnittingTheme
import com.akreutz.knitting.ui.theme.Spacing
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.TimeUnit

@Composable
fun ProjectsScreen(
    modifier: Modifier = Modifier,
    onProjectStarted: () -> Unit = {},
    viewModel: ProjectsViewModel = viewModel(),
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val projects by viewModel.projects.collectAsState()
    val stepsByProject by viewModel.stepsByProject.collectAsState()
    val partsByProject by viewModel.partsByProject.collectAsState()
    val colorsByProject by viewModel.colorsByProject.collectAsState()
    val sort by viewModel.sort.collectAsState()
    val sortedProjects = remember(projects, sort) { projects.sortedWith(sort.comparator()) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var projectToStartId by rememberSaveable { mutableStateOf<Long?>(null) }
    val projectToStart = projects.firstOrNull { it.id == projectToStartId }
    var projectToDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    val projectToDelete = projects.firstOrNull { it.id == projectToDeleteId }
    var projectToEditId by rememberSaveable { mutableStateOf<Long?>(null) }
    var projectToCombineId by rememberSaveable { mutableStateOf<Long?>(null) }
    val projectToCombine = projects.firstOrNull { it.id == projectToCombineId }
    val projectToEdit = projects.firstOrNull { it.id == projectToEditId }
    // The revision the form opened with, so saving can be refused when the browser changed the project since.
    val editRevision = rememberSaveable(projectToEditId) {
        projectToEdit?.let {
            projectRevision(
                it, partsByProject[it.id].orEmpty(), stepsByProject[it.id].orEmpty(), colorsByProject[it.id].orEmpty(),
            )
        }.orEmpty()
    }
    // The projects whose steps the project form can copy, each with its parts that have steps.
    val projectsWithSteps = projects.mapNotNull { project ->
        val steps = stepsByProject[project.id].orEmpty().groupBy { it.partId }
        val parts = partsByProject[project.id].orEmpty().mapNotNull { part -> steps[part.id]?.let { part to it } }
        parts.takeIf { it.isNotEmpty() }?.let { CopySource(project, it, colorsByProject[project.id].orEmpty()) }
    }

    ProjectsContent(
        projects = sortedProjects,
        stepsByProject = stepsByProject,
        partsByProject = partsByProject,
        colorsByProject = colorsByProject,
        onAddClick = { showAddDialog = true },
        onProjectStartClick = { projectToStartId = it.id },
        onProjectEditClick = { projectToEditId = it.id },
        onProjectDuplicateClick = {
            viewModel.duplicateProject(it, resources.getString(R.string.project_copy_name, it.name))
        },
        onProjectCombineClick = { projectToCombineId = it.id },
        modifier = modifier,
    )

    if (projectToCombine != null) {
        CombineProjectsDialog(
            project = projectToCombine,
            others = projects.filter { it.id != projectToCombine.id }
                .map { it to stepsByProject[it.id].orEmpty().size },
            onDismiss = { projectToCombineId = null },
            onConfirm = { name, others ->
                viewModel.combineProjects(projectToCombine, others, name) { combined ->
                    if (combined) {
                        projectToCombineId = null
                    } else {
                        val message = resources.getString(R.string.combine_too_many_colors, MAX_PROJECT_COLORS)
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                }
            },
        )
    }

    if (projectToDelete != null) {
        DeleteProjectDialog(
            projectName = projectToDelete.name,
            onDismiss = { projectToDeleteId = null },
            onConfirm = {
                viewModel.deleteProject(projectToDelete)
                projectToDeleteId = null
            },
        )
    }

    if (projectToStart != null) {
        StartProjectDialog(
            projectName = projectToStart.name,
            onDismiss = { projectToStartId = null },
            onConfirm = {
                viewModel.setStatus(projectToStart, ProjectStatus.InProgress)
                projectToStartId = null
                onProjectStarted()
            },
        )
    }

    if (projectToEdit != null) {
        AddProjectDialog(
            initialName = projectToEdit.name,
            initialDescription = projectToEdit.description.orEmpty(),
            existingParts = partsByProject[projectToEdit.id].orEmpty(),
            existingSteps = stepsByProject[projectToEdit.id].orEmpty(),
            existingColors = colorsByProject[projectToEdit.id].orEmpty(),
            otherProjects = projectsWithSteps.filter { it.project.id != projectToEdit.id },
            titleRes = R.string.edit_project_title,
            confirmRes = R.string.save,
            onDismiss = { projectToEditId = null },
            onDelete = {
                projectToDeleteId = projectToEdit.id
                projectToEditId = null
            },
            onConfirm = { name, description, colors, parts, removedParts, removedSteps ->
                viewModel.editProject(
                    projectToEdit, name, description, colors, parts, removedParts, removedSteps, editRevision,
                ) { saved ->
                    if (saved) {
                        projectToEditId = null
                    } else {
                        Toast.makeText(context, R.string.edit_project_changed_elsewhere, Toast.LENGTH_LONG).show()
                    }
                }
            },
        )
    }

    if (showAddDialog) {
        AddProjectDialog(
            otherProjects = projectsWithSteps,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, description, colors, parts, _, _ ->
                val newParts = parts.map { part ->
                    NewPart(part.name, part.count, part.steps.map { (it as FormStep.Added).step })
                }
                viewModel.addProject(name, description, colors, newParts)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun ProjectsContent(
    projects: List<Project>,
    stepsByProject: Map<Long, List<Step>>,
    partsByProject: Map<Long, List<Part>>,
    onAddClick: () -> Unit,
    onProjectStartClick: (Project) -> Unit,
    onProjectEditClick: (Project) -> Unit,
    onProjectDuplicateClick: (Project) -> Unit,
    modifier: Modifier = Modifier,
    onProjectCombineClick: (Project) -> Unit = {},
    colorsByProject: Map<Long, List<ProjectColor>> = emptyMap(),
) {
    val listState = rememberLazyListState()
    // The FAB shrinks to an icon once the list scrolls away from the top.
    val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    val grouped = projects.groupBy { it.status }
    // The names of the folded sections; finished projects start folded away so the list stays short.
    var collapsedSections by rememberSaveable { mutableStateOf(listOf(ProjectStatus.Finished.name)) }

    Box(modifier = modifier.fillMaxSize()) {
        if (projects.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Checkroom,
                title = stringResource(R.string.projects_empty),
                hint = stringResource(R.string.projects_empty_hint),
                modifier = Modifier.align(Alignment.Center),
            )
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = Spacing.lg,
                    top = Spacing.lg,
                    end = Spacing.lg,
                    bottom = Spacing.fabClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                PROJECT_SECTIONS.forEach { status ->
                    val sectionProjects = grouped[status].orEmpty()
                    if (sectionProjects.isEmpty()) return@forEach
                    val sectionExpanded = status.name !in collapsedSections
                    item(key = "section-${status.name}") {
                        SectionHeader(
                            status = status,
                            count = sectionProjects.size,
                            expanded = sectionExpanded,
                            onClick = {
                                collapsedSections = if (sectionExpanded) {
                                    collapsedSections + status.name
                                } else {
                                    collapsedSections - status.name
                                }
                            },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (sectionExpanded) {
                        items(sectionProjects, key = { it.id }) { project ->
                            ProjectCard(
                                project = project,
                                steps = stepsByProject[project.id].orEmpty(),
                                parts = partsByProject[project.id].orEmpty(),
                                colors = colorsByProject[project.id].orEmpty(),
                                modifier = Modifier.animateItem(),
                                onStartClick = { onProjectStartClick(project) },
                                onEditClick = { onProjectEditClick(project) },
                                onDuplicateClick = { onProjectDuplicateClick(project) },
                                // Combining needs another project to combine with.
                                onCombineClick = if (projects.size > 1) ({ onProjectCombineClick(project) }) else null,
                            )
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onAddClick,
            expanded = fabExpanded,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.new_project)) },
            shape = FloatingActionButtonDefaults.extendedFabShape,
            // Two-toned like the current-step panel: the split brush replaces the flat container color.
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            // The button's own shadow would show through its transparent container as a pale box, so it is
            // flat and the shadow is drawn here, behind the brush.
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Spacing.lg)
                .shadow(6.dp, FloatingActionButtonDefaults.extendedFabShape)
                .background(
                    diagonalSplitBrush(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary),
                    FloatingActionButtonDefaults.extendedFabShape,
                ),
        )
    }
}

@Composable
internal fun ProjectCard(
    project: Project,
    modifier: Modifier = Modifier,
    steps: List<Step> = emptyList(),
    parts: List<Part> = emptyList(),
    colors: List<ProjectColor> = emptyList(),
    onStartClick: (() -> Unit)? = null,
    onEditClick: (() -> Unit)? = null,
    onDuplicateClick: (() -> Unit)? = null,
    onCombineClick: (() -> Unit)? = null,
) {
    // Folded, the card shows only its name, status and dates; tapping it shows the rest.
    var expanded by rememberSaveable(project.id) { mutableStateOf(false) }
    Card(onClick = { expanded = !expanded }, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium) {
        // The strip's color mirrors the status chip so a card's progress reads at a glance. It is
        // drawn behind the content rather than measured, so it follows the card while it animates.
        val accentColor = project.status.accentColor()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(accentColor, size = Size(Spacing.accentStrip.toPx(), size.height))
                }
                .padding(start = Spacing.accentStrip + Spacing.lg, top = Spacing.sm, end = Spacing.lg, bottom = Spacing.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = if (expanded) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val canEdit = onEditClick != null
                if (canEdit || onDuplicateClick != null || onCombineClick != null) {
                    var menuExpanded by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.project_actions),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            if (canEdit) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.edit_project_title)) },
                                    leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onEditClick?.invoke()
                                    },
                                )
                            }
                            if (onDuplicateClick != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.duplicate_project)) },
                                    leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onDuplicateClick()
                                    },
                                )
                            }
                            if (onCombineClick != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.combine_projects)) },
                                    leadingIcon = { Icon(Icons.Filled.MergeType, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onCombineClick()
                                    },
                                )
                            }
                        }
                    }
                }
                StatusChip(status = project.status)
            }
            MetaLine(project)
            AnimatedVisibility(visible = expanded) {
                Column {
                    project.description?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = Spacing.xs),
                        )
                    }
                    if (steps.isNotEmpty()) {
                        var stepsExpanded by rememberSaveable(project.id) { mutableStateOf(false) }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(top = Spacing.md),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { stepsExpanded = !stepsExpanded }
                                .padding(vertical = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StepTypeStrip(steps, modifier = Modifier.weight(1f))
                            Text(
                                text = pluralStringResource(R.plurals.steps_count, steps.size, steps.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = Spacing.sm),
                            )
                            ExpandChevron(stepsExpanded)
                        }
                        AnimatedVisibility(visible = stepsExpanded) {
                            // Hung off a trunk line that starts at the summary line's left edge, like a file tree.
                            Column {
                                val stepsByPart = steps.groupBy { it.partId }
                                // A project in one piece lists its steps without a heading.
                                val showParts = parts.size > 1 || parts.any { it.name.isNotBlank() || it.count > 1 }
                                parts.forEach { part ->
                                    val partSteps = stepsByPart[part.id].orEmpty()
                                    if (showParts) {
                                        val partName = part.name.ifBlank { stringResource(R.string.part_unnamed) }
                                        Text(
                                            text = if (part.count > 1) stringResource(R.string.part_heading, partName, part.count) else partName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = Spacing.sm),
                                        )
                                    }
                                    val stitches = stitchCounts(partSteps)
                                    partSteps.forEachIndexed { index, step ->
                                        StepRow(
                                            step = step,
                                            // Counting happens on the in-progress screen, not here.
                                            counter = null,
                                            onCountStep = null,
                                            colors = colors,
                                            branch = stepBranchAt(index, partSteps.size),
                                            stitches = stitches[step.id],
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (onStartClick != null && project.status == ProjectStatus.Created) {
                        Button(
                            onClick = onStartClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier.fillMaxWidth().padding(top = Spacing.md),
                        ) {
                            Text(stringResource(R.string.start_project_action))
                        }
                    }
                }
            }
        }
    }
}

/** The statuses the list is grouped by, in the order their sections appear. */
private val PROJECT_SECTIONS = listOf(ProjectStatus.InProgress, ProjectStatus.Created, ProjectStatus.Finished)

/** The heading of a status section: tapping it folds or unfolds the section's projects. */
@Composable
private fun SectionHeader(
    status: ProjectStatus,
    count: Int,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(start = Spacing.xs, top = Spacing.sm, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Spacing.md).background(status.accentColor(), CircleShape))
        Text(
            text = stringResource(status.labelRes()),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f).padding(start = Spacing.sm),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = Spacing.sm),
        )
        ExpandChevron(expanded, expandLabel = R.string.expand_section, collapseLabel = R.string.collapse_section)
    }
}

/**
 * The type icons of [steps] in order, as many as the available width holds. When they do not all
 * fit, room is kept at the end for a "+N" with the number of steps left out.
 */
@Composable
private fun StepTypeStrip(steps: List<Step>, modifier: Modifier = Modifier) {
    val iconSize = 24.dp
    val gap = Spacing.sm
    val labelStyle = MaterialTheme.typography.labelLarge
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        // Width of [count] icons followed by the "+N" for the rest, with a gap between each item.
        fun widthWithLabel(count: Int): Dp {
            val label = with(density) { textMeasurer.measure("+${steps.size - count}", labelStyle).size.width.toDp() }
            return (iconSize + gap) * count + label
        }
        val allFit = (iconSize + gap) * steps.size - gap <= maxWidth
        val shown = if (allFit) {
            steps.size
        } else {
            (steps.size - 1 downTo 1).firstOrNull { widthWithLabel(it) <= maxWidth } ?: 0
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            steps.take(shown).forEach { DuotoneIcon(it.type.icon(), iconSize = iconSize) }
            if (shown < steps.size) {
                Text(
                    text = "+${steps.size - shown}",
                    style = labelStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** One-line summary under the title: dates and the running day for in-progress projects. */
@Composable
private fun MetaLine(project: Project) {
    val formatter = DateFormat.getDateInstance(DateFormat.MEDIUM)
    val startedAt = project.startedAt
    val dayCount = if (project.status == ProjectStatus.InProgress && startedAt != null) {
        val days = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - startedAt).toInt() + 1
        stringResource(R.string.day_count, days)
    } else {
        null
    }
    val parts = listOfNotNull(
        startedAt?.let { stringResource(R.string.started_at, formatter.format(Date(it))) },
        project.completedAt?.let { stringResource(R.string.completed_at, formatter.format(Date(it))) },
        dayCount,
    )
    if (parts.isEmpty()) return
    Text(
        text = parts.joinToString(" · "),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.sm),
    )
}

@Composable
private fun StatusChip(
    status: ProjectStatus,
    modifier: Modifier = Modifier,
) {
    // Created stays outlined; the later statuses are filled so progress reads at a glance.
    val (container, content) = when (status) {
        ProjectStatus.Created -> Color.Transparent to MaterialTheme.colorScheme.onSurface
        ProjectStatus.InProgress -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        ProjectStatus.Finished -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
    }
    Surface(
        modifier = modifier,
        shape = AssistChipDefaults.shape,
        color = container,
        contentColor = content,
        border = if (status == ProjectStatus.Created) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        } else {
            null
        },
    ) {
        Text(
            text = stringResource(status.labelRes()),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = 6.dp),
        )
    }
}

@Composable
internal fun ProjectStatus.accentColor(): Color = when (this) {
    ProjectStatus.Created -> MaterialTheme.colorScheme.outlineVariant
    ProjectStatus.InProgress -> MaterialTheme.colorScheme.secondary
    ProjectStatus.Finished -> MaterialTheme.colorScheme.primary
}

@StringRes
private fun ProjectStatus.labelRes(): Int = when (this) {
    ProjectStatus.Created -> R.string.status_created
    ProjectStatus.InProgress -> R.string.status_in_progress
    ProjectStatus.Finished -> R.string.status_finished
}

@Preview(showBackground = true)
@Composable
private fun ProjectsContentPreview() {
    KnittingTheme {
        ProjectsContent(
            projects = listOf(
                Project(1L, "Winter scarf", "Merino wool, garter stitch"),
                Project(2L, "Baby hat", null, status = ProjectStatus.InProgress, startedAt = 0L),
                Project(3L, "Mittens", null, status = ProjectStatus.Finished, startedAt = 0L, completedAt = 0L),
            ),
            stepsByProject = mapOf(1L to listOf(Step(1L, 1L, 1L, "Edge", StepType.CastOn, stitchCount = 60, method = "Long-tail", needleSize = "4.0 mm"))),
            partsByProject = mapOf(1L to listOf(Part(1L, 1L))),
            onAddClick = {},
            onProjectStartClick = {},
            onProjectEditClick = {},
            onProjectDuplicateClick = {},
        )
    }
}
