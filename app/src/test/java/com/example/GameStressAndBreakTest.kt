package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ChiptuneAudioEngine
import com.example.audio.ChiptuneMusicEngine
import com.example.audio.MusicMood
import com.example.data.ArcadeRepository
import com.example.data.BiomeType
import com.example.data.DifficultyMode
import com.example.data.local.ArcadeDatabase
import com.example.game.BouncePad
import com.example.game.GameEngine
import com.example.game.GamePhase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GameStressAndBreakTest {

    @Test
    fun `break test non finite deltas and extreme viewports never corrupt game state`() {
        val audio = ChiptuneAudioEngine(null).apply { enabled = false }
        val engine = GameEngine(audio)
        engine.startNewRun(daily = false)

        val hostileDeltas = listOf(
            Float.NaN,
            Float.POSITIVE_INFINITY,
            Float.NEGATIVE_INFINITY,
            -100f,
            -0.001f,
            0f,
            10_000f
        )
        for (dt in hostileDeltas) {
            engine.step(dt)
            engine.stepAmbientBackdrop(dt)
            engine.biomeDirector.step(dt, engine.worldWidth, GameEngine.GROUND_Y, ecoMode = false)
            assertTrue("Bird X must stay finite after dt=$dt", engine.bird.x.isFinite())
            assertTrue("Bird Y must stay finite after dt=$dt", engine.bird.y.isFinite())
            assertTrue("Bird VY must stay finite after dt=$dt", engine.bird.velocityY.isFinite())
            assertTrue("worldTime must stay finite after dt=$dt", engine.worldTime.isFinite())
        }

        // Hostile viewport dimensions including zero, negative, NaN, ultra-narrow, and ultra-wide
        val hostileViewports = listOf(
            0f to 0f,
            -100f to 800f,
            800f to -100f,
            Float.NaN to 800f,
            1080f to Float.POSITIVE_INFINITY,
            1f to 1f,
            320f to 2400f,
            3840f to 1f,
            3840f to 800f
        )
        for ((w, h) in hostileViewports) {
            engine.updateViewport(w, h)
            assertTrue(
                "worldWidth out of safe bounds [360..1600] for ${w}x$h: ${engine.worldWidth}",
                engine.worldWidth in 360f..1600f
            )
            assertTrue(engine.worldWidth.isFinite())
        }

        // BiomeDirector with invalid world dimensions must not crash or inject NaN particles
        engine.biomeDirector.step(0.016f, -50f, GameEngine.GROUND_Y, false)
        engine.biomeDirector.step(0.016f, 420f, 10f, false)
        engine.biomeDirector.step(0.016f, Float.NaN, Float.NaN, false)
        for (p in engine.biomeDirector.weatherParticles) {
            assertTrue(p.x.isFinite() && p.y.isFinite())
        }
        audio.release()
    }

    @Test
    fun `break test heavy lag spike dive slam onto bounce pad never tunnels into ground`() {
        val audio = ChiptuneAudioEngine(null).apply { enabled = false }
        val engine = GameEngine(audio)
        engine.startNewRun(daily = false)

        assertTrue(engine.triggerDiveSlam())
        engine.bouncePads.clear()
        val pad = BouncePad(x = engine.bird.x - 41f, hasCrate = true)
        engine.bouncePads.add(pad)

        // Simulate severe 25 FPS lag spike (dt = 0.04f) straight into bounce pad
        var bounced = false
        for (frame in 0 until 25) {
            pad.x = engine.bird.x - pad.width * 0.5f
            engine.step(0.04f)
            if (engine.diveBouncesThisRun > 0) {
                bounced = true
                break
            }
        }
        assertTrue("Dive-Slam under 25 FPS lag must bounce cleanly without tunneling", bounced)
        assertEquals(GamePhase.PLAYING, engine.phase)
        assertTrue("Bird must launch upward after pad bounce", engine.bird.velocityY < 0f)
        audio.release()
    }

    @Test
    fun `break test invalid phase spam and 100x rapid restart leave zero leaked entities`() {
        val audio = ChiptuneAudioEngine(null).apply { enabled = false }
        val engine = GameEngine(audio)

        // Spam actions in MENU
        engine.flap()
        assertFalse(engine.triggerDash())
        assertFalse(engine.triggerDiveSlam())
        engine.pause()
        assertEquals(GamePhase.MENU, engine.phase)
        engine.resume()
        assertEquals(GamePhase.MENU, engine.phase)

        // Spam actions in PAUSED
        engine.startNewRun(daily = false)
        engine.pause()
        val savedY = engine.bird.y
        engine.flap()
        assertFalse(engine.triggerDash())
        assertFalse(engine.triggerDiveSlam())
        assertEquals(savedY, engine.bird.y, 0.001f)

        // 100x rapid start -> step -> returnToMenu -> daily start cycle
        repeat(100) { idx ->
            engine.startNewRun(daily = idx % 2 == 0, dateKey = 20261201 + (idx % 28))
            repeat(8) {
                if (it == 2) engine.flap()
                if (it == 4) engine.triggerDash()
                engine.step(0.02f)
            }
            engine.returnToMenu()
            assertEquals(GamePhase.MENU, engine.phase)
            assertTrue(engine.pipes.isEmpty())
            assertTrue(engine.bouncePads.isEmpty())
            assertTrue(engine.comboRings.isEmpty())
            assertTrue(engine.windColumns.isEmpty())
            assertTrue(engine.coins.isEmpty())
            assertTrue(engine.powerUps.isEmpty())
            assertTrue(engine.particles.isEmpty())
            assertTrue(engine.afterimages.isEmpty())
            assertTrue(engine.popups.isEmpty())
            assertFalse(engine.boss.active)
            assertTrue(engine.boss.cores.isEmpty())
            assertTrue(engine.boss.lasers.isEmpty())
        }
        audio.release()
    }

    @Test
    fun `stress test 10000 frame turbo marathon enforces memory caps finite math and boss laser lock`() {
        val audio = ChiptuneAudioEngine(null).apply { enabled = false }
        val engine = GameEngine(audio)
        engine.difficultyMode = DifficultyMode.TURBO
        engine.dashUpgradeLevel = 3
        engine.diveUpgradeLevel = 3
        engine.powerUpgradeLevel = 3
        engine.starterShieldUnlocked = true
        engine.startNewRun(daily = false)

        var restarts = 0
        var maxParticlesSeen = 0
        var maxAfterimagesSeen = 0
        var maxPopupsSeen = 0
        var bossLasersVerified = 0

        for (frame in 0 until 10_000) {
            if (engine.phase == GamePhase.GAME_OVER) {
                restarts++
                engine.startNewRun(daily = frame % 3 == 0, dateKey = 20261212)
            }

            // Autopilot aims for upcoming pipe gap or center screen to sustain long flights
            val nextPipe = engine.pipes.firstOrNull { it.x + it.width > engine.bird.x - 10f }
            val targetY = nextPipe?.gapCenterY ?: (GameEngine.GROUND_Y * 0.45f)
            if (engine.bird.y > targetY + 24f && engine.bird.velocityY > -40f) {
                engine.flap()
            }
            if (frame % 95 == 0) {
                engine.triggerDash()
            } else if (frame % 173 == 0 && engine.bird.y < GameEngine.GROUND_Y * 0.40f) {
                engine.triggerDiveSlam()
            }

            engine.step(0.016f)

            // Hard memory & invariant checks on EVERY single frame
            assertTrue("Non-finite bird coords on frame $frame", engine.bird.x.isFinite() && engine.bird.y.isFinite())
            assertTrue("Particles exceeded cap 90: ${engine.particles.size}", engine.particles.size <= 90)
            assertTrue("Afterimages exceeded cap 16: ${engine.afterimages.size}", engine.afterimages.size <= 16)
            assertTrue("Popups exceeded cap 8: ${engine.popups.size}", engine.popups.size <= 8)
            assertTrue("Pipes grew unbounded: ${engine.pipes.size}", engine.pipes.size <= 12)
            assertTrue("BouncePads grew unbounded: ${engine.bouncePads.size}", engine.bouncePads.size <= 12)
            assertTrue("ComboRings grew unbounded: ${engine.comboRings.size}", engine.comboRings.size <= 12)
            assertTrue("Boss lasers grew unbounded: ${engine.boss.lasers.size}", engine.boss.lasers.size <= 2)

            if (engine.boss.active && engine.boss.lasers.isNotEmpty()) {
                for (laser in engine.boss.lasers) {
                    assertEquals(
                        "Boss laser detached during marathon on frame $frame",
                        engine.boss.y,
                        laser.y,
                        0.001f
                    )
                    bossLasersVerified++
                }
            }

            maxParticlesSeen = maxOf(maxParticlesSeen, engine.particles.size)
            maxAfterimagesSeen = maxOf(maxAfterimagesSeen, engine.afterimages.size)
            maxPopupsSeen = maxOf(maxPopupsSeen, engine.popups.size)
        }

        assertTrue("Expected particles to exercise pool during 10k marathon", maxParticlesSeen > 0)
        assertTrue("Expected popups to exercise pool during 10k marathon", maxPopupsSeen > 0)
        assertTrue("Expected finite world time after 10k frames", engine.worldTime > 100f)
        assertTrue("Expected bounded restarts ($restarts)", restarts < 200)
        // Ensure afterimages also stayed bounded
        assertTrue(maxAfterimagesSeen <= 16)
        audio.release()
    }

    @Test
    fun `stress test eco mode 3000 frames enforces strict low end device budgets`() {
        val audio = ChiptuneAudioEngine(null).apply { enabled = false }
        val engine = GameEngine(audio)
        engine.ecoMode = true
        engine.startNewRun(daily = false)

        for (frame in 0 until 3_000) {
            if (engine.phase == GamePhase.GAME_OVER) {
                engine.startNewRun(daily = false)
            }
            if (engine.bird.y > GameEngine.GROUND_Y * 0.48f) {
                engine.flap()
            }
            if (frame % 60 == 0) engine.triggerDash()
            engine.step(0.016f)

            assertTrue("Eco particles exceeded cap 34: ${engine.particles.size}", engine.particles.size <= 34)
            assertTrue("Eco mode must never allocate afterimages", engine.afterimages.isEmpty())
            assertEquals("Eco mode must skip hitstop", 0f, engine.hitstopTimer, 0.0001f)
            assertTrue(
                "Eco weather exceeded cap 10: ${engine.biomeDirector.weatherParticles.size}",
                engine.biomeDirector.weatherParticles.size <= 10
            )
        }
        audio.release()
    }

    @Test
    fun `stress test concurrent music engine toggling and 500 run room persistence`() = runTest {
        // 1. Concurrent thread fuzz on ChiptuneMusicEngine
        val music = ChiptuneMusicEngine(autoStart = false)
        val latch = CountDownLatch(4)
        val threads = List(4) { idx ->
            Thread {
                try {
                    repeat(250) { step ->
                        music.setMood(MusicMood.entries[(idx + step) % MusicMood.entries.size])
                        music.setEnabled((step + idx) % 2 == 0)
                        music.setPaused(step % 3 == 0)
                        music.startIfReady()
                    }
                } finally {
                    latch.countDown()
                }
            }.apply { start() }
        }
        assertTrue("Concurrent music threads timed out", latch.await(5, TimeUnit.SECONDS))
        threads.forEach { it.join(1000) }
        music.release()

        // 2. Room DB 500-run stress test
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ArcadeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = ArcadeRepository(db.arcadeDao())
            repo.ensureInitialized()
            for (i in 1..500) {
                repo.recordCompletedRun(
                    score = i,
                    maxCombo = 1 + (i % 8),
                    barriersSmashed = i % 3,
                    diveBounces = i % 2,
                    ringsCleared = i % 4,
                    bossesDefeated = if (i % 50 == 0) 1 else 0,
                    coinsEarned = 2,
                    dashesUsed = 1,
                    skinId = "sky_robin",
                    difficultyMode = DifficultyMode.entries[i % 3],
                    biomeReached = BiomeType.forScore(i)
                )
            }
            val profile = repo.profileFlow.first()
            assertEquals(500, profile.totalRuns)
            assertEquals(500, profile.bestScore)
            assertEquals(10, profile.totalBossesDefeated)
            assertEquals(8, profile.highestCombo)

            val topRuns = repo.topRunsFlow.first()
            assertEquals("Top runs query must be strictly capped at 15", 15, topRuns.size)
            assertEquals(500, topRuns.first().score)
            assertEquals(486, topRuns.last().score)
            for (idx in 0 until topRuns.size - 1) {
                assertTrue(
                    "Top runs must be sorted descending",
                    topRuns[idx].score >= topRuns[idx + 1].score
                )
            }
        } finally {
            db.close()
        }
    }
}
