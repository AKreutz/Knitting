# Browser Grid Editor Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Paint pattern grids in the browser's project editor as on the phone (both layers, all stitches, crosses, added colors, copy, import), plus undo/redo, saved and validated by the phone.

**Architecture:** The phone accepts painted cells for any step and validates them with shared grid rules in `data/`; two new PIN routes answer the yarn-color list and read import files with the app's importer. A new `grid.js` holds the painting logic (pure functions plus an undo history, tested on a headless-Chrome test page) and the editor UI; `projects.js` mounts it in the step's grid box and sends a step's grid when it was edited.

**Tech Stack:** Kotlin, org.json, JUnit 4 + Robolectric; plain HTML/CSS/JS without a build step; headless Chrome for the JS test page.

**Spec:** `docs/superpowers/specs/2026-12-08-browser-grid-editor-design.md` (and, for everything it keeps, `docs/superpowers/specs/2026-12-07-browser-project-editing-design.md`)

## Global Constraints

- Run `./gradlew lint` right before every `git commit` (CLAUDE.md). Never run or install anything on the user's physical phone; emulators only (`-s emulator-5554`), with bounded timeouts on every adb/Chrome/curl call.
- Unit tests: `./gradlew testDebugUnitTest` (one class: `--tests com.akreutz.knitting.<Class>`).
- Every `/api/*` route requires the PIN in `X-Pin`, checked before any body is read, as today.
- The page stays plain HTML/CSS/JS, no build step, no dependencies; texts in the page's tables (`T`, `TP`, and a new `TG` in `grid.js`), English and German.
- Cells: one base-36 digit per cell, rows from the top. Stitches `0`–`C`, cross ends `D` (left) and `E` (right), max `MaxStitch` = 14; colors `0` none, `1`–`3` fixed, `4`+ added colors in the order of their names (`PaintedGrid.FIRST_CUSTOM_COLOR` = 4), at most `PaintedGrid.MAX_CUSTOM_COLORS` added colors. Grid size 1..50 each way.
- A painted cell is one whose stitch or color is not `0` (`PaintedGrid.paintedCount`).
- Body limit of `POST /api/grid/import`: 64 KiB (`MAX_IMPORT_BODY = 65_536`); other limits unchanged.
- A save that painted nothing behaves exactly as today (no `grid` sent for existing steps, revision unchanged).
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. **A body grid with a color index past its added colors, or an unknown color name** (forged or buggy page): the phone refuses the save with 400 naming the step and stores nothing. Today copied grids are not cell-checked at all (Task 1 test).
2. **Two crosses of the same direction painted side by side**, and a new cross painted into an existing one: the browser produces exactly the cells the phone's `withCross` produces, so the phone draws two crosses (Task 3 test page: the `CrossesTest` cases).
3. **Painting, then resizing, then painting again, then undo**: undo never restores cells of another size (history cleared on resize), and the saved grid has the fields' size (Task 3 test page + Task 4 live check).
4. **Painting an existing step and saving while the same project was changed on the phone**: the save is refused with 409 as today; the painting is not lost until the user chooses Reload (Task 4 live check).
5. **Leaving the page or switching views with unsaved painting only** (no other field changed): the unsaved-edits warning fires (Task 4 live check).

---

### Task 1: The phone accepts and checks painted grids

**Files:**
- Create: `app/src/main/java/com/akreutz/knitting/data/GridRules.kt`
- Modify: `ui/projects/StitchSymbols.kt` (move `MaxStitch`, `MaxColor` out), `ui/projects/GridImport.kt` (use the shared check), `web/ProjectProtocol.kt` (`parseStep` reads `grid` for every step), `web/WebProjects.kt` (body grid for existing steps, validation)
- Test: `test/.../GridRulesTest.kt` (plain JUnit), `ProjectProtocolTest.kt`, `WebProjectsTest.kt`

**Interfaces:**
- Produces:
  - In `data/GridRules.kt`: `const val MAX_STITCH = 14`, `const val MAX_FIXED_COLOR = 3` (the old `MaxStitch`/`MaxColor` become these; update their users), `fun isCellDigit(char: Char, maxValue: Int): Boolean` (ASCII base-36 digit ≤ maxValue, the importer's rule), and `fun PaintedGrid.hasValidCells(): Boolean` (layers of length rows × columns, every stitch ≤ `MAX_STITCH`, every color ≤ `FIRST_CUSTOM_COLOR - 1 + customColors.size`, `customColors.size <= MAX_CUSTOM_COLORS`).
  - `SaveStep.grid` is now read for every step when `"grid"` is present (update its KDoc).
  - `WebProjects.save`: for an existing step with a body grid, `input.toNewStep(bodyGrid)`; without one, the stored grid as today. For any body grid (existing, new or copied): `hasValidCells()` and every name in `customColors` has `yarnColorOrNull(name) != null`, otherwise `invalid(i, j)`.

- [ ] **Step 1: Write the failing tests.**
  - `GridRulesTest`: `acceptsEveryStitchAndTheCrossEnds` ("0123456789ABCDE" valid); `rejectsAStitchPastTheCrossEnds` ("F"); `rejectsAColorPastTheAddedColors` (2 names → color "6" invalid, "5" valid); `rejectsTooManyAddedColors`; `rejectsLayersOfTheWrongLength`; `rejectsNonAsciiDigits` ("٣").
  - `ProjectProtocolTest.readsTheGridOfAnExistingStep`.
  - `WebProjectsTest`:
    - `paintedGridOfAnExistingStepIsSaved`: stored and fitted, unused names dropped, the revision changes.
    - `existingStepWithoutGridKeepsItsStoredGrid`: today's behavior, the revision unchanged.
    - `invalidBodyGridIsReported`: color index past the names gives 400 with `"part":0,"step":0`, and nothing changes.
    - `unknownColorNameIsReported`: 400.
    - `copiedGridIsCheckedToo`: a bad digit on an id-less step gives 400.
    - `paintingKeepsCounters`: an in-progress pattern step repainted keeps its row counter.

- [ ] **Step 2: Run them.** `./gradlew testDebugUnitTest --tests com.akreutz.knitting.GridRulesTest --tests com.akreutz.knitting.WebProjectsTest --tests com.akreutz.knitting.ProjectProtocolTest`. The new tests fail.

- [ ] **Step 3: Implement.** `parseGridLines` uses `isCellDigit`. `GridImportTest` and `CrossesTest` stay green.

- [ ] **Step 4: Run all unit tests.** They pass.

- [ ] **Step 5: Run `./gradlew lint`, then commit** as "Accept painted grids from the browser and check their cells".

---

### Task 2: Routes for colors, imports and grid.js

**Files:**
- Modify: `ui/projects/YarnColors.kt`, `web/CounterWebServer.kt`, `web/WebCounterService.kt`, `web/WebProjects.kt` (or a small `web/WebGrids.kt`)
- Test: `WebTest.kt`, `WebProjectsTest.kt` (or `WebGridsTest.kt`)

**Interfaces:**
- Consumes: `parseGridLines` (GridImport.kt), `WebProtocol.hex`.
- Produces:
  - `internal fun yarnColorNames(): Map<String, Color>`, every known lower-case name with its shade.
  - `GET /api/colors` returns `{"colors":[{"name":"navy","shade":"#rrggbb"}, …]}`, sorted by name.
  - `POST /api/grid/import` takes the file's text as the body (`text/plain`, UTF-8, at most `MAX_IMPORT_BODY`):
    - 200 with `{"rows","cols","stitches","colors","colorNames":[]}`;
    - 400 with `{"error":"invalid"}` when `parseGridLines` returns null;
    - 413 when the body is over the limit (with the PIN).
  - `GET /grid.js` serves the asset `web/grid.js` (`text/javascript; charset=utf-8`), as `/projects.js` is served. The asset itself comes in Task 3.
  - New `CounterWebServer` parameters `colors: suspend () -> String`, `importGrid: suspend (String) -> WebAnswer`, `gridScript: () -> ByteArray`. Add both routes to `API_PATHS`.

- [ ] **Step 1: Write the failing tests.**
  - `colorsListsEnglishAndGermanNames`: contains `navy`, its German name, and `rot` with shade `#b5493b`.
  - `importReadsTheAppsFormat`: two rows of stitches, then `colors`, then colors, gives the same cells as `parseGridLines`.
  - `importRejectsBadFiles`: a digit out of range, and 51 rows, give 400.
  - Server tests:
    - `gridRoutesNeedThePin`: 401 without the PIN.
    - `importBodyLimit`: 60 KiB with the PIN reaches the handler; 70 KiB gives 413.
    - `servesGridScript`.

- [ ] **Step 2: Run them.** They fail.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run all unit tests.** They pass.
- [ ] **Step 5: Run `./gradlew lint`, then commit** as "Serve yarn colors and read grid files for the browser".

---

### Task 3: Painting logic and undo in grid.js, with a test page

**Files:**
- Create: `app/src/main/assets/web/grid.js` (logic section only in this task), `app/src/test/web/grid-test.html`
- Modify: `app/src/main/assets/web/index.html` (load `grid.js` before `projects.js`), `app/src/main/assets/web/projects.js` (use `resizeCells` / painted count from `grid.js` instead of its own), `README.md` (Development: how to run the test page)

**Interfaces:**
- Produces: globals in `grid.js`, with no DOM use. A grid is `{rows, cols, stitches, colors, colorNames}`, where the cells are strings as stored.
  - `GRID_CONST = { CROSS_LEFT: 2, CROSS_RIGHT: 3, CROSS_LEFT_END: 13, CROSS_RIGHT_END: 14, MAX_STITCH: 14, FIRST_CUSTOM_COLOR: 4, MAX_CUSTOM_COLORS: 32 }`. Check `MAX_CUSTOM_COLORS` against `PaintedGrid.MAX_CUSTOM_COLORS` (36 − 4 = 32).
  - `crossDir(v)`: 2, 3 or 0.
  - `crossRuns(cols, stitchAt)` returns `[{start, end, dir}]`, the same as `crossRuns` in Crosses.kt.
  - `withCross(grid, row, from, to, dir)` returns a new grid, the same as `PaintedGrid.withCross`.
  - `paintCells(grid, layer, cells, value)` returns a new grid. `layer` is `'stitches'` or `'colors'`, `cells` is `[[row, col]…]`, and `value` is a number.
  - `resizeCells(cells, fromRows, fromCols, rows, cols)` is moved here from projects.js unchanged. `resizeGrid(grid, rows, cols)` returns a new grid.
  - `paintedCount(grid)`.
  - `withoutUnusedColors(grid)`, the same as `PaintedGrid.withoutUnusedColors`.
  - `class GridHistory { constructor(grid); get current(); push(grid); undo(); redo(); get canUndo(); get canRedo(); reset(grid) }`. `push` after `undo` drops the redo branch.

- [ ] **Step 1: Write `grid-test.html`.** A plain page that loads `../../main/assets/web/grid.js`, runs assertions, lists failures in the body, and sets `document.title` to `PASS n` or `FAIL k/n`. The cases:
  - all five `CrossesTest` cases, with the same strings and expectations;
  - painting a stitch or color cell, and a row;
  - `resizeCells` cropping and padding from the bottom right (`"0001"` 2×2 → 1×1 gives `"1"`; `"1000"` gives `"0"`);
  - `paintedCount`;
  - `withoutUnusedColors`: names `[a, b]` with only `5` used gives names `[b]` and the cells renumbered to `4`;
  - `GridHistory`: push, undo, redo, a push after undo drops redo, and `reset`.
- [ ] **Step 2: Run it before the code exists.** Run `timeout 60 "/c/Program Files/Google/Chrome/Application/chrome.exe" --headless=new --disable-gpu --allow-file-access-from-files --virtual-time-budget=3000 --dump-dom "file:///C:/Users/Andreas/AndroidStudioProjects/Knitting/app/src/test/web/grid-test.html"`. Expected: the title shows `FAIL`, or a load error.
- [ ] **Step 3: Implement the logic in `grid.js`, and make projects.js use it.**
- [ ] **Step 4: Run the test page again.** The title shows `PASS n`. Also open the edit view in headless Chrome against the emulator: a grid still renders, and the crop prompt count is unchanged.
- [ ] **Step 5: Run `./gradlew lint`, then commit** as "Paint grids in JavaScript the way the app does".

---

### Task 4: The grid editor in the project editor

**Files:**
- Modify: `app/src/main/assets/web/grid.js` (UI section), `app/src/main/assets/web/projects.js` (grid box, step model, `stepBody`, dirty check), `app/src/main/assets/web/index.html` (styles)

**Interfaces:**
- Consumes: the Task 3 logic, and `patternGrid(step)` / the symbol drawing in index.html.
- Produces: `mountGridEditor(box, grid, { onChange(grid), shades })` in `grid.js`. It returns `{ setGrid(grid), destroy() }`. `shades` maps palette indices to colors (3 fixed, then the added ones).
- In projects.js, a step gets `gridEdited: true` after its first change. `stepBody` sends `grid` (rows, cols, stitches, colors, colorNames) when `s.id === null && s.grid` (today's rule) **or** `s.gridEdited`. The sent grid is resized to the fields' size first.

- [ ] **Step 1: Edit / Done.** Every pattern step with a valid size, existing or new, gets **Edit** (DE **Bearbeiten**) and **Done** (DE **Fertig**) under its grid, in place of the "painted in the app" hint. A new step without a grid starts from an empty grid of the fields' size. Remove `gridInApp`.
- [ ] **Step 2: The toolbar** (`TG` texts, EN and DE, using the app's stitch names from `values/strings.xml` and `values-de/strings.xml`):
  - a layer switch, **Stitches** / **Colors** (DE **Maschen** / **Farben**);
  - the 13 stitch tools, each with its symbol, its name as tooltip and accessible name, and `aria-pressed`;
  - the color tools: **No color**, the 3 fixed colors, the added colors (by name), and **Add color** (Task 5);
  - **Undo** and **Redo** (DE **Rückgängig** / **Wiederholen**), disabled when not possible.
- [ ] **Step 3: Painting with pointer events** (`setPointerCapture`):
  - A click paints a cell, and a drag paints every cell the pointer passes. With a cross tool, a stroke covers the cells from the start column to the current one within the start row, drawn live, and becomes one `withCross` on release. A click makes a one-cell cross.
  - One stroke is one `GridHistory.push`.
  - Ctrl+Z, and Ctrl+Shift+Z or Ctrl+Y, work while focus is inside the editor.
  - Painting stays smooth on a 50 × 50 grid: redraw only the changed cells, or redraw a canvas. The builder chooses.
- [ ] **Step 4: Resizing and saving.**
  - Changing the rows or columns fields keeps the grid as last painted and shows it fitted. The first stroke after that adopts the fitted grid. A size change clears the history.
  - Painted changes make the project dirty.
  - After a 200 the saved project replaces the model, as today, and all histories are reset.
  - The crop prompt and the type-change prompt use `paintedCount`.
- [ ] **Step 5: Check on the emulator.**
  1. Paint a 12 × 8 cable panel: two crosses of the same direction side by side, a cross painted into another, purls and colors.
  2. Undo and redo with buttons and keys. Save.
  3. Open the step in the phone's editor: the same cells and crosses.
  4. Paint, resize, paint, undo: no cells of the other size come back.
  5. Change the project on the phone, then paint and save in the browser: 409, and the painting is still there until Reload.
  6. Paint only, then switch views: the discard question appears.

  Use headless Chrome over CDP with mouse events (`Input.dispatchMouseEvent`) and screenshots in the plan's `.superpowers` workspace.
- [ ] **Step 6: Run `./gradlew lint`, then commit** as "Paint pattern grids in the browser".

---

### Task 5: Add color, Copy grid from…, Import from file…

**Files:**
- Modify: `app/src/main/assets/web/grid.js`, `app/src/main/assets/web/projects.js`, `README.md` (*Browser access*)

**Interfaces:**
- Consumes: `GET /api/colors` and `POST /api/grid/import` (Task 2), and `mountGridEditor` / `GridHistory` (Tasks 3 and 4).

- [ ] **Step 1: Add color.**
  - A small inline field, with suggestions from `/api/colors` (loaded once per page, through a `<datalist>`).
  - A name is accepted when its normalized form (trimmed, lower-case, runs of spaces made single) is in the list. It is stored as typed, as the phone does.
  - An unknown name shows "No yarn color with this name." / "Keine Garnfarbe mit diesem Namen." Check the phone's string for this in `strings.xml` and use its wording if it exists.
  - Adding the color selects it. At `MAX_CUSTOM_COLORS` the button is disabled.
  - Adding a color is one undo step.
- [ ] **Step 2: Copy grid from….**
  - It lists the other pattern steps of the project that have a valid size and a painted grid, as they are on the page now.
  - It copies the grid with its added colors and sets this step's rows and columns fields to the source's size.
  - It asks first when this grid has painted cells, with the phone's wording (`strings.xml`).
  - It is one undo step.
- [ ] **Step 3: Import from file….**
  - A file input sends the text to `/api/grid/import`.
  - On a 200, the grid replaces this one, with no added colors, and the size fields follow it. It asks first over painted cells and is one undo step.
  - Any failure, or a file over 64 KiB (checked in the page before sending), shows the phone's `import_grid_failed` text.
- [ ] **Step 4: Check on the emulator.**
  - Add "Navy" and "marine" and paint with them. An unknown name is refused.
  - Copy a grid from another step and undo it.
  - Import a file with crosses and colors, and a broken file.
  - Save, and compare in the phone's editor.
- [ ] **Step 5: Update the README.** Change *Browser access* (grids can now be painted in the browser, with undo) and the *Pattern grids* section where it says the browser only shows grids.
- [ ] **Step 6: Run `./gradlew lint`, then commit** as "Add colors, copy and import grids in the browser".
