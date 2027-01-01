package com.ambientflow.app

import android.Manifest
import android.app.SearchManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.ambientflow.app.service.AmbientPlaybackService
import com.ambientflow.app.service.PlaybackStateStore
import com.ambientflow.app.ui.AmbientScreen
import com.ambientflow.app.ui.theme.AmbientFlowTheme
import com.ambientflow.app.voice.VoiceControlManager

class MainActivity : ComponentActivity() {

    private lateinit var voiceManager: VoiceControlManager
    private val isIgnoringBatteryOpt = mutableStateOf(true)
    private var pendingStartVoiceAfterPermission = false

    private val requestMicPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && pendingStartVoiceAfterPermission) {
            pendingStartVoiceAfterPermission = false
            voiceManager.startListening()
        } else {
            pendingStartVoiceAfterPermission = false
        }
    }

    private val requestInitialPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // Service gracefully handles audio playback even if optional permissions are declined
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PlaybackStateStore.init(this)

        voiceManager = VoiceControlManager(
            context = this,
            onDuckAudio = { ducked ->
                if (PlaybackStateStore.state.value.isPlaying) {
                    AmbientPlaybackService.sendAction(
                        this,
                        AmbientPlaybackService.ACTION_SET_VOICE_DUCK
                    ) {
                        putExtra(AmbientPlaybackService.EXTRA_ENABLED, ducked)
                    }
                }
            },
            onCommandRecognized = { spokenText ->
                dispatchVoiceQuery(spokenText)
            }
        )

        requestNotificationAndBluetoothPermissions()
        refreshBatteryOptimizationStatus()
        handleIncomingVoiceIntent(intent)

        setContent {
            AmbientFlowTheme {
                val playbackState by PlaybackStateStore.state.collectAsState()
                val voiceState by voiceManager.voiceState.collectAsState()

                AmbientScreen(
                    playbackState = playbackState,
                    voiceState = voiceState,
                    isIgnoringBatteryOptimizations = isIgnoringBatteryOpt.value,
                    onTogglePlayback = {
                        val starting = !playbackState.isPlaying
                        AmbientPlaybackService.sendAction(
                            this,
                            if (starting) AmbientPlaybackService.ACTION_START else AmbientPlaybackService.ACTION_PAUSE,
                            promoteForeground = starting
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_SOURCE, "app UI")
                        }
                    },
                    onToggleSound = { sound ->
                        val willBeNonEmpty = !playbackState.activeMix.containsKey(sound) ||
                            playbackState.activeMix.size > 1
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_TOGGLE_SOUND,
                            promoteForeground = willBeNonEmpty && !playbackState.isPlaying
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_SOUND_ID, sound.id)
                        }
                    },
                    onPlaySolo = { sound ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_PLAY_SOLO,
                            promoteForeground = !playbackState.isPlaying
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_SOUND_ID, sound.id)
                        }
                    },
                    onSoundVolumeChange = { sound, vol ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_SET_SOUND_VOLUME
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_SOUND_ID, sound.id)
                            putExtra(AmbientPlaybackService.EXTRA_VOLUME, vol)
                        }
                    },
                    onMasterVolumeChange = { vol ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_SET_MASTER_VOLUME
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_VOLUME, vol)
                        }
                    },
                    onCricketSpeedChange = { speed ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_SET_CRICKET_SPEED
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_SPEED, speed)
                        }
                    },
                    onCricketMixChange = { mix ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_SET_CRICKET_MIX
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_CRICKET_MIX, mix.id)
                        }
                    },
                    onCustomNoiseVectorChange = { x, y ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_SET_CUSTOM_NOISE_XY
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_VECTOR_X, x)
                            putExtra(AmbientPlaybackService.EXTRA_VECTOR_Y, y)
                        }
                    },
                    onAirplaneChimesChange = { enabled ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_SET_AIRPLANE_CHIMES
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_ENABLED, enabled)
                        }
                    },
                    onBrookConfigChange = { cfg ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_UPDATE_BROOK_CONFIG
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_BROOK_ON, cfg.brookEnabled)
                            putExtra(AmbientPlaybackService.EXTRA_BROOK_INT, cfg.brookIntensity)
                            putExtra(AmbientPlaybackService.EXTRA_BIRDS_ON, cfg.birdsEnabled)
                            putExtra(AmbientPlaybackService.EXTRA_BIRDS_INT, cfg.birdsIntensity)
                        }
                    },
                    onRainmakerConfigChange = { cfg ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_UPDATE_RAINMAKER_CONFIG
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_RAIN_TYPE, cfg.rainType.id)
                            putExtra(AmbientPlaybackService.EXTRA_RM_RAIN_ON, cfg.rainEnabled)
                            putExtra(AmbientPlaybackService.EXTRA_RM_RAIN_INT, cfg.rainIntensity)
                            putExtra(AmbientPlaybackService.EXTRA_RM_WIND_ON, cfg.windEnabled)
                            putExtra(AmbientPlaybackService.EXTRA_RM_WIND_INT, cfg.windIntensity)
                            putExtra(AmbientPlaybackService.EXTRA_RM_THUNDER_ON, cfg.thunderEnabled)
                            putExtra(AmbientPlaybackService.EXTRA_RM_THUNDER_INT, cfg.thunderIntensity)
                        }
                    },
                    onMixWithOtherAppsChange = { enabled ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_SET_MIX_MODE
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_ENABLED, enabled)
                        }
                    },
                    onPauseOnBluetoothDisconnectChange = { enabled ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_SET_BT_GUARD
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_ENABLED, enabled)
                        }
                    },
                    onPauseDuringCallsChange = { enabled ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_SET_CALL_GUARD
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_ENABLED, enabled)
                        }
                    },
                    onVoiceButtonClick = {
                        triggerVoiceControl()
                    },
                    onQuickVoiceCommand = { phrase ->
                        dispatchVoiceQuery(phrase)
                    },
                    onSetSleepTimer = { minutes ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_SET_SLEEP_TIMER
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_MINUTES, minutes ?: -1)
                        }
                    },
                    onOpenBluetoothSettings = {
                        openBluetoothSettings()
                    },
                    onRequestBatteryOptimizationExemption = {
                        openAppBatteryDetails()
                    },
                    onSaveCustomScene = { name ->
                        PlaybackStateStore.saveCustomScene(name)
                    },
                    onLoadCustomScene = { scene ->
                        AmbientPlaybackService.sendAction(
                            this,
                            AmbientPlaybackService.ACTION_LOAD_SCENE,
                            promoteForeground = !playbackState.isPlaying
                        ) {
                            putExtra(AmbientPlaybackService.EXTRA_SCENE_ID, scene.id)
                        }
                    },
                    onDeleteCustomScene = { scene ->
                        PlaybackStateStore.deleteCustomScene(scene.id)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingVoiceIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshBatteryOptimizationStatus()
    }

    override fun onDestroy() {
        voiceManager.release()
        super.onDestroy()
    }

    private fun triggerVoiceControl() {
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasMic) {
            voiceManager.startListening()
        } else {
            pendingStartVoiceAfterPermission = true
            requestMicPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun dispatchVoiceQuery(query: String) {
        val parsed = com.ambientflow.app.voice.VoiceCommandParser.parse(query)
        val willStartPlayback = parsed is com.ambientflow.app.voice.VoiceCommand.PlaySolo ||
            parsed is com.ambientflow.app.voice.VoiceCommand.PlayCustomColor ||
            parsed is com.ambientflow.app.voice.VoiceCommand.PlayRainType ||
            parsed is com.ambientflow.app.voice.VoiceCommand.PlayCricketMix ||
            parsed is com.ambientflow.app.voice.VoiceCommand.AddSound ||
            parsed is com.ambientflow.app.voice.VoiceCommand.Resume ||
            parsed is com.ambientflow.app.voice.VoiceCommand.NextSound ||
            parsed is com.ambientflow.app.voice.VoiceCommand.PreviousSound

        AmbientPlaybackService.sendAction(
            this,
            AmbientPlaybackService.ACTION_VOICE_QUERY,
            promoteForeground = willStartPlayback && !PlaybackStateStore.state.value.isPlaying
        ) {
            putExtra(AmbientPlaybackService.EXTRA_VOICE_QUERY, query)
        }
    }

    private fun handleIncomingVoiceIntent(intent: Intent?) {
        if (intent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            val query = intent.getStringExtra(SearchManager.QUERY)
                ?: intent.getStringExtra(MediaStore.EXTRA_MEDIA_TITLE)
                ?: ""
            if (query.isNotBlank()) {
                dispatchVoiceQuery(query)
            } else {
                AmbientPlaybackService.sendAction(
                    this,
                    AmbientPlaybackService.ACTION_START,
                    promoteForeground = true
                )
            }
        }
    }

    private fun requestNotificationAndBluetoothPermissions() {
        val toRequest = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            toRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) {
            toRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (toRequest.isNotEmpty()) {
            requestInitialPermissions.launch(toRequest.toTypedArray())
        }
    }

    private fun refreshBatteryOptimizationStatus() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        isIgnoringBatteryOpt.value = pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun openAppBatteryDetails() {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } catch (_: Throwable) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Throwable) {
            }
        }
    }

    private fun openBluetoothSettings() {
        try {
            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        } catch (_: Throwable) {
        }
    }
}
