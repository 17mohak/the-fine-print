/* THE FINE PRINT — exploration preferences shared by every page (inlined by build.mjs into each file's <head>).
   Pairing (typography), language sample and desk colour are stored in localStorage and applied before first paint,
   so the landing page, the workspace and the review pages always agree. URL hash parameters (#type=…&lang=…&theme=…)
   override for that page load only and are never stored; the comparison frames rely on that.  No network. */
(function () {
  var KEY = 'fp.prefs', D = { type: 'p3', theme: 'light', lang: 'en' };
  function hp(k) { var m = location.hash.match(new RegExp('[#&]' + k + '=([^&]+)')); return m && m[1]; }
  var P = {}; for (var k in D) P[k] = D[k];
  try { var s = JSON.parse(localStorage.getItem(KEY) || '{}'); for (var k2 in s) if (k2 in D) P[k2] = s[k2]; } catch (e) {}
  var HT = hp('type'), HTH = hp('theme'), HL = hp('lang');
  var E = {
    type: /^(a|b|c|d|p1|p2|p3)$/.test(HT || '') ? HT : P.type,
    theme: HTH === 'dark' || HTH === 'light' ? HTH : P.theme,
    lang: HL === 'hi' || HL === 'en' ? HL : P.lang
  };
  var chromeOff = hp('chrome') === '0';
  var http = location.protocol.indexOf('http') === 0;
  var ROUTES = [['Publication', '/', '01-public.html'], ['Workspace', '/app', '04-workspace-calm.html'], ['Visual system', '/review/system', '03-system.html'], ['Before / after', '/review/before-after', '05-compare.html'], ['Pairings', '/review/pairings', '07-pairings.html'], ['India-first checks', '/review/india', '08-india-typography.html'], ['Review hub', '/review', '00-review.html']];

  function i18n(lang) {
    var dict = window.FP_I18N || {};
    [].forEach.call(document.querySelectorAll('[data-i18n]'), function (el) {
      if (el.dataset.en === undefined) el.dataset.en = el.innerHTML;
      var d = dict[el.dataset.i18n];
      el.innerHTML = lang === 'hi' && d ? d : el.dataset.en;
      if (lang === 'hi' && d) el.setAttribute('lang', 'hi'); else el.removeAttribute('lang');
    });
  }
  function apply(p, silent) {
    var r = document.documentElement;
    if (!r.hasAttribute('data-fixed-type')) r.setAttribute('data-type', p.type);
    r.setAttribute('data-theme', p.theme);
    r.setAttribute('lang', p.lang === 'hi' ? 'hi' : 'en');
    i18n(p.lang);
    markButtons(p);
    if (!silent) document.dispatchEvent(new CustomEvent('fp:prefs', { detail: p }));
  }
  function save(patch) {
    for (var k in patch) { P[k] = patch[k]; E[k] = patch[k]; }
    try { localStorage.setItem(KEY, JSON.stringify(P)); } catch (e) {}
    apply(E);
  }
  function markButtons(p) {
    [].forEach.call(document.querySelectorAll('#fp-prefs [data-pref]'), function (b) { b.setAttribute('aria-pressed', String(p[b.dataset.pref] === b.dataset.val)); });
  }
  window.FP = { prefs: function () { return E; }, set: save, i18n: function () { i18n(E.lang); } };
  apply(E, true);

  var css = '#fp-prefs{position:fixed;left:14px;bottom:14px;z-index:9999;font:500 12px/1.4 "IBM Plex Mono",Consolas,monospace;color:#f2f0e8}' +
    '#fp-prefs .t{width:42px;height:42px;border-radius:50%;border:1.5px solid #f2f0e8;background:#1a2023;color:#f2f0e8;cursor:pointer;font:600 15px/1 "IBM Plex Sans",system-ui,sans-serif;letter-spacing:.02em;box-shadow:0 0 0 3px rgba(242,240,232,.9)}' +
    '#fp-prefs .t:hover{background:#a82d10}' +
    '#fp-prefs .p{position:absolute;left:0;bottom:54px;width:300px;background:#1a2023;border:1px solid #6d777b;padding:14px 14px 12px}' +
    '#fp-prefs .p[hidden]{display:none}' +
    '#fp-prefs b{display:block;font:600 10px/1 "IBM Plex Sans",system-ui,sans-serif;letter-spacing:.14em;text-transform:uppercase;color:#b9bdb9;margin:12px 0 6px}#fp-prefs b:first-child{margin-top:0}' +
    '#fp-prefs .row{display:flex;gap:6px;flex-wrap:wrap}' +
    '#fp-prefs button.o{background:none;border:1px solid #6d777b;color:inherit;font:inherit;padding:6px 8px;cursor:pointer}#fp-prefs button.o[aria-pressed=true]{background:#f2f0e8;color:#1a2023;border-color:#f2f0e8}' +
    '#fp-prefs .nav{display:grid;grid-template-columns:1fr 1fr;gap:4px 10px}#fp-prefs .nav a{color:#ffb39e;text-decoration:none;border-bottom:1px solid transparent}#fp-prefs .nav a:hover{border-color:#ffb39e}' +
    '#fp-prefs small{display:block;margin-top:10px;color:#9aa3a7;font-size:10.5px}' +
    '@media (max-width:1000px){#fp-prefs{left:auto;right:12px;bottom:auto;top:64px}#fp-prefs .p{left:auto;right:0;bottom:auto;top:52px}}' +
    '@view-transition{navigation:auto}@media (prefers-reduced-motion:reduce){@view-transition{navigation:none}}';
  function build() {
    if (document.getElementById('fp-prefs')) return;
    var st = document.createElement('style'); st.textContent = css; document.head.appendChild(st);
    i18n(E.lang);
    if (chromeOff) return;
    var d = document.createElement('div'); d.id = 'fp-prefs';
    function opt(pref, val, label, lang) { return '<button class="o" data-pref="' + pref + '" data-val="' + val + '"' + (lang ? ' lang="' + lang + '"' : '') + ' aria-pressed="false">' + label + '</button>'; }
    d.innerHTML = '<button class="t" aria-expanded="false" aria-controls="fp-p" title="Reading preferences (exploration)">Aa</button><div class="p" id="fp-p" hidden role="group" aria-label="Reading preferences">' +
      '<b>Typography pairing</b><div class="row">' + opt('type', 'p1', '1 · A+B') + opt('type', 'p2', '2 · A+D') + opt('type', 'p3', '3 · A+hybrid') + '</div>' +
      '<b>Language sample</b><div class="row">' + opt('lang', 'en', 'English') + opt('lang', 'hi', 'हिन्दी', 'hi') + '</div>' +
      '<b>Desk behind the page</b><div class="row">' + opt('theme', 'light', 'Light') + opt('theme', 'dark', 'Dark') + '</div>' +
      '<b>Go to</b><div class="nav">' + ROUTES.map(function (r) { return '<a href="' + (http ? r[1] : r[2]) + '">' + r[0] + '</a>'; }).join('') + '</div>' +
      '<small>Exploration control, not part of the product design. Saved in this browser only.</small></div>';
    document.body.appendChild(d);
    var t = d.querySelector('.t'), p = d.querySelector('.p');
    t.addEventListener('click', function () { var o = p.hidden; p.hidden = !o; t.setAttribute('aria-expanded', String(o)); });
    d.addEventListener('click', function (e) { var b = e.target.closest('[data-pref]'); if (b) { var patch = {}; patch[b.dataset.pref] = b.dataset.val; save(patch); } });
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape' && !p.hidden) { p.hidden = true; t.setAttribute('aria-expanded', 'false'); t.focus(); } });
    markButtons(E);
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', build); else build();
  addEventListener('storage', function (e) { if (e.key === KEY && e.newValue) { try { var n = JSON.parse(e.newValue); for (var k in D) if (n[k]) { P[k] = n[k]; E[k] = n[k]; } apply(E); } catch (x) {} } });
})();
