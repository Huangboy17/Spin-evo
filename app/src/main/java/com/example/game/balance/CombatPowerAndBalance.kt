package com.example.game.balance

import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.MountTier
import com.example.game.cultivation.SpiritPetTier
import com.example.game.cultivation.SpiritRootId
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.TuViProgressionConfig
import com.example.game.cultivation.WingHaloTier
import com.example.game.data.WeaponId
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.meta.MetaStatBonuses
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Unified Battle Speed options (Section IV: 1x -> 1.5x -> 2x -> 1x).
 * Drives safe sub-stepped simulation inside GameEngine so collisions, cooldowns,
 * Boss mechanics, and rewards remain 100% deterministic at every speed.
 */
enum class BattleSpeedOption(val multiplier: Float, val label: String) {
    X1(1.0f, "1x"),
    X1_5(1.5f, "1.5x"),
    X2(2.0f, "2x");

    fun next(): BattleSpeedOption = when (this) {
        X1 -> X1_5
        X1_5 -> X2
        X2 -> X1
    }
}

/**
 * Breakdown of a player's Unified Combat Power (Single Source of Truth across Showcase,
 * Dungeons, Leaderboard, Equipment Comparison, and Live Combat PowerRatio scaling).
 */
data class CombatPowerBreakdown(
    val fromTuViAndRealm: Int,
    val fromStatsAndGear: Int,
    val fromMount: Int,
    val fromWingHalo: Int,
    val fromSpiritPet: Int,
    val fromArtifactAndDharma: Int,
    val fromSpiritRoots: Int
) {
    val totalPower: Int
        get() = fromTuViAndRealm + fromStatsAndGear + fromMount + fromWingHalo +
            fromSpiritPet + fromArtifactAndDharma + fromSpiritRoots
}

/**
 * Per-Dungeon Combat Power thresholds (Section 1.5), scaled cleanly by Difficulty.
 */
data class DungeonPowerRequirement(
    val dungeonId: String,
    val baseMinPower: Int,
    val baseRecommendedPower: Int,
    val baseComfortablePower: Int
) {
    fun minFor(difficulty: DungeonDifficulty): Int =
        (baseMinPower * difficultyPowerMultiplier(difficulty)).roundToInt()

    fun recommendedFor(difficulty: DungeonDifficulty): Int =
        (baseRecommendedPower * difficultyPowerMultiplier(difficulty)).roundToInt()

    fun comfortableFor(difficulty: DungeonDifficulty): Int =
        (baseComfortablePower * difficultyPowerMultiplier(difficulty)).roundToInt()

    companion object {
        fun difficultyPowerMultiplier(difficulty: DungeonDifficulty): Float = when (difficulty) {
            DungeonDifficulty.NORMAL -> 1.00f
            DungeonDifficulty.HARD -> 1.35f
            DungeonDifficulty.NIGHTMARE -> 1.75f
            DungeonDifficulty.HELL -> 2.25f
            DungeonDifficulty.CHALLENGE -> 2.85f
        }
    }
}

enum class PowerReadinessTier(val label: String) {
    BELOW_MINIMUM("Thiếu Chiến Lực"),
    CHALLENGING("Khó Khăn"),
    BALANCED("Cân Bằng"),
    DOMINANT("Vượt Trội")
}

/**
 * Unified Combat Power & Weapon Balance Engine (Section 1.2 – 1.8).
 *
 * Guarantees:
 * - Zero circular calculation between Combat Power and live Weapon Damage.
 * - All player progression systems (Tu Vi, 6 Gear Slots, Mount, Wing/Halo, Pet,
 *   Artifact, Dharma, 8 Spirit Roots) contribute transparently to Combat Power AND real combat stats.
 * - Lv5 God-Tier Weapons remain exciting & unique, but NEVER bypass Combat Power progression!
 */
object CombatPowerManager {

    val dungeonRequirements: Map<String, DungeonPowerRequirement> = mapOf(
        "dungeon_1" to DungeonPowerRequirement("dungeon_1", baseMinPower = 0, baseRecommendedPower = 550, baseComfortablePower = 850),
        "dungeon_2" to DungeonPowerRequirement("dungeon_2", baseMinPower = 950, baseRecommendedPower = 1650, baseComfortablePower = 2400),
        "dungeon_3" to DungeonPowerRequirement("dungeon_3", baseMinPower = 2200, baseRecommendedPower = 3600, baseComfortablePower = 5100),
        "dungeon_4" to DungeonPowerRequirement("dungeon_4", baseMinPower = 4400, baseRecommendedPower = 7200, baseComfortablePower = 9800),
        "dungeon_5" to DungeonPowerRequirement("dungeon_5", baseMinPower = 8200, baseRecommendedPower = 13200, baseComfortablePower = 17500)
    )

    fun requirementFor(dungeonId: String): DungeonPowerRequirement =
        dungeonRequirements[dungeonId] ?: dungeonRequirements.getValue("dungeon_1")

    /**
     * Single unified Combat Power formula used everywhere in the app.
     */
    fun computeBreakdown(meta: MetaStatBonuses, levelFallback: Int = meta.tuViLevel): CombatPowerBreakdown {
        val tv = maxOf(meta.tuViLevel, levelFallback).coerceAtLeast(1)
        val majorIdx = TuViProgressionConfig.resolveRealm(tv).majorRealmIndex
        val s = meta.stats

        // 1. Tu Vi & Major Realm foundation
        val fromTuVi = 120 + tv * 24 + (majorIdx - 1) * 95

        // 2. Equipped 6-slot Gear & computed stat block (strictly reflects real combat impact!)
        val fromGearStats = (
            s.flatHp * 1.9f +
                s.hpPercent * 320f +
                s.damagePercent * 720f +
                s.armor * 28f +
                s.critRate * 820f +
                s.critDamage * 340f +
                s.cdr * 740f +
                s.areaPercent * 280f +
                s.projectileSpeedPercent * 160f +
                s.moveSpeedPercent * 220f +
                s.hpRegenPerSec * 50f +
                meta.activeEffects.size * 110f +
                meta.startingWeaponQuality.rank * 95f +
                meta.startingWeaponEnhance * 48f
            ).roundToInt()

        // 3. Six Xianxia Pillars
        val fromMount = meta.mountTier.tier * 135 + (meta.contactDamageReduction * 600f).roundToInt()
        val fromWing = meta.wingHaloTier.tier * 155
        val fromPet = meta.spiritPetTier.tier * 150
        val artWeight = (meta.equippedArtifact.ordinal + 1) * 90
        val dharmaWeight = (meta.equippedDharma.ordinal + 1) * 110

        // 4. 8 Spirit Roots (Ngũ Hành & Dị Linh Căn)
        val totalRootLevels = meta.spiritRoots.values.sum().coerceAtMost(160)
        val fromRoots = totalRootLevels * 42

        return CombatPowerBreakdown(
            fromTuViAndRealm = fromTuVi,
            fromStatsAndGear = fromGearStats,
            fromMount = fromMount,
            fromWingHalo = fromWing,
            fromSpiritPet = fromPet,
            fromArtifactAndDharma = artWeight + dharmaWeight,
            fromSpiritRoots = fromRoots
        )
    }

    fun computeTotalPower(meta: MetaStatBonuses, levelFallback: Int = meta.tuViLevel): Int =
        computeBreakdown(meta, levelFallback).totalPower

    fun evaluateReadiness(
        characterPower: Int,
        dungeonId: String,
        difficulty: DungeonDifficulty
    ): PowerReadinessTier {
        val req = requirementFor(dungeonId)
        val minP = req.minFor(difficulty)
        val recP = req.recommendedFor(difficulty)
        val comfP = req.comfortableFor(difficulty)
        return when {
            characterPower < minP -> PowerReadinessTier.BELOW_MINIMUM
            characterPower < recP -> PowerReadinessTier.CHALLENGING
            characterPower < comfP -> PowerReadinessTier.BALANCED
            else -> PowerReadinessTier.DOMINANT
        }
    }

    /**
     * Bounded, non-linear CharacterPowerMultiplier applied inside combat damage calculations:
     * - Under-powered (PowerRatio < 1.0): smoothly scales down toward 0.45x so a single Lv5 weapon
     *   cannot bypass dungeon progression when the player lacks Combat Power!
     * - At Recommended CP (PowerRatio == 1.0): exact 1.00x balanced baseline.
     * - Over-powered (PowerRatio > 1.0): logarithmic diminishing returns capped strictly at 1.75x
     *   so high-CP players feel strong without deleting Bosses in 2 seconds!
     */
    fun computeCharacterPowerMultiplier(
        characterPower: Int,
        dungeonId: String,
        difficulty: DungeonDifficulty
    ): Float {
        val recPower = requirementFor(dungeonId).recommendedFor(difficulty).coerceAtLeast(100)
        val ratio = (characterPower.coerceAtLeast(50).toFloat() / recPower.toFloat()).coerceAtLeast(0.10f)
        return if (ratio <= 1.0f) {
            (0.45f + 0.55f * ratio.toDouble().pow(0.85).toFloat()).coerceIn(0.45f, 1.0f)
        } else {
            (1.0f + 0.46f * ln(1.0 + (ratio - 1.0) * 1.35).toFloat()).coerceIn(1.0f, 1.75f)
        }
    }

    /**
     * Paired Passive Synergy multiplier: rewards leveling the paired passive alongside its weapon
     * (+5% per paired passive level, capped at +25%), making builds cohesive instead of raw-stat-stick!
     */
    fun computePairedPassiveSynergy(pairedPassiveLevel: Int): Float =
        1.0f + (pairedPassiveLevel.coerceIn(0, 5) * 0.05f)

    /**
     * Soft diminishing returns on total combined damage multiplier above 3.2x so stacked passives,
     * gear, and buffs never produce infinite Boss-deleting DPS.
     */
    fun applyDamageDiminishingReturns(rawMultiplier: Float): Float {
        if (rawMultiplier <= 3.2f) return rawMultiplier.coerceAtLeast(0.25f)
        val excess = rawMultiplier - 3.2f
        return 3.2f + (excess / (1.0f + excess * 0.42f))
    }
}
