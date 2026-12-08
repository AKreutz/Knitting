'use strict';
// Pattern grids in the browser, painted the way the app paints them.
//
// A grid is { rows, cols, stitches, colors, colorNames }, with one base-36 digit per cell, row by row from the top, as the
// phone stores it. Stitches go from knit (0) to special (12), then the ends of a cross left (13) and right (14). Colors
// are none (0), the three fixed ones and then the added colors, named in colorNames. A grid from the phone also has
// customColors, the shades of its added colors, which follow colorNames wherever they change.
//
// The functions in this first part use no page and never change the grid they are given; grid-test.html tests them.

const GRID_CONST = {
  CROSS_LEFT: 2, CROSS_RIGHT: 3, CROSS_LEFT_END: 13, CROSS_RIGHT_END: 14, MAX_STITCH: 14,
  FIRST_CUSTOM_COLOR: 4, MAX_CUSTOM_COLORS: 32
};

const digitOf = ch => parseInt(ch, 36);
const charOf = value => value.toString(36).toUpperCase();

// The direction of a cross cell, CROSS_LEFT or CROSS_RIGHT, or 0 for any other stitch.
function crossDir(v) {
  if (v === GRID_CONST.CROSS_LEFT || v === GRID_CONST.CROSS_LEFT_END) return GRID_CONST.CROSS_LEFT;
  if (v === GRID_CONST.CROSS_RIGHT || v === GRID_CONST.CROSS_RIGHT_END) return GRID_CONST.CROSS_RIGHT;
  return 0;
}

const crossEnd = dir => dir === GRID_CONST.CROSS_LEFT ? GRID_CONST.CROSS_LEFT_END : GRID_CONST.CROSS_RIGHT_END;

// The crosses of a row of cols cells whose stitches stitchAt(col) gives: [{ start, end, dir }], both ends included.
function crossRuns(cols, stitchAt) {
  const runs = [];
  let start = 0;
  while (start < cols) {
    const dir = crossDir(stitchAt(start));
    if (!dir) { start++; continue; }
    const endValue = crossEnd(dir);
    let end = start;
    while (stitchAt(end) !== endValue && end + 1 < cols && crossDir(stitchAt(end + 1)) === dir) end++;
    runs.push({ start, end, dir });
    start = end + 1;
  }
  return runs;
}

function setCells(cells, values) {
  const out = cells.split('');
  for (const [index, value] of values) out[index] = charOf(value);
  return out.join('');
}

// The grid with one cross in dir over the cells from to to of row. A cross of the same direction that reached into it
// from the left now ends before it.
function withCross(grid, row, from, to, dir) {
  const at = col => row * grid.cols + col;
  const values = [];
  if (from > 0 && digitOf(grid.stitches[at(from - 1)]) === dir) values.push([at(from - 1), crossEnd(dir)]);
  for (let col = from; col < to; col++) values.push([at(col), dir]);
  values.push([at(to), crossEnd(dir)]);
  return { ...grid, stitches: setCells(grid.stitches, values) };
}

// The grid with value painted on the cells [[row, col]…] of layer, 'stitches' or 'colors'.
function paintCells(grid, layer, cells, value) {
  return { ...grid, [layer]: setCells(grid[layer], cells.map(([row, col]) => [row * grid.cols + col, value])) };
}

// The cells cut or extended from the bottom right to rows × cols, as the app resizes them.
function resizeCells(cells, oldRows, oldCols, rows, cols) {
  let out = '';
  for (let r = 0; r < rows; r++) {
    const from = r + oldRows - rows;
    out += from < 0 ? '0'.repeat(cols) : cells.substring(from * oldCols, (from + 1) * oldCols).slice(-cols).padStart(cols, '0');
  }
  return out;
}

function resizeGrid(grid, rows, cols) {
  return {
    ...grid, rows, cols,
    stitches: resizeCells(grid.stitches, grid.rows, grid.cols, rows, cols),
    colors: resizeCells(grid.colors, grid.rows, grid.cols, rows, cols)
  };
}

// How many cells have a stitch other than knit or a color.
function paintedCount(grid) {
  let count = 0;
  for (let i = 0; i < grid.stitches.length; i++) if (grid.stitches[i] !== '0' || grid.colors[i] !== '0') count++;
  return count;
}

// The grid without the added colors no cell has, the others renumbered in order.
function withoutUnusedColors(grid) {
  const first = GRID_CONST.FIRST_CUSTOM_COLOR;
  const names = grid.colorNames || [];
  const used = names.map((_, i) => i).filter(i => grid.colors.toUpperCase().includes(charOf(first + i)));
  const colors = grid.colors.split('').map(ch => {
    const custom = digitOf(ch) - first;
    if (custom < 0) return ch;
    const index = used.indexOf(custom);
    return index < 0 ? '0' : charOf(first + index);
  }).join('');
  const out = { ...grid, colors, colorNames: used.map(i => names[i]) };
  if (grid.customColors) out.customColors = used.map(i => grid.customColors[i]);
  return out;
}

// The undo history of one grid: the grids it went through, and where in them it is.
class GridHistory {
  constructor(grid) { this.reset(grid); }
  get current() { return this.states[this.index]; }
  get canUndo() { return this.index > 0; }
  get canRedo() { return this.index < this.states.length - 1; }
  push(grid) {
    this.states.length = this.index + 1;
    this.states.push(grid);
    this.index++;
  }
  undo() { if (this.canUndo) this.index--; return this.current; }
  redo() { if (this.canRedo) this.index++; return this.current; }
  reset(grid) { this.states = [grid]; this.index = 0; }
}
