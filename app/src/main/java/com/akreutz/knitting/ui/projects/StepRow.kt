package com.akreutz.knitting.ui.projects

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akreutz.knitting.R
import com.akreutz.knitting.data.MM_PER_CM
import com.akreutz.knitting.data.decrement
import com.akreutz.knitting.data.increment
import com.akreutz.knitting.data.ProjectColor
import com.akreutz.knitting.data.Step
import com.akreutz.knitting.data.StepType
import com.akreutz.knitting.data.TrackedStep
import com.akreutz.knitting.data.progressTarget
import com.akreutz.knitting.data.NextShaping
import com.akreutz.knitting.data.StitchCount
import com.akreutz.knitting.data.shapingGapList
import com.akreutz.knitting.data.stitchesNow
import com.akreutz.knitting.data.usesShapingRounds
import com.akreutz.knitting.ui.theme.Spacing
import java.text.NumberFormat

/**
 * One step on a project card. Collapsed, it shows the type icon, name, type and size or target;
 * tapping it expands the step's details and its type-specific tracking, which is a counter once
 * the project is in progress: then [counter] is the copy of the step being counted.
 */
@Composable
internal fun StepRow(
    step: Step,
    counter: TrackedStep?,
    onCountStep: ((TrackedStep, Int) -> Unit)?,
    modifier: Modifier = Modifier,
    /** The project's colors, which the step refers to. */
    colors: List<ProjectColor> = emptyList(),
    /** Where this step sits in a tree of steps: a branch leads to it from a line along the left edge. */
    branch: StepBranch? = null,
    /** The stitches on the needles before and after the step. */
    stitches: StitchCount? = null,
) {
    var expanded by rememberSaveable(step.id, counter?.copy) { mutableStateOf(false) }
    val rows = step.patternRows
    val columns = step.patternColumns
    val hasGrid = step.type == StepType.Pattern && rows != null && columns != null
    val hasCounter = counter != null && step.progressTarget() != null
    val yarns = remember(step.colorIds, colors) { colors.yarns(step.colorIds) }
    val details = step.targetDetails() + listOfNotNull(
        stitches?.changeText(step.type)?.let { StepDetail(R.string.detail_stitches, it) },
    ) + step.detailItems()
    val description = details.firstOrNull { it.labelRes == null }
    val labeledDetails = details.filter { it.labelRes != null }
    val hasContent = hasGrid || hasCounter || details.isNotEmpty()

    // The branch meets the header row at its middle, so the header's height places it.
    var headerHeight by remember { mutableIntStateOf(0) }
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val treeModifier = if (branch == null) {
        Modifier
    } else {
        Modifier
            .drawBehind {
                val x = TREE_LINE_X.toPx()
                val branchY = Spacing.sm.toPx() + headerHeight / 2f
                val stroke = TREE_LINE_WIDTH.toPx()
                // The trunk comes down from the row above and carries on to the next one, unless this is the last.
                drawLine(lineColor, Offset(x, 0f), Offset(x, if (branch.isLast) branchY else size.height), stroke)
                drawLine(lineColor, Offset(x, branchY), Offset(TREE_GUTTER.toPx() - TREE_BRANCH_GAP.toPx(), branchY), stroke)
            }
            .padding(start = TREE_GUTTER, top = Spacing.sm, bottom = Spacing.sm)
    }
    Column(modifier = modifier.fillMaxWidth().then(treeModifier)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { headerHeight = it.height }
                .clickable(enabled = hasContent) { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DuotoneIcon(step.type.icon(), modifier = Modifier.padding(end = Spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = step.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                // Known colors are shown as yarn balls beside the text; if any is unknown, they are written out after the type.
                Text(
                    text = listOfNotNull(stringResource(step.type.labelRes()), yarns.names().takeIf { !yarns.allShown() })
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            YarnBalls(yarns, modifier = Modifier.padding(horizontal = Spacing.sm))
            if (hasContent) {
                ExpandChevron(expanded)
            }
        }
        AnimatedVisibility(visible = expanded && hasContent) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                description?.let { Text(text = it.value, style = MaterialTheme.typography.bodyMedium) }
                if (labeledDetails.isNotEmpty()) {
                    DetailChips(labeledDetails)
                }
                if (hasCounter) {
                    StepCounter(counter, onCountStep)
                }
                if (hasGrid) {
                    // Framed so the grid reads as its own area; it is painted in the step form.
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        PatternGrid(
                            rows = rows,
                            columns = columns,
                            storedStitches = step.patternStitches,
                            storedColors = step.patternColors,
                            storedColorIds = step.patternColorIds,
                            colors = colors,
                            storedGuides = step.patternGuides,
                            modifier = Modifier.padding(Spacing.md),
                        )
                    }
                }
            }
        }
    }
}

/** How a step hangs off the tree's trunk: the last one ends it, like "└" instead of "├". */
internal enum class StepBranch(val isLast: Boolean) {
    Inner(isLast = false),
    Last(isLast = true),
}

/** The branch for the step at [index] of [count]. */
internal fun stepBranchAt(index: Int, count: Int): StepBranch =
    if (index == count - 1) StepBranch.Last else StepBranch.Inner

/**
 * Room left of the content for the trunk and the branches. The trunk's outer edge lines up with the
 * drawn edge of an icon, which sits [ICON_GLYPH_INSET] inside the icon's box, not with the row's edge.
 */
private val TREE_GUTTER = 20.dp
private val TREE_BRANCH_GAP = 6.dp
private val TREE_LINE_WIDTH = 2.dp
private val ICON_GLYPH_INSET = 2.dp
private val TREE_LINE_X = ICON_GLYPH_INSET + TREE_LINE_WIDTH / 2

/** Plural of the unit a step's counter counts, or null for steps without a counter. */
@PluralsRes
internal fun Step.unitRes(): Int? = when (type) {
    StepType.CastOn -> R.plurals.stitches_count
    StepType.Increases -> R.plurals.increases_count
    StepType.Decreases -> R.plurals.decreases_count
    StepType.PlainRows -> R.plurals.rows_count
    StepType.Pattern -> R.plurals.pattern_repeats_count
    StepType.Special -> null
}

/** [count] with its unit, e.g. "12 rows" or "2.5 cm"; [count] is in millimeters for centimeter steps. */
@Composable
internal fun Step.amountText(count: Int): String {
    val unit = unitRes() ?: return count.toString()
    return if (trackInCm) {
        stringResource(R.string.cm_value, formatCm(count))
    } else {
        pluralStringResource(unit, count, count)
    }
}

/** Millimeters as centimeters in the user's locale, with a decimal only when there is one. */
internal fun formatCm(mm: Int): String =
    NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(mm / MM_PER_CM.toDouble())

/** One entered detail of a step; a null [labelRes] marks free text that has no label, like a description. */
internal data class StepDetail(@StringRes val labelRes: Int?, val value: String)

/** The details the user entered for the step's type. The color is not among them: it is shown with the step's type. */
internal fun Step.detailItems(): List<StepDetail> = when (type) {
    StepType.CastOn -> listOfNotNull(
        method?.let { StepDetail(R.string.detail_method, it) },
        needleSize?.let { StepDetail(R.string.detail_needle_size, it) },
    )
    StepType.Increases, StepType.Decreases -> listOfNotNull(pattern?.let { StepDetail(R.string.detail_shaping_pattern, it) })
    StepType.Special -> listOfNotNull(description?.let { StepDetail(null, it) })
    else -> emptyList()
}

/** The entered details and the [colors] in one line, for places with no room to label them. */
internal fun Step.details(colors: String?): String =
    (detailItems().map { it.value } + listOfNotNull(colors)).joinToString(" · ")

/** A step's labeled details as small chips that wrap onto further lines when they do not fit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailChips(details: List<StepDetail>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        details.forEach { detail ->
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)) {
                    detail.labelRes?.let {
                        Text(
                            text = stringResource(it),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(text = detail.value, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** The stitch pattern and the target of a step, as details to show once it is expanded. */
@Composable
private fun Step.targetDetails(): List<StepDetail> {
    val target = progressTarget()
    val kind = rowPattern?.let { StepDetail(R.string.step_row_pattern, stringResource(it.labelRes())) }
    // A step that is only checked off has no amount to show.
    val amount = (target ?: targetRows)?.takeIf { unitRes() != null }
        ?.let { StepDetail(if (trackInCm) R.string.detail_target_length else R.string.detail_target_count, amountText(it)) }
    val interval = shapingInterval?.takeIf { usesShapingRounds() }
        ?.let { StepDetail(R.string.detail_shaping_interval, pluralStringResource(R.plurals.shaping_interval_value, it, it)) }
    val gaps = shapingGaps?.takeIf { shapingGapList() != null }
        ?.let { StepDetail(R.string.detail_shaping_interval, stringResource(R.string.shaping_gaps_value, it)) }
    return listOfNotNull(kind, amount, interval, gaps)
}

/**
 * The stitches on the needles over a step of [type], like "68 → 78 stitches", or null when they are not known after it
 * or are just those of a cast-on, which shows them itself.
 */
@Composable
internal fun StitchCount.changeText(type: StepType): String? {
    val end = after ?: return null
    if (before == null && type == StepType.CastOn) return null
    val text = pluralStringResource(R.plurals.stitches_count, end, end)
    return if (before == null || before == end) text else "$before → $text"
}

/** The stitches on the needles while the step is knitted, like "70 stitches now · 78 at the end"; null when unknown. */
@Composable
internal fun TrackedStep.needlesText(count: StitchCount): String? {
    if (step.type == StepType.CastOn && count.before == null) return null
    val now = stitchesNow(count)
    val end = count.after
    val first = now ?: count.before
    if (first == null) return end?.let { stringResource(R.string.stitches_at_end, pluralStringResource(R.plurals.stitches_count, it, it)) }
    val stitches = pluralStringResource(R.plurals.stitches_count, first, first)
    if (first == end && now != null) return stitches
    return listOfNotNull(
        stringResource(if (now != null) R.string.stitches_now else R.string.stitches_at_start, stitches),
        end?.let { stringResource(R.string.stitches_at_end, it.toString()) },
    ).joinToString(" · ")
}

/** What to do next on a step of [type] spaced by stitches, like "Knit 7, then increase". */
@Composable
internal fun NextShaping.instruction(type: StepType): String {
    val increases = type == StepType.Increases
    return if (stitches == 0) {
        stringResource(if (increases) R.string.shaping_increase_now else R.string.shaping_decrease_now)
    } else {
        stringResource(if (increases) R.string.shaping_knit_then_increase else R.string.shaping_knit_then_decrease, stitches)
    }
}

/** Where in the repeats that is, like "Repeat 1 of 2 · increase 3 of 5", or null when the count says it already. */
@Composable
internal fun NextShaping.position(type: StepType): String? = if (!hasPosition) null else stringResource(
    if (type == StepType.Increases) R.string.shaping_increase_position else R.string.shaping_decrease_position,
    repeat, repeats, index, perRepeat,
)

/** The label on a counter's buttons, like "+1", "−1" or "Mark done", in the font of the app's titles. */
@Composable
internal fun CounterButtonLabel(text: String) {
    Text(text = text, fontFamily = MaterialTheme.typography.titleLarge.fontFamily)
}

/** A changing count slides up into place while the old value fades out. */
internal fun <S> AnimatedContentTransitionScope<S>.countTransition(): ContentTransform =
    (slideInVertically(tween(200)) { it / 2 } + fadeIn(tween(200))) togetherWith fadeOut(tween(100))

@Composable
internal fun StepCounter(
    tracked: TrackedStep,
    onCountStep: ((TrackedStep, Int) -> Unit)?,
    modifier: Modifier = Modifier,
    buttonColors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
) {
    val step = tracked.step
    val target = step.progressTarget() ?: return
    val haptics = LocalHapticFeedback.current
    // A light tick for every count, a firmer confirmation when a count reaches its target.
    fun tap(delta: Int) {
        val reachesTarget = delta > 0 && tracked.progress + tracked.increment() >= target
        haptics.performHapticFeedback(if (reachesTarget) HapticFeedbackType.Confirm else HapticFeedbackType.SegmentTick)
        onCountStep?.invoke(tracked, delta)
    }
    if (step.type == StepType.Special) {
        val done = tracked.progress >= target
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedContent(
                targetState = done,
                transitionSpec = { countTransition() },
                label = "step done",
                modifier = Modifier.weight(1f),
            ) { isDone ->
                Text(
                    text = stringResource(if (isDone) R.string.step_done else R.string.step_not_done),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (onCountStep != null) {
                FilledTonalButton(onClick = { tap(if (done) -1 else 1) }, colors = buttonColors) {
                    CounterButtonLabel(stringResource(if (done) R.string.undo else R.string.mark_done))
                }
            }
        }
        return
    }
    if (step.unitRes() == null) return
    val increment = tracked.increment()
    val decrement = tracked.decrement()
    // Centimeter steps count in millimeters but their buttons are labeled in centimeters.
    fun label(amount: Int) = if (step.trackInCm) formatCm(amount) else amount.toString()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = stringResource(
                R.string.step_progress,
                if (step.trackInCm) formatCm(tracked.progress) else tracked.progress.toString(),
                step.amountText(target),
            ),
            transitionSpec = { countTransition() },
            label = "step progress",
            modifier = Modifier.weight(1f),
        ) { text ->
            Text(text = text, style = MaterialTheme.typography.titleMedium)
        }
        if (onCountStep != null) {
            FilledTonalButton(
                onClick = { tap(-1) },
                enabled = tracked.progress > 0,
                colors = buttonColors,
            ) {
                CounterButtonLabel(stringResource(R.string.remove_count, label(decrement)))
            }
            FilledTonalButton(
                onClick = { tap(1) },
                enabled = tracked.progress < target,
                colors = buttonColors,
                modifier = Modifier.padding(start = Spacing.sm),
            ) {
                CounterButtonLabel(stringResource(R.string.add_count, label(increment)))
            }
        }
    }
}
