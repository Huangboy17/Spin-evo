package com.example

import com.example.game.core.ChestReward
import com.example.game.core.MatchSummary
import com.example.game.core.SaveManager
import com.example.game.core.SaveProfile
import com.example.game.core.SilentSoundPlayer
import com.example.game.core.UpgradeChoice
import com.example.game.data.CultivationRealmRegistry
import com.example.game.data.PassiveId
import com.example.game.data.RealmAuraStyle
import com.example.game.data.WeaponId
import com.example.game.data.WeaponRegistry
import com.example.game.data.WorldTier
import com.example.game.engine.GameEngine
import com.example.game.stats.CharacterStats
import com.example.game.systems.ChestManager
import com.example.game.systems.EvolutionManager
import com.example.game.systems.PassiveManager
import com.example.game.systems.UpgradePoolManager
import com.example.game.systems.WeaponManager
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
 * Automated JVM verification suite covering ALL 12 mandatory logic tests (Section XV)
 * plus Armor minimum-damage, ĐỘT PHÁ badge rules, Boss/Wave simulation, and SaveManager tests.
 */
class SpinEvoEngineTest {

    private fun newEngine(seed: Int = 42): GameEngine {
        val engine = GameEngine(SilentSoundPlayer(), Random(seed))
        engine.startNewMatch(WeaponId.THANH_PHONG_KIEM)
        return engine
    }

    // TEST 1: Thanh Phong Kiếm Lv4, chưa có Ngự Kiếm Tâm Pháp -> Không xuất hiện thẻ tiến hóa Lv5.
    @Test
    fun test01_lv4WeaponWithoutPairedPassiveNeverShowsEvolution() {
        val wm = WeaponManager().apply {
            reset(WeaponId.THANH_PHONG_KIEM)
            setLevelForTest(WeaponId.THANH_PHONG_KIEM, 4)
        }
        val pm = PassiveManager().apply { reset() }
        val stats = CharacterStats()

        assertFalse(EvolutionManager.canEvolve(WeaponId.THANH_PHONG_KIEM, wm, pm))
        val validWeapons = UpgradePoolManager.buildValidWeaponPool(wm, pm)
        assertFalse(
            "Thanh Phong Kiếm Lv4 without Ngự Kiếm Tâm Pháp must be excluded from valid weapon pool",
            validWeapons.contains(WeaponId.THANH_PHONG_KIEM)
        )

        repeat(40) { seed ->
            val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(seed))
            val hasEvo = choices.any {
                it is UpgradeChoice.WeaponUpgrade &&
                    it.weapon.id == WeaponId.THANH_PHONG_KIEM &&
                    (it.nextLevel == 5 || it.isEvolution)
            }
            assertFalse("Must never offer Lv5 evolution card without paired passive", hasEvo)
        }
    }

    // TEST 2: Thanh Phong Kiếm Lv4, có Ngự Kiếm Tâm Pháp Lv1 -> Có thể xuất hiện thẻ Vạn Kiếm Quy Tông Lv5.
    @Test
    fun test02_lv4WeaponWithPairedPassiveCanShowGodTierEvolution() {
        val wm = WeaponManager().apply {
            reset(WeaponId.THANH_PHONG_KIEM)
            setLevelForTest(WeaponId.THANH_PHONG_KIEM, 4)
        }
        val stats = CharacterStats()
        val pm = PassiveManager().apply {
            reset()
            upgradeOrAdd(PassiveId.NGU_KIEM_TAM_PHAP, stats)
        }

        assertTrue(EvolutionManager.canEvolve(WeaponId.THANH_PHONG_KIEM, wm, pm))
        assertTrue(UpgradePoolManager.buildValidWeaponPool(wm, pm).contains(WeaponId.THANH_PHONG_KIEM))

        var foundEvolutionCard = false
        for (seed in 0 until 50) {
            val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(seed))
            val evoCard = choices.filterIsInstance<UpgradeChoice.WeaponUpgrade>().firstOrNull {
                it.weapon.id == WeaponId.THANH_PHONG_KIEM && it.isEvolution && it.nextLevel == 5
            }
            if (evoCard != null) {
                assertEquals("Vạn Kiếm Quy Tông", evoCard.weapon.evolvedName)
                foundEvolutionCard = true
                break
            }
        }
        assertTrue("Expected Vạn Kiếm Quy Tông Lv5 evolution card to appear", foundEvolutionCard)
    }

    // TEST 3: Đã có 5 vũ khí -> Không xuất hiện vũ khí mới trong Level-Up.
    @Test
    fun test03_fiveOwnedWeaponsNeverOfferNewWeapons() {
        val owned = listOf(
            WeaponId.THANH_PHONG_KIEM,
            WeaponId.BAT_QUAI_LUAN,
            WeaponId.LIET_HOA_PHU,
            WeaponId.NGU_LOI_CHU,
            WeaponId.BANG_PHACH_CHAM
        )
        val wm = WeaponManager().apply {
            reset(owned[0])
            owned.forEach { setLevelForTest(it, 1) }
        }
        val pm = PassiveManager().apply { reset() }
        val stats = CharacterStats()

        val validPool = UpgradePoolManager.buildValidWeaponPool(wm, pm)
        assertTrue(validPool.all { it in owned })

        repeat(30) { seed ->
            val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(seed))
            val weaponChoices = choices.filterIsInstance<UpgradeChoice.WeaponUpgrade>()
            assertTrue(
                "All offered weapons must be from owned 5 weapons only",
                weaponChoices.all { it.weapon.id in owned && it.currentLevel >= 1 }
            )
        }
    }

    // TEST 4: Đã có 5 võ công -> Không xuất hiện võ công mới trong Level-Up.
    @Test
    fun test04_fiveOwnedPassivesNeverOfferNewPassives() {
        val ownedPassives = listOf(
            PassiveId.NGU_KIEM_TAM_PHAP,
            PassiveId.TAT_PHONG_BO,
            PassiveId.CUU_DUONG_THAN_CONG,
            PassiveId.TU_LINH_QUYET,
            PassiveId.LANG_BA_VI_BO
        )
        val wm = WeaponManager().apply { reset(WeaponId.THANH_PHONG_KIEM) }
        val stats = CharacterStats()
        val pm = PassiveManager().apply {
            reset()
            ownedPassives.forEach { setLevelForTest(it, 1, stats) }
        }

        val validPool = UpgradePoolManager.buildValidPassivePool(pm)
        assertTrue(validPool.all { it in ownedPassives })

        repeat(30) { seed ->
            val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(seed))
            val passiveChoices = choices.filterIsInstance<UpgradeChoice.PassiveUpgrade>()
            assertTrue(
                "All offered passives must be from owned 5 passives only",
                passiveChoices.all { it.passive.id in ownedPassives && it.currentLevel >= 1 }
            )
        }
    }

    // TEST 5: Tất cả vũ khí Lv5 -> Level-Up không có thẻ vũ khí.
    @Test
    fun test05_allFiveWeaponsMaxLv5OfferZeroWeaponCards() {
        val owned = WeaponId.entries.take(5)
        val wm = WeaponManager().apply {
            reset(owned[0])
            owned.forEach { setLevelForTest(it, 5) }
        }
        val pm = PassiveManager().apply { reset() }
        val stats = CharacterStats()

        val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(7))
        assertEquals(0, choices.filterIsInstance<UpgradeChoice.WeaponUpgrade>().size)
        assertEquals(5, choices.filterIsInstance<UpgradeChoice.PassiveUpgrade>().size)
    }

    // TEST 6: Tất cả võ công Lv5 -> Level-Up không có thẻ võ công.
    @Test
    fun test06_allFivePassivesMaxLv5OfferZeroPassiveCards() {
        val wm = WeaponManager().apply { reset(WeaponId.THANH_PHONG_KIEM) }
        val stats = CharacterStats()
        val pm = PassiveManager().apply {
            reset()
            PassiveId.entries.take(5).forEach { setLevelForTest(it, 5, stats) }
        }

        val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(11))
        assertEquals(0, choices.filterIsInstance<UpgradeChoice.PassiveUpgrade>().size)
        assertEquals(5, choices.filterIsInstance<UpgradeChoice.WeaponUpgrade>().size)
    }

    // TEST 7: Tất cả 10 trang bị Lv5 -> Chỉ còn lựa chọn phần thưởng (Heal 30% & +500 Score).
    @Test
    fun test07_allTenEquipmentMaxLv5OfferOnlyFallbackRewards() {
        val wm = WeaponManager().apply {
            reset(WeaponId.THANH_PHONG_KIEM)
            WeaponId.entries.take(5).forEach { setLevelForTest(it, 5) }
        }
        val stats = CharacterStats()
        val pm = PassiveManager().apply {
            reset()
            PassiveId.entries.take(5).forEach { setLevelForTest(it, 5, stats) }
        }

        val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(19))
        assertEquals(2, choices.size)
        assertTrue(choices.contains(UpgradeChoice.Heal30Percent))
        assertTrue(choices.contains(UpgradeChoice.BonusScore500))
    }

    // TEST 8: Mở hòm khi có vũ khí Lv4 đủ điều kiện -> Ưu tiên tiến hóa Cấp Thần.
    @Test
    fun test08_chestPrioritizesGodTierEvolutionWhenEligible() {
        val wm = WeaponManager().apply {
            reset(WeaponId.THANH_PHONG_KIEM)
            setLevelForTest(WeaponId.THANH_PHONG_KIEM, 4)
            setLevelForTest(WeaponId.LIET_HOA_PHU, 1) // Also has normal upgradable weapon
        }
        val stats = CharacterStats()
        val pm = PassiveManager().apply {
            reset()
            setLevelForTest(PassiveId.NGU_KIEM_TAM_PHAP, 1, stats)
        }

        val reward = ChestManager.openChest(wm, pm, stats, currentLevel = 5, rng = Random(99))
        assertTrue("Expected Priority 1 GodTierEvolution reward, got $reward", reward is ChestReward.GodTierEvolution)
        val evo = reward as ChestReward.GodTierEvolution
        assertEquals(WeaponId.THANH_PHONG_KIEM, evo.weapon.id)
        assertEquals(5, wm.getLevel(WeaponId.THANH_PHONG_KIEM))
    }

    // TEST 9: Mở hòm khi có vũ khí Lv4 nhưng thiếu nội tại ghép cặp -> Không được tiến hóa sai điều kiện.
    @Test
    fun test09_chestNeverEvolvesLv4WeaponMissingPairedPassive() {
        repeat(40) { seed ->
            val wm = WeaponManager().apply {
                reset(WeaponId.THANH_PHONG_KIEM)
                setLevelForTest(WeaponId.THANH_PHONG_KIEM, 4)
            }
            val stats = CharacterStats()
            val pm = PassiveManager().apply {
                reset()
                // Own an UNRELATED passive only (NOT Ngự Kiếm Tâm Pháp)
                setLevelForTest(PassiveId.TAT_PHONG_BO, 5, stats)
            }

            val reward = ChestManager.openChest(wm, pm, stats, currentLevel = 6, rng = Random(seed))
            assertFalse("Chest must NEVER evolve a weapon without its paired passive", reward is ChestReward.GodTierEvolution)
            assertEquals("Weapon level must stay strictly at 4", 4, wm.getLevel(WeaponId.THANH_PHONG_KIEM))
        }
    }

    // TEST 10: Nâng Kim Chung Trạo từ Lv1 lên Lv2 -> Max HP và Armor cập nhật chính xác, không cộng trùng.
    @Test
    fun test10_kimChungTraoLv1ToLv2UpdatesHpAndArmorWithoutDuplicateStacking() {
        val stats = CharacterStats()
        val pm = PassiveManager().apply { reset() }

        assertEquals(100f, stats.maxHp, 0.01f)
        assertEquals(0f, stats.armor, 0.01f)

        // Upgrade to Lv1: Armor +2, MaxHP +15% => 115 HP, 2 Armor
        pm.upgradeOrAdd(PassiveId.KIM_CHUNG_TRAO, stats)
        assertEquals(115f, stats.maxHp, 0.01f)
        assertEquals(2f, stats.armor, 0.01f)

        // Re-invoking recalculate multiple times must NEVER double-add!
        stats.recalculate(pm.getOwnedMap())
        stats.recalculate(pm.getOwnedMap())
        assertEquals(115f, stats.maxHp, 0.01f)
        assertEquals(2f, stats.armor, 0.01f)

        // Upgrade to Lv2: Armor +4, MaxHP +30% => 130 HP, 4 Armor
        pm.upgradeOrAdd(PassiveId.KIM_CHUNG_TRAO, stats)
        assertEquals(130f, stats.maxHp, 0.01f)
        assertEquals(4f, stats.armor, 0.01f)
        assertEquals(130f, stats.currentHp, 0.01f)

        // Verify Armor flat reduction & minimum 1 damage rule
        assertEquals(6f, stats.calculateDamageTaken(10f), 0.01f)
        assertEquals(1f, stats.calculateDamageTaken(3f), 0.01f)
    }

    // TEST 11: Nâng nhiều nội tại liên tiếp -> Tất cả chỉ số tính đúng, không bị nhân đôi, đúng trần CDR/Crit.
    @Test
    fun test11_multipleSequentialPassiveUpgradesComputeExactStats() {
        val stats = CharacterStats()
        val pm = PassiveManager().apply { reset() }

        // Max out 5 passives sequentially
        repeat(5) { pm.upgradeOrAdd(PassiveId.NGU_KIEM_TAM_PHAP, stats) } // CDR 40%
        repeat(5) { pm.upgradeOrAdd(PassiveId.TU_LINH_QUYET, stats) }     // Damage +50% => 1.5x
        repeat(5) { pm.upgradeOrAdd(PassiveId.UNG_NHAN_THUAT, stats) }    // Crit 5% + 30% => 35%
        repeat(5) { pm.upgradeOrAdd(PassiveId.HAP_TINH_DAI_PHAP, stats) } // Magnet +150% => 80 * 2.5 = 200px
        repeat(5) { pm.upgradeOrAdd(PassiveId.HOI_XUAN_CONG, stats) }     // Regen Lv5 => 6 HP/s

        // Call recalculate repeatedly to confirm idempotency
        repeat(5) { stats.recalculate(pm.getOwnedMap()) }

        assertEquals(0.40f, stats.cooldownReduction, 0.001f)
        assertEquals(1.50f, stats.damageMultiplier, 0.001f)
        assertEquals(0.35f, stats.critRate, 0.001f)
        assertEquals(200f, stats.expMagnetRadius, 0.01f)
        assertEquals(6f, stats.hpRegenPerSec, 0.01f)

        // Check formula helpers
        assertEquals(150f, stats.finalDamage(100f), 0.01f)
        assertEquals(0.60f, stats.finalCooldown(1.0f), 0.001f)
    }

    // TEST 12: Lên nhiều cấp liên tiếp -> Gameplay tạm dừng và hiển thị lần lượt từng lựa chọn.
    @Test
    fun test12_multiLevelUpFreezesGameplayAndProcessesChoicesSequentially() {
        val engine = newEngine(123)
        // Spawn an enemy and record its position
        engine.step(0.3f)
        val boss = engine.waveManager.spawnBoss(engine.player, engine.pools, 90f, SilentSoundPlayer()) {}
        assertNotNull(boss)
        val bossStartX = boss!!.x
        val bossStartY = boss.y

        // Grant huge EXP enough to gain 3 levels at once!
        val levelsGained = engine.grantPlayerExp(650)
        assertTrue("Expected at least 3 levels gained, got $levelsGained", levelsGained >= 3)
        assertTrue("Simulation must be strictly frozen while Level-Up modal is open", engine.isSimulationFrozen)
        assertEquals(levelsGained, engine.levelUpManager.pendingLevelUps)
        assertNotNull(engine.levelUpManager.activeChoices)

        // Attempt to step simulation while Level-Up modal is open: enemy must NOT move!
        repeat(20) { engine.step(0.016f) }
        assertEquals(bossStartX, boss.x, 0.0001f)
        assertEquals(bossStartY, boss.y, 0.0001f)

        // Select choices sequentially one by one
        for (stepIdx in 0 until levelsGained) {
            val currentChoices = engine.levelUpManager.activeChoices
            assertNotNull("Expected queued choices at step $stepIdx", currentChoices)
            assertTrue(engine.selectLevelUpChoice(currentChoices!!.first()))
        }

        assertEquals(0, engine.levelUpManager.pendingLevelUps)
        assertNull(engine.levelUpManager.activeChoices)
        assertFalse("Simulation must resume once all queued level-ups are chosen", engine.isSimulationFrozen)
    }

    @Test
    fun test13_breakthroughTagOnlyShownWhenPairedWeaponOwned() {
        val wm = WeaponManager().apply { reset(WeaponId.THANH_PHONG_KIEM) }
        val pm = PassiveManager().apply { reset() }
        val stats = CharacterStats()

        // Generate choices across seeds and inspect Passive cards
        for (seed in 0 until 40) {
            val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(seed))
            for (c in choices.filterIsInstance<UpgradeChoice.PassiveUpgrade>()) {
                if (c.passive.id == PassiveId.NGU_KIEM_TAM_PHAP) {
                    assertNotNull("Owned Thanh Phong Kiếm must trigger ĐỘT PHÁ badge", c.breakthroughWeapon)
                    assertEquals(WeaponId.THANH_PHONG_KIEM, c.breakthroughWeapon!!.id)
                } else {
                    assertNull("Unowned paired weapon must NEVER trigger ĐỘT PHÁ badge", c.breakthroughWeapon)
                }
            }
        }
    }

    @Test
    fun test14_allTenWeaponsDataIntegrityAndSaveManagerPersistence() {
        assertEquals(10, WeaponRegistry.all.size)
        for (w in WeaponRegistry.all) {
            assertEquals("Weapon ${w.name} must define Lv1..Lv5", 5, w.levels.size)
            assertTrue(w.evolvedName.isNotBlank())
        }

        val tempDir: File = createTempDirectory("spin_evo_survivor_save").toFile()
        try {
            val sm = SaveManager(tempDir)
            val summary = MatchSummary(
                survivalTimeSec = 195f,
                waveReached = 7,
                kills = 142,
                score = 2650,
                highestLevel = 14,
                strongestWeaponLabel = "Vạn Kiếm Quy Tông (Cấp Thần)",
                strongestWeaponLevel = 5,
                evolvedCount = 2,
                isNewRecord = true
            )
            val (saved, isNew) = sm.recordMatchResult(SaveProfile(), summary, bossesDefeated = 1)
            assertTrue(isNew)
            val loaded = sm.load()
            assertEquals(195f, loaded.bestSurvivalSec, 0.1f)
            assertEquals(7, loaded.bestWave)
            assertEquals(142, loaded.totalKills)
            assertTrue("evo_lv5" in loaded.unlockedAchievements)
            assertTrue("boss_slayer" in loaded.unlockedAchievements)

            // Corrupt save must recover safely
            File(tempDir, "spin_evo_save.json").writeText("{corrupted_json!!")
            assertEquals(0, sm.load().gamesPlayed)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    // TEST 15: Hệ thống 5 Tầng Cảnh Giới (40 Đại Cảnh Giới × 10 Tiểu Cảnh Giới) & Vô Hạn Cảnh Phá Giới (+5% DMG & +5% HP mỗi tầng)
    @Test
    fun test15_cultivationRealmFiveTiersAndPhaGioiBonuses() {
        // 40 Major Realms covering Lv 1..400
        assertEquals(40, CultivationRealmRegistry.majorRealms.size)

        // Tier 1: Phàm Giới – Nhập Đạo (Lv 1..100)
        val lv1 = CultivationRealmRegistry.forLevel(1)
        assertEquals(WorldTier.PHAM_GIOI, lv1.worldTier)
        assertEquals("Phàm Thai Tầng 1", lv1.fullDisplayName)
        assertFalse(lv1.hasLightningSparks)
        assertEquals(0, lv1.phaGioiTier)

        val lv10 = CultivationRealmRegistry.forLevel(10)
        assertEquals("Phàm Thai Đại Viên Mãn", lv10.fullDisplayName)
        assertFalse(CultivationRealmRegistry.isMajorBreakthrough(10))

        val lv11 = CultivationRealmRegistry.forLevel(11)
        assertEquals("Luyện Khí Tầng 1", lv11.fullDisplayName)
        assertTrue(CultivationRealmRegistry.isMajorBreakthrough(11))

        val lv91 = CultivationRealmRegistry.forLevel(91)
        assertEquals("Độ Kiếp Tầng 1", lv91.fullDisplayName)
        assertTrue("Độ Kiếp (Lv 91+) must activate lightning sparks", lv91.hasLightningSparks)
        assertEquals(RealmAuraStyle.LIGHTNING_TRIB, lv91.auraStyle)

        val lv100 = CultivationRealmRegistry.forLevel(100)
        assertEquals("Độ Kiếp Đại Viên Mãn", lv100.fullDisplayName)

        // Tier 2: Tiên Giới – Phi Thăng (Lv 101..200)
        val lv101 = CultivationRealmRegistry.forLevel(101)
        assertEquals(WorldTier.TIEN_GIOI, lv101.worldTier)
        assertEquals("Tán Tiên Tầng 1", lv101.fullDisplayName)
        assertEquals(RealmAuraStyle.SOLAR_FLAME, lv101.auraStyle)
        assertTrue(CultivationRealmRegistry.isMajorBreakthrough(101))

        val lv200 = CultivationRealmRegistry.forLevel(200)
        assertEquals("Tiên Đế Đại Viên Mãn", lv200.fullDisplayName)

        // Tier 3: Thần Giới – Chưởng Khống (Lv 201..300)
        val lv201 = CultivationRealmRegistry.forLevel(201)
        assertEquals(WorldTier.THAN_GIOI, lv201.worldTier)
        assertEquals("Bán Thần Tầng 1", lv201.fullDisplayName)
        assertEquals(RealmAuraStyle.DIVINE_CRIMSON, lv201.auraStyle)

        val lv300 = CultivationRealmRegistry.forLevel(300)
        assertEquals("Chí Tôn Thần Đại Viên Mãn", lv300.fullDisplayName)

        // Tier 4: Hỗn Độn & Hồng Mông (Lv 301..400)
        val lv301 = CultivationRealmRegistry.forLevel(301)
        assertEquals(WorldTier.HON_DON_HONG_MONG, lv301.worldTier)
        assertEquals("Đạo Nguyên Tầng 1", lv301.fullDisplayName)
        assertEquals(RealmAuraStyle.BLACK_HOLE_GOLD, lv301.auraStyle)

        val lv351 = CultivationRealmRegistry.forLevel(351)
        assertEquals("Thái Sơ Cảnh Tầng 1", lv351.fullDisplayName)
        assertEquals(RealmAuraStyle.RAINBOW_PRISM, lv351.auraStyle)

        val lv400 = CultivationRealmRegistry.forLevel(400)
        assertEquals("Siêu Thoát Đại Đạo Đại Viên Mãn", lv400.fullDisplayName)
        assertEquals(0, lv400.phaGioiTier)

        // Tier 5: Vô Hạn Cảnh (Lv 401 -> ∞)
        val lv401 = CultivationRealmRegistry.forLevel(401)
        assertEquals(WorldTier.VO_HAN_CANH, lv401.worldTier)
        assertEquals("Vô Cực Đạo Tổ - Phá Giới Tầng 1", lv401.fullDisplayName)
        assertEquals(1, lv401.phaGioiTier)
        assertEquals(RealmAuraStyle.RAINBOW_PRISM, lv401.auraStyle)
        assertTrue(CultivationRealmRegistry.isMajorBreakthrough(401))

        val lv405 = CultivationRealmRegistry.forLevel(405)
        assertEquals("Vô Cực Đạo Tổ - Phá Giới Tầng 5", lv405.fullDisplayName)
        assertEquals(5, lv405.phaGioiTier)

        // Verify CharacterStats Phá Giới +5% DMG & +5% Max HP stacking cleanly without duplication
        val stats = CharacterStats()
        stats.syncLevel(400, emptyMap())
        assertEquals(1.00f, stats.damageMultiplier, 0.001f)
        assertEquals(100f, stats.maxHp, 0.01f)

        stats.syncLevel(401, emptyMap())
        assertEquals(1.05f, stats.damageMultiplier, 0.001f)
        assertEquals(105f, stats.maxHp, 0.01f)

        stats.syncLevel(405, emptyMap())
        assertEquals(1.25f, stats.damageMultiplier, 0.001f)
        assertEquals(125f, stats.maxHp, 0.01f)

        // Repeated recalculate must NEVER double-stack Phá Giới bonuses
        repeat(5) { stats.recalculate(emptyMap()) }
        assertEquals(1.25f, stats.damageMultiplier, 0.001f)
        assertEquals(125f, stats.maxHp, 0.01f)

        // Combine with passives: Kim Chung Trạo Lv1 (+15% HP) + Tụ Linh Quyết Lv1 (+10% DMG) at Lv 402 (+10% Phá Giới)
        val pm = PassiveManager().apply {
            reset()
            upgradeOrAdd(PassiveId.KIM_CHUNG_TRAO, stats)
            upgradeOrAdd(PassiveId.TU_LINH_QUYET, stats)
        }
        stats.syncLevel(402, pm.getOwnedMap())
        assertEquals(1.20f, stats.damageMultiplier, 0.001f)
        assertEquals(125f, stats.maxHp, 0.01f)
    }
}
