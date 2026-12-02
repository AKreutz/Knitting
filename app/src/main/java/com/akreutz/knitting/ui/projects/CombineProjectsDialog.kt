package com.akreutz.knitting.ui.projects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.ui.theme.KnittingTheme
import com.akreutz.knitting.ui.theme.Spacing

/**
 * Lets the user pick other projects to become parts of [project], and name the combined project; [onConfirm] gets the
 * name and the ids of the picked projects in the order they are listed.
 */
@Composable
internal fun CombineProjectsDialog(
    project: Project,
    /** The other projects, each with its number of steps. */
    others: List<Pair<Project, Int>>,
    onDismiss: () -> Unit,
    onConfirm: (name: String, otherIds: List<Long>) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(project.name) }
    var pickedIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }

    FormDialog(
        title = stringResource(R.string.combine_projects_title),
        confirmLabel = stringResource(R.string.combine),
        confirmEnabled = name.isNotBlank() && pickedIds.isNotEmpty(),
        onConfirm = { onConfirm(name, others.map { it.first.id }.filter { it in pickedIds }) },
        onDismiss = onDismiss,
    ) {
        FormSection(stringResource(R.string.section_details)) {
            OutlinedTextField(
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.combined_project_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        FormSection(stringResource(R.string.combine_pick_projects)) {
            Text(
                text = stringResource(R.string.combine_projects_hint, project.name),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            others.forEach { (other, stepCount) ->
                val picked = other.id in pickedIds
                PickProjectRow(
                    project = other,
                    stepCount = stepCount,
                    picked = picked,
                    onPickedChange = { pickedIds = if (it) pickedIds + other.id else pickedIds - other.id },
                )
            }
        }
    }
}

/** A project to pick: a checkbox, its name and number of steps; the whole row toggles it. */
@Composable
private fun PickProjectRow(project: Project, stepCount: Int, picked: Boolean, onPickedChange: (Boolean) -> Unit) {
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
            Column {
                Text(text = project.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = pluralStringResource(R.plurals.steps_count, stepCount, stepCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview
@Composable
fun CombineProjectsDialogPreview() {
    KnittingTheme {
        CombineProjectsDialog(
            project = Project(1L, "Left sock", null),
            others = listOf(Project(2L, "Right sock", null) to 5, Project(3L, "Hat", null) to 3),
            onDismiss = {},
            onConfirm = { _, _ -> },
        )
    }
}
