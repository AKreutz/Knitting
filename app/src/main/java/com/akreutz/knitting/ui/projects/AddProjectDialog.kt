package com.akreutz.knitting.ui.projects

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.data.FormStep
import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.paintedGrid
import com.akreutz.knitting.data.toNewStep
import com.akreutz.knitting.ui.theme.KnittingTheme
import com.akreutz.knitting.ui.theme.Spacing

private fun FormStep.newStep(): NewStep = when (this) {
    is FormStep.Existing -> edited ?: step.toNewStep()
    is FormStep.Added -> step
}

/** Whether the step's pattern grid differs from the saved one. */
private fun FormStep.gridChanged(): Boolean = when (this) {
    is FormStep.Existing -> edited != null && edited.paintedGrid() != step.toNewStep().paintedGrid()
    is FormStep.Added -> step.paintedGrid() != null
}

private fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    toMutableList().apply { add(to, removeAt(from)) }

/**
 * The project form, used to create and to edit a project. Steps are managed here too: [existingSteps]
 * can be edited, reordered or removed and new ones added, and all changes are handed to [onConfirm] together.
 */
@Composable
internal fun AddProjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        description: String,
        steps: List<FormStep>,
        removedSteps: List<Step>,
    ) -> Unit,
    initialName: String = "",
    initialDescription: String = "",
    existingSteps: List<Step> = emptyList(),
    /** Other projects with their steps, which steps can be copied from. */
    otherProjects: List<Pair<Project, List<Step>>> = emptyList(),
    onDelete: (() -> Unit)? = null,
    @StringRes titleRes: Int = R.string.add_project_title,
    @StringRes confirmRes: Int = R.string.add,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var description by rememberSaveable { mutableStateOf(initialDescription) }
    // Saveable, so that rotating the phone does not lose painted grids.
    var steps by rememberSaveable { mutableStateOf(existingSteps.map<Step, FormStep> { FormStep.Existing(it) }) }
    var removedSteps by rememberSaveable { mutableStateOf(emptyList<Step>()) }
    var showAddStep by rememberSaveable { mutableStateOf(false) }
    var showCopySteps by rememberSaveable { mutableStateOf(false) }
    var indexBeingEdited by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    FormDialog(
        title = stringResource(titleRes),
        confirmLabel = stringResource(confirmRes),
        confirmEnabled = name.isNotBlank(),
        onConfirm = { onConfirm(name, description, steps, removedSteps) },
        onDismiss = { if (steps.any { it.gridChanged() }) confirmDiscard = true else onDismiss() },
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
        FormSection(stringResource(R.string.project_steps)) {
            steps.forEachIndexed { index, formStep ->
                val shown = formStep.newStep()
                FormStepRow(
                    name = shown.name.trim(),
                    type = shown.type,
                    onClick = { indexBeingEdited = index },
                    onMoveUp = if (index > 0) ({ steps = steps.moved(index, index - 1) }) else null,
                    onMoveDown = if (index < steps.lastIndex) ({ steps = steps.moved(index, index + 1) }) else null,
                    onRemove = {
                        (formStep as? FormStep.Existing)?.let { removedSteps = removedSteps + it.step }
                        steps = steps.filterIndexed { i, _ -> i != index }
                    },
                )
            }
            OutlinedButton(onClick = { showAddStep = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.xs))
                Text(stringResource(R.string.add_step))
            }
            if (otherProjects.isNotEmpty()) {
                OutlinedButton(onClick = { showCopySteps = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.copy_steps))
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

    if (showCopySteps) {
        CopyStepsDialog(
            projects = otherProjects,
            onDismiss = { showCopySteps = false },
            onConfirm = { picked ->
                steps = steps + picked.map { FormStep.Added(it.toNewStep()) }
                showCopySteps = false
            },
        )
    }

    if (showAddStep) {
        AddStepDialog(
            stepNumber = steps.size + 1,
            otherSteps = steps.map { it.newStep() },
            onDismiss = { showAddStep = false },
            onConfirm = {
                steps = steps + FormStep.Added(it)
                showAddStep = false
            },
        )
    }

    indexBeingEdited?.let { index ->
        val current = steps.getOrNull(index)
        if (current == null) {
            indexBeingEdited = null
        } else {
            AddStepDialog(
                stepNumber = 0,
                initial = current.newStep(),
                otherSteps = steps.filterIndexed { i, _ -> i != index }.map { it.newStep() },
                titleRes = R.string.edit_step_title,
                confirmRes = R.string.save,
                onDismiss = { indexBeingEdited = null },
                onConfirm = { updated ->
                    steps = steps.mapIndexed { i, s ->
                        if (i != index) {
                            s
                        } else {
                            when (s) {
                                is FormStep.Existing -> s.copy(edited = updated)
                                is FormStep.Added -> FormStep.Added(updated)
                            }
                        }
                    }
                    indexBeingEdited = null
                },
            )
        }
    }
}

/** A step of the form: its type icon, name and type, tappable to edit, with buttons to move and remove it. */
@Composable
private fun FormStepRow(
    name: String,
    type: StepType,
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
                    text = stringResource(type.labelRes()),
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
        AddProjectDialog(onDismiss = {}, onConfirm = { _, _, _, _ -> })
    }
}
