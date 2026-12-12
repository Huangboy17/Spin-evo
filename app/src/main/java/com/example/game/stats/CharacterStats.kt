package com.example.game.stats

import com.example.game.balance.CombatPowerManager
import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.SpiritRootManager
import com.example.game.data.PassiveId
import com.example.game.data.PassiveRegistry
import com.example.game.data.WeaponId
import com.example.game.data.WeaponRegistry
import com.example.game.meta.EquipmentSpecialEffect
import com.example.game.meta.MetaStatBonuses
import kotlin.math.max

/**
 * Centralized Stat Manager (equivalent to CharacterStats.gd).
 * Deterministically recomputes every stat from Lv1 base stats + Meta bonuses (Account + Equipped Gear)
 * + current In-Run Passive levels + Tier 5 Phá Giới.
 * Guarantees zero duplicate stacking regardless of how many times recalculate() is called.
 */
class CharacterStats {

    companion object {
        const val BASE_MAX_HP = 100f
        const val BASE_ARMOR = 0f
        const val BASE_MOVE_SPEED = 200f
        const val BASE_DAMAGE_MULT = 1.0f
        const val BASE_AREA_MULT = 1.0f
        const val BASE_CDR = 0.0f
        const val MAX_CDR = 0.40f
        const val MAX_TOTAL_CDR = 0.58f
        const val BASE_CRIT_RATE = 0.05f
        const val MAX_CRIT_RATE = 0.90f
        const val BASE_CRIT_DAMAGE = 1.50f
        const val BASE_EXP_MAGNET_RADIUS = 80f
        const val BASE_PROJECTILE_SPEED_MULT = 1.0f
        const val BASE_EXP_GAIN_MULT = 1.0f
        const val BASE_HP_REGEN_PER_SEC = 0f
        const val MAX_TOTAL_MOVE_SPEED_MULT = 2.15f
    }

    private var metaBonuses: MetaStatBonuses = MetaStatBonuses.EMPTY

    val currentMetaBonuses: MetaStatBonuses
        get() = metaBonuses

    val activeEquipmentEffects: Set<EquipmentSpecialEffect>
        get() = metaBonuses.activeEffects

    /** True during 8-second Pháp Tướng Thiên Địa transformation (x3 DMG, x1.5 Area, Invulnerable). */
    var dharmaActive: Boolean = false

    /** Bounded non-circular PowerRatio scaling factor (0.45x..1.75x) from CombatPower vs Dungeon Recommended CP. */
    var dungeonPowerMultiplier: Float = 1.0f

    private var cachedPassiveLevels: Map<PassiveId, Int> = emptyMap()

    var maxHp: Float = BASE_MAX_HP
        private set
    var currentHp: Float = BASE_MAX_HP
        private set
    var armor: Float = BASE_ARMOR
        private set
    var moveSpeedMultiplier: Float = 1.0f
        private set
    var moveSpeed: Float = BASE_MOVE_SPEED
        private set
    var damageMultiplier: Float = BASE_DAMAGE_MULT
        private set
    var areaMultiplier: Float = BASE_AREA_MULT
        private set
    var cooldownReduction: Float = BASE_CDR
        private set
    var critRate: Float = BASE_CRIT_RATE
        private set
    var critDamage: Float = BASE_CRIT_DAMAGE
        private set
    var expMagnetRadius: Float = BASE_EXP_MAGNET_RADIUS
        private set
    var projectileSpeedMultiplier: Float = BASE_PROJECTILE_SPEED_MULT
        private set
    var hpRegenPerSec: Float = BASE_HP_REGEN_PER_SEC
        private set
    var expGainMultiplier: Float = BASE_EXP_GAIN_MULT
        private set
    var characterLevel: Int = 1
        private set
    var phaGioiTier: Int = 0
        private set

    fun resetToBase(bonuses: MetaStatBonuses = MetaStatBonuses.EMPTY) {
        metaBonuses = bonuses
        dharmaActive = false
        dungeonPowerMultiplier = 1.0f
        cachedPassiveLevels = emptyMap()
        characterLevel = 1
        phaGioiTier = 0
        maxHp = BASE_MAX_HP
        currentHp = BASE_MAX_HP
        recalculate(emptyMap())
        currentHp = maxHp
    }

    fun setMetaBonuses(bonuses: MetaStatBonuses, passiveLevels: Map<PassiveId, Int> = emptyMap()) {
        metaBonuses = bonuses
        recalculate(passiveLevels)
    }

    /**
     * Updates the active character level (activating Tier 5 Phá Giới +5% DMG & +5% MaxHP per tier above Lv400)
     * and deterministically recalculates all stats without any duplicate stacking.
     */
    fun syncLevel(level: Int, passiveLevels: Map<PassiveId, Int>) {
        characterLevel = level.coerceAtLeast(1)
        recalculate(passiveLevels)
    }

    /**
     * Deterministically recomputes all stats from base Lv1 values, passive levels, and Tier 5 Phá Giới level.
     * Calling this multiple times with the same inputs produces the exact same stats (no double-stacking).
     * When Max HP increases, currentHp gains the exact Max HP increase delta.
     */
    fun recalculate(passiveLevels: Map<PassiveId, Int>, levelOverride: Int? = null) {
        cachedPassiveLevels = passiveLevels
        if (levelOverride != null) {
            characterLevel = levelOverride.coerceAtLeast(1)
        }
        val previousMaxHp = maxHp
        phaGioiTier = (characterLevel - com.example.game.data.CultivationRealmRegistry.MAX_FINITE_LEVEL).coerceAtLeast(0)
        val phaGioiBonus = phaGioiTier * 0.05f

        val cdrLv = passiveLevels[PassiveId.NGU_KIEM_TAM_PHAP] ?: 0
        val speedLv = passiveLevels[PassiveId.TAT_PHONG_BO] ?: 0
        val areaLv = passiveLevels[PassiveId.CUU_DUONG_THAN_CONG] ?: 0
        val dmgLv = passiveLevels[PassiveId.TU_LINH_QUYET] ?: 0
        val projSpdLv = passiveLevels[PassiveId.LANG_BA_VI_BO] ?: 0
        val critLv = passiveLevels[PassiveId.UNG_NHAN_THUAT] ?: 0
        val armorHpLv = passiveLevels[PassiveId.KIM_CHUNG_TRAO] ?: 0
        val magnetLv = passiveLevels[PassiveId.HAP_TINH_DAI_PHAP] ?: 0
        val regenLv = passiveLevels[PassiveId.HOI_XUAN_CONG] ?: 0
        val expLv = passiveLevels[PassiveId.NGO_DAO_KINH] ?: 0

        val meta = metaBonuses.stats
        val cdrCap = if (meta.cdr > 0f) MAX_TOTAL_CDR else MAX_CDR
        cooldownReduction = (BASE_CDR + PassiveRegistry.cdrBonus(cdrLv) + meta.cdr).coerceIn(0f, cdrCap)
        moveSpeedMultiplier = (1.0f + PassiveRegistry.moveSpeedBonus(speedLv) + meta.moveSpeedPercent)
            .coerceIn(0.6f, MAX_TOTAL_MOVE_SPEED_MULT)
        moveSpeed = BASE_MOVE_SPEED * moveSpeedMultiplier
        areaMultiplier = BASE_AREA_MULT + PassiveRegistry.areaBonus(areaLv) + meta.areaPercent
        damageMultiplier = BASE_DAMAGE_MULT + PassiveRegistry.damageBonus(dmgLv) + meta.damagePercent + phaGioiBonus
        projectileSpeedMultiplier = BASE_PROJECTILE_SPEED_MULT + PassiveRegistry.projectileSpeedBonus(projSpdLv) + meta.projectileSpeedPercent
        critRate = (BASE_CRIT_RATE + PassiveRegistry.critRateBonus(critLv) + meta.critRate).coerceIn(0f, MAX_CRIT_RATE)
        critDamage = BASE_CRIT_DAMAGE + meta.critDamage
        armor = BASE_ARMOR + PassiveRegistry.armorBonus(armorHpLv) + meta.armor
        maxHp = (BASE_MAX_HP + meta.flatHp) * (1.0f + PassiveRegistry.maxHpPercentBonus(armorHpLv) + meta.hpPercent + phaGioiBonus)
        expMagnetRadius = BASE_EXP_MAGNET_RADIUS * (1.0f + PassiveRegistry.expMagnetBonus(magnetLv) + meta.magnetPercent)
        hpRegenPerSec = BASE_HP_REGEN_PER_SEC + PassiveRegistry.hpRegenPerSec(regenLv) + meta.hpRegenPerSec
        expGainMultiplier = BASE_EXP_GAIN_MULT + PassiveRegistry.expGainBonus(expLv) + meta.expGainPercent

        val hpGain = (maxHp - previousMaxHp).coerceAtLeast(0f)
        currentHp = (currentHp + hpGain).coerceIn(0f, maxHp)
    }

    // Standard Combat Formulas
    fun weaponRootMultiplier(weaponId: WeaponId): Float =
        1.0f + SpiritRootManager.weaponElementalDamageBonus(weaponId, metaBonuses.spiritRoots)

    /** Paired Passive synergy bonus (+5% per level of the weapon's paired passive, max +25%). */
    fun weaponSynergyMultiplier(weaponId: WeaponId): Float {
        val pairedId = WeaponRegistry.get(weaponId).pairedPassiveId
        val pairedLv = cachedPassiveLevels[pairedId] ?: 0
        return CombatPowerManager.computePairedPassiveSynergy(pairedLv)
    }

    fun finalDamage(baseDamage: Float): Float {
        val effectiveDmgMult = CombatPowerManager.applyDamageDiminishingReturns(damageMultiplier)
        val dharmaMult = if (dharmaActive) DharmaFormId.DAMAGE_MULTIPLIER else 1.0f
        return baseDamage * effectiveDmgMult * dungeonPowerMultiplier * dharmaMult
    }

    fun finalArea(baseArea: Float): Float {
        val dharmaMult = if (dharmaActive) DharmaFormId.AREA_MULTIPLIER else 1.0f
        return baseArea * areaMultiplier * dharmaMult
    }

    fun finalCooldown(baseCooldown: Float): Float = baseCooldown * (1f - cooldownReduction)

    fun finalMoveSpeed(): Float = BASE_MOVE_SPEED * moveSpeedMultiplier

    fun finalProjectileSpeed(baseSpeed: Float): Float = baseSpeed * projectileSpeedMultiplier

    /**
     * Mount contact DR + Armor reduces incoming damage, with a strict minimum of 1 damage per hit.
     */
    fun calculateDamageTaken(rawDamage: Float): Float {
        val dr = metaBonuses.contactDamageReduction.coerceIn(0f, 0.25f)
        val afterMountDr = rawDamage * (1f - dr)
        return max(1f, afterMountDr - armor)
    }

    fun applyDamage(rawDamage: Float): Float {
        val actual = calculateDamageTaken(rawDamage)
        currentHp = (currentHp - actual).coerceAtLeast(0f)
        return actual
    }

    fun heal(amount: Float): Float {
        if (amount <= 0f || currentHp <= 0f) return 0f
        val effectiveAmount = if (
            EquipmentSpecialEffect.PENDANT_GUARD in activeEquipmentEffects &&
            currentHp < maxHp * 0.35f
        ) {
            amount * 1.40f
        } else {
            amount
        }
        val before = currentHp
        currentHp = (currentHp + effectiveAmount).coerceAtMost(maxHp)
        return currentHp - before
    }

    fun healPercent(percent: Float): Float = heal(maxHp * percent)

    /**
     * Restores a fraction of Max HP specifically for Revive (works when currentHp == 0f).
     * Never exceeds maxHp and never resets stats or passives.
     */
    fun restoreHpFraction(fraction: Float): Float {
        val target = (maxHp * fraction.coerceIn(0.05f, 1.0f)).coerceAtLeast(1f)
        currentHp = target.coerceAtMost(maxHp)
        return currentHp
    }

    fun setCurrentHpForTest(hp: Float) {
        currentHp = hp.coerceIn(0f, maxHp)
    }
}
