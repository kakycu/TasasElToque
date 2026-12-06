/* Genera los PNG de banderas/monedas y los iconos de la app a partir de los
 * SVG originales del modal de tasas de la web (index.php).
 *
 * Uso:
 *   set NODE_PATH=%TEMP%\resvg-tools\node_modules
 *   node tools/gen-icons.js
 */
const fs = require('fs');
const path = require('path');
const { Resvg } = require('@resvg/resvg-js');

const project = path.resolve(__dirname, '..');
const resDir = path.join(project, 'app', 'src', 'main', 'res');
const indexPhp = 'C:/Users/kakyc/Desktop/TRANSNUBET/root/index.php';
const bebas = path.join(resDir, 'font', 'bebas_neue.ttf');

const src = fs.readFileSync(indexPhp, 'utf8');
const blockMatch = src.match(/var ICONS = \{([\s\S]*?)\n    \};/);
if (!blockMatch) {
  throw new Error('No se encontró el bloque ICONS en index.php');
}
const icons = {};
const re = /^\s*([A-Z0-9_]+):\s*'([^']*<svg[\s\S]*?<\/svg>)',?\s*$/gm;
let m;
while ((m = re.exec(blockMatch[1])) !== null) {
  icons[m[1]] = m[2];
}
console.log('Iconos encontrados:', Object.keys(icons).join(', '));

function render(svg, width, outPath, fontFiles = []) {
  if (!svg.includes('xmlns=')) {
    svg = svg.replace('<svg ', '<svg xmlns="http://www.w3.org/2000/svg" ');
  }
  const resvg = new Resvg(svg, {
    fitTo: { mode: 'width', value: width },
    background: 'rgba(0,0,0,0)',
    font: {
      fontFiles,
      loadSystemFonts: true,
      defaultFontFamily: 'Arial',
    },
  });
  const png = resvg.render().asPng();
  fs.mkdirSync(path.dirname(outPath), { recursive: true });
  fs.writeFileSync(outPath, png);
  console.log('  ->', path.relative(project, outPath), `${width}px`);
}

const flagNames = {
  USD: 'flag_usd',
  EUR: 'flag_eur',
  MLC: 'flag_mlc',
  CAD: 'flag_cad',
  MXN: 'flag_mxn',
  ZELLE: 'flag_zelle',
  CLA: 'flag_cla',
};
const coinNames = {
  USDT_TRC20: 'coin_usdt',
  BTC: 'coin_btc',
  BNB: 'coin_bnb',
  TRX: 'coin_trx',
};

for (const [code, name] of Object.entries(flagNames)) {
  if (!icons[code]) throw new Error('Falta el SVG de ' + code);
  render(icons[code], 144, path.join(resDir, 'drawable-nodpi', name + '.png'));
}
for (const [code, name] of Object.entries(coinNames)) {
  if (!icons[code]) throw new Error('Falta el SVG de ' + code);
  render(icons[code], 120, path.join(resDir, 'drawable-nodpi', name + '.png'));
}

// --- Icono de la app -------------------------------------------------------
// Fondo oscuro con degradado, círculo cian y una "T" de Bebas Neue.
function iconSvg({ round = false, transparent = false } = {}) {
  const bg = transparent
    ? ''
    : round
      ? `<circle cx="216" cy="216" r="216" fill="url(#bg)"/>`
      : `<rect x="0" y="0" width="432" height="432" rx="96" fill="url(#bg)"/>`;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="432" height="432" viewBox="0 0 432 432">
  <defs>
    <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0" stop-color="#0D1A2E"/>
      <stop offset="1" stop-color="#050A12"/>
    </linearGradient>
    <linearGradient id="cyan" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0" stop-color="#45E6FF"/>
      <stop offset="1" stop-color="#00A9D6"/>
    </linearGradient>
  </defs>
  ${bg}
  <circle cx="216" cy="216" r="132" fill="url(#cyan)"/>
  <path d="M132 300 L196 236 L238 266 L300 190" fill="none" stroke="#062033" stroke-width="18" stroke-linecap="round" stroke-linejoin="round"/>
  <path d="M270 190 L300 190 L300 220" fill="none" stroke="#062033" stroke-width="18" stroke-linecap="round" stroke-linejoin="round"/>
  <text x="216" y="318" text-anchor="middle" font-family="Bebas Neue" font-size="250" fill="#062033" letter-spacing="2">T</text>
</svg>`;
}

const adaptiveForeground = iconSvg({ transparent: true });
render(adaptiveForeground, 432, path.join(resDir, 'drawable-nodpi', 'ic_launcher_foreground.png'), [bebas]);

const legacySizes = { mdpi: 48, hdpi: 72, xhdpi: 96, xxhdpi: 144, xxxhdpi: 192 };
for (const [density, size] of Object.entries(legacySizes)) {
  const dir = path.join(resDir, 'mipmap-' + density);
  render(iconSvg({}), size, path.join(dir, 'ic_launcher.png'), [bebas]);
  render(iconSvg({ round: true }), size, path.join(dir, 'ic_launcher_round.png'), [bebas]);
}

console.log('Listo.');
