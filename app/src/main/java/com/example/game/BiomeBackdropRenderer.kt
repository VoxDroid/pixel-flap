package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.data.BiomeType
import com.example.ui.theme.InkOutline
import kotlin.math.floor
import kotlin.math.sin

object BiomeBackdropRenderer {
    private val CloudWhite = Color(0xFFF9F6EC)
    private val CloudWarm = Color(0xFFE7DFCF)
    private val CloudShadow = Color(0xFFBACCE0)
    private val AuroraJade = Color(0xFF3CCB7F)
    private val AuroraMint = Color(0xFF6AE8D4)
    private val RainTint = Color(0xFFBCE2F7)
    private val DustTint = Color(0xFFFFD599)
    private val PetalTint = Color(0xFFFFF5CC)

    /**
     * Deterministic non-negative integer hash keyed strictly by world tile ID,
     * ensuring scrolled clouds, mountains, islands, mesas, and ground details
     * stay 100% locked in world space with zero popping or shape changes.
     */
    private fun tileHash(tileId: Int, salt: Int = 0): Int {
        var h = (tileId * 73856093) xor (salt * 19349663)
        h = (h xor (h ushr 13)) * 1274126177
        return (h xor (h ushr 16)) and 0x7FFFFFFF
    }

    fun drawSkyAndParallax(
        scope: DrawScope,
        engine: GameEngine,
        palette: BiomePalette,
        w: Float,
        groundY: Float
    ) {
        val director = engine.biomeDirector
        val fromBiome = director.fromBiome
        val currentBiome = director.currentBiome
        val blend = director.blendProgress.coerceIn(0f, 1f)
        val t = engine.worldTime
        val eco = engine.ecoMode

        // Smooth 16-bit 3-stop sky gradient
        scope.drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to palette.skyTop,
                    0.58f to palette.skyMid,
                    1.0f to palette.skyHorizon
                ),
                startY = 0f,
                endY = groundY
            ),
            topLeft = Offset.Zero,
            size = Size(w, groundY)
        )

        // Subtle stepped 16-bit horizon atmosphere band (gives classic SNES sky depth)
        scope.drawRect(
            color = palette.skyHorizon.copy(alpha = 0.28f),
            topLeft = Offset(0f, groundY - 124f),
            size = Size(w, 42f)
        )
        scope.drawRect(
            color = palette.skyHorizon.copy(alpha = 0.45f),
            topLeft = Offset(0f, groundY - 82f),
            size = Size(w, 82f)
        )

        // Pixelated celestial disc (sun or moon)
        val sunX = w * 0.78f
        val sunY = groundY * 0.20f
        if (!eco) {
            scope.drawRect(
                color = palette.sunGlow,
                topLeft = Offset(sunX - 44f, sunY - 44f),
                size = Size(88f, 88f)
            )
            scope.drawRect(
                color = palette.sunGlow.copy(alpha = palette.sunGlow.alpha * 0.55f),
                topLeft = Offset(sunX - 58f, sunY - 58f),
                size = Size(116f, 116f)
            )
        }
        scope.drawRect(
            color = palette.sunOrMoon,
            topLeft = Offset(sunX - 24f, sunY - 24f),
            size = Size(48f, 48f)
        )
        scope.drawRect(
            color = Color.White.copy(alpha = 0.52f),
            topLeft = Offset(sunX - 18f, sunY - 18f),
            size = Size(16f, 12f)
        )

        // Smoothly crossfade sky features during biome transitions (zero sudden pop!)
        if (fromBiome != currentBiome && blend < 0.99f) {
            drawBiomeSkyFeature(scope, fromBiome, w, engine.skyScrollX, groundY, t, eco, alpha = 1f - blend)
        }
        drawBiomeSkyFeature(scope, currentBiome, w, engine.skyScrollX, groundY, t, eco, alpha = blend)

        // World-locked far mountain horizon layer
        drawFarHorizon(scope, palette, w, groundY, engine.skyScrollX * 0.24f)

        // Smoothly crossfade world-locked mid parallax landmarks during biome transitions
        if (fromBiome != currentBiome && blend < 0.99f) {
            drawMidLandmarks(
                scope = scope,
                biome = fromBiome,
                palette = BiomePalettes.forBiome(fromBiome),
                w = w,
                groundY = groundY,
                scrollX = engine.skyScrollX * 0.52f,
                time = t,
                alpha = 1f - blend
            )
        }
        drawMidLandmarks(
            scope = scope,
            biome = currentBiome,
            palette = palette,
            w = w,
            groundY = groundY,
            scrollX = engine.skyScrollX * 0.52f,
            time = t,
            alpha = blend
        )

        // Gentle atmospheric storm shimmer (subtle, never jarring white flash)
        val stormGlow = director.lightningFlashAlpha
        if (stormGlow > 0.005f) {
            scope.drawRect(
                color = Color(0xFFD6EEFF).copy(alpha = stormGlow),
                topLeft = Offset.Zero,
                size = Size(w, groundY * 0.65f)
            )
        }
    }

    private fun drawBiomeSkyFeature(
        scope: DrawScope,
        biome: BiomeType,
        w: Float,
        skyScrollX: Float,
        groundY: Float,
        time: Float,
        eco: Boolean,
        alpha: Float
    ) {
        if (alpha <= 0.02f) return
        when (biome) {
            BiomeType.SUNLIT_CITADEL -> drawCumulusClouds(scope, w, skyScrollX * 0.18f, groundY, alpha)
            BiomeType.AMBER_CANYON -> drawSunsetStreaks(scope, w, skyScrollX * 0.16f, groundY, alpha)
            BiomeType.STORM_FOUNDRY -> drawStormClouds(scope, w, skyScrollX * 0.24f, alpha)
            BiomeType.AURORA_SUMMIT -> drawAuroraRibbons(scope, w, groundY, time, eco, alpha)
        }
    }

    private fun drawCumulusClouds(
        scope: DrawScope,
        w: Float,
        scrollX: Float,
        groundY: Float,
        alpha: Float
    ) {
        val spacing = 210f
        val firstTile = floor(scrollX / spacing).toInt() - 1
        val visibleTiles = (w / spacing).toInt() + 3
        val cloudMaxY = (groundY * 0.34f).toInt().coerceAtLeast(100)

        for (step in 0..visibleTiles) {
            val tileId = firstTile + step
            val x = tileId * spacing - scrollX
            val h1 = tileHash(tileId, 11)
            val h2 = tileHash(tileId, 29)
            val y = 56f + (h1 % cloudMaxY).toFloat()
            val cw = 78f + (h2 % 38).toFloat()

            // Crisp layered 16-bit cumulus cloud
            scope.drawRect(CloudShadow.copy(alpha = 0.85f * alpha), Offset(x + 6f, y + 18f), Size(cw, 12f))
            scope.drawRect(CloudWarm.copy(alpha = alpha), Offset(x, y + 12f), Size(cw, 14f))
            scope.drawRect(CloudWhite.copy(alpha = alpha), Offset(x + 4f, y + 6f), Size(cw - 8f, 14f))
            scope.drawRect(CloudWhite.copy(alpha = alpha), Offset(x + 16f, y), Size(cw * 0.54f, 12f))
            scope.drawRect(Color.White.copy(alpha = 0.88f * alpha), Offset(x + 20f, y + 2f), Size(cw * 0.34f, 5f))
        }
    }

    private fun drawSunsetStreaks(
        scope: DrawScope,
        w: Float,
        scrollX: Float,
        groundY: Float,
        alpha: Float
    ) {
        val spacing = 230f
        val firstTile = floor(scrollX / spacing).toInt() - 1
        val visibleTiles = (w / spacing).toInt() + 3

        for (step in 0..visibleTiles) {
            val tileId = firstTile + step
            val x = tileId * spacing - scrollX
            val h1 = tileHash(tileId, 37)
            val y = groundY * 0.16f + (h1 % 115).toFloat()
            val sw = 92f + (tileHash(tileId, 43) % 44).toFloat()

            scope.drawRect(Color(0xFFFFE099).copy(alpha = 0.38f * alpha), Offset(x, y), Size(sw, 8f))
            scope.drawRect(Color(0xFFFFAE52).copy(alpha = 0.30f * alpha), Offset(x + 22f, y + 10f), Size(sw * 0.68f, 6f))
        }
    }

    private fun drawStormClouds(
        scope: DrawScope,
        w: Float,
        scrollX: Float,
        alpha: Float
    ) {
        val spacing = 175f
        val firstTile = floor(scrollX / spacing).toInt() - 1
        val visibleTiles = (w / spacing).toInt() + 3

        for (step in 0..visibleTiles) {
            val tileId = firstTile + step
            val x = tileId * spacing - scrollX
            val h1 = tileHash(tileId, 59)
            val y = 26f + (h1 % 66).toFloat()
            val cw = 112f + (tileHash(tileId, 67) % 36).toFloat()

            scope.drawRect(Color(0xFF1A2633).copy(alpha = 0.92f * alpha), Offset(x, y + 12f), Size(cw, 22f))
            scope.drawRect(Color(0xFF283A4C).copy(alpha = 0.92f * alpha), Offset(x + 14f, y), Size(cw * 0.72f, 18f))
            scope.drawRect(Color(0xFF3E556B).copy(alpha = 0.65f * alpha), Offset(x + 20f, y + 2f), Size(cw * 0.45f, 5f))
        }
    }

    private fun drawAuroraRibbons(
        scope: DrawScope,
        w: Float,
        groundY: Float,
        time: Float,
        eco: Boolean,
        alpha: Float
    ) {
        // Stable starfield using normalized coordinates so screen width never scrambles stars
        val starCount = if (eco) 12 else 24
        for (i in 0 until starCount) {
            val sx = ((tileHash(i, 71) % 1000) / 1000f) * w
            val sy = ((tileHash(i, 73) % 1000) / 1000f) * (groundY * 0.48f) + 14f
            val twinkle = 0.35f + 0.50f * ((sin(time * 2.2f + i * 1.3f) + 1f) * 0.5f)
            scope.drawRect(Color.White.copy(alpha = twinkle * alpha), Offset(sx, sy), Size(3f, 3f))
        }
        // Swaying jade/mint pixel aurora bands
        val cols = if (eco) 10 else 18
        val colW = w / cols
        for (c in 0 until cols) {
            val wave = sin(time * 1.15f + c * 0.52f) * 20f
            val baseY = 66f + wave
            val h = 64f + sin(time * 0.85f + c * 0.75f) * 18f
            scope.drawRect(AuroraJade.copy(alpha = 0.30f * alpha), Offset(c * colW, baseY), Size(colW + 1f, h))
            scope.drawRect(AuroraMint.copy(alpha = 0.26f * alpha), Offset(c * colW, baseY + 14f), Size(colW + 1f, h * 0.45f))
        }
    }

    private fun drawFarHorizon(
        scope: DrawScope,
        palette: BiomePalette,
        w: Float,
        groundY: Float,
        scrollX: Float
    ) {
        val seg = 116f
        val firstTile = floor(scrollX / seg).toInt() - 1
        val visibleTiles = (w / seg).toInt() + 3

        for (step in 0..visibleTiles) {
            val tileId = firstTile + step
            val x = tileId * seg - scrollX
            val h = 92f + (tileHash(tileId, 83) % 62).toFloat()
            val peakInset = 14f + (tileHash(tileId, 89) % 14).toFloat()

            scope.drawRect(
                color = palette.farLayer,
                topLeft = Offset(x, groundY - h),
                size = Size(seg + 2f, h)
            )
            // Stepped 16-bit mountain peak
            scope.drawRect(
                color = palette.farLayer,
                topLeft = Offset(x + peakInset, groundY - h - 18f),
                size = Size((seg - peakInset * 2f).coerceAtLeast(24f), 20f)
            )
            // Subtle sunlit rim on mountain crest
            scope.drawRect(
                color = palette.skyHorizon.copy(alpha = 0.22f),
                topLeft = Offset(x + peakInset, groundY - h - 18f),
                size = Size((seg - peakInset * 2f).coerceAtLeast(24f), 4f)
            )
        }
    }

    private fun drawMidLandmarks(
        scope: DrawScope,
        biome: BiomeType,
        palette: BiomePalette,
        w: Float,
        groundY: Float,
        scrollX: Float,
        time: Float,
        alpha: Float
    ) {
        if (alpha <= 0.02f) return
        val seg = 164f
        val firstTile = floor(scrollX / seg).toInt() - 1
        val visibleTiles = (w / seg).toInt() + 3

        for (step in 0..visibleTiles) {
            val tileId = firstTile + step
            val x = tileId * seg - scrollX
            val hSeed = tileHash(tileId, 101)

            when (biome) {
                BiomeType.SUNLIT_CITADEL -> {
                    val hillH = 48f + (hSeed % 34).toFloat()
                    scope.drawRect(palette.midLayer.copy(alpha = alpha), Offset(x, groundY - hillH), Size(seg + 2f, hillH))
                    scope.drawRect(palette.groundTop.copy(alpha = 0.72f * alpha), Offset(x, groundY - hillH), Size(seg + 2f, 8f))
                    // World-locked floating citadel island on every other tile
                    if ((tileId and 1) == 0) {
                        val baseIy = groundY * 0.40f + (tileHash(tileId, 107) % 52).toFloat()
                        val iy = baseIy + sin(time * 1.15f + tileId) * 5f
                        scope.drawRect(Color(0xFF7D5D42).copy(alpha = alpha), Offset(x + 36f, iy + 8f), Size(58f, 16f))
                        scope.drawRect(Color(0xFF5D422E).copy(alpha = alpha), Offset(x + 48f, iy + 24f), Size(34f, 10f))
                        scope.drawRect(Color(0xFF4AB86C).copy(alpha = alpha), Offset(x + 32f, iy), Size(66f, 10f))
                        // Tiny citadel turret silhouette on top of island
                        scope.drawRect(Color(0xFFEAE2D0).copy(alpha = 0.92f * alpha), Offset(x + 54f, iy - 16f), Size(20f, 16f))
                        scope.drawRect(Color(0xFFE05A47).copy(alpha = 0.92f * alpha), Offset(x + 52f, iy - 22f), Size(24f, 6f))
                    }
                }
                BiomeType.AMBER_CANYON -> {
                    val mh = 72f + (hSeed % 46).toFloat()
                    scope.drawRect(palette.midLayer.copy(alpha = alpha), Offset(x + 10f, groundY - mh), Size(124f, mh))
                    scope.drawRect(Color(0xFF9E442A).copy(alpha = alpha), Offset(x + 20f, groundY - mh - 12f), Size(104f, 14f))
                    scope.drawRect(Color(0xFFE89B54).copy(alpha = alpha), Offset(x + 20f, groundY - mh - 12f), Size(104f, 4f))
                }
                BiomeType.STORM_FOUNDRY -> {
                    val fh = 82f + (hSeed % 50).toFloat()
                    scope.drawRect(palette.midLayer.copy(alpha = alpha), Offset(x + 14f, groundY - fh), Size(102f, fh))
                    scope.drawRect(Color(0xFF283747).copy(alpha = alpha), Offset(x + 28f, groundY - fh - 26f), Size(18f, 28f))
                    scope.drawRect(Color(0xFFE8B647).copy(alpha = alpha), Offset(x + 28f, groundY - fh + 16f), Size(14f, 10f))
                    scope.drawRect(Color(0xFFE8B647).copy(alpha = alpha), Offset(x + 56f, groundY - fh + 16f), Size(14f, 10f))
                    scope.drawRect(Color(0xFFE05A47).copy(alpha = alpha), Offset(x + 28f, groundY - fh + 38f), Size(14f, 10f))
                }
                BiomeType.AURORA_SUMMIT -> {
                    val ph = 62f + (hSeed % 36).toFloat()
                    scope.drawRect(palette.midLayer.copy(alpha = alpha), Offset(x, groundY - ph), Size(seg + 2f, ph))
                    scope.drawRect(Color(0xFFD0EDF5).copy(alpha = alpha), Offset(x + 18f, groundY - ph - 10f), Size(58f, 10f))
                    scope.drawRect(Color(0xFF234D59).copy(alpha = alpha), Offset(x + 92f, groundY - ph - 22f), Size(24f, 24f))
                    scope.drawRect(Color(0xFFEBF7FA).copy(alpha = alpha), Offset(x + 96f, groundY - ph - 26f), Size(16f, 6f))
                }
            }
        }
    }

    fun drawWeather(scope: DrawScope, engine: GameEngine) {
        val biome = engine.biomeDirector.currentBiome
        for (p in engine.biomeDirector.weatherParticles) {
            when (biome) {
                BiomeType.STORM_FOUNDRY -> {
                    scope.drawLine(
                        color = RainTint.copy(alpha = p.alpha),
                        start = Offset(p.x, p.y),
                        end = Offset(p.x - 5f, p.y + 14f),
                        strokeWidth = p.size
                    )
                }
                BiomeType.AMBER_CANYON -> {
                    scope.drawRect(
                        color = DustTint.copy(alpha = p.alpha),
                        topLeft = Offset(p.x, p.y),
                        size = Size(p.size * 1.8f, p.size)
                    )
                }
                BiomeType.AURORA_SUMMIT -> {
                    scope.drawRect(
                        color = Color.White.copy(alpha = p.alpha),
                        topLeft = Offset(p.x, p.y),
                        size = Size(p.size, p.size)
                    )
                }
                BiomeType.SUNLIT_CITADEL -> {
                    scope.drawRect(
                        color = PetalTint.copy(alpha = p.alpha),
                        topLeft = Offset(p.x, p.y),
                        size = Size(p.size, p.size)
                    )
                }
            }
        }
    }

    fun drawGround(
        scope: DrawScope,
        engine: GameEngine,
        palette: BiomePalette,
        w: Float,
        groundY: Float,
        worldHeight: Float
    ) {
        val groundH = worldHeight - groundY
        scope.drawRect(palette.groundBody, Offset(0f, groundY), Size(w, groundH))
        scope.drawRect(InkOutline, Offset(0f, groundY - 2f), Size(w, 3f))
        scope.drawRect(palette.groundTop, Offset(0f, groundY + 1f), Size(w, 13f))
        scope.drawRect(palette.groundTrim, Offset(0f, groundY + 14f), Size(w, 6f))

        // World-locked 16-bit masonry & turf detailing
        val tileW = 40f
        val firstTile = floor(engine.groundScrollX / tileW).toInt() - 1
        val visibleTiles = (w / tileW).toInt() + 3

        for (step in 0..visibleTiles) {
            val tileId = firstTile + step
            val tx = tileId * tileW - engine.groundScrollX
            val odd = (tileId and 1) == 1

            scope.drawRect(
                color = palette.groundTrim,
                topLeft = Offset(tx, groundY + 1f),
                size = Size(16f, 6f)
            )
            scope.drawRect(
                color = InkOutline.copy(alpha = 0.28f),
                topLeft = Offset(tx + 4f, groundY + 26f),
                size = Size(28f, 12f)
            )
            scope.drawRect(
                color = palette.pillarLight.copy(alpha = if (odd) 0.20f else 0.12f),
                topLeft = Offset(tx + 6f, groundY + 28f),
                size = Size(20f, 4f)
            )
        }
    }
}
