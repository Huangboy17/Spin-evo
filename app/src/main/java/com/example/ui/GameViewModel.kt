package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.assets.AssetLoadState
import com.example.game.assets.AssetLoader
import com.example.game.core.BgmMode
import com.example.game.core.GameConfig
import com.example.game.core.GameScreen
import com.example.game.core.HudSnapshot
import com.example.game.core.MatchSummary
import com.example.game.core.NoOpReviveAdProvider
import com.example.game.core.ProceduralSoundEngine
import com.example.game.core.ReviveAdProvider
import com.example.game.core.SaveManager
import com.example.game.core.SaveProfile
import com.example.game.core.ScreenOrientationMode
import com.example.game.core.SoundPlayer
import com.example.game.core.UpgradeChoice
import com.example.game.cultivation.AfkRewardPreview
import com.example.game.cultivation.AfkSpiritArrayManager
import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.DungeonTuViPolicy
import com.example.game.cultivation.EquipmentSynthesisManager
import com.example.game.cultivation.LocalSystemTimeProvider
import com.example.game.cultivation.MountTier
import com.example.game.cultivation.SpiritPetTier
import com.example.game.cultivation.SpiritRootId
import com.example.game.cultivation.SpiritRootManager
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.TienLucManager
import com.example.game.cultivation.TimeSourceProvider
import com.example.game.cultivation.TuViManager
import com.example.game.cultivation.TuViProgressionConfig
import com.example.game.cultivation.WingHaloTier
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonManager
import com.example.game.dungeon.DungeonRegistry
import com.example.game.economy.OfflineSafeBillingProvider
import com.example.game.economy.PurchaseOutcome
import com.example.game.economy.QuestManager
import com.example.game.economy.ShopManager
import com.example.game.economy.ShopOffer
import com.example.game.engine.GameEngine
import com.example.game.meta.EquipmentCatalog
import com.example.game.meta.EquipmentEnhancementManager
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.ItemQuality
import kotlin.random.Random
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
    val timeSource: TimeSourceProvider = LocalSystemTimeProvider()

    private val _profile = MutableStateFlow(saveManager.load())
    val profile: StateFlow<SaveProfile> = _profile.asStateFlow()

    val soundPlayer: SoundPlayer = ProceduralSoundEngine(
        initialEnabled = _profile.value.soundEnabled,
        initialBgmVolume = _profile.value.bgmVolume,
        initialSfxVolume = _profile.value.sfxVolume
    )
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

    private val _settingsOpen = MutableStateFlow(false)
    val settingsOpen: StateFlow<Boolean> = _settingsOpen.asStateFlow()

    private var hudRefreshAccumulator = 0f

    init {
        soundPlayer.battleSfxActive = false
        soundPlayer.setBgmMode(BgmMode.MENU)
        syncTienLucAndTimestamps()
        viewModelScope.launch {
            AssetLoader.preloadAll(application)
        }
        engine.onMatchEnded = { rawSummary, bossesDefeated ->
            // Exiting match -> immediately silence battle SFX and restore calm Menu BGM!
            soundPlayer.stopAllBattleSfx()
            soundPlayer.setBgmMode(BgmMode.MENU)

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

    fun showToast(message: String) {
        _statusMessage.value = message
    }

    fun selectDungeon(dungeonId: String, difficulty: DungeonDifficulty) {
        val current = _profile.value
        val dungeon = DungeonRegistry.get(dungeonId)
        val unlockedByTuVi = DungeonTuViPolicy.isDungeonUnlockedByTuVi(dungeon, current.tuViLevel, current.dungeonRecords)
        if (!unlockedByTuVi) {
            val prevName = dungeon.unlockPreviousDungeonId?.let { DungeonRegistry.get(it).name }
            _statusMessage.value = DungeonTuViPolicy.tuViLockReason(dungeon, current.tuViLevel, current.dungeonRecords, prevName)
                ?: "Chưa đủ Tu Vi để mở khóa phó bản này."
            return
        }
        val prevDiff = difficulty.previousDifficulty()
        if (prevDiff != null && !(current.dungeonRecords[dungeon.id]?.hasCleared(prevDiff) == true)) {
            _statusMessage.value = "Hoàn thành độ khó ${prevDiff.displayName} trước để mở khóa ${difficulty.displayName}."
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
        syncTienLucAndTimestamps()
        val current = _profile.value
        val dungeon = DungeonRegistry.get(dungeonIdOverride ?: current.selectedDungeonId)
        val requestedDiff = difficultyOverride ?: current.selectedDifficulty
        val prevDiff = requestedDiff.previousDifficulty()
        val diffUnlocked = prevDiff == null || (current.dungeonRecords[dungeon.id]?.hasCleared(prevDiff) == true)
        val safeDiff = if (diffUnlocked) requestedDiff else DungeonDifficulty.NORMAL

        if (!DungeonTuViPolicy.isDungeonUnlockedByTuVi(dungeon, current.tuViLevel, current.dungeonRecords)) {
            val prevName = dungeon.unlockPreviousDungeonId?.let { DungeonRegistry.get(it).name }
            _statusMessage.value = DungeonTuViPolicy.tuViLockReason(dungeon, current.tuViLevel, current.dungeonRecords, prevName)
                ?: "Chưa đạt ngưỡng Tu Vi mở khóa phó bản."
            return
        }

        // Tiên Lực (Stamina) enforcement (Section VII)
        val spec = DungeonTuViPolicy.specFor(dungeon.id)
        if (current.tienLuc < spec.tienLucCost) {
            _statusMessage.value = "Không đủ Tiên Lực (cần ${spec.tienLucCost}, hiện có ${current.tienLuc}). Nhận Tiên Lực miễn phí tại Tông Môn hoặc dùng Tiên Lực Đan!"
            return
        }
        val nowMs = timeSource.currentTimeMs()
        val maxTl = TienLucManager.maxTienLucForTuVi(current.tuViLevel)
        val wasFull = current.tienLuc >= maxTl
        val synced = current.copy(
            selectedDungeonId = dungeon.id,
            selectedDifficulty = safeDiff,
            tienLuc = (current.tienLuc - spec.tienLucCost).coerceAtLeast(0),
            lastTienLucRegenMs = if (wasFull) nowMs else current.lastTienLucRegenMs.takeIf { it > 0L } ?: nowMs
        )
        _profile.value = synced
        saveManager.save(synced)

        val metaBonuses = _profile.value.computeMetaBonuses()
        val charPower = com.example.game.balance.CombatPowerManager.computeTotalPower(metaBonuses, synced.tuViLevel)
        val readiness = com.example.game.balance.CombatPowerManager.evaluateReadiness(charPower, dungeon.id, safeDiff)
        if (readiness == com.example.game.balance.PowerReadinessTier.BELOW_MINIMUM) {
            val recCp = com.example.game.balance.CombatPowerManager.requirementFor(dungeon.id).recommendedFor(safeDiff)
            _statusMessage.value = "⚠ Chiến Lực ($charPower) thấp hơn đề xuất ($recCp) — quái và Boss sẽ cực kỳ nguy hiểm!"
        }
        engine.startNewMatch(
            startingWeapon = metaBonuses.startingWeaponId,
            dungeon = dungeon,
            difficulty = safeDiff,
            metaBonuses = metaBonuses
        )
        // Entering match -> enable Battle SFX & switch from calm Menu BGM to Battle BGM!
        soundPlayer.battleSfxActive = true
        soundPlayer.setBgmMode(BgmMode.BATTLE)
        _settingsOpen.value = false
        hudRefreshAccumulator = 0f
        _lastSummary.value = null
        _hud.value = engine.buildHudSnapshot()
        _screen.value = GameScreen.PLAYING
    }

    // =========================================================================
    // XIANXIA CULTIVATION ACTIONS: TIÊN LỰC, ĐỘ KIẾP, LINH CĂN, 6 PILLARS, AFK
    // =========================================================================

    fun syncTienLucAndTimestamps() {
        val current = _profile.value
        val nowMs = timeSource.currentTimeMs()
        val syncedTl = TienLucManager.syncTienLuc(
            storedCurrent = current.tienLuc,
            tuViLevel = current.tuViLevel,
            lastRegenTimestampMs = current.lastTienLucRegenMs,
            nowMs = nowMs
        )
        val initAfkStamp = if (current.lastAfkClaimMs <= 0L) nowMs else current.lastAfkClaimMs
        val newHighestTime = maxOf(current.highestObservedTimeMs, nowMs)
        if (syncedTl.current != current.tienLuc ||
            syncedTl.updatedTimestampMs != current.lastTienLucRegenMs ||
            initAfkStamp != current.lastAfkClaimMs ||
            newHighestTime != current.highestObservedTimeMs
        ) {
            val updated = current.copy(
                tienLuc = syncedTl.current,
                lastTienLucRegenMs = syncedTl.updatedTimestampMs,
                lastAfkClaimMs = initAfkStamp,
                highestObservedTimeMs = newHighestTime
            )
            _profile.value = updated
            saveManager.save(updated)
        }
    }

    fun previewAfkRewards(): AfkRewardPreview {
        val p = _profile.value
        return AfkSpiritArrayManager.previewRewards(
            tuViLevel = p.tuViLevel,
            lastClaimMs = p.lastAfkClaimMs,
            highestObservedMs = p.highestObservedTimeMs,
            nowMs = timeSource.currentTimeMs()
        )
    }

    fun claimAfkRewards() {
        val p = _profile.value
        val nowMs = timeSource.currentTimeMs()
        val preview = AfkSpiritArrayManager.previewRewards(p.tuViLevel, p.lastAfkClaimMs, p.highestObservedTimeMs, nowMs)
        if (preview.clockTamperDetected) {
            _statusMessage.value = "Phát hiện thời gian thiết bị bị tua ngược — Tụ Linh Trận tạm ngưng tích lũy."
            return
        }
        if (preview.accumulatedMinutes <= 0) {
            _statusMessage.value = "Tụ Linh Trận chưa tích đủ 1 phút linh khí."
            return
        }
        val tuViOut = TuViManager.applyTuViGain(p.tuViLevel, p.tuViExp, preview.tuViBonus)
        val updated = p.copy(
            linhThach = p.linhThach + preview.linhThach + tuViOut.bonusLinhThach,
            linhThao = p.linhThao + preview.linhThao,
            gearShards = p.gearShards + preview.gearShards,
            tuViLevel = tuViOut.newTuViLevel,
            tuViExp = tuViOut.newTuViExp,
            lastAfkClaimMs = nowMs,
            highestObservedTimeMs = maxOf(p.highestObservedTimeMs, nowMs)
        )
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Tụ Linh Trận (${preview.accumulatedMinutes}p): +${preview.linhThach} Linh Thạch, +${preview.linhThao} Linh Thảo, +${preview.tuViBonus} Tu Vi!"
    }

    fun attemptTribulation(extraPills: Int = 0) {
        val p = _profile.value
        val realm = TuViProgressionConfig.resolveRealm(p.tuViLevel)
        val reqExp = TuViProgressionConfig.tuViRequiredForNext(p.tuViLevel)
        if (!realm.isAtMajorPeak || p.tuViExp < reqExp) {
            _statusMessage.value = "Cần đạt Đại Viên Mãn và tích đủ $reqExp Tu Vi để Độ Kiếp!"
            return
        }
        val basePills = TuViProgressionConfig.tribulationLinhDanCost(realm.majorRealmIndex)
        val totalPills = basePills + extraPills.coerceIn(0, 5)
        val crystals = TuViProgressionConfig.tribulationTienTinhCost(realm.majorRealmIndex)
        val goldCost = TuViProgressionConfig.tribulationLinhThachCost(realm.majorRealmIndex)
        if (p.linhDan < totalPills || p.tienTinh < crystals || p.linhThach < goldCost) {
            _statusMessage.value = "Chưa đủ tài nguyên Độ Kiếp (cần $totalPills Linh Đan, $crystals Tiên Tinh, $goldCost Linh Thạch)."
            return
        }
        val res = TuViManager.attemptTribulation(
            currentTuViLevel = p.tuViLevel,
            currentTuViExp = p.tuViExp,
            extraPillsUsed = extraPills,
            pityStacks = p.tribulationPity
        )
        val updated = p.copy(
            tuViLevel = res.newTuViLevel,
            tuViExp = res.newTuViExp,
            tribulationPity = res.newPityStacks,
            linhDan = (p.linhDan - totalPills).coerceAtLeast(0),
            tienTinh = (p.tienTinh - crystals).coerceAtLeast(0),
            linhThach = (p.linhThach - goldCost + res.rewardLinhThach).coerceAtLeast(0),
            tienNgoc = p.tienNgoc + res.rewardTienNgoc,
            earnedTienNgocTotal = p.earnedTienNgocTotal + res.rewardTienNgoc,
            accountLevel = maxOf(p.accountLevel, res.newTuViLevel)
        )
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = res.message
    }

    fun upgradeSpiritRoot(rootId: SpiritRootId) {
        val p = _profile.value
        if (p.tuViLevel < rootId.unlockTuViLevel) {
            _statusMessage.value = "${rootId.displayName} mở khóa khi đạt Tu Vi cấp ${rootId.unlockTuViLevel}."
            return
        }
        val curLv = p.spiritRoots[rootId] ?: 0
        if (curLv >= SpiritRootId.MAX_ROOT_LEVEL) {
            _statusMessage.value = "${rootId.displayName} đã đạt cấp tối đa (${SpiritRootId.MAX_ROOT_LEVEL})!"
            return
        }
        val cost = SpiritRootManager.upgradeCostLinhThach(curLv, rootId.isVariantRoot)
        if (p.linhThach < cost) {
            _statusMessage.value = "Cần $cost Linh Thạch để nâng cấp ${rootId.displayName}."
            return
        }
        val newRoots = p.spiritRoots.toMutableMap()
        newRoots[rootId] = curLv + 1
        val updated = p.copy(
            linhThach = (p.linhThach - cost).coerceAtLeast(0),
            spiritRoots = newRoots
        )
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Nâng cấp ${rootId.displayName} Lv.${curLv + 1} (+${(curLv + 1) * 4}% sát thương ${rootId.weaponSummary})!"
    }

    fun upgradeMount() {
        val p = _profile.value
        val cur = MountTier.forTier(p.mountTier)
        val next = cur.next() ?: run {
            _statusMessage.value = "Tọa Kỵ đã đạt bậc tối thượng (${cur.displayName})!"
            return
        }
        if (p.tuViLevel < next.unlockTuViLevel) {
            _statusMessage.value = "Cần Tu Vi cấp ${next.unlockTuViLevel} để tiến hóa ${next.displayName}."
            return
        }
        if (p.linhThach < next.upgradeLinhThach || p.linhThao < next.upgradeLinhThao) {
            _statusMessage.value = "Cần ${next.upgradeLinhThach} Linh Thạch & ${next.upgradeLinhThao} Linh Thảo."
            return
        }
        val updated = p.copy(
            mountTier = next.tier,
            linhThach = (p.linhThach - next.upgradeLinhThach).coerceAtLeast(0),
            linhThao = (p.linhThao - next.upgradeLinhThao).coerceAtLeast(0)
        )
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Tiến hóa Tọa Kỵ thành công: ${next.displayName}!"
    }

    fun upgradeWingHalo() {
        val p = _profile.value
        val cur = WingHaloTier.forTier(p.wingHaloTier)
        val next = cur.next() ?: run {
            _statusMessage.value = "Tiên Dực / Đạo Hoàn đã đạt bậc tối thượng!"
            return
        }
        if (p.tuViLevel < next.unlockTuViLevel) {
            _statusMessage.value = "Cần Tu Vi cấp ${next.unlockTuViLevel} để mở ${next.displayName}."
            return
        }
        if (p.linhThach < next.upgradeLinhThach || p.tienTinh < next.upgradeTienTinh) {
            _statusMessage.value = "Cần ${next.upgradeLinhThach} Linh Thạch & ${next.upgradeTienTinh} Tiên Tinh."
            return
        }
        val updated = p.copy(
            wingHaloTier = next.tier,
            linhThach = (p.linhThach - next.upgradeLinhThach).coerceAtLeast(0),
            tienTinh = (p.tienTinh - next.upgradeTienTinh).coerceAtLeast(0)
        )
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Thăng bậc Tiên Dực thành công: ${next.displayName}!"
    }

    fun upgradeSpiritPet() {
        val p = _profile.value
        val cur = SpiritPetTier.forTier(p.spiritPetTier)
        val next = cur.next() ?: run {
            _statusMessage.value = "Linh Sủng đã tiến hóa tối thượng (${cur.displayName})!"
            return
        }
        if (p.tuViLevel < next.unlockTuViLevel) {
            _statusMessage.value = "Cần Tu Vi cấp ${next.unlockTuViLevel} để tiến hóa ${next.displayName}."
            return
        }
        if (p.linhThach < next.upgradeLinhThach || p.linhThao < next.upgradeLinhThao) {
            _statusMessage.value = "Cần ${next.upgradeLinhThach} Linh Thạch & ${next.upgradeLinhThao} Linh Thảo."
            return
        }
        val updated = p.copy(
            spiritPetTier = next.tier,
            linhThach = (p.linhThach - next.upgradeLinhThach).coerceAtLeast(0),
            linhThao = (p.linhThao - next.upgradeLinhThao).coerceAtLeast(0)
        )
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Tiến hóa Linh Sủng thành công: ${next.displayName}!"
    }

    fun equipArtifact(id: SupremeArtifactId) {
        val p = _profile.value
        if (p.tuViLevel < id.unlockTuViLevel) {
            _statusMessage.value = "${id.displayName} mở khóa khi đạt Tu Vi cấp ${id.unlockTuViLevel}."
            return
        }
        val updated = p.copy(equippedArtifact = id)
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Đã trang bị Chí Bảo: ${id.displayName}"
    }

    fun equipDharma(id: DharmaFormId) {
        val p = _profile.value
        if (p.tuViLevel < id.unlockTuViLevel) {
            _statusMessage.value = "${id.displayName} mở khóa khi đạt Tu Vi cấp ${id.unlockTuViLevel}."
            return
        }
        val updated = p.copy(equippedDharma = id)
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Đã chọn Pháp Tướng: ${id.displayName}"
    }

    fun equipCosmetic(cosmeticId: String?) {
        val p = _profile.value
        if (cosmeticId != null && cosmeticId !in p.unlockedCosmetics) {
            _statusMessage.value = "Ngoại trang chưa mở khóa — có thể nhận tại Tàng Bảo Các!"
            return
        }
        val updated = p.copy(equippedCosmeticId = cosmeticId)
        _profile.value = updated
        saveManager.save(updated)
        val label = HeroCosmeticRegistry.allSkins.firstOrNull { it.cosmeticId == cosmeticId }?.displayName ?: "Mặc định"
        _statusMessage.value = "Đã trang bị ngoại trang: $label"
    }

    fun synthesizeEquipment(candidate: EquipmentSynthesisManager.SynthesisCandidate) {
        val p = _profile.value
        val equipped = buildSet {
            p.equippedWeaponUid?.let { add(it) }
            addAll(p.equippedAccessories.values)
        }
        val newUid = "synth_${timeSource.currentTimeMs()}_${Random.nextInt(1000, 9999)}"
        val res = EquipmentSynthesisManager.synthesizeThreeIntoOne(p.inventory, equipped, candidate, newUid)
        if (res == null) {
            _statusMessage.value = "Không thể hợp thành (cần 3 trang bị cùng ô & phẩm chất chưa mặc)."
            return
        }
        val updated = p.copy(inventory = res.first)
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Hợp thành thành công: ${res.second.name} (${EquipmentSynthesisManager.xianxiaRankName(res.second.quality, res.second.enhanceLevel)})!"
    }

    fun claimDailyTienLuc() {
        syncTienLucAndTimestamps()
        val p = _profile.value
        val today = timeSource.currentTimeMs() / 86_400_000L
        if (p.lastDailyTienLucDay >= today) {
            _statusMessage.value = "Bạn đã nhận Tiên Lực Tông Môn hôm nay rồi!"
            return
        }
        val updated = p.copy(
            tienLuc = p.tienLuc + 30,
            linhDan = p.linhDan + 1,
            lastDailyTienLucDay = today
        )
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Đã nhận bổng lộc Tông Môn: +30 Tiên Lực & +1 Linh Đan!"
    }

    fun pullTreasureChest(useTienNgoc: Boolean) {
        val p = _profile.value
        if (useTienNgoc) {
            if (p.tienNgoc < 35) {
                _statusMessage.value = "Cần 35 Tiên Ngọc để mở Rương Chí Bảo."
                return
            }
        } else {
            if (p.linhThach < 220) {
                _statusMessage.value = "Cần 220 Linh Thạch để mở Rương Tầm Bảo."
                return
            }
        }
        val roll = Random.nextFloat()
        val quality = if (useTienNgoc) {
            when {
                roll < 0.08f -> ItemQuality.MYTHIC
                roll < 0.30f -> ItemQuality.LEGENDARY
                roll < 0.72f -> ItemQuality.EPIC
                else -> ItemQuality.RARE
            }
        } else {
            when {
                roll < 0.04f -> ItemQuality.EPIC
                roll < 0.24f -> ItemQuality.RARE
                roll < 0.65f -> ItemQuality.UNCOMMON
                else -> ItemQuality.COMMON
            }
        }
        val uid = "chest_${timeSource.currentTimeMs()}_${Random.nextInt(1000, 9999)}"
        val gear = EquipmentCatalog.rollRandomDrop(quality, uid, Random.Default)
        val bonusPills = if (useTienNgoc) 2 else 1
        val updated = p.copy(
            linhThach = if (useTienNgoc) p.linhThach else (p.linhThach - 220).coerceAtLeast(0),
            tienNgoc = if (useTienNgoc) (p.tienNgoc - 35).coerceAtLeast(0) else p.tienNgoc,
            linhDan = p.linhDan + bonusPills,
            inventory = p.inventory + gear
        )
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Tầm Bảo nhận được: ${gear.name} (${EquipmentSynthesisManager.xianxiaRankName(gear.quality, 0)}) + $bonusPills Linh Đan!"
    }

    fun buyCultivationSupply(kind: String) {
        val p = _profile.value
        when (kind) {
            "LINH_DAN" -> {
                if (p.linhThach < 120) { _statusMessage.value = "Cần 120 Linh Thạch để mua Linh Đan."; return }
                val u = p.copy(linhThach = p.linhThach - 120, linhDan = p.linhDan + 2)
                _profile.value = u; saveManager.save(u)
                _statusMessage.value = "Đã mua +2 Linh Đan Độ Kiếp!"
            }
            "TIEN_TINH" -> {
                if (p.linhThach < 180) { _statusMessage.value = "Cần 180 Linh Thạch để mua Tiên Tinh."; return }
                val u = p.copy(linhThach = p.linhThach - 180, tienTinh = p.tienTinh + 2)
                _profile.value = u; saveManager.save(u)
                _statusMessage.value = "Đã mua +2 Tiên Tinh!"
            }
            "TIEN_LUC_DAN" -> {
                if (p.linhThach < 150) { _statusMessage.value = "Cần 150 Linh Thạch để mua Tiên Lực Đan."; return }
                val u = p.copy(linhThach = p.linhThach - 150, tienLuc = p.tienLuc + 20)
                _profile.value = u; saveManager.save(u)
                _statusMessage.value = "Đã dùng Tiên Lực Đan: +20 Tiên Lực!"
            }
        }
    }

    fun activateArtifact() {
        if (_screen.value != GameScreen.PLAYING) return
        if (engine.activateSupremeArtifact()) {
            _hud.value = engine.buildHudSnapshot()
        }
    }

    fun activateDharmaForm() {
        if (_screen.value != GameScreen.PLAYING) return
        if (engine.activateDharmaForm()) {
            _hud.value = engine.buildHudSnapshot()
        }
    }

    fun cycleBattleSpeed() {
        if (_screen.value != GameScreen.PLAYING) return
        engine.cycleBattleSpeed()
        _hud.value = engine.buildHudSnapshot()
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

    /**
     * Requests a Rewarded Ad revive via ReviveAdProvider.
     * NEVER fakes reward completion when offline / SDK unavailable, and NEVER deducts
     * a revive charge if the ad fails or is dismissed early.
     */
    fun reviveWithAd() {
        if (_screen.value != GameScreen.PLAYING || !engine.isAwaitingReviveDecision) return
        if (engine.revivesRemaining <= 0) {
            declineRevive()
            return
        }
        if (!reviveAdProvider.isReviveAvailable()) {
            _statusMessage.value = "Quảng cáo chưa sẵn sàng (chờ tích hợp Google AdMob Rewarded Ads)."
            return
        }
        try {
            reviveAdProvider.requestRevive(
                onRewardEarned = {
                    if (engine.executeRevive()) {
                        _hud.value = engine.buildHudSnapshot()
                    }
                },
                onDismissed = {
                    _statusMessage.value = "Quảng cáo chưa hoàn tất — không trừ lượt hồi sinh."
                }
            )
        } catch (_: Throwable) {
            _statusMessage.value = "Không thể tải quảng cáo — vui lòng thử lại hoặc dùng Linh Thạch."
        }
    }

    /**
     * Revives using in-game Linh Thạch (escalating 500 -> 1,000 -> 2,000; never negative balance,
     * never deducts unless revive succeeds, never spends Tiên Ngọc).
     */
    fun reviveWithLinhThach() {
        if (_screen.value != GameScreen.PLAYING || !engine.isAwaitingReviveDecision) return
        val cost = GameConfig.reviveCostLinhThach(engine.revivesUsed)
        if (cost == null) {
            declineRevive()
            return
        }
        val current = _profile.value
        if (current.linhThach < cost) {
            val missing = cost - current.linhThach
            _statusMessage.value = "Không đủ Linh Thạch (còn thiếu $missing Linh Thạch)."
            return
        }
        // Atomic: execute revive first, then deduct and persist Linh Thạch
        if (engine.executeRevive()) {
            val updated = current.copy(linhThach = (current.linhThach - cost).coerceAtLeast(0))
            _profile.value = updated
            saveManager.save(updated)
            _hud.value = engine.buildHudSnapshot()
        }
    }

    /** Declines revive and proceeds directly to Match Result screen with earned rewards. */
    fun declineRevive() {
        if (_screen.value != GameScreen.PLAYING) return
        engine.declineReviveAndFinish()
    }

    fun togglePause() {
        if (_screen.value != GameScreen.PLAYING || engine.isAwaitingReviveDecision) return
        engine.setPaused(!engine.isPaused)
        _hud.value = engine.buildHudSnapshot()
    }

    fun setPaused(paused: Boolean) {
        if (_screen.value != GameScreen.PLAYING) return
        if (paused && engine.isAwaitingReviveDecision) return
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

    fun setBgmVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        soundPlayer.bgmVolume = v
        val updated = _profile.value.copy(bgmVolume = v)
        _profile.value = updated
        saveManager.save(updated)
    }

    fun setSfxVolume(volume: Float) {
        val v = volume.coerceIn(0f, 1f)
        soundPlayer.sfxVolume = v
        val updated = _profile.value.copy(sfxVolume = v)
        _profile.value = updated
        saveManager.save(updated)
    }

    fun setWeaponVfxAlpha(alpha: Float) {
        val a = alpha.coerceIn(0.20f, 1f)
        val updated = _profile.value.copy(weaponVfxAlpha = a)
        _profile.value = updated
        saveManager.save(updated)
    }

    fun setOrientationMode(mode: ScreenOrientationMode) {
        if (_profile.value.orientationMode == mode) return
        val updated = _profile.value.copy(orientationMode = mode)
        _profile.value = updated
        saveManager.save(updated)
        _statusMessage.value = "Đã chuyển sang ${mode.displayName}"
    }

    fun toggleOrientationMode() {
        val next = if (_profile.value.orientationMode == ScreenOrientationMode.LANDSCAPE) {
            ScreenOrientationMode.PORTRAIT
        } else {
            ScreenOrientationMode.LANDSCAPE
        }
        setOrientationMode(next)
    }

    fun openSettings() {
        _settingsOpen.value = true
        if (_screen.value == GameScreen.PLAYING && !engine.isAwaitingReviveDecision) {
            engine.setPaused(true)
            _hud.value = engine.buildHudSnapshot()
        }
    }

    fun closeSettings() {
        _settingsOpen.value = false
        if (_screen.value == GameScreen.PLAYING && !engine.isAwaitingReviveDecision) {
            engine.setPaused(false)
            _hud.value = engine.buildHudSnapshot()
        }
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        soundPlayer.setAppInForeground(inForeground)
        if (!inForeground && _screen.value == GameScreen.PLAYING && !engine.isAwaitingReviveDecision) {
            engine.setPaused(true)
            _hud.value = engine.buildHudSnapshot()
        }
    }

    fun openDungeons() { _screen.value = GameScreen.DUNGEONS }
    fun openCharacter() { _screen.value = GameScreen.CHARACTER }
    fun openEquipment() { _screen.value = GameScreen.EQUIPMENT }
    fun openShop() { _screen.value = GameScreen.SHOP }
    fun openQuests() { _screen.value = GameScreen.QUESTS }
    fun openCollection() { _screen.value = GameScreen.COLLECTION }

    fun returnToMenu() {
        _settingsOpen.value = false
        engine.setPaused(true)
        // Exiting match -> strictly cut off Battle SFX and play calm Menu BGM!
        soundPlayer.stopAllBattleSfx()
        soundPlayer.setBgmMode(BgmMode.MENU)
        syncTienLucAndTimestamps()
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
