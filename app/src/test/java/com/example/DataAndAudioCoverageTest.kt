package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ChiptuneAudioEngine
import com.example.audio.ChiptuneMusicEngine
import com.example.audio.MusicMood
import com.example.data.ActiveBountyState
import com.example.data.ArcadeRepository
import com.example.data.BiomeType
import com.example.data.BountyCatalog
import com.example.data.BountyDefinition
import com.example.data.BountyMetric
import com.example.data.DailyMedal
import com.example.data.DailySeedClock
import com.example.data.DifficultyMode
import com.example.data.SkinCatalog
import com.example.data.TechUpgradeType
import com.example.data.local.ArcadeDatabase
import com.example.data.local.PlayerProfileEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataAndAudioCoverageTest {

    @Test
    fun `progression enums clock and tech upgrade costs cover every branch`() {
        // BiomeType
        assertEquals(BiomeType.SUNLIT_CITADEL, BiomeType.forScore(-5))
        assertEquals(BiomeType.SUNLIT_CITADEL, BiomeType.forScore(0))
        assertEquals(BiomeType.AMBER_CANYON, BiomeType.forScore(12))
        assertEquals(BiomeType.STORM_FOUNDRY, BiomeType.forScore(24))
        assertEquals(BiomeType.AURORA_SUMMIT, BiomeType.forScore(36))
        assertEquals(BiomeType.SUNLIT_CITADEL, BiomeType.forScore(48)) // Cycles cleanly
        assertEquals(BiomeType.AURORA_SUMMIT, BiomeType.fromName("AURORA_SUMMIT"))
        assertEquals(BiomeType.SUNLIT_CITADEL, BiomeType.fromName("UNKNOWN_BIOME"))

        // DifficultyMode
        assertEquals(DifficultyMode.ARCADE, DifficultyMode.CHILL.next())
        assertEquals(DifficultyMode.TURBO, DifficultyMode.ARCADE.next())
        assertEquals(DifficultyMode.CHILL, DifficultyMode.TURBO.next())
        assertEquals(DifficultyMode.TURBO, DifficultyMode.fromName("TURBO"))
        assertEquals(DifficultyMode.ARCADE, DifficultyMode.fromName("INVALID"))

        // DailyMedal
        assertEquals(DailyMedal.NONE, DailyMedal.forScore(0))
        assertEquals(DailyMedal.NONE, DailyMedal.forScore(9))
        assertEquals(DailyMedal.BRONZE, DailyMedal.forScore(10))
        assertEquals(DailyMedal.SILVER, DailyMedal.forScore(22))
        assertEquals(DailyMedal.GOLD, DailyMedal.forScore(36))
        assertEquals(DailyMedal.PLATINUM, DailyMedal.forScore(52))
        assertEquals(DailyMedal.GOLD, DailyMedal.fromName("GOLD"))
        assertEquals(DailyMedal.NONE, DailyMedal.fromName("MYTHIC"))

        // DailySeedClock across all 12 months + track IDs
        val expectedMonths = listOf(
            "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
            "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
        )
        for (m in 1..12) {
            val formatted = DailySeedClock.formatDateKey(20260000 + m * 100 + 5)
            assertEquals("${expectedMonths[m - 1]} 05 • 2026", formatted)
        }
        assertEquals("DEC 01 • 2026", DailySeedClock.formatDateKey(20269901))
        assertEquals("DAILY_20261212", DailySeedClock.trackIdFor(DifficultyMode.TURBO, true, 20261212))
        assertEquals("TURBO", DailySeedClock.trackIdFor(DifficultyMode.TURBO, false, 20261212))
        assertTrue(DailySeedClock.todayDateKey() >= 20200101)

        // TechUpgradeType
        for (upgrade in TechUpgradeType.entries) {
            for (lvl in 0 until upgrade.maxLevel) {
                assertEquals(upgrade.levelCosts[lvl], upgrade.costForNextLevel(lvl))
            }
            assertNull(upgrade.costForNextLevel(upgrade.maxLevel))
            assertNull(upgrade.costForNextLevel(-1))
        }
    }

    @Test
    fun `skin catalog legacy normalization and profile unlocked set cover every bird`() {
        assertEquals(6, SkinCatalog.skins.size)
        val legacyPairs = mapOf(
            "cyber_jay" to "sky_robin",
            "neon_phoenix" to "royal_phoenix",
            "bit_bot" to "brass_falcon",
            "plasma_duck" to "sunfire_finch",
            "void_raven" to "storm_crow",
            "golden_mech" to "frost_owl"
        )
        legacyPairs.forEach { (legacy, expected) ->
            assertEquals(expected, SkinCatalog.normalizeId(legacy))
            assertEquals(expected, SkinCatalog.byId(legacy).id)
        }
        assertEquals(SkinCatalog.DEFAULT_SKIN_ID, SkinCatalog.byId("nonexistent_bird").id)

        val entity = PlayerProfileEntity(unlockedSkinIdsCsv = "cyber_jay,,void_raven, ")
        val unlocked = entity.unlockedSkinsSet()
        assertTrue(unlocked.contains("sky_robin"))
        assertTrue(unlocked.contains("storm_crow"))
        assertEquals(2, unlocked.size)
    }

    @Test
    fun `bounty catalog handles malformed csv clamping and all 8 metrics in repository`() = runTest {
        // Malformed CSV fallback
        val parsed = BountyCatalog.parseIntList("bad, , 5", listOf(0, 1, 2))
        assertEquals(listOf(5, 1, 2), parsed)

        val state = ActiveBountyState(
            slotIndex = 0,
            definition = BountyDefinition("t", "T", target = 0, rewardCoins = 10, metric = BountyMetric.COINS),
            progress = 5
        )
        assertEquals(1f, state.ratio, 0.001f)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ArcadeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = ArcadeRepository(db.arcadeDao())
            repo.ensureInitialized()

            // Cycle through all 9 pool bounties (covering all 8 BountyMetric types)
            // Initial slots: 0 (COINS:18), 1 (SMASHES:3), 2 (DIVE_BOUNCES:3)
            val r1 = repo.recordCompletedRun(
                score = 20, maxCombo = 5, barriersSmashed = 4, diveBounces = 4,
                ringsCleared = 6, bossesDefeated = 2, coinsEarned = 20, dashesUsed = 8,
                skinId = "sky_robin"
            )
            assertEquals(3, r1.completedBounties.size)
            assertEquals(30 + 35 + 40, r1.bountyCoinsEarned)

            // Next slots: 3 (RINGS:5), 4 (BEST_COMBO:4), 5 (SCORE:15)
            val r2 = repo.recordCompletedRun(
                score = 16, maxCombo = 4, barriersSmashed = 0, diveBounces = 0,
                ringsCleared = 5, bossesDefeated = 0, coinsEarned = 10, dashesUsed = 0,
                skinId = "sky_robin"
            )
            assertEquals(3, r2.completedBounties.size)
            assertEquals(40 + 40 + 45, r2.bountyCoinsEarned)

            // Next slots: 6 (DASHES:6), 7 (BOSSES:1), 8 (COINS:40)
            val r3 = repo.recordCompletedRun(
                score = 5, maxCombo = 2, barriersSmashed = 0, diveBounces = 0,
                ringsCleared = 0, bossesDefeated = 1, coinsEarned = 40, dashesUsed = 6,
                skinId = "sky_robin"
            )
            assertEquals(3, r3.completedBounties.size)
            assertEquals(30 + 65 + 55, r3.bountyCoinsEarned)
            assertEquals(9, repo.profileFlow.first().bountiesCompleted)
        } finally {
            db.close()
        }
    }

    @Test
    fun `repository toggles upgrades skins progressive daily medals and negative metric guard`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ArcadeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = ArcadeRepository(db.arcadeDao())
            repo.ensureInitialized()

            // Settings toggles & difficulty cycling
            repo.toggleSfx()
            repo.toggleBgm()
            repo.toggleEcoMode()
            repo.cycleDifficulty()
            var profile = repo.profileFlow.first()
            assertFalse(profile.sfxEnabled)
            assertFalse(profile.bgmEnabled)
            assertTrue(profile.ecoModeEnabled)
            assertEquals("TURBO", profile.difficultyMode)

            // Empty / negative run should NOT corrupt totals or insert run_records row
            repo.recordCompletedRun(
                score = -10, maxCombo = -3, barriersSmashed = -2, diveBounces = -1,
                ringsCleared = -5, bossesDefeated = -1, coinsEarned = -50, dashesUsed = -4,
                skinId = "sky_robin"
            )
            profile = repo.profileFlow.first()
            assertEquals(0, profile.coins)
            assertEquals(0, profile.bestScore)
            assertEquals(0, repo.topRunsFlow.first().size)

            // Progressive daily medal payouts: BRONZE (+40), then GOLD (+85+150=235), then PLATINUM (+240)
            val dateKey = 20261224
            val bronzeRun = repo.recordCompletedRun(
                score = 12, maxCombo = 2, barriersSmashed = 0, diveBounces = 0,
                ringsCleared = 0, bossesDefeated = 0, coinsEarned = 10, dashesUsed = 0,
                skinId = "sky_robin", isDailyRun = true, dailyDateKey = dateKey
            )
            assertEquals(DailyMedal.BRONZE, bronzeRun.dailyMedalEarned)
            assertEquals(40, bronzeRun.dailyMedalCoins)

            val goldRun = repo.recordCompletedRun(
                score = 40, maxCombo = 3, barriersSmashed = 0, diveBounces = 0,
                ringsCleared = 0, bossesDefeated = 0, coinsEarned = 10, dashesUsed = 0,
                skinId = "sky_robin", isDailyRun = true, dailyDateKey = dateKey
            )
            assertEquals(DailyMedal.GOLD, goldRun.dailyMedalEarned)
            assertEquals(85 + 150, goldRun.dailyMedalCoins)

            val platRun = repo.recordCompletedRun(
                score = 60, maxCombo = 5, barriersSmashed = 0, diveBounces = 0,
                ringsCleared = 0, bossesDefeated = 0, coinsEarned = 2000, dashesUsed = 0,
                skinId = "sky_robin", isDailyRun = true, dailyDateKey = dateKey
            )
            assertEquals(DailyMedal.PLATINUM, platRun.dailyMedalEarned)
            assertEquals(240, platRun.dailyMedalCoins)

            // Max out every TechUpgradeType and verify extra purchases return false
            for (upgrade in TechUpgradeType.entries) {
                repeat(upgrade.maxLevel) {
                    assertTrue("Expected purchase of $upgrade level $it", repo.purchaseUpgrade(upgrade))
                }
                assertFalse("Purchasing past maxLevel for $upgrade must fail", repo.purchaseUpgrade(upgrade))
            }

            // Unlock all skins + re-equip already unlocked skin without spending coins
            val coinsBeforeReequip: Int
            for (skin in SkinCatalog.skins) {
                assertTrue(repo.unlockOrEquipSkin(skin))
            }
            coinsBeforeReequip = repo.profileFlow.first().coins
            assertTrue(repo.unlockOrEquipSkin(SkinCatalog.byId("sky_robin")))
            assertEquals(coinsBeforeReequip, repo.profileFlow.first().coins)
            assertEquals("sky_robin", repo.profileFlow.first().equippedSkinId)
        } finally {
            db.close()
        }
    }

    @Test
    fun `room migration 2 to 3 preserves v2 profile and runs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_2_to_3_test_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        val rawV2 = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawV2.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `player_profile` (
                `id` INTEGER NOT NULL, `coins` INTEGER NOT NULL, `bestScore` INTEGER NOT NULL,
                `equippedSkinId` TEXT NOT NULL, `unlockedSkinIdsCsv` TEXT NOT NULL,
                `sfxEnabled` INTEGER NOT NULL, `crtEnabled` INTEGER NOT NULL,
                `ecoModeEnabled` INTEGER NOT NULL DEFAULT 0,
                `difficultyMode` TEXT NOT NULL DEFAULT 'ARCADE',
                `dashUpgradeLevel` INTEGER NOT NULL DEFAULT 0,
                `powerUpgradeLevel` INTEGER NOT NULL DEFAULT 0,
                `starterShieldUnlocked` INTEGER NOT NULL DEFAULT 0,
                `bountyStageCsv` TEXT NOT NULL DEFAULT '0,1,2',
                `bountyProgressCsv` TEXT NOT NULL DEFAULT '0,0,0',
                `bountiesCompleted` INTEGER NOT NULL DEFAULT 0,
                `totalRuns` INTEGER NOT NULL, `totalSmashes` INTEGER NOT NULL,
                `totalBossesDefeated` INTEGER NOT NULL, `highestCombo` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        rawV2.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `run_records` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `score` INTEGER NOT NULL, `maxCombo` INTEGER NOT NULL,
                `barriersSmashed` INTEGER NOT NULL, `bossesDefeated` INTEGER NOT NULL,
                `coinsEarned` INTEGER NOT NULL, `skinId` TEXT NOT NULL,
                `difficultyMode` TEXT NOT NULL DEFAULT 'ARCADE',
                `timestamp` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawV2.execSQL(
            "INSERT INTO player_profile VALUES (1, 250, 44, 'bit_bot', 'cyber_jay,bit_bot', 1, 0, 1, 'TURBO', 2, 1, 1, '3,4,5', '1,2,0', 3, 12, 15, 4, 7)"
        )
        rawV2.execSQL("PRAGMA user_version = 2")
        rawV2.close()

        val migrated = Room.databaseBuilder(context, ArcadeDatabase::class.java, dbName)
            .addMigrations(ArcadeDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            runTest {
                val repo = ArcadeRepository(migrated.arcadeDao())
                val p = repo.profileFlow.first()
                assertEquals(250, p.coins)
                assertEquals(44, p.bestScore)
                assertEquals("brass_falcon", p.equippedSkinId)
                assertTrue(p.ecoModeEnabled)
                assertTrue(p.bgmEnabled)
                assertEquals(2, p.dashUpgradeLevel)
                assertEquals(0, p.diveUpgradeLevel)
            }
        } finally {
            migrated.close()
            dbFile.delete()
        }
    }

    @Test
    fun `audio and music engines execute all methods safely without crashes`() {
        val sfx = ChiptuneAudioEngine(null)
        sfx.enabled = true
        sfx.playFlap()
        sfx.playDash()
        sfx.playDiveSlam()
        sfx.playBouncePad()
        sfx.playRing(4)
        sfx.playBiomeShift()
        sfx.playSmash()
        sfx.playCoin()
        sfx.playScore(8)
        sfx.playPerfect()
        sfx.playPowerUp()
        sfx.playShieldBreak()
        sfx.playFeverStart()
        sfx.playBossWarning()
        sfx.playBossHit()
        sfx.playBossDefeated()
        sfx.playGameOver()
        sfx.enabled = false
        sfx.playFlap()
        sfx.release()

        val bgm = ChiptuneMusicEngine(autoStart = false)
        for (mood in MusicMood.entries) {
            bgm.setMood(mood)
        }
        bgm.setEnabled(false)
        bgm.setPaused(true)
        bgm.setEnabled(true)
        bgm.setPaused(false)
        bgm.startIfReady()
        bgm.release()
    }
}
