import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { CUSTOM_NOISE_SPECTRUM, CRICKET_MIXES, RAIN_TYPES, cricketSpeedLabel } from '../renderer/audio-engine.js';
import {
  MAX_CUSTOM_SCENES,
  saveCustomScene,
  deleteCustomScene,
  applyCustomSceneToState,
  sanitizeCustomScenes
} from '../renderer/custom-scenes.js';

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

// 5. Verify Custom Scene management (up to 50 scenes, audio-level preservation, overwrite & delete)
assert.equal(MAX_CUSTOM_SCENES, 50);
let scenes = [];
const sampleState = {
  masterVolume: 0.64,
  previousNonZeroVolume: 0.64,
  activeMix: { rainmaker: 0.85, campfire: 0.45 },
  customNoiseX: 0.2,
  customNoiseY: 0.9,
  cricketMix: 'chorus',
  cricketSpeed: 0.72,
  airplaneChimesEnabled: true,
  brookConfig: { brookEnabled: true, brookIntensity: 0.6, birdsEnabled: false, birdsIntensity: 0.3 },
  rainmakerConfig: {
    rainType: 'tin_roof',
    rainEnabled: true,
    rainIntensity: 0.7,
    windEnabled: true,
    windIntensity: 0.4,
    thunderEnabled: true,
    thunderIntensity: 0.55
  }
};

for (let i = 1; i <= 50; i++) {
  const res = saveCustomScene(scenes, `Scene ${i}`, { ...sampleState, masterVolume: Math.max(0.1, i / 50) }, i);
  assert.equal(res.status, 'saved');
  scenes = res.scenes;
}
assert.equal(scenes.length, 50);
assert.equal(saveCustomScene(scenes, 'Scene 51', sampleState).status, 'limit_reached');

const overwriteRes = saveCustomScene(scenes, 'scene 5', { ...sampleState, masterVolume: 0.91 }, 999);
assert.equal(overwriteRes.status, 'saved');
assert.equal(overwriteRes.overwritten, true);
assert.equal(overwriteRes.scenes.length, 50);

const sanitized = sanitizeCustomScenes(overwriteRes.scenes);
assert.equal(sanitized.length, 50);
const restored = applyCustomSceneToState(sanitized[0], { activeMix: {}, masterVolume: 0.5, previousNonZeroVolume: 0.5 });
assert.deepEqual(restored.activeMix, sampleState.activeMix);
assert.equal(restored.masterVolume, 0.91);
assert.equal(restored.rainmakerConfig.rainType, 'tin_roof');

const afterDelete = deleteCustomScene(sanitized, sanitized[0].id);
assert.equal(afterDelete.length, 49);

console.log(`Desktop verification passed (${requiredAudio.length} CC0 samples, fonts, DSP, presets & Custom Scenes verified).`);
