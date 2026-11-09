// Validates out/*.json against the scene schema and prints counts per page.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const OUT = path.join(path.dirname(fileURLToPath(import.meta.url)), 'out');
const errors = [];
const err = (m) => errors.push(m);
const isNum = (v) => typeof v === 'number' && Number.isFinite(v);
const HEX = /^#[0-9A-Fa-f]{6}$/;
const GEOM = ['x', 'y', 'w', 'h', 'rotation', 'opacity'];
const REQUIRED = {
  rect: ['fill', 'fillOpacity', 'radius', 'stroke'],
  text: ['text', 'fontFamily', 'fontWeight', 'fontStyle', 'fontSize', 'lineHeight', 'letterSpacing', 'color', 'align'],
  image: ['file'],
  svg: ['svg'],
};

function checkNode(where, n) {
  if (!REQUIRED[n.type]) return err(`${where}: bad type ${n.type}`);
  for (const k of [...GEOM, ...REQUIRED[n.type]]) if (!(k in n)) err(`${where}: missing ${k}`);
  for (const k of GEOM) if (k in n && !isNum(n[k])) err(`${where}: ${k} not finite`);
  if (n.w <= 0 || n.h <= 0) err(`${where}: non-positive size`);
  if (n.type === 'rect') {
    if (n.fill !== null && !HEX.test(n.fill)) err(`${where}: bad fill`);
    if (n.stroke && (!HEX.test(n.stroke.color) || !isNum(n.stroke.width) || !['solid', 'dashed', 'dotted'].includes(n.stroke.style))) err(`${where}: bad stroke`);
  }
  if (n.type === 'text') {
    if (!HEX.test(n.color)) err(`${where}: bad color`);
    for (const k of ['fontSize', 'lineHeight', 'letterSpacing']) if (!isNum(n[k])) err(`${where}: ${k} not finite`);
    if (!['left', 'center', 'right'].includes(n.align)) err(`${where}: bad align`);
  }
  if (n.type === 'image' && !fs.existsSync(path.join(OUT, n.file))) err(`${where}: missing file ${n.file}`);
  if (n.type === 'svg' && !n.svg.startsWith('<svg')) err(`${where}: svg does not start with <svg`);
}

for (const f of fs.readdirSync(OUT).filter((f) => f.endsWith('.json'))) {
  const scene = JSON.parse(fs.readFileSync(path.join(OUT, f), 'utf8'));
  const counts = { rect: 0, text: 0, image: 0, svg: 0 };
  const files = new Set();
  let emptySlots = 0;
  if (!scene.page || !Array.isArray(scene.artboards)) err(`${f}: bad root`);
  for (const a of scene.artboards) {
    for (const k of ['id', 'label', 'section', 'x', 'y', 'w', 'h', 'bg', 'nodes']) if (!(k in a)) err(`${f}/${a.id}: missing ${k}`);
    for (const k of ['x', 'y', 'w', 'h']) if (!isNum(a[k])) err(`${f}/${a.id}: ${k} not finite`);
    if (!HEX.test(a.bg)) err(`${f}/${a.id}: bad bg`);
    a.nodes.forEach((n, i) => {
      checkNode(`${f}/${a.id}#${i}`, n);
      counts[n.type]++;
      if (n.type === 'image') files.add(n.file);
      if (n.type === 'rect' && n.name === 'image-slot') emptySlots++;
    });
  }
  console.log(`${f}: artboards=${scene.artboards.length} [${scene.artboards.map((a) => a.id).join(',')}]`);
  console.log(`   nodes rect=${counts.rect} text=${counts.text} image=${counts.image} svg=${counts.svg} | unique images=${files.size} | empty image-slots=${emptySlots}`);
}
if (errors.length) { console.error(`${errors.length} problem(s):\n` + errors.slice(0, 30).join('\n')); process.exit(1); }
console.log('OK: all scenes valid');
