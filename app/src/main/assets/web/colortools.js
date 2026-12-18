'use strict';
// The drawing tools of the Colors layer of a grid in the browser (see docs/superpowers/specs/
// 2026-12-18-browser-color-tools-design.md). They only change a grid's colors, never its stitches or guide lines.
// grid.js hands the pointer to the active mode while the Colors layer is painted.
//
// Apart from the last part (the texts and the mirror lines' drawing) nothing here uses the page, and nothing changes the
// grid it is given; grid-test.html tests it. It needs grid.js.

// The cells of the straight line from a to b ([row, col] each), both included, with no gaps.
function lineCells(a, b) {
  const out = [a], steps = Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1]));
  for (let i = 1; i <= steps; i++) {
    out.push([Math.round(a[0] + (b[0] - a[0]) * i / steps), Math.round(a[1] + (b[1] - a[1]) * i / steps)]);
  }
  return out;
}

// The cells of the box with the corners a and b, both included, row by row.
function boxCells(a, b) {
  const out = [];
  for (let row = Math.min(a[0], b[0]); row <= Math.max(a[0], b[0]); row++) {
    for (let col = Math.min(a[1], b[1]); col <= Math.max(a[1], b[1]); col++) out.push([row, col]);
  }
  return out;
}

// The cells of the color of cell that are connected to it through their sides, cell included. Diagonal neighbors are
// not connected, so a fill stays inside a motif's diagonal outline.
function fillCells(grid, cell) {
  const color = grid.colors[cell[0] * grid.cols + cell[1]];
  const seen = new Uint8Array(grid.rows * grid.cols), out = [], todo = [cell];
  seen[cell[0] * grid.cols + cell[1]] = 1;
  while (todo.length) {
    const [row, col] = todo.pop();
    out.push([row, col]);
    for (const [r, c] of [[row - 1, col], [row + 1, col], [row, col - 1], [row, col + 1]]) {
      const i = r * grid.cols + c;
      if (r < 0 || c < 0 || r >= grid.rows || c >= grid.cols || seen[i] || grid.colors[i] !== color) continue;
      seen[i] = 1;
      todo.push([r, c]);
    }
  }
  return out;
}

/*
 * Mirror lines: mirror is { v, h }, the place of the vertical line (mirroring left and right) and of the horizontal one
 * (top and bottom), or null for a line that is off. A place is counted in half cells from the left or top edge, so an
 * even place is a cell edge and an odd one the middle of a cell: 2 is the edge after the first cell, 3 the middle of the
 * second. Mirrored, cell i goes to place - 1 - i.
 */

// The cells with their mirror images, without the images outside a grid of rows × cols.
function mirroredCells(cells, mirror, rows, cols) {
  if (!mirror || (mirror.v == null && mirror.h == null)) return cells;
  // Each cell once, also one on a line through its middle, which is its own image.
  const out = [], seen = new Set();
  for (const [row, col] of cells) {
    const rowsTo = mirror.h == null ? [row] : [row, mirror.h - 1 - row];
    const colsTo = mirror.v == null ? [col] : [col, mirror.v - 1 - col];
    for (const r of rowsTo) for (const c of colsTo) {
      if (r < 0 || c < 0 || r >= rows || c >= cols || seen.has(r * cols + c)) continue;
      seen.add(r * cols + c);
      out.push([r, c]);
    }
  }
  return out;
}

// The place of a mirror line nearest to at, in cells from the edge, on a side of count cells: never on the outer edges,
// where it would mirror everything out of the grid.
const mirrorPlace = (at, count) => Math.max(1, Math.min(2 * count - 1, Math.round(at * 2)));

// The grid with value painted on the cells and their mirror images.
const paintMirrored = (grid, cells, value, mirror) =>
  paintCells(grid, 'colors', mirroredCells(cells, mirror, grid.rows, grid.cols), value);

// The color of a cell of the grid.
const colorAt = (grid, [row, col]) => digitOf(grid.colors[row * grid.cols + col]);

const cellInside = (grid, cell) => !!cell && cell[0] >= 0 && cell[1] >= 0 && cell[0] < grid.rows && cell[1] < grid.cols;

/*
 * The modes of the Colors layer. A mode starts on a press with start(tools, e, cell), which returns the state of the
 * stroke, or null when the press starts none; move(state, cell) follows the pointer and says whether it changed
 * anything; result(grid, state, mirror) is what the stroke so far makes of the grid it started on, mirrored as the mirror
 * lines are now. The editor keeps the pointer, the preview and the undo history: a stroke is one undo step.
 *
 * tools is what the editor lends the mode: ui (kept for the grid: lastCell, the cell where the last Paint click started),
 * grid() the grid now, value() the color to paint with, and pick(value) to make a color the one to paint with.
 *
 * In every mode the right button paints No color, and Alt+click picks the cell's color instead of painting.
 */

// Whether the press picks a color (Alt+click), which it then does.
function picksColor(tools, e, cell) {
  if (e.altKey) tools.pick(colorAt(tools.grid(), cell));
  return e.altKey;
}

const pressValue = (tools, e) => e.button === 2 ? 0 : tools.value();

// A mode whose stroke goes from the cell pressed to the cell the pointer is on.
const endMove = (state, cell) => {
  if (cell[0] === state.last[0] && cell[1] === state.last[1]) return false;
  state.last = cell;
  return true;
};

const COLOR_MODES = {
  // Click and drag paint the cells passed. Shift+click paints a straight line from where the last click started.
  paint: {
    start(tools, e, cell) {
      if (picksColor(tools, e, cell)) return null;
      const from = e.shiftKey && cellInside(tools.grid(), tools.ui.lastCell) ? tools.ui.lastCell : cell;
      tools.ui.lastCell = cell;
      return { value: pressValue(tools, e), cells: lineCells(from, cell), last: cell };
    },
    move(state, cell) {
      if (cell[0] === state.last[0] && cell[1] === state.last[1]) return false;
      state.cells.push(...lineCells(state.last, cell).slice(1));
      state.last = cell;
      return true;
    },
    result: (grid, state, mirror) => paintMirrored(grid, state.cells, state.value, mirror)
  },
  // A drag fills the box from the cell pressed to the cell the pointer is on.
  rectangle: {
    start(tools, e, cell) {
      if (picksColor(tools, e, cell)) return null;
      return { value: pressValue(tools, e), first: cell, last: cell };
    },
    move: endMove,
    result: (grid, state, mirror) => paintMirrored(grid, boxCells(state.first, state.last), state.value, mirror)
  },
  // A click fills the area of the cell's color around it (fillCells).
  fill: {
    start(tools, e, cell) {
      if (picksColor(tools, e, cell)) return null;
      return { value: pressValue(tools, e), cells: fillCells(tools.grid(), cell) };
    },
    move: () => false,
    // With mirror lines the area filled is mirrored, not the click: a fill from the mirrored cell would flood a half
    // that is not drawn yet.
    result: (grid, state, mirror) => paintMirrored(grid, state.cells, state.value, mirror)
  }
};

// The modes in the toolbar's order, each with the key that switches to it while the grid has the focus.
const COLOR_MODE_KEYS = [['paint', 'p'], ['rectangle', 'r'], ['fill', 'f']];

const TC = document.documentElement.lang === 'de' ? {
  mode: 'Werkzeug', modes: { paint: 'Malen', rectangle: 'Rechteck', fill: 'Füllen' },
  hint: 'Rechtsklick löscht, Alt+Klick übernimmt eine Farbe, Umschalt+Klick zeichnet beim Malen eine Linie.',
  mirror: 'Spiegeln', mirrorV: 'Spiegeln ⟷', mirrorH: 'Spiegeln ↕',
  mirrorVHint: 'Links und rechts spiegeln. Die Linie an ihrem Griff unter dem Raster verschieben.',
  mirrorHHint: 'Oben und unten spiegeln. Die Linie an ihrem Griff links vom Raster verschieben.',
  handle: 'Ziehen, um die Spiegelachse zu verschieben'
} : {
  mode: 'Tool', modes: { paint: 'Paint', rectangle: 'Rectangle', fill: 'Fill' },
  hint: 'Right-click erases, Alt+click picks a color, Shift+click draws a line when painting.',
  mirror: 'Mirror', mirrorV: 'Mirror ⟷', mirrorH: 'Mirror ↕',
  mirrorVHint: 'Mirror left and right. Drag the line by its handle below the grid.',
  mirrorHHint: 'Mirror top and bottom. Drag the line by its handle left of the grid.',
  handle: 'Drag to move the mirror line'
};

// Blue and dashed, to tell them from the red guide lines.
const MIRROR_COLOR = '#2B6CB0';

// Draws the mirror lines over the cells of svg, a grid of rows × cols from patternGrid, in place of the ones it had. A line
// lets the pointer through to the cells under it; it is dragged by its handle, an element with data-mirror 'v' or 'h',
// below the grid for the vertical line and left of it for the horizontal one, where no cells are.
function drawMirrorLines(svg, rows, cols, mirror) {
  const old = svg.querySelector('.gmirror');
  if (old) old.remove();
  if (!mirror || (mirror.v == null && mirror.h == null)) return;
  const C = Number(svg.dataset.cell), gutter = Number(svg.dataset.gutter);
  const g = svgEl('g', { class: 'gmirror' });
  const line = (x1, y1, x2, y2) => g.append(svgEl('line', {
    x1, y1, x2, y2, stroke: MIRROR_COLOR, 'stroke-width': 3, 'stroke-dasharray': '8 5', 'pointer-events': 'none'
  }));
  const handle = (axis, x, y, width, height, cursor) => {
    const h = svgEl('rect', { x, y, width, height, rx: 4, fill: MIRROR_COLOR, 'data-mirror': axis, style: 'cursor: ' + cursor });
    const title = svgEl('title');
    title.textContent = TC.handle;
    h.append(title);
    g.append(h);
  };
  if (mirror.v != null) {
    const x = gutter + mirror.v / 2 * C;
    line(x, 0, x, rows * C);
    handle('v', x - 8, rows * C + 1, 16, 16, 'ew-resize');
  }
  if (mirror.h != null) {
    const y = mirror.h / 2 * C;
    line(gutter, y, gutter + cols * C, y);
    handle('h', 1, y - 8, Math.max(8, gutter - 2), 16, 'ns-resize');
  }
  svg.append(g);
}
