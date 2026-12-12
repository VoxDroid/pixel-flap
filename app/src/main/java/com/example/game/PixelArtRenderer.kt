package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.data.BiomeType
import com.example.data.BirdSilhouette
import com.example.data.BirdSkin
import com.example.ui.theme.AmberFlame
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassHighlight
import com.example.ui.theme.BrassShadow
import com.example.ui.theme.CeruleanHighlight
import com.example.ui.theme.CeruleanSky
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldJade
import com.example.ui.theme.FrostMint
import com.example.ui.theme.InkOutline
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.SilkscreenFontFamily
import com.example.ui.theme.TerracottaRed
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

object PixelArtRenderer {
    private val PopupTextStyle = TextStyle(
        fontFamily = SilkscreenFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        letterSpacing = 0.4.sp
    )

    fun render(
        scope: DrawScope,
        engine: GameEngine,
        textMeasurer: TextMeasurer
    ) {
        val scale = scope.size.height / GameEngine.WORLD_HEIGHT
        if (scale <= 0f || !scale.isFinite()) return

        val shakeX = if (engine.shakeIntensity > 0.2f) {
            (Random.nextFloat() * 2f - 1f) * engine.shakeIntensity
        } else 0f
        val shakeY = if (engine.shakeIntensity > 0.2f) {
            (Random.nextFloat() * 2f - 1f) * engine.shakeIntensity
        } else 0f

        val palette = engine.biomeDirector.activePalette()

        scope.withTransform({
            scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
            translate(left = shakeX + engine.cameraKickX, top = shakeY)
        }) {
            val w = engine.worldWidth
            val groundY = GameEngine.GROUND_Y

            BiomeBackdropRenderer.drawSkyAndParallax(this, engine, palette, w, groundY)
            drawWindColumns(this, engine, groundY)
            drawPipes(this, engine, groundY)
            drawComboRings(this, engine)
            drawCoins(this, engine)
            drawPowerUps(this, engine)
            drawBoss(this, engine)
            BiomeBackdropRenderer.drawGround(this, engine, palette, w, groundY, GameEngine.WORLD_HEIGHT)
            drawBouncePads(this, engine, groundY)
            drawAfterimages(this, engine)
            drawBird(this, engine.bird, engine.currentSkin, engine.worldTime)
            drawParticles(this, engine)
            BiomeBackdropRenderer.drawWeather(this, engine)
            drawPopups(this, engine, textMeasurer)

            if (engine.screenFlashAlpha > 0.01f) {
                drawRect(
                    color = engine.screenFlashColor.copy(alpha = engine.screenFlashAlpha),
                    topLeft = Offset.Zero,
                    size = Size(w, GameEngine.WORLD_HEIGHT)
                )
            }
        }
    }

    private fun drawWindColumns(scope: DrawScope, engine: GameEngine, groundY: Float) {
        for (col in engine.windColumns) {
            scope.drawRect(
                color = Color(0x28FFF8DC),
                topLeft = Offset(col.x, 40f),
                size = Size(col.width, groundY - 40f)
            )
            // Rising pixel air ribbons
            for (r in 0..4) {
                val yOff = ((col.animPhase * 42f + r * 125f) % (groundY - 70f))
                val ry = groundY - 30f - yOff
                val rx = col.x + 8f + (r % 3) * 14f + sin(col.animPhase + r) * 4f
                scope.drawRect(
                    color = Color(0x99FFFDF2),
                    topLeft = Offset(rx, ry),
                    size = Size(4f, 26f)
                )
            }
        }
    }

    private fun drawPipes(scope: DrawScope, engine: GameEngine, groundY: Float) {
        for (pipe in engine.pipes) {
            val pal = BiomePalettes.forBiome(pipe.biome)
            val gapTop = pipe.gapCenterY - pipe.gapHeight * 0.5f
            val gapBottom = pipe.gapCenterY + pipe.gapHeight * 0.5f

            drawBiomePillar(scope, pipe.x, 0f, pipe.width, max(0f, gapTop), isTop = true, pal = pal, biome = pipe.biome)
            drawBiomePillar(
                scope,
                pipe.x,
                gapBottom,
                pipe.width,
                max(0f, groundY - gapBottom),
                isTop = false,
                pal = pal,
                biome = pipe.biome
            )

            // Destructible masonry/amber barrier (Dash to Smash!)
            if (pipe.hasBreakableWall && !pipe.wallBroken) {
                val wallTop = pipe.gapCenterY - pipe.gapHeight * 0.27f
                val wallH = pipe.gapHeight * 0.54f
                val wallX = pipe.x + pipe.width * 0.25f
                val wallW = pipe.width * 0.50f
                val pulse = 0.72f + 0.28f * sin(engine.worldTime * 8f)

                scope.drawRect(InkOutline, Offset(wallX - 2f, wallTop - 2f), Size(wallW + 4f, wallH + 4f))
                scope.drawRect(AmberFlame, Offset(wallX, wallTop), Size(wallW, wallH))
                scope.drawRect(BrassHighlight.copy(alpha = pulse), Offset(wallX + 3f, wallTop + 3f), Size(6f, wallH - 6f))
                // Cracked stone lines
                var cy = wallTop + 14f
                while (cy < wallTop + wallH - 8f) {
                    scope.drawRect(InkOutline, Offset(wallX + 2f, cy), Size(wallW - 4f, 3f))
                    cy += 18f
                }
            }

            // Tesla / Laser gate
            if (pipe.hasLaserGate) {
                val cx = pipe.x + pipe.width * 0.5f
                scope.drawRect(InkOutline, Offset(cx - 8f, gapTop - 4f), Size(16f, 10f))
                scope.drawRect(BrassGold, Offset(cx - 6f, gapTop - 2f), Size(12f, 6f))
                scope.drawRect(InkOutline, Offset(cx - 8f, gapBottom - 6f), Size(16f, 10f))
                scope.drawRect(BrassGold, Offset(cx - 6f, gapBottom - 4f), Size(12f, 6f))

                when {
                    pipe.isLaserActive() -> {
                        scope.drawRect(
                            color = TerracottaRed.copy(alpha = 0.45f),
                            topLeft = Offset(cx - 10f, gapTop + 4f),
                            size = Size(20f, pipe.gapHeight - 8f)
                        )
                        scope.drawRect(
                            color = BrassHighlight,
                            topLeft = Offset(cx - 4f, gapTop + 4f),
                            size = Size(8f, pipe.gapHeight - 8f)
                        )
                        scope.drawRect(
                            color = Color.White,
                            topLeft = Offset(cx - 1.5f, gapTop + 4f),
                            size = Size(3f, pipe.gapHeight - 8f)
                        )
                    }
                    pipe.isLaserWarning() -> {
                        val blink = ((engine.worldTime * 16f).toInt() % 2) == 0
                        if (blink) {
                            scope.drawRect(
                                color = BrassHighlight.copy(alpha = 0.72f),
                                topLeft = Offset(cx - 2f, gapTop + 4f),
                                size = Size(4f, pipe.gapHeight - 8f)
                            )
                        }
                    }
                }
            }
        }
    }

    private fun drawBiomePillar(
        scope: DrawScope,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        isTop: Boolean,
        pal: BiomePalette,
        biome: BiomeType
    ) {
        if (height <= 2f) return
        val capH = 24f
        val capY = if (isTop) y + height - capH else y

        // Crisp 16-bit dark ink outline
        scope.drawRect(InkOutline, Offset(x - 2f, y), Size(width + 4f, height))
        // Pillar body
        scope.drawRect(pal.pillarBody, Offset(x, y), Size(width, height))
        // Left sunlit highlight band
        scope.drawRect(pal.pillarLight, Offset(x + 4f, y), Size(10f, height))
        // Right deep bevel shadow
        scope.drawRect(pal.pillarShadow, Offset(x + width - 14f, y), Size(14f, height))

        // Biome surface detailing (bricks / rivets / ice facets)
        val step = 28f
        var sy = y + 12f
        while (sy < y + height - 24f) {
            when (biome) {
                BiomeType.STORM_FOUNDRY -> {
                    // Rivets & steel seam
                    scope.drawRect(InkOutline.copy(alpha = 0.45f), Offset(x, sy), Size(width, 2f))
                    scope.drawRect(pal.pillarTrim, Offset(x + 6f, sy + 5f), Size(4f, 4f))
                    scope.drawRect(pal.pillarTrim, Offset(x + width - 10f, sy + 5f), Size(4f, 4f))
                }
                BiomeType.AURORA_SUMMIT -> {
                    // Faceted glacial sheen
                    scope.drawRect(Color.White.copy(alpha = 0.32f), Offset(x + 16f, sy), Size(14f, 6f))
                }
                else -> {
                    // Carved stone masonry blocks
                    scope.drawRect(pal.pillarShadow.copy(alpha = 0.55f), Offset(x + 14f, sy), Size(width - 28f, 2f))
                }
            }
            sy += step
        }

        // Overhanging 16-bit sculpted cap
        scope.drawRect(InkOutline, Offset(x - 7f, capY - 2f), Size(width + 14f, capH + 4f))
        scope.drawRect(pal.pillarBody, Offset(x - 5f, capY), Size(width + 10f, capH))
        scope.drawRect(pal.pillarLight, Offset(x - 3f, capY + 2f), Size(14f, capH - 4f))
        scope.drawRect(pal.pillarShadow, Offset(x + width - 11f, capY + 2f), Size(16f, capH - 4f))
        // Signature trim band (moss, copper, brass, frost)
        val trimY = if (isTop) capY + capH - 6f else capY
        scope.drawRect(pal.pillarTrim, Offset(x - 5f, trimY), Size(width + 10f, 6f))
    }

    private fun drawBouncePads(scope: DrawScope, engine: GameEngine, groundY: Float) {
        for (pad in engine.bouncePads) {
            val squash = pad.compression * 7f
            val topY = groundY - 20f + squash

            // Spring coils beneath pad
            scope.drawRect(InkOutline, Offset(pad.x + 12f, topY + 8f), Size(pad.width - 24f, 12f - squash * 0.5f))
            scope.drawRect(BrassShadow, Offset(pad.x + 16f, topY + 8f), Size(10f, 10f - squash * 0.5f))
            scope.drawRect(BrassShadow, Offset(pad.x + pad.width - 26f, topY + 8f), Size(10f, 10f - squash * 0.5f))

            // Brass + Emerald top bumper plate
            scope.drawRect(InkOutline, Offset(pad.x - 2f, topY - 2f), Size(pad.width + 4f, 15f))
            scope.drawRect(BrassGold, Offset(pad.x, topY), Size(pad.width, 11f))
            scope.drawRect(EmeraldJade, Offset(pad.x + 6f, topY + 2f), Size(pad.width - 12f, 5f))
            scope.drawRect(BrassHighlight, Offset(pad.x + 6f, topY), Size(pad.width - 12f, 2f))

            // Optional destructible wooden crate sitting atop the pad
            if (pad.hasCrate && !pad.crateBroken) {
                val cx = pad.x + 14f
                val cw = pad.width - 28f
                val cy = groundY - 56f
                scope.drawRect(InkOutline, Offset(cx - 2f, cy - 2f), Size(cw + 4f, 36f))
                scope.drawRect(Color(0xFFB56E38), Offset(cx, cy), Size(cw, 32f))
                scope.drawRect(Color(0xFF82491F), Offset(cx + 4f, cy + 4f), Size(cw - 8f, 24f))
                scope.drawRect(BrassGold, Offset(cx + 2f, cy + 13f), Size(cw - 4f, 6f))
            }
        }
    }

    private fun drawComboRings(scope: DrawScope, engine: GameEngine) {
        for (ring in engine.comboRings) {
            if (ring.cleared) continue
            val spinW = (0.55f + 0.45f * abs(cos(ring.phase))) * ring.radius
            val rH = ring.radius
            scope.drawOval(
                color = InkOutline,
                topLeft = Offset(ring.x - spinW - 2f, ring.y - rH - 2f),
                size = Size((spinW + 2f) * 2f, (rH + 2f) * 2f),
                style = Stroke(width = 7f)
            )
            scope.drawOval(
                color = BrassGold,
                topLeft = Offset(ring.x - spinW, ring.y - rH),
                size = Size(spinW * 2f, rH * 2f),
                style = Stroke(width = 4f)
            )
            scope.drawOval(
                color = BrassHighlight,
                topLeft = Offset(ring.x - spinW + 1f, ring.y - rH + 1f),
                size = Size((spinW - 1f).coerceAtLeast(2f) * 2f, (rH - 1f) * 2f),
                style = Stroke(width = 1.6f)
            )
        }
    }

    private fun drawCoins(scope: DrawScope, engine: GameEngine) {
        for (coin in engine.coins) {
            if (coin.collected) continue
            val cy = coin.y + sin(coin.bobPhase) * 4f
            val spinW = (0.45f + 0.55f * abs(cos(coin.bobPhase * 0.7f))) * coin.radius
            scope.drawRect(InkOutline, Offset(coin.x - spinW - 2f, cy - coin.radius - 2f), Size(spinW * 2f + 4f, coin.radius * 2f + 4f))
            scope.drawRect(BrassGold, Offset(coin.x - spinW, cy - coin.radius), Size(spinW * 2f, coin.radius * 2f))
            scope.drawRect(BrassHighlight, Offset(coin.x - spinW * 0.5f, cy - coin.radius * 0.6f), Size(spinW * 0.7f, coin.radius * 1.1f))
        }
    }

    private fun drawPowerUps(scope: DrawScope, engine: GameEngine) {
        for (orb in engine.powerUps) {
            if (orb.collected) continue
            val oy = orb.y + sin(orb.bobPhase) * 10f
            val primary = when (orb.type) {
                PowerUpType.SHIELD -> EmeraldJade
                PowerUpType.MAGNET -> BrassGold
                PowerUpType.SLOW_MO -> FrostMint
                PowerUpType.DOUBLE_COINS -> TerracottaRed
            }
            scope.drawRect(InkOutline, Offset(orb.x - 15f, oy - 15f), Size(30f, 30f))
            scope.drawRect(primary, Offset(orb.x - 13f, oy - 13f), Size(26f, 26f))
            scope.drawRect(ParchmentIvory, Offset(orb.x - 8f, oy - 8f), Size(16f, 16f))
            scope.drawRect(primary, Offset(orb.x - 4f, oy - 4f), Size(8f, 8f))
        }
    }

    private fun drawBoss(scope: DrawScope, engine: GameEngine) {
        val boss = engine.boss
        if (!boss.active) return

        // Telegraphed & active horizontal boss beam anchored directly to boss visor cannon
        val muzzleX = (boss.x - 32f).coerceAtLeast(0f)
        for (laser in boss.lasers) {
            if (laser.isWarning) {
                val blinkRate = if (laser.isTracking) 12f else 26f
                val blink = ((engine.worldTime * blinkRate).toInt() % 2) == 0
                val lineColor = if (laser.isTracking) BrassHighlight.copy(alpha = 0.55f) else TerracottaRed.copy(alpha = 0.85f)
                if (blink || !laser.isTracking) {
                    scope.drawRect(
                        color = lineColor,
                        topLeft = Offset(0f, laser.y - 2.5f),
                        size = Size(muzzleX, 5f)
                    )
                }
                // Growing muzzle charge orb on boss cannon
                val chargeProg = (laser.timer / laser.telegraphDuration).coerceIn(0f, 1f)
                val orbR = 6f + chargeProg * 11f
                scope.drawRect(
                    color = if (laser.isTracking) BrassHighlight else TerracottaRed,
                    topLeft = Offset(muzzleX - orbR, laser.y - orbR),
                    size = Size(orbR * 2f, orbR * 2f)
                )
                scope.drawRect(
                    color = Color.White,
                    topLeft = Offset(muzzleX - orbR * 0.45f, laser.y - orbR * 0.45f),
                    size = Size(orbR * 0.9f, orbR * 0.9f)
                )
            } else if (laser.isActive) {
                scope.drawRect(
                    color = TerracottaRed.copy(alpha = 0.58f),
                    topLeft = Offset(0f, laser.y - laser.thickness * 0.72f),
                    size = Size(muzzleX, laser.thickness * 1.44f)
                )
                scope.drawRect(
                    color = BrassHighlight,
                    topLeft = Offset(0f, laser.y - laser.thickness * 0.36f),
                    size = Size(muzzleX, laser.thickness * 0.72f)
                )
                scope.drawRect(
                    color = Color.White,
                    topLeft = Offset(0f, laser.y - laser.thickness * 0.14f),
                    size = Size(muzzleX, laser.thickness * 0.28f)
                )
                // Active cannon muzzle flare
                scope.drawRect(
                    color = BrassHighlight,
                    topLeft = Offset(muzzleX - 16f, laser.y - 16f),
                    size = Size(22f, 32f)
                )
            }
        }

        // Hittable boss cores
        for (core in boss.cores) {
            if (core.destroyed) continue
            val cy = core.y + sin(core.bobPhase) * 18f
            scope.drawRect(InkOutline, Offset(core.x - 18f, cy - 18f), Size(36f, 36f))
            scope.drawRect(TerracottaRed, Offset(core.x - 15f, cy - 15f), Size(30f, 30f))
            scope.drawRect(BrassHighlight, Offset(core.x - 9f, cy - 9f), Size(18f, 18f))
            scope.drawRect(Color.White, Offset(core.x - 4f, cy - 4f), Size(8f, 8f))
        }

        // Biome-themed 16-bit Boss silhouette
        val bx = boss.x
        val by = boss.y
        val hit = boss.hitFlashTimer > 0f
        val (primary, trim, eye) = when (boss.biome) {
            BiomeType.SUNLIT_CITADEL -> Triple(Color(0xFFB55D35), BrassGold, CeruleanHighlight)
            BiomeType.AMBER_CANYON -> Triple(Color(0xFF8C472B), AmberFlame, BrassHighlight)
            BiomeType.STORM_FOUNDRY -> Triple(Color(0xFF394C5E), BrassGold, FrostMint)
            BiomeType.AURORA_SUMMIT -> Triple(Color(0xFF428EA8), FrostMint, EmeraldHighlight)
        }
        val hull = if (hit) ParchmentIvory else primary

        scope.drawRect(InkOutline, Offset(bx - 42f, by - 36f), Size(84f, 72f))
        scope.drawRect(hull, Offset(bx - 39f, by - 33f), Size(78f, 66f))
        // Armored wings / fins
        scope.drawRect(InkOutline, Offset(bx - 24f, by - 52f), Size(56f, 18f))
        scope.drawRect(trim, Offset(bx - 21f, by - 49f), Size(50f, 12f))
        scope.drawRect(InkOutline, Offset(bx - 24f, by + 34f), Size(56f, 18f))
        scope.drawRect(trim, Offset(bx - 21f, by + 37f), Size(50f, 12f))
        // Glowing visor eye
        scope.drawRect(InkOutline, Offset(bx - 34f, by - 14f), Size(26f, 22f))
        scope.drawRect(eye, Offset(bx - 31f, by - 11f), Size(20f, 16f))
        scope.drawRect(Color.White, Offset(bx - 29f, by - 9f), Size(8f, 6f))
    }

    private fun drawAfterimages(scope: DrawScope, engine: GameEngine) {
        for (g in engine.afterimages) {
            val alpha = (g.life / g.maxLife).coerceIn(0f, 1f) * 0.42f
            scope.withTransform({
                translate(left = g.x, top = g.y)
                rotate(degrees = g.tiltDeg, pivot = Offset.Zero)
            }) {
                drawRect(g.color.copy(alpha = alpha), Offset(-16f, -12f), Size(32f, 24f))
            }
        }
    }

    fun drawBird(
        scope: DrawScope,
        bird: BirdState,
        skin: BirdSkin,
        worldTime: Float,
        previewScale: Float = 1f
    ) {
        val blinkHide = bird.invulnTimer > 0f && !bird.isDashing && !bird.isFever &&
            ((worldTime * 22f).toInt() % 2 == 0)
        if (blinkHide) return

        val px = 3.2f * previewScale
        val wingOffset = if (sin(bird.wingPhase) > 0f) -px else px

        scope.withTransform({
            translate(left = bird.x, top = bird.y)
            rotate(degrees = bird.tiltDeg, pivot = Offset.Zero)
            scale(scaleX = bird.scaleX, scaleY = bird.scaleY, pivot = Offset.Zero)
        }) {
            // Active power-up aura rings
            if (bird.shieldActive) {
                drawCircle(
                    color = EmeraldJade.copy(alpha = 0.24f),
                    radius = 24f * previewScale,
                    center = Offset.Zero
                )
                drawCircle(
                    color = EmeraldHighlight,
                    radius = 24f * previewScale,
                    center = Offset.Zero,
                    style = Stroke(width = 2.6f * previewScale)
                )
            }
            if (bird.isFever) {
                drawCircle(
                    color = BrassHighlight.copy(alpha = 0.35f),
                    radius = (26f + sin(worldTime * 16f) * 3f) * previewScale,
                    center = Offset.Zero,
                    style = Stroke(width = 3f * previewScale)
                )
            }
            if (bird.isDiving) {
                // Downward wind cone
                drawRect(
                    color = CeruleanHighlight.copy(alpha = 0.55f),
                    topLeft = Offset(-5f * px, -7f * px),
                    size = Size(10f * px, 3f * px)
                )
            }

            // Crisp 16-bit dark ink outline around body
            drawRect(InkOutline, Offset(-6f * px, -4.5f * px), Size(12f * px, 9f * px))

            // Tail silhouette variation
            when (skin.silhouette) {
                BirdSilhouette.PHOENIX, BirdSilhouette.FINCH -> {
                    drawRect(InkOutline, Offset(-9f * px, -2f * px), Size(3.5f * px, 4.5f * px))
                    drawRect(skin.crestColor, Offset(-8.5f * px, -1.5f * px), Size(3f * px, 2f * px))
                    drawRect(skin.wingColor, Offset(-8f * px, 0.5f * px), Size(2.5f * px, 1.5f * px))
                }
                BirdSilhouette.FALCON, BirdSilhouette.CROW -> {
                    drawRect(InkOutline, Offset(-8.5f * px, -1f * px), Size(3f * px, 3f * px))
                    drawRect(skin.shadeColor, Offset(-8f * px, -0.5f * px), Size(2.5f * px, 2f * px))
                }
                else -> {
                    drawRect(InkOutline, Offset(-8f * px, -1.5f * px), Size(2.5f * px, 3.5f * px))
                    drawRect(skin.shadeColor, Offset(-7.5f * px, -1f * px), Size(2f * px, 2.5f * px))
                }
            }

            // Core body & belly shading
            drawRect(skin.bodyColor, Offset(-5.2f * px, -3.7f * px), Size(10.4f * px, 7.4f * px))
            drawRect(skin.bellyColor, Offset(-2.5f * px, 0.4f * px), Size(6.8f * px, 3.1f * px))
            drawRect(skin.shadeColor, Offset(-5.2f * px, 2.2f * px), Size(9.5f * px, 1.5f * px))

            // Crest / crown variation per silhouette
            when (skin.silhouette) {
                BirdSilhouette.OWL -> {
                    drawRect(InkOutline, Offset(-3f * px, -6f * px), Size(2.2f * px, 2f * px))
                    drawRect(InkOutline, Offset(1.5f * px, -6f * px), Size(2.2f * px, 2f * px))
                    drawRect(skin.crestColor, Offset(-2.6f * px, -5.5f * px), Size(1.5f * px, 1.5f * px))
                    drawRect(skin.crestColor, Offset(1.9f * px, -5.5f * px), Size(1.5f * px, 1.5f * px))
                }
                BirdSilhouette.PHOENIX -> {
                    drawRect(InkOutline, Offset(-3.5f * px, -6.5f * px), Size(5.5f * px, 2.5f * px))
                    drawRect(skin.crestColor, Offset(-3f * px, -6f * px), Size(4.5f * px, 1.8f * px))
                }
                else -> {
                    drawRect(InkOutline, Offset(-2f * px, -5.8f * px), Size(4f * px, 1.8f * px))
                    drawRect(skin.crestColor, Offset(-1.5f * px, -5.3f * px), Size(3f * px, 1.2f * px))
                }
            }

            // Animated pixel wing
            drawRect(InkOutline, Offset(-4.5f * px, -0.8f * px + wingOffset), Size(5.8f * px, 3.8f * px))
            drawRect(skin.wingColor, Offset(-4f * px, -0.3f * px + wingOffset), Size(4.8f * px, 2.8f * px))

            // Eye / Aviator visor
            drawRect(InkOutline, Offset(0.5f * px, -3.2f * px), Size(4f * px, 3.6f * px))
            drawRect(skin.visorColor, Offset(1f * px, -2.7f * px), Size(3f * px, 2.6f * px))
            drawRect(InkOutline, Offset(2.4f * px, -2.0f * px), Size(1.3f * px, 1.6f * px))
            drawRect(Color.White, Offset(1.3f * px, -2.4f * px), Size(0.8f * px, 0.8f * px))

            // Beak
            drawRect(InkOutline, Offset(5.2f * px, -0.9f * px), Size(3.6f * px, 2.8f * px))
            drawRect(skin.beakColor, Offset(5.4f * px, -0.4f * px), Size(3f * px, 1.8f * px))
        }
    }

    private fun drawParticles(scope: DrawScope, engine: GameEngine) {
        for (p in engine.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            scope.drawRect(
                color = p.color.copy(alpha = alpha),
                topLeft = Offset(p.x, p.y),
                size = Size(p.size, p.size)
            )
        }
    }

    private fun drawPopups(scope: DrawScope, engine: GameEngine, textMeasurer: TextMeasurer) {
        val margin = 12f
        for (pop in engine.popups) {
            val alpha = (pop.life / pop.maxLife).coerceIn(0f, 1f)
            val layout = pop.cachedLayout ?: textMeasurer.measure(pop.text, PopupTextStyle).also {
                pop.cachedLayout = it
            }
            val textW = layout.size.width.toFloat()
            val textH = layout.size.height.toFloat()
            val maxLeft = (engine.worldWidth - textW - margin).coerceAtLeast(margin)
            val drawX = (pop.x - textW * 0.5f).coerceIn(margin, maxLeft)
            val drawY = pop.y.coerceIn(16f, GameEngine.GROUND_Y - textH - 16f)

            scope.drawText(
                textLayoutResult = layout,
                color = InkOutline.copy(alpha = alpha * 0.92f),
                topLeft = Offset(drawX + 2f, drawY + 2f)
            )
            scope.drawText(
                textLayoutResult = layout,
                color = pop.color.copy(alpha = alpha),
                topLeft = Offset(drawX, drawY)
            )
        }
    }
}
