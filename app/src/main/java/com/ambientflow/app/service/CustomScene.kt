package com.ambientflow.app.service

import com.ambientflow.app.audio.AmbientSound
import com.ambientflow.app.audio.CricketMixPreset
import com.ambientflow.app.audio.RainType
import java.util.UUID
import kotlin.math.roundToInt

/**
 * A user-designed ambient soundscape preset that preserves all active sounds,
 * per-sound mix levels, background volume, and per-sound synthesis/layer controls.
 */
data class CustomScene(
    val id: String,
    val name: String,
    val savedAtMillis: Long,
    val activeMix: Map<AmbientSound, Float>,
    val masterVolume: Float,
    val cricketSpeed: Float,
    val cricketMix: CricketMixPreset,
    val customNoiseX: Float,
    val customNoiseY: Float,
    val airplaneChimesEnabled: Boolean,
    val brookConfig: BrookConfig,
    val rainmakerConfig: RainmakerConfig
) {
    val summary: String
        get() {
            if (activeMix.isEmpty()) return "Empty scene"
            val layers = activeMix.entries.joinToString(" + ") { (sound, vol) ->
                "${sound.displayName} ${(vol * 100f).roundToInt()}%"
            }
            return "$layers • Bg ${(masterVolume * 100f).roundToInt()}%"
        }
}

sealed interface SaveSceneResult {
    data class Saved(
        val scenes: List<CustomScene>,
        val scene: CustomScene,
        val overwritten: Boolean
    ) : SaveSceneResult

    data object EmptyName : SaveSceneResult
    data object EmptyMix : SaveSceneResult
    data class LimitReached(val maxCount: Int) : SaveSceneResult
}

/**
 * Pure-Kotlin Custom Scene state manager and JSON persistence codec (max 50 scenes).
 * Uses zero Android framework JSON classes so it runs identically in JVM unit tests and R8 builds.
 */
object CustomSceneManager {
    const val MAX_SCENES = 50
    const val MAX_NAME_LENGTH = 48

    fun normalizeName(rawName: String): String =
        rawName.trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH)

    fun saveScene(
        existing: List<CustomScene>,
        rawName: String,
        state: PlaybackUiState,
        nowMillis: Long = System.currentTimeMillis()
    ): SaveSceneResult {
        val cleanName = normalizeName(rawName)
        if (cleanName.isBlank()) return SaveSceneResult.EmptyName
        if (state.activeMix.isEmpty()) return SaveSceneResult.EmptyMix

        val sanitizedMix = LinkedHashMap<AmbientSound, Float>()
        state.activeMix.forEach { (sound, vol) ->
            sanitizedMix[sound] = vol.coerceIn(0.05f, 1f)
        }

        val matchingExisting = existing.firstOrNull { it.name.equals(cleanName, ignoreCase = true) }
        if (matchingExisting == null && existing.size >= MAX_SCENES) {
            return SaveSceneResult.LimitReached(MAX_SCENES)
        }

        val scene = CustomScene(
            id = matchingExisting?.id ?: UUID.randomUUID().toString(),
            name = cleanName,
            savedAtMillis = nowMillis,
            activeMix = sanitizedMix,
            masterVolume = state.masterVolume.coerceIn(0f, 1f),
            cricketSpeed = state.cricketSpeed.coerceIn(0f, 1f),
            cricketMix = state.cricketMix,
            customNoiseX = state.customNoiseX.coerceIn(0f, 1f),
            customNoiseY = state.customNoiseY.coerceIn(0f, 1f),
            airplaneChimesEnabled = state.airplaneChimesEnabled,
            brookConfig = BrookConfig(
                brookEnabled = state.brookConfig.brookEnabled,
                brookIntensity = state.brookConfig.brookIntensity.coerceIn(0f, 1f),
                birdsEnabled = state.brookConfig.birdsEnabled,
                birdsIntensity = state.brookConfig.birdsIntensity.coerceIn(0f, 1f)
            ),
            rainmakerConfig = RainmakerConfig(
                rainType = state.rainmakerConfig.rainType,
                rainEnabled = state.rainmakerConfig.rainEnabled,
                rainIntensity = state.rainmakerConfig.rainIntensity.coerceIn(0f, 1f),
                windEnabled = state.rainmakerConfig.windEnabled,
                windIntensity = state.rainmakerConfig.windIntensity.coerceIn(0f, 1f),
                thunderEnabled = state.rainmakerConfig.thunderEnabled,
                thunderIntensity = state.rainmakerConfig.thunderIntensity.coerceIn(0f, 1f)
            )
        )

        val remaining = existing.filterNot { it.id == scene.id }
        val updated = (listOf(scene) + remaining).take(MAX_SCENES)
        return SaveSceneResult.Saved(
            scenes = updated,
            scene = scene,
            overwritten = matchingExisting != null
        )
    }

    fun deleteScene(existing: List<CustomScene>, sceneId: String): List<CustomScene> =
        existing.filterNot { it.id == sceneId }

    fun applySceneToState(scene: CustomScene, current: PlaybackUiState): PlaybackUiState =
        current.copy(
            activeMix = LinkedHashMap(scene.activeMix),
            masterVolume = scene.masterVolume.coerceIn(0f, 1f),
            cricketSpeed = scene.cricketSpeed.coerceIn(0f, 1f),
            cricketMix = scene.cricketMix,
            customNoiseX = scene.customNoiseX.coerceIn(0f, 1f),
            customNoiseY = scene.customNoiseY.coerceIn(0f, 1f),
            airplaneChimesEnabled = scene.airplaneChimesEnabled,
            brookConfig = scene.brookConfig,
            rainmakerConfig = scene.rainmakerConfig,
            activeSceneId = scene.id,
            activeSceneName = scene.name
        )

    fun encodeList(scenes: List<CustomScene>): String {
        val sb = StringBuilder()
        sb.append('[')
        scenes.take(MAX_SCENES).forEachIndexed { index, scene ->
            if (index > 0) sb.append(',')
            sb.append('{')
            appendField(sb, "id", quoteJson(scene.id), first = true)
            appendField(sb, "name", quoteJson(scene.name))
            appendField(sb, "savedAt", scene.savedAtMillis.toString())
            appendField(sb, "masterVol", scene.masterVolume.toString())
            appendField(sb, "cricketSpeed", scene.cricketSpeed.toString())
            appendField(sb, "cricketMix", quoteJson(scene.cricketMix.id))
            appendField(sb, "customX", scene.customNoiseX.toString())
            appendField(sb, "customY", scene.customNoiseY.toString())
            appendField(sb, "planeChimes", scene.airplaneChimesEnabled.toString())
            appendField(sb, "brookOn", scene.brookConfig.brookEnabled.toString())
            appendField(sb, "brookInt", scene.brookConfig.brookIntensity.toString())
            appendField(sb, "birdsOn", scene.brookConfig.birdsEnabled.toString())
            appendField(sb, "birdsInt", scene.brookConfig.birdsIntensity.toString())
            appendField(sb, "rmType", quoteJson(scene.rainmakerConfig.rainType.id))
            appendField(sb, "rmRainOn", scene.rainmakerConfig.rainEnabled.toString())
            appendField(sb, "rmRainInt", scene.rainmakerConfig.rainIntensity.toString())
            appendField(sb, "rmWindOn", scene.rainmakerConfig.windEnabled.toString())
            appendField(sb, "rmWindInt", scene.rainmakerConfig.windIntensity.toString())
            appendField(sb, "rmThunderOn", scene.rainmakerConfig.thunderEnabled.toString())
            appendField(sb, "rmThunderInt", scene.rainmakerConfig.thunderIntensity.toString())

            sb.append(",\"mix\":{")
            scene.activeMix.entries.forEachIndexed { mixIdx, (sound, vol) ->
                if (mixIdx > 0) sb.append(',')
                sb.append(quoteJson(sound.id)).append(':').append(vol)
            }
            sb.append("}}")
        }
        sb.append(']')
        return sb.toString()
    }

    fun decodeList(json: String?): List<CustomScene> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val parsed = JsonParser(json).parseValue() as? List<*> ?: return emptyList()
            val out = mutableListOf<CustomScene>()
            for (item in parsed) {
                if (out.size >= MAX_SCENES) break
                val obj = item as? Map<*, *> ?: continue
                val id = (obj["id"] as? String)?.takeIf { it.isNotBlank() } ?: continue
                val name = normalizeName((obj["name"] as? String).orEmpty())
                if (name.isBlank()) continue

                val mixRaw = obj["mix"] as? Map<*, *> ?: continue
                val mix = LinkedHashMap<AmbientSound, Float>()
                for ((k, v) in mixRaw) {
                    val sound = AmbientSound.fromId(k as? String) ?: continue
                    val vol = (v as? Number)?.toFloat()?.coerceIn(0.05f, 1f) ?: continue
                    mix[sound] = vol
                }
                if (mix.isEmpty()) continue

                out.add(
                    CustomScene(
                        id = id,
                        name = name,
                        savedAtMillis = (obj["savedAt"] as? Number)?.toLong() ?: 0L,
                        activeMix = mix,
                        masterVolume = (obj["masterVol"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.72f,
                        cricketSpeed = (obj["cricketSpeed"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.50f,
                        cricketMix = CricketMixPreset.fromId(obj["cricketMix"] as? String),
                        customNoiseX = (obj["customX"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.35f,
                        customNoiseY = (obj["customY"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.65f,
                        airplaneChimesEnabled = (obj["planeChimes"] as? Boolean) ?: false,
                        brookConfig = BrookConfig(
                            brookEnabled = (obj["brookOn"] as? Boolean) ?: true,
                            brookIntensity = (obj["brookInt"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.80f,
                            birdsEnabled = (obj["birdsOn"] as? Boolean) ?: true,
                            birdsIntensity = (obj["birdsInt"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.65f
                        ),
                        rainmakerConfig = RainmakerConfig(
                            rainType = RainType.fromId(obj["rmType"] as? String),
                            rainEnabled = (obj["rmRainOn"] as? Boolean) ?: true,
                            rainIntensity = (obj["rmRainInt"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.65f,
                            windEnabled = (obj["rmWindOn"] as? Boolean) ?: true,
                            windIntensity = (obj["rmWindInt"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.35f,
                            thunderEnabled = (obj["rmThunderOn"] as? Boolean) ?: true,
                            thunderIntensity = (obj["rmThunderInt"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.55f
                        )
                    )
                )
            }
            out
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun appendField(sb: StringBuilder, key: String, rawValue: String, first: Boolean = false) {
        if (!first) sb.append(',')
        sb.append('"').append(key).append("\":").append(rawValue)
    }

    private fun quoteJson(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private class JsonParser(private val src: String) {
        private var pos = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (pos >= src.length) return null
            return when (src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> expectLiteral("true", true)
                'f' -> expectLiteral("false", false)
                'n' -> expectLiteral("null", null)
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == '}') {
                pos++
                return map
            }
            while (pos < src.length) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                if (pos >= src.length || src[pos] != ':') throw IllegalArgumentException("Expected ':'")
                pos++
                val value = parseValue()
                map[key] = value
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == '}') {
                    pos++
                    return map
                } else {
                    throw IllegalArgumentException("Expected ',' or '}'")
                }
            }
            throw IllegalArgumentException("Unterminated object")
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (pos < src.length && src[pos] == ']') {
                pos++
                return list
            }
            while (pos < src.length) {
                list.add(parseValue())
                skipWhitespace()
                if (pos < src.length && src[pos] == ',') {
                    pos++
                } else if (pos < src.length && src[pos] == ']') {
                    pos++
                    return list
                } else {
                    throw IllegalArgumentException("Expected ',' or ']'")
                }
            }
            throw IllegalArgumentException("Unterminated array")
        }

        private fun parseString(): String {
            if (pos >= src.length || src[pos] != '"') throw IllegalArgumentException("Expected '\"'")
            pos++
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (pos < src.length && src[pos] == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun <T> expectLiteral(lit: String, value: T): T {
            if (!src.startsWith(lit, pos)) throw IllegalArgumentException("Expected $lit")
            pos += lit.length
            return value
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
