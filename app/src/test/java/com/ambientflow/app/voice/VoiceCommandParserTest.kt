package com.ambientflow.app.voice

import com.ambientflow.app.audio.AmbientSound
import com.ambientflow.app.audio.CricketMixPreset
import com.ambientflow.app.audio.RainType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

    @Test
    fun parsesAllColorNoiseVoiceCommandsToCustomVectorPad() {
        val brown = VoiceCommandParser.parse("Play Brown Noise") as VoiceCommand.PlayCustomColor
        assertEquals(0.00f, brown.x, 0.01f)

        val pink = VoiceCommandParser.parse("play pink noise") as VoiceCommand.PlayCustomColor
        assertEquals(0.25f, pink.x, 0.01f)

        val green = VoiceCommandParser.parse("play green noise") as VoiceCommand.PlayCustomColor
        assertEquals(0.38f, green.x, 0.01f)
        assertEquals(0.50f, green.y, 0.01f)

        val white = VoiceCommandParser.parse("play white noise") as VoiceCommand.PlayCustomColor
        assertEquals(0.50f, white.x, 0.01f)

        val blue = VoiceCommandParser.parse("play blue noise") as VoiceCommand.PlayCustomColor
        assertEquals(0.75f, blue.x, 0.01f)

        val violet = VoiceCommandParser.parse("play violet noise") as VoiceCommand.PlayCustomColor
        assertEquals(1.00f, violet.x, 0.01f)
    }

    @Test
    fun parsesRealSampleSoundscapeCommands() {
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.CUSTOM_NOISE), VoiceCommandParser.parse("play custom noise"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.BLIZZARD), VoiceCommandParser.parse("play blizzard"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.AIRPLANE), VoiceCommandParser.parse("play airplane noise"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.BABBLING_BROOK), VoiceCommandParser.parse("play babbling brook"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.BABBLING_BROOK), VoiceCommandParser.parse("play forest stream"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.CRICKETS), VoiceCommandParser.parse("play crickets"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.OCEAN), VoiceCommandParser.parse("play ocean waves"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.RAINMAKER), VoiceCommandParser.parse("play rainmaker"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.RAINMAKER), VoiceCommandParser.parse("play pattering soft rainfall"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.RAINMAKER), VoiceCommandParser.parse("play rain"))
        assertEquals(VoiceCommand.PlayRainType(RainType.TIN_ROOF), VoiceCommandParser.parse("play rain on a tin roof"))
        assertEquals(VoiceCommand.PlayRainType(RainType.TIN_ROOF), VoiceCommandParser.parse("play tin roof"))
        assertEquals(VoiceCommand.PlayRainType(RainType.FOREST), VoiceCommandParser.parse("play forest rain"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.CAMPFIRE), VoiceCommandParser.parse("play crackling campfire"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.CAMPFIRE), VoiceCommandParser.parse("play campfire"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.BOAT), VoiceCommandParser.parse("play boat ride"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.CAR), VoiceCommandParser.parse("play car ride"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.TRAIN), VoiceCommandParser.parse("play train"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.RAINMAKER), VoiceCommandParser.parse("play soft thunderstorm"))
        assertEquals(VoiceCommand.PlaySolo(AmbientSound.RAINMAKER), VoiceCommandParser.parse("play rolling thunder"))
    }

    @Test
    fun parsesCricketSpeedAndMixCommands() {
        assertEquals(VoiceCommand.SetCricketSpeed(0.12f), VoiceCommandParser.parse("cricket speed slow"))
        assertEquals(VoiceCommand.SetCricketSpeed(0.90f), VoiceCommandParser.parse("cricket speed fast"))
        assertEquals(VoiceCommand.AdjustCricketSpeed(0.22f), VoiceCommandParser.parse("crickets faster"))
        assertEquals(VoiceCommand.AdjustCricketSpeed(-0.22f), VoiceCommandParser.parse("crickets slower"))
        assertEquals(VoiceCommand.PlayCricketMix(CricketMixPreset.SOLO), VoiceCommandParser.parse("play single cricket"))
        assertEquals(VoiceCommand.PlayCricketMix(CricketMixPreset.SOLO), VoiceCommandParser.parse("play one cricket"))
        assertEquals(VoiceCommand.PlayCricketMix(CricketMixPreset.FEW), VoiceCommandParser.parse("play few crickets"))
        assertEquals(VoiceCommand.PlayCricketMix(CricketMixPreset.CHORUS), VoiceCommandParser.parse("play cricket chorus"))
        assertEquals(VoiceCommand.PlayCricketMix(CricketMixPreset.FIELD), VoiceCommandParser.parse("play field of crickets"))
    }

    @Test
    fun parsesMixingAddAndRemoveCommands() {
        assertEquals(VoiceCommand.AddSound(AmbientSound.CRICKETS), VoiceCommandParser.parse("add crickets"))
        assertEquals(VoiceCommand.AddSound(AmbientSound.CAMPFIRE), VoiceCommandParser.parse("add campfire"))
        assertEquals(VoiceCommand.AddSound(AmbientSound.TRAIN), VoiceCommandParser.parse("mix train"))
        assertEquals(VoiceCommand.AddSound(AmbientSound.BABBLING_BROOK), VoiceCommandParser.parse("add babbling brook"))
        assertEquals(VoiceCommand.AddSound(AmbientSound.RAINMAKER), VoiceCommandParser.parse("mix thunderstorm"))
        assertEquals(VoiceCommand.RemoveSound(AmbientSound.RAINMAKER), VoiceCommandParser.parse("remove rain"))
        assertEquals(VoiceCommand.RemoveSound(AmbientSound.AIRPLANE), VoiceCommandParser.parse("stop airplane"))
    }

    @Test
    fun parsesTransportVolumeAndSleepTimerCommands() {
        assertEquals(VoiceCommand.Stop, VoiceCommandParser.parse("stop"))
        assertEquals(VoiceCommand.Stop, VoiceCommandParser.parse("turn off"))
        assertEquals(VoiceCommand.Resume, VoiceCommandParser.parse("resume"))
        assertEquals(VoiceCommand.SetVolume(0.4f), VoiceCommandParser.parse("set volume to 40 percent"))
        assertEquals(VoiceCommand.SetVolume(0.0f), VoiceCommandParser.parse("mute"))
        assertEquals(VoiceCommand.AdjustVolume(0.15f), VoiceCommandParser.parse("louder"))
        assertEquals(VoiceCommand.AdjustVolume(-0.15f), VoiceCommandParser.parse("quieter"))
        assertEquals(VoiceCommand.SetSleepTimer(30), VoiceCommandParser.parse("sleep timer 30 minutes"))
        assertEquals(VoiceCommand.SetSleepTimer(120), VoiceCommandParser.parse("stop in 2 hours"))
        assertEquals(VoiceCommand.SetSleepTimer(null), VoiceCommandParser.parse("cancel timer"))
    }

    @Test
    fun returnsUnrecognizedForUnknownPhrases() {
        val result = VoiceCommandParser.parse("order pepperoni pizza")
        assertTrue(result is VoiceCommand.Unrecognized)
    }
}
