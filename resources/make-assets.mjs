// Generates the app icon (legacy + adaptive), and the Android 12+ splash icon from
// resources/logo.svg (copied from the website: D:\Asif\muhasabah\public\images\logo.svg).
// Run: npm run assets
import sharp from 'sharp';
import { readFileSync, mkdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const here = (p) => fileURLToPath(new URL(p, import.meta.url));
const svg = readFileSync(here('./logo.svg'), 'utf8');
const RES = here('../app/src/main/res/');

const bgOnly = svg.replace(/<g fill="#f4f1ea"[\s\S]*<\/svg>/, '</svg>');
const fgOnly = svg.replace('<rect width="512" height="512" fill="url(#bg)"/>', '');
const render = (s, size) => sharp(Buffer.from(s), { density: (72 * size) / 512 }).resize(size, size);
const mask = (size, shape) => Buffer.from(
  shape === 'circle'
    ? `<svg width="${size}" height="${size}"><circle cx="${size / 2}" cy="${size / 2}" r="${size / 2}" fill="#fff"/></svg>`
    : `<svg width="${size}" height="${size}"><rect width="${size}" height="${size}" rx="${size * 0.22}" fill="#fff"/></svg>`);
const out = (dir, name) => { mkdirSync(RES + dir, { recursive: true }); return RES + dir + '/' + name; };

const densities = { mdpi: 1, hdpi: 1.5, xhdpi: 2, xxhdpi: 3, xxxhdpi: 4 };
for (const [d, k] of Object.entries(densities)) {
  const legacy = Math.round(48 * k);
  const adaptive = Math.round(108 * k);
  for (const [file, shape] of [['ic_launcher.png', 'square'], ['ic_launcher_round.png', 'circle']]) {
    await render(svg, legacy).composite([{ input: mask(legacy, shape), blend: 'dest-in' }]).png().toFile(out(`mipmap-${d}`, file));
  }
  await render(bgOnly, adaptive).png().toFile(out(`mipmap-${d}`, 'ic_launcher_background.png'));
  // Foreground: logo content at 78% of the 108dp canvas, inside the 72dp safe zone.
  const inner = Math.round(adaptive * 0.78);
  const fg = await render(fgOnly, inner).png().toBuffer();
  await sharp({ create: { width: adaptive, height: adaptive, channels: 4, background: { r: 0, g: 0, b: 0, alpha: 0 } } })
    .composite([{ input: fg, gravity: 'center' }]).png().toFile(out(`mipmap-${d}`, 'ic_launcher_foreground.png'));
}
const adaptiveXml = `<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@mipmap/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
`;
writeFileSync(out('mipmap-anydpi-v26', 'ic_launcher.xml'), adaptiveXml);
writeFileSync(out('mipmap-anydpi-v26', 'ic_launcher_round.xml'), adaptiveXml);

// In-app logo (home screen header).
await render(svg, 192).composite([{ input: mask(192, 'square'), blend: 'dest-in' }]).png().toFile(out('drawable-nodpi', 'app_logo.png'));

// Android 12+ splash icon: the system masks it to a circle of 2/3 of the canvas.
const splashLogo = await render(svg, 660).composite([{ input: mask(660, 'circle'), blend: 'dest-in' }]).png().toBuffer();
await sharp({ create: { width: 1024, height: 1024, channels: 4, background: { r: 0, g: 0, b: 0, alpha: 0 } } })
  .composite([{ input: splashLogo, gravity: 'center' }]).png().toFile(out('drawable-nodpi', 'splash_icon.png'));
console.log('icons written to app/src/main/res');
