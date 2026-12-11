package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.game.core.GameScreen
import com.example.game.core.HudSnapshot
import com.example.game.core.MatchSummary
import com.example.game.core.NoOpReviveAdProvider
import com.example.game.core.ProceduralSoundEngine
import com.example.game.core.ReviveAdProvider
import com.example.game.core.SaveManager
import com.example.game.core.SaveProfile
import com.example.game.core.SoundPlayer
import com.example.game.core.UpgradeChoice
import com.example.game.engine.GameEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates screen navigation, GameEngine lifecycle, SaveManager persistence, and SoundEngine.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val saveManager = SaveManager(application.filesDir)
    private val _profile = MutableStateFlow(saveManager.load())
    val profile: StateFlow<SaveProfile> = _profile.asStateFlow()

    val soundPlayer: SoundPlayer = ProceduralSoundEngine(_profile.value.soundEnabled)
    val reviveAdProvider: ReviveAdProvider = NoOpReviveAdProvider()
    val engine: GameEngine = GameEngine(soundPlayer)

    private val _screen = MutableStateFlow(GameScreen.MENU)
    val screen: StateFlow<GameScreen> = _screen.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _lastSummary = MutableStateFlow<MatchSummary?>(null)
    val lastSummary: StateFlow<MatchSummary?> = _lastSummary.asStateFlow()

    private var hudRefreshAccumulator = 0f

    init {
        engine.onMatchEnded = { rawSummary, bossesDefeated ->
            val (updatedProfile, isNewRecord) = saveManager.recordMatchResult(
                current = _profile.value,
                summary = rawSummary,
                bossesDefeated = bossesDefeated
            )
            _profile.value = updatedProfile
            _lastSummary.value = rawSummary.copy(isNewRecord = isNewRecord)
            _hud.value = engine.buildHudSnapshot()
            _screen.value = GameScreen.GAME_OVER
        }
    }

    fun startMatch() {
        engine.startNewMatch()
        hudRefreshAccumulator = 0f
        _lastSummary.value = null
        _hud.value = engine.buildHudSnapshot()
        _screen.value = GameScreen.PLAYING
    }

    fun stepSimulation(dt: Float) {
        if (_screen.value != GameScreen.PLAYING) return
        val wasFrozen = engine.isSimulationFrozen
        engine.step(dt)
        val isFrozenNow = engine.isSimulationFrozen
        hudRefreshAccumulator += dt
        if (wasFrozen != isFrozenNow || hudRefreshAccumulator >= 0.08f) {
            hudRefreshAccumulator = 0f
            _hud.value = engine.buildHudSnapshot()
        }
    }

    fun selectUpgradeChoice(choice: UpgradeChoice) {
        if (_screen.value != GameScreen.PLAYING) return
        if (engine.selectLevelUpChoice(choice)) {
            _hud.value = engine.buildHudSnapshot()
        }
    }

    fun dismissChestReward() {
        if (_screen.value != GameScreen.PLAYING) return
        engine.dismissChestReward()
        _hud.value = engine.buildHudSnapshot()
    }

    fun togglePause() {
        if (_screen.value != GameScreen.PLAYING) return
        engine.setPaused(!engine.isPaused)
        _hud.value = engine.buildHudSnapshot()
    }

    fun setPaused(paused: Boolean) {
        if (_screen.value != GameScreen.PLAYING) return
        engine.setPaused(paused)
        _hud.value = engine.buildHudSnapshot()
    }

    fun toggleSound() {
        val nextEnabled = !_profile.value.soundEnabled
        soundPlayer.enabled = nextEnabled
        val updated = _profile.value.copy(soundEnabled = nextEnabled)
        _profile.value = updated
        saveManager.save(updated)
    }

    fun openCollection() {
        _screen.value = GameScreen.COLLECTION
    }

    fun returnToMenu() {
        engine.setPaused(true)
        _screen.value = GameScreen.MENU
    }

    override fun onCleared() {
        super.onCleared()
        soundPlayer.release()
    }
}

fun formatDurationMmSs(seconds: Float): String {
    val totalSec = seconds.toInt().coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}
