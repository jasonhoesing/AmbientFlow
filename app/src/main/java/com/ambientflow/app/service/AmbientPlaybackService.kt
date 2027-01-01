package com.ambientflow.app.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ambientflow.app.MainActivity
import com.ambientflow.app.R
import com.ambientflow.app.audio.AmbientAudioEngine
import com.ambientflow.app.audio.AmbientSound
import com.ambientflow.app.voice.VoiceCommand
import com.ambientflow.app.voice.VoiceCommandParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Local-only Foreground MediaPlayback Service engineered for uninterrupted overnight ambient audio
 * on Pixel 9 & Samsung Galaxy S26 (through screen lock and overnight charging):
 * - Strictly phone-controlled: no MediaSession / MediaBrowser / MediaButtonReceiver and `setLocalOnly(true)`
 *   notification, so wearables (watches) cannot display or accidentally trigger media controls during sleep
 * - Promotes `foregroundServiceType="mediaPlayback"` BEFORE `AudioTrack.play()` (Android 15–17 hardening)
 * - Dual WakeLock renewal driven directly by the urgent-priority audio render thread + watchdog coroutine
 * - Native audio mixing with Spotify/YouTube/podcasts (mix mode skips exclusive audio focus)
 * - Independent software volume control for background sounds
 * - Full Bluetooth A2DP / LE Audio / Hearing Aid audio routing, device detection, and BT-only disconnect guard
 * - Local phone notification with Stop/Start, Next, and Dismiss controls (swipe-dismissible once stopped)
 * - Direct phone voice control via SpeechRecognizer & MainActivity `MEDIA_PLAY_FROM_SEARCH`
 */
class AmbientPlaybackService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var audioManager: AudioManager
    private lateinit var powerManager: PowerManager
    private lateinit var keyguardManager: KeyguardManager
    private var batteryManager: BatteryManager? = null
    private lateinit var audioEngine: AmbientAudioEngine
    private var wakeLock: PowerManager.WakeLock? = null

    private var audioFocusRequest: AudioFocusRequest? = null
    private var sleepTimerJob: Job? = null
    private var watchdogJob: Job? = null
    private var pausedByCall = false
    private var noisyReceiverRegistered = false
    private var screenReceiverRegistered = false
    private var audioModeListener: AudioManager.OnModeChangedListener? = null
    @Volatile private var wasBluetoothActive = false

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        // Only respond to focus changes when mixing with other apps is explicitly disabled
        if (PlaybackStateStore.state.value.mixWithOtherApps) return@OnAudioFocusChangeListener
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pausePlayback(
                keepNotification = true,
                reason = "Paused: another app took audio focus"
            )
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> audioEngine.setVoiceDucking(true)
            AudioManager.AUDIOFOCUS_GAIN -> {
                audioEngine.setVoiceDucking(false)
                if (!PlaybackStateStore.state.value.isPlaying) {
                    startPlayback(reason = "Resumed after regaining audio focus")
                }
            }
        }
    }

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                val hadBluetooth = wasBluetoothActive
                refreshAudioOutputInfo()
                val s = PlaybackStateStore.state.value
                // Only pause when an active Bluetooth route actually disconnected; ignore USB-C
                // charging or dock audio-route blips while playing on the phone speaker.
                if (hadBluetooth && s.isPlaying && s.pauseOnBluetoothDisconnect) {
                    PlaybackStateStore.recordPlaybackEvent(
                        "Paused at ${currentTimeLabel()} — Bluetooth audio disconnected"
                    )
                    pausePlayback(keepNotification = true)
                } else if (s.isPlaying) {
                    PlaybackStateStore.appendLog("Ignored non-Bluetooth audio route change")
                }
            }
        }
    }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    // Drop RMS UI emissions while screen is locked (zero heap allocations overnight)
                    audioEngine.setScreenInteractive(false)
                    if (PlaybackStateStore.state.value.isPlaying) {
                        renewBoundedWakeLock()
                    }
                }
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> {
                    audioEngine.setScreenInteractive(true)
                }
                Intent.ACTION_POWER_CONNECTED,
                Intent.ACTION_POWER_DISCONNECTED -> {
                    // Charging state changes overnight can reset power/HAL states on Samsung One UI
                    if (PlaybackStateStore.state.value.isPlaying) {
                        renewBoundedWakeLock()
                        if (!audioEngine.isHealthy()) {
                            PlaybackStateStore.appendLog("Recovered audio after charging state change")
                            syncEngineFromStore()
                            promoteForegroundNotification()
                            audioEngine.start()
                        }
                    }
                }
            }
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshAudioOutputInfo()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshAudioOutputInfo()
        }
    }

    override fun onCreate() {
        super.onCreate()
        PlaybackStateStore.init(this)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        batteryManager = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        createNotificationChannel()

        audioEngine = AmbientAudioEngine(
            context = applicationContext,
            sampleRate = 48_000,
            onRmsLevel = { rms ->
                PlaybackStateStore.updateTransient { it.copy(rmsLevel = rms) }
            },
            onAudioHeartbeat = {
                // Directly renew WakeLock from the real-time audio thread so Doze Handler coalescing
                // during overnight charging can never let the WakeLock expire.
                renewBoundedWakeLock()
            },
            onStreamRecovered = {
                PlaybackStateStore.appendLog("Auto-recovered audio stream")
            }
        )
        audioEngine.setScreenInteractive(powerManager.isInteractive)

        setupWakeLock()
        registerBluetoothAndAudioMonitors()
        syncEngineFromStore()
        refreshAudioOutputInfo()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val source = intent?.getStringExtra(EXTRA_SOURCE)
        when (intent?.action) {
            ACTION_START -> startPlayback(
                reason = source?.let { "Started ($it): ${PlaybackStateStore.state.value.activeSummary}" }
            )
            ACTION_PAUSE -> pausePlayback(
                keepNotification = true,
                reason = "Paused (${source ?: "direct intent"}) [${describeDeviceContext()}]"
            )
            ACTION_TOGGLE -> {
                if (PlaybackStateStore.state.value.isPlaying) {
                    pausePlayback(
                        keepNotification = true,
                        reason = "Paused (${source ?: "toggle"}) [${describeDeviceContext()}]"
                    )
                } else {
                    startPlayback(
                        reason = source?.let { "Started ($it): ${PlaybackStateStore.state.value.activeSummary}" }
                    )
                }
            }
            ACTION_DISMISS -> dismissAndStopService(source ?: "notification")
            ACTION_PLAY_SOLO -> {
                val sound = AmbientSound.fromId(intent.getStringExtra(EXTRA_SOUND_ID))
                if (sound != null) playSolo(sound)
            }
            ACTION_TOGGLE_SOUND -> {
                val sound = AmbientSound.fromId(intent.getStringExtra(EXTRA_SOUND_ID))
                if (sound != null) toggleSoundInMix(sound)
            }
            ACTION_SET_SOUND_VOLUME -> {
                val sound = AmbientSound.fromId(intent.getStringExtra(EXTRA_SOUND_ID))
                val vol = intent.getFloatExtra(EXTRA_VOLUME, -1f)
                if (sound != null && vol >= 0f) setSoundMixVolume(sound, vol)
            }
            ACTION_SET_MASTER_VOLUME -> {
                val vol = intent.getFloatExtra(EXTRA_VOLUME, -1f)
                if (vol >= 0f) setMasterVolume(vol)
            }
            ACTION_SET_CRICKET_SPEED -> {
                val speed = intent.getFloatExtra(EXTRA_SPEED, -1f)
                if (speed >= 0f) setCricketSpeed(speed)
            }
            ACTION_SET_CRICKET_MIX -> {
                val mixId = intent.getStringExtra(EXTRA_CRICKET_MIX)
                setCricketMix(com.ambientflow.app.audio.CricketMixPreset.fromId(mixId))
            }
            ACTION_SET_CUSTOM_NOISE_XY -> {
                val x = intent.getFloatExtra(EXTRA_VECTOR_X, -1f)
                val y = intent.getFloatExtra(EXTRA_VECTOR_Y, -1f)
                if (x >= 0f && y >= 0f) setCustomNoiseVector(x, y)
            }
            ACTION_SET_AIRPLANE_CHIMES -> {
                val enabled = intent.getBooleanExtra(EXTRA_ENABLED, false)
                setAirplaneChimes(enabled)
            }
            ACTION_UPDATE_BROOK_CONFIG -> {
                val cur = PlaybackStateStore.state.value.brookConfig
                val next = BrookConfig(
                    brookEnabled = intent.getBooleanExtra(EXTRA_BROOK_ON, cur.brookEnabled),
                    brookIntensity = intent.getFloatExtra(EXTRA_BROOK_INT, cur.brookIntensity).coerceIn(0f, 1f),
                    birdsEnabled = intent.getBooleanExtra(EXTRA_BIRDS_ON, cur.birdsEnabled),
                    birdsIntensity = intent.getFloatExtra(EXTRA_BIRDS_INT, cur.birdsIntensity).coerceIn(0f, 1f)
                )
                setBrookConfig(next)
            }
            ACTION_UPDATE_RAINMAKER_CONFIG -> {
                val cur = PlaybackStateStore.state.value.rainmakerConfig
                val typeStr = intent.getStringExtra(EXTRA_RAIN_TYPE)
                val next = RainmakerConfig(
                    rainType = if (typeStr != null) com.ambientflow.app.audio.RainType.fromId(typeStr) else cur.rainType,
                    rainEnabled = intent.getBooleanExtra(EXTRA_RM_RAIN_ON, cur.rainEnabled),
                    rainIntensity = intent.getFloatExtra(EXTRA_RM_RAIN_INT, cur.rainIntensity).coerceIn(0f, 1f),
                    windEnabled = intent.getBooleanExtra(EXTRA_RM_WIND_ON, cur.windEnabled),
                    windIntensity = intent.getFloatExtra(EXTRA_RM_WIND_INT, cur.windIntensity).coerceIn(0f, 1f),
                    thunderEnabled = intent.getBooleanExtra(EXTRA_RM_THUNDER_ON, cur.thunderEnabled),
                    thunderIntensity = intent.getFloatExtra(EXTRA_RM_THUNDER_INT, cur.thunderIntensity).coerceIn(0f, 1f)
                )
                setRainmakerConfig(next)
            }
            ACTION_SET_MIX_MODE -> {
                val enabled = intent.getBooleanExtra(EXTRA_ENABLED, true)
                setMixWithOtherApps(enabled)
            }
            ACTION_SET_BT_GUARD -> {
                val enabled = intent.getBooleanExtra(EXTRA_ENABLED, true)
                PlaybackStateStore.update { it.copy(pauseOnBluetoothDisconnect = enabled) }
            }
            ACTION_SET_CALL_GUARD -> {
                val enabled = intent.getBooleanExtra(EXTRA_ENABLED, true)
                PlaybackStateStore.update { it.copy(pauseDuringCalls = enabled) }
            }
            ACTION_SET_VOICE_DUCK -> {
                val duck = intent.getBooleanExtra(EXTRA_ENABLED, false)
                audioEngine.setVoiceDucking(duck)
            }
            ACTION_VOICE_QUERY -> {
                val query = intent.getStringExtra(EXTRA_VOICE_QUERY).orEmpty()
                if (query.isNotBlank()) handleVoiceQuery(query)
            }
            ACTION_NEXT -> cycleSound(+1)
            ACTION_PREV -> cycleSound(-1)
            ACTION_SET_SLEEP_TIMER -> {
                val minutes = intent.getIntExtra(EXTRA_MINUTES, -1)
                setSleepTimer(if (minutes > 0) minutes else null)
            }
            ACTION_LOAD_SCENE -> {
                val sceneId = intent.getStringExtra(EXTRA_SCENE_ID).orEmpty()
                if (sceneId.isNotBlank()) loadCustomScene(sceneId)
            }
            else -> {
                // System restarted START_STICKY service overnight (intent == null):
                // seamlessly resume audio if playback was active before the OS restart.
                if (PlaybackStateStore.state.value.isPlaying) {
                    promoteForegroundNotification()
                } else if (intent == null && PlaybackStateStore.shouldResumeAfterRestart()) {
                    PlaybackStateStore.recordPlaybackEvent(
                        "Resumed automatically at ${currentTimeLabel()} after system restart"
                    )
                    startPlayback()
                }
            }
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep foreground audio running cleanly even if the user swipes AmbientFlow from Recents
        if (PlaybackStateStore.state.value.isPlaying) {
            PlaybackStateStore.appendLog("App swiped from Recents — continuing playback")
            renewBoundedWakeLock()
            promoteForegroundNotification()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (PlaybackStateStore.state.value.isPlaying) {
            PlaybackStateStore.appendLog("Service stopped by system while playing [${describeDeviceContext()}]")
        }
        sleepTimerJob?.cancel()
        stopOvernightWatchdog()
        audioEngine.stop()
        releaseWakeLock()
        abandonExclusiveAudioFocus()
        unregisterBluetoothAndAudioMonitors()
        PlaybackStateStore.updateTransient { it.copy(isPlaying = false, rmsLevel = 0f, sleepTimerRemainingSec = null) }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun setupWakeLock() {
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AmbientFlow::PlaybackWakeLock").apply {
            setReferenceCounted(false)
        }
    }

    private fun renewBoundedWakeLock() {
        try {
            // Bounded 20-minute renewal driven by both the urgent-audio thread (~60s heartbeat)
            // and the watchdog coroutine avoids Samsung Device Care flagging indefinite wakelocks
            // while never expiring during Doze/overnight charging.
            wakeLock?.acquire(20 * 60 * 1000L)
        } catch (_: Throwable) {
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Throwable) {
        }
    }

    private fun startOvernightWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = serviceScope.launch {
            while (PlaybackStateStore.state.value.isPlaying) {
                delay(30_000L)
                if (!PlaybackStateStore.state.value.isPlaying) break

                renewBoundedWakeLock()
                audioEngine.setScreenInteractive(powerManager.isInteractive)

                // Auto-heal if the audio DSP thread ever stalled or exited unexpectedly
                if (!audioEngine.isHealthy()) {
                    PlaybackStateStore.appendLog("Watchdog restarted stalled audio engine")
                    promoteForegroundNotification()
                    syncEngineFromStore()
                    audioEngine.start()
                }
            }
        }
    }

    private fun stopOvernightWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = null
    }

    private fun currentTimeLabel(): String {
        val sdf = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault())
        return sdf.format(java.util.Date())
    }

    private fun describeDeviceContext(): String {
        val screen = if (powerManager.isInteractive) "ON" else "OFF"
        val locked = if (keyguardManager.isKeyguardLocked) "YES" else "NO"
        val chg = if (batteryManager?.isCharging == true) "YES" else "NO"
        val out = PlaybackStateStore.state.value.audioOutput
        val route = if (out.isBluetooth) "BT:${out.deviceName}" else out.deviceTypeLabel
        return "screen=$screen, locked=$locked, chg=$chg, out=$route"
    }

    private fun registerBluetoothAndAudioMonitors() {
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)

        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(becomingNoisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(becomingNoisyReceiver, filter)
        }
        noisyReceiverRegistered = true

        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenStateReceiver, screenFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenStateReceiver, screenFilter)
        }
        screenReceiverRegistered = true

        // Polite automatic pause/resume during active cellular phone calls on Android 12+ (Pixel 9 & S26).
        // Intentionally ignores transient MODE_IN_COMMUNICATION blips from background apps overnight.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val listener = AudioManager.OnModeChangedListener { mode ->
                val state = PlaybackStateStore.state.value
                if (!state.pauseDuringCalls) return@OnModeChangedListener
                val inCall = mode == AudioManager.MODE_IN_CALL ||
                    mode == AudioManager.MODE_RINGTONE
                if (inCall && state.isPlaying) {
                    pausedByCall = true
                    pausePlayback(
                        keepNotification = true,
                        preserveResumeIntent = true,
                        reason = "Paused for phone call"
                    )
                } else if (!inCall && pausedByCall) {
                    pausedByCall = false
                    startPlayback(reason = "Resumed after phone call")
                }
            }
            audioModeListener = listener
            audioManager.addOnModeChangedListener(ContextCompat.getMainExecutor(this), listener)
        }
    }

    private fun unregisterBluetoothAndAudioMonitors() {
        try {
            audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        } catch (_: Throwable) {
        }
        if (noisyReceiverRegistered) {
            try {
                unregisterReceiver(becomingNoisyReceiver)
            } catch (_: Throwable) {
            }
            noisyReceiverRegistered = false
        }
        if (screenReceiverRegistered) {
            try {
                unregisterReceiver(screenStateReceiver)
            } catch (_: Throwable) {
            }
            screenReceiverRegistered = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioModeListener?.let {
                try {
                    audioManager.removeOnModeChangedListener(it)
                } catch (_: Throwable) {
                }
            }
            audioModeListener = null
        }
    }

    private fun refreshAudioOutputInfo() {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val btLe = outputs.firstOrNull {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    it.type == AudioDeviceInfo.TYPE_BLE_BROADCAST
                )
        }
        val btA2dp = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_HEARING_AID ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        val wired = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }

        val info = when {
            btLe != null -> AudioOutputInfo(
                isBluetooth = true,
                deviceName = btLe.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth LE Audio",
                deviceTypeLabel = "Bluetooth LE Audio"
            )
            btA2dp != null -> AudioOutputInfo(
                isBluetooth = true,
                deviceName = btA2dp.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Audio",
                deviceTypeLabel = "Bluetooth Audio"
            )
            wired != null -> AudioOutputInfo(
                isBluetooth = false,
                deviceName = wired.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Wired Audio",
                deviceTypeLabel = "Wired"
            )
            else -> AudioOutputInfo(
                isBluetooth = false,
                deviceName = "Phone Speaker",
                deviceTypeLabel = "Speaker"
            )
        }

        wasBluetoothActive = info.isBluetooth
        PlaybackStateStore.updateTransient { it.copy(audioOutput = info) }
    }

    private fun syncEngineFromStore() {
        val s = PlaybackStateStore.state.value
        audioEngine.updateSoundMix(s.activeMix)
        audioEngine.setMasterVolume(s.masterVolume)
        audioEngine.setCricketSpeed(s.cricketSpeed)
        audioEngine.setCricketMix(s.cricketMix)
        audioEngine.setCustomNoiseVector(s.customNoiseX, s.customNoiseY)
        audioEngine.setAirplaneChimesEnabled(s.airplaneChimesEnabled)
        audioEngine.updateBrookLayers(
            brookOn = s.brookConfig.brookEnabled,
            brookLevel = s.brookConfig.brookIntensity,
            birdsOn = s.brookConfig.birdsEnabled,
            birdsLevel = s.brookConfig.birdsIntensity
        )
        audioEngine.updateRainmaker(
            rainType = s.rainmakerConfig.rainType,
            rainOn = s.rainmakerConfig.rainEnabled,
            rainLevel = s.rainmakerConfig.rainIntensity,
            windOn = s.rainmakerConfig.windEnabled,
            windLevel = s.rainmakerConfig.windIntensity,
            thunderOn = s.rainmakerConfig.thunderEnabled,
            thunderLevel = s.rainmakerConfig.thunderIntensity
        )
    }

    private fun startPlayback(reason: String? = null) {
        var state = PlaybackStateStore.state.value
        if (state.activeMix.isEmpty()) {
            val defaultMix = mapOf(AmbientSound.BLIZZARD to AmbientSound.BLIZZARD.defaultMixVolume)
            PlaybackStateStore.update { it.copy(activeMix = defaultMix) }
            state = PlaybackStateStore.state.value
        }

        PlaybackStateStore.setShouldBePlaying(true)
        PlaybackStateStore.updateTransient { it.copy(isPlaying = true) }

        // 1. Promote Foreground Service with MEDIA_PLAYBACK type BEFORE calling AudioTrack.play()
        //    so Android 15–17 Background Audio Hardening never suppresses background audio.
        promoteForegroundNotification()

        // 2. Acquire bounded WakeLock before spinning up the urgent-audio render thread.
        renewBoundedWakeLock()

        // 3. Audio focus (skip exclusive focus when mixing with other apps is enabled).
        if (!state.mixWithOtherApps) {
            requestExclusiveAudioFocus()
        } else {
            abandonExclusiveAudioFocus()
        }

        // 4. Sync DSP parameters & start AudioTrack streaming.
        syncEngineFromStore()
        audioEngine.setScreenInteractive(powerManager.isInteractive)
        audioEngine.start()
        startOvernightWatchdog()

        PlaybackStateStore.appendLog(reason ?: "Started: ${state.activeSummary}")
    }

    private fun pausePlayback(
        keepNotification: Boolean,
        preserveResumeIntent: Boolean = false,
        reason: String? = null
    ) {
        if (!reason.isNullOrBlank()) {
            PlaybackStateStore.appendLog(reason)
        }
        stopOvernightWatchdog()
        audioEngine.stop()
        releaseWakeLock()
        abandonExclusiveAudioFocus()

        if (!preserveResumeIntent) {
            PlaybackStateStore.setShouldBePlaying(false)
        }
        PlaybackStateStore.updateTransient { it.copy(isPlaying = false, rmsLevel = 0f) }

        if (keepNotification) {
            // Detach from foreground so the phone notification remains visible with a Start button
            // AND is 100% swipe-dismissible on both Pixel 9 and Samsung S26 One UI!
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
            postNotificationSafe(buildNotification(isPlaying = false))
        } else {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
        }
    }

    private fun dismissAndStopService(source: String = "notification") {
        PlaybackStateStore.appendLog("Dismissed ($source) [${describeDeviceContext()}]")
        sleepTimerJob?.cancel()
        stopOvernightWatchdog()
        audioEngine.stop()
        releaseWakeLock()
        abandonExclusiveAudioFocus()
        PlaybackStateStore.setShouldBePlaying(false)
        PlaybackStateStore.updateTransient {
            it.copy(isPlaying = false, rmsLevel = 0f, sleepTimerRemainingSec = null)
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
        stopSelf()
    }

    private fun playSolo(sound: AmbientSound) {
        val currentVol = PlaybackStateStore.state.value.activeMix[sound] ?: sound.defaultMixVolume
        PlaybackStateStore.update {
            it.copy(activeMix = mapOf(sound to currentVol))
        }
        syncEngineFromStore()
        if (!PlaybackStateStore.state.value.isPlaying) {
            startPlayback()
        } else {
            postNotificationSafe(buildNotification(isPlaying = true))
        }
    }

    private fun toggleSoundInMix(sound: AmbientSound) {
        val current = PlaybackStateStore.state.value.activeMix.toMutableMap()
        if (current.containsKey(sound)) {
            current.remove(sound)
        } else {
            current[sound] = sound.defaultMixVolume
        }
        PlaybackStateStore.update { it.copy(activeMix = current) }
        syncEngineFromStore()

        if (current.isEmpty()) {
            pausePlayback(keepNotification = true)
        } else if (!PlaybackStateStore.state.value.isPlaying) {
            startPlayback()
        } else {
            postNotificationSafe(buildNotification(isPlaying = true))
        }
    }

    private fun setSoundMixVolume(sound: AmbientSound, volume: Float) {
        val clamped = volume.coerceIn(0.05f, 1f)
        val current = PlaybackStateStore.state.value.activeMix.toMutableMap()
        current[sound] = clamped
        PlaybackStateStore.update { it.copy(activeMix = current) }
        audioEngine.updateSoundMix(current)
    }

    private fun setMasterVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        PlaybackStateStore.update { it.copy(masterVolume = clamped) }
        audioEngine.setMasterVolume(clamped)
        if (PlaybackStateStore.state.value.isPlaying) {
            postNotificationSafe(buildNotification(isPlaying = true))
        }
    }

    private fun setMixWithOtherApps(enabled: Boolean) {
        PlaybackStateStore.update { it.copy(mixWithOtherApps = enabled) }
        if (PlaybackStateStore.state.value.isPlaying) {
            if (enabled) {
                abandonExclusiveAudioFocus()
            } else {
                requestExclusiveAudioFocus()
            }
            postNotificationSafe(buildNotification(isPlaying = true))
        }
    }

    private fun cycleSound(step: Int) {
        val all = AmbientSound.entries
        val activeFirst = PlaybackStateStore.state.value.activeMix.keys.firstOrNull()
        val curIdx = if (activeFirst != null) all.indexOf(activeFirst) else 0
        val nextIdx = (curIdx + step + all.size) % all.size
        playSolo(all[nextIdx])
    }

    private fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            PlaybackStateStore.updateTransient { it.copy(sleepTimerRemainingSec = null) }
            return
        }
        var remaining = minutes * 60L
        PlaybackStateStore.updateTransient { it.copy(sleepTimerRemainingSec = remaining) }
        sleepTimerJob = serviceScope.launch {
            while (remaining > 0) {
                delay(1000L)
                remaining--
                PlaybackStateStore.updateTransient { it.copy(sleepTimerRemainingSec = remaining) }
            }
            PlaybackStateStore.updateTransient { it.copy(sleepTimerRemainingSec = null) }
            PlaybackStateStore.recordPlaybackEvent("Sleep timer finished at ${currentTimeLabel()}")
            pausePlayback(keepNotification = true)
        }
    }

    private fun setCricketSpeed(speed01: Float) {
        val clamped = speed01.coerceIn(0f, 1f)
        PlaybackStateStore.update { it.copy(cricketSpeed = clamped) }
        audioEngine.setCricketSpeed(clamped)
    }

    private fun setCricketMix(mix: com.ambientflow.app.audio.CricketMixPreset) {
        PlaybackStateStore.update { it.copy(cricketMix = mix) }
        audioEngine.setCricketMix(mix)
    }

    private fun setCustomNoiseVector(x: Float, y: Float) {
        val cx = x.coerceIn(0f, 1f)
        val cy = y.coerceIn(0f, 1f)
        PlaybackStateStore.update { it.copy(customNoiseX = cx, customNoiseY = cy) }
        audioEngine.setCustomNoiseVector(cx, cy)
    }

    private fun setAirplaneChimes(enabled: Boolean) {
        PlaybackStateStore.update { it.copy(airplaneChimesEnabled = enabled) }
        audioEngine.setAirplaneChimesEnabled(enabled)
    }

    private fun setBrookConfig(cfg: BrookConfig) {
        PlaybackStateStore.update { it.copy(brookConfig = cfg) }
        audioEngine.updateBrookLayers(
            brookOn = cfg.brookEnabled,
            brookLevel = cfg.brookIntensity,
            birdsOn = cfg.birdsEnabled,
            birdsLevel = cfg.birdsIntensity
        )
    }

    private fun setRainmakerConfig(cfg: RainmakerConfig) {
        PlaybackStateStore.update { it.copy(rainmakerConfig = cfg) }
        audioEngine.updateRainmaker(
            rainType = cfg.rainType,
            rainOn = cfg.rainEnabled,
            rainLevel = cfg.rainIntensity,
            windOn = cfg.windEnabled,
            windLevel = cfg.windIntensity,
            thunderOn = cfg.thunderEnabled,
            thunderLevel = cfg.thunderIntensity
        )
    }

    private fun loadCustomScene(sceneId: String) {
        val scene = PlaybackStateStore.applyCustomScene(sceneId) ?: return
        syncEngineFromStore()
        if (!PlaybackStateStore.state.value.isPlaying) {
            startPlayback(reason = "Loaded Custom Scene: ${scene.name}")
        } else {
            PlaybackStateStore.appendLog("Loaded Custom Scene: ${scene.name}")
            postNotificationSafe(buildNotification(isPlaying = true))
        }
    }

    private fun handleVoiceQuery(rawQuery: String) {
        when (val cmd = VoiceCommandParser.parse(rawQuery)) {
            is VoiceCommand.PlaySolo -> {
                playSolo(cmd.sound)
                setFeedback("Playing ${cmd.sound.displayName}")
            }
            is VoiceCommand.PlayCustomColor -> {
                setCustomNoiseVector(cmd.x, cmd.y)
                playSolo(AmbientSound.CUSTOM_NOISE)
                setFeedback("Playing ${cmd.label}")
            }
            is VoiceCommand.PlayRainType -> {
                val updated = PlaybackStateStore.state.value.rainmakerConfig.copy(
                    rainType = cmd.rainType,
                    rainEnabled = true
                )
                setRainmakerConfig(updated)
                playSolo(AmbientSound.RAINMAKER)
                setFeedback("Playing Rainmaker (${cmd.rainType.displayName})")
            }
            is VoiceCommand.PlayCricketMix -> {
                setCricketMix(cmd.mix)
                playSolo(AmbientSound.CRICKETS)
                setFeedback("Playing Crickets (${cmd.mix.displayName})")
            }
            is VoiceCommand.SetCricketSpeed -> {
                setCricketSpeed(cmd.speed01)
                val label = com.ambientflow.app.audio.CricketSpeedScale.label(cmd.speed01)
                setFeedback("Cricket speed: $label")
            }
            is VoiceCommand.AdjustCricketSpeed -> {
                val next = (PlaybackStateStore.state.value.cricketSpeed + cmd.delta01).coerceIn(0f, 1f)
                setCricketSpeed(next)
                val label = com.ambientflow.app.audio.CricketSpeedScale.label(next)
                setFeedback("Cricket speed: $label")
            }
            is VoiceCommand.AddSound -> {
                val map = PlaybackStateStore.state.value.activeMix.toMutableMap()
                map[cmd.sound] = map[cmd.sound] ?: cmd.sound.defaultMixVolume
                PlaybackStateStore.update { it.copy(activeMix = map) }
                syncEngineFromStore()
                if (!PlaybackStateStore.state.value.isPlaying) {
                    startPlayback()
                } else {
                    postNotificationSafe(buildNotification(isPlaying = true))
                }
                setFeedback("Added ${cmd.sound.displayName} to mix")
            }
            is VoiceCommand.RemoveSound -> {
                val map = PlaybackStateStore.state.value.activeMix.toMutableMap()
                map.remove(cmd.sound)
                PlaybackStateStore.update { it.copy(activeMix = map) }
                syncEngineFromStore()
                if (map.isEmpty()) {
                    pausePlayback(keepNotification = true)
                } else if (PlaybackStateStore.state.value.isPlaying) {
                    postNotificationSafe(buildNotification(isPlaying = true))
                }
                setFeedback("Removed ${cmd.sound.displayName}")
            }
            VoiceCommand.Stop -> {
                pausePlayback(keepNotification = true, reason = "Paused (voice command) [${describeDeviceContext()}]")
                setFeedback("Stopped playback")
            }
            VoiceCommand.Resume -> {
                startPlayback()
                setFeedback("Resumed ${PlaybackStateStore.state.value.activeSummary}")
            }
            VoiceCommand.NextSound -> {
                cycleSound(+1)
                setFeedback("Switched to ${PlaybackStateStore.state.value.activeSummary}")
            }
            VoiceCommand.PreviousSound -> {
                cycleSound(-1)
                setFeedback("Switched to ${PlaybackStateStore.state.value.activeSummary}")
            }
            is VoiceCommand.SetVolume -> {
                setMasterVolume(cmd.volume01)
                setFeedback("Background volume set to ${(cmd.volume01 * 100).toInt()}%")
            }
            is VoiceCommand.AdjustVolume -> {
                val next = (PlaybackStateStore.state.value.masterVolume + cmd.delta01).coerceIn(0f, 1f)
                setMasterVolume(next)
                setFeedback("Background volume ${(next * 100).toInt()}%")
            }
            is VoiceCommand.SetSleepTimer -> {
                setSleepTimer(cmd.minutes)
                setFeedback(
                    if (cmd.minutes != null) "Sleep timer set for ${cmd.minutes} min"
                    else "Sleep timer canceled"
                )
            }
            is VoiceCommand.Unrecognized -> {
                setFeedback("Didn't catch \"$rawQuery\" — try \"play blizzard\" or \"play white noise\"")
            }
        }
    }

    private fun setFeedback(msg: String) {
        PlaybackStateStore.updateTransient { it.copy(lastVoiceFeedback = msg) }
    }

    private fun requestExclusiveAudioFocus() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(audioFocusChangeListener, mainHandler)
            .build()
        audioFocusRequest = req
        audioManager.requestAudioFocus(req)
    }

    private fun abandonExclusiveAudioFocus() {
        audioFocusRequest?.let { req ->
            try {
                audioManager.abandonAudioFocusRequest(req)
            } catch (_: Throwable) {
            }
        }
        audioFocusRequest = null
    }

    private fun promoteForegroundNotification() {
        val notification = buildNotification(isPlaying = true)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )
    }

    private fun postNotificationSafe(notification: Notification) {
        try {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not yet granted; audio still plays cleanly
        }
    }

    private fun buildNotification(isPlaying: Boolean): Notification {
        val state = PlaybackStateStore.state.value

        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val togglePending = servicePendingIntent(
            12,
            if (isPlaying) ACTION_PAUSE else ACTION_START,
            foreground = !isPlaying
        )
        val nextPending = servicePendingIntent(13, ACTION_NEXT, foreground = true)
        val dismissPending = servicePendingIntent(14, ACTION_DISMISS, foreground = false)

        val statusLine = buildString {
            append(if (isPlaying) "Playing" else "Stopped • Tap Start or swipe to dismiss")
            if (isPlaying) {
                append(" • Vol ${(state.masterVolume * 100).toInt()}%")
                if (state.mixWithOtherApps) append(" • Mix On")
            }
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_waves)
            .setContentTitle(state.activeSummary)
            .setContentText(statusLine)
            .setContentIntent(openAppIntent)
            // Keep strictly local to the phone so watches/wearables never bridge or display
            // playback controls during sleep; standard notification stays out of wearable Media Controller.
            .setLocalOnly(true)
            .setOngoing(isPlaying)
            .setAutoCancel(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                if (isPlaying) R.drawable.ic_notif_stop else R.drawable.ic_notif_play,
                if (isPlaying) "Stop" else "Start",
                togglePending
            )
            .addAction(R.drawable.ic_notif_next, "Next", nextPending)
            .addAction(R.drawable.ic_notif_close, "Dismiss", dismissPending)

        if (!isPlaying) {
            builder.setDeleteIntent(dismissPending)
        }

        return builder.build()
    }

    private fun servicePendingIntent(
        requestCode: Int,
        action: String,
        foreground: Boolean = false
    ): PendingIntent {
        val intent = Intent(this, AmbientPlaybackService::class.java)
            .setAction(action)
            .putExtra(EXTRA_SOURCE, "notification")
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (foreground) {
            PendingIntent.getForegroundService(this, requestCode, intent, flags)
        } else {
            PendingIntent.getService(this, requestCode, intent, flags)
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "ambientflow_playback"
        const val NOTIFICATION_ID = 4041

        const val ACTION_START = "com.ambientflow.app.action.START"
        const val ACTION_PAUSE = "com.ambientflow.app.action.PAUSE"
        const val ACTION_TOGGLE = "com.ambientflow.app.action.TOGGLE"
        const val ACTION_DISMISS = "com.ambientflow.app.action.DISMISS"
        const val ACTION_PLAY_SOLO = "com.ambientflow.app.action.PLAY_SOLO"
        const val ACTION_TOGGLE_SOUND = "com.ambientflow.app.action.TOGGLE_SOUND"
        const val ACTION_SET_SOUND_VOLUME = "com.ambientflow.app.action.SET_SOUND_VOLUME"
        const val ACTION_SET_MASTER_VOLUME = "com.ambientflow.app.action.SET_MASTER_VOLUME"
        const val ACTION_SET_CRICKET_SPEED = "com.ambientflow.app.action.SET_CRICKET_SPEED"
        const val ACTION_SET_CRICKET_MIX = "com.ambientflow.app.action.SET_CRICKET_MIX"
        const val ACTION_SET_CUSTOM_NOISE_XY = "com.ambientflow.app.action.SET_CUSTOM_NOISE_XY"
        const val ACTION_SET_AIRPLANE_CHIMES = "com.ambientflow.app.action.SET_AIRPLANE_CHIMES"
        const val ACTION_UPDATE_BROOK_CONFIG = "com.ambientflow.app.action.UPDATE_BROOK_CONFIG"
        const val ACTION_UPDATE_RAINMAKER_CONFIG = "com.ambientflow.app.action.UPDATE_RAINMAKER_CONFIG"
        const val ACTION_SET_MIX_MODE = "com.ambientflow.app.action.SET_MIX_MODE"
        const val ACTION_SET_BT_GUARD = "com.ambientflow.app.action.SET_BT_GUARD"
        const val ACTION_SET_CALL_GUARD = "com.ambientflow.app.action.SET_CALL_GUARD"
        const val ACTION_SET_VOICE_DUCK = "com.ambientflow.app.action.SET_VOICE_DUCK"
        const val ACTION_VOICE_QUERY = "com.ambientflow.app.action.VOICE_QUERY"
        const val ACTION_NEXT = "com.ambientflow.app.action.NEXT"
        const val ACTION_PREV = "com.ambientflow.app.action.PREV"
        const val ACTION_SET_SLEEP_TIMER = "com.ambientflow.app.action.SET_SLEEP_TIMER"
        const val ACTION_LOAD_SCENE = "com.ambientflow.app.action.LOAD_SCENE"

        const val EXTRA_SOUND_ID = "extra_sound_id"
        const val EXTRA_SCENE_ID = "extra_scene_id"
        const val EXTRA_VOLUME = "extra_volume"
        const val EXTRA_SPEED = "extra_speed"
        const val EXTRA_CRICKET_MIX = "extra_cricket_mix"
        const val EXTRA_VECTOR_X = "extra_vector_x"
        const val EXTRA_VECTOR_Y = "extra_vector_y"
        const val EXTRA_BROOK_ON = "extra_brook_on"
        const val EXTRA_BROOK_INT = "extra_brook_int"
        const val EXTRA_BIRDS_ON = "extra_birds_on"
        const val EXTRA_BIRDS_INT = "extra_birds_int"
        const val EXTRA_RAIN_TYPE = "extra_rain_type"
        const val EXTRA_RM_RAIN_ON = "extra_rm_rain_on"
        const val EXTRA_RM_RAIN_INT = "extra_rm_rain_int"
        const val EXTRA_RM_WIND_ON = "extra_rm_wind_on"
        const val EXTRA_RM_WIND_INT = "extra_rm_wind_int"
        const val EXTRA_RM_THUNDER_ON = "extra_rm_thunder_on"
        const val EXTRA_RM_THUNDER_INT = "extra_rm_thunder_int"
        const val EXTRA_ENABLED = "extra_enabled"
        const val EXTRA_VOICE_QUERY = "extra_voice_query"
        const val EXTRA_MINUTES = "extra_minutes"
        const val EXTRA_SOURCE = "extra_source"

        fun sendAction(
            context: Context,
            action: String,
            promoteForeground: Boolean = false,
            extras: Intent.() -> Unit = {}
        ) {
            val intent = Intent(context, AmbientPlaybackService::class.java).apply {
                this.action = action
                extras()
            }
            if (promoteForeground) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
