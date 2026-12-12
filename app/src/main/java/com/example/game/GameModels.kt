package com.example.game

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import com.example.data.BiomeType
import com.example.data.DailyMedal

enum class GamePhase {
    MENU,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class PowerUpType {
    SHIELD,
    MAGNET,
    SLOW_MO,
    DOUBLE_COINS
}

data class BirdState(
    val x: Float = 100f,
    val y: Float = 330f,
    val velocityY: Float = 0f,
    val tiltDeg: Float = 0f,
    val wingPhase: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val radius: Float = 16.5f,
    val dashCharge: Float = 1f,
    val dashTimer: Float = 0f,
    val diveCharge: Float = 1f,
    val diveTimer: Float = 0f,
    val invulnTimer: Float = 0f,
    val shieldActive: Boolean = false,
    val magnetTimer: Float = 0f,
    val slowMoTimer: Float = 0f,
    val doubleCoinsTimer: Float = 0f,
    val feverMeter: Float = 0f,
    val feverTimer: Float = 0f
) {
    val isDashing: Boolean get() = dashTimer > 0f
    val isDiving: Boolean get() = diveTimer > 0f
    val isFever: Boolean get() = feverTimer > 0f
    val isSlowMo: Boolean get() = slowMoTimer > 0f
    val isMagnet: Boolean get() = magnetTimer > 0f
    val isDoubleCoins: Boolean get() = doubleCoinsTimer > 0f
}

data class PipeObstacle(
    val id: Int,
    var x: Float,
    var baseGapCenterY: Float,
    var gapCenterY: Float,
    val gapHeight: Float,
    val width: Float = 68f,
    val biome: BiomeType = BiomeType.SUNLIT_CITADEL,
    var passed: Boolean = false,
    val oscillationAmp: Float = 0f,
    val oscillationSpeed: Float = 0f,
    val oscillationPhase: Float = 0f,
    val hasBreakableWall: Boolean = false,
    var wallBroken: Boolean = false,
    val hasLaserGate: Boolean = false,
    var laserTimer: Float = 0f,
    val laserCycle: Float = 2.65f
) {
    fun isLaserActive(): Boolean {
        if (!hasLaserGate) return false
        val t = laserTimer % laserCycle
        return t >= 1.55f && t <= 2.20f
    }

    fun isLaserWarning(): Boolean {
        if (!hasLaserGate) return false
        val t = laserTimer % laserCycle
        return t >= 0.75f && t < 1.55f
    }
}

data class BouncePad(
    var x: Float,
    val width: Float = 82f,
    var compression: Float = 0f,
    var triggered: Boolean = false,
    val hasCrate: Boolean = false,
    var crateBroken: Boolean = false
)

data class ComboRing(
    var x: Float,
    var y: Float,
    val radius: Float = 26f,
    var phase: Float = 0f,
    var cleared: Boolean = false
)

data class WindColumn(
    var x: Float,
    val width: Float = 56f,
    var animPhase: Float = 0f
)

data class WeatherParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var alpha: Float
)

data class CoinItem(
    var x: Float,
    var y: Float,
    val radius: Float = 11f,
    var collected: Boolean = false,
    var bobPhase: Float = 0f
)

data class PowerUpOrb(
    var x: Float,
    var y: Float,
    val type: PowerUpType,
    val radius: Float = 15f,
    var collected: Boolean = false,
    var bobPhase: Float = 0f
)

data class BossCore(
    val id: Int,
    var x: Float,
    var y: Float,
    val radius: Float = 21f,
    var destroyed: Boolean = false,
    var bobPhase: Float = 0f
)

data class BossLaser(
    var y: Float,
    var targetY: Float = y,
    var timer: Float = 0f,
    val telegraphDuration: Float = 1.05f,
    val activeDuration: Float = 0.50f,
    val thickness: Float = 18f
) {
    val isWarning: Boolean get() = timer < telegraphDuration
    val isTracking: Boolean get() = timer < telegraphDuration * 0.65f
    val isActive: Boolean get() = timer >= telegraphDuration && timer < telegraphDuration + activeDuration
    val isDone: Boolean get() = timer >= telegraphDuration + activeDuration
}

data class BossWaveState(
    var active: Boolean = false,
    var warningTimer: Float = 0f,
    var name: String = "SKY GALLEON HAWK",
    var biome: BiomeType = BiomeType.SUNLIT_CITADEL,
    var x: Float = 600f,
    var y: Float = 260f,
    var hp: Int = 3,
    var maxHp: Int = 3,
    var phaseTimer: Float = 0f,
    var attackTimer: Float = 0f,
    var hitFlashTimer: Float = 0f,
    val cores: MutableList<BossCore> = mutableListOf(),
    val lasers: MutableList<BossLaser> = mutableListOf()
)

data class PixelParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val size: Float,
    val color: Color,
    var life: Float,
    val maxLife: Float
)

data class AfterimageGhost(
    var x: Float,
    var y: Float,
    val tiltDeg: Float,
    val color: Color,
    var life: Float,
    val maxLife: Float
)

data class FloatingPopup(
    var x: Float,
    var y: Float,
    var vy: Float,
    val text: String,
    val color: Color,
    var life: Float,
    val maxLife: Float,
    var cachedLayout: TextLayoutResult? = null
)

data class RunCompletedPayload(
    val score: Int,
    val maxCombo: Int,
    val smashes: Int,
    val diveBounces: Int,
    val ringsCleared: Int,
    val bosses: Int,
    val coins: Int,
    val dashes: Int,
    val biomeReached: BiomeType,
    val isDailyRun: Boolean,
    val dailyDateKey: Int
)

data class GameHudSnapshot(
    val phase: GamePhase = GamePhase.MENU,
    val score: Int = 0,
    val combo: Int = 1,
    val maxCombo: Int = 1,
    val coinsThisRun: Int = 0,
    val smashesThisRun: Int = 0,
    val diveBouncesThisRun: Int = 0,
    val ringsClearedThisRun: Int = 0,
    val bossesThisRun: Int = 0,
    val dashReady: Boolean = true,
    val isDashing: Boolean = false,
    val diveReady: Boolean = true,
    val isDiving: Boolean = false,
    val isFever: Boolean = false,
    val shieldActive: Boolean = false,
    val magnetRemainingSecInt: Int = 0,
    val slowMoRemainingSecInt: Int = 0,
    val doubleCoinsRemainingSecInt: Int = 0,
    val currentBiome: BiomeType = BiomeType.SUNLIT_CITADEL,
    val biomeBannerTimer: Float = 0f,
    val isDailyRun: Boolean = false,
    val dailyDateKey: Int = 0,
    val bossActive: Boolean = false,
    val bossWarningActive: Boolean = false,
    val bossName: String = "",
    val bossHp: Int = 0,
    val bossMaxHp: Int = 3,
    val isNewBest: Boolean = false,
    val bountyBonusCoins: Int = 0,
    val completedBountiesCount: Int = 0,
    val dailyMedalEarned: DailyMedal = DailyMedal.NONE,
    val dailyMedalCoins: Int = 0
)
