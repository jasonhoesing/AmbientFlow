package com.ambientflow.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import com.ambientflow.app.R
import java.util.EnumMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Real-time stereo PCM audio engine backed by Android [AudioTrack] (`USAGE_MEDIA`).
 *
 * Seamlessly mixes both:
 * - Procedural real-time DSP soundscapes (Color Noise X-Y Vector Spectrum, Blizzard)
 * - Real CC0 stereo field recordings decoded asynchronously from `res/raw` OGG resources
 *   (Airplane Cabin + optional chimes, Babbling Brook + random 2-40s soft birds,
 *   Crickets with WSOLA pitch-preserving Speed control, Ocean Waves, and
 *   Rainmaker with selectable rain types + toggleable Rain/Wind/Thunder intensity sliders)
 */
class AmbientAudioEngine(
    context: Context? = null,
    private val sampleRate: Int = 48_000,
    private val onRmsLevel: ((Float) -> Unit)? = null,
    private val onAudioHeartbeat: (() -> Unit)? = null,
    private val onStreamRecovered: (() -> Unit)? = null
) {
    private val sampleRepo: AudioSampleRepository? = context?.let { AudioSampleRepository(it) }
    private val sampleLoader = Executors.newSingleThreadExecutor { r ->
        Thread(r, "AmbientFlow-SampleLoader").apply { isDaemon = true }
    }
    private val loadingSounds = ConcurrentHashMap.newKeySet<AmbientSound>()

    private val generators: EnumMap<AmbientSound, StereoSoundGenerator> =
        EnumMap(AmbientSound::class.java)

    private val targetSoundGains = FloatArray(AmbientSound.entries.size)
    private val currentSoundGains = FloatArray(AmbientSound.entries.size)

    @Volatile private var targetMasterVolume: Float = 0.75f
    @Volatile private var targetDuckMultiplier: Float = 1.0f
    @Volatile private var targetPlayGate: Float = 0.0f
    @Volatile private var screenInteractive: Boolean = true
    @Volatile private var lastWriteElapsedMs: Long = 0L

    private var currentMasterGain: Float = 0.0f
    private var currentDuckGain: Float = 1.0f
    private var currentPlayGate: Float = 0.0f

    private val running = AtomicBoolean(false)
    private var renderThread: Thread? = null
    private val stateLock = Any()

    init {
        AmbientSound.entries.forEach { sound ->
            generators[sound] = SoundGeneratorFactory.create(sound, sampleRate.toFloat())
        }
    }

    fun updateSoundMix(activeMix: Map<AmbientSound, Float>) {
        synchronized(stateLock) {
            AmbientSound.entries.forEach { sound ->
                val raw = activeMix[sound] ?: 0f
                targetSoundGains[sound.ordinal] = raw.coerceIn(0f, 1f)
            }
        }
        activeMix.keys.forEach { sound ->
            if (sound.usesRealSample) {
                ensureSampleLoadedAsync(sound)
            }
        }
    }

    fun setMasterVolume(linearVolume: Float) {
        targetMasterVolume = linearVolume.coerceIn(0f, 1f)
    }

    fun setVoiceDucking(ducked: Boolean) {
        targetDuckMultiplier = if (ducked) 0.12f else 1.0f
    }

    fun setScreenInteractive(interactive: Boolean) {
        screenInteractive = interactive
    }

    fun setCricketSpeed(speed01: Float) {
        (generators[AmbientSound.CRICKETS] as? CricketChorusGenerator)?.setSpeed(speed01)
    }

    fun setCricketMix(preset: CricketMixPreset) {
        (generators[AmbientSound.CRICKETS] as? CricketChorusGenerator)?.setMixPreset(preset)
    }

    fun setCustomNoiseVector(x: Float, y: Float) {
        (generators[AmbientSound.CUSTOM_NOISE] as? CustomNoiseGenerator)?.setVector(x, y)
    }

    fun setAirplaneChimesEnabled(enabled: Boolean) {
        (generators[AmbientSound.AIRPLANE] as? AirplaneCabinGenerator)?.setChimesEnabled(enabled)
    }

    fun updateBrookLayers(
        brookOn: Boolean,
        brookLevel: Float,
        birdsOn: Boolean,
        birdsLevel: Float
    ) {
        (generators[AmbientSound.BABBLING_BROOK] as? BabblingBrookGenerator)
            ?.updateLayers(brookOn, brookLevel, birdsOn, birdsLevel)
    }

    fun updateRainmaker(
        rainType: RainType,
        rainOn: Boolean,
        rainLevel: Float,
        windOn: Boolean,
        windLevel: Float,
        thunderOn: Boolean,
        thunderLevel: Float
    ) {
        (generators[AmbientSound.RAINMAKER] as? RainmakerGenerator)?.updateConfig(
            rainType = rainType,
            rainOn = rainOn,
            rainLevel = rainLevel,
            windOn = windOn,
            windLevel = windLevel,
            thunderOn = thunderOn,
            thunderLevel = thunderLevel
        )
    }

    fun start() {
        targetPlayGate = 1.0f
        val alive = renderThread?.isAlive == true
        if (running.compareAndSet(false, true) || !alive) {
            running.set(true)
            lastWriteElapsedMs = System.currentTimeMillis()
            val thread = Thread({ renderLoop() }, "AmbientFlow-AudioDSP")
            renderThread = thread
            thread.start()
        }
    }

    fun stop() {
        targetPlayGate = 0.0f
        if (running.compareAndSet(true, false)) {
            val t = renderThread
            renderThread = null
            try {
                t?.join(550)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    fun isRunning(): Boolean = running.get()

    /**
     * Returns true when the DSP render thread is alive and actively writing audio buffers.
     * Used by the service overnight watchdog to auto-recover from any OS audio-server stall.
     */
    fun isHealthy(): Boolean {
        if (!running.get()) return false
        val alive = renderThread?.isAlive == true
        if (!alive) return false
        val sinceLastWrite = System.currentTimeMillis() - lastWriteElapsedMs
        return sinceLastWrite < 6_000L
    }

    private fun ensureSampleLoadedAsync(sound: AmbientSound) {
        val repo = sampleRepo ?: return
        val gen = generators[sound] ?: return

        val alreadyLoaded = when (gen) {
            is PcmLoopSoundGenerator -> gen.isLoaded()
            is AirplaneCabinGenerator -> gen.isLoaded()
            is BabblingBrookGenerator -> gen.isLoaded()
            is CricketChorusGenerator -> gen.isLoaded()
            is RainmakerGenerator -> gen.isLoaded()
            else -> true
        }
        if (alreadyLoaded) return
        if (!loadingSounds.add(sound)) return

        sampleLoader.execute {
            try {
                when (sound) {
                    AmbientSound.AIRPLANE -> {
                        val planeGen = gen as? AirplaneCabinGenerator ?: return@execute
                        planeGen.setCabinPcm(repo.loadStereoPcm48k(R.raw.sample_airplane_cabin))
                        planeGen.setChimeClips(
                            listOf(
                                repo.loadStereoPcm48k(R.raw.sample_plane_chime_1),
                                repo.loadStereoPcm48k(R.raw.sample_plane_chime_2)
                            )
                        )
                    }
                    AmbientSound.BABBLING_BROOK -> {
                        val brookGen = gen as? BabblingBrookGenerator ?: return@execute
                        brookGen.setBrookPcm(repo.loadStereoPcm48k(R.raw.sample_brook))
                        brookGen.setBirdClips(
                            listOf(
                                repo.loadStereoPcm48k(R.raw.sample_bird_1),
                                repo.loadStereoPcm48k(R.raw.sample_bird_2),
                                repo.loadStereoPcm48k(R.raw.sample_bird_3),
                                repo.loadStereoPcm48k(R.raw.sample_bird_4),
                                repo.loadStereoPcm48k(R.raw.sample_bird_5)
                            )
                        )
                    }
                    AmbientSound.CRICKETS -> {
                        val cricketGen = gen as? CricketChorusGenerator ?: return@execute
                        cricketGen.setChirpSamples(
                            listOf(
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_01),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_02),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_03),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_04),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_05),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_06),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_07),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_08),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_09),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_10),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_11),
                                repo.loadStereoPcm48k(R.raw.sample_cricket_chirp_12)
                            )
                        )
                    }
                    AmbientSound.CAMPFIRE -> {
                        val pcm = repo.loadStereoPcm48k(R.raw.sample_campfire)
                        (gen as? PcmLoopSoundGenerator)?.setPcmData(pcm)
                    }
                    AmbientSound.OCEAN -> {
                        val pcm = repo.loadStereoPcm48k(R.raw.sample_ocean_waves)
                        (gen as? PcmLoopSoundGenerator)?.setPcmData(pcm)
                    }
                    AmbientSound.BOAT -> {
                        val pcm = repo.loadStereoPcm48k(R.raw.sample_boat_ride)
                        (gen as? PcmLoopSoundGenerator)?.setPcmData(pcm)
                    }
                    AmbientSound.CAR -> {
                        val pcm = repo.loadStereoPcm48k(R.raw.sample_car_ride)
                        (gen as? PcmLoopSoundGenerator)?.setPcmData(pcm)
                    }
                    AmbientSound.TRAIN -> {
                        val pcm = repo.loadStereoPcm48k(R.raw.sample_train_ride)
                        (gen as? PcmLoopSoundGenerator)?.setPcmData(pcm)
                    }
                    AmbientSound.RAINMAKER -> {
                        val rm = gen as? RainmakerGenerator ?: return@execute
                        rm.setRainPcm(RainType.SOFT_PATTER, repo.loadStereoPcm48k(R.raw.sample_soft_rain))
                        rm.setRainPcm(RainType.TIN_ROOF, repo.loadStereoPcm48k(R.raw.sample_tin_roof_rain))
                        rm.setRainPcm(RainType.FOREST, repo.loadStereoPcm48k(R.raw.sample_forest_rain))
                        rm.setWindPcm(repo.loadStereoPcm48k(R.raw.sample_storm_wind))
                        rm.setThunderClips(
                            listOf(
                                repo.loadStereoPcm48k(R.raw.sample_thunder_1),
                                repo.loadStereoPcm48k(R.raw.sample_thunder_2),
                                repo.loadStereoPcm48k(R.raw.sample_thunder_3),
                                repo.loadStereoPcm48k(R.raw.sample_thunder_4)
                            )
                        )
                    }
                    else -> Unit
                }
            } catch (_: Throwable) {
            } finally {
                loadingSounds.remove(sound)
            }
        }
    }

    private fun buildAudioTrack(): AudioTrack {
        val channelMask = AudioFormat.CHANNEL_OUT_STEREO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBufBytes = AudioTrack.getMinBufferSize(sampleRate, channelMask, encoding)
        val safeMinBuf = if (minBufBytes > 0) minBufBytes else (sampleRate * 4 * 120) / 1000
        // Standard uninterrupted 350ms streaming buffer (PERFORMANCE_MODE_NONE avoids
        // vendor deep-buffer standby timeouts while keeping playback rock-solid)
        val desiredBufBytes = (sampleRate * 4 * 350) / 1000
        val bufferBytes = max(safeMinBuf * 2, desiredBufBytes)

        // USAGE_GAME + CONTENT_TYPE_SONIFICATION routes identically over Bluetooth A2DP / LE Audio
        // and the Media volume stream while preventing Wear OS / Pixel Watch from detecting the
        // stream as music playback and popping up watch media/gesture controls.
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val audioFormat = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setChannelMask(channelMask)
            .setEncoding(encoding)
            .build()

        return AudioTrack.Builder()
            .setAudioAttributes(audioAttributes)
            .setAudioFormat(audioFormat)
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_NONE)
            .build()
    }

    private fun releaseTrackQuietly(track: AudioTrack?) {
        if (track == null) return
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
            }
            track.flush()
            track.stop()
        } catch (_: Throwable) {
        }
        try {
            track.release()
        } catch (_: Throwable) {
        }
    }

    private fun renderLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)

        val framesPerBlock = 2048 // ~42.6ms per block
        val blocksPerHeartbeat = 1400 // ~60s of actual rendered audio -> renews WakeLock right from DSP thread
        val floatMix = FloatArray(framesPerBlock * 2)
        val pcmOut = ShortArray(framesPerBlock * 2)
        val blockTargetGains = FloatArray(AmbientSound.entries.size)
        var trackBuildCount = 0

        try {
            // Self-healing outer loop: automatically recovers from AudioFlinger ERROR_DEAD_OBJECT,
            // Bluetooth codec renegotiation, or overnight Doze audio-server restarts.
            while (running.get() || currentPlayGate > 0.002f) {
                var track: AudioTrack? = null
                try {
                    track = buildAudioTrack()
                    track.play()
                    trackBuildCount++
                    if (trackBuildCount > 1) {
                        onStreamRecovered?.invoke()
                    }
                    lastWriteElapsedMs = System.currentTimeMillis()
                    var levelEmitCounter = 0
                    var heartbeatCounter = 0

                    while (running.get() || currentPlayGate > 0.002f) {
                        floatMix.fill(0f)

                        synchronized(stateLock) {
                            System.arraycopy(targetSoundGains, 0, blockTargetGains, 0, blockTargetGains.size)
                        }

                        for (sound in AmbientSound.entries) {
                            val idx = sound.ordinal
                            val target = blockTargetGains[idx]
                            val prev = currentSoundGains[idx]
                            val next = prev + (target - prev) * 0.25f
                            currentSoundGains[idx] = if (next < 0.0005f && target == 0f) 0f else next

                            if (currentSoundGains[idx] > 0.0005f) {
                                val gen = generators[sound] ?: continue
                                val gain = perceptualVolumeCurve(currentSoundGains[idx])
                                gen.mixInto(floatMix, framesPerBlock, gain)
                            }
                        }

                        val desiredMaster = perceptualVolumeCurve(targetMasterVolume)
                        val desiredDuck = targetDuckMultiplier
                        val desiredGate = if (running.get()) targetPlayGate else 0f

                        val startMaster = currentMasterGain
                        val startDuck = currentDuckGain
                        val startGate = currentPlayGate

                        val endMaster = startMaster + (desiredMaster - startMaster) * 0.28f
                        val endDuck = startDuck + (desiredDuck - startDuck) * 0.35f
                        val endGate = startGate + (desiredGate - startGate) * 0.35f

                        currentMasterGain = endMaster
                        currentDuckGain = endDuck
                        currentPlayGate = endGate

                        val invFrames = 1f / framesPerBlock.toFloat()
                        var sumSq = 0f

                        for (f in 0 until framesPerBlock) {
                            val t = f * invFrames
                            val gMaster = startMaster + (endMaster - startMaster) * t
                            val gDuck = startDuck + (endDuck - startDuck) * t
                            val gGate = startGate + (endGate - startGate) * t
                            val totalGain = gMaster * gDuck * gGate

                            val iL = f * 2
                            val iR = iL + 1
                            val sL = softClip(floatMix[iL] * totalGain)
                            val sR = softClip(floatMix[iR] * totalGain)

                            if (screenInteractive) {
                                sumSq += (sL * sL + sR * sR) * 0.5f
                            }

                            pcmOut[iL] = (sL.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
                            pcmOut[iR] = (sR.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
                        }

                        val written = track.write(pcmOut, 0, pcmOut.size, AudioTrack.WRITE_BLOCKING)
                        if (written <= 0 || track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                            // Dead or stopped audio track -> rebuild cleanly
                            currentPlayGate = 0f
                            break
                        }
                        lastWriteElapsedMs = System.currentTimeMillis()

                        // Renew bounded WakeLock directly from active audio thread (~every 60s),
                        // completely immune to main-thread Doze Handler coalescing!
                        heartbeatCounter++
                        if (heartbeatCounter >= blocksPerHeartbeat) {
                            heartbeatCounter = 0
                            onAudioHeartbeat?.invoke()
                        }

                        // Only emit RMS UI meter updates when screen is awake (zero allocations while locked!)
                        if (screenInteractive) {
                            levelEmitCounter++
                            if (levelEmitCounter >= 2) {
                                levelEmitCounter = 0
                                val rms = kotlin.math.sqrt((sumSq / framesPerBlock).toDouble()).toFloat()
                                onRmsLevel?.invoke(rms.coerceIn(0f, 1f))
                            }
                        }
                    }
                } catch (_: Throwable) {
                    currentPlayGate = 0f
                } finally {
                    releaseTrackQuietly(track)
                }

                // Brief backoff before recreating AudioTrack if still supposed to be playing
                if (running.get()) {
                    try {
                        Thread.sleep(150L)
                    } catch (_: InterruptedException) {
                        Thread.currentThread().interrupt()
                        break
                    }
                }
            }
        } finally {
            onRmsLevel?.invoke(0f)
            currentPlayGate = 0f
        }
    }
}
