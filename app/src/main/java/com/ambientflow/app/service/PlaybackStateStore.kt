package com.ambientflow.app.service

import android.content.Context
import android.content.SharedPreferences
import com.ambientflow.app.audio.AmbientSound
import com.ambientflow.app.audio.CricketMixPreset
import com.ambientflow.app.audio.RainType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AudioOutputInfo(
    val isBluetooth: Boolean = false,
    val deviceName: String = "Phone Speaker",
    val deviceTypeLabel: String = "Speaker"
)

data class RainmakerConfig(
    val rainType: RainType = RainType.SOFT_PATTER,
    val rainEnabled: Boolean = true,
    val rainIntensity: Float = 0.65f,
    val windEnabled: Boolean = true,
    val windIntensity: Float = 0.35f,
    val thunderEnabled: Boolean = true,
    val thunderIntensity: Float = 0.55f
)

data class BrookConfig(
    val brookEnabled: Boolean = true,
    val brookIntensity: Float = 0.80f,
    val birdsEnabled: Boolean = true,
    val birdsIntensity: Float = 0.65f
)

data class PlaybackUiState(
    val isPlaying: Boolean = false,
    val activeMix: Map<AmbientSound, Float> = mapOf(AmbientSound.BLIZZARD to AmbientSound.BLIZZARD.defaultMixVolume),
    val masterVolume: Float = 0.72f,
    val cricketSpeed: Float = 0.50f,
    val cricketMix: CricketMixPreset = CricketMixPreset.FEW,
    val customNoiseX: Float = 0.35f,
    val customNoiseY: Float = 0.65f,
    val airplaneChimesEnabled: Boolean = false, // Default OFF per user preference
    val brookConfig: BrookConfig = BrookConfig(),
    val rainmakerConfig: RainmakerConfig = RainmakerConfig(),
    val mixWithOtherApps: Boolean = true,
    val pauseOnBluetoothDisconnect: Boolean = true,
    val pauseDuringCalls: Boolean = true,
    val audioOutput: AudioOutputInfo = AudioOutputInfo(),
    val rmsLevel: Float = 0f,
    val sleepTimerRemainingSec: Long? = null,
    val lastVoiceFeedback: String? = null,
    val playbackLog: List<String> = emptyList(),
    val customScenes: List<CustomScene> = emptyList(),
    val activeSceneId: String? = null,
    val activeSceneName: String? = null
) {
    val activeSummary: String
        get() {
            if (activeMix.isEmpty()) return "No sound selected"
            return activeMix.keys.joinToString(" + ") { it.displayName }
        }
}

/**
 * Shared reactive state store with SharedPreferences persistence.
 */
object PlaybackStateStore {
    private const val PREFS_NAME = "ambientflow_prefs"
    private const val KEY_MASTER_VOL = "master_volume"
    private const val KEY_CRICKET_SPEED = "cricket_speed"
    private const val KEY_CRICKET_MIX = "cricket_mix"
    private const val KEY_CUSTOM_X = "custom_noise_x"
    private const val KEY_CUSTOM_Y = "custom_noise_y"
    private const val KEY_PLANE_CHIMES = "airplane_chimes_enabled"
    private const val KEY_BROOK_ON = "brook_enabled"
    private const val KEY_BROOK_INT = "brook_intensity"
    private const val KEY_BIRDS_ON = "birds_enabled"
    private const val KEY_BIRDS_INT = "birds_intensity"
    private const val KEY_RM_TYPE = "rainmaker_type"
    private const val KEY_RM_RAIN_ON = "rainmaker_rain_on"
    private const val KEY_RM_RAIN_INT = "rainmaker_rain_int"
    private const val KEY_RM_WIND_ON = "rainmaker_wind_on"
    private const val KEY_RM_WIND_INT = "rainmaker_wind_int"
    private const val KEY_RM_THUNDER_ON = "rainmaker_thunder_on"
    private const val KEY_RM_THUNDER_INT = "rainmaker_thunder_int"
    private const val KEY_MIX_OTHER = "mix_with_other_apps"
    private const val KEY_PAUSE_BT = "pause_on_bt_disconnect"
    private const val KEY_PAUSE_CALLS = "pause_during_calls"
    private const val KEY_ACTIVE_MIX = "active_mix"
    private const val KEY_SHOULD_PLAY = "should_be_playing"
    private const val KEY_LAST_EVENT = "last_playback_event"
    private const val KEY_LOG = "playback_event_log"
    private const val KEY_CUSTOM_SCENES = "custom_scenes_json"

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    @Volatile private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp

        val savedMixStr = sp.getString(KEY_ACTIVE_MIX, null)
        val parsedMix = mutableMapOf<AmbientSound, Float>()
        if (!savedMixStr.isNullOrBlank()) {
            savedMixStr.split(",").forEach { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val sound = AmbientSound.fromId(parts[0])
                    val vol = parts[1].toFloatOrNull()?.coerceIn(0.05f, 1f)
                    if (sound != null && vol != null) {
                        parsedMix[sound] = vol
                    }
                }
            }
        }
        if (parsedMix.isEmpty()) {
            parsedMix[AmbientSound.BLIZZARD] = AmbientSound.BLIZZARD.defaultMixVolume
        }

        val savedLog = sp.getString(KEY_LOG, null)
            ?.split("\n")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        val savedScenes = CustomSceneManager.decodeList(sp.getString(KEY_CUSTOM_SCENES, null))

        _state.update {
            it.copy(
                activeMix = parsedMix,
                masterVolume = sp.getFloat(KEY_MASTER_VOL, 0.72f).coerceIn(0f, 1f),
                cricketSpeed = sp.getFloat(KEY_CRICKET_SPEED, 0.50f).coerceIn(0f, 1f),
                cricketMix = CricketMixPreset.fromId(sp.getString(KEY_CRICKET_MIX, CricketMixPreset.FEW.id)),
                customNoiseX = sp.getFloat(KEY_CUSTOM_X, 0.35f).coerceIn(0f, 1f),
                customNoiseY = sp.getFloat(KEY_CUSTOM_Y, 0.65f).coerceIn(0f, 1f),
                airplaneChimesEnabled = sp.getBoolean(KEY_PLANE_CHIMES, false),
                brookConfig = BrookConfig(
                    brookEnabled = sp.getBoolean(KEY_BROOK_ON, true),
                    brookIntensity = sp.getFloat(KEY_BROOK_INT, 0.80f).coerceIn(0f, 1f),
                    birdsEnabled = sp.getBoolean(KEY_BIRDS_ON, true),
                    birdsIntensity = sp.getFloat(KEY_BIRDS_INT, 0.65f).coerceIn(0f, 1f)
                ),
                rainmakerConfig = RainmakerConfig(
                    rainType = RainType.fromId(sp.getString(KEY_RM_TYPE, RainType.SOFT_PATTER.id)),
                    rainEnabled = sp.getBoolean(KEY_RM_RAIN_ON, true),
                    rainIntensity = sp.getFloat(KEY_RM_RAIN_INT, 0.65f).coerceIn(0f, 1f),
                    windEnabled = sp.getBoolean(KEY_RM_WIND_ON, true),
                    windIntensity = sp.getFloat(KEY_RM_WIND_INT, 0.35f).coerceIn(0f, 1f),
                    thunderEnabled = sp.getBoolean(KEY_RM_THUNDER_ON, true),
                    thunderIntensity = sp.getFloat(KEY_RM_THUNDER_INT, 0.55f).coerceIn(0f, 1f)
                ),
                mixWithOtherApps = sp.getBoolean(KEY_MIX_OTHER, true),
                pauseOnBluetoothDisconnect = sp.getBoolean(KEY_PAUSE_BT, true),
                pauseDuringCalls = sp.getBoolean(KEY_PAUSE_CALLS, true),
                lastVoiceFeedback = sp.getString(KEY_LAST_EVENT, null),
                playbackLog = savedLog,
                customScenes = savedScenes
            )
        }
    }

    fun saveCustomScene(name: String): SaveSceneResult {
        val current = _state.value
        val result = CustomSceneManager.saveScene(
            existing = current.customScenes,
            rawName = name,
            state = current
        )
        if (result is SaveSceneResult.Saved) {
            _state.update {
                it.copy(
                    customScenes = result.scenes,
                    activeSceneId = result.scene.id,
                    activeSceneName = result.scene.name
                )
            }
            persistCustomScenes(result.scenes)
            appendLog(
                if (result.overwritten) {
                    "Updated Custom Scene: ${result.scene.name}"
                } else {
                    "Saved Custom Scene: ${result.scene.name}"
                }
            )
        }
        return result
    }

    fun deleteCustomScene(sceneId: String) {
        val removed = _state.value.customScenes.firstOrNull { it.id == sceneId }
        val updated = CustomSceneManager.deleteScene(_state.value.customScenes, sceneId)
        _state.update {
            it.copy(
                customScenes = updated,
                activeSceneId = if (it.activeSceneId == sceneId) null else it.activeSceneId,
                activeSceneName = if (it.activeSceneId == sceneId) null else it.activeSceneName
            )
        }
        persistCustomScenes(updated)
        if (removed != null) {
            appendLog("Deleted Custom Scene: ${removed.name}")
        }
    }

    fun applyCustomScene(sceneId: String): CustomScene? {
        val scene = _state.value.customScenes.firstOrNull { it.id == sceneId } ?: return null
        _state.update { CustomSceneManager.applySceneToState(scene, it) }
        persistSnapshot(_state.value)
        return scene
    }

    private fun persistCustomScenes(scenes: List<CustomScene>) {
        prefs?.edit()?.putString(KEY_CUSTOM_SCENES, CustomSceneManager.encodeList(scenes))?.apply()
    }

    fun setShouldBePlaying(shouldPlay: Boolean) {
        prefs?.edit()?.putBoolean(KEY_SHOULD_PLAY, shouldPlay)?.apply()
    }

    fun shouldResumeAfterRestart(): Boolean = prefs?.getBoolean(KEY_SHOULD_PLAY, false) == true

    fun recordPlaybackEvent(message: String?) {
        _state.update { it.copy(lastVoiceFeedback = message) }
        prefs?.edit()?.apply {
            if (message.isNullOrBlank()) remove(KEY_LAST_EVENT) else putString(KEY_LAST_EVENT, message)
            apply()
        }
        if (!message.isNullOrBlank()) {
            appendLog(message)
        }
    }

    fun appendLog(entry: String) {
        val sdf = java.text.SimpleDateFormat("h:mm:ss a", java.util.Locale.getDefault())
        val line = "${sdf.format(java.util.Date())} • $entry"
        val updated = (_state.value.playbackLog + line).takeLast(30)
        _state.update { it.copy(playbackLog = updated) }
        prefs?.edit()?.putString(KEY_LOG, updated.joinToString("\n"))?.apply()
    }

    fun clearLog() {
        _state.update { it.copy(playbackLog = emptyList()) }
        prefs?.edit()?.remove(KEY_LOG)?.apply()
    }

    fun update(transform: (PlaybackUiState) -> PlaybackUiState) {
        _state.update(transform)
        persistSnapshot(_state.value)
    }

    fun updateTransient(transform: (PlaybackUiState) -> PlaybackUiState) {
        _state.update(transform)
    }

    private fun persistSnapshot(s: PlaybackUiState) {
        val sp = prefs ?: return
        val mixEncoded = s.activeMix.entries.joinToString(",") { "${it.key.id}:${it.value}" }
        sp.edit()
            .putFloat(KEY_MASTER_VOL, s.masterVolume)
            .putFloat(KEY_CRICKET_SPEED, s.cricketSpeed)
            .putString(KEY_CRICKET_MIX, s.cricketMix.id)
            .putFloat(KEY_CUSTOM_X, s.customNoiseX)
            .putFloat(KEY_CUSTOM_Y, s.customNoiseY)
            .putBoolean(KEY_PLANE_CHIMES, s.airplaneChimesEnabled)
            .putBoolean(KEY_BROOK_ON, s.brookConfig.brookEnabled)
            .putFloat(KEY_BROOK_INT, s.brookConfig.brookIntensity)
            .putBoolean(KEY_BIRDS_ON, s.brookConfig.birdsEnabled)
            .putFloat(KEY_BIRDS_INT, s.brookConfig.birdsIntensity)
            .putString(KEY_RM_TYPE, s.rainmakerConfig.rainType.id)
            .putBoolean(KEY_RM_RAIN_ON, s.rainmakerConfig.rainEnabled)
            .putFloat(KEY_RM_RAIN_INT, s.rainmakerConfig.rainIntensity)
            .putBoolean(KEY_RM_WIND_ON, s.rainmakerConfig.windEnabled)
            .putFloat(KEY_RM_WIND_INT, s.rainmakerConfig.windIntensity)
            .putBoolean(KEY_RM_THUNDER_ON, s.rainmakerConfig.thunderEnabled)
            .putFloat(KEY_RM_THUNDER_INT, s.rainmakerConfig.thunderIntensity)
            .putBoolean(KEY_MIX_OTHER, s.mixWithOtherApps)
            .putBoolean(KEY_PAUSE_BT, s.pauseOnBluetoothDisconnect)
            .putBoolean(KEY_PAUSE_CALLS, s.pauseDuringCalls)
            .putString(KEY_ACTIVE_MIX, mixEncoded)
            .apply()
    }
}
