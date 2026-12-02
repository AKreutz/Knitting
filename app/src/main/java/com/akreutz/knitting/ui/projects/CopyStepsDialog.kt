package com.akreutz.knitting.ui.projects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.data.Part
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.ui.theme.KnittingTheme
import com.akreutz.knitting.ui.theme.Spacing

/**
 * Lets the user pick steps of [projects] (each with its parts and their steps) to copy into the project form; [onConfirm]
 * gets the picked steps in the order they are listed.
 */
@Composable
internal fun CopyStepsDialog(
    projects: List<CopySource>,
    onDismiss: () -> Unit,
    onConfirm: (List<Step>) -> Unit,
) {
    var pickedIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }

    FormDialog(
        title = stringResource(R.string.copy_steps_title),
        confirmLabel = stringResource(R.string.copy),
        confirmEnabled = pickedIds.isNotEmpty(),
        onConfirm = {
            onConfirm(projects.flatMap { source -> source.parts.flatMap { it.second } }.filter { it.id in pickedIds })
        },
        onDismiss = onDismiss,
    ) {
        projects.forEach { (project, parts) ->
            FormSection(project.name) {
                parts.forEach { (part, steps) ->
                    // A project in one piece lists its steps without a heading.
                    if (parts.size > 1 || part.name.isNotBlank()) {
                        Text(
                            text = part.name.ifBlank { stringResource(R.string.part_unnamed) },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    steps.forEach { step ->
                        val picked = step.id in pickedIds
                        PickStepRow(
                            step = step,
                            picked = picked,
                            onPickedChange = { pickedIds = if (it) pickedIds + step.id else pickedIds - step.id },
                        )
                    }
                }
            }
        }
    }
}

/** A step to pick: a checkbox, its type icon, name and type; the whole row toggles it. */
@Composable
private fun PickStepRow(step: Step, picked: Boolean, onPickedChange: (Boolean) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = picked, role = Role.Checkbox, onValueChange = onPickedChange),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = picked, onCheckedChange = null, modifier = Modifier.padding(end = Spacing.sm))
            DuotoneIcon(step.type.icon())
            Column(modifier = Modifier.padding(horizontal = Spacing.md)) {
                Text(text = step.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = stringResource(step.type.labelRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview
@Composable
fun CopyStepsDialogPreview() {
    KnittingTheme {
        CopyStepsDialog(
            projects = listOf(
                CopySource(
                    Project(1L, "Winter scarf", null),
                    listOf(
                        Part(1L, 1L) to listOf(
                            Step(1L, 1L, 1L, "Edge", StepType.CastOn, stitchCount = 60),
                            Step(2L, 1L, 1L, "Body", StepType.PlainRows, targetRows = 100),
                        ),
                    ),
                ),
            ),
            onDismiss = {},
            onConfirm = {},
        )
    }
}
