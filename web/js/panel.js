// The side panel: findings, open questions, figures, and checking a quotation.
import { h, show, language, pages, count, announce, reveal } from './dom.js';
import { api } from './api.js';

const TABS = [['findings', 'Findings'], ['open', 'Can’t tell'], ['figures', 'Figures'], ['quote', 'Check a quote']];
const FIGURES = { AMOUNT: 'Amounts', PERCENTAGE: 'Percentages', PERIOD: 'Periods', DATE: 'Dates' };

export const openQuestions = r =>
  r.missing.length + r.notFound.length + r.undefinedTerms.length + (r.unreadPages.length ? 1 : 0);

export function groups(findings) {
  const list = [];
  for (const f of findings) {
    let g = list.find(x => x.id === f.category.id);
    if (!g) list.push(g = { ...f.category, findings: [] });
    g.findings.push(f);
  }
  return list;
}

export const basis = r => (r.basis === 'DEFINES_TERM' ? `Defines “${r.because}”`
  : r.basis === 'REFERS_TO' ? 'This passage refers to it' : 'It refers to this passage');

/** What our check of a quotation is worth: text recognised from a picture can itself be wrong. */
const match = passage => (!passage.recognisedFromImage ? 'Matches the document word for word.'
  : passage.verified ? 'Recognised from a picture of the page. Compare it with the page before relying on it.'
    : 'Recognised from a picture of the page with some doubt. Compare it with the page.');

export function said(passage) {
  return h('div', { class: 'said' }, h('span', { class: 'kind' }, 'The document says'),
    h('blockquote', { lang: language(passage.quote) }, `“${passage.quote}”`),
    h('p', { class: 'quiet' }, [passage.clauseTitle, pages(passage.pageFrom, passage.pageTo)].filter(Boolean).join(', '), '. ',
      match(passage)));
}

export class Panel {
  constructor(view, workspace, id, report, onShow) {
    Object.assign(this, { view, workspace, id, report, onShow });
    this.tab = report.kind || report.findings.length ? 'findings' : 'figures';
    this.tabs = h('div', { role: 'tablist', 'aria-label': 'About this document', class: 'tabs', onkeydown: e => this.keys(e) });
    this.body = h('div', { role: 'tabpanel', id: 'panel-body', class: 'panel-body', tabindex: '0' });
    this.element = h('aside', { class: 'panel', 'aria-label': 'What was found' }, this.tabs, this.body);
    this.render();
  }

  render() {
    const numbers = { findings: this.report.findings.length, open: openQuestions(this.report), figures: this.report.values.length };
    show(this.tabs, TABS.map(([id, title]) => h('button', {
      type: 'button', role: 'tab', id: `tab-${id}`, 'aria-controls': 'panel-body', 'aria-selected': String(id === this.tab),
      tabindex: id === this.tab ? null : '-1', onclick: () => this.select(id),
    }, title, id in numbers && h('span', { class: 'number' }, ` ${numbers[id]}`))));
    this.body.setAttribute('aria-labelledby', `tab-${this.tab}`);
    show(this.body, { findings: () => this.findings(), open: () => this.open(), figures: () => this.figures(), quote: () => this.quote() }[this.tab]());
    this.body.scrollTop = 0;
  }

  select(tab) {
    this.tab = tab;
    this.render();
  }

  keys(e) {
    const step = { ArrowRight: 1, ArrowLeft: -1 }[e.key];
    if (!step) return;
    e.preventDefault();
    const i = TABS.findIndex(([id]) => id === this.tab);
    this.select(TABS[(i + step + TABS.length) % TABS.length][0]);
    this.tabs.querySelector('[aria-selected=true]').focus();
  }

  go(passage, finding) {
    this.view.go(passage, finding);
    this.onShow();
  }

  findings() {
    const r = this.report;
    const list = [];
    if (r.kind) {
      list.push(h('p', { class: 'summary' }, `This reads like a ${r.kind.name.charAt(0).toLowerCase()}${r.kind.name.slice(1)}. ${count(r.findings.length, 'point')} found.`),
        h('p', { class: 'quiet' }, 'Found by written rules. A provision worded in an unusual way can be missed, so this list does not replace reading.'));
    } else {
      list.push(h('div', { class: 'unknown' }, h('span', { class: 'kind' }, 'No explanations for this document'),
        h('p', null, 'It does not read like an English-language health insurance policy, the one kind we explain so far. Its text, contents, figures, search and quotation check all work.')));
    }
    for (const g of groups(r.findings)) {
      list.push(h('h2', null, g.title), h('ul', { class: 'ledger' }, g.findings.map(f => h('li', null,
        h('button', { type: 'button', 'data-row': f.id, onclick: () => this.openFinding(f) },
          h('span', { class: 'name' }, f.title, f.origin === 'MODEL' && h('small', null, 'Suggested by a language model')),
          f.values.length > 0 && h('span', { class: 'value' }, short(f.values[0].text), f.values.length > 1 && h('small', null, `and ${f.values.length - 1} more`)),
          h('span', { class: 'where' }, `p. ${f.evidence.pageFrom}`))))));
    }
    list.push(this.modelPart());
    return list;
  }

  openFinding(f, focus = true) {
    this.tab = 'findings';
    this.render();
    const all = groups(this.report.findings).flatMap(g => g.findings);
    const i = all.indexOf(f);
    const heading = h('h2', { tabindex: '-1', class: 'title' }, f.title);
    show(this.body,
      h('div', { class: 'walk' },
        h('button', { type: 'button', class: 'plain', onclick: () => this.back(f) }, 'All findings'),
        h('span', { class: 'steps' },
          h('button', { type: 'button', class: 'button small', disabled: i === 0, onclick: () => this.openFinding(all[i - 1]) }, 'Previous'),
          h('button', { type: 'button', class: 'button small', disabled: i === all.length - 1, onclick: () => this.openFinding(all[i + 1]) }, 'Next'))),
      h('div', null, h('p', { class: 'quiet' }, f.category.title), heading),
      said(f.evidence),
      h('button', { type: 'button', class: 'button small show-it', onclick: () => this.go(f.evidence, f.id) }, 'Show in the document'),
      f.values.length > 0 && h('div', { class: 'read' }, h('span', { class: 'kind' }, 'Read out of it'),
        h('dl', null, f.values.map(v => h('div', null, h('dt', null, v.label), h('dd', { lang: language(v.text) }, v.text))))),
      h('div', { class: 'reading' }, h('span', { class: 'kind' }, f.origin === 'MODEL' ? `A language model’s reading (${this.report.model?.provider ?? 'model'})` : 'Our reading'),
        h('p', { class: 'words' }, f.explanation)),
      f.limitation && h('div', { class: 'unknown' }, h('span', { class: 'kind' }, 'Can’t tell from this file'), h('p', null, f.limitation)),
      f.checks.length > 0 && [h('h3', null, 'What to check'), h('ul', { class: 'checks' }, f.checks.map(c => h('li', null, c)))],
      f.related.length > 0 && [h('h3', null, 'Connected clauses'), h('ul', { class: 'links' }, f.related.map(r => h('li', null,
        h('button', { type: 'button', onclick: () => { this.onShow(); this.view.goToClause(r.clauseId); } }, r.title),
        h('span', { class: 'quiet' }, `${basis(r)}, page ${r.page}`))))]);
    this.view.go(f.evidence, f.id);
    if (focus) heading.focus({ preventScroll: true });
    if (matchMedia('(max-width: 52rem)').matches) reveal(this.element);
  }

  back(f) {
    this.view.go(null);
    this.render();
    const row = this.body.querySelector(`[data-row="${CSS.escape(f.id)}"]`);
    row?.focus({ preventScroll: true });
    row?.scrollIntoView({ block: 'center' });
  }

  open() {
    const r = this.report;
    if (!openQuestions(r)) {
      return [h('p', { class: 'summary' }, 'No gaps were noticed.'),
        h('p', { class: 'quiet' }, 'That means only that every page was read and every reference leads somewhere in this file.')];
    }
    const jump = (x, text) => h('button', { type: 'button', class: 'plain', onclick: () => { this.onShow(); this.view.goToClause(x.clauseId); } }, text);
    return [
      h('p', { class: 'summary' }, 'What this file alone does not settle'),
      r.unreadPages.length > 0 && h('div', { class: 'unknown' }, h('span', { class: 'kind' }, `${r.unreadPages.length === 1 ? 'Page' : 'Pages'} ${r.unreadPages.join(', ')} not fully read`),
        h('p', null, 'There is a picture or scan here that could not be turned into text. Nothing on it is part of the findings or the search. Look at it yourself under “Pages”.')),
      r.missing.map(m => h('div', { class: 'unknown' }, h('span', { class: 'kind' }, m.title), h('p', null, m.why), h('p', { class: 'look' }, h('b', null, 'Where to look: '), m.whereToLook))),
      r.notFound.length > 0 && [h('h2', null, 'Mentioned, but not in this file'),
        h('ul', { class: 'links' }, r.notFound.map(x => h('li', null, h('b', null, x.text), jump(x, `mentioned in ${x.clauseTitle || 'the text'}, page ${x.page}`))))],
      r.undefinedTerms.length > 0 && [h('h2', null, 'Written like defined terms, but we found no definition'),
        h('p', { class: 'quiet' }, 'A schedule or another paper may define them.'),
        h('ul', { class: 'terms' }, r.undefinedTerms.map(t => h('li', null, t)))],
    ];
  }

  figures() {
    const r = this.report;
    const kinds = Object.entries(FIGURES).map(([kind, title]) => [title, r.values.filter(v => v.kind === kind)]).filter(([, v]) => v.length);
    return [
      kinds.length ? h('p', { class: 'quiet' }, 'Every amount, percentage, period and date we recognised, as printed. Choose one to see where it stands.')
        : h('p', { class: 'summary' }, 'No amounts, percentages, periods or dates were recognised.'),
      kinds.map(([title, values]) => [h('h2', null, title), h('ul', { class: 'ledger' }, values.map(v => h('li', null,
        h('button', { type: 'button', onclick: () => this.go({ start: v.start, end: v.end }) },
          h('span', { class: 'name', lang: language(v.text) }, v.text), h('span', { class: 'value plainly' }, v.clauseTitle), h('span', { class: 'where' }, `p. ${v.page}`)))))]),
      r.definitions.length > 0 && [h('h2', null, 'Terms this document defines'), h('ul', { class: 'ledger' }, r.definitions.map(d => h('li', null,
        h('button', { type: 'button', onclick: () => { this.onShow(); this.view.goToClause(d.clauseId); } },
          h('span', { class: 'name', lang: language(d.term) }, d.term),
          h('span', { class: 'value plainly' }, d.usedInClauses ? `used in ${count(d.usedInClauses, 'other clause')}` : 'not used elsewhere'),
          h('span', { class: 'where' }, `p. ${d.page}`)))))],
    ];
  }

  quote() {
    const answer = h('div', { class: 'answer', 'aria-live': 'polite' });
    const text = h('textarea', { id: 'quote', rows: '5', maxlength: '2000', required: true });
    const form = h('form', { onsubmit: async e => {
      e.preventDefault();
      if (!text.value.trim()) return;
      show(answer, h('p', null, 'Comparing…'));
      try {
        show(answer, this.answer(await api.checkQuote(this.id, text.value)));
      } catch (problem) {
        if (problem.code === 'NOT_FOUND') return this.onGone();
        show(answer, trouble(problem));
      }
    } },
      h('label', { for: 'quote' }, 'Were you told the document says something? Paste the exact words.'), text,
      h('button', { class: 'button main small' }, 'Check the words'));
    return [form, answer];
  }

  answer(a) {
    const place = p => h('li', null, h('button', { type: 'button', onclick: () => this.go(p) }, `${p.clauseTitle || 'Text'}, ${pages(p.pageFrom, p.pageTo)}`));
    const unread = a.unreadPages.length > 0 && h('p', null, `${a.unreadPages.length === 1 ? 'Page' : 'Pages'} ${a.unreadPages.join(', ')} could not be read, so the words may still be there.`);
    switch (a.outcome) {
      case 'FOUND_ONCE': case 'FOUND_SEVERAL':
        return h('div', { class: 'said' }, h('span', { class: 'kind' }, a.places.length === 1 ? 'Yes, word for word' : `Yes, word for word, in ${a.places.length} places`),
          a.places.some(p => p.recognisedFromImage) && h('p', null, 'Some of this text was recognised from a picture of the page. Compare it with the page.'), h('ul', { class: 'links' }, a.places.map(place)));
      case 'FOUND_UNCERTAIN_READING':
        return h('div', { class: 'unknown' }, h('span', { class: 'kind' }, 'Probably'), h('p', null, 'These words were recognised from a picture of the page, with some doubt. Compare them with the page.'), h('ul', { class: 'links' }, a.places.map(place)));
      case 'CUTS_A_WORD':
        return h('div', { class: 'unknown' }, h('span', { class: 'kind' }, 'Not as whole words'), h('p', null, 'The letters occur only inside a longer word or number, so this is not a fair quotation. Paste whole words.'));
      case 'DIFFERS':
        return [h('div', { class: 'unknown' }, h('span', { class: 'kind' }, 'Not exactly'), h('p', null, 'The document has nearly the same words, with different capitals, quotation marks or dashes:')), a.similar.map(said), h('ul', { class: 'links' }, a.similar.map(place))];
      default:
        return h('div', { class: 'unknown' }, h('span', { class: 'kind' }, 'Not in the text we read'), h('p', null, 'These exact words do not occur. The document may say something similar in other words, so ask where the quotation comes from.'), unread);
    }
  }

  modelPart() {
    const { report: r, workspace: w } = this;
    if (r.model) {
      return h('p', { class: 'foot' }, `${r.model.provider} was asked about ${r.model.clausesSent} of ${r.model.clausesTotal} clauses. ${count(r.model.suggested, 'suggestion')} received; ${r.refused} dropped because the quotation was not in the document.`);
    }
    if (!w.modelProvider) {
      return h('p', { class: 'foot' }, 'No language model is connected to this service, and your document has not been sent anywhere.');
    }
    const agree = h('input', { type: 'checkbox', id: 'agree', onchange: () => { ask.disabled = !agree.checked; } });
    const message = h('div', { 'aria-live': 'polite' });
    const ask = h('button', { type: 'button', class: 'button small', disabled: true, onclick: async () => {
      ask.disabled = true;
      show(message, h('p', null, 'Asking. This can take a minute.'));
      try {
        this.report = await api.askModel(this.id);
        this.onReport(this.report);
        announce('The suggestions have been added.');
      } catch (problem) {
        if (problem.code === 'NOT_FOUND') return this.onGone();
        show(message, trouble(problem));
        ask.disabled = !agree.checked;
      }
    } }, 'Send and ask');
    return h('section', { class: 'model' }, h('h2', null, 'Ask a language model too'),
      h('p', null, `This would send the text of this document to ${w.modelProvider}, another company, under its own terms. Obvious phone numbers, email addresses and identity numbers are blacked out first, but names and health details are not. Its suggestions are kept only if their quotations are really in the document.`),
      h('p', { class: 'agree' }, agree, h('label', { for: 'agree' }, `Yes, send the text of this document to ${w.modelProvider}`)), ask, message);
  }
}

/** "thirty-six (36) months" is easier to scan as "36 months"; the full words stay in the detail. */
export function short(text) {
  return text.replace(/^[a-z][a-z -]*\((\d+)\)\s*/i, '$1 ');
}

export function trouble(problem) {
  return h('div', { class: 'trouble', role: 'alert' }, h('b', null, problem.title ?? 'Something went wrong on this page'),
    h('p', null, problem.detail ?? 'Reload the page and try again.'),
    problem.traceId && h('p', { class: 'quiet' }, `Request number ${problem.traceId}`));
}
