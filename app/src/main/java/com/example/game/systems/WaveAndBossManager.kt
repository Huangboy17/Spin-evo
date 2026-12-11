package com.example.game.systems

import androidx.compose.ui.graphics.Color
import com.example.game.core.GameConfig
import com.example.game.core.SoundEffect
import com.example.game.core.SoundPlayer
import com.example.game.stats.CharacterStats
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Unified WaveManager + BossManager + EnemyManager (Section XI).
 * Spawns escalating waves of Normal monsters, Elites, and scheduled Bosses,
 * updates AI seeking/status effects/knockback/contact attacks, and spawns periodic Treasure Chests.
 */
class WaveAndBossManager(private val rng: Random = Random.Default) {

    var currentWave: Int = 1
        private set
    var bossesSpawned: Int = 0
        private set
    var bossesDefeated: Int = 0
        private set

    private var spawnTimer: Float = 0.25f
    private var nextBossTimeSec: Float = GameConfig.BOSS_INTERVAL_SEC
    private var nextChestTimeSec: Float = 48f

    private val bossRoster = listOf(
        Triple("Cửu U Ma Tôn", EnemyArchetype.YEU_MA, 1.0f),
        Triple("Lôi Đình Cổ Thú", EnemyArchetype.MA_THU, 1.15f),
        Triple("Huyết Nguyệt Đạo Chủ", EnemyArchetype.TA_DAO, 1.3f)
    )

    fun reset() {
        currentWave = 1
        bossesSpawned = 0
        bossesDefeated = 0
        spawnTimer = 0.25f
        nextBossTimeSec = GameConfig.BOSS_INTERVAL_SEC
        nextChestTimeSec = GameConfig.CHEST_SPAWN_MIN_SEC +
            rng.nextFloat() * (GameConfig.CHEST_SPAWN_MAX_SEC - GameConfig.CHEST_SPAWN_MIN_SEC)
    }

    fun recordBossDefeated() {
        bossesDefeated++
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
        val newWave = (elapsedSec / GameConfig.WAVE_DURATION_SEC).toInt() + 1
        if (newWave > currentWave) {
            currentWave = newWave
            onBanner("ĐỢT YÊU MA $currentWave — KHÍ TỨC TĂNG MẠNH!")
        }

        // 1. Periodic Chest spawn (every 45-60s)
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

        // 2. Scheduled Boss Spawn (every 90s)
        if (elapsedSec >= nextBossTimeSec && pools.activeBoss() == null) {
            spawnBoss(player, pools, elapsedSec, sound, onBanner)
            nextBossTimeSec += GameConfig.BOSS_INTERVAL_SEC
        }

        // 3. Wave-scaled Normal & Elite spawning
        spawnTimer -= dt
        val maxDesired = (18 + currentWave * 10).coerceAtMost(GameConfig.POOL_ENEMIES - 12)
        val spawnInterval = (1.15f - currentWave * 0.08f).coerceIn(0.24f, 1.15f)
        if (spawnTimer <= 0f) {
            spawnTimer = spawnInterval
            val activeCount = pools.activeEnemyCount()
            if (activeCount < maxDesired) {
                val batchSize = (2 + currentWave / 2).coerceIn(2, 7)
                val eliteChance = (0.04f + currentWave * 0.016f).coerceIn(0.04f, 0.22f)
                for (i in 0 until batchSize) {
                    if (pools.activeEnemyCount() >= maxDesired) break
                    val isElite = (currentWave >= 2) && (rng.nextFloat() < eliteChance) && (i == 0)
                    spawnRegularOrElite(player, pools, elapsedSec, isElite)
                }
            }
        }

        // 4. Update all active enemies (AI seek, status effects, poison DoT, knockback, contact attack)
        updateEnemies(dt, player, stats, pools, onPlayerDamaged, onEnemyKilled)
    }

    private fun spawnRegularOrElite(
        player: PlayerState,
        pools: ObjectPoolManager,
        elapsedSec: Float,
        isElite: Boolean
    ) {
        val acquired = pools.acquireEnemy() ?: return
        val (enemy, instanceId) = acquired

        val minutes = elapsedSec / 60f
        val hpScale = (1f + minutes * 0.65f + currentWave * 0.22f) * (1.07f.pow(currentWave - 1))
        val dmgScale = 1f + minutes * 0.30f + (currentWave - 1) * 0.08f
        val speedScale = (1f + minutes * 0.07f).coerceAtMost(1.55f)

        val archetype = when (rng.nextInt(3)) {
            0 -> EnemyArchetype.YEU_MA
            1 -> EnemyArchetype.MA_THU
            else -> EnemyArchetype.TA_DAO
        }

        val (baseName, baseHp, baseDmg, baseSpd, baseRad) = when (archetype) {
            EnemyArchetype.YEU_MA -> FiveSpec("Yêu Ma Tốt", 36f, 8f, 88f, 21f)
            EnemyArchetype.MA_THU -> FiveSpec("U Lang Ma Thú", 28f, 7f, 118f, 19f)
            EnemyArchetype.TA_DAO -> FiveSpec("Tà Đạo Tu Sĩ", 44f, 10f, 78f, 22f)
        }

        val angle = rng.nextFloat() * (2f * PI.toFloat())
        val dist = GameConfig.ENEMY_SPAWN_RING_MIN +
            rng.nextFloat() * (GameConfig.ENEMY_SPAWN_RING_MAX - GameConfig.ENEMY_SPAWN_RING_MIN)
        val sx = (player.position.x + cos(angle) * dist)
            .coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 30f)
        val sy = (player.position.y + sin(angle) * dist)
            .coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 30f)

        if (isElite) {
            val eliteName = when (archetype) {
                EnemyArchetype.YEU_MA -> "Huyết Ma Tướng"
                EnemyArchetype.MA_THU -> "Băng Sương Yêu Vương"
                EnemyArchetype.TA_DAO -> "Hắc Bào Trưởng Lão"
            }
            enemy.reset(
                newInstanceId = instanceId,
                tier = EnemyTier.ELITE,
                archetype = archetype,
                name = eliteName,
                x = sx,
                y = sy,
                radius = baseRad * 1.45f,
                maxHp = baseHp * hpScale * 5.2f,
                damage = baseDmg * dmgScale * 1.55f,
                speed = baseSpd * speedScale * 1.08f,
                expValue = 38 + currentWave * 6
            )
        } else {
            enemy.reset(
                newInstanceId = instanceId,
                tier = EnemyTier.NORMAL,
                archetype = archetype,
                name = baseName,
                x = sx,
                y = sy,
                radius = baseRad,
                maxHp = baseHp * hpScale,
                damage = baseDmg * dmgScale,
                speed = baseSpd * speedScale,
                expValue = 9 + currentWave * 2
            )
        }
    }

    fun spawnBoss(
        player: PlayerState,
        pools: ObjectPoolManager,
        elapsedSec: Float,
        sound: SoundPlayer,
        onBanner: (String) -> Unit
    ): EnemyEntity? {
        val acquired = pools.acquireEnemy() ?: return null
        val (boss, instanceId) = acquired
        val spec = bossRoster[bossesSpawned % bossRoster.size]
        bossesSpawned++

        val minutes = elapsedSec / 60f
        val bossHp = (1150f + bossesSpawned * 780f) * (1f + minutes * 0.45f) * spec.third
        val bossDmg = 20f + bossesSpawned * 6f
        val angle = rng.nextFloat() * (2f * PI.toFloat())
        val sx = (player.position.x + cos(angle) * 520f)
            .coerceIn(GameConfig.ARENA_PADDING + 80f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 80f)
        val sy = (player.position.y + sin(angle) * 520f)
            .coerceIn(GameConfig.ARENA_PADDING + 80f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 80f)

        boss.reset(
            newInstanceId = instanceId,
            tier = EnemyTier.BOSS,
            archetype = spec.second,
            name = spec.first,
            x = sx,
            y = sy,
            radius = 48f,
            maxHp = bossHp,
            damage = bossDmg,
            speed = 112f + bossesSpawned * 6f,
            expValue = 160 + bossesSpawned * 45
        )
        sound.play(SoundEffect.BOSS_SPAWN)
        pools.spawnShockwave(sx, sy, 210f, Color(0xFFFF2B4A), duration = 0.6f, strokeWidth = 8f)
        onBanner("CẢNH BÁO MA TÔN: ${spec.first.uppercase()} GIÁNG LÂM!")
        return boss
    }

    private fun updateEnemies(
        dt: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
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

            // Status timers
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

            // Movement when not frozen or stunned
            if (e.freezeTimer <= 0f && e.stunTimer <= 0f) {
                var effectiveSpeed = e.moveSpeed * e.slowFactor

                // Boss periodic dash burst
                if (e.tier == EnemyTier.BOSS) {
                    e.bossActionTimer -= dt
                    if (e.bossActionTimer <= 0f) {
                        e.bossActionTimer = 4.2f
                        e.knockbackVx += (dx / dist) * 460f
                        e.knockbackVy += (dy / dist) * 460f
                        pools.spawnShockwave(e.x, e.y, 130f, Color(0xFFFF3855), duration = 0.35f, strokeWidth = 6f)
                    }
                }

                e.vx = (dx / dist) * effectiveSpeed
                e.vy = (dy / dist) * effectiveSpeed
                e.x += e.vx * dt
                e.y += e.vy * dt
                e.facingAngle = atan2(dy, dx)
                e.animPhase += dt * (effectiveSpeed / 22f)
            }

            // Soft separation from a few neighbors so swarms form readable rings instead of single pixels
            var sepX = 0f
            var sepY = 0f
            val stepCheck = 1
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
                j = (j + stepCheck) % enemies.size
                checked++
            }
            e.x = (e.x + sepX).coerceIn(GameConfig.ARENA_PADDING + e.radius, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - e.radius)
            e.y = (e.y + sepY).coerceIn(GameConfig.ARENA_PADDING + e.radius, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - e.radius)

            // Reposition far-away normal monsters around player so battle stays intense
            if (e.tier == EnemyTier.NORMAL && dist > 1180f) {
                val respawnAngle = rng.nextFloat() * (2f * PI.toFloat())
                e.x = (player.position.x + cos(respawnAngle) * 560f)
                    .coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 30f)
                e.y = (player.position.y + sin(respawnAngle) * 560f)
                    .coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 30f)
            }

            // Contact attack against player
            val hitDist = e.radius + GameConfig.PLAYER_BODY_RADIUS
            if (player.isAlive && dist < hitDist && e.attackCooldown <= 0f && player.invulnTimer <= 0f) {
                e.attackCooldown = 0.65f
                val actualDmg = stats.applyDamage(e.contactDamage)
                onPlayerDamaged(actualDmg)
            }
        }
    }

    private data class FiveSpec(
        val name: String,
        val hp: Float,
        val dmg: Float,
        val spd: Float,
        val rad: Float
    )
}
