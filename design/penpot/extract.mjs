// Renders the Claude Design pages in headless Chrome and dumps each artboard as a flat scene JSON.
// Usage: node extract.mjs [srcDir]   (defaults to the unzipped design export below)
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { fileURLToPath } from 'node:url';
import puppeteer from 'puppeteer-core';

const HERE = path.dirname(fileURLToPath(import.meta.url));
const SRC = process.argv[2] ?? 'C:/Users/tassio/AppData/Local/Temp/claude/82d701483a7d515a/4112b7c5-8cd4-4510-ab50-c0ed0eac6f77/scratchpad/src';
const OUT = path.join(HERE, 'out');
const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const PAGES = [
  { file: 'Chess Tier Design System.dc.html', name: 'Chess Tier Design System', slug: 'chess-tier-design-system', kind: 'cards' },
  { file: 'Tabuleiros DS.dc.html', name: 'Tabuleiros DS', slug: 'tabuleiros-ds', kind: 'cards' },
  { file: 'Tela de Jogo.dc.html', name: 'Tela de Jogo', slug: 'tela-de-jogo', kind: 'screen' },
];
const MIME = { '.html': 'text/html', '.js': 'text/javascript', '.png': 'image/png', '.jpg': 'image/jpeg', '.svg': 'image/svg+xml', '.json': 'application/json', '.webp': 'image/webp' };

function serve(root) {
  const server = http.createServer((req, res) => {
    const file = path.join(root, decodeURIComponent(req.url.split('?')[0]));
    fs.readFile(file, (err, data) => {
      if (err) { res.writeHead(404); res.end(); return; }
      res.writeHead(200, { 'content-type': MIME[path.extname(file).toLowerCase()] ?? 'application/octet-stream' });
      res.end(data);
    });
  });
  return new Promise((resolve) => server.listen(0, () => resolve(server)));
}

// ---------------------------------------------------------------- in-page extractor (self-contained)
async function extractArtboard(index) {
  const root = document.querySelector(`[data-ab-index="${index}"]`);
  const stats = { gradients: 0, shadows: 0, pseudo: 0, emptySlots: 0 };
  const list = [];
  let curKey = [];
  const nodes = { push: (n) => { n._k = curKey; list.push(n); } };
  const FILTER_PAD = 4;
  let boardHasFilterCache = null;
  const boardHasFilter = () => (boardHasFilterCache ??= [...root.querySelectorAll('img')].some((i) => effectiveFilter(getComputedStyle(i).filter)));

  const toHex = (n) => Math.round(n).toString(16).padStart(2, '0').toUpperCase();
  const colorCanvas = document.createElement('canvas'); colorCanvas.width = colorCanvas.height = 1;
  const colorCtx = colorCanvas.getContext('2d', { willReadFrequently: true });
  // Any CSS color Chrome understands (oklab, oklch, color-mix, hsl, named...) read back through a 1x1 canvas.
  function canvasColor(str) {
    if (!str || str === 'transparent') return null;
    colorCtx.fillStyle = '#010203'; colorCtx.fillStyle = str;
    const probe = colorCtx.fillStyle;
    colorCtx.fillStyle = '#040506'; colorCtx.fillStyle = str;
    if (probe !== colorCtx.fillStyle) return null; // unparseable
    const over = (bgc) => { colorCtx.globalCompositeOperation = 'copy'; colorCtx.fillStyle = bgc; colorCtx.fillRect(0, 0, 1, 1);
      colorCtx.globalCompositeOperation = 'source-over'; colorCtx.fillStyle = str; colorCtx.fillRect(0, 0, 1, 1); return colorCtx.getImageData(0, 0, 1, 1).data; };
    const w = over('#ffffff'), k = over('#000000');
    const a = 1 - (w[0] - k[0]) / 255;
    if (a <= 0.004) return { hex: '#000000', a: 0 };
    return { hex: `#${toHex(k[0] / a)}${toHex(k[1] / a)}${toHex(k[2] / a)}`, a: +a.toFixed(3) };
  }
  function parseColor(str) {
    if (!str) return null;
    let m = str.match(/^rgba?\(([^)]+)\)/);
    let r, g, b, a = 1;
    if (m) {
      const p = m[1].split(/[\s,\/]+/).filter(Boolean).map((v) => (v.endsWith('%') ? parseFloat(v) / 100 : parseFloat(v)));
      [r, g, b] = p; if (p.length > 3) a = p[3];
    } else if ((m = str.match(/^color\(srgb ([^)]+)\)/))) {
      const p = m[1].split(/[\s\/]+/).map(parseFloat);
      r = p[0] * 255; g = p[1] * 255; b = p[2] * 255; if (p.length > 3) a = p[3];
    } else return canvasColor(str);
    return { hex: `#${toHex(r)}${toHex(g)}${toHex(b)}`, a };
  }
  const px = (v) => parseFloat(v) || 0;
  const rectOf = (el) => el.getBoundingClientRect();
  const intersects = (r, c) => r.right > c[0] && r.left < c[2] && r.bottom > c[1] && r.top < c[3];
  const rotationOf = (cs) => {
    if (!cs.transform || cs.transform === 'none') return 0;
    const m = new DOMMatrix(cs.transform);
    return Math.atan2(m.b, m.a) * 180 / Math.PI;
  };
  const rootRect = rectOf(root);
  const rel = (cx, cy, w, h) => ({ x: +(cx - w / 2 - rootRect.left).toFixed(2), y: +(cy - h / 2 - rootRect.top).toFixed(2) });
  const num = (v) => +(+v).toFixed(2);

  // Draws `img` into a 2x canvas of the box size. `size` = null | [w|null, h|null] explicit dimensions (auto keeps ratio).
  // `filter` = computed CSS filter list (scaled to canvas px); `pad` = CSS px added on every side for drop-shadow overflow.
  const scaleFilter = (f, S) => f.replace(/(-?\d*\.?\d+)px/g, (m, v) => `${+v * S}px`);
  const effectiveFilter = (f) => (!f || f === 'none' || /^(brightness\(1\)\s*|saturate\(1\)\s*)+$/.test(f.trim()) ? null : f);
  function rasterize(img, boxW, boxH, fit, posX, posY, radius, size, filter = null, pad = 0) {
    const S = Math.min(2, 2048 / Math.max(boxW + 2 * pad, boxH + 2 * pad, 1));
    const cw = Math.max(1, Math.round((boxW + 2 * pad) * S)), ch = Math.max(1, Math.round((boxH + 2 * pad) * S));
    const c = document.createElement('canvas'); c.width = cw; c.height = ch;
    const ctx = c.getContext('2d');
    if (filter) ctx.filter = scaleFilter(filter, S);
    const iw = img.naturalWidth || img.width || boxW, ih = img.naturalHeight || img.height || boxH;
    let dw = boxW, dh = boxH;
    if (size) { dw = size[0] ?? iw * (size[1] / ih); dh = size[1] ?? ih * (size[0] / iw); }
    else if (fit === 'contain' || fit === 'scale-down') { const k = Math.min(boxW / iw, boxH / ih); const kk = fit === 'scale-down' ? Math.min(k, 1) : k; dw = iw * kk; dh = ih * kk; }
    else if (fit === 'cover') { const k = Math.max(boxW / iw, boxH / ih); dw = iw * k; dh = ih * k; }
    else if (fit === 'none') { dw = iw; dh = ih; }
    const dx = (boxW - dw) * posX, dy = (boxH - dh) * posY;
    if (radius > 0) { ctx.beginPath(); ctx.roundRect(pad * S, pad * S, boxW * S, boxH * S, radius * S); ctx.clip(); }
    ctx.drawImage(img, (dx + pad) * S, (dy + pad) * S, dw * S, dh * S);
    return c.toDataURL('image/png');
  }
  const loadImage = (src) => new Promise((res) => { const i = new Image(); i.onload = () => res(i); i.onerror = () => res(null); i.src = src; });
  const pos = (str) => str.split(' ').map((p) => (p.endsWith('%') ? parseFloat(p) / 100 : p === 'left' || p === 'top' ? 0 : p === 'right' || p === 'bottom' ? 1 : 0.5));

  function commonGeom(el, angle) {
    const r = rectOf(el);
    const w = el.offsetWidth || r.width, h = el.offsetHeight || r.height;
    return { w: num(w), h: num(h), ...rel(r.left + r.width / 2, r.top + r.height / 2, w, h), rotation: num(angle) };
  }

  function borderInfo(cs) {
    return ['top', 'right', 'bottom', 'left'].map((s) => {
      const width = px(cs[`border-${s}-width`]); const style = cs[`border-${s}-style`];
      const col = parseColor(cs[`border-${s}-color`]);
      return (width > 0 && style !== 'none' && style !== 'hidden' && col && col.a > 0) ? { s, width, style, col } : { s, width: 0 };
    });
  }

  const WRAP_SLACK = 1.04;
  // Replaces the space at each browser wrap point (found per character via Range rects) with a newline in the runs.
  function pinBreaks(runs, textItems) {
    const needles = [];
    let prevCy = null;
    for (const it of textItems) {
      const raw = it.node.textContent, fs = px(it.cs.fontSize), rg = document.createRange();
      for (let i = 0; i < raw.length; i++) {
        if (/\s/.test(raw[i])) continue;
        rg.setStart(it.node, i); rg.setEnd(it.node, i + 1);
        const r = rg.getClientRects()[0]; if (!r) continue;
        const cy = (r.top + r.bottom) / 2;
        if (prevCy !== null && cy - prevCy > fs * 0.6) needles.push(transformText(raw.slice(i).replace(/\s+/g, ' ').slice(0, 10), it.cs.textTransform));
        prevCy = cy;
      }
    }
    let cursor = 0;
    for (const nd of needles) {
      const all = runs.map((r) => r.text).join('');
      const k = all.indexOf(nd, cursor);
      if (k < 1 || all[k - 1] !== ' ') continue;
      let acc = 0;
      for (const r of runs) { if (k - 1 < acc + r.text.length) { const o = k - 1 - acc; r.text = r.text.slice(0, o) + String.fromCharCode(10) + r.text.slice(o + 1); break; } acc += r.text.length; }
      cursor = k;
    }
  }
  const NOWRAP = /^(nowrap|pre)$/;
  function styleOf(cs) {
    let family = cs.fontFamily.split(',')[0].trim().replace(/^["']|["']$/g, '');
    const stretch = parseFloat(cs.fontStretch);
    if (family === 'Archivo' && stretch && stretch <= 80) family = 'Archivo Narrow';
    const fontSize = px(cs.fontSize);
    const lh = cs.lineHeight === 'normal' ? 1.2 : px(cs.lineHeight) / fontSize;
    const col = parseColor(cs.color) ?? { hex: '#000000', a: 1 };
    return {
      fontFamily: family, fontWeight: String(cs.fontWeight), fontStyle: cs.fontStyle === 'italic' || cs.fontStyle === 'oblique' ? 'italic' : 'normal',
      fontSize, lineHeight: num(lh), letterSpacing: cs.letterSpacing === 'normal' ? 0 : num(px(cs.letterSpacing)), color: col.hex, alpha: col.a,
    };
  }
  const transformText = (str, tt) => tt === 'uppercase' ? str.toUpperCase() : tt === 'lowercase' ? str.toLowerCase()
    : tt === 'capitalize' ? str.replace(/(^|\s)(\p{L})/gu, (m, a, b) => a + b.toUpperCase()) : str;

  // Builds styled runs from raw items [{node?, br?, cs}], collapsing whitespace like CSS does.
  function buildRuns(items) {
    const runs = [];
    let prevSpace = true;
    const trimEnd = () => { const l = runs[runs.length - 1]; if (l) l.text = l.text.replace(/ +$/, ''); };
    for (const it of items) {
      if (it.br) { trimEnd(); runs.push({ text: '\n', ...styleOf(it.cs) }); prevSpace = true; continue; }
      const pre = /^pre/.test(it.cs.whiteSpace);
      let t = pre ? it.node.textContent : it.node.textContent.replace(/\s+/g, ' ');
      if (!pre && prevSpace) t = t.replace(/^ /, '');
      if (!t) continue;
      prevSpace = /[ \n]$/.test(t);
      runs.push({ text: transformText(t, it.cs.textTransform), ...styleOf(it.cs) });
    }
    trimEnd();
    while (runs.length && !runs[runs.length - 1].text) runs.pop();
    const merged = [];
    const keyOf = (r) => JSON.stringify({ ...r, text: 0 });
    for (const r of runs) {
      const l = merged[merged.length - 1];
      if (l && keyOf(l) === keyOf(r)) l.text += r.text; else merged.push(r);
    }
    return merged;
  }

  // One text node per block: its content box defines wrapping, runs carry the inline styles.
  function emitBlock(el, cs, items, ctx, sepAfter = false) {
    const runs = buildRuns(items);
    const lastNode = [...items].reverse().find((i) => i.node);
    const textItems = items.filter((i) => i.node);
    if (!runs.length || !textItems.length) return;
    const rects = [];
    for (const i of textItems) {
      const rg = document.createRange(); rg.selectNodeContents(i.node);
      for (const r of rg.getClientRects()) if (r.width > 0 && r.height > 0) rects.push(r);
    }
    if (!rects.length) return;
    const L = Math.min(...rects.map((r) => r.left)), T = Math.min(...rects.map((r) => r.top));
    const R = Math.max(...rects.map((r) => r.right)), B = Math.max(...rects.map((r) => r.bottom));
    if (!intersects({ left: L, top: T, right: R, bottom: B }, ctx.clip)) return;
    let W = R - L, H = B - T;
    const a = ctx.angle * Math.PI / 180, c = Math.abs(Math.cos(a)), s = Math.abs(Math.sin(a));
    if (ctx.angle && Math.abs(c * c - s * s) > 0.1) {
      const w0 = (W * c - H * s) / (c * c - s * s), h0 = (H * c - W * s) / (c * c - s * s);
      if (w0 > 0 && h0 > 0) { W = w0; H = h0; }
    }
    const lineH = Math.max(...runs.map((r) => r.fontSize * r.lineHeight));
    const firstH = rects.reduce((m, r) => (r.top < m.top ? r : m), rects[0]).height;
    const lines = Math.max(1, Math.round((H - Math.min(firstH, H)) / lineH) + 1);
    const nowrap = NOWRAP.test(cs.whiteSpace);
    const grow = lines === 1 || nowrap ? 'auto-width' : 'fixed';
    const cx = (L + R) / 2, cy = (T + B) / 2;
    let w, h, x, y;
    h = lines * lineH;
    if (grow === 'auto-width') {
      w = W; ({ x, y } = rel(cx, cy, w, h));
    } else {
      const g = commonGeom(el, 0);
      const bl = px(cs.borderLeftWidth), br = px(cs.borderRightWidth);
      const cw = el.clientWidth - px(cs.paddingLeft) - px(cs.paddingRight);
      w = cw > 0 ? cw : W;
      if (ctx.angle) ({ x, y } = rel(cx, cy, w, h));
      else { x = g.x + bl + px(cs.paddingLeft); y = rel(cx, cy, w, h).y; }
    }
    const first = runs[0];
    let align = { center: 'center', right: 'right', end: 'right' }[cs.textAlign] ?? 'left';
    // Flex/grid items: the browser drops the trailing space of an anonymous text item, but the design reads it as a word gap.
    if (sepAfter && grow === 'auto-width' && lastNode && /\s$/.test(lastNode.node.textContent) && !/^pre/.test(lastNode.cs.whiteSpace)) {
      const lr = runs[runs.length - 1];
      colorCtx.font = `${lr.fontStyle} ${lr.fontWeight} ${lr.fontSize}px "${lr.fontFamily}"`;
      const sw = colorCtx.measureText(' ').width;
      lr.text += ' '; w += sw; x -= sw;
    }
    // Penpot's Newsreader / Archivo Narrow measure ~3.5% wider than Chrome's, so its wrap points drift. Pin the browser's
    // line breaks as explicit newlines and give the box 4% of slack so Penpot never wraps earlier than the browser did.
    if (grow === 'fixed' && lines > 1 && !/^pre/.test(cs.whiteSpace)) {
      pinBreaks(runs, textItems);
      const w2 = Math.min(w * WRAP_SLACK, Math.max(w, root.offsetWidth - x));
      const grown = w2 - w;
      if (!ctx.angle) { x -= align === 'center' ? grown / 2 : align === 'right' ? grown : 0; w = w2; }
    }
    // Single-line centered/right text: give Penpot a roomy fixed box and let it align, instead of guessing the text width.
    let out = grow;
    if (grow === 'auto-width' && align !== 'left' && !ctx.angle) {
      const extra = 24; w += extra; x -= align === 'center' ? extra / 2 : extra; out = 'fixed';
    }
    nodes.push({
      type: 'text', x: num(x), y: num(y), w: num(w), h: num(h), rotation: num(ctx.angle), opacity: num(ctx.opacity * first.alpha),
      align, verticalAlign: 'top', grow: out, runs: runs.map(({ alpha, ...r }) => r),
    });
  }

  const SKIP_FILL = ['svg', 'defs', 'lineargradient', 'radialgradient', 'stop', 'clippath', 'mask', 'pattern'];
  async function serializeSvg(svg) {
    const clone = svg.cloneNode(true);
    const orig = [svg, ...svg.querySelectorAll('*')], cl = [clone, ...clone.querySelectorAll('*')];
    const hasImage = !!svg.querySelector('image, foreignObject');
    for (let i = 0; i < orig.length; i++) {
      const o = orig[i], n = cl[i], cs = getComputedStyle(o), t = o.tagName.toLowerCase();
      if (t === 'image') {
        const href = o.getAttribute('href') ?? o.getAttributeNS('http://www.w3.org/1999/xlink', 'href');
        if (href && !href.startsWith('data:')) {
          const blob = await (await fetch(href)).blob();
          const url = await new Promise((r) => { const fr = new FileReader(); fr.onload = () => r(fr.result); fr.readAsDataURL(blob); });
          n.setAttribute('href', url); n.removeAttributeNS('http://www.w3.org/1999/xlink', 'href');
        }
        continue;
      }
      if (!SKIP_FILL.includes(t)) {
        const fill = parseColor(cs.fill), stroke = parseColor(cs.stroke);
        n.setAttribute('fill', cs.fill.startsWith('url(') ? cs.fill : fill ? fill.hex : 'none');
        const fo = (fill ? fill.a : 1) * px(cs.fillOpacity);
        if (fo !== 1) n.setAttribute('fill-opacity', String(fo));
        n.setAttribute('stroke', cs.stroke.startsWith('url(') ? cs.stroke : stroke ? stroke.hex : 'none');
        if (stroke) {
          n.setAttribute('stroke-width', cs.strokeWidth); n.setAttribute('stroke-linecap', cs.strokeLinecap); n.setAttribute('stroke-linejoin', cs.strokeLinejoin);
          if (cs.strokeDasharray !== 'none') n.setAttribute('stroke-dasharray', cs.strokeDasharray);
          if (stroke.a !== 1) n.setAttribute('stroke-opacity', String(stroke.a));
        }
        if (cs.opacity !== '1') n.setAttribute('opacity', cs.opacity);
        if (t === 'text' || t === 'tspan') { n.setAttribute('font-family', cs.fontFamily); n.setAttribute('font-size', cs.fontSize); n.setAttribute('font-weight', cs.fontWeight); }
      }
      n.removeAttribute('style'); n.removeAttribute('class');
    }
    const r = rectOf(svg);
    const w = svg.clientWidth || r.width, h = svg.clientHeight || r.height;
    clone.setAttribute('width', num(w)); clone.setAttribute('height', num(h));
    clone.setAttribute('xmlns', 'http://www.w3.org/2000/svg');
    if (!clone.getAttribute('viewBox')) clone.setAttribute('viewBox', `0 0 ${num(w)} ${num(h)}`);
    return { text: new XMLSerializer().serializeToString(clone), w, h, hasImage };
  }

  function backgroundSize(cs, geom) {
    const sz = cs.backgroundSize.split(' ');
    if (sz[0] === 'cover' || sz[0] === 'contain') return { fit: sz[0], size: null };
    const dim = (v, total) => (!v || v === 'auto' ? null : v.endsWith('%') ? total * parseFloat(v) / 100 : px(v));
    const size = [dim(sz[0], geom.w), dim(sz[1], geom.h)];
    return size[0] == null && size[1] == null ? { fit: 'none', size: null } : { fit: 'fill', size };
  }

  // Solid (blur 0, non-inset) box-shadows only.
  function solidShadows(cs) {
    if (!cs.boxShadow || cs.boxShadow === 'none') return [];
    const parts = cs.boxShadow.split(/,(?![^(]*\))/).map((x) => x.trim());
    const out = [];
    for (const part of parts) {
      if (/inset/.test(part)) continue;
      const colM = part.match(/rgba?\([^)]+\)|color\([^)]+\)/);
      const col = colM && parseColor(colM[0]);
      const nums = part.replace(colM ? colM[0] : '', '').trim().split(/\s+/).map(parseFloat);
      if (!col || col.a === 0 || nums.length < 2 || (nums[2] || 0) !== 0 || (!nums[0] && !nums[1])) continue;
      out.push({ dx: nums[0], dy: nums[1], col });
    }
    return out;
  }

  // Rasterizes only the element's CSS background (gradients) at 2x through an SVG foreignObject.
  async function rasterizeCssBackground(cs, geom, radius) {
    const d = document.createElement('div');
    d.setAttribute('xmlns', 'http://www.w3.org/1999/xhtml');
    d.style.cssText = `width:${geom.w}px;height:${geom.h}px;border-radius:${radius}px;background-image:${cs.backgroundImage};background-size:${cs.backgroundSize};background-position:${cs.backgroundPosition};background-repeat:${cs.backgroundRepeat};background-origin:${cs.backgroundOrigin};`;
    const S = 2, W = Math.round(geom.w * S), H = Math.round(geom.h * S);
    const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${W}" height="${H}" viewBox="0 0 ${geom.w} ${geom.h}"><foreignObject width="${geom.w}" height="${geom.h}">${new XMLSerializer().serializeToString(d)}</foreignObject></svg>`;
    const img = await loadImage('data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg));
    if (!img) return null;
    const c = document.createElement('canvas'); c.width = W; c.height = H;
    c.getContext('2d').drawImage(img, 0, 0, W, H);
    return c.toDataURL('image/png');
  }

  // Paint order: path of [layer, ...] per stacking context; layers compare numerically (missing = 0, positioned auto = 0.5).
  function stackKey(el, cs, ctx) {
    const positioned = cs.position !== 'static';
    const parentFlex = el.parentElement && /flex|grid/.test(getComputedStyle(el.parentElement).display);
    const z = cs.zIndex === 'auto' ? null : parseInt(cs.zIndex, 10);
    if (z !== null && (positioned || parentFlex)) { const own = [...ctx.base, z]; return { own, inner: own, base: own }; }
    if (positioned) { const own = [...ctx.base, 0.5]; return { own, inner: own, base: ctx.base }; }
    return { own: ctx.key, inner: ctx.key, base: ctx.base };
  }
  const cmpKey = (a, b) => { for (let i = 0; i < Math.max(a.length, b.length); i++) { const d = (a[i] ?? 0) - (b[i] ?? 0); if (d) return d; } return 0; };

  async function walk(el, ctx, decorOnly = false) {
    if (el.nodeType !== 1) return;
    const tag = el.tagName.toLowerCase();
    if (['script', 'style', 'link', 'meta', 'template', 'helmet', 'noscript', 'head'].includes(tag)) return;
    const cs = getComputedStyle(el);
    if (cs.display === 'none' || cs.visibility === 'hidden') return;
    const own = parseFloat(cs.opacity);
    const opacity = ctx.opacity * (isNaN(own) ? 1 : own);
    if (opacity <= 0) return;
    if (cs.display === 'contents') {
      for (const k of el.childNodes) { if (k.nodeType === 1) await walk(k, ctx); }
      return;
    }
    const isRoot = el === root;
    const r = rectOf(el);
    if (!isRoot && !intersects(r, ctx.clip)) return;
    const angle = ctx.angle + rotationOf(cs);
    const key = stackKey(el, cs, ctx);
    curKey = key.own;
    const c2 = { ...ctx, opacity, angle, key: key.inner, base: key.base };
    if (cs.boxShadow !== 'none') stats.shadows++;
    for (const pe of ['::before', '::after']) { const pc = getComputedStyle(el, pe).content; if (pc && pc !== 'none' && pc !== 'normal') stats.pseudo++; }

    if (tag === 'svg') {
      const s = await serializeSvg(el);
      const g = { ...commonGeom(el, angle), w: num(s.w), h: num(s.h) };
      if (s.hasImage) {
        const img = await loadImage('data:image/svg+xml;charset=utf-8,' + encodeURIComponent(s.text));
        if (img) nodes.push({ type: 'image', name: 'svg-raster', ...g, opacity: num(opacity), dataUrl: rasterize(img, s.w, s.h, 'fill', 0.5, 0.5, 0, null) });
      } else nodes.push({ type: 'svg', ...g, opacity: num(opacity), svg: s.text });
      return;
    }
    if (tag === 'image-slot') { emitSlot(el, c2); return; }

    const geom = commonGeom(el, angle);
    if (geom.w > 0 && geom.h > 0) {
      const bg = parseColor(cs.backgroundColor);
      const borders = borderInfo(cs);
      const active = borders.filter((b) => b.width > 0);
      const uniform = active.length === 4 && borders.every((b) => b.width === borders[0].width && b.style === borders[0].style && b.col.hex === borders[0].col.hex && b.col.a === borders[0].col.a);
      const hasFill = !isRoot && bg && bg.a > 0;
      let radius = px(cs.borderTopLeftRadius);
      if (cs.borderTopLeftRadius.endsWith('%')) radius = Math.min(geom.w, geom.h) * parseFloat(cs.borderTopLeftRadius) / 100;
      radius = Math.min(radius, Math.min(geom.w, geom.h) / 2);
      for (const sh of solidShadows(cs)) {
        const ca0 = Math.cos(angle * Math.PI / 180), sa0 = Math.sin(angle * Math.PI / 180);
        nodes.push({ type: 'rect', name: 'shadow-' + tag, ...geom, x: num(geom.x + sh.dx * ca0 - sh.dy * sa0), y: num(geom.y + sh.dx * sa0 + sh.dy * ca0), opacity: num(opacity), fill: sh.col.hex, fillOpacity: num(sh.col.a), radius: num(radius), stroke: null });
      }
      if (hasFill || uniform) {
        const node = { type: 'rect', name: tag, ...geom, opacity: num(opacity), fill: hasFill ? bg.hex : null, fillOpacity: hasFill ? num(bg.a) : 1, radius: num(radius), stroke: null };
        if (uniform) {
          const b = borders[0];
          node.stroke = { color: b.col.hex, width: b.width, style: b.style === 'dashed' || b.style === 'dotted' ? b.style : 'solid' };
          if (b.col.a < 1) node.stroke.opacity = num(b.col.a);
        }
        nodes.push(node);
      }
      if (!uniform) {
        const ca = Math.cos(angle * Math.PI / 180), sa = Math.sin(angle * Math.PI / 180);
        for (const b of active) {
          const horiz = b.s === 'top' || b.s === 'bottom';
          const bw = horiz ? geom.w : b.width, bh = horiz ? b.width : geom.h;
          const lx = b.s === 'right' ? geom.w - b.width : 0, ly = b.s === 'bottom' ? geom.h - b.width : 0;
          const dx = lx + bw / 2 - geom.w / 2, dy = ly + bh / 2 - geom.h / 2;
          const cx = geom.x + geom.w / 2 + dx * ca - dy * sa, cy = geom.y + geom.h / 2 + dx * sa + dy * ca;
          nodes.push({ type: 'rect', name: `border-${b.s}`, x: num(cx - bw / 2), y: num(cy - bh / 2), w: num(bw), h: num(bh), rotation: geom.rotation, opacity: num(opacity), fill: b.col.hex, fillOpacity: num(b.col.a), radius: 0, stroke: null });
        }
      }
      const bi = cs.backgroundImage;
      if (bi && bi !== 'none') {
        const um = bi.match(/^url\(["']?([^"')]+)["']?\)/);
        if (um) {
          const img = await loadImage(um[1]);
          if (img) {
            const { fit, size } = backgroundSize(cs, geom);
            const [pxv, pyv] = pos(cs.backgroundPosition);
            nodes.push({ type: 'image', name: 'bg-' + tag, ...geom, opacity: num(opacity), dataUrl: rasterize(img, geom.w, geom.h, fit, pxv, pyv, radius, size) });
          }
        } else if (/gradient/.test(bi)) {
          stats.gradients++;
          const url = await rasterizeCssBackground(cs, geom, radius);
          if (url) nodes.push({ type: 'image', name: 'bg-gradient-' + tag, ...geom, opacity: num(opacity), dataUrl: url });
        }
      }
    }

    if (tag === 'img') {
      const img = await loadImage(el.currentSrc || el.src);
      if (img) {
        const [pxv, pyv] = pos(cs.objectPosition);
        const radius = Math.min(px(cs.borderTopLeftRadius), Math.min(geom.w, geom.h) / 2);
        // Small tiles of a board that uses CSS filters all get the same transparent margin so paired tiles stay the same size.
        const pad = boardHasFilter() && geom.w <= 200 && geom.h <= 200 ? FILTER_PAD : 0;
        const filter = effectiveFilter(cs.filter);
        nodes.push({ type: 'image', name: 'img', ...geom, x: num(geom.x - pad), y: num(geom.y - pad), w: num(geom.w + 2 * pad), h: num(geom.h + 2 * pad),
          opacity: num(opacity), dataUrl: rasterize(img, geom.w, geom.h, cs.objectFit, pxv, pyv, radius, null, filter, pad) });
      }
      return;
    }

    const clips = cs.overflowX !== 'visible' || cs.overflowY !== 'visible';
    const clip = clips ? [Math.max(ctx.clip[0], r.left), Math.max(ctx.clip[1], r.top), Math.min(ctx.clip[2], r.right), Math.min(ctx.clip[3], r.bottom)] : ctx.clip;
    const inner = { ...c2, clip };
    if (decorOnly) return;
    await walkInline(el, cs, inner);
  }

  // Direct inline content of a block becomes one text node; block-level children are walked on their own.
  async function walkInline(block, bcs, inner) {
    let items = [];
    const flush = (sepAfter = false) => { curKey = inner.key; if (items.some((i) => i.node && i.node.textContent.trim())) emitBlock(block, bcs, items, inner, sepAfter); items = []; };
    const collect = async (parent) => {
      const pcs = getComputedStyle(parent);
      for (const k of parent.childNodes) {
        if (k.nodeType === 3) items.push({ node: k, cs: pcs });
        else if (k.nodeType !== 1) continue;
        else if (k.tagName === 'BR') items.push({ br: true, cs: pcs });
        else {
          const kcs = getComputedStyle(k), t = k.tagName.toLowerCase();
          if (kcs.display === 'inline' && !['svg', 'img', 'image-slot', 'script', 'style'].includes(t)) {
            await walk(k, inner, true); await collect(k);
          } else { flush(/flex|grid/.test(bcs.display)); await walk(k, inner); }
        }
      }
    };
    await collect(block);
    flush();
  }

  function emitSlot(el, ctx) {
    curKey = ctx.key;
    const g = commonGeom(el, ctx.angle);
    const img = el.shadowRoot?.querySelector('.frame img');
    if (img && img.style.display !== 'none' && img.naturalWidth > 0 && img.src) {
      nodes.push({ type: 'image', name: 'image-slot', ...g, opacity: num(ctx.opacity), dataUrl: rasterize(img, g.w, g.h, 'cover', 0.5, 0.5, 0, null) });
      return;
    }
    stats.emptySlots++;
    nodes.push({ type: 'rect', name: 'image-slot', ...g, opacity: num(ctx.opacity), fill: '#FBF8F1', fillOpacity: 0.5, radius: 0, stroke: { color: '#1E2230', width: 1, style: 'dashed' } });
    const ph = el.getAttribute('placeholder');
    if (ph) {
      nodes.push({ type: 'text', x: num(g.x), y: num(g.y + g.h / 2 - 9), w: num(g.w), h: 18, rotation: 0, opacity: num(ctx.opacity), align: 'center', verticalAlign: 'top', grow: 'fixed', runs: [{ text: ph, fontFamily: 'Archivo', fontWeight: '400', fontStyle: 'normal', fontSize: 13, lineHeight: 1.3, letterSpacing: 0, color: '#1E2230' }] });
    }
  }

  const bg = parseColor(getComputedStyle(root).backgroundColor);
  await walk(root, { opacity: 1, angle: 0, key: [], base: [], clip: [rootRect.left, rootRect.top, rootRect.right, rootRect.bottom] });
  const ordered = list.map((n, i) => [n, i]).sort((p, q) => cmpKey(p[0]._k, q[0]._k) || p[1] - q[1]).map((p) => { delete p[0]._k; return p[0]; });
  return {
    x: num(rootRect.left + scrollX), y: num(rootRect.top + scrollY), w: num(root.offsetWidth || rootRect.width), h: num(root.offsetHeight || rootRect.height),
    bg: bg && bg.a > 0 ? bg.hex : '#FFFFFF', nodes: ordered, stats,
  };
}

// ---------------------------------------------------------------- artboard discovery (in-page)
function collectArtboards() {
  const clean = (s) => s.replace(/\s+/g, ' ').trim();
  const out = [];
  const mark = (el, meta) => { el.setAttribute('data-ab-index', String(out.length)); out.push(meta); };
  const opts = [...document.querySelectorAll('.dv-opt')];
  for (const opt of opts) {
    const el = opt.querySelector('.dv-card') ?? opt.querySelector('[data-screen-label]');
    if (!el) continue;
    const oid = clean(opt.querySelector('.dv-oid')?.textContent ?? opt.id);
    const full = clean(opt.querySelector('.dv-olabel')?.textContent ?? '');
    const rest = full.startsWith(oid) ? full.slice(oid.length).trim() : full;
    const section = clean(opt.closest('section.dv-turn')?.querySelector('.dv-tname')?.textContent ?? '');
    mark(el, { id: oid || opt.id, label: rest ? `${oid} · ${rest}` : oid, section });
  }
  if (!opts.length) {
    for (const el of document.querySelectorAll('[data-screen-label]')) {
      const label = el.getAttribute('data-screen-label');
      mark(el, { id: label.toLowerCase().replace(/\W+/g, '-') + (out.length ? '-' + (out.length + 1) : ''), label, section: '' });
    }
  }
  return out;
}

async function waitForRender(page, kind) {
  await page.evaluate(() => document.fonts.ready);
  const selector = kind === 'cards' ? '.dv-card' : '[data-screen-label]';
  let last = -1, stable = 0;
  for (let i = 0; i < 60 && stable < 4; i++) {
    const n = await page.evaluate((s) => document.querySelectorAll(s).length, selector);
    stable = n > 0 && n === last ? stable + 1 : 0; last = n;
    await new Promise((r) => setTimeout(r, 400));
  }
  await page.evaluate(() => document.fonts.ready);
}

async function main() {
  fs.mkdirSync(OUT, { recursive: true });
  // Empty the folder instead of removing it: a shell may be sitting inside out/ (Windows refuses to delete a cwd).
  for (const f of fs.readdirSync(OUT)) { try { fs.rmSync(path.join(OUT, f), { recursive: true, force: true }); } catch (e) { console.warn('could not remove', f); } }
  fs.mkdirSync(path.join(OUT, 'img'), { recursive: true });
  const server = await serve(SRC);
  const browser = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--force-device-scale-factor=1'] });
  try {
    for (const p of PAGES) {
      const page = await browser.newPage();
      await page.setViewport({ width: 1700, height: 1000 });
      page.on('pageerror', (e) => console.warn('pageerror', String(e).slice(0, 120)));
      await page.goto(`http://localhost:${server.address().port}/${encodeURIComponent(p.file)}`, { waitUntil: 'networkidle0' });
      await waitForRender(page, p.kind);
      const metas = await page.evaluate(collectArtboards);
      const artboards = [];
      const refDir = path.join(OUT, 'ref', p.slug);
      fs.mkdirSync(refDir, { recursive: true });
      for (let i = 0; i < metas.length; i++) {
        const res = await page.evaluate(extractArtboard, i);
        for (const n of res.nodes) {
          if (!n.dataUrl) continue;
          const buf = Buffer.from(n.dataUrl.split(',')[1], 'base64');
          const sha = crypto.createHash('sha1').update(buf).digest('hex');
          const file = path.join(OUT, 'img', `${sha}.png`);
          if (!fs.existsSync(file)) fs.writeFileSync(file, buf);
          n.file = `img/${sha}.png`; delete n.dataUrl; delete n.name;
        }
        const handle = await page.$(`[data-ab-index="${i}"]`);
        await handle.screenshot({ path: path.join(refDir, `${metas[i].id}.png`) });
        const { stats, ...board } = res;
        artboards.push({ ...metas[i], ...board });
        console.log(`${p.slug} ${metas[i].id}: ${res.nodes.length} nodes`, JSON.stringify(stats));
      }
      artboards.sort((a, b) => a.id.localeCompare(b.id));
      fs.writeFileSync(path.join(OUT, `${p.slug}.orig.json`), JSON.stringify({ page: p.name, artboards }, null, 1));
      await page.close();
    }
  } finally { await browser.close(); server.close(); }
}
main().catch((e) => { console.error(e); process.exit(1); });
