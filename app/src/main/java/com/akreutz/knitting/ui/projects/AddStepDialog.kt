package com.akreutz.knitting.ui.projects

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.data.MAX_PATTERN_SIZE
import com.akreutz.knitting.data.RowPattern
import com.akreutz.knitting.data.NewStep
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.StepInput
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.mmToText
import com.akreutz.knitting.data.parseShapingGaps
import com.akreutz.knitting.data.stitchCounts
import com.akreutz.knitting.data.stitchesWorked
import com.akreutz.knitting.data.textToMm
import com.akreutz.knitting.data.toNewStep
import com.akreutz.knitting.data.paintedGrid
import com.akreutz.knitting.data.parseColorIds
import com.akreutz.knitting.ui.theme.KnittingTheme
import com.akreutz.knitting.ui.theme.Spacing

@StringRes
internal fun RowPattern.labelRes(): Int = when (this) {
    RowPattern.AllKnit -> R.string.row_pattern_all_knit
    RowPattern.AllPurl -> R.string.row_pattern_all_purl
    RowPattern.Ribbing1x1 -> R.string.row_pattern_ribbing_1x1
    RowPattern.Ribbing2x2 -> R.string.row_pattern_ribbing_2x2
}

@StringRes
internal fun StepType.labelRes(): Int = when (this) {
    StepType.CastOn -> R.string.step_type_cast_on
    StepType.Increases -> R.string.step_type_increases
    StepType.Decreases -> R.string.step_type_decreases
    StepType.PlainRows -> R.string.step_type_plain_rows
    StepType.Pattern -> R.string.step_type_pattern
    StepType.Special -> R.string.step_type_special
}

/** How the form spaces increases and decreases; a step only stores the interval or the gaps it leads to. */
private enum class ShapingSpacing(@StringRes val labelRes: Int) {
    None(R.string.shaping_spacing_none),
    ByRounds(R.string.shaping_spacing_rounds),
    ByStitches(R.string.shaping_spacing_stitches),
}

@Composable
fun AddStepDialog(
    stepNumber: Int,
    onDismiss: () -> Unit,
    onConfirm: (NewStep) -> Unit,
    /** Set to edit an existing step: the form starts with its values. */
    initial: NewStep? = null,
    /** The project's colors, which the step and its grid can use. */
    colors: List<ProjectColor> = emptyList(),
    /** The project's other steps; the grids of the pattern steps among them can be copied. */
    otherSteps: List<NewStep> = emptyList(),
    /** The steps before this one in its part, which tell how many stitches it starts with. */
    stepsBefore: List<NewStep> = emptyList(),
    @StringRes titleRes: Int = R.string.add_step_title,
    @StringRes confirmRes: Int = R.string.add,
) {
    val defaultName = stringResource(R.string.step_default_name, stepNumber)
    var name by rememberSaveable { mutableStateOf(initial?.name ?: defaultName) }
    var type by rememberSaveable { mutableStateOf(initial?.type ?: StepType.PlainRows) }
    var colorIds by rememberSaveable { mutableStateOf(parseColorIds(initial?.colorIds)) }
    var targetRows by rememberSaveable { mutableStateOf(initial?.targetRows?.toString().orEmpty()) }
    var stitchCount by rememberSaveable { mutableStateOf(initial?.stitchCount?.toString().orEmpty()) }
    var method by rememberSaveable { mutableStateOf(initial?.method.orEmpty()) }
    var needleSize by rememberSaveable { mutableStateOf(initial?.needleSize.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(initial?.description.orEmpty()) }
    var shapingCount by rememberSaveable { mutableStateOf(initial?.shapingCount?.toString().orEmpty()) }
    var pattern by rememberSaveable { mutableStateOf(initial?.pattern.orEmpty()) }
    var shapingInterval by rememberSaveable { mutableStateOf(initial?.shapingInterval?.toString().orEmpty()) }
    var shapingGaps by rememberSaveable { mutableStateOf(initial?.shapingGaps.orEmpty()) }
    var stitchesAfter by rememberSaveable { mutableStateOf(initial?.stitchesAfter?.toString().orEmpty()) }
    var spacing by rememberSaveable {
        mutableStateOf(
            when {
                initial?.shapingGaps != null -> ShapingSpacing.ByStitches
                initial?.shapingInterval != null -> ShapingSpacing.ByRounds
                else -> ShapingSpacing.None
            },
        )
    }
    var rowPattern by rememberSaveable { mutableStateOf(initial?.rowPattern ?: RowPattern.AllKnit) }
    var gridRows by rememberSaveable { mutableStateOf(initial?.patternRows?.toString().orEmpty()) }
    var gridColumns by rememberSaveable { mutableStateOf(initial?.patternColumns?.toString().orEmpty()) }
    var patternRepeats by rememberSaveable { mutableStateOf(initial?.patternRepeats?.toString() ?: "1") }

    var trackInCm by rememberSaveable { mutableStateOf(initial?.trackInCm ?: false) }
    var targetCm by rememberSaveable { mutableStateOf(initial?.targetMm?.let(::mmToText).orEmpty()) }

    val rows = targetRows.toIntOrNull()
    val repeats = patternRepeats.toIntOrNull()
    val lengthMm = textToMm(targetCm)?.takeIf { it > 0 }
    val stitches = stitchCount.toIntOrNull()
    val shaping = shapingCount.toIntOrNull()
    val gridSize = MAX_PATTERN_SIZE.let { max ->
        val r = gridRows.toIntOrNull()?.takeIf { it in 1..max }
        val c = gridColumns.toIntOrNull()?.takeIf { it in 1..max }
        if (r != null && c != null) r to c else null
    }
    // The grid as last painted, copied or imported. It is kept as it is while the size fields change and only
    // fitted to them for showing and saving, so typing "12" over "10" does not crop it to one row on the way.
    val initialGrid = remember(initial) { initial?.paintedGrid() }
    var grid by rememberSaveable { mutableStateOf(initialGrid) }
    val fittedGrid = gridSize?.let { (r, c) -> grid?.resizedTo(r, c) }
    val gridChanged = grid?.withoutUnusedColors()?.takeIf { it.contentCount > 0 } != initialGrid
    // A spacing that was picked has to be filled in.
    val spacingValid = when {
        type != StepType.Increases && type != StepType.Decreases -> true
        spacing == ShapingSpacing.ByRounds -> (shapingInterval.toIntOrNull() ?: 0) >= 2
        spacing == ShapingSpacing.ByStitches -> parseShapingGaps(shapingGaps) != null
        else -> true
    }
    val newStep = StepInput(
        name = name,
        type = type,
        colorIds = colorIds,
        targetRows = rows,
        stitchCount = stitches,
        method = method,
        needleSize = needleSize,
        description = description,
        shapingCount = shaping,
        pattern = pattern,
        shapingInterval = shapingInterval.toIntOrNull().takeIf { spacing == ShapingSpacing.ByRounds },
        shapingGaps = shapingGaps.takeIf { spacing == ShapingSpacing.ByStitches },
        stitchesAfter = stitchesAfter.toIntOrNull(),
        rowPattern = rowPattern,
        patternRows = gridRows.toIntOrNull(),
        patternColumns = gridColumns.toIntOrNull(),
        patternRepeats = repeats,
        trackInCm = trackInCm,
        targetMm = lengthMm,
    ).toNewStep(grid).takeIf { spacingValid }

    val startStitches = stitchCounts(stepsBefore).lastOrNull()?.after
    // What the app works out itself, whatever is entered for it.
    val endStitches = newStep?.let { stitchCounts(stepsBefore + it.copy(stitchesAfter = null)).last().after }

    val hasLength = type == StepType.Pattern || type == StepType.PlainRows
    var confirmGridLoss by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    // A copied or imported grid that waits for the user to agree to overwriting what is painted.
    var pendingGrid by rememberSaveable { mutableStateOf<PaintedGrid?>(null) }
    // An imported grid that waits for the user to say which of the project's colors its colors are.
    var importedGrid by rememberSaveable { mutableStateOf<PaintedGrid?>(null) }

    fun useGrid(new: PaintedGrid) {
        gridRows = new.rows.toString()
        gridColumns = new.columns.toString()
        grid = new
    }

    fun replaceGrid(new: PaintedGrid) {
        if ((grid?.contentCount ?: 0) > 0) pendingGrid = new else useGrid(new)
    }

    FormDialog(
        title = stringResource(titleRes),
        confirmLabel = stringResource(confirmRes),
        confirmEnabled = newStep != null,
        onConfirm = {
            newStep?.let { step ->
                val kept = step.paintedGrid()?.contentCount ?: 0
                if (kept < (grid?.contentCount ?: 0)) confirmGridLoss = true else onConfirm(step)
            }
        },
        onDismiss = { if (gridChanged) confirmDiscard = true else onDismiss() },
    ) {
        OutlinedTextField(
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.step_name)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        FormSection(stringResource(R.string.step_type)) {
            StepTypeGrid(selected = type, onSelect = { type = it })
        }
        FormSection(stringResource(R.string.section_details)) {
            StepColorPicker(colors, colorIds, onChange = { colorIds = it })
            when (type) {
                StepType.Pattern -> {
                    // Entered as "rows × columns", side by side.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NumberField(
                            value = gridRows,
                            onValueChange = { gridRows = it },
                            labelRes = R.string.step_pattern_rows,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "×",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = Spacing.sm),
                        )
                        NumberField(
                            value = gridColumns,
                            onValueChange = { gridColumns = it },
                            labelRes = R.string.step_pattern_columns,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = stringResource(R.string.step_pattern_size_hint, MAX_PATTERN_SIZE),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StepType.Increases, StepType.Decreases -> {
                    val increases = type == StepType.Increases
                    NumberField(
                        value = shapingCount,
                        onValueChange = { shapingCount = it },
                        labelRes = if (increases) R.string.step_increase_count else R.string.step_decrease_count,
                    )
                    EnumDropdown(
                        labelRes = R.string.step_shaping_spacing,
                        selected = spacing,
                        options = ShapingSpacing.entries,
                        optionLabelRes = ShapingSpacing::labelRes,
                        onSelect = { spacing = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    when (spacing) {
                        ShapingSpacing.None -> Unit
                        ShapingSpacing.ByRounds -> NumberField(
                            value = shapingInterval,
                            onValueChange = { shapingInterval = it },
                            labelRes = R.string.step_shaping_interval,
                        )
                        ShapingSpacing.ByStitches -> ShapingGapsField(
                            value = shapingGaps,
                            onValueChange = { shapingGaps = it },
                            count = shaping,
                            increases = increases,
                            available = startStitches,
                            stitchesAfter = stitchesAfter.toIntOrNull(),
                        )
                    }
                    OutlinedTextField(
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        value = pattern,
                        onValueChange = { pattern = it },
                        label = {
                            Text(
                                stringResource(
                                    if (increases) {
                                        R.string.step_increase_pattern_optional
                                    } else {
                                        R.string.step_decrease_pattern_optional
                                    },
                                ),
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                StepType.CastOn -> {
                    NumberField(
                        value = stitchCount,
                        onValueChange = { stitchCount = it },
                        labelRes = R.string.step_stitch_count,
                    )
                    OutlinedTextField(
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        value = method,
                        onValueChange = { method = it },
                        label = { Text(stringResource(R.string.step_method_optional)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        value = needleSize,
                        onValueChange = { needleSize = it },
                        label = { Text(stringResource(R.string.step_needle_size_optional)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                StepType.Special -> OutlinedTextField(
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.step_description_optional)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                StepType.PlainRows -> EnumDropdown(
                    labelRes = R.string.step_row_pattern,
                    selected = rowPattern,
                    options = RowPattern.entries,
                    optionLabelRes = RowPattern::labelRes,
                    onSelect = { rowPattern = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (hasLength) {
            FormSection(stringResource(R.string.section_length)) {
                CmToggle(trackInCm) { trackInCm = it }
                if (trackInCm) {
                    DecimalField(
                        value = targetCm,
                        onValueChange = { targetCm = it },
                        labelRes = R.string.step_target_cm,
                    )
                } else if (type == StepType.Pattern) {
                    NumberField(
                        value = patternRepeats,
                        onValueChange = { patternRepeats = it },
                        labelRes = R.string.step_pattern_repeats,
                    )
                } else {
                    NumberField(
                        value = targetRows,
                        onValueChange = { targetRows = it },
                        labelRes = R.string.step_target_rows,
                    )
                }
            }
        }
        // A cast-on that starts the part already says how many stitches there are.
        if (type != StepType.CastOn || stepsBefore.isNotEmpty() || stitchesAfter.isNotEmpty()) {
            FormSection(stringResource(R.string.section_stitches)) {
                StitchesAfterField(
                    value = stitchesAfter,
                    onValueChange = { stitchesAfter = it },
                    before = startStitches,
                    after = endStitches,
                    tooFew = type == StepType.Decreases && startStitches != null && (shaping ?: 0) > startStitches,
                )
            }
        }
        if (type == StepType.Pattern) {
            FormSection(stringResource(R.string.section_grid)) {
                FlowRow {
                    val sources = otherSteps.filter { it.patternRows != null && it.patternColumns != null }
                    if (sources.isNotEmpty()) {
                        CopyGridButton(sources = sources, onSelect = { source ->
                            val sourceRows = source.patternRows ?: return@CopyGridButton
                            val sourceColumns = source.patternColumns ?: return@CopyGridButton
                            val blank = PaintedGrid.of(sourceRows, sourceColumns, stitches = null, colors = null)
                            replaceGrid(source.paintedGrid() ?: blank)
                        })
                    }
                    ImportGridButton(onImport = { if (it.fileColors().isEmpty()) replaceGrid(it) else importedGrid = it })
                }
                if (gridSize != null) {
                    val (r, c) = gridSize
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        PatternGrid(
                            rows = r,
                            columns = c,
                            storedStitches = fittedGrid?.storedStitches,
                            storedColors = fittedGrid?.storedColors,
                            storedColorIds = fittedGrid?.storedColorIds,
                            colors = colors,
                            storedGuides = fittedGrid?.storedGuides,
                            onCellsChange = { grid = it },
                            modifier = Modifier.padding(Spacing.md),
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.grid_needs_size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    importedGrid?.let { imported ->
        FileColorsDialog(
            fileColors = imported.fileColors(),
            colors = colors,
            onDismiss = { importedGrid = null },
            onConfirm = { ids ->
                importedGrid = null
                replaceGrid(imported.withFileColors(ids))
            },
        )
    }

    pendingGrid?.let { new ->
        ConfirmDialog(
            icon = Icons.Filled.Grid4x4,
            title = stringResource(R.string.replace_grid_title),
            message = stringResource(R.string.replace_grid_message),
            confirmLabel = stringResource(R.string.replace_grid_confirm),
            onDismiss = { pendingGrid = null },
            onConfirm = {
                pendingGrid = null
                useGrid(new)
            },
        )
    }

    if (confirmDiscard) {
        DiscardGridChangesDialog(onDismiss = { confirmDiscard = false }, onConfirm = onDismiss)
    }

    if (confirmGridLoss) {
        ConfirmDialog(
            icon = Icons.Filled.Grid4x4,
            title = stringResource(R.string.grid_loss_title),
            message = stringResource(R.string.grid_loss_message),
            confirmLabel = stringResource(R.string.grid_loss_confirm),
            onDismiss = { confirmGridLoss = false },
            onConfirm = {
                confirmGridLoss = false
                newStep?.let(onConfirm)
            },
        )
    }
}

/** Asks before a form is closed with changes to a pattern grid that are not saved yet. */
@Composable
internal fun DiscardGridChangesDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    ConfirmDialog(
        icon = Icons.Filled.Grid4x4,
        title = stringResource(R.string.discard_grid_title),
        message = stringResource(R.string.discard_grid_message),
        confirmLabel = stringResource(R.string.grid_loss_confirm),
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}

internal fun StepType.icon(): ImageVector = when (this) {
    StepType.CastOn -> Icons.Filled.LinearScale
    StepType.Increases -> Icons.Filled.AddCircle
    StepType.Decreases -> Icons.Filled.RemoveCircle
    StepType.PlainRows -> Icons.Filled.Reorder
    StepType.Pattern -> Icons.Filled.Grid4x4
    StepType.Special -> Icons.Filled.AutoAwesome
}

/** All step types as a grid of selectable tiles, three per row. */
@Composable
private fun StepTypeGrid(selected: StepType, onSelect: (StepType) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        StepType.entries.chunked(3).forEach { rowTypes ->
            // Tiles in a row share the height of the tallest one, so a label that wraps does not make them uneven.
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                rowTypes.forEach { option ->
                    val isSelected = option == selected
                    Surface(
                        selected = isSelected,
                        onClick = { onSelect(option) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = Spacing.sm, horizontal = Spacing.xs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterVertically),
                        ) {
                            DuotoneIcon(option.icon())
                            Text(
                                text = stringResource(option.labelRes()),
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> EnumDropdown(
    @StringRes labelRes: Int,
    selected: T,
    options: List<T>,
    optionLabelRes: (T) -> Int,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = stringResource(optionLabelRes(selected)),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(labelRes)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(optionLabelRes(option))) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** The stitches between increases or decreases, with what the form understood of them, and of [count] of them, below. */
@Composable
private fun ShapingGapsField(
    value: String,
    onValueChange: (String) -> Unit,
    count: Int?,
    increases: Boolean,
    /** The stitches on the needles before the step, to check that the spacing fits them, and those entered for after it. */
    available: Int?,
    stitchesAfter: Int?,
) {
    val gaps = parseShapingGaps(value)
    val hint = if (gaps == null) {
        stringResource(R.string.shaping_gaps_hint)
    } else {
        val perRepeat = pluralStringResource(if (increases) R.plurals.increases_count else R.plurals.decreases_count, gaps.size, gaps.size)
        val summary = stringResource(
            R.string.shaping_gaps_summary, perRepeat, pluralStringResource(R.plurals.stitches_count, gaps.sum(), gaps.sum()),
        )
        when {
            count == null || count == 0 -> summary
            count % gaps.size == 0 -> {
                val repeats = count / gaps.size
                summary + " · " + pluralStringResource(R.plurals.pattern_repeats_count, repeats, repeats)
            }
            else -> summary + ". " + stringResource(R.string.shaping_gaps_uneven, gaps.size)
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(R.string.step_shaping_gaps)) },
        supportingText = {
            Column {
                Text(hint)
                if (gaps != null && count != null && count > 0 && available != null) {
                    // Decreases that take away more than one stitch each show in the stitches entered for after the step.
                    val removed = stitchesAfter?.let { available - it }?.takeIf { it > 0 && it % count == 0 }?.div(count) ?: 1
                    val worked = stitchesWorked(gaps, count, decreases = !increases, removed = removed)
                    Text(
                        text = when {
                            worked == available -> stringResource(R.string.shaping_fits, available)
                            worked < available -> stringResource(R.string.shaping_leaves, worked, available, available - worked)
                            else -> stringResource(R.string.shaping_too_long, worked, available)
                        },
                        color = if (worked > available) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                }
            }
        },
        isError = value.isNotBlank() && gaps == null,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The stitches after the step, for where the app can't work them out from those [before] it or gets them wrong. */
@Composable
private fun StitchesAfterField(value: String, onValueChange: (String) -> Unit, before: Int?, after: Int?, tooFew: Boolean) {
    val hint = when {
        before == null -> stringResource(R.string.stitches_unknown)
        tooFew -> stringResource(R.string.stitches_too_few, pluralStringResource(R.plurals.stitches_count, before, before))
        after == null -> pluralStringResource(R.plurals.stitches_count, before, before).let { stringResource(R.string.stitches_before, it) }
        else -> stringResource(R.string.stitches_worked_out, pluralStringResource(R.plurals.stitches_count, before, before), after)
    }
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit).take(5)) },
        label = { Text(stringResource(R.string.step_stitches_after)) },
        supportingText = { Text(hint, color = if (tooFew) MaterialTheme.colorScheme.error else Color.Unspecified) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Switches a plain rows or pattern step between tracking its length in rows or repeats and in centimeters. */
@Composable
private fun CmToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            text = stringResource(R.string.step_track_in_cm),
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** Like [NumberField], but accepts one decimal place, for lengths in centimeters. */
@Composable
private fun DecimalField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes labelRes: Int,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            // A comma is accepted as the decimal separator; at most one decimal place is kept.
            val text = input.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
            val whole = text.substringBefore('.').take(4)
            val fraction = text.substringAfter('.', "").filter(Char::isDigit).take(1)
            onValueChange(if ('.' in text) "$whole.$fraction" else whole)
        },
        label = { Text(stringResource(labelRes)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes labelRes: Int,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit).take(5)) },
        label = { Text(stringResource(labelRes)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Preview
@Composable
private fun AddStepDialogPreview() {
    KnittingTheme {
        AddStepDialog(stepNumber = 1, onDismiss = {}, onConfirm = {})
    }
}
