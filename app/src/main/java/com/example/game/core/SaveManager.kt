package com.example.game.core

import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.DungeonTuViPolicy
import com.example.game.cultivation.SpiritRootId
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.TienLucManager
import com.example.game.cultivation.TuViManager
import com.example.game.cultivation.TuViProgressionConfig
import com.example.game.data.WeaponId
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonProgressRecord
import com.example.game.dungeon.DungeonRegistry
import com.example.game.dungeon.RewardManager
import com.example.game.dungeon.RunRewardReport
import com.example.game.economy.CurrencyType
import com.example.game.economy.TransactionRecord
import com.example.game.meta.AccountProgressionManager
import com.example.game.meta.EquipmentCatalog
import com.example.game.meta.EquipmentEnhancementManager
import com.example.game.meta.EquipmentInstance
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.EquipmentSpecialEffect
import com.example.game.meta.ItemQuality
import com.example.game.meta.MaterialId
import java.io.File
import kotlin.random.Random

/**
 * Local offline JSON persistence (Schema v3) with full v2 -> v3 migration,
 * atomic writes, corruption recovery, and idempotent run reward settlement (Section XII).
 * Pure Kotlin (no Android JSON dependency) so it runs identically on Android and JVM tests.
 */
class SaveManager(private val saveDir: File) {

    companion object {
        private const val SAVE_FILE_NAME = "spin_evo_save.json"
        private const val TMP_FILE_NAME = "spin_evo_save.tmp"
        const val SCHEMA_VERSION = 4
        private const val MAX_CLAIMED_RUN_IDS = 32
    }

    private val saveFile: File get() = File(saveDir, SAVE_FILE_NAME)
    private val tmpFile: File get() = File(saveDir, TMP_FILE_NAME)

    fun load(): SaveProfile {
        return try {
            if (!saveFile.exists()) return SaveProfile()
            val raw = saveFile.readText(Charsets.UTF_8).trim()
            if (!raw.startsWith("{") || !raw.endsWith("}")) return SaveProfile()
            val root = MiniJson.parseObject(raw) ?: return SaveProfile()
            SaveMigrationManager.fromJsonObject(root)
        } catch (_: Exception) {
            SaveProfile()
        }
    }

    fun save(profile: SaveProfile) {
        try {
            if (!saveDir.exists()) saveDir.mkdirs()
            val json = serializeProfile(profile)
            tmpFile.writeText(json, Charsets.UTF_8)
            if (!tmpFile.renameTo(saveFile)) {
                saveFile.writeText(json, Charsets.UTF_8)
                tmpFile.delete()
            }
        } catch (_: Exception) {
            // Gracefully ignore IO errors so gameplay continues seamlessly
        }
    }

    /**
     * Backwards-compatible match result recorder (keeps existing test signature intact!).
     */
    fun recordMatchResult(
        current: SaveProfile,
        summary: MatchSummary,
        bossesDefeated: Int = summary.bossesDefeated
    ): Pair<SaveProfile, Boolean> {
        val (updated, isNew, _) = settleDungeonRun(current, summary.copy(bossesDefeated = bossesDefeated))
        return updated to isNew
    }

    /**
     * Atomic, idempotent run settlement:
     * - Guarded by summary.runId so calling settle twice NEVER awards duplicate rewards!
     * - Calculates Victory / Defeat rewards via RewardManager.
     * - Applies Account EXP, Level-Up milestones, Linh Thạch, Materials, Equipment drops,
     *   Dungeon difficulty unlocks, and Achievements.
     */
    fun settleDungeonRun(
        current: SaveProfile,
        summary: MatchSummary,
        rng: Random = Random.Default
    ): Triple<SaveProfile, Boolean, RunRewardReport?> {
        // Anti-duplicate reward guard (Section XVI.12)
        if (summary.runId.isNotBlank() && summary.runId in current.claimedRunIds) {
            return Triple(current, false, summary.rewardReport)
        }

        val dungeon = DungeonRegistry.get(summary.dungeonId)
        val rawRewards = summary.rewardReport ?: RewardManager.calculateRunRewards(
            dungeon = dungeon,
            difficulty = summary.difficulty,
            victory = summary.victory,
            survivalTimeSec = summary.survivalTimeSec,
            kills = summary.kills,
            elitesKilled = summary.elitesKilled,
            bossesDefeated = summary.bossesDefeated,
            bonusLinhThachPickedUp = summary.bonusLinhThachPickedUp,
            rng = rng
        )

        val isNewRecord = summary.survivalTimeSec > current.bestSurvivalSec && summary.survivalTimeSec >= 1f
        val newTotalKills = current.totalKills + summary.kills
        val newTotalBosses = current.bossesDefeatedTotal + summary.bossesDefeated
        val newHighestLevel = maxOf(current.highestLevel, summary.highestLevel)
        val newHighestWeaponLevel = maxOf(current.highestWeaponLevel, summary.strongestWeaponLevel)
        val newBestWeaponLabel = if (summary.strongestWeaponLevel >= current.highestWeaponLevel) {
            summary.strongestWeaponLabel
        } else {
            current.highestWeaponLabel
        }

        // Achievements
        val unlocked = current.unlockedAchievements.toMutableSet()
        val beforeAch = current.unlockedAchievements
        if (newTotalKills >= 1) unlocked.add("first_blood")
        if (summary.survivalTimeSec >= 60f) unlocked.add("survivor_60")
        if (summary.survivalTimeSec >= 180f) unlocked.add("survivor_180")
        if (summary.evolvedCount >= 1 || newHighestWeaponLevel >= 5) unlocked.add("evo_lv5")
        if (newTotalKills >= 100) unlocked.add("slayer_100")
        if (summary.bossesDefeated >= 1) unlocked.add("boss_slayer")
        if (newHighestLevel >= 10) unlocked.add("level_10")
        val newlyUnlockedAch = (unlocked - beforeAch).mapNotNull { id ->
            AchievementDef.all.firstOrNull { it.id == id }?.title
        }

        // Account EXP & Level-Up (legacy compatibility)
        val lvOutcome = AccountProgressionManager.applyAccountExp(
            currentLevel = current.accountLevel,
            currentExp = current.accountExp,
            gainedExp = rawRewards.accountExpGained
        )

        // Permanent Xianxia Tu Vi Calculation (weighted 8%/8%/18%/60%/6% + Over-Level Penalty + First Clear!)
        val meaningfulParticipation = summary.victory || summary.survivalTimeSec >= 12f || summary.nonSummonKills >= 5
        val alreadyFirstCleared = dungeon.id in current.firstClearDungeonIds ||
            ((current.dungeonRecords[dungeon.id]?.highestClearedDifficultyOrder ?: -1) >= 0)
        val tuViBreakdown = if (meaningfulParticipation) {
            DungeonTuViPolicy.calculateTuViRewards(
                dungeonId = dungeon.id,
                difficulty = summary.difficulty,
                playerTuViLevel = current.tuViLevel,
                victory = summary.victory,
                nonSummonKills = summary.nonSummonKills,
                elitesKilled = summary.elitesKilled,
                bossesDefeated = summary.bossesDefeated,
                revivesUsed = summary.revivesUsedInRun,
                evolvedCount = summary.evolvedCount,
                alreadyFirstCleared = alreadyFirstCleared
            )
        } else {
            null
        }
        val tuViGained = tuViBreakdown?.totalTuVi ?: 0
        val tuViOutcome = TuViManager.applyTuViGain(
            currentTuViLevel = current.tuViLevel,
            currentTuViExp = current.tuViExp,
            gainedTuVi = tuViGained
        )

        // One-time First-Clear & Cultivation material drops
        val spec = DungeonTuViPolicy.specFor(dungeon.id)
        val isFirstClear = tuViBreakdown?.isFirstClear == true
        val firstClearJade = if (isFirstClear) spec.firstClearTienNgoc else 0
        val firstClearPills = if (isFirstClear) spec.firstClearLinhDan else 0
        val firstClearCrystals = if (isFirstClear) spec.firstClearTienTinh else 0
        val runLinhThao = if (summary.victory) (3 + summary.difficulty.order * 2) else if (meaningfulParticipation) 1 else 0
        val runLinhDan = if (summary.victory) (1 + summary.difficulty.order / 2) else 0
        val runTienTinh = if (summary.victory && summary.difficulty.order >= 1) 1 else 0
        val newFirstClears = if (isFirstClear) current.firstClearDungeonIds + dungeon.id else current.firstClearDungeonIds

        // Materials & Inventory drops
        val newMaterials = current.materials.toMutableMap()
        rawRewards.materialsGained.forEach { (mat, qty) ->
            newMaterials[mat] = (newMaterials[mat] ?: 0) + qty
        }
        val newInventory = current.inventory + rawRewards.droppedEquipment

        // Dungeon progress & Difficulty / Next Dungeon unlocking
        val records = current.dungeonRecords.toMutableMap()
        val prevRec = records[dungeon.id] ?: DungeonProgressRecord(dungeon.id)
        var unlockedNextDiff: DungeonDifficulty? = null
        var unlockedNextDungeonName: String? = null

        val updatedRec = if (summary.victory) {
            val prevHighest = prevRec.highestClearedDifficultyOrder
            val newHighest = maxOf(prevHighest, summary.difficulty.order)
            if (newHighest > prevHighest) {
                unlockedNextDiff = summary.difficulty.nextDifficulty()
                if (prevHighest < 0) {
                    val nextDungeon = DungeonRegistry.all.firstOrNull { it.unlockPreviousDungeonId == dungeon.id }
                    if (nextDungeon != null) unlockedNextDungeonName = nextDungeon.name
                }
            }
            val bestClear = if (prevRec.bestClearTimeSec <= 0f) summary.survivalTimeSec
            else minOf(prevRec.bestClearTimeSec, summary.survivalTimeSec)
            prevRec.copy(
                highestClearedDifficultyOrder = newHighest,
                bestSurvivalSec = maxOf(prevRec.bestSurvivalSec, summary.survivalTimeSec),
                bestClearTimeSec = bestClear,
                clearCount = prevRec.clearCount + 1
            )
        } else {
            prevRec.copy(
                bestSurvivalSec = maxOf(prevRec.bestSurvivalSec, summary.survivalTimeSec)
            )
        }
        records[dungeon.id] = updatedRec

        val finalReport = rawRewards.copy(
            linhThachGained = rawRewards.linhThachGained + lvOutcome.milestoneLinhThachBonus + tuViOutcome.bonusLinhThach,
            unlockedNextDifficulty = unlockedNextDiff,
            unlockedNextDungeonName = unlockedNextDungeonName,
            accountLevelsGained = lvOutcome.levelsGained,
            accountLevelAfter = lvOutcome.newLevel,
            unlockedMilestones = lvOutcome.unlockedTitles,
            newAchievements = newlyUnlockedAch,
            tuViBreakdown = tuViBreakdown,
            tuViGained = tuViGained,
            tuViLevelAfter = tuViOutcome.newTuViLevel,
            awaitingTribulation = tuViOutcome.awaitingTribulation,
            firstClearTienNgoc = firstClearJade,
            firstClearLinhDan = firstClearPills,
            firstClearTienTinh = firstClearCrystals
        )

        val newClaimedRuns = if (summary.runId.isNotBlank()) {
            (current.claimedRunIds.toList() + summary.runId).takeLast(MAX_CLAIMED_RUN_IDS).toSet()
        } else {
            current.claimedRunIds
        }

        val updated = current.copy(
            bestSurvivalSec = maxOf(current.bestSurvivalSec, summary.survivalTimeSec),
            bestWave = maxOf(current.bestWave, summary.waveReached),
            bestScore = maxOf(current.bestScore, summary.score),
            gamesPlayed = current.gamesPlayed + 1,
            totalKills = newTotalKills,
            highestLevel = newHighestLevel,
            highestWeaponLevel = newHighestWeaponLevel,
            highestWeaponLabel = newBestWeaponLabel,
            unlockedAchievements = unlocked,
            accountLevel = lvOutcome.newLevel,
            accountExp = lvOutcome.newExp,
            linhThach = (current.linhThach + finalReport.linhThachGained).coerceAtLeast(0),
            tienNgoc = (current.tienNgoc + firstClearJade).coerceAtLeast(0),
            earnedTienNgocTotal = current.earnedTienNgocTotal + firstClearJade,
            bossesDefeatedTotal = newTotalBosses,
            materials = newMaterials,
            inventory = newInventory,
            dungeonRecords = records,
            claimedRunIds = newClaimedRuns,
            tuViLevel = tuViOutcome.newTuViLevel,
            tuViExp = tuViOutcome.newTuViExp,
            linhDan = current.linhDan + firstClearPills + runLinhDan,
            tienTinh = current.tienTinh + firstClearCrystals + runTienTinh,
            linhThao = current.linhThao + runLinhThao,
            firstClearDungeonIds = newFirstClears
        )
        save(updated)
        return Triple(updated, isNewRecord, finalReport)
    }

    private fun serializeProfile(p: SaveProfile): String {
        val sb = StringBuilder(2048)
        sb.append("{\n")
        sb.append("  \"schemaVersion\": $SCHEMA_VERSION,\n")
        sb.append("  \"bestSurvivalSec\": ${p.bestSurvivalSec},\n")
        sb.append("  \"bestWave\": ${p.bestWave},\n")
        sb.append("  \"bestScore\": ${p.bestScore},\n")
        sb.append("  \"gamesPlayed\": ${p.gamesPlayed},\n")
        sb.append("  \"totalKills\": ${p.totalKills},\n")
        sb.append("  \"highestLevel\": ${p.highestLevel},\n")
        sb.append("  \"highestWeaponLevel\": ${p.highestWeaponLevel},\n")
        sb.append("  \"highestWeaponLabel\": \"${esc(p.highestWeaponLabel)}\",\n")
        sb.append("  \"soundEnabled\": ${p.soundEnabled},\n")
        sb.append("  \"bgmVolume\": ${p.bgmVolume},\n")
        sb.append("  \"sfxVolume\": ${p.sfxVolume},\n")
        sb.append("  \"weaponVfxAlpha\": ${p.weaponVfxAlpha},\n")
        sb.append("  \"orientationMode\": \"${p.orientationMode.name}\",\n")
        sb.append("  \"unlockedAchievements\": [${p.unlockedAchievements.joinToString(",") { "\"${esc(it)}\"" }}],\n")

        // Schema v3 meta fields
        sb.append("  \"accountName\": \"${esc(p.accountName)}\",\n")
        sb.append("  \"accountLevel\": ${p.accountLevel},\n")
        sb.append("  \"accountExp\": ${p.accountExp},\n")
        sb.append("  \"linhThach\": ${p.linhThach},\n")
        sb.append("  \"tienNgoc\": ${p.tienNgoc},\n")
        sb.append("  \"earnedTienNgocTotal\": ${p.earnedTienNgocTotal},\n")
        sb.append("  \"purchasedTienNgocTotal\": ${p.purchasedTienNgocTotal},\n")
        sb.append("  \"bossesDefeatedTotal\": ${p.bossesDefeatedTotal},\n")
        sb.append("  \"selectedDungeonId\": \"${esc(p.selectedDungeonId)}\",\n")
        sb.append("  \"selectedDifficulty\": \"${p.selectedDifficulty.name}\",\n")
        sb.append("  \"equippedWeaponUid\": ${if (p.equippedWeaponUid != null) "\"${esc(p.equippedWeaponUid)}\"" else "null"},\n")
        sb.append("  \"equippedCosmeticId\": ${if (p.equippedCosmeticId != null) "\"${esc(p.equippedCosmeticId)}\"" else "null"},\n")

        // Materials map
        sb.append("  \"materials\": {")
        sb.append(p.materials.entries.joinToString(",") { "\"${it.key.name}\":${it.value}" })
        sb.append("},\n")

        // Equipped accessories map
        sb.append("  \"equippedAccessories\": {")
        sb.append(p.equippedAccessories.entries.joinToString(",") { "\"${it.key.name}\":\"${esc(it.value)}\"" })
        sb.append("},\n")

        // Inventory array
        sb.append("  \"inventory\": [")
        sb.append(p.inventory.joinToString(",") { item ->
            "{\"uid\":\"${esc(item.uid)}\"," +
                "\"templateId\":\"${esc(item.templateId)}\"," +
                "\"slot\":\"${item.slot.name}\"," +
                "\"weaponId\":${if (item.weaponId != null) "\"${item.weaponId.name}\"" else "null"}," +
                "\"name\":\"${esc(item.name)}\"," +
                "\"quality\":\"${item.quality.name}\"," +
                "\"enhanceLevel\":${item.enhanceLevel}," +
                "\"subStatSeed\":${item.subStatSeed}," +
                "\"specialEffect\":\"${item.specialEffect.name}\"}"
        })
        sb.append("],\n")

        // Dungeon progress records
        sb.append("  \"dungeonRecords\": [")
        sb.append(p.dungeonRecords.values.joinToString(",") { rec ->
            "{\"dungeonId\":\"${esc(rec.dungeonId)}\"," +
                "\"highestCleared\":${rec.highestClearedDifficultyOrder}," +
                "\"bestSurvivalSec\":${rec.bestSurvivalSec}," +
                "\"bestClearTimeSec\":${rec.bestClearTimeSec}," +
                "\"clearCount\":${rec.clearCount}}"
        })
        sb.append("],\n")

        sb.append("  \"claimedQuestIds\": [${p.claimedQuestIds.joinToString(",") { "\"${esc(it)}\"" }}],\n")
        sb.append("  \"unlockedCosmetics\": [${p.unlockedCosmetics.joinToString(",") { "\"${esc(it)}\"" }}],\n")
        sb.append("  \"claimedRunIds\": [${p.claimedRunIds.joinToString(",") { "\"${esc(it)}\"" }}],\n")

        sb.append("  \"transactionHistory\": [")
        sb.append(p.transactionHistory.joinToString(",") { tx ->
            "{\"id\":\"${esc(tx.id)}\"," +
                "\"timestampMs\":${tx.timestampMs}," +
                "\"offerId\":\"${esc(tx.offerId)}\"," +
                "\"title\":\"${esc(tx.title)}\"," +
                "\"currency\":\"${tx.currency.name}\"," +
                "\"amount\":${tx.amount}," +
                "\"summary\":\"${esc(tx.summary)}\"}"
        })
        sb.append("],\n")

        // Schema v4 Pure Xianxia Cultivation fields
        sb.append("  \"tuViLevel\": ${p.tuViLevel},\n")
        sb.append("  \"tuViExp\": ${p.tuViExp},\n")
        sb.append("  \"tribulationPity\": ${p.tribulationPity},\n")
        sb.append("  \"tienLuc\": ${p.tienLuc},\n")
        sb.append("  \"lastTienLucRegenMs\": ${p.lastTienLucRegenMs},\n")
        sb.append("  \"lastDailyTienLucDay\": ${p.lastDailyTienLucDay},\n")
        sb.append("  \"linhDan\": ${p.linhDan},\n")
        sb.append("  \"tienTinh\": ${p.tienTinh},\n")
        sb.append("  \"linhThao\": ${p.linhThao},\n")
        sb.append("  \"gearShards\": ${p.gearShards},\n")
        sb.append("  \"mountTier\": ${p.mountTier},\n")
        sb.append("  \"wingHaloTier\": ${p.wingHaloTier},\n")
        sb.append("  \"spiritPetTier\": ${p.spiritPetTier},\n")
        sb.append("  \"equippedArtifact\": \"${p.equippedArtifact.name}\",\n")
        sb.append("  \"equippedDharma\": \"${p.equippedDharma.name}\",\n")
        sb.append("  \"spiritRoots\": {")
        sb.append(p.spiritRoots.entries.joinToString(",") { "\"${it.key.name}\":${it.value}" })
        sb.append("},\n")
        sb.append("  \"firstClearDungeonIds\": [${p.firstClearDungeonIds.joinToString(",") { "\"${esc(it)}\"" }}],\n")
        sb.append("  \"lastAfkClaimMs\": ${p.lastAfkClaimMs},\n")
        sb.append("  \"highestObservedTimeMs\": ${p.highestObservedTimeMs}\n")
        sb.append("}\n")
        return sb.toString()
    }

    private fun esc(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")
}

/**
 * Handles schema v2 -> v3 migration cleanly so existing players NEVER lose old save records.
 */
object SaveMigrationManager {

    @Suppress("UNCHECKED_CAST")
    fun fromJsonObject(root: Map<String, Any?>): SaveProfile {
        val bestSurvival = (root["bestSurvivalSec"] as? Number)?.toFloat()?.coerceAtLeast(0f) ?: return SaveProfile()
        val gamesPlayed = (root["gamesPlayed"] as? Number)?.toInt()?.coerceAtLeast(0) ?: return SaveProfile()
        val schemaVersion = (root["schemaVersion"] as? Number)?.toInt() ?: 2

        val bestWave = (root["bestWave"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
        val bestScore = (root["bestScore"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val totalKills = (root["totalKills"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val highestLevel = (root["highestLevel"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
        val highestWeaponLevel = (root["highestWeaponLevel"] as? Number)?.toInt()
            ?.coerceIn(1, GameConfig.MAX_WEAPON_LEVEL) ?: 1
        val highestWeaponLabel = (root["highestWeaponLabel"] as? String)?.ifBlank { "Thanh Phong Kiếm Lv1" }
            ?: "Thanh Phong Kiếm Lv1"
        val soundEnabled = (root["soundEnabled"] as? Boolean) ?: true
        val bgmVolume = (root["bgmVolume"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.65f
        val sfxVolume = (root["sfxVolume"] as? Number)?.toFloat()?.coerceIn(0f, 1f) ?: 0.85f
        val weaponVfxAlpha = (root["weaponVfxAlpha"] as? Number)?.toFloat()?.coerceIn(0.20f, 1f) ?: 1.0f
        val orientationMode = ScreenOrientationMode.fromNameOrDefault(root["orientationMode"] as? String)
        val achievements = ((root["unlockedAchievements"] as? List<*>) ?: emptyList<Any>())
            .mapNotNull { it as? String }
            .filter { it.isNotBlank() }
            .toSet()

        // If loading an older v2 save file, migrate gracefully without losing any old progress!
        if (schemaVersion < 3) {
            val starterWeapon = EquipmentCatalog.createStarterWeapon()
            val migratedBonusLinhThach = 150 + (gamesPlayed * 25).coerceAtMost(300)
            val migratedMaterials = mapOf(MaterialId.ENHANCE_STONE to (6 + gamesPlayed * 2).coerceAtMost(20))
            return SaveProfile(
                bestSurvivalSec = bestSurvival,
                bestWave = bestWave,
                bestScore = bestScore,
                gamesPlayed = gamesPlayed,
                totalKills = totalKills,
                highestLevel = highestLevel,
                highestWeaponLevel = highestWeaponLevel,
                highestWeaponLabel = highestWeaponLabel,
                soundEnabled = soundEnabled,
                unlockedAchievements = achievements,
                accountLevel = 1,
                accountExp = 0,
                linhThach = migratedBonusLinhThach,
                tienNgoc = 0,
                materials = migratedMaterials,
                inventory = listOf(starterWeapon),
                equippedWeaponUid = starterWeapon.uid
            )
        }

        // Parse Schema v3 fields
        val accountName = (root["accountName"] as? String)?.ifBlank { "Kiếm Tu Đệ Tử" } ?: "Kiếm Tu Đệ Tử"
        val accountLevel = (root["accountLevel"] as? Number)?.toInt()
            ?.coerceIn(1, AccountProgressionManager.MAX_ACCOUNT_LEVEL) ?: 1
        val accountExp = (root["accountExp"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val linhThach = (root["linhThach"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val tienNgoc = (root["tienNgoc"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val earnedTienNgoc = (root["earnedTienNgocTotal"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val purchasedTienNgoc = (root["purchasedTienNgocTotal"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val bossesTotal = (root["bossesDefeatedTotal"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val selectedDungeonId = (root["selectedDungeonId"] as? String)?.ifBlank { "dungeon_1" } ?: "dungeon_1"
        val selectedDifficulty = DungeonDifficulty.fromNameOrDefault(root["selectedDifficulty"] as? String)
        val equippedWeaponUid = root["equippedWeaponUid"] as? String
        val equippedCosmeticId = root["equippedCosmeticId"] as? String

        val materials = linkedMapOf<MaterialId, Int>()
        val rawMats = root["materials"] as? Map<String, Any?>
        rawMats?.forEach { (k, v) ->
            val matId = MaterialId.fromNameOrNull(k)
            val qty = (v as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
            if (matId != null && qty > 0) materials[matId] = qty
        }

        val equippedAcc = linkedMapOf<EquipmentSlot, String>()
        val rawAcc = root["equippedAccessories"] as? Map<String, Any?>
        rawAcc?.forEach { (k, v) ->
            val slot = EquipmentSlot.fromNameOrNull(k)
            val uid = v as? String
            if (slot != null && slot.isAccessory && !uid.isNullOrBlank()) {
                equippedAcc[slot] = uid
            }
        }

        val inventory = mutableListOf<EquipmentInstance>()
        val rawInv = root["inventory"] as? List<*>
        rawInv?.forEach { elem ->
            val obj = elem as? Map<String, Any?> ?: return@forEach
            val uid = (obj["uid"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEach
            val templateId = (obj["templateId"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEach
            val slot = EquipmentSlot.fromNameOrNull(obj["slot"] as? String) ?: return@forEach
            val weaponIdRaw = obj["weaponId"] as? String
            val weaponId = weaponIdRaw?.let { raw -> WeaponId.entries.firstOrNull { it.name == raw } }
            val name = (obj["name"] as? String)?.ifBlank { "Trang Bị" } ?: "Trang Bị"
            val quality = ItemQuality.fromNameOrDefault(obj["quality"] as? String)
            val enhance = (obj["enhanceLevel"] as? Number)?.toInt()
                ?.coerceIn(0, EquipmentEnhancementManager.MAX_ENHANCE_LEVEL) ?: 0
            val seed = (obj["subStatSeed"] as? Number)?.toInt() ?: 1
            val effect = EquipmentSpecialEffect.fromNameOrNone(obj["specialEffect"] as? String)
            inventory.add(
                EquipmentInstance(
                    uid = uid,
                    templateId = templateId,
                    slot = slot,
                    weaponId = weaponId,
                    name = name,
                    quality = quality,
                    enhanceLevel = enhance,
                    subStatSeed = seed,
                    specialEffect = effect
                )
            )
        }
        // Guarantee player always owns at least 1 starter weapon
        if (inventory.none { it.slot == EquipmentSlot.WEAPON }) {
            inventory.add(0, EquipmentCatalog.createStarterWeapon())
        }

        val dungeonRecords = linkedMapOf<String, DungeonProgressRecord>()
        val rawRecs = root["dungeonRecords"] as? List<*>
        rawRecs?.forEach { elem ->
            val obj = elem as? Map<String, Any?> ?: return@forEach
            val dId = (obj["dungeonId"] as? String)?.takeIf { it.isNotBlank() } ?: return@forEach
            dungeonRecords[dId] = DungeonProgressRecord(
                dungeonId = dId,
                highestClearedDifficultyOrder = (obj["highestCleared"] as? Number)?.toInt() ?: -1,
                bestSurvivalSec = (obj["bestSurvivalSec"] as? Number)?.toFloat()?.coerceAtLeast(0f) ?: 0f,
                bestClearTimeSec = (obj["bestClearTimeSec"] as? Number)?.toFloat()?.coerceAtLeast(0f) ?: 0f,
                clearCount = (obj["clearCount"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
            )
        }

        val claimedQuests = ((root["claimedQuestIds"] as? List<*>) ?: emptyList<Any>()).mapNotNull { it as? String }.toSet()
        val unlockedCosmetics = ((root["unlockedCosmetics"] as? List<*>) ?: emptyList<Any>()).mapNotNull { it as? String }.toSet()
        val claimedRuns = ((root["claimedRunIds"] as? List<*>) ?: emptyList<Any>()).mapNotNull { it as? String }.toSet()

        val txList = mutableListOf<TransactionRecord>()
        val rawTxs = root["transactionHistory"] as? List<*>
        rawTxs?.forEach { elem ->
            val obj = elem as? Map<String, Any?> ?: return@forEach
            val id = (obj["id"] as? String) ?: return@forEach
            txList.add(
                TransactionRecord(
                    id = id,
                    timestampMs = (obj["timestampMs"] as? Number)?.toLong() ?: 0L,
                    offerId = (obj["offerId"] as? String) ?: "",
                    title = (obj["title"] as? String) ?: "",
                    currency = CurrencyType.fromNameOrDefault(obj["currency"] as? String),
                    amount = (obj["amount"] as? Number)?.toInt() ?: 0,
                    summary = (obj["summary"] as? String) ?: ""
                )
            )
        }

        val validEquippedWeaponUid = if (equippedWeaponUid != null && inventory.any { it.uid == equippedWeaponUid && it.slot == EquipmentSlot.WEAPON }) {
            equippedWeaponUid
        } else {
            inventory.first { it.slot == EquipmentSlot.WEAPON }.uid
        }

        // Schema v4 fields (with seamless v3 -> v4 migration defaults)
        val tuViLevel = (root["tuViLevel"] as? Number)?.toInt()
            ?.coerceIn(1, TuViProgressionConfig.MAX_TUVI_LEVEL)
            ?: accountLevel.coerceIn(1, TuViProgressionConfig.MAX_TUVI_LEVEL)
        val tuViExp = (root["tuViExp"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val tribulationPity = (root["tribulationPity"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val tienLuc = (root["tienLuc"] as? Number)?.toInt()?.coerceAtLeast(0)
            ?: TienLucManager.maxTienLucForTuVi(tuViLevel)
        val lastTienLucRegenMs = (root["lastTienLucRegenMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        val lastDailyTienLucDay = (root["lastDailyTienLucDay"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        val linhDan = (root["linhDan"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 3
        val tienTinh = (root["tienTinh"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 2
        val linhThao = (root["linhThao"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 12
        val gearShards = (root["gearShards"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        val mountTier = (root["mountTier"] as? Number)?.toInt()?.coerceIn(1, 5) ?: 1
        val wingHaloTier = (root["wingHaloTier"] as? Number)?.toInt()?.coerceIn(1, 5) ?: 1
        val spiritPetTier = (root["spiritPetTier"] as? Number)?.toInt()?.coerceIn(1, 5) ?: 1
        val equippedArtifact = SupremeArtifactId.fromNameOrDefault(root["equippedArtifact"] as? String)
        val equippedDharma = DharmaFormId.fromNameOrDefault(root["equippedDharma"] as? String)

        val spiritRoots = linkedMapOf<SpiritRootId, Int>()
        val rawRoots = root["spiritRoots"] as? Map<String, Any?>
        rawRoots?.forEach { (k, v) ->
            val rootId = SpiritRootId.fromNameOrNull(k)
            val lv = (v as? Number)?.toInt()?.coerceIn(0, SpiritRootId.MAX_ROOT_LEVEL) ?: 0
            if (rootId != null && lv > 0) spiritRoots[rootId] = lv
        }

        val firstClearIds = ((root["firstClearDungeonIds"] as? List<*>) ?: emptyList<Any>())
            .mapNotNull { it as? String }
            .filter { it.isNotBlank() }
            .toMutableSet()
        // If migrating from v3 where dungeons were already cleared, register them so first-clear cannot be abused
        if (schemaVersion < 4) {
            dungeonRecords.forEach { (dId, rec) ->
                if (rec.highestClearedDifficultyOrder >= 0) firstClearIds.add(dId)
            }
        }
        val lastAfkClaimMs = (root["lastAfkClaimMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        val highestObservedTimeMs = (root["highestObservedTimeMs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L

        return SaveProfile(
            bestSurvivalSec = bestSurvival,
            bestWave = bestWave,
            bestScore = bestScore,
            gamesPlayed = gamesPlayed,
            totalKills = totalKills,
            highestLevel = highestLevel,
            highestWeaponLevel = highestWeaponLevel,
            highestWeaponLabel = highestWeaponLabel,
            soundEnabled = soundEnabled,
            bgmVolume = bgmVolume,
            sfxVolume = sfxVolume,
            weaponVfxAlpha = weaponVfxAlpha,
            orientationMode = orientationMode,
            unlockedAchievements = achievements,
            accountName = accountName,
            accountLevel = accountLevel,
            accountExp = accountExp,
            linhThach = linhThach,
            tienNgoc = tienNgoc,
            earnedTienNgocTotal = earnedTienNgoc,
            purchasedTienNgocTotal = purchasedTienNgoc,
            bossesDefeatedTotal = bossesTotal,
            selectedDungeonId = selectedDungeonId,
            selectedDifficulty = selectedDifficulty,
            materials = materials,
            inventory = inventory,
            equippedWeaponUid = validEquippedWeaponUid,
            equippedAccessories = equippedAcc,
            dungeonRecords = dungeonRecords,
            claimedQuestIds = claimedQuests,
            unlockedCosmetics = unlockedCosmetics,
            equippedCosmeticId = equippedCosmeticId,
            transactionHistory = txList,
            claimedRunIds = claimedRuns,
            tuViLevel = tuViLevel,
            tuViExp = tuViExp,
            tribulationPity = tribulationPity,
            tienLuc = tienLuc,
            lastTienLucRegenMs = lastTienLucRegenMs,
            lastDailyTienLucDay = lastDailyTienLucDay,
            linhDan = linhDan,
            tienTinh = tienTinh,
            linhThao = linhThao,
            gearShards = gearShards,
            mountTier = mountTier,
            wingHaloTier = wingHaloTier,
            spiritPetTier = spiritPetTier,
            equippedArtifact = equippedArtifact,
            equippedDharma = equippedDharma,
            spiritRoots = spiritRoots,
            firstClearDungeonIds = firstClearIds,
            lastAfkClaimMs = lastAfkClaimMs,
            highestObservedTimeMs = highestObservedTimeMs
        )
    }
}

/**
 * Tiny zero-dependency recursive-descent JSON parser for SaveManager (works on both Android & JVM).
 */
private object MiniJson {

    @Suppress("UNCHECKED_CAST")
    fun parseObject(input: String): Map<String, Any?>? {
        val parser = Parser(input)
        val result = parser.parseValue()
        parser.skipWs()
        if (!parser.isAtEnd()) return null
        return result as? Map<String, Any?>
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= s.length

        fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun parseValue(): Any? {
            skipWs()
            if (pos >= s.length) throw IllegalArgumentException("Unexpected EOF")
            return when (s[pos]) {
                '{' -> parseObj()
                '[' -> parseArr()
                '"' -> parseStr()
                't', 'f' -> parseBool()
                'n' -> parseNull()
                else -> parseNum()
            }
        }

        private fun parseObj(): Map<String, Any?> {
            pos++ // '{'
            val map = linkedMapOf<String, Any?>()
            skipWs()
            if (pos < s.length && s[pos] == '}') {
                pos++
                return map
            }
            while (pos < s.length) {
                skipWs()
                val key = parseStr()
                skipWs()
                if (pos >= s.length || s[pos] != ':') throw IllegalArgumentException("Expected ':'")
                pos++
                val value = parseValue()
                map[key] = value
                skipWs()
                if (pos < s.length && s[pos] == ',') {
                    pos++
                } else if (pos < s.length && s[pos] == '}') {
                    pos++
                    return map
                } else {
                    throw IllegalArgumentException("Expected ',' or '}'")
                }
            }
            throw IllegalArgumentException("Unterminated object")
        }

        private fun parseArr(): List<Any?> {
            pos++ // '['
            val list = mutableListOf<Any?>()
            skipWs()
            if (pos < s.length && s[pos] == ']') {
                pos++
                return list
            }
            while (pos < s.length) {
                list.add(parseValue())
                skipWs()
                if (pos < s.length && s[pos] == ',') {
                    pos++
                } else if (pos < s.length && s[pos] == ']') {
                    pos++
                    return list
                } else {
                    throw IllegalArgumentException("Expected ',' or ']'")
                }
            }
            throw IllegalArgumentException("Unterminated array")
        }

        private fun parseStr(): String {
            if (s[pos] != '"') throw IllegalArgumentException("Expected '\"'")
            pos++
            val sb = StringBuilder()
            while (pos < s.length) {
                val c = s[pos++]
                if (c == '"') return sb.toString()
                if (c == '\\' && pos < s.length) {
                    when (val esc = s[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseBool(): Boolean {
            return if (s.startsWith("true", pos)) {
                pos += 4; true
            } else if (s.startsWith("false", pos)) {
                pos += 5; false
            } else {
                throw IllegalArgumentException("Invalid boolean")
            }
        }

        private fun parseNull(): Any? {
            if (s.startsWith("null", pos)) {
                pos += 4; return null
            }
            throw IllegalArgumentException("Invalid null")
        }

        private fun parseNum(): Number {
            val start = pos
            if (s[pos] == '-') pos++
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.' || s[pos] == 'e' || s[pos] == 'E' || s[pos] == '+' || s[pos] == '-')) {
                if ((s[pos] == '+' || s[pos] == '-') && pos > start && s[pos - 1] != 'e' && s[pos - 1] != 'E') break
                pos++
            }
            val token = s.substring(start, pos)
            return if (token.contains('.') || token.contains('e') || token.contains('E')) {
                token.toDouble()
            } else {
                token.toLong()
            }
        }
    }
}
