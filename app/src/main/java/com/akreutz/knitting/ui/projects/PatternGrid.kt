package com.akreutz.knitting.ui.projects

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akreutz.knitting.data.PaintedGrid
import com.akreutz.knitting.ui.theme.Spacing

/** How opaque the grid's lines are; they should guide the eye without competing with the cells. */
private const val GridLineAlpha = 0.6f

/** Cells are drawn between these sizes; grids too large to fit at the minimum scroll by panning. */
private val MinCellSize = 28.dp
private val MaxCellSize = 40.dp

private const val MinZoom = 0.1f
private const val MaxZoom = 4f

/** The grid's viewport never grows taller than this, so tall grids pan instead of filling the screen. */
private val MaxViewportHeight = 360.dp

/**
 * A rows × columns grid the user paints by tapping or dragging, with the tools underneath: the colors and the
 * stitch symbols, one of these layers at a time. A grid without [onCellsChange] is only shown, without the tools and
 * the Edit button. The bottom [completedRows] rows, which are knitted first, are dimmed to mark them as done.
 *
 * The cells are drawn in `PatternGridDrawing.kt`, the stitch symbols in `StitchSymbols.kt` and the tools are in
 * `PatternGridTools.kt`.
 */
@Composable
internal fun PatternGrid(
    rows: Int,
    columns: Int,
    storedStitches: String?,
    storedColors: String?,
    storedCustomColors: String?,
    modifier: Modifier = Modifier,
    /** Called with the whole grid after every tap or drag that paints; without it the grid is only shown. */
    onCellsChange: ((PaintedGrid) -> Unit)? = null,
    completedRows: Int = 0,
) {
    val editable = onCellsChange != null
    // Painting edits this local copy so drags stay smooth; it is saved when the gesture ends.
    var grid by remember(storedStitches, storedColors, storedCustomColors, rows, columns) {
        mutableStateOf(PaintedGrid.of(rows, columns, storedStitches, storedColors, storedCustomColors))
    }
    // The fixed colors, followed by the ones the user added.
    val palette = remember(grid.customColors) { PatternPalette + grid.customColors.map { yarnColorOrNull(it) } }
    var addingColor by rememberSaveable { mutableStateOf(false) }
    var layer by remember { mutableStateOf(GridLayer.Stitches) }
    var selectedTool by remember { mutableStateOf<GridTool>(GridTool.Pan) }
    var availableWidthPx by remember { mutableIntStateOf(0) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    // Pinch zoom, as a multiplier on the cell size the grid would have at rest.
    var zoom by remember { mutableFloatStateOf(1f) }
    // A saved grid is a static picture, shown whole: the tools are disabled and swipes scroll the app.
    // Grids start out saved; the user presses Edit to paint.
    var saved by remember { mutableStateOf(true) }

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // The row numbers get just the room their widest number needs, so the whole grid, numbers
    // included, starts at the card's left content edge.
    val gutterPx = with(density) {
        maxOf(MinAxisGutter.toPx(), textMeasurer.measure("$rows", labelStyle).size.width + AxisPadding.toPx())
    }
    val gutter = with(density) { gutterPx.toDp() }
    val usableWidthPx = (availableWidthPx - gutterPx).coerceAtLeast(0f)
    // Dividers have a fixed width of their own, so the cells share what is left of the viewport.
    val columnAxis = remember(columns, density) {
        AxisGeometry(columns) { with(density) { LineWeight.of(it, columns).width.toPx() } }
    }
    val rowAxis = remember(rows, density) {
        AxisGeometry(rows) { with(density) { LineWeight.of(it, rows).width.toPx() } }
    }
    val baseCellPx = ((usableWidthPx - columnAxis.linesTotal) / columns)
        .coerceIn(with(density) { MinCellSize.toPx() }, with(density) { MaxCellSize.toPx() })
    // While editing, the viewport is sized from the unzoomed grid, so pinching never resizes the layout.
    val editWidth = minOf(columnAxis.extent(baseCellPx), usableWidthPx)
    val editHeight = minOf(rowAxis.extent(baseCellPx), with(density) { MaxViewportHeight.toPx() })
    // The zoom at which the whole grid fits in the editing viewport. A saved grid always uses it,
    // which is computed rather than stored so it is right from the first frame and follows resizes.
    val fitZoom = minOf(
        (editWidth - columnAxis.linesTotal) / (baseCellPx * columns),
        (editHeight - rowAxis.linesTotal) / (baseCellPx * rows),
        1f,
    ).coerceAtLeast(MinZoom)
    val cellPx = baseCellPx * if (saved) fitZoom else zoom
    // A saved grid has no use for spare space, so its viewport hugs it and the axis numbers
    // stay right next to its edges.
    val viewWidth = if (saved) columnAxis.extent(cellPx) else editWidth
    val viewHeight = if (saved) rowAxis.extent(cellPx) else editHeight

    // Pan is stored unclamped and clamped on use, so it stays valid when sizes change.
    // A grid smaller than the viewport can sit anywhere inside it.
    fun clampedPan(offset: Offset, cell: Float = cellPx): Offset {
        val slackX = viewWidth - columnAxis.extent(cell)
        val slackY = viewHeight - rowAxis.extent(cell)
        return Offset(
            offset.x.coerceIn(minOf(0f, slackX), maxOf(0f, slackX)),
            offset.y.coerceIn(minOf(0f, slackY), maxOf(0f, slackY)),
        )
    }

    // Where the grid currently sits: filling the viewport while saved, otherwise wherever the user panned it.
    // The canvases call this while drawing, so panning only redraws them.
    fun placement() = GridPlacement(columnAxis, rowAxis, cellPx, if (saved) Offset.Zero else clampedPan(pan))

    // Starts editing from the view the saved grid was showing, centered in the larger editing viewport.
    // Leaving the form's text fields puts the keyboard away, which would cover the grid.
    val focusManager = LocalFocusManager.current
    fun startEditing() {
        focusManager.clearFocus()
        zoom = fitZoom
        pan = Offset((editWidth - columnAxis.extent(cellPx)) / 2f, (editHeight - rowAxis.extent(cellPx)) / 2f)
        saved = false
    }

    // Zooms around the pinch centroid so the cell under the fingers stays put.
    val transform by rememberUpdatedState { centroid: Offset, panChange: Offset, zoomChange: Float ->
        val newZoom = (zoom * zoomChange).coerceIn(MinZoom, MaxZoom)
        val newCellPx = baseCellPx * newZoom
        val inGrid = centroid - placement().offset
        val spotX = columnAxis.fractionAt(inGrid.x, cellPx)
        val spotY = rowAxis.fractionAt(inGrid.y, cellPx)
        val newSpot = Offset(columnAxis.positionOf(spotX, newCellPx), rowAxis.positionOf(spotY, newCellPx))
        pan = clampedPan(centroid - newSpot + panChange, newCellPx)
        zoom = newZoom
    }

    // The gesture detectors outlive recompositions, so they go through these to reach the current cells
    // instead of the ones from when they were started.
    // A stroke with a cross tool paints one cross, in the row it starts in, from the grid as it was before the stroke.
    var crossStroke by remember { mutableStateOf<CrossStroke?>(null) }
    val paint by rememberUpdatedState<(Offset) -> Unit> { position ->
        placement().cellAt(position)?.let { (row, column) ->
            val direction = (selectedTool as? GridTool.Stitch)?.value?.let(::crossDirection)
            grid = if (direction == null) {
                grid.painted(row, column, selectedTool)
            } else {
                val stroke = crossStroke ?: CrossStroke(grid, row, column).also { crossStroke = it }
                stroke.before.withCross(
                    stroke.row,
                    minOf(stroke.column, column),
                    maxOf(stroke.column, column),
                    direction,
                )
            }
        }
    }
    val commit by rememberUpdatedState {
        crossStroke = null
        onCellsChange?.invoke(grid)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        // The width is measured with onSizeChanged rather than BoxWithConstraints, because the
        // project card asks its content for intrinsic sizes, which subcomposition can't answer.
        Box(modifier = Modifier.fillMaxWidth().onSizeChanged { availableWidthPx = it.width }) {
            if (availableWidthPx > 0) {
                val gridColors = GridColors(
                    empty = MaterialTheme.colorScheme.surface,
                    // The card's own text color, the slightly brown one the project name uses.
                    stitch = LocalContentColor.current,
                    // Soft lines, so the grid reads as a picture first and a chart second.
                    line = MaterialTheme.colorScheme.outlineVariant.copy(alpha = GridLineAlpha),
                    marker = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = GridLineAlpha),
                )
                val viewWidthDp = with(density) { viewWidth.toDp() }
                val viewHeightDp = with(density) { viewHeight.toDp() }
                Column {
                    Row {
                        RowNumbers(gutter, viewHeightDp, ::placement, textMeasurer, labelStyle)
                        Canvas(
                            modifier = Modifier
                                .size(viewWidthDp, viewHeightDp)
                                // Canvas doesn't clip on its own, so cells at the edge would spill out of the
                                // viewport; clipping to a rounded shape also softens the grid's corners.
                                .clip(MaterialTheme.shapes.extraSmall)
                                .gridInput(
                                    saved = saved,
                                    tool = selectedTool,
                                    // Painting restarts its gestures when the cells move under the fingers.
                                    keys = arrayOf(rows, columns, cellPx, viewWidth, viewHeight),
                                    onTransform = { centroid, panChange, zoomChange ->
                                        transform(centroid, panChange, zoomChange)
                                    },
                                    onPaint = { paint(it) },
                                    onPaintEnd = { commit() },
                                ),
                        ) {
                            drawPatternGrid(grid, palette, placement(), completedRows, gridColors)
                        }
                    }
                    Row {
                        Spacer(Modifier.width(gutter - AxisLabelOverhang))
                        ColumnNumbers(viewWidthDp, viewWidth, ::placement, textMeasurer, labelStyle)
                    }
                }
            }
        }
        if (editable) {
            val usedColors = remember(grid.colors, palette) {
                palette.withIndex().mapNotNull { (index, color) ->
                    color?.takeIf { index > 0 && index.digitToChar(PaintedGrid.CELL_RADIX) in grid.colors }
                        ?.let { IndexedValue(index, it) }
                }
            }
            GridEditBar(
                editing = !saved,
                onEditingChange = { if (it) startEditing() else saved = true },
                layer = layer,
                onLayerSelect = {
                    // The selected tool would no longer be shown, so painting on with it would surprise.
                    if (it != layer) selectedTool = GridTool.Pan
                    layer = it
                },
                panSelected = selectedTool == GridTool.Pan,
                onPanSelect = { selectedTool = GridTool.Pan },
                usedColors = usedColors,
                customColors = grid.customColors,
            )
            AnimatedVisibility(visible = !saved) {
                LayerTools(
                    layer = layer,
                    selectedTool = selectedTool,
                    onToolSelect = { selectedTool = it },
                    palette = palette,
                    customColors = grid.customColors,
                    onAddColor = { addingColor = true },
                )
            }
        }
    }

    if (addingColor) {
        AddColorDialog(
            onDismiss = { addingColor = false },
            onAdd = { name, color ->
                addingColor = false
                // A shade the grid already has is only selected, whatever name it was entered with.
                val existing = palette.indexOf(color)
                if (existing >= 0) {
                    selectedTool = GridTool.Paint(existing)
                } else {
                    selectedTool = GridTool.Paint(palette.size)
                    grid = grid.copy(customColors = grid.customColors + name)
                    onCellsChange?.invoke(grid)
                }
            },
        )
    }
}

/** Where a stroke with a cross tool started, and the grid before it. */
private class CrossStroke(val before: PaintedGrid, val row: Int, val column: Int)

/** The grid with the cell at [row] and [column] painted with [tool]; panning paints nothing. */
private fun PaintedGrid.painted(row: Int, column: Int, tool: GridTool): PaintedGrid {
    val index = row * columns + column
    fun String.painted(value: Int) = replaceRange(index, index + 1, value.digitToChar(PaintedGrid.CELL_RADIX).toString())
    return when (tool) {
        GridTool.Pan -> this
        is GridTool.Stitch -> copy(stitches = stitches.painted(tool.value))
        is GridTool.Paint -> copy(colors = colors.painted(tool.color))
    }
}

/**
 * What a touch on the grid does: nothing while [saved], so swipes fall through to the list; pinching and panning with the
 * pan [tool]; otherwise painting, a cell at a time by tapping or along a drag, with [onPaintEnd] after each gesture.
 */
private fun Modifier.gridInput(
    saved: Boolean,
    tool: GridTool,
    keys: Array<Any>,
    onTransform: (centroid: Offset, panChange: Offset, zoomChange: Float) -> Unit,
    onPaint: (Offset) -> Unit,
    onPaintEnd: () -> Unit,
): Modifier = when {
    saved -> this
    // Keyed on the tool only: re-keying on the zoom would restart the gesture in the middle of a pinch.
    tool == GridTool.Pan -> pointerInput(GridTool.Pan) {
        detectTransformGestures { centroid, panChange, zoomChange, _ -> onTransform(centroid, panChange, zoomChange) }
    }
    else -> this
        .pointerInput(*keys) {
            detectTapGestures { position ->
                onPaint(position)
                onPaintEnd()
            }
        }
        .pointerInput(*keys) {
            detectDragGestures(
                onDragStart = { onPaint(it) },
                onDragEnd = { onPaintEnd() },
                onDragCancel = { onPaintEnd() },
            ) { change, _ ->
                change.consume()
                onPaint(change.position)
            }
        }
}
