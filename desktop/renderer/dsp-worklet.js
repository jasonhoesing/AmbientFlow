// Real-time stereo AudioWorklet DSP for AmbientFlow Desktop:
// 1. 2D Color Noise spectrum synthesizer (Brown -> Pink -> Green -> White -> Blue -> Violet + vertical focus)
// 2. Procedural Arctic Blizzard storm (sub-bass pressure, snow wall, dual sweeping stereo gale formants)

class ColorNoiseProcessor extends AudioWorkletProcessor {
  static get parameterDescriptors() {
    return [
      { name: 'vectorX', defaultValue: 0.25, minValue: 0, maxValue: 1, automationRate: 'k-rate' },
      { name: 'vectorY', defaultValue: 0.85, minValue: 0, maxValue: 1, automationRate: 'k-rate' },
      { name: 'gain', defaultValue: 0.0, minValue: 0, maxValue: 1.5, automationRate: 'k-rate' }
    ];
  }

  constructor() {
    super();
    this.ch = [this._createChannel(0x12345678), this._createChannel(0x87654321)];
    this.smoothX = 0.25;
    this.smoothY = 0.85;
    this.smoothGain = 0.0;
  }

  _createChannel(seed) {
    return {
      rng: seed >>> 0,
      brown: 0,
      b0: 0, b1: 0, b2: 0, b3: 0, b4: 0, b5: 0, b6: 0,
      prevWhite: 0,
      prevBlue: 0,
      lp1: 0,
      lp2: 0,
      hp1: 0,
      hpPrev: 0,
      dcX: 0,
      dcY: 0
    };
  }

  _nextWhite(c) {
    // Fast xorshift32 PRNG in [-1, 1]
    let x = c.rng;
    x ^= x << 13;
    x ^= x >>> 17;
    x ^= x << 5;
    c.rng = x >>> 0;
    return (c.rng / 2147483648.0) - 1.0;
  }

  process(_inputs, outputs, parameters) {
    const out = outputs[0];
    if (!out || out.length === 0) return true;
    const left = out[0];
    const right = out[1] || out[0];
    const targetX = parameters.vectorX[0];
    const targetY = parameters.vectorY[0];
    const targetGain = parameters.gain[0];
    const sr = sampleRate || 48000;

    if (targetGain < 0.0001 && this.smoothGain < 0.0001) {
      left.fill(0);
      if (right !== left) right.fill(0);
      return true;
    }

    for (let i = 0; i < left.length; i++) {
      this.smoothX += (targetX - this.smoothX) * 0.002;
      this.smoothY += (targetY - this.smoothY) * 0.002;
      this.smoothGain += (targetGain - this.smoothGain) * 0.004;

      const x = this.smoothX;
      const y = this.smoothY;

      // Cutoff frequency from vertical focus Y: deep sub (140 Hz) -> mid/green -> open (18 kHz)
      const lpFreq = 140 * Math.pow(130, y);
      const lpAlpha = Math.min(0.99, (2 * Math.PI * lpFreq) / (2 * Math.PI * lpFreq + sr));
      // Green mid-band bump strongest near (x=0.38, y=0.50)
      const dxGreen = (x - 0.38) / 0.25;
      const dyGreen = (y - 0.50) / 0.32;
      const greenAmt = Math.max(0, 1 - (dxGreen * dxGreen + dyGreen * dyGreen));
      const hpFreq = 26 + greenAmt * 220;
      const hpR = Math.exp((-2 * Math.PI * hpFreq) / sr);

      for (let chIdx = 0; chIdx < 2; chIdx++) {
        const c = this.ch[chIdx];
        const w = this._nextWhite(c);

        // Brown (-6 dB/oct)
        c.brown = (c.brown + 0.024 * w) * 0.992;
        const brown = Math.max(-1, Math.min(1, c.brown * 3.1));

        // Paul Kellet Pink (-3 dB/oct)
        c.b0 = 0.99886 * c.b0 + w * 0.0555179;
        c.b1 = 0.99332 * c.b1 + w * 0.0750759;
        c.b2 = 0.96900 * c.b2 + w * 0.1538520;
        c.b3 = 0.86650 * c.b3 + w * 0.3104856;
        c.b4 = 0.55000 * c.b4 + w * 0.5329522;
        c.b5 = -0.7616 * c.b5 - w * 0.0168980;
        const pink = (c.b0 + c.b1 + c.b2 + c.b3 + c.b4 + c.b5 + c.b6 + w * 0.5362) * 0.11;
        c.b6 = w * 0.115926;

        // White (0 dB/oct)
        const white = w * 0.34;

        // Blue (+3 dB/oct) & Violet (+6 dB/oct)
        const blue = (w - c.prevWhite) * 0.24;
        const violet = (blue - c.prevBlue) * 0.52;
        c.prevWhite = w;
        c.prevBlue = blue;

        // Piecewise linear morph across 5 spectrum anchors
        let raw;
        if (x < 0.25) {
          const t = x / 0.25;
          raw = brown * (1 - t) + pink * t;
        } else if (x < 0.50) {
          const t = (x - 0.25) / 0.25;
          raw = pink * (1 - t) + white * t;
        } else if (x < 0.75) {
          const t = (x - 0.50) / 0.25;
          raw = white * (1 - t) + blue * t;
        } else {
          const t = (x - 0.75) / 0.25;
          raw = blue * (1 - t) + violet * t;
        }

        // 2-pole gentle low-pass + subtle mid-band shaping
        c.lp1 += lpAlpha * (raw - c.lp1);
        c.lp2 += lpAlpha * (c.lp1 - c.lp2);
        const shaped = y > 0.92 ? raw : c.lp2;

        // High-pass / DC blocker
        const hp = hpR * (c.hp1 + shaped - c.hpPrev);
        c.hpPrev = shaped;
        c.hp1 = hp;

        // Soft warmth compensation when heavily low-passed
        const makeup = 1.0 + (1.0 - y) * 0.75;
        const sample = Math.tanh(hp * makeup * 1.15) * this.smoothGain * 0.55;
        if (chIdx === 0) left[i] = sample;
        else if (right !== left) right[i] = sample;
      }
    }
    return true;
  }
}

class BlizzardProcessor extends AudioWorkletProcessor {
  static get parameterDescriptors() {
    return [
      { name: 'gain', defaultValue: 0.0, minValue: 0, maxValue: 1.5, automationRate: 'k-rate' }
    ];
  }

  constructor() {
    super();
    this.t = 0;
    this.smoothGain = 0;
    this.rngL = 0x51a9d311;
    this.rngR = 0x9b2f7c43;
    this.subL = 0; this.subR = 0;
    this.wallL = 0; this.wallR = 0;
    // State-variable bandpass filters for dual resonant howling wind formants
    this.bp1L = { low: 0, band: 0 };
    this.bp1R = { low: 0, band: 0 };
    this.bp2L = { low: 0, band: 0 };
    this.bp2R = { low: 0, band: 0 };
  }

  _rand(which) {
    let x = which === 0 ? this.rngL : this.rngR;
    x ^= x << 13;
    x ^= x >>> 17;
    x ^= x << 5;
    if (which === 0) this.rngL = x >>> 0;
    else this.rngR = x >>> 0;
    return ((x >>> 0) / 2147483648.0) - 1.0;
  }

  _svfBand(st, input, freq, q, sr) {
    const f = Math.min(0.45, 2 * Math.sin((Math.PI * freq) / sr));
    const low = st.low + f * st.band;
    const high = input - low - q * st.band;
    const band = f * high + st.band;
    st.low = low;
    st.band = band;
    return band;
  }

  process(_inputs, outputs, parameters) {
    const out = outputs[0];
    if (!out || out.length === 0) return true;
    const left = out[0];
    const right = out[1] || out[0];
    const targetGain = parameters.gain[0];
    const sr = sampleRate || 48000;

    if (targetGain < 0.0001 && this.smoothGain < 0.0001) {
      left.fill(0);
      if (right !== left) right.fill(0);
      return true;
    }

    const dt = 1.0 / sr;
    for (let i = 0; i < left.length; i++) {
      this.smoothGain += (targetGain - this.smoothGain) * 0.003;
      this.t += dt;
      const t = this.t;

      // Non-repeating organic gust envelopes
      const gustA = 0.55 + 0.30 * Math.sin(t * 0.21) + 0.15 * Math.sin(t * 0.53 + 1.4);
      const gustB = 0.55 + 0.28 * Math.sin(t * 0.17 + 2.1) + 0.17 * Math.sin(t * 0.41 + 0.6);

      const nL = this._rand(0);
      const nR = this._rand(1);

      // Deep arctic pressure rumble
      this.subL += 0.009 * (nL - this.subL);
      this.subR += 0.009 * (nR - this.subR);

      // Broad swirling snow wall
      this.wallL += 0.095 * (nL - this.wallL);
      this.wallR += 0.095 * (nR - this.wallR);

      // Dual stereo-offset howling gale formants
      const f1L = 240 + 210 * (0.5 + 0.5 * Math.sin(t * 0.13 + 0.3 * Math.sin(t * 0.37)));
      const f1R = 255 + 210 * (0.5 + 0.5 * Math.sin(t * 0.13 + 0.9 + 0.3 * Math.sin(t * 0.35)));
      const f2L = 560 + 290 * (0.5 + 0.5 * Math.sin(t * 0.09 + 1.9));
      const f2R = 590 + 290 * (0.5 + 0.5 * Math.sin(t * 0.09 + 2.7));

      const howl1L = this._svfBand(this.bp1L, nL, f1L, 0.24, sr);
      const howl1R = this._svfBand(this.bp1R, nR, f1R, 0.24, sr);
      const howl2L = this._svfBand(this.bp2L, nL, f2L, 0.32, sr);
      const howl2R = this._svfBand(this.bp2R, nR, f2R, 0.32, sr);

      const sL = (this.subL * 1.45) + (this.wallL * 0.42 * gustA) + (howl1L * 0.26 * gustA) + (howl2L * 0.14 * gustB);
      const sR = (this.subR * 1.45) + (this.wallR * 0.42 * gustB) + (howl1R * 0.26 * gustB) + (howl2R * 0.14 * gustA);

      left[i] = Math.tanh(sL * 0.95) * this.smoothGain * 0.62;
      if (right !== left) {
        right[i] = Math.tanh(sR * 0.95) * this.smoothGain * 0.62;
      }
    }
    return true;
  }
}

registerProcessor('color-noise-processor', ColorNoiseProcessor);
registerProcessor('blizzard-processor', BlizzardProcessor);
