// Local-only static server for the design prototype. No dependencies, no network, no writes.
//   node serve.mjs            -> http://localhost:5173
//   PORT=8080 node serve.mjs  -> another port
// It binds to 127.0.0.1 only, serves nothing outside this folder, and gives the prototype clean routes so it behaves like one
// connected site instead of a pile of files. The .html file names keep working too (and the files still open from disk).
import { createServer } from 'node:http';
import { readFile, stat } from 'node:fs/promises';
import { dirname, join, normalize, extname, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = dirname(fileURLToPath(import.meta.url));
const port = Number(process.env.PORT || 5173);

const ROUTES = {
  '/': '01-public.html',
  '/app': '04-workspace-calm.html',
  '/app/previous': '02-workspace.html',
  '/review': '00-review.html',
  '/review/system': '03-system.html',
  '/review/before-after': '05-compare.html',
  '/review/typography': '06-typography.html',
  '/review/pairings': '07-pairings.html',
  '/review/india': '08-india-typography.html',
};
const BY_FILE = Object.fromEntries(Object.entries(ROUTES).map(([r, f]) => [f, r]));
const MIME = { '.html': 'text/html; charset=utf-8', '.css': 'text/css; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.mjs': 'text/javascript; charset=utf-8', '.json': 'application/json; charset=utf-8', '.woff2': 'font/woff2', '.txt': 'text/plain; charset=utf-8', '.md': 'text/plain; charset=utf-8', '.svg': 'image/svg+xml' };

// Turn "04-workspace-calm.html#open=1" into "/app#open=1" inside HTML responses, so URLs in the address bar are clean.
const FILE_RE = new RegExp('(["\'(=])(' + Object.keys(BY_FILE).map((f) => f.replace(/\./g, '\\.')).join('|') + ')(?=[#?"\')\\s])', 'g');
// Fonts are referenced relatively so the files work from disk; on nested routes (/review/…) make them root-relative.
const rewrite = (html) => html.replace(FILE_RE, (_, pre, file) => pre + BY_FILE[file]).replace(/url\(fonts\//g, 'url(/fonts/');

const NOT_FOUND = `<!doctype html><meta charset="utf-8"><title>Not found</title><body style="font:18px/1.5 Georgia,serif;background:#f2f0e8;color:#1a2023;padding:12vh 8vw">
<p style="font:600 12px monospace;letter-spacing:.14em;color:#a82d10">404 · QUERY</p><h1 style="font-size:56px;margin:.2em 0">We can’t find that page.</h1>
<p>It isn’t part of this prototype. <a href="/">Back to the publication</a> · <a href="/app">the workspace</a> · <a href="/review">the review hub</a></p></body>`;

createServer(async (req, res) => {
  try {
    if (req.method !== 'GET' && req.method !== 'HEAD') { res.writeHead(405, { Allow: 'GET, HEAD' }); return res.end(); }
    const url = new URL(req.url, 'http://localhost');
    let path = decodeURIComponent(url.pathname);
    if (path.length > 1 && path.endsWith('/')) path = path.slice(0, -1);
    let file = ROUTES[path];
    if (!file) {
      const rel = normalize(path).replace(/^([/\\])+/, '');
      const full = join(root, rel);
      if (!full.startsWith(root + sep) || /(^|[\\/])(node_modules|\.git)([\\/]|$)/.test(rel)) { res.writeHead(404, { 'Content-Type': MIME['.html'] }); return res.end(NOT_FOUND); }
      const s = await stat(full).catch(() => null);
      if (!s || !s.isFile()) { res.writeHead(404, { 'Content-Type': MIME['.html'] }); return res.end(NOT_FOUND); }
      file = rel;
    }
    const full = join(root, file), ext = extname(full).toLowerCase();
    let body = await readFile(full);
    if (ext === '.html') body = Buffer.from(rewrite(body.toString('utf8')));
    res.writeHead(200, { 'Content-Type': MIME[ext] || 'application/octet-stream', 'Cache-Control': 'no-cache', 'X-Content-Type-Options': 'nosniff', 'Referrer-Policy': 'no-referrer' });
    res.end(req.method === 'HEAD' ? undefined : body);
  } catch (e) {
    res.writeHead(500, { 'Content-Type': MIME['.txt'] }); res.end('Server error');
  }
}).listen(port, '127.0.0.1', () => {
  console.log(`THE FINE PRINT — design prototype (synthetic content, local only)`);
  console.log(`  Publication      http://localhost:${port}/`);
  console.log(`  Workspace        http://localhost:${port}/app`);
  console.log(`  Review hub       http://localhost:${port}/review`);
  console.log(`Ctrl+C to stop.`);
});
