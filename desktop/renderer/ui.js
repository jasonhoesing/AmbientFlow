import {
  AmbientDesktopAudioEngine,
  CUSTOM_NOISE_SPECTRUM,
  CRICKET_MIXES,
  RAIN_TYPES,
  cricketSpeedLabel
} from './audio-engine.js';
import {
  MAX_CUSTOM_SCENES,
  normalizeSceneName,
  sanitizeCustomScenes,
  saveCustomScene,
  deleteCustomScene,
  applyCustomSceneToState,
  formatSceneSummary
} from './custom-scenes.js';

const NATURE_SOUNDS = [
  { id: 'babbling_brook', name: 'Babbling Brook', icon: '💧', accent: '#2DD4BF', defaultVol: 0.82 },
  { id: 'blizzard', name: 'Blizzard', icon: '❄️', accent: '#38BDF8', defaultVol: 0.80 },
  { id: 'campfire', name: 'Crackling Campfire', icon: '🔥', accent: '#FB923C', defaultVol: 0.80 },
  { id: 'crickets', name: 'Crickets', icon: '🌙', accent: '#A3E635', defaultVol: 0.78 },
  { id: 'ocean', name: 'Ocean Waves', icon: '🌊', accent: '#0EA5E9', defaultVol: 0.82 },
  { id: 'rainmaker', name: 'Rainmaker', icon: '⛈️', accent: '#60A5FA', defaultVol: 0.82 }
];

const TRAVEL_SOUNDS = [
  { id: 'airplane', name: 'Airplane Cabin', icon: '✈️', accent: '#60A5FA', defaultVol: 0.78 },
  { id: 'boat', name: 'Boat Ride', icon: '⛵', accent: '#38BDF8', defaultVol: 0.78 },
  { id: 'car', name: 'Car Ride', icon: '🚗', accent: '#94A3B8', defaultVol: 0.78 },
  { id: 'train', name: 'Train Ride', icon: '🚆', accent: '#F59E0B', defaultVol: 0.78 }
];

const ALL_SOUNDS = [
  { id: 'custom_noise', name: 'Color Noise', icon: '✦', accent: '#F472B6', defaultVol: 0.78 },
  ...NATURE_SOUNDS,
  ...TRAVEL_SOUNDS
];

const DEFAULT_STATE = {
  isPlaying: false,
  masterVolume: 0.72,
  previousNonZeroVolume: 0.72,
  activeMix: { rainmaker: 0.82 },
  customNoiseX: 0.25,
  customNoiseY: 0.85,
  colorPadExpanded: false,
  cricketMix: 'few',
  cricketSpeed: 0.50,
  airplaneChimesEnabled: false,
  brookConfig: {
    brookEnabled: true,
    brookIntensity: 0.75,
    birdsEnabled: true,
    birdsIntensity: 0.55
  },
  rainmakerConfig: {
    rainType: 'soft_patter',
    rainEnabled: true,
    rainIntensity: 0.65,
    windEnabled: true,
    windIntensity: 0.45,
    thunderEnabled: true,
    thunderIntensity: 0.50
  },
  customScenes: [],
  activeSceneId: null,
  activeSceneName: null,
  minimizeToTray: false,
  sleepTimerRemainingSec: null
};

const engine = new AmbientDesktopAudioEngine();
let state = structuredClone(DEFAULT_STATE);
let sleepInterval = null;
let saveDebounce = null;

function hexToRgba(hex, alpha) {
  const clean = hex.replace('#', '');
  const r = parseInt(clean.slice(0, 2), 16);
  const g = parseInt(clean.slice(2, 4), 16);
  const b = parseInt(clean.slice(4, 6), 16);
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

function resolveSoundAccent(id) {
  if (id === 'custom_noise') return CUSTOM_NOISE_SPECTRUM.colorHex(state.customNoiseX, state.customNoiseY);
  if (id === 'rainmaker' && state.rainmakerConfig.rainEnabled) {
    const rt = RAIN_TYPES.find((r) => r.id === state.rainmakerConfig.rainType);
    if (rt) return rt.accent;
  }
  const found = ALL_SOUNDS.find((s) => s.id === id);
  return found ? found.accent : '#38BDF8';
}

function getHeroAccent() {
  const firstKey = Object.keys(state.activeMix)[0];
  return firstKey ? resolveSoundAccent(firstKey) : '#38BDF8';
}

function getActiveSummary() {
  const keys = Object.keys(state.activeMix);
  if (keys.length === 0) return 'Tap a sound to begin';
  return keys.map((k) => ALL_SOUNDS.find((s) => s.id === k)?.name || k).join(' + ');
}

function soundSubtitle(id) {
  if (id === 'airplane') {
    return state.airplaneChimesEnabled
      ? 'Real in-flight cabin audio • Occasional Chimes On'
      : 'Real in-flight cabin audio • Occasional Chimes Off';
  }
  if (id === 'babbling_brook') {
    const parts = [];
    if (state.brookConfig.brookEnabled) parts.push('Brook');
    if (state.brookConfig.birdsEnabled) parts.push('Occasional Soft Birds');
    return parts.length ? parts.join(' + ') : 'All layers toggled off';
  }
  if (id === 'crickets') {
    const mix = CRICKET_MIXES.find((m) => m.id === state.cricketMix) || CRICKET_MIXES[1];
    const word = mix.voiceCount === 1 ? 'voice' : 'voices';
    return `${mix.displayName} (${mix.voiceCount} ${word}) • ${cricketSpeedLabel(state.cricketSpeed)}`;
  }
  if (id === 'rainmaker') {
    const rm = state.rainmakerConfig;
    const rt = RAIN_TYPES.find((r) => r.id === rm.rainType) || RAIN_TYPES[0];
    const parts = [];
    if (rm.rainEnabled) parts.push(rt.displayName);
    if (rm.windEnabled) parts.push('Wind');
    if (rm.thunderEnabled) parts.push('Occasional Thunder');
    return parts.length ? parts.join(' • ') : 'All layers toggled off';
  }
  return 'Seamless 48 kHz stereo loop';
}

function persistSoon() {
  clearTimeout(saveDebounce);
  saveDebounce = setTimeout(() => {
    window.ambientDesktop?.saveSettings({
      masterVolume: state.masterVolume,
      activeMix: state.activeMix,
      customNoiseX: state.customNoiseX,
      customNoiseY: state.customNoiseY,
      cricketMix: state.cricketMix,
      cricketSpeed: state.cricketSpeed,
      airplaneChimesEnabled: state.airplaneChimesEnabled,
      brookConfig: state.brookConfig,
      rainmakerConfig: state.rainmakerConfig,
      customScenes: state.customScenes,
      minimizeToTray: state.minimizeToTray
    });
  }, 220);
}

function syncAudioAndTray() {
  engine.syncState(state).catch((e) => console.error(e));
  window.ambientDesktop?.updatePlaybackState({
    isPlaying: state.isPlaying,
    summary: getActiveSummary()
  });
  persistSoon();
}

function togglePlayback() {
  if (Object.keys(state.activeMix).length === 0) {
    state.activeMix = { rainmaker: 0.82 };
  }
  state.isPlaying = !state.isPlaying;
  syncAudioAndTray();
  renderAll();
}

function toggleSound(id) {
  const meta = ALL_SOUNDS.find((s) => s.id === id);
  if (!meta) return;
  if (state.activeMix[id] != null) {
    delete state.activeMix[id];
    if (id === 'custom_noise') state.colorPadExpanded = false;
    if (Object.keys(state.activeMix).length === 0) {
      state.isPlaying = false;
    }
  } else {
    state.activeMix[id] = meta.defaultVol;
    if (id === 'custom_noise') state.colorPadExpanded = true;
    state.isPlaying = true;
  }
  syncAudioAndTray();
  renderAll();
}

function playSolo(id) {
  const meta = ALL_SOUNDS.find((s) => s.id === id);
  if (!meta) return;
  const vol = state.activeMix[id] ?? meta.defaultVol;
  state.activeMix = { [id]: vol };
  state.colorPadExpanded = id === 'custom_noise';
  state.isPlaying = true;
  syncAudioAndTray();
  renderAll();
}

function drawSpectrumCanvas() {
  const canvas = document.getElementById('spectrum-canvas');
  if (!canvas) return;
  const rect = canvas.getBoundingClientRect();
  if (rect.width < 10 || rect.height < 10) return;

  const dpr = window.devicePixelRatio || 1;
  const w = Math.round(rect.width * dpr);
  const h = Math.round(rect.height * dpr);
  if (canvas.width !== w || canvas.height !== h) {
    canvas.width = w;
    canvas.height = h;
  }
  const ctx = canvas.getContext('2d');
  ctx.save();
  ctx.scale(dpr, dpr);
  const cw = rect.width;
  const ch = rect.height;

  ctx.fillStyle = '#040508';
  ctx.fillRect(0, 0, cw, ch);

  // Horizontal acoustic color wash
  const hg = ctx.createLinearGradient(0, 0, cw, 0);
  hg.addColorStop(0.00, 'rgba(146, 64, 14, 0.56)');
  hg.addColorStop(0.25, 'rgba(219, 39, 119, 0.48)');
  hg.addColorStop(0.50, 'rgba(203, 213, 225, 0.36)');
  hg.addColorStop(0.75, 'rgba(37, 99, 235, 0.52)');
  hg.addColorStop(1.00, 'rgba(124, 58, 237, 0.58)');
  ctx.fillStyle = hg;
  ctx.fillRect(0, 0, cw, ch);

  // Green center glow
  const rg = ctx.createRadialGradient(cw * 0.38, ch * 0.50, 0, cw * 0.38, ch * 0.50, cw * 0.32);
  rg.addColorStop(0, 'rgba(34, 197, 94, 0.42)');
  rg.addColorStop(1, 'rgba(34, 197, 94, 0)');
  ctx.fillStyle = rg;
  ctx.fillRect(0, 0, cw, ch);

  // Vertical depth shading
  const vg = ctx.createLinearGradient(0, 0, 0, ch);
  vg.addColorStop(0, 'rgba(255, 255, 255, 0.06)');
  vg.addColorStop(0.5, 'rgba(0, 0, 0, 0)');
  vg.addColorStop(1, 'rgba(0, 0, 0, 0.65)');
  ctx.fillStyle = vg;
  ctx.fillRect(0, 0, cw, ch);

  // Subtle grid lines
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.11)';
  ctx.lineWidth = 1;
  for (let s = 1; s <= 3; s++) {
    ctx.beginPath();
    ctx.moveTo(cw * (s / 4), 0);
    ctx.lineTo(cw * (s / 4), ch);
    ctx.stroke();
    ctx.beginPath();
    ctx.moveTo(0, ch * (s / 4));
    ctx.lineTo(cw, ch * (s / 4));
    ctx.stroke();
  }

  // Crosshair & luminous puck matching chosen color
  const px = Math.max(0, Math.min(1, state.customNoiseX)) * cw;
  const py = (1 - Math.max(0, Math.min(1, state.customNoiseY))) * ch;
  const color = CUSTOM_NOISE_SPECTRUM.colorHex(state.customNoiseX, state.customNoiseY);

  ctx.save();
  ctx.setLineDash([6, 6]);
  ctx.strokeStyle = hexToRgba(color, 0.72);
  ctx.lineWidth = 1.4;
  ctx.beginPath();
  ctx.moveTo(px, 0); ctx.lineTo(px, ch);
  ctx.moveTo(0, py); ctx.lineTo(cw, py);
  ctx.stroke();
  ctx.restore();

  const glow = ctx.createRadialGradient(px, py, 0, px, py, 28);
  glow.addColorStop(0, hexToRgba(color, 0.65));
  glow.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = glow;
  ctx.beginPath();
  ctx.arc(px, py, 28, 0, Math.PI * 2);
  ctx.fill();

  ctx.fillStyle = '#05060a';
  ctx.beginPath();
  ctx.arc(px, py, 11, 0, Math.PI * 2);
  ctx.fill();

  ctx.strokeStyle = color;
  ctx.lineWidth = 2.4;
  ctx.beginPath();
  ctx.arc(px, py, 11, 0, Math.PI * 2);
  ctx.stroke();

  ctx.fillStyle = color;
  ctx.beginPath();
  ctx.arc(px, py, 4.5, 0, Math.PI * 2);
  ctx.fill();

  ctx.restore();
}

function renderDeckAndHeader() {
  const accent = getHeroAccent();
  const summary = getActiveSummary();

  const badge = document.getElementById('brand-badge');
  badge.style.color = accent;
  badge.style.background = `linear-gradient(135deg, ${hexToRgba(accent, 0.24)}, #0d111a)`;
  badge.style.boxShadow = `0 0 18px ${hexToRgba(accent, 0.34)}`;

  const headerSub = document.getElementById('header-subtitle');
  if (state.sleepTimerRemainingSec != null) {
    const mins = Math.floor(state.sleepTimerRemainingSec / 60);
    const secs = String(state.sleepTimerRemainingSec % 60).padStart(2, '0');
    headerSub.textContent = `Sleep timer • ${mins}m ${secs}s`;
    headerSub.classList.add('timer-active');
  } else {
    headerSub.textContent = state.isPlaying ? 'Endless 48 kHz Stereo' : 'Desktop Audio';
    headerSub.classList.remove('timer-active');
  }

  const deck = document.getElementById('playback-deck');
  deck.classList.toggle('active', state.isPlaying);
  deck.style.setProperty('--panel-accent', accent);
  deck.style.setProperty('--panel-tint', hexToRgba(accent, 0.09));
  deck.style.setProperty('--panel-glow', hexToRgba(accent, 0.28));

  document.getElementById('status-label').textContent = state.isPlaying ? 'NOW PLAYING' : 'READY';
  document.getElementById('active-summary').textContent = summary;
  document.getElementById('blackout-summary').textContent = summary;

  const playBtn = document.getElementById('btn-toggle-play');
  playBtn.classList.toggle('playing', state.isPlaying);
  document.getElementById('play-btn-icon').textContent = state.isPlaying ? '■' : '▶';
  document.getElementById('play-btn-label').textContent = state.isPlaying ? 'Stop' : 'Start';

  const volPct = Math.round(state.masterVolume * 100);
  document.getElementById('master-vol-label').textContent = `${volPct}%`;
  const slider = document.getElementById('master-vol-slider');
  slider.value = String(volPct);
  slider.style.setProperty('--slider-accent', accent);
  document.getElementById('btn-mute').textContent = state.masterVolume <= 0.01 ? '🔇' : '🔊';
}

function renderColorNoisePanel() {
  const isSelected = state.activeMix.custom_noise != null;
  const isPlaying = state.isPlaying && isSelected;
  const accent = CUSTOM_NOISE_SPECTRUM.colorHex(state.customNoiseX, state.customNoiseY);
  const desc = CUSTOM_NOISE_SPECTRUM.describe(state.customNoiseX, state.customNoiseY);
  const slope = CUSTOM_NOISE_SPECTRUM.slopeDbPerOctave(state.customNoiseX);

  const panel = document.getElementById('color-noise-panel');
  panel.classList.toggle('active', isSelected);
  panel.style.setProperty('--panel-accent', accent);
  panel.style.setProperty('--panel-tint', hexToRgba(accent, 0.11));
  panel.style.setProperty('--panel-glow', hexToRgba(accent, 0.38));

  const iconEl = document.getElementById('color-noise-icon');
  iconEl.style.color = accent;
  iconEl.style.background = hexToRgba(accent, isSelected ? 0.22 : 0.10);

  document.getElementById('color-live-badge').hidden = !isPlaying;
  document.getElementById('color-swatch-dot').style.background = accent;
  document.getElementById('color-noise-subtitle').textContent = isSelected ? desc : `${desc} • Click to select`;
  document.getElementById('btn-color-solo').hidden = !isSelected;

  const expanded = isSelected && state.colorPadExpanded;
  document.getElementById('btn-color-chevron').textContent = expanded ? '▴' : '▾';
  document.getElementById('color-noise-header').setAttribute('aria-expanded', String(expanded));
  document.getElementById('color-noise-body').hidden = !expanded;

  document.getElementById('pad-desc-label').textContent = desc;
  const sign = slope >= 0 ? '+' : '';
  document.getElementById('pad-slope-label').textContent =
    `Slope ${sign}${slope.toFixed(1)} dB/oct • Focus ${Math.round(state.customNoiseY * 100)}%`;

  const mixVol = state.activeMix.custom_noise ?? 0.78;
  document.getElementById('color-mix-label').textContent = `${Math.round(mixVol * 100)}%`;
  const mixSlider = document.getElementById('color-mix-slider');
  mixSlider.value = String(Math.round(mixVol * 100));
  mixSlider.style.setProperty('--slider-accent', accent);

  if (expanded) {
    requestAnimationFrame(drawSpectrumCanvas);
  }
}

function renderCategoryPanel(containerId, title, idleSubtitle, icon, defaultAccent, sounds) {
  const container = document.getElementById(containerId);
  const activeSounds = sounds.filter((s) => state.activeMix[s.id] != null);
  const hasActive = activeSounds.length > 0;
  const isPlayingCat = state.isPlaying && hasActive;
  const accent = hasActive ? resolveSoundAccent(activeSounds[0].id) : defaultAccent;
  const sub = hasActive ? activeSounds.map((s) => s.name).join(' • ') : idleSubtitle;

  container.classList.toggle('active', hasActive);
  container.style.setProperty('--panel-accent', accent);
  container.style.setProperty('--panel-tint', hexToRgba(accent, 0.09));
  container.style.setProperty('--panel-glow', hexToRgba(accent, 0.34));

  const tilesHtml = sounds.map((s) => {
    const selected = state.activeMix[s.id] != null;
    const tAcc = resolveSoundAccent(s.id);
    return `
      <button type="button" class="sound-tile ${selected ? 'selected' : ''}" data-toggle-sound="${s.id}"
        style="--tile-accent:${tAcc}; --tile-tint:${hexToRgba(tAcc, 0.14)}; --tile-glow:${hexToRgba(tAcc, 0.32)};">
        <span class="tile-icon">${s.icon}</span>
        <span class="tile-label">${s.name}</span>
      </button>`;
  }).join('');

  const traysHtml = activeSounds.map((s) => {
    const sAcc = resolveSoundAccent(s.id);
    const volPct = Math.round((state.activeMix[s.id] ?? s.defaultVol) * 100);
    let extraControls = '';

    if (s.id === 'airplane') {
      extraControls = `
        <div class="divider"></div>
        <label class="layer-row">
          <div class="layer-info">
            <div class="layer-name">Occasional Cabin Chimes</div>
            <div class="layer-desc">Occasional overhead seatbelt &amp; crew chimes</div>
          </div>
          <input type="checkbox" class="switch-input" data-action="airplane-chimes"
            style="--switch-accent:${sAcc}" ${state.airplaneChimesEnabled ? 'checked' : ''} />
        </label>`;
    } else if (s.id === 'babbling_brook') {
      const bc = state.brookConfig;
      extraControls = `
        <div class="divider"></div>
        <div class="layer-row">
          <div class="layer-info">
            <div class="layer-name">Brook Stream</div>
            <div class="layer-desc">Continuous woodland water flow</div>
          </div>
          <div class="layer-right">
            <span class="accent-value" style="color:${bc.brookEnabled ? sAcc : '#566074'}">${bc.brookEnabled ? Math.round(bc.brookIntensity * 100) + '%' : 'Off'}</span>
            <input type="checkbox" class="switch-input" data-brook-toggle="brookEnabled" style="--switch-accent:${sAcc}" ${bc.brookEnabled ? 'checked' : ''} />
          </div>
        </div>
        <input type="range" class="range-slider" data-brook-slider="brookIntensity" min="5" max="100" value="${Math.round(bc.brookIntensity * 100)}" style="--slider-accent:${sAcc}" ${bc.brookEnabled ? '' : 'disabled'} />
        <div class="divider"></div>
        <div class="layer-row">
          <div class="layer-info">
            <div class="layer-name">Soft Bird Chirps</div>
            <div class="layer-desc">Occasional soft woodland bird chirps</div>
          </div>
          <div class="layer-right">
            <span class="accent-value" style="color:${bc.birdsEnabled ? '#86EFAC' : '#566074'}">${bc.birdsEnabled ? Math.round(bc.birdsIntensity * 100) + '%' : 'Off'}</span>
            <input type="checkbox" class="switch-input" data-brook-toggle="birdsEnabled" style="--switch-accent:#86EFAC" ${bc.birdsEnabled ? 'checked' : ''} />
          </div>
        </div>
        <input type="range" class="range-slider" data-brook-slider="birdsIntensity" min="5" max="100" value="${Math.round(bc.birdsIntensity * 100)}" style="--slider-accent:#86EFAC" ${bc.birdsEnabled ? '' : 'disabled'} />`;
    } else if (s.id === 'crickets') {
      const curMix = CRICKET_MIXES.find((m) => m.id === state.cricketMix) || CRICKET_MIXES[1];
      extraControls = `
        <div class="divider"></div>
        <div class="slider-row-head">
          <span class="muted-label">Cricket Voices</span>
          <span class="accent-value" style="color:${sAcc}">${curMix.displayName}</span>
        </div>
        <div class="seg-grid seg-grid-4">
          ${CRICKET_MIXES.map((m) => `
            <button type="button" class="seg-btn ${m.id === state.cricketMix ? 'selected' : ''}"
              data-cricket-mix="${m.id}" style="--seg-accent:${sAcc}; --seg-tint:${hexToRgba(sAcc, 0.18)};">
              <strong>${m.voiceCount}</strong><span>${m.shortName}</span>
            </button>`).join('')}
        </div>
        <div class="layer-desc" style="margin-top:6px;">${curMix.description}</div>
        <div class="divider"></div>
        <div class="slider-row-head">
          <span class="muted-label">Chirp Speed (Steady natural rhythm tempo)</span>
          <span class="accent-value" style="color:${sAcc}">${cricketSpeedLabel(state.cricketSpeed)}</span>
        </div>
        <input type="range" class="range-slider" data-action="cricket-speed" min="0" max="100" value="${Math.round(state.cricketSpeed * 100)}" style="--slider-accent:${sAcc}" />
        <div class="speed-ticks"><span>Slow</span><span>Natural</span><span>Fast</span></div>`;
    } else if (s.id === 'rainmaker') {
      const rm = state.rainmakerConfig;
      const curRain = RAIN_TYPES.find((r) => r.id === rm.rainType) || RAIN_TYPES[0];
      extraControls = `
        <div class="divider"></div>
        <div class="muted-label">Rain Variety</div>
        <div class="seg-grid seg-grid-3">
          ${RAIN_TYPES.map((rt) => {
            const sel = rm.rainType === rt.id && rm.rainEnabled;
            return `
              <button type="button" class="seg-btn ${sel ? 'selected' : ''}"
                data-rain-type="${rt.id}" style="--seg-accent:${rt.accent}; --seg-tint:${hexToRgba(rt.accent, 0.18)};">
                <span>${rt.displayName}</span>
              </button>`;
          }).join('')}
        </div>
        <div class="divider"></div>
        <div class="layer-row">
          <div class="layer-info"><div class="layer-name">Rain</div><div class="layer-desc">${curRain.subtitle}</div></div>
          <div class="layer-right">
            <span class="accent-value" style="color:${rm.rainEnabled ? curRain.accent : '#566074'}">${rm.rainEnabled ? Math.round(rm.rainIntensity * 100) + '%' : 'Off'}</span>
            <input type="checkbox" class="switch-input" data-rm-toggle="rainEnabled" style="--switch-accent:${curRain.accent}" ${rm.rainEnabled ? 'checked' : ''} />
          </div>
        </div>
        <input type="range" class="range-slider" data-rm-slider="rainIntensity" min="5" max="100" value="${Math.round(rm.rainIntensity * 100)}" style="--slider-accent:${curRain.accent}" ${rm.rainEnabled ? '' : 'disabled'} />
        <div class="divider"></div>
        <div class="layer-row">
          <div class="layer-info"><div class="layer-name">Wind</div><div class="layer-desc">Soft rolling storm breeze</div></div>
          <div class="layer-right">
            <span class="accent-value" style="color:${rm.windEnabled ? '#7DD3FC' : '#566074'}">${rm.windEnabled ? Math.round(rm.windIntensity * 100) + '%' : 'Off'}</span>
            <input type="checkbox" class="switch-input" data-rm-toggle="windEnabled" style="--switch-accent:#7DD3FC" ${rm.windEnabled ? 'checked' : ''} />
          </div>
        </div>
        <input type="range" class="range-slider" data-rm-slider="windIntensity" min="5" max="100" value="${Math.round(rm.windIntensity * 100)}" style="--slider-accent:#7DD3FC" ${rm.windEnabled ? '' : 'disabled'} />
        <div class="divider"></div>
        <div class="layer-row">
          <div class="layer-info"><div class="layer-name">Thunder</div><div class="layer-desc">Occasional distant rolling thunder</div></div>
          <div class="layer-right">
            <span class="accent-value" style="color:${rm.thunderEnabled ? '#A78BFA' : '#566074'}">${rm.thunderEnabled ? Math.round(rm.thunderIntensity * 100) + '%' : 'Off'}</span>
            <input type="checkbox" class="switch-input" data-rm-toggle="thunderEnabled" style="--switch-accent:#A78BFA" ${rm.thunderEnabled ? 'checked' : ''} />
          </div>
        </div>
        <input type="range" class="range-slider" data-rm-slider="thunderIntensity" min="5" max="100" value="${Math.round(rm.thunderIntensity * 100)}" style="--slider-accent:#A78BFA" ${rm.thunderEnabled ? '' : 'disabled'} />`;
    }

    const mixLabel = (s.id === 'rainmaker' || s.id === 'babbling_brook' || s.id === 'crickets')
      ? 'Overall Soundscape Mix'
      : 'Layer Mix Level';

    return `
      <div class="sound-tray" style="border-color:${hexToRgba(sAcc, 0.28)};">
        <div class="tray-head">
          <div class="tray-title-wrap">
            <div class="tray-title">${s.icon} ${s.name}</div>
            <div class="tray-sub">${soundSubtitle(s.id)}</div>
          </div>
          <button type="button" class="btn-solo" data-solo-sound="${s.id}" style="border-color:${hexToRgba(sAcc, 0.55)};">Solo</button>
        </div>
        ${extraControls}
        <div class="divider"></div>
        <div class="slider-row-head">
          <span class="muted-label">${mixLabel}</span>
          <span class="accent-value" style="color:${sAcc}">${volPct}%</span>
        </div>
        <input type="range" class="range-slider" data-sound-vol="${s.id}" min="5" max="100" value="${volPct}" style="--slider-accent:${sAcc}" />
      </div>`;
  }).join('');

  container.innerHTML = `
    <div class="panel-header-row" style="cursor:default;">
      <div class="panel-icon" style="color:${accent}; background:${hexToRgba(accent, hasActive ? 0.22 : 0.10)};">${icon}</div>
      <div class="panel-title-group">
        <div class="title-line">
          <span class="panel-title">${title}</span>
          ${isPlayingCat ? `<span class="live-badge" style="color:${accent}; background:${hexToRgba(accent, 0.20)}; border-color:${hexToRgba(accent, 0.55)};">LIVE</span>` : ''}
        </div>
        <div class="panel-sub">${sub}</div>
      </div>
    </div>
    <div class="sound-tiles">${tilesHtml}</div>
    ${activeSounds.length ? `<div class="active-trays">${traysHtml}</div>` : ''}
  `;
}

function soundNameById(id) {
  return ALL_SOUNDS.find((s) => s.id === id)?.name || id;
}

function renderCustomSceneBar() {
  const count = state.customScenes.length;
  const hasSaved = count > 0;
  const hasActiveMix = Object.keys(state.activeMix).length > 0;
  const accent = getHeroAccent();

  const bar = document.getElementById('custom-scene-bar');
  const pill = document.getElementById('active-scene-pill');
  const countLabel = document.getElementById('scene-count-label');
  const saveBtn = document.getElementById('btn-save-scene');
  const loadBtn = document.getElementById('btn-load-scene');

  countLabel.textContent = `${count} / ${MAX_CUSTOM_SCENES}`;
  countLabel.style.color = hasSaved ? 'var(--text-secondary)' : 'var(--text-dim)';

  if (state.activeSceneName) {
    pill.textContent = state.activeSceneName;
    pill.hidden = false;
    pill.style.color = accent;
    pill.style.background = hexToRgba(accent, 0.14);
    pill.style.borderColor = hexToRgba(accent, 0.42);
    bar.style.borderColor = hexToRgba(accent, 0.36);
  } else {
    pill.hidden = true;
    bar.style.borderColor = 'rgba(27, 31, 44, 0.72)';
  }

  saveBtn.disabled = !hasActiveMix;
  if (hasActiveMix) {
    saveBtn.style.background = hexToRgba(accent, 0.14);
    saveBtn.style.borderColor = hexToRgba(accent, 0.44);
  } else {
    saveBtn.style.background = '';
    saveBtn.style.borderColor = '';
  }

  // Grayed out & disabled until the first scene is named and saved
  loadBtn.disabled = !hasSaved;
}

function updateSaveSceneModal() {
  const input = document.getElementById('input-scene-name');
  const slotCount = document.getElementById('save-scene-slot-count');
  const preview = document.getElementById('save-scene-preview');
  const feedback = document.getElementById('save-scene-feedback');
  const confirmBtn = document.getElementById('btn-confirm-save-scene');

  const count = state.customScenes.length;
  slotCount.textContent = `${count} / ${MAX_CUSTOM_SCENES}`;
  preview.textContent = formatSceneSummary(
    { activeMix: state.activeMix, masterVolume: state.masterVolume },
    soundNameById
  );

  const cleanName = normalizeSceneName(input.value);
  const matching = state.customScenes.find(
    (s) => s.name.toLowerCase() === cleanName.toLowerCase()
  );
  const atLimitForNew = !matching && count >= MAX_CUSTOM_SCENES;
  const hasMix = Object.keys(state.activeMix).length > 0;

  confirmBtn.textContent = matching ? 'Update Scene' : 'Save Scene';
  confirmBtn.disabled = !cleanName || !hasMix || atLimitForNew;

  if (!hasMix) {
    feedback.textContent = 'Select at least one sound before saving.';
    feedback.className = 'scene-feedback error';
    feedback.hidden = false;
  } else if (atLimitForNew) {
    feedback.textContent = `Maximum of ${MAX_CUSTOM_SCENES} Custom Scenes reached. Overwrite an existing name or delete one in Load Scene.`;
    feedback.className = 'scene-feedback error';
    feedback.hidden = false;
  } else if (matching) {
    feedback.textContent = `Matches "${matching.name}" — saving will update its audio levels.`;
    feedback.className = 'scene-feedback';
    feedback.hidden = false;
  } else {
    feedback.hidden = true;
  }
}

function openSaveSceneModal() {
  const modal = document.getElementById('save-scene-modal');
  const input = document.getElementById('input-scene-name');
  input.value = state.activeSceneName || '';
  updateSaveSceneModal();
  modal.hidden = false;
  setTimeout(() => {
    input.focus();
    input.select();
  }, 10);
}

function commitSaveScene() {
  const input = document.getElementById('input-scene-name');
  const res = saveCustomScene(state.customScenes, input.value, state);
  if (res.status !== 'saved') {
    updateSaveSceneModal();
    return;
  }
  state.customScenes = res.scenes;
  state.activeSceneId = res.scene.id;
  state.activeSceneName = res.scene.name;
  document.getElementById('save-scene-modal').hidden = true;
  persistSoon();
  renderAll();
}

function renderSavedScenesList() {
  const list = document.getElementById('saved-scenes-list');
  const subtitle = document.getElementById('load-scene-subtitle');
  subtitle.textContent = `${state.customScenes.length} of ${MAX_CUSTOM_SCENES} saved • Click any scene to restore all audio levels`;
  list.innerHTML = '';

  for (const scene of state.customScenes) {
    const firstKey = Object.keys(scene.activeMix)[0];
    const sceneAccent = firstKey === 'custom_noise'
      ? CUSTOM_NOISE_SPECTRUM.colorHex(scene.customNoiseX, scene.customNoiseY)
      : (ALL_SOUNDS.find((s) => s.id === firstKey)?.accent || '#38BDF8');

    const row = document.createElement('div');
    row.className = `scene-item${scene.id === state.activeSceneId ? ' active' : ''}`;
    row.style.setProperty('--scene-accent', sceneAccent);
    row.dataset.loadSceneId = scene.id;

    const dot = document.createElement('span');
    dot.className = 'scene-dot';
    dot.style.background = sceneAccent;

    const info = document.createElement('div');
    info.className = 'scene-item-info';

    const nameEl = document.createElement('div');
    nameEl.className = 'scene-item-name';
    nameEl.textContent = scene.name;

    const summaryEl = document.createElement('div');
    summaryEl.className = 'scene-item-summary';
    summaryEl.textContent = formatSceneSummary(scene, soundNameById);

    info.appendChild(nameEl);
    info.appendChild(summaryEl);

    const delBtn = document.createElement('button');
    delBtn.type = 'button';
    delBtn.className = 'btn-scene-delete';
    delBtn.dataset.deleteSceneId = scene.id;
    delBtn.title = `Delete ${scene.name}`;
    delBtn.setAttribute('aria-label', `Delete ${scene.name}`);
    delBtn.textContent = '✕';

    row.appendChild(dot);
    row.appendChild(info);
    row.appendChild(delBtn);
    list.appendChild(row);
  }
}

function openLoadSceneModal() {
  if (state.customScenes.length === 0) return;
  renderSavedScenesList();
  document.getElementById('load-scene-modal').hidden = false;
}

function renderAll() {
  renderCustomSceneBar();
  renderDeckAndHeader();
  renderColorNoisePanel();
  renderCategoryPanel(
    'nature-panel',
    'Nature Ambiance',
    'Brook, Blizzard, Campfire, Crickets, Ocean & Rainmaker',
    '🌲',
    '#34D399',
    NATURE_SOUNDS
  );
  renderCategoryPanel(
    'travel-panel',
    'Travel Ambience',
    'Airplane Cabin, Boat Ride, Car Ride & Train Ride',
    '🚆',
    '#60A5FA',
    TRAVEL_SOUNDS
  );
}

// Keep 2-column mode combining Nature & Travel into one independent scrollable right column
function syncColumnLayout() {
  const w = window.innerWidth;
  const colNature = document.getElementById('col-nature');
  const colTravel = document.getElementById('col-travel');
  const travelPanel = document.getElementById('travel-panel');

  if (w >= 700 && w < 1220) {
    // 2 independent columns: Left = Controls + Color Noise, Right = Nature + Travel
    if (travelPanel.parentElement !== colNature) {
      colNature.appendChild(travelPanel);
    }
    colTravel.hidden = true;
  } else {
    // 3 independent columns (>= 1220px) or 1 stacked column (< 700px)
    if (travelPanel.parentElement !== colTravel) {
      colTravel.appendChild(travelPanel);
    }
    colTravel.hidden = false;
  }
  if (state.activeMix.custom_noise != null && state.colorPadExpanded) {
    requestAnimationFrame(drawSpectrumCanvas);
  }
}

function setSleepTimer(minutes) {
  clearInterval(sleepInterval);
  sleepInterval = null;
  if (!minutes || minutes <= 0) {
    state.sleepTimerRemainingSec = null;
  } else {
    state.sleepTimerRemainingSec = minutes * 60;
    sleepInterval = setInterval(() => {
      if (state.sleepTimerRemainingSec == null) return;
      state.sleepTimerRemainingSec -= 1;
      if (state.sleepTimerRemainingSec <= 0) {
        clearInterval(sleepInterval);
        sleepInterval = null;
        state.sleepTimerRemainingSec = null;
        state.isPlaying = false;
        syncAudioAndTray();
      }
      renderDeckAndHeader();
    }, 1000);
  }
  document.querySelectorAll('#sleep-timer-chips .chip-btn').forEach((btn) => {
    btn.classList.toggle('active', Number(btn.dataset.mins) === (minutes || 0));
  });
  renderDeckAndHeader();
}

async function populateAudioOutputs() {
  const select = document.getElementById('output-device-select');
  if (!navigator.mediaDevices?.enumerateDevices) return;
  try {
    const devices = await navigator.mediaDevices.enumerateDevices();
    const outputs = devices.filter((d) => d.kind === 'audiooutput');
    if (outputs.length === 0) return;
    const prev = select.value;
    select.innerHTML = '';
    outputs.forEach((dev, i) => {
      const opt = document.createElement('option');
      opt.value = dev.deviceId;
      opt.textContent = dev.label || (dev.deviceId === 'default' ? 'System Default Output' : `Audio Output ${i + 1}`);
      select.appendChild(opt);
    });
    if (prev) select.value = prev;
  } catch {
    // Ignore on platforms restricting device enumeration
  }
}

function bindEvents() {
  document.getElementById('btn-toggle-play').addEventListener('click', togglePlayback);

  document.getElementById('btn-clear-mix').addEventListener('click', () => {
    state.activeMix = {};
    state.isPlaying = false;
    state.colorPadExpanded = false;
    syncAudioAndTray();
    renderAll();
  });

  document.getElementById('master-vol-slider').addEventListener('input', (e) => {
    const v = Number(e.target.value) / 100;
    state.masterVolume = v;
    if (v > 0.01) state.previousNonZeroVolume = v;
    syncAudioAndTray();
    renderDeckAndHeader();
  });

  document.getElementById('btn-mute').addEventListener('click', () => {
    if (state.masterVolume > 0.01) {
      state.previousNonZeroVolume = state.masterVolume;
      state.masterVolume = 0;
    } else {
      state.masterVolume = Math.max(0.25, state.previousNonZeroVolume || 0.72);
    }
    syncAudioAndTray();
    renderDeckAndHeader();
  });

  // Color Noise header toggle, Solo, Chevron, Presets & 2D Pad pointer drag
  document.getElementById('color-noise-header').addEventListener('click', (e) => {
    if (e.target.closest('#btn-color-solo') || e.target.closest('#btn-color-chevron')) return;
    toggleSound('custom_noise');
  });

  document.getElementById('btn-color-solo').addEventListener('click', (e) => {
    e.stopPropagation();
    playSolo('custom_noise');
  });

  document.getElementById('btn-color-chevron').addEventListener('click', (e) => {
    e.stopPropagation();
    if (state.activeMix.custom_noise == null) {
      toggleSound('custom_noise');
    } else {
      state.colorPadExpanded = !state.colorPadExpanded;
      renderColorNoisePanel();
    }
  });

  document.getElementById('color-mix-slider').addEventListener('input', (e) => {
    state.activeMix.custom_noise = Number(e.target.value) / 100;
    syncAudioAndTray();
    renderColorNoisePanel();
  });

  const presetWrap = document.getElementById('color-preset-chips');
  presetWrap.innerHTML = CUSTOM_NOISE_SPECTRUM.presets.map((p) => `
    <button type="button" class="preset-chip" data-px="${p.x}" data-py="${p.y}" style="color:${p.color};">
      ${p.name}
    </button>
  `).join('');
  presetWrap.addEventListener('click', (e) => {
    const btn = e.target.closest('.preset-chip');
    if (!btn) return;
    state.customNoiseX = Number(btn.dataset.px);
    state.customNoiseY = Number(btn.dataset.py);
    if (state.activeMix.custom_noise == null) {
      state.activeMix.custom_noise = 0.78;
      state.colorPadExpanded = true;
      state.isPlaying = true;
    }
    syncAudioAndTray();
    renderAll();
  });

  const padFrame = document.getElementById('pad-frame');
  let draggingPad = false;
  const updatePadFromEvent = (ev) => {
    const r = padFrame.getBoundingClientRect();
    state.customNoiseX = Math.max(0, Math.min(1, (ev.clientX - r.left) / r.width));
    state.customNoiseY = Math.max(0, Math.min(1, 1 - (ev.clientY - r.top) / r.height));
    syncAudioAndTray();
    renderDeckAndHeader();
    renderColorNoisePanel();
  };
  padFrame.addEventListener('pointerdown', (e) => {
    draggingPad = true;
    padFrame.setPointerCapture(e.pointerId);
    updatePadFromEvent(e);
  });
  padFrame.addEventListener('pointermove', (e) => {
    if (draggingPad) updatePadFromEvent(e);
  });
  padFrame.addEventListener('pointerup', () => { draggingPad = false; });
  padFrame.addEventListener('pointercancel', () => { draggingPad = false; });

  // Delegated interactions inside Nature & Travel panels
  const workspace = document.getElementById('workspace');
  workspace.addEventListener('click', (e) => {
    const toggleBtn = e.target.closest('[data-toggle-sound]');
    if (toggleBtn) return toggleSound(toggleBtn.dataset.toggleSound);

    const soloBtn = e.target.closest('[data-solo-sound]');
    if (soloBtn) return playSolo(soloBtn.dataset.soloSound);

    const cricketBtn = e.target.closest('[data-cricket-mix]');
    if (cricketBtn) {
      state.cricketMix = cricketBtn.dataset.cricketMix;
      syncAudioAndTray();
      renderAll();
      return;
    }

    const rainTypeBtn = e.target.closest('[data-rain-type]');
    if (rainTypeBtn) {
      state.rainmakerConfig.rainType = rainTypeBtn.dataset.rainType;
      state.rainmakerConfig.rainEnabled = true;
      syncAudioAndTray();
      renderAll();
    }
  });

  workspace.addEventListener('input', (e) => {
    const el = e.target;
    if (el.dataset.soundVol) {
      state.activeMix[el.dataset.soundVol] = Number(el.value) / 100;
      syncAudioAndTray();
      el.previousElementSibling.querySelector('.accent-value').textContent = `${el.value}%`;
      return;
    }
    if (el.dataset.action === 'cricket-speed') {
      state.cricketSpeed = Number(el.value) / 100;
      syncAudioAndTray();
      el.previousElementSibling.querySelector('.accent-value').textContent = cricketSpeedLabel(state.cricketSpeed);
      return;
    }
    if (el.dataset.brookSlider) {
      state.brookConfig[el.dataset.brookSlider] = Number(el.value) / 100;
      syncAudioAndTray();
      el.previousElementSibling.querySelector('.accent-value').textContent = `${el.value}%`;
      return;
    }
    if (el.dataset.rmSlider) {
      state.rainmakerConfig[el.dataset.rmSlider] = Number(el.value) / 100;
      syncAudioAndTray();
      el.previousElementSibling.querySelector('.accent-value').textContent = `${el.value}%`;
    }
  });

  workspace.addEventListener('change', (e) => {
    const el = e.target;
    if (el.dataset.action === 'airplane-chimes') {
      state.airplaneChimesEnabled = el.checked;
      syncAudioAndTray();
      renderAll();
      return;
    }
    if (el.dataset.brookToggle) {
      state.brookConfig[el.dataset.brookToggle] = el.checked;
      syncAudioAndTray();
      renderAll();
      return;
    }
    if (el.dataset.rmToggle) {
      state.rainmakerConfig[el.dataset.rmToggle] = el.checked;
      syncAudioAndTray();
      renderAll();
    }
  });

  // Custom Scene bar & modals
  const saveSceneModal = document.getElementById('save-scene-modal');
  const loadSceneModal = document.getElementById('load-scene-modal');
  const sceneNameInput = document.getElementById('input-scene-name');

  document.getElementById('btn-save-scene').addEventListener('click', openSaveSceneModal);
  document.getElementById('btn-load-scene').addEventListener('click', openLoadSceneModal);
  document.getElementById('btn-close-save-scene').addEventListener('click', () => {
    saveSceneModal.hidden = true;
  });
  document.getElementById('btn-cancel-save-scene').addEventListener('click', () => {
    saveSceneModal.hidden = true;
  });
  saveSceneModal.addEventListener('click', (e) => {
    if (e.target === saveSceneModal) saveSceneModal.hidden = true;
  });
  sceneNameInput.addEventListener('input', updateSaveSceneModal);
  sceneNameInput.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') {
      e.preventDefault();
      commitSaveScene();
    } else if (e.key === 'Escape') {
      saveSceneModal.hidden = true;
    }
  });
  document.getElementById('btn-confirm-save-scene').addEventListener('click', commitSaveScene);

  document.getElementById('btn-close-load-scene').addEventListener('click', () => {
    loadSceneModal.hidden = true;
  });
  loadSceneModal.addEventListener('click', (e) => {
    if (e.target === loadSceneModal) loadSceneModal.hidden = true;
  });
  document.getElementById('saved-scenes-list').addEventListener('click', (e) => {
    const delBtn = e.target.closest('[data-delete-scene-id]');
    if (delBtn) {
      e.stopPropagation();
      const id = delBtn.dataset.deleteSceneId;
      state.customScenes = deleteCustomScene(state.customScenes, id);
      if (state.activeSceneId === id) {
        state.activeSceneId = null;
        state.activeSceneName = null;
      }
      persistSoon();
      renderAll();
      if (state.customScenes.length === 0) {
        loadSceneModal.hidden = true;
      } else {
        renderSavedScenesList();
      }
      return;
    }
    const row = e.target.closest('[data-load-scene-id]');
    if (row) {
      const id = row.dataset.loadSceneId;
      const scene = state.customScenes.find((s) => s.id === id);
      if (scene) {
        state = applyCustomSceneToState(scene, state);
        state.isPlaying = true;
        loadSceneModal.hidden = true;
        syncAudioAndTray();
        renderAll();
      }
    }
  });

  // Header controls & modals
  document.getElementById('output-device-select').addEventListener('change', (e) => {
    engine.setOutputDevice(e.target.value).catch(() => {});
  });

  const settingsModal = document.getElementById('settings-modal');
  document.getElementById('btn-settings').addEventListener('click', () => {
    settingsModal.hidden = false;
  });
  document.getElementById('btn-close-settings').addEventListener('click', () => {
    settingsModal.hidden = true;
  });
  settingsModal.addEventListener('click', (e) => {
    if (e.target === settingsModal) settingsModal.hidden = true;
  });

  document.getElementById('sleep-timer-chips').addEventListener('click', (e) => {
    const btn = e.target.closest('.chip-btn');
    if (btn) setSleepTimer(Number(btn.dataset.mins));
  });

  document.getElementById('chk-minimize-tray').addEventListener('change', (e) => {
    state.minimizeToTray = e.target.checked;
    persistSoon();
  });

  const blackout = document.getElementById('blackout-overlay');
  document.getElementById('btn-blackout').addEventListener('click', () => {
    blackout.hidden = false;
  });
  blackout.addEventListener('click', () => {
    blackout.hidden = true;
  });

  // Global keyboard shortcuts
  window.addEventListener('keydown', (e) => {
    if (e.target.tagName === 'INPUT' || e.target.tagName === 'SELECT') return;
    if (e.code === 'Space') {
      e.preventDefault();
      togglePlayback();
    } else if (e.key.toLowerCase() === 'm') {
      document.getElementById('btn-mute').click();
    } else if (e.key.toLowerCase() === 'd') {
      blackout.hidden = !blackout.hidden;
    } else if (e.key === 'Escape') {
      blackout.hidden = true;
      settingsModal.hidden = true;
      saveSceneModal.hidden = true;
      loadSceneModal.hidden = true;
    }
  });

  window.addEventListener('resize', syncColumnLayout);
  window.ambientDesktop?.onTrayTogglePlayback(() => togglePlayback());
}

function startRmsAnimationLoop() {
  const weights = [0.55, 0.95, 0.72, 1.0, 0.6];
  const bars = Array.from(document.querySelectorAll('#rms-bars span'));
  const tick = () => {
    const accent = getHeroAccent();
    const rms = state.isPlaying ? Math.min(1, Math.max(0.18, engine.getRmsLevel() * 4.5)) : 0;
    bars.forEach((bar, i) => {
      if (state.isPlaying) {
        const pulse = 0.85 + 0.15 * Math.sin(performance.now() * 0.004 + i * 1.1);
        bar.style.height = `${Math.round(5 + 17 * rms * weights[i] * pulse)}px`;
        bar.style.background = accent;
      } else {
        bar.style.height = '5px';
        bar.style.background = '#1b1f2c';
      }
    });
    requestAnimationFrame(tick);
  };
  requestAnimationFrame(tick);
}

async function init() {
  const saved = await window.ambientDesktop?.loadSettings?.();
  if (saved && typeof saved === 'object') {
    state = {
      ...state,
      ...saved,
      isPlaying: false,
      brookConfig: { ...state.brookConfig, ...(saved.brookConfig || {}) },
      rainmakerConfig: { ...state.rainmakerConfig, ...(saved.rainmakerConfig || {}) },
      customScenes: sanitizeCustomScenes(saved.customScenes)
    };
    state.colorPadExpanded = state.activeMix.custom_noise != null;
  }

  document.getElementById('chk-minimize-tray').checked = Boolean(state.minimizeToTray);

  const info = await window.ambientDesktop?.getAppInfo?.();
  if (info) {
    const envBits = [info.platform, info.arch, info.desktopEnv, info.sessionType].filter(Boolean).join(' • ');
    document.getElementById('app-version-meta').textContent = `AmbientFlow Desktop v${info.version} (${envBits})`;
  }

  bindEvents();
  syncColumnLayout();
  renderAll();
  populateAudioOutputs();
  startRmsAnimationLoop();
}

init();
