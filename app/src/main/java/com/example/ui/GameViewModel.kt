package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.assets.AssetLoadState
import com.example.game.assets.AssetLoader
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
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonManager
import com.example.game.dungeon.DungeonRegistry
import com.example.game.economy.OfflineSafeBillingProvider
import com.example.game.economy.PurchaseOutcome
import com.example.game.economy.QuestManager
import com.example.game.economy.ShopManager
import com.example.game.economy.ShopOffer
import com.example.game.engine.GameEngine
import com.example.game.meta.EquipmentEnhancementManager
import com.example.game.meta.EquipmentSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Unified ViewModel coordinating screen navigation, GameEngine, Dungeon selection,
 * Account/Equipment/Enhancement/Shop/Quest meta-progression, SaveManager, and AssetLoader.
 */
class GameViewModel(application: Application) : AndroidViewModel(application) {

    val assetLoadState: StateFlow<AssetLoadState> = AssetLoader.loadState

    private val saveManager = SaveManager(application.filesDir)
    private val billingProvider = OfflineSafeBillingProvider()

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

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var hudRefreshAccumulator = 0f

    init {
        viewModelScope.launch {
            AssetLoader.preloadAll(application)
        }
        engine.onMatchEnded = { rawSummary, bossesDefeated ->
            val (updatedProfile, isNewRecord, rewardReport) = saveManager.settleDungeonRun(
                current = _profile.value,
                summary = rawSummary.copy(bossesDefeated = bossesDefeated)
            )
            _profile.value = updatedProfile
            _lastSummary.value = rawSummary.copy(
                bossesDefeated = bossesDefeated,
                isNewRecord = isNewRecord,
                rewardReport = rewardReport
            )
            _hud.value = engine.buildHudSnapshot()
            _screen.value = GameScreen.GAME_OVER
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun selectDungeon(dungeonId: String, difficulty: DungeonDifficulty) {
        val current = _profile.value
        val dungeon = DungeonRegistry.get(dungeonId)
        if (!DungeonManager.isDifficultyUnlocked(dungeon, difficulty, current.accountLevel, current.dungeonRecords)) {
            val reason = DungeonManager.dungeonLockReason(dungeon, current.accountLevel, current.dungeonRecords)
                ?: "Hoàn thành độ khó trước đó để mở khóa ${difficulty.displayName}."
            _statusMessage.value = reason
            return
        }
        val updated = current.copy(selectedDungeonId = dungeon.id, selectedDifficulty = difficulty)
        _profile.value = updated
        saveManager.save(updated)
    }

    fun startMatch(
        dungeonIdOverride: String? = null,
        difficultyOverride: DungeonDifficulty? = null
    ) {
        val current = _profile.value
        val dungeon = DungeonRegistry.get(dungeonIdOverride ?: current.selectedDungeonId)
        val requestedDiff = difficultyOverride ?: current.selectedDifficulty
        val safeDiff = if (DungeonManager.isDifficultyUnlocked(dungeon, requestedDiff, current.accountLevel, current.dungeonRecords)) {
            requestedDiff
        } else {
            DungeonDifficulty.NORMAL
        }
        if (!DungeonManager.isDungeonUnlocked(dungeon, current.accountLevel, current.dungeonRecords)) {
            _statusMessage.value = DungeonManager.dungeonLockReason(dungeon, current.accountLevel, current.dungeonRecords)
            return
        }
        if (dungeon.id != current.selectedDungeonId || safeDiff != current.selectedDifficulty) {
            val synced = current.copy(selectedDungeonId = dungeon.id, selectedDifficulty = safeDiff)
            _profile.value = synced
            saveManager.save(synced)
        }

        val metaBonuses = _profile.value.computeMetaBonuses()
        engine.startNewMatch(
            startingWeapon = metaBonuses.startingWeaponId,
            dungeon = dungeon,
            difficulty = safeDiff,
            metaBonuses = metaBonuses
        )
        hudRefreshAccumulator = 0f
        _lastSummary.value = null
        _hud.value = engine.buildHudSnapshot()
        _screen.value = GameScreen.PLAYING
    }

    fun equipItem(uid: String) {
        val current = _profile.value
        val item = current.inventory.firstOrNull { it.uid == uid } ?: return
        val updated = if (item.slot == EquipmentSlot.WEAPON) {
            current.copy(equippedWeaponUid = item.uid)
        } else {
            val accMap = current.equippedAccessories.toMutableMap()
            accMap[item.slot] = item.uid
            current.copy(equippedAccessories = accMap)
        }
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Đã trang bị: ${item.displayTitle}"
    }

    fun unequipAccessory(slot: EquipmentSlot) {
        if (!slot.isAccessory) return
        val current = _profile.value
        if (!current.equippedAccessories.containsKey(slot)) return
        val accMap = current.equippedAccessories.toMutableMap()
        accMap.remove(slot)
        val updated = current.copy(equippedAccessories = accMap)
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Đã tháo ${slot.displayName}"
    }

    fun enhanceItem(uid: String) {
        val current = _profile.value
        val idx = current.inventory.indexOfFirst { it.uid == uid }
        if (idx < 0) return
        val item = current.inventory[idx]
        val cost = EquipmentEnhancementManager.costForNextLevel(item)
        if (cost == null) {
            _statusMessage.value = "${item.name} đã đạt cấp cường hóa tối đa (+10)!"
            return
        }
        if (!EquipmentEnhancementManager.canAfford(cost, current.linhThach, current.materials)) {
            _statusMessage.value = "Không đủ Linh Thạch hoặc nguyên liệu để cường hóa lên +${item.enhanceLevel + 1}."
            return
        }

        val newMaterials = current.materials.toMutableMap()
        cost.materials.forEach { (mat, needed) ->
            val rem = ((newMaterials[mat] ?: 0) - needed).coerceAtLeast(0)
            if (rem == 0) newMaterials.remove(mat) else newMaterials[mat] = rem
        }
        val upgraded = item.copy(enhanceLevel = item.enhanceLevel + 1)
        val newInv = current.inventory.toMutableList()
        newInv[idx] = upgraded

        val updated = current.copy(
            linhThach = (current.linhThach - cost.linhThach).coerceAtLeast(0),
            materials = newMaterials,
            inventory = newInv
        )
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Cường hóa thành công: ${upgraded.displayTitle}!"
    }

    fun buyShopOffer(offer: ShopOffer) {
        when (val outcome = ShopManager.purchase(_profile.value, offer, billingProvider)) {
            is PurchaseOutcome.Success -> {
                _profile.value = outcome.updatedProfile
                saveManager.save(outcome.updatedProfile)
                _statusMessage.value = outcome.message
            }
            is PurchaseOutcome.Rejected -> {
                _statusMessage.value = outcome.reason
            }
        }
    }

    fun claimQuest(questId: String) {
        val updated = QuestManager.claimQuest(_profile.value, questId)
        if (updated != null) {
            _profile.value = updated
            saveManager.save(updated)
            _statusMessage.value = "Đã nhận thưởng nhiệm vụ!"
        }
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

    fun openDungeons() { _screen.value = GameScreen.DUNGEONS }
    fun openCharacter() { _screen.value = GameScreen.CHARACTER }
    fun openEquipment() { _screen.value = GameScreen.EQUIPMENT }
    fun openShop() { _screen.value = GameScreen.SHOP }
    fun openQuests() { _screen.value = GameScreen.QUESTS }
    fun openCollection() { _screen.value = GameScreen.COLLECTION }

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
