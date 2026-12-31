package com.ambientflow.app.audio

/**
 * Selectable real-audio rain varieties inside Rainmaker.
 */
enum class RainType(
    val id: String,
    val displayName: String,
    val accentHex: Long
) {
    SOFT_PATTER("soft_patter", "Soft Patter", 0xFF22D3EE),
    TIN_ROOF("tin_roof", "Tin Roof", 0xFFFB923C),
    FOREST("forest", "Forest Rain", 0xFF34D399);

    companion object {
        fun fromId(id: String?): RainType = entries.firstOrNull { it.id == id } ?: SOFT_PATTER
    }
}

/**
 * Four real-sample cricket mixes stepping by 4x from a single lone cricket up to a 32-voice field:
 * 1 (Solo) -> 4 (Few) -> 16 (Chorus) -> 32 (Field).
 */
enum class CricketMixPreset(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val voiceCount: Int,
    val description: String
) {
    SOLO(
        id = "solo",
        displayName = "Single Cricket",
        shortLabel = "1 • Solo",
        voiceCount = 1,
        description = "One lone cricket chirping at a steady natural rhythm"
    ),
    FEW(
        id = "few",
        displayName = "A Few",
        shortLabel = "4 • Few",
        voiceCount = 4,
        description = "Four individual crickets answering across the yard"
    ),
    CHORUS(
        id = "chorus",
        displayName = "Chorus",
        shortLabel = "16 • Chorus",
        voiceCount = 16,
        description = "Sixteen layered crickets in a warm evening chorus"
    ),
    FIELD(
        id = "field",
        displayName = "Full Field",
        shortLabel = "32 • Field",
        voiceCount = 32,
        description = "Thirty-two crickets spanning a wide summer field"
    );

    companion object {
        fun fromId(id: String?): CricketMixPreset = entries.firstOrNull { it.id == id } ?: FEW
    }
}

/**
 * Unified UI panel categories:
 * 1. Color Noise (spectrum pad at the top)
 * 2. Nature Ambiance (consolidated nature soundscapes)
 * 3. Travel Ambience (airplane, boat, car & train rides)
 */
enum class SoundCategory(val displayName: String) {
    SPECTRUM("Color Noise"),
    NATURE("Nature Ambiance"),
    TRAVEL("Travel Ambience")
}

/**
 * Main soundscape catalog grouped by unified panel category:
 * - Spectrum: Color Noise
 * - Nature Ambiance (alphabetical): Babbling Brook, Blizzard, Crackling Campfire, Crickets, Ocean Waves, Rainmaker
 * - Travel Ambience (alphabetical): Airplane Cabin, Boat Ride, Car Ride, Train Ride
 */
enum class AmbientSound(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val category: SoundCategory,
    val defaultMixVolume: Float,
    val accentHex: Long,
    val usesRealSample: Boolean,
    val voiceAliases: List<String>
) {
    CUSTOM_NOISE(
        id = "custom_noise",
        displayName = "Color Noise",
        subtitle = "Blend smoothly across Brown, Pink, Green, White, Blue & Violet",
        category = SoundCategory.SPECTRUM,
        defaultMixVolume = 0.80f,
        accentHex = 0xFFC084FC,
        usesRealSample = false,
        voiceAliases = listOf(
            "custom noise", "custom", "custom color", "color noise",
            "spectrum noise", "vector noise"
        )
    ),
    BABBLING_BROOK(
        id = "babbling_brook",
        displayName = "Babbling Brook",
        subtitle = "Real woodland stream & occasional soft bird chirps",
        category = SoundCategory.NATURE,
        defaultMixVolume = 0.84f,
        accentHex = 0xFF34D399,
        usesRealSample = true,
        voiceAliases = listOf(
            "babbling brook", "brook", "stream", "creek", "river",
            "brook and birds", "birds", "forest stream", "mountain stream"
        )
    ),
    BLIZZARD(
        id = "blizzard",
        displayName = "Blizzard",
        subtitle = "Arctic winter wind & blowing snowstorm",
        category = SoundCategory.NATURE,
        defaultMixVolume = 0.85f,
        accentHex = 0xFF38BDF8,
        usesRealSample = false,
        voiceAliases = listOf(
            "blizzard", "snowstorm", "snow storm", "winter wind", "arctic wind",
            "snow", "winter storm", "howling wind", "ice storm", "cold wind", "wind"
        )
    ),
    CAMPFIRE(
        id = "campfire",
        displayName = "Crackling Campfire",
        subtitle = "Warm glowing embers & cozy wood fire crackles",
        category = SoundCategory.NATURE,
        defaultMixVolume = 0.86f,
        accentHex = 0xFFF97316,
        usesRealSample = true,
        voiceAliases = listOf(
            "crackling campfire", "campfire", "camp fire", "fireplace",
            "crackling fire", "wood fire", "bonfire", "fire"
        )
    ),
    CRICKETS(
        id = "crickets",
        displayName = "Crickets",
        subtitle = "Real sampled cricket chirps • 1 to 32 voices & natural tempo",
        category = SoundCategory.NATURE,
        defaultMixVolume = 0.82f,
        accentHex = 0xFF4ADE80,
        usesRealSample = true,
        voiceAliases = listOf(
            "crickets", "cricket", "night crickets", "forest crickets",
            "night sounds", "summer night", "forest night", "insects"
        )
    ),
    OCEAN(
        id = "ocean",
        displayName = "Ocean Waves",
        subtitle = "Real stereo shoreline surf & fizzing seafoam",
        category = SoundCategory.NATURE,
        defaultMixVolume = 0.85f,
        accentHex = 0xFF2DD4BF,
        usesRealSample = true,
        voiceAliases = listOf("ocean", "ocean waves", "waves", "sea", "surf", "beach", "water")
    ),
    RAINMAKER(
        id = "rainmaker",
        displayName = "Rainmaker",
        subtitle = "Custom rain, wind & occasional rolling thunder",
        category = SoundCategory.NATURE,
        defaultMixVolume = 0.88f,
        accentHex = 0xFF818CF8,
        usesRealSample = true,
        voiceAliases = listOf(
            "rainmaker", "rain maker", "rain", "rainfall", "soft rain",
            "pattering soft rainfall", "pattering rain", "gentle rain",
            "thunderstorm", "soft thunderstorm", "rolling thunder", "thunder", "storm"
        )
    ),
    AIRPLANE(
        id = "airplane",
        displayName = "Airplane Cabin",
        subtitle = "Real in-flight cabin audio • occasional cabin chimes",
        category = SoundCategory.TRAVEL,
        defaultMixVolume = 0.85f,
        accentHex = 0xFF60A5FA,
        usesRealSample = true,
        voiceAliases = listOf(
            "airplane", "airplane noise", "plane", "plane noise", "cabin",
            "cabin noise", "jet", "flight", "aeroplane", "aircraft"
        )
    ),
    BOAT(
        id = "boat",
        displayName = "Boat Ride",
        subtitle = "Hull gliding smoothly through calm water & bow waves",
        category = SoundCategory.TRAVEL,
        defaultMixVolume = 0.85f,
        accentHex = 0xFF0EA5E9,
        usesRealSample = true,
        voiceAliases = listOf(
            "boat ride", "riding on a boat", "on a boat", "boat", "sailboat",
            "sailing", "ship", "yacht", "ferry"
        )
    ),
    CAR(
        id = "car",
        displayName = "Car Ride",
        subtitle = "Smooth highway cabin hum & steady asphalt road roll",
        category = SoundCategory.TRAVEL,
        defaultMixVolume = 0.84f,
        accentHex = 0xFFF59E0B,
        usesRealSample = true,
        voiceAliases = listOf(
            "car ride", "in a car", "riding in a car", "car", "car driving",
            "driving", "highway", "road trip", "automobile"
        )
    ),
    TRAIN(
        id = "train",
        displayName = "Train Ride",
        subtitle = "Quiet passenger carriage gliding steadily along the rails",
        category = SoundCategory.TRAVEL,
        defaultMixVolume = 0.85f,
        accentHex = 0xFFA855F7,
        usesRealSample = true,
        voiceAliases = listOf(
            "train ride", "on a train", "riding on a train", "train",
            "railway", "railroad", "rail", "locomotive"
        )
    );

    companion object {
        val natureSounds: List<AmbientSound> = entries.filter { it.category == SoundCategory.NATURE }
        val travelSounds: List<AmbientSound> = entries.filter { it.category == SoundCategory.TRAVEL }

        fun fromId(id: String?): AmbientSound? = when (id) {
            "white_noise", "brown_noise", "pink_noise", "green_noise" -> CUSTOM_NOISE
            "rain", "soft_rain", "tin_roof_rain", "thunderstorm" -> RAINMAKER
            else -> entries.firstOrNull { it.id == id }
        }
    }
}

/**
 * Helper describing any (x, y) point on the Color Noise X-Y vector pad.
 */
object CustomNoiseSpectrum {
    fun describe(x: Float, y: Float): String {
        val cx = x.coerceIn(0f, 1f)
        val cy = y.coerceIn(0f, 1f)

        val colorName = when {
            cx < 0.13f -> "Brown"
            cx < 0.37f -> "Pink"
            cx < 0.63f -> "White"
            cx < 0.87f -> "Blue"
            else -> "Violet"
        }

        return when {
            cy < 0.22f -> "Deep Muffled $colorName"
            cy in 0.34f..0.66f && cx in 0.24f..0.58f -> "Lush Green Mid-Band"
            cy in 0.22f..0.72f -> "Focused Mid $colorName"
            else -> "Full $colorName Noise"
        }
    }

    fun slopeDbPerOctave(x: Float): Float {
        return -6f + 12f * x.coerceIn(0f, 1f)
    }

    /**
     * Computes a luminous ARGB hex color that smoothly matches the chosen noise color
     * at (x, y): Brown -> Pink -> Green (center mid-band) -> White -> Blue -> Violet.
     */
    fun colorArgb(x: Float, y: Float): Long {
        val cx = x.coerceIn(0f, 1f)
        val cy = y.coerceIn(0f, 1f)

        val stops = arrayOf(
            intArrayOf(217, 119, 6),    // 0.00 Brown
            intArrayOf(244, 114, 182),  // 0.25 Pink
            intArrayOf(241, 245, 249),  // 0.50 White
            intArrayOf(59, 130, 246),   // 0.75 Blue
            intArrayOf(168, 85, 247)    // 1.00 Violet
        )

        val scaled = cx * 4f
        val idx0 = scaled.toInt().coerceIn(0, 3)
        val idx1 = (idx0 + 1).coerceIn(0, 4)
        val frac = (scaled - idx0).coerceIn(0f, 1f)

        var r = stops[idx0][0] + (stops[idx1][0] - stops[idx0][0]) * frac
        var g = stops[idx0][1] + (stops[idx1][1] - stops[idx0][1]) * frac
        var b = stops[idx0][2] + (stops[idx1][2] - stops[idx0][2]) * frac

        val dx = (cx - 0.38f) / 0.20f
        val dy = (cy - 0.50f) / 0.22f
        val greenWeight = kotlin.math.exp(-(dx * dx + dy * dy).toDouble()).toFloat().coerceIn(0f, 1f)
        if (greenWeight > 0.01f) {
            r = r * (1f - greenWeight) + 34f * greenWeight
            g = g * (1f - greenWeight) + 197f * greenWeight
            b = b * (1f - greenWeight) + 94f * greenWeight
        }

        val depthScale = 0.72f + 0.28f * cy
        val ri = (r * depthScale).toInt().coerceIn(0, 255)
        val gi = (g * depthScale).toInt().coerceIn(0, 255)
        val bi = (b * depthScale).toInt().coerceIn(0, 255)

        return (0xFFL shl 24) or (ri.toLong() shl 16) or (gi.toLong() shl 8) or bi.toLong()
    }
}

/**
 * Natural cricket chirp speed mapping (Dolbear's Law biological range).
 * Stays strictly within natural cool-evening (~1.05/s) to warm-summer-night (~3.65/s) limits.
 */
object CricketSpeedScale {
    const val MIN_NATURAL_HZ: Float = 0.95f
    const val MAX_NATURAL_HZ: Float = 3.85f

    fun chirpsPerSecond(speed01: Float): Float {
        val s = speed01.coerceIn(0f, 1f)
        return 1.05f + s * 2.60f
    }

    fun tempoRatio(speed01: Float): Float {
        val s = speed01.coerceIn(0f, 1f)
        return if (s <= 0.5f) {
            0.62f + (s / 0.5f) * (1.00f - 0.62f)
        } else {
            1.00f + ((s - 0.5f) / 0.5f) * (1.55f - 1.00f)
        }
    }

    fun label(speed01: Float): String {
        val s = speed01.coerceIn(0f, 1f)
        return when {
            s < 0.22f -> "Slow"
            s < 0.45f -> "Relaxed"
            s < 0.68f -> "Natural"
            s < 0.86f -> "Lively"
            else -> "Fast"
        }
    }
}
