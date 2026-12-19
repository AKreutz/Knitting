---
name: chart-to-grid
description: Convert a knitting chart image (stitch symbols, colors or both, screenshot or photo) into the text file the Knitting app's "Import from file" button reads. Use when the user gives a chart image and wants a grid file for a pattern step.
---

# Chart image to grid text file

The Knitting app imports a pattern step's grid from a plain text file (`parseGridLines` in
`app/src/main/java/com/akreutz/knitting/ui/projects/GridImport.kt`). This skill turns a chart image into that file.

## File format

- One line per chart row, **top row of the image first**, and within a line **the left column of the image first**.
  This is exactly how the chart is displayed, so do not mirror or reorder anything: the app numbers rows from the
  bottom and columns from the right, just like written charts, and the image's own numbers can be ignored for layout.
- A block of stitches, then a line `colors`, then a block of colors of the same size. Leave out `colors` and its block
  when the chart has no colors; start with the `colors` line when it has no stitch symbols.
- One digit per cell, no separators needed (spaces, commas and blank lines are ignored anyway).
- Every line of digits has the same length. At most 50 rows and 50 columns.
- Plain text (`.txt`), UTF-8.

## Cell digits

Every cell has a stitch and a color, so a chart with symbols on colored squares fills both blocks. A shading that only
marks a "no stitch" cell is not a color.

### Stitches (0-9, A-E)

| digit | stitch | in the chart |
|---|---|---|
| 0 | knit | blank cell |
| 1 | purl | dot |
| 2 | cross left | a cable cross where the stitch is held in front ("slip to cable needle and hold in front") |
| 3 | cross right | a cable cross where the stitch is held in back ("slip to cable needle and hold in back") |
| 4 | yarn over (YO) | ring / open circle |
| 5 | SSK | left-leaning v: a `\` stroke next to a vertical stroke on its right |
| 6 | K2tog | right-leaning v: a `/` stroke next to a vertical stroke on its left |
| 7 | no stitch | gray or black filler cell |
| 8 | M1L (make one left) | by the legend |
| 9 | M1R (make one right) | by the legend |
| A | knit through the back loop (K tbl) | often a twisted loop |
| B | purl through the back loop (P tbl) | often a twisted loop with a bar or dot |
| C | special | any stitch without a digit of its own, e.g. Kihnu vits |
| D | end of a cross left | the last cell of a cross held in front |
| E | end of a cross right | the last cell of a cross held in back |

Notes:
- A cable cross spans one or more cells (usually 2 to 4). Give its cells its digit and its **last** (rightmost) cell
  the matching end digit: `2D`, `222D`, `33E`. A one-cell cross is just `D` or `E`. The app draws each cross as one
  symbol from its first to its last cell, so two crosses of the same direction side by side stay apart: `2D2D`.
- SSK and K2tog are single-cell marks. Write one digit per mark. They are not crosses, so never join them into runs.
- Chart legends use different symbols for "hold in front" and "hold in back". Decide by the legend's wording, not by
  how the symbol is drawn: hold in front is 2, hold in back is 3. Other cable types (e.g. crosses of more than two
  stitches) have no digit of their own; map them the same way and say so in your report.
- Any other symbol: use C and list it in your report.

### Colors (0-3)

- 0 = background/empty. 1, 2, 3 = up to three colors, numbered in order of first appearance (left to right, top to
  bottom). If the chart has more than three colors, stop and ask the user how to merge them.
- Report which color got which digit; on import the app asks which of the project's colors each digit stands for.

## Steps

1. Read the image (use the Read tool on the path the user gives). Find the chart's columns and rows by counting the
   grid cells, and cross-check against the numbers printed on the chart's axes when there are any.
2. Read the legend and decide the digit for each symbol and color.
3. Write each row left to right, top row first. Do this row by row; count each row's cells against the column count.
4. Verify before saving:
   - every line except `colors` has the same length, equal to the number of columns;
   - the number of lines in each block equals the number of rows;
   - rows and columns are both at most 50;
   - only digits 0-9 and A-E (stitches) or 0-3 (colors) appear;
   - every cross is its direction's digit with the end digit in its last cell (`22D`, `3E`).
5. Save the file. Default to `<image name>.grid.txt` next to the image unless the user names a path.
6. Report the size (rows x columns), the symbol-to-digit mapping you used, and every cell you were unsure about
   (row and column counted as the chart numbers them, so the user can check it against the picture). Do not hide
   guesses; a wrong cell silently changes the pattern.

## Example

A 3-row, 7-column cable chart with purl borders, a yarn over in the middle of the middle row and a 2-cell cross in the
bottom row (the chart's bottom row is knitted first and is the last line):

```
1000001
1004001
1002D01
```

The same chart with the cross in the first color:

```
1000001
1004001
1002D01
colors
0000000
0000000
0001100
```

The user imports the result in the app: edit the project, open the pattern step and tap "Import from file…" in its
"Pattern grid" section, then save the step and the project. A grid that doesn't parse is rejected with a message, so check the format before handing it over.
Do not run or install the app on the user's phone to test it unless they ask.
