package com.example.game.core

import androidx.compose.ui.graphics.Color
import com.example.game.data.CultivationRealmRegistry
import com.example.game.data.CultivationRealmState
import com.example.game.data.PassiveData
import com.example.game.data.PassiveId
import com.example.game.data.WeaponData
import com.example.game.data.WeaponId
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
    COLLECTION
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
        val isEvolution: Boolean
    ) : UpgradeChoice()

    data class PassiveUpgrade(
        val passive: PassiveData,
        val currentLevel: Int, // 0 if new passive
        val nextLevel: Int,
        val breakthroughWeapon: WeaponData? // Non-null ONLY if player ALREADY owns paired weapon!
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
    val isPaused: Boolean = false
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
    val isNewRecord: Boolean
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
    val unlockedAchievements: Set<String> = emptySet()
)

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
