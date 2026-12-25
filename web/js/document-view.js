// The document itself: its text with marks, its contents list, and pictures of its pages.
import { h, show, language, pages, count, reveal } from './dom.js';
import { api } from './api.js';

/** Cuts a paragraph where marks begin and end. Positions count characters as the service does: code points. */
function marked(block, marks) {
  const here = marks.map(m => ({ ...m, from: Math.max(m.start, block.start), to: Math.min(m.end, block.end) }))
    .filter(m => m.from < m.to);
  if (!here.length) return [block.text];
  const characters = Array.from(block.text);
  const cuts = [...new Set([block.start, block.end, ...here.flatMap(m => [m.from, m.to])])].sort((a, b) => a - b);
  return cuts.slice(1).map((to, i) => {
    const from = cuts[i];
    const text = characters.slice(from - block.start, to - block.start).join('');
    const kinds = new Set(here.filter(m => m.from <= from && m.to >= to).map(m => m.kind));
    return kinds.size ? h('mark', { class: [...kinds].join(' ') }, text) : text;
  });
}

export class DocumentView {
  constructor(id, content, findings, onFinding) {
    this.id = id;
    this.content = content;
    this.findings = findings;
    this.onFinding = onFinding;
    this.active = null;
    this.mode = 'text';
    this.blocks = new Map();
    this.pageFrames = new Map();
    this.textElement = h('div', { class: 'text' });
    this.pagesElement = h('div', { class: 'pictures', hidden: true });
    this.element = h('article', { class: 'paper', 'aria-label': 'The document' }, this.textElement, this.pagesElement);
    this.renderText();
  }

  setFindings(findings) {
    this.findings = findings;
    this.renderText();
  }

  marks() {
    const marks = this.findings.map(f => ({ start: f.evidence.start, end: f.evidence.end, kind: 'found' }));
    if (this.active) marks.push({ ...this.active, kind: 'active' });
    return marks;
  }

  renderText() {
    this.blocks.clear();
    const marks = this.marks();
    const notes = new Map();
    for (const f of this.findings) {
      const list = notes.get(f.evidence.clauseId) ?? [];
      list.push(f);
      notes.set(f.evidence.clauseId, list);
    }
    let page = 0;
    const parts = [];
    for (const clause of this.content.clauses) {
      const body = h('div', { class: 'clause-text' });
      for (const block of clause.blocks) {
        if (block.page !== page) {
          page = block.page;
          body.append(this.pageLine(page));
        }
        const tag = block.kind === 'HEADING' ? (clause.parentId ? 'h3' : 'h2') : 'p';
        const element = h(tag, { lang: language(block.text), class: block.kind === 'CONTENTS' ? 'contents-line' : null });
        element.append(...marked(block, marks));
        this.blocks.set(block.id, { block, element });
        body.append(element);
      }
      const about = notes.get(clause.id);
      parts.push(h('section', { class: 'clause', id: `clause-${clause.id}`, tabindex: '-1' }, body,
        about && h('ul', { class: 'margin', 'aria-label': 'Findings here' }, about.map(f =>
          h('li', null, h('button', { type: 'button', 'data-finding': f.id, onclick: () => this.onFinding(f) }, f.title))))));
    }
    if (!this.content.characters) {
      parts.push(h('div', { class: 'unknown' }, h('span', { class: 'kind' }, 'No text could be read'),
        h('p', null, 'The pages may be pictures or empty. You can still look at them under “Pages”.')));
    }
    show(this.textElement, parts);
    this.markCurrent();
  }

  pageLine(number) {
    const p = this.content.pages[number - 1];
    const how = p?.unread ? ', partly or wholly unread' : p?.source === 'OCR' ? ', text recognised from a picture' : '';
    return h('p', { class: 'page-line' }, `Page ${number}${how}`);
  }

  /** Marks a passage and brings it into view. */
  go(passage, findingId = null) {
    const before = this.active;
    this.active = passage && { start: passage.start, end: passage.end };
    this.current = findingId;
    this.regions = passage?.regions ?? [];
    const marks = this.marks();
    for (const { block, element } of this.blocks.values()) {
      const touched = a => a && a.start < block.end && a.end > block.start;
      if (touched(before) || touched(this.active)) element.replaceChildren(...marked(block, marks));
    }
    this.markCurrent();
    this.paintRegions();
    this.scroll();
  }

  markCurrent() {
    for (const b of this.textElement.querySelectorAll('[data-finding]')) {
      if (b.dataset.finding === this.current) b.setAttribute('aria-current', 'true');
      else b.removeAttribute('aria-current');
    }
  }

  scroll() {
    const target = this.mode === 'text' ? this.textElement.querySelector('mark.active')
      : this.regions[0] && this.pageFrames.get(this.regions[0].page);
    reveal(target, this.mode === 'text' ? 'center' : 'start');
  }

  goToClause(id) {
    const element = this.textElement.querySelector(`#clause-${CSS.escape(id)}`);
    if (!element) return;
    if (this.mode !== 'text') this.setMode('text');
    reveal(element);
    element.focus({ preventScroll: true });
    element.classList.remove('arrived');
    void element.offsetWidth;
    element.classList.add('arrived');
  }

  setMode(mode) {
    this.mode = mode;
    this.textElement.hidden = mode !== 'text';
    this.pagesElement.hidden = mode === 'text';
    if (mode === 'pages' && !this.pageFrames.size) this.renderPages();
    if (this.active) this.scroll();
  }

  renderPages() {
    show(this.pagesElement, this.content.pages.map(p => {
      const frame = h('div', { class: 'picture' });
      frame.style.aspectRatio = `${p.width} / ${p.height}`;
      const image = h('img', { alt: `Page ${p.number}, as printed`, loading: 'lazy', decoding: 'async',
        onload: () => frame.querySelector('.waiting')?.remove(),
        onerror: () => frame.replaceChildren(h('p', { class: 'quiet' }, 'This page could not be drawn. ',
          h('button', { class: 'plain', type: 'button', onclick: () => { frame.replaceChildren(image); this.paintRegions(); image.src = api.pageImage(this.id, p.number); } }, 'Try again'))) });
      image.src = api.pageImage(this.id, p.number);
      frame.append(h('p', { class: 'quiet waiting' }, 'Drawing this page…'), image);
      this.pageFrames.set(p.number, frame);
      return h('figure', null, h('figcaption', { class: 'page-line' }, this.pageLine(p.number).textContent), frame);
    }));
    this.paintRegions();
  }

  paintRegions() {
    for (const e of this.pagesElement.querySelectorAll('.region')) e.remove();
    for (const r of this.regions ?? []) {
      const p = this.content.pages[r.page - 1];
      const frame = this.pageFrames.get(r.page);
      if (!frame) continue;
      const box = h('span', { class: 'region', 'aria-hidden': 'true' });
      Object.assign(box.style, { left: `${100 * r.x0 / p.width}%`, top: `${100 * r.y0 / p.height}%`,
        width: `${100 * (r.x1 - r.x0) / p.width}%`, height: `${100 * (r.y1 - r.y0) / p.height}%` });
      frame.append(box);
    }
  }

  outline(onGo) {
    const titled = this.content.clauses.filter(c => c.heading);
    if (!titled.length) return h('p', { class: 'quiet' }, 'No headings were recognised in this document.');
    const known = new Set(titled.map(c => c.id));
    return h('ol', null, titled.map(c => h('li', { class: known.has(c.parentId) ? 'under' : null },
      h('button', { type: 'button', lang: language(c.heading), onclick: () => { onGo(); this.goToClause(c.id); } },
        h('span', { class: 'number' }, c.label), h('span', null, c.heading)))));
  }

  results(result, query, onGo) {
    if (!result.hits.length) {
      return h('p', null, `“${query}” is not in the text. Try fewer words, or another spelling.`);
    }
    return [h('p', { class: 'quiet' }, result.more ? `The first ${result.hits.length} places` : count(result.hits.length, 'place')),
      h('ol', { class: 'hits' }, result.hits.map(hit => h('li', null,
        h('button', { type: 'button', lang: language(hit.match), onclick: () => { onGo(); this.go(hit.place); } },
          h('span', null, hit.before, h('mark', { class: 'active' }, hit.match), hit.after),
          h('span', { class: 'where' }, [hit.place.clauseTitle, pages(hit.place.pageFrom, hit.place.pageTo)].filter(Boolean).join(', '))))))];
  }
}
