// Rasterizes assets/icon/icon.svg to a 1024 master PNG and all app icon sizes.
// Uses `sharp` (install with `npm i sharp` or run in CI). Desktop .ico/.icns are
// produced by `cargo tauri icon` from the 1024 PNG; this script covers the PNGs
// and the Android mipmap/notification set.
import sharp from "sharp";
import { mkdir, readFile, writeFile } from "node:fs/promises";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const root = resolve(here, "..", "..");
const svg = await readFile(resolve(here, "icon.svg"));
const svgMono = await readFile(resolve(here, "icon-mono.svg"));

async function png(buf, size, out) {
  await mkdir(dirname(out), { recursive: true });
  await sharp(buf, { density: 384 }).resize(size, size).png().toFile(out);
  console.log("wrote", out);
}

// Master + Tauri source PNG.
await png(svg, 1024, resolve(here, "icon-1024.png"));
await png(svg, 512, resolve(root, "desktop/src-tauri/icons/icon-source.png"));
for (const s of [32, 128]) await png(svg, s, resolve(root, `desktop/src-tauri/icons/${s}x${s}.png`));
await png(svg, 256, resolve(root, "desktop/src-tauri/icons/128x128@2x.png"));
await png(svg, 64, resolve(root, "desktop/src-tauri/icons/icon.png"));

// Android store icon.
await png(svg, 512, resolve(root, "assets/icon/android-store-512.png"));

// Android adaptive foreground (safe-zone padded) + notification mono.
const densities = { mdpi: 48, hdpi: 72, xhdpi: 96, xxhdpi: 144, xxxhdpi: 192 };
for (const [d, s] of Object.entries(densities)) {
  await png(svg, s, resolve(root, `android/app/src/main/res/mipmap-${d}/ic_launcher.png`));
  await png(svg, s, resolve(root, `android/app/src/main/res/mipmap-${d}/ic_launcher_round.png`));
  await png(svgMono, s, resolve(root, `android/app/src/main/res/drawable-${d}/ic_notification.png`));
}
console.log("done");
