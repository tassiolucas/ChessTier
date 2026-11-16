// Rasterizes SVG piece sets to cropped PNGs for composeResources/drawable (#236).
// Usage: node rasterize.mjs <svgRoot> <outDir>   (needs: npm i @resvg/resvg-js)
import { Resvg } from '@resvg/resvg-js';
import fs from 'fs';
import path from 'path';

const [root, out] = process.argv.slice(2);
const SETS = { // artSet -> [source dir, tint for black parts or null]
  spatial: ['spatial'], papercut: ['papercut'], totoy: ['totoy'], firi: ['firi'], celtic: ['celtic'],
  rhosgfx: ['rhosgfx'], fantasy: ['fantasy'], kiwen: ['kiwen-suwi'], formas: ['shapes'],
  tinteiro: ['cburnett', '#2B3F73'], // Tinteiro = cburnett with ink-blue tint
};
fs.mkdirSync(out, { recursive: true });
for (const [id, [dir, tint]] of Object.entries(SETS)) {
  for (const color of ['w', 'b']) for (const kind of 'KQRBNP') {
    let svg = fs.readFileSync(path.join(root, dir, `${color}${kind}.svg`), 'utf8');
    if (tint) svg = svg.replace(/#000000|#000(?![0-9a-fA-F])/g, tint);
    const r = new Resvg(svg, { fitTo: { mode: 'height', value: 384 } });
    const box = r.innerBBox() ?? r.getBBox();
    if (box) r.cropByBBox(box);
    fs.writeFileSync(path.join(out, `pieces_${id}_${color}${kind.toLowerCase()}.png`), r.render().asPng());
  }
}
