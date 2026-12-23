// Inlines src/shared.css into each page in src/ so every output file is self-contained (no network, no relative CSS).
// Usage (from this folder):  node build.mjs
import { readFileSync, writeFileSync, readdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const shared = readFileSync(join(here, 'src', 'shared.css'), 'utf8');
const type = readFileSync(join(here, 'src', 'type.css'), 'utf8');
const prefs = readFileSync(join(here, 'src', 'prefs.js'), 'utf8');
const coverage = 'const COVERAGE=' + readFileSync(join(here, 'fonts', 'COVERAGE.json'), 'utf8') + ';';
for (const f of readdirSync(join(here, 'src')).filter((n) => n.endsWith('.html'))) {
  const out = readFileSync(join(here, 'src', f), 'utf8').replace('/*@shared*/', shared).replace('/*@type*/', type).replace('/*@coverage*/', coverage).replace('/*@prefs*/', prefs);
  writeFileSync(join(here, f), out);
  console.log('built', f, out.length, 'bytes');
}
