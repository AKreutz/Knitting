# Project colors

Status: waiting for approval

## Intent

A project's yarn colors are stored once, with the project. Its steps and pattern charts can only pick from them, so a yarn
is named in one place and looks the same everywhere. (The reason is our reading; the rule is the user's.)

Today every step has its own typed color text, and every chart has three built-in colors plus named ones of its own.

**Goals**

- One list of colors per project, edited in the project form on the phone and in the browser.
- Steps pick none, one or several of them. Charts paint with them or with No color.
- Existing projects keep their colors, and their charts look the same as before.

**Non-goals**: colors shared between projects, a color picker for shades, yarn amounts, brands or lot numbers.

**Must not happen**: a step or chart with a color its project does not have; a chart losing colors in the update.

## Approaches

1. **Colors as their own records (picked by the user).** Steps and charts refer to them by id. Each name exists once and
   a rename is one change. Costs a larger migration and a lookup wherever a color is shown.
2. **A list of names on the project.** Steps and charts keep names. Smaller, but names are repeated and a rename has to
   rewrite every step, so they can drift apart.

## What the user sees

### Project form

A **Colors** section between the description and the steps:

```
Colors
 (●) Navy        [x]
 (●) Cream       [x]
     Drops 12    [x]
 [ + Add color ]
```

- Adding asks for a name. Known names, English or German, show their yarn ball; any other name is allowed and shows as
  text. Tapping a color renames it.
- Blank names and names the project already has (case and extra spaces ignored) are refused with a message.
- A project has at most 35 colors, the most that a chart cell's single base-36 digit can tell apart next to No color.
- Removing a color that a step or chart uses asks first and says in how many steps it is used. It is then taken off those
  steps, and their chart cells with it become No color. An unused color goes without asking.
- Like the rest of the form, nothing is stored until the project is saved. Closing the form asks first if removing a
  color changed a painted chart, as for other unsaved chart changes.

### Step form

The color text field becomes the project's colors as chips that are tapped on and off, for every step type. Without
project colors, a hint says to add them in the project's Colors section. The separators `/ , + &` are no longer typed.

Step rows and the current-step panel keep the yarn balls: one per color with a known shade. If any picked color has none,
all the names are written out too, separated by " / ", in the project's color order.

### Charts

- The Colors layer offers **No color** and the project's colors that have a known shade. The built-in three and **Add
  color** are gone. Without such colors, a hint points to the Colors section.
- Colors without a known shade cannot be painted with, as there is nothing to draw.
- **Import from file**: the format stays the same, with 0 to 3 for colors. If the file uses any of 1 to 3, the app asks
  what each used number stands for: one of the project's paintable colors or No color. The project's first, second and
  third paintable colors are preselected. A file without colors imports as before.
- **Copy grid from…** works as before, as both steps are in the same project.
- In the browser, Replace all and Alt+click work with the project's colors. A pasted block from another project matches
  colors by name; those the project lacks are added to it. If that would exceed 35 colors, the paste is refused with the
  existing "too many colors" message. Undoing the paste leaves the added colors in the list.

### Copying and combining

- **Copy steps** from another project matches colors by name and adds those the project lacks. If that would exceed the
  limit, nothing is copied and a message says why.
- **Duplicate** copies the colors too.
- **Combine** merges the lists: this project's colors first, then the others' that it lacks. If the result would exceed
  35 colors, the projects are not combined and a message says why.

## Storage

New table `project_colors`: `id`, `projectId` (deleted with its project), `name`, `position`.

In `steps`:

- `color` is replaced by `colorIds`: the picked colors' ids, comma-separated in the project's order; null for none.
- `patternCustomColors` is replaced by `patternColorIds`: the ids of the colors the chart uses, comma-separated.
- `patternColors` keeps one base-36 digit per cell: 0 is none, 1 the first of `patternColorIds`, and so on. Ids no cell
  uses are dropped on saving, as unused added colors are today.

Shades are not stored; they still come from the name table in `YarnColors.kt`.

Every save, from the phone and from the browser, checks that all ids belong to the project. Forms give new colors
temporary negative ids, like parts added in the form, and saving replaces them with the real ones.

### Migration 27 to 28

In one transaction, per project, in the order of its steps:

1. Split each step's color at `/ , + &`, the rule of the current uncommitted yarn ball change, and add each name the
   project does not have yet. The first spelling wins.
2. Add the charts' own named colors that a cell uses.
3. For each built-in color a chart uses, take the project's first color with that same shade ("Rot" serves for the
   built-in red), or else add "Red", "Yellow" or "Green" ("Rot", "Gelb" or "Grün" when the app is in German). Their shades
   are the same as the built-in ones, so charts look the same.
4. Renumber the chart cells, and rebuild the `steps` table without the old columns, as earlier migrations do. Counters,
   guide lines and everything else are kept.

In the unlikely case that a project ends up with more than 35 colors, all are kept, and no more can be added until some
are removed. Each chart on its own still fits, as it has at most 35 today.

## Browser

- The project JSON gets `colors`: `[{id, name, shade}]`; steps send and get `colorIds`, and grids `colorIds` instead of
  `colorNames` and `customColors`.
- The project's revision covers its colors, so the browser cannot overwrite color changes made on the phone.
- The counter page's JSON keeps its shape: `yarns` per step and the chart's shades. Only the shades' numbering starts at 1.
- A save with an unknown color id, a blank or repeated name, or too many colors is a 400.

## Other changes

- The `chart-to-grid` skill: it still writes 0 to 3, but the app now asks which colors they are.
- README: the yarn color, pattern grid, import and combining paragraphs.
- Texts in English and German.

## Testing

- Migration: several colors in a step, spelling variants, built-in and named chart colors, a German color name matching a
  built-in one, guide lines and counters kept, projects without colors.
- Repository: add, rename and remove colors, temporary ids, duplicate, copy, combine, limits, foreign ids refused.
- Protocol: colors round trip, the revision changes with them, invalid saves refused.
- Import: mapping the numbers to colors. The browser's grid tests: painting, replacing and pasting with project colors.
- On the emulator: an existing database updated, and both forms used. Never on the phone.

## Left to the builder

Layout details, the exact wording of texts, and how the color lookup is passed to the code that draws steps.
