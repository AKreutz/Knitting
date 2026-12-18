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
 * Selecting, copying and moving. A box is { top, left, rows, cols }, cells of a grid; a block is { rows, cols, colors },
 * the colors of a box cut from a grid, one digit per cell row by row, numbered as in that grid.
 */

// The box with the corner cells a and b.
const boxOf = (a, b) => ({
  top: Math.min(a[0], b[0]), left: Math.min(a[1], b[1]), rows: Math.abs(a[0] - b[0]) + 1, cols: Math.abs(a[1] - b[1]) + 1
});

const boxHas = (box, [row, col]) => row >= box.top && col >= box.left && row < box.top + box.rows && col < box.left + box.cols;

// The part of the box inside a grid of rows × cols, or null when none is.
function clipBox(box, rows, cols) {
  const top = Math.max(0, box.top), left = Math.max(0, box.left);
  const bottom = Math.min(rows, box.top + box.rows), right = Math.min(cols, box.left + box.cols);
  return bottom > top && right > left ? { top, left, rows: bottom - top, cols: right - left } : null;
}

const boxCorners = box => [[box.top, box.left], [box.top + box.rows - 1, box.left + box.cols - 1]];

// The colors of the grid's box as a block.
function cutBlock(grid, box) {
  let colors = '';
  for (let r = 0; r < box.rows; r++) {
    const from = (box.top + r) * grid.cols + box.left;
    colors += grid.colors.substring(from, from + box.cols);
  }
  return { rows: box.rows, cols: box.cols, colors };
}

// The grid with the box's cells No color.
const clearBox = (grid, box) => paintCells(grid, 'colors', boxCells(...boxCorners(box)), 0);

// The block flipped 'leftRight' or 'topBottom'.
function flipBlock(block, how) {
  let colors = '';
  for (let r = 0; r < block.rows; r++) for (let c = 0; c < block.cols; c++) {
    const from = how === 'leftRight' ? r * block.cols + block.cols - 1 - c : (block.rows - 1 - r) * block.cols + c;
    colors += block.colors[from];
  }
  return { rows: block.rows, cols: block.cols, colors };
}

// The block turned a quarter clockwise: its left column becomes its top row.
function rotateBlock(block) {
  let colors = '';
  for (let r = 0; r < block.cols; r++) for (let c = 0; c < block.rows; c++) colors += block.colors[(block.rows - 1 - c) * block.cols + r];
  return { rows: block.cols, cols: block.rows, colors };
}

// The grid with the block's top left cell at top, left, cut at the grid's edges and painted mirrored as the mirror lines
// are. Its No color cells paint No color when opaque and are left out otherwise. Where a mirror image falls on a cell of
// the block itself, the block's own cell wins.
function placeBlock(grid, block, top, left, opaque, mirror) {
  const own = new Map(), images = new Map();
  for (let r = 0; r < block.rows; r++) for (let c = 0; c < block.cols; c++) {
    const value = digitOf(block.colors[r * block.cols + c]);
    const cell = [top + r, left + c];
    // A cell past the edge is cut off, mirror images included.
    if ((!opaque && value === 0) || !cellInside(grid, cell)) continue;
    for (const [row, col] of mirroredCells([cell], mirror, grid.rows, grid.cols)) {
      (row === cell[0] && col === cell[1] ? own : images).set(row * grid.cols + col, value);
    }
  }
  for (const [i, value] of own) images.set(i, value);
  return { ...grid, colors: setCells(grid.colors, [...images]) };
}

// The block's colors numbered for the grid, with the grid's added colors and those of the block it lacks: names and
// shades are the added colors the block's numbers refer to. A color the grid has under the same name, case ignored, is
// that one. Null when the grid would get more than MAX_CUSTOM_COLORS. Returns { colors, names, shades }.
function mergeColors(grid, block, names, shades) {
  const gridNames = (grid.colorNames || []).slice(), gridShades = (grid.customColors || []).slice(), to = new Map();
  const used = [...new Set(block.colors)].map(digitOf).sort((a, b) => a - b);
  for (const v of used) {
    if (v < GRID_CONST.FIRST_CUSTOM_COLOR) { to.set(v, v); continue; }
    const name = names[v - GRID_CONST.FIRST_CUSTOM_COLOR];
    let i = gridNames.findIndex(n => n.toLowerCase() === name.toLowerCase());
    if (i < 0) {
      if (gridNames.length >= GRID_CONST.MAX_CUSTOM_COLORS) return null;
      gridNames.push(name);
      gridShades.push(shades[v - GRID_CONST.FIRST_CUSTOM_COLOR]);
      i = gridNames.length - 1;
    }
    to.set(v, GRID_CONST.FIRST_CUSTOM_COLOR + i);
  }
  const colors = block.colors.split('').map(ch => charOf(to.get(digitOf(ch)))).join('');
  return { colors, names: gridNames, shades: gridShades };
}

// The selection's block transformed by fn and put back opaque, its top left cell staying where it was: the cells it no
// longer covers are No color, and cells past the grid's edges are dropped. Returns the grid and the box it covers now.
function transformSelection(grid, box, fn) {
  const block = fn(cutBlock(grid, box));
  return {
    grid: placeBlock(clearBox(grid, box), block, box.top, box.left, true, null),
    box: clipBox({ top: box.top, left: box.left, rows: block.rows, cols: block.cols }, grid.rows, grid.cols)
  };
}

// The grid with every cell of color from changed to color to, in the box, or in the whole grid when box is null. Not
// mirrored: it reaches every such cell anyway.
function replaceColor(grid, from, to, box) {
  if (from === to) return grid;
  const cells = box ? boxCells(...boxCorners(box)) : boxCells([0, 0], [grid.rows - 1, grid.cols - 1]);
  return paintCells(grid, 'colors', cells.filter(cell => colorAt(grid, cell) === from), to);
}

// What copying the grid's box keeps: the block, with the names and shades of the grid's added colors.
const clipOf = (grid, box) =>
  ({ block: cutBlock(grid, box), names: (grid.colorNames || []).slice(), shades: (grid.customColors || []).slice() });

// What was copied last, in any grid of the page: clipOf, or null.
let colorClipboard = null;

/*
 * The modes of the Colors layer. A mode starts on a press with start(tools, e, cell), which returns the state of the
 * stroke, or null when the press starts none; move(state, cell) follows the pointer and says whether it changed
 * anything; result(grid, state, mirror) is what the stroke so far makes of the grid it started on, mirrored as the mirror
 * lines are now. The editor keeps the pointer, the preview and the undo history: a stroke is one undo step. A mode may
 * also have overlay(state), the box to outline while the stroke goes on, and end(tools, state), called when it is kept.
 *
 * tools is what the editor lends the mode: ui, kept for the grid (lastCell, the cell where the last Paint click started;
 * selection, the box selected or null; floating, a paste not placed yet or null: { block, names, shades, at }, with at
 * the cell under the pointer), grid() the grid now, value() the color to paint with, pick(value) to make a color the one
 * to paint with, and say(text) to show a message.
 *
 * Alt+click picks the cell's color instead of painting, in every mode. The right button paints No color, except in
 * Select, where it does nothing.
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
  },
  // A click places a floating paste, its top left cell on the cell clicked. Otherwise a drag in the selection moves it,
  // and any other drag selects a box; a click outside the selection drops it.
  select: {
    start(tools, e, cell) {
      if (picksColor(tools, e, cell) || e.button !== 0) return null;
      const ui = tools.ui, f = ui.floating;
      if (f) {
        const merged = mergeColors(tools.grid(), f.block, f.names, f.shades);
        if (!merged) { tools.say(TC.tooManyColors); return null; }
        return { kind: 'place', merged, box: { top: cell[0], left: cell[1], rows: f.block.rows, cols: f.block.cols } };
      }
      if (ui.selection && boxHas(ui.selection, cell)) {
        return { kind: 'move', box: ui.selection, block: cutBlock(tools.grid(), ui.selection), first: cell, last: cell };
      }
      return { kind: 'select', first: cell, last: cell };
    },
    move: (state, cell) => state.kind !== 'place' && endMove(state, cell),
    // A move is not mirrored: it takes the cells that are there.
    result(grid, state, mirror) {
      if (state.kind === 'select') return grid;
      if (state.kind === 'move') {
        const to = movedBox(state);
        return placeBlock(clearBox(grid, state.box), state.block, to.top, to.left, false, null);
      }
      const m = state.merged, b = state.box;
      return placeBlock({ ...grid, colorNames: m.names, customColors: m.shades },
        { rows: b.rows, cols: b.cols, colors: m.colors }, b.top, b.left, false, mirror);
    },
    overlay: state => state.kind === 'select' ? boxOf(state.first, state.last) : state.kind === 'move' ? movedBox(state) : null,
    end(tools, state) {
      const ui = tools.ui, g = tools.grid();
      if (state.kind === 'select') {
        const click = state.first[0] === state.last[0] && state.first[1] === state.last[1];
        ui.selection = click ? null : boxOf(state.first, state.last);
      } else if (state.kind === 'move') {
        ui.selection = clipBox(movedBox(state), g.rows, g.cols);
      } else {
        ui.floating = null;
        ui.selection = clipBox(state.box, g.rows, g.cols);
      }
    }
  }
};

// Where a moved selection is now.
const movedBox = state =>
  ({ ...state.box, top: state.box.top + state.last[0] - state.first[0], left: state.box.left + state.last[1] - state.first[1] });

// The modes in the toolbar's order, each with the key that switches to it while the grid has the focus.
const COLOR_MODE_KEYS = [['paint', 'p'], ['rectangle', 'r'], ['fill', 'f'], ['select', 's']];

const TC = document.documentElement.lang === 'de' ? {
  mode: 'Werkzeug', modes: { paint: 'Malen', rectangle: 'Rechteck', fill: 'Füllen', select: 'Auswählen' },
  selectHint: 'Ziehen wählt aus, die Auswahl ziehen verschiebt sie. Strg+C, Strg+X, Strg+V, Entf; Esc hebt sie auf.',
  flipLeftRight: 'Kippen ⟷', flipTopBottom: 'Kippen ↕', rotate: 'Drehen 90°',
  replace: 'Alle ersetzen…', replaceFrom: 'Farbe', replaceTo: 'ersetzen durch', replaceGo: 'Ersetzen', cancel: 'Abbrechen',
  replaceWhere: box => box ? 'in der Auswahl' : 'im ganzen Raster',
  tooManyColors: 'Mit dem Einfügen wären es mehr als ' + GRID_CONST.MAX_CUSTOM_COLORS + ' hinzugefügte Farben.',
  hint: 'Rechtsklick löscht, Alt+Klick übernimmt eine Farbe, Umschalt+Klick zeichnet beim Malen eine Linie.',
  mirror: 'Spiegeln', mirrorV: 'Spiegeln ⟷', mirrorH: 'Spiegeln ↕',
  mirrorVHint: 'Links und rechts spiegeln. Die Linie an ihrem Griff unter dem Raster verschieben.',
  mirrorHHint: 'Oben und unten spiegeln. Die Linie an ihrem Griff rechts vom Raster verschieben.',
  handle: 'Ziehen, um die Spiegelachse zu verschieben'
} : {
  mode: 'Tool', modes: { paint: 'Paint', rectangle: 'Rectangle', fill: 'Fill', select: 'Select' },
  selectHint: 'Drag to select, drag the selection to move it. Ctrl+C, Ctrl+X, Ctrl+V, Delete; Esc drops it.',
  flipLeftRight: 'Flip ⟷', flipTopBottom: 'Flip ↕', rotate: 'Rotate 90°',
  replace: 'Replace all…', replaceFrom: 'Color', replaceTo: 'replace with', replaceGo: 'Replace', cancel: 'Cancel',
  replaceWhere: box => box ? 'in the selection' : 'in the whole grid',
  tooManyColors: 'Pasting would make more than ' + GRID_CONST.MAX_CUSTOM_COLORS + ' added colors.',
  hint: 'Right-click erases, Alt+click picks a color, Shift+click draws a line when painting.',
  mirror: 'Mirror', mirrorV: 'Mirror ⟷', mirrorH: 'Mirror ↕',
  mirrorVHint: 'Mirror left and right. Drag the line by its handle below the grid.',
  mirrorHHint: 'Mirror top and bottom. Drag the line by its handle right of the grid.',
  handle: 'Drag to move the mirror line'
};

// Blue and dashed, to tell them from the red guide lines.
const MIRROR_COLOR = '#2B6CB0';

// How wide the strips are that the editor adds below a grid's column numbers and right of its cells for the handles.
const MIRROR_STRIP = 20;

// Draws the mirror lines over the cells of svg, a grid of rows × cols from patternGrid, in place of the ones it had. A line
// lets the pointer through to the cells under it; it is dragged by its handle, an element with data-mirror 'v' or 'h', in
// the strip the editor added below the column numbers for the vertical line and right of the cells for the horizontal one
// (svg.dataset.stripY and stripX, where they start), so no handle covers a cell or a number.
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
    handle('v', x - 8, Number(svg.dataset.stripY) + 2, 16, MIRROR_STRIP - 4, 'ew-resize');
  }
  if (mirror.h != null) {
    const y = mirror.h / 2 * C;
    line(gutter, y, gutter + cols * C, y);
    handle('h', Number(svg.dataset.stripX) + 2, y - 8, MIRROR_STRIP - 4, 16, 'ns-resize');
  }
  svg.append(g);
}

// Draws over the cells of svg, a grid of rows × cols from patternGrid, the selection's outline (box, or null) and a
// floating paste (floating, or null: { block, shades, at }, shown with its top left cell at at, cut at the grid's edges),
// in place of what it showed before.
function drawSelection(svg, rows, cols, box, floating) {
  const old = svg.querySelector('.gselect');
  if (old) old.remove();
  if (!box && !floating) return;
  const C = Number(svg.dataset.cell), gutter = Number(svg.dataset.gutter);
  const g = svgEl('g', { class: 'gselect', 'pointer-events': 'none' });
  const outline = (b, dash) => {
    const at = { x: gutter + b.left * C, y: b.top * C, width: b.cols * C, height: b.rows * C, fill: 'none' };
    g.append(svgEl('rect', Object.assign({}, at, { stroke: '#FFFFFF', 'stroke-width': 4 })));
    g.append(svgEl('rect', Object.assign({}, at, { stroke: '#3D2E22', 'stroke-width': 2, 'stroke-dasharray': dash })));
  };
  if (floating) {
    const f = floating, shades = PALETTE.concat(f.shades || []), preview = svgEl('g', { class: 'gfloat', opacity: .75 });
    for (let r = 0; r < f.block.rows; r++) for (let c = 0; c < f.block.cols; c++) {
      const shade = shades[digitOf(f.block.colors[r * f.block.cols + c])];
      if (shade && cellInside({ rows, cols }, [f.at[0] + r, f.at[1] + c])) preview.append(svgEl('rect', { x: gutter + (f.at[1] + c) * C, y: (f.at[0] + r) * C, width: C, height: C, fill: shade }));
    }
    g.append(preview);
    const shown = clipBox({ top: f.at[0], left: f.at[1], rows: f.block.rows, cols: f.block.cols }, rows, cols);
    if (shown) outline(shown, '3 3');
  }
  if (box) outline(box, '6 4');
  svg.append(g);
}
