package com.example.game.meta

import com.example.game.data.WeaponId
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Meta stat bundle computed ONCE from Account Level + Equipped Main Weapon + Equipped Accessories.
 * Passed into CharacterStats.setMetaBonuses(...) so stats are NEVER double-stacked.
 */
data class MetaStatBonuses(
    val stats: StatBonusBlock = StatBonusBlock.ZERO,
    val activeEffects: Set<EquipmentSpecialEffect> = emptySet(),
    val startingWeaponId: WeaponId = WeaponId.THANH_PHONG_KIEM,
    val startingWeaponQuality: ItemQuality = ItemQuality.COMMON,
    val startingWeaponEnhance: Int = 0
) {
    companion object {
        val EMPTY = MetaStatBonuses()
    }
}

data class AccountMilestoneUnlock(
    val requiredLevel: Int,
    val title: String,
    val description: String,
    val rewardLinhThach: Int
)

/**
 * Account-level progression (Lv 1..100, extensible), strictly independent from in-run Level.
 * Account Level primarily unlocks dungeons, difficulties, shop tiers, and modest baseline stats.
 */
object AccountProgressionManager {
    const val MAX_ACCOUNT_LEVEL = 100

    val milestones: List<AccountMilestoneUnlock> = listOf(
        AccountMilestoneUnlock(1, "Cổ Trấn Hoang Tàn", "Mở khóa Phó Bản 1 & Cường Hóa Trang Bị.", 0),
        AccountMilestoneUnlock(3, "Tàng Bảo Các Sơ Cấp", "Mở khóa Trang Sức Hiếm trong Shop.", 120),
        AccountMilestoneUnlock(4, "U Minh Trúc Lâm", "Mở khóa Phó Bản 2 (U Minh Trúc Lâm).", 160),
        AccountMilestoneUnlock(6, "Vũ Khí Sử Thi", "Mở khóa Vũ Khí Sử Thi trong Shop & Nhiệm vụ cao cấp.", 240),
        AccountMilestoneUnlock(9, "Liệt Diệm Sơn", "Mở khóa Phó Bản 3 (Liệt Diệm Sơn).", 320),
        AccountMilestoneUnlock(12, "Bí Cảnh Cường Hóa", "Mở khóa nguyên liệu Thần Tinh Thạch trong Shop.", 420),
        AccountMilestoneUnlock(16, "Hàn Băng Cấm Địa", "Mở khóa Phó Bản 4 (Hàn Băng Cấm Địa).", 550),
        AccountMilestoneUnlock(25, "Thiên Ma Cổ Giới", "Mở khóa Phó Bản 5 (Thiên Ma Cổ Giới) & Trang bị Huyền Thoại.", 800),
        AccountMilestoneUnlock(40, "Tiên Đế Chi Lộ", "Thưởng mốc Tiên Đế +1500 Linh Thạch.", 1500),
        AccountMilestoneUnlock(60, "Hỗn Độn Đạo Quân", "Thưởng mốc Đạo Quân +2500 Linh Thạch.", 2500),
        AccountMilestoneUnlock(100, "Vô Cực Chí Tôn", "Đạt đỉnh cao Level Tài Khoản +5000 Linh Thạch.", 5000)
    )

    fun expRequiredForLevel(level: Int): Int {
        val lv = level.coerceIn(1, MAX_ACCOUNT_LEVEL)
        return (120.0 + 55.0 * (lv - 1).toDouble().pow(1.42)).roundToInt()
    }

    /**
     * Modest account-level stats so power comes primarily from equipment, build choices, and player skill.
     */
    fun baselineStatsForAccountLevel(level: Int): StatBonusBlock {
        val steps = (level.coerceIn(1, MAX_ACCOUNT_LEVEL) - 1)
        return StatBonusBlock(
            flatHp = (steps * 1.8f).coerceAtMost(120f),
            damagePercent = (steps * 0.005f).coerceAtMost(0.30f),
            armor = (steps / 10).toFloat().coerceAtMost(6f),
            critRate = (steps * 0.001f).coerceAtMost(0.05f),
            expGainPercent = (steps * 0.002f).coerceAtMost(0.12f)
        )
    }

    data class LevelUpOutcome(
        val newLevel: Int,
        val newExp: Int,
        val levelsGained: Int,
        val milestoneLinhThachBonus: Int,
        val unlockedTitles: List<String>
    )

    fun applyAccountExp(currentLevel: Int, currentExp: Int, gainedExp: Int): LevelUpOutcome {
        if (gainedExp <= 0) {
            return LevelUpOutcome(currentLevel, currentExp, 0, 0, emptyList())
        }
        var lv = currentLevel.coerceAtLeast(1)
        var exp = (currentExp + gainedExp).coerceAtLeast(0)
        var gainedLevels = 0
        var bonusGold = 0
        val unlocked = mutableListOf<String>()

        while (lv < MAX_ACCOUNT_LEVEL && exp >= expRequiredForLevel(lv)) {
            exp -= expRequiredForLevel(lv)
            lv++
            gainedLevels++
            bonusGold += 25 + lv * 5
            milestones.firstOrNull { it.requiredLevel == lv }?.let { ms ->
                bonusGold += ms.rewardLinhThach
                unlocked.add(ms.title)
            }
        }
        return LevelUpOutcome(lv, exp, gainedLevels, bonusGold, unlocked)
    }
}

/**
 * Unified Account + Equipment stat aggregator with strict anti-duplicate-effect caps & Combat Power.
 */
object AccountStatsManager {

    // Global meta safety caps so out-of-run gear can NEVER make the player immortal or infinite-DPS
    const val META_MAX_DAMAGE_PERCENT = 1.40f
    const val META_MAX_HP_FLAT = 260f
    const val META_MAX_HP_PERCENT = 0.60f
    const val META_MAX_ARMOR = 18f
    const val META_MAX_CRIT_RATE = 0.30f
    const val META_MAX_CRIT_DAMAGE = 0.85f
    const val META_MAX_CDR = 0.22f
    const val META_MAX_AREA_PERCENT = 0.45f
    const val META_MAX_PROJ_SPEED_PERCENT = 0.50f
    const val META_MAX_MOVE_SPEED_PERCENT = 0.35f
    const val META_MAX_REGEN = 4.5f
    const val META_MAX_MAGNET_PERCENT = 0.70f
    const val META_MAX_EXP_GAIN_PERCENT = 0.45f

    fun computeMetaBonuses(
        accountLevel: Int,
        equippedWeapon: EquipmentInstance?,
        equippedAccessories: Map<EquipmentSlot, EquipmentInstance>
    ): MetaStatBonuses {
        var total = AccountProgressionManager.baselineStatsForAccountLevel(accountLevel)
        val effects = linkedSetOf<EquipmentSpecialEffect>()
        val seenEffectTemplates = hashSetOf<String>()

        if (equippedWeapon != null) {
            total += equippedWeapon.computeStats()
            val eff = equippedWeapon.effectiveSpecialEffect()
            if (eff != EquipmentSpecialEffect.NONE) {
                effects.add(eff)
            }
        }

        // Aggregate equipped accessories (prevent stacking identical special effect twice via two same rings!)
        for ((slot, item) in equippedAccessories) {
            if (!slot.isAccessory) continue
            total += item.computeStats()
            val eff = item.effectiveSpecialEffect()
            if (eff != EquipmentSpecialEffect.NONE && seenEffectTemplates.add(item.templateId)) {
                effects.add(eff)
            }
        }

        // Apply passive equipment effects that grant small bounded stat bonuses (once per effect!)
        if (EquipmentSpecialEffect.RING_CRIT_FURY in effects) {
            total += StatBonusBlock(critDamage = 0.10f)
        }
        if (EquipmentSpecialEffect.BRACELET_SWIFT in effects) {
            total += StatBonusBlock(areaPercent = 0.05f, projectileSpeedPercent = 0.05f)
        }

        val clamped = StatBonusBlock(
            flatHp = total.flatHp.coerceIn(0f, META_MAX_HP_FLAT),
            hpPercent = total.hpPercent.coerceIn(0f, META_MAX_HP_PERCENT),
            damagePercent = total.damagePercent.coerceIn(0f, META_MAX_DAMAGE_PERCENT),
            armor = total.armor.coerceIn(0f, META_MAX_ARMOR),
            moveSpeedPercent = total.moveSpeedPercent.coerceIn(0f, META_MAX_MOVE_SPEED_PERCENT),
            critRate = total.critRate.coerceIn(0f, META_MAX_CRIT_RATE),
            critDamage = total.critDamage.coerceIn(0f, META_MAX_CRIT_DAMAGE),
            cdr = total.cdr.coerceIn(0f, META_MAX_CDR),
            areaPercent = total.areaPercent.coerceIn(0f, META_MAX_AREA_PERCENT),
            projectileSpeedPercent = total.projectileSpeedPercent.coerceIn(0f, META_MAX_PROJ_SPEED_PERCENT),
            expGainPercent = total.expGainPercent.coerceIn(0f, META_MAX_EXP_GAIN_PERCENT),
            magnetPercent = total.magnetPercent.coerceIn(0f, META_MAX_MAGNET_PERCENT),
            hpRegenPerSec = total.hpRegenPerSec.coerceIn(0f, META_MAX_REGEN)
        )

        return MetaStatBonuses(
            stats = clamped,
            activeEffects = effects,
            startingWeaponId = equippedWeapon?.weaponId ?: WeaponId.THANH_PHONG_KIEM,
            startingWeaponQuality = equippedWeapon?.quality ?: ItemQuality.COMMON,
            startingWeaponEnhance = equippedWeapon?.enhanceLevel ?: 0
        )
    }

    /** Readable Combat Power score for Character & Equipment comparison screens. */
    fun computeCombatPower(meta: MetaStatBonuses, accountLevel: Int): Int {
        val s = meta.stats
        val score = 100f +
            accountLevel * 12f +
            s.flatHp * 1.4f +
            s.hpPercent * 240f +
            s.damagePercent * 520f +
            s.armor * 22f +
            s.critRate * 650f +
            s.critDamage * 260f +
            s.cdr * 580f +
            s.areaPercent * 220f +
            s.projectileSpeedPercent * 140f +
            s.moveSpeedPercent * 180f +
            s.hpRegenPerSec * 40f +
            meta.activeEffects.size * 65f
        return score.roundToInt()
    }
}
