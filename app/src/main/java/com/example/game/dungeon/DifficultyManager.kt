package com.example.game.dungeon

import androidx.compose.ui.graphics.Color

/**
 * Five Dungeon Difficulty tiers (Section IV.4).
 * Scales gameplay depth (density, speed, elite ratio, enemy special skills, boss phases),
 * NOT just unbounded HP/damage sponges.
 */
enum class DungeonDifficulty(
    val order: Int,
    val displayName: String,
    val badgeColor: Color,
    val hpMultiplier: Float,
    val damageMultiplier: Float,
    val moveSpeedMultiplier: Float,
    val densityMultiplier: Float,
    val attackRateMultiplier: Float,
    val eliteChanceBonus: Float,
    val specialSkillChance: Float,
    val bossSkillCooldownMult: Float,
    val bossPhases: Int,
    val rewardMultiplier: Float,
    val dropBonusChance: Float,
    val qualityShift: Int
) {
    NORMAL(
        order = 0,
        displayName = "Thường",
        badgeColor = Color(0xFF4ADE80),
        hpMultiplier = 1.00f,
        damageMultiplier = 1.00f,
        moveSpeedMultiplier = 1.00f,
        densityMultiplier = 1.00f,
        attackRateMultiplier = 1.00f,
        eliteChanceBonus = 0.00f,
        specialSkillChance = 0.12f,
        bossSkillCooldownMult = 1.00f,
        bossPhases = 1,
        rewardMultiplier = 1.00f,
        dropBonusChance = 0.00f,
        qualityShift = 0
    ),
    HARD(
        order = 1,
        displayName = "Khó",
        badgeColor = Color(0xFF38BDF8),
        hpMultiplier = 1.45f,
        damageMultiplier = 1.25f,
        moveSpeedMultiplier = 1.08f,
        densityMultiplier = 1.18f,
        attackRateMultiplier = 1.12f,
        eliteChanceBonus = 0.04f,
        specialSkillChance = 0.24f,
        bossSkillCooldownMult = 0.88f,
        bossPhases = 2,
        rewardMultiplier = 1.38f,
        dropBonusChance = 0.10f,
        qualityShift = 0
    ),
    NIGHTMARE(
        order = 2,
        displayName = "Ác Mộng",
        badgeColor = Color(0xFFC084FC),
        hpMultiplier = 2.05f,
        damageMultiplier = 1.55f,
        moveSpeedMultiplier = 1.16f,
        densityMultiplier = 1.32f,
        attackRateMultiplier = 1.24f,
        eliteChanceBonus = 0.08f,
        specialSkillChance = 0.36f,
        bossSkillCooldownMult = 0.78f,
        bossPhases = 2,
        rewardMultiplier = 1.85f,
        dropBonusChance = 0.20f,
        qualityShift = 1
    ),
    HELL(
        order = 3,
        displayName = "Địa Ngục",
        badgeColor = Color(0xFFFF9F1C),
        hpMultiplier = 2.80f,
        damageMultiplier = 1.88f,
        moveSpeedMultiplier = 1.24f,
        densityMultiplier = 1.46f,
        attackRateMultiplier = 1.36f,
        eliteChanceBonus = 0.12f,
        specialSkillChance = 0.48f,
        bossSkillCooldownMult = 0.68f,
        bossPhases = 3,
        rewardMultiplier = 2.45f,
        dropBonusChance = 0.32f,
        qualityShift = 1
    ),
    CHALLENGE(
        order = 4,
        displayName = "Thử Thách",
        badgeColor = Color(0xFFFF3855),
        hpMultiplier = 3.65f,
        damageMultiplier = 2.20f,
        moveSpeedMultiplier = 1.32f,
        densityMultiplier = 1.58f,
        attackRateMultiplier = 1.48f,
        eliteChanceBonus = 0.16f,
        specialSkillChance = 0.60f,
        bossSkillCooldownMult = 0.58f,
        bossPhases = 3,
        rewardMultiplier = 3.20f,
        dropBonusChance = 0.45f,
        qualityShift = 2
    );

    fun previousDifficulty(): DungeonDifficulty? =
        entries.firstOrNull { it.order == order - 1 }

    fun nextDifficulty(): DungeonDifficulty? =
        entries.firstOrNull { it.order == order + 1 }

    companion object {
        fun fromNameOrDefault(raw: String?): DungeonDifficulty =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

/**
 * Bounded per-dungeon & per-difficulty scaling calculator.
 * Prevents runaway exponential scaling on high tiers while keeping late dungeons tense.
 */
object DifficultyManager {

    data class EffectiveScaling(
        val hpMult: Float,
        val dmgMult: Float,
        val speedMult: Float,
        val densityMult: Float,
        val attackRateMult: Float,
        val eliteChanceBonus: Float,
        val specialSkillChance: Float,
        val bossSkillCooldownSec: Float,
        val bossPhases: Int,
        val rewardMult: Float
    )

    fun computeScaling(dungeon: DungeonConfig, difficulty: DungeonDifficulty): EffectiveScaling {
        val dungeonTier = (dungeon.index - 1).coerceAtLeast(0)
        // Bounded progressive dungeon scaling (capped safely so gear progression stays meaningful)
        val dungeonHp = (1.0f + dungeonTier * 0.55f).coerceAtMost(3.4f)
        val dungeonDmg = (1.0f + dungeonTier * 0.28f).coerceAtMost(2.2f)
        val dungeonSpd = (1.0f + dungeonTier * 0.05f).coerceAtMost(1.25f)

        return EffectiveScaling(
            hpMult = (dungeonHp * difficulty.hpMultiplier).coerceAtMost(12.5f),
            dmgMult = (dungeonDmg * difficulty.damageMultiplier).coerceAtMost(4.8f),
            speedMult = (dungeonSpd * difficulty.moveSpeedMultiplier).coerceAtMost(1.55f),
            densityMult = difficulty.densityMultiplier.coerceAtMost(1.65f),
            attackRateMult = difficulty.attackRateMultiplier.coerceAtMost(1.55f),
            eliteChanceBonus = difficulty.eliteChanceBonus,
            specialSkillChance = (difficulty.specialSkillChance + dungeonTier * 0.04f).coerceAtMost(0.72f),
            bossSkillCooldownSec = (3.8f * difficulty.bossSkillCooldownMult).coerceAtLeast(1.85f),
            bossPhases = difficulty.bossPhases,
            rewardMult = (1.0f + dungeonTier * 0.45f) * difficulty.rewardMultiplier
        )
    }
}
