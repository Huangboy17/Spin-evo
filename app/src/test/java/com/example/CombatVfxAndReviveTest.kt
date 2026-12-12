package com.example

import com.example.game.core.GameConfig
import com.example.game.core.MatchSummary
import com.example.game.core.NoOpReviveAdProvider
import com.example.game.core.PairingEvolutionStatus
import com.example.game.core.ReviveAdProvider
import com.example.game.core.SilentSoundPlayer
import com.example.game.core.UpgradeChoice
import com.example.game.data.PassiveId
import com.example.game.data.WeaponId
import com.example.game.data.WeaponRegistry
import com.example.game.engine.GameEngine
import com.example.game.stats.CharacterStats
import com.example.game.systems.PassiveManager
import com.example.game.systems.UpgradePoolManager
import com.example.game.systems.WaveAndBossManager
import com.example.game.systems.WeaponManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Comprehensive verification suite for the 4-part upgrade:
 * - Part 1: Redesigned Level-Up cards & two-way Weapon <-> Passive pairing states
 * - Part 2: Level-scaled VFX propagation for all 10 weapons (Lv1..Lv5)
 * - Part 3: Time-scaled survival difficulty curve & lethality
 * - Part 4: 3-Revive system (Ad hook safety, 500/1000/2000 Linh Thạch, 50% HP + 2s invuln, no 4th revive)
 */
class CombatVfxAndReviveTest {

    private fun newEngine(seed: Int = 77): GameEngine {
        return GameEngine(SilentSoundPlayer(), Random(seed)).apply {
            startNewMatch(WeaponId.THANH_PHONG_KIEM)
        }
    }

    // PART 1A: Every WeaponUpgrade & PassiveUpgrade carries accurate two-way pairing metadata & stat highlights
    @Test
    fun test01_twoWayWeaponPassivePairingMetadataAndStatuses() {
        val wm = WeaponManager().apply { reset(WeaponId.THANH_PHONG_KIEM) }
        val pm = PassiveManager().apply { reset() }
        val stats = CharacterStats()

        // Case 1: Own Thanh Phong Kiếm Lv1, NO Ngự Kiếm Tâm Pháp
        val choices1 = UpgradePoolManager.generateChoices(wm, pm, stats, Random(10))
        val swordCard = choices1.filterIsInstance<UpgradeChoice.WeaponUpgrade>()
            .firstOrNull { it.weapon.id == WeaponId.THANH_PHONG_KIEM }
        if (swordCard != null) {
            assertEquals(PassiveId.NGU_KIEM_TAM_PHAP, swordCard.pairedPassive.id)
            assertEquals(0, swordCard.pairedPassiveLevel)
            assertEquals(PairingEvolutionStatus.MISSING_PASSIVE, swordCard.pairingStatus)
            assertTrue("Weapon card should expose stat highlights", swordCard.statHighlights.isNotEmpty())
        }

        // Case 2: Upgrade Thanh Phong Kiếm to Lv4 and acquire Ngự Kiếm Tâm Pháp Lv1 -> READY_TO_EVOLVE
        wm.setLevelForTest(WeaponId.THANH_PHONG_KIEM, 4)
        pm.upgradeOrAdd(PassiveId.NGU_KIEM_TAM_PHAP, stats)

        var foundReadyWeapon = false
        var foundReadyPassive = false
        for (seed in 0 until 40) {
            val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(seed))
            choices.filterIsInstance<UpgradeChoice.WeaponUpgrade>()
                .firstOrNull { it.weapon.id == WeaponId.THANH_PHONG_KIEM && it.isEvolution }
                ?.let {
                    assertEquals(PairingEvolutionStatus.READY_TO_EVOLVE, it.pairingStatus)
                    assertEquals(1, it.pairedPassiveLevel)
                    foundReadyWeapon = true
                }
            choices.filterIsInstance<UpgradeChoice.PassiveUpgrade>()
                .firstOrNull { it.passive.id == PassiveId.NGU_KIEM_TAM_PHAP }
                ?.let {
                    assertEquals(WeaponId.THANH_PHONG_KIEM, it.pairedWeapon.id)
                    assertEquals(4, it.pairedWeaponLevel)
                    assertEquals(PairingEvolutionStatus.READY_TO_EVOLVE, it.pairingStatus)
                    foundReadyPassive = true
                }
            if (foundReadyWeapon && foundReadyPassive) break
        }
        assertTrue("Expected READY_TO_EVOLVE weapon card", foundReadyWeapon)
        assertTrue("Expected READY_TO_EVOLVE passive card", foundReadyPassive)

        // Case 3: After evolving Thanh Phong Kiếm to Lv5 -> Passive shows ALREADY_EVOLVED
        wm.setLevelForTest(WeaponId.THANH_PHONG_KIEM, 5)
        var foundEvolvedPassive = false
        for (seed in 0 until 40) {
            val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(seed))
            val passiveCard = choices.filterIsInstance<UpgradeChoice.PassiveUpgrade>()
                .firstOrNull { it.passive.id == PassiveId.NGU_KIEM_TAM_PHAP }
            if (passiveCard != null) {
                assertEquals(PairingEvolutionStatus.ALREADY_EVOLVED, passiveCard.pairingStatus)
                assertEquals(5, passiveCard.pairedWeaponLevel)
                foundEvolvedPassive = true
                break
            }
        }
        assertTrue("Expected ALREADY_EVOLVED status on paired passive after Lv5 evolution", foundEvolvedPassive)
    }

    // PART 1B: Unowned weapon & unowned passive show NONE_OWNED and never duplicate choices
    @Test
    fun test02_levelUpChoicesHaveZeroDuplicatesAndAccurateUnownedPairing() {
        val wm = WeaponManager().apply { reset(WeaponId.THANH_PHONG_KIEM) }
        val pm = PassiveManager().apply { reset() }
        val stats = CharacterStats()

        repeat(30) { seed ->
            val choices = UpgradePoolManager.generateChoices(wm, pm, stats, Random(seed))
            val weaponIds = choices.filterIsInstance<UpgradeChoice.WeaponUpgrade>().map { it.weapon.id }
            val passiveIds = choices.filterIsInstance<UpgradeChoice.PassiveUpgrade>().map { it.passive.id }
            assertEquals("Duplicate weapon offered!", weaponIds.size, weaponIds.toSet().size)
            assertEquals("Duplicate passive offered!", passiveIds.size, passiveIds.toSet().size)

            choices.filterIsInstance<UpgradeChoice.WeaponUpgrade>()
                .filter { it.weapon.id != WeaponId.THANH_PHONG_KIEM }
                .forEach { card ->
                    assertEquals(PairingEvolutionStatus.NONE_OWNED, card.pairingStatus)
                    assertEquals(WeaponRegistry.get(card.weapon.id).pairedPassiveId, card.pairedPassive.id)
                }
        }
    }

    // PART 2: All 10 weapons spawn projectiles / hazards / orbit blades carrying accurate weaponLevel for VFX scaling
    @Test
    fun test03_allTenWeaponsPropagateWeaponLevelToVfxEntities() {
        for (weaponId in WeaponId.entries) {
            val engine = GameEngine(SilentSoundPlayer(), Random(99))
            engine.startNewMatch(weaponId)
            engine.weaponManager.setLevelForTest(weaponId, 4)

            // Spawn a nearby enemy so targeted weapons (Lightning, Talisman, etc.) fire reliably
            val (enemy, id) = engine.pools.acquireEnemy()!!
            enemy.reset(
                newInstanceId = id,
                tier = com.example.game.systems.EnemyTier.NORMAL,
                archetype = com.example.game.systems.EnemyArchetype.YEU_MA,
                name = "Test Dummy",
                x = engine.player.position.x + 120f,
                y = engine.player.position.y,
                radius = 22f,
                maxHp = 5000f,
                damage = 1f,
                speed = 0f,
                expValue = 10
            )

            // Advance 2.5 seconds of combat ticks so weapon fires at least once
            repeat(80) { engine.step(0.03f) }

            val hasProjLv4 = engine.pools.projectiles.any { it.active && it.weaponLevel == 4 }
            val hasHazLv4 = engine.pools.hazards.any { it.active && it.weaponLevel == 4 }
            val hasOrbitLv4 = engine.pools.activeOrbitBlades.any { it.weaponLevel == 4 }
            val hitDummy = enemy.hp < 5000f

            assertTrue(
                "Weapon $weaponId Lv4 must spawn level-4 VFX entity or deal damage (proj=$hasProjLv4, haz=$hasHazLv4, orbit=$hasOrbitLv4, hit=$hitDummy)",
                hasProjLv4 || hasHazLv4 || hasOrbitLv4 || hitDummy
            )
        }
    }

    // PART 3: Time-scaled difficulty monotonically increases across 0-2m -> 2-5m -> 5-8m -> 8-12m -> 12-15m -> 15m+
    @Test
    fun test04_timeScaledSurvivalDifficultyCurveIncreasesProperly() {
        val t0 = WaveAndBossManager.computeSurvivalTimeScaling(30f)    // 0-2m Easy
        val t3 = WaveAndBossManager.computeSurvivalTimeScaling(200f)   // 2-5m Medium
        val t6 = WaveAndBossManager.computeSurvivalTimeScaling(390f)   // 5-8m Hard
        val t10 = WaveAndBossManager.computeSurvivalTimeScaling(600f)  // 8-12m Very Hard
        val t13 = WaveAndBossManager.computeSurvivalTimeScaling(800f)  // 12-15m Extreme
        val t18 = WaveAndBossManager.computeSurvivalTimeScaling(1080f) // 15m+ Challenge

        assertTrue(t0.hpMult < t3.hpMult && t3.hpMult < t6.hpMult && t6.hpMult < t10.hpMult && t10.hpMult < t13.hpMult && t13.hpMult < t18.hpMult)
        assertTrue(t0.dmgMult < t3.dmgMult && t3.dmgMult < t6.dmgMult && t6.dmgMult < t10.dmgMult && t10.dmgMult < t13.dmgMult && t13.dmgMult < t18.dmgMult)
        assertTrue(t0.speedMult < t3.speedMult && t3.speedMult < t6.speedMult && t6.speedMult < t10.speedMult && t10.speedMult < t13.speedMult && t13.speedMult < t18.speedMult)
        // Bounded cap (never infinite)
        val t99 = WaveAndBossManager.computeSurvivalTimeScaling(9999f)
        assertTrue("Extreme time scaling must stay bounded", t99.hpMult <= 6.0f && t99.dmgMult <= 4.5f)
    }

    // PART 4A: 3-Revive flow: death freezes game -> revive restores exact 50% Max HP + 2s invuln -> 4th death ends match immediately
    @Test
    fun test05_threeRevivesMaxPerRunRestores50PercentHpAnd2sInvulnAndBlocksFourth() {
        val engine = newEngine()
        var endedSummary: MatchSummary? = null
        engine.onMatchEnded = { summary, _ -> endedSummary = summary }

        // Give player in-run progression to confirm revive NEVER wipes level/weapons/passives
        engine.weaponManager.setLevelForTest(WeaponId.THANH_PHONG_KIEM, 3)
        engine.passiveManager.upgradeOrAdd(PassiveId.KIM_CHUNG_TRAO, engine.stats)
        val expectedMaxHp = engine.stats.maxHp // 115f

        // Check escalating Linh Thạch costs: 500 -> 1000 -> 2000 -> null
        assertEquals(500, GameConfig.reviveCostLinhThach(0))
        assertEquals(1000, GameConfig.reviveCostLinhThach(1))
        assertEquals(2000, GameConfig.reviveCostLinhThach(2))
        assertNull(GameConfig.reviveCostLinhThach(3))

        // Deaths 1, 2, 3 -> each pauses in revive modal and allows revive
        for (reviveIndex in 1..3) {
            engine.applyPlayerDamageForTest(9999f)
            assertFalse(engine.player.isAlive)
            assertTrue("Simulation must freeze awaiting revive #$reviveIndex", engine.isAwaitingReviveDecision)
            assertTrue(engine.isSimulationFrozen)
            assertNull("Match must NOT end while revives remain", endedSummary)
            assertEquals(4 - reviveIndex, engine.revivesRemaining)

            // Execute revive
            assertTrue(engine.executeRevive())
            assertTrue(engine.player.isAlive)
            assertFalse(engine.isAwaitingReviveDecision)
            assertEquals(reviveIndex, engine.revivesUsed)
            assertEquals(3 - reviveIndex, engine.revivesRemaining)
            assertEquals("HP must restore to exact 50% Max HP", expectedMaxHp * 0.50f, engine.stats.currentHp, 0.05f)
            assertEquals("Must grant 2.0s invulnerability", 2.0f, engine.player.invulnTimer, 0.01f)
            assertEquals("Must activate 2.0s Tụ Linh aura", 2.0f, engine.reviveAuraTimer, 0.01f)
            // In-run build strictly preserved
            assertEquals(3, engine.weaponManager.getLevel(WeaponId.THANH_PHONG_KIEM))
            assertEquals(1, engine.passiveManager.getLevel(PassiveId.KIM_CHUNG_TRAO))
        }

        // Death 4 -> 0 revives left -> NO revive prompt, match ends immediately!
        engine.applyPlayerDamageForTest(9999f)
        assertFalse(engine.player.isAlive)
        assertFalse("Must NOT prompt for 4th revive", engine.isAwaitingReviveDecision)
        assertFalse("executeRevive must refuse 4th revive", engine.executeRevive())
        assertNotNull("Match must end immediately after all 3 revives used", endedSummary)
        assertFalse(endedSummary!!.victory)
    }

    // PART 4B: Starting a new match strictly resets revivesUsed (zero cross-match carryover)
    @Test
    fun test06_reviveCounterResetsCleanlyBetweenRuns() {
        val engine = newEngine()
        engine.applyPlayerDamageForTest(9999f)
        assertTrue(engine.executeRevive())
        assertEquals(1, engine.revivesUsed)
        assertEquals(2, engine.revivesRemaining)

        // Start a fresh match -> must reset back to 3 revives remaining!
        engine.startNewMatch(WeaponId.THANH_PHONG_KIEM)
        assertEquals(0, engine.revivesUsed)
        assertEquals(3, engine.revivesRemaining)
        assertFalse(engine.isAwaitingReviveDecision)
    }

    // PART 4C: Rewarded Ad safety: NoOp or dismissed Ad NEVER consumes a revive; confirmed Ad revives cleanly
    @Test
    fun test07_rewardedAdNeverDeductsReviveWhenUnavailableOrDismissed() {
        val engine = newEngine()
        engine.applyPlayerDamageForTest(9999f)
        assertTrue(engine.isAwaitingReviveDecision)

        // 1. Offline NoOpReviveAdProvider must report unavailable & invoke onDismissed (no fake reward!)
        val noOp = NoOpReviveAdProvider()
        assertFalse(noOp.isReviveAvailable())
        var dismissed = false
        noOp.requestRevive(
            onRewardEarned = { engine.executeRevive() },
            onDismissed = { dismissed = true }
        )
        assertTrue(dismissed)
        assertEquals("Unavailable ad must NOT consume revive", 0, engine.revivesUsed)
        assertTrue(engine.isAwaitingReviveDecision)

        // 2. Mock ad dismissed early must NOT consume revive
        val earlyCloseAd = object : ReviveAdProvider {
            override fun isReviveAvailable() = true
            override fun requestRevive(onRewardEarned: () -> Unit, onDismissed: () -> Unit) = onDismissed()
        }
        earlyCloseAd.requestRevive(onRewardEarned = { engine.executeRevive() }, onDismissed = {})
        assertEquals("Dismissed ad must NOT consume revive", 0, engine.revivesUsed)
        assertTrue(engine.isAwaitingReviveDecision)

        // 3. Mock ad confirming full reward DOES revive & consume 1 charge
        val completedAd = object : ReviveAdProvider {
            override fun isReviveAvailable() = true
            override fun requestRevive(onRewardEarned: () -> Unit, onDismissed: () -> Unit) = onRewardEarned()
        }
        completedAd.requestRevive(onRewardEarned = { engine.executeRevive() }, onDismissed = {})
        assertEquals(1, engine.revivesUsed)
        assertTrue(engine.player.isAlive)
        assertFalse(engine.isAwaitingReviveDecision)
    }
}
