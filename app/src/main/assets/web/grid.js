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

// The grid a save sends for a step whose grid was changed in the page, fitted to rows x cols (when they are a size), or
// null when it is the same as the loaded one, so the stored grid is kept. Without a loaded grid an empty one is the same.
function gridToSend(grid, loaded, rows, cols) {
  const fit = g => rows >= 1 && cols >= 1 ? resizeGrid(g, rows, cols) : g;
  const g = fit(grid);
  if (!loaded) return paintedCount(g) === 0 && !(g.colorNames || []).length ? null : g;
  const was = fit(loaded);
  return g.stitches === was.stitches && g.colors === was.colors &&
    JSON.stringify(g.colorNames || []) === JSON.stringify(was.colorNames || []) ? null : g;
}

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
// Everything below uses the page: el, svgEl, PALETTE, patternGrid and stitchIcon from index.html.

const TG = document.documentElement.lang === 'de' ? {
  edit: 'Bearbeiten', done: 'Fertig', layer: 'Ebene', stitches: 'Maschen', colors: 'Farben',
  undo: 'Rückgängig', redo: 'Wiederholen', noColor: 'Keine Farbe', color: n => 'Farbe ' + n,
  addColor: 'Farbe hinzufügen', colorName: 'Farbe', colorHint: 'Zum Beispiel „marine“ oder „hellgrün“',
  add: 'Hinzufügen', unknownColor: 'Diese Farbe ist nicht bekannt',
  copyFrom: 'Raster kopieren von…', importFile: 'Aus Datei importieren…', importFailed: 'Das ist keine gültige Rasterdatei',
  replace: 'Raster ersetzen? Die ausgefüllten Felder werden überschrieben.',
  stitchNames: ['Rechts', 'Links', 'Nach links kreuzen', 'Nach rechts kreuzen', 'Umschlag',
    'Abheben, abheben, rechts zusammenstricken', 'Zwei rechts zusammenstricken', 'Keine Masche',
    'Zunahme nach links (M1L)', 'Zunahme nach rechts (M1R)', 'Rechts verschränkt', 'Links verschränkt', 'Spezial']
} : {
  edit: 'Edit', done: 'Done', layer: 'Layer', stitches: 'Stitches', colors: 'Colors',
  undo: 'Undo', redo: 'Redo', noColor: 'No color', color: n => 'Color ' + n,
  addColor: 'Add color', colorName: 'Color', colorHint: 'For example “navy” or “light green”',
  add: 'Add', unknownColor: "This color isn't known",
  copyFrom: 'Copy grid from…', importFile: 'Import from file…', importFailed: "That file isn't a valid grid",
  replace: 'Replace grid? The painted cells will be overwritten.',
  stitchNames: ['Knit', 'Purl', 'Cross left', 'Cross right', 'Yarn over', 'SSK (slip, slip, knit)',
    'K2tog (knit two together)', 'No stitch', 'M1L (make one left)', 'M1R (make one right)',
    'K tbl (knit through back loop)', 'P tbl (purl through back loop)', 'Special']
};

const sameSize = (a, b) => a.rows === b.rows && a.cols === b.cols;
const sameCells = (a, b) => a.stitches === b.stitches && a.colors === b.colors &&
  JSON.stringify(a.colorNames || []) === JSON.stringify(b.colorNames || []);

// An empty grid of rows × cols: knit cells without a color.
const emptyGrid = (rows, cols) =>
  ({ rows, cols, stitches: '0'.repeat(rows * cols), colors: '0'.repeat(rows * cols), colorNames: [], customColors: [] });

/*
 * Paints grid inside box. options.ui is an object the caller keeps for the step, so the history, the layer and the tools
 * survive the page drawing the editor again: { history, base, layer, tool }. options.onChange(grid) gets every change:
 * the grid as painted, or, undone back to where the history starts, options.source, the grid the step had then at its own
 * size (so undoing everything also brings back cells a smaller size only hid). A grid of another size than the history's
 * starts a new history; a grid of another size from the history itself (a copy, an import, or undoing one) reaches
 * onChange like any other, and the caller sets its size fields to it.
 *
 * The phone answers what only it knows through three more options: colors() resolves to the yarn colors it has a shade
 * for, [{ name, shade }] with lower-case names; importText(text) resolves to the grid read from a file, or null; and
 * copySources() lists the grids this one can be copied from, [{ label, grid }].
 */
function mountGridEditor(box, grid, options) {
  const ui = options.ui;
  if (!ui.history || !sameSize(ui.history.current, grid)) {
    ui.history = new GridHistory(grid);
    ui.base = options.source || grid;
  }
  ui.layer = ui.layer || 'stitches';
  ui.tool = ui.tool || { stitches: 1, colors: 1 };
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
  let shown = ui.history.current, stroke = null, frame = 0, view = null;

  // Draws the whole grid, with its color dots.
  const draw = g => {
    shown = g;
    view = patternGrid(Object.assign({}, g, { row: 0, customColors: g.customColors || [] }));
    paint.replaceChildren(view);
    const svg = view.querySelector('svg');
    // Cells no smaller than 16 px; a wider grid scrolls.
    svg.style.minWidth = Math.round(Number(svg.viewBox.baseVal.width) * 16 / Number(svg.dataset.cell)) + 'px';
  };
  // While a stroke goes on, only the rows it changes are drawn again, once a frame; after it the whole grid.
  const schedule = (g, whole) => {
    shown = g;
    if (whole) { if (frame) cancelAnimationFrame(frame); frame = 0; draw(g); return; }
    if (!frame) frame = requestAnimationFrame(() => { frame = 0; view.update(shown); });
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

  // A whole new grid as one undo step: a copy, an import or an added color.
  function replaceWith(g) {
    ui.history.push(g);
    schedule(g, true);
    changed();
  }
  // Copying and importing ask first before they overwrite painted cells, as on the phone.
  const mayReplace = () => paintedCount(ui.history.current) === 0 || confirm(TG.replace);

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

  // The cells on the way from a to b, b included, so a fast drag leaves no gaps.
  function cellsBetween(a, b) {
    const out = [], steps = Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1]));
    for (let i = 1; i <= steps; i++) {
      out.push([Math.round(a[0] + (b[0] - a[0]) * i / steps), Math.round(a[1] + (b[1] - a[1]) * i / steps)]);
    }
    return out;
  }

  const crossTool = () => ui.layer === 'stitches' && (ui.tool.stitches === GRID_CONST.CROSS_LEFT || ui.tool.stitches === GRID_CONST.CROSS_RIGHT);

  // What the stroke so far paints on the grid it started from.
  function strokeGrid() {
    const value = ui.tool[ui.layer];
    if (crossTool()) {
      const row = stroke.first[0], a = stroke.first[1], b = stroke.last[1];
      return withCross(stroke.start, row, Math.min(a, b), Math.max(a, b), value);
    }
    return paintCells(stroke.start, ui.layer, stroke.cells, value);
  }

  paint.addEventListener('pointerdown', e => {
    if (e.button !== 0 || stroke) return;
    const cell = cellAt(e, false);
    if (!cell) return;
    e.preventDefault();
    paint.focus({ preventScroll: true });
    paint.setPointerCapture(e.pointerId);
    stroke = { id: e.pointerId, start: ui.history.current, first: cell, last: cell, cells: [cell] };
    schedule(strokeGrid());
  });
  paint.addEventListener('pointermove', e => {
    if (!stroke || e.pointerId !== stroke.id) return;
    // The button is up without a pointerup having come (the window lost it): the stroke ended where it was.
    if (e.pointerType === 'mouse' && e.buttons === 0) { finish(e, true); return; }
    const cell = cellAt(e, true);
    if (cell[0] === stroke.last[0] && cell[1] === stroke.last[1]) return;
    stroke.cells.push(...cellsBetween(stroke.last, cell));
    stroke.last = cell;
    schedule(strokeGrid());
  });
  const finish = (e, keep) => {
    if (!stroke || e.pointerId !== stroke.id) return;
    const g = keep ? strokeGrid() : stroke.start;
    stroke = null;
    // One stroke is one undo step; a stroke that changed nothing is none.
    if (keep && !sameCells(g, ui.history.current)) {
      ui.history.push(g);
      changed();
    }
    schedule(ui.history.current, true);
  };
  paint.addEventListener('pointerup', e => finish(e, true));
  paint.addEventListener('pointercancel', e => finish(e, false));
  // Losing the pointer mid-stroke drops the stroke; after a pointerup there is none left to drop.
  paint.addEventListener('lostpointercapture', e => finish(e, false));

  function undo() { if (ui.history.canUndo) { ui.history.undo(); schedule(ui.history.current, true); changed(); } }
  function redo() { if (ui.history.canRedo) { ui.history.redo(); schedule(ui.history.current, true); changed(); } }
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
    for (const [name, label] of [['stitches', TG.stitches], ['colors', TG.colors]]) {
      const b = el('button', '', label);
      b.type = 'button';
      b.setAttribute('aria-pressed', ui.layer === name);
      b.dataset.g = 'layer-' + name;
      b.onclick = () => { ui.layer = name; renderTools(); };
      layer.append(b);
    }
    tools.append(layer, el('span', 'gsep'));
    const pick = value => { ui.tool[ui.layer] = value; renderTools(); };
    if (ui.layer === 'stitches') {
      TG.stitchNames.forEach((name, v) =>
        tools.append(toolButton([stitchIcon(v)], name, ui.tool.stitches === v, () => pick(v), 'tool-' + v)));
    } else {
      const g = ui.history.current;
      const shades = PALETTE.concat(g.customColors || []);
      tools.append(toolButton([swatch(null), el('span', '', TG.noColor)], TG.noColor, ui.tool.colors === 0, () => pick(0), 'tool-0'));
      for (let v = 1; v < shades.length; v++) {
        const name = v < GRID_CONST.FIRST_CUSTOM_COLOR ? TG.color(v) : (g.colorNames || [])[v - GRID_CONST.FIRST_CUSTOM_COLOR];
        tools.append(toolButton([swatch(shades[v]), el('span', '', name)], name, ui.tool.colors === v, () => pick(v), 'tool-' + v));
      }
      // A color that is gone after an undo is no tool any more.
      if (ui.tool.colors >= shades.length) ui.tool.colors = 1;
    }
    tools.append(el('span', 'gsep'));
    const action = (label, key, onclick, enabled) => {
      const b = el('button', 'tbtn', label);
      b.type = 'button';
      b.dataset.g = key;
      b.disabled = !enabled;
      b.onclick = onclick;
      b.style.height = '40px';
      return b;
    };
    tools.append(action(TG.undo, 'undo', undo, ui.history.canUndo), action(TG.redo, 'redo', redo, ui.history.canRedo));
    if (focused) {
      const again = tools.querySelector('[data-g="' + focused + '"]');
      if (again && !again.disabled) again.focus();
    }
  }

  function renderActions() {
    actions.replaceChildren();
    // Add color: a name the phone has a shade for, suggested while typing.
    const g = ui.history.current;
    const form = el('form', 'gadd');
    const input = el('input');
    input.type = 'text';
    input.placeholder = TG.colorHint;
    input.setAttribute('aria-label', TG.colorName);
    input.setAttribute('list', 'yarnColorNames');
    input.dataset.g = 'colorName';
    const full = (g.colorNames || []).length >= GRID_CONST.MAX_CUSTOM_COLORS;
    const add = el('button', 'tbtn', TG.addColor);
    add.type = 'submit';
    add.dataset.g = 'addColor';
    input.disabled = add.disabled = full;
    form.append(input, add);
    form.onsubmit = async e => {
      e.preventDefault();
      const typed = input.value.trim();
      if (!typed) return;
      const key = typed.toLowerCase().replace(/\s+/g, ' ');
      const known = (await options.colors()).find(c => c.name === key);
      if (!known) { say(TG.unknownColor); input.focus(); return; }
      const now = ui.history.current;
      if ((now.colorNames || []).length >= GRID_CONST.MAX_CUSTOM_COLORS) return;
      const names = (now.colorNames || []).concat(typed);
      replaceWith(Object.assign({}, now, { colorNames: names, customColors: (now.customColors || []).concat(known.shade) }));
      // The new color is the one to paint with.
      ui.layer = 'colors';
      ui.tool.colors = GRID_CONST.FIRST_CUSTOM_COLOR + names.length - 1;
      renderTools();
      input.value = '';
    };
    options.colors().then(list => {
      if (!list.length || document.getElementById('yarnColorNames')) return;
      const datalist = el('datalist');
      datalist.id = 'yarnColorNames';
      for (const c of list) datalist.append(new Option(c.name));
      document.body.append(datalist);
    }, () => {});

    // Copy grid from another pattern step, size and added colors included. The other steps change while this editor is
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
      if (!mayReplace()) return;
      replaceWith({ rows: read.rows, cols: read.cols, stitches: read.stitches, colors: read.colors, colorNames: [], customColors: [] });
    };
    actions.append(form, copy, pickFile, file);
  }

  renderTools();
  renderActions();
  draw(ui.history.current);
}

