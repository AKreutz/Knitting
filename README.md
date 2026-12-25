# Knitting

An Android app for planning knitting projects and keeping your place while you knit them. Break a project into steps, chart cable and colorwork patterns, then count stitches, rows and pattern repeats as you go.

<p align="center">
  <img src="docs/screenshots/projects-list.png" width="240" alt="The project list">
  <img src="docs/screenshots/in-progress-counter.png" width="240" alt="Counting stitches on the in-progress screen">
  <img src="docs/screenshots/in-progress-pattern.png" width="240" alt="Following a cable pattern row by row">
</p>

- [Using the app](#using-the-app)
- [Garmin watch](#garmin-watch)
- [Bluetooth ring](#bluetooth-ring)
- [Browser access](#browser-access)
- [Development](#development)

## Using the app

The app has two tabs. **Projects** is where you plan, and **In progress** is where you knit. The globe icon in the top bar switches the language between English, German (Deutsch) and the system default. The remote-control icon next to it switches on the remote controls: the [Garmin watch](#garmin-watch) and [browser access](#browser-access).

### Life of a project

Every project moves through three states:

**Created → In progress → Finished**

| State | What you can do |
| --- | --- |
| **Created** | Plan the project: edit its details and steps, chart pattern grids. Nothing is counted yet. |
| **In progress** | Knit it on the *In progress* tab and count your progress. You can still edit the project. |
| **Finished** | A completed project, stamped with its completion date. It stays in the Projects tab and can still be edited. |

### Creating a project

<img src="docs/screenshots/empty.png" width="240" align="right" alt="The empty Projects tab">

1. On the **Projects** tab, tap **New project**.
2. Give it a name and, if you like, a description.
3. Add steps with **Add step** (see below), or reuse steps of another project with **Copy steps from another project**: tick the steps you want and tap **Copy**. They are added at the end, with their pattern grids and without progress. You can also add steps later by editing the project.
4. If the project is knitted in pieces, tap **Divide into parts** (see [Parts](#parts)).
5. Tap **Add**.

The new project appears as a card in the *Created* state. Open the menu (the three-dot icon) on a card and choose **Edit project** to change its name, description and steps, or to delete the project.

Choose **Duplicate project** in the same menu, on any card including a finished one, to copy the project. The copy is named "… (copy)" and starts in the *Created* state with the same steps and pattern grids and no progress.

<br clear="right">

<p align="center">
  <img src="docs/screenshots/new-project.png" width="240" alt="The new project form with five steps">
  <img src="docs/screenshots/add-step.png" width="240" alt="The add step form">
</p>

### Steps

A project is a list of steps, worked top to bottom. Every step has a name, optional yarn colors and one of six types:

| Type | What it tracks |
| --- | --- |
| **Cast-on** | A number of stitches, plus an optional method (e.g. long-tail) and needle size. |
| **Increases** | A number of increases, plus an optional spacing in rounds or stitches and a note on where they go (e.g. "at both edges"). |
| **Decreases** | A number of decreases, plus an optional spacing and note, like increases. |
| **Plain rows** | A number of rows, or a length in centimeters, worked in all knit, all purl, 1K1P or 2K2P ribbing. |
| **Pattern** | A number of repeats of a charted pattern, or a length in centimeters. See [Pattern grids](#pattern-grids). |
| **Special** | Anything else, such as "Weave in ends". It is simply checked off. |

Increases and decreases can have a **Spacing**:

- **By rounds**: every 2 or more rounds, such as every 4. The app also counts the rounds in between, and the last round of each interval makes the increase or decrease.
- **By stitches**: the stitches between them, such as `6, 4x7` for *6 knit, M1L, 4× (7 knit, M1L)*, starting over after the last one. While you knit, the app tells you what comes next, like *Knit 7, then increase*, and which repeat you are in. Tap once for each increase or decrease.

For plain rows and patterns you can tick **Track length in centimeters** to count the section by length instead of by rows or repeats.

A project has its own list of up to 35 yarn **Colors**, in the project form above the steps. Add a color by its shade, such as *Forest green* or *Terracotta*; the app recognizes common English and German color names (red/rot, navy/marine, sage/salbei and so on) and shows a small yarn ball in that shade. Any other shade works too, but is shown as plain text and can't be painted with in a grid. Tap a color to change it, everywhere it is used; the × removes it from the project, its steps and its grids.

A color can also have a **Name**: what the instructions call it, such as *Background* or *Contrast color*. When you knit in other shades than the instructions, it tells you which of yours is which while you enter the steps and paint the grids, where the color is called *Background · Cream*. While you knit, only the shade is shown.

A step picks any number of the project's colors, and each one gets its own ball next to the step.

Tap the arrow on a card's step summary to see its steps. Tap a step to see its details.

### Stitches on the needles

The app works out how many stitches are on the needles from the steps of a part: it starts with the first cast-on, adds one stitch for each increase and takes one away for each decrease. While you knit, the current step shows them, like *70 stitches now · 78 at the end*, and every other step shows them in its details, like *68 → 78 stitches*.

It stops where it can't know: after a special step, a second cast-on, or a chart with special stitches or with more increases than decreases or the other way round. Enter **Stitches after this step** in the step form to count on from there. Enter it too where the app gets it wrong, such as when one increase stands for a round of 8.

If increases or decreases are spaced by stitches, the form also tells you whether they fit the stitches you have, taking each decrease to knit two stitches together unless the stitches you entered say otherwise.

### Parts

Some projects are knitted in pieces: a pair of socks, or the front, back and sleeves of a sweater. Tap **Divide into parts** in the project form to give each piece its own steps.

- **Add part** adds another part. Every part needs a name, and its steps are added, copied and reordered like those of a project.
- A part knitted more than once, like a sock or a sleeve, is defined once. Set how many times it is knitted with the − and + buttons next to its name, up to 9. Each copy counts on its own, so the second sock starts from zero.
- The arrows move a part up or down, and the × next to its name removes it with its steps.

Project cards list the steps under the name of their part, like "Sleeve ×2".

To bring projects together, open the menu on a card and choose **Combine with other projects**. Tick the projects to add and, if you like, rename the combined project. Each picked project becomes a part of this one, named after itself, with its steps and their progress, and the picked projects are removed. Their colors are added to this project's, except shades it already has; if that would make more than 35, nothing is combined. The combined project is in progress if any of them was, finished if all of them were, and otherwise created.

### Pattern grids

A pattern step has a grid of up to 50 × 50 cells that you chart in the step form, when adding the step or later by editing it, whatever state the project is in. Enter the rows and columns, scroll down to **Pattern grid** and tap **Edit**, then pick a tool from the toolbar under the grid:

<img src="docs/screenshots/pattern-editor.png" width="240" align="right" alt="Charting a cable on a pattern grid">

- Every cell has a stitch and a color, and you paint them independently, so you can chart cables, colorwork or both in one grid. Choose the layer to paint, **Stitches**, **Colors** or **Guide lines**, from the menu next to **Done**; the tools of that layer are shown below it.
- The **stitches** are **knit** (the blank default), **purl**, **cross left**, **cross right**, **yarn over**, **SSK**, **K2tog**, **no stitch** (a gray cell, for charts whose stitch count changes), **M1L**, **M1R**, knit and purl through the back loop (**K tbl**, **P tbl**) and **special**, for any stitch without a symbol of its own, such as the Estonian Kihnu vits.
- The **colors** go behind the symbols. You paint with the project's colors that have a known shade, and **No color** takes a cell's color away. To paint with another color, add it to the project first.
- **Guide lines** are straight red lines over the cells, for example to mark a repeat, a neckline or a raglan edge. Drag from one cell corner to another to draw one; it snaps to the corners and can run in any direction, diagonals included. Tap a line to remove it. Guide lines move with the cells when the grid is resized, and are shown wherever the grid is, over finished rows too.
- **Move grid** pans the grid. Pinch to zoom, which is useful for large charts.
- Tap a cell to paint it, or drag to paint a whole row or column.
- A **cross** is a cable symbol over as many cells as you drag across in one stroke, within the row you start in; a tap makes a one-cell cross. Drag again next to it for a second cross of the same direction: each is drawn from its own start to its own end, like in printed charts, without the cell lines inside it.
- Heavier lines mark every 5th and 10th cell, counted from the bottom right like the axis numbers, so large charts are easy to count.
- **Copy grid from…** reuses the grid of another step in the same project.
- **Import from file…** reads the grid from a text file of up to 50 × 50 cells, with one line per row, top row first, and one digit per cell. Stitches are 0–9 and then A–C, in the order listed above, followed by D and E for the last cell of a cross left and a cross right, which keeps two crosses of the same direction next to each other apart. A line `colors` after them starts a second block of the same size with the colors: 0 for none, 1–3 for up to three colors. The app asks which of the project's colors each number stands for. Leave out either block if the chart doesn't need it; a file with only colors starts with the `colors` line. The grid takes the file's size.

Copying and importing ask before they overwrite a painted grid. Copying brings the guide lines along; an imported file has none. Changing the grid of a project in progress keeps your row within the repeat, as long as the grid still has that row.

To resize a grid, change its rows or columns. The bottom right corner, where rows and columns are counted from, stays in place: cells are added or cropped at the top and left. Switching to another step type empties the grid. The app asks first if painted cells or guide lines would be lost.

Tap **Done** to stop painting. The grid is stored when you save the step and then the project; closing a form with unsaved grid changes asks first. Project cards only show the grid.

Grids can be painted in the [browser](#browser-access) too, with a mouse: the same tools, layers, crosses and guide lines (click a line to remove it), plus **Undo** and **Redo** (Ctrl+Z, and Ctrl+Shift+Z or Ctrl+Y). On the **Colors** layer the browser has a few more: **Paint**, **Rectangle** (drag a box to fill it) and **Fill** (click to fill the area of that color around a cell, not through diagonals), switched with P, R and F. In each, right-click erases and Alt+click picks a cell's color; when painting, Shift+click paints a straight line from where you last clicked. **Mirror ⟷** and **Mirror ↕** put a dashed blue line through the middle of the grid, and everything you paint, box or fill there is mirrored across it, both ways with both on for four-way symmetry (a fill mirrors the area it filled). Drag a line by its handle below or right of the grid; it snaps to cell edges and cell middles, so even and odd motifs both work. The lines are only an aid: they are not saved. **Select** (S) takes a box of cells: drag to select, drag the selection to move it, Ctrl+C and Ctrl+X to copy and cut, Delete to clear it, **Flip ⟷**, **Flip ↕** and **Rotate 90°** to turn it in place, Esc to let go. Ctrl+V picks up what you copied, from this grid or any other on the page, even in another project, and a click puts it down where the pointer is, mirrored if mirror lines are on. Empty cells of a moved or pasted block let the cells under it show, and a pasted block brings its colors along: those the project lacks are added to it. **Replace all…** changes every cell of one color to another, in the selection if there is one and otherwise in the whole grid.

<br clear="right">

### Knitting a project

1. On the **Projects** tab, tap **Start project** on a created project and confirm. It moves to the **In progress** tab.
2. The card shows overall progress at the top. Steps are weighted by how much work they are, so a long stretch of rows moves the bar more than a cast-on does.
3. The **current step** gets the colored panel in the middle of the card. Use its buttons to count: stitches, increases, decreases and rows go up and down in steps that suit the step, and a special step is checked off with **Done**.
4. For a **pattern** step the panel shows the grid. Count the rows of the current repeat with the row counter under it. Rows you have knitted are darkened, and the last row completes the repeat and starts the next one.
5. When a step is complete, the next one takes its place. Earlier steps are collected under **Previous steps**, upcoming ones under **Next steps**. Expand either to review or correct them.
6. A project with [parts](#parts) shows a chip under the progress bar for every part and copy, like *Sleeve 1 · 40 %* and *Sleeve 2 · 0 %*, with a check mark once it is done. Tap a chip to work on that piece; the steps below are its own. When the piece you are on is done, the card moves on to the next unfinished one.
7. When every step is done, **Finish** lights up. Tap it and confirm to mark the project finished. Today is saved as its completion date.

**Reset** takes a project back to *Created* and clears its step progress. You can then plan or restart it.

Your projects are stored on your phone. There is no account and no sync, and the app only uses the network if you switch on [browser access](#browser-access). Android's own backup (Google Drive backup and phone-to-phone transfer) includes your projects, so they come back when you restore or set up a new phone. The watch setting is not backed up.

## Garmin watch

A Garmin Forerunner 745 can count for you, so you don't have to put your knitting down to tap the phone. The watch app is a remote control: the phone keeps all the counters, and the watch shows the current step and sends your taps to it. They talk through the Garmin Connect app, so that has to be installed on the phone and the watch paired with it.

### Setting it up

1. Install the watch app on the watch (see [Installing the watch app](#installing-the-watch-app)).
2. In the Knitting app, tap the remote-control icon in the top bar and switch on **Control counters from a Garmin watch or a browser**. Android asks to show notifications; the app shows one while the remote is active.
3. The menu shows the state of the link: *Watch connected*, *Watch not in range*, *No paired Garmin watch found* or a hint to install or update Garmin Connect. If the link cannot recover, the app stops it and shows why.
4. Open **Knitting** (**Stricken** in German) on the watch.

The remote starts again whenever you open the app while the switch is on. It does not start by itself after a reboot.

### Counting from the watch

The watch works on the **current step**: the first unfinished step with a counter in the most recent project that is in progress. In a project with parts it is a step of the part copy picked on the card. Counting on the phone and on the watch can be mixed freely, and either one updates the other.

| Button | Action |
| --- | --- |
| **START** | Count up |
| **DOWN** | Count back |
| **UP** | Resync with the phone |
| **BACK** | Leave the app |

The screen labels each button, and the labels show how much a tap changes the count.

- Taps do what the **+** and **−** buttons of the step do in the app: 10 stitches for a cast-on, a whole centimeter for a step tracked by length, otherwise one. Near the target a tap only adds what is left, and counting back removes a partial amount first.
- On a **pattern** step the watch shows the rows of the current repeat as the big number and the repeats (or the length) below it. Taps only count rows. Repeats are completed by the last row, as in the app.
- Counting back from the very start of a step continues on the previous step, so a mistaken extra tap is easy to undo across steps.
- The watch buzzes briefly on each count and for longer when a step reaches its target.

### Installing the watch app

The watch app lives in `garmin/` and is not published to the Connect IQ store. Build it with the [Connect IQ SDK](https://developer.garmin.com/connect-iq/sdk/) (9.2 or newer, with the Forerunner 745 device files) and a developer key, which the Monkey C extension for VS Code or `openssl` can create. Keep the key out of the repository:

```
cd garmin
monkeyc -d fr745 -f monkey.jungle -o bin/KnittingCounter.prg -y <path to developer_key.der> -w
```

Then connect the watch over USB, copy `KnittingCounter.prg` into `GARMIN/Apps` on the watch and disconnect it. The watch loads the app when it is unplugged.

## Bluetooth ring

A Bluetooth scroll ring, the kind sold for scrolling short videos, counts with the thumb of the hand that wears it, so you don't have to reach over to a watch. The app was set up with the ZL-03 ring; others that fake swipes the same way should work too.

1. Pair the ring with the phone in Android's Bluetooth settings.
2. On the **In progress** tab, tap the moon icon in the top bar. The screen turns black and stays on: the ring only reaches an app that is on screen, and a black screen costs next to no battery on an OLED display.
3. Count with the ring:

| Ring button | Action |
| --- | --- |
| **Up** | Count up |
| **Down** | Count back |
| **Middle** | Show the count |
| **Left**, **Right** | Nothing |

After every press the step and its count show dimly for two seconds. The phone buzzes briefly on each count and longer when a step is finished. The ring counts the same step as the watch, with the same tap sizes, and counting back from the very start of a step continues on the previous one.

Your own fingers on the black screen do nothing, except a double-tap, which shows the count. Back leaves it.

## Browser access

The counters of the project you are knitting can also be read and changed from a browser on another device, for example a laptop next to you.

1. Tap the remote-control icon in the top bar and switch on **Control counters from a Garmin watch or a browser**. It is the same switch as for the watch.
2. Open the address shown there (like `http://192.168.1.20:8765`) in a browser on the same Wi-Fi and enter the PIN shown below it.

The page looks like the *In progress* tab: it lists every counted step of the most recent in-progress project (for a project with parts, those of the part copy picked on the card, whose name is shown above them), with + and − buttons that work like the ones in the app. The current step shows its yarn color, its details (such as needle size) and, for a pattern, the chart with the finished rows marked. Changes made in the app show up in the browser within a couple of seconds, and the other way around. **New PIN** locks out every browser that knew the old one.

**Projects** at the top of the page lists every project and is meant for planning with a keyboard and a big screen. Opening a project (or **New project**) shows all its parts side by side, each with its steps as compact rows. There you can change the name, description and colors, divide the project into parts, and add, rename, reorder or remove parts and set how many times each is knitted. Steps can be added, edited, moved within a part or to another part, removed, and copied from another project; a row opens its fields like the app's step form. Enter moves to the next field, and in a step's last field it adds the next step. A pattern step's grid can be painted there too: **Edit** under the grid shows the same layers and tools as the app, and you paint by clicking a cell or dragging across cells, crosses included. Adding a color to the project suggests the yarn color names the app knows, and **Copy grid from…** and **Import from file…** work as in the app. On the **Colors** layer you can also draw boxes, fill areas, paint mirrored, and select, move, copy, paste, flip and rotate blocks of cells, also from one grid to another, and replace one color with another; right-click erases, Alt+click picks a cell's color, and Shift+click paints a straight line from where you last clicked (see [Pattern grids](#pattern-grids)). **Undo** and **Redo**, or Ctrl+Z and Ctrl+Shift+Z (or Ctrl+Y), step through a grid's changes until the project is saved; changing the rows or columns starts the grid's history afresh. **Save** sends the whole project to the phone and keeps your counts, like saving the form in the app. If the project was changed on the phone since the page loaded it, the save is refused and the page offers to reload it; the other way around, saving the app's project form after the browser changed the project is refused too, and you close the form and open it again. Deleting, duplicating, combining, starting and finishing projects stay in the app.

The server only runs while the switch is on, shows a notification while it does, and is reachable on the local network only. Anyone on that network who knows the PIN can change your counters, and the traffic is not encrypted, so use it at home and not on public Wi-Fi.

## Development

### Tech stack

- Kotlin, Jetpack Compose and Material 3
- Room for local storage
- The Garmin Connect IQ companion SDK (`com.garmin.connectiq:ciq-companion-app-sdk`) for the watch remote
- Gradle with the Android Gradle Plugin, KSP and version catalogs (`gradle/libs.versions.toml`)
- Min SDK 24, target SDK 37

### Project layout

```
app/src/main/java/com/akreutz/knitting/
├── MainActivity.kt        Entry point
├── data/                  Room database, entities (Project, Part, Step, StepProgress), DAO, enums,
│                          CounterRepository (the counting rules shared by the screens and the watch)
├── watch/                 Garmin remote: message protocol, controller, Connect IQ link, foreground service
├── ring/                  Bluetooth ring: the black counting screen and how its fake swipes map to buttons
└── ui/
    ├── KnittingApp.kt     Scaffold with the top bar and the two tabs
    ├── RemoteControlButton.kt  Top bar menu that switches the watch and browser remotes on and off
    ├── navigation/        Tab destinations
    ├── projects/          Both screens, project and step cards, dialogs, pattern grid, view model
    └── theme/             Colors, typography and spacing

garmin/                    The Monkey C watch app (Forerunner 745)
```

Strings live in `app/src/main/res/values/strings.xml` with a German translation in `values-de`. Add new text to both.

### Building

Open the project in Android Studio, or from the command line:

```
./gradlew assembleDebug    # build the debug APK
./gradlew testDebugUnitTest # run the unit tests
./gradlew lint             # run Android lint
```

The browser page's painting logic in `app/src/main/assets/web/grid.js` and `colortools.js` has its own tests in `app/src/test/web/grid-test.html`. Open that file in a browser, or run it in headless Chrome and look for `PASS` in the title:

```
chrome --headless=new --allow-file-access-from-files --virtual-time-budget=5000 --dump-dom file:///<project>/app/src/test/web/grid-test.html
```

The debug build installs next to a release build as "Knitting Debug" (application ID `com.akreutz.knitting.debug`).

`install-debug.ps1` builds the debug APK, installs it and launches it. Pass `-Serial <id>` (see `adb devices`) when more than one device or emulator is connected:

```
./install-debug.ps1 -Serial emulator-5554
```

### Release builds

Release signing reads `keystore.properties` in the project root, which is not checked in. It needs the keys `storeFile`, `storePassword`, `keyAlias` and `keyPassword`.

### Watch remote

The phone and the watch exchange small messages through Garmin Connect. The protocol is documented on `WatchProtocol` (`watch/WatchProtocol.kt`): the watch sends `inc`, `dec` or `sync`, and the phone answers with the current step, its counters and the size of one tap. The phone always acts on its own current step, never on one the watch names, so a stale watch cannot change the wrong step.

Only `GarminLink` needs Garmin's SDK. The rest talks to the `WatchLink` interface, which the unit tests replace with a fake. The watch app's `id` in `garmin/manifest.xml` must equal `WATCH_APP_ID` in `GarminLink.kt`.

The counting rules, such as clamping, pattern row rollover and how far a tap moves, are in `data/CounterRepository.kt` and `data/Step.kt` so the buttons in the app and the watch always agree.

### Data

Projects, their parts and steps are stored in a local Room database. Step counters live in their own table, `step_counters`, with one row for each copy of a step, so every copy of a part keeps its own progress. Schema changes need a real migration: bump the `version` in `KnittingDatabase`, add a `Migration` for the new version and register it with `addMigrations`. Only databases from before version 19 are still wiped on upgrade.

Android Auto Backup saves only `knitting.db` (see `res/xml/backup_rules.xml` and `data_extraction_rules.xml`), so the database uses the `TRUNCATE` journal mode to keep all data in that one file. A restored backup can be older than the installed app, which the migrations handle. Keep both rules files in sync with the database name. To test, run `adb shell bmgr backupnow com.akreutz.knitting` and `adb shell bmgr restore` on an emulator.

### Screenshots

The images in `docs/screenshots/` were taken on an emulator. When the UI changes noticeably, retake them at the same size.
