// Cuts the mascot illustrations out of their flat background and writes web-sized files.
// Usage: node scripts/build-art.mjs <folder with the source PNGs>
import { mkdir } from "node:fs/promises";
import path from "node:path";
import sharp from "sharp";

const src = process.argv[2];
if (!src) throw new Error("Pass the folder that holds the source PNGs");
const out = path.join(import.meta.dirname, "../public/art");
const app = path.join(import.meta.dirname, "../app");
await mkdir(out, { recursive: true });

const NEAR = 10;
const FAR = 46;

async function cutout(file) {
  const { data, info } = await sharp(path.join(src, file)).ensureAlpha().raw().toBuffer({ resolveWithObject: true });
  const { width: w, height: h } = info;
  const bg = [0, 1, 2].map((c) => (data[c] + data[(w - 1) * 4 + c]) / 2);
  const dist = (i) => Math.hypot(data[i * 4] - bg[0], data[i * 4 + 1] - bg[1], data[i * 4 + 2] - bg[2]);
  const seen = new Uint8Array(w * h);
  const stack = [];
  const push = (i) => {
    if (!seen[i] && dist(i) < FAR) {
      seen[i] = 1;
      stack.push(i);
    }
  };
  for (let x = 0; x < w; x++) { push(x); push((h - 1) * w + x); }
  for (let y = 0; y < h; y++) { push(y * w); push(y * w + w - 1); }
  // Pockets the border can't reach, such as the gap between an arm and the trophy.
  for (let i = 0; i < w * h; i++) if (dist(i) < 7) push(i);
  while (stack.length) {
    const i = stack.pop();
    const x = i % w;
    if (x > 0) push(i - 1);
    if (x < w - 1) push(i + 1);
    if (i >= w) push(i - w);
    if (i < w * (h - 1)) push(i + w);
  }
  for (let i = 0; i < w * h; i++) {
    if (!seen[i]) continue;
    const a = Math.max(0, Math.min(1, (dist(i) - NEAR) / (FAR - NEAR)));
    data[i * 4 + 3] = Math.round(a * 255);
    // Take the background colour back out of soft edges and glows.
    if (a > 0) for (let c = 0; c < 3; c++) data[i * 4 + c] = Math.max(0, Math.min(255, (data[i * 4 + c] - (1 - a) * bg[c]) / a));
  }
  return sharp(data, { raw: { width: w, height: h, channels: 4 } }).png().toBuffer();
}

for (const [file, name, size] of [
  ["hero-fox.png", "fox-climb", 1024],
  ["fox-celebrate.png", "fox-celebrate", 720],
  ["fox-rest.png", "fox-rest", 720],
]) {
  await sharp(await cutout(file)).trim().resize({ width: size, withoutEnlargement: true }).webp({ quality: 86 }).toFile(path.join(out, `${name}.webp`));
}
await sharp(path.join(src, "fox-study.png")).resize(900).webp({ quality: 84 }).toFile(path.join(out, "fox-study.webp"));

const tile = (s) => Buffer.from(
  `<svg width="${s}" height="${s}"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#7c5cff"/><stop offset=".6" stop-color="#ff4d9d"/><stop offset="1" stop-color="#ffd43b"/></linearGradient></defs><rect width="${s}" height="${s}" rx="${s * 0.24}" fill="url(#g)"/></svg>`,
);
const hero = await cutout("hero-fox.png");
const k = (await sharp(hero).metadata()).width / 1024;
const head = await sharp(hero).extract({ left: Math.round(352 * k), top: Math.round(172 * k), width: Math.round(180 * k), height: Math.round(158 * k) }).resize({ width: 240 }).png().toBuffer();
const mark = await sharp(tile(256)).composite([{ input: head, left: 8, top: 45 }]).png().toBuffer();
await sharp(mark).webp({ quality: 90 }).toFile(path.join(out, "mark.webp"));
await sharp(mark).resize(96).png().toFile(path.join(app, "icon.png"));
await sharp(mark).flatten({ background: "#7c5cff" }).resize(180).png().toFile(path.join(app, "apple-icon.png"));

const social = Buffer.from(
  `<svg width="1200" height="630"><defs><linearGradient id="t"><stop stop-color="#a08bff"/><stop offset="1" stop-color="#ff4d9d"/></linearGradient><radialGradient id="r" cx=".8" cy=".3" r=".8"><stop stop-color="#4a2a8c"/><stop offset="1" stop-color="#0f0b2e"/></radialGradient></defs><rect width="1200" height="630" fill="url(#r)"/><g font-family="Helvetica, Arial, sans-serif" font-weight="800"><text x="70" y="235" font-size="74" fill="#fff">Know exactly</text><text x="70" y="320" font-size="74" fill="#fff">what to study</text><text x="70" y="405" font-size="74" fill="url(#t)">tonight.</text><text x="70" y="490" font-size="28" font-weight="500" fill="#c9c4e8">SwitchOS · your personal job-switch plan</text></g></svg>`,
);
const climb = await sharp(await cutout("hero-fox.png")).trim().resize({ height: 540 }).png().toBuffer();
await sharp(social).composite([{ input: climb, left: 640, top: 45 }]).png({ palette: true }).toFile(path.join(app, "opengraph-image.png"));
