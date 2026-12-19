package com.akreutz.knitting.ui.projects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.data.MAX_PROJECT_COLORS
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.colorNameKey
import com.akreutz.knitting.data.hasRole
import com.akreutz.knitting.data.newColorId
import com.akreutz.knitting.ui.theme.Spacing

/**
 * The colors of the project in its form, where they are added, edited by tapping them, and removed. [stepsUsing] tells in
 * how many steps a color is used; removing one that is asks first. [onRemove] gets a color to remove, and [onChange]
 * the colors after any other change.
 */
@Composable
internal fun ProjectColorsSection(
    colors: List<ProjectColor>,
    stepsUsing: (ProjectColor) -> Int,
    onChange: (List<ProjectColor>) -> Unit,
    onRemove: (ProjectColor) -> Unit,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var removingId by rememberSaveable { mutableStateOf<Long?>(null) }

    FormSection(stringResource(R.string.project_colors)) {
        if (colors.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                colors.forEach { color ->
                    ProjectColorRow(
                        color = color,
                        onClick = { editingId = color.id },
                        onRemove = { if (stepsUsing(color) > 0) removingId = color.id else onRemove(color) },
                    )
                }
            }
        }
        if (colors.size < MAX_PROJECT_COLORS) {
            OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.xs))
                Text(stringResource(R.string.add_color))
            }
        } else {
            HintText(stringResource(R.string.too_many_colors, MAX_PROJECT_COLORS))
        }
    }

    if (adding) {
        ColorDialog(
            initial = null,
            otherColors = colors,
            onDismiss = { adding = false },
            onConfirm = { name, role ->
                adding = false
                onChange(colors + ProjectColor(id = colors.newColorId(), name = name, role = role))
            },
        )
    }

    colors.firstOrNull { it.id == editingId }?.let { color ->
        ColorDialog(
            initial = color,
            otherColors = colors - color,
            onDismiss = { editingId = null },
            onConfirm = { name, role ->
                editingId = null
                onChange(colors.map { if (it.id == color.id) it.copy(name = name, role = role) else it })
            },
        )
    }

    colors.firstOrNull { it.id == removingId }?.let { color ->
        val count = stepsUsing(color)
        ConfirmDialog(
            icon = Icons.Filled.Palette,
            title = stringResource(R.string.remove_color_title, color.label),
            message = pluralStringResource(R.plurals.remove_color_message, count, count),
            confirmLabel = stringResource(R.string.remove),
            onDismiss = { removingId = null },
            onConfirm = {
                removingId = null
                onRemove(color)
            },
        )
    }
}

@Composable
private fun ProjectColorRow(color: ProjectColor, onClick: () -> Unit, onRemove: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = Spacing.md)) {
            // A color without a known shade leaves the ball's place empty, so the names line up.
            Box(modifier = Modifier.size(30.dp)) { DecorativeYarnBall(color.name) }
            Column(modifier = Modifier.weight(1f).padding(horizontal = Spacing.md)) {
                Text(text = color.role ?: color.name, style = MaterialTheme.typography.bodyLarge)
                if (color.role != null) {
                    Text(
                        text = color.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.remove_color, color.label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The yarn ball of the color called [name] next to its name, so it says nothing to screen readers; none for an unknown one. */
@Composable
private fun DecorativeYarnBall(name: String, modifier: Modifier = Modifier) {
    yarnColorOrNull(name)?.let { YarnBall(it, description = "", modifier = modifier.clearAndSetSemantics {}) }
}

@Composable
private fun HintText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Asks for the shade of a yarn color and the name it has in the instructions, which must not be the ones of any of [otherColors]. */
@Composable
private fun ColorDialog(
    /** The color to edit, or null to add one. */
    initial: ProjectColor?,
    otherColors: List<ProjectColor>,
    onDismiss: () -> Unit,
    onConfirm: (name: String, role: String?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name.orEmpty()) }
    var role by rememberSaveable { mutableStateOf(initial?.role.orEmpty()) }
    val shade = yarnColorOrNull(name)
    val nameTaken = otherColors.any { colorNameKey(it.name) == colorNameKey(name) }
    val roleTaken = role.isNotBlank() && otherColors.any { it.hasRole(role) }
    val valid = name.isNotBlank() && !nameTaken && !roleTaken
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    fun confirm() {
        if (valid) onConfirm(name.trim(), role.trim().ifEmpty { null })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.add_color else R.string.edit_color)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.color_shade)) },
                    // The preview also shows that the shade was recognized.
                    trailingIcon = { if (shade != null) YarnBall(shade, description = name.trim()) },
                    supportingText = {
                        Text(
                            stringResource(
                                when {
                                    nameTaken -> R.string.color_shade_taken
                                    name.isNotBlank() && shade == null -> R.string.color_shade_unknown
                                    else -> R.string.color_shade_hint
                                },
                            ),
                        )
                    },
                    isError = nameTaken,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text(stringResource(R.string.color_role)) },
                    supportingText = {
                        Text(stringResource(if (roleTaken) R.string.color_role_taken else R.string.color_role_hint))
                    },
                    isError = roleTaken,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { confirm() }, enabled = valid) {
                Text(stringResource(if (initial == null) R.string.add else R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The project's [colors] as chips, of which any number can be picked for a step; [onChange] gets the ids picked, in order. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StepColorPicker(colors: List<ProjectColor>, pickedIds: List<Long>, onChange: (List<Long>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = stringResource(R.string.step_colors_optional),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (colors.isEmpty()) {
            HintText(stringResource(R.string.step_colors_empty))
            return@Column
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            colors.forEach { color ->
                val picked = color.id in pickedIds
                FilterChip(
                    selected = picked,
                    onClick = {
                        val ids = if (picked) pickedIds - color.id else pickedIds + color.id
                        onChange(colors.map { it.id }.filter { it in ids })
                    },
                    label = { Text(color.label) },
                    leadingIcon = if (yarnColorOrNull(color.name) == null) {
                        null
                    } else {
                        { DecorativeYarnBall(color.name, modifier = Modifier.size(24.dp)) }
                    },
                )
            }
        }
    }
}

/**
 * Asks which of the project's [colors] each of [fileColors], the numbers an imported grid file uses, stands for; those with a
 * known shade can be picked, or none. They start out as the project's colors in order. [onConfirm] gets the color ids by
 * number, null for no color.
 */
@Composable
internal fun FileColorsDialog(
    fileColors: List<Int>,
    colors: List<ProjectColor>,
    onDismiss: () -> Unit,
    onConfirm: (Map<Int, Long?>) -> Unit,
) {
    val paintable = colors.filter { yarnColorOrNull(it.name) != null }
    var picked by remember { mutableStateOf(fileColors.associateWith { paintable.getOrNull(it - 1)?.id }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.file_colors_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(stringResource(if (paintable.isEmpty()) R.string.file_colors_none else R.string.file_colors_message))
                fileColors.forEach { number ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.pattern_color, number), modifier = Modifier.weight(1f))
                        FileColorDropdown(
                            colors = paintable,
                            picked = paintable.firstOrNull { it.id == picked[number] },
                            onPick = { picked = picked + (number to it?.id) },
                        )
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirm(picked) }) { Text(stringResource(R.string.file_colors_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun FileColorDropdown(colors: List<ProjectColor>, picked: ProjectColor?, onPick: (ProjectColor?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val noColor = stringResource(R.string.pattern_no_color)
    Box {
        TextButton(onClick = { open = true }) {
            if (picked != null) {
                DecorativeYarnBall(picked.name)
                Spacer(Modifier.width(Spacing.xs))
            }
            Text(picked?.label ?: noColor)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (listOf<ProjectColor?>(null) + colors).forEach { color ->
                DropdownMenuItem(
                    text = { Text(color?.label ?: noColor) },
                    leadingIcon = { if (color != null) DecorativeYarnBall(color.name) },
                    onClick = {
                        open = false
                        onPick(color)
                    },
                )
            }
        }
    }
}
