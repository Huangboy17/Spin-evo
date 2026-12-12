package com.example.game.cultivation

import androidx.compose.ui.graphics.Color
import com.example.game.data.CultivationRealmRegistry
import com.example.game.data.MajorRealmDef
import com.example.game.data.RealmAuraStyle
import com.example.game.dungeon.DungeonConfig
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonProgressRecord
import com.example.game.meta.StatBonusBlock
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 10 Great Cultivation Epochs organizing the 40 Major Realms (4 Major Realms per Epoch = 40 total).
 */
enum class CultivationEpoch(val index: Int, val title: String, val accent: Color) {
    PHAM_NHAN(1, "Phàm Nhân Cảnh", Color(0xFF94A3B8)),
    TU_TIEN(2, "Tu Tiên Cảnh", Color(0xFF4ADE80)),
    KIM_DAN(3, "Kim Đan Cảnh", Color(0xFF38BDF8)),
    NGUYEN_THAN(4, "Nguyên Thần Cảnh", Color(0xFFC084FC)),
    HOA_TIEN(5, "Hóa Tiên Cảnh", Color(0xFFFACC15)),
    CHAN_TIEN(6, "Chân Tiên Cảnh", Color(0xFFFFB703)),
    TIEN_VUONG(7, "Tiên Vương Cảnh", Color(0xFFFF6B35)),
    TIEN_DE(8, "Tiên Đế Cảnh", Color(0xFFFF2E63)),
    HONG_MONG(9, "Hồng Mông Cảnh", Color(0xFF00F0FF)),
    THIEN_DAO(10, "Thiên Đạo Cảnh", Color(0xFFFFD700));

    companion object {
        fun forMajorRealm(majorIndex: Int): CultivationEpoch {
            val idx = ((majorIndex.coerceIn(1, 40) - 1) / 4)
            return entries[idx.coerceIn(0, entries.lastIndex)]
        }
    }
}

/**
 * 4 Sub-Stages per Major Realm: Sơ Kỳ -> Trung Kỳ -> Hậu Kỳ -> Đại Viên Mãn (requiring Độ Kiếp!).
 * 40 Major Realms × 4 Sub-Stages = 160 permanent Tu Vi Tiers.
 */
enum class TuViSubStage(val order: Int, val label: String) {
    SO_KY(1, "Sơ Kỳ"),
    TRUNG_KY(2, "Trung Kỳ"),
    HAU_KY(3, "Hậu Kỳ"),
    DAI_VIEN_MAN(4, "Đại Viên Mãn");

    companion object {
        fun fromOrder(order: Int): TuViSubStage = entries[(order - 1).coerceIn(0, 3)]
    }
}

data class TuViRealmInfo(
    val tuViLevel: Int,                // 1..160 permanent Tu Vi level
    val majorRealmIndex: Int,          // 1..40
    val majorRealmName: String,
    val epoch: CultivationEpoch,
    val subStage: TuViSubStage,
    val primaryColor: Color,
    val secondaryColor: Color,
    val auraStyle: RealmAuraStyle,
    val isAtMajorPeak: Boolean         // true at Đại Viên Mãn -> requires Độ Kiếp to reach next Major Realm!
) {
    val fullTitle: String get() = "$majorRealmName • ${subStage.label}"
}

/**
 * Centralized configuration for the 40-Realm Tu Vi curve, Độ Kiếp Tribulation, and Tiên Lực (Stamina).
 * Strictly independent from in-match Combat Level (Cấp Chiến Đấu)!
 */
object TuViProgressionConfig {
    const val MAX_MAJOR_REALMS = 40
    const val SUB_STAGES_PER_REALM = 4
    const val MAX_TUVI_LEVEL = MAX_MAJOR_REALMS * SUB_STAGES_PER_REALM // 160

    fun resolveRealm(tuViLevel: Int): TuViRealmInfo {
        val lv = tuViLevel.coerceIn(1, MAX_TUVI_LEVEL)
        val majorIdx = ((lv - 1) / SUB_STAGES_PER_REALM) + 1
        val subOrder = ((lv - 1) % SUB_STAGES_PER_REALM) + 1
        val majorDef: MajorRealmDef = CultivationRealmRegistry.majorRealms[(majorIdx - 1).coerceIn(0, 39)]
        val subStage = TuViSubStage.fromOrder(subOrder)
        return TuViRealmInfo(
            tuViLevel = lv,
            majorRealmIndex = majorIdx,
            majorRealmName = majorDef.name,
            epoch = CultivationEpoch.forMajorRealm(majorIdx),
            subStage = subStage,
            primaryColor = majorDef.primaryColor,
            secondaryColor = majorDef.secondaryColor,
            auraStyle = majorDef.auraStyle,
            isAtMajorPeak = (subStage == TuViSubStage.DAI_VIEN_MAN && majorIdx < MAX_MAJOR_REALMS)
        )
    }

    /**
     * Calibrated piecewise exponential Tu Vi curve across all 160 tiers (40 Major Realms).
     * - Early levels (1-5): 120 -> 260 Tu Vi (1-2 clears of Dungeon 1 per tier, smooth onboarding)
     * - Mid tiers (6-25): 340 -> 3,200 Tu Vi (requires progressing into Dungeons 2-5!)
     * - High tiers (26-160): scales smoothly for long-term cultivation + pills + AFK array
     */
    fun tuViRequiredForNext(tuViLevel: Int): Int {
        val lv = tuViLevel.coerceIn(1, MAX_TUVI_LEVEL)
        val majorIdx = ((lv - 1) / SUB_STAGES_PER_REALM) + 1
        val subOrder = ((lv - 1) % SUB_STAGES_PER_REALM) + 1
        val base = when {
            lv <= 5 -> 100.0 + (lv - 1) * 42.0
            lv <= 25 -> 270.0 * 1.132.pow(lv - 5)
            lv <= 80 -> 3250.0 * 1.078.pow(lv - 25)
            else -> 202000.0 * 1.045.pow(lv - 80)
        }
        // Đại Viên Mãn peak requires +25% extra Tu Vi to condense aura for Độ Kiếp
        val peakMult = if (subOrder == 4) 1.25 else 1.0
        val realmMult = 1.0 + (majorIdx - 1) * 0.015
        return (base * peakMult * realmMult).roundToInt().coerceAtLeast(100)
    }

    /** Linh Đan (Breakthrough Pills) needed for Độ Kiếp at end of Major Realm [majorRealmIndex]. */
    fun tribulationLinhDanCost(majorRealmIndex: Int): Int =
        (2 + (majorRealmIndex - 1) * 2).coerceIn(2, 80)

    /** Tiên Tinh (Breakthrough Crystals) needed for Độ Kiếp at end of Major Realm [majorRealmIndex]. */
    fun tribulationTienTinhCost(majorRealmIndex: Int): Int =
        if (majorRealmIndex <= 1) 1 else (majorRealmIndex * 2).coerceIn(1, 80)

    /** Base Linh Thạch cost for Độ Kiếp ritual. */
    fun tribulationLinhThachCost(majorRealmIndex: Int): Int =
        (120 + (majorRealmIndex - 1) * 180).coerceAtLeast(120)

    /**
     * Transparent Độ Kiếp success probability (base 88% early -> 65% late, +5% per extra Linh Đan up to 98%,
     * plus +12% pity bonus per prior failure so players are NEVER stuck unfairly!).
     */
    fun tribulationSuccessChance(majorRealmIndex: Int, extraPillsUsed: Int, failurePityStacks: Int): Float {
        val base = (0.92f - (majorRealmIndex - 1) * 0.007f).coerceIn(0.65f, 0.92f)
        val pillBonus = extraPillsUsed.coerceIn(0, 5) * 0.05f
        val pityBonus = failurePityStacks.coerceAtLeast(0) * 0.12f
        return (base + pillBonus + pityBonus).coerceIn(0.50f, 0.99f)
    }

    /**
     * Permanent base stats granted by permanent Tu Vi Level (bounded cleanly so equipment,
     * Spirit Roots, and in-match builds stay deeply impactful).
     */
    fun baseStatsForTuVi(tuViLevel: Int): StatBonusBlock {
        val steps = (tuViLevel.coerceIn(1, MAX_TUVI_LEVEL) - 1)
        val majorBreakthroughs = steps / SUB_STAGES_PER_REALM
        return StatBonusBlock(
            flatHp = (steps * 2.2f + majorBreakthroughs * 8f).coerceAtMost(240f),
            damagePercent = (steps * 0.006f + majorBreakthroughs * 0.015f).coerceAtMost(0.65f),
            armor = (majorBreakthroughs * 0.55f).coerceAtMost(12f),
            critRate = (majorBreakthroughs * 0.003f).coerceAtMost(0.08f),
            expGainPercent = (majorBreakthroughs * 0.005f).coerceAtMost(0.15f)
        )
    }
}

data class TuViGainOutcome(
    val newTuViLevel: Int,
    val newTuViExp: Int,
    val levelsGained: Int,
    val awaitingTribulation: Boolean,
    val bonusLinhThach: Int
)

data class TribulationResult(
    val success: Boolean,
    val newTuViLevel: Int,
    val newTuViExp: Int,
    val newPityStacks: Int,
    val successChancePercent: Int,
    val message: String,
    val rewardLinhThach: Int = 0,
    val rewardTienNgoc: Int = 0
)

object TuViManager {

    /**
     * Applies permanent Tu Vi EXP.
     * - Advances Sơ Kỳ -> Trung Kỳ -> Hậu Kỳ -> Đại Viên Mãn automatically.
     * - STOPS at Đại Viên Mãn (when EXP fills) and sets [awaitingTribulation = true] so the player
     *   MUST perform the Độ Kiếp ritual to enter the next Major Realm!
     */
    fun applyTuViGain(
        currentTuViLevel: Int,
        currentTuViExp: Int,
        gainedTuVi: Int
    ): TuViGainOutcome {
        var lv = currentTuViLevel.coerceIn(1, TuViProgressionConfig.MAX_TUVI_LEVEL)
        var exp = (currentTuViExp + gainedTuVi.coerceAtLeast(0)).coerceAtLeast(0)
        var gainedLevels = 0
        var bonusGold = 0
        var waitingTrib = false

        while (lv < TuViProgressionConfig.MAX_TUVI_LEVEL) {
            val req = TuViProgressionConfig.tuViRequiredForNext(lv)
            val realm = TuViProgressionConfig.resolveRealm(lv)
            if (realm.isAtMajorPeak) {
                // At Đại Viên Mãn: cap excess neatly and unlock Độ Kiếp button!
                if (exp >= req) {
                    waitingTrib = true
                    exp = exp.coerceAtMost((req * 1.5f).roundToInt())
                }
                break
            }
            if (exp >= req) {
                exp -= req
                lv++
                gainedLevels++
                bonusGold += 30 + lv * 4
            } else {
                break
            }
        }
        return TuViGainOutcome(
            newTuViLevel = lv,
            newTuViExp = exp,
            levelsGained = gainedLevels,
            awaitingTribulation = waitingTrib,
            bonusLinhThach = bonusGold
        )
    }

    /**
     * Executes the Độ Kiếp (Heavenly Tribulation) ritual at Đại Viên Mãn.
     * - Fair failure protection: on failure, keeps 80% Tu Vi EXP & gains +1 pity stack (+12% next attempt).
     */
    fun attemptTribulation(
        currentTuViLevel: Int,
        currentTuViExp: Int,
        extraPillsUsed: Int,
        pityStacks: Int,
        rng: Random = Random.Default
    ): TribulationResult {
        val realm = TuViProgressionConfig.resolveRealm(currentTuViLevel)
        val req = TuViProgressionConfig.tuViRequiredForNext(currentTuViLevel)
        if (!realm.isAtMajorPeak || currentTuViExp < req) {
            return TribulationResult(
                success = false,
                newTuViLevel = currentTuViLevel,
                newTuViExp = currentTuViExp,
                newPityStacks = pityStacks,
                successChancePercent = 0,
                message = "Cần đạt Đại Viên Mãn và tích đủ Tu Vi để Độ Kiếp!"
            )
        }
        val chance = TuViProgressionConfig.tribulationSuccessChance(realm.majorRealmIndex, extraPillsUsed, pityStacks)
        val chancePct = (chance * 100f).roundToInt()
        val roll = rng.nextFloat()

        return if (roll <= chance) {
            val nextLv = (currentTuViLevel + 1).coerceAtMost(TuViProgressionConfig.MAX_TUVI_LEVEL)
            val nextRealm = TuViProgressionConfig.resolveRealm(nextLv)
            val leftoverExp = (currentTuViExp - req).coerceAtLeast(0)
            val rewardGold = 150 + realm.majorRealmIndex * 80
            val rewardJade = 15 + (realm.majorRealmIndex / 2) * 5
            TribulationResult(
                success = true,
                newTuViLevel = nextLv,
                newTuViExp = leftoverExp,
                newPityStacks = 0,
                successChancePercent = chancePct,
                message = "ĐỘ KIẾP THÀNH CÔNG! Đột phá ${nextRealm.fullTitle} (+$rewardGold Linh Thạch, +$rewardJade Tiên Ngọc)!",
                rewardLinhThach = rewardGold,
                rewardTienNgoc = rewardJade
            )
        } else {
            // Fair protection: retain 80% of required Tu Vi + grant +12% pity bonus for next attempt!
            val retainedExp = (req * 0.80f).roundToInt()
            TribulationResult(
                success = false,
                newTuViLevel = currentTuViLevel,
                newTuViExp = retainedExp,
                newPityStacks = pityStacks + 1,
                successChancePercent = chancePct,
                message = "Thiên Kiếp quá mạnh! Giữ lại 80% Tu Vi & tăng +12% tỷ lệ thành công cho lần Độ Kiếp sau."
            )
        }
    }
}

// =============================================================================
// TIÊN LỰC (STAMINA) SYSTEM (Section VII)
// =============================================================================

object TienLucManager {
    const val BASE_MAX_TIEN_LUC = 60
    const val REGEN_INTERVAL_MS = 300_000L // 1 Tiên Lực every 5 minutes

    fun maxTienLucForTuVi(tuViLevel: Int): Int {
        val majorIdx = TuViProgressionConfig.resolveRealm(tuViLevel).majorRealmIndex
        return (BASE_MAX_TIEN_LUC + (majorIdx - 1) * 2).coerceAtMost(140)
    }

    fun regenIntervalMsForTuVi(tuViLevel: Int): Long {
        val majorIdx = TuViProgressionConfig.resolveRealm(tuViLevel).majorRealmIndex
        // Higher realms regenerate slightly faster (5m down to 3m)
        val reduction = ((majorIdx - 1) * 3_000L).coerceAtMost(120_000L)
        return (REGEN_INTERVAL_MS - reduction).coerceAtLeast(180_000L)
    }

    data class SyncedTienLuc(
        val current: Int,
        val max: Int,
        val updatedTimestampMs: Long,
        val secondsUntilNextPoint: Long
    )

    fun syncTienLuc(
        storedCurrent: Int,
        tuViLevel: Int,
        lastRegenTimestampMs: Long,
        nowMs: Long
    ): SyncedTienLuc {
        val maxVal = maxTienLucForTuVi(tuViLevel)
        if (storedCurrent >= maxVal) {
            return SyncedTienLuc(storedCurrent, maxVal, nowMs, 0L)
        }
        val safeLast = if (lastRegenTimestampMs <= 0L || lastRegenTimestampMs > nowMs) nowMs else lastRegenTimestampMs
        val interval = regenIntervalMsForTuVi(tuViLevel)
        val elapsed = (nowMs - safeLast).coerceAtLeast(0L)
        val pointsRegened = (elapsed / interval).toInt()
        val newVal = (storedCurrent + pointsRegened).coerceAtMost(maxVal)
        val newStamp = if (newVal >= maxVal) nowMs else safeLast + pointsRegened * interval
        val remainingMs = if (newVal >= maxVal) 0L else (interval - (nowMs - newStamp)).coerceAtLeast(0L)
        return SyncedTienLuc(
            current = newVal,
            max = maxVal,
            updatedTimestampMs = newStamp,
            secondsUntilNextPoint = remainingMs / 1000L
        )
    }
}

// =============================================================================
// DUNGEON TU VI THRESHOLDS, ANTI-LOW-FARM PENALTY & WEIGHTED TU VI REWARD POLICY
// (Sections IV & V)
// =============================================================================

data class DungeonTuViSpec(
    val dungeonId: String,
    val minTuViToUnlock: Int,
    val recTuViMin: Int,
    val recTuViMax: Int,
    val baseClearTuVi: Int,
    val tienLucCost: Int,
    val firstClearBonusTuVi: Int,
    val firstClearTienNgoc: Int,
    val firstClearLinhDan: Int,
    val firstClearTienTinh: Int
)

data class TuViBreakdown(
    val fromMobs: Int,
    val fromElites: Int,
    val fromBoss: Int,
    val fromCompletion: Int,
    val fromPerformance: Int,
    val fromFirstClear: Int,
    val overLevelMultiplier: Float,
    val isFirstClear: Boolean
) {
    val totalTuVi: Int
        get() = fromMobs + fromElites + fromBoss + fromCompletion + fromPerformance + fromFirstClear
}

object DungeonTuViPolicy {
    const val MAX_CREDITED_NORMAL_KILLS = 120
    const val MAX_CREDITED_ELITES = 8

    val specsByDungeonId: Map<String, DungeonTuViSpec> = mapOf(
        "dungeon_1" to DungeonTuViSpec(
            dungeonId = "dungeon_1",
            minTuViToUnlock = 1,
            recTuViMin = 1,
            recTuViMax = 5,
            baseClearTuVi = 120,
            tienLucCost = 10,
            firstClearBonusTuVi = 150,
            firstClearTienNgoc = 25,
            firstClearLinhDan = 3,
            firstClearTienTinh = 2
        ),
        "dungeon_2" to DungeonTuViSpec(
            dungeonId = "dungeon_2",
            minTuViToUnlock = 6,
            recTuViMin = 6,
            recTuViMax = 10,
            baseClearTuVi = 280,
            tienLucCost = 12,
            firstClearBonusTuVi = 360,
            firstClearTienNgoc = 40,
            firstClearLinhDan = 5,
            firstClearTienTinh = 3
        ),
        "dungeon_3" to DungeonTuViSpec(
            dungeonId = "dungeon_3",
            minTuViToUnlock = 11,
            recTuViMin = 11,
            recTuViMax = 15,
            baseClearTuVi = 560,
            tienLucCost = 14,
            firstClearBonusTuVi = 720,
            firstClearTienNgoc = 60,
            firstClearLinhDan = 7,
            firstClearTienTinh = 5
        ),
        "dungeon_4" to DungeonTuViSpec(
            dungeonId = "dungeon_4",
            minTuViToUnlock = 16,
            recTuViMin = 16,
            recTuViMax = 20,
            baseClearTuVi = 1050,
            tienLucCost = 16,
            firstClearBonusTuVi = 1350,
            firstClearTienNgoc = 85,
            firstClearLinhDan = 10,
            firstClearTienTinh = 7
        ),
        "dungeon_5" to DungeonTuViSpec(
            dungeonId = "dungeon_5",
            minTuViToUnlock = 21,
            recTuViMin = 21,
            recTuViMax = 25,
            baseClearTuVi = 1800,
            tienLucCost = 18,
            firstClearBonusTuVi = 2400,
            firstClearTienNgoc = 120,
            firstClearLinhDan = 14,
            firstClearTienTinh = 10
        )
    )

    fun specFor(dungeonId: String): DungeonTuViSpec =
        specsByDungeonId[dungeonId] ?: specsByDungeonId.getValue("dungeon_1")

    /**
     * Exact Over-Level Diminishing Returns Table (Section IV.3):
     * Prevents farming Dungeon 1 to bypass higher dungeons!
     */
    fun overLevelPenaltyMultiplier(playerTuViLevel: Int, spec: DungeonTuViSpec): Float {
        val diff = playerTuViLevel - spec.recTuViMax
        return when {
            diff <= 0 -> 1.00f
            diff <= 2 -> 0.60f
            diff <= 4 -> 0.30f
            diff <= 7 -> 0.10f
            else -> 0.05f
        }
    }

    fun isDungeonUnlockedByTuVi(
        dungeon: DungeonConfig,
        playerTuViLevel: Int,
        records: Map<String, DungeonProgressRecord>
    ): Boolean {
        val spec = specFor(dungeon.id)
        if (dungeon.unlockPreviousDungeonId == null) return true
        val prevCleared = (records[dungeon.unlockPreviousDungeonId]?.highestClearedDifficultyOrder ?: -1) >= 0
        return prevCleared && playerTuViLevel >= spec.minTuViToUnlock
    }

    fun tuViLockReason(
        dungeon: DungeonConfig,
        playerTuViLevel: Int,
        records: Map<String, DungeonProgressRecord>,
        prevDungeonName: String?
    ): String? {
        val spec = specFor(dungeon.id)
        val prevCleared = dungeon.unlockPreviousDungeonId == null ||
            (records[dungeon.unlockPreviousDungeonId]?.highestClearedDifficultyOrder ?: -1) >= 0
        return when {
            !prevCleared && prevDungeonName != null -> "Cần vượt \"$prevDungeonName\" & đạt Tu Vi cấp ${spec.minTuViToUnlock}"
            playerTuViLevel < spec.minTuViToUnlock -> "Cần đạt Tu Vi cấp ${spec.minTuViToUnlock} (${TuViProgressionConfig.resolveRealm(spec.minTuViToUnlock).fullTitle})"
            else -> null
        }
    }

    /**
     * Weighted Tu Vi Reward Calculator (Section V):
     * - Mobs (non-summoned, capped): 8% of base clear pool
     * - Elites (capped): 8%
     * - Boss Kill: 18%
     * - Dungeon Completion (Victory only): 60%
     * - Achievement/Performance (Victory only): 6%
     * - One-Time First-Clear Bonus: EXEMPT from over-level penalty!
     * - Defeat: ONLY earned Mobs + Elites (zero completion, zero first-clear!).
     */
    fun calculateTuViRewards(
        dungeonId: String,
        difficulty: DungeonDifficulty,
        playerTuViLevel: Int,
        victory: Boolean,
        nonSummonKills: Int,
        elitesKilled: Int,
        bossesDefeated: Int,
        revivesUsed: Int,
        evolvedCount: Int,
        alreadyFirstCleared: Boolean
    ): TuViBreakdown {
        val spec = specFor(dungeonId)
        val penalty = overLevelPenaltyMultiplier(playerTuViLevel, spec)
        val diffMult = difficulty.rewardMultiplier
        val scaledPool = spec.baseClearTuVi * diffMult * penalty

        // Mob & Elite ratios capped cleanly so infinite wave stalling cannot beat clearing the dungeon!
        val mobFrac = (nonSummonKills.coerceIn(0, MAX_CREDITED_NORMAL_KILLS).toFloat() / MAX_CREDITED_NORMAL_KILLS)
        val eliteFrac = (elitesKilled.coerceIn(0, MAX_CREDITED_ELITES).toFloat() / MAX_CREDITED_ELITES)

        val fromMobs = (scaledPool * 0.08f * mobFrac).roundToInt()
        val fromElites = (scaledPool * 0.08f * eliteFrac).roundToInt()
        val fromBoss = if (bossesDefeated >= 1) (scaledPool * 0.18f).roundToInt() else 0
        val fromCompletion = if (victory) (scaledPool * 0.60f).roundToInt() else 0

        // Performance bonus (6% on clear: full 6% for 0-death or Lv5 evolution, 3% otherwise)
        val perfFrac = when {
            !victory -> 0f
            revivesUsed == 0 || evolvedCount >= 1 -> 1.0f
            else -> 0.5f
        }
        val fromPerformance = (scaledPool * 0.06f * perfFrac).roundToInt()

        // First-clear bonus: awarded strictly ONCE and EXEMPT from over-level penalty!
        val isFirstClear = victory && !alreadyFirstCleared
        val fromFirstClear = if (isFirstClear) spec.firstClearBonusTuVi else 0

        return TuViBreakdown(
            fromMobs = fromMobs,
            fromElites = fromElites,
            fromBoss = fromBoss,
            fromCompletion = fromCompletion,
            fromPerformance = fromPerformance,
            fromFirstClear = fromFirstClear,
            overLevelMultiplier = penalty,
            isFirstClear = isFirstClear
        )
    }
}
