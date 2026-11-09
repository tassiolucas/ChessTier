// Penpot plugin-side helpers, prepended to every execute_code call by penpot_write.py.
const TAG = "migrated";
const findFont = (family) => penpot.fonts.findByName(family) || penpot.fonts.findByName("Archivo");
const pickVariant = (font, weight, style) => {
  const w = parseInt(weight, 10) || 400, st = style === "italic" ? "italic" : "normal";
  const same = font.variants.filter(v => v.fontStyle === st);
  const pool = same.length ? same : font.variants;
  return pool.slice().sort((a, b) => Math.abs(a.fontWeight - w) - Math.abs(b.fontWeight - w))[0];
};
const tagged = (page, key, val) => page.findShapes().filter(s =>
  s.getPluginData(TAG) === "1" && s.getPluginData(key) === val);

async function ensurePage(name, reuseFirst) {
  let page = penpot.currentFile.pages.find(p => p.name === name);
  if (!page && reuseFirst) {
    const first = penpot.currentFile.pages.find(p => p.name === "Page 1");
    if (first && first.root.children.length === 0) { first.name = name; page = first; }
  }
  if (!page) { page = penpot.createPage(); page.name = name; }
  if (penpot.currentPage?.id !== page.id) await penpot.openPage(page);
  return penpot.currentPage;
}

function clearArtboard(page, id) {
  let n = 0;
  for (const s of tagged(page, "artboardId", id)) { s.remove(); n++; }
  return n;
}

function fillOf(color, opacity) { return [{ fillColor: color, fillOpacity: opacity ?? 1 }]; }

function strokeOf(s) {
  return [{ strokeColor: s.color, strokeWidth: s.width, strokeOpacity: s.opacity ?? 1,
            strokeAlignment: "inner", strokeStyle: s.style || "solid" }];
}

function place(shape, board, n) {
  board.appendChild(shape);
  let dx = 0;
  if (n.type === "text" && n.grow === "auto-width" && !n.rotation) {
    dx = (n.w - shape.width) * ({ center: 0.5, right: 1 }[n.align] || 0);
  }
  shape.x = board.x + n.x + dx; shape.y = board.y + n.y;
  if (n.opacity != null) shape.opacity = n.opacity;
  if (n.rotation) shape.rotation = n.rotation;
}

function makeRect(n) {
  const r = penpot.createRectangle();
  r.name = n.name || "rect";
  r.resize(n.w, n.h);
  r.fills = n.fill ? fillOf(n.fill, n.fillOpacity) : [];
  r.strokes = n.stroke ? strokeOf(n.stroke) : [];
  if (n.radius) r.borderRadius = n.radius;
  return r;
}

const GROW = { "auto-width": "auto-width", "auto-height": "auto-height", fixed: "auto-height" };

function styleRange(font, rg, run) {
  const v = pickVariant(findFont(run.fontFamily), run.fontWeight, run.fontStyle);
  const f = findFont(run.fontFamily);
  f.applyToRange(rg, v);
  rg.fontSize = String(run.fontSize);
  rg.lineHeight = String(run.lineHeight);
  rg.letterSpacing = String(run.letterSpacing || 0);
  rg.fills = fillOf(run.color, 1);
}

// One Text per block: full characters first, then per-run styles via ranges.
function makeText(n) {
  const runs = n.runs || [];
  const chars = runs.map(r => r.text).join("");
  const t = penpot.createText(chars);
  if (!t) throw new Error("createText returned null");
  t.name = chars.replace(/\n/g, " ").slice(0, 40);
  const first = runs[0];
  const font = findFont(first.fontFamily);
  font.applyToText(t, pickVariant(font, first.fontWeight, first.fontStyle));
  t.fontSize = String(first.fontSize);
  t.lineHeight = String(first.lineHeight);
  t.letterSpacing = String(first.letterSpacing || 0);
  t.fills = fillOf(first.color, 1);
  t.align = n.align || "left";
  t.verticalAlign = n.verticalAlign || "top";
  if (runs.length > 1) {
    let pos = 0;
    for (const r of runs) {
      if (r.text.length) styleRange(font, t.getRange(pos, pos + r.text.length), r);
      pos += r.text.length;
    }
  }
  t.resize(n.w, n.h);
  t.growType = GROW[n.grow] || "auto-height";
  return t;
}

function makeImage(n, imgs) {
  const data = imgs[n.file];
  if (!data) throw new Error("image not uploaded: " + n.file);
  const r = penpot.createRectangle();
  r.name = n.file.split("/").pop();
  r.resize(n.w, n.h);
  r.strokes = [];
  r.fills = [{ fillOpacity: 1, fillImage: data }];
  return r;
}

function makeSvg(n) {
  const g = penpot.createShapeFromSvg(n.svg);
  if (!g) throw new Error("createShapeFromSvg returned null");
  g.name = "svg";
  g.resize(n.w, n.h);
  return g;
}

function appendB64(file, part, reset) {
  storage.b64 = storage.b64 || {};
  storage.b64[file] = (reset ? "" : storage.b64[file] || "") + part;
  return storage.b64[file].length;
}

async function uploadImage(file, mime) {
  storage.imgs = storage.imgs || {};
  const bin = atob(storage.b64[file]), bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  storage.imgs[file] = await penpot.uploadMediaData(file, bytes, mime);
  delete storage.b64[file];
  return file;
}

// Builds (or continues) one artboard. `create` clears old boards first.
async function buildBatch(job) {
  const page = await ensurePage(job.page, job.reuseFirst);
  let removed = 0;
  if (job.create) removed = clearArtboard(page, job.id);
  let board = tagged(page, "artboardId", job.id).find(s => s.type === "board");
  if (job.create) {
    board = penpot.createBoard();
    board.name = job.label;
    board.resize(job.w, job.h);
    board.x = job.x; board.y = job.y;
    board.fills = fillOf(job.bg, 1);
    board.clipContent = true;
    board.setPluginData(TAG, "1"); board.setPluginData("artboardId", job.id);
    if (job.sectionLabel) {
      const old = tagged(page, "artboardId", "section:" + job.sectionLabel.text);
      old.forEach(s => s.remove());
      const t = makeText({ runs: [{ text: job.sectionLabel.text, fontFamily: "Archivo", fontWeight: "600",
        fontStyle: "normal", fontSize: 13, lineHeight: 1.2, letterSpacing: 0, color: "#1E2230" }],
        align: "left", grow: "auto-width", w: Math.max(job.w, 400), h: 18 });
      t.x = job.x; t.y = job.y - 28;
      t.setPluginData(TAG, "1"); t.setPluginData("artboardId", "section:" + job.sectionLabel.text);
    }
  }
  if (!board) throw new Error("board not found for " + job.id);
  const makers = { rect: makeRect, text: makeText, image: n => makeImage(n, storage.imgs || {}), svg: makeSvg };
  const errors = [];
  let ok = 0;
  for (const n of job.nodes) {
    try { place(makers[n.type](n), board, n); ok++; }
    catch (e) { errors.push(n.type + ": " + String(e.message || e).slice(0, 120)); }
  }
  return { board: board.name, removed, ok, errors: errors.slice(0, 5), errorCount: errors.length };
}

const normPath = (p) => (p || "").split("/").map(x => x.trim()).filter(Boolean).join(" / ");

function ensureLibrary(spec) {
  const lib = penpot.library.local, made = { colors: 0, typos: 0, deduped: 0 };
  const wanted = new Set(spec.colors.map(c => normPath(c.path) + "|" + c.name)), seenKeys = new Set();
  for (const x of lib.colors.slice()) {   // drop duplicates of items this script manages
    const key = normPath(x.path) + "|" + x.name;
    if (wanted.has(key) && seenKeys.has(key)) { x.remove(); made.deduped++; }
    seenKeys.add(key);
  }
  for (const c of spec.colors) {
    let item = lib.colors.find(x => x.name === c.name && normPath(x.path) === normPath(c.path));
    if (!item) { item = lib.createColor(); made.colors++; }
    item.name = c.name; item.path = c.path; item.color = c.color; item.opacity = c.opacity ?? 1;
  }
  for (const t of spec.typos) {
    let item = lib.typographies.find(x => x.name === t.name);
    if (!item) { item = lib.createTypography(); made.typos++; }
    const font = findFont(t.family);
    item.name = t.name;
    item.setFont(font, pickVariant(font, t.weight, "normal"));
    item.fontSize = String(t.size); item.lineHeight = String(t.lineHeight);
    item.letterSpacing = String(t.letterSpacing || 0);
    if (t.upper) item.textTransform = "uppercase";
  }
  return { created: made, total: { colors: lib.colors.length, typos: lib.typographies.length } };
}
