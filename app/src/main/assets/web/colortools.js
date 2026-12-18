'use strict';
// The drawing tools of the Colors layer of a grid in the browser (see docs/superpowers/specs/
// 2026-12-18-browser-color-tools-design.md). They only change a grid's colors, never its stitches or guide lines.
// grid.js hands the pointer to the active mode while the Colors layer is painted.
//
// Apart from the texts at the end nothing here uses the page, and nothing changes the grid it is given; grid-test.html
// tests it. It needs grid.js.

// The cells of the straight line from a to b ([row, col] each), both included, with no gaps.
function lineCells(a, b) {
  const out = [a], steps = Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1]));
  for (let i = 1; i <= steps; i++) {
    out.push([Math.round(a[0] + (b[0] - a[0]) * i / steps), Math.round(a[1] + (b[1] - a[1]) * i / steps)]);
  }
  return out;
}

// The color of a cell of the grid.
const colorAt = (grid, [row, col]) => digitOf(grid.colors[row * grid.cols + col]);

const cellInside = (grid, cell) => !!cell && cell[0] >= 0 && cell[1] >= 0 && cell[0] < grid.rows && cell[1] < grid.cols;

/*
 * The modes of the Colors layer. A mode starts on a press with start(tools, e, cell), which returns the state of the
 * stroke, or null when the press starts none; move(state, cell) follows the pointer and says whether it changed
 * anything; result(grid, state) is what the stroke so far makes of the grid it started on. The editor keeps the pointer,
 * the preview and the undo history: a stroke is one undo step.
 *
 * tools is what the editor lends the mode: ui (kept for the grid: lastCell, the cell where the last Paint click started),
 * grid() the grid now, value() the color to paint with, and pick(value) to make a color the one to paint with.
 */
const COLOR_MODES = {
  // Click and drag paint the cells passed; the right button paints No color. Alt+click picks the cell's color.
  // Shift+click paints a straight line from where the last click started.
  paint: {
    start(tools, e, cell) {
      const grid = tools.grid();
      if (e.altKey) { tools.pick(colorAt(grid, cell)); return null; }
      const from = e.shiftKey && cellInside(grid, tools.ui.lastCell) ? tools.ui.lastCell : cell;
      tools.ui.lastCell = cell;
      return { value: e.button === 2 ? 0 : tools.value(), cells: lineCells(from, cell), last: cell };
    },
    move(state, cell) {
      if (cell[0] === state.last[0] && cell[1] === state.last[1]) return false;
      state.cells.push(...lineCells(state.last, cell).slice(1));
      state.last = cell;
      return true;
    },
    result: (grid, state) => paintCells(grid, 'colors', state.cells, state.value)
  }
};

const TC = document.documentElement.lang === 'de' ? {
  hint: 'Rechtsklick löscht, Alt+Klick übernimmt eine Farbe, Umschalt+Klick zeichnet eine Linie.'
} : {
  hint: 'Right-click erases, Alt+click picks a color, Shift+click draws a line.'
};
