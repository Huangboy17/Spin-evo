package com.example.game.dungeon

import com.example.game.cultivation.TuViBreakdown
import com.example.game.meta.EquipmentCatalog
import com.example.game.meta.EquipmentInstance
import com.example.game.meta.ItemQuality
import com.example.game.meta.MaterialId
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Per-dungeon persistent player record stored in SaveProfile.
 */
data class DungeonProgressRecord(
    val dungeonId: String,
    val highestClearedDifficultyOrder: Int = -1, // -1 = not cleared yet; 0=NORMAL .. 4=CHALLENGE
    val bestSurvivalSec: Float = 0f,
    val bestClearTimeSec: Float = 0f,
    val clearCount: Int = 0
) {
    fun hasCleared(difficulty: DungeonDifficulty): Boolean =
        highestClearedDifficultyOrder >= difficulty.order
}

/**
 * Concrete reward payload calculated once when a dungeon run concludes (Victory or Defeat).
 */
data class RunRewardReport(
    val victory: Boolean,
    val dungeonId: String,
    val dungeonName: String,
    val difficulty: DungeonDifficulty,
    val accountExpGained: Int,
    val linhThachGained: Int,
    val materialsGained: Map<MaterialId, Int>,
    val droppedEquipment: List<EquipmentInstance>,
    val unlockedNextDifficulty: DungeonDifficulty? = null,
    val unlockedNextDungeonName: String? = null,
    val accountLevelsGained: Int = 0,
    val accountLevelAfter: Int = 1,
    val unlockedMilestones: List<String> = emptyList(),
    val newAchievements: List<String> = emptyList(),
    // --- Permanent Xianxia Tu Vi & First-Clear Settlement ---
    val tuViBreakdown: TuViBreakdown? = null,
    val tuViGained: Int = 0,
    val tuViLevelAfter: Int = 1,
    val awaitingTribulation: Boolean = false,
    val firstClearTienNgoc: Int = 0,
    val firstClearLinhDan: Int = 0,
    val firstClearTienTinh: Int = 0
)

/**
 * Manages Dungeon & Difficulty unlocking rules and validates run entry (Section IV).
 */
object DungeonManager {

    fun isDungeonUnlocked(
        dungeon: DungeonConfig,
        accountLevel: Int,
        records: Map<String, DungeonProgressRecord>
    ): Boolean {
        if (dungeon.unlockPreviousDungeonId == null) return true
        val prevCleared = (records[dungeon.unlockPreviousDungeonId]?.highestClearedDifficultyOrder ?: -1) >= 0
        // Unlock either by clearing previous dungeon on Normal+ AND reaching minimum account level
        // (allow entering up to 2 levels early if previous dungeon is already mastered!)
        val minLv = (dungeon.recommendedAccountLevel - 2).coerceAtLeast(1)
        return prevCleared && accountLevel >= minLv
    }

    fun dungeonLockReason(
        dungeon: DungeonConfig,
        accountLevel: Int,
        records: Map<String, DungeonProgressRecord>
    ): String? {
        if (isDungeonUnlocked(dungeon, accountLevel, records)) return null
        val prevId = dungeon.unlockPreviousDungeonId
        val prevCleared = prevId == null || (records[prevId]?.highestClearedDifficultyOrder ?: -1) >= 0
        val minLv = (dungeon.recommendedAccountLevel - 2).coerceAtLeast(1)
        return when {
            !prevCleared && prevId != null -> {
                val prevName = DungeonRegistry.get(prevId).name
                "Hoàn thành \"$prevName\" (Thường) để mở khóa"
            }
            accountLevel < minLv -> "Yêu cầu Level tài khoản ≥ $minLv"
            else -> "Chưa mở khóa"
        }
    }

    fun isDifficultyUnlocked(
        dungeon: DungeonConfig,
        difficulty: DungeonDifficulty,
        accountLevel: Int,
        records: Map<String, DungeonProgressRecord>
    ): Boolean {
        if (!isDungeonUnlocked(dungeon, accountLevel, records)) return false
        val prevDiff = difficulty.previousDifficulty() ?: return true
        val rec = records[dungeon.id] ?: return false
        return rec.hasCleared(prevDiff)
    }

    fun getCurrentStageNumber(elapsedSec: Float, dungeon: DungeonConfig, bossActive: Boolean): Int {
        if (bossActive || elapsedSec >= dungeon.bossSpawnSec) return 5
        val frac = (elapsedSec / dungeon.bossSpawnSec.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return when {
            frac < 0.22f -> 1 // Giai đoạn 1: Khởi đầu, quái thường
            frac < 0.48f -> 2 // Giai đoạn 2: Quái đông hơn, quái đặc biệt
            frac < 0.74f -> 3 // Giai đoạn 3: Xuất hiện Elite
            else -> 4         // Giai đoạn 4: Áp lực mạnh, tấn công theo nhóm
        }
    }

    fun stageLabel(stage: Int): String = when (stage) {
        1 -> "Giai đoạn 1: Khởi Đầu"
        2 -> "Giai đoạn 2: Yêu Ma Tập Kích"
        3 -> "Giai đoạn 3: Tinh Anh Xuất Hiện"
        4 -> "Giai đoạn 4: Vây Hãm Tứ Phía"
        else -> "Giai đoạn 5: Ma Tôn Giáng Lâm"
    }
}

/**
 * Calculates balanced Dungeon Victory & Defeat rewards (Section XI & XVI).
 * Anti-abuse: quitting immediately (<12s and <5 kills) yields 0 rewards.
 */
object RewardManager {

    fun calculateRunRewards(
        dungeon: DungeonConfig,
        difficulty: DungeonDifficulty,
        victory: Boolean,
        survivalTimeSec: Float,
        kills: Int,
        elitesKilled: Int,
        bossesDefeated: Int,
        bonusLinhThachPickedUp: Int,
        rng: Random = Random.Default
    ): RunRewardReport {
        val table = dungeon.rewardTable
        val scaling = DifficultyManager.computeScaling(dungeon, difficulty)
        val progressRatio = if (victory) {
            1.0f
        } else {
            (survivalTimeSec / dungeon.bossSpawnSec.coerceAtLeast(60f)).coerceIn(0f, 0.75f)
        }

        // Strict anti-quit-farm protection: must meaningfully participate before getting rewards
        val meaningfulParticipation = victory || survivalTimeSec >= 12f || kills >= 5
        if (!meaningfulParticipation) {
            return RunRewardReport(
                victory = false,
                dungeonId = dungeon.id,
                dungeonName = dungeon.name,
                difficulty = difficulty,
                accountExpGained = 0,
                linhThachGained = 0,
                materialsGained = emptyMap(),
                droppedEquipment = emptyList()
            )
        }

        // Account EXP calculation (real progress + elite + boss bonus)
        val baseExp = table.baseAccountExp * difficulty.rewardMultiplier
        val expGained = if (victory) {
            (baseExp + elitesKilled * 12 + bossesDefeated * 45).roundToInt()
        } else {
            // Defeat grants partial progress EXP without Boss completion bonus
            (baseExp * progressRatio * 0.45f + elitesKilled * 6).roundToInt().coerceAtLeast(8)
        }

        // Linh Thạch calculation (capped progression per low dungeon so economy stays balanced)
        val baseGold = table.baseLinhThach * difficulty.rewardMultiplier
        val goldGained = if (victory) {
            (baseGold + elitesKilled * 14 + bossesDefeated * 38 + bonusLinhThachPickedUp).roundToInt()
        } else {
            (baseGold * progressRatio * 0.38f + elitesKilled * 7 + bonusLinhThachPickedUp).roundToInt().coerceAtLeast(5)
        }

        // Upgrade Materials
        val materials = linkedMapOf<MaterialId, Int>()
        val matCount = if (victory) {
            (table.baseMaterialCount * (1f + difficulty.order * 0.35f) + elitesKilled).roundToInt().coerceAtLeast(2)
        } else {
            (table.baseMaterialCount * progressRatio * 0.4f + elitesKilled * 0.5f).roundToInt()
        }
        if (matCount > 0) {
            materials[table.primaryMaterial] = matCount
        }
        if (victory && table.secondaryMaterial != null) {
            val secCount = (1 + difficulty.order + elitesKilled / 2).coerceAtLeast(1)
            materials[table.secondaryMaterial] = (materials[table.secondaryMaterial] ?: 0) + secCount
        }

        // Equipment Drops (strictly on Victory Boss Kill, or rare chance on Elite kills)
        val drops = mutableListOf<EquipmentInstance>()
        if (victory) {
            val dropChance = (table.equipmentDropChanceOnClear + difficulty.dropBonusChance).coerceAtMost(0.98f)
            if (rng.nextFloat() <= dropChance) {
                val rolledQuality = rollQuality(table.minQuality, table.maxQuality, difficulty.qualityShift, rng)
                val uid = "drop_${dungeon.id}_${System.currentTimeMillis()}_${rng.nextInt(1000, 9999)}"
                drops.add(EquipmentCatalog.rollRandomDrop(rolledQuality, uid, rng))
            }
            // Extra bonus drop chance on Hell / Challenge clears
            if (difficulty.order >= DungeonDifficulty.HELL.order && rng.nextFloat() < 0.35f) {
                val rolledQuality = rollQuality(table.minQuality, table.maxQuality, difficulty.qualityShift, rng)
                val uid = "drop_bonus_${dungeon.id}_${System.currentTimeMillis()}_${rng.nextInt(1000, 9999)}"
                drops.add(EquipmentCatalog.rollRandomDrop(rolledQuality, uid, rng))
            }
        } else if (elitesKilled > 0 && rng.nextFloat() < (0.12f * elitesKilled).coerceAtMost(0.35f)) {
            // Small consolation chance from killed elites, capped strictly at dungeon minQuality..RARE
            val capQuality = if (table.maxQuality.rank > ItemQuality.RARE.rank) ItemQuality.RARE else table.maxQuality
            val uid = "drop_elite_${System.currentTimeMillis()}_${rng.nextInt(1000, 9999)}"
            drops.add(EquipmentCatalog.rollRandomDrop(table.minQuality.coerceAtMost(capQuality), uid, rng))
        }

        // Suppress unused scaling warning while keeping difficulty balance accessible
        @Suppress("UNUSED_VARIABLE")
        val unusedScale = scaling.rewardMult

        return RunRewardReport(
            victory = victory,
            dungeonId = dungeon.id,
            dungeonName = dungeon.name,
            difficulty = difficulty,
            accountExpGained = expGained,
            linhThachGained = goldGained,
            materialsGained = materials,
            droppedEquipment = drops
        )
    }

    private fun rollQuality(
        minQ: ItemQuality,
        maxQ: ItemQuality,
        difficultyShift: Int,
        rng: Random
    ): ItemQuality {
        val allowed = ItemQuality.entries.filter { it.rank in minQ.rank..maxQ.rank }
        if (allowed.isEmpty()) return minQ
        // Weighted heavily toward lower/mid allowed qualities so Mythic/Legendary remain genuinely rare
        val weights = allowed.mapIndexed { idx, q ->
            val baseWeight = when (q) {
                ItemQuality.COMMON -> 52f
                ItemQuality.UNCOMMON -> 34f
                ItemQuality.RARE -> 22f
                ItemQuality.EPIC -> 12f
                ItemQuality.LEGENDARY -> 5.5f
                ItemQuality.MYTHIC -> 1.8f
            }
            val shiftBoost = if (idx > 0) 1f + difficultyShift * 0.32f * idx else 1f
            baseWeight * shiftBoost
        }
        val total = weights.sum()
        var roll = rng.nextFloat() * total
        for (i in allowed.indices) {
            roll -= weights[i]
            if (roll <= 0f) return allowed[i]
        }
        return allowed.first()
    }
}
