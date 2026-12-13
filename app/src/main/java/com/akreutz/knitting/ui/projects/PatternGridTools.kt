package com.akreutz.knitting.ui.projects

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.ui.theme.Spacing

/** Size of the dots showing which colors a saved grid uses. */
private val UsedColorDotSize = 18.dp

/** What the tools change: a part of the cells, or the guide lines over them; the user picks one and gets its tools. */
internal enum class GridLayer(@param:StringRes val labelRes: Int) {
    Stitches(R.string.grid_layer_stitches),
    Colors(R.string.grid_layer_colors),
    Guides(R.string.grid_layer_guides),
}

/**
 * What a touch on the grid does while editing. Stitches and colors are painted independently of each other; guide lines
 * are drawn by dragging and removed by tapping them.
 */
internal sealed interface GridTool {
    data object Pan : GridTool

    data class Stitch(val value: Int) : GridTool

    data class Paint(val color: Int) : GridTool

    data object Guide : GridTool
}

/**
 * The row under the grid: the Edit/Done button, and next to it the layer menu and the pan tool while [editing], or
 * otherwise dots for the [usedColors] (indices into the palette with their colors).
 */
@Composable
internal fun GridEditBar(
    editing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    layer: GridLayer,
    onLayerSelect: (GridLayer) -> Unit,
    panSelected: Boolean,
    onPanSelect: () -> Unit,
    usedColors: List<IndexedValue<Color>>,
    customColors: List<String>,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        EditDoneButton(editing, onClick = { onEditingChange(!editing) })
        // The tools only show while editing; a saved grid is just a picture with an Edit button.
        AnimatedVisibility(
            visible = editing,
            // Takes the width left next to the Edit button, so the tools scroll when they don't fit.
            modifier = Modifier.weight(1f, fill = false),
            // Reveal from the left edge, so the tools appear in reading order after the Edit button.
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
        ) {
            // The gap to the Edit button is padding inside, so it grows with the tools.
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LayerDropdown(selected = layer, onSelect = onLayerSelect)
                ToolSwatch(
                    selected = panSelected,
                    background = MaterialTheme.colorScheme.surfaceVariant,
                    label = stringResource(R.string.pattern_pan),
                    onClick = onPanSelect,
                ) {
                    ToolIcon(Icons.Filled.OpenWith)
                }
            }
        }
        // A saved grid shows which colors it uses, in place of the tools.
        AnimatedVisibility(
            visible = !editing && usedColors.isNotEmpty(),
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
        ) {
            UsedColorDots(usedColors, customColors)
        }
    }
}

/**
 * Styled like the status chip on the card: outlined for Edit, filled for Done. Both labels get the width of the longer
 * one, so the button does not change size when it switches.
 */
@Composable
private fun EditDoneButton(editing: Boolean, onClick: () -> Unit) {
    val editLabel = stringResource(R.string.pattern_edit)
    val doneLabel = stringResource(R.string.pattern_done)
    val textStyle = MaterialTheme.typography.labelLarge
    val textMeasurer = rememberTextMeasurer()
    val textWidth = with(LocalDensity.current) {
        maxOf(
            textMeasurer.measure(editLabel, textStyle).size.width,
            textMeasurer.measure(doneLabel, textStyle).size.width,
        ).toDp()
    }
    Surface(
        modifier = Modifier.width(textWidth + Spacing.md * 2),
        onClick = onClick,
        shape = AssistChipDefaults.shape,
        color = if (editing) MaterialTheme.colorScheme.primary else Color.Transparent,
        contentColor = if (editing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = if (editing) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = if (editing) doneLabel else editLabel,
            style = textStyle,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = 6.dp),
        )
    }
}

/** A dot for each color the grid uses, named for screen readers. */
@Composable
private fun UsedColorDots(usedColors: List<IndexedValue<Color>>, customColors: List<String>) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val outline = MaterialTheme.colorScheme.outline
        usedColors.forEach { (index, color) ->
            val label = colorLabel(index, customColors)
            Box(
                modifier = Modifier
                    .size(UsedColorDotSize)
                    .clip(CircleShape)
                    .background(color)
                    .border(1.dp, outline, CircleShape)
                    .semantics { contentDescription = label },
            )
        }
    }
}

/**
 * The tools of [layer], below the grid as everything together is wider than a phone: the stitches, labeled as the
 * symbols don't explain themselves, the colors of [palette] with a button to add one, or the guide line tool with how
 * to use it.
 */
@Composable
internal fun LayerTools(
    layer: GridLayer,
    selectedTool: GridTool,
    onToolSelect: (GridTool) -> Unit,
    palette: List<Color?>,
    customColors: List<String>,
    onAddColor: () -> Unit,
) {
    when (layer) {
        GridLayer.Stitches -> FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            StitchLabels.forEachIndexed { index, labelRes ->
                StitchTool(
                    stitch = index,
                    label = stringResource(labelRes),
                    selected = selectedTool == GridTool.Stitch(index),
                    onClick = { onToolSelect(GridTool.Stitch(index)) },
                )
            }
        }
        GridLayer.Colors -> Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            palette.forEachIndexed { index, color ->
                ToolSwatch(
                    selected = selectedTool == GridTool.Paint(index),
                    background = color ?: MaterialTheme.colorScheme.surface,
                    label = colorLabel(index, customColors),
                    onClick = { onToolSelect(GridTool.Paint(index)) },
                ) {
                    if (index == 0) ToolIcon(Icons.Filled.FormatColorReset)
                }
            }
            if (customColors.size < PaintedGrid.MAX_CUSTOM_COLORS) {
                ToolSwatch(
                    selected = false,
                    background = MaterialTheme.colorScheme.surfaceVariant,
                    label = stringResource(R.string.add_color),
                    onClick = onAddColor,
                ) {
                    ToolIcon(Icons.Filled.Add)
                }
            }
        }
        GridLayer.Guides -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolSwatch(
                    selected = selectedTool == GridTool.Guide,
                    background = MaterialTheme.colorScheme.surface,
                    label = stringResource(R.string.guide_tool),
                    onClick = { onToolSelect(GridTool.Guide) },
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, tint = GuideLineColor, modifier = Modifier.size(18.dp))
                }
                Text(text = stringResource(R.string.guide_tool), style = MaterialTheme.typography.labelMedium)
            }
            Text(
                text = stringResource(R.string.guide_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What the color at [index] of the palette is called; added colors have the name the user entered. */
@Composable
private fun colorLabel(index: Int, customColors: List<String>): String = when {
    index == 0 -> stringResource(R.string.pattern_no_color)
    index < PaintedGrid.FIRST_CUSTOM_COLOR -> stringResource(R.string.pattern_color, index)
    else -> customColors[index - PaintedGrid.FIRST_CUSTOM_COLOR]
}

/** Asks for the name of a yarn color; only names the app has a shade for can be added. */
@Composable
internal fun AddColorDialog(onDismiss: () -> Unit, onAdd: (name: String, color: Color) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val color = yarnColorOrNull(name)
    val unknown = name.isNotBlank() && color == null
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    fun add() {
        if (color != null) onAdd(name.trim(), color)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_color)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.add_color_name)) },
                // The preview also shows that the name was recognized.
                trailingIcon = { if (color != null) YarnBall(color, description = name.trim()) },
                supportingText = {
                    Text(stringResource(if (unknown) R.string.add_color_unknown else R.string.add_color_hint))
                },
                isError = unknown,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { add() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        },
        confirmButton = {
            Button(onClick = { add() }, enabled = color != null) { Text(stringResource(R.string.add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Shows the layer being painted and lets the user pick the other; as tall as the Done button next to it. */
@Composable
private fun LayerDropdown(selected: GridLayer, onSelect: (GridLayer) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val layerLabel = stringResource(R.string.grid_layer)
    Box {
        Surface(
            onClick = { expanded = true },
            shape = AssistChipDefaults.shape,
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.semantics { contentDescription = layerLabel },
        ) {
            Row(
                modifier = Modifier.padding(start = Spacing.md, end = Spacing.xs, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = stringResource(selected.labelRes), style = MaterialTheme.typography.labelLarge)
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            GridLayer.entries.forEach { layer ->
                DropdownMenuItem(
                    text = { Text(stringResource(layer.labelRes)) },
                    onClick = {
                        expanded = false
                        onSelect(layer)
                    },
                )
            }
        }
    }
}

/** A stitch to paint with: its symbol and what it means. */
@Composable
private fun StitchTool(stitch: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    val stitchColor = LocalContentColor.current
    Row(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surface)
            .border(toolBorder(selected), shape = MaterialTheme.shapes.small)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(start = Spacing.xs, end = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Canvas(Modifier.size(24.dp)) { drawStitch(stitch, Offset.Zero, this.size.width, stitchColor) }
        Text(text = label, style = MaterialTheme.typography.labelMedium)
    }
}

/** A round tool button, like a color to paint with or the pan tool. */
@Composable
private fun ToolSwatch(
    selected: Boolean,
    background: Color,
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit = {},
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(background)
            .border(toolBorder(selected), shape = CircleShape)
            .semantics { contentDescription = label }
            .clickable(onClick = onClick),
    ) {
        content()
    }
}

/** A heavy border marks the selected tool. */
@Composable
private fun toolBorder(selected: Boolean) = if (selected) {
    BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface)
} else {
    BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
}

/** The icon on a tool swatch. */
@Composable
private fun ToolIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
}
