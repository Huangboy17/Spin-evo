package com.example

import com.example.game.balance.BattleSpeedOption
import com.example.game.balance.CombatPowerManager
import com.example.game.balance.PowerReadinessTier
import com.example.game.core.SaveProfile
import com.example.game.core.SilentSoundPlayer
import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.MountTier
import com.example.game.cultivation.SpiritPetTier
import com.example.game.cultivation.SpiritRootId
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.WingHaloTier
import com.example.game.data.WeaponId
import com.example.game.data.WeaponRegistry
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonRegistry
import com.example.game.engine.GameEngine
import com.example.game.meta.AccountStatsManager
import com.example.game.meta.EquipmentCatalog
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.ItemQuality
import com.example.ui.EquipmentVaultTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Verifies:
 * 1. Unified CombatPowerManager reflecting all progression pillars (single source of truth).
 * 2. Rebalanced Lv5 God-Tier Weapons vs Combat Power across 8 simulation scenarios (Section 1.8).
 * 3. Bounded PowerRatio & Damage Diminishing Returns (no instant Boss deletion).
 * 4. Safe Sub-Stepped Battle Speed (1x / 1.5x / 2x) + Pause Invariant (Section 4).
 * 5. Strict Slot-Filtered Equipment Vault Categories (Section 3).
 */
class BalanceAndSpeedTest {

    @Test
    fun test01_unifiedCombatPowerReflectsEveryPillarAndMatchesAccountStatsManager() {
        val rookie = SaveProfile()
        val rookieCp = CombatPowerManager.computeTotalPower(rookie.computeMetaBonuses(), rookie.tuViLevel)
        assertEquals(rookieCp, AccountStatsManager.computeCombatPower(rookie.computeMetaBonuses(), rookie.tuViLevel))

        val upgradedWeapon = EquipmentCatalog.createWeaponInstance(WeaponId.THANH_PHONG_KIEM, ItemQuality.LEGENDARY, "wp_leg", enhanceLevel = 8)
        val veteran = rookie.copy(
            tuViLevel = 22,
            mountTier = MountTier.THAI_CO_THAN_LONG.tier,
            wingHaloTier = WingHaloTier.HONG_MONG_THAI_CUC_HOAN.tier,
            spiritPetTier = SpiritPetTier.HON_DON_LONG.tier,
            equippedArtifact = SupremeArtifactId.THAI_CUC_DO,
            equippedDharma = DharmaFormId.HONG_MONG_PHAP_TUONG,
            spiritRoots = mapOf(SpiritRootId.PHONG to 10, SpiritRootId.HOA to 8),
            inventory = rookie.inventory + upgradedWeapon,
            equippedWeaponUid = upgradedWeapon.uid
        )
        val breakdown = CombatPowerManager.computeBreakdown(veteran.computeMetaBonuses(), veteran.tuViLevel)
        assertTrue(breakdown.fromTuViAndRealm > 0)
        assertTrue(breakdown.fromStatsAndGear > 0)
        assertTrue(breakdown.fromMount > 0)
        assertTrue(breakdown.fromWingHalo > 0)
        assertTrue(breakdown.fromSpiritPet > 0)
        assertTrue(breakdown.fromArtifactAndDharma > 0)
        assertTrue(breakdown.fromSpiritRoots > 0)
        assertTrue("Veteran CP (${breakdown.totalPower}) must vastly exceed Rookie CP ($rookieCp)", breakdown.totalPower > rookieCp * 4)
    }

    @Test
    fun test02_lv5GodTierRebalanceAndEightScenarioPowerSimulation() {
        // 1. Verify no Lv5 weapon has a broken +300% raw DPS jump over Lv4!
        for (w in WeaponRegistry.all) {
            val lv4 = w.statsForLevel(4)
            val lv5 = w.statsForLevel(5)
            val dps4 = (lv4.damage * lv4.projectileCount) / lv4.cooldownSec
            val dps5 = (lv5.damage * lv5.projectileCount) / lv5.cooldownSec
            val ratio = dps5 / dps4
            assertTrue("${w.name} Lv5 should stay stronger than Lv4 (got ratio=$ratio)", ratio >= 1.25f)
            assertTrue("${w.name} Lv5 raw DPS jump must stay bounded <= 2.35x (got ratio=$ratio)", ratio <= 2.35f)
        }

        // 2. Simulate Low-CP player WITH Lv5 weapon vs Recommended-CP player WITH Lv4 weapon in Dungeon 3 (Liệt Diệm Sơn, Rec CP = 3600)
        val lowCpMult = CombatPowerManager.computeCharacterPowerMultiplier(characterPower = 650, dungeonId = "dungeon_3", difficulty = DungeonDifficulty.NORMAL)
        val recCpMult = CombatPowerManager.computeCharacterPowerMultiplier(characterPower = 3600, dungeonId = "dungeon_3", difficulty = DungeonDifficulty.NORMAL)
        val whaleCpMult = CombatPowerManager.computeCharacterPowerMultiplier(characterPower = 40_000, dungeonId = "dungeon_3", difficulty = DungeonDifficulty.NORMAL)

        assertTrue("Low-CP player in PB3 must be penalized (<0.70x, got $lowCpMult)", lowCpMult < 0.70f)
        assertEquals("Recommended-CP player deals exact 1.00x baseline", 1.00f, recCpMult, 0.01f)
        assertTrue("Over-powered player must be capped <= 1.75x (got $whaleCpMult)", whaleCpMult <= 1.75f)
        assertTrue("Over-powered player still feels stronger than baseline (>1.40x, got $whaleCpMult)", whaleCpMult > 1.40f)

        // Diminishing returns above 3.2x total damage multiplier
        val rawHuge = 6.0f
        val drApplied = CombatPowerManager.applyDamageDiminishingReturns(rawHuge)
        assertTrue("Diminishing returns must soften 6.0x damage multiplier below 5.0x (got $drApplied)", drApplied < 5.0f && drApplied > 3.5f)

        // Readiness evaluation across tiers
        assertEquals(PowerReadinessTier.BELOW_MINIMUM, CombatPowerManager.evaluateReadiness(600, "dungeon_3", DungeonDifficulty.NORMAL))
        assertEquals(PowerReadinessTier.CHALLENGING, CombatPowerManager.evaluateReadiness(2600, "dungeon_3", DungeonDifficulty.NORMAL))
        assertEquals(PowerReadinessTier.BALANCED, CombatPowerManager.evaluateReadiness(3800, "dungeon_3", DungeonDifficulty.NORMAL))
        assertEquals(PowerReadinessTier.DOMINANT, CombatPowerManager.evaluateReadiness(6500, "dungeon_3", DungeonDifficulty.NORMAL))
    }

    @Test
    fun test03_battleSpeed1x15x2xSynchronizesSimulationAndRespectsPause() {
        val e1 = GameEngine(SilentSoundPlayer(), Random(11))
        val e15 = GameEngine(SilentSoundPlayer(), Random(11))
        val e2 = GameEngine(SilentSoundPlayer(), Random(11))

        val d1 = DungeonRegistry.get("dungeon_1")
        e1.startNewMatch(dungeon = d1)
        e15.startNewMatch(dungeon = d1)
        e2.startNewMatch(dungeon = d1)

        assertEquals(BattleSpeedOption.X1, e1.battleSpeed)
        assertEquals(BattleSpeedOption.X1_5, e15.cycleBattleSpeed())
        e2.setBattleSpeed(BattleSpeedOption.X2)
        assertEquals(BattleSpeedOption.X2, e2.battleSpeed)

        // Step 60 frames at 1/60s each -> ~1.0s at 1x, ~1.5s at 1.5x, ~2.0s at 2x
        repeat(60) {
            e1.step(1f / 60f)
            e15.step(1f / 60f)
            e2.step(1f / 60f)
        }
        assertEquals(1.0f, e1.elapsedMatchSec, 0.04f)
        assertEquals(1.5f, e15.elapsedMatchSec, 0.05f)
        assertEquals(2.0f, e2.elapsedMatchSec, 0.06f)

        // Strict Pause Invariant even at 2x speed!
        val beforePause = e2.elapsedMatchSec
        e2.setPaused(true)
        repeat(30) { e2.step(1f / 60f) }
        assertEquals("Paused engine at 2x speed must NEVER advance time", beforePause, e2.elapsedMatchSec, 0.0001f)
    }

    @Test
    fun test04_strictEquipmentVaultSlotFilteringPreventsCrossSlotMixing() {
        val weapon = EquipmentCatalog.createStarterWeapon()
        val ring = EquipmentCatalog.createAccessoryInstance(
            EquipmentCatalog.accessoryTemplates.first { it.slot == EquipmentSlot.RING_LEFT },
            ItemQuality.RARE,
            "ring_1"
        )
        val jade = EquipmentCatalog.createAccessoryInstance(
            EquipmentCatalog.accessoryTemplates.first { it.slot == EquipmentSlot.JADE_PENDANT },
            ItemQuality.EPIC,
            "jade_1"
        )
        val inv = listOf(weapon, ring, jade)

        // Every EquipmentSlot has a dedicated EquipmentVaultTab
        val coveredSlots = EquipmentVaultTab.entries.mapNotNull { it.slotFilter }.toSet()
        assertEquals(EquipmentSlot.entries.toSet(), coveredSlots)

        // Filtering for Tụ Linh Giới (RING_LEFT) returns ONLY the ring
        val onlyRings = inv.filter { it.slot == EquipmentVaultTab.RING.slotFilter }
        assertEquals(1, onlyRings.size)
        assertEquals(ring.uid, onlyRings.first().uid)

        // Filtering for Hộ Hồn Ngọc (JADE_PENDANT) returns ONLY the jade pendant
        val onlyJades = inv.filter { it.slot == EquipmentVaultTab.JADE.slotFilter }
        assertEquals(1, onlyJades.size)
        assertEquals(jade.uid, onlyJades.first().uid)
    }
}
