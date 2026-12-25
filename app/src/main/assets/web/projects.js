// The Projects view, the project editor and the switch between the views of the page.
const TP = de ? {
  counter: 'In Arbeit', projects: 'Projekte', newProject: 'Neues Projekt', editProject: 'Projekt bearbeiten',
  empty: 'Noch keine Projekte. Beginne mit Neues Projekt.',
  status: { Created: 'Erstellt', InProgress: 'In Arbeit', Finished: 'Fertig' },
  size: (parts, steps) => (parts > 1 ? parts + ' Teile · ' : '') + steps + (steps === 1 ? ' Schritt' : ' Schritte'),
  name: 'Name', description: 'Beschreibung (optional)', nameRequired: 'Das Projekt braucht einen Namen',
  parts: 'Teile', steps: 'Schritte',
  partName: 'Name des Teils', partNameRequired: 'Jedes Teil braucht einen Namen', unnamedPart: 'Unbenanntes Teil',
  partCount: n => n + '× gestrickt', fewer: 'Seltener stricken', more: 'Öfter stricken',
  partUp: 'Teil nach oben', partDown: 'Teil nach unten', removePart: 'Teil entfernen',
  removePartAsk: 'Dieses Teil und seine Schritte entfernen?',
  addPart: 'Teil hinzufügen', divide: 'In Teile aufteilen', addStep: 'Schritt hinzufügen',
  copySteps: 'Schritte aus anderem Projekt kopieren', copyTitle: 'Schritte kopieren', copy: 'Kopieren',
  noSources: 'Kein anderes Projekt hat Schritte zum Kopieren.', loading: 'Wird geladen…',
  stepUp: 'Schritt nach oben', stepDown: 'Schritt nach unten', removeStep: 'Schritt entfernen',
  moveTo: 'Verschieben nach…', stepInvalid: 'Felder fehlen oder sind ungültig',
  defaultStep: n => 'Schritt ' + n,
  stepName: 'Schrittname', type: 'Typ', stepColors: 'Farben (optional)',
  colors: 'Farben', addColor: 'Farbe hinzufügen', colorShade: 'Farbton', colorHint: 'Farbton, z. B. „marine“',
  colorRole: 'Name (optional)', colorRoleHint: 'Name in der Anleitung (optional)', roleTaken: 'Eine andere Farbe heißt schon so',
  removeColor: name => name + ' entfernen', colorTaken: 'Das Projekt hat diesen Farbton schon',
  noShade: 'Die App kennt diesen Farbton nicht, deshalb lassen sich Raster nicht damit ausmalen',
  removeColorAsk: (name, n) => name + ' entfernen? Die Farbe wird in ' + n + (n === 1 ? ' Schritt' : ' Schritten') +
    ' verwendet und dort entfernt. Rasterfelder in dieser Farbe haben dann keine Farbe.',
  stepColorsEmpty: 'Füge dem Projekt Farben hinzu, um sie hier auszuwählen.',
  colorsFull: n => 'Ein Projekt kann bis zu ' + n + ' Farben haben.',
  copyTooMany: n => 'Nicht kopiert: Das Projekt hätte mehr als ' + n + ' Farben.',
  rows: 'Reihen', cols: 'Spalten', sizeHint: 'Bis zu 50 × 50',
  incCount: 'Anzahl der Zunahmen', decCount: 'Anzahl der Abnahmen', interval: 'Jede n-te Runde (ab 2)',
  spacing: 'Abstand', spacings: { none: 'Keiner', rounds: 'Nach Runden', stitches: 'Nach Maschen' }, gaps: 'Maschen dazwischen',
  gapsHint: 'Zum Beispiel 6, 4x7: nach 6 Maschen, dann viermal nach 7',
  gapsSummary: (n, type, stitches) => n + ' ' + (n === 1 ? { Increases: 'Zunahme', Decreases: 'Abnahme' }[type] : T.units[type]) +
    ' pro Wiederholung, ' + stitches + (stitches === 1 ? ' Masche' : ' Maschen') + ' dazwischen',
  gapsFit: (used, all) => used === all ? 'Passt genau zu den ' + all + ' Maschen.'
    : used < all ? 'Braucht ' + used + ' der ' + all + ' Maschen, ' + (all - used) + ' bleiben übrig.'
    : 'Braucht ' + used + ' Maschen, es gibt aber nur ' + all + '.',
  stitchesAfter: 'Maschen nach diesem Schritt (optional)',
  stitchesWorkedOut: (before, after) => T.stitches(before) + ' vor diesem Schritt, ' + after + ' danach. Gib nur eine Zahl ein, wenn das nicht stimmt.',
  stitchesBefore: n => T.stitches(n) + ' vor diesem Schritt. Gib ein, wie viele es danach sind, um weiterzuzählen.',
  stitchesTooFew: n => 'Vor diesem Schritt gibt es nur ' + T.stitches(n) + '.',
  stitchesUnknown: 'Vor diesem Schritt nicht bekannt. Gib ein, wie viele es danach sind, um ab hier zu zählen.',
  gapsRepeats: n => n + (n === 1 ? ' Wiederholung' : ' Wiederholungen'),
  gapsUneven: n => 'Die Anzahl ist kein Vielfaches von ' + n + ', die letzte Wiederholung ist also unvollständig.',
  incPattern: 'Zunahmemuster (optional)', decPattern: 'Abnahmemuster (optional)',
  stitchCount: 'Maschenzahl', method: 'Methode (optional)', needle: 'Nadelstärke (optional)',
  stepDescription: 'Beschreibung (optional)', rowPattern: 'Muster',
  trackCm: 'Länge in Zentimetern verfolgen', targetCm: 'Ziel-Länge (cm)', repeats: 'Wiederholungen', targetRows: 'Ziel-Reihen',
  grid: 'Musterraster',
  gridNeedsSize: 'Gib Reihen und Spalten ein, um das Raster zu sehen.',
  gridLoss: 'Dadurch wird das Mustergitter entfernt.',
  gridCrop: 'Teil des Rasters verwerfen? Diese Änderung entfernt ausgefüllte Felder oder Hilfslinien aus dem Raster.',
  save: 'Speichern', cancel: 'Abbrechen', saving: 'Wird gespeichert…', saved: 'Gespeichert.', reload: 'Neu laden',
  discard: 'Änderungen verwerfen?',
  changed: 'Dieses Projekt wurde auf dem Handy geändert. Lade es neu, um die Änderungen zu sehen; deine Änderungen hier gehen verloren.',
  gone: 'Dieses Projekt wurde auf dem Handy gelöscht.',
  checkStep: 'Prüfe die Felder dieses Schritts.', checkFields: 'Prüfe die markierten Felder.',
  tooLarge: 'Dieses Projekt ist zu groß zum Speichern.'
} : {
  counter: 'In progress', projects: 'Projects', newProject: 'New project', editProject: 'Edit project',
  empty: 'No projects yet. Start with New project.',
  status: { Created: 'Created', InProgress: 'In progress', Finished: 'Finished' },
  size: (parts, steps) => (parts > 1 ? parts + ' parts · ' : '') + steps + (steps === 1 ? ' step' : ' steps'),
  name: 'Name', description: 'Description (optional)', nameRequired: 'The project needs a name',
  parts: 'Parts', steps: 'Steps',
  partName: 'Part name', partNameRequired: 'Each part needs a name', unnamedPart: 'Unnamed part',
  partCount: n => 'Knitted ' + n + '×', fewer: 'Knit it fewer times', more: 'Knit it more times',
  partUp: 'Move part up', partDown: 'Move part down', removePart: 'Remove part',
  removePartAsk: 'Remove this part and its steps?',
  addPart: 'Add part', divide: 'Divide into parts', addStep: 'Add step',
  copySteps: 'Copy steps from another project', copyTitle: 'Copy steps', copy: 'Copy',
  noSources: 'No other project has steps to copy.', loading: 'Loading…',
  stepUp: 'Move step up', stepDown: 'Move step down', removeStep: 'Remove step',
  moveTo: 'Move to…', stepInvalid: 'Fields are missing or invalid',
  defaultStep: n => 'Step ' + n,
  stepName: 'Step name', type: 'Type', stepColors: 'Colors (optional)',
  colors: 'Colors', addColor: 'Add color', colorShade: 'Shade', colorHint: 'Shade, such as “navy”',
  colorRole: 'Name (optional)', colorRoleHint: 'Name in the instructions (optional)', roleTaken: 'Another color already has this name',
  removeColor: name => 'Remove ' + name, colorTaken: 'The project already has this shade',
  noShade: "The app doesn't know this shade, so grids can't be painted with it",
  removeColorAsk: (name, n) => 'Remove ' + name + '? It is used in ' + n + (n === 1 ? ' step' : ' steps') +
    ' and will be taken off ' + (n === 1 ? 'it' : 'them') + '. Grid cells in this color get no color.',
  stepColorsEmpty: 'Add colors to the project to pick them here.',
  colorsFull: n => 'A project can have up to ' + n + ' colors.',
  copyTooMany: n => 'Not copied: the project would have more than ' + n + ' colors.',
  rows: 'Rows', cols: 'Columns', sizeHint: 'Up to 50 × 50',
  incCount: 'Number of increases', decCount: 'Number of decreases', interval: 'Every n-th round (2 or more)',
  spacing: 'Spacing', spacings: { none: 'None', rounds: 'By rounds', stitches: 'By stitches' }, gaps: 'Stitches between',
  gapsHint: 'For example 6, 4x7: after 6 stitches, then four times after 7',
  gapsSummary: (n, type, stitches) => n + ' ' + (n === 1 ? { Increases: 'increase', Decreases: 'decrease' }[type] : T.units[type]) +
    ' per repeat, ' + stitches + (stitches === 1 ? ' stitch' : ' stitches') + ' between them',
  gapsFit: (used, all) => used === all ? 'Fits the ' + all + ' stitches exactly.'
    : used < all ? 'Uses ' + used + ' of the ' + all + ' stitches, ' + (all - used) + ' left over.'
    : 'Needs ' + used + ' stitches, but there are only ' + all + '.',
  stitchesAfter: 'Stitches after this step (optional)',
  stitchesWorkedOut: (before, after) => T.stitches(before) + ' before this step, ' + after + ' after it. Enter a number only if that is wrong.',
  stitchesBefore: n => T.stitches(n) + ' before this step. Enter how many there are after it to keep counting.',
  stitchesTooFew: n => 'There are only ' + T.stitches(n) + ' before this step.',
  stitchesUnknown: 'Not known before this step. Enter how many there are after it to count from here.',
  gapsRepeats: n => n + (n === 1 ? ' repeat' : ' repeats'),
  gapsUneven: n => "The total isn't a multiple of " + n + ', so the last repeat is cut short.',
  incPattern: 'Increase pattern (optional)', decPattern: 'Decrease pattern (optional)',
  stitchCount: 'Stitch count', method: 'Method (optional)', needle: 'Needle size (optional)',
  stepDescription: 'Description (optional)', rowPattern: 'Pattern',
  trackCm: 'Track length in centimeters', targetCm: 'Target length (cm)', repeats: 'Repeats', targetRows: 'Target rows',
  grid: 'Pattern grid',
  gridNeedsSize: 'Enter the rows and columns to see the grid.',
  gridLoss: 'This removes the pattern grid.',
  gridCrop: 'Discard part of the grid? This change removes painted cells or guide lines from the grid.',
  save: 'Save', cancel: 'Cancel', saving: 'Saving…', saved: 'Saved.', reload: 'Reload',
  discard: 'Discard your changes?',
  changed: 'This project was changed on the phone. Reload it to see the changes; your edits here are lost.',
  gone: 'This project was deleted on the phone.',
  checkStep: "Check this step's fields.", checkFields: 'Check the marked fields.',
  tooLarge: 'This project is too large to save.'
};

$('navCounter').textContent = TP.counter;
$('navProjects').textContent = TP.projects;

function setNav(current) {
  if (current === 'counter') $('navCounter').setAttribute('aria-current', 'page'); else $('navCounter').removeAttribute('aria-current');
  if (current === 'projects') $('navProjects').setAttribute('aria-current', 'page'); else $('navProjects').removeAttribute('aria-current');
}

function showCounter() {
  leaveEditor();
  view = 'counter';
  setNav('counter');
  $('title').textContent = T.title;
  $('content').replaceChildren();
  last = '';
  refresh('/api/state');
}

// Numbers the list loads, so an answer that arrives after a newer load started is dropped.
let listLoads = 0;

async function showProjects() {
  leaveEditor();
  view = 'projects';
  setNav('projects');
  $('title').textContent = TP.projects;
  const content = $('content');
  content.replaceChildren();
  show('');
  const load = ++listLoads;
  let data;
  try {
    data = await call('/api/projects');
  } catch (e) {
    if (view === 'projects' && load === listLoads) show(T.offline);
    return;
  }
  // The PIN form is shown, or the user moved on while the list loaded.
  if (!data || view !== 'projects' || load !== listLoads) return;
  show('');
  const list = el('div');
  const add = el('button', 'newbtn', TP.newProject);
  add.type = 'button';
  add.onclick = () => { location.hash = '#new'; };
  list.append(add);
  const projects = data.projects || [];
  if (!projects.length) list.append(el('p', 'empty', TP.empty));
  for (const p of projects) {
    const row = el('a', 'prow');
    row.href = '#project/' + p.id;
    row.append(el('span', 'pname', p.name));
    const meta = [TP.status[p.status] || p.status];
    meta.push(TP.size(p.parts, p.steps));
    row.append(el('span', 'pmeta', meta.join(' · ')));
    list.append(row);
  }
  content.replaceChildren(list);
}

// ---- The editor ----
// The project being edited: its fields as the inputs hold them, plus what the view needs (open steps, messages).
let ed = null;
let editorLoads = 0;
let nextKey = 1;
const STEP_TYPES = ['CastOn', 'Increases', 'Decreases', 'PlainRows', 'Pattern', 'Special'];
const ROW_PATTERNS = ['AllKnit', 'AllPurl', 'Ribbing1x1', 'Ribbing2x2'];
const MAX_PATTERN_SIZE = 50, MAX_PART_COUNT = 9;

const text = v => v === null || v === undefined ? '' : String(v);
// A whole number as the app's number fields take it (digits only), or null.
const int = t => /^\d+$/.test(t) ? Number(t) : null;
// Millimeters as the centimeter text the app edits ("2.5"), and back; the text keeps a dot inside the page.
const mmText = mm => mm % 10 === 0 ? String(mm / 10) : Math.floor(mm / 10) + '.' + (mm % 10);
function textMm(t) {
  if (!/^\d*(\.\d*)?$/.test(t) || !/\d/.test(t)) return null;
  const [whole, fraction = ''] = t.split('.');
  return Number(whole || 0) * 10 + Number(fraction[0] || 0);
}
// The stitches before each increase or decrease of one repeat, read from text such as "6, 4x7", or null; as parseShapingGaps in the app.
function parseGaps(t) {
  const gaps = [];
  for (const item of t.split(',')) {
    const match = /^(?:(\d{1,3})\s*[x×*]\s*)?(\d{1,3})$/i.exec(item.trim());
    if (!match) return null;
    const times = Number(match[1] || 1);
    if (times < 1 || gaps.length + times > 500) return null;
    for (let i = 0; i < times; i++) gaps.push(Number(match[2]));
  }
  return gaps;
}
const cmShown = t => t.replace('.', T.decimal);

// A step as the form edits it; a step of the server's JSON, or a new one without an id.
function formStep(s) {
  return {
    k: nextKey++, id: s.id ?? null, name: s.name || '', type: s.type || 'PlainRows', colorIds: s.colorIds || [],
    targetRows: text(s.targetRows), stitchCount: text(s.stitchCount), method: text(s.method), needleSize: text(s.needleSize),
    description: text(s.description), shapingCount: text(s.shapingCount), pattern: text(s.pattern),
    shapingInterval: text(s.shapingInterval), shapingGaps: text(s.shapingGaps),
    stitchesAfter: text(s.stitchesAfter),
    // Which of the two the form shows and saves.
    spacing: s.shapingGaps ? 'stitches' : s.shapingInterval ? 'rounds' : 'none', rowPattern: s.rowPattern || 'AllKnit',
    patternRows: text(s.patternRows), patternColumns: text(s.patternColumns),
    // Like the app's form: one repeat to start with.
    patternRepeats: s.patternRepeats == null ? '1' : String(s.patternRepeats),
    trackInCm: !!s.trackInCm, cm: s.targetMm ? mmText(s.targetMm) : '',
    // The grid as last painted, at its own size; shown and saved fitted to the size in the fields.
    grid: s.grid || null,
    // The grid as loaded, the grid editor's state, and whether the step's grid was changed in the browser.
    loadedGrid: s.grid || null, gridUi: {}, gridEditing: false, gridEdited: false
  };
}

const formPart = p => ({ k: nextKey++, id: p.id ?? null, name: p.name || '', count: p.count || 1, steps: (p.steps || []).map(formStep) });

function stepBody(s) {
  const body = {
    id: s.id, name: s.name, type: s.type, colorIds: s.colorIds, targetRows: int(s.targetRows), stitchCount: int(s.stitchCount),
    method: s.method, needleSize: s.needleSize, description: s.description, shapingCount: int(s.shapingCount),
    pattern: s.pattern, shapingInterval: s.spacing === 'rounds' ? int(s.shapingInterval) : null,
    shapingGaps: s.spacing === 'stitches' ? s.shapingGaps : null, stitchesAfter: int(s.stitchesAfter), rowPattern: s.rowPattern,
    patternRows: int(s.patternRows), patternColumns: int(s.patternColumns), patternRepeats: int(s.patternRepeats),
    trackInCm: s.trackInCm, targetMm: textMm(s.cm)
  };
  const sent = sentGrid(s);
  if (sent) {
    const g = withoutUnusedColors(sent);
    body.grid = { rows: g.rows, cols: g.cols, stitches: g.stitches, colors: g.colors, colorIds: g.colorIds, guides: g.guides || [] };
  }
  return body;
}

// The grid a save sends for the step, fitted to the size in the fields: a new step's grid, and an existing step's only
// when it was painted in the browser and differs from the stored one, so a save without painting sends none.
function sentGrid(s) {
  if (s.type !== 'Pattern' || !s.grid) return null;
  const rows = int(s.patternRows), cols = int(s.patternColumns);
  const valid = rows >= 1 && rows <= MAX_PATTERN_SIZE && cols >= 1 && cols <= MAX_PATTERN_SIZE;
  const fit = g => valid ? resizeGrid(g, rows, cols) : g;
  if (s.id === null) return fit(s.grid);
  if (!s.gridEdited) return null;
  return valid ? gridToSend(s.grid, s.loadedGrid, rows, cols) : gridToSend(s.grid, s.loadedGrid);
}

const projectBody = e => ({
  id: e.id, revision: e.revision, name: e.name, description: e.description,
  colors: e.colors.map(c => ({ id: c.id, name: c.name, role: (c.role || '').trim() || null })),
  parts: e.parts.map(p => ({ id: p.id, name: e.showParts ? p.name : '', count: p.count, steps: p.steps.map(stepBody) }))
});

const isDirty = () => !!ed && !ed.discarded && JSON.stringify(projectBody(ed)) !== ed.base;

// The editor's state for a project of the server, or for a new one when data is null.
function editorState(data, hash) {
  const parts = data ? data.parts.map(formPart) : [];
  if (!parts.length) parts.push(formPart({}));
  const onePiece = parts.length === 1 && !parts[0].name.trim() && parts[0].count === 1;
  const state = {
    hash, id: data ? data.id : null, revision: data ? data.revision : null,
    name: data ? data.name : '', description: data ? data.description || '' : '', parts,
    // The project's colors, which the steps and grids refer to: [{ id, name, role, shade }], added ones with negative ids.
    colors: data ? data.colors || [] : [], onColors: [], onStitches: [],
    showParts: !onePiece, open: new Set(), marked: null, nameTouched: !!data,
    msg: null, saving: false, retry: false, copy: null, discarded: false
  };
  state.base = JSON.stringify(projectBody(state));
  return state;
}

// What the phone's form would refuse, as the names of the fields to mark; the server checks the same.
function stepErrors(s) {
  const bad = [];
  if (!s.name.trim()) bad.push('name');
  const positive = t => int(t) > 0;
  const length = () => s.trackInCm ? textMm(s.cm) > 0 : null;
  switch (s.type) {
    case 'Pattern': {
      const size = t => int(t) >= 1 && int(t) <= MAX_PATTERN_SIZE;
      if (!size(s.patternRows)) bad.push('patternRows');
      if (!size(s.patternColumns)) bad.push('patternColumns');
      if (s.trackInCm ? !length() : !positive(s.patternRepeats)) bad.push(s.trackInCm ? 'cm' : 'patternRepeats');
      break;
    }
    case 'Increases': case 'Decreases':
      if (!positive(s.shapingCount)) bad.push('shapingCount');
      if (s.spacing === 'rounds' && !(int(s.shapingInterval) >= 2)) bad.push('shapingInterval');
      if (s.spacing === 'stitches' && !parseGaps(s.shapingGaps)) bad.push('shapingGaps');
      break;
    case 'CastOn': if (!positive(s.stitchCount)) bad.push('stitchCount'); break;
    case 'Special': break;
    default: if (s.trackInCm ? !length() : !positive(s.targetRows)) bad.push(s.trackInCm ? 'cm' : 'targetRows');
  }
  return bad;
}

const partNameMissing = p => ed.showParts && ed.parts.length > 1 && !p.name.trim();

// The step's amount and details in one line, like the counter page's detailLine.
function stepSummary(s) {
  const details = [];
  const mm = textMm(s.cm), cm = mm > 0 ? cmShown(mmText(mm)) + ' ' + T.cm : null;
  const amount = (value, unit) => int(value) > 0 ? value + ' ' + unit : null;
  if (s.type === 'CastOn') details.push(amount(s.stitchCount, T.units.CastOn), s.method.trim(), s.needleSize.trim());
  else if (s.type === 'Increases' || s.type === 'Decreases') {
    const spacing = s.spacing === 'rounds' && int(s.shapingInterval) >= 2 ? T.everyValue(int(s.shapingInterval))
      : s.spacing === 'stitches' && parseGaps(s.shapingGaps) ? T.gapsValue(s.shapingGaps.trim()) : null;
    details.push(amount(s.shapingCount, T.units[s.type]), spacing, s.pattern.trim());
  } else if (s.type === 'PlainRows') details.push(s.trackInCm ? cm : amount(s.targetRows, T.units.PlainRows));
  else if (s.type === 'Pattern') {
    details.push(s.patternRows && s.patternColumns ? s.patternRows + ' × ' + s.patternColumns : null,
      s.trackInCm ? cm : amount(s.patternRepeats, T.units.Pattern));
  } else details.push(s.description.trim().split('\n')[0]);
  return [T.types[s.type], s.type === 'CastOn' ? null : stitchChange(stitchesOf(s), s.type), detailLine({
    rowPattern: s.type === 'PlainRows' ? s.rowPattern : null, details: details.map(v => ({ v })), color: ed.colors.filter(c => s.colorIds.includes(c.id)).map(colorLabel).join(' / ')
  }, true)].filter(Boolean).join(' · ');
}

// What patternGrid draws for the step at its entered size, without finished rows; null while the size is not valid.
function shownGrid(s) {
  const rows = int(s.patternRows), cols = int(s.patternColumns);
  if (!(rows >= 1 && rows <= MAX_PATTERN_SIZE && cols >= 1 && cols <= MAX_PATTERN_SIZE)) return null;
  const g = s.grid;
  if (!g) return { rows, cols, row: 0 };
  return {
    rows, cols, row: 0, customColors: g.colorIds.map(id => (ed.colors.find(c => c.id === id) || { shade: null }).shade),
    stitches: resizeCells(g.stitches, g.rows, g.cols, rows, cols), colors: resizeCells(g.colors, g.rows, g.cols, rows, cols),
    guides: resizeGuides(g.guides, g.rows, g.cols, rows, cols)
  };
}

// The stitches on the needles before and after each of a part's steps, null where not known; as stitchCounts in the app.
// With the step own given, what is entered for the stitches after it is left out.
function stitchCounts(steps, own) {
  let stitches = null, castOn = false;
  return steps.map(s => {
    const before = stitches, count = int(s.shapingCount);
    let after = s === own ? null : int(s.stitchesAfter);
    if (after === null) {
      if (s.type === 'CastOn') after = !castOn || before === 0 ? int(s.stitchCount) : null;
      else if (s.type === 'Increases') after = before === null || !count ? null : before + count;
      else if (s.type === 'Decreases') after = before === null || !count || count > before ? null : before - count;
      else if (s.type === 'PlainRows') after = before;
      else if (s.type === 'Pattern') {
        const g = shownGrid(s), cells = [...(g && g.stitches || '')].map(c => parseInt(c, 36));
        const number = list => cells.filter(v => list.includes(v)).length;
        after = !cells.includes(12) && number([4, 8, 9]) === number([5, 6]) ? before : null;
      }
    }
    if (s.type === 'CastOn' || after !== null) castOn = true;
    stitches = after;
    return { before, after };
  });
}
function stitchesOf(s, own) {
  const part = ed.parts.find(p => p.steps.includes(s));
  return part ? stitchCounts(part.steps, own ? s : null)[part.steps.indexOf(s)] : { before: null, after: null };
}

const painted = g => !!g && contentCount(g) > 0;

function leaveEditor() {
  ed = null;
  document.body.classList.remove('editing');
  // The counter page widens its column again when it draws its grids, and brings back focus mode if it is on.
  pageWidth(null);
  document.body.classList.remove('focus');
  keepAwake(false);
}

// Entry point for the editor: id is a project's id, or null for a new project.
async function openEditor(id) {
  const hash = id === null ? '#new' : '#project/' + id;
  if (view === 'editor' && ed && ed.hash === hash) {
    // The PIN was entered again: keep the edits, and send the save the PIN form interrupted.
    $('pinForm').hidden = true;
    show('');
    renderEditor();
    if (ed.retry) saveProject();
    return;
  }
  view = 'editor';
  setNav(null);
  document.body.classList.add('editing');
  ed = null;
  $('title').textContent = id === null ? TP.newProject : TP.editProject;
  $('content').replaceChildren();
  show('');
  const load = ++editorLoads;
  if (id === null) {
    ed = editorState(null, hash);
    renderEditor();
    focusKey('name');
    return;
  }
  let data;
  try {
    data = await call('/api/project?id=' + id);
  } catch (e) {
    if (view === 'editor' && load === editorLoads) show(e.message === '404' ? TP.gone : T.offline);
    return;
  }
  if (!data || view !== 'editor' || load !== editorLoads) return;
  ed = editorState(data, hash);
  renderEditor();
}

function focusKey(key, selection) {
  const e = document.querySelector('[data-f="' + key + '"]');
  if (!e || e.disabled) return false;
  e.focus();
  if (selection) try { e.setSelectionRange(selection[0], selection[1]); } catch (err) {}
  return true;
}

// Draws the whole editor again, keeping the focus on the element with the same key.
function renderEditor(focus) {
  if (!ed) return;
  const active = document.activeElement;
  const key = focus || (active && active.dataset ? active.dataset.f : null);
  let selection = null;
  if (!focus && key) try { if (typeof active.selectionStart === 'number') selection = [active.selectionStart, active.selectionEnd]; } catch (err) {}
  ed.onColors = [];
  ed.onStitches = [];
  const root = el('div', 'ed');
  root.append(projectFields(), colorsView(), partsView(), saveBar());
  $('content').replaceChildren(root);
  freeze(ed.saving);
  if (key && !focusKey(key, selection)) {
    // A button that got disabled, like moving the first step up: stay on its step or part.
    const owner = /^([sp]\d+)-/.exec(key);
    if (owner) focusKey(owner[1] + (owner[1][0] === 's' ? '-head' : '-name')) || focusKey(owner[1] + '-add');
  }
}

function field(label, input, className) {
  const wrap = el('label', 'fld' + (className ? ' ' + className : ''));
  wrap.append(el('span', '', label), input);
  return wrap;
}

function textInput(value, key, oninput, multiline) {
  const input = el(multiline ? 'textarea' : 'input');
  if (!multiline) input.type = 'text';
  input.value = value;
  input.dataset.f = key;
  input.oninput = () => oninput(input);
  return input;
}

const markBad = (input, bad) => {
  input.classList.toggle('bad', bad);
  if (bad) input.setAttribute('aria-invalid', 'true'); else input.removeAttribute('aria-invalid');
};

function projectFields() {
  const box = el('section', 'edhead');
  const name = textInput(ed.name, 'name', input => {
    ed.name = input.value;
    ed.nameTouched = true;
    markBad(input, !ed.name.trim());
    edited();
  });
  name.autocomplete = 'off';
  markBad(name, ed.nameTouched && !ed.name.trim());
  const description = textInput(ed.description, 'description', input => { ed.description = input.value; edited(); }, true);
  description.rows = 2;
  box.append(field(TP.name, name), field(TP.description, description));
  return box;
}

// ---- The project's colors ----
// Names that differ only in case or spaces are the same color, as on the phone.
const colorKey = name => name.trim().toLowerCase().replace(/\s+/g, ' ');
const colorBad = c => !c.name.trim() || ed.colors.some(o => o !== c && colorKey(o.name) === colorKey(c.name));
// Whether another color than c already has this role, what the instructions call a color. Blank is none.
const roleTaken = (role, c, colors = ed.colors) => !!(role || '').trim() && colors.some(o => o !== c && colorKey(o.role || '') === colorKey(role));

// The shades the app has by color key, once they are loaded.
let knownShades = null;
const shadeOf = name => (knownShades && knownShades.get(colorKey(name))) || null;

// Loads the shades for the colors added and renamed here, which the phone has not seen yet, and the suggestions.
function loadShades() {
  if (knownShades) return;
  yarnColors().then(list => {
    if (!list.length || knownShades) return;
    knownShades = new Map(list.map(c => [c.name, c.shade]));
    const names = el('datalist');
    names.id = 'yarnColorNames';
    for (const c of list) names.append(new Option(c.name));
    document.body.append(names);
    if (!ed) return;
    for (const c of ed.colors) c.shade = shadeOf(c.name);
    renderEditor();
  });
}

// The ids the project has for colors of another project or copied cells, by name. The ones it lacks are added, unless dry, with
// their role if no color has it yet.
// Null, with nothing added, when they would be too many.
function adoptColors(colors, dry) {
  const list = ed.colors.slice();
  const ids = colors.map(color => {
    let own = list.find(c => colorKey(c.name) === colorKey(color.name));
    if (!own) {
      own = { id: newColorId(list), name: color.name, role: roleTaken(color.role, null, list) ? null : color.role || null, shade: color.shade };
      list.push(own);
    }
    return own.id;
  });
  if (list.length > ed.colors.length && list.length > GRID_CONST.MAX_COLORS) return null;
  if (!dry) ed.colors = list;
  return ids;
}

const newColorId = colors => Math.min(0, ...colors.map(c => c.id)) - 1;

const usesColor = (s, id) => s.colorIds.includes(id) || (!!s.grid && usedColors(s.grid).includes(id));

// Takes the color off the project, its steps and their grids, also in the grids' undo steps.
function dropColor(id) {
  const drop = g => g && mapGridColors(g, other => other === id ? null : other);
  ed.colors = ed.colors.filter(c => c.id !== id);
  for (const p of ed.parts) for (const s of p.steps) {
    s.colorIds = s.colorIds.filter(other => other !== id);
    s.grid = drop(s.grid);
    s.loadedGrid = drop(s.loadedGrid);
    if (!s.gridUi.history) continue;
    s.gridUi.history.states = s.gridUi.history.states.map(drop);
    s.gridUi.base = drop(s.gridUi.base);
    s.gridUi.replace = s.gridUi.importing = null;
  }
}

function colorsView() {
  loadShades();
  const box = el('section', 'edcolors');
  box.append(el('h2', '', TP.colors));
  const list = el('div', 'clrs'), marks = [];
  const remark = () => marks.forEach(mark => mark());
  for (const c of ed.colors) {
    const row = el('div', 'clr'), place = el('span', 'place');
    const ball = () => {
      place.replaceChildren();
      if (c.shade) { const b = yarnBall(c.shade); b.className = 'ball plain'; place.append(b); }
      place.title = c.shade ? '' : TP.noShade;
    };
    ball();
    const name = textInput(c.name, 'c' + c.id + '-name', input => {
      c.name = input.value;
      c.shade = shadeOf(c.name);
      ball();
      remark();
      relabel();
    });
    const role = textInput(c.role || '', 'c' + c.id + '-role', input => {
      c.role = input.value;
      remark();
      relabel();
    });
    role.autocomplete = 'off';
    role.placeholder = TP.colorRole;
    role.setAttribute('aria-label', TP.colorRole);
    marks.push(() => { markBad(role, roleTaken(c.role, c)); role.title = roleTaken(c.role, c) ? TP.roleTaken : ''; });
    // The steps show the name, the role and the shade.
    const relabel = () => {
      remove.title = TP.removeColor(colorLabel(c));
      remove.setAttribute('aria-label', remove.title);
      edited();
      ed.onColors.forEach(update => update());
    };
    name.autocomplete = 'off';
    name.setAttribute('aria-label', TP.colorShade);
    name.setAttribute('list', 'yarnColorNames');
    marks.push(() => markBad(name, colorBad(c)));
    const remove = iconButton('close', TP.removeColor(colorLabel(c)), 'c' + c.id + '-remove', () => {
      const used = ed.parts.flatMap(p => p.steps).filter(s => usesColor(s, c.id)).length;
      if (used && !confirm(TP.removeColorAsk(colorLabel(c), used))) return;
      dropColor(c.id);
      edited();
      renderEditor('addColorName');
    });
    row.append(place, name, role, remove);
    list.append(row);
  }
  remark();
  if (ed.colors.length) box.append(list);
  if (ed.colors.length >= GRID_CONST.MAX_COLORS) {
    box.append(el('p', 'hint', TP.colorsFull(GRID_CONST.MAX_COLORS)));
    return box;
  }
  const form = el('form', 'clradd'), error = el('span', 'err');
  error.setAttribute('role', 'alert');
  const input = textInput('', 'addColorName', () => { error.textContent = ''; });
  input.autocomplete = 'off';
  input.placeholder = TP.colorHint;
  input.setAttribute('aria-label', TP.colorShade);
  input.setAttribute('list', 'yarnColorNames');
  const role = textInput('', 'addColorRole', () => { error.textContent = ''; });
  role.autocomplete = 'off';
  role.placeholder = TP.colorRoleHint;
  role.setAttribute('aria-label', TP.colorRole);
  const add = el('button', 'tbtn', '+ ' + TP.addColor);
  add.type = 'submit';
  add.dataset.f = 'addColor';
  form.onsubmit = e => {
    e.preventDefault();
    const typed = input.value.trim();
    if (!typed) { input.focus(); return; }
    if (ed.colors.some(c => colorKey(c.name) === colorKey(typed))) { error.textContent = TP.colorTaken; input.focus(); return; }
    if (roleTaken(role.value, null)) { error.textContent = TP.roleTaken; role.focus(); return; }
    ed.colors = ed.colors.concat({ id: newColorId(ed.colors), name: typed, role: role.value.trim() || null, shade: shadeOf(typed) });
    edited();
    renderEditor('addColorName');
  };
  form.append(input, role, add, error);
  box.append(form);
  return box;
}

// The project's colors as buttons, of which any number can be picked for the step.
function stepColors(s, onchange) {
  const wrap = el('div', 'fld wide'), picks = el('div', 'picks');
  wrap.append(el('span', '', TP.stepColors), picks);
  picks.setAttribute('role', 'group');
  picks.setAttribute('aria-label', TP.stepColors);
  const draw = () => {
    picks.replaceChildren();
    if (!ed.colors.length) picks.append(el('p', 'hint', TP.stepColorsEmpty));
    for (const c of ed.colors) {
      const b = el('button', 'pick');
      b.type = 'button';
      b.dataset.f = 's' + s.k + '-color' + c.id;
      b.setAttribute('aria-pressed', s.colorIds.includes(c.id));
      if (c.shade) { const dot = el('i', 'swatch'); dot.style.background = c.shade; b.append(dot); }
      b.append(el('span', '', colorLabel(c)));
      b.onclick = () => {
        const on = !s.colorIds.includes(c.id);
        s.colorIds = ed.colors.map(o => o.id).filter(id => id === c.id ? on : s.colorIds.includes(id));
        b.setAttribute('aria-pressed', on);
        onchange();
      };
      picks.append(b);
    }
  };
  draw();
  ed.onColors.push(draw);
  return wrap;
}

// The Material icons of the app's form buttons.
const GLYPHS = {
  up: 'M7.41 15.41L12 10.83l4.59 4.58L18 14l-6-6-6 6z',
  down: 'M7.41 8.59L12 13.17l4.59-4.58L18 10l-6 6-6-6 1.41-1.41z',
  close: 'M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z',
  less: 'M19 13H5v-2h14v2z',
  more: 'M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z'
};

function iconButton(glyph, aria, key, onclick, disabled) {
  const b = el('button', 'ibtn');
  const svg = svgEl('svg', { viewBox: '0 0 24 24', 'aria-hidden': 'true' });
  svg.append(svgEl('path', { d: GLYPHS[glyph], fill: 'currentColor' }));
  b.append(svg);
  b.type = 'button';
  b.setAttribute('aria-label', aria);
  b.title = aria;
  b.dataset.f = key;
  b.disabled = !!disabled;
  b.onclick = onclick;
  return b;
}

function textButton(label, key, onclick, className) {
  const b = el('button', 'tbtn' + (className ? ' ' + className : ''), label);
  b.type = 'button';
  b.dataset.f = key;
  b.onclick = onclick;
  return b;
}

const partLabel = (p, i) => p.name.trim() || TP.unnamedPart + ' ' + (i + 1);

function partsView() {
  const box = el('section', 'edparts');
  box.append(el('h2', '', ed.showParts ? TP.parts : TP.steps));
  const grid = el('div', 'eparts' + (ed.showParts ? ' split' : ''));
  ed.parts.forEach((p, i) => grid.append(partView(p, i)));
  box.append(grid);
  if (ed.showParts) {
    box.append(textButton('+ ' + TP.addPart, 'addPart', () => {
      const part = formPart({});
      ed.parts.push(part);
      edited();
      renderEditor('p' + part.k + '-name');
    }));
  } else {
    box.append(textButton(TP.divide, 'divide', () => {
      ed.showParts = true;
      renderEditor('p' + ed.parts[0].k + '-name');
    }));
  }
  return box;
}

function partView(p, i) {
  const section = el('section', 'epart');
  if (ed.showParts) {
    const head = el('div', 'phead');
    const name = textInput(p.name, 'p' + p.k + '-name', input => {
      p.name = input.value;
      edited();
      // Every part's mark depends on the others only through their count, so only this one changes.
      markBad(input, partNameMissing(p));
      error.hidden = !partNameMissing(p);
      for (const select of document.querySelectorAll('select.emove')) {
        const option = [...select.options].find(o => o.value === String(p.k));
        if (option) option.textContent = partLabel(p, i);
      }
    });
    name.autocomplete = 'off';
    markBad(name, partNameMissing(p));
    const error = el('span', 'err', TP.partNameRequired);
    error.hidden = !partNameMissing(p);
    const nameField = field(TP.partName, name, 'pname');
    nameField.append(error);
    const count = el('div', 'pcount');
    count.append(
      iconButton('less', TP.fewer, 'p' + p.k + '-less', () => { p.count--; edited(); renderEditor(); }, p.count <= 1),
      el('span', '', TP.partCount(p.count)),
      iconButton('more', TP.more, 'p' + p.k + '-more', () => { p.count++; edited(); renderEditor(); }, p.count >= MAX_PART_COUNT));
    const tools = el('div', 'ptools');
    tools.append(
      iconButton('up', TP.partUp, 'p' + p.k + '-up', () => { moveItem(ed.parts, i, i - 1); edited(); renderEditor(); }, i === 0),
      iconButton('down', TP.partDown, 'p' + p.k + '-down', () => { moveItem(ed.parts, i, i + 1); edited(); renderEditor(); }, i === ed.parts.length - 1),
      // The last part stays: every project has one to hold its steps.
      iconButton('close', TP.removePart, 'p' + p.k + '-remove', () => {
        if (p.steps.length && !confirm(TP.removePartAsk)) return;
        ed.parts.splice(i, 1);
        if (ed.copy && ed.copy.part === p.k) ed.copy = null;
        edited();
        const next = ed.parts[Math.min(i, ed.parts.length - 1)];
        renderEditor('p' + next.k + '-name');
      }, ed.parts.length <= 1));
    head.append(nameField, count, tools);
    section.append(head);
  }
  const list = el('div', 'esteps');
  p.steps.forEach((s, j) => list.append(stepView(p, s, j)));
  section.append(list);
  const add = el('div', 'padd');
  add.append(
    textButton('+ ' + TP.addStep, 'p' + p.k + '-add', () => addStep(p, p.steps.length)),
    textButton(TP.copySteps, 'p' + p.k + '-copy', () => openCopy(p)));
  section.append(add);
  if (ed.copy && ed.copy.part === p.k) section.append(copyPanel(p));
  return section;
}

function moveItem(list, from, to) {
  list.splice(to, 0, list.splice(from, 1)[0]);
}

// Adds a step at the index and opens it; the step it was added from by Enter closes, so the part stays easy to read.
function addStep(p, at, from) {
  const s = formStep({ name: TP.defaultStep(at + 1), type: 'PlainRows' });
  if (from) ed.open.delete(from.k);
  p.steps.splice(at, 0, s);
  ed.open.add(s.k);
  edited();
  renderEditor('s' + s.k + '-name');
  const name = document.querySelector('[data-f="s' + s.k + '-name"]');
  if (name) { name.select(); name.scrollIntoView({ block: 'nearest' }); }
}

function stepView(p, s, j) {
  const row = el('div', 'erow');
  const isOpen = ed.open.has(s.k);
  row.classList.toggle('open', isOpen);
  row.classList.toggle('marked', ed.marked === s.k);
  const head = el('div', 'ehead');
  const main = el('div', 'emain');
  main.tabIndex = 0;
  main.setAttribute('role', 'button');
  main.setAttribute('aria-expanded', isOpen);
  main.dataset.f = 's' + s.k + '-head';
  const toggle = () => {
    if (isOpen) ed.open.delete(s.k); else ed.open.add(s.k);
    renderEditor('s' + s.k + '-head');
  };
  main.onclick = toggle;
  main.onkeydown = e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); toggle(); } };
  const name = el('span', 'name');
  const title = el('b', '', s.name.trim() || ' ');
  const summary = el('small', '', stepSummary(s));
  const flag = el('span', 'flag', '!');
  flag.title = TP.stepInvalid;
  flag.setAttribute('aria-label', TP.stepInvalid);
  name.append(title, summary);
  main.append(typeIcon(s.type), name, flag);
  head.append(main);

  const at = () => p.steps.indexOf(s);
  head.append(
    iconButton('up', TP.stepUp, 's' + s.k + '-up', () => { moveItem(p.steps, at(), at() - 1); edited(); renderEditor(); }, j === 0),
    iconButton('down', TP.stepDown, 's' + s.k + '-down', () => { moveItem(p.steps, at(), at() + 1); edited(); renderEditor(); }, j === p.steps.length - 1));
  if (ed.showParts && ed.parts.length > 1) head.append(moveSelect(p, s));
  head.append(iconButton('close', TP.removeStep, 's' + s.k + '-remove', () => {
    const index = at();
    p.steps.splice(index, 1);
    ed.open.delete(s.k);
    edited();
    const next = p.steps[Math.min(index, p.steps.length - 1)];
    renderEditor(next ? 's' + next.k + '-head' : 'p' + p.k + '-add');
  }));
  row.append(head);

  // Updates what depends on the fields without drawing the step again, so typing keeps its place.
  const marks = {};
  const update = () => {
    title.textContent = s.name.trim() || ' ';
    summary.textContent = stepSummary(s);
    const bad = stepErrors(s);
    row.classList.toggle('invalid', bad.length > 0);
    flag.hidden = !bad.length;
    for (const key in marks) markBad(marks[key], bad.includes(key));
  };
  if (isOpen) row.append(stepFields(p, s, marks, update));
  update();
  ed.onColors.push(update);
  ed.onStitches.push(update);
  return row;
}

// The select that moves a step to the end of another part. Arrow keys only pick the part; Enter or a click moves it.
function moveSelect(p, s) {
  const select = el('select', 'emove');
  select.dataset.f = 's' + s.k + '-move';
  select.setAttribute('aria-label', TP.moveTo);
  select.title = TP.moveTo;
  const placeholder = new Option(TP.moveTo, '', true, true);
  placeholder.disabled = true;
  select.append(placeholder);
  ed.parts.forEach((q, i) => { if (q !== p) select.append(new Option(partLabel(q, i), String(q.k))); });
  let arrowed = false;
  const move = () => {
    const target = ed.parts.find(q => String(q.k) === select.value);
    if (!target) return;
    p.steps.splice(p.steps.indexOf(s), 1);
    target.steps.push(s);
    edited();
    renderEditor('s' + s.k + '-head');
    const moved = document.querySelector('[data-f="s' + s.k + '-head"]');
    if (moved) moved.scrollIntoView({ block: 'nearest' });
  };
  select.onkeydown = e => {
    if (/^(Arrow|Home|End|Page)/.test(e.key) && !e.altKey) { arrowed = true; setTimeout(() => { arrowed = false; }); }
    if (e.key === 'Enter' && select.value) { e.preventDefault(); move(); }
  };
  select.onchange = () => { if (!arrowed) move(); };
  select.onblur = () => { select.value = ''; };
  return select;
}

function stepFields(p, s, marks, update) {
  const box = el('div', 'efields');
  const k = 's' + s.k + '-';
  // What the form understood of the stitches between increases or decreases.
  const gapsHint = el('p', 'hint wide'), stitchesHint = el('p', 'hint wide');
  const showGaps = () => {
    const gaps = parseGaps(s.shapingGaps), count = int(s.shapingCount);
    if (!gaps) { gapsHint.textContent = TP.gapsHint; return; }
    const summary = TP.gapsSummary(gaps.length, s.type, gaps.reduce((a, b) => a + b, 0));
    gapsHint.textContent = !count ? summary : count % gaps.length === 0 ? summary + ' · ' + TP.gapsRepeats(count / gaps.length)
      : summary + '. ' + TP.gapsUneven(gaps.length);
    const { before } = stitchesOf(s), entered = int(s.stitchesAfter);
    if (!count || before === null) return;
    // Decreases knit together one stitch more than they take away, which is one unless the stitches entered say otherwise.
    const gone = entered === null ? 0 : before - entered, removed = gone > 0 && gone % count === 0 ? gone / count : 1;
    let used = s.type === 'Decreases' ? count * (removed + 1) : 0;
    for (let i = 0; i < count; i++) used += gaps[i % gaps.length];
    gapsHint.append(el('br'), TP.gapsFit(used, before));
  };
  const showStitches = () => {
    const { before, after } = stitchesOf(s, true);
    stitchesHint.textContent = before === null ? TP.stitchesUnknown
      : s.type === 'Decreases' && int(s.shapingCount) > before ? TP.stitchesTooFew(before)
      : after === null ? TP.stitchesBefore(before) : TP.stitchesWorkedOut(before, after);
  };
  // Steps after this one start with its stitches, so all that show them follow.
  const changed = () => { edited(); ed.onStitches.forEach(f => f()); };
  const textField = (label, prop, className, multiline) => {
    const input = textInput(s[prop], k + prop, i => { s[prop] = i.value; changed(); }, multiline);
    marks[prop] = input;
    return field(label, input, className);
  };
  const numberField = (label, prop, className) => {
    const input = textInput(s[prop], k + prop, i => {
      // Digits only, at most five, as in the app.
      const value = i.value.replace(/\D/g, '').slice(0, 5);
      if (value !== i.value) i.value = value;
      s[prop] = value;
      changed();
      if (prop === 'patternRows' || prop === 'patternColumns') drawGrid();
    });
    input.inputMode = 'numeric';
    marks[prop] = input;
    return field(label, input, className);
  };
  const selectField = (label, prop, options, names, onchange) => {
    const select = el('select');
    select.dataset.f = k + prop;
    for (const o of options) select.append(new Option(names[o], o, false, o === s[prop]));
    select.onchange = () => onchange(select);
    return field(label, select);
  };

  box.append(textField(TP.stepName, 'name', 'wide'));
  box.append(selectField(TP.type, 'type', STEP_TYPES, T.types, select => {
    if (s.type === 'Pattern' && select.value !== 'Pattern' && painted(s.grid) && !confirm(TP.gridLoss)) {
      select.value = s.type;
      return;
    }
    s.type = select.value;
    edited();
    renderEditor(k + 'type');
  }));
  box.append(stepColors(s, changed));
  if (s.type === 'Pattern') {
    const size = el('div', 'size wide');
    size.append(numberField(TP.rows, 'patternRows'), el('span', 'times', '×'), numberField(TP.cols, 'patternColumns'));
    box.append(size, el('p', 'hint wide', TP.sizeHint));
  } else if (s.type === 'Increases' || s.type === 'Decreases') {
    const increases = s.type === 'Increases';
    box.append(numberField(increases ? TP.incCount : TP.decCount, 'shapingCount'),
      selectField(TP.spacing, 'spacing', ['none', 'rounds', 'stitches'], TP.spacings, select => {
        s.spacing = select.value;
        edited();
        renderEditor(k + 'spacing');
      }));
    if (s.spacing === 'rounds') box.append(numberField(TP.interval, 'shapingInterval'));
    if (s.spacing === 'stitches') {
      box.append(textField(TP.gaps, 'shapingGaps'), gapsHint);
    }
    box.append(textField(increases ? TP.incPattern : TP.decPattern, 'pattern', 'wide'));
  } else if (s.type === 'CastOn') {
    box.append(numberField(TP.stitchCount, 'stitchCount'), textField(TP.method, 'method'), textField(TP.needle, 'needleSize'));
  } else if (s.type === 'Special') {
    box.append(textField(TP.stepDescription, 'description', 'wide', true));
  } else {
    box.append(selectField(TP.rowPattern, 'rowPattern', ROW_PATTERNS, T.rowPatterns, select => {
      s.rowPattern = select.value;
      changed();
    }));
  }
  if (s.type === 'Pattern' || s.type === 'PlainRows') {
    const toggle = el('label', 'check wide');
    const box2 = el('input');
    box2.type = 'checkbox';
    box2.checked = s.trackInCm;
    box2.dataset.f = k + 'trackInCm';
    box2.onchange = () => { s.trackInCm = box2.checked; edited(); renderEditor(k + 'trackInCm'); };
    toggle.append(box2, el('span', '', TP.trackCm));
    box.append(toggle);
    if (s.trackInCm) {
      const input = textInput(cmShown(s.cm), k + 'cm', i => {
        // As the app's field: a dot or comma, at most four digits before it and one after it.
        const typed = i.value.replace(/[^\d.,]/g, '').replace(/,/g, '.');
        const whole = typed.split('.')[0].slice(0, 4), fraction = typed.includes('.') ? typed.split('.')[1].replace(/\D/g, '').slice(0, 1) : null;
        s.cm = fraction === null ? whole : whole + '.' + fraction;
        if (cmShown(s.cm) !== i.value) i.value = cmShown(s.cm);
        changed();
      });
      input.inputMode = 'decimal';
      marks.cm = input;
      box.append(field(TP.targetCm, input));
    } else if (s.type === 'Pattern') box.append(numberField(TP.repeats, 'patternRepeats'));
    else box.append(numberField(TP.targetRows, 'targetRows'));
  }
  // A cast-on that starts the part already says how many stitches there are.
  if (s.type !== 'CastOn' || p.steps[0] !== s || s.stitchesAfter) box.append(numberField(TP.stitchesAfter, 'stitchesAfter'), stitchesHint);
  const showHints = () => { showGaps(); showStitches(); };
  showHints();
  ed.onStitches.push(showHints);
  const gridBox = el('div', 'egrid wide'), colorsDrawn = ed.colors.length;
  const drawGrid = () => {
    const g = shownGrid(s);
    gridBox.replaceChildren(el('h3', '', TP.grid));
    if (!g) {
      gridBox.append(el('p', 'hint', TP.gridNeedsSize));
      return;
    }
    if (s.gridEditing) {
      const rows = int(s.patternRows), cols = int(s.patternColumns);
      // The grid as last painted, fitted to the fields; a new history starts when the size changed.
      mountGridEditor(gridBox, s.grid ? resizeGrid(s.grid, rows, cols) : emptyGrid(rows, cols), {
        ui: s.gridUi, source: s.grid, label: TP.grid, palette: () => ed.colors, adopt: adoptColors, importText: importGrid,
        copySources: () => copySources(s),
        onChange: grid => {
          const added = ed.colors.length !== colorsDrawn;
          s.grid = grid;
          s.gridEdited = true;
          edited();
          ed.onStitches.forEach(f => f());
          // A copied or imported grid brings its size, and undoing it takes it back: the fields follow the history.
          const shown = s.gridUi.history.current;
          // Pasted cells may have added colors to the project, which the whole form shows.
          if (added || shown.rows !== int(s.patternRows) || shown.cols !== int(s.patternColumns)) {
            s.patternRows = String(shown.rows);
            s.patternColumns = String(shown.cols);
            renderEditor(k + 'gridEdit');
            // The grid keeps the focus, so the undo keys go on working.
            const grid = document.querySelector('[data-f="' + k + 'gridEdit"]');
            const paint = grid && grid.closest('.egrid').querySelector('.gpaint');
            if (paint) paint.focus({ preventScroll: true });
          }
        }
      });
    } else gridBox.append(patternGrid(g));
    const buttons = el('div', 'gbtns');
    buttons.append(textButton(s.gridEditing ? TG.done : TG.edit, k + 'gridEdit', () => {
      s.gridEditing = !s.gridEditing;
      drawGrid();
      const again = gridBox.querySelector('[data-f="' + k + 'gridEdit"]');
      if (again) again.focus();
    }, s.gridEditing ? 'primary' : ''));
    gridBox.append(buttons);
  };
  if (s.type === 'Pattern') {
    drawGrid();
    ed.onColors.push(drawGrid);
    box.append(gridBox);
  }

  // Enter moves to the next field, and in the last one adds a step after this one; Ctrl+Enter adds one from any field.
  box.addEventListener('keydown', e => {
    if (e.key !== 'Enter' || e.isComposing || e.shiftKey || e.altKey) return;
    const target = e.target;
    // The grid editor's own fields keep their Enter.
    if (!target.matches('input, select, textarea') || target.closest('.gedit')) return;
    const add = e.ctrlKey || e.metaKey;
    if (target.tagName === 'TEXTAREA' && !add) return;
    const fields = [...box.querySelectorAll('input, select, textarea')];
    const i = fields.indexOf(target);
    e.preventDefault();
    if (add || i === fields.length - 1) addStep(p, p.steps.indexOf(s) + 1, s);
    else {
      // Like Tab, so typing replaces what the field holds (such as the one repeat a pattern starts with).
      fields[i + 1].focus();
      if (fields[i + 1].type === 'text') fields[i + 1].select();
    }
  });
  return box;
}

// The yarn colors the phone has a shade for, loaded once per page.
const yarnColors = loadOnce(() => call('/api/colors').then(data => data && data.colors));

// A grid file's text as the phone reads it, or null when it is not a valid grid.
async function importGrid(textValue) {
  return call('/api/grid/import', {
    method: 'POST', body: textValue, headers: { 'X-Pin': pin || '', 'Content-Type': 'text/plain; charset=utf-8' }
  });
}

// The grids a step's grid can be copied from: the other pattern steps of the project with a valid size and painted
// cells, as they are on the page now, fitted to their fields.
function copySources(target) {
  const sources = [];
  ed.parts.forEach((p, i) => p.steps.forEach(s => {
    if (s === target || s.type !== 'Pattern' || !s.grid || !shownGrid(s)) return;
    const grid = resizeGrid(s.grid, int(s.patternRows), int(s.patternColumns));
    if (!contentCount(grid)) return;
    const name = s.name.trim() || ' ';
    sources.push({ label: ed.showParts && ed.parts.length > 1 ? partLabel(p, i) + ' · ' + name : name, grid });
  }));
  return sources;
}

// Locks everything but the save bar while a save runs, so nothing typed then is lost when the saved project comes back.
function freeze(on) {
  const root = document.querySelector('.ed');
  if (!root) return;
  for (const part of root.children) if (!part.classList.contains('savebar')) part.inert = !!on;
}

// Called after every change of the project: a "Saved." message goes away with the next edit.
function edited() {
  if (ed.msg && ed.msg.saved) setMessage(null);
}

function setMessage(textValue, options) {
  ed.msg = textValue ? Object.assign({ text: textValue }, options) : null;
  const bar = document.querySelector('.savebar');
  if (bar) bar.replaceWith(saveBar());
}

function saveBar() {
  const bar = el('div', 'savebar');
  const msg = el('p', 'smsg' + (ed.msg && ed.msg.error ? ' error' : ''), ed.msg ? ed.msg.text : '');
  msg.setAttribute('role', 'status');
  bar.append(msg);
  if (ed.msg && ed.msg.reload) bar.append(textButton(TP.reload, 'reload', reloadEditor));
  bar.append(textButton(TP.cancel, 'cancel', cancelEditor));
  const save = textButton(TP.save, 'save', saveProject, 'primary');
  save.id = 'edSave';
  save.disabled = ed.saving;
  bar.append(save);
  return bar;
}

function reloadEditor() {
  const id = ed.id;
  ed.discarded = true;
  ed = null;
  if (id === null) location.hash = '#projects'; else openEditor(id);
}

function cancelEditor() {
  if (isDirty() && !confirm(TP.discard)) return;
  ed.discarded = true;
  location.hash = '#projects';
}

// Opens the step and marks it, with the message asking to check it.
function markStep(i, j) {
  const s = ed.parts[i].steps[j];
  ed.open.add(s.k);
  ed.marked = s.k;
  ed.msg = { text: TP.checkStep, error: true };
  const bad = stepErrors(s);
  renderEditor('s' + s.k + '-' + (bad[0] || 'name'));
  const row = document.querySelector('[data-f="s' + s.k + '-head"]');
  if (row) row.scrollIntoView({ block: 'center' });
}

// How many painted cells and guide lines the entered sizes of the pattern steps would cut off; the phone asks before that too.
function gridCells(state) {
  let lost = 0;
  for (const part of state.parts) for (const s of part.steps) {
    const shown = s.type === 'Pattern' && s.grid && shownGrid(s);
    if (shown) lost += Math.max(0, contentCount(s.grid) - contentCount(shown));
  }
  return lost;
}

async function saveProject() {
  if (!ed || ed.saving) return;
  ed.nameTouched = true;
  ed.marked = null;
  // What the page can tell itself first: the project's, colors' and parts' names, then the steps in order.
  const badColor = ed.colors.find(c => colorBad(c) || roleTaken(c.role, c));
  if (!ed.name.trim() || badColor || ed.parts.some(partNameMissing)) {
    ed.msg = { text: TP.checkFields, error: true };
    const part = ed.parts.find(partNameMissing);
    renderEditor(!ed.name.trim() ? 'name' : badColor ? 'c' + badColor.id + (colorBad(badColor) ? '-name' : '-role') : 'p' + part.k + '-name');
    return;
  }
  for (let i = 0; i < ed.parts.length; i++) {
    const j = ed.parts[i].steps.findIndex(s => stepErrors(s).length);
    if (j >= 0) { markStep(i, j); return; }
  }
  if (gridCells(ed) && !confirm(TP.gridCrop)) return;
  const sent = ed;
  // The Save button is drawn again and the fields are locked while the save runs; the focus goes back afterwards.
  const active = document.activeElement;
  const back = (active && active.dataset && active.dataset.f) || 'save';
  sent.saving = true;
  sent.retry = false;
  setMessage(TP.saving);
  freeze(true);
  let response, answer = null;
  try {
    response = await fetch('/api/project', {
      method: 'POST', cache: 'no-store', body: JSON.stringify(projectBody(sent)),
      headers: { 'X-Pin': pin || '', 'Content-Type': 'application/json' }
    });
    try { answer = await response.json(); } catch (e) {}
  } catch (e) {
    response = null;
  }
  sent.saving = false;
  // The user left the editor while the phone saved.
  if (ed !== sent) return;
  freeze(false);
  const status = response ? response.status : 0;
  if (status === 401) {
    sent.retry = true;
    setMessage(null);
    ask();
    return;
  }
  if (status === 200 && answer) {
    $('pinForm').hidden = true;
    saved(answer, back);
    return;
  }
  if (status === 400 && answer && Number.isInteger(answer.part) && Number.isInteger(answer.step) &&
      ed.parts[answer.part] && ed.parts[answer.part].steps[answer.step]) {
    markStep(answer.part, answer.step);
    return;
  }
  const messages = { 400: [TP.checkFields], 404: [TP.gone], 409: [TP.changed, true], 413: [TP.tooLarge] };
  const [message, reload] = messages[status] || [T.offline];
  setMessage(message, { error: true, reload: !!reload });
  if (!(reload && focusKey('reload'))) focusKey(back) || focusKey('save');
}

// Takes the saved project as the new starting point, keeping the open steps and the parts view as they were.
function saved(data, back) {
  const old = ed;
  const hash = '#project/' + data.id;
  ed = editorState(data, hash);
  ed.showParts = old.showParts || ed.showParts;
  // The grids being painted stay open, with a fresh history.
  old.parts.forEach((p, i) => p.steps.forEach((s, j) => {
    const now = ed.parts[i] && ed.parts[i].steps[j];
    if (now && old.open.has(s.k)) ed.open.add(now.k);
    if (now && s.gridEditing) now.gridEditing = true;
  }));
  ed.msg = { text: TP.saved, saved: true };
  if (location.hash !== hash) history.replaceState(null, '', hash);
  $('title').textContent = TP.editProject;
  // Steps and parts get new keys from the saved project, so only the project's own fields and Save keep the focus.
  renderEditor(back === 'save' || back === 'name' || back === 'description' ? back : 'save');
}

// ---- Copy steps from another project ----
async function openCopy(p) {
  const panel = { part: p.k, state: 'loading', projects: [], picked: new Set() };
  ed.copy = panel;
  renderEditor('copyPanel');
  const current = ed;
  try {
    const list = await call('/api/projects');
    if (!list) { if (current.copy === panel) { current.copy = null; } return; }
    const others = (list.projects || []).filter(q => q.id !== current.id && q.steps > 0);
    const loaded = await Promise.all(others.map(q => call('/api/project?id=' + q.id).catch(() => null)));
    panel.projects = loaded.filter(Boolean);
    panel.state = 'ready';
  } catch (e) {
    panel.state = 'error';
  }
  if (ed !== current || ed.copy !== panel) return;
  const first = panel.projects.length ? 'pick0' : 'copyCancel';
  renderEditor(first);
}

function copyPanel(p) {
  const panel = ed.copy;
  const box = el('section', 'copypanel');
  box.tabIndex = -1;
  box.dataset.f = 'copyPanel';
  box.append(el('h3', '', TP.copyTitle));
  box.onkeydown = e => { if (e.key === 'Escape') { ed.copy = null; renderEditor('p' + p.k + '-copy'); } };
  const steps = [];
  const error = el('p', 'err');
  error.setAttribute('role', 'alert');
  // The list scrolls inside the panel, so Copy stays close to the ticked steps.
  const list = el('div', 'clist');
  if (panel.state === 'loading') box.append(el('p', 'hint', TP.loading));
  else if (panel.state === 'error') box.append(el('p', 'hint', T.offline));
  else if (!panel.projects.length) box.append(el('p', 'hint', TP.noSources));
  const copy = textButton(TP.copy, 'copyGo', () => {
    const picked = steps.filter(({ s }) => panel.picked.has(s.id));
    // The colors the steps use come with them.
    const used = [...new Set(picked.flatMap(({ s, colors }) =>
      colors.filter(c => (s.colorIds || []).includes(c.id) || (s.grid && usedColors(s.grid).includes(c.id)))))];
    const ids = adoptColors(used, false);
    if (!ids) { error.textContent = TP.copyTooMany(GRID_CONST.MAX_COLORS); return; }
    // Every color of the phone has an id of its own, whatever its project.
    const own = new Map(used.map((c, i) => [c.id, ids[i]]));
    const added = picked.map(({ s }) => {
      const copied = formStep(s);
      copied.id = null;
      copied.colorIds = copied.colorIds.map(id => own.get(id)).filter(id => id);
      if (copied.grid) copied.grid = copied.loadedGrid = mapGridColors(copied.grid, id => own.get(id));
      return copied;
    });
    p.steps.push(...added);
    ed.copy = null;
    edited();
    renderEditor(added.length ? 's' + added[0].k + '-head' : 'p' + p.k + '-copy');
  }, 'primary');
  for (const project of panel.projects) {
    const group = el('div', 'cproject');
    group.append(el('h4', '', project.name));
    const parts = project.parts || [];
    parts.forEach((part, i) => {
      // A project in one piece lists its steps without a heading.
      if (parts.length > 1 || part.name.trim()) group.append(el('p', 'cpart', part.name.trim() || TP.unnamedPart));
      for (const s of part.steps || []) {
        const row = el('label', 'cstep');
        const check = el('input');
        check.type = 'checkbox';
        check.dataset.f = 'pick' + steps.length;
        check.checked = panel.picked.has(s.id);
        check.onchange = () => {
          if (check.checked) panel.picked.add(s.id); else panel.picked.delete(s.id);
          copy.disabled = !panel.picked.size;
        };
        const name = el('span', 'name', s.name);
        name.append(el('small', '', T.types[s.type]));
        row.append(check, typeIcon(s.type), name);
        group.append(row);
        steps.push({ s, colors: project.colors || [] });
      }
    });
    list.append(group);
  }
  if (panel.projects.length) box.append(list);
  copy.disabled = !panel.picked.size;
  const buttons = el('div', 'cbuttons');
  buttons.append(textButton(TP.cancel, 'copyCancel', () => { ed.copy = null; renderEditor('p' + p.k + '-copy'); }), copy);
  box.append(error, buttons);
  return box;
}

// ---- Views ----
function showView() {
  const hash = location.hash;
  const m = /^#project\/(\d+)$/.exec(hash);
  if (hash === '#projects') showProjects();
  else if (hash === '#new') openEditor(null);
  else if (m) openEditor(Number(m[1]));
  else showCounter();
}

window.addEventListener('hashchange', () => {
  // Leaving the editor with unsaved edits asks first; staying puts its address back.
  if (view === 'editor' && ed && location.hash !== ed.hash && isDirty() && !confirm(TP.discard)) {
    history.replaceState(null, '', ed.hash);
    return;
  }
  showView();
});
window.addEventListener('beforeunload', e => {
  if (view === 'editor' && isDirty()) { e.preventDefault(); e.returnValue = ''; }
});
// The inline script already started the counter view when the page is opened without a hash.
if (view !== 'counter') showView(); else setNav('counter');
