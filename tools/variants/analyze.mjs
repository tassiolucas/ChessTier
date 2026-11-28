#!/usr/bin/env node
// Cruza chess-openings (CC0, openings.tsv fixado no repo) + estatística do dump CC0 do Lichess (sample-stats.mjs)
// com as 47 fichas e os pacotes de treino. Gera a tabela de docs/specs/variantes-relatorio.md entre os marcadores
// <!-- TABELA:INICIO --> e <!-- TABELA:FIM --> (idempotente) e, com --json, um resumo para depuração.
// Uso: node tools/variants/analyze.mjs <stats.json> [--json out.json]
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
const RES = path.join(ROOT, 'composeApp/src/commonMain/composeResources/files');
const REPORT = path.join(ROOT, 'docs/specs/variantes-relatorio.md');
const statsFile = process.argv[2];
const jsonOut = process.argv.includes('--json') ? process.argv[process.argv.indexOf('--json') + 1] : null;
if (!statsFile) { console.error('uso: analyze.mjs <stats.json> [--json out.json]'); process.exit(2); }

const san = (p) => p.replace(/\{[^}]*\}/g, ' ').replace(/\d+\.(\.\.)?/g, ' ').split(/\s+/).filter(Boolean);
const pre = (a, b) => a.length <= b.length && a.every((x, i) => x === b[i]);
const tokens = (name) => name.split(/: |, /);

const tsv = fs.readFileSync(path.join(RES, 'openings/openings.tsv'), 'utf8').split('\n')
  .filter((l) => l && !l.startsWith('#')).map((l) => { const [eco, name, pgn] = l.split('\t'); return { eco, name, s: san(pgn), t: tokens(name) }; });
const fichas = JSON.parse(fs.readFileSync(path.join(RES, 'academy/openings/fichas.json'), 'utf8')).fichas;
const stats = JSON.parse(fs.readFileSync(statsFile, 'utf8'));
const BANDS = stats.bands;
const ANCHOR = JSON.parse(fs.readFileSync(path.join(ROOT, 'tools/variants/anchors.json'), 'utf8'));

// pacotes
const packs = {};
for (const f of fs.readdirSync(path.join(RES, 'training/openings')).filter((x) => x.endsWith('.json'))) {
  const p = JSON.parse(fs.readFileSync(path.join(RES, 'training/openings', f), 'utf8'));
  packs[p.id] = p;
}

const parentName = (n) => { const i = Math.max(n.lastIndexOf(', '), n.lastIndexOf(': ')); return i < 0 ? null : n.slice(0, i); };
const pct = (x) => (x * 100).toFixed(x < 0.1 ? 1 : 0) + '%';
const rows = [];
const sum = (a) => a.reduce((x, y) => x + y, 0);

for (const f of fichas) {
  const pack = packs[f.id];
  const a = ANCHOR[f.id];
  let aS, aEntry;
  aS = san(a || f.pgn); aEntry = [...tsv].filter((e) => pre(e.s, aS)).sort((x, y) => y.s.length - x.s.length)[0];
  const exact = tsv.find((e) => e.s.length === aS.length && pre(e.s, aS) && e.s.join() === aS.join());
  const base = exact || aEntry;
  const depth = base ? base.t.length : 0;
  const scope = tsv.filter((e) => pre(aS, e.s));
  // chave de variante: tokens do nome em comum com a âncora + 1 (nível 1) ou + 2 (nível 2); família diferente usa 2 tokens
  const common = (e) => { let c = 0; while (c < e.t.length && c < depth && e.t[c] === base.t[c]) c++; return c; };
  const labels = {};
  const key = (e, d) => {
    const c = base ? common(e) : 0;
    const n = Math.max(c + d, d + 1);
    const k = e.t.slice(0, n).join(' › ');
    labels[k] ??= e.t.slice(Math.min(c, depth), n).join(' › ') || e.t.join(' › ');
    return k;
  };
  const label = (k) => labels[k] ?? k;
  // transposição para outra abertura: nome cuja família (1º token) tem a linha-raiz fora do escopo
  const outside = () => false;
  const inScope = scope.filter((e) => !outside(e));
  const nameKey = {}, nameKey2 = {};
  for (const e of inScope) { nameKey[`${e.eco}|${e.name}`] ??= key(e, 1); nameKey2[`${e.eco}|${e.name}`] ??= key(e, 2); }
  const byBare = {}; for (const e of inScope) byBare[e.name] ??= `${e.eco}|${e.name}`;
  const lv1 = new Set(Object.values(nameKey)); const lv2 = new Set(Object.values(nameKey2));
  const baseKey = base ? base.t.join(' › ') : '';
  labels[baseKey] ??= '(linha-base)';
  lv1.delete(baseKey); // a linha-base não é variante
  // contagem por faixa: partidas cuja entrada mais funda do TSV (por lances) está no escopo, por variante de nível 1
  const perVar = {};
  const rootN = stats.cont[f.id].n.slice(); // partidas que passam pela âncora
  for (const e of inScope) {
    const c = stats.counts[`${e.eco}|${e.name}|${e.s.join(' ')}`];
    if (!c) continue;
    const v = (perVar[nameKey[`${e.eco}|${e.name}`]] ??= [0, 0, 0, 0]);
    c.forEach((x, i) => (v[i] += x));
  }
  // detalhe por variante (nível 1): entrada representativa = a mais curta do grupo, de preferência a de nome igual à chave
  const rep = {};
  for (const e of inScope) { const k = nameKey[`${e.eco}|${e.name}`]; const exact = e.t.join(' › ') === k; const r = rep[k]; if (!r || (exact && !r.exact) || (exact === r.exact && e.s.length < r.e.s.length)) rep[k] = { e, exact }; }
  const fmt = (m) => m.map((x, i) => (i % 2 === 0 ? `${i / 2 + 1}.${x}` : x)).join(' ');
  const bandTot = stats.cont[f.id].n;
  const variants = Object.entries(perVar).filter(([k]) => k !== baseKey).map(([k, v]) => ({ key: k, label: label(k), eco: rep[k].e.eco, pgn: fmt(rep[k].e.s), n: v, share: v.map((x, i) => (bandTot[i] ? x / bandTot[i] : 0)) }));
  // faixas-alvo: as que cruzam o intervalo Elo do pacote
  const lo = pack?.eloMin ?? 600, hi = pack?.eloMax ?? 1799;
  const ranges = [[0, 1199], [1200, 1599], [1600, 1999], [2000, 9999]];
  const tb = ranges.map((r, i) => (r[0] <= hi && r[1] >= lo ? i : -1)).filter((i) => i >= 0);
  const tgt = (v) => sum(tb.map((i) => v[i]));
  const total = tgt(rootN);
  const varSum = sum(Object.entries(perVar).filter(([k]) => k !== baseKey).map(([, v]) => tgt(v)));
  const ct = stats.cont[f.id].t;
  const atDepth = (d) => Object.entries(ct).filter(([k]) => k.split(' ').length === d).map(([k, v]) => [k, tgt(v)]).filter(([, n]) => n > 0).sort((x, y) => y[1] - x[1]);
  const topCov = (d, n) => atDepth(d).slice(0, n).reduce((x, [, c]) => x + c, 0) / (total || 1);
  const top4 = atDepth(4).slice(0, 3).map(([k, c]) => [k, c / (total || 1)]);
  const rank = Object.entries(perVar).filter(([k]) => k !== baseKey).map(([k, v]) => [k, tgt(v), v]).sort((x, y) => y[1] - x[1]);
  const cum = (th) => { let s = 0, n = 0; for (const [, c] of rank) { if (s / (total || 1) >= th) break; s += c; n++; } return n; };
  const ge = (th) => rank.filter(([, c]) => total && c / total >= th).length;
  const covAt = (th) => (total ? sum(rank.filter(([, c]) => c / total >= th).map(([, c]) => c)) / total : 0);
  // o que já existe
  const items = [...(f.variations || []).map((v) => ({ src: 'ficha', name: v.name, s: san(v.pgn) })), ...(pack?.lines || []).map((l) => ({ src: 'pacote', name: l.name, id: l.id, s: l.moves.map((m) => m.san) }))];
  const covered = new Set();
  for (const it of items) {
    const best = scope.filter((e) => pre(e.s, it.s) || pre(it.s, e.s)).sort((x, y) => y.s.length - x.s.length);
    // entrada mais funda que ainda é prefixo do item; senão a mais rasa que estende o item
    const down = scope.filter((e) => pre(e.s, it.s)).sort((x, y) => y.s.length - x.s.length)[0];
    const e = down || best[0];
    if (e) { const k = key(e, 1); if (k !== baseKey) covered.add(k); }
  }
  const missingTop = rank.filter(([k, c]) => total && c / total >= 0.02 && !covered.has(k)).map(([k, c]) => [label(k), c / total]);
  const covShare = total ? sum(rank.filter(([k]) => covered.has(k)).map(([, c]) => c)) / total : 0;
  const maxPly = scope.reduce((m, e) => Math.max(m, e.s.length), 0);
  const topPly = rank.slice(0, 8).map(([k]) => Math.max(...scope.filter((e) => key(e, 1) === k).map((e) => e.s.length)));
  rows.push({
    id: f.id, anchorMoves: aS.join(' '), name: f.name, eco: f.eco, anchor: base ? `${base.eco} ${base.name}` : '—', exact: !!exact, side: f.side,
    entries: scope.length, lv1: lv1.size, lv2: lv2.size, maxPly, medTopPly: topPly.length ? topPly.sort((x, y) => x - y)[topPly.length >> 1] : 0,
    elo: [lo, hi], tb, total, sampleBand: rootN, n80: cum(0.8), n90: cum(0.9), ge1: ge(0.01), ge2: ge(0.02), ge5: ge(0.05), cov1: covAt(0.01), cov2: covAt(0.02), cov5: covAt(0.05),
    top: rank.slice(0, 6).map(([k, c]) => [label(k), total ? c / total : 0]),
    baseShare: total ? Math.max(0, 1 - varSum / total) : 0,
    c4: topCov(4, 10), c6: topCov(6, 20), c8: topCov(8, 30), top4,
    existFicha: (f.variations || []).length, existPack: (pack?.lines || []).length, packMoves: (pack?.lines || []).reduce((n, l) => n + l.moves.length, 0),
    covered: covered.size, covShare, missingTop, typical: [...(f.variations || []), ...(pack?.lines || [])].some((x) => /Desenvolvimento típico/.test(x.name)),
    variants, coveredKeys: [...covered], existNames: items.filter((i) => i.src === 'pacote').map((i) => i.name),
  });
}

// ---- corte proposto: variantes de 1º nível por ordem de popularidade na faixa-alvo
// regra: entram as com >=2% (máx. 8); mínimo 3 (completa com as seguintes >=0,5%; se ainda faltar, com as continuações mais jogadas, "por lances")
for (const r of rows) {
  const t = (v) => r.tb.reduce((x, i) => x + v.n[i], 0);
  const ranked = r.variants.map((v) => ({ ...v, t: t(v) })).filter((v) => v.t > 0).sort((a, b) => b.t - a.t);
  const strong = ranked.filter((v) => r.total && v.t / r.total >= 0.02);
  let cut = strong.slice(0, 8);
  if (cut.length < 3) cut = [...cut, ...ranked.filter((v) => !cut.includes(v) && v.t / r.total >= 0.005)].slice(0, 3);
  r.cut = cut; r.cutByLines = Math.max(0, 3 - cut.length);
  r.cutShare = r.total ? cut.reduce((x, v) => x + v.t, 0) / r.total : 0;
  r.cutHave = cut.filter((v) => r.coveredKeys.includes(v.key)).length;
  r.cutNew = cut.length + r.cutByLines - r.cutHave;
  r.cutPlies = cut.map((v) => Math.min(24, Math.max(16, v.pgn.split(/\s+/).length + 6)));
}
const tot = (f) => rows.reduce((x, r) => x + f(r), 0);
const sumCut = { fichas: rows.length, nCut: tot((r) => r.cut.length + r.cutByLines), have: tot((r) => r.cutHave), nNew: tot((r) => r.cutNew), byLines: tot((r) => r.cutByLines),
  cov: tot((r) => r.cutShare * r.total) / tot((r) => r.total), covBase: tot((r) => Math.min(1, r.cutShare + r.baseShare) * r.total) / tot((r) => r.total) };

// ---- tabelas
const md = [];
md.push('### Tabela A — variantes nomeadas (chess-openings, CC0) e o que já existe\n');
md.push('"Entradas" = linhas do TSV que estendem a âncora; "Var. 1º nível" = nomes distintos logo abaixo da âncora; "Var. 2º nível" = idem um nível abaixo. "Hoje" = variações da ficha + linhas do pacote; "cobertas" = variantes de 1º nível que alguma delas toca (por prefixo de lances).\n');
md.push('| Ficha | ECO | Âncora no Lichess | Entradas | Var. 1º nível | Var. 2º nível | Prof. máx. (lances) | Hoje: ficha/pacote | Cobertas | Linhas do pacote hoje |');
md.push('|---|---|---|---:|---:|---:|---:|---|---:|---|');
for (const r of rows) md.push(`| ${r.id} | ${r.eco} | ${r.anchor}${r.exact ? '' : ' *'} | ${r.entries} | ${r.lv1} | ${r.lv2} | ${Math.ceil(r.maxPly / 2)} | ${r.existFicha}/${r.existPack} | ${r.covered} | ${r.existNames.join('; ') || '—'} |`);
md.push('\n(* = a âncora não tem entrada própria no TSV; usada a mais funda que a precede.)\n');
md.push(`### Tabela B — popularidade (amostra CC0 do Lichess, ${stats.games.toLocaleString('pt-BR')} partidas; faixas = média dos dois Elos)\n`);
md.push(`Partidas por faixa na amostra: ${BANDS.map((b, i) => `${b}: ${stats.totals[i].toLocaleString('pt-BR')}`).join(' · ')}. "Faixa-alvo" = faixas do Lichess que cruzam o intervalo de Elo do pacote. Percentuais = parte das partidas da abertura na faixa-alvo. "≥2% (cobre)" = nº de variantes de 1º nível com ≥2% das partidas da abertura e a parte acumulada que elas cobrem; "n80" = nº de variantes (da mais à menos jogada) para acumular 80%.\n`);
md.push('| Ficha | Elo do pacote | Partidas na faixa-alvo | Sem variante | ≥5% | ≥2% (cobre) | ≥1% (cobre) | n80 | Mais jogadas (parte) | Faltam hoje (≥2%) |');
md.push('|---|---|---:|---:|---:|---:|---:|---:|---|---|');
for (const r of rows) md.push(`| ${r.id} | ${r.elo[0]}–${r.elo[1]} | ${r.total.toLocaleString('pt-BR')} | ${pct(r.baseShare)} | ${r.ge5} | ${r.ge2} (${pct(r.cov2)}) | ${r.ge1} (${pct(r.cov1)}) | ${r.n80} | ${r.top.map(([k, s]) => `${k} ${pct(s)}`).join('; ')} | ${r.missingTop.map(([k, s]) => `${k} ${pct(s)}`).join('; ') || '—'} |`);
md.push('\n### Tabela B2 — continuações por lances (sem depender de nomes; contam só a ordem de lances)\n');
md.push('"Top-N cobre" = parte das partidas que passam pela âncora (faixa-alvo) coberta pelas N continuações mais jogadas de 4/6/8 meios-lances (partidas que terminam antes não entram na soma; por isso os números caem com a profundidade). Serve de contraprova onde o Lichess não tem nomes (Londres, Colle, Ataque Índio do Rei etc.).\n');
md.push('| Ficha | Âncora (lances) | Partidas | Top-10 em +4 | Top-20 em +6 | Top-30 em +8 | 3 continuações mais jogadas (+4 meios-lances) |');
md.push('|---|---|---:|---:|---:|---:|---|');
for (const r of rows) md.push(`| ${r.id} | ${r.anchorMoves} | ${r.total.toLocaleString('pt-BR')} | ${pct(r.c4)} | ${pct(r.c6)} | ${pct(r.c8)} | ${r.top4.map(([k, s]) => `${k} ${pct(s)}`).join('; ')} |`);
md.push('\n### Tabela C — popularidade por faixa de Elo (partidas na abertura, % do total da faixa)\n');
md.push(`| Ficha | ${BANDS.map((b) => `${b} (n)`).join(' | ')} | ${BANDS.map((b) => `${b} (%)`).join(' | ')} |`);
md.push(`|---|${BANDS.map(() => '---:').join('|')}|${BANDS.map(() => '---:').join('|')}|`);
for (const r of rows) md.push(`| ${r.id} | ${r.sampleBand.map((n) => n.toLocaleString('pt-BR')).join(' | ')} | ${r.sampleBand.map((n, i) => (n / stats.totals[i] * 100).toFixed(2) + '%').join(' | ')} |`);
md.push('\n### Tabela D — corte proposto (regra: ≥2% na faixa-alvo, máx. 8; mín. 3)\n');
md.push('"Já tem" = variantes do corte que alguma variação da ficha ou linha do pacote já toca. "A produzir" = linhas novas ou a reescrever (variantes do corte menos as já cobertas, mais as "por lances" quando a abertura tem menos de 3 variantes nomeadas).\n');
md.push('| Ficha | Nº no corte | Cobre (variantes) | + linha-base | Já tem | A produzir | "Por lances" | Variantes do corte (ECO) |');
md.push('|---|---:|---:|---:|---:|---:|---:|---|');
for (const r of rows) md.push(`| ${r.id} | ${r.cut.length + r.cutByLines} | ${pct(r.cutShare)} | ${pct(Math.min(1, r.cutShare + r.baseShare))} | ${r.cutHave} | ${r.cutNew} | ${r.cutByLines} | ${r.cut.map((v) => `${v.label} (${v.eco})`).join('; ') || '—'} |`);
md.push(`| **Total** | **${sumCut.nCut}** | ${pct(sumCut.cov)} | ${pct(sumCut.covBase)} | **${sumCut.have}** | **${sumCut.nNew}** | **${sumCut.byLines}** | |`);
md.push('\n### Apêndice — variantes de 1º nível com ≥1% das partidas na faixa-alvo (candidatas ao corte), com ECO, PGN e participação por faixa\n');
md.push('Participação = partidas da variante ÷ partidas que passam pela âncora, em cada faixa de Elo do Lichess. "Já tem" = alguma variação da ficha ou linha do pacote passa por essa variante (prefixo de lances). PGN = a entrada mais curta do chess-openings para a variante.\n');
for (const r of rows) {
  const tb = r.tb;
  const rel = r.variants.filter((v) => r.total && tb.reduce((x, i) => x + v.n[i], 0) / r.total >= 0.01).sort((a, b) => tb.reduce((x, i) => x + b.n[i], 0) - tb.reduce((x, i) => x + a.n[i], 0));
  md.push(`\n#### ${r.id} — ${r.name} (${r.anchor})\n`);
  if (!rel.length) { md.push('Sem variante nomeada com ≥1% na faixa-alvo (ver Tabela B2 para as continuações por lances).'); continue; }
  md.push('| Variante | ECO | PGN | <1200 | 1200–1599 | 1600–1999 | 2000+ | Já tem |');
  md.push('|---|---|---|---:|---:|---:|---:|:-:|');
  for (const v of rel) md.push(`| ${v.label} | ${v.eco} | ${v.pgn} | ${v.share.map((x) => pct(x)).join(' | ')} | ${r.coveredKeys.includes(v.key) ? 'sim' : 'não'} |`);
}
const table = md.join('\n');
if (process.argv.includes('--catalog')) {
  const out = process.argv[process.argv.indexOf('--catalog') + 1];
  const L = ['ficha\tvariante\teco\tpgn\tpartidas_por_faixa\tpart_<1200\tpart_1200-1599\tpart_1600-1999\tpart_2000+\tja_tem'];
  for (const r of rows) for (const v of r.variants.sort((a, b) => b.n.reduce((x, y) => x + y, 0) - a.n.reduce((x, y) => x + y, 0))) L.push([r.id, v.label, v.eco, v.pgn, v.n.join('/'), ...v.share.map((x) => (x * 100).toFixed(2)), r.coveredKeys.includes(v.key) ? 'sim' : 'não'].join('\t'));
  fs.writeFileSync(out, L.join('\n') + '\n');
}

if (jsonOut) fs.writeFileSync(jsonOut, JSON.stringify({ sumCut, rows }, null, 1));
console.error(JSON.stringify(sumCut));
if (fs.existsSync(REPORT)) {
  const s = fs.readFileSync(REPORT, 'utf8');
  const a = '<!-- TABELA:INICIO -->', b = '<!-- TABELA:FIM -->';
  const i = s.indexOf(a), j = s.indexOf(b);
  if (i >= 0 && j > i) { fs.writeFileSync(REPORT, s.slice(0, i + a.length) + '\n' + table + '\n' + s.slice(j)); console.log('tabelas atualizadas em', path.relative(ROOT, REPORT)); }
  else console.log('marcadores não encontrados no relatório');
} else console.log(table);
