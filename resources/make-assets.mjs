// Generates the app icon (legacy + adaptive), the in-app logo and the Android 12+ splash icon from
// resources/logo-source.webp — the owner's logo artwork (white open book, pen nib, crescent and dome in an 8-point star on deep blue).
// The English word is left out: the launcher icon shows only the emblem; the in-app logo and splash show the emblem
// with the Bangla name from the same artwork underneath.
// Run: npm run assets   (preview: node resources/make-assets.mjs --preview=<dir>)
import sharp from 'sharp';
import { mkdirSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const here = (p) => fileURLToPath(new URL(p, import.meta.url));
const SRC = here('./logo-source.webp');
const RES = here('../app/src/main/res/');

// Regions of the 1254x1254 source.
const EMBLEM = { left: 324, top: 125, width: 605, height: 605 };
const NAME = { left: 345, top: 925, width: 568, height: 115 };

const BG_SVG = (size) => Buffer.from(
  `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}"><defs><radialGradient id="g" cx="50%" cy="45%" r="70%">` +
  `<stop offset="0" stop-color="#1d5888"/><stop offset="1" stop-color="#112c52"/></radialGradient></defs>` +
  `<rect width="${size}" height="${size}" fill="url(#g)"/></svg>`);

/** A crop of the source with soft (feathered) edges so it melts into the background. */
async function piece(region, width, feather) {
  const height = Math.round((region.height / region.width) * width);
  const fx = Math.max(1, Math.round(width * feather)), fy = Math.max(1, Math.round(height * feather));
  const mask = Buffer.from(
    `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}"><defs>` +
    `<filter id="b"><feGaussianBlur stdDeviation="${Math.max(fx, fy) / 2.2}"/></filter></defs>` +
    `<rect x="${fx}" y="${fy}" width="${width - 2 * fx}" height="${height - 2 * fy}" rx="${fx}" fill="#fff" filter="url(#b)"/></svg>`);
  return sharp(SRC).extract(region).resize(width, height).ensureAlpha()
    .composite([{ input: await sharp(mask).png().toBuffer(), blend: 'dest-in' }]).png().toBuffer();
}

/** Emblem alone, [fill] of a [size] canvas (transparent canvas when [transparent]). */
async function iconImage(size, fill, transparent = false) {
  const emblem = await piece(EMBLEM, Math.round(size * fill), 0.08);
  const base = transparent
    ? sharp({ create: { width: size, height: size, channels: 4, background: { r: 0, g: 0, b: 0, alpha: 0 } } })
    : sharp(BG_SVG(size));
  return sharp(await base.composite([{ input: emblem, gravity: 'center' }]).png().toBuffer());
}

/** Emblem with the Bangla name below. */
async function namedImage(size) {
  const ew = Math.round(size * 0.66);
  const nw = Math.round(size * 0.56);
  const emblem = await piece(EMBLEM, ew, 0.08);
  const name = await piece(NAME, nw, 0.05);
  const nh = Math.round((NAME.height / NAME.width) * nw);
  const top = Math.round((size - (ew + nh)) / 2);
  return sharp(await sharp(BG_SVG(size)).composite([
    { input: emblem, left: Math.round((size - ew) / 2), top },
    { input: name, left: Math.round((size - nw) / 2), top: top + ew },
  ]).png().toBuffer());
}

const mask = (size, shape) => Buffer.from(
  shape === 'circle'
    ? `<svg width="${size}" height="${size}"><circle cx="${size / 2}" cy="${size / 2}" r="${size / 2}" fill="#fff"/></svg>`
    : `<svg width="${size}" height="${size}"><rect width="${size}" height="${size}" rx="${size * 0.22}" fill="#fff"/></svg>`);
const out = (dir, name) => { mkdirSync(RES + dir, { recursive: true }); return RES + dir + '/' + name; };

const preview = process.argv.find((a) => a.startsWith('--preview='))?.slice('--preview='.length);
if (preview) {
  mkdirSync(preview, { recursive: true });
  await (await iconImage(512, 0.92)).toFile(preview + '/icon.png');
  await (await namedImage(512)).toFile(preview + '/named.png');
  console.log('preview written to', preview);
  process.exit(0);
}

const densities = { mdpi: 1, hdpi: 1.5, xhdpi: 2, xxhdpi: 3, xxxhdpi: 4 };
for (const [d, k] of Object.entries(densities)) {
  const legacy = Math.round(48 * k);
  const adaptive = Math.round(108 * k);
  for (const [file, shape] of [['ic_launcher.png', 'square'], ['ic_launcher_round.png', 'circle']]) {
    const img = await (await iconImage(legacy, shape === 'circle' ? 0.86 : 0.92)).png().toBuffer();
    await sharp(img).composite([{ input: mask(legacy, shape), blend: 'dest-in' }]).png().toFile(out(`mipmap-${d}`, file));
  }
  await sharp(BG_SVG(adaptive)).png().toFile(out(`mipmap-${d}`, 'ic_launcher_background.png'));
  // Foreground: emblem inside the 72dp safe zone of the 108dp canvas.
  await (await iconImage(adaptive, 0.66, true)).png().toFile(out(`mipmap-${d}`, 'ic_launcher_foreground.png'));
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
const logo = await (await namedImage(256)).png().toBuffer();
await sharp(logo).composite([{ input: mask(256, 'square'), blend: 'dest-in' }]).png().toFile(out('drawable-nodpi', 'app_logo.png'));

// Android 12+ splash icon: the system masks it to a circle of 2/3 of the canvas.
const splash = await (await namedImage(660)).png().toBuffer();
const splashLogo = await sharp(splash).composite([{ input: mask(660, 'circle'), blend: 'dest-in' }]).png().toBuffer();
await sharp({ create: { width: 1024, height: 1024, channels: 4, background: { r: 0, g: 0, b: 0, alpha: 0 } } })
  .composite([{ input: splashLogo, gravity: 'center' }]).png().toFile(out('drawable-nodpi', 'splash_icon.png'));
console.log('icons written to app/src/main/res');
