import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { CUSTOM_NOISE_SPECTRUM, CRICKET_MIXES, RAIN_TYPES, cricketSpeedLabel } from '../renderer/audio-engine.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const desktopDir = path.resolve(__dirname, '..');
const audioDir = path.join(desktopDir, 'renderer', 'audio');
const fontDir = path.join(desktopDir, 'renderer', 'fonts');

// 1. Verify all expected CC0 audio files are present
const requiredAudio = [
  'sample_airplane_cabin.ogg', 'sample_plane_chime_1.ogg', 'sample_plane_chime_2.ogg',
  'sample_brook.ogg', 'sample_bird_1.ogg', 'sample_bird_2.ogg', 'sample_bird_3.ogg', 'sample_bird_4.ogg', 'sample_bird_5.ogg',
  'sample_boat_ride.ogg', 'sample_campfire.ogg', 'sample_car_ride.ogg', 'sample_train_ride.ogg',
  'sample_ocean_waves.ogg', 'sample_soft_rain.ogg', 'sample_tin_roof_rain.ogg', 'sample_forest_rain.ogg',
  'sample_storm_wind.ogg', 'sample_thunder_1.ogg', 'sample_thunder_2.ogg', 'sample_thunder_3.ogg', 'sample_thunder_4.ogg',
  ...Array.from({ length: 12 }, (_, i) => `sample_cricket_chirp_${String(i + 1).padStart(2, '0')}.ogg`)
];

for (const file of requiredAudio) {
  const full = path.join(audioDir, file);
  assert.ok(fs.existsSync(full), `Missing audio asset: ${file}`);
  assert.ok(fs.statSync(full).size > 1024, `Audio asset too small: ${file}`);
}

// 2. Verify bundled Outfit fonts and icon exist
for (const font of ['outfit_light.ttf', 'outfit_regular.ttf', 'outfit_medium.ttf']) {
  assert.ok(fs.existsSync(path.join(fontDir, font)), `Missing font: ${font}`);
}
assert.ok(fs.existsSync(path.join(desktopDir, 'build', 'icon.png')), 'Missing build/icon.png');

// 3. Verify spectrum math and presets
assert.equal(CUSTOM_NOISE_SPECTRUM.slopeDbPerOctave(0), -6);
assert.equal(CUSTOM_NOISE_SPECTRUM.slopeDbPerOctave(0.5), 0);
assert.equal(CUSTOM_NOISE_SPECTRUM.slopeDbPerOctave(1), 6);
assert.match(CUSTOM_NOISE_SPECTRUM.describe(0.38, 0.50), /Green/);
assert.match(CUSTOM_NOISE_SPECTRUM.colorHex(0.25, 0.94), /^#[0-9a-f]{6}$/i);

// 4. Verify cricket mixes & rain types
assert.deepEqual(CRICKET_MIXES.map((m) => m.voiceCount), [1, 4, 16, 32]);
assert.equal(RAIN_TYPES.length, 3);
for (const rt of RAIN_TYPES) {
  assert.ok(fs.existsSync(path.join(audioDir, rt.file)), `Missing rain sample: ${rt.file}`);
}
assert.equal(cricketSpeedLabel(0.1), 'Slow Night');
assert.equal(cricketSpeedLabel(0.5), 'Natural');
assert.equal(cricketSpeedLabel(0.95), 'Warm Summer');

console.log(`Desktop verification passed (${requiredAudio.length} CC0 samples, fonts, DSP & presets verified).`);
