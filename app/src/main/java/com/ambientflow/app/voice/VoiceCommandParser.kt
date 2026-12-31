package com.ambientflow.app.voice

import com.ambientflow.app.audio.AmbientSound
import com.ambientflow.app.audio.CricketMixPreset
import com.ambientflow.app.audio.RainType
import java.util.Locale

sealed class VoiceCommand {
    data class PlaySolo(val sound: AmbientSound) : VoiceCommand()
    data class AddSound(val sound: AmbientSound) : VoiceCommand()
    data class RemoveSound(val sound: AmbientSound) : VoiceCommand()
    data class PlayCustomColor(val x: Float, val y: Float, val label: String) : VoiceCommand()
    data class PlayRainType(val rainType: RainType) : VoiceCommand()
    data class PlayCricketMix(val mix: CricketMixPreset) : VoiceCommand()
    data class SetCricketSpeed(val speed01: Float) : VoiceCommand()
    data class AdjustCricketSpeed(val delta01: Float) : VoiceCommand()
    data object Stop : VoiceCommand()
    data object Resume : VoiceCommand()
    data object NextSound : VoiceCommand()
    data object PreviousSound : VoiceCommand()
    data class SetVolume(val volume01: Float) : VoiceCommand()
    data class AdjustVolume(val delta01: Float) : VoiceCommand()
    data class SetSleepTimer(val minutes: Int?) : VoiceCommand()
    data class Unrecognized(val rawText: String) : VoiceCommand()
}

/**
 * Natural-language voice command parser for direct ambient sound control.
 */
object VoiceCommandParser {

    private val numberWords = mapOf(
        "zero" to 0, "ten" to 10, "fifteen" to 15, "twenty" to 20, "twenty five" to 25,
        "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70,
        "seventy five" to 75, "eighty" to 80, "ninety" to 90, "hundred" to 100,
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5
    )

    private val sortedAliases: List<Pair<String, AmbientSound>> = AmbientSound.entries
        .flatMap { sound -> sound.voiceAliases.map { alias -> alias.lowercase(Locale.US) to sound } }
        .sortedByDescending { it.first.length }

    private val colorNoisePresets: List<Triple<Regex, Pair<Float, Float>, String>> = listOf(
        Triple(Regex("(^|\\s)(brown noise|red noise|deep noise|brownian|brown)($|\\s)"), 0.00f to 0.94f, "Brown Noise"),
        Triple(Regex("(^|\\s)(pink noise|pink)($|\\s)"), 0.25f to 0.94f, "Pink Noise"),
        Triple(Regex("(^|\\s)(green noise|nature noise|forest noise|green)($|\\s)"), 0.38f to 0.50f, "Green Noise"),
        Triple(Regex("(^|\\s)(white noise|tv static|static|white)($|\\s)"), 0.50f to 0.94f, "White Noise"),
        Triple(Regex("(^|\\s)(blue noise|blue)($|\\s)"), 0.75f to 0.94f, "Blue Noise"),
        Triple(Regex("(^|\\s)(violet noise|purple noise|violet|purple)($|\\s)"), 1.00f to 0.94f, "Violet Noise")
    )

    fun parse(rawInput: String): VoiceCommand {
        val cleaned = rawInput
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9%\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleaned.isEmpty()) return VoiceCommand.Unrecognized(rawInput)

        // 1. Sleep timer commands
        if (cleaned.contains("cancel timer") || cleaned.contains("clear timer") || cleaned.contains("timer off")) {
            return VoiceCommand.SetSleepTimer(null)
        }
        val timerMatch = Regex("(?:sleep\\s+timer|timer|stop\\s+in|turn\\s+off\\s+in)\\s+(?:for\\s+)?(\\d+|one|two|three|fifteen|thirty|forty\\s+five|sixty)\\s*(hour|hours|hr|hrs|minute|minutes|min|mins)?")
            .find(cleaned)
        if (timerMatch != null) {
            val rawNum = timerMatch.groupValues[1]
            val unit = timerMatch.groupValues[2]
            val amount = rawNum.toIntOrNull() ?: numberWords[rawNum] ?: 30
            val minutes = if (unit.startsWith("h")) amount * 60 else amount
            return VoiceCommand.SetSleepTimer(minutes.coerceIn(1, 480))
        }

        // 2. Cricket speed & mix voice commands
        if (cleaned.contains("cricket")) {
            if (cleaned.contains("faster") || cleaned.contains("speed up")) {
                return VoiceCommand.AdjustCricketSpeed(0.22f)
            }
            if (cleaned.contains("slower") || cleaned.contains("slow down")) {
                return VoiceCommand.AdjustCricketSpeed(-0.22f)
            }
            if (cleaned.contains("speed")) {
                when {
                    cleaned.contains("slow") -> return VoiceCommand.SetCricketSpeed(0.12f)
                    cleaned.contains("medium") || cleaned.contains("normal") || cleaned.contains("natural") ->
                        return VoiceCommand.SetCricketSpeed(0.50f)
                    cleaned.contains("fast") -> return VoiceCommand.SetCricketSpeed(0.90f)
                }
            }
            when {
                Regex("(^|\\s)(single|one|lone|solo|1)\\s+cricket").containsMatchIn(cleaned) ->
                    return VoiceCommand.PlayCricketMix(CricketMixPreset.SOLO)
                Regex("(^|\\s)(few|four|4)\\s+crickets?").containsMatchIn(cleaned) ->
                    return VoiceCommand.PlayCricketMix(CricketMixPreset.FEW)
                Regex("(^|\\s)(chorus|16|sixteen)\\s+crickets?|cricket\\s+chorus").containsMatchIn(cleaned) ->
                    return VoiceCommand.PlayCricketMix(CricketMixPreset.CHORUS)
                Regex("(^|\\s)(field|32|thirty two|full field)\\s+(?:of\\s+)?crickets?|crickets?\\s+field").containsMatchIn(cleaned) ->
                    return VoiceCommand.PlayCricketMix(CricketMixPreset.FIELD)
            }
        }

        // 3. Volume commands
        if (cleaned == "mute" || cleaned == "mute background" || cleaned == "silence") {
            return VoiceCommand.SetVolume(0f)
        }
        if (cleaned.contains("louder") || cleaned.contains("volume up") || cleaned.contains("turn up") || cleaned.contains("increase volume")) {
            return VoiceCommand.AdjustVolume(0.15f)
        }
        if (cleaned.contains("quieter") || cleaned.contains("softer") || cleaned.contains("volume down") || cleaned.contains("turn down") || cleaned.contains("lower volume") || cleaned.contains("decrease volume")) {
            return VoiceCommand.AdjustVolume(-0.15f)
        }
        val volumeRegex = Regex("(?:set\\s+)?(?:background\\s+)?volume\\s+(?:to\\s+)?(\\d{1,3}|zero|ten|twenty\\s+five|twenty|thirty|forty|fifty|sixty|seventy\\s+five|seventy|eighty|ninety|hundred)\\s*(?:percent|%)?")
        val volumeMatch = volumeRegex.find(cleaned)
        if (volumeMatch != null) {
            val token = volumeMatch.groupValues[1]
            val pct = token.toIntOrNull() ?: numberWords[token]
            if (pct != null) {
                return VoiceCommand.SetVolume((pct.coerceIn(0, 100)) / 100f)
            }
        }

        // 4. Specific Rainmaker rain-type voice shortcuts ("tin roof", "forest rain")
        if (Regex("(^|\\s)(tin roof|metal roof|rain on a tin roof|rain on tin roof|tin roof rain)($|\\s)").containsMatchIn(cleaned)) {
            return VoiceCommand.PlayRainType(RainType.TIN_ROOF)
        }
        if (Regex("(^|\\s)(forest rain|rain in the forest|woodland rain)($|\\s)").containsMatchIn(cleaned)) {
            return VoiceCommand.PlayRainType(RainType.FOREST)
        }

        // 5. All noise colors route seamlessly to the X-Y Vector Spectrum Control
        for ((regex, coords, label) in colorNoisePresets) {
            if (regex.containsMatchIn(cleaned)) {
                if (cleaned.startsWith("remove ") || cleaned.startsWith("stop ") || cleaned.startsWith("mute ") ||
                    cleaned.startsWith("turn off ")
                ) {
                    return VoiceCommand.RemoveSound(AmbientSound.CUSTOM_NOISE)
                }
                return VoiceCommand.PlayCustomColor(x = coords.first, y = coords.second, label = label)
            }
        }

        // 6. Soundscape matching (Play / Add / Remove)
        val matchedSound = findSound(cleaned)
        if (matchedSound != null) {
            if (cleaned.startsWith("remove ") || cleaned.startsWith("stop ") || cleaned.startsWith("mute ") ||
                cleaned.startsWith("turn off ") || cleaned.contains(" remove ") || cleaned.contains(" without ")
            ) {
                return VoiceCommand.RemoveSound(matchedSound)
            }
            if (cleaned.startsWith("add ") || cleaned.startsWith("mix ") || cleaned.startsWith("layer ") ||
                cleaned.startsWith("blend ") || cleaned.contains(" add ") || cleaned.contains(" mix ")
            ) {
                return VoiceCommand.AddSound(matchedSound)
            }
            return VoiceCommand.PlaySolo(matchedSound)
        }

        // 7. General transport commands
        if (cleaned == "stop" || cleaned == "pause" || cleaned.contains("turn off") ||
            cleaned.contains("shut off") || cleaned.contains("stop playing") || cleaned.contains("stop noise") ||
            cleaned.contains("stop audio") || cleaned.contains("stop sound")
        ) {
            return VoiceCommand.Stop
        }
        if (cleaned == "play" || cleaned == "start" || cleaned == "resume" ||
            cleaned.contains("resume playback") || cleaned.contains("start playing") || cleaned.contains("unpause")
        ) {
            return VoiceCommand.Resume
        }
        if (cleaned.contains("next") || cleaned.contains("skip")) {
            return VoiceCommand.NextSound
        }
        if (cleaned.contains("previous") || cleaned.contains("back")) {
            return VoiceCommand.PreviousSound
        }

        return VoiceCommand.Unrecognized(rawInput)
    }

    private fun findSound(normalizedText: String): AmbientSound? {
        for ((alias, sound) in sortedAliases) {
            val regex = Regex("(^|\\s)${Regex.escape(alias)}($|\\s)")
            if (regex.containsMatchIn(normalizedText)) {
                return sound
            }
        }
        return null
    }
}
