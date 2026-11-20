// Rasterizes SVG piece sets to cropped PNGs for composeResources/drawable (#236).
// Usage: node rasterize.mjs <svgRoot> <outDir>   (needs: npm i @resvg/resvg-js)
import { Resvg } from '@resvg/resvg-js';
import fs from 'fs';
import path from 'path';

const [root, out] = process.argv.slice(2);
const SETS = { // artSet -> [source dir, tint for black parts or null]
  spatial: ['spatial'], papercut: ['papercut'], totoy: ['totoy'], firi: ['firi'], celtic: ['celtic'],
  rhosgfx: ['rhosgfx'], fantasy: ['fantasy'], kiwen: ['kiwen-suwi'], formas: ['shapes'],
  // Tinteiro = cburnett recolored for black pieces: near-black ink fill + pale outline. Tinting fill AND outline with the
  // board's own blue (#2B3F73) made black pieces vanish on the dark square and collapsed the knight to one stroke (#530).
  tinteiro: ['cburnett', { white: '#2B3F73', fill: '#0E1730', stroke: '#DCE6FF' }],
};
fs.mkdirSync(out, { recursive: true });
for (const [id, [dir, tint]] of Object.entries(SETS)) {
  for (const color of ['w', 'b']) for (const kind of 'KQRBNP') {
    let svg = fs.readFileSync(path.join(root, dir, `${color}${kind}.svg`), 'utf8');
    if (tint && color === 'w') svg = svg.replace(/#000000|#000(?![0-9a-fA-F])/g, tint.white);
    if (tint && color === 'b') {
      svg = svg.replace(/stroke="(#000000|#000)"/g, `stroke="${tint.stroke}"`)
        .replace(/fill="(#000000|#000)"/g, `fill="${tint.fill}"`);
    }
    const r = new Resvg(svg, { fitTo: { mode: 'height', value: 384 } });
    const box = r.innerBBox() ?? r.getBBox();
    if (box) r.cropByBBox(box);
    fs.writeFileSync(path.join(out, `pieces_${id}_${color}${kind.toLowerCase()}.png`), r.render().asPng());
  }
}
