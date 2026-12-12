package com.example

import androidx.compose.ui.graphics.Color
import com.example.game.assets.AssetLoader
import com.example.game.core.SilentSoundPlayer
import com.example.game.data.WeaponId
import com.example.game.dungeon.DungeonEnemyTemplate
import com.example.game.dungeon.DungeonRegistry
import com.example.game.dungeon.EnemyRoleSkill
import com.example.game.engine.GameEngine
import com.example.game.systems.ControllerPattern
import com.example.game.systems.EnemyAiState
import com.example.game.systems.EnemyArchetype
import com.example.game.systems.EnemyCombatRole
import com.example.game.systems.EnemyTier
import com.example.game.systems.EnemyZoneKind
import com.example.game.systems.MeleeVariant
import com.example.game.systems.PoisonPattern
import com.example.game.systems.RangedPattern
import com.example.game.systems.SquadFormationType
import com.example.game.systems.WaveAndBossManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Acceptance test suite verifying all 14 requirements in Section XI:
 * 8 Enemy Roles + 10-State AI FSM + Unified EnemyProjectiles/AreaEffects/Warnings
 * + 5 Tactical Squad Formations + 5 Multi-Phase 4-Skill Bosses + 60 FPS Stress Test.
 */
class EnemyAiEcosystemTest {

    private fun newEngine(dungeonIdx: Int = 0, seed: Int = 101): GameEngine {
        val engine = GameEngine(SilentSoundPlayer(), Random(seed))
        engine.startNewMatch(
            startingWeapon = WeaponId.THANH_PHONG_KIEM,
            dungeon = DungeonRegistry.all[dungeonIdx]
        )
        return engine
    }

    private fun template(
        role: EnemyCombatRole,
        meleeVariant: MeleeVariant = MeleeVariant.STANDARD,
        rangedPattern: RangedPattern = RangedPattern.SINGLE_BOLT,
        poisonPattern: PoisonPattern = PoisonPattern.POISON_ORB_POOL,
        controllerPattern: ControllerPattern = ControllerPattern.FROST_ZONE
    ) = DungeonEnemyTemplate(
        name = "Test_$role",
        spriteKey = AssetLoader.KEY_ENEMY_1,
        archetype = EnemyArchetype.YEU_MA,
        baseHp = 5000f,
        baseDamage = 10f,
        baseSpeed = 100f,
        baseRadius = 21f,
        roleSkill = EnemyRoleSkill.NONE,
        combatRole = role,
        meleeVariant = meleeVariant,
        rangedPattern = rangedPattern,
        poisonPattern = poisonPattern,
        controllerPattern = controllerPattern
    )

    // 1. Ranged maintains distance, retreats when too close, fires in range, never shoots off-screen
    @Test
    fun test01_rangedRetreatsWhenTooCloseAndNeverShootsOffscreen() {
        val engine = newEngine()
        val wm = engine.waveManager

        // Spawn ranged VERY close -> must RETREAT!
        val closeRanged = wm.spawnEnemyFromTemplate(
            template(EnemyCombatRole.RANGED, rangedPattern = RangedPattern.FAN_TRIPLE),
            EnemyTier.NORMAL, engine.player, engine.pools, 60f,
            xOverride = engine.player.position.x + 80f, yOverride = engine.player.position.y
        )!!
        val startDist = hypot(closeRanged.x - engine.player.position.x, closeRanged.y - engine.player.position.y)
        repeat(15) {
            wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
        }
        val afterDist = hypot(closeRanged.x - engine.player.position.x, closeRanged.y - engine.player.position.y)
        assertTrue("Ranged enemy too close must retreat away from player ($startDist -> $afterDist)", afterDist > startDist + 10f)

        // Reset pools; spawn ranged OFF-SCREEN (> 450px) -> must NOT fire projectiles!
        engine.pools.clearAll()
        val farRanged = wm.spawnEnemyFromTemplate(
            template(EnemyCombatRole.RANGED, rangedPattern = RangedPattern.SINGLE_BOLT),
            EnemyTier.NORMAL, engine.player, engine.pools, 60f,
            xOverride = engine.player.position.x + 620f, yOverride = engine.player.position.y
        )!!
        farRanged.skillCooldown = 0f
        repeat(10) {
            wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
        }
        assertEquals("Off-screen ranged enemy must NOT fire projectiles", 0, engine.pools.activeEnemyProjectileCount())

        // Move into ideal range -> casts and fires 3 fan projectiles
        farRanged.x = engine.player.position.x + 280f
        farRanged.rangedPattern = RangedPattern.FAN_TRIPLE
        farRanged.skillCooldown = 0f
        repeat(30) {
            wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
        }
        assertTrue("In-range ranged enemy must fire projectiles", engine.pools.activeEnemyProjectileCount() >= 3)
    }

    // 2. Poison Denial spawns telegraphed Poison Pool & obeys global fairness cap (<= 6 pools)
    @Test
    fun test02_poisonDenialCreatesCappedTelegraphedPoisonPools() {
        val engine = newEngine(dungeonIdx = 1)
        val pools = engine.pools

        // Attempt to spawn 12 poison pools -> pool cap MUST stop at 6!
        var created = 0
        repeat(12) { idx ->
            if (pools.spawnDangerZone(
                    x = engine.player.position.x + idx * 40f,
                    y = engine.player.position.y,
                    radius = 64f, delay = 0.65f, damage = 6f,
                    color = Color(0xFF22C55E), kind = EnemyZoneKind.POISON_POOL, activeDuration = 4.0f
                )
            ) {
                created++
            }
        }
        assertEquals("Poison pools must be strictly capped at 6 so arena is never blanketed", 6, created)

        // Place one pool directly on player, advance past 0.65s warning -> player takes DoT
        pools.clearAll()
        pools.spawnDangerZone(
            x = engine.player.position.x, y = engine.player.position.y,
            radius = 70f, delay = 0.50f, damage = 8f,
            color = Color(0xFF22C55E), kind = EnemyZoneKind.POISON_POOL, activeDuration = 3.0f
        )
        var damageHits = 0
        repeat(40) {
            engine.player.invulnTimer = 0f
            engine.waveManager.update(0.04f, 60f, engine.player, engine.stats, pools, SilentSoundPlayer(), {}, { damageHits++ }, {})
        }
        assertTrue("Standing inside active poison pool must deal periodic damage", damageHits >= 1)
    }

    // 3. Charger locks direction at wind-up, sprints straight (no steering), and gets STUNNED if dash misses!
    @Test
    fun test03_chargerLocksDirectionAndStunsOnMiss() {
        val engine = newEngine()
        val wm = engine.waveManager
        val charger = wm.spawnEnemyFromTemplate(
            template(EnemyCombatRole.CHARGER),
            EnemyTier.NORMAL, engine.player, engine.pools, 60f,
            xOverride = engine.player.position.x + 220f, yOverride = engine.player.position.y
        )!!
        charger.skillCooldown = 0f

        // Trigger ATTACK_PREPARE wind-up
        wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
        assertEquals(EnemyAiState.ATTACK_PREPARE, charger.aiState)
        val lockedX = charger.chargeDirX
        val lockedY = charger.chargeDirY

        // Player dodges sideways out of the charge corridor!
        engine.player.position.y += 220f

        // Advance through wind-up (0.65s) + dash (0.48s)
        var sawAttack = false
        var sawStunned = false
        repeat(50) {
            wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
            if (charger.aiState == EnemyAiState.ATTACK) {
                sawAttack = true
                // Direction must stay strictly locked to original aim (never auto-steers!)
                assertEquals(lockedX, charger.chargeDirX, 0.001f)
                assertEquals(lockedY, charger.chargeDirY, 0.001f)
            }
            if (charger.aiState == EnemyAiState.STUNNED) {
                sawStunned = true
            }
        }
        assertTrue("Charger must transition into ATTACK dash", sawAttack)
        assertTrue("Charger missing player must enter STUNNED state", sawStunned)
    }

    // 4. Summoner respects per-summoner cap (3) and cancelling on death aborts ritual circle
    @Test
    fun test04_summonerRespectsSummonCapAndCancelsCircleOnDeath() {
        val engine = newEngine(dungeonIdx = 2)
        val wm = engine.waveManager
        val summoner = wm.spawnEnemyFromTemplate(
            template(EnemyCombatRole.SUMMONER),
            EnemyTier.NORMAL, engine.player, engine.pools, 60f,
            xOverride = engine.player.position.x + 290f, yOverride = engine.player.position.y
        )!!
        summoner.skillCooldown = 0f

        // First tick starts CAST_SKILL & spawns SUMMON_CIRCLE
        wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
        assertEquals(EnemyAiState.CAST_SKILL, summoner.aiState)
        assertEquals(1, engine.pools.activeAreaZoneCount(EnemyZoneKind.SUMMON_CIRCLE))

        // Killing Summoner immediately cancels its pending SUMMON_CIRCLE!
        summoner.active = false
        wm.onEnemyDiedSpecial(summoner, engine.pools)
        assertEquals("Killing Summoner must cancel its active summon circle", 0, engine.pools.activeAreaZoneCount(EnemyZoneKind.SUMMON_CIRCLE))

        // Alive Summoner completing ritual spawns minion capped at MAX_SUMMONS_PER_SUMMONER (3)
        val summoner2 = wm.spawnEnemyFromTemplate(
            template(EnemyCombatRole.SUMMONER),
            EnemyTier.NORMAL, engine.player, engine.pools, 60f,
            xOverride = engine.player.position.x + 290f, yOverride = engine.player.position.y
        )!!
        repeat(5) {
            summoner2.skillCooldown = 0f
            summoner2.aiState = EnemyAiState.MAINTAIN_DISTANCE
            repeat(40) {
                wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
            }
        }
        val ownedCount = engine.pools.activeSummonsCount(summoner2.instanceId)
        assertTrue("Summoner must spawn minions (got $ownedCount)", ownedCount >= 1)
        assertTrue("Summoner must NEVER exceed cap ${WaveAndBossManager.MAX_SUMMONS_PER_SUMMONER}", ownedCount <= WaveAndBossManager.MAX_SUMMONS_PER_SUMMONER)
    }

    // 5. Support buffs/heals non-Boss allies and NEVER heals Bosses
    @Test
    fun test05_supportBuffsAlliesAndNeverHealsBoss() {
        val engine = newEngine()
        val wm = engine.waveManager
        val support = wm.spawnEnemyFromTemplate(
            template(EnemyCombatRole.SUPPORT),
            EnemyTier.ELITE, engine.player, engine.pools, 60f,
            xOverride = engine.player.position.x + 280f, yOverride = engine.player.position.y
        )!!
        val injuredAlly = wm.spawnEnemyFromTemplate(
            template(EnemyCombatRole.MELEE),
            EnemyTier.NORMAL, engine.player, engine.pools, 60f,
            xOverride = support.x + 60f, yOverride = support.y
        )!!
        injuredAlly.hp = injuredAlly.maxHp * 0.50f

        val boss = wm.spawnBoss(engine.player, engine.pools, 180f, SilentSoundPlayer()) {}!!
        boss.x = support.x + 70f
        boss.y = support.y
        boss.hp = boss.maxHp * 0.50f
        val bossHpBefore = boss.hp

        // Cycle through all 3 Support skills (Buff Aura, Mini-Heal, Shield)
        repeat(3) {
            support.skillCooldown = 0f
            support.aiState = EnemyAiState.MAINTAIN_DISTANCE
            repeat(25) {
                wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
            }
        }
        assertTrue("Injured non-Boss ally must be healed by Support", injuredAlly.hp > injuredAlly.maxHp * 0.50f)
        assertTrue("Ally should receive haste or shield buff from Support", injuredAlly.hasteBuffTimer > 0f || injuredAlly.shieldTimer > 0f)
        assertEquals("Support must NEVER heal a Boss!", bossHpBefore, boss.hp, 0.01f)
    }

    // 6. Controller slow is strictly capped & grants slowImmunityTimer (no permastun/permaslow)
    @Test
    fun test06_controllerSlowIsCappedAndCannotPermaLockPlayer() {
        val engine = newEngine(dungeonIdx = 3)
        val wm = engine.waveManager
        val pools = engine.pools

        // Spawn frost zone directly on player
        pools.spawnDangerZone(
            x = engine.player.position.x, y = engine.player.position.y,
            radius = 80f, delay = 0.2f, damage = 1f,
            color = Color(0xFF38BDF8), kind = EnemyZoneKind.FROST_ZONE,
            activeDuration = 4.0f, appliesSlowSec = 5.0f
        )
        repeat(15) {
            wm.update(0.03f, 60f, engine.player, engine.stats, pools, SilentSoundPlayer(), {}, {}, {})
        }
        assertTrue("Player slow must be capped <= ${WaveAndBossManager.MAX_PLAYER_SLOW_SEC}s", engine.player.slowTimer <= WaveAndBossManager.MAX_PLAYER_SLOW_SEC)
        assertTrue("Player must receive slow immunity grace window after being slowed", engine.player.slowImmunityTimer > engine.player.slowTimer)
    }

    // 7. Exploder never insta-explodes on spawn; killing during wind-up cancels blast; completing wind-up detonates & kills self
    @Test
    fun test07_exploderTelegraphsAndCancelsBlastWhenKilledEarly() {
        val engine = newEngine(dungeonIdx = 2)
        val wm = engine.waveManager

        val exploder = wm.spawnEnemyFromTemplate(
            template(EnemyCombatRole.EXPLODER),
            EnemyTier.NORMAL, engine.player, engine.pools, 60f,
            xOverride = engine.player.position.x + 30f, yOverride = engine.player.position.y
        )!!
        // Right after spawn (aliveTimeSec < 1.25s) -> must NOT enter ATTACK_PREPARE immediately!
        wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
        assertNotEquals("Exploder must NOT explode immediately after spawning next to player", EnemyAiState.ATTACK_PREPARE, exploder.aiState)

        // Advance aliveTimeSec past 1.3s -> enters ATTACK_PREPARE warning
        exploder.aliveTimeSec = 1.5f
        exploder.x = engine.player.position.x + 30f
        exploder.y = engine.player.position.y
        wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
        assertEquals(EnemyAiState.ATTACK_PREPARE, exploder.aiState)

        // Test A: Kill Exploder BEFORE wind-up completes -> NO explosion danger zone spawned!
        exploder.active = false
        wm.onEnemyDiedSpecial(exploder, engine.pools)
        assertEquals("Killing Exploder early must cancel detonation completely", 0, engine.pools.activeAreaZoneCount())

        // Test B: Let another Exploder finish its 1.05s warning -> detonates, damages player, and self-destructs!
        val exploder2 = wm.spawnEnemyFromTemplate(
            template(EnemyCombatRole.EXPLODER),
            EnemyTier.NORMAL, engine.player, engine.pools, 60f,
            xOverride = engine.player.position.x + 25f, yOverride = engine.player.position.y
        )!!
        exploder2.aliveTimeSec = 2.0f
        var blastDamaged = false
        repeat(45) {
            wm.update(0.03f, 60f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, { blastDamaged = true }, {})
        }
        assertFalse("Exploder must die after detonating", exploder2.active)
        assertTrue("Exploder detonation must damage player standing inside blast radius", blastDamaged)
    }

    // 8. All 5 Tactical Squad Formations spawn coordinated multi-role squads
    @Test
    fun test08_allFiveTacticalFormationsSpawnMultiRoleSquads() {
        val engine = newEngine()
        for (formation in SquadFormationType.entries) {
            engine.pools.clearAll()
            val squad = engine.waveManager.spawnTacticalFormation(formation, engine.player, engine.pools, 120f)
            assertTrue("Formation $formation must spawn at least 4 enemies", squad.size >= 4)
            val distinctRoles = squad.map { it.combatRole }.toSet()
            assertTrue("Formation $formation must combine at least 2 distinct roles (got $distinctRoles)", distinctRoles.size >= 2)
        }
    }

    // 9. All 5 Dungeon Bosses cycle through 4 distinct skills & transition phases as HP drops
    @Test
    fun test09_allFiveBossesHaveMultiPhaseAndFourSkills() {
        for (idx in DungeonRegistry.all.indices) {
            val engine = newEngine(dungeonIdx = idx)
            val wm = engine.waveManager
            val boss = wm.spawnBoss(engine.player, engine.pools, 200f, SilentSoundPlayer()) {}!!
            assertEquals(1, boss.bossPhase)

            // Drop HP to 50% -> Phase 2; drop to 20% -> Phase 3
            boss.hp = boss.maxHp * 0.50f
            wm.update(0.03f, 200f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
            assertEquals("Boss ${boss.name} must enter Phase 2 at <=65% HP", 2, boss.bossPhase)

            boss.hp = boss.maxHp * 0.20f
            wm.update(0.03f, 200f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
            assertEquals("Boss ${boss.name} must enter Phase 3 at <=33% HP", 3, boss.bossPhase)

            // Cycle 4 boss skills -> bossSkillCursor advances across all 4 slots
            boss.bossSkillCursor = 0
            repeat(4) {
                boss.bossActionTimer = 0f
                boss.aiState = EnemyAiState.CHASE
                wm.update(0.03f, 200f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, {}, {})
            }
            assertTrue("Boss ${boss.name} must execute multiple skills (cursor=${boss.bossSkillCursor})", boss.bossSkillCursor >= 4)
        }
    }

    // 10. Single-frame damage guard + 60 FPS stress test with 120 mixed-role enemies
    @Test
    fun test10_singleFrameDamageGuardAndPerformanceStressTest() {
        val engine = newEngine(dungeonIdx = 4)
        val wm = engine.waveManager

        // Spawn 5 overlapping blast warnings detonating on the exact same tick -> player hit AT MOST ONCE!
        repeat(5) {
            engine.pools.spawnDangerZone(engine.player.position.x, engine.player.position.y, 90f, 0.01f, 12f, Color.Red)
        }
        var hitsInSameFrame = 0
        wm.update(0.02f, 100f, engine.player, engine.stats, engine.pools, SilentSoundPlayer(), {}, { hitsInSameFrame++ }, {})
        assertEquals("Player must NEVER take multiple damage hits in a single frame!", 1, hitsInSameFrame)

        // 60 FPS stress test: spawn 120 mixed-role enemies and simulate 120 frames (2 full seconds)
        engine.pools.clearAll()
        engine.stats.resetToBase()
        engine.player.invulnTimer = 999f // keep alive through stress run
        repeat(20) {
            wm.spawnTacticalFormation(SquadFormationType.entries[it % SquadFormationType.entries.size], engine.player, engine.pools, 180f)
        }
        val activeAtStart = engine.pools.activeEnemyCount()
        assertTrue("Expected heavy horde (>=80 enemies), got $activeAtStart", activeAtStart >= 80)

        val t0 = System.nanoTime()
        repeat(120) {
            engine.step(0.016f)
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
        assertTrue("120 frames of 60 FPS AI + combat must complete well under 1500ms (took ${elapsedMs}ms)", elapsedMs < 1500L)
        assertTrue("Projectile cap (<=40) respected", engine.pools.activeEnemyProjectileCount() <= 40)
        assertTrue("Poison pool cap (<=6) respected", engine.pools.activeAreaZoneCount(EnemyZoneKind.POISON_POOL) <= 6)
    }
}
