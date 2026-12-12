package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.width
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ChiptuneAudioEngine
import com.example.data.ArcadeRepository
import com.example.data.BiomeType
import com.example.data.DailyMedal
import com.example.data.DifficultyMode
import com.example.data.SkinCatalog
import com.example.data.TechUpgradeType
import com.example.data.local.ArcadeDatabase
import com.example.game.BouncePad
import com.example.game.ComboRing
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.PowerUpOrb
import com.example.game.PowerUpType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches Pixel Flap`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Pixel Flap", context.getString(R.string.app_name))
    }

    @Test
    fun `daily seeded run generates deterministic obstacle course for identical date key`() {
        val audioA = ChiptuneAudioEngine(null).apply { enabled = false }
        val audioB = ChiptuneAudioEngine(null).apply { enabled = false }
        val engineA = GameEngine(audioA)
        val engineB = GameEngine(audioB)

        engineA.startNewRun(daily = true, dateKey = 20261212)
        engineB.startNewRun(daily = true, dateKey = 20261212)

        repeat(45) {
            if (it % 10 == 0) {
                engineA.flap()
                engineB.flap()
            }
            engineA.step(0.03f)
            engineB.step(0.03f)
        }

        assertTrue("Expected pipes spawned in deterministic daily run", engineA.pipes.isNotEmpty())
        assertEquals(engineA.pipes.size, engineB.pipes.size)
        for (i in engineA.pipes.indices) {
            assertEquals(engineA.pipes[i].gapCenterY, engineB.pipes[i].gapCenterY, 0.01f)
            assertEquals(engineA.pipes[i].gapHeight, engineB.pipes[i].gapHeight, 0.01f)
        }

        audioA.release()
        audioB.release()
    }

    @Test
    fun `dive slam bounce pad combo ring biome transitions and hitstop work cleanly`() {
        val audio = ChiptuneAudioEngine(null).apply { enabled = false }
        val engine = GameEngine(audio)
        engine.startNewRun(daily = false)

        // Trigger Dive-Slam
        assertTrue(engine.triggerDiveSlam())
        assertTrue(engine.bird.isDiving)
        assertFalse(engine.triggerDiveSlam())

        // Place a brass bounce pad with crate ahead along the scrolling dive trajectory
        engine.bouncePads.clear()
        engine.bouncePads.add(
            BouncePad(
                x = engine.bird.x + 56f,
                hasCrate = true
            )
        )
        // Step until bird hits crate & bounce pad
        var bounced = false
        repeat(60) {
            engine.step(0.02f)
            if (engine.diveBouncesThisRun > 0) {
                bounced = true
            }
        }
        assertTrue("Expected dive-slam to bounce off brass pad", bounced)
        assertTrue("Expected crate to be crushed or bounce points awarded", engine.score >= 3)
        assertEquals(GamePhase.PLAYING, engine.phase)

        // Clear a Combo Ring
        val preRingScore = engine.score
        engine.comboRings.add(ComboRing(x = engine.bird.x, y = engine.bird.y))
        engine.step(0.01f)
        assertTrue("Expected ring cleared", engine.ringsClearedThisRun >= 1)
        assertTrue(engine.score >= preRingScore + 2)

        // Verify biome progression helper across all 4 biomes
        assertEquals(BiomeType.SUNLIT_CITADEL, BiomeType.forScore(0))
        assertEquals(BiomeType.AMBER_CANYON, BiomeType.forScore(12))
        assertEquals(BiomeType.STORM_FOUNDRY, BiomeType.forScore(24))
        assertEquals(BiomeType.AURORA_SUMMIT, BiomeType.forScore(36))

        // Shield power-up saves player from ground impact
        engine.startNewRun(daily = false)
        engine.powerUps.add(PowerUpOrb(x = engine.bird.x, y = engine.bird.y, type = PowerUpType.SHIELD))
        engine.step(0.01f)
        assertTrue(engine.bird.shieldActive)
        audio.release()
    }

    @Test
    fun `biome director crossfades smoothly without snapping on score thresholds`() {
        val audio = ChiptuneAudioEngine(null).apply { enabled = false }
        val engine = GameEngine(audio)
        engine.startNewRun(daily = false)

        assertEquals(BiomeType.SUNLIT_CITADEL, engine.biomeDirector.currentBiome)
        assertEquals(1f, engine.biomeDirector.blendProgress, 0.001f)

        // Crossing 12 points starts a smooth crossfade rather than an instant pop
        assertTrue(engine.biomeDirector.evaluateScoreBiome(12))
        assertEquals(BiomeType.SUNLIT_CITADEL, engine.biomeDirector.fromBiome)
        assertEquals(BiomeType.AMBER_CANYON, engine.biomeDirector.currentBiome)
        assertEquals(0f, engine.biomeDirector.blendProgress, 0.001f)

        // Stepping gradually advances blendProgress monotonically to 1.0
        engine.biomeDirector.step(0.5f, engine.worldWidth, GameEngine.GROUND_Y, ecoMode = false)
        assertTrue(engine.biomeDirector.blendProgress in 0.1f..0.4f)
        repeat(8) {
            engine.biomeDirector.step(0.5f, engine.worldWidth, GameEngine.GROUND_Y, ecoMode = false)
        }
        assertEquals(1f, engine.biomeDirector.blendProgress, 0.001f)
        audio.release()
    }

    @Test
    fun `repository persists daily medals one time payouts dive upgrades and bgm toggle`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ArcadeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = ArcadeRepository(db.arcadeDao())
            repo.ensureInitialized()

            // Toggle BGM
            assertTrue(repo.profileFlow.first().bgmEnabled)
            repo.toggleBgm()
            assertFalse(repo.profileFlow.first().bgmEnabled)

            val dateKey = 20261212

            // Daily run scoring 25 -> SILVER medal -> pays BRONZE(40) + SILVER(85) = 125G once
            val firstDaily = repo.recordCompletedRun(
                score = 25,
                maxCombo = 4,
                barriersSmashed = 3,
                diveBounces = 3,
                ringsCleared = 2,
                bossesDefeated = 0,
                coinsEarned = 20,
                dashesUsed = 4,
                skinId = "sky_robin",
                difficultyMode = DifficultyMode.ARCADE,
                biomeReached = BiomeType.STORM_FOUNDRY,
                isDailyRun = true,
                dailyDateKey = dateKey
            )
            assertEquals(DailyMedal.SILVER, firstDaily.dailyMedalEarned)
            assertEquals(125, firstDaily.dailyMedalCoins)

            val dailyRec = repo.observeDailyRecord(dateKey).first()
            assertEquals(25, dailyRec.bestScore)
            assertEquals("SILVER", dailyRec.medalName)
            assertEquals(1, dailyRec.attempts)

            // Replaying daily with lower score does NOT pay medal bonus again
            val secondDaily = repo.recordCompletedRun(
                score = 18,
                maxCombo = 2,
                barriersSmashed = 0,
                diveBounces = 0,
                ringsCleared = 0,
                bossesDefeated = 0,
                coinsEarned = 5,
                dashesUsed = 1,
                skinId = "sky_robin",
                difficultyMode = DifficultyMode.ARCADE,
                biomeReached = BiomeType.AMBER_CANYON,
                isDailyRun = true,
                dailyDateKey = dateKey
            )
            assertEquals(0, secondDaily.dailyMedalCoins)

            // Purchase Dive Thruster upgrade + Brass Falcon skin
            assertTrue(repo.purchaseUpgrade(TechUpgradeType.DIVE_THRUSTER))
            assertEquals(1, repo.profileFlow.first().diveUpgradeLevel)

            val falcon = SkinCatalog.byId("brass_falcon")
            assertTrue(repo.unlockOrEquipSkin(falcon))
            assertEquals("brass_falcon", repo.profileFlow.first().equippedSkinId)
        } finally {
            db.close()
        }
    }

    @Test
    fun `room database migration 1 to 2 to 3 preserves legacy profile and adds v3 tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_v3_test_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val rawV1 = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawV1.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `player_profile` (
                `id` INTEGER NOT NULL,
                `coins` INTEGER NOT NULL,
                `bestScore` INTEGER NOT NULL,
                `equippedSkinId` TEXT NOT NULL,
                `unlockedSkinIdsCsv` TEXT NOT NULL,
                `sfxEnabled` INTEGER NOT NULL,
                `crtEnabled` INTEGER NOT NULL,
                `totalRuns` INTEGER NOT NULL,
                `totalSmashes` INTEGER NOT NULL,
                `totalBossesDefeated` INTEGER NOT NULL,
                `highestCombo` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawV1.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `run_records` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `score` INTEGER NOT NULL,
                `maxCombo` INTEGER NOT NULL,
                `barriersSmashed` INTEGER NOT NULL,
                `bossesDefeated` INTEGER NOT NULL,
                `coinsEarned` INTEGER NOT NULL,
                `skinId` TEXT NOT NULL,
                `timestamp` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawV1.execSQL(
            "INSERT INTO player_profile VALUES (1, 140, 38, 'neon_phoenix', 'cyber_jay,neon_phoenix', 1, 0, 5, 11, 2, 6)"
        )
        rawV1.execSQL(
            "INSERT INTO run_records (score, maxCombo, barriersSmashed, bossesDefeated, coinsEarned, skinId, timestamp) VALUES (38, 6, 4, 1, 52, 'neon_phoenix', 123456)"
        )
        rawV1.execSQL("PRAGMA user_version = 1")
        rawV1.close()

        val migratedDb = Room.databaseBuilder(context, ArcadeDatabase::class.java, dbName)
            .addMigrations(ArcadeDatabase.MIGRATION_1_2, ArcadeDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            runTest {
                val repo = ArcadeRepository(migratedDb.arcadeDao())
                val profile = repo.profileFlow.first()
                assertEquals(140, profile.coins)
                assertEquals(38, profile.bestScore)
                // Legacy neon_phoenix seamlessly normalized to royal_phoenix
                assertEquals("royal_phoenix", profile.equippedSkinId)
                assertTrue(profile.bgmEnabled)
                assertEquals(0, profile.diveUpgradeLevel)

                val runs = repo.topRunsFlow.first()
                assertEquals(1, runs.size)
                assertEquals("SUNLIT_CITADEL", runs.first().biomeReached)
            }
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `ui navigation menu daily run hangar tabs records dash dive and pause work cleanly`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(150)
        composeRule.waitForIdle()

        val rootWidth = composeRule.onRoot().getBoundsInRoot().width
        val bgmW = composeRule.onNodeWithTag("bgm_toggle_button").getBoundsInRoot().width
        val sfxW = composeRule.onNodeWithTag("sfx_toggle_button").getBoundsInRoot().width
        val ecoW = composeRule.onNodeWithTag("eco_toggle_button").getBoundsInRoot().width
        assertTrue("BGM switch stretched: $bgmW vs $rootWidth", bgmW < rootWidth * 0.40f)
        assertTrue("SFX switch stretched: $sfxW vs $rootWidth", sfxW < rootWidth * 0.40f)
        assertTrue("ECO switch stretched: $ecoW vs $rootWidth", ecoW < rootWidth * 0.40f)

        // Title controls visible & Mode cycles
        composeRule.onNodeWithTag("play_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("daily_run_button").assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("difficulty_button").assertIsDisplayed().performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.mainClock.advanceTimeBy(50)
            composeRule.onAllNodes(hasText("MODE: TURBO", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Hangar navigation -> Chassis, Workshop (Dive Thruster), Bounties -> Back
        composeRule.onNodeWithTag("hangar_button").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("SKY ROBIN").assertIsDisplayed()

        composeRule.onNodeWithTag("hangar_tab_workshop").performClick()
        composeRule.mainClock.advanceTimeBy(120)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("DIVE THRUSTER").assertIsDisplayed()
        composeRule.onNodeWithTag("upgrade_dive_thruster").assertIsDisplayed().assertIsNotEnabled()

        composeRule.onNodeWithTag("hangar_tab_bounties").performClick()
        composeRule.mainClock.advanceTimeBy(120)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("BOUNTIES CLEARED: 0").assertIsDisplayed()

        composeRule.onNodeWithTag("hangar_back_button").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.waitForIdle()

        // Records navigation -> Daily Seeded Run card -> Back
        composeRule.onNodeWithTag("records_button").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("DAILY SEEDED RUN").assertIsDisplayed()
        composeRule.onNodeWithTag("records_back_button").performClick()
        composeRule.mainClock.advanceTimeBy(250)
        composeRule.waitForIdle()

        // Launch Run -> verify compact DASH & DIVE triggers -> Pause -> Main Menu
        composeRule.onNodeWithTag("play_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.mainClock.advanceTimeBy(50)
            composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("dash_button"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        val dashW = composeRule.onNodeWithTag("dash_button").getBoundsInRoot().width
        val diveW = composeRule.onNodeWithTag("dive_button").getBoundsInRoot().width
        assertTrue("DASH button stretched: $dashW vs $rootWidth", dashW < rootWidth * 0.45f)
        assertTrue("DIVE button stretched: $diveW vs $rootWidth", diveW < rootWidth * 0.45f)

        composeRule.onNodeWithTag("dive_button").assertIsDisplayed().assertIsEnabled().performClick()
        composeRule.mainClock.advanceTimeBy(50)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pause_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("resume_button").assertIsDisplayed()

        // Restart cleanly via Pause modal PLAY AGAIN button
        composeRule.onNodeWithTag("pause_retry_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dash_button").assertIsDisplayed()

        // Pause -> Main Menu -> Verify zero ghost references -> Launch Daily Run
        composeRule.onNodeWithTag("pause_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pause_menu_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("play_button").assertIsDisplayed()
        assertTrue(
            "Ghost UI text must not appear on Title screen",
            composeRule.onAllNodes(hasText("GHOST", substring = true, ignoreCase = true))
                .fetchSemanticsNodes().isEmpty()
        )

        composeRule.onNodeWithTag("daily_run_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3000) {
            composeRule.mainClock.advanceTimeBy(50)
            composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("dash_button"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("dash_button").assertIsDisplayed().performClick()
        composeRule.mainClock.advanceTimeBy(50)
        composeRule.waitForIdle()
    }
}
