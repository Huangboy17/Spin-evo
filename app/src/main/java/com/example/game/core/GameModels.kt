package com.example.game.core

import androidx.compose.ui.graphics.Color
import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.MountTier
import com.example.game.cultivation.SpiritPetTier
import com.example.game.cultivation.SpiritRootId
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.TienLucManager
import com.example.game.cultivation.WingHaloTier
import com.example.game.data.CultivationRealmRegistry
import com.example.game.data.CultivationRealmState
import com.example.game.data.PassiveData
import com.example.game.data.PassiveId
import com.example.game.data.WeaponData
import com.example.game.data.WeaponId
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonProgressRecord
import com.example.game.dungeon.RunRewardReport
import com.example.game.economy.TransactionRecord
import com.example.game.meta.AccountStatsManager
import com.example.game.meta.EquipmentCatalog
import com.example.game.meta.EquipmentInstance
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.MaterialId
import com.example.game.meta.MetaStatBonuses
import kotlin.math.hypot

data class Vec2(var x: Float = 0f, var y: Float = 0f) {
    fun distanceTo(other: Vec2): Float = hypot(x - other.x, y - other.y)
    fun distanceSqTo(other: Vec2): Float {
        val dx = x - other.x
        val dy = y - other.y
        return dx * dx + dy * dy
    }
    fun length(): Float = hypot(x, y)
    fun copyVec(): Vec2 = Vec2(x, y)
}

enum class CosmeticTier(
    val requiredLevel: Int,
    val title: String,
    val description: String,
    val portraitResName: String
) {
    BASIC(
        1,
        "Luyện Khí Sơ Kỳ",
        "Thanh y đạo bào, búi tóc trâm ngọc cùng linh trận sơ khai.",
        "img_xianxia_disciple"
    ),
    RED_HEADBAND(
        3,
        "Trúc Cơ Cảnh",
        "Đai lụa chu sa tung bay, ấn ký tu tiên khai mở giữa trán.",
        "img_xianxia_disciple"
    ),
    ARMOR_HELMET(
        6,
        "Kim Đan Cảnh",
        "Giáp vai vân văn ánh ngọc, Kim Đan tỏa sáng cùng song linh trận.",
        "img_xianxia_core"
    ),
    ENERGY_CAPE(
        10,
        "Nguyên Anh Cảnh",
        "Áo choàng tinh vân tím-ngọc, Bát Quái Thái Cực xoay chuyển dưới chân.",
        "img_xianxia_soul"
    ),
    GLOW_AURA(
        15,
        "Hóa Thần Cảnh",
        "Đôi mắt linh quang rực sáng, Thần Quang sen vàng tỏa khắp chiến trường.",
        "img_xianxia_immortal"
    ),
    GOLDEN_CROWN(
        20,
        "Tiên Đế Chí Tôn",
        "Kim Liên Vương Miện lơ lửng, hào quang Nhật Nguyệt chấn nhiếp vạn giới.",
        "img_xianxia_immortal"
    );

    companion object {
        fun forLevel(level: Int): CosmeticTier =
            entries.lastOrNull { level >= it.requiredLevel } ?: BASIC

        fun nextLockedForLevel(level: Int): CosmeticTier? =
            entries.firstOrNull { level < it.requiredLevel }
    }
}

enum class PlayerExpression {
    NEUTRAL,
    HAPPY,
    PANIC,
    VICTORY
}

enum class GameScreen {
    MENU,
    PLAYING,
    GAME_OVER,
    COLLECTION,
    DUNGEONS,
    CHARACTER,
    EQUIPMENT,
    SHOP,
    QUESTS
}

enum class ScreenOrientationMode(val displayName: String) {
    LANDSCAPE("Màn hình Ngang"),
    PORTRAIT("Màn hình Dọc");

    companion object {
        fun fromNameOrDefault(raw: String?): ScreenOrientationMode =
            entries.firstOrNull { it.name == raw } ?: LANDSCAPE
    }
}

enum class BgmMode {
    NONE,
    MENU,
    BATTLE
}

/**
 * Visual pairing & evolution readiness status displayed on every Level-Up card (Section 1.5).
 */
enum class PairingEvolutionStatus(val label: String) {
    NONE_OWNED("Chưa hình thành bộ đôi"),
    MISSING_PASSIVE("Cần tìm công pháp ghép cặp"),
    MISSING_WEAPON("Cần tìm vũ khí ghép cặp"),
    BUILDING_PAIR("Đã có bộ đôi • Đang nâng cấp"),
    READY_TO_EVOLVE("ĐỦ ĐIỀU KIỆN TIẾN HÓA!"),
    ALREADY_EVOLVED("CẤP THẦN")
}

/**
 * Roguelike Level-Up card choices generated strictly by UpgradePoolManager.
 */
sealed class UpgradeChoice {
    data class WeaponUpgrade(
        val weapon: WeaponData,
        val currentLevel: Int, // 0 if new weapon
        val nextLevel: Int,
        val effectiveDamage: Int,
        val isEvolution: Boolean,
        val pairedPassive: PassiveData = com.example.game.data.PassiveRegistry.get(weapon.pairedPassiveId),
        val pairedPassiveLevel: Int = 0,
        val pairingStatus: PairingEvolutionStatus = PairingEvolutionStatus.NONE_OWNED,
        val statHighlights: List<String> = emptyList()
    ) : UpgradeChoice()

    data class PassiveUpgrade(
        val passive: PassiveData,
        val currentLevel: Int, // 0 if new passive
        val nextLevel: Int,
        val breakthroughWeapon: WeaponData?, // Non-null ONLY if player ALREADY owns paired weapon!
        val pairedWeapon: WeaponData = com.example.game.data.WeaponRegistry.get(passive.pairedWeaponId),
        val pairedWeaponLevel: Int = 0,
        val pairingStatus: PairingEvolutionStatus = PairingEvolutionStatus.NONE_OWNED
    ) : UpgradeChoice()

    data object Heal30Percent : UpgradeChoice()

    data object BonusScore500 : UpgradeChoice()
}

/**
 * Result of opening a Golden Treasure Chest (Priority 1 Evolution -> Priority 2 Upgrade / Bonus).
 */
sealed class ChestReward {
    data class GodTierEvolution(
        val weapon: WeaponData
    ) : ChestReward()

    data class WeaponLevelUp(
        val weapon: WeaponData,
        val newLevel: Int
    ) : ChestReward()

    data class PassiveLevelUp(
        val passive: PassiveData,
        val newLevel: Int
    ) : ChestReward()

    data class BonusExp(
        val expAmount: Int
    ) : ChestReward()

    data class BonusHeal(
        val healAmount: Int
    ) : ChestReward()
}

data class EvolutionBannerEvent(
    val weapon: WeaponData,
    val remainingSec: Float,
    val totalSec: Float = 2.6f
)

data class WeaponSlotUi(
    val id: WeaponId,
    val name: String,
    val shortCode: String,
    val level: Int,
    val isEvolved: Boolean,
    val color: Color
)

data class PassiveSlotUi(
    val id: PassiveId,
    val name: String,
    val shortCode: String,
    val level: Int,
    val color: Color
)

data class BossHudUi(
    val name: String,
    val currentHp: Float,
    val maxHp: Float
)

data class StatsSummaryUi(
    val maxHp: Int = 100,
    val armor: Int = 0,
    val moveSpeed: Int = 200,
    val damagePercent: Int = 100,
    val areaPercent: Int = 100,
    val cdrPercent: Int = 0,
    val critRatePercent: Int = 5,
    val magnetRadius: Int = 80,
    val regenPerSec: Int = 0,
    val expGainPercent: Int = 100,
    val phaGioiTier: Int = 0
)

data class HudSnapshot(
    val level: Int = 1,
    val exp: Int = 0,
    val expToNext: Int = GameConfig.expRequiredForNextLevel(1),
    val currentHp: Float = 100f,
    val maxHp: Float = 100f,
    val kills: Int = 0,
    val score: Int = 0,
    val wave: Int = 1,
    val survivalTimeSec: Float = 0f,
    val weaponSlots: List<WeaponSlotUi> = emptyList(),
    val passiveSlots: List<PassiveSlotUi> = emptyList(),
    val currentCosmetic: CosmeticTier = CosmeticTier.BASIC,
    val realmState: CultivationRealmState = CultivationRealmRegistry.forLevel(1),
    val bossHud: BossHudUi? = null,
    val bannerText: String? = null,
    val activeLevelUpChoices: List<UpgradeChoice>? = null,
    val pendingLevelUpCount: Int = 0,
    val activeChestReward: ChestReward? = null,
    val activeEvolutionBanner: EvolutionBannerEvent? = null,
    val statsSummary: StatsSummaryUi = StatsSummaryUi(),
    val isPaused: Boolean = false,
    val dungeonName: String = "Cổ Trấn Hoang Tàn",
    val difficultyName: String = "Thường",
    val stageNumber: Int = 1,
    val stageLabel: String = "Giai đoạn 1: Khởi Đầu",
    val bossCountdownSec: Float = 0f,
    val runLinhThachEarned: Int = 0,
    val awaitingRevive: Boolean = false,
    val revivesUsed: Int = 0,
    val revivesRemaining: Int = GameConfig.MAX_REVIVES_PER_RUN,
    val nextReviveCostLinhThach: Int? = GameConfig.reviveCostLinhThach(0),
    // --- Active Xianxia Combat Pillars (Chí Bảo & Pháp Tướng Thiên Địa) ---
    val artifactId: SupremeArtifactId = SupremeArtifactId.DONG_HOANG_CHUNG,
    val artifactCooldownSec: Float = 0f,
    val artifactMaxCooldownSec: Float = SupremeArtifactId.DONG_HOANG_CHUNG.cooldownSec,
    val dharmaId: DharmaFormId = DharmaFormId.KIEM_TIEN_PHAP_TUONG,
    val daoVanProgress: Float = 0f,
    val dharmaActiveRemainingSec: Float = 0f,
    val battleSpeed: com.example.game.balance.BattleSpeedOption = com.example.game.balance.BattleSpeedOption.X1
)

data class MatchSummary(
    val survivalTimeSec: Float,
    val waveReached: Int,
    val kills: Int,
    val score: Int,
    val highestLevel: Int,
    val realmTitle: String = CultivationRealmRegistry.forLevel(highestLevel).fullDisplayName,
    val strongestWeaponLabel: String,
    val strongestWeaponLevel: Int,
    val evolvedCount: Int,
    val isNewRecord: Boolean,
    val runId: String = "",
    val victory: Boolean = false,
    val dungeonId: String = "dungeon_1",
    val dungeonName: String = "Cổ Trấn Hoang Tàn",
    val difficulty: DungeonDifficulty = DungeonDifficulty.NORMAL,
    val elitesKilled: Int = 0,
    val bossesDefeated: Int = 0,
    val bonusLinhThachPickedUp: Int = 0,
    val rewardReport: RunRewardReport? = null,
    val nonSummonKills: Int = kills,
    val revivesUsedInRun: Int = 0
)

data class SaveProfile(
    val bestSurvivalSec: Float = 0f,
    val bestWave: Int = 1,
    val bestScore: Int = 0,
    val gamesPlayed: Int = 0,
    val totalKills: Int = 0,
    val highestLevel: Int = 1,
    val highestWeaponLevel: Int = 1,
    val highestWeaponLabel: String = "Thanh Phong Kiếm Lv1",
    val soundEnabled: Boolean = true,
    val bgmVolume: Float = 0.65f,
    val sfxVolume: Float = 0.85f,
    val weaponVfxAlpha: Float = 1.0f,
    val orientationMode: ScreenOrientationMode = ScreenOrientationMode.LANDSCAPE,
    val unlockedAchievements: Set<String> = emptySet(),
    // --- Schema v3 Persistent Account & Meta Progression Data ---
    val accountName: String = "Kiếm Tu Đệ Tử",
    val accountLevel: Int = 1,
    val accountExp: Int = 0,
    val linhThach: Int = 150,
    val tienNgoc: Int = 0,
    val earnedTienNgocTotal: Int = 0,
    val purchasedTienNgocTotal: Int = 0,
    val bossesDefeatedTotal: Int = 0,
    val selectedDungeonId: String = "dungeon_1",
    val selectedDifficulty: DungeonDifficulty = DungeonDifficulty.NORMAL,
    val materials: Map<MaterialId, Int> = mapOf(MaterialId.ENHANCE_STONE to 6),
    val inventory: List<EquipmentInstance> = listOf(EquipmentCatalog.createStarterWeapon()),
    val equippedWeaponUid: String? = "starter_wp_sword",
    val equippedAccessories: Map<EquipmentSlot, String> = emptyMap(),
    val dungeonRecords: Map<String, DungeonProgressRecord> = emptyMap(),
    val claimedQuestIds: Set<String> = emptySet(),
    val unlockedCosmetics: Set<String> = emptySet(),
    val equippedCosmeticId: String? = null,
    val transactionHistory: List<TransactionRecord> = emptyList(),
    val claimedRunIds: Set<String> = emptySet(),
    // --- Schema v4 Pure Xianxia Cultivation System (40 Realms Tu Vi, Tiên Lực, 6 Pillars, 8 Roots, AFK) ---
    val tuViLevel: Int = 1,
    val tuViExp: Int = 0,
    val tribulationPity: Int = 0,
    val tienLuc: Int = TienLucManager.BASE_MAX_TIEN_LUC,
    val lastTienLucRegenMs: Long = 0L,
    val lastDailyTienLucDay: Long = 0L,
    val linhDan: Int = 3,
    val tienTinh: Int = 2,
    val linhThao: Int = 12,
    val gearShards: Int = 0,
    val mountTier: Int = 1,
    val wingHaloTier: Int = 1,
    val spiritPetTier: Int = 1,
    val equippedArtifact: SupremeArtifactId = SupremeArtifactId.DONG_HOANG_CHUNG,
    val equippedDharma: DharmaFormId = DharmaFormId.KIEM_TIEN_PHAP_TUONG,
    val spiritRoots: Map<SpiritRootId, Int> = emptyMap(),
    val firstClearDungeonIds: Set<String> = emptySet(),
    val lastAfkClaimMs: Long = 0L,
    val highestObservedTimeMs: Long = 0L
) {
    fun resolveEquippedWeapon(): EquipmentInstance {
        val byUid = equippedWeaponUid?.let { uid -> inventory.firstOrNull { it.uid == uid && it.slot == EquipmentSlot.WEAPON } }
        return byUid
            ?: inventory.firstOrNull { it.slot == EquipmentSlot.WEAPON }
            ?: EquipmentCatalog.createStarterWeapon()
    }

    fun resolveEquippedAccessories(): Map<EquipmentSlot, EquipmentInstance> {
        val map = linkedMapOf<EquipmentSlot, EquipmentInstance>()
        for ((slot, uid) in equippedAccessories) {
            if (!slot.isAccessory) continue
            val item = inventory.firstOrNull { it.uid == uid && it.slot == slot }
            if (item != null) map[slot] = item
        }
        return map
    }

    fun computeMetaBonuses(): MetaStatBonuses =
        AccountStatsManager.computeMetaBonuses(
            accountLevel = accountLevel,
            equippedWeapon = resolveEquippedWeapon(),
            equippedAccessories = resolveEquippedAccessories(),
            tuViLevel = tuViLevel,
            mountTier = MountTier.forTier(mountTier),
            wingHaloTier = WingHaloTier.forTier(wingHaloTier),
            spiritPetTier = SpiritPetTier.forTier(spiritPetTier),
            equippedArtifact = equippedArtifact,
            equippedDharma = equippedDharma,
            spiritRoots = spiritRoots,
            equippedCosmeticId = equippedCosmeticId,
            unlockedCosmetics = unlockedCosmetics
        )
}

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String
) {
    companion object {
        val all: List<AchievementDef> = listOf(
            AchievementDef("first_blood", "Trừ Ma Vệ Đạo", "Tiêu diệt yêu ma đầu tiên trên chiến trường."),
            AchievementDef("survivor_60", "Bản Lĩnh Tu Tiên", "Sinh tồn ít nhất 60 giây trong một trận."),
            AchievementDef("survivor_180", "Bất Tử Kim Thân", "Sinh tồn ít nhất 3 phút trước làn sóng yêu ma."),
            AchievementDef("evo_lv5", "Đột Phá Cấp Thần", "Tiến hóa thành công một vũ khí lên Cấp Thần Lv5."),
            AchievementDef("slayer_100", "Đồ Ma Kiếm Tiên", "Tiêu diệt tổng cộng 100 yêu ma."),
            AchievementDef("boss_slayer", "Trảm Yêu Trừ Ma Tôn", "Hạ gục một Ma Tôn Boss trong trận."),
            AchievementDef("level_10", "Nguyên Anh Sơ Thành", "Đạt cảnh giới nhân vật Lv10.")
        )
    }
}
