# Editing projects in the browser

## Intent

With browser access switched on, the page served by the app only counts: it shows the most recent in-progress
project and its + / − buttons. Planning a complex project — a pullover with front, back and two sleeves, each with
dozens of steps — is slow in the phone's project form. The user wants to do that planning in the browser, with a
keyboard and a big screen.

Success: a whole pullover can be laid out and changed from a laptop without touching the phone, and the result is
exactly what the phone's form would have saved.

## Goals

- The page gets a second view, **Projects**, next to the existing counter view. It lists every project (name,
  state, number of parts and steps) and has a **New project** button.
- Opening a project shows an edit view that covers what the phone's project form does, except the grid painting:
  - name and description;
  - parts: add, rename, set how many times knitted (1–9), move up / down, remove (with its steps); a project in
    one piece has no part headers, and **Divide into parts** turns it into parts, as on the phone;
  - steps per part: add, edit, move (within a part and to another part), remove;
  - every step type with every field the phone's step form has, including yarn color, interval, row pattern,
    track in cm, and the pattern step's rows, columns and repeats;
  - **Copy steps from another project**, as on the phone (tick steps, they are added at the end of the part,
    without progress, grids included). *My call: the page has every project at hand anyway, and reusing an earlier
    sleeve is common when planning a pullover.*
- The layout uses the width: the parts and their steps are visible together, so the whole pullover can be read at a
  glance; a step's fields open inline, not in a modal. Common edits work from the keyboard (Tab through fields,
  Enter to add the next step).
- **Save** sends the whole project to the phone. **Cancel** throws edits away. Leaving or closing the tab with
  unsaved edits asks first.
- Saving uses the same rules as the phone: counters are kept as far as they still fit, a part knitted fewer times
  loses the counters of copies it no longer has, a grid kept with its pattern step and resized from the bottom right.
- If the project was changed on the phone (or in another browser tab) since the page loaded it, the save is refused
  and the page offers to reload the project. Counting does not count as a change.
- The same check guards the phone: the project form remembers the revision it opened with, and when the project was
  changed (in the browser) in the meantime, its Save is refused with a message like "This project was changed in the
  browser. Close the form and open it again." (decided by the user). The revision function therefore lives in `data/`,
  shared by the phone form and the server, and the check happens inside the save transaction so neither side can
  slip in between.
- Both languages (English and German), like the existing page.

## Non-goals (for this version)

- Painting pattern grids. A pattern step shows its grid read-only; resizing it through rows / columns is allowed
  and crops or extends from the bottom right, as on the phone. Painting comes in a later version.
- Copying or importing a grid (**Copy grid from…**, **Import from file…**): they belong with the grid editor.
- Deleting, duplicating, combining, starting, finishing or resetting projects. These stay on the phone.
- Live collaboration: no merging of simultaneous edits.

## Anti-goals

- A save from the browser that loses or resets progress the phone form would have kept.
- Silently overwriting changes made on the phone while the browser had the project open.
- A browser save that stores a step the phone's form would not accept (e.g. a cast-on with 0 stitches), or a step
  the phone then shows differently from what the browser showed.
- Weakening the PIN protection: every new endpoint needs the PIN like the existing ones.

## Constraints

- The server is the hand-written `web/CounterWebServer.kt` on a raw `ServerSocket`; requests need the PIN in
  `X-Pin`. Its body limit is 1 KB (`MAX_BODY`), far too small: a project with several 50 × 50 grids is tens of KB.
  Raise it for the save endpoint to a limit that fits the largest project (e.g. 1 MB), keeping the small limit for
  counter taps.
- The page is a single file, `app/src/main/assets/web/index.html`, plain HTML/CSS/JS without a build step or
  dependencies. Keep it that way; splitting it into several files served by the app is fine.
- The phone's save is `ProjectRepository.edit(projectId, name, description, parts: List<FormPart>,
  removedPartIds, removedStepIds)`; new projects use `addWithParts`. The browser save must go through these, not
  around them.
- The rules for what makes a valid step (e.g. cast-on needs stitches > 0, an interval below 2 means none, a pattern
  needs rows and columns in 1..50 and repeats > 0 or a length) live inside the Compose `AddStepDialog`. They must
  be moved into a plain function in `data/` that both the dialog and the server use, so they cannot drift apart.
- The read-only grid reuses the counter page's existing `patternGrid` drawing in `index.html` (symbols, crosses with
  start and end, added colors), without the finished-rows shading. No new renderer.
- Grids: for an existing step the browser never sends cell data; the server takes its stored grid and fits it to the
  saved rows / columns. A **copied** step carries the grid cells the page loaded from its source (stitches, colors,
  added color names), so the copy is taken when the steps are ticked, as on the phone, and it does not matter if the
  source changes or is deleted before Save. *My call.* The server fits either grid with `PaintedGrid.resizedTo` and `withoutUnusedColors`, as
  the dialog does. Changing a pattern step to another type drops its grid, and the page asks first when it is
  painted, as on the phone.
- Strings shown in the app go into `values/strings.xml` and `values-de`; the page keeps its own `T` table.
- Unit tests for the JSON protocol, the validation and the save path (with the existing test style); `./gradlew lint`
  before each commit (CLAUDE.md).

## Approaches considered

- **A. Edit in the page, save the whole project (chosen).** The page loads one project fully, edits it locally
  and sends it back on Save; the phone maps it onto `FormPart` / `FormStep` and calls `ProjectRepository.edit`.
  Reuses the tested save, matches the phone form's edit-then-save behavior, keeps most new work in the page.
  Unsaved edits live only in the tab, so leaving asks first.
- **B. Every change saved instantly.** One request per rename / add / move, no Save button. Needs a new phone-side
  operation and validation for every kind of change and saves half-typed values. Rejected: much more new code; the
  only gain is seeing the phone update while typing.

The user picked A.

## Shape of the solution

- `GET /api/projects` → every project's id, name, state, part and step counts.
- `GET /api/project?id=…` → one project: name, description, parts (id, name, count) with their steps (id and every
  definition field, grid size, and the grid for showing it read-only), plus a **revision**: a hash of the
  project's definition (name, description, parts, steps; not counters, not status). Also used for the steps offered
  by **Copy steps**.
- `POST /api/project` → the whole edited project with the revision it started from. New parts and steps have no id;
  copied steps carry their grid cells (see Constraints). Existing parts and steps
  missing from the body are removed. The server checks the revision against the current one (refuse with 409 on a
  mismatch), validates every step with the shared function (refuse with 400 and which step is wrong), then calls
  `edit`, or `addWithParts` when there is no id. It answers with the saved project and its new revision.
- JSON parsing: the server today writes JSON by hand and reads only form bodies. Reading nested JSON needs a parser;
  `org.json` ships with Android and is the obvious choice (check it is usable in unit tests, or keep parsing behind
  a small interface).

## Left to the builder

- The page's visual layout of the edit view, within: wide two-level layout (parts side by side or stacked
  sections, steps as compact rows that expand to their fields), matching the existing page's look.
- Navigation between the counter view and the projects view (tabs or a header switch); the counter view stays as it
  is and keeps polling only while shown.
- Exact JSON field names and the revision's hash function.
- How the save error for an invalid step is shown (mark the step and its field).
- README: extend *Browser access* with the projects view.
