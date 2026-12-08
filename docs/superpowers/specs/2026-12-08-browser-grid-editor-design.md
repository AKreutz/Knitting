# Painting pattern grids in the browser

## Intent

The browser page can now edit projects, but pattern grids are read-only there ("The grid is painted in the app").
Charting a cable or colorwork pattern cell by cell is the most fiddly part of planning a project on the phone; with a
mouse on a big screen it is much easier. The user wants the phone's grid editor in the browser's project editor,
**matching the phone, plus undo**.

Success: a chart such as a 30 × 24 cable panel can be painted, corrected and saved from the laptop, and the phone shows
exactly the same grid, crosses and colors.

## Goals

Inside the edit view, on a pattern step with a valid size (the read-only grid is there today):

- **Edit / Done** switches the grid into painting, as on the phone. While editing, a toolbar shows:
  - the layer, **Stitches** or **Colors**, painted independently of each other;
  - the layer's tools: the 13 stitches (knit, purl, cross left, cross right, yarn over, SSK, K2tog, no stitch, M1L, M1R,
    K tbl, P tbl, special), each with its symbol and its name (tooltip and accessible name, both languages); or the
    colors: **No color**, the three fixed colors, the grid's added colors, and **Add color**.
- **Painting with the mouse** (pointer events, so a touch screen works too): click paints a cell; dragging paints every
  cell the pointer passes, as on the phone's drag along a row or column.
- **Crosses** as on the phone: a cross covers the cells dragged across in one stroke within the row the stroke started
  in; a click makes a one-cell cross; the last cell of each cross holds the end value (`D`/`E`), and a cross of the same
  direction reaching into it from the left ends before it (`PaintedGrid.withCross`). The page shows the cross as it is
  dragged.
- **Add color** asks for a yarn color name, in English or German, and adds it if the app knows a shade for it, up to
  `PaintedGrid.MAX_CUSTOM_COLORS`. Unknown names are refused with a message, as on the phone. Names are checked in the
  page against the phone's list (see Shape), so the page can also suggest names while typing.
- **Copy grid from…** takes the grid of another pattern step of the same project (as on the phone), its size included.
- **Import from file…** reads a grid file in the app's format (README, *Pattern grids*), size included.
- Copying and importing over painted cells ask first, as on the phone.
- **Undo / Redo**: buttons and the keyboard (Ctrl+Z; Ctrl+Shift+Z and Ctrl+Y), per grid. One drag, one click, a copy,
  an import or an added color is one undo step. *My call:* the history lives until the project is saved or the editor
  is left; resizing through the rows/columns fields is not an undo step (it is a form field, and the stored grid is
  only fitted to it, as today).
- The grid's lines, axis numbers and heavier 5th/10th lines as in the read-only view. Large grids (up to 50 × 50) fit
  the width with a minimum cell size and scroll beyond it. *My call:* no zoom or pan tool — the browser scrolls, and
  Ctrl + mouse wheel zooms the page.
- Painted changes count as unsaved edits: they enable the warnings on leaving, Cancel and switching views.
- Both languages.

## Non-goals

- The other extras (rectangle fill, copy/paste of blocks, arrow-key painting). Possibly later.
- Copying a grid from a step of another project (the phone does not either; Copy steps already brings grids along).
- Changing the phone's grid editor.

## Anti-goals

- A grid saved from the browser that the phone draws differently from the browser, or that the phone's editor would
  not produce (a stitch or color value out of range, a color index past the added colors, a malformed cross).
- Losing painting silently: Save without warning about crops (exists), leaving with unsaved painting (exists for other
  edits; must include painting), an undo history that drops strokes.
- Sending unchanged grids: a save without painting keeps today's behavior (stored grid kept, revision unchanged).
- Weakening the PIN protection: the new routes need the PIN like every `/api/*` route.

## Constraints

- Everything from the browser-editing spec still holds (`docs/superpowers/specs/2026-12-07-browser-project-editing-design.md`):
  plain HTML/JS without a build step, the page's look, `T`/`TP` texts, PIN, `./gradlew lint` before each commit,
  emulator only.
- Cell format as stored: one base-36 digit per cell, row by row from the top. Stitches 0–C plus `D`/`E` (cross ends;
  `MaxStitch`); colors 0 none, 1–3 fixed (`PatternPalette`), 4+ the added colors in the order of `patternCustomColors`
  (`PaintedGrid.FIRST_CUSTOM_COLOR`).
- The cross rules are written twice, in Kotlin (`ui/projects/Crosses.kt`) and in the page's JavaScript. The JavaScript
  must match `withCross` and `crossRuns` exactly; pin both with the same cases (see Testing).
- `MaxStitch`, `MaxColor` and the validity check of a cell live in `ui/projects`. The server needs them: move them to
  `data/` (next to `PaintedGrid`) so the importer and the server share one definition.

## Approaches considered

- **A. Paint in the page, the phone checks on save (chosen).** Painting, crosses and undo run in the page, instantly.
  Save sends the cells of every grid that was painted; the phone validates and stores them. The phone answers what only
  it knows through two small routes: the yarn-color list and reading an import file with the app's own importer. Cost:
  the cross rules exist in Kotlin and JavaScript.
- **B. The phone paints.** Each stroke goes to the phone, which applies it and returns the grid. No duplicated logic,
  but every drag waits for a Wi-Fi round trip, and undo gets awkward. Rejected: painting must feel instant.
- **C. Everything in the page**, import parser and color names copied into JavaScript. Two more things that can drift
  from the phone. Rejected.

The user picked A.

## Shape of the solution

- **Saving.** A step's JSON gets `grid` (rows, cols, stitches, colors, colorNames) also for an **existing** step, but
  only when its grid was painted, copied, imported or given a color in the browser. Without `grid`, an existing step
  keeps its stored grid exactly as today. The server:
  - accepts the body grid for an existing step when present;
  - checks every cell against `MaxStitch` / `MaxColor + colorNames.size`, the layer lengths, the size (1..50, equal to
    `patternRows` / `patternColumns` after fitting, as for copied grids), `colorNames.size <= MAX_CUSTOM_COLORS`, and
    that every color name has a shade (`yarnColorOrNull`); a failure is a 400 naming the step;
  - normalizes as the phone does (`withoutUnusedColors`), then saves through `edit` as today.
- **`GET /api/colors`** → `{"colors":[{"name":"Navy","shade":"#1f2a44"}, …]}`: every name the app knows (English and
  German), so the page can check names and suggest them. PIN required.
- **`POST /api/grid/import`** with the file's text (limit: 64 KiB) → the grid as `{"rows","cols","stitches","colors"}`
  read by `parseGridLines`, or 400 `{"error":"invalid"}` with the page showing the phone's import error text. PIN
  required.
- **The page**: a grid editor component in `projects.js` (or a second file `grid.js` served like `projects.js` if
  `projects.js` grows unwieldy; it is ~950 lines today — *my call: put the editor in `grid.js`*, served at
  `GET /grid.js` like `/projects.js`).

## Testing

- Kotlin: protocol and `WebProjects` tests for an existing step's painted grid (saved, normalized, revision changes),
  every rejection (bad digit, color index past the names, unknown color name, too many colors, wrong length, size
  mismatch), an unpainted save still keeping the stored grid, and the two new routes (PIN, answers, the import limit).
- JavaScript: there is no JS test runner and no Node. *My call:* a test page `app/src/test/web/grid-test.html` that
  loads `grid.js` and runs assertions for the cross rules (the same cases as `CrossesTest`), painting, undo/redo and
  the painted-count used by the crop prompt, reporting the result in its title; run it with headless Chrome
  (`--dump-dom`) as part of verification, and note the command in the README's Development section.
- Manual on the emulator: paint a cable panel with crosses next to each other and colors, undo/redo, add a color,
  copy and import, save, and compare with the phone's editor.

## Settled details

- **Which steps get the editor:** every pattern step with a valid size, existing or new. A new step sends its grid
  with `grid` as copied steps already do. *My call.*
- **Painted cell:** a cell whose stitch or color is not `0`, the same rule as `PaintedGrid.paintedCount`. It drives
  "asks first" for copy/import, the crop prompt on Save (exists) and the type-change prompt (exists).
- **Resizing a painted grid** works as on the phone: the grid as last painted is kept while the size fields change,
  and only fitted (bottom-right anchored, `resizeCells`) for showing and saving. The first stroke after a resize paints
  on the fitted grid, which then becomes the grid. The page sends the grid at the size in the fields; the server
  fits it again anyway (a no-op). *My call:* changing the size clears that grid's undo history, so an undo never
  brings back cells of another size.
- **Copy grid from…** offers the other pattern steps of the project that have a valid size and a painted grid, as
  they are on the page now (painted but unsaved included), and sets this step's rows and columns to the source's size,
  as on the phone. *My call.*
- **Import** files carry only the fixed colors (0–3; the format has no names). The imported grid replaces the step's
  grid including its added colors, as on the phone. The route answers `colorNames: []`. Any failure (bad content, too
  big, over 64 KiB) shows the phone's one message (`import_grid_failed`).
- **After Save** the page takes the saved project from the 200 answer as today, so it shows the grid as the phone
  stored it (unused colors dropped and renumbered), and the undo history of every grid is cleared.

## Left to the builder

- The toolbar's layout and look within the page's style; tool icons reuse the symbol drawing of `patternGrid`.
- Rendering (SVG as today or a canvas) as long as painting a 50 × 50 grid stays smooth.
- Exact JSON field names of the new routes beyond the shapes above.
- Keyboard focus details of the toolbar.
