# Color tools for the browser grid editor

## Intent

The browser grid editor (`docs/superpowers/specs/2026-12-08-browser-grid-editor-design.md`) paints the way the phone
does: cell by cell, or a drag along a row or column. For colorwork charts on a big screen that is slow: backgrounds,
blocks, symmetric motifs and repeated motifs all have to be painted cell by cell. The user wants drawing tools for
colorwork in the browser, so a chart is drawn in a few gestures instead of hundreds of clicks.

All nine tools are designed here together and built later in stages, one after another (see *Stages*).

Success: a symmetric colorwork chart (a star or snowflake motif repeated over a background) is drawn on the laptop
with boxes, fill, mirror lines and paste, and the phone shows exactly that grid.

## Goals

**Only the Colors layer gets the new tools.** The Stitches and Guide lines layers work exactly as today, and no new
tool ever changes stitches or guide lines.

On the Colors layer, while editing:

- **Modes**, one active at a time: **Paint** (today's click and drag, the default), **Rectangle**, **Fill**,
  **Select**. Shortcuts P, R, F, S while the grid has the focus.
- **Right-click erase.** The right button does what the active mode does, with *No color*: right-drag erases cells,
  a right-dragged box clears the box, a right-click in Fill clears the area. The browser's context menu is suppressed
  over the grid (on the Colors layer). In Select mode the right button does nothing.
- **Eyedropper.** Alt+click on a cell, in any mode, makes that cell's color the current color (*No color* for an
  empty cell). It paints nothing and is no undo step.
- **Shift+click line.** In Paint mode, Shift+click paints a straight line (diagonals included, the same cell steps as
  `cellsBetween`) from the last clicked cell to this one, in the current color, or with the right button in *No
  color*. The "last clicked cell" is the last cell where a Paint click or stroke started; without one, Shift+click
  paints just that cell.
- **Rectangle.** Drag from one cell to another: the box between them, both included, is filled. A preview shows while
  dragging.
- **Fill.** Click a cell: every cell connected to it through side neighbors (not diagonals) that has the same color
  gets the current color.
- **Mirror lines.** Toggles **Mirror ⟷** (a vertical line, mirroring left and right) and **Mirror ↕** (a horizontal
  line, mirroring top and bottom); both on gives four-way symmetry. Switching one on shows its line at the grid's
  center; the user drags it to move it. A line snaps to cell edges and cell centers (half-cell steps), so an even and
  an odd motif can both be mirrored. Cells mirrored outside the grid are dropped. Paint, Shift+click lines, Rectangle,
  Fill and placing a paste are mirrored; moving a selection and Replace all are not.
  - *My call:* a line is dragged only by a handle at its end, outside the cells (in the axis-number gutter or margin);
    over the cells it takes no pointer events, so the cells under it, often a motif's center column, paint as usual.
  - *My call:* Fill mirrors the **filled area**, not the click: it fills once from the clicked cell, then paints the
    mirror images of the filled cells. On a chart whose other half is still empty this gives the symmetric result
    (filling from the mirrored cell would flood the whole empty half).
- **Select.** Drag a box to select cells (a dashed box). Then:
  - **Ctrl+C** copies, **Ctrl+X** cuts (the cells become *No color*), **Delete** / **Backspace** clears to *No color*;
  - dragging inside the selection moves its cells; the place it leaves becomes *No color*, and the moved cells' *No
    color* cells do not paint (as for paste);
  - **Flip ⟷**, **Flip ↕** and **Rotate 90°** (clockwise) buttons act on the selection in place. A rotated selection
    that is not square turns about its top left cell; cells outside the grid are dropped. *My call:* in place, the
    block is lifted, transformed and put back **opaque** (its *No color* cells overwrite, so no remains of the old
    motif show through); cells the rotated block no longer covers become *No color*; the selection box follows the
    new shape.
  - Esc, a click outside the selection, switching mode or switching layer drops the selection.
- **Paste.** **Ctrl+V** picks up the clipboard as a floating block under the pointer, previewed; a click places it with
  its top left cell on the cell under the pointer, Esc cancels. **One placement per Ctrl+V** (the user's choice): the
  click places the block once, as one undo step, and ends the paste; another copy needs another Ctrl+V. *My calls:*
  Ctrl+V works in every mode of the Colors layer and switches to Select; switching mode or layer cancels a floating
  paste; Ctrl+V with an empty clipboard does nothing. While it floats, the Flip and Rotate buttons act on it.
  The block's *No color* cells do not paint, so a motif pastes onto a painted background. Mirror lines apply when it is
  placed. Cells past the grid's edges are clipped.
- **Clipboard across grids.** The clipboard is one for the whole page: copy in one pattern step's grid, paste in
  another, also in another project opened later, until the page reloads. It holds the block's colors and the names and
  shades of the added colors it uses. Pasting adds the added colors the target grid lacks (matched by name, case
  ignored); if that would take it past `MAX_CUSTOM_COLORS`, the paste is refused with a message.
- **Replace all…** opens a row with a *from* and a *to* color picker (the grid's colors, *No color* included) and
  **Replace**. With a selection, only the selection's cells are replaced; otherwise the whole grid.
- **Undo.** Every stroke, line, box, fill, cut, clear, move, flip, rotate, paste and replace is one undo step, as today
  (an action that changes nothing is none). Selecting, moving a mirror line, the eyedropper and switching modes are
  no undo steps.
- Both languages for every label, tooltip and message.

## Non-goals

- Any of these tools on the Stitches or Guide lines layer (crosses, leaning stitches). Maybe later; the knitting-mirror
  question (cross left ↔ right, SSK ↔ K2tog, M1L ↔ M1R) is left open for then.
- The tools on the phone.
- The system clipboard (copying between browser tabs or into a file).
- Outlined rectangles, ellipses, arrow-key painting, nudging a selection with the keys.
- Saving the mirror lines with the grid.

## Anti-goals

- Today's painting broken: the Stitches and Guide lines layers, crosses, and plain Paint on the Colors layer must behave
  exactly as now.
- A grid the server refuses or the phone draws differently: every result must be an ordinary grid (color digits in
  range, every used added color named, at most `MAX_CUSTOM_COLORS` names).
- Losing work silently: a refused paste says why; a dropped selection or floating paste changes no cells; undo steps
  never swallow or split an action.
- Slow painting: a fill or a box on a 50 × 50 grid, and dragging a floating paste, must stay smooth.

## Constraints

- Everything from the browser grid editor spec still holds: plain HTML/JS without a build step, the page's look, both
  languages, PIN on `/api/*`, `./gradlew lint` before each commit, emulator only.
- The cell format is unchanged; these tools only change the `colors` string (and add `colorNames`/`customColors` when
  pasting). The server's checks need no change. Unused added colors are dropped by the server on save as today.
- Pure functions (no page) get tests in a test page like `grid-test.html`, run with headless Chrome.

## Approaches considered

- **A. Grow `grid.js`.** The operations go into its tested pure part, the modes into the editor. One file, but it
  roughly doubles to ~1,100 lines, and Paint's stroke code would share its handlers with four new modes, the easiest
  way to break today's painting.
- **B. A second file for the Colors tools (chosen).** A new `colortools.js` holds the pure operations and one handler
  per mode; `grid.js` hands pointer and key events on the Colors layer to the active mode. Today's colors painting
  becomes the Paint mode; the other layers keep their code paths. Cost: the phone serves one more file.
- **C. Rebuild the editor on a canvas.** Faster with huge grids, easy previews, but redraws everything `patternGrid`
  already draws, for features that work on top of it. Rejected.

The user picked B.

## Shape of the solution

- **`app/src/main/assets/web/colortools.js`**, loaded by `index.html` after `grid.js`, served at `GET /colortools.js`
  like `/grid.js` (`CounterWebServer`, `WebCounterService`, a `WebTest` case).
  - A pure part, no page, never changing its inputs, on a grid's colors as `{ rows, cols, colors }` or on blocks
    `{ rows, cols, colors }` cut from one: line cells, box cells, flood fill, mirrored cells for a set of mirror lines,
    copy/cut/clear a box, flip and rotate a block, place a block (skipping *No color*, clipping, with mirror lines),
    replace a color (in a box or the whole grid), and merging a block's added colors into a grid's.
  - Mode handlers with one shape, such as `{ down(e, cell), move(e, cell), up(e), key(e), overlay() }`, that build the
    next grid from the history's current one and hand it back to the editor, which pushes it as one undo step.
- **`grid.js`** changes only where needed: on the Colors layer, pointer events (left and right button), the context
  menu and keys go to the active mode; the toolbar shows the mode buttons, mirror toggles, the Flip/Rotate buttons
  (enabled with a selection or a floating paste) and Replace all…; `ui` keeps per grid the mode, the mirror lines, the
  last clicked cell and the selection. Paint mode keeps today's stroke behavior for the Colors layer.
- **Overlay.** Selection box, mirror lines, Rectangle preview and floating paste are drawn in a see-through layer over
  the grid (positioned with the same cell size and gutter as `cellAt`), so `patternGrid` and its drawing stay
  untouched. Mirror lines take pointer events where they are drawn (a few pixels wide) so they can be dragged.
- **Clipboard** in a page-level variable (in `colortools.js`), not in a grid's `ui`.

## Stages

Each stage is usable and committed on its own:

1. **Paint extras:** the mode plumbing with Paint as the only mode, right-click erase, Alt+click eyedropper, Shift+click
   lines, the `colortools.js` route and test page.
2. **Rectangle and Fill** modes.
3. **Mirror lines**, applied to Paint, lines, Rectangle and Fill.
4. **Select**, with copy, cut, clear, move, paste across grids, flip and rotate (paste honors the mirror lines).
5. **Replace all…**, on the selection or the whole grid.

## Testing

- JavaScript, in a test page for `colortools.js` (beside or inside `grid-test.html`), headless Chrome as in the README:
  line and box cells, fill (connected by sides only, not leaking through diagonals, filling with the same color is no
  change), mirror at edge and center positions, one and two lines, dropping cells outside the grid, flip and rotate
  (square and not), placing a block (transparent *No color*, clipping), merging added colors (present, missing, past
  the limit), replace in a box and in the whole grid, each action one undo step.
- Kotlin: the `/colortools.js` route.
- Manual on the emulator's server from a desktop browser: draw a symmetric motif with mirror lines, boxes and fill,
  copy it into another step's grid with a new added color, undo/redo through all of it, save, and compare with the
  phone's editor. Check that the Stitches and Guide lines layers and plain painting behave as before.

## Left to the builder

- The toolbar's layout and icons within the page's style, the look of the overlay, the mirror lines' color.
- The exact handler interface and the split of state between `ui` and the modes.
- Whether the overlay is SVG or a canvas.
- Exact wording of new texts.
