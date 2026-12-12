package com.example

import com.example.game.core.MatchSummary
import com.example.game.core.SaveManager
import com.example.game.core.SaveProfile
import com.example.game.core.SilentSoundPlayer
import com.example.game.cultivation.AfkSpiritArrayManager
import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.DungeonTuViPolicy
import com.example.game.cultivation.EquipmentSynthesisManager
import com.example.game.cultivation.MountTier
import com.example.game.cultivation.SpiritPetTier
import com.example.game.cultivation.SpiritRootId
import com.example.game.cultivation.SpiritRootManager
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.TienLucManager
import com.example.game.cultivation.TuViManager
import com.example.game.cultivation.TuViProgressionConfig
import com.example.game.cultivation.TuViSubStage
import com.example.game.cultivation.WingHaloTier
import com.example.game.data.WeaponId
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonProgressRecord
import com.example.game.dungeon.DungeonRegistry
import com.example.game.engine.GameEngine
import com.example.game.meta.AccountStatsManager
import com.example.game.meta.EquipmentCatalog
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.ItemQuality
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
 * Comprehensive verification suite covering the Pure Xianxia Cultivation Expansion (Sections II–XV):
 * - 40 Major Realms (160 Tu Vi Tiers) & Độ Kiếp Breakthrough + Failure Protection
 * - Weighted Tu Vi gain (8%/8%/18%/60%/6%), Defeat vs Victory vs Revive+Victory
 * - Over-level Diminishing Returns (100%/60%/30%/10%/5%) & First-Clear Exemption
 * - Tiên Lực (Stamina) Regeneration & Entry Gating
 * - 8 Spirit Roots mapped 1-to-1 to all 10 Weapons (zero double-stacking)
 * - 6 Xianxia Pillars (3-to-1 Synthesis protecting equipped gear, Active Chí Bảo, 8s Pháp Tướng)
 * - Tụ Linh Trận AFK 12h Cap & Clock-Rollback Guard
 * - Save v3 -> v4 Migration & Persistence Round-Trip
 * - Deterministic 5 / 10 / 20 / 50 / 100-Run Progression Curve Simulation
 */
class XianxiaCultivationTest {

    @Test
    fun test01_fortyMajorRealmsStructureAndTribulationBreakthrough() {
        assertEquals(40, TuViProgressionConfig.MAX_MAJOR_REALMS)
        assertEquals(160, TuViProgressionConfig.MAX_TUVI_LEVEL)

        val lv1 = TuViProgressionConfig.resolveRealm(1)
        assertEquals(1, lv1.majorRealmIndex)
        assertEquals(TuViSubStage.SO_KY, lv1.subStage)
        assertFalse(lv1.isAtMajorPeak)

        val lv4 = TuViProgressionConfig.resolveRealm(4)
        assertEquals(1, lv4.majorRealmIndex)
        assertEquals(TuViSubStage.DAI_VIEN_MAN, lv4.subStage)
        assertTrue("Lv4 (Đại Viên Mãn) MUST require Độ Kiếp!", lv4.isAtMajorPeak)

        val lv160 = TuViProgressionConfig.resolveRealm(160)
        assertEquals(40, lv160.majorRealmIndex)
        assertEquals(10, lv160.epoch.index)

        // Gaining massive Tu Vi stops cleanly at Lv4 Đại Viên Mãn awaiting Độ Kiếp (cannot skip Major Realms!)
        val capped = TuViManager.applyTuViGain(1, 0, 50_000)
        assertEquals(4, capped.newTuViLevel)
        assertTrue(capped.awaitingTribulation)

        // Forced Tribulation failure retains 80% EXP & grants +1 pity stack (+12% next attempt)
        val req4 = TuViProgressionConfig.tuViRequiredForNext(4)
        val failRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextFloat(): Float = 0.999f
        }
        val failRes = TuViManager.attemptTribulation(4, req4, extraPillsUsed = 0, pityStacks = 0, rng = failRng)
        assertFalse(failRes.success)
        assertEquals(4, failRes.newTuViLevel)
        assertEquals(1, failRes.newPityStacks)
        assertTrue("Failure must retain ~80% Tu Vi EXP", failRes.newTuViExp >= (req4 * 0.78f).toInt())

        // Forced Tribulation success advances to Major Realm 2 Sơ Kỳ & resets pity
        val okRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextFloat(): Float = 0.01f
        }
        val okRes = TuViManager.attemptTribulation(4, req4 + 20, extraPillsUsed = 2, pityStacks = 1, rng = okRng)
        assertTrue(okRes.success)
        assertEquals(5, okRes.newTuViLevel)
        assertEquals(0, okRes.newPityStacks)
        assertTrue(okRes.rewardTienNgoc > 0)
    }

    @Test
    fun test02_weightedTuViRewardsDefeatVsVictoryVsReviveAndFirstClear() {
        // 1. Defeat before Boss: receives ONLY mobs + elites, ZERO completion, ZERO boss, ZERO first-clear!
        val defeat = DungeonTuViPolicy.calculateTuViRewards(
            dungeonId = "dungeon_1",
            difficulty = DungeonDifficulty.NORMAL,
            playerTuViLevel = 1,
            victory = false,
            nonSummonKills = 90,
            elitesKilled = 2,
            bossesDefeated = 0,
            revivesUsed = 0,
            evolvedCount = 0,
            alreadyFirstCleared = false
        )
        assertTrue(defeat.fromMobs > 0)
        assertTrue(defeat.fromElites > 0)
        assertEquals(0, defeat.fromBoss)
        assertEquals(0, defeat.fromCompletion)
        assertEquals(0, defeat.fromFirstClear)
        assertFalse(defeat.isFirstClear)

        // 2. First-Clear Victory (even after using 1 revive!) grants full completion + Boss + First-Clear bonus
        val firstWinWithRevive = DungeonTuViPolicy.calculateTuViRewards(
            dungeonId = "dungeon_1",
            difficulty = DungeonDifficulty.NORMAL,
            playerTuViLevel = 1,
            victory = true,
            nonSummonKills = 120,
            elitesKilled = 4,
            bossesDefeated = 1,
            revivesUsed = 1,
            evolvedCount = 0,
            alreadyFirstCleared = false
        )
        assertTrue(firstWinWithRevive.isFirstClear)
        assertTrue(firstWinWithRevive.fromCompletion > defeat.totalTuVi * 3)
        assertEquals(DungeonTuViPolicy.specFor("dungeon_1").firstClearBonusTuVi, firstWinWithRevive.fromFirstClear)

        // 3. Mob kills capped at MAX_CREDITED_NORMAL_KILLS (120) so stalling for 10,000 kills cannot exploit!
        val stallRun = DungeonTuViPolicy.calculateTuViRewards(
            dungeonId = "dungeon_1",
            difficulty = DungeonDifficulty.NORMAL,
            playerTuViLevel = 1,
            victory = false,
            nonSummonKills = 10_000,
            elitesKilled = 0,
            bossesDefeated = 0,
            revivesUsed = 0,
            evolvedCount = 0,
            alreadyFirstCleared = true
        )
        val normalDefeat = DungeonTuViPolicy.calculateTuViRewards(
            dungeonId = "dungeon_1",
            difficulty = DungeonDifficulty.NORMAL,
            playerTuViLevel = 1,
            victory = false,
            nonSummonKills = 120,
            elitesKilled = 0,
            bossesDefeated = 0,
            revivesUsed = 0,
            evolvedCount = 0,
            alreadyFirstCleared = true
        )
        assertEquals("Infinite mob stalling must be hard-capped", normalDefeat.fromMobs, stallRun.fromMobs)
    }

    @Test
    fun test03_overLevelLowDungeonPenaltyAndUnlockGating() {
        val d1Spec = DungeonTuViPolicy.specFor("dungeon_1") // rec 1..5
        assertEquals(1.00f, DungeonTuViPolicy.overLevelPenaltyMultiplier(3, d1Spec), 0.001f)
        assertEquals(1.00f, DungeonTuViPolicy.overLevelPenaltyMultiplier(5, d1Spec), 0.001f)
        assertEquals(0.60f, DungeonTuViPolicy.overLevelPenaltyMultiplier(7, d1Spec), 0.001f)
        assertEquals(0.30f, DungeonTuViPolicy.overLevelPenaltyMultiplier(9, d1Spec), 0.001f)
        assertEquals(0.10f, DungeonTuViPolicy.overLevelPenaltyMultiplier(12, d1Spec), 0.001f)
        assertEquals(0.05f, DungeonTuViPolicy.overLevelPenaltyMultiplier(15, d1Spec), 0.001f)

        // First-clear bonus is EXEMPT from over-level penalty
        val overLevelFirst = DungeonTuViPolicy.calculateTuViRewards(
            dungeonId = "dungeon_1",
            difficulty = DungeonDifficulty.NORMAL,
            playerTuViLevel = 15,
            victory = true,
            nonSummonKills = 120,
            elitesKilled = 4,
            bossesDefeated = 1,
            revivesUsed = 0,
            evolvedCount = 1,
            alreadyFirstCleared = false
        )
        assertEquals(0.05f, overLevelFirst.overLevelMultiplier, 0.001f)
        assertEquals(d1Spec.firstClearBonusTuVi, overLevelFirst.fromFirstClear)

        // Dungeon 2 requires BOTH clearing Dungeon 1 AND Tu Vi >= 6
        val d2 = DungeonRegistry.get("dungeon_2")
        val clearedD1 = mapOf("dungeon_1" to DungeonProgressRecord("dungeon_1", highestClearedDifficultyOrder = 0))
        assertFalse("Tu Vi 5 cannot unlock Dungeon 2 even if D1 cleared", DungeonTuViPolicy.isDungeonUnlockedByTuVi(d2, 5, clearedD1))
        assertFalse("Tu Vi 10 cannot unlock Dungeon 2 without clearing D1", DungeonTuViPolicy.isDungeonUnlockedByTuVi(d2, 10, emptyMap()))
        assertTrue("Tu Vi 6 + D1 cleared unlocks Dungeon 2", DungeonTuViPolicy.isDungeonUnlockedByTuVi(d2, 6, clearedD1))
    }

    @Test
    fun test04_eightSpiritRootsMapAllTenWeaponsWithoutDoubleStacking() {
        // Every one of the 10 existing weapons maps to exactly 1 Spirit Root
        for (w in WeaponId.entries) {
            val matchingRoots = SpiritRootId.entries.filter { w in it.affectedWeapons }
            assertEquals("Weapon $w must map to exactly 1 Spirit Root", 1, matchingRoots.size)
        }

        // Upgrading Hỏa Linh Căn increases Liệt Hỏa Phù damage ONLY (not Thanh Phong Kiếm)
        val roots = mapOf(SpiritRootId.HOA to 5) // +20%
        assertEquals(0.20f, SpiritRootManager.weaponElementalDamageBonus(WeaponId.LIET_HOA_PHU, roots), 0.001f)
        assertEquals(0.00f, SpiritRootManager.weaponElementalDamageBonus(WeaponId.THANH_PHONG_KIEM, roots), 0.001f)

        // Meta stat computation with all 6 pillars stays cleanly bounded & never double-stacks
        val meta = AccountStatsManager.computeMetaBonuses(
            accountLevel = 10,
            equippedWeapon = EquipmentCatalog.createStarterWeapon(),
            equippedAccessories = emptyMap(),
            tuViLevel = 12,
            mountTier = MountTier.THANH_LOAN,
            wingHaloTier = WingHaloTier.TU_TIEU_DAO_HOAN,
            spiritPetTier = SpiritPetTier.BANG_PHUONG,
            spiritRoots = roots
        )
        assertEquals(0.12f, meta.contactDamageReduction, 0.001f)
        val engine = GameEngine(SilentSoundPlayer(), Random(42))
        engine.startNewMatch(metaBonuses = meta)
        assertEquals(1.20f, engine.stats.weaponRootMultiplier(WeaponId.LIET_HOA_PHU), 0.001f)
        assertEquals(1.00f, engine.stats.weaponRootMultiplier(WeaponId.THANH_PHONG_KIEM), 0.001f)
    }

    @Test
    fun test05_equipmentSynthesisProtectsEquippedGearAndActiveCombatPillarsWork() {
        val equipped = EquipmentCatalog.createStarterWeapon().copy(uid = "eq_1")
        val spare1 = EquipmentCatalog.createStarterWeapon().copy(uid = "sp_1")
        val spare2 = EquipmentCatalog.createStarterWeapon().copy(uid = "sp_2")
        val spare3 = EquipmentCatalog.createStarterWeapon().copy(uid = "sp_3")

        // Only 2 spares + 1 equipped -> MUST NOT synthesize!
        val groups2 = EquipmentSynthesisManager.findSynthesizableGroups(listOf(equipped, spare1, spare2), setOf(equipped.uid))
        assertTrue("Equipped gear must NEVER be consumed in 3-to-1 synthesis", groups2.isEmpty())

        // 3 spares + 1 equipped -> synthesizes 3 spares into 1 UNCOMMON (Linh Khí), leaving equipped untouched!
        val groups3 = EquipmentSynthesisManager.findSynthesizableGroups(listOf(equipped, spare1, spare2, spare3), setOf(equipped.uid))
        assertEquals(1, groups3.size)
        val res = EquipmentSynthesisManager.synthesizeThreeIntoOne(listOf(equipped, spare1, spare2, spare3), setOf(equipped.uid), groups3[0], "merged_1")
        assertNotNull(res)
        assertEquals(2, res!!.first.size)
        assertTrue(res.first.any { it.uid == equipped.uid })
        assertEquals(ItemQuality.UNCOMMON, res.second.quality)

        // Active Chí Bảo & Pháp Tướng Thiên Địa inside GameEngine
        val engine = GameEngine(SilentSoundPlayer(), Random(77))
        engine.startNewMatch(
            metaBonuses = AccountStatsManager.computeMetaBonuses(
                accountLevel = 1,
                equippedWeapon = equipped,
                equippedAccessories = emptyMap(),
                tuViLevel = 1,
                mountTier = MountTier.THANH_TRUC_PHI_KIEM,
                wingHaloTier = WingHaloTier.THANH_QUANG_HOAN,
                spiritPetTier = SpiritPetTier.THANH_HO,
                equippedArtifact = SupremeArtifactId.DONG_HOANG_CHUNG,
                equippedDharma = DharmaFormId.KIEM_TIEN_PHAP_TUONG
            )
        )
        assertTrue(engine.activateSupremeArtifact())
        assertTrue("Artifact enters cooldown after use", engine.artifactCooldownSec > 30f)
        assertFalse("Cannot re-cast Artifact while on cooldown", engine.activateSupremeArtifact())

        // Pháp Tướng requires 100% Đạo Vận -> 8s x3 DMG & x1.5 Area
        val normalDmg = engine.stats.finalDamage(100f)
        val normalArea = engine.stats.finalArea(100f)
        assertFalse(engine.activateDharmaForm())
        engine.setDaoVanForTest(100f)
        assertTrue(engine.activateDharmaForm())
        assertTrue(engine.stats.dharmaActive)
        assertEquals(normalDmg * 3.0f, engine.stats.finalDamage(100f), 0.1f)
        assertEquals(normalArea * 1.5f, engine.stats.finalArea(100f), 0.1f)
    }

    @Test
    fun test06_tienLucRegenAfk12hCapClockTamperGuardAndSaveV3ToV4Migration() {
        // Tiên Lực regen: 1 point every 5 minutes (300,000 ms) at Lv1
        val synced = TienLucManager.syncTienLuc(storedCurrent = 20, tuViLevel = 1, lastRegenTimestampMs = 1_000_000L, nowMs = 1_000_000L + 10 * 300_000L)
        assertEquals(30, synced.current)

        // AFK Tụ Linh Trận: capped strictly at 12 hours even if 48 hours elapsed
        val preview48h = AfkSpiritArrayManager.previewRewards(
            tuViLevel = 6,
            lastClaimMs = 1_000_000L,
            highestObservedMs = 1_000_000L,
            nowMs = 1_000_000L + 48 * 3_600_000L
        )
        assertEquals(12 * 60, preview48h.accumulatedMinutes)
        assertFalse(preview48h.clockTamperDetected)
        assertTrue(preview48h.linhThach > 0)

        // Clock rollback tamper check
        val tampered = AfkSpiritArrayManager.previewRewards(
            tuViLevel = 6,
            lastClaimMs = 1_000_000L,
            highestObservedMs = 10_000_000L,
            nowMs = 5_000_000L
        )
        assertTrue(tampered.clockTamperDetected)
        assertEquals(0, tampered.linhThach)

        // Save v3 -> v4 Migration & Full v4 Round-Trip
        val tempDir: File = createTempDirectory("spin_evo_v4_test").toFile()
        try {
            val sm = SaveManager(tempDir)
            val v3Json = """
                {
                  "schemaVersion": 3,
                  "bestSurvivalSec": 310.0,
                  "bestWave": 9,
                  "bestScore": 5200,
                  "gamesPlayed": 8,
                  "totalKills": 640,
                  "highestLevel": 18,
                  "highestWeaponLevel": 5,
                  "highestWeaponLabel": "Vạn Kiếm Quy Tông (Cấp Thần)",
                  "soundEnabled": true,
                  "accountName": "Lão Tổ Test",
                  "accountLevel": 7,
                  "accountExp": 120,
                  "linhThach": 850,
                  "tienNgoc": 30,
                  "dungeonRecords": [{"dungeonId":"dungeon_1","highestCleared":0,"bestSurvivalSec":190.0,"bestClearTimeSec":190.0,"clearCount":2}]
                }
            """.trimIndent()
            File(tempDir, "spin_evo_save.json").writeText(v3Json, Charsets.UTF_8)

            val migrated = sm.load()
            assertEquals(7, migrated.tuViLevel)
            assertEquals(850, migrated.linhThach)
            assertTrue("Already-cleared v3 dungeon must be marked first-cleared", "dungeon_1" in migrated.firstClearDungeonIds)

            val updated = migrated.copy(
                tuViLevel = 11,
                tuViExp = 240,
                tienLuc = 44,
                linhDan = 9,
                tienTinh = 7,
                mountTier = 3,
                wingHaloTier = 2,
                spiritPetTier = 2,
                equippedArtifact = SupremeArtifactId.TRU_TIEN_KIEM_TRAN,
                equippedDharma = DharmaFormId.KIM_THAN_PHAP_TUONG,
                spiritRoots = mapOf(SpiritRootId.HOA to 4, SpiritRootId.PHONG to 3)
            )
            sm.save(updated)
            val reloaded = sm.load()
            assertEquals(11, reloaded.tuViLevel)
            assertEquals(240, reloaded.tuViExp)
            assertEquals(44, reloaded.tienLuc)
            assertEquals(3, reloaded.mountTier)
            assertEquals(SupremeArtifactId.TRU_TIEN_KIEM_TRAN, reloaded.equippedArtifact)
            assertEquals(DharmaFormId.KIM_THAN_PHAP_TUONG, reloaded.equippedDharma)
            assertEquals(4, reloaded.spiritRoots[SpiritRootId.HOA])
            assertEquals(3, reloaded.spiritRoots[SpiritRootId.PHONG])
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun test07_hundredRunProgressionCurveSimulation() {
        val tempDir: File = createTempDirectory("spin_evo_sim_100").toFile()
        try {
            val sm = SaveManager(tempDir)
            var profile = SaveProfile()
            val checkpoints = setOf(5, 10, 20, 50, 100)
            val rng = Random(2026)

            println("=== SPIN EVO 100-RUN CULTIVATION PROGRESSION SIMULATION ===")
            for (run in 1..100) {
                // Pick the highest unlocked dungeon for optimal progression
                val bestDungeon = DungeonRegistry.all.lastOrNull { d ->
                    DungeonTuViPolicy.isDungeonUnlockedByTuVi(d, profile.tuViLevel, profile.dungeonRecords)
                } ?: DungeonRegistry.get("dungeon_1")

                // Choose highest unlocked difficulty (up to HARD/NIGHTMARE for realistic progression)
                val diff = DungeonDifficulty.entries.lastOrNull { d ->
                    val prev = d.previousDifficulty()
                    (prev == null || (profile.dungeonRecords[bestDungeon.id]?.hasCleared(prev) == true)) && d.order <= 2
                } ?: DungeonDifficulty.NORMAL

                // Realistic 85% clear rate (15% defeats before Boss)
                val win = (run % 7 != 0)
                val summary = MatchSummary(
                    survivalTimeSec = if (win) 210f else 110f,
                    waveReached = if (win) 7 else 4,
                    kills = if (win) 135 else 65,
                    score = if (win) 2600 else 900,
                    highestLevel = if (win) 11 else 6,
                    strongestWeaponLabel = "Thanh Phong Kiếm Lv.4",
                    strongestWeaponLevel = 4,
                    evolvedCount = if (win && run >= 10) 1 else 0,
                    isNewRecord = false,
                    runId = "sim_run_$run",
                    victory = win,
                    dungeonId = bestDungeon.id,
                    dungeonName = bestDungeon.name,
                    difficulty = diff,
                    elitesKilled = if (win) 4 else 1,
                    bossesDefeated = if (win) 1 else 0,
                    nonSummonKills = if (win) 120 else 60,
                    revivesUsedInRun = 0
                )
                val (afterRun, _, _) = sm.settleDungeonRun(profile, summary, rng)
                profile = afterRun

                // Simulate player claiming ~2h of AFK Tụ Linh Trận every 5 runs & doing Độ Kiếp whenever ready!
                if (run % 5 == 0) {
                    val afk = AfkSpiritArrayManager.previewRewards(profile.tuViLevel, 1_000L, 1_000L, 1_000L + 2 * 3_600_000L)
                    val tvOut = TuViManager.applyTuViGain(profile.tuViLevel, profile.tuViExp, afk.tuViBonus)
                    profile = profile.copy(
                        linhThach = profile.linhThach + afk.linhThach + tvOut.bonusLinhThach,
                        linhThao = profile.linhThao + afk.linhThao,
                        tuViLevel = tvOut.newTuViLevel,
                        tuViExp = tvOut.newTuViExp
                    )
                }

                // Attempt Độ Kiếp if at Đại Viên Mãn peak and full Tu Vi (auto-buying pills if needed)
                val realm = TuViProgressionConfig.resolveRealm(profile.tuViLevel)
                val req = TuViProgressionConfig.tuViRequiredForNext(profile.tuViLevel)
                if (realm.isAtMajorPeak && profile.tuViExp >= req) {
                    val res = TuViManager.attemptTribulation(profile.tuViLevel, profile.tuViExp, extraPillsUsed = 1, pityStacks = profile.tribulationPity, rng = rng)
                    profile = profile.copy(
                        tuViLevel = res.newTuViLevel,
                        tuViExp = res.newTuViExp,
                        tribulationPity = res.newPityStacks,
                        linhThach = profile.linhThach + res.rewardLinhThach,
                        tienNgoc = profile.tienNgoc + res.rewardTienNgoc
                    )
                }

                if (run in checkpoints) {
                    val r = TuViProgressionConfig.resolveRealm(profile.tuViLevel)
                    val unlockedCount = DungeonRegistry.all.count { DungeonTuViPolicy.isDungeonUnlockedByTuVi(it, profile.tuViLevel, profile.dungeonRecords) }
                    println("Run %3d | TuVi Lv.%2d (%s) | Unlocked PB: %d/5 | LT: %6d | TN: %4d | Dan: %3d".format(
                        run, profile.tuViLevel, r.fullTitle, unlockedCount, profile.linhThach, profile.tienNgoc, profile.linhDan
                    ))
                }
            }

            // Sanity assertions: smooth progression — neither stuck at Lv1 nor jumping to Lv160 in 100 runs!
            assertTrue("After 100 runs player should reach at least Tu Vi Lv.18 (got ${profile.tuViLevel})", profile.tuViLevel >= 18)
            assertTrue("After 100 runs player should stay well below Lv.50 so 40-realm endgame remains meaningful (got ${profile.tuViLevel})", profile.tuViLevel <= 45)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
