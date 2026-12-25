// The workspace page: add a document, watch it being read, read it with marks, take a report, remove it.
import { h, show, icon, announce, count, clock, size } from './dom.js';
import { api, Problem } from './api.js';
import { DocumentView } from './document-view.js';
import { Panel, trouble } from './panel.js';
import { reportView, download } from './report.js';

const main = document.getElementById('main');
const bar = document.getElementById('bar');
const STAGES = [['RECEIVED', 'Received'], ['READING', 'Reading the pages'], ['STRUCTURING', 'Finding clauses and definitions'], ['CHECKING', 'Comparing every quotation']];

let workspace;
let visit = 0;           // increases whenever another screen takes over, so late answers are ignored
let open = null;         // the document on screen
let timer;

const wait = ms => new Promise(resolve => setTimeout(resolve, ms));

function screen(name, title) {
  visit += 1;
  clearInterval(timer);
  open = null;
  document.body.dataset.screen = name;
  delete document.body.dataset.view;
  document.title = `${title}: The Fine Print`;
  bar.hidden = true;
  show(bar);
  window.scrollTo(0, 0);
  return visit;
}

const problemOf = e => (e instanceof Problem ? e : (console.error(e), new Problem('PAGE', 'Something went wrong on this page', 'Reload the page. Your document is still held until it expires.')));

// ---- adding a document ------------------------------------------------------------------------------------------

async function start(problem) {
  const here = screen('start', 'Add a document');
  // A service that nobody used for a while has to start first.
  const slow = setTimeout(() => here === visit && show(main, h('div', { class: 'start' }, h('h1', null, 'Add your policy'),
    h('p', { class: 'lead', role: 'status' }, 'The service is starting. This takes a few seconds when nobody has used it for a while.'))), 700);
  try {
    workspace = await api.workspace();
  } catch (e) {
    clearTimeout(slow);
    if (here === visit) show(main, h('div', { class: 'start' }, h('h1', null, 'Add your policy'), trouble(problemOf(e)), h('button', { class: 'button', type: 'button', onclick: () => start() }, 'Try again')));
    return;
  }
  clearTimeout(slow);
  if (here !== visit) return;
  const { limits } = workspace;
  const input = h('input', { type: 'file', id: 'file', accept: 'application/pdf,.pdf', class: 'unseen', onchange: () => input.files[0] && add(input.files[0]) });
  const full = workspace.documents.length >= limits.maxDocuments;
  const drop = h('div', { class: 'drop' }, icon('M10 14V3M5.5 7.5 10 3l4.5 4.5M3 13v4h14v-4'),
    h('p', { class: 'big' }, 'Drop a PDF here'), h('p', null, 'or'),
    input, h('label', { for: 'file', class: 'button main' }, 'Choose a PDF'),
    h('p', { class: 'quiet' }, `Up to ${Math.round(limits.maxFileBytes / 1048576)} MB and ${limits.maxPages} pages. ${workspace.readsScans ? 'Scanned pages are read by text recognition, which makes mistakes.' : 'Scanned pages cannot be read here yet; they will be listed as unread.'}`));
  let depth = 0;
  drop.addEventListener('dragenter', () => { depth += 1; drop.classList.add('over'); });
  drop.addEventListener('dragleave', () => { depth -= 1; if (!depth) drop.classList.remove('over'); });
  drop.addEventListener('drop', e => {
    depth = 0;
    drop.classList.remove('over');
    const files = e.dataTransfer?.files ?? [];
    if (files.length === 1) add(files[0]);
    else start(new Problem('ONE', files.length ? 'One file at a time, please' : 'That was not a file', 'Drop a single PDF.'));
  });
  show(main, h('div', { class: 'start' },
    h('h1', { tabindex: '-1' }, 'Add your policy'),
    h('p', { class: 'lead' }, 'Findings with explanations work for Indian health insurance policies in English. Any other PDF with text can be read, searched and checked.'),
    problem && trouble(problem),
    full ? h('p', { class: 'unknown' }, `You have ${count(limits.maxDocuments, 'document')} open, the most we hold for one visitor. Remove one to add another.`) : drop,
    !full && h('p', { class: 'try' }, 'No policy at hand? ', h('button', { type: 'button', class: 'plain', onclick: sample }, 'Open the sample policy'), ', written for this project about a made-up insurer.'),
    workspace.documents.length > 0 && openDocuments(),
    h('div', { class: 'promise' }, h('h2', null, 'What happens to your file'), h('ul', null,
      h('li', null, 'It is held in memory, never written to a disk.'),
      h('li', null, `It is erased when you remove it, after ${limits.idleMinutes} minutes without use, or after ${limits.maximumMinutes / 60} hours at the latest. If the service restarts, it is gone sooner.`),
      h('li', null, 'Only this browser can open it.'),
      h('li', null, workspace.modelProvider ? `It is sent to ${workspace.modelProvider} only if you agree to that later.` : 'It is not passed on to anyone.'),
      workspace.hostedBy && h('li', null, `This site runs on ${workspace.hostedBy}, so your file travels through their computers.`)),
      h('p', { class: 'early' }, 'This is an early version. No outside specialist has checked its security yet, so think twice before adding a policy with details you would not want to risk.'))));
  main.querySelector('h1').focus({ preventScroll: true });
}

function openDocuments() {
  return h('section', { class: 'documents' }, h('h2', null, 'Open now'), h('ul', null, workspace.documents.map(d => h('li', null,
    h('button', { type: 'button', class: 'plain', onclick: () => follow(d) }, d.fileName), h('span', { class: 'quiet' }, size(d.size)),
    h('button', { type: 'button', class: 'button small', 'aria-label': `Remove ${d.fileName}`, onclick: () => remove(d) }, 'Remove')))),
    h('button', { type: 'button', class: 'plain', onclick: end }, 'Erase everything and end this session'));
}

async function sample() {
  try {
    const response = await fetch('/sample/health-policy.pdf');
    if (!response.ok) throw new Error('sample');
    await add(new File([await response.blob()], 'Sample health policy.pdf', { type: 'application/pdf' }));
  } catch {
    start(new Problem('SAMPLE', 'The sample could not be loaded', 'Please try again in a minute.'));
  }
}

async function add(file) {
  if (file.size === 0) return start(new Problem('EMPTY', 'This file is empty', 'Choose the file again, or download a fresh copy.'));
  if (file.size > workspace.limits.maxFileBytes) {
    return start(new Problem('TOO_LARGE', 'This file is too large', `It has ${size(file.size)}; the most we take is ${size(workspace.limits.maxFileBytes)}. Try a smaller copy, or only the pages you need.`));
  }
  const here = screen('working', 'Adding a document');
  const meter = h('progress', { max: '1', value: '0', 'aria-label': 'Upload' });
  const upload = api.upload(file, part => { meter.value = part; });
  show(main, h('div', { class: 'start' }, h('h1', { tabindex: '-1' }, 'Sending your file'), h('p', null, file.name), meter,
    h('button', { type: 'button', class: 'button', onclick: upload.stop }, 'Stop')));
  try {
    const status = await upload.done;
    if (here === visit) await follow(status);
  } catch (e) {
    if (here === visit) start(problemOf(e));
  }
}

async function follow(status) {
  const here = screen('working', 'Reading');
  const steps = new Map(STAGES.map(([id, title]) => [id, h('li', null, title)]));
  show(main, h('div', { class: 'start' }, h('h1', { tabindex: '-1' }, 'Reading your document'), h('p', null, status.fileName),
    h('ol', { class: 'stages' }, [...steps.values()]),
    h('button', { type: 'button', class: 'button', onclick: () => remove(status) }, 'Stop and remove')));
  main.querySelector('h1').focus({ preventScroll: true });
  let shown;
  try {
    while (status.stage !== 'READY' && status.stage !== 'FAILED') {
      if (status.stage !== shown) {
        shown = status.stage;
        const at = STAGES.findIndex(([id]) => id === shown);
        STAGES.forEach(([id], i) => { steps.get(id).className = i < at ? 'done' : i === at ? 'now' : ''; });
        announce(STAGES[at][1]);
      }
      await wait(350);
      if (here !== visit) return;
      status = await api.status(status.id);
      if (here !== visit) return;
    }
    if (status.stage === 'FAILED') {
      const { code, title, detail } = status.failure;
      await api.remove(status.id).catch(() => {});
      if (here === visit) await start(new Problem(code, title, detail));
      return;
    }
    const [content, report, now] = await Promise.all([api.content(status.id), api.analysis(status.id), api.workspace()]);
    if (here !== visit) return;
    workspace = now;
    read(status, content, report);
  } catch (e) {
    if (here === visit) start(problemOf(e));
  }
}

// ---- reading ----------------------------------------------------------------------------------------------------

function read(status, content, report) {
  const here = screen('reading', status.fileName);
  open = status;
  const setView = v => { document.body.dataset.view = v; for (const b of views.children) b.setAttribute('aria-pressed', String(b.dataset.to === v)); };
  const views = h('div', { class: 'views', role: 'group', 'aria-label': 'Show' }, [['contents', 'Contents'], ['document', 'Document'], ['findings', 'Findings']].map(([id, title]) =>
    h('button', { type: 'button', 'data-to': id, onclick: () => { setView(id); window.scrollTo(0, 0); } }, title)));

  const view = new DocumentView(status.id, content, report.findings, f => { setView('findings'); panel.openFinding(f); });
  const panel = new Panel(view, workspace, status.id, report, () => { setView('document'); view.scroll(); });
  panel.onGone = gone;
  panel.onReport = r => { report = r; view.setFindings(r.findings); panel.render(); };

  const results = h('div', { class: 'results', 'aria-live': 'polite' });
  const outline = h('nav', { class: 'outline', 'aria-label': 'Contents of the document' }, view.outline(() => setView('document')));
  const query = h('input', { type: 'search', id: 'search', maxlength: '200', autocomplete: 'off', oninput: () => { if (!query.value) clear(); } });
  const clear = () => { show(results); outline.hidden = false; view.go(null); };
  const search = h('form', { role: 'search', class: 'search', onsubmit: async e => {
    e.preventDefault();
    const words = query.value.trim();
    if (!words) return clear();
    try {
      const found = await api.search(status.id, words);
      outline.hidden = true;
      show(results, view.results(found, words, () => setView('document')), h('button', { type: 'button', class: 'plain', onclick: () => { query.value = ''; clear(); query.focus(); } }, 'Back to the contents'));
    } catch (problem) {
      if (problem.code === 'NOT_FOUND') return gone();
      show(results, trouble(problemOf(problem)));
    }
  } }, h('label', { for: 'search' }, 'Search the document'), h('div', null, query, h('button', { class: 'button small', 'aria-label': 'Search' }, icon('M13 13l5 5M14.5 8.5a6 6 0 1 1-12 0 6 6 0 0 1 12 0Z'))));

  const modes = h('div', { class: 'modes', role: 'group', 'aria-label': 'Show the document as' }, [['text', 'Text'], ['pages', 'Pages']].map(([id, title]) =>
    h('button', { type: 'button', 'aria-pressed': String(id === 'text'), onclick: e => {
      for (const b of modes.children) b.setAttribute('aria-pressed', String(b === e.currentTarget));
      view.setMode(id);
    } }, title)));

  const goToClause = view.goToClause.bind(view);
  view.goToClause = id => { for (const [i, b] of [...modes.children].entries()) b.setAttribute('aria-pressed', String(i === 0)); goToClause(id); };

  show(main, h('h1', { class: 'unseen', tabindex: '-1' }, content.title || status.fileName), views,
    h('div', { class: 'desk' }, h('div', { class: 'aside' }, search, results, outline), h('div', { class: 'middle' }, modes, view.element), panel.element));
  setView(report.findings.length ? 'findings' : 'document');

  const until = h('span', { class: 'until' });
  show(bar, h('div', { class: 'name' }, h('b', null, status.fileName), until),
    h('button', { type: 'button', class: 'button small', onclick: () => start() }, 'Add another'),
    h('button', { type: 'button', class: 'button small', onclick: () => showReport(status, content, () => report, here) }, 'Report'),
    h('button', { type: 'button', class: 'button small', onclick: () => remove(status) }, 'Remove'));
  bar.hidden = false;
  watch(until);
  main.querySelector('h1').focus({ preventScroll: true });
  announce(`${status.fileName} is ready. ${count(report.findings.length, 'finding')}.`);
}

const gone = () => start(new Problem('GONE', 'Your document has been erased', 'It was not used for a while, or its time was up. Add the file again to continue.'));

/** Says when the document will be erased, and notices when it has been. */
function watch(place) {
  const look = async () => {
    try {
      workspace = await api.workspace();
    } catch { return; }
    if (!open) return;
    if (!workspace.documents.some(d => d.id === open.id)) {
      gone();
      return;
    }
    const minutes = (new Date(workspace.expiresAt) - Date.now()) / 60_000;
    show(place, `Erased at ${clock(workspace.expiresAt)} if not used`);
    if (minutes < 5) {
      place.append(' ', h('button', { type: 'button', class: 'plain', onclick: async () => { await api.status(open.id).catch(() => {}); look(); } }, 'Keep it longer'));
    }
  };
  look();
  timer = setInterval(look, 60_000);
}

function showReport(status, content, report, here) {
  const workspaceNodes = [...main.childNodes];
  const scroll = window.scrollY;
  const view = reportView(status, content, report());
  document.body.dataset.screen = 'report';
  show(main, h('div', { class: 'report-tools' },
    h('button', { type: 'button', class: 'button', onclick: () => {
      if (here !== visit) return;
      document.body.dataset.screen = 'reading';
      show(main, workspaceNodes);
      window.scrollTo(0, scroll);
    } }, 'Back to the document'),
    h('button', { type: 'button', class: 'button main', onclick: () => window.print() }, 'Print or save as PDF'),
    h('button', { type: 'button', class: 'button', onclick: () => download(view, status.fileName) }, 'Download as a web page')), view);
  window.scrollTo(0, 0);
  view.querySelector('h1').focus({ preventScroll: true });
}

// ---- removing ---------------------------------------------------------------------------------------------------

async function remove(status) {
  try {
    await api.remove(status.id);
  } catch (e) {
    if (e.code !== 'NOT_FOUND') {
      announce(`${e.title}. ${e.detail}`);
      return start(problemOf(e));
    }
  }
  await start();
  announce(`${status.fileName} has been erased.`);
  main.querySelector('h1')?.after(h('p', { class: 'erased' }, `${status.fileName} has been erased.`));
}

async function end() {
  try {
    await api.end();
  } catch (e) {
    return start(problemOf(e));
  }
  screen('start', 'Session ended');
  show(main, h('div', { class: 'start' }, h('h1', { tabindex: '-1' }, 'Everything is erased'), h('p', { class: 'lead' }, 'Your documents and this session are gone.'),
    h('div', { class: 'row' }, h('button', { type: 'button', class: 'button main', onclick: () => start() }, 'Add a document'), h('a', { class: 'button', href: '/' }, 'Go to the start'))));
  main.querySelector('h1').focus({ preventScroll: true });
  announce('Everything is erased.');
}

// A file dropped beside the target must not replace the page.
for (const type of ['dragover', 'drop']) window.addEventListener(type, e => e.preventDefault());

(async () => {
  const wantsSample = location.hash === '#sample';
  if (wantsSample) history.replaceState(null, '', location.pathname);
  await start();
  if (!workspace) return;
  if (wantsSample && workspace.documents.length < workspace.limits.maxDocuments) await sample();
  else if (!wantsSample && workspace.documents.length === 1) await follow(workspace.documents[0]);
})();
