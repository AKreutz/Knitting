'use strict';
// Pattern grids in the browser, painted the way the app paints them.
//
// A grid is { rows, cols, stitches, colors, colorIds }, with one base-36 digit per cell, row by row from the top, as the
// phone stores it. Stitches go from knit (0) to special (12), then the ends of a cross left (13) and right (14). Colors
// are none (0) and then those of colorIds, the ids of colors of the project, from 1 on. Its guides are straight
// lines over the cells, each [row, col, row, col] of the two cell corners it joins, counted from the top left (row 0 is the
// top edge, row rows the bottom one), with the corner that comes first in reading order first.
//
// The functions in this first part use no page and never change the grid they are given; grid-test.html tests them.

const GRID_CONST = {
  CROSS_LEFT: 2, CROSS_RIGHT: 3, CROSS_LEFT_END: 13, CROSS_RIGHT_END: 14, MAX_STITCH: 14,
  MAX_COLORS: 35
};

// The largest grid file the phone reads, as MAX_IMPORT_BODY on the phone.
const GRID_MAX_IMPORT = 65536;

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

// The guide line between two corners, whichever way it was drawn.
function guideBetween(r1, c1, r2, c2) {
  return r1 < r2 || (r1 === r2 && c1 <= c2) ? [r1, c1, r2, c2] : [r2, c2, r1, c1];
}

const sameGuide = (a, b) => a[0] === b[0] && a[1] === b[1] && a[2] === b[2] && a[3] === b[3];

// Whether a line joins two different corners of a grid of rows × cols.
const guideFits = ([r1, c1, r2, c2], rows, cols) =>
  r1 >= 0 && r2 >= 0 && c1 >= 0 && c2 >= 0 && r1 <= rows && r2 <= rows && c1 <= cols && c2 <= cols && (r1 !== r2 || c1 !== c2);

// The guide lines moved with the cells of a grid resized from the bottom right, without those that no longer fit.
function resizeGuides(guides, oldRows, oldCols, rows, cols) {
  const dr = rows - oldRows, dc = cols - oldCols;
  return (guides || []).map(([r1, c1, r2, c2]) => [r1 + dr, c1 + dc, r2 + dr, c2 + dc]).filter(l => guideFits(l, rows, cols));
}

// The grid with the line from corner a to corner b ([row, col] each), unless it is no line or already there.
function withGuide(grid, a, b) {
  const line = guideBetween(a[0], a[1], b[0], b[1]), guides = grid.guides || [];
  if (!guideFits(line, grid.rows, grid.cols) || guides.some(g => sameGuide(g, line))) return grid;
  return { ...grid, guides: guides.concat([line]) };
}

// The guide line closest to the point [row, col], in cells from the top left corner, at most reach cells away, or null.
function guideNear(guides, point, reach) {
  let best = null, bestDistance = reach;
  for (const line of guides || []) {
    const [r1, c1, r2, c2] = line, dr = r2 - r1, dc = c2 - c1;
    const t = Math.max(0, Math.min(1, ((point[0] - r1) * dr + (point[1] - c1) * dc) / (dr * dr + dc * dc)));
    const distance = Math.hypot(point[0] - (r1 + t * dr), point[1] - (c1 + t * dc));
    if (distance <= bestDistance) { best = line; bestDistance = distance; }
  }
  return best;
}

function resizeGrid(grid, rows, cols) {
  return {
    ...grid, rows, cols,
    stitches: resizeCells(grid.stitches, grid.rows, grid.cols, rows, cols),
    colors: resizeCells(grid.colors, grid.rows, grid.cols, rows, cols),
    guides: resizeGuides(grid.guides, grid.rows, grid.cols, rows, cols)
  };
}

// How many cells have a stitch other than knit or a color.
function paintedCount(grid) {
  let count = 0;
  for (let i = 0; i < grid.stitches.length; i++) if (grid.stitches[i] !== '0' || grid.colors[i] !== '0') count++;
  return count;
}

// How many painted cells and guide lines the grid has: what replacing or cropping it could lose.
const contentCount = grid => paintedCount(grid) + (grid.guides || []).length;

// The grid a save sends for a step whose grid was changed in the page, fitted to rows x cols (when they are a size), or
// null when it is the same as the loaded one, so the stored grid is kept. Without a loaded grid an empty one is the same.
function gridToSend(grid, loaded, rows, cols) {
  const fit = g => rows >= 1 && cols >= 1 ? resizeGrid(g, rows, cols) : g;
  const g = fit(grid);
  if (!loaded) return contentCount(g) === 0 ? null : g;
  return sameCells(g, fit(loaded)) ? null : g;
}

// The color id of each cell, 0 for none: the digits alone depend on the order of colorIds.
const cellColors = grid => [...grid.colors].map(ch => (grid.colorIds || [])[digitOf(ch) - 1] || 0).join();

// Whether two grids have the same cells and guide lines.
const sameCells = (a, b) => a.stitches === b.stitches && cellColors(a) === cellColors(b) &&
  JSON.stringify(a.guides || []) === JSON.stringify(b.guides || []);

// The digit the grid's cells have for the color id: 0 for no color (0), and for one the grid does not have.
const colorDigit = (grid, id) => (grid.colorIds || []).indexOf(id) + 1;

// The grid with each color replaced by what change gives for its id; cells of one it gives nothing for get no color.
function mapGridColors(grid, change) {
  const changed = (grid.colorIds || []).map(change), colorIds = [...new Set(changed.filter(id => id))];
  const colors = [...grid.colors].map(ch => charOf(colorIds.indexOf(changed[digitOf(ch) - 1]) + 1)).join('');
  return { ...grid, colors, colorIds };
}

// The ids of the colors the grid's cells have.
const usedColors = grid => (grid.colorIds || []).filter((id, i) => grid.colors.includes(charOf(i + 1)));

// The grid without the colors no cell has.
function withoutUnusedColors(grid) {
  const used = usedColors(grid);
  return mapGridColors(grid, id => used.includes(id) ? id : null);
}

// The grid with the colors ids to paint with. When they are too many, colors no cell has go first, and null is returned
// if that does not do.
function withColorIds(grid, ids) {
  const missing = g => ids.filter(id => !(g.colorIds || []).includes(id));
  const fits = g => (g.colorIds || []).length + missing(g).length <= GRID_CONST.MAX_COLORS;
  const g = fits(grid) ? grid : withoutUnusedColors(grid);
  return fits(g) ? { ...g, colorIds: (g.colorIds || []).concat(missing(g)) } : null;
}

// As withColorIds, with as many of the colors as fit.
function withPalette(grid, ids) {
  for (const id of ids) grid = withColorIds(grid, [id]) || grid;
  return grid;
}

// A project color where it is picked, such as "Background · Navy": with its role in the instructions, if it has one.
const colorLabel = c => [c.role, c.name].map(text => (text || '').trim()).filter(Boolean).join(' · ');

// The grid read from a file, whose color digits are the file's numbers, with the project color ids[n] for number n; none
// for one that is missing or 0.
const withFileColors = (read, ids) => withoutUnusedColors(mapGridColors({ ...read, colorIds: [1, 2, 3] }, n => ids[n] || null));

// A list loaded at most once: load() resolves to the list, or to null when it could not be had (the PIN was asked
// for), which is not kept, so the next call tries again, as after a failure. Until then the list is empty.
function loadOnce(load) {
  let kept = null;
  return () => {
    if (!kept) {
      kept = load().then(list => {
        if (!list) kept = null;
        return list || [];
      }, () => { kept = null; return []; });
    }
    return kept;
  };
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

// ---- The editor ----
// Everything below uses the page: el, svgEl, patternGrid and stitchIcon from index.html.

const TG = document.documentElement.lang === 'de' ? {
  edit: 'Bearbeiten', done: 'Fertig', layer: 'Ebene', stitches: 'Maschen', colors: 'Farben', guides: 'Hilfslinien',
  guideHint: 'Von Ecke zu Ecke ziehen, um eine Linie zu zeichnen. Auf eine Linie klicken, um sie zu entfernen.',
  undo: 'Rückgängig', redo: 'Wiederholen', noColor: 'Keine Farbe', color: n => 'Farbe ' + n,
  colorsEmpty: 'Füge dem Projekt Farben hinzu, deren Farbton die App kennt, um damit zu malen.',
  fileColors: 'Welche Farben des Projekts sind die Farben in der Datei?',
  fileColorsNone: 'Das Projekt hat noch keine Farben zum Malen, deshalb wird das Raster ohne Farben importiert.',
  importGo: 'Importieren', cancel: 'Abbrechen',
  copyFrom: 'Raster kopieren von…', importFile: 'Aus Datei importieren…', importFailed: 'Das ist keine gültige Rasterdatei',
  replace: 'Raster ersetzen? Die ausgefüllten Felder und Hilfslinien werden überschrieben.',
  stitchNames: ['Rechts', 'Links', 'Nach links kreuzen', 'Nach rechts kreuzen', 'Umschlag',
    'Abheben, abheben, rechts zusammenstricken', 'Zwei rechts zusammenstricken', 'Keine Masche',
    'Zunahme nach links (M1L)', 'Zunahme nach rechts (M1R)', 'Rechts verschränkt', 'Links verschränkt', 'Spezial']
} : {
  edit: 'Edit', done: 'Done', layer: 'Layer', stitches: 'Stitches', colors: 'Colors', guides: 'Guide lines',
  guideHint: 'Drag from corner to corner to draw a line. Click a line to remove it.',
  undo: 'Undo', redo: 'Redo', noColor: 'No color', color: n => 'Color ' + n,
  colorsEmpty: 'Add colors the app knows a shade for to the project to paint with them.',
  fileColors: "Which of the project's colors are the colors in the file?",
  fileColorsNone: 'The project has no colors to paint with yet, so the grid is imported without colors.',
  importGo: 'Import', cancel: 'Cancel',
  copyFrom: 'Copy grid from…', importFile: 'Import from file…', importFailed: "That file isn't a valid grid",
  replace: 'Replace grid? The painted cells and guide lines will be overwritten.',
  stitchNames: ['Knit', 'Purl', 'Cross left', 'Cross right', 'Yarn over', 'SSK (slip, slip, knit)',
    'K2tog (knit two together)', 'No stitch', 'M1L (make one left)', 'M1R (make one right)',
    'K tbl (knit through back loop)', 'P tbl (purl through back loop)', 'Special']
};

const sameSize = (a, b) => a.rows === b.rows && a.cols === b.cols;

// An empty grid of rows × cols: knit cells without a color, and no guide lines.
const emptyGrid = (rows, cols) => ({
  rows, cols, stitches: '0'.repeat(rows * cols), colors: '0'.repeat(rows * cols), colorIds: [], guides: []
});

/*
 * Paints grid inside box. options.ui is an object the caller keeps for the step, so the history, the layer and the tools
 * survive the page drawing the editor again: { history, base, layer, tool }. options.onChange(grid) gets every change:
 * the grid as painted, or, undone back to where the history starts, options.source, the grid the step had then at its own
 * size (so undoing everything also brings back cells a smaller size only hid). A grid of another size than the history's
 * starts a new history; a grid of another size from the history itself (a copy, an import, or undoing one) reaches
 * onChange like any other, and the caller sets its size fields to it.
 *
 * The project's colors come through two more options: palette() lists them, [{ id, name, role, shade }], the shade null for a
 * name the app knows none for, which can't be painted with; and adopt(colors, dry) gives the ids the project has for
 * colors copied from a grid, adding to the project the ones it lacks (unless dry), or null when those would be too many.
 * importText(text) resolves to the grid the phone reads from a file, its colors still the file's numbers, or null; and
 * copySources() lists the grids this one can be copied from, [{ label, grid }].
 */
function mountGridEditor(box, grid, options) {
  const ui = options.ui;
  if (!ui.history || !sameSize(ui.history.current, grid)) {
    ui.history = new GridHistory(grid);
    ui.base = options.source || grid;
    // A selection or a paste of the cells of another grid.
    ui.selection = ui.floating = null;
  }
  ui.layer = ui.layer || 'stitches';
  // The colors to paint with: the project's that have a shade. Every grid of the history gets them, so each has a digit
  // for them; the cells stay as they are. The color tool is a color's id, or 0 for no color.
  const paints = () => options.palette().filter(c => c.shade);
  const painted = g => withPalette(g, paints().map(c => c.id));
  ui.history.states = ui.history.states.map(painted);
  ui.tool = ui.tool || { stitches: 1 };
  // While there are none, no color is the tool for want of another, so the first color added becomes it.
  if (ui.noPaints || (ui.tool.colors !== 0 && !paints().some(c => c.id === ui.tool.colors))) ui.tool.colors = (paints()[0] || { id: 0 }).id;
  ui.noPaints = !paints().length;
  ui.mode = ui.mode || 'paint';
  ui.mirror = ui.mirror || { v: null, h: null };
  ui.selection = ui.selection || null;
  ui.floating = ui.floating || null;
  const root = el('div', 'gedit');
  const tools = el('div', 'gtools');
  const paint = el('div', 'gpaint');
  // The grid takes the focus when painted on, so the undo keys work right after a stroke.
  paint.tabIndex = 0;
  paint.setAttribute('role', 'application');
  paint.setAttribute('aria-label', options.label || '');
  const actions = el('div', 'gtools gactions');
  const message = el('p', 'gmsg');
  message.setAttribute('role', 'alert');
  root.append(tools, actions, message, paint);
  box.append(root);
  let shown = ui.history.current, stroke = null, frame = 0, view = null, mirrorDrag = null;

  // The grid with the shades of its colors, as patternGrid takes it.
  const shaded = g => {
    const palette = options.palette();
    return { ...g, customColors: (g.colorIds || []).map(id => (palette.find(c => c.id === id) || { shade: null }).shade) };
  };

  // Draws the whole grid, with its color dots.
  const draw = g => {
    shown = g;
    view = patternGrid(Object.assign(shaded(g), { row: 0 }));
    paint.replaceChildren(view);
    const svg = view.querySelector('svg');
    // Room for the mirror lines' handles, off the cells and the numbers: a strip below the column numbers and one right
    // of the cells (drawMirrorLines).
    const right = svg.viewBox.baseVal.width, bottom = svg.viewBox.baseVal.height;
    const width = right + MIRROR_STRIP, height = bottom + MIRROR_STRIP;
    svg.dataset.stripX = right;
    svg.dataset.stripY = bottom;
    svg.setAttribute('viewBox', '0 0 ' + width + ' ' + height);
    svg.style.maxWidth = width + 'px';
    // Cells no smaller than 16 px; a wider grid scrolls.
    svg.style.minWidth = Math.round(width * 16 / Number(svg.dataset.cell)) + 'px';
    showOverlay();
  };
  // What the Colors layer draws over the cells.
  function showOverlay() {
    showMirror();
    showSelection();
  }
  // The selection, or the box a stroke selects or moves, and a floating paste; on the Colors layer only.
  function showSelection() {
    const svg = view && view.querySelector('svg');
    if (!svg) return;
    const colors = ui.layer === 'colors', mode = colorMode();
    const box = stroke && stroke.color ? (mode.overlay ? mode.overlay(stroke.color) : null) : ui.selection;
    const floating = !stroke && ui.floating;
    drawSelection(svg, shown.rows, shown.cols, colors ? box : null, colors && floating ? floating : null);
  }
  // The mirror lines, on the Colors layer only; a grid that got smaller keeps them inside it.
  function showMirror() {
    const svg = view && view.querySelector('svg');
    if (!svg) return;
    const m = ui.mirror;
    if (m.v != null) m.v = mirrorPlace(m.v / 2, shown.cols);
    if (m.h != null) m.h = mirrorPlace(m.h / 2, shown.rows);
    drawMirrorLines(svg, shown.rows, shown.cols, ui.layer === 'colors' ? m : null);
  }
  // While a stroke goes on, only the rows it changes are drawn again, once a frame; after it the whole grid.
  const schedule = (g, whole) => {
    shown = g;
    if (whole) { if (frame) cancelAnimationFrame(frame); frame = 0; draw(g); return; }
    if (!frame) frame = requestAnimationFrame(() => { frame = 0; view.update(shaded(shown)); });
  };
  const changed = () => {
    const h = ui.history;
    say('');
    options.onChange(h.canUndo ? h.current : ui.base);
    renderTools();
    if (!actions.isConnected) return;
    // The actions are made again; what had the focus there gets it back.
    const focused = actions.contains(document.activeElement) ? document.activeElement.dataset.g : null;
    renderActions();
    const again = focused && actions.querySelector('[data-g="' + focused + '"]');
    if (again && !again.disabled) again.focus();
  };
  const say = text => { message.textContent = text; };

  // A whole new grid as one undo step: a copy or an import.
  function replaceWith(g) {
    g = painted(g);
    ui.selection = null;
    ui.history.push(g);
    schedule(g, true);
    changed();
  }
  // Copying and importing ask first before they overwrite painted cells, as on the phone.
  const mayReplace = () => contentCount(ui.history.current) === 0 || confirm(TG.replace);

  // The cell under the pointer as [row, col]; outside the grid null, or with clamp the nearest cell.
  function cellAt(e, clamp) {
    const svg = paint.querySelector('svg');
    if (!svg) return null;
    const rect = svg.getBoundingClientRect(), k = rect.width / svg.viewBox.baseVal.width;
    const C = Number(svg.dataset.cell), gutter = Number(svg.dataset.gutter);
    let col = Math.floor(((e.clientX - rect.left) / k - gutter) / C), row = Math.floor((e.clientY - rect.top) / k / C);
    const g = ui.history.current;
    if (clamp) {
      col = Math.max(0, Math.min(g.cols - 1, col));
      row = Math.max(0, Math.min(g.rows - 1, row));
    } else if (col < 0 || row < 0 || col >= g.cols || row >= g.rows) return null;
    return [row, col];
  }

  // Where the pointer is in cells from the grid's top left corner, as [row, col] with fractions, and how many cells
  // a screen pixel is; null without a grid.
  function pointAt(e) {
    const svg = paint.querySelector('svg');
    if (!svg) return null;
    const rect = svg.getBoundingClientRect(), k = rect.width / svg.viewBox.baseVal.width;
    const C = Number(svg.dataset.cell), gutter = Number(svg.dataset.gutter);
    return { row: (e.clientY - rect.top) / k / C, col: ((e.clientX - rect.left) / k - gutter) / C, perPixel: 1 / (k * C) };
  }

  // The corner nearest to the pointer as [row, col], on the grid's edge when the pointer is outside it.
  function cornerAt(e) {
    const p = pointAt(e), g = ui.history.current;
    return [Math.max(0, Math.min(g.rows, Math.round(p.row))), Math.max(0, Math.min(g.cols, Math.round(p.col)))];
  }

  // The cells on the way from a to b, b included, so a fast drag leaves no gaps.
  function cellsBetween(a, b) {
    const out = [], steps = Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1]));
    for (let i = 1; i <= steps; i++) {
      out.push([Math.round(a[0] + (b[0] - a[0]) * i / steps), Math.round(a[1] + (b[1] - a[1]) * i / steps)]);
    }
    return out;
  }

  const crossTool = () => ui.layer === 'stitches' && (ui.tool.stitches === GRID_CONST.CROSS_LEFT || ui.tool.stitches === GRID_CONST.CROSS_RIGHT);

  // The Colors layer is painted by its active mode (colortools.js), which gets what it needs from the editor here.
  const colorMode = () => COLOR_MODES[ui.mode] || COLOR_MODES.paint;
  const colorTools = {
    ui,
    grid: () => ui.history.current,
    value: () => colorDigit(ui.history.current, ui.tool.colors),
    pick: value => { ui.tool.colors = ui.history.current.colorIds[value - 1] || 0; renderTools(); },
    adopt: colors => options.adopt(colors, false),
    say: text => say(text)
  };

  // What the stroke so far paints on the grid it started from: on the guides layer, the line it draws.
  function strokeGrid() {
    if (stroke.color) return colorMode().result(stroke.start, stroke.color, ui.mirror);
    if (stroke.guide) return withGuide(stroke.start, stroke.first, stroke.last);
    const value = ui.tool[ui.layer];
    if (crossTool()) {
      const row = stroke.first[0], a = stroke.first[1], b = stroke.last[1];
      return withCross(stroke.start, row, Math.min(a, b), Math.max(a, b), value);
    }
    return paintCells(stroke.start, ui.layer, stroke.cells, value);
  }

  paint.addEventListener('pointerdown', e => {
    if (stroke || mirrorDrag) return;
    if (ui.layer === 'colors') {
      // A mirror line's handle moves the line.
      const handle = e.target.closest && e.target.closest('[data-mirror]');
      if (handle) {
        if (e.button !== 0) return;
        e.preventDefault();
        paint.setPointerCapture(e.pointerId);
        mirrorDrag = { id: e.pointerId, axis: handle.dataset.mirror };
        return;
      }
      // The right button paints too: with No color.
      if (e.button !== 0 && e.button !== 2) return;
      const cell = cellAt(e, false);
      if (!cell) return;
      e.preventDefault();
      paint.focus({ preventScroll: true });
      const state = colorMode().start(colorTools, e, cell);
      if (!state) return;
      paint.setPointerCapture(e.pointerId);
      stroke = { id: e.pointerId, start: ui.history.current, color: state };
      schedule(strokeGrid());
      showSelection();
      return;
    }
    if (e.button !== 0) return;
    const guide = ui.layer === 'guides';
    // A guide line can start on a corner of the grid's edge, a little outside its cells.
    const p = pointAt(e), g = ui.history.current;
    const near = p && p.row > -.5 && p.col > -.5 && p.row < g.rows + .5 && p.col < g.cols + .5;
    const cell = guide ? (near ? cornerAt(e) : null) : cellAt(e, false);
    if (!cell) return;
    e.preventDefault();
    paint.focus({ preventScroll: true });
    paint.setPointerCapture(e.pointerId);
    stroke = { id: e.pointerId, start: ui.history.current, first: cell, last: cell, cells: [cell], guide, down: p };
    schedule(strokeGrid());
  });
  paint.addEventListener('pointermove', e => {
    if (mirrorDrag && e.pointerId === mirrorDrag.id) {
      const p = pointAt(e), g = ui.history.current, axis = mirrorDrag.axis;
      if (!p) return;
      const place = axis === 'v' ? mirrorPlace(p.col, g.cols) : mirrorPlace(p.row, g.rows);
      if (place !== ui.mirror[axis]) { ui.mirror[axis] = place; showMirror(); }
      return;
    }
    // A floating paste follows the pointer.
    if (!stroke && ui.layer === 'colors') {
      const cell = cellAt(e, false);
      if (!cell) return;
      ui.hover = cell;
      if (ui.floating && (ui.floating.at[0] !== cell[0] || ui.floating.at[1] !== cell[1])) {
        ui.floating.at = cell;
        showSelection();
      }
      return;
    }
    if (!stroke || e.pointerId !== stroke.id) return;
    // The button is up without a pointerup having come (the window lost it): the stroke ended where it was.
    if (e.pointerType === 'mouse' && e.buttons === 0) { finish(e, true); return; }
    if (stroke.color) {
      if (colorMode().move(stroke.color, cellAt(e, true))) { schedule(strokeGrid()); showSelection(); }
      return;
    }
    if (stroke.guide) {
      const corner = cornerAt(e);
      if (corner[0] === stroke.last[0] && corner[1] === stroke.last[1]) return;
      stroke.last = corner;
      stroke.moved = true;
      schedule(strokeGrid());
      return;
    }
    const cell = cellAt(e, true);
    if (cell[0] === stroke.last[0] && cell[1] === stroke.last[1]) return;
    stroke.cells.push(...cellsBetween(stroke.last, cell));
    stroke.last = cell;
    schedule(strokeGrid());
  });
  const finish = (e, keep) => {
    if (!stroke || e.pointerId !== stroke.id) return;
    let g = keep ? strokeGrid() : stroke.start;
    // A click that drew no line removes the line under it: within 12 screen pixels, or a third of a cell when they are big.
    if (keep && stroke.guide && !stroke.moved) {
      const p = stroke.down, line = guideNear(g.guides, [p.row, p.col], Math.max(12 * p.perPixel, .35));
      if (line) g = { ...g, guides: g.guides.filter(other => !sameGuide(other, line)) };
    }
    const mode = colorMode();
    if (keep && stroke.color && mode.end) mode.end(colorTools, stroke.color);
    stroke = null;
    // One stroke is one undo step; a stroke that changed nothing is none.
    if (keep && !sameCells(g, ui.history.current)) {
      ui.history.push(g);
      changed();
    }
    schedule(ui.history.current, true);
  };
  // Moving a mirror line ends with the pointer, wherever it is then; it is no undo step.
  const endMirrorDrag = e => { if (mirrorDrag && e.pointerId === mirrorDrag.id) mirrorDrag = null; };
  paint.addEventListener('pointerup', e => { endMirrorDrag(e); finish(e, true); });
  paint.addEventListener('pointercancel', e => { endMirrorDrag(e); finish(e, false); });
  // Losing the pointer mid-stroke drops the stroke; after a pointerup there is none left to drop.
  paint.addEventListener('lostpointercapture', e => { endMirrorDrag(e); finish(e, false); });
  // On the Colors layer the right button erases, so it opens no menu there.
  paint.addEventListener('contextmenu', e => { if (ui.layer === 'colors') e.preventDefault(); });
  // The keys of the Colors layer, while the grid has the focus and no stroke goes on: the modes, copying and pasting.
  paint.addEventListener('keydown', e => {
    if (ui.layer !== 'colors' || stroke || e.altKey) return;
    const key = e.key.toLowerCase();
    if (e.ctrlKey || e.metaKey) {
      if (key === 'c') copySelection();
      else if (key === 'x') { copySelection(); clearSelection(); }
      else if (key === 'v') startPaste();
      else return;
    } else if (e.key === 'Escape') {
      if (!ui.floating && !ui.selection) return;
      if (ui.floating) ui.floating = null;
      else ui.selection = null;
      renderTools();
    } else if (e.key === 'Delete' || e.key === 'Backspace') {
      if (!ui.selection) return;
      clearSelection();
    } else {
      const hit = COLOR_MODE_KEYS.find(([, k]) => k === key);
      if (!hit) return;
      setMode(hit[0]);
    }
    e.preventDefault();
  });

  // Another mode drops the selection and a floating paste.
  function setMode(name) {
    if (name !== ui.mode) ui.selection = ui.floating = null;
    ui.mode = name;
    renderTools();
  }
  // A change to the cells as one undo step, unless it changes nothing.
  function commit(g) {
    if (sameCells(g, ui.history.current)) { showOverlay(); return; }
    ui.history.push(g);
    schedule(g, true);
    changed();
  }
  function copySelection() { if (ui.selection) colorClipboard = clipOf(ui.history.current, ui.selection, options.palette()); }
  function clearSelection() { if (ui.selection) commit(clearBox(ui.history.current, ui.selection)); }
  // Ctrl+V: the copied cells float under the pointer in Select until a click places them, which adds
  // the colors the project lacks. Refused at once when those would be too many.
  function startPaste() {
    const clip = colorClipboard;
    if (!clip) return;
    if (!mergeColors(ui.history.current, clip.block, clip.colors, colors => options.adopt(colors, true))) { say(TC.tooManyColors); return; }
    const s = ui.selection;
    ui.floating = { block: clip.block, colors: clip.colors, at: ui.hover || (s ? [s.top, s.left] : [0, 0]) };
    ui.mode = 'select';
    renderTools();
  }
  // Flip or rotate a floating paste, or else the selection in place, as one undo step.
  function transform(fn) {
    if (ui.floating) { ui.floating.block = fn(ui.floating.block); showSelection(); return; }
    if (!ui.selection) return;
    const done = transformSelection(ui.history.current, ui.selection, fn);
    ui.selection = done.box;
    commit(done.grid);
  }

  // Undoing drops the selection, whose cells may be gone.
  function undo() {
    if (!ui.history.canUndo) return;
    ui.selection = null;
    ui.history.undo();
    schedule(ui.history.current, true);
    changed();
  }
  function redo() {
    if (!ui.history.canRedo) return;
    ui.selection = null;
    ui.history.redo();
    schedule(ui.history.current, true);
    changed();
  }
  root.addEventListener('keydown', e => {
    // Not during a stroke, which would put back what was undone when it ends.
    if (!(e.ctrlKey || e.metaKey) || e.altKey || stroke) return;
    // A text field keeps its own undo.
    if (e.target.matches('input[type=text], textarea')) return;
    const key = e.key.toLowerCase();
    if (key === 'z' && !e.shiftKey) undo();
    else if ((key === 'z' && e.shiftKey) || key === 'y') redo();
    else return;
    e.preventDefault();
  });

  function toolButton(content, label, pressed, onclick, key) {
    const b = el('button', 'gtool');
    b.type = 'button';
    b.append(...content);
    b.title = label;
    b.setAttribute('aria-label', label);
    b.setAttribute('aria-pressed', pressed);
    b.dataset.g = key;
    b.onclick = onclick;
    return b;
  }
  const swatch = color => {
    const i = el('i', 'swatch' + (color ? '' : ' none'));
    if (color) i.style.background = color;
    return i;
  };

  function renderTools() {
    const focused = document.activeElement && tools.contains(document.activeElement) ? document.activeElement.dataset.g : null;
    tools.replaceChildren();
    const layer = el('div', 'glayer');
    layer.setAttribute('role', 'group');
    layer.setAttribute('aria-label', TG.layer);
    for (const [name, label] of [['stitches', TG.stitches], ['colors', TG.colors], ['guides', TG.guides]]) {
      const b = el('button', '', label);
      b.type = 'button';
      b.setAttribute('aria-pressed', ui.layer === name);
      b.dataset.g = 'layer-' + name;
      b.onclick = () => {
        // The Colors layer's selection and paste go with it.
        if (name !== ui.layer) ui.selection = ui.floating = ui.replace = null;
        ui.layer = name;
        renderTools();
      };
      layer.append(b);
    }
    const action = (label, key, onclick, enabled) => {
      const b = el('button', 'tbtn', label);
      b.type = 'button';
      b.dataset.g = key;
      b.disabled = !enabled;
      b.onclick = onclick;
      b.style.height = '40px';
      return b;
    };
    // A row for each kind of control: the layers with undo and redo; the Colors layer's modes, mirror lines and the
    // Select actions; the layer's stitches or colors; Replace all when open; and the hint.
    const row = (...items) => {
      const r = el('div', 'grow');
      r.append(...items);
      tools.append(r);
      return r;
    };
    const history = el('div', 'gend');
    history.append(action(TG.undo, 'undo', undo, ui.history.canUndo), action(TG.redo, 'redo', redo, ui.history.canRedo));
    row(layer, history);
    const colors = ui.layer === 'colors';
    if (colors) {
      const modes = el('div', 'glayer');
      modes.setAttribute('role', 'group');
      modes.setAttribute('aria-label', TC.mode);
      for (const [name, key] of COLOR_MODE_KEYS) {
        const b = el('button', '', TC.modes[name]);
        b.type = 'button';
        b.title = TC.modes[name] + ' (' + key.toUpperCase() + ')';
        b.setAttribute('aria-keyshortcuts', key.toUpperCase());
        b.setAttribute('aria-pressed', ui.mode === name);
        b.dataset.g = 'mode-' + name;
        b.onclick = () => setMode(name);
        modes.append(b);
      }
      // The mirror lines start in the middle of the grid.
      const mirrors = el('div', 'glayer');
      mirrors.setAttribute('role', 'group');
      mirrors.setAttribute('aria-label', TC.mirror);
      const g = ui.history.current;
      for (const [axis, label, hint, middle] of [['v', TC.mirrorV, TC.mirrorVHint, g.cols], ['h', TC.mirrorH, TC.mirrorHHint, g.rows]]) {
        const b = el('button', '', label);
        b.type = 'button';
        b.title = hint;
        b.setAttribute('aria-pressed', ui.mirror[axis] != null);
        b.dataset.g = 'mirror-' + axis;
        b.onclick = () => { ui.mirror[axis] = ui.mirror[axis] == null ? middle : null; renderTools(); };
        mirrors.append(b);
      }
      const r = row(modes, el('span', 'gsep'), mirrors);
      // Flip and rotate, in Select, for the floating paste or else the selection.
      if (ui.mode === 'select') {
        const some = !!(ui.floating || ui.selection);
        r.append(el('span', 'gsep'),
          action(TC.flipLeftRight, 'flip-lr', () => transform(b => flipBlock(b, 'leftRight')), some),
          action(TC.flipTopBottom, 'flip-tb', () => transform(b => flipBlock(b, 'topBottom')), some),
          action(TC.rotate, 'rotate', () => transform(rotateBlock), some));
      }
    }
    const pick = value => { ui.tool[ui.layer] = value; renderTools(); };
    if (ui.layer === 'guides') {
      row(el('span', 'ghint', TG.guideHint));
    } else if (ui.layer === 'stitches') {
      row(...TG.stitchNames.map((name, v) => toolButton([stitchIcon(v)], name, ui.tool.stitches === v, () => pick(v), 'tool-' + v)));
    } else {
      const r = row(toolButton([swatch(null), el('span', '', TG.noColor)], TG.noColor, ui.tool.colors === 0, () => pick(0), 'tool-0'));
      for (const color of paints()) {
        const { id, shade } = color, name = colorLabel(color);
        r.append(toolButton([swatch(shade), el('span', '', name)], name, ui.tool.colors === id, () => pick(id), 'tool-' + id));
      }
      r.append(el('span', 'gsep'), action(TC.replace, 'replace', () => {
        ui.replace = ui.replace ? null : { from: ui.tool.colors, to: 0 };
        renderTools();
        const from = tools.querySelector('[data-g=replace-from]');
        if (from) from.focus();
      }, true));
      if (ui.replace) tools.append(replaceRow());
      const hint = !paints().length ? TG.colorsEmpty : ui.mode === 'select' ? TC.selectHint : TC.hint;
      row(el('span', 'ghint', hint));
    }
    if (focused) {
      const again = tools.querySelector('[data-g="' + focused + '"]');
      if (again && !again.disabled) again.focus();
    }
    // A layer, a mode or a mirror toggle may have changed what shows over the cells.
    showOverlay();
  }

  // A select of no color (0) and colors; set gets the id picked.
  function colorSelect(label, key, colors, value, set) {
    const select = el('select');
    select.setAttribute('aria-label', label);
    select.dataset.g = key;
    for (const c of [{ id: 0, name: TG.noColor }].concat(colors)) select.append(new Option(colorLabel(c), String(c.id)));
    select.value = String(value);
    select.onchange = () => set(Number(select.value));
    return select;
  }

  // Asks which of the project's colors each number the read file uses stands for, then replaces the grid with it. They
  // start out as the project's colors in order.
  function importRow() {
    const { read, ids } = ui.importing, row = el('div', 'greplace gimport');
    row.append(el('span', '', paints().length ? TG.fileColors : TG.fileColorsNone));
    for (const n of Object.keys(ids)) {
      const label = el('label', '', TG.color(n) + ' ');
      label.append(colorSelect(TG.color(n), 'import-' + n, paints(), ids[n], id => { ids[n] = id; }));
      row.append(label);
    }
    const button = (label, key, onclick) => {
      const b = el('button', 'tbtn', label);
      b.type = 'button';
      b.dataset.g = key;
      b.onclick = onclick;
      return b;
    };
    const close = () => { ui.importing = null; renderActions(); };
    row.append(
      button(TG.importGo, 'import-go', () => { if (mayReplace()) { close(); replaceWith(withFileColors(read, ids)); } }),
      button(TG.cancel, 'import-cancel', close));
    return row;
  }

  // Replace all: every cell of one color gets another, in the selection or else the whole grid, as one undo step.
  function replaceRow() {
    const g = ui.history.current, r = ui.replace, row = el('div', 'greplace');
    // Cells can also have a color without a shade, when the project's color was renamed.
    const from = options.palette().filter(c => colorDigit(g, c.id));
    const go = el('button', 'tbtn', TC.replaceGo);
    go.type = 'button';
    go.dataset.g = 'replace-go';
    go.onclick = () => {
      const done = replaceColor(ui.history.current, colorDigit(g, r.from), colorDigit(g, r.to), ui.selection);
      ui.replace = null;
      commit(done);
      renderTools();
    };
    const cancel = el('button', 'tbtn', TC.cancel);
    cancel.type = 'button';
    cancel.dataset.g = 'replace-cancel';
    cancel.onclick = () => { ui.replace = null; renderTools(); };
    row.append(el('span', '', TC.replaceFrom), colorSelect(TC.replaceFrom, 'replace-from', from, r.from, v => { r.from = v; }),
      el('span', '', TC.replaceTo), colorSelect(TC.replaceTo, 'replace-to', paints(), r.to, v => { r.to = v; }),
      el('span', 'ghint', TC.replaceWhere(ui.selection)), go, cancel);
    return row;
  }

  function renderActions() {
    actions.replaceChildren();
    // Copy grid from another pattern step, size and colors included. The other steps change while this editor is
    // open, so the list is made again whenever it is about to open, and the grid is taken as it is when picked.
    const copy = el('select', 'gcopy');
    copy.setAttribute('aria-label', TG.copyFrom);
    copy.dataset.g = 'copyFrom';
    let sources = [];
    const fill = () => {
      sources = options.copySources();
      copy.replaceChildren(new Option(TG.copyFrom, ''));
      sources.forEach((source, i) => copy.append(new Option(source.label, String(i))));
    };
    fill();
    copy.addEventListener('focus', fill);
    copy.addEventListener('mousedown', fill);
    copy.onchange = () => {
      const i = Number(copy.value), picked = sources[i], now = options.copySources()[i];
      copy.value = '';
      if (!picked || !now || now.label !== picked.label || !mayReplace()) return;
      replaceWith(Object.assign({}, now.grid));
    };

    // Import from a file in the app's format, read by the phone.
    const file = el('input');
    file.type = 'file';
    file.accept = '.txt,text/plain';
    file.hidden = true;
    const pickFile = el('button', 'tbtn', TG.importFile);
    pickFile.type = 'button';
    pickFile.dataset.g = 'importFile';
    pickFile.onclick = () => file.click();
    file.onchange = async () => {
      const chosen = file.files[0];
      file.value = '';
      if (!chosen) return;
      let read = null;
      try {
        if (chosen.size <= GRID_MAX_IMPORT) read = await options.importText(await chosen.text());
      } catch (e) { read = null; }
      if (!read) { say(TG.importFailed); return; }
      const plain = { rows: read.rows, cols: read.cols, stitches: read.stitches, colors: read.colors, guides: [] };
      const numbers = [1, 2, 3].filter(n => read.colors.includes(String(n)));
      if (!numbers.length) {
        if (mayReplace()) replaceWith({ ...plain, colorIds: [] });
        return;
      }
      say('');
      ui.importing = { read: plain, ids: {} };
      for (const n of numbers) ui.importing.ids[n] = (paints()[n - 1] || { id: 0 }).id;
      renderActions();
      actions.querySelector('[data-g=import-' + numbers[0] + ']').focus();
    };
    actions.append(copy, pickFile, file);
    if (ui.importing) actions.append(importRow());
  }

  renderTools();
  renderActions();
  draw(ui.history.current);
}

