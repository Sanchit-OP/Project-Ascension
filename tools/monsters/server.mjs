// Hands drawing jobs to the page (index.html) and saves the pictures it sends back. Local only.
//   node tools/monsters/server.mjs            then open http://127.0.0.1:8791/ in a browser with a graphics card
//   curl -s -XPOST 127.0.0.1:8791/draw -d '{"monster":"pip","out":"build/monsters/pip.png"}'
import http from 'node:http'; import fs from 'node:fs'; import path from 'node:path'; import {fileURLToPath} from 'node:url';
const here = path.dirname(fileURLToPath(import.meta.url)), root = path.resolve(here, '../..');
const waiting = [], jobs = [], open = new Map(); let next = 1;
const body = q => new Promise(r => { const c = []; q.on('data', d => c.push(d)); q.on('end', () => r(Buffer.concat(c))); });
const give = () => { while (waiting.length && jobs.length) { const w = waiting.shift(), j = jobs.shift(); w.end(JSON.stringify(j)); } };
http.createServer(async (q, s) => {
  const u = new URL(q.url, 'http://x');
  if (u.pathname === '/draw') { const j = JSON.parse(await body(q)); j.id = next++; open.set(j.id, {s, j}); jobs.push(j); give(); return; }
  if (u.pathname === '/job') { waiting.push(s); q.on('close', () => { const i = waiting.indexOf(s); if (i >= 0) waiting.splice(i, 1); }); give(); return; }
  if (u.pathname === '/log') { console.log(new Date().toISOString().slice(17, 23), String(await body(q))); s.end(); return; }
  if (u.pathname === '/done') {
    const o = open.get(+u.searchParams.get('id')), b = await body(q); s.end(); if (!o) return; open.delete(o.j.id);
    if (u.searchParams.get('bad')) { o.s.end('FAILED ' + b + '\n'); return; }
    const f = path.resolve(root, o.j.out); fs.mkdirSync(path.dirname(f), {recursive: true}); fs.writeFileSync(f, b); o.s.end(u.searchParams.get('note') + '\n'); return; }
  const f = path.join(here, u.pathname === '/' ? 'index.html' : path.normalize(u.pathname));
  if (!f.startsWith(here) || !fs.existsSync(f)) { s.statusCode = 404; s.end(); return; }
  s.setHeader('content-type', f.endsWith('.js') ? 'text/javascript' : 'text/html'); s.setHeader('cache-control', 'no-store'); s.end(fs.readFileSync(f));
}).listen(8791, '127.0.0.1', () => console.log('ready'));
