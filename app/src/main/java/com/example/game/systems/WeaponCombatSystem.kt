package com.example.game.systems

import androidx.compose.ui.graphics.Color
import com.example.game.core.SoundEffect
import com.example.game.core.SoundPlayer
import com.example.game.core.Vec2
import com.example.game.data.WeaponId
import com.example.game.data.WeaponRegistry
import com.example.game.meta.EquipmentSpecialEffect
import com.example.game.stats.CharacterStats
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Implements auto-attack combat for all 10 Xianxia Weapons and their unique Lv5 God-Tier mechanics,
 * plus DamageManager (damage multiplier, crit roll, knockback, slow/freeze/stun/poison, and VFX).
 */
class WeaponCombatSystem(private val rng: Random = Random.Default) {

    // Bounded cooldown for Equipment quality Sword-Qi burst (prevents infinite recursion loops!)
    private var swordQiBurstCooldown: Float = 0f

    fun update(
        dt: Float,
        player: PlayerState,
        stats: CharacterStats,
        weaponManager: WeaponManager,
        pools: ObjectPoolManager,
        sound: SoundPlayer,
        onEnemyKilled: (EnemyEntity) -> Unit
    ) {
        if (!player.isAlive) return
        if (swordQiBurstCooldown > 0f) {
            swordQiBurstCooldown = (swordQiBurstCooldown - dt).coerceAtLeast(0f)
        }

        // 1. Update Orbiting Bagua Blades (Bát Quái Luân / Thái Cực Vô Cực Luân)
        updateBaguaOrbit(dt, player, stats, weaponManager, pools, sound, onEnemyKilled)

        // 2. Tick cooldowns & fire all other equipped weapons
        for ((weaponId, level) in weaponManager.getOwnedMap()) {
            if (weaponId == WeaponId.BAT_QUAI_LUAN) continue
            val remaining = weaponManager.getCooldown(weaponId) - dt
            if (remaining <= 0f) {
                val data = WeaponRegistry.get(weaponId)
                val lvStats = data.statsForLevel(level)
                val cd = stats.finalCooldown(lvStats.cooldownSec).coerceAtLeast(0.18f)
                weaponManager.setCooldown(weaponId, cd)
                fireWeapon(weaponId, level, player, stats, pools, sound, onEnemyKilled)
            } else {
                weaponManager.setCooldown(weaponId, remaining)
            }
        }

        // 3. Step active Projectiles & check hits
        updateProjectiles(dt, player, stats, pools, sound, onEnemyKilled)

        // 4. Step active Hazard Zones (Fire Lotuses, Poison Domains, Lightning Pillars, Cleaves, Sonic Rings)
        updateHazards(dt, player, stats, pools, sound, onEnemyKilled)
    }

    // -------------------------------------------------------------------------
    // WEAPON 2: Bát Quái Luân -> Lv5 Thái Cực Vô Cực Luân
    // -------------------------------------------------------------------------
    private fun updateBaguaOrbit(
        dt: Float,
        player: PlayerState,
        stats: CharacterStats,
        weaponManager: WeaponManager,
        pools: ObjectPoolManager,
        sound: SoundPlayer,
        onEnemyKilled: (EnemyEntity) -> Unit
    ) {
        pools.activeOrbitBlades.clear()
        val level = weaponManager.getLevel(WeaponId.BAT_QUAI_LUAN)
        if (level <= 0) return

        val data = WeaponRegistry.get(WeaponId.BAT_QUAI_LUAN)
        val lvStats = data.statsForLevel(level)
        val rootMult = stats.weaponRootMultiplier(WeaponId.BAT_QUAI_LUAN) * stats.weaponSynergyMultiplier(WeaponId.BAT_QUAI_LUAN)
        val effectiveOrbDmg = lvStats.damage * rootMult
        val evolved = level >= 5

        val spinSpeed = lvStats.projectileSpeed * stats.projectileSpeedMultiplier
        weaponManager.orbitPhaseRad = (weaponManager.orbitPhaseRad + spinSpeed * dt) % (2f * PI.toFloat())

        val baseOrbitR = stats.finalArea(lvStats.area)
        val bladeHitRadius = if (evolved) 26f * stats.areaMultiplier else 20f * stats.areaMultiplier
        val innerCount = if (evolved) 4 else lvStats.projectileCount
        val outerCount = if (evolved) 4 else 0

        // Inner ring
        for (i in 0 until innerCount) {
            val angle = weaponManager.orbitPhaseRad + (i * 2f * PI.toFloat() / innerCount)
            val bx = player.position.x + cos(angle) * baseOrbitR
            val by = player.position.y + sin(angle) * baseOrbitR
            pools.activeOrbitBlades.add(
                OrbitBladeSnapshot(
                    x = bx,
                    y = by,
                    spinDeg = (weaponManager.orbitPhaseRad * 260f + i * 90f) % 360f,
                    radius = bladeHitRadius,
                    evolved = evolved,
                    outerRing = false,
                    color = if (evolved) data.evolvedColor else data.primaryColor,
                    weaponLevel = level,
                    orbitRadius = baseOrbitR
                )
            )
            checkOrbitBladeHits(bx, by, bladeHitRadius, effectiveOrbDmg, evolved, player, stats, pools, sound, onEnemyKilled)
        }

        // Lv5 God-Tier Exclusive: Counter-rotating outer Yin-Yang ring!
        if (outerCount > 0) {
            val outerR = baseOrbitR * 1.48f
            for (i in 0 until outerCount) {
                val angle = -weaponManager.orbitPhaseRad * 1.25f + (i * 2f * PI.toFloat() / outerCount)
                val bx = player.position.x + cos(angle) * outerR
                val by = player.position.y + sin(angle) * outerR
                pools.activeOrbitBlades.add(
                    OrbitBladeSnapshot(
                        x = bx,
                        y = by,
                        spinDeg = (-weaponManager.orbitPhaseRad * 340f + i * 90f) % 360f,
                        radius = bladeHitRadius * 1.12f,
                        evolved = true,
                        outerRing = true,
                        color = Color(0xFF00F0FF),
                        weaponLevel = 5,
                        orbitRadius = outerR
                    )
                )
                checkOrbitBladeHits(bx, by, bladeHitRadius * 1.12f, effectiveOrbDmg * 1.15f, true, player, stats, pools, sound, onEnemyKilled)
            }
        }
    }

    private fun checkOrbitBladeHits(
        bx: Float,
        by: Float,
        bladeRadius: Float,
        baseDamage: Float,
        evolved: Boolean,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        sound: SoundPlayer,
        onEnemyKilled: (EnemyEntity) -> Unit
    ) {
        for (e in pools.enemies) {
            if (!e.active || e.baguaHitCooldown > 0f) continue
            val dx = e.x - bx
            val dy = e.y - by
            val hitR = bladeRadius + e.radius
            if (dx * dx + dy * dy <= hitR * hitR) {
                e.baguaHitCooldown = if (evolved) 0.16f else 0.25f
                val pushAngle = atan2(e.y - player.position.y, e.x - player.position.x)
                applyDamageToEnemy(
                    enemy = e,
                    baseDamage = baseDamage,
                    bonusCritRate = if (evolved) 0.10f else 0f,
                    knockbackForce = if (evolved) 210f else 130f,
                    knockbackAngle = pushAngle,
                    stats = stats,
                    pools = pools,
                    sound = sound,
                    hitColor = if (evolved) Color(0xFFFFD700) else Color(0xFF38BDF8),
                    onEnemyKilled = onEnemyKilled
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // AUTO-FIRE DISPATCHER FOR ALL OTHER 9 WEAPONS
    // -------------------------------------------------------------------------
    private fun fireWeapon(
        weaponId: WeaponId,
        level: Int,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        sound: SoundPlayer,
        onEnemyKilled: (EnemyEntity) -> Unit
    ) {
        val data = WeaponRegistry.get(weaponId)
        val rawLv = data.statsForLevel(level)
        val rootMult = stats.weaponRootMultiplier(weaponId) * stats.weaponSynergyMultiplier(weaponId)
        val lv = if (rootMult > 1.001f) rawLv.copy(damage = rawLv.damage * rootMult) else rawLv
        val evolved = level >= 5
        val color = if (evolved) data.evolvedColor else data.primaryColor
        val bonusExtraProj = when {
            EquipmentSpecialEffect.MYTHIC_RESONANCE in stats.activeEquipmentEffects && rng.nextFloat() < 0.25f -> 1
            EquipmentSpecialEffect.EXTRA_PROJECTILE_CHANCE in stats.activeEquipmentEffects && rng.nextFloat() < 0.18f -> 1
            else -> 0
        }

        when (weaponId) {
            // 1. Thanh Phong Kiếm -> Lv5 Vạn Kiếm Quy Tông
            WeaponId.THANH_PHONG_KIEM -> {
                val target = findNearestEnemy(player.position.x, player.position.y, pools, 780f)
                val baseAngle = if (target != null) {
                    atan2(target.y - player.position.y, target.x - player.position.x)
                } else {
                    player.facingAngle
                }
                val speed = stats.finalProjectileSpeed(lv.projectileSpeed)
                val spreadStep = if (evolved) 0.16f else 0.13f
                val totalProj = lv.projectileCount + bonusExtraProj
                val half = (totalProj - 1) * 0.5f
                for (i in 0 until totalProj) {
                    val p = pools.acquireProjectile() ?: break
                    val a = baseAngle + (i - half) * spreadStep
                    p.reset(
                        kind = ProjectileKind.FLYING_SWORD,
                        weaponId = weaponId,
                        evolved = evolved,
                        x = player.position.x + cos(a) * 18f,
                        y = player.position.y + sin(a) * 18f,
                        vx = cos(a) * speed,
                        vy = sin(a) * speed,
                        radius = stats.finalArea(lv.area),
                        damage = lv.damage,
                        pierce = lv.pierce,
                        maxLife = if (evolved) 2.2f else 1.55f,
                        color = color,
                        areaRadius = if (evolved) stats.finalArea(78f) else 0f,
                        homingStrength = if (evolved) 6.5f else 1.6f,
                        weaponLevel = level
                    )
                }
            }

            // 3. Liệt Hỏa Phù -> Lv5 Phần Thiên Hỏa Liên
            WeaponId.LIET_HOA_PHU -> {
                val speed = stats.finalProjectileSpeed(lv.projectileSpeed)
                val targets = findNearestEnemies(player.position.x, player.position.y, pools, 720f, lv.projectileCount)
                for (i in 0 until lv.projectileCount) {
                    val p = pools.acquireProjectile() ?: break
                    val a = if (i < targets.size) {
                        atan2(targets[i].y - player.position.y, targets[i].x - player.position.x)
                    } else {
                        player.facingAngle + i * (2f * PI.toFloat() / lv.projectileCount)
                    }
                    p.reset(
                        kind = ProjectileKind.FIRE_TALISMAN,
                        weaponId = weaponId,
                        evolved = evolved,
                        x = player.position.x,
                        y = player.position.y,
                        vx = cos(a) * speed,
                        vy = sin(a) * speed,
                        radius = 18f * stats.areaMultiplier,
                        damage = lv.damage,
                        pierce = lv.pierce,
                        maxLife = 1.15f,
                        color = color,
                        areaRadius = stats.finalArea(lv.area),
                        weaponLevel = level
                    )
                }
            }

            // 4. Ngũ Lôi Chú -> Lv5 Cửu Thiên Thần Lôi
            WeaponId.NGU_LOI_CHU -> {
                val targets = findRandomEnemiesInRange(player.position.x, player.position.y, pools, 620f, lv.projectileCount)
                val strikeRadius = stats.finalArea(lv.area)
                for (target in targets) {
                    val h = pools.acquireHazard() ?: break
                    h.reset(
                        kind = HazardKind.LIGHTNING_STRIKE,
                        evolved = evolved,
                        x = target.x,
                        y = target.y,
                        currentRadius = strikeRadius,
                        maxRadius = strikeRadius,
                        damage = lv.damage,
                        duration = if (evolved) 0.48f else 0.34f,
                        tickInterval = 99f,
                        color = color,
                        weaponLevel = level
                    )
                    // Immediate impact + stun
                    for (e in pools.enemies) {
                        if (!e.active) continue
                        val d = hypot(e.x - target.x, e.y - target.y)
                        if (d <= strikeRadius + e.radius) {
                            e.stunTimer = maxOf(e.stunTimer, if (evolved) 1.05f else 0.55f)
                            applyDamageToEnemy(
                                enemy = e,
                                baseDamage = lv.damage,
                                bonusCritRate = if (evolved) 0.15f else 0f,
                                knockbackForce = 70f,
                                knockbackAngle = atan2(e.y - target.y, e.x - target.x),
                                stats = stats,
                                pools = pools,
                                sound = sound,
                                hitColor = color,
                                onEnemyKilled = onEnemyKilled
                            )
                        }
                    }
                    // Lv5 God-Tier Exclusive: Chain-Lightning arc jumping to a nearby enemy!
                    if (evolved) {
                        val chainTarget = findNearestEnemyExcluding(target.x, target.y, pools, 240f, target.instanceId)
                        if (chainTarget != null) {
                            h.hasChainArc = true
                            h.secondaryX = chainTarget.x
                            h.secondaryY = chainTarget.y
                            chainTarget.stunTimer = maxOf(chainTarget.stunTimer, 0.85f)
                            applyDamageToEnemy(
                                enemy = chainTarget,
                                baseDamage = lv.damage * 0.82f,
                                bonusCritRate = 0.15f,
                                knockbackForce = 60f,
                                knockbackAngle = atan2(chainTarget.y - target.y, chainTarget.x - target.x),
                                stats = stats,
                                pools = pools,
                                sound = sound,
                                hitColor = Color(0xFFFFD600),
                                onEnemyKilled = onEnemyKilled
                            )
                        }
                    }
                    pools.spawnShockwave(target.x, target.y, strikeRadius * 1.15f, color, duration = 0.28f, strokeWidth = 5f)
                }
            }

            // 5. Băng Phách Châm -> Lv5 Hàn Băng Tuyệt Địa
            WeaponId.BANG_PHACH_CHAM -> {
                val target = findNearestEnemy(player.position.x, player.position.y, pools, 720f)
                val baseAngle = if (target != null) {
                    atan2(target.y - player.position.y, target.x - player.position.x)
                } else {
                    player.facingAngle
                }
                val speed = stats.finalProjectileSpeed(lv.projectileSpeed)
                val spread = if (evolved) 0.17f else 0.12f
                val half = (lv.projectileCount - 1) * 0.5f
                for (i in 0 until lv.projectileCount) {
                    val p = pools.acquireProjectile() ?: break
                    val a = baseAngle + (i - half) * spread
                    p.reset(
                        kind = ProjectileKind.FROST_NEEDLE,
                        weaponId = weaponId,
                        evolved = evolved,
                        x = player.position.x + cos(a) * 16f,
                        y = player.position.y + sin(a) * 16f,
                        vx = cos(a) * speed,
                        vy = sin(a) * speed,
                        radius = stats.finalArea(lv.area),
                        damage = lv.damage,
                        pierce = lv.pierce,
                        maxLife = 1.35f,
                        color = color,
                        weaponLevel = level
                    )
                }
            }

            // 6. Khổng Tước Linh -> Lv5 Thiên Vũ Lưu Tinh
            WeaponId.KHONG_TUOC_LINH -> {
                val target = findNearestEnemy(player.position.x, player.position.y, pools, 720f)
                val baseAngle = if (target != null) {
                    atan2(target.y - player.position.y, target.x - player.position.x)
                } else {
                    player.facingAngle
                }
                val speed = stats.finalProjectileSpeed(lv.projectileSpeed)
                val bonusCrit = if (evolved) 0.25f else (0.08f + level * 0.02f)
                for (i in 0 until lv.projectileCount) {
                    val p = pools.acquireProjectile() ?: break
                    val a = if (evolved) {
                        // Lv5 God-Tier Exclusive: Full 360-degree golden peacock starfall!
                        baseAngle + i * (2f * PI.toFloat() / lv.projectileCount)
                    } else {
                        val half = (lv.projectileCount - 1) * 0.5f
                        baseAngle + (i - half) * 0.16f
                    }
                    p.reset(
                        kind = ProjectileKind.PEACOCK_FEATHER,
                        weaponId = weaponId,
                        evolved = evolved,
                        x = player.position.x,
                        y = player.position.y,
                        vx = cos(a) * speed,
                        vy = sin(a) * speed,
                        radius = stats.finalArea(lv.area),
                        damage = lv.damage,
                        pierce = lv.pierce,
                        maxLife = 1.25f,
                        color = color,
                        bonusCritRate = bonusCrit,
                        weaponLevel = level
                    )
                }
            }

            // 7. Huyền Thiết Đao -> Lv5 Bá Vương Trảm
            WeaponId.HUYEN_THIET_DAO -> {
                val cleaveRadius = stats.finalArea(lv.area)
                val count = lv.projectileCount
                val baseAngle = player.facingAngle
                for (i in 0 until count) {
                    val a = when {
                        evolved -> baseAngle + i * (PI.toFloat() * 0.5f)
                        count == 1 -> baseAngle
                        count == 2 -> baseAngle + i * PI.toFloat()
                        else -> baseAngle + (i - 1) * (PI.toFloat() * 0.66f)
                    }
                    val h = pools.acquireHazard() ?: break
                    h.reset(
                        kind = HazardKind.CLEAVE_ARC,
                        evolved = evolved,
                        x = player.position.x,
                        y = player.position.y,
                        currentRadius = cleaveRadius,
                        maxRadius = cleaveRadius,
                        damage = lv.damage,
                        duration = if (evolved) 0.34f else 0.24f,
                        tickInterval = 99f,
                        color = color,
                        angleRad = a,
                        weaponLevel = level
                    )
                    // Immediate cleave arc hit check
                    val arcHalfAngle = if (evolved) PI.toFloat() else 1.15f
                    for (e in pools.enemies) {
                        if (!e.active) continue
                        val dx = e.x - player.position.x
                        val dy = e.y - player.position.y
                        val dist = hypot(dx, dy)
                        if (dist <= cleaveRadius + e.radius) {
                            val angDiff = kotlin.math.abs(normalizeAngle(atan2(dy, dx) - a))
                            if (evolved || angDiff <= arcHalfAngle) {
                                if (!h.hitOnceIds.add(e.instanceId)) continue
                                applyDamageToEnemy(
                                    enemy = e,
                                    baseDamage = lv.damage,
                                    bonusCritRate = if (evolved) 0.15f else 0.05f,
                                    knockbackForce = if (evolved) 420f else 260f,
                                    knockbackAngle = atan2(dy, dx),
                                    stats = stats,
                                    pools = pools,
                                    sound = sound,
                                    hitColor = color,
                                    onEnemyKilled = onEnemyKilled
                                )
                            }
                        }
                    }
                }
                if (evolved) {
                    pools.spawnShockwave(player.position.x, player.position.y, cleaveRadius * 1.1f, color, duration = 0.32f, strokeWidth = 8f)
                }
            }

            // 8. Vạn Độc Hồ Lô -> Lv5 U Minh Độc Vực
            WeaponId.VAN_DOC_HO_LO -> {
                val speed = stats.finalProjectileSpeed(lv.projectileSpeed)
                val targets = findRandomEnemiesInRange(player.position.x, player.position.y, pools, 580f, lv.projectileCount)
                for (i in 0 until lv.projectileCount) {
                    val p = pools.acquireProjectile() ?: break
                    val a = if (i < targets.size) {
                        atan2(targets[i].y - player.position.y, targets[i].x - player.position.x)
                    } else {
                        rng.nextFloat() * 2f * PI.toFloat()
                    }
                    p.reset(
                        kind = ProjectileKind.POISON_GOURD,
                        weaponId = weaponId,
                        evolved = evolved,
                        x = player.position.x,
                        y = player.position.y,
                        vx = cos(a) * speed,
                        vy = sin(a) * speed,
                        radius = 16f,
                        damage = lv.damage,
                        pierce = 1,
                        maxLife = 0.58f,
                        color = color,
                        areaRadius = stats.finalArea(lv.area),
                        weaponLevel = level
                    )
                }
            }

            // 9. Thiên Cang Phủ -> Lv5 Khai Thiên Thần Phủ
            WeaponId.THIEN_CANG_PHU -> {
                val speed = stats.finalProjectileSpeed(lv.projectileSpeed)
                val target = findNearestEnemy(player.position.x, player.position.y, pools, 720f)
                val baseAngle = if (target != null) {
                    atan2(target.y - player.position.y, target.x - player.position.x)
                } else {
                    player.facingAngle
                }
                val half = (lv.projectileCount - 1) * 0.5f
                for (i in 0 until lv.projectileCount) {
                    val p = pools.acquireProjectile() ?: break
                    val a = baseAngle + (i - half) * (if (evolved) 0.52f else 0.35f)
                    p.reset(
                        kind = ProjectileKind.BOOMERANG_AXE,
                        weaponId = weaponId,
                        evolved = evolved,
                        x = player.position.x,
                        y = player.position.y,
                        vx = cos(a) * speed,
                        vy = sin(a) * speed,
                        radius = stats.finalArea(lv.area),
                        damage = lv.damage,
                        pierce = lv.pierce,
                        maxLife = if (evolved) 2.6f else 1.9f,
                        color = color,
                        weaponLevel = level
                    )
                }
            }

            // 10. Thất Huyền Cầm -> Lv5 Phượng Cầu Hoàng
            WeaponId.THAT_HUYEN_CAM -> {
                val maxR = stats.finalArea(lv.area)
                for (i in 0 until lv.projectileCount) {
                    val h = pools.acquireHazard() ?: break
                    h.reset(
                        kind = HazardKind.SONIC_RING,
                        evolved = evolved,
                        x = player.position.x,
                        y = player.position.y,
                        currentRadius = 26f + i * 24f,
                        maxRadius = maxR + i * 28f,
                        damage = lv.damage,
                        duration = if (evolved) 0.68f else 0.55f,
                        tickInterval = 0.08f,
                        color = color,
                        weaponLevel = level
                    )
                }
                pools.spawnShockwave(player.position.x, player.position.y, maxR, color, duration = 0.45f, strokeWidth = if (evolved) 7f else 4.5f)
            }

            WeaponId.BAT_QUAI_LUAN -> Unit
        }
    }

    // -------------------------------------------------------------------------
    // PROJECTILE STEP & SPECIAL IMPACTS
    // -------------------------------------------------------------------------
    private fun updateProjectiles(
        dt: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        sound: SoundPlayer,
        onEnemyKilled: (EnemyEntity) -> Unit
    ) {
        for (p in pools.projectiles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                if (p.kind == ProjectileKind.POISON_GOURD) {
                    spawnPoisonDomain(p, pools)
                } else if (p.kind == ProjectileKind.FIRE_TALISMAN) {
                    detonateFireTalisman(p, stats, pools, sound, onEnemyKilled)
                }
                p.active = false
                continue
            }

            // Homing steering (Thanh Phong Kiếm / Vạn Kiếm Quy Tông)
            if (p.homingStrength > 0f) {
                val nearest = findNearestEnemy(p.x, p.y, pools, 460f)
                if (nearest != null) {
                    val desired = atan2(nearest.y - p.y, nearest.x - p.x)
                    val cur = atan2(p.vy, p.vx)
                    val diff = normalizeAngle(desired - cur)
                    val speed = hypot(p.vx, p.vy)
                    val nextAngle = cur + diff.coerceIn(-p.homingStrength * dt, p.homingStrength * dt)
                    p.vx = cos(nextAngle) * speed
                    p.vy = sin(nextAngle) * speed
                }
            }

            // Boomerang return curve (Thiên Cang Phủ / Khai Thiên Thần Phủ)
            if (p.kind == ProjectileKind.BOOMERANG_AXE) {
                p.spinAngleDeg = (p.spinAngleDeg + (if (p.evolved) 920f else 680f) * dt) % 360f
                val elapsed = p.maxLife - p.life
                if (elapsed > p.maxLife * 0.40f) {
                    p.returning = true
                    val dx = player.position.x - p.x
                    val dy = player.position.y - p.y
                    val d = hypot(dx, dy).coerceAtLeast(1f)
                    val accel = if (p.evolved) 1450f else 1120f
                    p.vx += (dx / d) * accel * dt
                    p.vy += (dy / d) * accel * dt
                    if (d < 34f && elapsed > p.maxLife * 0.65f) {
                        p.active = false
                        continue
                    }
                }
            } else {
                p.spinAngleDeg = (p.spinAngleDeg + 420f * dt) % 360f
            }

            p.x += p.vx * dt
            p.y += p.vy * dt
            p.angleRad = atan2(p.vy, p.vx)

            // Update trail buffer
            if (p.trail.size >= 8) p.trail.removeFirst()
            p.trail.addLast(Vec2(p.x, p.y))

            // Enemy collisions
            for (e in pools.enemies) {
                if (!e.active) continue
                if (p.hitInstanceIds.contains(e.instanceId)) continue
                val dx = e.x - p.x
                val dy = e.y - p.y
                val hitR = p.radius + e.radius
                if (dx * dx + dy * dy <= hitR * hitR) {
                    p.hitInstanceIds.add(e.instanceId)

                    when (p.kind) {
                        ProjectileKind.FIRE_TALISMAN -> {
                            detonateFireTalisman(p, stats, pools, sound, onEnemyKilled)
                            p.pierceRemaining--
                        }
                        ProjectileKind.POISON_GOURD -> {
                            spawnPoisonDomain(p, pools)
                            p.pierceRemaining = 0
                        }
                        ProjectileKind.FROST_NEEDLE -> {
                            if (p.evolved) {
                                // Lv5 Hàn Băng Tuyệt Địa: Freeze solid + shatter shards!
                                e.freezeTimer = maxOf(e.freezeTimer, 1.35f)
                                e.slowTimer = maxOf(e.slowTimer, 2.5f)
                                e.slowFactor = 0.45f
                                spawnIceShatterShards(e.x, e.y, p.damage * 0.45f, stats, pools)
                            } else {
                                e.slowTimer = maxOf(e.slowTimer, 1.8f)
                                e.slowFactor = 0.65f
                            }
                            applyDamageToEnemy(
                                e, p.damage, p.bonusCritRate, 60f, p.angleRad,
                                stats, pools, sound, p.color, onEnemyKilled
                            )
                            p.pierceRemaining--
                        }
                        ProjectileKind.PEACOCK_FEATHER -> {
                            val wasCrit = applyDamageToEnemy(
                                e, p.damage, p.bonusCritRate, 45f, p.angleRad,
                                stats, pools, sound, p.color, onEnemyKilled
                            )
                            // Lv5 Thiên Vũ Lưu Tinh: Crit splash explosion!
                            if (p.evolved && wasCrit) {
                                pools.spawnShockwave(e.x, e.y, 72f, Color(0xFFFFD43B), duration = 0.25f, strokeWidth = 4f)
                                for (other in pools.enemies) {
                                    if (!other.active || other.instanceId == e.instanceId) continue
                                    if (hypot(other.x - e.x, other.y - e.y) <= 72f + other.radius) {
                                        applyDamageToEnemy(
                                            other, p.damage * 0.55f, 0f, 35f,
                                            atan2(other.y - e.y, other.x - e.x),
                                            stats, pools, sound, Color(0xFFFFD43B), onEnemyKilled
                                        )
                                    }
                                }
                            }
                            p.pierceRemaining--
                        }
                        ProjectileKind.FLYING_SWORD -> {
                            applyDamageToEnemy(
                                e, p.damage, if (p.evolved) 0.12f else 0f, 85f, p.angleRad,
                                stats, pools, sound, p.color, onEnemyKilled
                            )
                            // Lv5 Vạn Kiếm Quy Tông: Sword-qi AoE burst on hit!
                            if (p.evolved && p.areaRadius > 0f) {
                                pools.spawnShockwave(e.x, e.y, p.areaRadius, Color(0xFFFFD700), duration = 0.24f, strokeWidth = 4f)
                                for (other in pools.enemies) {
                                    if (!other.active || other.instanceId == e.instanceId) continue
                                    if (hypot(other.x - e.x, other.y - e.y) <= p.areaRadius) {
                                        applyDamageToEnemy(
                                            other, p.damage * 0.42f, 0f, 55f,
                                            atan2(other.y - e.y, other.x - e.x),
                                            stats, pools, sound, Color(0xFFFFD700), onEnemyKilled
                                        )
                                    }
                                }
                            }
                            p.pierceRemaining--
                        }
                        ProjectileKind.BOOMERANG_AXE -> {
                            val hpBefore = e.hp
                            applyDamageToEnemy(
                                e, p.damage, if (p.evolved) 0.10f else 0f, 150f, p.angleRad,
                                stats, pools, sound, p.color, onEnemyKilled
                            )
                            // Heavy war-axe ground dust & kinetic shockwave on Lv3+ hits
                            if (p.weaponLevel >= 3) {
                                pools.spawnShockwave(e.x, e.y, if (p.evolved) 68f else 42f, Color(0xFFD97706), duration = 0.22f, strokeWidth = if (p.evolved) 5f else 3f)
                            }
                            // Lv5 Khai Thiên Thần Phủ: leech 1 HP on kill!
                            if (p.evolved && hpBefore > 0f && !e.active) {
                                stats.heal(1f)
                            }
                            p.pierceRemaining--
                        }
                        ProjectileKind.ICE_SHARD -> {
                            e.slowTimer = maxOf(e.slowTimer, 1.2f)
                            e.slowFactor = 0.65f
                            applyDamageToEnemy(
                                e, p.damage, 0f, 40f, p.angleRad,
                                stats, pools, sound, p.color, onEnemyKilled
                            )
                            p.pierceRemaining--
                        }
                    }

                    if (p.pierceRemaining <= 0) {
                        p.active = false
                        break
                    }
                }
            }
        }
    }

    private fun detonateFireTalisman(
        p: ProjectileEntity,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        sound: SoundPlayer,
        onEnemyKilled: (EnemyEntity) -> Unit
    ) {
        val radius = p.areaRadius
        pools.spawnShockwave(p.x, p.y, radius * 1.15f, p.color, duration = 0.34f, strokeWidth = if (p.evolved) 8f else 5f)
        for (i in 0 until (if (p.evolved) 12 else 7)) {
            val a = rng.nextFloat() * 2f * PI.toFloat()
            val spd = 90f + rng.nextFloat() * 190f
            pools.spawnParticle(p.x, p.y, cos(a) * spd, sin(a) * spd, 5.5f, p.color, 0.38f)
        }
        for (e in pools.enemies) {
            if (!e.active) continue
            val d = hypot(e.x - p.x, e.y - p.y)
            if (d <= radius + e.radius) {
                applyDamageToEnemy(
                    enemy = e,
                    baseDamage = p.damage,
                    bonusCritRate = if (p.evolved) 0.12f else 0f,
                    knockbackForce = if (p.evolved) 180f else 110f,
                    knockbackAngle = atan2(e.y - p.y, e.x - p.x),
                    stats = stats,
                    pools = pools,
                    sound = sound,
                    hitColor = p.color,
                    onEnemyKilled = onEnemyKilled
                )
            }
        }
        // Leave burning Fire Lotus Pool
        val h = pools.acquireHazard() ?: return
        h.reset(
            kind = HazardKind.FIRE_LOTUS_POOL,
            evolved = p.evolved,
            x = p.x,
            y = p.y,
            currentRadius = radius * 0.85f,
            maxRadius = if (p.evolved) radius * 1.25f else radius * 0.9f,
            damage = p.damage * (if (p.evolved) 0.48f else 0.32f),
            duration = if (p.evolved) 3.6f else 2.4f,
            tickInterval = 0.45f,
            color = p.color
        )
    }

    private fun spawnPoisonDomain(p: ProjectileEntity, pools: ObjectPoolManager) {
        val h = pools.acquireHazard() ?: return
        h.reset(
            kind = HazardKind.POISON_DOMAIN,
            evolved = p.evolved,
            x = p.x,
            y = p.y,
            currentRadius = p.areaRadius,
            maxRadius = p.areaRadius,
            damage = p.damage,
            duration = if (p.evolved) 5.0f else 3.5f,
            tickInterval = 0.45f,
            color = p.color
        )
        pools.spawnShockwave(p.x, p.y, p.areaRadius, p.color, duration = 0.32f, strokeWidth = 5f)
    }

    private fun spawnIceShatterShards(
        x: Float,
        y: Float,
        damage: Float,
        stats: CharacterStats,
        pools: ObjectPoolManager
    ) {
        for (i in 0 until 4) {
            val p = pools.acquireProjectile() ?: break
            val a = i * (PI.toFloat() * 0.5f) + 0.4f
            val spd = stats.finalProjectileSpeed(520f)
            p.reset(
                kind = ProjectileKind.ICE_SHARD,
                weaponId = WeaponId.BANG_PHACH_CHAM,
                evolved = true,
                x = x,
                y = y,
                vx = cos(a) * spd,
                vy = sin(a) * spd,
                radius = 12f,
                damage = damage,
                pierce = 2,
                maxLife = 0.42f,
                color = Color(0xFFBAE6FD)
            )
        }
    }

    // -------------------------------------------------------------------------
    // HAZARD ZONES (Fire Pools, Poison Domains, Sonic Rings, Lightning VFX, Cleaves)
    // -------------------------------------------------------------------------
    private fun updateHazards(
        dt: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        sound: SoundPlayer,
        onEnemyKilled: (EnemyEntity) -> Unit
    ) {
        for (h in pools.hazards) {
            if (!h.active) continue
            h.life -= dt
            if (h.life <= 0f) {
                h.active = false
                continue
            }

            when (h.kind) {
                HazardKind.FIRE_LOTUS_POOL -> {
                    val t = 1f - (h.life / h.maxLife).coerceIn(0f, 1f)
                    if (h.evolved) {
                        h.currentRadius = h.maxRadius * (0.72f + 0.28f * sin(t * PI.toFloat()))
                    }
                    h.tickTimer -= dt
                    if (h.tickTimer <= 0f) {
                        h.tickTimer = h.tickInterval
                        for (e in pools.enemies) {
                            if (!e.active) continue
                            if (hypot(e.x - h.x, e.y - h.y) <= h.currentRadius + e.radius) {
                                applyDamageToEnemy(
                                    e, h.damage, 0f, 20f,
                                    atan2(e.y - h.y, e.x - h.x),
                                    stats, pools, sound, h.color, onEnemyKilled
                                )
                            }
                        }
                    }
                }

                HazardKind.POISON_DOMAIN -> {
                    h.tickTimer -= dt
                    if (h.tickTimer <= 0f) {
                        h.tickTimer = h.tickInterval
                        for (e in pools.enemies) {
                            if (!e.active) continue
                            val dx = h.x - e.x
                            val dy = h.y - e.y
                            val dist = hypot(dx, dy)
                            if (dist <= h.currentRadius + e.radius) {
                                e.slowTimer = maxOf(e.slowTimer, 0.9f)
                                e.slowFactor = if (h.evolved) 0.50f else 0.68f
                                e.poisonTimer = maxOf(e.poisonTimer, 2.4f)
                                e.poisonDps = maxOf(e.poisonDps, stats.finalDamage(h.damage * 0.7f))
                                // Lv5 U Minh Độc Vực: gently pulls enemies inward!
                                if (h.evolved && dist > 12f) {
                                    e.knockbackVx += (dx / dist) * 110f
                                    e.knockbackVy += (dy / dist) * 110f
                                }
                                applyDamageToEnemy(
                                    e, h.damage * 0.55f, 0f, 0f, 0f,
                                    stats, pools, sound, h.color, onEnemyKilled
                                )
                            }
                        }
                    }
                }

                HazardKind.SONIC_RING -> {
                    h.x = player.position.x
                    h.y = player.position.y
                    val progress = 1f - (h.life / h.maxLife).coerceIn(0f, 1f)
                    h.currentRadius = 24f + (h.maxRadius - 24f) * progress
                    val ringBand = if (h.evolved) 42f else 30f
                    for (e in pools.enemies) {
                        if (!e.active || h.hitOnceIds.contains(e.instanceId)) continue
                        val d = hypot(e.x - h.x, e.y - h.y)
                        if (d <= h.currentRadius + e.radius && d >= (h.currentRadius - ringBand - e.radius).coerceAtLeast(0f)) {
                            h.hitOnceIds.add(e.instanceId)
                            e.slowTimer = maxOf(e.slowTimer, if (h.evolved) 2.2f else 1.1f)
                            e.slowFactor = 0.65f
                            if (h.evolved) {
                                // Lv5 Phượng Cầu Hoàng: marks enemy vulnerable (+25% damage taken!)
                                e.vulnTimer = maxOf(e.vulnTimer, 3.5f)
                            }
                            applyDamageToEnemy(
                                e, h.damage, if (h.evolved) 0.12f else 0f,
                                if (h.evolved) 260f else 160f,
                                atan2(e.y - h.y, e.x - h.x),
                                stats, pools, sound, h.color, onEnemyKilled
                            )
                        }
                    }
                }

                HazardKind.CLEAVE_ARC -> {
                    h.x = player.position.x
                    h.y = player.position.y
                }

                HazardKind.LIGHTNING_STRIKE -> Unit
            }
        }
    }

    // -------------------------------------------------------------------------
    // DAMAGE MANAGER: Final Damage, Crit Roll, Knockback, Floating Damage Text
    // -------------------------------------------------------------------------
    private fun applyDamageToEnemy(
        enemy: EnemyEntity,
        baseDamage: Float,
        bonusCritRate: Float,
        knockbackForce: Float,
        knockbackAngle: Float,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        sound: SoundPlayer,
        hitColor: Color,
        onEnemyKilled: (EnemyEntity) -> Unit
    ): Boolean {
        if (!enemy.active) return false

        val totalCritChance = (stats.critRate + bonusCritRate).coerceIn(0f, CharacterStats.MAX_CRIT_RATE)
        val isCrit = rng.nextFloat() < totalCritChance
        var dmg = stats.finalDamage(baseDamage)
        if (isCrit) dmg *= stats.critDamage
        if (enemy.vulnTimer > 0f) dmg *= 1.25f
        if (enemy.shieldTimer > 0f) dmg *= 0.65f // Shielded enemy mitigation

        val finalDmg = dmg.coerceAtLeast(1f)
        enemy.hp -= finalDmg
        enemy.hitFlashTimer = 0.11f

        // Bounded Legendary/Mythic Sword-Qi Crit Burst (cooldown-gated, non-recursive!)
        if (isCrit && swordQiBurstCooldown <= 0f) {
            val isMythic = EquipmentSpecialEffect.MYTHIC_RESONANCE in stats.activeEquipmentEffects
            val isLegendary = EquipmentSpecialEffect.SWORD_QI_BURST in stats.activeEquipmentEffects
            if (isMythic || isLegendary) {
                swordQiBurstCooldown = if (isMythic) 1.0f else 1.25f
                val burstR = if (isMythic) 96f else 82f
                val burstDmg = (finalDmg * if (isMythic) 0.35f else 0.25f).coerceAtLeast(2f)
                val burstColor = if (isMythic) Color(0xFFFF3855) else Color(0xFFFFD700)
                pools.spawnShockwave(enemy.x, enemy.y, burstR, burstColor, duration = 0.26f, strokeWidth = 5f)
                for (other in pools.enemies) {
                    if (!other.active || other.instanceId == enemy.instanceId) continue
                    val d = hypot(other.x - enemy.x, other.y - enemy.y)
                    if (d <= burstR + other.radius) {
                        other.hp -= burstDmg
                        other.hitFlashTimer = 0.08f
                        if (other.hp <= 0f) onEnemyKilled(other)
                    }
                }
            }
        }

        if (knockbackForce > 0f) {
            val resist = when (enemy.tier) {
                EnemyTier.NORMAL -> 1.0f
                EnemyTier.ELITE -> 0.42f
                EnemyTier.BOSS -> 0.12f
            }
            enemy.knockbackVx += cos(knockbackAngle) * knockbackForce * resist
            enemy.knockbackVy += sin(knockbackAngle) * knockbackForce * resist
        }

        // Floating Damage: White for normal, Gold/Crimson for Crit (Section XIII)
        val dmgInt = finalDmg.roundToInt().coerceAtLeast(1)
        val textColor = if (isCrit) Color(0xFFFFD43B) else Color.White
        pools.spawnFloatingText(
            x = enemy.x + (rng.nextFloat() * 20f - 10f),
            y = enemy.y - enemy.radius - 8f,
            text = if (isCrit) "$dmgInt!" else "$dmgInt",
            color = textColor,
            scale = if (isCrit) 1.26f else 0.94f,
            isCrit = isCrit,
            duration = if (isCrit) 0.78f else 0.58f
        )

        // Crisp spark particles
        for (i in 0 until (if (isCrit) 5 else 2)) {
            val a = rng.nextFloat() * 2f * PI.toFloat()
            val spd = 80f + rng.nextFloat() * 140f
            pools.spawnParticle(enemy.x, enemy.y, cos(a) * spd, sin(a) * spd, if (isCrit) 4.8f else 3.4f, hitColor, 0.24f)
        }

        if (isCrit) sound.play(SoundEffect.CRIT_HIT) else sound.play(SoundEffect.CLASH_SPARK)

        if (enemy.hp <= 0f) {
            onEnemyKilled(enemy)
        }
        return isCrit
    }

    // -------------------------------------------------------------------------
    // TARGETING HELPERS
    // -------------------------------------------------------------------------
    private fun findNearestEnemy(x: Float, y: Float, pools: ObjectPoolManager, maxRange: Float): EnemyEntity? {
        var best: EnemyEntity? = null
        var bestSq = maxRange * maxRange
        for (e in pools.enemies) {
            if (!e.active) continue
            val dx = e.x - x
            val dy = e.y - y
            val d2 = dx * dx + dy * dy
            if (d2 < bestSq) {
                bestSq = d2
                best = e
            }
        }
        return best
    }

    private fun findNearestEnemyExcluding(
        x: Float,
        y: Float,
        pools: ObjectPoolManager,
        maxRange: Float,
        excludeInstanceId: Int
    ): EnemyEntity? {
        var best: EnemyEntity? = null
        var bestSq = maxRange * maxRange
        for (e in pools.enemies) {
            if (!e.active || e.instanceId == excludeInstanceId) continue
            val dx = e.x - x
            val dy = e.y - y
            val d2 = dx * dx + dy * dy
            if (d2 < bestSq) {
                bestSq = d2
                best = e
            }
        }
        return best
    }

    private fun findNearestEnemies(
        x: Float,
        y: Float,
        pools: ObjectPoolManager,
        maxRange: Float,
        count: Int
    ): List<EnemyEntity> {
        val maxSq = maxRange * maxRange
        val list = ArrayList<Pair<EnemyEntity, Float>>(16)
        for (e in pools.enemies) {
            if (!e.active) continue
            val dx = e.x - x
            val dy = e.y - y
            val d2 = dx * dx + dy * dy
            if (d2 <= maxSq) list.add(e to d2)
        }
        list.sortBy { it.second }
        return list.take(count).map { it.first }
    }

    private fun findRandomEnemiesInRange(
        x: Float,
        y: Float,
        pools: ObjectPoolManager,
        maxRange: Float,
        count: Int
    ): List<EnemyEntity> {
        val maxSq = maxRange * maxRange
        val inRange = ArrayList<EnemyEntity>(32)
        for (e in pools.enemies) {
            if (!e.active) continue
            val dx = e.x - x
            val dy = e.y - y
            if (dx * dx + dy * dy <= maxSq) inRange.add(e)
        }
        inRange.shuffle(rng)
        return inRange.take(count)
    }

    private fun normalizeAngle(rad: Float): Float {
        var a = rad
        while (a > PI) a -= (2.0 * PI).toFloat()
        while (a < -PI) a += (2.0 * PI).toFloat()
        return a
    }
}
