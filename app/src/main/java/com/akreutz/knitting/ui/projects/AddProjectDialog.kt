package com.akreutz.knitting.ui.projects

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.data.FormPart
import com.akreutz.knitting.data.FormStep
import com.akreutz.knitting.data.MAX_PART_COUNT
import com.akreutz.knitting.data.MAX_PROJECT_COLORS
import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.adopting
import com.akreutz.knitting.data.mapColors
import com.akreutz.knitting.data.paintedGrid
import com.akreutz.knitting.data.stitchCounts
import com.akreutz.knitting.data.toNewStep
import com.akreutz.knitting.data.usedColorIds
import com.akreutz.knitting.ui.theme.KnittingTheme
import com.akreutz.knitting.ui.theme.Spacing

private fun FormStep.newStep(): NewStep = when (this) {
    is FormStep.Existing -> edited ?: step.toNewStep()
    is FormStep.Added -> step
}

/** See [NewStep.mapColors]. */
private fun FormStep.mapColors(change: (Long) -> Long?): FormStep {
    val old = newStep()
    val new = old.mapColors(change)
    return when {
        new == old -> this
        this is FormStep.Existing -> copy(edited = new)
        else -> FormStep.Added(new)
    }
}

/** Whether the step's pattern grid differs from the saved one. */
private fun FormStep.gridChanged(): Boolean = when (this) {
    is FormStep.Existing -> edited != null && edited.paintedGrid() != step.toNewStep().paintedGrid()
    is FormStep.Added -> step.paintedGrid() != null
}

private fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    toMutableList().apply { add(to, removeAt(from)) }

/** Another project whose steps the form can copy, with its parts in order, each with its steps in order, and its colors. */
internal data class CopySource(
    val project: Project,
    val parts: List<Pair<Part, List<Step>>>,
    val colors: List<ProjectColor> = emptyList(),
)

/** The form's parts for [parts] and their [steps]; a new project starts with one part without a name. */
private fun initialFormParts(parts: List<Part>, steps: List<Step>): List<FormPart> {
    if (parts.isEmpty()) return listOf(FormPart(key = -1))
    val stepsByPart = steps.groupBy { it.partId }
    return parts.map { part ->
        FormPart(
            partId = part.id,
            name = part.name,
            count = part.count,
            steps = stepsByPart[part.id].orEmpty().map { FormStep.Existing(it) },
        )
    }
}

/** A project made in one piece: its only part has no name and is knitted once, so the form need not show parts. */
private fun List<FormPart>.isOnePiece(): Boolean = size == 1 && single().name.isBlank() && single().count == 1

/**
 * The project form, used to create and to edit a project. Parts and steps are managed here too: [existingParts]
 * with their [existingSteps] can be edited, reordered or removed and new ones added, and all changes are handed to
 * [onConfirm] together with the project's colors, which the steps refer to; added ones have negative ids. A project made
 * in one piece shows just its steps until the user divides it into parts.
 */
@Composable
internal fun AddProjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        description: String,
        colors: List<ProjectColor>,
        parts: List<FormPart>,
        removedPartIds: List<Long>,
        removedSteps: List<Step>,
    ) -> Unit,
    initialName: String = "",
    initialDescription: String = "",
    existingParts: List<Part> = emptyList(),
    existingSteps: List<Step> = emptyList(),
    existingColors: List<ProjectColor> = emptyList(),
    /** Other projects with their steps, which steps can be copied from. */
    otherProjects: List<CopySource> = emptyList(),
    onDelete: (() -> Unit)? = null,
    @StringRes titleRes: Int = R.string.add_project_title,
    @StringRes confirmRes: Int = R.string.add,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var description by rememberSaveable { mutableStateOf(initialDescription) }
    var colors by rememberSaveable { mutableStateOf(existingColors) }
    // Saveable, so that rotating the phone does not lose painted grids.
    var parts by rememberSaveable { mutableStateOf(initialFormParts(existingParts, existingSteps)) }
    var showParts by rememberSaveable { mutableStateOf(!parts.isOnePiece()) }
    // Keys for parts added in this form, below those of existing parts (their ids) and of the first new part (-1).
    var nextKey by rememberSaveable { mutableStateOf(-2L) }
    var removedPartIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var removedSteps by rememberSaveable { mutableStateOf(emptyList<Step>()) }
    // The key of the part a step is being added to, or copied steps are going to.
    var addStepTo by rememberSaveable { mutableStateOf<Long?>(null) }
    var copyStepsTo by rememberSaveable { mutableStateOf<Long?>(null) }
    var stepBeingEdited by rememberSaveable { mutableStateOf<Pair<Long, Int>?>(null) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    fun updatePart(key: Long, change: (FormPart) -> FormPart) {
        parts = parts.map { if (it.key == key) change(it) else it }
    }

    val allSteps = parts.flatMap { it.steps }
    val context = LocalContext.current
    val tooManyColors = stringResource(R.string.copy_too_many_colors, MAX_PROJECT_COLORS)

    /** Adds copies of [steps] to the part [key], and the colors they use that the project lacks; not if those are too many. */
    fun copySteps(key: Long, steps: List<Step>) {
        var allColors = colors
        val copies = steps.map { step ->
            val copy = step.toNewStep()
            val used = copy.usedColorIds()
            val sourceColors = otherProjects.firstOrNull { it.project.id == step.projectId }?.colors.orEmpty()
            val adopted = allColors.adopting(sourceColors.filter { it.id in used })
            if (adopted == null) {
                Toast.makeText(context, tooManyColors, Toast.LENGTH_LONG).show()
                return
            }
            allColors = adopted.colors
            FormStep.Added(copy.mapColors(adopted.ids::get))
        }
        colors = allColors
        updatePart(key) { part -> part.copy(steps = part.steps + copies) }
    }
    val namesMissing = parts.size > 1 && parts.any { it.name.isBlank() }

    FormDialog(
        title = stringResource(titleRes),
        confirmLabel = stringResource(confirmRes),
        confirmEnabled = name.isNotBlank() && !namesMissing,
        onConfirm = { onConfirm(name, description, colors, parts, removedPartIds, removedSteps) },
        onDismiss = { if (allSteps.any { it.gridChanged() }) confirmDiscard = true else onDismiss() },
    ) {
        FormSection(stringResource(R.string.section_details)) {
            OutlinedTextField(
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.project_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.project_description_optional)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ProjectColorsSection(
            colors = colors,
            stepsUsing = { color -> allSteps.count { color.id in it.newStep().usedColorIds() } },
            onChange = { colors = it },
            onRemove = { color ->
                colors = colors - color
                parts = parts.map { part ->
                    part.copy(steps = part.steps.map { step -> step.mapColors { id -> id.takeIf { it != color.id } } })
                }
            },
        )
        FormSection(stringResource(if (showParts) R.string.project_parts else R.string.project_steps)) {
            parts.forEachIndexed { partIndex, part ->
                if (showParts) {
                    if (partIndex > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    FormPartHeader(
                        part = part,
                        nameMissing = namesMissing && part.name.isBlank(),
                        onNameChange = { newName -> updatePart(part.key) { it.copy(name = newName) } },
                        onCountChange = { count -> updatePart(part.key) { it.copy(count = count) } },
                        onMoveUp = if (partIndex > 0) ({ parts = parts.moved(partIndex, partIndex - 1) }) else null,
                        onMoveDown = if (partIndex < parts.lastIndex) ({ parts = parts.moved(partIndex, partIndex + 1) }) else null,
                        // The last part stays: every project has one to hold its steps.
                        onRemove = if (parts.size > 1) {
                            {
                                if (part.partId != 0L) removedPartIds = removedPartIds + part.partId
                                parts = parts.filter { it.key != part.key }
                            }
                        } else {
                            null
                        },
                    )
                }
                val stitches = stitchCounts(part.steps.map { it.newStep() })
                part.steps.forEachIndexed { index, formStep ->
                    val shown = formStep.newStep()
                    FormStepRow(
                        name = shown.name.trim(),
                        type = shown.type,
                        stitches = if (shown.type == StepType.CastOn) null else stitches[index].changeText(shown.type),
                        // A second step tapped while the form of the first is opening would get the first one's fields.
                        onClick = { if (stepBeingEdited == null) stepBeingEdited = part.key to index },
                        onMoveUp = if (index > 0) ({ updatePart(part.key) { it.copy(steps = it.steps.moved(index, index - 1)) } }) else null,
                        onMoveDown = if (index < part.steps.lastIndex) {
                            { updatePart(part.key) { it.copy(steps = it.steps.moved(index, index + 1)) } }
                        } else {
                            null
                        },
                        onRemove = {
                            (formStep as? FormStep.Existing)?.let { removedSteps = removedSteps + it.step }
                            updatePart(part.key) { it.copy(steps = it.steps.filterIndexed { i, _ -> i != index }) }
                        },
                    )
                }
                OutlinedButton(onClick = { addStepTo = part.key }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.add_step))
                }
                if (otherProjects.isNotEmpty()) {
                    OutlinedButton(onClick = { copyStepsTo = part.key }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Spacing.xs))
                        Text(stringResource(R.string.copy_steps))
                    }
                }
            }
            if (showParts) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedButton(
                    onClick = {
                        parts = parts + FormPart(key = nextKey)
                        nextKey -= 1
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.add_part))
                }
            } else {
                TextButton(onClick = { showParts = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.split_into_parts))
                }
            }
        }
        if (onDelete != null) {
            OutlinedButton(
                onClick = onDelete,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.delete))
            }
        }
    }

    if (confirmDiscard) {
        DiscardGridChangesDialog(onDismiss = { confirmDiscard = false }, onConfirm = onDismiss)
    }

    copyStepsTo?.let { key ->
        CopyStepsDialog(
            projects = otherProjects,
            onDismiss = { copyStepsTo = null },
            onConfirm = { picked ->
                copySteps(key, picked)
                copyStepsTo = null
            },
        )
    }

    addStepTo?.let { key ->
        val part = parts.firstOrNull { it.key == key }
        if (part == null) {
            addStepTo = null
        } else {
            AddStepDialog(
                stepNumber = part.steps.size + 1,
                stepsBefore = part.steps.map { it.newStep() },
                colors = colors,
                otherSteps = allSteps.map { it.newStep() },
                onDismiss = { addStepTo = null },
                onConfirm = { added ->
                    updatePart(key) { it.copy(steps = it.steps + FormStep.Added(added)) }
                    addStepTo = null
                },
            )
        }
    }

    stepBeingEdited?.let { (key, index) ->
        val current = parts.firstOrNull { it.key == key }?.steps?.getOrNull(index)
        if (current == null) {
            stepBeingEdited = null
        } else {
            AddStepDialog(
                stepNumber = 0,
                stepsBefore = parts.first { it.key == key }.steps.take(index).map { it.newStep() },
                initial = current.newStep(),
                colors = colors,
                otherSteps = allSteps.filter { it !== current }.map { it.newStep() },
                titleRes = R.string.edit_step_title,
                confirmRes = R.string.save,
                onDismiss = { stepBeingEdited = null },
                onConfirm = { updated ->
                    updatePart(key) { part ->
                        part.copy(
                            steps = part.steps.mapIndexed { i, s ->
                                if (i != index) {
                                    s
                                } else {
                                    when (s) {
                                        is FormStep.Existing -> s.copy(edited = updated)
                                        is FormStep.Added -> FormStep.Added(updated)
                                    }
                                }
                            },
                        )
                    }
                    stepBeingEdited = null
                },
            )
        }
    }
}

/**
 * The head of a part in the form: its name, how many times it is knitted, and buttons to move and remove it; the
 * part's steps follow below it.
 */
@Composable
private fun FormPartHeader(
    part: FormPart,
    nameMissing: Boolean,
    onNameChange: (String) -> Unit,
    onCountChange: (Int) -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onRemove: (() -> Unit)?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                value = part.name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.part_name)) },
                isError = nameMissing,
                supportingText = if (nameMissing) ({ Text(stringResource(R.string.part_name_required)) }) else null,
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            if (onRemove != null) {
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.remove_part),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.part_count, part.count),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onCountChange(part.count - 1) }, enabled = part.count > 1) {
                Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.part_count_less))
            }
            IconButton(onClick = { onCountChange(part.count + 1) }, enabled = part.count < MAX_PART_COUNT) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.part_count_more))
            }
            MoveButton(Icons.Filled.KeyboardArrowUp, R.string.move_part_up, onMoveUp)
            MoveButton(Icons.Filled.KeyboardArrowDown, R.string.move_part_down, onMoveDown)
        }
    }
}

/** A step of the form: its type icon, name and type, tappable to edit, with buttons to move and remove it. */
@Composable
private fun FormStepRow(
    name: String,
    type: StepType,
    stitches: String?,
    onClick: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onRemove: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DuotoneIcon(type.icon())
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = Spacing.md),
            ) {
                Text(text = name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = listOfNotNull(stringResource(type.labelRes()), stitches).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column {
                MoveButton(Icons.Filled.KeyboardArrowUp, R.string.move_step_up, onMoveUp)
                MoveButton(Icons.Filled.KeyboardArrowDown, R.string.move_step_down, onMoveDown)
            }
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.remove_step),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MoveButton(icon: ImageVector, @StringRes description: Int, onClick: (() -> Unit)?) {
    IconButton(onClick = { onClick?.invoke() }, enabled = onClick != null, modifier = Modifier.size(28.dp)) {
        Icon(icon, contentDescription = stringResource(description), modifier = Modifier.size(20.dp))
    }
}

@Preview
@Composable
fun AddProjectDialogPreview() {
    KnittingTheme {
        AddProjectDialog(onDismiss = {}, onConfirm = { _, _, _, _, _, _ -> })
    }
}
