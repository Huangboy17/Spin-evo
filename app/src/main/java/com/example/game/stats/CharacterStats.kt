package com.example.game.stats

import com.example.game.data.PassiveId
import com.example.game.data.PassiveRegistry
import kotlin.math.max

/**
 * Centralized Stat Manager (equivalent to CharacterStats.gd).
 * Always recomputes every stat deterministically from Lv1 base stats + current Passive levels.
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
        const val BASE_CRIT_RATE = 0.05f
        const val MAX_CRIT_RATE = 1.00f
        const val BASE_CRIT_DAMAGE = 1.50f
        const val BASE_EXP_MAGNET_RADIUS = 80f
        const val BASE_PROJECTILE_SPEED_MULT = 1.0f
        const val BASE_EXP_GAIN_MULT = 1.0f
        const val BASE_HP_REGEN_PER_SEC = 0f
    }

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

    fun resetToBase() {
        characterLevel = 1
        phaGioiTier = 0
        maxHp = BASE_MAX_HP
        currentHp = BASE_MAX_HP
        armor = BASE_ARMOR
        moveSpeedMultiplier = 1.0f
        moveSpeed = BASE_MOVE_SPEED
        damageMultiplier = BASE_DAMAGE_MULT
        areaMultiplier = BASE_AREA_MULT
        cooldownReduction = BASE_CDR
        critRate = BASE_CRIT_RATE
        critDamage = BASE_CRIT_DAMAGE
        expMagnetRadius = BASE_EXP_MAGNET_RADIUS
        projectileSpeedMultiplier = BASE_PROJECTILE_SPEED_MULT
        hpRegenPerSec = BASE_HP_REGEN_PER_SEC
        expGainMultiplier = BASE_EXP_GAIN_MULT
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

        cooldownReduction = (BASE_CDR + PassiveRegistry.cdrBonus(cdrLv)).coerceIn(0f, MAX_CDR)
        moveSpeedMultiplier = 1.0f + PassiveRegistry.moveSpeedBonus(speedLv)
        moveSpeed = BASE_MOVE_SPEED * moveSpeedMultiplier
        areaMultiplier = BASE_AREA_MULT + PassiveRegistry.areaBonus(areaLv)
        damageMultiplier = BASE_DAMAGE_MULT + PassiveRegistry.damageBonus(dmgLv) + phaGioiBonus
        projectileSpeedMultiplier = BASE_PROJECTILE_SPEED_MULT + PassiveRegistry.projectileSpeedBonus(projSpdLv)
        critRate = (BASE_CRIT_RATE + PassiveRegistry.critRateBonus(critLv)).coerceIn(0f, MAX_CRIT_RATE)
        critDamage = BASE_CRIT_DAMAGE
        armor = BASE_ARMOR + PassiveRegistry.armorBonus(armorHpLv)
        maxHp = BASE_MAX_HP * (1.0f + PassiveRegistry.maxHpPercentBonus(armorHpLv) + phaGioiBonus)
        expMagnetRadius = BASE_EXP_MAGNET_RADIUS * (1.0f + PassiveRegistry.expMagnetBonus(magnetLv))
        hpRegenPerSec = BASE_HP_REGEN_PER_SEC + PassiveRegistry.hpRegenPerSec(regenLv)
        expGainMultiplier = BASE_EXP_GAIN_MULT + PassiveRegistry.expGainBonus(expLv)

        val hpGain = (maxHp - previousMaxHp).coerceAtLeast(0f)
        currentHp = (currentHp + hpGain).coerceIn(0f, maxHp)
    }

    // Standard Combat Formulas
    fun finalDamage(baseDamage: Float): Float = baseDamage * damageMultiplier

    fun finalArea(baseArea: Float): Float = baseArea * areaMultiplier

    fun finalCooldown(baseCooldown: Float): Float = baseCooldown * (1f - cooldownReduction)

    fun finalMoveSpeed(): Float = BASE_MOVE_SPEED * moveSpeedMultiplier

    fun finalProjectileSpeed(baseSpeed: Float): Float = baseSpeed * projectileSpeedMultiplier

    /**
     * Armor reduces incoming damage by a flat amount, with a strict minimum of 1 damage per hit.
     */
    fun calculateDamageTaken(rawDamage: Float): Float = max(1f, rawDamage - armor)

    fun applyDamage(rawDamage: Float): Float {
        val actual = calculateDamageTaken(rawDamage)
        currentHp = (currentHp - actual).coerceAtLeast(0f)
        return actual
    }

    fun heal(amount: Float): Float {
        if (amount <= 0f || currentHp <= 0f) return 0f
        val before = currentHp
        currentHp = (currentHp + amount).coerceAtMost(maxHp)
        return currentHp - before
    }

    fun healPercent(percent: Float): Float = heal(maxHp * percent)

    fun setCurrentHpForTest(hp: Float) {
        currentHp = hp.coerceIn(0f, maxHp)
    }
}
