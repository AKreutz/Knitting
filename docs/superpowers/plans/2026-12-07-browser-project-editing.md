# Browser Project Editing Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let the browser page served by the app list every project, create projects and edit a project's name, description, parts and steps (grids read-only), saving the whole project through the phone's own save, with conflicts refused on both sides.

**Architecture:** The step rules move out of the Compose step dialog into `data/`, together with a project revision (a hash of the project's definition). `ProjectRepository.edit` gains a revision check. A new `web/ProjectProtocol.kt` turns projects into JSON and parses saves (with `org.json`), `web/WebProjects.kt` maps a save onto `FormPart`/`FormStep` and calls the repository, and `CounterWebServer` gets three routes. The page gets a Projects view and an edit view in a new `projects.js`.

**Tech Stack:** Kotlin, Room, Jetpack Compose, JUnit 4 + Robolectric (in-memory Room), plain HTML/CSS/JS without a build step.

**Spec:** `docs/superpowers/specs/2026-12-07-browser-project-editing-design.md`

## Global Constraints

- Run `./gradlew lint` right before every `git commit` (CLAUDE.md). Never run or install anything on the user's physical phone; emulators are fine.
- Run unit tests with `./gradlew testDebugUnitTest` (one class: `--tests com.akreutz.knitting.<Class>`).
- Every `/api/*` route requires the PIN in `X-Pin`, as today.
- The page stays plain HTML/CSS/JS, no build step, no dependencies. Text in the page lives in its `T` table, English and German.
- App text goes into `values/strings.xml` and `values-de/strings.xml`.
- Limits as in the app: part count 1..`MAX_PART_COUNT` (9); grid rows and columns 1..`MAX_PATTERN_SIZE` (50).
- Body limit stays 1 KB (`MAX_BODY`) for every request except `POST /api/project`, which gets 1 MiB (`MAX_PROJECT_BODY = 1_048_576`).
- Out of scope: painting grids, copying or importing grids, delete / duplicate / combine / start / finish / reset from the browser.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. **A step moved to another part whose old part is removed in the same save.** `ProjectRepository.edit` deletes removed parts before placing steps, and steps cascade with their part, so the moved step would be deleted. Expected: the step survives in its new part (test in Task 2).
2. **Names with umlauts, quotes or emoji.** The server decodes the body with the platform charset and reads header lines byte by byte. Expected: "Ärmel „links“ 🧶" round-trips unchanged (test in Task 5).
3. **Counting while the browser edits.** Expected: a tap on the phone or the counter page changes no revision, so the save still goes through and keeps the new counts (test in Task 2).
4. **A project too large or a body cut short.** Expected: an answer of 413 the page can explain, not a dropped connection (test in Task 5).
5. **Save pressed twice, or saving again after a save.** Expected: the page sends one save at a time and continues from the revision the save returned, so the second save is not refused as a conflict (manual check in Task 7).

---

### Task 1: Shared step rules

**Files:**
- Create: `app/src/main/java/com/akreutz/knitting/data/StepRules.kt`
- Modify: `app/src/main/java/com/akreutz/knitting/ui/projects/AddStepDialog.kt` (the `newStep` `when` at ~131–186; `mmToText` / `textToMm` at ~570–575)
- Test: `app/src/test/java/com/akreutz/knitting/StepRulesTest.kt`

**Interfaces:**
- Produces:
  - `data class StepInput(val name: String, val type: StepType, val color: String? = null, val targetRows: Int? = null, val stitchCount: Int? = null, val method: String? = null, val needleSize: String? = null, val description: String? = null, val shapingCount: Int? = null, val pattern: String? = null, val shapingInterval: Int? = null, val rowPattern: RowPattern? = null, val patternRows: Int? = null, val patternColumns: Int? = null, val patternRepeats: Int? = null, val trackInCm: Boolean = false, val targetMm: Int? = null)`: what a form entered, numbers already parsed.
  - `fun StepInput.toNewStep(grid: PaintedGrid?): NewStep?`: the step to save, or null when the phone's form would not accept it.
  - `fun mmToText(mm: Int): String`, `fun textToMm(text: String): Int?` moved here unchanged, made `internal`.

- [ ] **Step 1: Write the failing tests** (plain JUnit, no Robolectric)

```kotlin
@Test fun blankNameIsRejected() = assertNull(StepInput(name = "  ", type = StepType.Special).toNewStep(null))
@Test fun castOnNeedsStitches() {
    assertNull(StepInput("Cast on", StepType.CastOn, stitchCount = 0).toNewStep(null))
    assertEquals(NewStep("Cast on", StepType.CastOn, stitchCount = 80, method = "Long-tail"),
        StepInput("Cast on", StepType.CastOn, stitchCount = 80, method = " Long-tail ", needleSize = " ", targetRows = 5).toNewStep(null))
}
@Test fun intervalBelowTwoMeansNone() = assertNull(StepInput("Inc", StepType.Increases, shapingCount = 4, shapingInterval = 1).toNewStep(null)!!.shapingInterval)
@Test fun plainRowsByLength() = assertEquals(NewStep("Body", StepType.PlainRows, rowPattern = RowPattern.AllKnit, trackInCm = true, targetMm = 250),
    StepInput("Body", StepType.PlainRows, targetRows = 40, rowPattern = RowPattern.AllKnit, trackInCm = true, targetMm = 250).toNewStep(null))
@Test fun patternNeedsSizeWithinLimits() {
    assertNull(StepInput("Cable", StepType.Pattern, patternRows = 51, patternColumns = 4, patternRepeats = 2).toNewStep(null))
    assertNull(StepInput("Cable", StepType.Pattern, patternRows = 4, patternColumns = 4, patternRepeats = 0).toNewStep(null))
}
@Test fun patternGridIsFittedFromTheBottomRight() {
    val grid = PaintedGrid(rows = 2, columns = 2, stitches = "1001", colors = "0000")
    val step = StepInput("Cable", StepType.Pattern, patternRows = 1, patternColumns = 1, patternRepeats = 3).toNewStep(grid)!!
    assertEquals("1", step.patternStitches)
}
@Test fun otherTypesDropTheGrid() = assertNull(StepInput("Rows", StepType.PlainRows, targetRows = 10)
    .toNewStep(PaintedGrid(1, 1, "1", "0"))!!.patternStitches)
@Test fun colorIsTrimmedForEveryType() = assertEquals("Navy", StepInput("Done", StepType.Special, color = " Navy ").toNewStep(null)!!.color)
```

- [ ] **Step 2: Run and see them fail.** `./gradlew testDebugUnitTest --tests com.akreutz.knitting.StepRulesTest` fails because `StepInput` is unresolved.

- [ ] **Step 3: Implement `StepInput.toNewStep` in `StepRules.kt`.** Move the dialog's `when (type)` there unchanged in meaning: the fields of the other types are dropped; text is trimmed and an empty string becomes null; the grid is `grid?.resizedTo(r, c)?.withoutUnusedColors()`, stored through `storedStitches` / `storedColors` / `storedCustomColors`. Add the blank-name check (today's `confirmEnabled`). Keep `name` as entered; `toStep` trims it. Move `mmToText` / `textToMm`.

- [ ] **Step 4: Make `AddStepDialog` use it.** Build `StepInput` from its text fields (`toIntOrNull()`, `textToMm(targetCm)?.takeIf { it > 0 }`), and set `newStep = input.toNewStep(grid)` and `confirmEnabled = newStep != null`. The grid-loss check keeps using `newStep`.

- [ ] **Step 5: Run `./gradlew testDebugUnitTest`.** Every test passes, including `RepositoryTest`.

- [ ] **Step 6: Commit.** Run `./gradlew lint`, then commit, with `docs/superpowers/specs/...design.md` and this plan, as "Share the step form's rules with other callers".

---

### Task 2: Project revision and a checked save

**Files:**
- Create: `app/src/main/java/com/akreutz/knitting/data/ProjectRevision.kt`
- Modify: `app/src/main/java/com/akreutz/knitting/data/ProjectRepository.kt`
- Test: `app/src/test/java/com/akreutz/knitting/RepositoryTest.kt`

**Interfaces:**
- Produces:
  - `fun projectRevision(project: Project, parts: List<Part>, steps: List<Step>): String`: lowercase SHA-256 hex over name, description, every part's id / name / count / position, and every step's fields (`Step` holds only its definition and place; counters live in `StepProgress`). Sort parts and steps by (position, id) inside, so the order given does not matter. `status`, `startedAt`, `completedAt`, `activePartId` and `activeCopy` are left out.
  - `data class ProjectContents(val project: Project, val parts: List<Part>, val steps: List<Step>)` and `suspend fun ProjectRepository.contents(projectId: Long): ProjectContents?`
  - `ProjectRepository.edit(..., expectedRevision: String? = null): Boolean`: false and nothing changed when `expectedRevision` is given and differs from the revision read inside the transaction, or when the project is gone. Otherwise true.
  - `ProjectRepository.addWithParts(...): Long?`: the new project's id, null when the name is blank.

- [ ] **Step 1: Write the failing tests** (in `RepositoryTest`, with the in-memory database already there)
  - `revisionIgnoresCountingAndStatus`: take the revision, then `counters.stepStep` and `projects.setStatus(..., InProgress)`. The revision is unchanged.
  - `revisionChangesWithAStepField`: change one step's `needleSize` via `edit`, and the revision differs.
  - `revisionDoesNotDependOnListOrder`: `projectRevision(p, parts.reversed(), steps.reversed()) == projectRevision(p, parts, steps)`.
  - `editWithAStaleRevisionChangesNothing`: `edit(..., expectedRevision = "stale")` returns false, and name, parts and steps are unchanged.
  - `editWithTheCurrentRevisionSaves`: returns true.
  - `stepMovedOutOfARemovedPartSurvives`: two parts A and B with a step in A. Save with A removed (`removedPartIds = listOf(a)`) and A's step listed as `FormStep.Existing` in B. The step exists afterwards with `partId == b`, and its counters are kept.
  - `addWithPartsReturnsTheId`.

- [ ] **Step 2: Run them.** `./gradlew testDebugUnitTest --tests com.akreutz.knitting.RepositoryTest`: the new tests fail.

- [ ] **Step 3: Implement.** In `edit`, inside the transaction, read `contents(projectId)`. Return false if it is null or the revision doesn't match. Then delete removed steps, place and update the steps, and only then delete `removedPartIds`, followed by the existing `deleteCountersFrom` loop. `ProjectsViewModel.editProject` keeps compiling unchanged (the parameter is optional).

- [ ] **Step 4: Run all unit tests.** They pass.

- [ ] **Step 5: Run `./gradlew lint`, then commit** as "Check a project's revision when saving it".

---

### Task 3: The phone's form refuses saving over browser changes

**Files:**
- Modify: `ui/projects/ProjectsViewModel.kt` (`editProject`), `ui/projects/ProjectsScreen.kt` (~160–176), `res/values/strings.xml`, `res/values-de/strings.xml`

**Interfaces:**
- Consumes: `projectRevision`, `edit(..., expectedRevision): Boolean` (Task 2)
- Produces: `ProjectsViewModel.editProject(project, name, description, parts, removedParts, removedSteps, expectedRevision: String, onSaved: (Boolean) -> Unit)`

- [ ] **Step 1: Implement.** In `ProjectsScreen`, keep the revision the form opened with: `rememberSaveable(projectToEditId) { projectToEdit?.let { projectRevision(it, partsByProject[it.id].orEmpty(), stepsByProject[it.id].orEmpty()) } }`. On confirm, call `editProject` with it. If the save worked, close the form. If it was refused, keep the form open and show a long `Toast` with the new string `edit_project_changed_elsewhere`:
  - EN: "This project was changed in the browser. Close the form and open it again to see the changes."
  - DE: "Dieses Projekt wurde im Browser geändert. Schließe das Formular und öffne es erneut, um die Änderungen zu sehen."

  `onSaved` runs on the main thread (`viewModelScope` already is).

- [ ] **Step 2: Build and test.** Run `./gradlew assembleDebug testDebugUnitTest`. Both succeed.

- [ ] **Step 3: Run `./gradlew lint`, then commit** as "Refuse saving the project form over changes made elsewhere". The check across devices is done by hand in Task 7.

---

### Task 4: JSON for projects

**Files:**
- Create: `app/src/main/java/com/akreutz/knitting/web/ProjectProtocol.kt`
- Test: `app/src/test/java/com/akreutz/knitting/ProjectProtocolTest.kt` (`@RunWith(RobolectricTestRunner::class)`, because `org.json` is only stubbed in plain JVM tests)

**Interfaces:**
- Consumes: `StepInput` (Task 1), `ProjectContents` (Task 2), `PaintedGrid`, `yarnColorOrNull`
- Produces:
  - `object ProjectProtocol` with `fun encodeList(projects: List<Project>, parts: List<Part>, steps: List<Step>): String`, `fun encode(contents: ProjectContents, revision: String): String`, `fun parseSave(body: String): ProjectSave?` (null on malformed JSON, a missing field, an unknown type or row pattern, or a count outside 1..9).
  - `data class ProjectSave(val id: Long?, val revision: String?, val name: String, val description: String, val parts: List<SavePart>)`
  - `data class SavePart(val id: Long?, val name: String, val count: Int, val steps: List<SaveStep>)`
  - `data class SaveStep(val id: Long?, val input: StepInput, val grid: PaintedGrid?)`: `grid` is read only for steps without an id.

  The JSON (null and absent fields are left out when writing and mean null when reading):
  - List: `{"projects":[{"id":1,"name":"Pullover","status":"Created|InProgress|Finished","parts":4,"steps":52}]}`
  - Project: `{"id":1,"revision":"<hex>","name":"…","description":"…","parts":[{"id":3,"name":"Sleeve","count":2,"steps":[STEP]}]}`
  - STEP: `{"id":5,"name":"…","type":"<StepType name>","color","targetRows","stitchCount","method","needleSize","description","shapingCount","pattern","shapingInterval","rowPattern":"<RowPattern name>","patternRows","patternColumns","patternRepeats","trackInCm":bool,"targetMm","grid":GRID}`. `grid` is only present on a pattern step with a size.
  - GRID: `{"rows","cols","stitches","colors","colorNames":[added color names],"customColors":[their #rrggbb shade or null]}`. Its shape is what the page's `patternGrid()` already reads. `stitches` and `colors` are always full length, filled with `0`.
  - Save body: like Project, with `id` and `revision` null for a new project, `id` null on new parts and steps, and `grid` (without `customColors`) only on steps copied from another project.

- [ ] **Step 1: Write the failing tests**
  - `encodesTheListWithCounts`: two projects, the second with two parts. Counts and status are right.
  - `encodesAProjectAndParsesItBack`: a project with a cast-on, a plain-rows step with `rowPattern` and `trackInCm`, an increases step with interval, and a pattern step with a grid and one added color "Navy". `parseSave(encode(...))` gives `SaveStep.input`s equal to `StepInput`s built from the steps, ids kept, and `revision` equal.
  - `parsesANewProjectWithACopiedGrid`: `id` null, one step without id carrying `grid`. `SaveStep.grid == PaintedGrid(rows, cols, stitches, colors, listOf("Navy"))`.
  - `rejectsMalformedSaves`: not JSON, `"type":"Knot"`, `"count":0`, and a missing `parts`. Each gives null.
  - `keepsUnicode`: name `"Ärmel „links“ 🧶"` round-trips.

- [ ] **Step 2: Run them and see them fail.**

- [ ] **Step 3: Implement with `org.json.JSONObject` / `JSONArray`.** Use `optString(key, null)`-style helpers that treat JSON `null` as null.

- [ ] **Step 4: Run them.** They pass.

- [ ] **Step 5: Run `./gradlew lint`, then commit** as "Encode projects as JSON for the browser".

---

### Task 5: Saving through the server

**Files:**
- Create: `app/src/main/java/com/akreutz/knitting/web/WebProjects.kt`
- Modify: `web/CounterWebServer.kt`, `web/WebCounterService.kt`
- Test: `app/src/test/java/com/akreutz/knitting/WebProjectsTest.kt` (Robolectric, in-memory Room), `WebTest.kt` (server)

**Interfaces:**
- Consumes: `ProjectProtocol`, `ProjectSave` (Task 4), `contents`, `edit(..., expectedRevision)`, `addWithParts(): Long?` (Task 2), `StepInput.toNewStep` (Task 1)
- Produces:
  - `class WebProjects(private val repository: ProjectRepository)` with `suspend fun list(): String`, `suspend fun get(id: Long): String?`, and `suspend fun save(body: String): WebAnswer`
  - `data class WebAnswer(val status: Int, val json: String)`, with these statuses:
    - 200: the saved project, as `ProjectProtocol.encode`, read back after saving.
    - 400: `{"error":"invalid"}`, plus `"part":i,"step":j` (indexes in the body) when one step is invalid.
    - 404: `{"error":"gone"}`.
    - 409: `{"error":"changed"}`.
  - New `CounterWebServer` constructor parameters `projects: suspend () -> String`, `project: suspend (Long) -> String?`, `saveProject: suspend (String) -> WebAnswer`. Routes: `GET /api/projects`, `GET /api/project?id=<n>` (404 when unknown or `id` is missing), and `POST /api/project`. All three need the PIN, like the existing ones.

- [ ] **Step 1: Write the failing `WebProjectsTest`**
  - `savesEditsKeepingCounters`: an in-progress project with counters. A save that renames a step and changes `targetRows` keeps the counter (clamped), as `edit` does.
  - `removesWhatIsMissing`: a part and a step left out of the body are deleted.
  - `existingStepKeepsItsStoredGrid`: a pattern step with a painted grid, saved with a grid in the body that differs. The stored grid stays, fitted to the saved rows and columns.
  - `copiedStepTakesTheGridFromTheBody`.
  - `newProjectIsAdded`: answers 200 with the new id and a revision.
  - `invalidStepIsReported`: the second step of the first part has `stitchCount: 0`. The answer is 400 with `"part":0,"step":1`, and nothing changes.
  - `projectNameAndPartNamesAreRequired`: a blank name, or two parts with one name blank, gives 400 (the phone form's `namesMissing`).
  - `staleRevisionIsAConflict`: 409.
  - `deletedProjectIsGone`: 404.
  - `foreignIdsAreRejected`: a step or part id from another project gives 400.

- [ ] **Step 2: Run it and see it fail.**

- [ ] **Step 3: Implement `WebProjects`.** For an existing project:
  - Load `contents(id)`. If it is missing, answer 404.
  - Map the parts to `FormPart(partId = id ?: 0, ...)`.
  - Map each step to `FormStep.Existing(step, edited = input.toNewStep(stored.toNewStep().paintedGrid()))` when its id belongs to the project, or else to `FormStep.Added(input.toNewStep(grid))`.
  - `removedStepIds` and `removedPartIds` are the existing ids missing from the body.
  - Call `edit(..., expectedRevision = save.revision)`. `false` means 409, or 404 if the project is gone now.

  For a new project, call `addWithParts`.

- [ ] **Step 4: Write the failing server tests in `WebTest`** (extend `request()` to send a body and read the status)
  - `projectRoutesNeedThePin`: 401 without the PIN on all three routes.
  - `projectRoutesRelay`: with fake lambdas, the list, `?id=7`, and a POST relay the body and status.
  - `largeProjectBodyIsAccepted`: a 300 KB body to `POST /api/project` reaches `saveProject`.
  - `oversizedBodyAnswers413`: 2 MB to `/api/project`, and 2 KB to `/api/step`, both give 413.
  - `bodyIsReadAsUtf8`: a body with "Ärmel „links“ 🧶" arrives unchanged.

- [ ] **Step 5: Implement in `CounterWebServer`.**
  - Keep the query string (parse `id` from it).
  - Pick the body limit by path before reading.
  - Answer 413 ("Payload Too Large", added to `reason`) instead of dropping the connection.
  - Decode the body as UTF-8.
  - Treat every path starting with `/api/` as needing the PIN.
  - Serve `GET /projects.js` (`text/javascript; charset=utf-8`) from the asset `web/projects.js` via a new `script: () -> ByteArray` parameter.

  Wire `WebCounterService`: `WebProjects(DataContainer.get(applicationContext).projects)`. Check `DataContainer` for the repository's property name.

- [ ] **Step 6: Run all unit tests.** They pass.

- [ ] **Step 7: Run `./gradlew lint`, then commit** as "Serve and save projects for the browser".

---

### Task 6: Projects view in the page

**Files:**
- Create: `app/src/main/assets/web/projects.js`
- Modify: `app/src/main/assets/web/index.html`

**Interfaces:**
- Consumes: `GET /api/projects` (Task 5), and the page's globals `$`, `el`, `call`, `show`, `T`, `de`
- Produces: in `projects.js`, `showProjects()`, `showCounter()`, and `openEditor(id | null)` (the editor is filled in by Task 7), plus the `T` additions `TP` (a second table with the same EN / DE switch)

- [ ] **Step 1: Add the view switch.** The header gets two links, **In progress** and **Projects** (DE: **In Arbeit**, **Projekte**), with `aria-current` on the active one and a URL hash (`#projects`, `#project/<id>`, `#new`), so reloading keeps the view.
  - The counter view stays exactly as it is.
  - Polling `/api/state` runs only while the counter view is shown.
  - Load `<script src="projects.js"></script>` after the inline script.

- [ ] **Step 2: Build the Projects view.** It shows a **New project** button, then one row per project with its name, state (EN: Created / In progress / Finished, DE: Angelegt / In Arbeit / Fertig; check the app's German strings for the state names), and "n parts · m steps" (only when there is more than one part). The rows are keyboard-focusable and open with Enter. With no projects it says "No projects yet. Start with New project." / "Noch keine Projekte. Beginne mit Neues Projekt.".

- [ ] **Step 3: Check it on the emulator.**
  1. Run `./install-debug.ps1 -Serial emulator-5554` and switch on browser access in the app.
  2. Run `adb -s emulator-5554 forward tcp:8765 tcp:8765` and open `http://localhost:8765`.
  3. Expect: both views switch, the list matches the app, and the counter still counts.

- [ ] **Step 4: Run `./gradlew lint`, then commit** as "List projects in the browser page".

---

### Task 7: Edit view in the page

**Files:**
- Modify: `app/src/main/assets/web/projects.js`, `app/src/main/assets/web/index.html` (styles only), `README.md` (*Browser access*)

**Interfaces:**
- Consumes: `GET /api/project?id=`, `POST /api/project` with the JSON and answers of Tasks 4–5, `GET /api/projects` (for Copy steps), and the page's `patternGrid(step)`.

The page's step fields and their rules mirror Task 1. The page checks them to mark fields early, and the server's 400 is the final word.

- [ ] **Step 1: Layout.** In the edit view, `main` widens to about 1200px.
  - At the top: name and description fields, then the parts.
  - A one-piece project (one part, no name, count 1) shows its steps without a part header and has a **Divide into parts** button.
  - With parts, each part is a section with a name field, a − / count / + control (1–9), up and down buttons, and a remove button (asks first when the part has steps). Its steps sit below, and **Add part** comes at the end.
  - Each step is a compact row: type icon, name, a summary as in the counter page's `detailLine`, and buttons to move up, move down, move to another part (a select), and remove.
  - Clicking or pressing Enter on a row opens its fields inline: name, type, yarn color, and the type's fields as in the app's step form. Pattern steps show rows, columns and repeats (or length) and the read-only grid through `patternGrid()` with `row` unset.
  - Enter in a step's last field adds a new step after it and focuses its name.
  - Changing a pattern step with painted cells to another type asks first: "This removes the pattern grid." / "Dadurch wird das Mustergitter entfernt.".

- [ ] **Step 2: Copy steps from another project.** It opens a panel that lists the other projects' parts and steps (from `GET /api/projects` and `GET /api/project?id=`) with checkboxes. **Copy** appends them to the part the panel was opened from, without ids and with their `grid` (`colorNames`), as Task 4's save body describes.

- [ ] **Step 3: Saving.** **Save** and **Cancel** sit in a sticky bar at the bottom.
  - Save is disabled while a save is in flight. After a 200, the page takes the returned project (ids and revision) as its new starting point.
  - The answers are shown in a message:
    - 409: "This project was changed on the phone. Reload it to see the changes; your edits here are lost." / "Dieses Projekt wurde auf dem Handy geändert. Lade es neu, um die Änderungen zu sehen; deine Änderungen hier gehen verloren.", with a **Reload** button.
    - 404: "This project was deleted on the phone." / "Dieses Projekt wurde auf dem Handy gelöscht."
    - 400 with part and step indexes: the step is opened and marked, with "Check this step's fields." / "Prüfe die Felder dieses Schritts."
    - 413: "This project is too large to save." / "Dieses Projekt ist zu groß zum Speichern."
  - While there are unsaved edits, `beforeunload` warns, and switching views asks "Discard your changes?" / "Änderungen verwerfen?".
  - Cancel discards the edits after asking the same question.

- [ ] **Step 4: Check on the emulator (as in Task 6)**
  - Build a four-part pullover with 10+ steps per part, using the keyboard only.
  - Save, and check that the app shows the same parts and steps.
  - Edit an in-progress project while counting on the phone. The save goes through and the counts stay.
  - Open the same project in the phone's edit form, save it in the browser, then save on the phone. The phone shows the Task 3 toast and keeps its form open.
  - Save in the browser after changing the project on the phone. You get the 409 message, and Reload works.
  - Double-click Save. Only one save is sent, and the next save works.
  - Copy two steps with a grid from another project and save. The grid is shown in the app.
  - Use German: switch the app's language and reload the page.

- [ ] **Step 5: Update the README.** Extend *Browser access* with a paragraph on the Projects view: what can be edited, that grids are read-only there, that saving is refused when the project changed elsewhere (on both sides), and that delete, duplicate, combine, start and finish stay in the app.

- [ ] **Step 6: Run `./gradlew lint`, then commit** as "Edit projects in the browser page".
