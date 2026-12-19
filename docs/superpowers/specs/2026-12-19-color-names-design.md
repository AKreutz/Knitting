# Names for project colors

Builds on [project colors](2026-12-19-project-colors-design.md).

## Why

Knitting instructions call their colors by role, such as background color and contrast color. Someone who knits with other
shades than the instructions needs to know which of their shades stands for which role while they enter the project.

## Design

- A project color has a shade, as before (required, the field called `name` in the code), and an optional name, its `role`.
- The name is shown only where a project and its steps are made, as "Background · Cream": the project form's Colors section,
  the colors to pick for a step, the colors to paint a grid with, the import question, and the browser's counterparts
  (there also Replace all and the step rows of the editor).
- Nothing changes while knitting: cards, the counter page and charts show only the shades. By then the role no longer
  matters (decided by the user).
- The phone's round paint buttons have no text, so the selected one's name and shade are written below them.
- Names are trimmed, a blank one is none, and no two colors of a project have the same one (case and extra spaces
  ignored). Shades stay unique too.
- Copying steps, combining projects and pasting cells still match colors by shade. A color added that way brings its name
  unless the project already uses it; colors the project has stay as they are. Duplicating keeps the names.
- Colors made from existing projects start without a name.

## Approaches

- **An optional field of its own** (chosen): `project_colors.role`. Database version 28 was not released yet, so the column
  is part of its migration.
- "Background: Cream" in the one text field: no new field, but the app would have to guess where the name ends.
