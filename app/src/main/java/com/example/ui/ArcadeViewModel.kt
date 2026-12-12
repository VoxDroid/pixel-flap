package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ChiptuneAudioEngine
import com.example.audio.ChiptuneMusicEngine
import com.example.audio.MusicMood
import com.example.data.ArcadeRepository
import com.example.data.BirdSkin
import com.example.data.DailySeedClock
import com.example.data.DifficultyMode
import com.example.data.SkinCatalog
import com.example.data.TechUpgradeType
import com.example.data.local.ArcadeDatabase
import com.example.data.local.DailyRecordEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.RunRecordEntity
import com.example.game.GameEngine
import com.example.game.GameHudSnapshot
import com.example.game.GamePhase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ArcadeDestination {
    PLAYFIELD,
    HANGAR,
    RECORDS
}

class ArcadeViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = ArcadeDatabase.getInstance(application).arcadeDao()
    private val repository = ArcadeRepository(dao)
    val audio = ChiptuneAudioEngine(application)
    val music = ChiptuneMusicEngine(autoStart = true)
    val engine = GameEngine(audio)

    val todayDateKey: Int = DailySeedClock.todayDateKey()

    val profile: StateFlow<PlayerProfileEntity> = repository.profileFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PlayerProfileEntity()
        )

    val topRuns: StateFlow<List<RunRecordEntity>> = repository.topRunsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val todayDaily: StateFlow<DailyRecordEntity> = repository.observeDailyRecord(todayDateKey)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DailyRecordEntity(dateKey = todayDateKey)
        )

    private val _hudState = MutableStateFlow(GameHudSnapshot())
    val hudState: StateFlow<GameHudSnapshot> = _hudState.asStateFlow()

    private val _destination = MutableStateFlow(ArcadeDestination.PLAYFIELD)
    val destination: StateFlow<ArcadeDestination> = _destination.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
        viewModelScope.launch {
            profile.collectLatest { p ->
                audio.enabled = p.sfxEnabled
                music.setEnabled(p.bgmEnabled)
                engine.ecoMode = p.ecoModeEnabled
                engine.difficultyMode = DifficultyMode.fromName(p.difficultyMode)
                engine.dashUpgradeLevel = p.dashUpgradeLevel
                engine.diveUpgradeLevel = p.diveUpgradeLevel
                engine.powerUpgradeLevel = p.powerUpgradeLevel
                engine.starterShieldUnlocked = p.starterShieldUnlocked
                engine.currentSkin = SkinCatalog.byId(p.equippedSkinId)
            }
        }
        engine.setOnRunFinishedListener { payload ->
            music.setMood(MusicMood.TITLE)
            viewModelScope.launch {
                val activeMode = if (payload.isDailyRun) {
                    DifficultyMode.ARCADE
                } else {
                    DifficultyMode.fromName(profile.value.difficultyMode)
                }
                val summary = repository.recordCompletedRun(
                    score = payload.score,
                    maxCombo = payload.maxCombo,
                    barriersSmashed = payload.smashes,
                    diveBounces = payload.diveBounces,
                    ringsCleared = payload.ringsCleared,
                    bossesDefeated = payload.bosses,
                    coinsEarned = payload.coins,
                    dashesUsed = payload.dashes,
                    skinId = engine.currentSkin.id,
                    difficultyMode = activeMode,
                    biomeReached = payload.biomeReached,
                    isDailyRun = payload.isDailyRun,
                    dailyDateKey = payload.dailyDateKey
                )
                engine.isNewBestThisRun = summary.isNewBest
                engine.bountyBonusCoinsThisRun = summary.bountyCoinsEarned
                engine.completedBountiesThisRun = summary.completedBounties
                engine.dailyMedalEarnedThisRun = summary.dailyMedalEarned
                engine.dailyMedalCoinsThisRun = summary.dailyMedalCoins
                if (summary.bountyCoinsEarned > 0 || summary.dailyMedalCoins > 0) {
                    audio.playPowerUp()
                }
                syncDiscreteHud()
            }
        }
    }

    fun stepFrame(deltaSec: Float) {
        engine.step(deltaSec)
        music.setMood(engine.currentMusicMood())
        syncDiscreteHud()
    }

    private fun syncDiscreteHud() {
        val next = engine.hudSnapshot()
        if (next != _hudState.value) {
            _hudState.value = next
        }
    }

    fun startNewRun(daily: Boolean = false) {
        _destination.value = ArcadeDestination.PLAYFIELD
        val dateKey = DailySeedClock.todayDateKey()
        engine.startNewRun(
            daily = daily,
            dateKey = dateKey
        )
        music.setMood(MusicMood.FLIGHT)
        syncDiscreteHud()
    }

    fun flap() {
        engine.flap()
    }

    fun dash(): Boolean {
        val triggered = engine.triggerDash()
        if (triggered) {
            syncDiscreteHud()
        }
        return triggered
    }

    fun diveSlam(): Boolean {
        val triggered = engine.triggerDiveSlam()
        if (triggered) {
            syncDiscreteHud()
        }
        return triggered
    }

    fun onHostPaused() {
        music.setPaused(true)
        if (engine.phase == GamePhase.PLAYING) {
            engine.pause()
            syncDiscreteHud()
        }
    }

    fun onHostResumed() {
        music.setPaused(false)
        music.setMood(engine.currentMusicMood())
    }

    fun pauseIfPlaying() {
        if (engine.phase == GamePhase.PLAYING) {
            engine.pause()
            syncDiscreteHud()
        }
    }

    fun resumeGame() {
        engine.resume()
        music.setMood(engine.currentMusicMood())
        syncDiscreteHud()
    }

    fun returnToMenu() {
        _destination.value = ArcadeDestination.PLAYFIELD
        engine.returnToMenu()
        music.setMood(MusicMood.TITLE)
        syncDiscreteHud()
    }

    fun openHangar() {
        if (engine.phase == GamePhase.PLAYING) {
            engine.pause()
        }
        _destination.value = ArcadeDestination.HANGAR
        syncDiscreteHud()
    }

    fun openRecords() {
        if (engine.phase == GamePhase.PLAYING) {
            engine.pause()
        }
        _destination.value = ArcadeDestination.RECORDS
        syncDiscreteHud()
    }

    fun navigateBackToPlayfield() {
        _destination.value = ArcadeDestination.PLAYFIELD
    }

    fun unlockOrEquipSkin(skin: BirdSkin) {
        viewModelScope.launch {
            val success = repository.unlockOrEquipSkin(skin)
            if (success) {
                audio.playPowerUp()
            }
        }
    }

    fun purchaseUpgrade(upgrade: TechUpgradeType) {
        viewModelScope.launch {
            val success = repository.purchaseUpgrade(upgrade)
            if (success) {
                audio.playPowerUp()
            }
        }
    }

    fun toggleSfx() {
        viewModelScope.launch {
            repository.toggleSfx()
        }
    }

    fun toggleBgm() {
        viewModelScope.launch {
            repository.toggleBgm()
        }
    }

    fun toggleEcoMode() {
        viewModelScope.launch {
            repository.toggleEcoMode()
        }
    }

    fun cycleDifficulty() {
        viewModelScope.launch {
            repository.cycleDifficulty()
        }
    }

    override fun onCleared() {
        super.onCleared()
        music.release()
        audio.release()
    }
}
