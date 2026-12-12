package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.audio.ChiptuneAudioEngine
import com.example.audio.MusicMood
import com.example.data.BiomeType
import com.example.data.BirdSkin
import com.example.data.DailyMedal
import com.example.data.DailySeedClock
import com.example.data.DifficultyMode
import com.example.data.SkinCatalog
import com.example.ui.theme.AmberFlame
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassHighlight
import com.example.ui.theme.CeruleanHighlight
import com.example.ui.theme.CeruleanSky
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldJade
import com.example.ui.theme.FrostMint
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.TerracottaRed
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class GameEngine(
    private val audio: ChiptuneAudioEngine
) {
    companion object {
        const val WORLD_HEIGHT = 760f
        const val GROUND_Y = 696f
        private const val BASE_GRAVITY = 1230f
        private const val BASE_FLAP_VELOCITY = -416f
        private const val MAX_FALL_SPEED = 545f
        private const val DIVE_VELOCITY = 690f
        private const val DASH_DURATION = 0.27f
        private const val DIVE_DURATION = 0.56f
        private const val FEVER_DURATION = 7.5f
        private const val MAX_PARTICLES_HIGH = 90
        private const val MAX_PARTICLES_ECO = 34

        private val FEVER_PALETTE = listOf(BrassHighlight, EmeraldHighlight, CeruleanHighlight, TerracottaRed)
        private val SMASH_PALETTE = listOf(BrassGold, AmberFlame, ParchmentIvory)
        private val DIVE_PALETTE = listOf(CeruleanHighlight, FrostMint, ParchmentIvory)
        private val BOUNCE_PALETTE = listOf(BrassHighlight, EmeraldJade, ParchmentIvory)
        private val COIN_PALETTE = listOf(BrassHighlight, BrassGold, ParchmentIvory)
        private val SHIELD_PALETTE = listOf(EmeraldJade, ParchmentIvory)
        private val MAGNET_PALETTE = listOf(BrassGold, CeruleanSky)
        private val SLOW_PALETTE = listOf(FrostMint, CeruleanHighlight)
        private val DOUBLE_COIN_PALETTE = listOf(BrassHighlight, TerracottaRed, ParchmentIvory)
        private val BOSS_HIT_PALETTE = listOf(TerracottaRed, AmberFlame, BrassHighlight)
        private val GAME_OVER_PALETTE = listOf(TerracottaRed, AmberFlame, BrassGold, ParchmentIvory)
    }

    var worldWidth: Float = 420f
        private set

    var phase: GamePhase = GamePhase.MENU
        private set

    var currentSkin: BirdSkin = SkinCatalog.skins.first()
    var ecoMode: Boolean = false
    var difficultyMode: DifficultyMode = DifficultyMode.ARCADE
    var dashUpgradeLevel: Int = 0
    var diveUpgradeLevel: Int = 0
    var powerUpgradeLevel: Int = 0
    var starterShieldUnlocked: Boolean = false

    val biomeDirector = BiomeDirector()

    var bird = BirdState(x = 210f, y = GROUND_Y * 0.45f)
        private set

    val pipes = mutableListOf<PipeObstacle>()
    val bouncePads = mutableListOf<BouncePad>()
    val comboRings = mutableListOf<ComboRing>()
    val windColumns = mutableListOf<WindColumn>()
    val coins = mutableListOf<CoinItem>()
    val powerUps = mutableListOf<PowerUpOrb>()
    val particles = mutableListOf<PixelParticle>()
    val afterimages = mutableListOf<AfterimageGhost>()
    val popups = mutableListOf<FloatingPopup>()
    val boss = BossWaveState()

    var score: Int = 0
        private set
    var combo: Int = 1
        private set
    var maxCombo: Int = 1
        private set
    var coinsThisRun: Int = 0
        private set
    var smashesThisRun: Int = 0
        private set
    var diveBouncesThisRun: Int = 0
        private set
    var ringsClearedThisRun: Int = 0
        private set
    var bossesThisRun: Int = 0
        private set
    var dashesThisRun: Int = 0
        private set
    var isDailyRun: Boolean = false
        private set
    var dailyDateKey: Int = DailySeedClock.todayDateKey()
        private set
    var highestBiomeReached: BiomeType = BiomeType.SUNLIT_CITADEL
        private set

    var isNewBestThisRun: Boolean = false
    var bountyBonusCoinsThisRun: Int = 0
    var completedBountiesThisRun: List<String> = emptyList()
    var dailyMedalEarnedThisRun: DailyMedal = DailyMedal.NONE
    var dailyMedalCoinsThisRun: Int = 0

    var worldTime: Float = 0f
        private set
    var runElapsedSec: Float = 0f
        private set
    var groundScrollX: Float = 0f
        private set
    var skyScrollX: Float = 0f
        private set
    var shakeIntensity: Float = 0f
        private set
    var cameraKickX: Float = 0f
        private set
    var hitstopTimer: Float = 0f
        private set
    var screenFlashAlpha: Float = 0f
        private set
    var screenFlashColor: Color = BrassHighlight
        private set

    private var runRng: Random = Random.Default
    private var nextPipeId = 1
    private var nextCoreId = 1
    private var spawnDistanceAccum = 0f
    private var nextBossScoreThreshold = 15
    private var bossWaveCount = 0
    private var lastPipeHadBreakableWall = false
    private var ghostSpawnTimer = 0f
    private var feverTrailTimer = 0f
    private var menuSparkTimer = 0f
    private var onRunFinishedCallback: ((RunCompletedPayload) -> Unit)? = null

    fun setOnRunFinishedListener(listener: (RunCompletedPayload) -> Unit) {
        onRunFinishedCallback = listener
    }

    fun currentMusicMood(): MusicMood = when {
        phase == GamePhase.MENU -> MusicMood.TITLE
        boss.active || boss.warningTimer > 0f -> MusicMood.BOSS
        bird.isFever -> MusicMood.FEVER
        phase == GamePhase.PLAYING -> MusicMood.FLIGHT
        else -> MusicMood.TITLE
    }

    fun updateViewport(canvasWidth: Float, canvasHeight: Float) {
        if (canvasWidth > 0f && canvasHeight > 0f && canvasWidth.isFinite() && canvasHeight.isFinite()) {
            val rawWidth = WORLD_HEIGHT * (canvasWidth / canvasHeight)
            if (rawWidth.isFinite()) {
                worldWidth = rawWidth.coerceIn(360f, 1600f)
                if (phase == GamePhase.MENU) {
                    bird = bird.copy(x = worldWidth * 0.50f)
                }
            }
        }
    }

    private fun activeDifficulty(): DifficultyMode =
        if (isDailyRun) DifficultyMode.ARCADE else difficultyMode

    private fun currentFlapVelocity(): Float =
        BASE_FLAP_VELOCITY * (0.93f + 0.07f * activeDifficulty().gravityScale)

    private fun currentDashRechargeDuration(): Float =
        (2.10f * (1f - dashUpgradeLevel * 0.16f)).coerceAtLeast(0.98f)

    private fun currentDiveRechargeDuration(): Float =
        (2.25f * (1f - diveUpgradeLevel * 0.15f)).coerceAtLeast(1.10f)

    private fun currentPowerUpBonusSec(): Float =
        powerUpgradeLevel * 1.5f

    fun startNewRun(
        daily: Boolean = false,
        dateKey: Int = DailySeedClock.todayDateKey()
    ) {
        isDailyRun = daily
        dailyDateKey = dateKey
        runRng = if (daily) Random(dateKey * 31 + 1616) else Random(System.nanoTime())

        phase = GamePhase.PLAYING
        score = 0
        combo = 1
        maxCombo = 1
        coinsThisRun = 0
        smashesThisRun = 0
        diveBouncesThisRun = 0
        ringsClearedThisRun = 0
        bossesThisRun = 0
        dashesThisRun = 0
        runElapsedSec = 0f
        highestBiomeReached = BiomeType.SUNLIT_CITADEL

        isNewBestThisRun = false
        bountyBonusCoinsThisRun = 0
        completedBountiesThisRun = emptyList()
        dailyMedalEarnedThisRun = DailyMedal.NONE
        dailyMedalCoinsThisRun = 0

        nextBossScoreThreshold = if (activeDifficulty() == DifficultyMode.CHILL) 18 else 15
        bossWaveCount = 0
        lastPipeHadBreakableWall = false
        spawnDistanceAccum = 96f
        shakeIntensity = 0f
        cameraKickX = 0f
        hitstopTimer = 0f
        screenFlashAlpha = 0f

        biomeDirector.reset(BiomeType.SUNLIT_CITADEL)

        pipes.clear()
        bouncePads.clear()
        comboRings.clear()
        windColumns.clear()
        coins.clear()
        powerUps.clear()
        particles.clear()
        afterimages.clear()
        popups.clear()
        boss.active = false
        boss.warningTimer = 0f
        boss.cores.clear()
        boss.lasers.clear()

        val hasStartingShield = !daily && (starterShieldUnlocked || activeDifficulty().starterShieldFree)
        bird = BirdState(
            x = worldWidth * 0.36f,
            y = GROUND_Y * 0.44f,
            velocityY = currentFlapVelocity() * 0.58f,
            scaleX = 1.15f,
            scaleY = 0.86f,
            dashCharge = 1f,
            diveCharge = 1f,
            shieldActive = hasStartingShield
        )
        audio.playFlap()
        emitBurst(bird.x - 10f, bird.y + 6f, 8, currentSkin.trailColors)
        if (daily) {
            addPopup(worldWidth * 0.5f, GROUND_Y * 0.32f, "DAILY SEED #$dateKey", BrassHighlight)
        } else if (hasStartingShield) {
            addPopup(bird.x, bird.y - 36f, "SHIELD READY!", EmeraldJade)
        }
    }

    fun returnToMenu() {
        phase = GamePhase.MENU
        isDailyRun = false
        isNewBestThisRun = false
        bountyBonusCoinsThisRun = 0
        completedBountiesThisRun = emptyList()
        dailyMedalEarnedThisRun = DailyMedal.NONE
        dailyMedalCoinsThisRun = 0
        shakeIntensity = 0f
        cameraKickX = 0f
        hitstopTimer = 0f
        screenFlashAlpha = 0f
        biomeDirector.reset(BiomeType.SUNLIT_CITADEL)

        pipes.clear()
        bouncePads.clear()
        comboRings.clear()
        windColumns.clear()
        coins.clear()
        powerUps.clear()
        particles.clear()
        afterimages.clear()
        popups.clear()
        boss.active = false
        boss.warningTimer = 0f
        boss.cores.clear()
        boss.lasers.clear()
        bird = BirdState(x = worldWidth * 0.50f, y = GROUND_Y * 0.45f)
    }

    fun pause() {
        if (phase == GamePhase.PLAYING) {
            phase = GamePhase.PAUSED
        }
    }

    fun resume() {
        if (phase == GamePhase.PAUSED) {
            phase = GamePhase.PLAYING
        }
    }

    fun flap() {
        if (phase != GamePhase.PLAYING) return
        bird = bird.copy(
            velocityY = currentFlapVelocity(),
            diveTimer = 0f,
            tiltDeg = -26f,
            wingPhase = 0f,
            scaleX = 0.86f,
            scaleY = 1.18f
        )
        audio.playFlap()
        emitBurst(bird.x - 14f, bird.y + 8f, if (ecoMode) 3 else 5, currentSkin.trailColors, spreadSpeed = 120f)
    }

    fun triggerDash(): Boolean {
        if (phase != GamePhase.PLAYING) return false
        if (bird.dashCharge < 1f || bird.isDashing) return false

        dashesThisRun++
        bird = bird.copy(
            dashCharge = 0f,
            dashTimer = DASH_DURATION,
            diveTimer = 0f,
            invulnTimer = max(bird.invulnTimer, DASH_DURATION + 0.12f),
            velocityY = min(bird.velocityY, 0f) * 0.16f,
            scaleX = 1.32f,
            scaleY = 0.74f
        )
        cameraKickX = -10f
        shakeIntensity = max(shakeIntensity, if (ecoMode) 4f else 6f)
        screenFlashAlpha = if (ecoMode) 0.06f else 0.11f
        screenFlashColor = BrassHighlight
        audio.playDash()
        emitBurst(bird.x - 16f, bird.y, if (ecoMode) 6 else 14, currentSkin.trailColors, spreadSpeed = 240f)
        addPopup(bird.x, bird.y - 34f, "DASH!", BrassHighlight)
        return true
    }

    fun triggerDiveSlam(): Boolean {
        if (phase != GamePhase.PLAYING) return false
        if (bird.diveCharge < 1f || bird.isDiving) return false

        bird = bird.copy(
            diveCharge = 0f,
            diveTimer = DIVE_DURATION,
            dashTimer = 0f,
            velocityY = DIVE_VELOCITY,
            tiltDeg = 68f,
            scaleX = 0.72f,
            scaleY = 1.34f
        )
        shakeIntensity = max(shakeIntensity, if (ecoMode) 3f else 6f)
        audio.playDiveSlam()
        emitBurst(bird.x, bird.y - 12f, if (ecoMode) 5 else 11, DIVE_PALETTE, spreadSpeed = 200f)
        addPopup(bird.x, bird.y - 30f, "DIVE SLAM!", CeruleanHighlight)
        return true
    }

    fun step(rawDeltaSec: Float) {
        if (!rawDeltaSec.isFinite()) return
        val dt = rawDeltaSec.coerceIn(0.001f, 0.04f)
        worldTime += dt

        if (hitstopTimer > 0f) {
            hitstopTimer = max(0f, hitstopTimer - dt)
            if (shakeIntensity > 0f) {
                shakeIntensity = max(0f, shakeIntensity - dt * 16f)
            }
            return
        }

        if (shakeIntensity > 0f) {
            shakeIntensity = max(0f, shakeIntensity - dt * 28f)
        }
        if (abs(cameraKickX) > 0.1f) {
            cameraKickX += (0f - cameraKickX) * min(1f, dt * 12f)
        } else {
            cameraKickX = 0f
        }
        if (screenFlashAlpha > 0f) {
            screenFlashAlpha = max(0f, screenFlashAlpha - dt * 1.65f)
        }

        biomeDirector.step(dt, worldWidth, GROUND_Y, ecoMode)
        updateParticlesAndPopups(dt)

        when (phase) {
            GamePhase.MENU -> {
                val speed = 96f
                skyScrollX += speed * dt
                groundScrollX += speed * dt
                val bobY = GROUND_Y * 0.45f + sin(worldTime * 3.1f) * 14f
                bird = bird.copy(
                    x = worldWidth * 0.50f,
                    y = bobY,
                    tiltDeg = sin(worldTime * 3.1f) * 7f,
                    wingPhase = worldTime * 11f,
                    scaleX = 1f,
                    scaleY = 1f
                )
                if (!ecoMode) {
                    menuSparkTimer -= dt
                    if (menuSparkTimer <= 0f) {
                        menuSparkTimer = 0.18f
                        emitBurst(bird.x - 24f, bird.y + 4f, 1, currentSkin.trailColors, spreadSpeed = 70f)
                    }
                }
            }
            GamePhase.PAUSED, GamePhase.GAME_OVER -> Unit
            GamePhase.PLAYING -> stepActiveGameplay(dt)
        }
    }

    fun stepAmbientBackdrop(rawDeltaSec: Float) {
        if (!rawDeltaSec.isFinite()) return
        val dt = rawDeltaSec.coerceIn(0.001f, 0.04f)
        worldTime += dt
        skyScrollX += 65f * dt
        groundScrollX += 65f * dt
        biomeDirector.step(dt, worldWidth, GROUND_Y, ecoMode)
    }

    private fun triggerHitstop(durationSec: Float) {
        if (!ecoMode) {
            hitstopTimer = max(hitstopTimer, durationSec)
        }
    }

    private fun stepActiveGameplay(dt: Float) {
        runElapsedSec += dt
        val mode = activeDifficulty()
        val timeScale = if (bird.isSlowMo) 0.56f else 1f
        val dashBoost = if (bird.isDashing) 2.40f else 1f
        val feverBoost = if (bird.isFever) 1.20f else 1f
        val baseSpeed = (190f + min(96f, score * 1.72f)) *
            mode.speedMultiplier * timeScale * dashBoost * feverBoost

        skyScrollX += baseSpeed * 0.45f * dt
        groundScrollX += baseSpeed * dt

        val dashRecharge = currentDashRechargeDuration()
        val diveRecharge = currentDiveRechargeDuration()
        val nextDashCharge = if (bird.isDashing) 0f else min(1f, bird.dashCharge + dt / dashRecharge)
        val nextDiveCharge = if (bird.isDiving) 0f else min(1f, bird.diveCharge + dt / diveRecharge)
        val nextDashTimer = max(0f, bird.dashTimer - dt)
        val nextDiveTimer = max(0f, bird.diveTimer - dt)
        val nextInvuln = max(0f, bird.invulnTimer - dt)
        val nextMagnet = max(0f, bird.magnetTimer - dt)
        val nextSlowMo = max(0f, bird.slowMoTimer - dt)
        val nextDoubleCoins = max(0f, bird.doubleCoinsTimer - dt)
        val nextFeverTimer = max(0f, bird.feverTimer - dt)

        val targetBirdX = worldWidth * 0.24f
        val smoothBirdX = bird.x + (targetBirdX - bird.x) * min(1f, dt * 6f)

        val gravityScale = when {
            bird.isDashing -> 0.12f
            bird.isDiving -> 1.45f
            else -> 1f
        } * mode.gravityScale

        var newVy = if (bird.isDiving) {
            min(DIVE_VELOCITY, bird.velocityY + BASE_GRAVITY * gravityScale * dt)
        } else {
            min(MAX_FALL_SPEED, bird.velocityY + BASE_GRAVITY * gravityScale * dt)
        }

        // Updraft wind lift in Sunlit Citadel
        for (col in windColumns) {
            if (bird.x > col.x && bird.x < col.x + col.width && !bird.isDiving) {
                newVy -= 560f * dt
                newVy = max(newVy, -310f)
            }
        }

        var newY = bird.y + newVy * dt
        if (newY < bird.radius + 8f) {
            newY = bird.radius + 8f
            if (newVy < 0f) newVy = 0f
        }

        val targetTilt = when {
            bird.isDashing -> 0f
            bird.isDiving -> 66f
            else -> ((newVy / MAX_FALL_SPEED) * 68f).coerceIn(-28f, 64f)
        }
        val smoothTilt = bird.tiltDeg + (targetTilt - bird.tiltDeg) * min(1f, dt * 14f)
        val smoothScaleX = bird.scaleX + (1f - bird.scaleX) * min(1f, dt * 11f)
        val smoothScaleY = bird.scaleY + (1f - bird.scaleY) * min(1f, dt * 11f)

        bird = bird.copy(
            x = smoothBirdX,
            y = newY,
            velocityY = newVy,
            tiltDeg = smoothTilt,
            wingPhase = bird.wingPhase + dt * (if (bird.isDashing) 22f else 13f),
            scaleX = smoothScaleX,
            scaleY = smoothScaleY,
            dashCharge = nextDashCharge,
            dashTimer = nextDashTimer,
            diveCharge = nextDiveCharge,
            diveTimer = nextDiveTimer,
            invulnTimer = nextInvuln,
            magnetTimer = nextMagnet,
            slowMoTimer = nextSlowMo,
            doubleCoinsTimer = nextDoubleCoins,
            feverTimer = nextFeverTimer,
            feverMeter = if (nextFeverTimer > 0f) nextFeverTimer / FEVER_DURATION else bird.feverMeter
        )

        if (!ecoMode && (bird.isDashing || bird.isDiving || bird.isFever)) {
            ghostSpawnTimer -= dt
            if (ghostSpawnTimer <= 0f) {
                ghostSpawnTimer = 0.042f
                val trailPalette = when {
                    bird.isFever -> FEVER_PALETTE
                    bird.isDiving -> DIVE_PALETTE
                    else -> currentSkin.trailColors
                }
                val ghostColor = trailPalette[Random.nextInt(trailPalette.size)]
                if (afterimages.size >= 16) afterimages.removeAt(0)
                afterimages.add(
                    AfterimageGhost(
                        x = bird.x,
                        y = bird.y,
                        tiltDeg = bird.tiltDeg,
                        color = ghostColor,
                        life = 0.20f,
                        maxLife = 0.20f
                    )
                )
            }
            if (bird.isFever) {
                feverTrailTimer -= dt
                if (feverTrailTimer <= 0f) {
                    feverTrailTimer = 0.065f
                    emitBurst(bird.x - 14f, bird.y, 2, FEVER_PALETTE, spreadSpeed = 90f)
                }
            }
        }

        // Step bounce pads BEFORE ground collision so Dive-Slam bounces cleanly!
        stepBouncePads(dt, baseSpeed)
        if (phase != GamePhase.PLAYING) return

        if (bird.y + bird.radius >= GROUND_Y) {
            if (bird.shieldActive || bird.isFever || bird.invulnTimer > 0f) {
                if (bird.shieldActive && !bird.isFever && bird.invulnTimer <= 0f) {
                    consumeShield()
                }
                bird = bird.copy(
                    y = GROUND_Y - bird.radius - 2f,
                    velocityY = currentFlapVelocity() * 0.88f,
                    diveTimer = 0f,
                    scaleX = 1.26f,
                    scaleY = 0.78f
                )
            } else {
                triggerGameOver()
                return
            }
        }

        if (!boss.active && boss.warningTimer <= 0f && score >= nextBossScoreThreshold) {
            startBossWarning()
        }

        if (boss.warningTimer > 0f) {
            boss.warningTimer = max(0f, boss.warningTimer - dt)
            if (boss.warningTimer <= 0f) {
                activateBossWave()
            }
        }

        if (boss.active) {
            stepBossWave(dt, timeScale)
            if (phase != GamePhase.PLAYING) return
        } else if (boss.warningTimer <= 0f) {
            spawnDistanceAccum += baseSpeed * dt
            val spacing = currentPipeSpacing()
            if (spawnDistanceAccum >= spacing) {
                spawnDistanceAccum = 0f
                spawnNextPipeWave()
            }
        }

        stepWindColumns(dt, baseSpeed)
        stepPipes(dt, baseSpeed, timeScale)
        if (phase != GamePhase.PLAYING) return
        stepComboRings(dt, baseSpeed)
        stepCoins(dt, baseSpeed)
        stepPowerUps(dt, baseSpeed)
    }

    private fun spawnNextPipeWave() {
        val mode = activeDifficulty()
        val biome = biomeDirector.currentBiome
        val rawGap = 210f + mode.gapBonus - min(34f, score * 0.52f)
        val minGapFloor = 166f + max(0f, mode.gapBonus * 0.6f)
        val gapHeight = max(minGapFloor, rawGap)

        val minCenter = 122f + gapHeight * 0.5f
        val maxCenter = GROUND_Y - 122f - gapHeight * 0.5f
        val gapCenter = runRng.nextFloat() * (maxCenter - minCenter) + minCenter

        val wallMinScore = if (mode == DifficultyMode.CHILL) 5 else 3
        val oscMinScore = if (mode == DifficultyMode.CHILL) 8 else 6
        val laserMinScore = if (mode == DifficultyMode.CHILL) 11 else 8

        val wallBias = if (biome == BiomeType.AMBER_CANYON) 0.36f else 0.25f
        val allowBreakableWall = !lastPipeHadBreakableWall && score >= wallMinScore && runRng.nextFloat() < wallBias
        lastPipeHadBreakableWall = allowBreakableWall

        val oscBias = if (biome == BiomeType.AURORA_SUMMIT) 0.42f else 0.32f
        val allowOscillation = score >= oscMinScore && runRng.nextFloat() < oscBias

        val laserBias = if (biome == BiomeType.STORM_FOUNDRY) 0.38f else 0.20f
        val allowLaserGate = !allowBreakableWall &&
            (!allowOscillation || score >= 16) &&
            score >= laserMinScore &&
            runRng.nextFloat() < laserBias

        val pipe = PipeObstacle(
            id = nextPipeId++,
            x = worldWidth + 58f,
            baseGapCenterY = gapCenter,
            gapCenterY = gapCenter,
            gapHeight = if (allowBreakableWall) max(gapHeight, 208f) else gapHeight,
            biome = biome,
            oscillationAmp = if (allowOscillation) runRng.nextFloat() * 20f + 18f else 0f,
            oscillationSpeed = if (allowOscillation) runRng.nextFloat() * 0.9f + 1.4f else 0f,
            oscillationPhase = runRng.nextFloat() * (PI.toFloat() * 2f),
            hasBreakableWall = allowBreakableWall,
            hasLaserGate = allowLaserGate,
            laserTimer = runRng.nextFloat() * 1.2f
        )
        pipes.add(pipe)

        val currentSpacing = currentPipeSpacing()
        val midX = pipe.x + pipe.width + (currentSpacing - pipe.width) * 0.5f

        // Spawn Sunlit Citadel Updraft Wind Column occasionally between pipes
        if (biome == BiomeType.SUNLIT_CITADEL && runRng.nextFloat() < 0.26f) {
            windColumns.add(WindColumn(x = midX - 24f, animPhase = runRng.nextFloat() * 6f))
        }

        // Spawn brass Bounce Pad along the floor between pipes for Dive-Slam opportunities
        if (runRng.nextFloat() < 0.38f) {
            val hasCrate = score >= 3 && runRng.nextFloat() < 0.52f
            bouncePads.add(BouncePad(x = midX - 30f, hasCrate = hasCrate))
            // Rewarding low coins above the bounce pad
            coins.add(CoinItem(x = midX + 6f, y = GROUND_Y - 76f, bobPhase = 0.5f))
            coins.add(CoinItem(x = midX + 6f, y = GROUND_Y - 114f, bobPhase = 1.2f))
        }

        // Spawn Aerial Combo Ring along an exciting risk-reward lane
        if (runRng.nextFloat() < 0.36f) {
            val ringY = (gapCenter + (if (runRng.nextBoolean()) -62f else 62f))
                .coerceIn(130f, GROUND_Y - 140f)
            comboRings.add(ComboRing(x = midX + 10f, y = ringY, phase = runRng.nextFloat() * 6f))
        }

        if (runRng.nextFloat() < 0.78f) {
            coins.add(
                CoinItem(
                    x = pipe.x + pipe.width * 0.5f,
                    y = gapCenter + (if (allowBreakableWall) 0f else (runRng.nextFloat() - 0.5f) * 34f),
                    bobPhase = runRng.nextFloat() * 6f
                )
            )
        }

        if (runRng.nextFloat() < 0.24f) {
            val arcBaseY = runRng.nextFloat() * (GROUND_Y - 270f) + 135f
            for (c in 0..2) {
                coins.add(
                    CoinItem(
                        x = pipe.x + pipe.width + 64f + c * 28f,
                        y = arcBaseY - sin(c * 1.1f) * 20f,
                        bobPhase = c * 0.9f
                    )
                )
            }
        }

        val powerUpChance = if (mode == DifficultyMode.CHILL) 0.28f else 0.22f
        if (score >= 1 && runRng.nextFloat() < powerUpChance) {
            val type = PowerUpType.entries[runRng.nextInt(PowerUpType.entries.size)]
            powerUps.add(
                PowerUpOrb(
                    x = midX + 18f,
                    y = runRng.nextFloat() * (GROUND_Y - 260f) + 130f,
                    type = type,
                    bobPhase = runRng.nextFloat() * 6f
                )
            )
        }
    }

    private fun stepBouncePads(dt: Float, baseSpeed: Float) {
        val bounceLift = -530f - diveUpgradeLevel * 28f
        for (i in bouncePads.size - 1 downTo 0) {
            val pad = bouncePads[i]
            pad.x -= baseSpeed * dt
            if (pad.compression > 0f) {
                pad.compression = max(0f, pad.compression - dt * 4.5f)
            }

            val padLeft = pad.x - 6f
            val padRight = pad.x + pad.width + 6f
            val padTop = GROUND_Y - 22f

            // Check low destructible crate above pad
            if (pad.hasCrate && !pad.crateBroken) {
                val crateLeft = pad.x + 14f
                val crateRight = pad.x + pad.width - 14f
                val crateTop = GROUND_Y - 58f
                val crateBottom = GROUND_Y - 18f
                if (bird.x + bird.radius > crateLeft && bird.x - bird.radius < crateRight &&
                    bird.y + bird.radius > crateTop && bird.y - bird.radius < crateBottom
                ) {
                    pad.crateBroken = true
                    if (bird.isDiving || bird.isDashing || bird.isFever) {
                        smashesThisRun++
                        awardCoins(3)
                        addScore(2)
                        triggerHitstop(0.040f)
                        audio.playSmash()
                        emitBurst((crateLeft + crateRight) * 0.5f, crateTop + 16f, if (ecoMode) 6 else 14, SMASH_PALETTE, 250f)
                        addPopup(pad.x + pad.width * 0.5f, crateTop - 16f, "CRATE CRUSH +2!", AmberFlame)
                    } else {
                        // Gentle wooden splinter bump when falling without Dive-Slam
                        audio.playSmash()
                        emitBurst((crateLeft + crateRight) * 0.5f, crateTop + 16f, if (ecoMode) 4 else 8, SMASH_PALETTE, 160f)
                    }
                }
            }

            // Bounce Pad launch when bird touches pad top while falling or diving
            if (!pad.triggered &&
                bird.x + bird.radius * 0.7f > padLeft &&
                bird.x - bird.radius * 0.7f < padRight &&
                bird.y + bird.radius >= padTop - 4f &&
                bird.velocityY > 0f
            ) {
                val wasDiving = bird.isDiving
                pad.triggered = true
                pad.compression = 1f
                diveBouncesThisRun++
                combo = min(8, combo + 1)
                maxCombo = max(maxCombo, combo)

                val bonusPts = if (wasDiving) 3 else 1
                val bonusCoins = if (wasDiving) 3 else 1
                addScore(bonusPts)
                awardCoins(bonusCoins)
                addFeverCharge(if (wasDiving) 0.22f else 0.12f)

                bird = bird.copy(
                    y = padTop - bird.radius - 2f,
                    velocityY = if (wasDiving) bounceLift else currentFlapVelocity() * 1.12f,
                    diveTimer = 0f,
                    dashCharge = 1f,
                    diveCharge = if (wasDiving) 0.65f else bird.diveCharge,
                    invulnTimer = max(bird.invulnTimer, 0.35f),
                    tiltDeg = -32f,
                    scaleX = 1.35f,
                    scaleY = 0.68f
                )
                triggerHitstop(if (wasDiving) 0.048f else 0.025f)
                shakeIntensity = max(shakeIntensity, if (ecoMode) 5f else 11f)
                screenFlashAlpha = if (ecoMode) 0.10f else 0.18f
                screenFlashColor = EmeraldHighlight
                audio.playBouncePad()
                emitBurst(pad.x + pad.width * 0.5f, padTop, if (ecoMode) 7 else 16, BOUNCE_PALETTE, 270f)
                addPopup(
                    pad.x + pad.width * 0.5f,
                    padTop - 32f,
                    if (wasDiving) "SLAM BOUNCE +$bonusPts!" else "SPRING +1!",
                    EmeraldHighlight
                )
            }

            if (pad.x + pad.width < -50f) {
                bouncePads.removeAt(i)
            }
        }
    }

    private fun stepComboRings(dt: Float, baseSpeed: Float) {
        for (i in comboRings.size - 1 downTo 0) {
            val ring = comboRings[i]
            ring.x -= baseSpeed * dt
            ring.phase += dt * 4.2f
            if (!ring.cleared && hypot(bird.x - ring.x, bird.y - ring.y) < bird.radius + ring.radius * 0.92f) {
                ring.cleared = true
                ringsClearedThisRun++
                combo = min(8, combo + 1)
                maxCombo = max(maxCombo, combo)
                val pts = if (bird.isFever) 4 else 2
                addScore(pts)
                awardCoins(2)
                addFeverCharge(0.18f)
                bird = bird.copy(
                    dashCharge = min(1f, bird.dashCharge + 0.45f),
                    diveCharge = min(1f, bird.diveCharge + 0.45f)
                )
                audio.playRing(combo)
                emitBurst(ring.x, ring.y, if (ecoMode) 6 else 12, COIN_PALETTE, 220f)
                addPopup(ring.x, ring.y - 24f, "RING x$combo +$pts!", BrassHighlight)
            }
            if (ring.x < -60f) {
                comboRings.removeAt(i)
            }
        }
    }

    private fun stepWindColumns(dt: Float, baseSpeed: Float) {
        for (i in windColumns.size - 1 downTo 0) {
            val col = windColumns[i]
            col.x -= baseSpeed * dt
            col.animPhase += dt * 6.5f
            if (col.x + col.width < -40f) {
                windColumns.removeAt(i)
            }
        }
    }

    private fun stepPipes(dt: Float, baseSpeed: Float, timeScale: Float) {
        for (i in pipes.size - 1 downTo 0) {
            val pipe = pipes[i]
            pipe.x -= baseSpeed * dt
            if (pipe.oscillationAmp > 0f) {
                pipe.gapCenterY = (
                    pipe.baseGapCenterY +
                        sin(worldTime * pipe.oscillationSpeed + pipe.oscillationPhase) * pipe.oscillationAmp
                    ).coerceIn(112f + pipe.gapHeight * 0.5f, GROUND_Y - 102f - pipe.gapHeight * 0.5f)
            }
            if (pipe.hasLaserGate) {
                pipe.laserTimer += dt * timeScale
            }

            val gapTop = pipe.gapCenterY - pipe.gapHeight * 0.5f
            val gapBottom = pipe.gapCenterY + pipe.gapHeight * 0.5f

            if (!pipe.passed && pipe.x + pipe.width * 0.5f < bird.x) {
                pipe.passed = true
                val distFromCenter = abs(bird.y - pipe.gapCenterY)
                val topClearance = (bird.y - bird.radius * 0.75f) - gapTop
                val bottomClearance = gapBottom - (bird.y + bird.radius * 0.75f)
                val minClearance = min(topClearance, bottomClearance)
                val isPerfect = distFromCenter < 28f
                val isCloseCall = !isPerfect && minClearance in 0f..11f

                when {
                    isPerfect -> {
                        combo = min(8, combo + 1)
                        maxCombo = max(maxCombo, combo)
                        addFeverCharge(0.18f)
                        addScore(if (bird.isFever) 2 * combo else 1 + (combo / 3))
                        addPopup(bird.x, bird.y - 40f, "PERFECT x$combo!", BrassHighlight)
                        audio.playPerfect()
                    }
                    isCloseCall -> {
                        addFeverCharge(0.12f)
                        addScore(if (bird.isFever) 3 else 2)
                        addPopup(bird.x, bird.y - 40f, "CLOSE CALL +1!", CeruleanHighlight)
                        audio.playPerfect()
                    }
                    else -> {
                        addFeverCharge(0.10f)
                        addScore(if (bird.isFever) 2 else 1)
                        audio.playScore(combo)
                    }
                }
                bird = bird.copy(
                    dashCharge = min(1f, bird.dashCharge + 0.34f),
                    diveCharge = min(1f, bird.diveCharge + 0.25f)
                )
            }

            val birdLeft = bird.x - bird.radius * 0.74f
            val birdRight = bird.x + bird.radius * 0.74f
            val birdTop = bird.y - bird.radius * 0.74f
            val birdBottom = bird.y + bird.radius * 0.74f

            if (birdRight > pipe.x && birdLeft < pipe.x + pipe.width) {
                if (birdTop < gapTop || birdBottom > gapBottom) {
                    if (handleObstacleHit()) return
                }

                if (pipe.hasBreakableWall && !pipe.wallBroken) {
                    val wallTop = pipe.gapCenterY - pipe.gapHeight * 0.27f
                    val wallBottom = pipe.gapCenterY + pipe.gapHeight * 0.27f
                    val wallLeft = pipe.x + pipe.width * 0.25f
                    val wallRight = pipe.x + pipe.width * 0.75f
                    if (birdRight > wallLeft && birdLeft < wallRight && birdBottom > wallTop && birdTop < wallBottom) {
                        if (bird.isDashing || bird.isFever || bird.shieldActive) {
                            if (!bird.isDashing && !bird.isFever && bird.shieldActive) {
                                consumeShield()
                            }
                            pipe.wallBroken = true
                            smashesThisRun++
                            combo = min(8, combo + 1)
                            maxCombo = max(maxCombo, combo)
                            awardCoins(3)
                            addScore(2 * combo)
                            addFeverCharge(0.24f)
                            triggerHitstop(0.044f)
                            cameraKickX = -12f
                            shakeIntensity = max(shakeIntensity, if (ecoMode) 6f else 12f)
                            screenFlashAlpha = if (ecoMode) 0.12f else 0.20f
                            screenFlashColor = BrassHighlight
                            audio.playSmash()
                            emitBurst(
                                (wallLeft + wallRight) * 0.5f,
                                pipe.gapCenterY,
                                if (ecoMode) 8 else 18,
                                SMASH_PALETTE,
                                spreadSpeed = 300f
                            )
                            addPopup(pipe.x + 20f, pipe.gapCenterY - 24f, "SMASH +${2 * combo}!", EmeraldHighlight)
                        } else {
                            if (handleObstacleHit()) return
                        }
                    }
                }

                if (pipe.isLaserActive()) {
                    val beamX = pipe.x + pipe.width * 0.5f
                    if (abs(bird.x - beamX) < bird.radius + 6f) {
                        if (handleObstacleHit()) return
                    }
                }
            }

            if (pipe.x + pipe.width < -64f) {
                pipes.removeAt(i)
            }
        }
    }

    private fun awardCoins(baseAmount: Int): Int {
        var mult = activeDifficulty().coinMultiplier
        if (bird.isFever) mult *= 2f
        if (bird.isDoubleCoins) mult *= 2f
        val gained = max(1, (baseAmount * mult).roundToInt())
        coinsThisRun += gained
        return gained
    }

    private fun stepCoins(dt: Float, baseSpeed: Float) {
        for (i in coins.size - 1 downTo 0) {
            val coin = coins[i]
            coin.bobPhase += dt * 5f
            if (bird.isMagnet) {
                val dx = bird.x - coin.x
                val dy = bird.y - coin.y
                val dist = hypot(dx, dy)
                if (dist < 260f && dist > 1f) {
                    val pull = 480f * dt
                    coin.x += (dx / dist) * pull
                    coin.y += (dy / dist) * pull
                } else {
                    coin.x -= baseSpeed * dt
                }
            } else {
                coin.x -= baseSpeed * dt
            }

            val dist = hypot(bird.x - coin.x, bird.y - coin.y)
            if (!coin.collected && dist < bird.radius + coin.radius + 8f) {
                coin.collected = true
                val gain = awardCoins(1)
                bird = bird.copy(dashCharge = min(1f, bird.dashCharge + 0.15f))
                addFeverCharge(0.06f)
                audio.playCoin()
                emitBurst(coin.x, coin.y, if (ecoMode) 4 else 8, COIN_PALETTE, spreadSpeed = 160f)
                addPopup(coin.x, coin.y - 14f, "+$gain", BrassHighlight)
                coins.removeAt(i)
            } else if (coin.x < -50f) {
                coins.removeAt(i)
            }
        }
    }

    private fun stepPowerUps(dt: Float, baseSpeed: Float) {
        val bonusSec = currentPowerUpBonusSec()
        for (i in powerUps.size - 1 downTo 0) {
            val orb = powerUps[i]
            orb.bobPhase += dt * 4f
            orb.x -= baseSpeed * dt
            val actualY = orb.y + sin(orb.bobPhase) * 10f

            val dist = hypot(bird.x - orb.x, bird.y - actualY)
            if (!orb.collected && dist < bird.radius + orb.radius + 8f) {
                orb.collected = true
                audio.playPowerUp()
                when (orb.type) {
                    PowerUpType.SHIELD -> {
                        bird = bird.copy(shieldActive = true)
                        addPopup(orb.x, actualY - 22f, "AEGIS SHIELD!", EmeraldHighlight)
                        emitBurst(orb.x, actualY, if (ecoMode) 6 else 14, SHIELD_PALETTE, spreadSpeed = 200f)
                    }
                    PowerUpType.MAGNET -> {
                        bird = bird.copy(magnetTimer = 9f + bonusSec)
                        addPopup(orb.x, actualY - 22f, "COIN MAGNET!", BrassHighlight)
                        emitBurst(orb.x, actualY, if (ecoMode) 6 else 14, MAGNET_PALETTE, spreadSpeed = 200f)
                    }
                    PowerUpType.SLOW_MO -> {
                        bird = bird.copy(slowMoTimer = 6.5f + bonusSec)
                        addPopup(orb.x, actualY - 22f, "CHRONO SLOW!", FrostMint)
                        emitBurst(orb.x, actualY, if (ecoMode) 6 else 14, SLOW_PALETTE, spreadSpeed = 200f)
                    }
                    PowerUpType.DOUBLE_COINS -> {
                        bird = bird.copy(doubleCoinsTimer = 8.0f + bonusSec)
                        addPopup(orb.x, actualY - 22f, "2X GOLD RUSH!", AmberFlame)
                        emitBurst(orb.x, actualY, if (ecoMode) 6 else 14, DOUBLE_COIN_PALETTE, spreadSpeed = 210f)
                    }
                }
                powerUps.removeAt(i)
            } else if (orb.x < -50f) {
                powerUps.removeAt(i)
            }
        }
    }

    private fun startBossWarning() {
        bossWaveCount++
        boss.warningTimer = 1.6f
        boss.biome = biomeDirector.currentBiome
        boss.name = boss.biome.bossName
        audio.playBossWarning()
        addPopup(worldWidth * 0.5f, WORLD_HEIGHT * 0.34f, "BOSS: ${boss.name}!", TerracottaRed)
    }

    private fun activateBossWave() {
        boss.active = true
        boss.maxHp = min(6, 2 + bossWaveCount)
        boss.hp = boss.maxHp
        boss.x = worldWidth + 92f
        boss.y = GROUND_Y * 0.44f
        boss.phaseTimer = 0f
        boss.attackTimer = 1.4f
        boss.hitFlashTimer = 0f
        boss.cores.clear()
        boss.lasers.clear()
        spawnBossCore()
        spawnBossCore()
    }

    private fun spawnBossCore() {
        val coreY = runRng.nextFloat() * (GROUND_Y - 250f) + 125f
        boss.cores.add(
            BossCore(
                id = nextCoreId++,
                x = boss.x - 45f,
                y = coreY,
                bobPhase = runRng.nextFloat() * 6f
            )
        )
    }

    private fun currentPipeSpacing(): Float {
        val chillExtra = if (activeDifficulty() == DifficultyMode.CHILL) 24f else 0f
        return max(236f, 282f + chillExtra - min(42f, score * 0.7f))
    }

    private fun stepBossWave(dt: Float, timeScale: Float) {
        boss.phaseTimer += dt * timeScale
        if (boss.hitFlashTimer > 0f) {
            boss.hitFlashTimer = max(0f, boss.hitFlashTimer - dt)
        }

        val targetX = worldWidth - 78f
        boss.x += (targetX - boss.x) * min(1f, dt * 3.2f)

        // Boss movement adapts cleanly to active/telegraphing lasers so the beam ALWAYS emits from the boss!
        val primaryLaser = boss.lasers.firstOrNull()
        val desiredBossY = when {
            primaryLaser != null && primaryLaser.isTracking -> {
                // Track player's height smoothly during the first 65% of telegraph
                primaryLaser.targetY = bird.y.coerceIn(100f, GROUND_Y - 92f)
                primaryLaser.targetY
            }
            primaryLaser != null -> {
                // Hold locked aim steadily during final telegraph warning & active beam firing
                primaryLaser.targetY
            }
            else -> {
                // Patrol smoothly when idle between beam volleys
                (GROUND_Y * 0.44f + sin(boss.phaseTimer * 1.9f) * 140f).coerceIn(100f, GROUND_Y - 92f)
            }
        }
        val followRate = when {
            primaryLaser != null && primaryLaser.isActive -> 12f
            primaryLaser != null && !primaryLaser.isTracking -> 9.5f
            else -> 5.8f
        }
        boss.y += (desiredBossY - boss.y) * min(1f, dt * followRate)

        boss.attackTimer -= dt * timeScale
        if (boss.attackTimer <= 0f && boss.lasers.isEmpty()) {
            val baseInterval = if (activeDifficulty() == DifficultyMode.CHILL) 2.55f else 2.20f
            boss.attackTimer = max(1.50f, baseInterval - bossWaveCount * 0.12f)
            val aimY = bird.y.coerceIn(100f, GROUND_Y - 92f)
            boss.lasers.add(BossLaser(y = boss.y, targetY = aimY))
        }

        if (boss.cores.isEmpty()) {
            spawnBossCore()
        } else if (boss.cores.size < 2 && boss.attackTimer <= 0.6f) {
            spawnBossCore()
        }

        for (i in boss.lasers.size - 1 downTo 0) {
            val laser = boss.lasers[i]
            laser.timer += dt * timeScale
            // Keep laser Y permanently anchored to the boss's visor/cannon!
            laser.y = boss.y
            if (laser.isActive) {
                if (bird.x < boss.x - 24f && abs(bird.y - laser.y) < bird.radius + laser.thickness * 0.42f) {
                    if (handleObstacleHit()) return
                }
            }
            if (laser.isDone) {
                boss.lasers.removeAt(i)
            }
        }

        for (i in boss.cores.size - 1 downTo 0) {
            val core = boss.cores[i]
            core.bobPhase += dt * 4.5f
            core.x -= 158f * timeScale * dt
            val actualY = core.y + sin(core.bobPhase) * 18f

            val dist = hypot(bird.x - core.x, bird.y - actualY)
            if (!core.destroyed && dist < bird.radius + core.radius + 11f) {
                core.destroyed = true
                boss.hp -= 1
                boss.hitFlashTimer = 0.26f
                smashesThisRun++
                awardCoins(4)
                addScore(2)
                bird = bird.copy(dashCharge = 1f, diveCharge = 1f)
                triggerHitstop(0.045f)
                cameraKickX = -10f
                shakeIntensity = max(shakeIntensity, if (ecoMode) 7f else 14f)
                screenFlashAlpha = if (ecoMode) 0.08f else 0.14f
                screenFlashColor = BrassHighlight
                audio.playBossHit()
                emitBurst(core.x, actualY, if (ecoMode) 8 else 16, SMASH_PALETTE, spreadSpeed = 260f)
                emitBurst(boss.x, boss.y, if (ecoMode) 6 else 14, BOSS_HIT_PALETTE, spreadSpeed = 220f)
                addPopup(core.x, actualY - 22f, "DIRECT HIT!", BrassHighlight)
                boss.cores.removeAt(i)

                if (boss.hp <= 0) {
                    defeatBoss()
                    return
                }
            } else if (core.x < -40f) {
                boss.cores.removeAt(i)
            }
        }
    }

    private fun defeatBoss() {
        boss.active = false
        boss.cores.clear()
        boss.lasers.clear()
        bossesThisRun++
        val bonusScore = 5 * combo
        addScore(bonusScore)
        awardCoins(20)
        combo = min(8, combo + 1)
        maxCombo = max(maxCombo, combo)
        addFeverCharge(0.5f)
        triggerHitstop(0.055f)
        shakeIntensity = if (ecoMode) 10f else 18f
        screenFlashAlpha = if (ecoMode) 0.16f else 0.28f
        screenFlashColor = BrassHighlight
        audio.playBossDefeated()
        emitBurst(boss.x, boss.y, if (ecoMode) 14 else 30, FEVER_PALETTE, spreadSpeed = 360f)
        addPopup(worldWidth * 0.5f, WORLD_HEIGHT * 0.30f, "BOSS VANQUISHED +$bonusScore!", BrassHighlight)
        nextBossScoreThreshold = score + if (activeDifficulty() == DifficultyMode.CHILL) 24 else 20
        spawnDistanceAccum = 140f
    }

    private fun addScore(points: Int) {
        score += points
        if (biomeDirector.evaluateScoreBiome(score)) {
            if (biomeDirector.currentBiome.ordinal > highestBiomeReached.ordinal) {
                highestBiomeReached = biomeDirector.currentBiome
            }
            audio.playBiomeShift()
            addPopup(
                worldWidth * 0.5f,
                WORLD_HEIGHT * 0.24f,
                biomeDirector.currentBiome.title,
                BrassHighlight
            )
        }
    }

    private fun addFeverCharge(amount: Float) {
        if (bird.isFever) return
        val next = bird.feverMeter + amount
        if (next >= 1f) {
            bird = bird.copy(
                feverMeter = 1f,
                feverTimer = FEVER_DURATION,
                invulnTimer = max(bird.invulnTimer, 0.5f)
            )
            screenFlashAlpha = if (ecoMode) 0.12f else 0.24f
            screenFlashColor = EmeraldHighlight
            shakeIntensity = max(shakeIntensity, if (ecoMode) 5f else 10f)
            audio.playFeverStart()
            addPopup(bird.x + 15f, bird.y - 46f, "FEVER OVERDRIVE!", EmeraldHighlight)
        } else {
            bird = bird.copy(feverMeter = next)
        }
    }

    private fun handleObstacleHit(): Boolean {
        if (phase != GamePhase.PLAYING) return true
        if (bird.isDashing || bird.isFever || bird.invulnTimer > 0f) {
            return false
        }
        if (bird.shieldActive) {
            consumeShield()
            return false
        }
        triggerGameOver()
        return true
    }

    private fun consumeShield() {
        bird = bird.copy(
            shieldActive = false,
            invulnTimer = 1.35f,
            velocityY = currentFlapVelocity() * 0.55f,
            diveTimer = 0f,
            scaleX = 1.25f,
            scaleY = 0.78f
        )
        combo = 1
        triggerHitstop(0.045f)
        shakeIntensity = if (ecoMode) 6f else 12f
        screenFlashAlpha = if (ecoMode) 0.12f else 0.22f
        screenFlashColor = EmeraldJade
        audio.playShieldBreak()
        emitBurst(bird.x, bird.y, if (ecoMode) 8 else 16, SHIELD_PALETTE, spreadSpeed = 240f)
        addPopup(bird.x, bird.y - 36f, "SHIELD SAVED!", EmeraldHighlight)
    }

    private fun triggerGameOver() {
        if (phase == GamePhase.GAME_OVER) return
        phase = GamePhase.GAME_OVER
        shakeIntensity = if (ecoMode) 10f else 18f
        screenFlashAlpha = if (ecoMode) 0.20f else 0.34f
        screenFlashColor = TerracottaRed
        audio.playGameOver()
        emitBurst(bird.x, bird.y, if (ecoMode) 12 else 28, GAME_OVER_PALETTE, spreadSpeed = 320f)
        onRunFinishedCallback?.invoke(
            RunCompletedPayload(
                score = score,
                maxCombo = maxCombo,
                smashes = smashesThisRun,
                diveBounces = diveBouncesThisRun,
                ringsCleared = ringsClearedThisRun,
                bosses = bossesThisRun,
                coins = coinsThisRun,
                dashes = dashesThisRun,
                biomeReached = highestBiomeReached,
                isDailyRun = isDailyRun,
                dailyDateKey = dailyDateKey
            )
        )
    }

    private fun emitBurst(
        x: Float,
        y: Float,
        count: Int,
        palette: List<Color>,
        spreadSpeed: Float = 180f
    ) {
        val cap = if (ecoMode) MAX_PARTICLES_ECO else MAX_PARTICLES_HIGH
        val room = cap - particles.size
        if (room <= 0) return
        val actualCount = min(count, room)
        repeat(actualCount) {
            val angle = Random.nextFloat() * PI.toFloat() * 2f
            val speed = (0.35f + Random.nextFloat() * 0.65f) * spreadSpeed
            val life = 0.25f + Random.nextFloat() * 0.35f
            particles.add(
                PixelParticle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    size = (Random.nextInt(3, 8)).toFloat(),
                    color = palette[Random.nextInt(palette.size)],
                    life = life,
                    maxLife = life
                )
            )
        }
    }

    private fun addPopup(x: Float, y: Float, text: String, color: Color) {
        if (popups.size >= 8) popups.removeAt(0)
        popups.add(
            FloatingPopup(
                x = x.coerceIn(55f, worldWidth - 55f),
                y = y.coerceIn(60f, GROUND_Y - 50f),
                vy = -56f,
                text = text,
                color = color,
                life = 0.98f,
                maxLife = 0.98f
            )
        )
    }

    private fun updateParticlesAndPopups(dt: Float) {
        for (i in particles.size - 1 downTo 0) {
            val p = particles[i]
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += 260f * dt
            p.life -= dt
            if (p.life <= 0f) particles.removeAt(i)
        }

        for (i in afterimages.size - 1 downTo 0) {
            val g = afterimages[i]
            g.x -= 120f * dt
            g.life -= dt
            if (g.life <= 0f) afterimages.removeAt(i)
        }

        for (i in popups.size - 1 downTo 0) {
            val pop = popups[i]
            pop.y += pop.vy * dt
            pop.life -= dt
            if (pop.life <= 0f) popups.removeAt(i)
        }
    }

    fun hudSnapshot(): GameHudSnapshot = GameHudSnapshot(
        phase = phase,
        score = score,
        combo = combo,
        maxCombo = maxCombo,
        coinsThisRun = coinsThisRun,
        smashesThisRun = smashesThisRun,
        diveBouncesThisRun = diveBouncesThisRun,
        ringsClearedThisRun = ringsClearedThisRun,
        bossesThisRun = bossesThisRun,
        dashReady = bird.dashCharge >= 1f,
        isDashing = bird.isDashing,
        diveReady = bird.diveCharge >= 1f,
        isDiving = bird.isDiving,
        isFever = bird.isFever,
        shieldActive = bird.shieldActive,
        magnetRemainingSecInt = if (bird.magnetTimer > 0f) ceil(bird.magnetTimer).toInt() else 0,
        slowMoRemainingSecInt = if (bird.slowMoTimer > 0f) ceil(bird.slowMoTimer).toInt() else 0,
        doubleCoinsRemainingSecInt = if (bird.doubleCoinsTimer > 0f) ceil(bird.doubleCoinsTimer).toInt() else 0,
        currentBiome = biomeDirector.currentBiome,
        biomeBannerTimer = biomeDirector.bannerTimer,
        isDailyRun = isDailyRun,
        dailyDateKey = dailyDateKey,
        bossActive = boss.active,
        bossWarningActive = boss.warningTimer > 0f,
        bossName = boss.name,
        bossHp = boss.hp,
        bossMaxHp = boss.maxHp,
        isNewBest = isNewBestThisRun,
        bountyBonusCoins = bountyBonusCoinsThisRun,
        completedBountiesCount = completedBountiesThisRun.size,
        dailyMedalEarned = dailyMedalEarnedThisRun,
        dailyMedalCoins = dailyMedalCoinsThisRun
    )
}
