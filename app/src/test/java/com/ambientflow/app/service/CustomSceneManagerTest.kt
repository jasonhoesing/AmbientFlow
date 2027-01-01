package com.ambientflow.app.service

import com.ambientflow.app.audio.AmbientSound
import com.ambientflow.app.audio.CricketMixPreset
import com.ambientflow.app.audio.RainType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomSceneManagerTest {

    private fun sampleState(): PlaybackUiState = PlaybackUiState(
        activeMix = linkedMapOf(
            AmbientSound.RAINMAKER to 0.84f,
            AmbientSound.CAMPFIRE to 0.42f,
            AmbientSound.CUSTOM_NOISE to 0.31f
        ),
        masterVolume = 0.68f,
        cricketSpeed = 0.77f,
        cricketMix = CricketMixPreset.CHORUS,
        customNoiseX = 0.18f,
        customNoiseY = 0.91f,
        airplaneChimesEnabled = true,
        brookConfig = BrookConfig(
            brookEnabled = true,
            brookIntensity = 0.62f,
            birdsEnabled = false,
            birdsIntensity = 0.25f
        ),
        rainmakerConfig = RainmakerConfig(
            rainType = RainType.TIN_ROOF,
            rainEnabled = true,
            rainIntensity = 0.73f,
            windEnabled = true,
            windIntensity = 0.44f,
            thunderEnabled = true,
            thunderIntensity = 0.58f
        )
    )

    @Test
    fun saveAndEncodeDecodePreservesAllAudioLevels() {
        val state = sampleState()
        val result = CustomSceneManager.saveScene(
            existing = emptyList(),
            rawName = "Cozy \"Cabin\" Rain & Fire",
            state = state,
            nowMillis = 123456789L
        )
        assertTrue(result is SaveSceneResult.Saved)
        val saved = result as SaveSceneResult.Saved
        assertFalse(saved.overwritten)
        assertEquals(1, saved.scenes.size)

        val json = CustomSceneManager.encodeList(saved.scenes)
        val decoded = CustomSceneManager.decodeList(json)
        assertEquals(1, decoded.size)

        val restoredScene = decoded.first()
        assertEquals("Cozy \"Cabin\" Rain & Fire", restoredScene.name)
        assertEquals(state.activeMix, restoredScene.activeMix)
        assertEquals(state.masterVolume, restoredScene.masterVolume, 1e-4f)
        assertEquals(state.cricketSpeed, restoredScene.cricketSpeed, 1e-4f)
        assertEquals(state.cricketMix, restoredScene.cricketMix)
        assertEquals(state.customNoiseX, restoredScene.customNoiseX, 1e-4f)
        assertEquals(state.customNoiseY, restoredScene.customNoiseY, 1e-4f)
        assertEquals(state.airplaneChimesEnabled, restoredScene.airplaneChimesEnabled)
        assertEquals(state.brookConfig, restoredScene.brookConfig)
        assertEquals(state.rainmakerConfig, restoredScene.rainmakerConfig)

        val applied = CustomSceneManager.applySceneToState(restoredScene, PlaybackUiState())
        assertEquals(state.activeMix, applied.activeMix)
        assertEquals(state.masterVolume, applied.masterVolume, 1e-4f)
        assertEquals(state.rainmakerConfig, applied.rainmakerConfig)
        assertEquals(state.brookConfig, applied.brookConfig)
        assertEquals(restoredScene.id, applied.activeSceneId)
        assertEquals(restoredScene.name, applied.activeSceneName)
    }

    @Test
    fun enforcesFiftySceneMaximumAndAllowsOverwriteAtLimit() {
        var scenes = emptyList<CustomScene>()
        val baseState = sampleState()

        for (i in 1..CustomSceneManager.MAX_SCENES) {
            val res = CustomSceneManager.saveScene(
                existing = scenes,
                rawName = "Scene $i",
                state = baseState.copy(masterVolume = (i / 50f).coerceIn(0.1f, 1f)),
                nowMillis = i.toLong()
            )
            assertTrue("Expected save $i to succeed", res is SaveSceneResult.Saved)
            scenes = (res as SaveSceneResult.Saved).scenes
        }
        assertEquals(50, scenes.size)

        // 51st unique name must be blocked
        val blocked = CustomSceneManager.saveScene(
            existing = scenes,
            rawName = "Scene 51",
            state = baseState
        )
        assertEquals(SaveSceneResult.LimitReached(50), blocked)

        // Overwriting an existing name (case-insensitive) at 50/50 must succeed
        val updatedState = baseState.copy(masterVolume = 0.93f)
        val overwritten = CustomSceneManager.saveScene(
            existing = scenes,
            rawName = "scene 10",
            state = updatedState
        )
        assertTrue(overwritten is SaveSceneResult.Saved)
        val savedOverwrite = overwritten as SaveSceneResult.Saved
        assertTrue(savedOverwrite.overwritten)
        assertEquals(50, savedOverwrite.scenes.size)
        assertEquals(0.93f, savedOverwrite.scene.masterVolume, 1e-4f)

        // Deleting one frees a slot for a brand-new scene
        val afterDelete = CustomSceneManager.deleteScene(savedOverwrite.scenes, savedOverwrite.scene.id)
        assertEquals(49, afterDelete.size)
        val nowAllowed = CustomSceneManager.saveScene(
            existing = afterDelete,
            rawName = "Scene 51",
            state = baseState
        )
        assertTrue(nowAllowed is SaveSceneResult.Saved)
        assertEquals(50, (nowAllowed as SaveSceneResult.Saved).scenes.size)
    }

    @Test
    fun rejectsBlankNameAndEmptyMix() {
        val blank = CustomSceneManager.saveScene(emptyList(), "   ", sampleState())
        assertEquals(SaveSceneResult.EmptyName, blank)

        val emptyMix = CustomSceneManager.saveScene(
            emptyList(),
            "Quiet",
            sampleState().copy(activeMix = emptyMap())
        )
        assertEquals(SaveSceneResult.EmptyMix, emptyMix)
    }
}
