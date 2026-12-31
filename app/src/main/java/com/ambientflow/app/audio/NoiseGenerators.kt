package com.ambientflow.app.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan

/**
 * Real-time procedural stereo ambient sound generator interface.
 * Produces endless, seamlessly continuous stereo samples with zero loop seams.
 */
interface StereoSoundGenerator {
    /**
     * Adds [frameCount] stereo frames (scaled by [gain]) into interleaved [output] buffer
     * (length >= frameCount * 2).
     */
    fun mixInto(output: FloatArray, frameCount: Int, gain: Float)
    fun reset()
}

/**
 * Allocation-free fast XorShift64* PRNG for audio-thread safety.
 */
internal class FastRandom(seed: Long) {
    private var state: Long = if (seed == 0L) 0x5E3779B97F4A7C15L else seed

    fun nextLong(): Long {
        var x = state
        x = x xor (x ushr 12)
        x = x xor (x shl 25)
        x = x xor (x ushr 27)
        state = x
        return x * 0x2545F4914F6CDD1DL
    }

    /** Uniform float in [-1.0, 1.0]. */
    fun nextBipolar(): Float {
        val bits = (nextLong() ushr 40).toInt()
        return (bits / 8388608.0f) - 1.0f
    }

    /** Uniform float in [0.0, 1.0]. */
    fun nextUnit(): Float {
        val bits = (nextLong() ushr 40).toInt()
        return bits / 16777216.0f
    }
}

/**
 * Zero-delay-feedback (TPT) State-Variable Filter (Cytomic topology).
 * Remains strictly stable under continuous cutoff modulation.
 */
internal class TptSvf(private val sampleRate: Float) {
    private var ic1eq = 0f
    private var ic2eq = 0f
    private var g = 0.1f
    private var k = 1.0f
    private var a1 = 0f
    private var a2 = 0f
    private var a3 = 0f

    init {
        setParams(1000f, 0.707f)
    }

    fun setParams(cutoffHz: Float, q: Float) {
        val clampedFc = cutoffHz.coerceIn(20f, sampleRate * 0.45f)
        val clampedQ = q.coerceIn(0.5f, 48f)
        g = tan(PI.toFloat() * clampedFc / sampleRate)
        k = 1f / clampedQ
        a1 = 1f / (1f + g * (g + k))
        a2 = g * a1
        a3 = g * a2
    }

    fun processLowPass(v0: Float): Float {
        val v3 = v0 - ic2eq
        val v1 = a1 * ic1eq + a2 * v3
        val v2 = ic2eq + a2 * ic1eq + a3 * v3
        ic1eq = 2f * v1 - ic1eq
        ic2eq = 2f * v2 - ic2eq
        return v2
    }

    fun processBandPass(v0: Float): Float {
        val v3 = v0 - ic2eq
        val v1 = a1 * ic1eq + a2 * v3
        val v2 = ic2eq + a2 * ic1eq + a3 * v3
        ic1eq = 2f * v1 - ic1eq
        ic2eq = 2f * v2 - ic2eq
        return v1
    }

    fun processHighPass(v0: Float): Float {
        val v3 = v0 - ic2eq
        val v1 = a1 * ic1eq + a2 * v3
        val v2 = ic2eq + a2 * ic1eq + a3 * v3
        ic1eq = 2f * v1 - ic1eq
        ic2eq = 2f * v2 - ic2eq
        return v0 - k * v1 - v2
    }

    fun reset() {
        ic1eq = 0f
        ic2eq = 0f
    }
}

/**
 * Paul Kellet 7-stage accurate Pink Noise (-3 dB/octave) generator.
 */
internal class PinkNoiseState(seed: Long) {
    private val rng = FastRandom(seed)
    private var b0 = 0f
    private var b1 = 0f
    private var b2 = 0f
    private var b3 = 0f
    private var b4 = 0f
    private var b5 = 0f
    private var b6 = 0f

    fun nextSample(): Float {
        val white = rng.nextBipolar()
        b0 = 0.99886f * b0 + white * 0.0555179f
        b1 = 0.99332f * b1 + white * 0.0750759f
        b2 = 0.96900f * b2 + white * 0.1538520f
        b3 = 0.86650f * b3 + white * 0.3104856f
        b4 = 0.55000f * b4 + white * 0.5329522f
        b5 = -0.7616f * b5 - white * 0.0168980f
        val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362f
        b6 = white * 0.115926f
        return pink * 0.11f
    }

    fun reset() {
        b0 = 0f; b1 = 0f; b2 = 0f; b3 = 0f; b4 = 0f; b5 = 0f; b6 = 0f
    }
}

/**
 * Integrated stereo-ready Brown (Red, -6 dB/octave) noise with DC blocker.
 */
internal class BrownNoiseState(seed: Long, sampleRate: Float) {
    private val rng = FastRandom(seed)
    private var lastOut = 0f
    private var dcPrevIn = 0f
    private var dcPrevOut = 0f
    private val leak = 1f - (18f * 2f * PI.toFloat() / sampleRate).coerceIn(0.0005f, 0.05f)
    private val step = 0.042f * (48000f / sampleRate).pow(0.5f)

    fun nextSample(): Float {
        val white = rng.nextBipolar()
        lastOut = (lastOut * leak) + (white * step)
        if (lastOut > 1.2f) lastOut = 1.2f else if (lastOut < -1.2f) lastOut = -1.2f
        val y = lastOut - dcPrevIn + 0.9978f * dcPrevOut
        dcPrevIn = lastOut
        dcPrevOut = y
        return y * 1.45f
    }

    fun reset() {
        lastOut = 0f
        dcPrevIn = 0f
        dcPrevOut = 0f
    }
}

/**
 * Smooth uncorrelated stereo White Noise with gentle ultrasonic/harshness softening (>13.5 kHz).
 */
class WhiteNoiseGenerator(sampleRate: Float) : StereoSoundGenerator {
    private val rngL = FastRandom(0x1010202030304041L)
    private val rngR = FastRandom(0x5050606070708083L)
    private val lpL = TptSvf(sampleRate).apply { setParams(13500f, 0.707f) }
    private val lpR = TptSvf(sampleRate).apply { setParams(13500f, 0.707f) }

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        val scale = gain * 0.24f
        var idx = 0
        for (i in 0 until frameCount) {
            output[idx] += lpL.processLowPass(rngL.nextBipolar()) * scale
            output[idx + 1] += lpR.processLowPass(rngR.nextBipolar()) * scale
            idx += 2
        }
    }

    override fun reset() {
        lpL.reset()
        lpR.reset()
    }
}

/**
 * Stereo Pink Noise (-3 dB/octave) — warm, natural, soothing full-range blanket.
 */
class PinkNoiseGenerator : StereoSoundGenerator {
    private val pinkL = PinkNoiseState(0x2131415161718191L)
    private val pinkR = PinkNoiseState(0x7181716151413121L)

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        val scale = gain * 0.36f
        var idx = 0
        for (i in 0 until frameCount) {
            output[idx] += pinkL.nextSample() * scale
            output[idx + 1] += pinkR.nextSample() * scale
            idx += 2
        }
    }

    override fun reset() {
        pinkL.reset()
        pinkR.reset()
    }
}

/**
 * Deep stereo Brown Noise (-6 dB/octave) with subtle stereo width coherence.
 */
class BrownNoiseGenerator(sampleRate: Float) : StereoSoundGenerator {
    private val brownL = BrownNoiseState(0x33445566778899A1L, sampleRate)
    private val brownR = BrownNoiseState(0x6199887766554433L, sampleRate)
    private val lpL = TptSvf(sampleRate).apply { setParams(620f, 0.707f) }
    private val lpR = TptSvf(sampleRate).apply { setParams(620f, 0.707f) }

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        val scale = gain * 0.58f
        var idx = 0
        for (i in 0 until frameCount) {
            val rawL = lpL.processLowPass(brownL.nextSample())
            val rawR = lpR.processLowPass(brownR.nextSample())
            val l = (rawL * 0.85f + rawR * 0.15f) * scale
            val r = (rawR * 0.85f + rawL * 0.15f) * scale
            output[idx] += l
            output[idx + 1] += r
            idx += 2
        }
    }

    override fun reset() {
        brownL.reset(); brownR.reset()
        lpL.reset(); lpR.reset()
    }
}

/**
 * Lush Stereo Green Noise — centered around the calm natural mid-band (~500 Hz)
 * with silky low/high roll-offs reminiscent of forest canopy wind or a distant waterfall.
 */
class GreenNoiseGenerator(sampleRate: Float) : StereoSoundGenerator {
    private val pinkL = PinkNoiseState(0x2A3B4C5D6E7F1021L)
    private val pinkR = PinkNoiseState(0x6E7F10212A3B4C5DL)
    private val hpL = TptSvf(sampleRate).apply { setParams(165f, 0.65f) }
    private val hpR = TptSvf(sampleRate).apply { setParams(165f, 0.65f) }
    private val lpL = TptSvf(sampleRate).apply { setParams(1950f, 0.68f) }
    private val lpR = TptSvf(sampleRate).apply { setParams(1950f, 0.68f) }
    private val midBellL = TptSvf(sampleRate).apply { setParams(510f, 0.75f) }
    private val midBellR = TptSvf(sampleRate).apply { setParams(525f, 0.75f) }

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        val scale = gain * 0.58f
        var idx = 0
        for (i in 0 until frameCount) {
            val pL = pinkL.nextSample()
            val pR = pinkR.nextSample()

            val bandL = lpL.processLowPass(hpL.processHighPass(pL))
            val bandR = lpR.processLowPass(hpR.processHighPass(pR))
            val bodyL = midBellL.processBandPass(pL) * 0.55f
            val bodyR = midBellR.processBandPass(pR) * 0.55f

            output[idx] += (bandL + bodyL) * scale
            output[idx + 1] += (bandR + bodyR) * scale
            idx += 2
        }
    }

    override fun reset() {
        pinkL.reset(); pinkR.reset()
        hpL.reset(); hpR.reset()
        lpL.reset(); lpR.reset()
        midBellL.reset(); midBellR.reset()
    }
}

/**
 * Custom Full-Spectrum Color Noise Generator driven by an X-Y vector pad:
 * - X in [0.0, 1.0]: Continuous spectral slope across Brown (-6 dB/oct) -> Pink (-3 dB/oct)
 *   -> White (0 dB/oct) -> Blue (+3 dB/oct) -> Violet (+6 dB/oct) with equal-loudness balance.
 * - Y in [0.0, 1.0]: Spectral contour & band focus:
 *     0.0 = Deep muffled low-pass (~360 Hz ceiling)
 *     0.5 = Focused mid-band / Green-style nature window (~160 Hz - 2.3 kHz)
 *     1.0 = Full open wideband spectrum (20 Hz - 14.5 kHz)
 */
class CustomNoiseGenerator(private val sampleRate: Float) : StereoSoundGenerator {
    private val brownL = BrownNoiseState(0x1928374655647381L, sampleRate)
    private val brownR = BrownNoiseState(0x7364554637281911L, sampleRate)
    private val pinkL = PinkNoiseState(0x3141592653589793L)
    private val pinkR = PinkNoiseState(0x2718281828459045L)
    private val whiteRngL = FastRandom(0x4142434445464749L)
    private val whiteRngR = FastRandom(0x5152535455565759L)

    // Differentiator states for authentic Blue (+3 dB/oct) & Violet (+6 dB/oct)
    private var prevPinkL = 0f
    private var prevPinkR = 0f
    private var prevWhiteL = 0f
    private var prevWhiteR = 0f

    // Smooth contour filters controlled by Y
    private val contourLpL = TptSvf(sampleRate).apply { setParams(8000f, 0.707f) }
    private val contourLpR = TptSvf(sampleRate).apply { setParams(8000f, 0.707f) }
    private val contourHpL = TptSvf(sampleRate).apply { setParams(25f, 0.707f) }
    private val contourHpR = TptSvf(sampleRate).apply { setParams(25f, 0.707f) }
    private val silkCeilingL = TptSvf(sampleRate).apply { setParams(13200f, 0.707f) }
    private val silkCeilingR = TptSvf(sampleRate).apply { setParams(13200f, 0.707f) }

    @Volatile private var targetX = 0.35f
    @Volatile private var targetY = 0.65f
    private var currentX = 0.35f
    private var currentY = 0.65f

    fun setVector(x: Float, y: Float) {
        targetX = x.coerceIn(0f, 1f)
        targetY = y.coerceIn(0f, 1f)
    }

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        // Smooth X/Y parameter changes block-by-block to prevent filter zipper noise
        currentX += (targetX - currentX) * 0.25f
        currentY += (targetY - currentY) * 0.25f

        val x = currentX
        val y = currentY

        // 5-stop continuous weights across [0.00 Brown, 0.25 Pink, 0.50 White, 0.75 Blue, 1.00 Violet]
        val pos = x * 4f
        val wBrown = (1f - abs(pos - 0f)).coerceIn(0f, 1f)
        val wPink = (1f - abs(pos - 1f)).coerceIn(0f, 1f)
        val wWhite = (1f - abs(pos - 2f)).coerceIn(0f, 1f)
        val wBlue = (1f - abs(pos - 3f)).coerceIn(0f, 1f)
        val wViolet = (1f - abs(pos - 4f)).coerceIn(0f, 1f)

        // Y-axis spectral contour:
        // Low-pass sweeps logarithmically from 340 Hz (y=0) -> ~2350 Hz (y=0.5) -> 14500 Hz (y=1.0)
        val lpHz = 340f * (14500f / 340f).pow(y)
        // Mid-focus bell peaks cleanly around y=0.5 (Green-style window), opens to 22 Hz at y=0 and y=1
        val midFocus = exp(-((y - 0.50f) / 0.22f).pow(2)).coerceIn(0f, 1f)
        val hpHz = 22f + midFocus * (155f + 180f * x)

        contourLpL.setParams(lpHz, 0.707f)
        contourLpR.setParams(lpHz, 0.707f)
        contourHpL.setParams(hpHz, 0.68f)
        contourHpR.setParams(hpHz, 0.68f)

        // Loudness compensation when tightly filtered at low Y or focused mid-band
        val yMakeup = 1.0f + (1f - y) * 0.75f + midFocus * 0.35f
        val masterScale = gain * 0.36f * yMakeup

        var idx = 0
        for (i in 0 until frameCount) {
            val bL = brownL.nextSample() * 1.15f
            val bR = brownR.nextSample() * 1.15f

            val pL = pinkL.nextSample() * 1.02f
            val pR = pinkR.nextSample() * 1.02f

            val wL = whiteRngL.nextBipolar() * 0.68f
            val wR = whiteRngR.nextBipolar() * 0.68f

            // Blue (+3 dB/oct): high-pass differentiated pink noise
            val blueL = (pL - 0.84f * prevPinkL) * 1.05f
            val blueR = (pR - 0.84f * prevPinkR) * 1.05f
            prevPinkL = pL
            prevPinkR = pR

            // Violet (+6 dB/oct): differentiated white noise (psychoacoustically tamed)
            val violetL = (wL - prevWhiteL) * 0.42f
            val violetR = (wR - prevWhiteR) * 0.42f
            prevWhiteL = wL
            prevWhiteR = wR

            val rawL = bL * wBrown + pL * wPink + wL * wWhite + blueL * wBlue + violetL * wViolet
            val rawR = bR * wBrown + pR * wPink + wR * wWhite + blueR * wBlue + violetR * wViolet

            val shapedL = silkCeilingL.processLowPass(contourLpL.processLowPass(contourHpL.processHighPass(rawL)))
            val shapedR = silkCeilingR.processLowPass(contourLpR.processLowPass(contourHpR.processHighPass(rawR)))

            output[idx] += shapedL * masterScale
            output[idx + 1] += shapedR * masterScale
            idx += 2
        }
    }

    override fun reset() {
        brownL.reset(); brownR.reset()
        pinkL.reset(); pinkR.reset()
        contourLpL.reset(); contourLpR.reset()
        contourHpL.reset(); contourHpR.reset()
        silkCeilingL.reset(); silkCeilingR.reset()
        prevPinkL = 0f; prevPinkR = 0f; prevWhiteL = 0f; prevWhiteR = 0f
    }
}

/**
 * Deep Arctic Blizzard Storm generator (inspired by heavy black-screen winter storm ASMR):
 * 1. Sub-bass atmospheric storm rumble (breathing brown noise < 150 Hz)
 * 2. Wide stereo swirling snow-wall air rush (modulated low/band-passed pink noise)
 * 3. Dual asynchronous howling gale formants sweeping smoothly across stereo L/R
 * 4. Silky high-frequency drifting/pelting snow grains surging with each gust
 */
class BlizzardGenerator(private val sampleRate: Float) : StereoSoundGenerator {
    private val brownL = BrownNoiseState(0x7B11223344556677L, sampleRate)
    private val brownR = BrownNoiseState(0x77665544332211B7L, sampleRate)
    private val pinkL = PinkNoiseState(0x13579BDF2468ACE1L)
    private val pinkR = PinkNoiseState(0x6CA8642FDB975313L)
    private val snowRngL = FastRandom(0x4AFEBABE12345679L)
    private val snowRngR = FastRandom(0x5EADBEEF87654321L)
    private val modRng = FastRandom(0x0F1E2D3C4B5A6978L)

    private val subLpL = TptSvf(sampleRate).apply { setParams(135f, 0.75f) }
    private val subLpR = TptSvf(sampleRate).apply { setParams(135f, 0.75f) }
    private val rushBpL = TptSvf(sampleRate).apply { setParams(420f, 0.85f) }
    private val rushBpR = TptSvf(sampleRate).apply { setParams(460f, 0.85f) }
    private val howlMainL = TptSvf(sampleRate).apply { setParams(380f, 5.2f) }
    private val howlMainR = TptSvf(sampleRate).apply { setParams(410f, 5.2f) }
    private val howlHighL = TptSvf(sampleRate).apply { setParams(780f, 7.0f) }
    private val howlHighR = TptSvf(sampleRate).apply { setParams(830f, 7.0f) }
    private val snowHpL = TptSvf(sampleRate).apply { setParams(2600f, 0.707f) }
    private val snowHpR = TptSvf(sampleRate).apply { setParams(2600f, 0.707f) }
    private val snowLpL = TptSvf(sampleRate).apply { setParams(8800f, 0.707f) }
    private val snowLpR = TptSvf(sampleRate).apply { setParams(8800f, 0.707f) }

    private var timeSec = 0.0
    private val dt = 1.0 / sampleRate.toDouble()
    private var modCountdown = 0
    private var gustWalk = 0.45f
    private var gustTarget = 0.5f
    private var panWalk = 0.0f
    private var panTarget = 0.0f

    private var curGustL = 0.5f
    private var curGustR = 0.5f
    private var curHowlGain = 0.2f
    private var curSnowGain = 0.06f
    private var curHowlPanL = 0.7f
    private var curHowlPanR = 0.7f

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        val master = gain * 0.48f
        var idx = 0
        for (i in 0 until frameCount) {
            if (modCountdown <= 0) {
                updateModulation()
                modCountdown = 64
            }
            modCountdown--
            timeSec += dt

            val bL = brownL.nextSample()
            val bR = brownR.nextSample()
            val pL = pinkL.nextSample()
            val pR = pinkR.nextSample()

            val subL = subLpL.processLowPass(bL) * (0.48f + 0.34f * curGustL)
            val subR = subLpR.processLowPass(bR) * (0.48f + 0.34f * curGustR)

            val rushL = rushBpL.processBandPass(pL) * (0.36f + 0.42f * curGustL)
            val rushR = rushBpR.processBandPass(pR) * (0.36f + 0.42f * curGustR)

            val howlL = (howlMainL.processBandPass(pL) * 0.42f +
                howlHighL.processBandPass(pL) * 0.16f) * curHowlGain * curHowlPanL
            val howlR = (howlMainR.processBandPass(pR) * 0.42f +
                howlHighR.processBandPass(pR) * 0.16f) * curHowlGain * curHowlPanR

            val sRawL = snowLpL.processLowPass(snowHpL.processHighPass(snowRngL.nextBipolar()))
            val sRawR = snowLpR.processLowPass(snowHpR.processHighPass(snowRngR.nextBipolar()))
            val snowL = sRawL * curSnowGain * (0.65f + 0.55f * curGustL)
            val snowR = sRawR * curSnowGain * (0.65f + 0.55f * curGustR)

            output[idx] += (subL + rushL + howlL + snowL) * master
            output[idx + 1] += (subR + rushR + howlR + snowR) * master
            idx += 2
        }
    }

    private fun updateModulation() {
        if (modRng.nextUnit() < 0.008f) {
            gustTarget = 0.20f + 0.80f * modRng.nextUnit()
        }
        if (modRng.nextUnit() < 0.012f) {
            panTarget = modRng.nextBipolar() * 0.65f
        }
        gustWalk += (gustTarget - gustWalk) * 0.0045f
        panWalk += (panTarget - panWalk) * 0.0035f

        val t = timeSec
        val waveL = 0.5f + 0.25f * sin(t * 0.41).toFloat() +
            0.16f * sin(t * 0.19 + 1.3).toFloat() +
            0.09f * sin(t * 0.083 + 2.7).toFloat()
        val waveR = 0.5f + 0.25f * sin(t * 0.41 + 0.85).toFloat() +
            0.16f * sin(t * 0.19 + 2.1).toFloat() +
            0.09f * sin(t * 0.083 + 3.4).toFloat()

        curGustL = (0.55f * waveL + 0.45f * gustWalk).coerceIn(0.08f, 1.0f)
        curGustR = (0.55f * waveR + 0.45f * gustWalk).coerceIn(0.08f, 1.0f)
        val avgGust = 0.5f * (curGustL + curGustR)

        rushBpL.setParams(260f + 560f * curGustL, 0.85f)
        rushBpR.setParams(280f + 540f * curGustR, 0.85f)

        val howlBaseL = 225f + 390f * curGustL + 40f * sin(t * 0.63).toFloat()
        val howlBaseR = 240f + 375f * curGustR + 40f * sin(t * 0.57 + 1.2).toFloat()
        howlMainL.setParams(howlBaseL, 4.6f + 2.2f * curGustL)
        howlMainR.setParams(howlBaseR, 4.6f + 2.2f * curGustR)

        howlHighL.setParams(540f + 620f * (curGustL * curGustL), 6.5f + 2.5f * curGustL)
        howlHighR.setParams(570f + 590f * (curGustR * curGustR), 6.5f + 2.5f * curGustR)

        curHowlGain = 0.14f + 0.44f * avgGust.pow(1.45f)
        curSnowGain = 0.045f + 0.095f * avgGust

        val pan = (panWalk + 0.28f * sin(t * 0.23).toFloat()).coerceIn(-0.75f, 0.75f)
        curHowlPanL = (0.75f - 0.35f * pan).coerceIn(0.35f, 1.1f)
        curHowlPanR = (0.75f + 0.35f * pan).coerceIn(0.35f, 1.1f)
    }

    override fun reset() {
        brownL.reset(); brownR.reset()
        pinkL.reset(); pinkR.reset()
        subLpL.reset(); subLpR.reset()
        rushBpL.reset(); rushBpR.reset()
        howlMainL.reset(); howlMainR.reset()
        howlHighL.reset(); howlHighR.reset()
        snowHpL.reset(); snowHpR.reset()
        snowLpL.reset(); snowLpR.reset()
        timeSec = 0.0
        modCountdown = 0
    }
}

/**
 * Commercial Jet Airplane Cabin ambience:
 * Deep pressurized fuselage rumble, slightly detuned twin-turbofan harmonics,
 * smooth aerodynamic cabin airflow, and soft overhead vent whisper.
 */
class AirplaneGenerator(private val sampleRate: Float) : StereoSoundGenerator {
    private val brownL = BrownNoiseState(0x414952504C414E45L, sampleRate)
    private val brownR = BrownNoiseState(0x454E414C50524941L, sampleRate)
    private val pinkL = PinkNoiseState(0x1122334455667789L)
    private val pinkR = PinkNoiseState(0x6877665544332211L)

    private val fuselageLpL = TptSvf(sampleRate).apply { setParams(165f, 0.75f) }
    private val fuselageLpR = TptSvf(sampleRate).apply { setParams(165f, 0.75f) }
    private val airLpL = TptSvf(sampleRate).apply { setParams(2150f, 0.707f) }
    private val airLpR = TptSvf(sampleRate).apply { setParams(2150f, 0.707f) }
    private val airBodyBpL = TptSvf(sampleRate).apply { setParams(340f, 0.9f) }
    private val airBodyBpR = TptSvf(sampleRate).apply { setParams(360f, 0.9f) }
    private val ventBpL = TptSvf(sampleRate).apply { setParams(1450f, 1.8f) }
    private val ventBpR = TptSvf(sampleRate).apply { setParams(1520f, 1.8f) }

    private val twoPi = 2.0 * PI
    private var phaseEng1 = 0.0
    private var phaseEng2 = 0.0
    private var phaseSwell = 0.0

    private val incEng1 = twoPi * 84.0 / sampleRate
    private val incEng2 = twoPi * 85.15 / sampleRate
    private val incSwell = twoPi * 0.047 / sampleRate

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        val master = gain * 0.45f
        var idx = 0
        for (i in 0 until frameCount) {
            phaseEng1 += incEng1
            if (phaseEng1 >= twoPi) phaseEng1 -= twoPi
            phaseEng2 += incEng2
            if (phaseEng2 >= twoPi) phaseEng2 -= twoPi
            phaseSwell += incSwell
            if (phaseSwell >= twoPi) phaseSwell -= twoPi

            val swell = 0.95f + 0.05f * sin(phaseSwell).toFloat()

            val eng1 = (sin(phaseEng1) * 0.65 + sin(phaseEng1 * 2.0) * 0.25 + sin(phaseEng1 * 3.0) * 0.10).toFloat()
            val eng2 = (sin(phaseEng2) * 0.65 + sin(phaseEng2 * 2.0) * 0.25 + sin(phaseEng2 * 3.0) * 0.10).toFloat()
            val turbineL = (eng1 * 0.65f + eng2 * 0.35f) * 0.075f
            val turbineR = (eng2 * 0.65f + eng1 * 0.35f) * 0.075f

            val bL = brownL.nextSample()
            val bR = brownR.nextSample()
            val pL = pinkL.nextSample()
            val pR = pinkR.nextSample()

            val hullL = fuselageLpL.processLowPass(bL) * 0.72f
            val hullR = fuselageLpR.processLowPass(bR) * 0.72f

            val cabinAirL = airLpL.processLowPass(pL) * 0.32f + airBodyBpL.processBandPass(pL) * 0.22f
            val cabinAirR = airLpR.processLowPass(pR) * 0.32f + airBodyBpR.processBandPass(pR) * 0.22f

            val ventL = ventBpL.processBandPass(pL) * 0.09f
            val ventR = ventBpR.processBandPass(pR) * 0.09f

            val mixL = (hullL * 0.82f + hullR * 0.18f + turbineL + cabinAirL + ventL) * swell * master
            val mixR = (hullR * 0.82f + hullL * 0.18f + turbineR + cabinAirR + ventR) * swell * master

            output[idx] += mixL
            output[idx + 1] += mixR
            idx += 2
        }
    }

    override fun reset() {
        brownL.reset(); brownR.reset()
        pinkL.reset(); pinkR.reset()
        fuselageLpL.reset(); fuselageLpR.reset()
        airLpL.reset(); airLpR.reset()
        airBodyBpL.reset(); airBodyBpR.reset()
        ventBpL.reset(); ventBpR.reset()
        phaseEng1 = 0.0; phaseEng2 = 0.0; phaseSwell = 0.0
    }
}

/**
 * Natural Forest Night Crickets Chorus (modeled after Wharton State Forest late-summer night):
 * - Eliminates artificial pure-sine beeps by modeling physical wing-stridulation resonators:
 *   each cricket excites a high-Q organic bandpass wing resonator with micro-jittered pulses +
 *   woody noise bursts, then diffuses through soft outdoor canopy reflections.
 * - Includes a lush distant nocturnal woodland chorus shimmer bed and warm forest air ambience.
 * - Real-time `setSpeed(speed01)` scales chirp rate smoothly across the natural biological
 *   Dolbear's Law range (~1.05 chirps/sec Slow cool night -> ~3.85 chirps/sec Fast warm night).
 */
class CricketsGenerator(private val sampleRate: Float) : StereoSoundGenerator {
    private val nightPinkL = PinkNoiseState(0x5152535455565758L)
    private val nightPinkR = PinkNoiseState(0x5857565554535251L)
    private val forestBreezeLpL = TptSvf(sampleRate).apply { setParams(310f, 0.65f) }
    private val forestBreezeLpR = TptSvf(sampleRate).apply { setParams(320f, 0.65f) }
    private val foliageBpL = TptSvf(sampleRate).apply { setParams(1150f, 0.85f) }
    private val foliageBpR = TptSvf(sampleRate).apply { setParams(1240f, 0.85f) }

    // Distant woodland continuous tree-cricket shimmer bed (organic narrowband noise — zero pure beeps)
    private val chorusRngL = FastRandom(0x2A2B2C2D2E2F3031L)
    private val chorusRngR = FastRandom(0x31302F2E2D2C2B2AL)
    private val chorusBpL1 = TptSvf(sampleRate).apply { setParams(3480f, 16f) }
    private val chorusBpR1 = TptSvf(sampleRate).apply { setParams(3620f, 16f) }
    private val chorusBpL2 = TptSvf(sampleRate).apply { setParams(4380f, 18f) }
    private val chorusBpR2 = TptSvf(sampleRate).apply { setParams(4540f, 18f) }

    // Warm air-absorption low-pass + stereo forest canopy early-reflection delay line
    private val airAbsorbL = TptSvf(sampleRate).apply { setParams(5400f, 0.707f) }
    private val airAbsorbR = TptSvf(sampleRate).apply { setParams(5400f, 0.707f) }
    private val reflBufSize = 2048
    private val reflBufL = FloatArray(reflBufSize)
    private val reflBufR = FloatArray(reflBufSize)
    private var reflWriteIdx = 0
    private val reflDelayL = (0.015f * sampleRate).toInt().coerceIn(64, reflBufSize - 1)
    private val reflDelayR = (0.023f * sampleRate).toInt().coerceIn(64, reflBufSize - 1)
    private val reflLpL = TptSvf(sampleRate).apply { setParams(3400f, 0.707f) }
    private val reflLpR = TptSvf(sampleRate).apply { setParams(3400f, 0.707f) }

    @Volatile private var targetSpeed01 = 0.45f
    private var smoothedSpeed01 = 0.45f
    private var timeSec = 0.0
    private val dt = 1.0 / sampleRate.toDouble()

    /**
     * Physical resonator-based cricket voice:
     * Combines micro-jittered stridulation scrape excitation with broadband noise through a
     * resonant wing-membrane bandpass filter so each chirp sounds genuinely woody, soft, and natural.
     */
    private class OrganicCricketVoice(
        private val sampleRate: Float,
        private val baseFreqHz: Float,
        private val wingQ: Float,
        val pan: Float,
        val amplitude: Float,
        private val cadenceScale: Float,
        private val pulsesPerChirpMin: Int,
        private val pulsesPerChirpMax: Int,
        seed: Long
    ) {
        private val rng = FastRandom(seed)
        private val wingResonator = TptSvf(sampleRate).apply { setParams(baseFreqHz, wingQ) }
        private val twoPi = 2.0 * PI

        private var scrapePhase = 0.0
        private var stateTimer = (rng.nextUnit() * 1.6f * sampleRate).toInt()
        private var pulsesRemaining = 0
        private var pulseSampleIndex = 0
        private var pulseLengthSamples = 1
        private var gapLengthSamples = 1
        private var inPulse = false
        private var chirpsBeforeRest = 6 + (rng.nextUnit() * 14f).toInt()
        private var curFreq = baseFreqHz
        private var curChirpGain = 1.0f

        fun nextSample(speed01: Float): Float {
            // Dolbear biological rate: ~1.05 chirps/sec (slow) to ~3.85 chirps/sec (fast)
            val targetRateHz = CricketSpeedScale.chirpsPerSecond(speed01) * cadenceScale
            val avgPeriodSec = (1.0f / targetRateHz).coerceIn(0.22f, 1.35f)

            var excitation = 0f

            if (!inPulse) {
                stateTimer--
                if (stateTimer <= 0) {
                    if (pulsesRemaining <= 0) {
                        val span = max(1, pulsesPerChirpMax - pulsesPerChirpMin + 1)
                        pulsesRemaining = pulsesPerChirpMin + (rng.nextUnit() * span).toInt().coerceIn(0, span - 1)
                        // Subtle organic pitch & distance loudness wander between chirps
                        curFreq = baseFreqHz * (0.986f + 0.028f * rng.nextUnit())
                        wingResonator.setParams(curFreq, wingQ)
                        curChirpGain = 0.78f + 0.32f * rng.nextUnit()
                    }
                    inPulse = true
                    pulseSampleIndex = 0
                    // Slightly quicker wing strokes at higher ambient warmth/speed
                    val strokeFactor = 1.15f - 0.35f * speed01
                    val pulseMs = (16f + rng.nextUnit() * 6f) * strokeFactor
                    val gapMs = (11f + rng.nextUnit() * 5f) * strokeFactor
                    pulseLengthSamples = max(16, (pulseMs * 0.001f * sampleRate).toInt())
                    gapLengthSamples = max(12, (gapMs * 0.001f * sampleRate).toInt())
                }
            } else {
                val u = pulseSampleIndex.toFloat() / pulseLengthSamples.toFloat()
                // Soft rounded asymmetric wing-stroke envelope (gentle attack & warm release)
                val env = (sin(PI.toFloat() * u)).pow(1.45f)

                // Micro-jittered tooth-scrape oscillator blended with fine noise burst
                val jitter = 1.0 + 0.012 * rng.nextBipolar()
                scrapePhase += twoPi * curFreq * jitter / sampleRate
                if (scrapePhase >= twoPi) scrapePhase -= twoPi

                val noiseBurst = rng.nextBipolar()
                val scrapeTone = sin(scrapePhase).toFloat()
                excitation = (noiseBurst * 0.72f + scrapeTone * 0.28f) * env * curChirpGain

                pulseSampleIndex++
                if (pulseSampleIndex >= pulseLengthSamples) {
                    inPulse = false
                    pulsesRemaining--
                    if (pulsesRemaining > 0) {
                        stateTimer = gapLengthSamples
                    } else {
                        chirpsBeforeRest--
                        if (chirpsBeforeRest <= 0) {
                            chirpsBeforeRest = 7 + (rng.nextUnit() * 16f).toInt()
                            // Natural quiet rest scales gently with speed
                            val restSec = (1.6f + rng.nextUnit() * 3.0f) * (1.25f - 0.45f * speed01)
                            stateTimer = (restSec * sampleRate).toInt()
                        } else {
                            // Subtract chirp duration so effective chirp rate closely matches targetRateHz
                            val chirpDurSec = 0.095f * (1.15f - 0.35f * speed01)
                            val pauseSec = max(0.08f, (avgPeriodSec - chirpDurSec) * (0.88f + 0.24f * rng.nextUnit()))
                            stateTimer = (pauseSec * sampleRate).toInt()
                        }
                    }
                }
            }

            // Always ring out the wing resonator naturally even after excitation drops to zero!
            val resonated = wingResonator.processBandPass(excitation)
            return resonated * amplitude
        }

        fun reset() {
            wingResonator.reset()
            scrapePhase = 0.0
            inPulse = false
            pulsesRemaining = 0
            stateTimer = (rng.nextUnit() * 0.9f * sampleRate).toInt()
        }
    }

    // 7 layered woodland crickets across varied stereo distances (soft, enveloping, never jarring)
    private val voices = arrayOf(
        OrganicCricketVoice(sampleRate, 3680f, wingQ = 26f, pan = -0.82f, amplitude = 0.095f, cadenceScale = 0.92f, 3, 4, 0x11112222L),
        OrganicCricketVoice(sampleRate, 3940f, wingQ = 30f, pan = -0.48f, amplitude = 0.130f, cadenceScale = 1.00f, 3, 4, 0x22223333L),
        OrganicCricketVoice(sampleRate, 4120f, wingQ = 28f, pan = -0.15f, amplitude = 0.085f, cadenceScale = 1.07f, 3, 5, 0x33334444L),
        OrganicCricketVoice(sampleRate, 4290f, wingQ = 32f, pan = 0.22f, amplitude = 0.125f, cadenceScale = 0.96f, 3, 4, 0x44445555L),
        OrganicCricketVoice(sampleRate, 4490f, wingQ = 27f, pan = 0.56f, amplitude = 0.105f, cadenceScale = 1.04f, 3, 4, 0x55556666L),
        OrganicCricketVoice(sampleRate, 4660f, wingQ = 24f, pan = 0.80f, amplitude = 0.075f, cadenceScale = 0.88f, 4, 5, 0x66667777L),
        OrganicCricketVoice(sampleRate, 3520f, wingQ = 22f, pan = 0.04f, amplitude = 0.068f, cadenceScale = 1.12f, 3, 3, 0x77778888L)
    )

    fun setSpeed(speed01: Float) {
        targetSpeed01 = speed01.coerceIn(0f, 1f)
    }

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        smoothedSpeed01 += (targetSpeed01 - smoothedSpeed01) * 0.15f
        val speed = smoothedSpeed01
        val chorusRateHz = CricketSpeedScale.chirpsPerSecond(speed)
        val master = gain * 0.72f

        var idx = 0
        for (i in 0 until frameCount) {
            timeSec += dt

            // 1. Warm forest night air + ultra-subtle pine canopy rustle
            val pL = nightPinkL.nextSample()
            val pR = nightPinkR.nextSample()
            val breezeSwell = 0.75f + 0.25f * sin(timeSec * 0.19).toFloat()
            val bedL = forestBreezeLpL.processLowPass(pL) * 0.22f * breezeSwell +
                foliageBpL.processBandPass(pL) * 0.022f * breezeSwell
            val bedR = forestBreezeLpR.processLowPass(pR) * 0.22f * breezeSwell +
                foliageBpR.processBandPass(pR) * 0.022f * breezeSwell

            // 2. Lush distant continuous tree-cricket shimmer bed (pulses gently with speed)
            val pulseL = 0.55f + 0.45f * (0.5f + 0.5f * sin(2.0 * PI * chorusRateHz * 0.94 * timeSec).toFloat()).pow(1.6f)
            val pulseR = 0.55f + 0.45f * (0.5f + 0.5f * sin(2.0 * PI * chorusRateHz * 1.03 * timeSec + 1.4).toFloat()).pow(1.6f)
            val cRawL = chorusRngL.nextBipolar()
            val cRawR = chorusRngR.nextBipolar()
            val distantL = (chorusBpL1.processBandPass(cRawL) * 0.042f * pulseL +
                chorusBpL2.processBandPass(cRawL) * 0.032f * pulseR)
            val distantR = (chorusBpR1.processBandPass(cRawR) * 0.042f * pulseR +
                chorusBpR2.processBandPass(cRawR) * 0.032f * pulseL)

            // 3. Individual spatially panned organic woodland crickets
            var cL = distantL
            var cR = distantR
            for (v in voices) {
                val s = v.nextSample(speed)
                val panR = 0.5f * (1f + v.pan)
                val panL = 1f - panR
                cL += s * panL
                cR += s * panR
            }

            // 4. Outdoor forest air absorption & gentle cross-stereo canopy early reflections
            val dryL = airAbsorbL.processLowPass(cL)
            val dryR = airAbsorbR.processLowPass(cR)

            val readIdxL = (reflWriteIdx - reflDelayL + reflBufSize) and (reflBufSize - 1)
            val readIdxR = (reflWriteIdx - reflDelayR + reflBufSize) and (reflBufSize - 1)
            val wetL = reflLpL.processLowPass(reflBufR[readIdxR]) * 0.22f
            val wetR = reflLpR.processLowPass(reflBufL[readIdxL]) * 0.22f

            reflBufL[reflWriteIdx] = dryL
            reflBufR[reflWriteIdx] = dryR
            reflWriteIdx = (reflWriteIdx + 1) and (reflBufSize - 1)

            output[idx] += (bedL + dryL + wetL) * master
            output[idx + 1] += (bedR + dryR + wetR) * master
            idx += 2
        }
    }

    override fun reset() {
        nightPinkL.reset(); nightPinkR.reset()
        forestBreezeLpL.reset(); forestBreezeLpR.reset()
        foliageBpL.reset(); foliageBpR.reset()
        chorusBpL1.reset(); chorusBpR1.reset()
        chorusBpL2.reset(); chorusBpR2.reset()
        airAbsorbL.reset(); airAbsorbR.reset()
        reflLpL.reset(); reflLpR.reset()
        reflBufL.fill(0f); reflBufR.fill(0f)
        reflWriteIdx = 0
        timeSec = 0.0
        voices.forEach { it.reset() }
    }
}

/**
 * Continuous Realistic Rolling Ocean Waves (modeled after high-quality stereo beach surf):
 * - Eliminates the synthetic single-filter-sweep "whoosh" by layering:
 *   1. A steady continuous offshore ocean swell & surf horizon bed (never drops to dead silence).
 *   2. Four asynchronous overlapping stereo shoreline wave trains with physically distinct phases:
 *      deep incoming swell -> turbulent breaking curl -> wide frothy whitewater swash ->
 *      silky receding seafoam & bubbly sand backwash.
 *   3. Subtle micro-turbulence & foam-bubble amplitude modulation for genuine water texture.
 */
class OceanGenerator(private val sampleRate: Float) : StereoSoundGenerator {
    // Uncorrelated texture sources for separate water physics layers
    private val deepBrownL = BrownNoiseState(0x0102030405060708L, sampleRate)
    private val deepBrownR = BrownNoiseState(0x0807060504030201L, sampleRate)
    private val crashPinkL = PinkNoiseState(0x1020304050607080L)
    private val crashPinkR = PinkNoiseState(0x6070605040302010L)
    private val foamRngL = FastRandom(0x2132435465768791L)
    private val foamRngR = FastRandom(0x7162534435261781L)
    private val turbRng = FastRandom(0x3948576675849301L)

    // Static-tuned physical water frequency buses (blended by physical wave stage, NOT swept like a synth!)
    private val offshoreBedLpL = TptSvf(sampleRate).apply { setParams(165f, 0.707f) }
    private val offshoreBedLpR = TptSvf(sampleRate).apply { setParams(165f, 0.707f) }
    private val horizonWashLpL = TptSvf(sampleRate).apply { setParams(680f, 0.707f) }
    private val horizonWashLpR = TptSvf(sampleRate).apply { setParams(710f, 0.707f) }

    private val tumbleBpL = TptSvf(sampleRate).apply { setParams(380f, 0.75f) }
    private val tumbleBpR = TptSvf(sampleRate).apply { setParams(410f, 0.75f) }

    private val swashHpL = TptSvf(sampleRate).apply { setParams(420f, 0.707f) }
    private val swashHpR = TptSvf(sampleRate).apply { setParams(420f, 0.707f) }
    private val swashLpL = TptSvf(sampleRate).apply { setParams(2300f, 0.707f) }
    private val swashLpR = TptSvf(sampleRate).apply { setParams(2400f, 0.707f) }

    private val fizzHpL = TptSvf(sampleRate).apply { setParams(2100f, 0.707f) }
    private val fizzHpR = TptSvf(sampleRate).apply { setParams(2100f, 0.707f) }
    private val fizzLpL = TptSvf(sampleRate).apply { setParams(6200f, 0.707f) }
    private val fizzLpR = TptSvf(sampleRate).apply { setParams(6200f, 0.707f) }

    /**
     * Independent shoreline wave train with organic period/height variation and 4-stage envelopes.
     */
    private class ShorelineWave(
        private val minPeriodSec: Float,
        private val maxPeriodSec: Float,
        private val basePan: Float,
        initialPhase: Float,
        seed: Long
    ) {
        private val rng = FastRandom(seed)
        private var phase = initialPhase
        private var periodSec = minPeriodSec + (maxPeriodSec - minPeriodSec) * rng.nextUnit()
        private var height = 0.65f + 0.45f * rng.nextUnit()
        private var pan = basePan

        // Current stereo contributions for each physical water stage
        var swellL = 0f; var swellR = 0f
        var tumbleL = 0f; var tumbleR = 0f
        var swashL = 0f; var swashR = 0f
        var fizzL = 0f; var fizzR = 0f

        fun step(dtSec: Float) {
            phase += dtSec / periodSec
            if (phase >= 1.0f) {
                phase -= 1.0f
                // Natural wave sets: irregular wave size and timing like a real shoreline
                periodSec = minPeriodSec + (maxPeriodSec - minPeriodSec) * rng.nextUnit()
                height = 0.55f + 0.55f * rng.nextUnit()
                pan = (basePan + rng.nextBipolar() * 0.22f).coerceIn(-0.85f, 0.85f)
            }

            val p = phase
            // Stage 1: Deep incoming swell rumble (builds smoothly offshore before crest)
            val swellEnv = exp(-((p - 0.28f) / 0.17f).pow(2)) * height

            // Stage 2: Breaking curl / plunge tumble (asymmetric organic impact around p=0.33)
            val tumbleEnv = if (p < 0.33f) {
                exp(-((p - 0.33f) / 0.075f).pow(2))
            } else {
                exp(-((p - 0.33f) / 0.14f).pow(2))
            } * height

            // Stage 3: Frothy shoreline swash rushing up wet sand (rises after break, long silky wash)
            val swashEnv = if (p < 0.42f) {
                exp(-((p - 0.42f) / 0.085f).pow(2))
            } else {
                exp(-((p - 0.42f) / 0.24f).pow(2))
            } * height

            // Stage 4: Delicate receding seafoam fizz & sandy backwash drain
            val fizzEnv = if (p < 0.52f) {
                exp(-((p - 0.52f) / 0.11f).pow(2))
            } else {
                exp(-((p - 0.52f) / 0.26f).pow(2))
            } * height

            // Wave widens smoothly across the stereo shoreline as whitewater spreads up the beach
            val spreadPan = pan * (1.0f - 0.45f * swashEnv.coerceIn(0f, 1f))
            val panR = 0.5f * (1f + spreadPan)
            val panL = 1f - panR

            swellL = swellEnv * (0.65f * panL + 0.35f)
            swellR = swellEnv * (0.65f * panR + 0.35f)
            tumbleL = tumbleEnv * panL
            tumbleR = tumbleEnv * panR
            swashL = swashEnv * panL
            swashR = swashEnv * panR
            fizzL = fizzEnv * panL
            fizzR = fizzEnv * panR
        }

        fun reset(initialPhase: Float) {
            phase = initialPhase
            periodSec = (minPeriodSec + maxPeriodSec) * 0.5f
            height = 0.85f
            pan = basePan
        }
    }

    // 4 staggered asynchronous shoreline waves so water is continuously rolling & overlapping
    private val waves = arrayOf(
        ShorelineWave(8.5f, 12.5f, basePan = -0.62f, initialPhase = 0.05f, seed = 0x10111213L),
        ShorelineWave(10.0f, 14.5f, basePan = 0.55f, initialPhase = 0.32f, seed = 0x20212223L),
        ShorelineWave(7.2f, 11.0f, basePan = -0.18f, initialPhase = 0.58f, seed = 0x30313233L),
        ShorelineWave(11.5f, 16.0f, basePan = 0.20f, initialPhase = 0.82f, seed = 0x40414243L)
    )

    private var modCountdown = 0
    private val modStepSec = 64f / sampleRate

    // Smoothed bus gains + organic water micro-turbulence
    private var curSwellL = 0.4f; private var curSwellR = 0.4f
    private var curTumbleL = 0.2f; private var curTumbleR = 0.2f
    private var curSwashL = 0.2f; private var curSwashR = 0.2f
    private var curFizzL = 0.1f; private var curFizzR = 0.1f
    private var turbL = 1.0f; private var turbR = 1.0f
    private var bubbleL = 1.0f; private var bubbleR = 1.0f

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        val master = gain * 0.58f
        var idx = 0
        for (i in 0 until frameCount) {
            if (modCountdown <= 0) {
                updateShorelinePhysics()
                modCountdown = 64
            }
            modCountdown--

            val bL = deepBrownL.nextSample()
            val bR = deepBrownR.nextSample()
            val pL = crashPinkL.nextSample()
            val pR = crashPinkR.nextSample()
            val fL = foamRngL.nextBipolar()
            val fR = foamRngR.nextBipolar()

            // Continuous deep offshore ocean floor (always warm & alive, never drops to empty silence)
            val deepFloorL = offshoreBedLpL.processLowPass(bL)
            val deepFloorR = offshoreBedLpR.processLowPass(bR)
            val horizonL = horizonWashLpL.processLowPass(pL) * 0.27f
            val horizonR = horizonWashLpR.processLowPass(pR) * 0.27f

            // Physical wave layers
            val swellOutL = deepFloorL * (0.38f + 0.52f * curSwellL)
            val swellOutR = deepFloorR * (0.38f + 0.52f * curSwellR)

            val tumbleOutL = tumbleBpL.processBandPass(pL) * curTumbleL * 0.62f * turbL
            val tumbleOutR = tumbleBpR.processBandPass(pR) * curTumbleR * 0.62f * turbR

            val swashBandL = swashLpL.processLowPass(swashHpL.processHighPass(pL * 0.7f + fL * 0.3f))
            val swashBandR = swashLpR.processLowPass(swashHpR.processHighPass(pR * 0.7f + fR * 0.3f))
            val swashOutL = swashBandL * curSwashL * 0.44f
            val swashOutR = swashBandR * curSwashR * 0.44f

            val fizzBandL = fizzLpL.processLowPass(fizzHpL.processHighPass(fL))
            val fizzBandR = fizzLpR.processLowPass(fizzHpR.processHighPass(fR))
            val fizzOutL = fizzBandL * curFizzL * 0.085f * bubbleL
            val fizzOutR = fizzBandR * curFizzR * 0.085f * bubbleR

            // Slight stereo cross-coherence on deep low frequencies, wide stereo on surf/foam
            val mixL = (swellOutL * 0.82f + swellOutR * 0.18f) + horizonL + tumbleOutL + swashOutL + fizzOutL
            val mixR = (swellOutR * 0.82f + swellOutL * 0.18f) + horizonR + tumbleOutR + swashOutR + fizzOutR

            output[idx] += mixL * master
            output[idx + 1] += mixR * master
            idx += 2
        }
    }

    private fun updateShorelinePhysics() {
        var sL = 0f; var sR = 0f
        var tL = 0f; var tR = 0f
        var wL = 0f; var wR = 0f
        var zL = 0f; var zR = 0f

        for (wave in waves) {
            wave.step(modStepSec)
            sL += wave.swellL; sR += wave.swellR
            tL += wave.tumbleL; tR += wave.tumbleR
            wL += wave.swashL; wR += wave.swashR
            zL += wave.fizzL; zR += wave.fizzR
        }

        // Gentle soft compression on overlapping sums so simultaneous waves sound lush, not loud
        curSwellL = (sL * 0.55f).coerceIn(0f, 1.35f)
        curSwellR = (sR * 0.55f).coerceIn(0f, 1.35f)
        curTumbleL = (tL * 0.65f).coerceIn(0f, 1.35f)
        curTumbleR = (tR * 0.65f).coerceIn(0f, 1.35f)
        curSwashL = (wL * 0.62f).coerceIn(0f, 1.35f)
        curSwashR = (wR * 0.62f).coerceIn(0f, 1.35f)
        curFizzL = (zL * 0.65f).coerceIn(0f, 1.35f)
        curFizzR = (zR * 0.65f).coerceIn(0f, 1.35f)

        // Organic micro-turbulence on breaking water & gentle bubble shimmer on receding foam
        val targetTurbL = 0.80f + 0.40f * turbRng.nextUnit()
        val targetTurbR = 0.80f + 0.40f * turbRng.nextUnit()
        turbL += (targetTurbL - turbL) * 0.18f
        turbR += (targetTurbR - turbR) * 0.18f

        val targetBubL = 0.78f + 0.44f * turbRng.nextUnit()
        val targetBubR = 0.78f + 0.44f * turbRng.nextUnit()
        bubbleL += (targetBubL - bubbleL) * 0.25f
        bubbleR += (targetBubR - bubbleR) * 0.25f
    }

    override fun reset() {
        deepBrownL.reset(); deepBrownR.reset()
        crashPinkL.reset(); crashPinkR.reset()
        offshoreBedLpL.reset(); offshoreBedLpR.reset()
        horizonWashLpL.reset(); horizonWashLpR.reset()
        tumbleBpL.reset(); tumbleBpR.reset()
        swashHpL.reset(); swashHpR.reset()
        swashLpL.reset(); swashLpR.reset()
        fizzHpL.reset(); fizzHpR.reset()
        fizzLpL.reset(); fizzLpR.reset()
        waves[0].reset(0.05f)
        waves[1].reset(0.32f)
        waves[2].reset(0.58f)
        waves[3].reset(0.82f)
        modCountdown = 0
    }
}

/**
 * Steady Rainfall with soft wash bed and stochastic stereo raindrop patters.
 */
class RainGenerator(private val sampleRate: Float) : StereoSoundGenerator {
    private val pinkL = PinkNoiseState(0x7071727374757677L)
    private val pinkR = PinkNoiseState(0x7776757473727170L)
    private val dropRng = FastRandom(0x4899AABBCCDDEEFFL)
    private val lpL = TptSvf(sampleRate).apply { setParams(3800f, 0.707f) }
    private val lpR = TptSvf(sampleRate).apply { setParams(3800f, 0.707f) }
    private val hpL = TptSvf(sampleRate).apply { setParams(220f, 0.707f) }
    private val hpR = TptSvf(sampleRate).apply { setParams(220f, 0.707f) }
    private val dropBpL = TptSvf(sampleRate).apply { setParams(2200f, 2.2f) }
    private val dropBpR = TptSvf(sampleRate).apply { setParams(2500f, 2.2f) }
    private val dropProb = 110f / sampleRate

    override fun mixInto(output: FloatArray, frameCount: Int, gain: Float) {
        val master = gain * 0.42f
        var idx = 0
        for (i in 0 until frameCount) {
            val bedL = lpL.processLowPass(hpL.processHighPass(pinkL.nextSample()))
            val bedR = lpR.processLowPass(hpR.processHighPass(pinkR.nextSample()))

            val impL = if (dropRng.nextUnit() < dropProb) dropRng.nextBipolar() * 2.4f else 0f
            val impR = if (dropRng.nextUnit() < dropProb) dropRng.nextBipolar() * 2.4f else 0f
            val dropL = dropBpL.processBandPass(impL) * 0.45f
            val dropR = dropBpR.processBandPass(impR) * 0.45f

            output[idx] += (bedL + dropL) * master
            output[idx + 1] += (bedR + dropR) * master
            idx += 2
        }
    }

    override fun reset() {
        pinkL.reset(); pinkR.reset()
        lpL.reset(); lpR.reset()
        hpL.reset(); hpR.reset()
        dropBpL.reset(); dropBpR.reset()
    }
}

object SoundGeneratorFactory {
    fun create(sound: AmbientSound, sampleRate: Float): StereoSoundGenerator = when (sound) {
        AmbientSound.CUSTOM_NOISE -> CustomNoiseGenerator(sampleRate)
        AmbientSound.BABBLING_BROOK -> BabblingBrookGenerator(sampleRate = sampleRate)
        AmbientSound.BLIZZARD -> BlizzardGenerator(sampleRate)
        AmbientSound.CAMPFIRE -> PcmLoopSoundGenerator(gainTrim = 1.08f)
        AmbientSound.CRICKETS -> CricketChorusGenerator(sampleRate = sampleRate, gainTrim = 1.0f)
        AmbientSound.OCEAN -> PcmLoopSoundGenerator(gainTrim = 1.0f)
        AmbientSound.RAINMAKER -> RainmakerGenerator(sampleRate = sampleRate)
        AmbientSound.AIRPLANE -> AirplaneCabinGenerator(sampleRate = sampleRate)
        AmbientSound.BOAT -> PcmLoopSoundGenerator(gainTrim = 1.0f)
        AmbientSound.CAR -> PcmLoopSoundGenerator(gainTrim = 1.0f)
        AmbientSound.TRAIN -> PcmLoopSoundGenerator(gainTrim = 1.05f)
    }
}

/** Smooth soft-clipper so multi-sound mixing never harshly clips. */
internal fun softClip(x: Float): Float {
    val ax = abs(x)
    if (ax < 0.75f) return x
    return x / (1f + (ax - 0.75f) * 1.4f)
}

/** Perceptual volume curve: gives fine quiet resolution at low nighttime levels. */
fun perceptualVolumeCurve(linearSlider: Float): Float {
    val c = linearSlider.coerceIn(0f, 1f)
    return min(1f, max(0f, c * c))
}
