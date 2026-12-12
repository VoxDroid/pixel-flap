package com.example.game

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.data.BiomeType
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class BiomePalette(
    val skyTop: Color,
    val skyMid: Color,
    val skyHorizon: Color,
    val sunOrMoon: Color,
    val sunGlow: Color,
    val farLayer: Color,
    val midLayer: Color,
    val groundTop: Color,
    val groundBody: Color,
    val groundTrim: Color,
    val pillarBody: Color,
    val pillarLight: Color,
    val pillarShadow: Color,
    val pillarTrim: Color,
    val accent: Color
)

object BiomePalettes {
    val sunlit = BiomePalette(
        skyTop = Color(0xFF2B7CE0),
        skyMid = Color(0xFF7BC8F6),
        skyHorizon = Color(0xFFFFF0BF),
        sunOrMoon = Color(0xFFFFF5C2),
        sunGlow = Color(0x66FFE28A),
        farLayer = Color(0xFF6CA5CC),
        midLayer = Color(0xFF4B8A6E),
        groundTop = Color(0xFF4AB86C),
        groundBody = Color(0xFF7D5538),
        groundTrim = Color(0xFF318A4F),
        pillarBody = Color(0xFFD6CBB5),
        pillarLight = Color(0xFFF2EBDA),
        pillarShadow = Color(0xFF8C7E68),
        pillarTrim = Color(0xFF47A667),
        accent = Color(0xFFE05A47)
    )

    val canyon = BiomePalette(
        skyTop = Color(0xFF9E3628),
        skyMid = Color(0xFFE87E3D),
        skyHorizon = Color(0xFFFFDC8C),
        sunOrMoon = Color(0xFFFFE599),
        sunGlow = Color(0x66FF9E44),
        farLayer = Color(0xFF8C3E38),
        midLayer = Color(0xFF632824),
        groundTop = Color(0xFFD9723B),
        groundBody = Color(0xFF6E3224),
        groundTrim = Color(0xFFA84725),
        pillarBody = Color(0xFFCC7847),
        pillarLight = Color(0xFFF0A66D),
        pillarShadow = Color(0xFF7D3B1E),
        pillarTrim = Color(0xFFE8B647),
        accent = Color(0xFFFFD166)
    )

    val foundry = BiomePalette(
        skyTop = Color(0xFF182433),
        skyMid = Color(0xFF304459),
        skyHorizon = Color(0xFF5D7487),
        sunOrMoon = Color(0xFFCAD8E3),
        sunGlow = Color(0x4485A9C4),
        farLayer = Color(0xFF233242),
        midLayer = Color(0xFF192330),
        groundTop = Color(0xFF5A6B7A),
        groundBody = Color(0xFF2A3440),
        groundTrim = Color(0xFFE8B647),
        pillarBody = Color(0xFF495A6B),
        pillarLight = Color(0xFF788B9E),
        pillarShadow = Color(0xFF222D38),
        pillarTrim = Color(0xFFE8B647),
        accent = Color(0xFFFFD859)
    )

    val aurora = BiomePalette(
        skyTop = Color(0xFF0E1B2E),
        skyMid = Color(0xFF1A3A54),
        skyHorizon = Color(0xFF2E667A),
        sunOrMoon = Color(0xFFEBF7FA),
        sunGlow = Color(0x556AE8D4),
        farLayer = Color(0xFF16324A),
        midLayer = Color(0xFF12283A),
        groundTop = Color(0xFFD7EFF5),
        groundBody = Color(0xFF2E4D66),
        groundTrim = Color(0xFF6AE8D4),
        pillarBody = Color(0xFF5DA4BD),
        pillarLight = Color(0xFFB5ECF7),
        pillarShadow = Color(0xFF29566B),
        pillarTrim = Color(0xFF6AE8D4),
        accent = Color(0xFF3CCB7F)
    )

    fun forBiome(biome: BiomeType): BiomePalette = when (biome) {
        BiomeType.SUNLIT_CITADEL -> sunlit
        BiomeType.AMBER_CANYON -> canyon
        BiomeType.STORM_FOUNDRY -> foundry
        BiomeType.AURORA_SUMMIT -> aurora
    }

    fun blend(a: BiomePalette, b: BiomePalette, t: Float): BiomePalette {
        val f = t.coerceIn(0f, 1f)
        if (f <= 0.001f) return a
        if (f >= 0.999f) return b
        return BiomePalette(
            skyTop = lerp(a.skyTop, b.skyTop, f),
            skyMid = lerp(a.skyMid, b.skyMid, f),
            skyHorizon = lerp(a.skyHorizon, b.skyHorizon, f),
            sunOrMoon = lerp(a.sunOrMoon, b.sunOrMoon, f),
            sunGlow = lerp(a.sunGlow, b.sunGlow, f),
            farLayer = lerp(a.farLayer, b.farLayer, f),
            midLayer = lerp(a.midLayer, b.midLayer, f),
            groundTop = lerp(a.groundTop, b.groundTop, f),
            groundBody = lerp(a.groundBody, b.groundBody, f),
            groundTrim = lerp(a.groundTrim, b.groundTrim, f),
            pillarBody = lerp(a.pillarBody, b.pillarBody, f),
            pillarLight = lerp(a.pillarLight, b.pillarLight, f),
            pillarShadow = lerp(a.pillarShadow, b.pillarShadow, f),
            pillarTrim = lerp(a.pillarTrim, b.pillarTrim, f),
            accent = lerp(a.accent, b.accent, f)
        )
    }
}

class BiomeDirector {
    var fromBiome: BiomeType = BiomeType.SUNLIT_CITADEL
        private set
    var currentBiome: BiomeType = BiomeType.SUNLIT_CITADEL
        private set
    var blendProgress: Float = 1f
        private set
    var bannerTimer: Float = 0f
        private set
    var lightningFlashAlpha: Float = 0f
        private set

    private var lightningCooldown: Float = 6.5f

    val weatherParticles: MutableList<WeatherParticle> = mutableListOf()

    fun reset(initialBiome: BiomeType = BiomeType.SUNLIT_CITADEL) {
        fromBiome = initialBiome
        currentBiome = initialBiome
        blendProgress = 1f
        bannerTimer = 0f
        lightningFlashAlpha = 0f
        lightningCooldown = 6.5f
        weatherParticles.clear()
    }

    fun evaluateScoreBiome(score: Int): Boolean {
        val target = BiomeType.forScore(score)
        if (target != currentBiome) {
            fromBiome = currentBiome
            currentBiome = target
            blendProgress = 0f
            bannerTimer = 2.6f
            return true
        }
        return false
    }

    fun activePalette(): BiomePalette =
        BiomePalettes.blend(
            BiomePalettes.forBiome(fromBiome),
            BiomePalettes.forBiome(currentBiome),
            blendProgress
        )

    fun step(dt: Float, worldWidth: Float, groundY: Float, ecoMode: Boolean) {
        if (!dt.isFinite() || dt <= 0f || !worldWidth.isFinite() || worldWidth <= 0f || !groundY.isFinite() || groundY <= 60f) {
            return
        }
        val safeDt = dt.coerceAtMost(0.5f)
        if (blendProgress < 1f) {
            blendProgress = min(1f, blendProgress + safeDt * 0.42f)
        }
        if (bannerTimer > 0f) {
            bannerTimer = max(0f, bannerTimer - safeDt)
        }
        if (lightningFlashAlpha > 0f) {
            lightningFlashAlpha = max(0f, lightningFlashAlpha - safeDt * 1.4f)
        }

        if (currentBiome == BiomeType.STORM_FOUNDRY && !ecoMode) {
            lightningCooldown -= safeDt
            if (lightningCooldown <= 0f) {
                lightningCooldown = 6.5f + Random.nextFloat() * 5.0f
                lightningFlashAlpha = 0.11f
            }
        }

        val targetCount = when {
            ecoMode -> 10
            currentBiome == BiomeType.STORM_FOUNDRY -> 30
            currentBiome == BiomeType.AURORA_SUMMIT -> 24
            currentBiome == BiomeType.AMBER_CANYON -> 16
            else -> 10
        }

        while (weatherParticles.size < targetCount) {
            weatherParticles.add(spawnWeatherParticle(worldWidth, groundY, randomX = true))
        }
        while (weatherParticles.size > targetCount) {
            weatherParticles.removeAt(weatherParticles.lastIndex)
        }

        for (i in weatherParticles.indices) {
            val p = weatherParticles[i]
            p.x += p.vx * safeDt
            p.y += p.vy * safeDt
            if (p.x < -20f || p.y > groundY + 12f || p.y < -20f) {
                val respawned = spawnWeatherParticle(worldWidth, groundY, randomX = false)
                p.x = respawned.x
                p.y = respawned.y
                p.vx = respawned.vx
                p.vy = respawned.vy
                p.size = respawned.size
                p.alpha = respawned.alpha
            }
        }
    }

    private fun spawnWeatherParticle(
        worldWidth: Float,
        groundY: Float,
        randomX: Boolean
    ): WeatherParticle = when (currentBiome) {
        BiomeType.SUNLIT_CITADEL -> WeatherParticle(
            x = if (randomX) Random.nextFloat() * worldWidth else worldWidth + Random.nextFloat() * 25f,
            y = Random.nextFloat() * (groundY - 40f),
            vx = -(28f + Random.nextFloat() * 32f),
            vy = 6f + Random.nextFloat() * 14f,
            size = 3f + Random.nextFloat() * 2f,
            alpha = 0.42f + Random.nextFloat() * 0.28f
        )
        BiomeType.AMBER_CANYON -> WeatherParticle(
            x = if (randomX) Random.nextFloat() * worldWidth else worldWidth + Random.nextFloat() * 30f,
            y = Random.nextFloat() * (groundY - 20f),
            vx = -(80f + Random.nextFloat() * 60f),
            vy = -8f + Random.nextFloat() * 18f,
            size = 2.5f + Random.nextFloat() * 2.5f,
            alpha = 0.34f + Random.nextFloat() * 0.30f
        )
        BiomeType.STORM_FOUNDRY -> WeatherParticle(
            x = if (randomX) Random.nextFloat() * worldWidth else Random.nextFloat() * (worldWidth + 140f),
            y = if (randomX) Random.nextFloat() * groundY else -12f,
            vx = -(145f + Random.nextFloat() * 55f),
            vy = 410f + Random.nextFloat() * 130f,
            size = 2.4f,
            alpha = 0.38f + Random.nextFloat() * 0.32f
        )
        BiomeType.AURORA_SUMMIT -> WeatherParticle(
            x = if (randomX) Random.nextFloat() * worldWidth else Random.nextFloat() * (worldWidth + 80f),
            y = if (randomX) Random.nextFloat() * groundY else -10f,
            vx = -(30f + Random.nextFloat() * 26f),
            vy = 50f + Random.nextFloat() * 42f,
            size = 3f + Random.nextFloat() * 2.5f,
            alpha = 0.50f + Random.nextFloat() * 0.35f
        )
    }
}
