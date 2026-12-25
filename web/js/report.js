// The report: the same facts as the workspace, in an order made for paper.
import { h, language, pages, count } from './dom.js';
import { groups, said, basis, openQuestions, short } from './panel.js';

export function reportView(status, content, r) {
  const made = new Date().toLocaleString('en-IN', { dateStyle: 'long', timeStyle: 'short' });
  return h('article', { class: 'report' },
    h('header', null,
      h('p', { class: 'mark' }, 'The Fine Print'),
      h('h1', { tabindex: '-1' }, content.title || status.fileName),
      h('dl', { class: 'about' },
        row('File', status.fileName), row('Pages', String(content.pages.length)),
        row('Recognised as', r.kind?.name ?? 'Not a kind of document we explain yet'),
        row('Report made', made), row('File fingerprint (SHA-256)', status.sha256)),
      h('p', null, 'This report helps you read the document. It is not legal, financial or medical advice, and it cannot tell you whether a claim will be paid. Quotations were compared with the text of the document word for word. The readings beside them are ours; where they differ, the document decides.')),

    openQuestions(r) > 0 && h('section', null, h('h2', null, 'What this file does not settle'),
      r.unreadPages.length > 0 && h('div', { class: 'unknown' }, h('p', null, `Not fully read: ${r.unreadPages.length === 1 ? 'page' : 'pages'} ${r.unreadPages.join(', ')}. Nothing on them is part of this report.`)),
      r.missing.map(m => h('div', { class: 'unknown' }, h('span', { class: 'kind' }, m.title), h('p', null, m.why), h('p', null, `Where to look: ${m.whereToLook}`))),
      r.notFound.length > 0 && h('p', null, h('b', null, 'Mentioned, but not in this file: '), r.notFound.map(x => `${x.text} (page ${x.page})`).join('; '), '.'),
      r.undefinedTerms.length > 0 && h('p', null, h('b', null, 'Written like defined terms, but no definition was found: '), r.undefinedTerms.join(', '), '.')),

    r.findings.length > 0 && h('section', null, h('h2', null, 'Overview'),
      h('table', null, h('thead', null, h('tr', null, ['Point', 'As printed', 'Page'].map(t => h('th', { scope: 'col' }, t)))),
        groups(r.findings).map(g => h('tbody', null, h('tr', null, h('th', { colspan: '3', scope: 'rowgroup' }, g.title)),
          g.findings.map(f => h('tr', null, h('td', null, f.title), h('td', null, f.values.map(v => short(v.text)).join('; ')), h('td', null, String(f.evidence.pageFrom)))))))),

    groups(r.findings).map(g => h('section', null, h('h2', null, g.title), g.findings.map(f => h('div', { class: 'entry' },
      h('h3', null, f.title), said(f.evidence),
      h('div', { class: 'reading' }, h('span', { class: 'kind' }, f.origin === 'MODEL' ? 'A language model’s reading' : 'Our reading'), h('p', { class: 'words' }, f.explanation),
        f.limitation && h('p', null, `Can’t tell from this file: ${f.limitation}`)),
      f.checks.length > 0 && h('ul', { class: 'checks' }, f.checks.map(c => h('li', null, c))),
      f.related.length > 0 && h('p', { class: 'quiet' }, 'Connected: ', f.related.map(x => `${x.title}, page ${x.page} (${basis(x).charAt(0).toLowerCase()}${basis(x).slice(1)})`).join('; '), '.'))))),

    r.values.length > 0 && h('section', null, h('h2', null, 'Amounts, percentages, periods and dates'),
      h('table', null, h('thead', null, h('tr', null, ['As printed', 'Where', 'Page'].map(t => h('th', { scope: 'col' }, t)))),
        h('tbody', null, r.values.map(v => h('tr', null, h('td', { lang: language(v.text) }, v.text), h('td', null, v.clauseTitle), h('td', null, String(v.page))))))),

    h('footer', null, h('h2', null, 'How this was made'),
      h('p', null, `${count(content.clauses.length, 'part')} of the document ${content.clauses.length === 1 ? 'was' : 'were'} compared with written rules. A provision worded in an unusual way can be missed, so an absence here proves nothing. `,
        r.pagesReadFromImages.length > 0 && `Text on ${pages(r.pagesReadFromImages[0], r.pagesReadFromImages.at(-1))} was recognised from pictures and may contain mistakes. `,
        r.model ? `${r.model.provider}, a language model provider, was asked with your permission; ${r.refused} of its suggestions were dropped because their quotations did not match.` : 'No language model was used.')));
}

const row = (name, value) => h('div', null, h('dt', null, name), h('dd', { lang: language(value) }, value));

/** One file that opens anywhere, with nothing to load from the internet. */
export async function download(element, title) {
  const styles = await Promise.all(['/css/base.css', '/css/read.css'].map(async u => (await fetch(u)).text()));
  const page = document.implementation.createHTMLDocument(`Report: ${title}`);
  page.documentElement.lang = 'en';
  const charset = page.createElement('meta');
  charset.setAttribute('charset', 'utf-8');
  const viewport = page.createElement('meta');
  viewport.name = 'viewport';
  viewport.content = 'width=device-width,initial-scale=1';
  page.head.prepend(charset, viewport);
  page.body.append(page.importNode(element, true));
  // Added to the finished text, not to a document: this page's own content policy would refuse a style element.
  const css = styles.join('\n').replace(/@font-face\{[^}]*\}\n?/g, '');
  const html = page.documentElement.outerHTML.replace('</head>', () => `<style>${css}</style></head>`);
  const url = URL.createObjectURL(new Blob([`<!doctype html>\n${html}`], { type: 'text/html' }));
  const name = title.replace(/\.pdf$/i, '').replace(/[^\p{L}\p{M}\p{N}]+/gu, '-').replace(/^-|-$/g, '').slice(0, 60) || 'document';
  const link = h('a', { href: url, download: `fine-print-report-${name}.html` });
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 10_000);
}
