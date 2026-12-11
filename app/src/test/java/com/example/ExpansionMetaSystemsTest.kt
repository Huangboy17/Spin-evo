package com.example

import com.example.game.core.MatchSummary
import com.example.game.core.SaveManager
import com.example.game.core.SaveProfile
import com.example.game.core.SilentSoundPlayer
import com.example.game.data.PassiveId
import com.example.game.data.WeaponId
import com.example.game.dungeon.DifficultyManager
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonManager
import com.example.game.dungeon.DungeonRegistry
import com.example.game.dungeon.RewardManager
import com.example.game.economy.OfflineSafeBillingProvider
import com.example.game.economy.PurchaseOutcome
import com.example.game.economy.QuestManager
import com.example.game.economy.ShopManager
import com.example.game.economy.ShopOfferReward
import com.example.game.economy.ShopTab
import com.example.game.engine.GameEngine
import com.example.game.meta.AccountProgressionManager
import com.example.game.meta.AccountStatsManager
import com.example.game.meta.EquipmentCatalog
import com.example.game.meta.EquipmentEnhancementManager
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.ItemQuality
import com.example.game.meta.MaterialId
import com.example.game.stats.CharacterStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.random.Random

/**
 * Comprehensive verification suite covering Section XVIII Groups 2, 3, 4, and 5:
 * Dungeons, 5 Difficulties, Account Level, Equipment/Qualities/Enhancement, Anti-Double-Stacking,
 * Dual Currency & Atomic Shop, Quests, Anti-Duplicate Reward Settlement, and Save v2 -> v3 Migration.
 */
class ExpansionMetaSystemsTest {

    @Test
    fun test01_fiveDungeonsAndDifficultyUnlockChain() {
        assertEquals(5, DungeonRegistry.all.size)
        val d1 = DungeonRegistry.get("dungeon_1")
        val d2 = DungeonRegistry.get("dungeon_2")

        // New player at Account Lv1: Dungeon 1 Normal unlocked, Hard locked, Dungeon 2 locked
        assertTrue(DungeonManager.isDungeonUnlocked(d1, 1, emptyMap()))
        assertTrue(DungeonManager.isDifficultyUnlocked(d1, DungeonDifficulty.NORMAL, 1, emptyMap()))
        assertFalse(DungeonManager.isDifficultyUnlocked(d1, DungeonDifficulty.HARD, 1, emptyMap()))
        assertFalse(DungeonManager.isDungeonUnlocked(d2, 1, emptyMap()))

        // Settle a Victory on Dungeon 1 Normal -> unlocks Hard & rewards Linh Thạch + Account EXP
        val tempDir = createTempDirectory("spin_evo_dungeon_test").toFile()
        try {
            val sm = SaveManager(tempDir)
            val summary = MatchSummary(
                survivalTimeSec = 195f,
                waveReached = 6,
                kills = 120,
                score = 2200,
                highestLevel = 8,
                strongestWeaponLabel = "Thanh Phong Kiếm Lv.4",
                strongestWeaponLevel = 4,
                evolvedCount = 0,
                isNewRecord = false,
                runId = "run_unique_001",
                victory = true,
                dungeonId = d1.id,
                dungeonName = d1.name,
                difficulty = DungeonDifficulty.NORMAL,
                elitesKilled = 3,
                bossesDefeated = 1
            )
            val (afterWin, _, report) = sm.settleDungeonRun(SaveProfile(), summary, Random(7))
            assertNotNull(report)
            assertTrue(report!!.victory)
            assertEquals(DungeonDifficulty.HARD, report.unlockedNextDifficulty)
            assertTrue(DungeonManager.isDifficultyUnlocked(d1, DungeonDifficulty.HARD, afterWin.accountLevel, afterWin.dungeonRecords))
            assertTrue(afterWin.linhThach > SaveProfile().linhThach)

            // Idempotency: re-settling the SAME runId must NOT duplicate rewards!
            val goldBeforeReplay = afterWin.linhThach
            val (afterDup, _, _) = sm.settleDungeonRun(afterWin, summary, Random(7))
            assertEquals("Duplicate settleDungeonRun with same runId must not grant extra currency", goldBeforeReplay, afterDup.linhThach)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun test02_antiQuitAbuseAndVictoryVsDefeatRewards() {
        val d1 = DungeonRegistry.get("dungeon_1")
        // Instant quit (<12s & <5 kills) must yield 0 rewards
        val quitReward = RewardManager.calculateRunRewards(
            dungeon = d1,
            difficulty = DungeonDifficulty.NORMAL,
            victory = false,
            survivalTimeSec = 4f,
            kills = 1,
            elitesKilled = 0,
            bossesDefeated = 0,
            bonusLinhThachPickedUp = 0,
            rng = Random(1)
        )
        assertEquals(0, quitReward.accountExpGained)
        assertEquals(0, quitReward.linhThachGained)

        // Meaningful defeat yields partial EXP & gold, strictly less than Victory
        val defeatReward = RewardManager.calculateRunRewards(
            dungeon = d1,
            difficulty = DungeonDifficulty.NORMAL,
            victory = false,
            survivalTimeSec = 95f,
            kills = 45,
            elitesKilled = 1,
            bossesDefeated = 0,
            bonusLinhThachPickedUp = 10,
            rng = Random(2)
        )
        val victoryReward = RewardManager.calculateRunRewards(
            dungeon = d1,
            difficulty = DungeonDifficulty.NORMAL,
            victory = true,
            survivalTimeSec = 185f,
            kills = 120,
            elitesKilled = 2,
            bossesDefeated = 1,
            bonusLinhThachPickedUp = 10,
            rng = Random(2)
        )
        assertTrue(defeatReward.accountExpGained > 0)
        assertTrue(victoryReward.accountExpGained > defeatReward.accountExpGained)
        assertTrue(victoryReward.linhThachGained > defeatReward.linhThachGained)

        // Difficulty scaling stays bounded (never infinite!)
        val maxScale = DifficultyManager.computeScaling(DungeonRegistry.get("dungeon_5"), DungeonDifficulty.CHALLENGE)
        assertTrue(maxScale.hpMult <= 12.5f)
        assertTrue(maxScale.dmgMult <= 4.8f)
        assertEquals(3, maxScale.bossPhases)
    }

    @Test
    fun test03_equipmentStatsEnhancementAndZeroDoubleStacking() {
        val epicBlade = EquipmentCatalog.createWeaponInstance(
            weaponId = WeaponId.HUYEN_THIET_DAO,
            quality = ItemQuality.EPIC,
            uid = "wp_test_epic",
            enhanceLevel = 0
        )
        val enhancedBlade = epicBlade.copy(enhanceLevel = 6)

        val statsLv0 = epicBlade.computeStats()
        val statsLv6 = enhancedBlade.computeStats()
        assertTrue("Enhancement +6 must increase weapon damage bonus", statsLv6.damagePercent > statsLv0.damagePercent)

        val meta = AccountStatsManager.computeMetaBonuses(
            accountLevel = 8,
            equippedWeapon = enhancedBlade,
            equippedAccessories = emptyMap()
        )
        assertEquals(WeaponId.HUYEN_THIET_DAO, meta.startingWeaponId)

        // Apply to CharacterStats and recalculate repeatedly -> MUST NEVER double-stack!
        val cs = CharacterStats()
        cs.resetToBase(meta)
        val hpOnce = cs.maxHp
        val dmgOnce = cs.damageMultiplier
        repeat(10) {
            cs.recalculate(mapOf(PassiveId.TU_LINH_QUYET to 2))
        }
        val hpAfterPassives = cs.maxHp
        val dmgAfterPassives = cs.damageMultiplier
        repeat(10) {
            cs.recalculate(mapOf(PassiveId.TU_LINH_QUYET to 2))
        }
        assertEquals(hpAfterPassives, cs.maxHp, 0.001f)
        assertEquals(dmgAfterPassives, cs.damageMultiplier, 0.001f)
        assertTrue(hpOnce > CharacterStats.BASE_MAX_HP)
        assertTrue(dmgOnce > CharacterStats.BASE_DAMAGE_MULT)

        // Starting a match equips the chosen starting weapon at Lv1 inside combat
        val engine = GameEngine(SilentSoundPlayer(), Random(99))
        engine.startNewMatch(
            startingWeapon = meta.startingWeaponId,
            dungeon = DungeonRegistry.get("dungeon_1"),
            difficulty = DungeonDifficulty.NORMAL,
            metaBonuses = meta
        )
        assertEquals(1, engine.weaponManager.getLevel(WeaponId.HUYEN_THIET_DAO))
        assertEquals(0, engine.weaponManager.getLevel(WeaponId.THANH_PHONG_KIEM))
        assertEquals(hpOnce, engine.stats.maxHp, 0.01f)
    }

    @Test
    fun test04_shopAtomicPurchasesCurrencyGuardsAndOfflineBillingHonesty() {
        val weaponOffer = ShopManager.offersForTab(ShopTab.WEAPONS).first() // Uncommon Thanh Phong Kiếm (180 LT)

        // 1. Insufficient balance rejected without altering profile
        val poorProfile = SaveProfile(linhThach = 50)
        val poorRes = ShopManager.purchase(poorProfile, weaponOffer)
        assertTrue(poorRes is PurchaseOutcome.Rejected)

        // 2. Sufficient balance deducts exact price, adds item, and records transaction
        val richProfile = SaveProfile(linhThach = 500)
        val buyRes = ShopManager.purchase(richProfile, weaponOffer)
        assertTrue("Expected purchase success, got $buyRes", buyRes is PurchaseOutcome.Success)
        val afterBuy = (buyRes as PurchaseOutcome.Success).updatedProfile
        assertEquals(500 - weaponOffer.price, afterBuy.linhThach)
        assertEquals(richProfile.inventory.size + 1, afterBuy.inventory.size)
        assertEquals(1, afterBuy.transactionHistory.size)

        // 3. Re-buying the same owned unique weapon is rejected (no duplicate purchase waste!)
        val dupBuy = ShopManager.purchase(afterBuy, weaponOffer)
        assertTrue("Already-owned unique gear must be rejected", dupBuy is PurchaseOutcome.Rejected)

        // 4. Real-money Tiên Ngọc Billing SKU MUST NEVER fake success offline!
        val billingOffer = ShopManager.offersForTab(ShopTab.TIEN_NGOC).first { it.reward is ShopOfferReward.BillingTienNgocPack }
        val billingRes = ShopManager.purchase(afterBuy, billingOffer, OfflineSafeBillingProvider())
        assertTrue("Offline billing pack must not simulate fake payment", billingRes is PurchaseOutcome.Rejected)

        // 5. Quests can only be claimed once (no infinite currency!)
        val readyProfile = SaveProfile(totalKills = 40)
        val claimedOnce = QuestManager.claimQuest(readyProfile, "q_kills_30")
        assertNotNull(claimedOnce)
        assertTrue(claimedOnce!!.linhThach > readyProfile.linhThach)
        assertNull("Quest must not be claimable twice", QuestManager.claimQuest(claimedOnce, "q_kills_30"))
    }

    @Test
    fun test05_saveV2MigrationAndV3FullPersistenceRoundTrip() {
        val tempDir: File = createTempDirectory("spin_evo_migration_test").toFile()
        try {
            // Write a genuine legacy Schema v2 save file
            val legacyV2Json = """
                {
                  "schemaVersion": 2,
                  "bestSurvivalSec": 215.5,
                  "bestWave": 8,
                  "bestScore": 3400,
                  "gamesPlayed": 6,
                  "totalKills": 420,
                  "highestLevel": 15,
                  "highestWeaponLevel": 5,
                  "highestWeaponLabel": "Vạn Kiếm Quy Tông (Cấp Thần)",
                  "soundEnabled": false,
                  "unlockedAchievements": ["first_blood", "evo_lv5"]
                }
            """.trimIndent()
            File(tempDir, "spin_evo_save.json").writeText(legacyV2Json, Charsets.UTF_8)

            val sm = SaveManager(tempDir)
            val migrated = sm.load()

            // Verify ZERO old progress was lost!
            assertEquals(215.5f, migrated.bestSurvivalSec, 0.1f)
            assertEquals(8, migrated.bestWave)
            assertEquals(3400, migrated.bestScore)
            assertEquals(6, migrated.gamesPlayed)
            assertEquals(420, migrated.totalKills)
            assertEquals(15, migrated.highestLevel)
            assertEquals(5, migrated.highestWeaponLevel)
            assertFalse(migrated.soundEnabled)
            assertTrue("evo_lv5" in migrated.unlockedAchievements)
            assertTrue("Migrated profile must own starter weapon", migrated.inventory.isNotEmpty())
            assertTrue("Migrated profile receives starter Linh Thạch", migrated.linhThach >= 150)

            // Now modify v3 meta fields, save, and reload cleanly
            val rareRing = EquipmentCatalog.createAccessoryInstance(
                EquipmentCatalog.accessoryTemplates.first { it.slot == EquipmentSlot.RING_LEFT },
                ItemQuality.RARE,
                "ring_saved_1",
                enhanceLevel = 4
            )
            val v3Profile = migrated.copy(
                accountLevel = 7,
                accountExp = 185,
                linhThach = 940,
                tienNgoc = 45,
                materials = mapOf(MaterialId.ENHANCE_STONE to 18, MaterialId.SPIRIT_ESSENCE to 5),
                inventory = migrated.inventory + rareRing,
                equippedAccessories = mapOf(EquipmentSlot.RING_LEFT to rareRing.uid),
                claimedQuestIds = setOf("q_kills_30")
            )
            sm.save(v3Profile)

            val reloaded = sm.load()
            assertEquals(7, reloaded.accountLevel)
            assertEquals(185, reloaded.accountExp)
            assertEquals(940, reloaded.linhThach)
            assertEquals(45, reloaded.tienNgoc)
            assertEquals(18, reloaded.materials[MaterialId.ENHANCE_STONE])
            assertEquals(5, reloaded.materials[MaterialId.SPIRIT_ESSENCE])
            assertEquals(rareRing.uid, reloaded.equippedAccessories[EquipmentSlot.RING_LEFT])
            assertEquals(4, reloaded.inventory.first { it.uid == rareRing.uid }.enhanceLevel)
            assertTrue("q_kills_30" in reloaded.claimedQuestIds)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun test06_accountProgressionAndEnhancementCostIntegrity() {
        val lvOut = AccountProgressionManager.applyAccountExp(1, 0, 500)
        assertTrue(lvOut.newLevel > 1)
        assertTrue(lvOut.levelsGained >= 1)
        assertTrue(lvOut.milestoneLinhThachBonus > 0)

        val item = EquipmentCatalog.createStarterWeapon()
        var prevGold = 0
        for (lv in 0 until EquipmentEnhancementManager.MAX_ENHANCE_LEVEL) {
            val cost = EquipmentEnhancementManager.costForNextLevel(item.copy(enhanceLevel = lv))
            assertNotNull(cost)
            assertTrue("Enhance cost must escalate", cost!!.linhThach > prevGold)
            prevGold = cost.linhThach
        }
        assertNull(EquipmentEnhancementManager.costForNextLevel(item.copy(enhanceLevel = 10)))
    }
}
