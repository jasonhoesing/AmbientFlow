package com.ambientflow.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class NoiseGeneratorsTest {

    private val sampleRate = 48_000f

    private fun brightnessMetric(buf: FloatArray, frames: Int): Double {
        var sumSq = 0.0
        var diffSq = 0.0
        for (i in 1 until frames) {
            val cur = buf[i * 2].toDouble()
            val prev = buf[(i - 1) * 2].toDouble()
            sumSq += cur * cur
            val d = cur - prev
            diffSq += d * d
        }
        return sqrt(diffSq / sumSq)
    }

    private fun makeStereoTestPcm(frames: Int, freqHzL: Double, freqHzR: Double): ShortArray {
        val pcm = ShortArray(frames * 2)
        for (f in 0 until frames) {
            val l = sin(2.0 * PI * freqHzL * f / sampleRate) * 14000.0
            val r = sin(2.0 * PI * freqHzR * f / sampleRate) * 14000.0
            pcm[f * 2] = l.toInt().toShort()
            pcm[f * 2 + 1] = r.toInt().toShort()
        }
        return pcm
    }

    @Test
    fun soundCatalogMatchesUnifiedCategoryCatalog() {
        val entries = AmbientSound.entries
        assertEquals(AmbientSound.CUSTOM_NOISE, entries[0])
        assertEquals("Color Noise", AmbientSound.CUSTOM_NOISE.displayName)

        val natureNames = AmbientSound.natureSounds.map { it.displayName }
        assertEquals(natureNames.sorted(), natureNames)
        assertEquals(
            listOf(
                "Babbling Brook",
                "Blizzard",
                "Crackling Campfire",
                "Crickets",
                "Ocean Waves",
                "Rainmaker"
            ),
            natureNames
        )

        val travelNames = AmbientSound.travelSounds.map { it.displayName }
        assertEquals(travelNames.sorted(), travelNames)
        assertEquals(
            listOf(
                "Airplane Cabin",
                "Boat Ride",
                "Car Ride",
                "Train Ride"
            ),
            travelNames
        )
    }

    @Test
    fun pcmLoopGeneratorWrapsSeamlesslyInStereo() {
        val gen = PcmLoopSoundGenerator()
        val testPcm = makeStereoTestPcm(frames = 4800, freqHzL = 220.0, freqHzR = 330.0)
        gen.setPcmData(testPcm)

        val buf = FloatArray(1024 * 2)
        var sumSqL = 0.0
        var sumSqR = 0.0
        var sumDiff = 0.0
        // Run 20 blocks (~20,480 frames -> wraps loop > 4 times)
        repeat(20) {
            buf.fill(0f)
            gen.mixInto(buf, 1024, 1.0f)
            for (i in 0 until 1024) {
                val l = buf[i * 2]
                val r = buf[i * 2 + 1]
                assertTrue(l.isFinite() && r.isFinite())
                sumSqL += (l * l).toDouble()
                sumSqR += (r * r).toDouble()
                sumDiff += ((l - r) * (l - r)).toDouble()
            }
        }
        assertTrue(sqrt(sumSqL / 20480.0) > 0.1)
        assertTrue(sqrt(sumSqR / 20480.0) > 0.1)
        assertTrue(sqrt(sumDiff / 20480.0) > 0.05)
    }

    @Test
    fun cricketChorusGeneratorAcceleratesTempoWithoutAlteringIndividualSampleSpeed() {
        val chirpFrames = (0.160f * sampleRate).toInt() // 160ms real-like chirp length
        val chirpToneHz = 4800.0
        val singleChirp = makeStereoTestPcm(frames = chirpFrames, freqHzL = chirpToneHz, freqHzR = chirpToneHz)
        val clips = List(12) { singleChirp }

        fun measureSoloAt(speed01: Float): Pair<Int, Double> {
            val gen = CricketChorusGenerator(sampleRate)
            gen.setChirpSamples(clips)
            gen.setMixPreset(CricketMixPreset.SOLO)
            gen.setSpeed(speed01)
            gen.reset()

            val blockFrames = 960 // 20ms
            val buf = FloatArray(blockFrames * 2)
            var burstCount = 0
            var inBurst = false
            var zcTotal = 0L
            var activeFrames = 0L

            // Simulate 6 seconds
            repeat(300) {
                buf.fill(0f)
                gen.mixInto(buf, blockFrames, 1.0f)
                var sumSq = 0.0
                for (s in buf) {
                    assertTrue(s.isFinite())
                    sumSq += (s * s).toDouble()
                }
                val rms = sqrt(sumSq / buf.size)
                val activeNow = rms > 0.05
                if (activeNow && !inBurst) {
                    burstCount++
                }
                inBurst = activeNow
                if (activeNow) {
                    for (f in 1 until blockFrames) {
                        val prev = buf[(f - 1) * 2]
                        val cur = buf[f * 2]
                        if (abs(prev) > 0.001f || abs(cur) > 0.001f) {
                            activeFrames++
                            if ((prev <= 0f && cur > 0f) || (prev >= 0f && cur < 0f)) {
                                zcTotal++
                            }
                        }
                    }
                }
            }
            val measuredHz = (zcTotal / 2.0) / (activeFrames.toDouble() / sampleRate)
            return burstCount to measuredHz
        }

        val (slowBursts, slowHz) = measureSoloAt(0.0f)
        val (fastBursts, fastHz) = measureSoloAt(1.0f)

        assertTrue(
            "Expected Fast tempo ($fastBursts chirps) to trigger >2.2x more often than Slow ($slowBursts chirps)",
            fastBursts >= slowBursts * 2.2
        )
        assertTrue(
            "Expected Slow chirp waveform frequency ($slowHz Hz) to stay at exact 1.0x ($chirpToneHz Hz)",
            abs(slowHz - chirpToneHz) < chirpToneHz * 0.04
        )
        assertTrue(
            "Expected Fast chirp waveform frequency ($fastHz Hz) to stay at exact 1.0x ($chirpToneHz Hz)",
            abs(fastHz - chirpToneHz) < chirpToneHz * 0.04
        )
    }

    @Test
    fun cricketChorusGeneratorScalesAcrossFourMixesFrom1To32Voices() {
        assertEquals(listOf(1, 4, 16, 32), CricketMixPreset.entries.map { it.voiceCount })

        val chirpFrames = (0.175f * sampleRate).toInt()
        val clips = List(12) { idx ->
            val f = 4300.0 + idx * 55.0
            makeStereoTestPcm(frames = chirpFrames, freqHzL = f, freqHzR = f + 30.0)
        }

        val activeRatios = mutableMapOf<CricketMixPreset, Double>()
        for (preset in CricketMixPreset.entries) {
            val gen = CricketChorusGenerator(sampleRate)
            gen.setChirpSamples(clips)
            gen.setMixPreset(preset)
            gen.setSpeed(0.35f)
            gen.reset()

            val blockFrames = 960 // 20ms
            val buf = FloatArray(blockFrames * 2)
            var activeBlocks = 0
            val totalBlocks = 150 // 3 seconds
            repeat(totalBlocks) {
                buf.fill(0f)
                gen.mixInto(buf, blockFrames, 1.0f)
                var sumSq = 0.0
                for (s in buf) {
                    assertTrue("Non-finite output for $preset", s.isFinite())
                    assertTrue("Excessive peak for $preset: $s", abs(s) < 1.8f)
                    sumSq += (s * s).toDouble()
                }
                if (sqrt(sumSq / buf.size) > 0.02) activeBlocks++
            }
            activeRatios[preset] = activeBlocks.toDouble() / totalBlocks
        }

        val soloRatio = activeRatios[CricketMixPreset.SOLO] ?: 0.0
        val fieldRatio = activeRatios[CricketMixPreset.FIELD] ?: 0.0
        assertTrue("Expected Solo cricket to have clear rhythmic gaps (ratio=$soloRatio)", soloRatio in 0.15..0.60)
        assertTrue("Expected 32-voice Field mix to be lush & dense (field=$fieldRatio vs solo=$soloRatio)", fieldRatio > 0.85)
    }

    @Test
    fun rainmakerGeneratorMixesSelectableRainWindAndThunderWithToggles() {
        val gen = RainmakerGenerator(sampleRate)
        val softRain = makeStereoTestPcm(frames = 24_000, freqHzL = 420.0, freqHzR = 450.0).map { (it / 8).toShort() }.toShortArray()
        val tinRoof = makeStereoTestPcm(frames = 24_000, freqHzL = 1800.0, freqHzR = 2100.0).map { (it / 4).toShort() }.toShortArray()
        val forestRain = makeStereoTestPcm(frames = 24_000, freqHzL = 620.0, freqHzR = 660.0).map { (it / 8).toShort() }.toShortArray()
        val quietWind = makeStereoTestPcm(frames = 24_000, freqHzL = 90.0, freqHzR = 110.0).map { (it / 10).toShort() }.toShortArray()
        val thunder1 = makeStereoTestPcm(frames = 24_000, freqHzL = 65.0, freqHzR = 72.0)
        val thunder2 = makeStereoTestPcm(frames = 24_000, freqHzL = 55.0, freqHzR = 60.0)

        gen.setRainPcm(RainType.SOFT_PATTER, softRain)
        gen.setRainPcm(RainType.TIN_ROOF, tinRoof)
        gen.setRainPcm(RainType.FOREST, forestRain)
        gen.setWindPcm(quietWind)
        gen.setThunderClips(listOf(thunder1, thunder2))
        gen.updateConfig(
            rainType = RainType.SOFT_PATTER,
            rainOn = true,
            rainLevel = 0.65f,
            windOn = true,
            windLevel = 0.35f,
            thunderOn = true,
            thunderLevel = 0.75f
        )

        val sliceFrames = 4800 // 100ms
        val buf = FloatArray(sliceFrames * 2)
        val rmsTimeline = mutableListOf<Double>()

        // Simulate 10 seconds (first rolling thunder triggers around ~3.2s)
        repeat(100) {
            buf.fill(0f)
            gen.mixInto(buf, sliceFrames, 1.0f)
            var sumSq = 0.0
            for (s in buf) {
                assertTrue(s.isFinite())
                sumSq += (s * s).toDouble()
            }
            rmsTimeline.add(sqrt(sumSq / buf.size))
        }

        val initialBedRms = rmsTimeline.take(15).average()
        val peakThunderRms = rmsTimeline.maxOrNull() ?: 0.0
        assertTrue("Expected continuous rain + wind bed ($initialBedRms)", initialBedRms > 0.01)
        assertTrue(
            "Expected rolling thunder rumble to rise clearly above bed (bed=$initialBedRms, peak=$peakThunderRms)",
            peakThunderRms > initialBedRms * 1.8
        )

        // Toggle all layers OFF and verify silence after smoothing settles
        gen.updateConfig(
            rainType = RainType.TIN_ROOF,
            rainOn = false,
            rainLevel = 0.8f,
            windOn = false,
            windLevel = 0.8f,
            thunderOn = false,
            thunderLevel = 0.8f
        )
        repeat(45) {
            buf.fill(0f)
            gen.mixInto(buf, sliceFrames, 1.0f)
        }
        buf.fill(0f)
        gen.mixInto(buf, sliceFrames, 1.0f)
        val mutedRms = sqrt(buf.sumOf { (it * it).toDouble() } / buf.size)
        assertTrue("Expected silence when Rain, Wind & Thunder are all toggled OFF (rms=$mutedRms)", mutedRms < 0.002)

        // Toggle Tin Roof Rain ON solo and verify crisp output
        gen.updateConfig(
            rainType = RainType.TIN_ROOF,
            rainOn = true,
            rainLevel = 0.8f,
            windOn = false,
            windLevel = 0f,
            thunderOn = false,
            thunderLevel = 0f
        )
        repeat(15) {
            buf.fill(0f)
            gen.mixInto(buf, sliceFrames, 1.0f)
        }
        val tinRoofRms = sqrt(buf.sumOf { (it * it).toDouble() } / buf.size)
        assertTrue("Expected audible Tin Roof rain when enabled (rms=$tinRoofRms)", tinRoofRms > 0.03)
    }

    @Test
    fun babblingBrookGeneratorMixesBrookAndTriggersRandomSoftBirdsWithToggles() {
        val gen = BabblingBrookGenerator(sampleRate)
        val quietBrook = makeStereoTestPcm(frames = 24_000, freqHzL = 260.0, freqHzR = 310.0).map { (it / 8).toShort() }.toShortArray()
        val bird1 = makeStereoTestPcm(frames = 12_000, freqHzL = 2200.0, freqHzR = 2400.0)
        val bird2 = makeStereoTestPcm(frames = 12_000, freqHzL = 2700.0, freqHzR = 2900.0)

        gen.setBrookPcm(quietBrook)
        gen.setBirdClips(listOf(bird1, bird2))
        gen.updateLayers(brookOn = true, brookLevel = 0.8f, birdsOn = true, birdsLevel = 0.9f)

        val sliceFrames = 4800 // 100ms
        val buf = FloatArray(sliceFrames * 2)
        val rmsTimeline = mutableListOf<Double>()

        // First bird triggers within 2.5 - 5.5s
        repeat(80) {
            buf.fill(0f)
            gen.mixInto(buf, sliceFrames, 1.0f)
            var sumSq = 0.0
            for (s in buf) {
                assertTrue(s.isFinite())
                sumSq += (s * s).toDouble()
            }
            rmsTimeline.add(sqrt(sumSq / buf.size))
        }

        val initialBrookRms = rmsTimeline.take(15).average()
        val peakWithBirdRms = rmsTimeline.maxOrNull() ?: 0.0
        assertTrue("Expected steady brook water stream ($initialBrookRms)", initialBrookRms > 0.01)
        assertTrue(
            "Expected soft bird chirp to trigger above brook stream (brook=$initialBrookRms, peak=$peakWithBirdRms)",
            peakWithBirdRms > initialBrookRms * 1.6
        )

        // Toggle both layers OFF -> silence
        gen.updateLayers(brookOn = false, brookLevel = 0.8f, birdsOn = false, birdsLevel = 0.9f)
        repeat(45) {
            buf.fill(0f)
            gen.mixInto(buf, sliceFrames, 1.0f)
        }
        buf.fill(0f)
        gen.mixInto(buf, sliceFrames, 1.0f)
        val mutedRms = sqrt(buf.sumOf { (it * it).toDouble() } / buf.size)
        assertTrue("Expected silence when Brook and Birds are toggled OFF (rms=$mutedRms)", mutedRms < 0.002)
    }

    @Test
    fun airplaneCabinGeneratorDefaultsChimesOffAndPlaysWhenEnabled() {
        val gen = AirplaneCabinGenerator(sampleRate)
        val quietCabin = makeStereoTestPcm(frames = 24_000, freqHzL = 120.0, freqHzR = 135.0).map { (it / 10).toShort() }.toShortArray()
        val chime = makeStereoTestPcm(frames = 14_400, freqHzL = 587.0, freqHzR = 493.0)

        gen.setCabinPcm(quietCabin)
        gen.setChimeClips(listOf(chime))

        val sliceFrames = 4800 // 100ms
        val buf = FloatArray(sliceFrames * 2)

        // Default OFF: run 12s and verify no chimes fire
        val offRms = mutableListOf<Double>()
        repeat(120) {
            buf.fill(0f)
            gen.mixInto(buf, sliceFrames, 1.0f)
            offRms.add(sqrt(buf.sumOf { (it * it).toDouble() } / buf.size))
        }
        val baseCabinRms = offRms.drop(10).average()
        val maxOffRms = offRms.drop(10).maxOrNull() ?: 0.0
        assertTrue("Expected steady cabin hum ($baseCabinRms)", baseCabinRms > 0.01)
        assertTrue(
            "Expected no chimes when default OFF (base=$baseCabinRms, max=$maxOffRms)",
            maxOffRms < baseCabinRms * 1.25
        )

        // Toggle ON: first chime plays within 6-10s
        gen.setChimesEnabled(true)
        val onRms = mutableListOf<Double>()
        repeat(130) {
            buf.fill(0f)
            gen.mixInto(buf, sliceFrames, 1.0f)
            onRms.add(sqrt(buf.sumOf { (it * it).toDouble() } / buf.size))
        }
        val maxOnRms = onRms.maxOrNull() ?: 0.0
        assertTrue(
            "Expected cabin chime to sound after toggling ON (base=$baseCabinRms, max=$maxOnRms)",
            maxOnRms > baseCabinRms * 1.8
        )
    }

    @Test
    fun customNoiseVectorSweepsMonotonicallyFromDeepBrownToBrightViolet() {
        val frames = 48_000
        fun measureAt(x: Float, y: Float): Double {
            val gen = CustomNoiseGenerator(sampleRate)
            gen.setVector(x, y)
            val warmup = FloatArray(1024 * 2)
            repeat(30) {
                warmup.fill(0f)
                gen.mixInto(warmup, 1024, 1.0f)
            }
            val buf = FloatArray(frames * 2)
            gen.mixInto(buf, frames, 1.0f)
            return brightnessMetric(buf, frames)
        }

        val brownB = measureAt(0.0f, 1.0f)
        val pinkB = measureAt(0.25f, 1.0f)
        val whiteB = measureAt(0.50f, 1.0f)
        val blueB = measureAt(0.75f, 1.0f)
        val violetB = measureAt(1.0f, 1.0f)
        val deepMuffledB = measureAt(0.50f, 0.0f)

        assertTrue("Expected Brown ($brownB) < Pink ($pinkB)", brownB < pinkB)
        assertTrue("Expected Pink ($pinkB) < White ($whiteB)", pinkB < whiteB)
        assertTrue("Expected White ($whiteB) < Blue ($blueB)", whiteB < blueB)
        assertTrue("Expected Blue ($blueB) < Violet ($violetB)", blueB < violetB)
        assertTrue("Expected Muffled Y=0 ($deepMuffledB) < Open Y=1 ($whiteB)", deepMuffledB < whiteB * 0.25)
    }

    @Test
    fun blizzardExhibitsDynamicGustModulationOverTime() {
        val gen = BlizzardGenerator(sampleRate)
        val blockFrames = 4800
        val buf = FloatArray(blockFrames * 2)
        val blockRms = mutableListOf<Double>()

        for (i in 0 until 120) {
            buf.fill(0f)
            gen.mixInto(buf, blockFrames, 1.0f)
            var sumSq = 0.0
            for (s in buf) sumSq += (s * s).toDouble()
            blockRms.add(sqrt(sumSq / buf.size))
        }

        val minRms = blockRms.minOrNull() ?: 0.0
        val maxRms = blockRms.maxOrNull() ?: 0.0
        assertTrue(
            "Expected Blizzard gusts to vary organically over 12s (min=$minRms, max=$maxRms)",
            maxRms > minRms * 1.25
        )
    }

    @Test
    fun customNoiseColorArgbMatchesExpectedSpectrumHues() {
        fun rgb(argb: Long): Triple<Int, Int, Int> = Triple(
            ((argb shr 16) and 0xFF).toInt(),
            ((argb shr 8) and 0xFF).toInt(),
            (argb and 0xFF).toInt()
        )

        val (brR, brG, brB) = rgb(CustomNoiseSpectrum.colorArgb(0.00f, 1.0f))
        assertTrue("Brown should be warm amber-brown (R > G > B)", brR > brG && brG > brB)

        val (grR, grG, grB) = rgb(CustomNoiseSpectrum.colorArgb(0.38f, 0.50f))
        assertTrue("Green mid-band should be green-dominant", grG > grR && grG > grB)

        val (whR, whG, whB) = rgb(CustomNoiseSpectrum.colorArgb(0.50f, 1.0f))
        assertTrue("White should be bright neutral", whR > 220 && whG > 220 && whB > 220)

        val (blR, blG, blB) = rgb(CustomNoiseSpectrum.colorArgb(0.75f, 1.0f))
        assertTrue("Blue should be blue-dominant", blB > blG && blB > blR)

        val (viR, viG, viB) = rgb(CustomNoiseSpectrum.colorArgb(1.00f, 1.0f))
        assertTrue("Violet should have high blue and red over green", viB > viG && viR > viG)
    }

    @Test
    fun perceptualVolumeCurveIsMonotonicAndPreciseAtLowLevels() {
        assertTrue(perceptualVolumeCurve(0f) == 0f)
        assertTrue(perceptualVolumeCurve(1f) == 1f)
        assertTrue(perceptualVolumeCurve(0.2f) < 0.1f)
        assertTrue(perceptualVolumeCurve(0.5f) < perceptualVolumeCurve(0.8f))
    }
}
