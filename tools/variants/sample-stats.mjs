#!/usr/bin/env node
// Estatística de aberturas por faixa de Elo a partir do dump CC0 do Lichess (database.lichess.org).
// Uso: node --max-old-space-size=4096 tools/variants/sample-stats.mjs <dump.pgn.zst (pode ser parcial)> <saida.json> [--tsv openings.tsv] [--anchors anchors.json]
// Para cada partida (Elo médio -> faixa): (1) classifica pelos lances com o chess-openings (CC0; chave "ECO|nome|lances"): a entrada mais funda do TSV que é
// prefixo dos lances (ordem de lances; não detecta transposição); (2) para cada âncora de ficha que é prefixo dos lances, conta as
// continuações até +CONT lances (árvore, como o explorer, só que sem transposição).
// Idempotente: mesma entrada => mesma saída. Um dump parcial (curl -r) termina num frame incompleto, que é descartado.
// Formato do dump: [frame skippable de 12 bytes com o tamanho do frame seguinte][frame zstd] repetido.
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const args = process.argv.slice(2);
const opt = (n, d) => (args.includes(n) ? args[args.indexOf(n) + 1] : d);
const [inFile, outFile] = args.filter((a, i) => !a.startsWith('--') && !(i > 0 && args[i - 1].startsWith('--')));
if (!inFile || !outFile) { console.error('uso: sample-stats.mjs <dump.pgn.zst> <out.json> [--tsv f] [--anchors f]'); process.exit(2); }
const tsvFile = opt('--tsv', path.join(HERE, '../../composeApp/src/commonMain/composeResources/files/openings/openings.tsv'));
const anchorFile = opt('--anchors', path.join(HERE, 'anchors.json'));
const CONT = 12; // plies depois da âncora
const MAXPLY = 60;

const BANDS = ['<1200', '1200-1599', '1600-1999', '2000+'];
const band = (e) => (e < 1200 ? 0 : e < 1600 ? 1 : e < 2000 ? 2 : 3);
const san = (p) => p.replace(/\{[^}]*\}/g, ' ').replace(/\d+\.(\.\.)?/g, ' ').split(/\s+/).filter(Boolean);

// trie do TSV
const root = new Map();
for (const l of fs.readFileSync(tsvFile, 'utf8').split('\n')) {
  if (!l || l[0] === '#') continue;
  const [eco, name, pgn] = l.split('\t');
  let n = { c: root };
  let cur = root, node = null;
  for (const m of san(pgn)) { node = cur.get(m); if (!node) { node = { c: new Map() }; cur.set(m, node); } cur = node.c; }
  if (node && !node.e) node.e = `${eco}|${name}|${san(pgn).join(' ')}`;
  void n;
}
const anchors = Object.entries(JSON.parse(fs.readFileSync(anchorFile, 'utf8'))).map(([id, p]) => ({ id, s: p.split(' ') }));
const byFirst = {};
for (const a of anchors) (byFirst[a.s[0]] ??= []).push(a);

const counts = {}; // "ECO|nome" -> [4]
const totals = [0, 0, 0, 0];
const cont = Object.fromEntries(anchors.map((a) => [a.id, { n: [0, 0, 0, 0], t: new Map() }]));
let games = 0;

const resultTok = /^(1-0|0-1|1\/2-1\/2|\*)$/;
function game(h, moveText) {
  const w = +h.WhiteElo, b = +h.BlackElo;
  if (!(w > 0 && b > 0)) return;
  const k = band((w + b) / 2);
  const mv = [];
  for (const tok of moveText.replace(/\{[^}]*\}/g, ' ').split(/\s+/)) {
    if (!tok || /^\d+\.+$/.test(tok) || resultTok.test(tok)) continue;
    mv.push(tok.replace(/[?!]+$/, ''));
    if (mv.length >= MAXPLY) break;
  }
  if (!mv.length) return;
  games++; totals[k]++;
  let cur = root, last = null;
  for (const m of mv) { const n = cur.get(m); if (!n) break; if (n.e) last = n.e; cur = n.c; }
  if (last) (counts[last] ??= [0, 0, 0, 0])[k]++;
  for (const a of byFirst[mv[0]] ?? []) {
    if (a.s.length > mv.length) continue;
    let ok = true;
    for (let i = 1; i < a.s.length; i++) if (a.s[i] !== mv[i]) { ok = false; break; }
    if (!ok) continue;
    const c = cont[a.id];
    c.n[k]++;
    for (let d = 1; d <= CONT && a.s.length + d <= mv.length; d++) {
      const key = mv.slice(a.s.length, a.s.length + d).join(' ');
      let v = c.t.get(key); if (!v) { v = [0, 0, 0, 0]; c.t.set(key, v); } v[k]++;
    }
  }
}

const hdr = /^\[(\w+) "(.*)"\]$/;
let h = {};
let moves = null;
const onLine = (line) => {
  const m = hdr.exec(line);
  if (m) { if (moves !== null) { game(h, moves); h = {}; moves = null; } h[m[1]] = m[2]; }
  else if (line.length) moves = (moves ?? '') + ' ' + line;
};

const fd = fs.openSync(inFile, 'r');
const size = fs.fstatSync(fd).size;
const head = Buffer.alloc(8);
let off = 0, frames = 0, carry = '';
while (off + 12 <= size) {
  fs.readSync(fd, head, 0, 8, off);
  if (((head.readUInt32LE(0) & 0xfffffff0) >>> 0) !== 0x184d2a50) { console.error(`frame inesperado em ${off}`); break; }
  const len = head.readUInt32LE(4);
  if (len !== 4) { off += 8 + len; continue; }
  fs.readSync(fd, head, 0, 4, off + 8);
  const frameLen = head.readUInt32LE(0);
  const start = off + 12;
  if (start + frameLen > size) break; // último frame incompleto
  const buf = Buffer.alloc(frameLen);
  fs.readSync(fd, buf, 0, frameLen, start);
  const lines = (carry + zlib.zstdDecompressSync(buf).toString('utf8')).split('\n');
  carry = lines.pop();
  for (const l of lines) onLine(l);
  frames++; off = start + frameLen;
}
fs.closeSync(fd);
// a partida em curso no fim do último frame lido é descartada (pode estar cortada)

const sortObj = (o) => Object.fromEntries(Object.entries(o).sort(([a], [b]) => (a < b ? -1 : 1)));
const contOut = {};
for (const [id, c] of Object.entries(cont)) {
  const t = {};
  for (const [k, v] of [...c.t.entries()].sort(([a], [b]) => (a < b ? -1 : 1))) if (v[0] + v[1] + v[2] + v[3] >= 3) t[k] = v;
  contOut[id] = { n: c.n, t };
}
fs.writeFileSync(outFile, JSON.stringify({ bands: BANDS, frames, games, totals, tsv: path.basename(tsvFile), counts: sortObj(counts), cont: contOut }));
console.log(`frames: ${frames}; partidas: ${games}; por faixa: ${BANDS.map((b, i) => `${b}=${totals[i]}`).join(' ')}; entradas do TSV vistas: ${Object.keys(counts).length}`);
