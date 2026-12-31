import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const desktopDir = path.resolve(__dirname, '..');
const repoRoot = path.resolve(desktopDir, '..');

function copyDirFiles(srcDir, dstDir, filterFn) {
  fs.mkdirSync(dstDir, { recursive: true });
  const files = fs.readdirSync(srcDir).filter(filterFn);
  for (const file of files) {
    fs.copyFileSync(path.join(srcDir, file), path.join(dstDir, file));
  }
  return files.length;
}

const rawSrc = path.join(repoRoot, 'app', 'src', 'main', 'res', 'raw');
const audioDst = path.join(desktopDir, 'renderer', 'audio');
const audioCount = copyDirFiles(rawSrc, audioDst, (f) => f.endsWith('.ogg'));

const fontSrc = path.join(repoRoot, 'app', 'src', 'main', 'res', 'font');
const fontDst = path.join(desktopDir, 'renderer', 'fonts');
const fontCount = copyDirFiles(fontSrc, fontDst, (f) => f.endsWith('.ttf'));

const iconSrc = path.join(repoRoot, 'store-assets', 'play-icon-512.png');
const buildDir = path.join(desktopDir, 'build');
fs.mkdirSync(buildDir, { recursive: true });
fs.copyFileSync(iconSrc, path.join(buildDir, 'icon.png'));

console.log(`Synced ${audioCount} CC0 audio samples, ${fontCount} Outfit fonts, and app icon into desktop/.`);
