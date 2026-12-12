package com.example.data

import java.util.Calendar

enum class BiomeType(
    val title: String,
    val subtitle: String,
    val bossName: String
) {
    SUNLIT_CITADEL(
        title = "SUNLIT CITADEL",
        subtitle = "UPDRAFT COLUMNS",
        bossName = "SKY GALLEON HAWK"
    ),
    AMBER_CANYON(
        title = "AMBER CANYON",
        subtitle = "CRUMBLING MASONRY",
        bossName = "CANYON GOLEM"
    ),
    STORM_FOUNDRY(
        title = "STORM FOUNDRY",
        subtitle = "TESLA ARC GATES",
        bossName = "VOLT LEVIATHAN"
    ),
    AURORA_SUMMIT(
        title = "AURORA SUMMIT",
        subtitle = "GLACIAL SHATTER",
        bossName = "FROST WYRM"
    );

    companion object {
        fun forScore(score: Int): BiomeType {
            val idx = (score / 12).coerceAtLeast(0) % entries.size
            return entries[idx]
        }

        fun fromName(name: String): BiomeType =
            entries.firstOrNull { it.name == name } ?: SUNLIT_CITADEL
    }
}

enum class DifficultyMode(
    val label: String,
    val speedMultiplier: Float,
    val gapBonus: Float,
    val gravityScale: Float,
    val coinMultiplier: Float,
    val starterShieldFree: Boolean,
    val summary: String
) {
    CHILL(
        label = "CHILL",
        speedMultiplier = 0.85f,
        gapBonus = 30f,
        gravityScale = 0.87f,
        coinMultiplier = 1.0f,
        starterShieldFree = true,
        summary = "Wider skies • Free shield"
    ),
    ARCADE(
        label = "ARCADE",
        speedMultiplier = 1.0f,
        gapBonus = 0f,
        gravityScale = 1.0f,
        coinMultiplier = 1.0f,
        starterShieldFree = false,
        summary = "Balanced 16-bit challenge"
    ),
    TURBO(
        label = "TURBO",
        speedMultiplier = 1.20f,
        gapBonus = -12f,
        gravityScale = 1.08f,
        coinMultiplier = 1.5f,
        starterShieldFree = false,
        summary = "High speed • +50% coins"
    );

    fun next(): DifficultyMode = when (this) {
        CHILL -> ARCADE
        ARCADE -> TURBO
        TURBO -> CHILL
    }

    companion object {
        fun fromName(name: String): DifficultyMode =
            entries.firstOrNull { it.name == name } ?: ARCADE
    }
}

enum class DailyMedal(
    val label: String,
    val minScore: Int,
    val coinReward: Int
) {
    NONE("NO MEDAL", 0, 0),
    BRONZE("BRONZE", 10, 40),
    SILVER("SILVER", 22, 85),
    GOLD("GOLD", 36, 150),
    PLATINUM("PLATINUM", 52, 240);

    companion object {
        fun forScore(score: Int): DailyMedal = when {
            score >= PLATINUM.minScore -> PLATINUM
            score >= GOLD.minScore -> GOLD
            score >= SILVER.minScore -> SILVER
            score >= BRONZE.minScore -> BRONZE
            else -> NONE
        }

        fun fromName(name: String): DailyMedal =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

object DailySeedClock {
    fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return year * 10000 + month * 100 + day
    }

    fun formatDateKey(dateKey: Int): String {
        val year = dateKey / 10000
        val month = (dateKey / 100) % 100
        val day = dateKey % 100
        val monthShort = when (month) {
            1 -> "JAN"
            2 -> "FEB"
            3 -> "MAR"
            4 -> "APR"
            5 -> "MAY"
            6 -> "JUN"
            7 -> "JUL"
            8 -> "AUG"
            9 -> "SEP"
            10 -> "OCT"
            11 -> "NOV"
            else -> "DEC"
        }
        return "$monthShort ${day.toString().padStart(2, '0')} • $year"
    }

    fun trackIdFor(difficulty: DifficultyMode, isDaily: Boolean, dateKey: Int): String =
        if (isDaily) "DAILY_$dateKey" else difficulty.name
}

enum class TechUpgradeType(
    val id: String,
    val title: String,
    val description: String,
    val maxLevel: Int,
    val levelCosts: List<Int>
) {
    DASH_CAPACITOR(
        id = "dash_capacitor",
        title = "DASH CAPACITOR",
        description = "Recharges Dash 16% faster per level",
        maxLevel = 3,
        levelCosts = listOf(45, 95, 175)
    ),
    DIVE_THRUSTER(
        id = "dive_thruster",
        title = "DIVE THRUSTER",
        description = "Faster Dive recharge + stronger bounce boost",
        maxLevel = 3,
        levelCosts = listOf(45, 95, 170)
    ),
    CHRONO_COIL(
        id = "chrono_coil",
        title = "CHRONO COIL",
        description = "Extends power-ups +1.5s per level",
        maxLevel = 3,
        levelCosts = listOf(50, 105, 190)
    ),
    STARTER_AEGIS(
        id = "starter_aegis",
        title = "AEGIS CORE",
        description = "Start every run with an active Shield",
        maxLevel = 1,
        levelCosts = listOf(140)
    );

    fun costForNextLevel(currentLevel: Int): Int? =
        if (currentLevel in 0 until maxLevel) levelCosts[currentLevel] else null
}

enum class BountyMetric {
    COINS,
    SMASHES,
    DIVE_BOUNCES,
    RINGS,
    BEST_COMBO,
    SCORE,
    BOSSES,
    DASHES
}

data class BountyDefinition(
    val id: String,
    val title: String,
    val target: Int,
    val rewardCoins: Int,
    val metric: BountyMetric
)

data class ActiveBountyState(
    val slotIndex: Int,
    val definition: BountyDefinition,
    val progress: Int
) {
    val ratio: Float get() = (progress.toFloat() / definition.target.coerceAtLeast(1)).coerceIn(0f, 1f)
}

data class RunRewardSummary(
    val isNewBest: Boolean,
    val bountyCoinsEarned: Int,
    val completedBounties: List<String>,
    val dailyMedalEarned: DailyMedal = DailyMedal.NONE,
    val dailyMedalCoins: Int = 0
)

object BountyCatalog {
    val pool: List<BountyDefinition> = listOf(
        BountyDefinition("coin_sprint", "COLLECT 18 COINS", 18, 30, BountyMetric.COINS),
        BountyDefinition("wall_breaker", "SMASH 3 BARRIERS", 3, 35, BountyMetric.SMASHES),
        BountyDefinition("pad_bouncer", "BOUNCE 3 DIVE PADS", 3, 40, BountyMetric.DIVE_BOUNCES),
        BountyDefinition("ring_pilot", "FLY 5 COMBO RINGS", 5, 40, BountyMetric.RINGS),
        BountyDefinition("combo_ace", "REACH x4 COMBO", 4, 40, BountyMetric.BEST_COMBO),
        BountyDefinition("sky_ace", "SCORE 15 IN ONE RUN", 15, 45, BountyMetric.SCORE),
        BountyDefinition("dash_pilot", "TRIGGER 6 DASHES", 6, 30, BountyMetric.DASHES),
        BountyDefinition("boss_hunter", "DEFEAT 1 BOSS", 1, 65, BountyMetric.BOSSES),
        BountyDefinition("treasury_haul", "COLLECT 40 COINS", 40, 55, BountyMetric.COINS)
    )

    fun parseIntList(csv: String, defaults: List<Int>): MutableList<Int> {
        val parts = csv.split(",").mapNotNull { it.trim().toIntOrNull() }
        return MutableList(defaults.size) { index ->
            parts.getOrElse(index) { defaults[index] }
        }
    }

    fun activeBounties(stageCsv: String, progressCsv: String): List<ActiveBountyState> {
        val stages = parseIntList(stageCsv, listOf(0, 1, 2))
        val progress = parseIntList(progressCsv, listOf(0, 0, 0))
        return List(3) { slot ->
            val def = pool[stages[slot].mod(pool.size)]
            ActiveBountyState(
                slotIndex = slot,
                definition = def,
                progress = progress[slot].coerceIn(0, def.target)
            )
        }
    }
}
