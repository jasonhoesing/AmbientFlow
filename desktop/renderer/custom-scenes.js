export const MAX_CUSTOM_SCENES = 50;
export const MAX_SCENE_NAME_LENGTH = 48;

export function normalizeSceneName(rawName) {
  return String(rawName || '')
    .trim()
    .replace(/\s+/g, ' ')
    .slice(0, MAX_SCENE_NAME_LENGTH);
}

function clamp(v, min, max, fallback) {
  const n = Number(v);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, n));
}

export function sanitizeCustomScenes(list) {
  if (!Array.isArray(list)) return [];
  const out = [];
  for (const item of list) {
    if (out.length >= MAX_CUSTOM_SCENES) break;
    if (!item || typeof item !== 'object') continue;
    const id = typeof item.id === 'string' && item.id.trim() ? item.id.trim() : null;
    const name = normalizeSceneName(item.name);
    if (!id || !name) continue;
    if (!item.activeMix || typeof item.activeMix !== 'object') continue;

    const cleanMix = {};
    for (const [k, v] of Object.entries(item.activeMix)) {
      if (typeof k === 'string' && k.trim()) {
        cleanMix[k] = clamp(v, 0.05, 1, 0.8);
      }
    }
    if (Object.keys(cleanMix).length === 0) continue;

    const brook = item.brookConfig || {};
    const rm = item.rainmakerConfig || {};
    out.push({
      id,
      name,
      savedAt: Number.isFinite(Number(item.savedAt)) ? Number(item.savedAt) : 0,
      activeMix: cleanMix,
      masterVolume: clamp(item.masterVolume, 0, 1, 0.72),
      cricketSpeed: clamp(item.cricketSpeed, 0, 1, 0.5),
      cricketMix: typeof item.cricketMix === 'string' ? item.cricketMix : 'few',
      customNoiseX: clamp(item.customNoiseX, 0, 1, 0.25),
      customNoiseY: clamp(item.customNoiseY, 0, 1, 0.85),
      airplaneChimesEnabled: Boolean(item.airplaneChimesEnabled),
      brookConfig: {
        brookEnabled: brook.brookEnabled !== undefined ? Boolean(brook.brookEnabled) : true,
        brookIntensity: clamp(brook.brookIntensity, 0, 1, 0.75),
        birdsEnabled: brook.birdsEnabled !== undefined ? Boolean(brook.birdsEnabled) : true,
        birdsIntensity: clamp(brook.birdsIntensity, 0, 1, 0.55)
      },
      rainmakerConfig: {
        rainType: typeof rm.rainType === 'string' ? rm.rainType : 'soft_patter',
        rainEnabled: rm.rainEnabled !== undefined ? Boolean(rm.rainEnabled) : true,
        rainIntensity: clamp(rm.rainIntensity, 0, 1, 0.65),
        windEnabled: rm.windEnabled !== undefined ? Boolean(rm.windEnabled) : true,
        windIntensity: clamp(rm.windIntensity, 0, 1, 0.45),
        thunderEnabled: rm.thunderEnabled !== undefined ? Boolean(rm.thunderEnabled) : true,
        thunderIntensity: clamp(rm.thunderIntensity, 0, 1, 0.5)
      }
    });
  }
  return out;
}

export function saveCustomScene(existingScenes, rawName, state, nowMs = Date.now()) {
  const cleanName = normalizeSceneName(rawName);
  if (!cleanName) return { status: 'empty_name' };

  const entries = Object.entries(state.activeMix || {});
  if (entries.length === 0) return { status: 'empty_mix' };

  const existing = Array.isArray(existingScenes) ? existingScenes : [];
  const matching = existing.find((s) => s.name.toLowerCase() === cleanName.toLowerCase());
  if (!matching && existing.length >= MAX_CUSTOM_SCENES) {
    return { status: 'limit_reached', maxCount: MAX_CUSTOM_SCENES };
  }

  const mixCopy = {};
  for (const [k, v] of entries) {
    mixCopy[k] = clamp(v, 0.05, 1, 0.8);
  }

  const scene = {
    id: matching ? matching.id : `scene_${nowMs}_${Math.random().toString(36).slice(2, 8)}`,
    name: cleanName,
    savedAt: nowMs,
    activeMix: mixCopy,
    masterVolume: clamp(state.masterVolume, 0, 1, 0.72),
    cricketSpeed: clamp(state.cricketSpeed, 0, 1, 0.5),
    cricketMix: state.cricketMix || 'few',
    customNoiseX: clamp(state.customNoiseX, 0, 1, 0.25),
    customNoiseY: clamp(state.customNoiseY, 0, 1, 0.85),
    airplaneChimesEnabled: Boolean(state.airplaneChimesEnabled),
    brookConfig: {
      brookEnabled: Boolean(state.brookConfig?.brookEnabled ?? true),
      brookIntensity: clamp(state.brookConfig?.brookIntensity, 0, 1, 0.75),
      birdsEnabled: Boolean(state.brookConfig?.birdsEnabled ?? true),
      birdsIntensity: clamp(state.brookConfig?.birdsIntensity, 0, 1, 0.55)
    },
    rainmakerConfig: {
      rainType: state.rainmakerConfig?.rainType || 'soft_patter',
      rainEnabled: Boolean(state.rainmakerConfig?.rainEnabled ?? true),
      rainIntensity: clamp(state.rainmakerConfig?.rainIntensity, 0, 1, 0.65),
      windEnabled: Boolean(state.rainmakerConfig?.windEnabled ?? true),
      windIntensity: clamp(state.rainmakerConfig?.windIntensity, 0, 1, 0.45),
      thunderEnabled: Boolean(state.rainmakerConfig?.thunderEnabled ?? true),
      thunderIntensity: clamp(state.rainmakerConfig?.thunderIntensity, 0, 1, 0.5)
    }
  };

  const remaining = existing.filter((s) => s.id !== scene.id);
  const updated = [scene, ...remaining].slice(0, MAX_CUSTOM_SCENES);
  return {
    status: 'saved',
    scenes: updated,
    scene,
    overwritten: Boolean(matching)
  };
}

export function deleteCustomScene(existingScenes, sceneId) {
  return (existingScenes || []).filter((s) => s.id !== sceneId);
}

export function applyCustomSceneToState(scene, currentState) {
  return {
    ...currentState,
    activeMix: { ...scene.activeMix },
    masterVolume: clamp(scene.masterVolume, 0, 1, 0.72),
    previousNonZeroVolume: scene.masterVolume > 0.01 ? scene.masterVolume : currentState.previousNonZeroVolume,
    cricketSpeed: clamp(scene.cricketSpeed, 0, 1, 0.5),
    cricketMix: scene.cricketMix || 'few',
    customNoiseX: clamp(scene.customNoiseX, 0, 1, 0.25),
    customNoiseY: clamp(scene.customNoiseY, 0, 1, 0.85),
    colorPadExpanded: scene.activeMix.custom_noise != null,
    airplaneChimesEnabled: Boolean(scene.airplaneChimesEnabled),
    brookConfig: { ...scene.brookConfig },
    rainmakerConfig: { ...scene.rainmakerConfig },
    activeSceneId: scene.id,
    activeSceneName: scene.name
  };
}

export function formatSceneSummary(scene, nameLookup) {
  const entries = Object.entries(scene.activeMix || {});
  if (entries.length === 0) return 'Empty scene';
  const layers = entries
    .map(([id, vol]) => `${nameLookup(id)} ${Math.round(vol * 100)}%`)
    .join(' + ');
  return `${layers} • Bg ${Math.round((scene.masterVolume ?? 0.72) * 100)}%`;
}
