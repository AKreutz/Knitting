// The Projects view and the switch between the views of the page; the editor is added to openEditor later.
const TP = de ? {
  counter: 'In Arbeit', projects: 'Projekte', newProject: 'Neues Projekt',
  empty: 'Noch keine Projekte. Beginne mit Neues Projekt.',
  status: { Created: 'Erstellt', InProgress: 'In Arbeit', Finished: 'Fertig' },
  size: (parts, steps) => parts + ' Teile · ' + steps + ' Schritte'
} : {
  counter: 'In progress', projects: 'Projects', newProject: 'New project',
  empty: 'No projects yet. Start with New project.',
  status: { Created: 'Created', InProgress: 'In progress', Finished: 'Finished' },
  size: (parts, steps) => parts + ' parts · ' + steps + ' steps'
};

$('navCounter').textContent = TP.counter;
$('navProjects').textContent = TP.projects;

function setNav(current) {
  if (current === 'counter') $('navCounter').setAttribute('aria-current', 'page'); else $('navCounter').removeAttribute('aria-current');
  if (current === 'projects') $('navProjects').setAttribute('aria-current', 'page'); else $('navProjects').removeAttribute('aria-current');
}

function showCounter() {
  view = 'counter';
  setNav('counter');
  $('title').textContent = T.title;
  $('content').replaceChildren();
  last = '';
  refresh('/api/state');
}

async function showProjects() {
  view = 'projects';
  setNav('projects');
  $('title').textContent = TP.projects;
  const content = $('content');
  content.replaceChildren();
  let data;
  try {
    data = await call('/api/projects');
  } catch (e) {
    if (view === 'projects') show(T.offline);
    return;
  }
  // The PIN form is shown, or the user moved on while the list loaded.
  if (!data || view !== 'projects') return;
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
    if (p.parts > 1) meta.push(TP.size(p.parts, p.steps));
    row.append(el('span', 'pmeta', meta.join(' · ')));
    list.append(row);
  }
  content.replaceChildren(list);
}

// Entry point for the editor (filled in later): id is a project's id, or null for a new project.
function openEditor(id) {
  view = 'editor';
  setNav(null);
  $('title').textContent = TP.newProject;
  $('content').replaceChildren();
  show('');
}

function showView() {
  const hash = location.hash;
  const m = /^#project\/(\d+)$/.exec(hash);
  if (hash === '#projects') showProjects();
  else if (hash === '#new') openEditor(null);
  else if (m) openEditor(Number(m[1]));
  else showCounter();
}

window.addEventListener('hashchange', showView);
// The inline script already started the counter view when the page is opened without a hash.
if (view !== 'counter') showView(); else setNav('counter');
