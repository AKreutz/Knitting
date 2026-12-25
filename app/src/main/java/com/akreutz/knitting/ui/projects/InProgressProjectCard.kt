package com.akreutz.knitting.ui.projects

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.data.Project
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.ProjectTracking
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.TrackedPart
import com.akreutz.knitting.data.TrackedStep
import com.akreutz.knitting.data.isDone
import com.akreutz.knitting.data.nextShaping
import com.akreutz.knitting.data.StitchCount
import com.akreutz.knitting.data.stitchCounts
import com.akreutz.knitting.data.progressTarget
import com.akreutz.knitting.data.usesShapingRounds
import com.akreutz.knitting.data.weightedProgress
import com.akreutz.knitting.ui.theme.Spacing
import java.util.concurrent.TimeUnit

/**
 * The card for a project being knitted: overall progress up top, the part copies to pick from when the
 * project has several, the step to work on right now front and center with its counter or pattern grid,
 * and the remaining steps of the part copy tucked away below.
 */
@Composable
internal fun InProgressProjectCard(
    tracking: ProjectTracking,
    modifier: Modifier = Modifier,
    onResetClick: (() -> Unit)? = null,
    onFinishClick: (() -> Unit)? = null,
    onCountStep: ((TrackedStep, Int) -> Unit)? = null,
    onPatternRowStep: ((TrackedStep, Int) -> Unit)? = null,
    onSelectPart: ((TrackedPart) -> Unit)? = null,
) {
    val shape = MaterialTheme.shapes.medium
    val project = tracking.project
    // Progress and finishing cover every copy of every part; the steps shown are those of the active copy.
    val allSteps = tracking.steps
    val countable = allSteps.filter { it.step.progressTarget() != null }
    val doneCount = countable.count { it.isDone() }
    val active = tracking.active
    val steps = active?.steps.orEmpty()
    val current = steps.currentStep()
    val stitches = stitchCounts(steps.map { it.step })
    // With no current step everything is done, so every step counts as previous.
    val currentIndex = steps.indexOfFirst { it.id == current?.id }.takeIf { it >= 0 } ?: steps.size
    val previous = steps.take(currentIndex)
    val next = steps.drop(currentIndex + 1)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
    ) {
        // Same status-colored strip as the basic project card, drawn behind the content so it follows the card while it animates.
        val accentColor = project.status.accentColor()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(accentColor, size = Size(Spacing.accentStrip.toPx(), size.height))
                }
                .padding(start = Spacing.accentStrip + Spacing.lg, top = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = project.name, style = MaterialTheme.typography.titleLarge)
                    dayCount(project)?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
            project.description?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
            val overallProgress = allSteps.weightedProgress()
            if (countable.isNotEmpty() && overallProgress != null) {
                val animatedOverall by animateFloatAsState(overallProgress, label = "overall progress")
                LinearProgressIndicator(
                    progress = { animatedOverall },
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.md),
                    drawStopIndicator = {},
                    gapSize = 0.dp,
                )
                Text(
                    text = pluralStringResource(R.plurals.steps_done_summary, countable.size, doneCount, countable.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.xs),
                )
            }
            if (tracking.hasSeveralParts && active != null) {
                PartChips(tracking.parts, active, onSelectPart, modifier = Modifier.padding(top = Spacing.md))
            }
            val partKey = "${project.id}-${active?.part?.id}-${active?.copy}"
            CollapsibleSteps(
                titleRes = R.string.previous_steps,
                steps = previous,
                colors = tracking.colors,
                stitches = stitches,
                stateKey = "$partKey-previous",
                onCountStep = onCountStep,
            )
            if (steps.isNotEmpty()) {
                CurrentStepPanel(
                    currentStep = current,
                    colors = tracking.colors,
                    stitches = stitches,
                    doneText = stringResource(
                        if (doneCount < countable.size) R.string.part_steps_done else R.string.all_steps_done,
                    ),
                    onCountStep = onCountStep,
                    onPatternRowStep = onPatternRowStep,
                    modifier = Modifier.padding(top = Spacing.md),
                )
            }
            CollapsibleSteps(
                titleRes = R.string.next_steps,
                steps = next,
                colors = tracking.colors,
                stitches = stitches,
                stateKey = "$partKey-next",
                onCountStep = onCountStep,
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                OutlinedButton(onClick = { onResetClick?.invoke() }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.reset))
                }
                Button(
                    onClick = { onFinishClick?.invoke() },
                    enabled = doneCount == countable.size,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.finish))
                }
            }
        }
    }
}

/**
 * One chip per part copy, like "Front", "Sleeve 1" and "Sleeve 2", each with how much of it is done; the
 * selected one is [active], and tapping another makes it the one worked on.
 */
@Composable
private fun PartChips(
    parts: List<TrackedPart>,
    active: TrackedPart,
    onSelectPart: ((TrackedPart) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        parts.forEach { part ->
            // A part with nothing to count is done, like its check mark says.
            val percent = ((part.steps.weightedProgress() ?: 1f) * 100).toInt()
            FilterChip(
                selected = part.isPart(active.part.id, active.copy),
                onClick = { onSelectPart?.invoke(part) },
                label = { Text(stringResource(R.string.part_chip, partLabel(part), percent)) },
                leadingIcon = if (part.isDone()) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun CurrentStepPanel(
    currentStep: TrackedStep?,
    colors: List<ProjectColor>,
    stitches: Map<Long, StitchCount>,
    doneText: String,
    onCountStep: ((TrackedStep, Int) -> Unit)?,
    onPatternRowStep: ((TrackedStep, Int) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(12.dp)
    Surface(
        // Split diagonally into the app's two colors, the same way as the two-tone icons.
        modifier = modifier
            .fillMaxWidth()
            .background(diagonalSplitBrush(primary, secondary), shape),
        shape = shape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSecondary,
    ) {
        // Moving on to the next step swaps the panel's content with a short scale-and-fade; counting within a step does not.
        AnimatedContent(
            targetState = currentStep,
            // Switching to another copy of the same step counts as moving on.
            contentKey = { it?.let { step -> step.id to step.copy } },
            transitionSpec = {
                (fadeIn(tween(300, delayMillis = 100)) + scaleIn(tween(300, delayMillis = 100), initialScale = 0.92f)) togetherWith
                    fadeOut(tween(100))
            },
            label = "current step",
        ) { shown ->
        Column(modifier = Modifier.padding(Spacing.md)) {
            if (shown == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Celebration,
                        contentDescription = null,
                        modifier = Modifier.scale(rememberPopInScale()),
                    )
                    Text(
                        text = doneText,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
                return@Column
            }
            val tracked = shown
            val step = tracked.step
            // Known yarn colors are shown as yarn balls beside the heading; if any is unknown, they are written in the details.
            val yarns = remember(step.colorIds, colors) { colors.yarns(step.colorIds) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The balls are centered across both lines of the heading: the label and the step's name.
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.current_step).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        text = "${step.name} · ${stringResource(step.type.labelRes())}",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                // The card's own cream behind each ball, so its outline and needles stand out from the panel's colors.
                YarnBalls(
                    yarns,
                    modifier = Modifier.padding(start = Spacing.sm),
                    ballModifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(10.dp))
                        .padding(4.dp),
                )
            }
            val details = listOfNotNull(
                step.rowPattern?.let { stringResource(it.labelRes()) },
                step.details(colors = yarns.names().takeIf { !yarns.allShown() }).ifEmpty { null },
            ).joinToString(" · ")
            if (details.isNotEmpty()) {
                Text(text = details, style = MaterialTheme.typography.bodySmall)
            }
            stitches[step.id]?.let { tracked.needlesText(it) }?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall)
            }
            val target = step.progressTarget()
            if (target != null) {
                // A single check-off has nothing to show a bar for.
                val animatedProgress by animateFloatAsState(
                    targetValue = (tracked.progress / target.toFloat()).coerceIn(0f, 1f),
                    label = "step progress bar",
                )
                if (step.type != StepType.Special) LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = MaterialTheme.colorScheme.onSecondary,
                    trackColor = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                    drawStopIndicator = {},
                    gapSize = 0.dp,
                )
                StepCounter(tracked, onCountStep, modifier = Modifier.padding(top = Spacing.xs), buttonColors = panelButtonColors())
            }
            val rows = step.patternRows
            val columns = step.patternColumns
            if (step.type == StepType.Pattern && rows != null && columns != null) {
                // The panel's content color is light on its colored background; the grid has its own
                // light cells, so its symbols keep the card's regular text color.
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    PatternGrid(
                        rows = rows,
                        columns = columns,
                        storedStitches = step.patternStitches,
                        storedColors = step.patternColors,
                        storedColorIds = step.patternColorIds,
                        colors = colors,
                        storedGuides = step.patternGuides,
                        completedRows = tracked.patternRow,
                        modifier = Modifier.padding(top = Spacing.sm),
                    )
                }
            }
            if (step.type == StepType.Pattern && rows != null && target != null && onPatternRowStep != null) {
                PatternRowCounter(tracked, rows, target, onPatternRowStep, panelButtonColors())
            }
            val interval = step.shapingInterval
            if (step.usesShapingRounds() && interval != null && target != null && onPatternRowStep != null) {
                ShapingRoundCounter(tracked, interval, target, onPatternRowStep, panelButtonColors())
            }
            tracked.nextShaping()?.let { next ->
                AnimatedContent(
                    targetState = next.instruction(step.type),
                    transitionSpec = { countTransition() },
                    label = "next shaping",
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
                ) { shown ->
                    Text(text = shown, style = MaterialTheme.typography.titleMedium)
                }
                next.position(step.type)?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
            }
        }
        }
    }
}

/**
 * Colors for the tonal buttons on the two-toned current-step panel: the card's cream instead of pale
 * sage, and a ghosted version of it when inactive, so the split shows through.
 */
@Composable
private fun panelButtonColors(): ButtonColors {
    val colors = MaterialTheme.colorScheme
    return ButtonDefaults.filledTonalButtonColors(
        containerColor = colors.surfaceContainerHighest,
        contentColor = colors.onSurface,
        disabledContainerColor = colors.surfaceContainerHighest.copy(alpha = 0.35f),
        disabledContentColor = colors.onSecondary.copy(alpha = 0.6f),
    )
}

/**
 * [first] in the top right and [second] in the bottom left, divided by the shape's own diagonal from
 * the top left to the bottom right corner. The gradient axis is perpendicular to that diagonal and
 * sized to just reach the two other corners, so the split runs corner to corner on any proportions.
 */
internal fun diagonalSplitBrush(first: Color, second: Color): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h / 2f)
        // Half the axis: the normal (h, -w) of the diagonal, scaled so its ends touch the corners.
        val scale = w * h / (w * w + h * h)
        val half = Offset(scale * h, -scale * w)
        return LinearGradientShader(
            from = center + half,
            to = center - half,
            colors = listOf(first, first, second, second),
            colorStops = listOf(0f, 0.5f, 0.5f, 1f),
        )
    }
}

/** Counts the rows knitted within the current repeat of a pattern; the last row completes the repeat. */
@Composable
private fun PatternRowCounter(
    step: TrackedStep,
    rows: Int,
    repeats: Int,
    onRowStep: (TrackedStep, Int) -> Unit,
    buttonColors: ButtonColors,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = pluralStringResource(R.plurals.pattern_row_progress, rows, step.patternRow, rows),
            transitionSpec = { countTransition() },
            label = "pattern row progress",
            modifier = Modifier.weight(1f),
        ) { text ->
            Text(text = text, style = MaterialTheme.typography.titleMedium)
        }
        FilledTonalButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onRowStep(step, -1)
            },
            enabled = step.step.trackInCm || step.progress > 0 || step.patternRow > 0,
            colors = buttonColors,
        ) {
            CounterButtonLabel(stringResource(R.string.remove_count, "1"))
        }
        FilledTonalButton(
            onClick = {
                // The last row of a repeat completes it, which deserves the firmer confirmation.
                haptics.performHapticFeedback(
                    if (step.patternRow == rows - 1) HapticFeedbackType.Confirm else HapticFeedbackType.SegmentTick,
                )
                onRowStep(step, 1)
            },
            enabled = step.step.trackInCm || step.progress < repeats,
            colors = buttonColors,
            modifier = Modifier.padding(start = Spacing.sm),
        ) {
            CounterButtonLabel(stringResource(R.string.add_count, "1"))
        }
    }
}

/** Counts the rounds between the increases or decreases of a shaping step; the last round of the interval makes one. */
@Composable
private fun ShapingRoundCounter(
    step: TrackedStep,
    interval: Int,
    count: Int,
    onRoundStep: (TrackedStep, Int) -> Unit,
    buttonColors: ButtonColors,
) {
    val haptics = LocalHapticFeedback.current
    val increases = step.step.type == StepType.Increases
    val due = step.progress < count && step.patternRow == interval - 1
    val text = stringResource(R.string.shaping_round_progress, step.patternRow + 1, interval) +
        if (due) " · " + stringResource(if (increases) R.string.shaping_increase_now else R.string.shaping_decrease_now) else ""
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = text,
            transitionSpec = { countTransition() },
            label = "shaping round progress",
            modifier = Modifier.weight(1f),
        ) { shown ->
            Text(text = shown, style = MaterialTheme.typography.titleMedium)
        }
        FilledTonalButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onRoundStep(step, -1)
            },
            enabled = step.progress > 0 || step.patternRow > 0,
            colors = buttonColors,
        ) {
            CounterButtonLabel(stringResource(R.string.remove_count, "1"))
        }
        FilledTonalButton(
            onClick = {
                haptics.performHapticFeedback(if (due) HapticFeedbackType.Confirm else HapticFeedbackType.SegmentTick)
                onRoundStep(step, 1)
            },
            enabled = step.progress < count,
            colors = buttonColors,
            modifier = Modifier.padding(start = Spacing.sm),
        ) {
            CounterButtonLabel(stringResource(R.string.add_count, "1"))
        }
    }
}

@Composable
private fun CollapsibleSteps(
    @StringRes titleRes: Int,
    steps: List<TrackedStep>,
    colors: List<ProjectColor>,
    stitches: Map<Long, StitchCount>,
    stateKey: String,
    onCountStep: ((TrackedStep, Int) -> Unit)?,
) {
    var expanded by rememberSaveable(stateKey) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(top = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(titleRes, steps.size),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        ExpandChevron(expanded)
    }
    // Explicit, because outside a Column scope the default would expand diagonally from the corner.
    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Column {
            steps.forEach { tracked ->
                StepRow(
                    step = tracked.step,
                    counter = tracked,
                    colors = colors,
                    stitches = stitches[tracked.id],
                    onCountStep = onCountStep,
                    modifier = Modifier.padding(top = Spacing.sm),
                )
            }
        }
    }
}

/** The part copy's name and number, like "Sleeve 2", or a stand-in for a part without a name. */
@Composable
internal fun partLabel(part: TrackedPart): String =
    part.label.ifBlank { stringResource(R.string.part_unnamed) }

/**
 * The step to work on next: the first counted step that is not finished, else the first pattern
 * step without a repeat count (it is reference material and never blocks progress), else null
 * when all is done.
 */
private fun List<TrackedStep>.currentStep(): TrackedStep? =
    firstOrNull { it.step.progressTarget() != null && !it.isDone() }
        ?: firstOrNull { it.step.progressTarget() == null && it.step.type == StepType.Pattern }

@Composable
private fun dayCount(project: Project): String? {
    val startedAt = project.startedAt ?: return null
    val days = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis() - startedAt).toInt() + 1
    return stringResource(R.string.day_count, days)
}
