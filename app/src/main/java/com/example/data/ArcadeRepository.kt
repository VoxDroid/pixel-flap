package com.example.data

import com.example.data.local.ArcadeDao
import com.example.data.local.DailyRecordEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.RunRecordEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.max

class ArcadeRepository(private val dao: ArcadeDao) {

    val profileFlow: Flow<PlayerProfileEntity> = dao.observeProfile().map { entity ->
        val base = entity ?: PlayerProfileEntity()
        val normalizedEquipped = SkinCatalog.normalizeId(base.equippedSkinId)
        if (normalizedEquipped != base.equippedSkinId) {
            base.copy(equippedSkinId = normalizedEquipped)
        } else {
            base
        }
    }

    val topRunsFlow: Flow<List<RunRecordEntity>> = dao.observeTopRuns()

    fun observeDailyRecord(dateKey: Int): Flow<DailyRecordEntity> =
        dao.observeDailyRecord(dateKey).map { it ?: DailyRecordEntity(dateKey = dateKey) }

    suspend fun ensureInitialized() {
        if (dao.getProfileOnce() == null) {
            dao.upsertProfile(PlayerProfileEntity())
        }
    }

    suspend fun recordCompletedRun(
        score: Int,
        maxCombo: Int,
        barriersSmashed: Int,
        diveBounces: Int,
        ringsCleared: Int,
        bossesDefeated: Int,
        coinsEarned: Int,
        dashesUsed: Int,
        skinId: String,
        difficultyMode: DifficultyMode = DifficultyMode.ARCADE,
        biomeReached: BiomeType = BiomeType.SUNLIT_CITADEL,
        isDailyRun: Boolean = false,
        dailyDateKey: Int = DailySeedClock.todayDateKey()
    ): RunRewardSummary {
        val safeScore = score.coerceAtLeast(0)
        val safeMaxCombo = maxCombo.coerceAtLeast(1)
        val safeSmashes = barriersSmashed.coerceAtLeast(0)
        val safeBounces = diveBounces.coerceAtLeast(0)
        val safeRings = ringsCleared.coerceAtLeast(0)
        val safeBosses = bossesDefeated.coerceAtLeast(0)
        val safeCoins = coinsEarned.coerceAtLeast(0)
        val safeDashes = dashesUsed.coerceAtLeast(0)

        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        val normalizedSkin = SkinCatalog.normalizeId(skinId)
        val isNewBest = safeScore > current.bestScore && safeScore > 0

        val stages = BountyCatalog.parseIntList(current.bountyStageCsv, listOf(0, 1, 2))
        val progress = BountyCatalog.parseIntList(current.bountyProgressCsv, listOf(0, 0, 0))
        var bountyCoins = 0
        var completedCount = current.bountiesCompleted
        val completedTitles = mutableListOf<String>()

        for (slot in 0 until 3) {
            val def = BountyCatalog.pool[stages[slot].mod(BountyCatalog.pool.size)]
            val updatedVal = when (def.metric) {
                BountyMetric.COINS -> progress[slot] + safeCoins
                BountyMetric.SMASHES -> progress[slot] + safeSmashes
                BountyMetric.DIVE_BOUNCES -> progress[slot] + safeBounces
                BountyMetric.RINGS -> progress[slot] + safeRings
                BountyMetric.BOSSES -> progress[slot] + safeBosses
                BountyMetric.DASHES -> progress[slot] + safeDashes
                BountyMetric.SCORE -> if (safeScore >= def.target) def.target else progress[slot]
                BountyMetric.BEST_COMBO -> if (safeMaxCombo >= def.target) def.target else progress[slot]
            }
            if (updatedVal >= def.target) {
                bountyCoins += def.rewardCoins
                completedCount++
                completedTitles.add(def.title)
                progress[slot] = 0
                stages[slot] = (stages[slot] + 3) % BountyCatalog.pool.size
            } else {
                progress[slot] = updatedVal
            }
        }

        // Daily Seeded Run medal & one-time tier reward payout
        var dailyMedalEarned = DailyMedal.NONE
        var dailyMedalCoins = 0
        if (isDailyRun) {
            val existingDaily = dao.getDailyRecordOnce(dailyDateKey)
                ?: DailyRecordEntity(dateKey = dailyDateKey)
            val newDailyBest = max(existingDaily.bestScore, safeScore)
            val achievedMedal = DailyMedal.forScore(newDailyBest)
            val currentRunMedal = DailyMedal.forScore(safeScore)
            val newClaimedTier = max(existingDaily.rewardClaimedTier, achievedMedal.ordinal)
            if (achievedMedal.ordinal > existingDaily.rewardClaimedTier) {
                // Pay out newly crossed medal tiers once per day
                for (tier in (existingDaily.rewardClaimedTier + 1)..achievedMedal.ordinal) {
                    dailyMedalCoins += DailyMedal.entries[tier].coinReward
                }
                dailyMedalEarned = achievedMedal
            } else {
                dailyMedalEarned = currentRunMedal
            }
            dao.upsertDailyRecord(
                existingDaily.copy(
                    bestScore = newDailyBest,
                    medalName = achievedMedal.name,
                    attempts = existingDaily.attempts + 1,
                    rewardClaimedTier = newClaimedTier
                )
            )
        }

        val updated = current.copy(
            coins = current.coins + safeCoins + bountyCoins + dailyMedalCoins,
            bestScore = max(current.bestScore, safeScore),
            totalRuns = current.totalRuns + 1,
            totalSmashes = current.totalSmashes + safeSmashes,
            totalDiveBounces = current.totalDiveBounces + safeBounces,
            totalBossesDefeated = current.totalBossesDefeated + safeBosses,
            highestCombo = max(current.highestCombo, safeMaxCombo),
            bountyStageCsv = stages.joinToString(","),
            bountyProgressCsv = progress.joinToString(","),
            bountiesCompleted = completedCount
        )
        dao.upsertProfile(updated)

        if (safeScore > 0 || safeCoins > 0 || safeSmashes > 0 || safeBounces > 0) {
            dao.insertRun(
                RunRecordEntity(
                    score = safeScore,
                    maxCombo = safeMaxCombo,
                    barriersSmashed = safeSmashes,
                    bossesDefeated = safeBosses,
                    coinsEarned = safeCoins + dailyMedalCoins,
                    skinId = normalizedSkin,
                    difficultyMode = difficultyMode.name,
                    biomeReached = biomeReached.name,
                    isDailyRun = isDailyRun,
                    diveBounces = safeBounces
                )
            )
        }

        return RunRewardSummary(
            isNewBest = isNewBest,
            bountyCoinsEarned = bountyCoins,
            completedBounties = completedTitles,
            dailyMedalEarned = dailyMedalEarned,
            dailyMedalCoins = dailyMedalCoins
        )
    }

    suspend fun unlockOrEquipSkin(skin: BirdSkin): Boolean {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        val unlocked = current.unlockedSkinsSet()
        return if (unlocked.contains(skin.id)) {
            dao.upsertProfile(current.copy(equippedSkinId = skin.id))
            true
        } else if (current.coins >= skin.cost) {
            val updatedSet = (unlocked + skin.id).joinToString(",")
            dao.upsertProfile(
                current.copy(
                    coins = current.coins - skin.cost,
                    unlockedSkinIdsCsv = updatedSet,
                    equippedSkinId = skin.id
                )
            )
            true
        } else {
            false
        }
    }

    suspend fun purchaseUpgrade(upgrade: TechUpgradeType): Boolean {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        val currentLevel = when (upgrade) {
            TechUpgradeType.DASH_CAPACITOR -> current.dashUpgradeLevel
            TechUpgradeType.DIVE_THRUSTER -> current.diveUpgradeLevel
            TechUpgradeType.CHRONO_COIL -> current.powerUpgradeLevel
            TechUpgradeType.STARTER_AEGIS -> if (current.starterShieldUnlocked) 1 else 0
        }
        val cost = upgrade.costForNextLevel(currentLevel) ?: return false
        if (current.coins < cost) return false

        val updated = when (upgrade) {
            TechUpgradeType.DASH_CAPACITOR -> current.copy(
                coins = current.coins - cost,
                dashUpgradeLevel = currentLevel + 1
            )
            TechUpgradeType.DIVE_THRUSTER -> current.copy(
                coins = current.coins - cost,
                diveUpgradeLevel = currentLevel + 1
            )
            TechUpgradeType.CHRONO_COIL -> current.copy(
                coins = current.coins - cost,
                powerUpgradeLevel = currentLevel + 1
            )
            TechUpgradeType.STARTER_AEGIS -> current.copy(
                coins = current.coins - cost,
                starterShieldUnlocked = true
            )
        }
        dao.upsertProfile(updated)
        return true
    }

    suspend fun toggleSfx() {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(current.copy(sfxEnabled = !current.sfxEnabled))
    }

    suspend fun toggleBgm() {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(current.copy(bgmEnabled = !current.bgmEnabled))
    }

    suspend fun toggleEcoMode() {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        dao.upsertProfile(current.copy(ecoModeEnabled = !current.ecoModeEnabled))
    }

    suspend fun cycleDifficulty() {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity()
        val next = DifficultyMode.fromName(current.difficultyMode).next()
        dao.upsertProfile(current.copy(difficultyMode = next.name))
    }
}
