// AmbientFlow Desktop Audio Engine (Web Audio API 48 kHz Stereo + CC0 OGG Loops + Sample-Accurate Schedulers)

export const CUSTOM_NOISE_SPECTRUM = {
  presets: [
    { name: 'Brown', x: 0.00, y: 0.94, color: '#D97706' },
    { name: 'Pink', x: 0.25, y: 0.94, color: '#F472B6' },
    { name: 'Green', x: 0.38, y: 0.50, color: '#4ADE80' },
    { name: 'White', x: 0.50, y: 0.94, color: '#F1F5F9' },
    { name: 'Blue', x: 0.75, y: 0.94, color: '#3B82F6' },
    { name: 'Violet', x: 1.00, y: 0.94, color: '#A855F7' },
    { name: 'Sub', x: 0.05, y: 0.08, color: '#B45309' }
  ],
  slopeDbPerOctave(x) {
    return -6.0 + Math.max(0, Math.min(1, x)) * 12.0;
  },
  describe(x, y) {
    const cx = Math.max(0, Math.min(1, x));
    const cy = Math.max(0, Math.min(1, y));
    if (cx > 0.28 && cx < 0.48 && cy > 0.34 && cy < 0.66) return 'Green Noise • Mid Focus';
    let base;
    if (cx < 0.12) base = 'Brown Noise';
    else if (cx < 0.37) base = 'Pink Noise';
    else if (cx < 0.63) base = 'White Noise';
    else if (cx < 0.87) base = 'Blue Noise';
    else base = 'Violet Noise';

    const focus = cy < 0.28 ? 'Deep Sub' : cy < 0.62 ? 'Warm Mid' : 'Full Spectrum';
    return `${base} • ${focus}`;
  },
  colorHex(x, y) {
    const cx = Math.max(0, Math.min(1, x));
    const cy = Math.max(0, Math.min(1, y));
    const stops = [
      [0.00, [217, 119, 6]],
      [0.25, [244, 114, 182]],
      [0.50, [241, 245, 249]],
      [0.75, [59, 130, 246]],
      [1.00, [168, 85, 247]]
    ];
    let rgb = stops[0][1];
    for (let i = 0; i < stops.length - 1; i++) {
      const [p0, c0] = stops[i];
      const [p1, c1] = stops[i + 1];
      if (cx >= p0 && cx <= p1) {
        const t = (cx - p0) / (p1 - p0);
        rgb = [
          Math.round(c0[0] + (c1[0] - c0[0]) * t),
          Math.round(c0[1] + (c1[1] - c0[1]) * t),
          Math.round(c0[2] + (c1[2] - c0[2]) * t)
        ];
        break;
      }
    }
    // Blend toward emerald green near center (0.38, 0.50)
    const d = Math.hypot((cx - 0.38) / 0.22, (cy - 0.50) / 0.26);
    if (d < 1) {
      const gMix = (1 - d) * 0.85;
      rgb = [
        Math.round(rgb[0] * (1 - gMix) + 74 * gMix),
        Math.round(rgb[1] * (1 - gMix) + 222 * gMix),
        Math.round(rgb[2] * (1 - gMix) + 128 * gMix)
      ];
    }
    return '#' + rgb.map((v) => v.toString(16).padStart(2, '0')).join('');
  }
};

export const CRICKET_MIXES = [
  { id: 'solo', shortName: 'Solo', displayName: 'Solo Cricket', voiceCount: 1, description: 'Single crisp evening cricket chirp' },
  { id: 'few', shortName: 'Few', displayName: 'A Few Crickets', voiceCount: 4, description: 'Small backyard cluster of 4 staggered crickets' },
  { id: 'chorus', shortName: 'Chorus', displayName: 'Evening Chorus', voiceCount: 16, description: 'Lively meadow chorus of 16 crickets' },
  { id: 'field', shortName: 'Field', displayName: 'Full Field', voiceCount: 32, description: 'Rich summer night field of 32 crickets' }
];

export function cricketSpeedLabel(speed01) {
  if (speed01 < 0.22) return 'Slow Night';
  if (speed01 < 0.45) return 'Calm';
  if (speed01 < 0.65) return 'Natural';
  if (speed01 < 0.85) return 'Lively';
  return 'Warm Summer';
}

export const RAIN_TYPES = [
  { id: 'soft_patter', displayName: 'Soft Patter', subtitle: 'Gentle rainfall patter', accent: '#38BDF8', file: 'sample_soft_rain.ogg' },
  { id: 'tin_roof', displayName: 'Tin Roof', subtitle: 'Crisp raindrops on corrugated sheet metal', accent: '#60A5FA', file: 'sample_tin_roof_rain.ogg' },
  { id: 'forest', displayName: 'Forest', subtitle: 'Soft rain falling on woodland canopy', accent: '#34D399', file: 'sample_forest_rain.ogg' }
];

const SIMPLE_LOOP_FILES = {
  campfire: 'sample_campfire.ogg',
  ocean: 'sample_ocean_waves.ogg',
  boat: 'sample_boat_ride.ogg',
  car: 'sample_car_ride.ogg',
  train: 'sample_train_ride.ogg'
};

export class AmbientDesktopAudioEngine {
  constructor() {
    this.ctx = null;
    this.masterGain = null;
    this.compressor = null;
    this.analyser = null;
    this.rmsData = null;

    this.colorNode = null;
    this.blizzardNode = null;
    this.bufferCache = new Map();
    this.loadingPromises = new Map();

    // Active continuous loop sources: key -> { source, gainNode, file }
    this.loops = new Map();
    // Periodic event timers
    this.schedulerTimers = new Map();
    this.cricketVoiceTimeouts = [];

    this.state = null;
    this.isRunning = false;
    this.sinkId = '';
  }

  async ensureContext() {
    if (this.ctx) {
      if (this.ctx.state === 'suspended') {
        await this.ctx.resume();
      }
      return;
    }

    const AudioCtx = window.AudioContext || window.webkitAudioContext;
    this.ctx = new AudioCtx({ sampleRate: 48000, latencyHint: 'playback' });

    this.masterGain = this.ctx.createGain();
    this.masterGain.gain.value = 0.72;

    this.compressor = this.ctx.createDynamicsCompressor();
    this.compressor.threshold.value = -4;
    this.compressor.knee.value = 12;
    this.compressor.ratio.value = 4;
    this.compressor.attack.value = 0.006;
    this.compressor.release.value = 0.16;

    this.analyser = this.ctx.createAnalyser();
    this.analyser.fftSize = 256;
    this.rmsData = new Float32Array(this.analyser.fftSize);

    this.masterGain.connect(this.compressor);
    this.compressor.connect(this.analyser);
    this.analyser.connect(this.ctx.destination);

    if (this.sinkId && typeof this.ctx.setSinkId === 'function') {
      try {
        await this.ctx.setSinkId(this.sinkId);
      } catch {
        // Fallback to default output device
      }
    }

    await this.ctx.audioWorklet.addModule('./dsp-worklet.js');

    this.colorNode = new AudioWorkletNode(this.ctx, 'color-noise-processor', {
      numberOfInputs: 0,
      numberOfOutputs: 1,
      outputChannelCount: [2]
    });
    this.colorNode.connect(this.masterGain);

    this.blizzardNode = new AudioWorkletNode(this.ctx, 'blizzard-processor', {
      numberOfInputs: 0,
      numberOfOutputs: 1,
      outputChannelCount: [2]
    });
    this.blizzardNode.connect(this.masterGain);
  }

  async setOutputDevice(deviceId) {
    this.sinkId = deviceId || '';
    if (this.ctx && typeof this.ctx.setSinkId === 'function') {
      await this.ctx.setSinkId(this.sinkId);
    }
  }

  async loadBuffer(filename) {
    if (this.bufferCache.has(filename)) return this.bufferCache.get(filename);
    if (this.loadingPromises.has(filename)) return this.loadingPromises.get(filename);

    const p = (async () => {
      const resp = await fetch(`./audio/${filename}`);
      const arr = await resp.arrayBuffer();
      const buf = await this.ctx.decodeAudioData(arr);
      this.bufferCache.set(filename, buf);
      this.loadingPromises.delete(filename);
      return buf;
    })();
    this.loadingPromises.set(filename, p);
    return p;
  }

  _rampParam(param, value, timeConstant = 0.08) {
    if (!this.ctx || !param) return;
    param.setTargetAtTime(value, this.ctx.currentTime, timeConstant);
  }

  async _ensureLoop(key, filename, targetGain) {
    if (!this.ctx) return;
    const existing = this.loops.get(key);
    if (existing && existing.file === filename) {
      this._rampParam(existing.gainNode.gain, targetGain, 0.08);
      return;
    }
    if (existing) {
      this._stopLoop(key);
    }
    if (targetGain <= 0.0005) return;

    try {
      const buffer = await this.loadBuffer(filename);
      // Verify still needed after async decode
      if (!this.isRunning || !this.state) return;
      const gainNode = this.ctx.createGain();
      gainNode.gain.setValueAtTime(0.0001, this.ctx.currentTime);
      gainNode.connect(this.masterGain);

      const source = this.ctx.createBufferSource();
      source.buffer = buffer;
      source.loop = true;
      source.connect(gainNode);
      source.start();

      this.loops.set(key, { source, gainNode, file: filename });
      this._rampParam(gainNode.gain, targetGain, 0.12);
    } catch (err) {
      console.error(`Failed loading loop ${filename}:`, err);
    }
  }

  _stopLoop(key) {
    const entry = this.loops.get(key);
    if (!entry) return;
    this.loops.delete(key);
    try {
      const now = this.ctx.currentTime;
      entry.gainNode.gain.cancelScheduledValues(now);
      entry.gainNode.gain.setTargetAtTime(0.0001, now, 0.05);
      setTimeout(() => {
        try { entry.source.stop(); } catch {}
        try { entry.source.disconnect(); entry.gainNode.disconnect(); } catch {}
      }, 280);
    } catch {}
  }

  async _playOneShot(filename, gain, pan = 0) {
    if (!this.ctx || !this.isRunning || gain <= 0.001) return;
    try {
      const buffer = await this.loadBuffer(filename);
      if (!this.isRunning) return;
      const src = this.ctx.createBufferSource();
      src.buffer = buffer;

      const g = this.ctx.createGain();
      g.gain.value = gain;

      if (typeof this.ctx.createStereoPanner === 'function') {
        const panner = this.ctx.createStereoPanner();
        panner.pan.value = Math.max(-0.9, Math.min(0.9, pan));
        src.connect(panner);
        panner.connect(g);
      } else {
        src.connect(g);
      }
      g.connect(this.masterGain);
      src.start();
    } catch {}
  }

  _clearTimer(key) {
    const id = this.schedulerTimers.get(key);
    if (id != null) {
      clearTimeout(id);
      this.schedulerTimers.delete(key);
    }
  }

  _clearCrickets() {
    for (const id of this.cricketVoiceTimeouts) {
      clearTimeout(id);
    }
    this.cricketVoiceTimeouts = [];
  }

  _syncScheduledLayer(key, active, minMs, maxMs, triggerFn) {
    if (!active) {
      this._clearTimer(key);
      return;
    }
    if (this.schedulerTimers.has(key)) return;

    const scheduleNext = (initialDelay = false) => {
      const delay = initialDelay
        ? minMs * 0.45 + Math.random() * (minMs * 0.75)
        : minMs + Math.random() * (maxMs - minMs);
      const tid = setTimeout(() => {
        this.schedulerTimers.delete(key);
        if (!this.isRunning) return;
        triggerFn();
        scheduleNext(false);
      }, delay);
      this.schedulerTimers.set(key, tid);
    };
    scheduleNext(true);
  }

  _syncCrickets(active) {
    if (!active) {
      this._clearCrickets();
      this._cricketSignature = null;
      return;
    }

    const mixObj = CRICKET_MIXES.find((m) => m.id === this.state.cricketMix) || CRICKET_MIXES[1];
    const sig = `${mixObj.id}`;
    if (this._cricketSignature === sig && this.cricketVoiceTimeouts.length > 0) {
      return;
    }

    this._clearCrickets();
    this._cricketSignature = sig;

    // Preload all 12 clean zero-click CC0 cricket chirps
    for (let i = 1; i <= 12; i++) {
      const num = String(i).padStart(2, '0');
      this.loadBuffer(`sample_cricket_chirp_${num}.ogg`).catch(() => {});
    }

    const voices = mixObj.voiceCount;
    const perVoiceGainBase = voices === 1 ? 0.56 : 0.62 / Math.pow(voices, 0.44);

    for (let v = 0; v < voices; v++) {
      const pan = voices === 1 ? 0 : ((v / Math.max(1, voices - 1)) * 1.5 - 0.75) + (Math.random() - 0.5) * 0.14;
      const chirpIdx = (v % 12) + 1;
      const voiceScale = 0.82 + Math.random() * 0.36;

      const scheduleVoice = (initial) => {
        if (!this.isRunning || !this.state || !this.state.activeMix.crickets) return;
        const speed = this.state.cricketSpeed ?? 0.5;
        // Natural rhythm tempo: 0.0 -> ~1.65s interval, 0.5 -> ~0.92s, 1.0 -> ~0.48s
        const baseIntervalMs = 1650 - speed * 1170;
        // Group spread jitter (~125-250ms) so multi-voice mixes sound organic and never rattle
        const spreadMs = voices === 1 ? 45 : 125 + Math.random() * 125;
        const delayMs = initial
          ? Math.random() * baseIntervalMs
          : Math.max(360, baseIntervalMs + (Math.random() - 0.5) * 2 * spreadMs);

        const tid = setTimeout(() => {
          if (!this.isRunning || !this.state || !this.state.activeMix.crickets) return;
          const mixVol = this.state.activeMix.crickets ?? 0.8;
          const fileIdx = ((chirpIdx - 1 + Math.floor(Math.random() * 3)) % 12) + 1;
          const file = `sample_cricket_chirp_${String(fileIdx).padStart(2, '0')}.ogg`;
          this._playOneShot(file, perVoiceGainBase * voiceScale * mixVol, pan);
          scheduleVoice(false);
        }, delayMs);
        this.cricketVoiceTimeouts.push(tid);
      };

      scheduleVoice(true);
    }
  }

  async syncState(state) {
    this.state = state;
    const activeMix = state.activeMix || {};
    const hasAnySound = Object.keys(activeMix).length > 0;
    const shouldPlay = Boolean(state.isPlaying && hasAnySound);

    if (!shouldPlay) {
      this.isRunning = false;
      this._clearCrickets();
      this._cricketSignature = null;
      for (const k of Array.from(this.schedulerTimers.keys())) this._clearTimer(k);
      for (const k of Array.from(this.loops.keys())) this._stopLoop(k);
      if (this.colorNode) this._rampParam(this.colorNode.parameters.get('gain'), 0, 0.06);
      if (this.blizzardNode) this._rampParam(this.blizzardNode.parameters.get('gain'), 0, 0.06);
      return;
    }

    await this.ensureContext();
    this.isRunning = true;

    // Perceptual master volume curve for fine nighttime control
    const mv = Math.max(0, Math.min(1, state.masterVolume ?? 0.72));
    const perceptualMaster = mv <= 0.005 ? 0 : Math.pow(mv, 1.55);
    this._rampParam(this.masterGain.gain, perceptualMaster, 0.05);

    // 1. Color Noise DSP
    const colorVol = activeMix.custom_noise ?? 0;
    this._rampParam(this.colorNode.parameters.get('vectorX'), state.customNoiseX ?? 0.25, 0.03);
    this._rampParam(this.colorNode.parameters.get('vectorY'), state.customNoiseY ?? 0.85, 0.03);
    this._rampParam(this.colorNode.parameters.get('gain'), colorVol, 0.08);

    // 2. Blizzard procedural DSP
    const blizzardVol = activeMix.blizzard ?? 0;
    this._rampParam(this.blizzardNode.parameters.get('gain'), blizzardVol, 0.09);

    // 3. Simple stereo CC0 loops
    for (const [id, filename] of Object.entries(SIMPLE_LOOP_FILES)) {
      const vol = activeMix[id] ?? 0;
      if (vol > 0) {
        this._ensureLoop(id, filename, vol * 0.78);
      } else {
        this._stopLoop(id);
      }
    }

    // 4. Airplane Cabin + optional Occasional Cabin Chimes
    const planeVol = activeMix.airplane ?? 0;
    if (planeVol > 0) {
      this._ensureLoop('airplane', 'sample_airplane_cabin.ogg', planeVol * 0.72);
    } else {
      this._stopLoop('airplane');
    }
    this._syncScheduledLayer(
      'plane_chimes',
      planeVol > 0 && Boolean(state.airplaneChimesEnabled),
      18000,
      52000,
      () => {
        const v = this.state?.activeMix?.airplane ?? 0;
        const idx = Math.random() < 0.55 ? 1 : 2;
        this._playOneShot(`sample_plane_chime_${idx}.ogg`, v * 0.28, (Math.random() - 0.5) * 0.3);
      }
    );

    // 5. Babbling Brook + Occasional Soft Bird Chirps (2-40s random intervals)
    const brookVol = activeMix.babbling_brook ?? 0;
    const brookCfg = state.brookConfig || { brookEnabled: true, brookIntensity: 0.75, birdsEnabled: true, birdsIntensity: 0.55 };
    if (brookVol > 0 && brookCfg.brookEnabled) {
      this._ensureLoop('brook', 'sample_brook.ogg', brookVol * brookCfg.brookIntensity * 0.72);
    } else {
      this._stopLoop('brook');
    }
    this._syncScheduledLayer(
      'brook_birds',
      brookVol > 0 && brookCfg.birdsEnabled,
      2500,
      36000,
      () => {
        const v = this.state?.activeMix?.babbling_brook ?? 0;
        const cfg = this.state?.brookConfig;
        if (!cfg?.birdsEnabled || v <= 0) return;
        const idx = 1 + Math.floor(Math.random() * 5);
        this._playOneShot(`sample_bird_${idx}.ogg`, v * cfg.birdsIntensity * 0.42, (Math.random() - 0.5) * 1.3);
      }
    );

    // 6. Crickets sample-accurate multi-voice sequencer
    this._syncCrickets((activeMix.crickets ?? 0) > 0);

    // 7. Rainmaker (Soft Patter / Tin Roof / Forest + Wind + Occasional Rolling Thunder)
    const rmVol = activeMix.rainmaker ?? 0;
    const rm = state.rainmakerConfig || {
      rainType: 'soft_patter',
      rainEnabled: true,
      rainIntensity: 0.65,
      windEnabled: true,
      windIntensity: 0.45,
      thunderEnabled: true,
      thunderIntensity: 0.50
    };
    const rainMeta = RAIN_TYPES.find((r) => r.id === rm.rainType) || RAIN_TYPES[0];
    if (rmVol > 0 && rm.rainEnabled) {
      this._ensureLoop('rainmaker_rain', rainMeta.file, rmVol * rm.rainIntensity * 0.56);
    } else {
      this._stopLoop('rainmaker_rain');
    }
    if (rmVol > 0 && rm.windEnabled) {
      this._ensureLoop('rainmaker_wind', 'sample_storm_wind.ogg', rmVol * rm.windIntensity * 0.55);
    } else {
      this._stopLoop('rainmaker_wind');
    }
    this._syncScheduledLayer(
      'rainmaker_thunder',
      rmVol > 0 && rm.thunderEnabled,
      11000,
      38000,
      () => {
        const v = this.state?.activeMix?.rainmaker ?? 0;
        const cfg = this.state?.rainmakerConfig;
        if (!cfg?.thunderEnabled || v <= 0) return;
        const idx = 1 + Math.floor(Math.random() * 4);
        this._playOneShot(`sample_thunder_${idx}.ogg`, v * cfg.thunderIntensity * 0.68, (Math.random() - 0.5) * 0.9);
      }
    );
  }

  getRmsLevel() {
    if (!this.analyser || !this.rmsData || !this.isRunning) return 0;
    this.analyser.getFloatTimeDomainData(this.rmsData);
    let sum = 0;
    for (let i = 0; i < this.rmsData.length; i++) {
      sum += this.rmsData[i] * this.rmsData[i];
    }
    return Math.sqrt(sum / this.rmsData.length);
  }
}
