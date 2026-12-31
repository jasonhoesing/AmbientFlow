package com.ambientflow.app.audio

import java.util.EnumMap
import kotlin.math.min

/**
 * Seamless infinite stereo PCM loop player for pre-mastered CC0 field recordings.
 * Supports asynchronous sample injection with click-free fade-in once decoded.
 */
class PcmLoopSoundGenerator(
    private val gainTrim: Float = 1.0f
) : StereoSoundGenerator {

    @Volatile private var pcmStereo: ShortArray? = null
    private var frameIndex = 0
    private var fadeInGain = 0f

    fun setPcmData(stereoPcm48k: ShortArray) {
        if (stereoPcm48k.size >= 4) {
            pcmStereo = stereoPcm48k
            fadeInGain = 0f
        }
    }

    fun isLoaded(): Boolean = pcmStereo != null

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        if (gain <= 0.0005f) return
        val data = pcmStereo ?: return
        val totalFrames = data.size / 2
        if (totalFrames <= 0) return

        val invScale = (gain * gainTrim) / 32768f
        var pos = frameIndex % totalFrames
        var fade = fadeInGain
        var outIdx = 0

        for (i in 0 until frameCount) {
            if (fade < 1f) {
                fade = min(1f, fade + 0.0004f)
            }
            val s = invScale * fade
            val srcIdx = pos * 2
            output[outIdx] += data[srcIdx] * s
            output[outIdx + 1] += data[srcIdx + 1] * s
            outIdx += 2
            pos++
            if (pos >= totalFrames) pos = 0
        }

        frameIndex = pos
        fadeInGain = fade
    }

    override fun reset() {
        frameIndex = 0
        fadeInGain = 0f
    }
}

/**
 * Reusable spatialized one-shot sample voice (used for randomized rolling thunder,
 * soft woodland bird chirps, and occasional airplane cabin chimes).
 */
internal class OneShotSampleVoice(sampleRate: Float) {
    var active = false
    private var clip: ShortArray? = null
    private var posFrames = 0.0
    private var speed = 1.0
    private var gainL = 0f
    private var gainR = 0f
    private val lpL = TptSvf(sampleRate)
    private val lpR = TptSvf(sampleRate)

    fun trigger(
        clipData: ShortArray,
        playbackSpeed: Double,
        volume: Float,
        pan: Float,
        distanceCutoffHz: Float
    ) {
        clip = clipData
        posFrames = 0.0
        speed = playbackSpeed
        val panR = 0.5f * (1f + pan.coerceIn(-0.85f, 0.85f))
        val panL = 1f - panR
        gainL = volume * (0.42f + 0.78f * panL)
        gainR = volume * (0.42f + 0.78f * panR)
        lpL.reset(); lpR.reset()
        lpL.setParams(distanceCutoffHz, 0.707f)
        lpR.setParams(distanceCutoffHz, 0.707f)
        active = true
    }

    fun mixInto(output: FloatArray, frameCount: Int, masterGain: Float) {
        val data = clip ?: return
        if (!active || masterGain <= 0.0005f) return
        val totalFrames = data.size / 2
        if (totalFrames < 2) {
            active = false
            return
        }

        val scaleL = (masterGain * gainL) / 32768f
        val scaleR = (masterGain * gainR) / 32768f
        var p = posFrames
        var outIdx = 0

        for (i in 0 until frameCount) {
            val i0 = p.toInt()
            if (i0 >= totalFrames - 1) {
                active = false
                break
            }
            val frac = (p - i0).toFloat()
            val rawL = data[i0 * 2] * (1f - frac) + data[(i0 + 1) * 2] * frac
            val rawR = data[i0 * 2 + 1] * (1f - frac) + data[(i0 + 1) * 2 + 1] * frac

            output[outIdx] += lpL.processLowPass(rawL) * scaleL
            output[outIdx + 1] += lpR.processLowPass(rawR) * scaleR
            outIdx += 2
            p += speed
        }
        posFrames = p
    }

    fun reset() {
        active = false
        clip = null
        posFrames = 0.0
        lpL.reset()
        lpR.reset()
    }
}

/**
 * Real-sample Airplane Cabin ambience with optional occasional overhead cabin chimes
 * (default OFF; when enabled, plays soft randomized Airbus/Boeing seatbelt chimes every 45-135s).
 */
class AirplaneCabinGenerator(
    private val sampleRate: Float = 48_000f
) : StereoSoundGenerator {

    private val cabinLoop = PcmLoopSoundGenerator(gainTrim = 1.0f)
    private val chimeVoice = OneShotSampleVoice(sampleRate)
    private val rng = FastRandom(0x4149524348494D45L)

    @Volatile private var chimeClips: List<ShortArray> = emptyList()
    @Volatile private var chimesEnabled: Boolean = false
    private var lastChimeEnabled = false
    private var samplesUntilNextChime = (70f * sampleRate).toInt()
    private var lastClipIdx = -1

    fun setCabinPcm(pcm: ShortArray) {
        cabinLoop.setPcmData(pcm)
    }

    fun setChimeClips(clips: List<ShortArray>) {
        chimeClips = clips.filter { it.size >= 4 }
    }

    fun setChimesEnabled(enabled: Boolean) {
        chimesEnabled = enabled
    }

    fun isLoaded(): Boolean = cabinLoop.isLoaded() && chimeClips.isNotEmpty()

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        cabinLoop.mixInto(output, frameCount, gain)

        val enabled = chimesEnabled
        if (enabled && !lastChimeEnabled) {
            // When user toggles chimes ON, play a subtle cabin chime ~6-10s later so they can hear it,
            // then switch to realistic occasional flight intervals (45-135s).
            samplesUntilNextChime = ((6f + rng.nextUnit() * 4f) * sampleRate).toInt()
        } else if (!enabled && lastChimeEnabled) {
            chimeVoice.reset()
        }
        lastChimeEnabled = enabled

        if (!enabled) return

        val clips = chimeClips
        if (clips.isNotEmpty()) {
            samplesUntilNextChime -= frameCount
            if (samplesUntilNextChime <= 0) {
                if (!chimeVoice.active) {
                    var idx = (rng.nextUnit() * clips.size).toInt().coerceIn(0, clips.size - 1)
                    if (clips.size > 1 && idx == lastClipIdx) {
                        idx = (idx + 1) % clips.size
                    }
                    lastClipIdx = idx
                    val pan = rng.nextBipolar() * 0.25f
                    chimeVoice.trigger(
                        clipData = clips[idx],
                        playbackSpeed = 1.0,
                        volume = 0.36f,
                        pan = pan,
                        distanceCutoffHz = 3400f
                    )
                }
                val nextDelaySec = 45f + rng.nextUnit() * 90f
                samplesUntilNextChime = (nextDelaySec * sampleRate).toInt()
            }
        }

        if (chimeVoice.active) {
            chimeVoice.mixInto(output, frameCount, gain)
        }
    }

    override fun reset() {
        cabinLoop.reset()
        chimeVoice.reset()
        lastChimeEnabled = false
        samplesUntilNextChime = (70f * sampleRate).toInt()
        lastClipIdx = -1
    }
}

/**
 * Real-sample Babbling Brook with toggleable Brook & Soft Birds layers.
 * Soft varied woodland bird chirps trigger at true random intervals between 2.0 and 40.0 seconds,
 * with spatial stereo placement, non-repeating songbird selection, and soft distance warmth.
 */
class BabblingBrookGenerator(
    private val sampleRate: Float = 48_000f
) : StereoSoundGenerator {

    private val brookLoop = PcmLoopSoundGenerator(gainTrim = 0.96f)
    private val birdVoices = arrayOf(OneShotSampleVoice(sampleRate), OneShotSampleVoice(sampleRate))
    private val rng = FastRandom(0x42524F4F4B424952L)

    @Volatile private var birdClips: List<ShortArray> = emptyList()
    @Volatile private var brookEnabled: Boolean = true
    @Volatile private var brookIntensity: Float = 0.80f
    @Volatile private var birdsEnabled: Boolean = true
    @Volatile private var birdsIntensity: Float = 0.65f

    private var smoothBrookGain = 0.80f
    private var smoothBirdsGain = 0.65f
    // First soft bird chirp arrives gently within 2.5 - 5.5s, then random 2.0 - 40.0s forever
    private var samplesUntilNextBird = ((2.5f + rng.nextUnit() * 3.0f) * sampleRate).toInt()
    private var lastBirdIdx = -1

    fun setBrookPcm(pcm: ShortArray) {
        brookLoop.setPcmData(pcm)
    }

    fun setBirdClips(clips: List<ShortArray>) {
        birdClips = clips.filter { it.size >= 4 }
    }

    fun updateLayers(
        brookOn: Boolean,
        brookLevel: Float,
        birdsOn: Boolean,
        birdsLevel: Float
    ) {
        brookEnabled = brookOn
        brookIntensity = brookLevel.coerceIn(0f, 1f)
        birdsEnabled = birdsOn
        birdsIntensity = birdsLevel.coerceIn(0f, 1f)
    }

    fun isLoaded(): Boolean = brookLoop.isLoaded() && birdClips.isNotEmpty()

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        val targetBrook = if (brookEnabled) brookIntensity else 0f
        val targetBirds = if (birdsEnabled) birdsIntensity else 0f
        smoothBrookGain += (targetBrook - smoothBrookGain) * 0.22f
        smoothBirdsGain += (targetBirds - smoothBirdsGain) * 0.22f

        if (smoothBrookGain > 0.001f) {
            brookLoop.mixInto(output, frameCount, gain * smoothBrookGain)
        }

        val clips = birdClips
        if (birdsEnabled && clips.isNotEmpty()) {
            samplesUntilNextBird -= frameCount
            if (samplesUntilNextBird <= 0) {
                triggerSoftBird(clips)
                // Random interval strictly between 2.0 and 40.0 seconds
                val nextDelaySec = 2.0f + rng.nextUnit() * 38.0f
                samplesUntilNextBird = (nextDelaySec * sampleRate).toInt()
            }
        }

        if (smoothBirdsGain > 0.001f) {
            for (v in birdVoices) {
                if (v.active) {
                    v.mixInto(output, frameCount, gain * smoothBirdsGain)
                }
            }
        } else if (!birdsEnabled) {
            birdVoices.forEach { if (it.active) it.reset() }
        }
    }

    private fun triggerSoftBird(clips: List<ShortArray>) {
        val voice = birdVoices.firstOrNull { !it.active } ?: return
        var idx = (rng.nextUnit() * clips.size).toInt().coerceIn(0, clips.size - 1)
        if (clips.size > 1 && idx == lastBirdIdx) {
            idx = (idx + 1 + (rng.nextUnit() * (clips.size - 1)).toInt()) % clips.size
        }
        lastBirdIdx = idx

        val pan = rng.nextBipolar() * 0.78f
        val distance01 = rng.nextUnit()
        val volume = 0.45f + (1f - distance01) * 0.45f
        val cutoffHz = 2800f + (1f - distance01) * 4800f
        val speed = 0.94 + rng.nextUnit().toDouble() * 0.12

        voice.trigger(
            clipData = clips[idx],
            playbackSpeed = speed,
            volume = volume,
            pan = pan,
            distanceCutoffHz = cutoffHz
        )
    }

    override fun reset() {
        brookLoop.reset()
        birdVoices.forEach { it.reset() }
        samplesUntilNextBird = ((2.5f + rng.nextUnit() * 3.0f) * sampleRate).toInt()
        lastBirdIdx = -1
    }
}

/**
 * Rainmaker customizable rain & storm builder combining real CC0 samples:
 * - Selectable Rain Type (Soft Patter, sheet-metal Tin Roof, Forest Rain) with smooth crossfades
 * - Independent layer toggles + intensity sliders for Rain, Wind, and Randomized Rolling Thunder
 */
class RainmakerGenerator(
    private val sampleRate: Float = 48_000f
) : StereoSoundGenerator {

    private val rainLoops: EnumMap<RainType, PcmLoopSoundGenerator> = EnumMap(RainType::class.java)
    private val rainTypeSmoothedGains = FloatArray(RainType.entries.size)
    private val windLoop = PcmLoopSoundGenerator(gainTrim = 0.72f)
    private val thunderVoices = arrayOf(OneShotSampleVoice(sampleRate), OneShotSampleVoice(sampleRate))
    private val rng = FastRandom(0x5241494E4D414B45L)

    @Volatile private var thunderClips: List<ShortArray> = emptyList()
    @Volatile private var activeRainType: RainType = RainType.SOFT_PATTER
    @Volatile private var rainEnabled: Boolean = true
    @Volatile private var rainIntensity: Float = 0.65f
    @Volatile private var windEnabled: Boolean = true
    @Volatile private var windIntensity: Float = 0.35f
    @Volatile private var thunderEnabled: Boolean = true
    @Volatile private var thunderIntensity: Float = 0.55f

    private var smoothWindGain = 0.35f
    private var smoothThunderGain = 0.55f
    private var samplesUntilNextThunder = (3.2f * sampleRate).toInt()
    private var lastThunderIdx = -1

    init {
        RainType.entries.forEach { type ->
            rainLoops[type] = PcmLoopSoundGenerator(gainTrim = 1.0f)
        }
    }

    fun setRainPcm(type: RainType, pcm: ShortArray) {
        rainLoops[type]?.setPcmData(pcm)
    }

    fun setWindPcm(pcm: ShortArray) {
        windLoop.setPcmData(pcm)
    }

    fun setThunderClips(clips: List<ShortArray>) {
        thunderClips = clips.filter { it.size >= 4 }
    }

    fun updateConfig(
        rainType: RainType,
        rainOn: Boolean,
        rainLevel: Float,
        windOn: Boolean,
        windLevel: Float,
        thunderOn: Boolean,
        thunderLevel: Float
    ) {
        activeRainType = rainType
        rainEnabled = rainOn
        rainIntensity = rainLevel.coerceIn(0f, 1f)
        windEnabled = windOn
        windIntensity = windLevel.coerceIn(0f, 1f)
        thunderEnabled = thunderOn
        thunderIntensity = thunderLevel.coerceIn(0f, 1f)
    }

    fun isLoaded(): Boolean =
        RainType.entries.all { rainLoops[it]?.isLoaded() == true } &&
            windLoop.isLoaded() &&
            thunderClips.isNotEmpty()

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        // 1. Rain layer (smoothly crossfades between Soft Patter / Tin Roof / Forest Rain)
        val selectedType = activeRainType
        val rainLevel = if (rainEnabled) rainIntensity else 0f
        for (type in RainType.entries) {
            val idx = type.ordinal
            val target = if (type == selectedType) rainLevel else 0f
            val prev = rainTypeSmoothedGains[idx]
            val next = prev + (target - prev) * 0.22f
            rainTypeSmoothedGains[idx] = if (next < 0.0005f && target == 0f) 0f else next
            if (rainTypeSmoothedGains[idx] > 0.0005f) {
                rainLoops[type]?.mixInto(output, frameCount, gain * rainTypeSmoothedGains[idx])
            }
        }

        // 2. Wind layer
        val targetWind = if (windEnabled) windIntensity else 0f
        smoothWindGain += (targetWind - smoothWindGain) * 0.22f
        if (smoothWindGain > 0.001f) {
            windLoop.mixInto(output, frameCount, gain * smoothWindGain)
        }

        // 3. Randomized Rolling Thunder layer
        val targetThunder = if (thunderEnabled) thunderIntensity else 0f
        smoothThunderGain += (targetThunder - smoothThunderGain) * 0.22f

        val clips = thunderClips
        if (thunderEnabled && thunderIntensity > 0.02f && clips.isNotEmpty()) {
            samplesUntilNextThunder -= frameCount
            if (samplesUntilNextThunder <= 0) {
                triggerRandomThunder(clips, thunderIntensity)
                // More intense thunder rolls slightly more often (6-18s at high, 12-28s at low)
                val minSec = 12f - 6f * thunderIntensity
                val spanSec = 16f - 4f * thunderIntensity
                val nextDelaySec = minSec + rng.nextUnit() * spanSec
                samplesUntilNextThunder = (nextDelaySec * sampleRate).toInt()
            }
        }

        if (smoothThunderGain > 0.001f) {
            for (v in thunderVoices) {
                if (v.active) {
                    v.mixInto(output, frameCount, gain * smoothThunderGain)
                }
            }
        } else if (!thunderEnabled) {
            thunderVoices.forEach { if (it.active) it.reset() }
        }
    }

    private fun triggerRandomThunder(clips: List<ShortArray>, intensity: Float) {
        val voice = thunderVoices.firstOrNull { !it.active } ?: return
        var idx = (rng.nextUnit() * clips.size).toInt().coerceIn(0, clips.size - 1)
        if (clips.size > 1 && idx == lastThunderIdx) {
            idx = (idx + 1 + (rng.nextUnit() * (clips.size - 1)).toInt()) % clips.size
        }
        lastThunderIdx = idx

        val pan = rng.nextBipolar() * 0.72f
        val distance01 = rng.nextUnit()
        val volume = (0.48f + (1f - distance01) * 0.50f) * (0.75f + 0.35f * intensity)
        val cutoffHz = 480f + (1f - distance01) * (1800f + 1200f * intensity)
        val speed = 0.90 + rng.nextUnit().toDouble() * 0.16

        voice.trigger(
            clipData = clips[idx],
            playbackSpeed = speed,
            volume = volume,
            pan = pan,
            distanceCutoffHz = cutoffHz
        )
    }

    override fun reset() {
        rainLoops.values.forEach { it.reset() }
        rainTypeSmoothedGains.fill(0f)
        windLoop.reset()
        thunderVoices.forEach { it.reset() }
        samplesUntilNextThunder = (3.2f * sampleRate).toInt()
        lastThunderIdx = -1
    }
}

/**
 * Bit-accurate 1.0x real-sample stereo chirp player with sub-block sample-accurate start offset
 * and optional distance warmth low-pass. Never alters sample playback speed or pitch.
 */
private class UnityRateChirpPlayer {
    var active = false
    private var clip: ShortArray? = null
    private var posFrame = 0
    private var startDelayFrames = 0
    private var gainL = 0f
    private var gainR = 0f
    private var lpAlpha = 1f
    private var lpStateL = 0f
    private var lpStateR = 0f

    fun trigger(
        clipData: ShortArray,
        volume: Float,
        pan: Float,
        distanceAlpha: Float,
        offsetFrames: Int = 0
    ) {
        clip = clipData
        posFrame = 0
        startDelayFrames = offsetFrames.coerceAtLeast(0)
        val panR = 0.5f * (1f + pan.coerceIn(-0.95f, 0.95f))
        val panL = 1f - panR
        gainL = volume * (0.28f + 0.92f * panL)
        gainR = volume * (0.28f + 0.92f * panR)
        lpAlpha = distanceAlpha.coerceIn(0.25f, 1.0f)
        lpStateL = 0f
        lpStateR = 0f
        active = true
    }

    fun mixInto(output: FloatArray, frameCount: Int, masterGain: Float) {
        val data = clip ?: return
        if (!active || masterGain <= 0.0005f) return
        val totalFrames = data.size / 2
        if (totalFrames <= 0) {
            active = false
            return
        }

        val skip = if (startDelayFrames > 0) {
            if (startDelayFrames >= frameCount) {
                startDelayFrames -= frameCount
                return
            }
            val d = startDelayFrames
            startDelayFrames = 0
            d
        } else {
            0
        }

        val scaleL = (masterGain * gainL) / 32768f
        val scaleR = (masterGain * gainR) / 32768f
        val alpha = lpAlpha
        var p = posFrame
        var sL = lpStateL
        var sR = lpStateR
        var outIdx = skip * 2

        if (alpha >= 0.99f) {
            // Foreground close cricket: completely transparent 1:1 original sample playback
            for (i in skip until frameCount) {
                if (p >= totalFrames) {
                    active = false
                    break
                }
                val src = p * 2
                output[outIdx] += data[src] * scaleL
                output[outIdx + 1] += data[src + 1] * scaleR
                outIdx += 2
                p++
            }
        } else {
            // Mid/distant cricket: gentle 1-pole air-absorption warmth at exact 1.0x sample speed
            for (i in skip until frameCount) {
                if (p >= totalFrames) {
                    active = false
                    break
                }
                val src = p * 2
                sL += alpha * (data[src].toFloat() - sL)
                sR += alpha * (data[src + 1].toFloat() - sR)
                output[outIdx] += sL * scaleL
                output[outIdx + 1] += sR * scaleR
                outIdx += 2
                p++
            }
        }

        posFrame = p
        lpStateL = sL
        lpStateR = sR
    }

    fun reset() {
        active = false
        clip = null
        posFrame = 0
        startDelayFrames = 0
        lpStateL = 0f
        lpStateR = 0f
    }
}

/**
 * Real-sample MIDI-style polyphonic Cricket Chorus generator (1, 4, 16, or 32 voices).
 *
 * Uses ONLY real CC0 field-recorded individual cricket chirp samples played at exact 1.0x native
 * speed (zero waveform time-stretching or pitch shifting). Adjusting the Speed slider accelerates
 * or relaxes the rhythmic trigger tempo smoothly within natural biological Dolbear's Law limits.
 *
 * Group mixes (4, 16, 32 voices) add a natural 1/8s to 1/4s (125-250ms) inter-chirp spread and
 * foreground collision stagger so overlapping crickets breathe spaciously with zero clicks or clumping.
 */
class CricketChorusGenerator(
    private val sampleRate: Float = 48_000f,
    private val gainTrim: Float = 1.0f
) : StereoSoundGenerator {

    private class CricketVoice(
        val index: Int,
        val bankIndex: Int,
        val pan: Float,
        val baseGain: Float,
        val distanceAlpha: Float,
        val tempoRatio: Float,
        val initialPhase: Double
    ) {
        val playerA = UnityRateChirpPlayer()
        val playerB = UnityRateChirpPlayer()
        val playerC = UnityRateChirpPlayer()
        var phase: Double = initialPhase
        var jitterRatio: Float = 1.0f
        var groupSpreadSec: Float = 0.125f + ((index * 37) % 100) * 0.00125f
        var staggerCooldownSamples: Int = 0
        var activeGain: Float = 0f
        var lastClipIdx: Int = -1
        var chirpsUntilBreath: Int = 10 + (index * 5) % 14
        var breathCyclesRemaining: Int = 0

        fun trigger(clip: ShortArray, volumeScale: Float, offsetFrames: Int) {
            val vol = baseGain * volumeScale
            // Never abruptly steal an active player (prevents mid-waveform click artifacts)
            val slot = when {
                !playerA.active -> playerA
                !playerB.active -> playerB
                !playerC.active -> playerC
                else -> return
            }
            slot.trigger(clip, vol, pan, distanceAlpha, offsetFrames)
        }

        fun mixInto(output: FloatArray, frameCount: Int, masterGain: Float) {
            val g = masterGain * activeGain
            if (g <= 0.0005f) return
            if (playerA.active) playerA.mixInto(output, frameCount, g)
            if (playerB.active) playerB.mixInto(output, frameCount, g)
            if (playerC.active) playerC.mixInto(output, frameCount, g)
        }

        fun reset() {
            playerA.reset()
            playerB.reset()
            playerC.reset()
            phase = initialPhase
            jitterRatio = 1.0f
            groupSpreadSec = 0.125f + ((index * 37) % 100) * 0.00125f
            staggerCooldownSamples = 0
            activeGain = 0f
            lastClipIdx = -1
            chirpsUntilBreath = 10 + (index * 5) % 14
            breathCyclesRemaining = 0
        }
    }

    private val rng = FastRandom(0x435249434B455432L)
    @Volatile private var chirpSamples: List<ShortArray> = emptyList()
    @Volatile private var targetSpeed01: Float = 0.50f
    @Volatile private var targetMixPreset: CricketMixPreset = CricketMixPreset.FEW

    private var smoothedSpeed01: Float = 0.50f
    private var smoothedMixGain: Float = mixCompensationGain(CricketMixPreset.FEW.voiceCount)
    private var samplesSinceLastForegroundTrigger: Int = (sampleRate * 1.0f).toInt()

    private val voices: Array<CricketVoice> = Array(32) { i ->
        when (i) {
            // Voice 0: Iconic lone close field cricket (bank 0 = 4 consecutive chirps of #587366)
            0 -> CricketVoice(
                index = 0,
                bankIndex = 0,
                pan = 0.08f,
                baseGain = 1.00f,
                distanceAlpha = 1.00f,
                tempoRatio = 1.00f,
                initialPhase = 0.90
            )
            // Voices 1..3: Distinct companions for the "A Few (4)" mix
            1 -> CricketVoice(
                index = 1,
                bankIndex = 1,
                pan = -0.70f,
                baseGain = 0.84f,
                distanceAlpha = 0.88f,
                tempoRatio = 0.94f,
                initialPhase = 0.62
            )
            2 -> CricketVoice(
                index = 2,
                bankIndex = 2,
                pan = 0.66f,
                baseGain = 0.82f,
                distanceAlpha = 0.84f,
                tempoRatio = 1.05f,
                initialPhase = 0.36
            )
            3 -> CricketVoice(
                index = 3,
                bankIndex = 0,
                pan = -0.26f,
                baseGain = 0.72f,
                distanceAlpha = 0.66f,
                tempoRatio = 0.97f,
                initialPhase = 0.12
            )
            else -> {
                // Golden-ratio placement across stereo field, depth & natural tempo
                val frac = ((i * 0.61803398875) % 1.0).toFloat()
                val frac2 = (((i + 7) * 0.38196601125) % 1.0).toFloat()
                val isFarField = i >= 16
                val panSpread = if (isFarField) 0.94f else 0.86f
                val pan = (frac * 2f - 1f) * panSpread
                val depthGain = if (isFarField) {
                    0.30f + frac2 * 0.28f
                } else {
                    0.46f + frac2 * 0.34f
                }
                val distAlpha = if (isFarField) {
                    0.32f + frac2 * 0.28f
                } else {
                    0.50f + frac2 * 0.36f
                }
                val tempoRatio = 0.87f + (((i * 11) % 17) / 16f) * 0.26f
                val initPhase = ((i * 0.61803398875 + 0.13) % 1.0)
                CricketVoice(
                    index = i,
                    bankIndex = i % 3,
                    pan = pan,
                    baseGain = depthGain,
                    distanceAlpha = distAlpha,
                    tempoRatio = tempoRatio,
                    initialPhase = initPhase
                )
            }
        }
    }

    fun setChirpSamples(clips: List<ShortArray>) {
        chirpSamples = clips.filter { it.size >= 4 }
    }

    fun isLoaded(): Boolean = chirpSamples.isNotEmpty()

    fun setSpeed(speed01: Float) {
        targetSpeed01 = speed01.coerceIn(0f, 1f)
    }

    fun setMixPreset(preset: CricketMixPreset) {
        targetMixPreset = preset
    }

    fun activeVoiceCount(): Int = targetMixPreset.voiceCount

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        val clips = chirpSamples
        if (clips.isEmpty() || gain <= 0.0005f) return

        smoothedSpeed01 += (targetSpeed01 - smoothedSpeed01) * 0.20f
        val activeCount = targetMixPreset.voiceCount
        val isGroupMix = activeCount > 1
        val targetMixGain = mixCompensationGain(activeCount)
        smoothedMixGain += (targetMixGain - smoothedMixGain) * 0.14f

        val baseRateHz = CricketSpeedScale.chirpsPerSecond(smoothedSpeed01)
        val dtSec = frameCount.toDouble() / sampleRate.toDouble()
        val masterScale = gain * gainTrim * smoothedMixGain
        val minFgSpreadSamples = (0.140f * sampleRate).toInt() // >= ~1/7s separation on foreground voices

        samplesSinceLastForegroundTrigger = (samplesSinceLastForegroundTrigger + frameCount).coerceAtMost(sampleRate.toInt() * 10)

        for (v in voices) {
            val isEnabled = v.index < activeCount
            val targetVoiceGain = if (isEnabled) 1f else 0f
            v.activeGain += (targetVoiceGain - v.activeGain) * 0.18f
            if (!isEnabled && v.activeGain < 0.001f) {
                v.activeGain = 0f
                if (v.playerA.active) v.playerA.reset()
                if (v.playerB.active) v.playerB.reset()
                if (v.playerC.active) v.playerC.reset()
                continue
            }

            if (isEnabled) {
                if (v.staggerCooldownSamples > 0) {
                    v.staggerCooldownSamples -= frameCount
                }

                // Compute natural inter-chirp period; group mixes add an organic 125-250ms spread
                // (1/8s to 1/4s) so overlapping voices breathe clearly rather than clumping.
                val rawHz = (baseRateHz * v.tempoRatio * v.jitterRatio)
                    .coerceIn(CricketSpeedScale.MIN_NATURAL_HZ, CricketSpeedScale.MAX_NATURAL_HZ)
                val basePeriodSec = 1.0 / rawHz.toDouble()
                val spreadAdditionSec = if (isGroupMix) v.groupSpreadSec.toDouble() else 0.0
                val effectiveRateHz = 1.0 / (basePeriodSec + spreadAdditionSec)

                val prevPhase = v.phase
                v.phase += dtSec * effectiveRateHz

                if (v.phase >= 1.0 && v.staggerCooldownSamples <= 0) {
                    // Foreground anti-clumping guard in group mixes: if another foreground cricket
                    // just triggered within 140ms, gently defer this voice by 125-250ms (1/8-1/4s)
                    if (isGroupMix && v.index < 4 && samplesSinceLastForegroundTrigger < minFgSpreadSamples) {
                        val deferSec = 0.125f + rng.nextUnit() * 0.125f
                        v.staggerCooldownSamples = (deferSec * sampleRate).toInt()
                        v.phase = 0.999
                    } else {
                        // Compute exact sub-block trigger sample offset for zero block-boundary jitter
                        val fracIntoBlock = if (v.phase > prevPhase) {
                            ((1.0 - prevPhase) / (v.phase - prevPhase)).coerceIn(0.0, 0.999)
                        } else {
                            0.0
                        }
                        val offsetFrames = (fracIntoBlock * frameCount).toInt().coerceIn(0, frameCount - 1)

                        v.phase -= 1.0
                        if (v.phase >= 1.0) v.phase %= 1.0

                        // Refresh natural jitter and 125-250ms (1/8s to 1/4s) group spread for next cycle
                        val jitterSpan = if (v.index == 0) 0.035f else 0.065f
                        v.jitterRatio = 1f + rng.nextBipolar() * jitterSpan
                        v.groupSpreadSec = 0.125f + rng.nextUnit() * 0.125f

                        // Background chorus/field voices occasionally pause 2-4 beats to breathe naturally
                        if (v.index >= 4 && v.breathCyclesRemaining > 0) {
                            v.breathCyclesRemaining--
                        } else {
                            val clip = pickClipForVoice(v, clips)
                            val dynVol = 0.90f + rng.nextUnit() * 0.16f
                            v.trigger(clip, dynVol, offsetFrames)
                            if (v.index < 4) {
                                samplesSinceLastForegroundTrigger = frameCount - offsetFrames
                            }

                            if (v.index >= 4) {
                                v.chirpsUntilBreath--
                                if (v.chirpsUntilBreath <= 0) {
                                    v.breathCyclesRemaining = 2 + (rng.nextUnit() * 3f).toInt()
                                    v.chirpsUntilBreath = 10 + (rng.nextUnit() * 16f).toInt()
                                }
                            }
                        }
                    }
                }
            }

            v.mixInto(output, frameCount, masterScale)
        }
    }

    private fun pickClipForVoice(voice: CricketVoice, clips: List<ShortArray>): ShortArray {
        val total = clips.size
        // When full 12-clip bank is loaded (3 banks of 4), keep each voice on its own real insect's bank
        val bankStart: Int
        val bankLen: Int
        if (total >= 12) {
            bankStart = (voice.bankIndex % 3) * 4
            bankLen = 4
        } else {
            bankStart = 0
            bankLen = total
        }

        var localIdx = (rng.nextUnit() * bankLen).toInt().coerceIn(0, bankLen - 1)
        if (bankLen > 1 && localIdx == voice.lastClipIdx) {
            localIdx = (localIdx + 1) % bankLen
        }
        voice.lastClipIdx = localIdx
        return clips[(bankStart + localIdx) % total]
    }

    override fun reset() {
        voices.forEach { it.reset() }
        smoothedSpeed01 = targetSpeed01
        smoothedMixGain = mixCompensationGain(targetMixPreset.voiceCount)
        samplesSinceLastForegroundTrigger = (sampleRate * 1.0f).toInt()
    }

    companion object {
        private fun mixCompensationGain(voiceCount: Int): Float {
            val n = voiceCount.coerceAtLeast(1).toDouble()
            return (1.22 / Math.pow(n, 0.36)).toFloat()
        }
    }
}
