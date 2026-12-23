// Font coverage check for the exploration's WOFF2 files. No dependencies: reads the WOFF2 container, decompresses the
// table stream with Node's built-in Brotli, and parses the cmap (which WOFF2 never transforms) plus the GSUB/GPOS
// script and feature lists. It answers "which characters does this file actually contain" and "does it carry
// Devanagari shaping features"; it does NOT judge glyph quality, which is checked visually in 08-india-typography.html.
//
// Usage (from docs/design/refined):  node tools/font-check.mjs            -> prints a table and writes fonts/COVERAGE.json
import { readFileSync, writeFileSync, readdirSync } from 'node:fs';
import { brotliDecompressSync } from 'node:zlib';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const dir = join(here, '..', 'fonts');

const KNOWN = ['cmap','head','hhea','hmtx','maxp','name','OS/2','post','cvt ','fpgm','glyf','loca','prep','CFF ','VORG','EBDT','EBLC','gasp','hdmx','kern','LTSH','PCLT','VDMX','vhea','vmtx','BASE','GDEF','GPOS','GSUB','EBSC','JSTF','MATH','CBDT','CBLC','COLR','CPAL','SVG ','sbix','acnt','avar','bdat','bloc','bsln','cvar','fdsc','feat','fmtx','fvar','gvar','hsty','just','lcar','mort','morx','opbd','prop','trak','Zapf','Silf','Glat','Gloc','Feat','Sill'];

function readTables(buf) {
  if (buf.toString('latin1', 0, 4) !== 'wOF2') throw new Error('not WOFF2');
  const numTables = buf.readUInt16BE(12), compLen = buf.readUInt32BE(20);
  let p = 48; const dirEntries = [];
  const base128 = () => { let v = 0; for (let i = 0; i < 5; i++) { const b = buf[p++]; v = (v << 7) | (b & 0x7f); if (!(b & 0x80)) return v >>> 0; } throw new Error('bad base128'); };
  for (let i = 0; i < numTables; i++) {
    const flags = buf[p++]; let tag = flags & 0x3f; const tv = flags >> 6;
    if (tag === 0x3f) { tag = buf.toString('latin1', p, p + 4); p += 4; } else tag = KNOWN[tag];
    const orig = base128(); let len = orig;
    const transformed = (tag === 'glyf' || tag === 'loca') ? tv === 0 : tv !== 0;
    if (transformed) len = base128();
    dirEntries.push({ tag, len });
  }
  const data = brotliDecompressSync(buf.subarray(p, p + compLen));
  let off = 0; const tables = {};
  for (const e of dirEntries) { tables[e.tag] = data.subarray(off, off + e.len); off += e.len; }
  return tables;
}

function cmapSet(cmap) {
  const n = cmap.readUInt16BE(2), recs = [];
  for (let i = 0; i < n; i++) recs.push({ pid: cmap.readUInt16BE(4 + i * 8), eid: cmap.readUInt16BE(6 + i * 8), off: cmap.readUInt32BE(8 + i * 8) });
  const pick = recs.find((r) => r.pid === 3 && r.eid === 10) || recs.find((r) => r.pid === 3 && r.eid === 1) || recs.find((r) => r.pid === 0) || recs[0];
  const set = new Set(), o = pick.off, fmt = cmap.readUInt16BE(o);
  if (fmt === 4) {
    const segX2 = cmap.readUInt16BE(o + 6), segs = segX2 / 2, endO = o + 14, startO = endO + segX2 + 2, deltaO = startO + segX2, rangeO = deltaO + segX2;
    for (let s = 0; s < segs; s++) {
      const end = cmap.readUInt16BE(endO + s * 2), start = cmap.readUInt16BE(startO + s * 2), ro = cmap.readUInt16BE(rangeO + s * 2);
      for (let c = start; c <= end && c < 0xffff; c++) {
        if (ro === 0) set.add(c); else { const gi = cmap.readUInt16BE(rangeO + s * 2 + ro + (c - start) * 2); if (gi !== 0) set.add(c); }
      }
    }
  } else if (fmt === 12) {
    const ng = cmap.readUInt32BE(o + 12);
    for (let g = 0; g < ng; g++) { const s = cmap.readUInt32BE(o + 16 + g * 12), e = cmap.readUInt32BE(o + 20 + g * 12); for (let c = s; c <= e; c++) set.add(c); }
  } else throw new Error('cmap format ' + fmt);
  return set;
}

function layoutTags(tbl) {
  if (!tbl) return { scripts: [], features: [] };
  const sl = tbl.readUInt16BE(4), fl = tbl.readUInt16BE(6);
  const sc = tbl.readUInt16BE(sl), fc = tbl.readUInt16BE(fl);
  const scripts = [], features = new Set();
  for (let i = 0; i < sc; i++) scripts.push(tbl.toString('latin1', sl + 2 + i * 6, sl + 6 + i * 6));
  for (let i = 0; i < fc; i++) features.add(tbl.toString('latin1', fl + 2 + i * 6, fl + 6 + i * 6));
  return { scripts, features: [...features] };
}

const range = (a, b) => Array.from({ length: b - a + 1 }, (_, i) => a + i);
const TESTS = {
  'Devanagari consonants (U+0915–0939)': range(0x915, 0x939),
  'Devanagari vowels (U+0904–0914)': range(0x904, 0x914),
  'Matras and signs (U+093E–094D)': range(0x93e, 0x94d),
  'Anusvara, chandrabindu, visarga, nukta, virama': [0x901, 0x902, 0x903, 0x93c, 0x94d],
  'Danda and double danda (। ॥)': [0x964, 0x965],
  'Devanagari digits (० – ९)': range(0x966, 0x96f),
  'Nukta consonants (क़ ख़ ग़ ज़ ड़ ढ़ फ़ य़)': range(0x958, 0x95f),
  'Rupee sign (₹)': [0x20b9],
  'ZWJ / ZWNJ (conjunct control)': [0x200c, 0x200d],
  'Dotted circle (combining-mark base)': [0x25cc],
  'ASCII digits 0–9': range(0x30, 0x39),
  'Latin letters A–Z a–z': [...range(0x41, 0x5a), ...range(0x61, 0x7a)],
  'Typographic punctuation (“ ” ‘ ’ – — … ·)': [0x201c, 0x201d, 0x2018, 0x2019, 0x2013, 0x2014, 0x2026, 0xb7],
  'Section sign and check (§ ✓)': [0xa7, 0x2713],
};

const rows = [];
for (const f of readdirSync(dir).filter((n) => n.endsWith('.woff2')).sort()) {
  const t = readTables(readFileSync(join(dir, f)));
  const cps = cmapSet(t.cmap), gsub = layoutTags(t.GSUB), gpos = layoutTags(t.GPOS);
  const cov = {};
  for (const [k, list] of Object.entries(TESTS)) cov[k] = Math.round((100 * list.filter((c) => cps.has(c)).length) / list.length);
  const deva = [...cps].filter((c) => c >= 0x900 && c <= 0x97f).length;
  const need = ['akhn', 'rphf', 'half', 'pres', 'abvs', 'blws', 'psts', 'haln'];
  rows.push({ file: f, glyphsMapped: cps.size, devanagariCodepoints: deva, gsubScripts: gsub.scripts, devaShapingFeatures: need.filter((x) => gsub.features.includes(x)), gposFeatures: gpos.features.filter((x) => ['kern', 'mark', 'mkmk', 'dist', 'abvm', 'blwm'].includes(x)), coverage: cov });
}
writeFileSync(join(dir, 'COVERAGE.json'), JSON.stringify(rows, null, 1));
for (const r of rows) {
  const d = r.devanagariCodepoints ? `deva:${r.devanagariCodepoints}cp scripts:[${r.gsubScripts.filter((s) => /dev/.test(s)).join(',')}] feat:[${r.devaShapingFeatures.join(',')}]` : '';
  const c = r.coverage;
  console.log(`${r.file.padEnd(52)} cp:${String(r.glyphsMapped).padStart(5)}  ₹:${c['Rupee sign (₹)']}%  ।:${c['Danda and double danda (। ॥)']}%  ०-९:${c['Devanagari digits (० – ९)']}%  “”–…:${c['Typographic punctuation (“ ” ‘ ’ – — … ·)']}%  ZWJ:${c['ZWJ / ZWNJ (conjunct control)']}% ${d}`);
}
