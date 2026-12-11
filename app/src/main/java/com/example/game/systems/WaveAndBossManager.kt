package com.example.game.systems

import androidx.compose.ui.graphics.Color
import com.example.game.core.GameConfig
import com.example.game.core.SoundEffect
import com.example.game.core.SoundPlayer
import com.example.game.dungeon.BossSkillType
import com.example.game.dungeon.DifficultyManager
import com.example.game.dungeon.DungeonConfig
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonManager
import com.example.game.dungeon.DungeonRegistry
import com.example.game.dungeon.EnemyRoleSkill
import com.example.game.stats.CharacterStats
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Unified Dungeon WaveManager + DifficultyManager consumer + BossManager + Enemy AI.
 * Supports 5-stage dungeon progression, 5 difficulty tiers, distinct enemy combat roles,
 * enemy projectiles, telegraphed danger zones, and multi-phase Final Bosses.
 */
class WaveAndBossManager(private val rng: Random = Random.Default) {

    var activeDungeon: DungeonConfig = DungeonRegistry.defaultDungeon()
        private set
    var activeDifficulty: DungeonDifficulty = DungeonDifficulty.NORMAL
        private set
    var currentWave: Int = 1
        private set
    var currentStage: Int = 1
        private set
    var bossesSpawned: Int = 0
        private set
    var bossesDefeated: Int = 0
        private set
    var finalBossSpawned: Boolean = false
        private set

    private var spawnTimer: Float = 0.25f
    private var nextChestTimeSec: Float = 48f

    fun configureDungeon(
        dungeon: DungeonConfig = DungeonRegistry.defaultDungeon(),
        difficulty: DungeonDifficulty = DungeonDifficulty.NORMAL
    ) {
        activeDungeon = dungeon
        activeDifficulty = difficulty
        reset()
    }

    fun reset() {
        currentWave = 1
        currentStage = 1
        bossesSpawned = 0
        bossesDefeated = 0
        finalBossSpawned = false
        spawnTimer = 0.25f
        nextChestTimeSec = GameConfig.CHEST_SPAWN_MIN_SEC +
            rng.nextFloat() * (GameConfig.CHEST_SPAWN_MAX_SEC - GameConfig.CHEST_SPAWN_MIN_SEC)
    }

    fun recordBossDefeated() {
        bossesDefeated++
    }

    fun bossCountdownSec(elapsedSec: Float): Float {
        if (finalBossSpawned) return 0f
        return (activeDungeon.bossSpawnSec - elapsedSec).coerceAtLeast(0f)
    }

    fun update(
        dt: Float,
        elapsedSec: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        sound: SoundPlayer,
        onBanner: (String) -> Unit,
        onPlayerDamaged: (Float) -> Unit,
        onEnemyKilled: (EnemyEntity) -> Unit
    ) {
        val scaling = DifficultyManager.computeScaling(activeDungeon, activeDifficulty)

        val newWave = (elapsedSec / GameConfig.WAVE_DURATION_SEC).toInt() + 1
        if (newWave > currentWave) {
            currentWave = newWave
            onBanner("ĐỢT YÊU MA $currentWave — ${activeDungeon.name.uppercase()}!")
        }

        val nextStage = DungeonManager.getCurrentStageNumber(elapsedSec, activeDungeon, pools.activeBoss() != null)
        if (nextStage > currentStage) {
            currentStage = nextStage
            onBanner(DungeonManager.stageLabel(currentStage).uppercase())
        }

        // 1. Periodic Chest spawn
        if (elapsedSec >= nextChestTimeSec) {
            val angle = rng.nextFloat() * (2f * PI.toFloat())
            val dist = 260f + rng.nextFloat() * 200f
            pools.spawnChest(
                x = player.position.x + cos(angle) * dist,
                y = player.position.y + sin(angle) * dist,
                fromBossOrElite = false
            )
            onBanner("BẢO RƯƠNG TIÊN GIA XUẤT HIỆN!")
            nextChestTimeSec = elapsedSec + GameConfig.CHEST_SPAWN_MIN_SEC +
                rng.nextFloat() * (GameConfig.CHEST_SPAWN_MAX_SEC - GameConfig.CHEST_SPAWN_MIN_SEC)
        }

        // 2. Final Dungeon Boss Spawn at Stage 5 (bossSpawnSec)
        if (!finalBossSpawned && elapsedSec >= activeDungeon.bossSpawnSec && pools.activeBoss() == null) {
            finalBossSpawned = true
            spawnBoss(player, pools, elapsedSec, sound, onBanner)
        }

        // 3. Stage & Difficulty-scaled Normal & Elite spawning
        spawnTimer -= dt
        val maxDesired = ((16 + currentWave * 9) * scaling.densityMult).toInt()
            .coerceAtMost(GameConfig.POOL_ENEMIES - 14)
        val spawnInterval = ((1.10f - currentWave * 0.07f) / scaling.densityMult).coerceIn(0.20f, 1.15f)
        if (spawnTimer <= 0f) {
            spawnTimer = spawnInterval
            val activeCount = pools.activeEnemyCount()
            if (activeCount < maxDesired) {
                val stagePackBoost = if (currentStage >= 4) 2 else 0
                val batchSize = ((2 + currentWave / 2 + stagePackBoost) * scaling.densityMult).toInt().coerceIn(2, 9)
                val eliteChance = (0.04f + currentStage * 0.025f + scaling.eliteChanceBonus).coerceIn(0.04f, 0.34f)
                for (i in 0 until batchSize) {
                    if (pools.activeEnemyCount() >= maxDesired) break
                    val isElite = (currentStage >= 3 || currentWave >= 2) && (rng.nextFloat() < eliteChance) && (i == 0)
                    spawnRegularOrElite(player, pools, elapsedSec, isElite, scaling)
                }
            }
        }

        // 4. Update all active enemies, enemy projectiles, and telegraphed danger zones
        updateEnemies(dt, player, stats, pools, scaling, onPlayerDamaged, onEnemyKilled)
        updateEnemyProjectiles(dt, player, stats, pools, onPlayerDamaged)
        updateDangerZones(dt, player, stats, pools, onPlayerDamaged)
    }

    private fun spawnRegularOrElite(
        player: PlayerState,
        pools: ObjectPoolManager,
        elapsedSec: Float,
        isElite: Boolean,
        scaling: DifficultyManager.EffectiveScaling
    ) {
        val acquired = pools.acquireEnemy() ?: return
        val (enemy, instanceId) = acquired

        val minutes = elapsedSec / 60f
        val timeHpScale = (1f + minutes * 0.45f + (currentWave - 1) * 0.16f) * (1.05f.pow(currentWave - 1))
        val timeDmgScale = 1f + minutes * 0.20f + (currentWave - 1) * 0.06f

        val angle = rng.nextFloat() * (2f * PI.toFloat())
        val dist = GameConfig.ENEMY_SPAWN_RING_MIN +
            rng.nextFloat() * (GameConfig.ENEMY_SPAWN_RING_MAX - GameConfig.ENEMY_SPAWN_RING_MIN)
        val sx = (player.position.x + cos(angle) * dist)
            .coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 30f)
        val sy = (player.position.y + sin(angle) * dist)
            .coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 30f)

        if (isElite) {
            val elites = activeDungeon.eliteEnemies
            val spec = elites[rng.nextInt(elites.size)]
            enemy.reset(
                newInstanceId = instanceId,
                tier = EnemyTier.ELITE,
                archetype = spec.archetype,
                name = spec.name,
                x = sx,
                y = sy,
                radius = spec.baseRadius * 1.50f,
                maxHp = spec.baseHp * timeHpScale * scaling.hpMult * 4.6f,
                damage = spec.baseDamage * timeDmgScale * scaling.dmgMult * 1.45f,
                speed = spec.baseSpeed * scaling.speedMult * 1.06f,
                expValue = 38 + currentWave * 6,
                spriteKey = spec.spriteKey,
                roleSkill = spec.roleSkill
            )
        } else {
            val normals = activeDungeon.normalEnemies
            // Stage 1 focuses on basic enemies; Stage 2+ unlocks full dungeon roster
            val unlockedCount = if (currentStage <= 1) minOf(2, normals.size) else normals.size
            val spec = normals[rng.nextInt(unlockedCount)]
            val role = if (currentStage >= 2 && rng.nextFloat() < scaling.specialSkillChance) spec.roleSkill else EnemyRoleSkill.NONE
            enemy.reset(
                newInstanceId = instanceId,
                tier = EnemyTier.NORMAL,
                archetype = spec.archetype,
                name = spec.name,
                x = sx,
                y = sy,
                radius = spec.baseRadius,
                maxHp = spec.baseHp * timeHpScale * scaling.hpMult,
                damage = spec.baseDamage * timeDmgScale * scaling.dmgMult,
                speed = spec.baseSpeed * scaling.speedMult,
                expValue = 9 + currentWave * 2,
                spriteKey = spec.spriteKey,
                roleSkill = role
            )
        }
    }

    /**
     * Spawns the active Dungeon's Final Boss (signature kept compatible with SpinEvoEngineTest!).
     */
    fun spawnBoss(
        player: PlayerState,
        pools: ObjectPoolManager,
        elapsedSec: Float,
        sound: SoundPlayer,
        onBanner: (String) -> Unit
    ): EnemyEntity? {
        val acquired = pools.acquireEnemy() ?: return null
        val (boss, instanceId) = acquired
        val spec = activeDungeon.finalBoss
        val scaling = DifficultyManager.computeScaling(activeDungeon, activeDifficulty)
        bossesSpawned++

        val minutes = elapsedSec / 60f
        val bossHp = (1250f * spec.hpMultiplier * scaling.hpMult) * (1f + minutes * 0.25f)
        val bossDmg = spec.baseDamage * scaling.dmgMult
        val angle = rng.nextFloat() * (2f * PI.toFloat())
        val sx = (player.position.x + cos(angle) * 520f)
            .coerceIn(GameConfig.ARENA_PADDING + 80f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 80f)
        val sy = (player.position.y + sin(angle) * 520f)
            .coerceIn(GameConfig.ARENA_PADDING + 80f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 80f)

        boss.reset(
            newInstanceId = instanceId,
            tier = EnemyTier.BOSS,
            archetype = spec.archetype,
            name = spec.name,
            x = sx,
            y = sy,
            radius = 50f,
            maxHp = bossHp,
            damage = bossDmg,
            speed = spec.baseSpeed * scaling.speedMult,
            expValue = 180 + activeDungeon.index * 50,
            spriteKey = spec.spriteKey,
            roleSkill = EnemyRoleSkill.ELITE_BUFFER,
            bossSkillType = spec.skillType
        )
        sound.play(SoundEffect.BOSS_SPAWN)
        pools.spawnShockwave(sx, sy, 230f, Color(0xFFFF2B4A), duration = 0.6f, strokeWidth = 8f)
        onBanner("BOSS CUỐI: ${spec.name.uppercase()} GIÁNG LÂM!")
        return boss
    }

    /** Called by GameEngine when an enemy dies so DEATH_EXPLODER / POISON_SPAWNER trigger cleanly. */
    fun onEnemyDiedSpecial(enemy: EnemyEntity, pools: ObjectPoolManager) {
        when (enemy.roleSkill) {
            EnemyRoleSkill.DEATH_EXPLODER -> {
                pools.spawnDangerZone(
                    x = enemy.x,
                    y = enemy.y,
                    radius = 78f,
                    delay = 0.72f,
                    damage = enemy.contactDamage * 1.45f,
                    color = Color(0xFFFF5E1A)
                )
            }
            EnemyRoleSkill.POISON_SPAWNER -> {
                pools.spawnDangerZone(
                    x = enemy.x,
                    y = enemy.y,
                    radius = 72f,
                    delay = 0.85f,
                    damage = enemy.contactDamage * 1.15f,
                    color = Color(0xFF22C55E)
                )
            }
            else -> Unit
        }
    }

    private fun updateEnemies(
        dt: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        scaling: DifficultyManager.EffectiveScaling,
        onPlayerDamaged: (Float) -> Unit,
        onEnemyKilled: (EnemyEntity) -> Unit
    ) {
        val enemies = pools.enemies
        for (i in enemies.indices) {
            val e = enemies[i]
            if (!e.active) continue

            if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)
            if (e.attackCooldown > 0f) e.attackCooldown = (e.attackCooldown - dt).coerceAtLeast(0f)
            if (e.baguaHitCooldown > 0f) e.baguaHitCooldown = (e.baguaHitCooldown - dt).coerceAtLeast(0f)
            if (e.vulnTimer > 0f) e.vulnTimer = (e.vulnTimer - dt).coerceAtLeast(0f)
            if (e.shieldTimer > 0f) e.shieldTimer = (e.shieldTimer - dt).coerceAtLeast(0f)
            if (e.hasteBuffTimer > 0f) e.hasteBuffTimer = (e.hasteBuffTimer - dt).coerceAtLeast(0f)

            // Poison DoT ticking
            if (e.poisonTimer > 0f) {
                e.poisonTimer = (e.poisonTimer - dt).coerceAtLeast(0f)
                e.poisonTickAccum += dt
                if (e.poisonTickAccum >= 0.5f) {
                    e.poisonTickAccum -= 0.5f
                    val tickDmg = (e.poisonDps * 0.5f).coerceAtLeast(1f)
                    e.hp -= tickDmg
                    e.hitFlashTimer = 0.08f
                    pools.spawnFloatingText(
                        e.x + rng.nextFloat() * 14f - 7f,
                        e.y - e.radius,
                        "${tickDmg.toInt()}",
                        Color(0xFF4ADE80),
                        scale = 0.85f,
                        duration = 0.55f
                    )
                    if (e.hp <= 0f) {
                        onEnemyKilled(e)
                        continue
                    }
                }
            }

            if (e.freezeTimer > 0f) e.freezeTimer = (e.freezeTimer - dt).coerceAtLeast(0f)
            if (e.stunTimer > 0f) e.stunTimer = (e.stunTimer - dt).coerceAtLeast(0f)
            if (e.slowTimer > 0f) {
                e.slowTimer = (e.slowTimer - dt).coerceAtLeast(0f)
                if (e.slowTimer <= 0f) e.slowFactor = 1f
            }

            // Knockback decay
            e.x += e.knockbackVx * dt
            e.y += e.knockbackVy * dt
            val kbDecay = (1f - 9f * dt).coerceAtLeast(0f)
            e.knockbackVx *= kbDecay
            e.knockbackVy *= kbDecay

            val dx = player.position.x - e.x
            val dy = player.position.y - e.y
            val dist = hypot(dx, dy).coerceAtLeast(0.001f)

            if (e.freezeTimer <= 0f && e.stunTimer <= 0f) {
                val hasteBoost = if (e.hasteBuffTimer > 0f) 1.25f else 1.0f
                val effectiveSpeed = e.moveSpeed * e.slowFactor * hasteBoost

                // Boss multi-phase AI skills
                if (e.tier == EnemyTier.BOSS) {
                    updateBossSkills(dt, e, dx, dy, dist, player, pools, scaling)
                } else if (e.roleSkill != EnemyRoleSkill.NONE) {
                    updateRegularRoleSkill(dt, e, dx, dy, dist, pools, scaling)
                }

                e.vx = (dx / dist) * effectiveSpeed
                e.vy = (dy / dist) * effectiveSpeed
                e.x += e.vx * dt
                e.y += e.vy * dt
                e.facingAngle = atan2(dy, dx)
                e.animPhase += dt * (effectiveSpeed / 22f)
            }

            // Soft separation from neighbors
            var sepX = 0f
            var sepY = 0f
            var checked = 0
            var j = (i + 1) % enemies.size
            while (checked < 8 && j != i) {
                val other = enemies[j]
                if (other.active) {
                    val sdx = e.x - other.x
                    val sdy = e.y - other.y
                    val minDist = (e.radius + other.radius) * 0.78f
                    val dSq = sdx * sdx + sdy * sdy
                    if (dSq > 0.01f && dSq < minDist * minDist) {
                        val d = kotlin.math.sqrt(dSq)
                        val push = (minDist - d) * 0.35f
                        sepX += (sdx / d) * push
                        sepY += (sdy / d) * push
                    }
                }
                j = (j + 1) % enemies.size
                checked++
            }
            e.x = (e.x + sepX).coerceIn(GameConfig.ARENA_PADDING + e.radius, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - e.radius)
            e.y = (e.y + sepY).coerceIn(GameConfig.ARENA_PADDING + e.radius, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - e.radius)

            // Reposition far-away normal monsters around player
            if (e.tier == EnemyTier.NORMAL && dist > 1180f) {
                val respawnAngle = rng.nextFloat() * (2f * PI.toFloat())
                e.x = (player.position.x + cos(respawnAngle) * 560f)
                    .coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 30f)
                e.y = (player.position.y + sin(respawnAngle) * 560f)
                    .coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 30f)
            }

            // Contact attack
            val hitDist = e.radius + GameConfig.PLAYER_BODY_RADIUS
            if (player.isAlive && dist < hitDist && e.attackCooldown <= 0f && player.invulnTimer <= 0f) {
                e.attackCooldown = (0.65f / scaling.attackRateMult).coerceAtLeast(0.38f)
                val actualDmg = stats.applyDamage(e.contactDamage)
                onPlayerDamaged(actualDmg)
            }
        }
    }

    private fun updateRegularRoleSkill(
        dt: Float,
        e: EnemyEntity,
        dx: Float,
        dy: Float,
        dist: Float,
        pools: ObjectPoolManager,
        scaling: DifficultyManager.EffectiveScaling
    ) {
        e.skillCooldown -= dt * scaling.attackRateMult
        if (e.skillCooldown > 0f || dist > 540f) return

        when (e.roleSkill) {
            EnemyRoleSkill.DASHER -> {
                e.skillCooldown = 4.0f
                e.knockbackVx += (dx / dist) * 380f
                e.knockbackVy += (dy / dist) * 380f
            }
            EnemyRoleSkill.FAN_SHOOTER -> {
                e.skillCooldown = 4.2f
                val baseA = atan2(dy, dx)
                val spd = 240f * scaling.speedMult
                for (k in -1..1) {
                    val a = baseA + k * 0.24f
                    pools.spawnEnemyProjectile(e.x, e.y, cos(a) * spd, sin(a) * spd, 8.5f, e.contactDamage * 0.85f, activeDungeon.ambientAccentColor)
                }
            }
            EnemyRoleSkill.SHIELDER -> {
                e.skillCooldown = 5.5f
                for (ally in pools.enemies) {
                    if (!ally.active) continue
                    if (hypot(ally.x - e.x, ally.y - e.y) <= 150f) {
                        ally.shieldTimer = maxOf(ally.shieldTimer, 2.8f)
                    }
                }
                pools.spawnShockwave(e.x, e.y, 140f, Color(0xFF38BDF8), duration = 0.35f, strokeWidth = 4f)
            }
            EnemyRoleSkill.SELF_HEALER -> {
                e.skillCooldown = 5.0f
                if (e.hp < e.maxHp * 0.85f) {
                    val heal = e.maxHp * 0.08f
                    e.hp = (e.hp + heal).coerceAtMost(e.maxHp)
                    pools.spawnFloatingText(e.x, e.y - e.radius - 6f, "+${heal.toInt()}", Color(0xFF4ADE80), scale = 0.8f, duration = 0.5f)
                }
            }
            EnemyRoleSkill.ELITE_BUFFER -> {
                e.skillCooldown = 5.0f
                for (ally in pools.enemies) {
                    if (!ally.active || ally.instanceId == e.instanceId) continue
                    if (hypot(ally.x - e.x, ally.y - e.y) <= 210f) {
                        ally.hasteBuffTimer = maxOf(ally.hasteBuffTimer, 3.0f)
                    }
                }
                pools.spawnShockwave(e.x, e.y, 190f, Color(0xFFFFD700), duration = 0.38f, strokeWidth = 4.5f)
            }
            else -> e.skillCooldown = 4.0f
        }
    }

    private fun updateBossSkills(
        dt: Float,
        boss: EnemyEntity,
        dx: Float,
        dy: Float,
        dist: Float,
        player: PlayerState,
        pools: ObjectPoolManager,
        scaling: DifficultyManager.EffectiveScaling
    ) {
        val hpFrac = (boss.hp / boss.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val desiredPhase = when {
            scaling.bossPhases >= 3 && hpFrac <= 0.33f -> 3
            scaling.bossPhases >= 2 && hpFrac <= 0.65f -> 2
            else -> 1
        }
        if (desiredPhase > boss.bossPhase) {
            boss.bossPhase = desiredPhase
            pools.spawnShockwave(boss.x, boss.y, 240f, Color(0xFFFF2B4A), duration = 0.5f, strokeWidth = 8f)
        }

        boss.bossActionTimer -= dt * (1f + (boss.bossPhase - 1) * 0.25f)
        if (boss.bossActionTimer > 0f) return
        boss.bossActionTimer = scaling.bossSkillCooldownSec

        val baseA = atan2(dy, dx)
        when (boss.bossSkillType ?: BossSkillType.SUMMON_MINIONS) {
            BossSkillType.SUMMON_MINIONS -> {
                // Cương Thi Vương: dash slam + summon 2 minions
                boss.knockbackVx += (dx / dist) * 420f
                boss.knockbackVy += (dy / dist) * 420f
                pools.spawnDangerZone(player.position.x, player.position.y, 92f, 1.05f, boss.contactDamage * 1.15f, Color(0xFFD97706))
                repeat(1 + boss.bossPhase) {
                    spawnRegularOrElite(player, pools, 60f, isElite = false, scaling = scaling)
                }
            }
            BossSkillType.POISON_AMBUSH -> {
                // Xà Vương: rapid ambush dash + 5-shot venom fan + toxic danger pool
                boss.knockbackVx += (dx / dist) * 480f
                boss.knockbackVy += (dy / dist) * 480f
                val count = 3 + boss.bossPhase
                val half = (count - 1) * 0.5f
                for (k in 0 until count) {
                    val a = baseA + (k - half) * 0.22f
                    pools.spawnEnemyProjectile(boss.x, boss.y, cos(a) * 280f, sin(a) * 280f, 10f, boss.contactDamage * 0.85f, Color(0xFF22C55E))
                }
                pools.spawnDangerZone(player.position.x, player.position.y, 96f, 1.0f, boss.contactDamage * 1.1f, Color(0xFF22C55E))
            }
            BossSkillType.INFERNO_AOE -> {
                // Xích Viêm Ma Quân: 2-3 volcanic danger rings forcing dodging + fire fan
                val rings = 1 + boss.bossPhase
                for (r in 0 until rings) {
                    val ox = if (r == 0) 0f else (rng.nextFloat() * 190f - 95f)
                    val oy = if (r == 0) 0f else (rng.nextFloat() * 190f - 95f)
                    pools.spawnDangerZone(player.position.x + ox, player.position.y + oy, 102f, 1.15f, boss.contactDamage * 1.25f, Color(0xFFFF5E1A))
                }
            }
            BossSkillType.FROST_NOVA -> {
                // Hàn Băng Thánh Chủ: radial ice shard ring + frost danger telegraph
                val shards = 6 + boss.bossPhase * 2
                for (k in 0 until shards) {
                    val a = baseA + k * (2f * PI.toFloat() / shards)
                    pools.spawnEnemyProjectile(boss.x, boss.y, cos(a) * 260f, sin(a) * 260f, 10f, boss.contactDamage * 0.85f, Color(0xFF38BDF8))
                }
                pools.spawnDangerZone(player.position.x, player.position.y, 105f, 1.10f, boss.contactDamage * 1.2f, Color(0xFF38BDF8))
            }
            BossSkillType.VOID_METEOR -> {
                // Thiên Ma Đế: multi-zone void meteors + bullet fan + elite pressure on phase 3
                val zones = 2 + boss.bossPhase
                for (z in 0 until zones) {
                    val ox = if (z == 0) 0f else (rng.nextFloat() * 230f - 115f)
                    val oy = if (z == 0) 0f else (rng.nextFloat() * 230f - 115f)
                    pools.spawnDangerZone(player.position.x + ox, player.position.y + oy, 98f, 1.05f, boss.contactDamage * 1.3f, Color(0xFFC084FC))
                }
                val bullets = 5 + boss.bossPhase
                val half = (bullets - 1) * 0.5f
                for (k in 0 until bullets) {
                    val a = baseA + (k - half) * 0.20f
                    pools.spawnEnemyProjectile(boss.x, boss.y, cos(a) * 300f, sin(a) * 300f, 10.5f, boss.contactDamage * 0.9f, Color(0xFFC084FC))
                }
            }
        }
    }

    private fun updateEnemyProjectiles(
        dt: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        onPlayerDamaged: (Float) -> Unit
    ) {
        for (ep in pools.enemyProjectiles) {
            if (!ep.active) continue
            ep.life -= dt
            if (ep.life <= 0f) {
                ep.active = false
                continue
            }
            ep.x += ep.vx * dt
            ep.y += ep.vy * dt

            if (player.isAlive && player.invulnTimer <= 0f) {
                val dx = player.position.x - ep.x
                val dy = player.position.y - ep.y
                val hitR = ep.radius + GameConfig.PLAYER_BODY_RADIUS * 0.85f
                if (dx * dx + dy * dy <= hitR * hitR) {
                    ep.active = false
                    val actual = stats.applyDamage(ep.damage)
                    onPlayerDamaged(actual)
                }
            }
        }
    }

    private fun updateDangerZones(
        dt: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        onPlayerDamaged: (Float) -> Unit
    ) {
        for (dz in pools.dangerZones) {
            if (!dz.active) continue
            dz.delay -= dt
            if (dz.delay <= 0f) {
                dz.active = false
                pools.spawnShockwave(dz.x, dz.y, dz.radius, dz.color, duration = 0.34f, strokeWidth = 6f)
                if (player.isAlive && player.invulnTimer <= 0f) {
                    val dist = hypot(player.position.x - dz.x, player.position.y - dz.y)
                    if (dist <= dz.radius + GameConfig.PLAYER_BODY_RADIUS * 0.6f) {
                        val actual = stats.applyDamage(dz.damage)
                        onPlayerDamaged(actual)
                    }
                }
            }
        }
    }
}
