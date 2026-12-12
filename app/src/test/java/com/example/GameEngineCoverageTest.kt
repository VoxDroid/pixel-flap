package com.example

import com.example.audio.ChiptuneAudioEngine
import com.example.audio.MusicMood
import com.example.data.BiomeType
import com.example.data.DifficultyMode
import com.example.game.BiomeDirector
import com.example.game.BiomePalettes
import com.example.game.BossCore
import com.example.game.BossLaser
import com.example.game.BouncePad
import com.example.game.CoinItem
import com.example.game.ComboRing
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.PipeObstacle
import com.example.game.PowerUpOrb
import com.example.game.PowerUpType
import com.example.game.RunCompletedPayload
import com.example.game.WindColumn
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.abs

class GameEngineCoverageTest {

    private lateinit var audio: ChiptuneAudioEngine
    private lateinit var engine: GameEngine

    @Before
    fun setUp() {
        audio = ChiptuneAudioEngine(null).apply { enabled = false }
        engine = GameEngine(audio)
    }

    @After
    fun tearDown() {
        audio.release()
    }

    private fun advanceScore(targetScore: Int) {
        while (engine.score < targetScore && engine.phase == GamePhase.PLAYING) {
            engine.pipes.add(
                PipeObstacle(
                    id = 9000 + engine.score,
                    x = engine.bird.x - 45f,
                    baseGapCenterY = engine.bird.y,
                    gapCenterY = engine.bird.y,
                    gapHeight = 220f
                )
            )
            engine.step(0.01f)
            if (engine.bird.y > GameEngine.GROUND_Y - 120f) {
                engine.flap()
            }
        }
    }

    private fun triggerAndActivateBoss(scoreThreshold: Int = 15) {
        advanceScore(scoreThreshold)
        // Step through the 1.6s boss warning phase while keeping bird safely airborne
        var safety = 0
        while (!engine.boss.active && safety < 200) {
            if (engine.bird.y > 360f) engine.flap()
            engine.step(0.02f)
            safety++
        }
        assertTrue("Expected boss wave to activate", engine.boss.active)
    }

    @Test
    fun `boss laser tracks bird movement then locks and stays anchored to boss y on every frame`() {
        engine.startNewRun(daily = false)
        triggerAndActivateBoss()

        // Step until a laser spawns while keeping bird moving up and down
        var laserSpawned = false
        for (frame in 0 until 200) {
            if (engine.bird.y > 420f) engine.flap()
            engine.step(0.02f)
            if (engine.boss.lasers.isNotEmpty()) {
                laserSpawned = true
                break
            }
        }
        assertTrue("Expected boss to fire a laser volley", laserSpawned)

        val laser = engine.boss.lasers.first()
        assertTrue("Newly spawned laser should start in tracking phase", laser.isTracking)
        assertTrue("Newly spawned laser should be warning", laser.isWarning)
        assertFalse("Newly spawned laser should not be active yet", laser.isActive)

        // Move bird up decisively during tracking window and verify boss & laser chase bird height
        engine.flap()
        engine.flap()
        var sawTracking = false
        var sawLockedWarning = false
        var sawActiveBeam = false
        var lockedTargetY: Float? = null

        // Give bird shield so active beam won't end test early if aligned
        engine.powerUps.add(PowerUpOrb(x = engine.bird.x, y = engine.bird.y, type = PowerUpType.SHIELD))
        engine.step(0.01f)

        for (step in 0 until 150) {
            if (step % 7 == 0 && engine.bird.y > 260f) engine.flap()
            engine.step(0.016f)
            val currentLaser = engine.boss.lasers.firstOrNull() ?: break
            // CRITICAL INVARIANT: Laser beam Y must ALWAYS equal boss.y on every single frame!
            assertEquals(
                "Boss laser detached from boss Y on step $step!",
                engine.boss.y,
                currentLaser.y,
                0.001f
            )
            when {
                currentLaser.isTracking -> sawTracking = true
                currentLaser.isWarning -> {
                    sawLockedWarning = true
                    if (lockedTargetY == null) {
                        lockedTargetY = currentLaser.targetY
                    } else {
                        assertEquals(
                            "Locked targetY should remain fixed after tracking window ends",
                            lockedTargetY,
                            currentLaser.targetY,
                            0.001f
                        )
                    }
                }
                currentLaser.isActive -> sawActiveBeam = true
            }
        }

        assertTrue("Expected laser tracking phase", sawTracking)
        assertTrue("Expected laser locked warning phase", sawLockedWarning)
        assertTrue("Expected laser active firing phase", sawActiveBeam)
    }

    @Test
    fun `boss laser collision kills unprotected bird consumes shield and respects invulnerability`() {
        // 1. Unprotected bird aligned with active laser triggers GAME_OVER immediately
        var finishedPayload: RunCompletedPayload? = null
        engine.setOnRunFinishedListener { finishedPayload = it }
        engine.startNewRun(daily = false)
        triggerAndActivateBoss()

        // 1a. If Fever is active after scoring, active boss laser must be safely shrugged off
        if (engine.bird.isFever) {
            engine.boss.lasers.clear()
            engine.boss.y = engine.bird.y
            engine.boss.lasers.add(BossLaser(y = engine.bird.y, targetY = engine.bird.y, timer = 1.06f))
            engine.step(0.01f)
            assertEquals("Fever Overdrive should protect bird from boss laser", GamePhase.PLAYING, engine.phase)
        }

        // Wait until Fever and invulnerability timers finish so bird is truly unprotected
        var drainSteps = 0
        while ((engine.bird.isFever || engine.bird.invulnTimer > 0f) && drainSteps < 600) {
            engine.boss.lasers.clear()
            if (engine.bird.y > 380f) engine.flap()
            engine.step(0.02f)
            drainSteps++
        }
        assertFalse(engine.bird.isFever)
        assertFalse(engine.bird.shieldActive)

        // 1b. Unprotected bird aligned with active laser triggers GAME_OVER immediately
        engine.boss.lasers.clear()
        engine.boss.y = engine.bird.y
        engine.boss.lasers.add(
            BossLaser(
                y = engine.bird.y,
                targetY = engine.bird.y,
                timer = 1.06f,
                telegraphDuration = 1.05f,
                activeDuration = 0.50f
            )
        )
        engine.step(0.01f)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertNotNull(finishedPayload)

        // 2. Shielded bird (after Fever drains) absorbs boss laser hit and survives with invulnerability
        engine.startNewRun(daily = false)
        triggerAndActivateBoss()
        var drainSteps2 = 0
        while ((engine.bird.isFever || engine.bird.invulnTimer > 0f) && drainSteps2 < 600) {
            engine.boss.lasers.clear()
            if (engine.bird.y > 380f) engine.flap()
            engine.step(0.02f)
            drainSteps2++
        }
        engine.powerUps.add(PowerUpOrb(x = engine.bird.x, y = engine.bird.y, type = PowerUpType.SHIELD))
        engine.step(0.01f)
        assertTrue(engine.bird.shieldActive)

        engine.boss.lasers.clear()
        engine.boss.y = engine.bird.y
        engine.boss.lasers.add(
            BossLaser(
                y = engine.bird.y,
                targetY = engine.bird.y,
                timer = 1.06f
            )
        )
        engine.step(0.01f)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertFalse("Shield should be consumed by boss laser", engine.bird.shieldActive)
        assertTrue("Invulnerability should be granted after shield break", engine.bird.invulnTimer > 0.5f)
    }

    @Test
    fun `boss cores auto respawn when empty and defeating boss awards score coins and clears state`() {
        engine.startNewRun(daily = false)
        triggerAndActivateBoss()

        assertEquals(3, engine.boss.maxHp) // Wave 1: min(6, 2 + 1) = 3
        assertEquals(MusicMood.BOSS, engine.currentMusicMood())

        // Clearing cores should immediately spawn a replacement core on the next frame
        engine.boss.cores.clear()
        engine.step(0.016f)
        assertTrue("Boss should immediately respawn a core when empty", engine.boss.cores.isNotEmpty())

        // Destroy all boss HP cores
        val hpToClear = engine.boss.hp
        val scoreBefore = engine.score
        val coinsBefore = engine.coinsThisRun
        repeat(hpToClear) { idx ->
            // Drain hitstop first if active
            repeat(5) { engine.step(0.02f) }
            engine.boss.cores.clear()
            engine.boss.cores.add(
                BossCore(
                    id = 500 + idx,
                    x = engine.bird.x,
                    y = engine.bird.y,
                    bobPhase = 0f
                )
            )
            engine.step(0.01f)
        }

        assertFalse("Boss should be defeated when HP reaches 0", engine.boss.active)
        assertTrue("Boss cores should clear on defeat", engine.boss.cores.isEmpty())
        assertTrue("Boss lasers should clear on defeat", engine.boss.lasers.isEmpty())
        assertEquals(1, engine.bossesThisRun)
        assertTrue("Score should include hit bonuses and boss vanquish bonus", engine.score >= scoreBefore + 10)
        assertTrue("Coins should include boss bounty", engine.coinsThisRun >= coinsBefore + 20)
        val expectedMood = if (engine.bird.isFever) MusicMood.FEVER else MusicMood.FLIGHT
        assertEquals(expectedMood, engine.currentMusicMood())
    }

    @Test
    fun `pipes score regular perfect close call and fever tiers accurately`() {
        engine.startNewRun(daily = false)

        // Regular pass (not center, not close call) -> +1
        val startScore = engine.score
        engine.pipes.add(
            PipeObstacle(
                id = 1,
                x = engine.bird.x - 40f,
                baseGapCenterY = engine.bird.y + 42f,
                gapCenterY = engine.bird.y + 42f,
                gapHeight = 200f
            )
        )
        engine.step(0.01f)
        assertEquals(startScore + 1, engine.score)
        assertEquals(1, engine.combo)

        // Perfect pass (distFromCenter < 28f) -> combo++
        engine.pipes.add(
            PipeObstacle(
                id = 2,
                x = engine.bird.x - 40f,
                baseGapCenterY = engine.bird.y,
                gapCenterY = engine.bird.y,
                gapHeight = 200f
            )
        )
        engine.step(0.01f)
        assertEquals(2, engine.combo)
        assertTrue(engine.popups.any { it.text.contains("PERFECT") })

        // Close call skim (minClearance in 0..11f) -> +2
        val preCloseScore = engine.score
        // gapTop = bird.y - bird.radius*0.75 - 5f -> topClearance ~= 5f
        val gapH = 180f
        val closeCenter = engine.bird.y - engine.bird.radius * 0.75f - 5f + gapH * 0.5f
        engine.pipes.add(
            PipeObstacle(
                id = 3,
                x = engine.bird.x - 40f,
                baseGapCenterY = closeCenter,
                gapCenterY = closeCenter,
                gapHeight = gapH
            )
        )
        engine.step(0.01f)
        assertEquals(preCloseScore + 2, engine.score)
        assertTrue(engine.popups.any { it.text.contains("CLOSE CALL") })

        // Oscillating pipe clamps cleanly within vertical screen bounds
        val oscPipe = PipeObstacle(
            id = 4,
            x = engine.worldWidth,
            baseGapCenterY = 40f,
            gapCenterY = 40f,
            gapHeight = 180f,
            oscillationAmp = 60f,
            oscillationSpeed = 2.0f,
            oscillationPhase = 0f
        )
        engine.pipes.add(oscPipe)
        engine.step(0.016f)
        val minAllowed = 112f + oscPipe.gapHeight * 0.5f
        val maxAllowed = GameEngine.GROUND_Y - 102f - oscPipe.gapHeight * 0.5f
        assertTrue(oscPipe.gapCenterY in minAllowed..maxAllowed)
    }

    @Test
    fun `breakable walls smash on dash or shield and kill unprotected bird`() {
        // 1. Dash smashes breakable wall
        engine.startNewRun(daily = false)
        assertTrue(engine.triggerDash())
        val wallPipe = PipeObstacle(
            id = 10,
            x = engine.bird.x - 34f,
            baseGapCenterY = engine.bird.y,
            gapCenterY = engine.bird.y,
            gapHeight = 220f,
            hasBreakableWall = true
        )
        engine.pipes.add(wallPipe)
        engine.step(0.01f)
        assertTrue("Breakable wall should shatter when dashing", wallPipe.wallBroken)
        assertEquals(1, engine.smashesThisRun)
        assertEquals(GamePhase.PLAYING, engine.phase)

        // 2. Shield breaks wall and consumes shield
        engine.startNewRun(daily = false)
        engine.powerUps.add(PowerUpOrb(x = engine.bird.x, y = engine.bird.y, type = PowerUpType.SHIELD))
        engine.step(0.01f)
        val shieldWall = PipeObstacle(
            id = 11,
            x = engine.bird.x - 34f,
            baseGapCenterY = engine.bird.y,
            gapCenterY = engine.bird.y,
            gapHeight = 220f,
            hasBreakableWall = true
        )
        engine.pipes.add(shieldWall)
        engine.step(0.01f)
        assertTrue(shieldWall.wallBroken)
        assertFalse("Shield should be consumed smashing wall", engine.bird.shieldActive)
        assertEquals(GamePhase.PLAYING, engine.phase)

        // 3. Unprotected collision with breakable wall causes GAME_OVER
        engine.startNewRun(daily = false)
        val lethalWall = PipeObstacle(
            id = 12,
            x = engine.bird.x - 34f,
            baseGapCenterY = engine.bird.y,
            gapCenterY = engine.bird.y,
            gapHeight = 220f,
            hasBreakableWall = true
        )
        engine.pipes.add(lethalWall)
        engine.step(0.01f)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
    }

    @Test
    fun `pipe laser gate warning active and off timing plus lethal collision`() {
        val gate = PipeObstacle(
            id = 20,
            x = 200f,
            baseGapCenterY = 300f,
            gapCenterY = 300f,
            gapHeight = 200f,
            hasLaserGate = true,
            laserTimer = 0.20f
        )
        assertFalse(gate.isLaserWarning())
        assertFalse(gate.isLaserActive())

        gate.laserTimer = 1.00f
        assertTrue(gate.isLaserWarning())
        assertFalse(gate.isLaserActive())

        gate.laserTimer = 1.80f
        assertFalse(gate.isLaserWarning())
        assertTrue(gate.isLaserActive())

        // Active laser gate kills unprotected bird passing through beam center
        engine.startNewRun(daily = false)
        engine.pipes.add(
            PipeObstacle(
                id = 21,
                x = engine.bird.x - 34f,
                baseGapCenterY = engine.bird.y,
                gapCenterY = engine.bird.y,
                gapHeight = 240f,
                hasLaserGate = true,
                laserTimer = 1.80f
            )
        )
        engine.step(0.01f)
        assertEquals(GamePhase.GAME_OVER, engine.phase)
    }

    @Test
    fun `non dive fall breaks crate gently without crush bonus and springs off bounce pad`() {
        engine.startNewRun(daily = false)
        engine.bouncePads.clear()
        // Position pad right where bird will land without diving
        engine.bouncePads.add(BouncePad(x = engine.bird.x + 120f, hasCrate = true))

        var padRef = engine.bouncePads.first()
        var bounced = false
        for (i in 0 until 80) {
            // Keep pad directly under bird horizontally as bird falls naturally
            padRef.x = engine.bird.x - padRef.width * 0.5f
            engine.step(0.02f)
            if (engine.diveBouncesThisRun > 0) {
                bounced = true
                break
            }
        }
        assertTrue("Expected spring bounce when falling onto pad", bounced)
        assertTrue("Crate should break when bird falls through it", padRef.crateBroken)
        assertEquals("Non-dive fall should not award crate crush smash count", 0, engine.smashesThisRun)
        assertTrue(engine.popups.any { it.text == "SPRING +1!" })
    }

    @Test
    fun `updraft wind column lifts gliding bird and is ignored during dive slam`() {
        engine.startNewRun(daily = false)
        // Step a moment so bird has downward velocity
        repeat(15) { engine.step(0.02f) }
        val vyWithoutWind = engine.bird.velocityY

        // With wind column overlapping bird while NOT diving, velocity drops (more upward lift)
        engine.windColumns.add(WindColumn(x = engine.bird.x - 20f))
        engine.step(0.02f)
        val vyWithWind = engine.bird.velocityY
        assertTrue(
            "Wind updraft should lift gliding bird ($vyWithWind vs $vyWithoutWind)",
            vyWithWind < vyWithoutWind + 18f
        )

        // While actively diving, wind column is ignored and velocity stays near DIVE_VELOCITY
        assertTrue(engine.triggerDiveSlam())
        engine.windColumns.clear()
        engine.windColumns.add(WindColumn(x = engine.bird.x - 20f))
        engine.step(0.02f)
        assertTrue("Diving bird should punch through updraft", engine.bird.velocityY > 600f)
    }

    @Test
    fun `all four power ups upgrades coin multipliers and fever overdrive work as designed`() {
        engine.difficultyMode = DifficultyMode.TURBO
        engine.powerUpgradeLevel = 2 // +3.0s bonus
        engine.dashUpgradeLevel = 3
        engine.diveUpgradeLevel = 3
        engine.startNewRun(daily = false)

        // MAGNET + SLOW_MO + DOUBLE_COINS + SHIELD
        engine.powerUps.add(PowerUpOrb(x = engine.bird.x, y = engine.bird.y, type = PowerUpType.MAGNET))
        engine.powerUps.add(PowerUpOrb(x = engine.bird.x, y = engine.bird.y, type = PowerUpType.SLOW_MO))
        engine.powerUps.add(PowerUpOrb(x = engine.bird.x, y = engine.bird.y, type = PowerUpType.DOUBLE_COINS))
        engine.powerUps.add(PowerUpOrb(x = engine.bird.x, y = engine.bird.y, type = PowerUpType.SHIELD))
        engine.step(0.01f)

        assertTrue(engine.bird.isMagnet)
        assertTrue(engine.bird.isSlowMo)
        assertTrue(engine.bird.isDoubleCoins)
        assertTrue(engine.bird.shieldActive)
        assertTrue("Chrono Coil level 2 should extend magnet > 11s", engine.bird.magnetTimer > 11f)
        assertTrue("Chrono Coil level 2 should extend slow-mo > 9s", engine.bird.slowMoTimer > 9f)
        assertTrue("Chrono Coil level 2 should extend double coins > 10.5s", engine.bird.doubleCoinsTimer > 10.5f)

        // Magnet pulls nearby coin (< 260f) toward bird and ignores distant coin (> 260f)
        val nearCoin = CoinItem(x = engine.bird.x + 120f, y = engine.bird.y + 60f)
        val farCoin = CoinItem(x = engine.bird.x + 340f, y = engine.bird.y)
        engine.coins.add(nearCoin)
        engine.coins.add(farCoin)
        val nearStartY = nearCoin.y
        val farStartY = farCoin.y
        engine.step(0.02f)
        assertTrue("Magnet should pull near coin vertically toward bird", nearCoin.y < nearStartY)
        assertEquals("Far coin should ignore magnet vertical pull", farStartY, farCoin.y, 0.01f)

        // Coin pickup in TURBO (1.5x) + DOUBLE_COINS (2x) = 3 coins!
        val coinsBefore = engine.coinsThisRun
        engine.coins.add(CoinItem(x = engine.bird.x, y = engine.bird.y))
        engine.step(0.01f)
        assertEquals(coinsBefore + 3, engine.coinsThisRun)

        // Fill Fever meter via Combo Rings (+0.18 each -> 6 rings triggers Fever)
        repeat(6) {
            engine.comboRings.add(ComboRing(x = engine.bird.x, y = engine.bird.y))
            engine.step(0.01f)
        }
        assertTrue("Fever Overdrive should activate at full meter", engine.bird.isFever)
        assertEquals(MusicMood.FEVER, engine.currentMusicMood())

        // HUD snapshot reflects active Fever and timers
        val snap = engine.hudSnapshot()
        assertTrue(snap.isFever)
        assertTrue(snap.shieldActive)
        assertTrue(snap.magnetRemainingSecInt > 0)
        assertTrue(snap.slowMoRemainingSecInt > 0)
        assertTrue(snap.doubleCoinsRemainingSecInt > 0)
    }

    @Test
    fun `difficulty modes starter shield daily run fairness pause resume and menu moods`() {
        // CHILL gives free starter shield
        engine.difficultyMode = DifficultyMode.CHILL
        engine.starterShieldUnlocked = false
        engine.startNewRun(daily = false)
        assertTrue("CHILL should grant free starter shield", engine.bird.shieldActive)

        // DAILY RUN disables free starter shield for fair seeded competition
        engine.starterShieldUnlocked = true
        engine.startNewRun(daily = true, dateKey = 20261225)
        assertFalse("Daily run should disable starter shield", engine.bird.shieldActive)
        assertTrue(engine.isDailyRun)
        assertEquals(20261225, engine.dailyDateKey)

        // Pause / Resume / Menu transitions
        assertEquals(MusicMood.FLIGHT, engine.currentMusicMood())
        engine.pause()
        assertEquals(GamePhase.PAUSED, engine.phase)
        assertEquals(MusicMood.TITLE, engine.currentMusicMood())
        val yWhilePaused = engine.bird.y
        engine.step(0.03f)
        assertEquals("Bird must freeze while PAUSED", yWhilePaused, engine.bird.y, 0.001f)

        engine.resume()
        assertEquals(GamePhase.PLAYING, engine.phase)
        engine.returnToMenu()
        assertEquals(GamePhase.MENU, engine.phase)
        assertEquals(MusicMood.TITLE, engine.currentMusicMood())
    }

    @Test
    fun `biome director palettes blending weather counts and storm lightning work across all biomes`() {
        val director = BiomeDirector()
        for (biome in BiomeType.entries) {
            val palette = BiomePalettes.forBiome(biome)
            assertEquals(palette, BiomePalettes.blend(palette, BiomePalettes.aurora, 0f))
            assertEquals(BiomePalettes.aurora, BiomePalettes.blend(palette, BiomePalettes.aurora, 1f))
            val mid = BiomePalettes.blend(palette, BiomePalettes.aurora, 0.5f)
            assertNotNull(mid)
        }

        // Verify weather particle counts across all 4 biomes and Eco mode
        director.reset(BiomeType.SUNLIT_CITADEL)
        director.step(0.02f, 420f, GameEngine.GROUND_Y, ecoMode = false)
        assertEquals(10, director.weatherParticles.size)

        assertTrue(director.evaluateScoreBiome(12))
        assertFalse(director.evaluateScoreBiome(13)) // Same biome returns false
        director.step(0.02f, 420f, GameEngine.GROUND_Y, ecoMode = false)
        assertEquals(16, director.weatherParticles.size)

        assertTrue(director.evaluateScoreBiome(24)) // STORM_FOUNDRY
        director.step(0.02f, 420f, GameEngine.GROUND_Y, ecoMode = false)
        assertEquals(30, director.weatherParticles.size)

        // Advance time enough to trigger lightning glow in Storm Foundry
        var sawLightning = false
        repeat(40) {
            director.step(0.25f, 420f, GameEngine.GROUND_Y, ecoMode = false)
            if (director.lightningFlashAlpha > 0f) sawLightning = true
        }
        assertTrue("Expected Storm Foundry lightning flash to trigger", sawLightning)

        // AURORA_SUMMIT -> 24 snowflakes; Eco mode clamps to 10
        assertTrue(director.evaluateScoreBiome(36))
        director.step(0.02f, 420f, GameEngine.GROUND_Y, ecoMode = false)
        assertEquals(24, director.weatherParticles.size)
        director.step(0.02f, 420f, GameEngine.GROUND_Y, ecoMode = true)
        assertEquals(10, director.weatherParticles.size)

        // Active palette returns valid color mid-blend
        assertNotEquals(BiomePalettes.foundry, director.activePalette())
    }
}
