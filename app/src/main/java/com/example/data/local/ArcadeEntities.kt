package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.SkinCatalog

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val coins: Int = 0,
    val bestScore: Int = 0,
    val equippedSkinId: String = SkinCatalog.DEFAULT_SKIN_ID,
    val unlockedSkinIdsCsv: String = SkinCatalog.DEFAULT_SKIN_ID,
    val sfxEnabled: Boolean = true,
    val bgmEnabled: Boolean = true,
    val crtEnabled: Boolean = false,
    val ecoModeEnabled: Boolean = false,
    val difficultyMode: String = "ARCADE",
    val dashUpgradeLevel: Int = 0,
    val diveUpgradeLevel: Int = 0,
    val powerUpgradeLevel: Int = 0,
    val starterShieldUnlocked: Boolean = false,
    val bountyStageCsv: String = "0,1,2",
    val bountyProgressCsv: String = "0,0,0",
    val bountiesCompleted: Int = 0,
    val totalRuns: Int = 0,
    val totalSmashes: Int = 0,
    val totalDiveBounces: Int = 0,
    val totalBossesDefeated: Int = 0,
    val highestCombo: Int = 1
) {
    fun unlockedSkinsSet(): Set<String> =
        unlockedSkinIdsCsv
            .split(",")
            .filter { it.isNotBlank() }
            .map { SkinCatalog.normalizeId(it) }
            .toSet() + SkinCatalog.DEFAULT_SKIN_ID
}

@Entity(tableName = "run_records")
data class RunRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val score: Int,
    val maxCombo: Int,
    val barriersSmashed: Int,
    val bossesDefeated: Int,
    val coinsEarned: Int,
    val skinId: String,
    val difficultyMode: String = "ARCADE",
    val biomeReached: String = "SUNLIT_CITADEL",
    val isDailyRun: Boolean = false,
    val diveBounces: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_records")
data class DailyRecordEntity(
    @PrimaryKey val dateKey: Int,
    val bestScore: Int = 0,
    val medalName: String = "NONE",
    val attempts: Int = 0,
    val rewardClaimedTier: Int = 0
)

@Entity(tableName = "ghost_replays")
data class GhostReplayEntity(
    @PrimaryKey val trackId: String,
    val bestScore: Int,
    val skinId: String,
    val framesPayload: String,
    val updatedAt: Long = System.currentTimeMillis()
)
