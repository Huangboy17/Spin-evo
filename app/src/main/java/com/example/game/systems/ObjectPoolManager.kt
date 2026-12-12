package com.example.game.systems

import androidx.compose.ui.graphics.Color
import com.example.game.core.GameConfig
import com.example.game.core.PlayerExpression
import com.example.game.core.Vec2
import com.example.game.data.WeaponId
import com.example.game.dungeon.BossSkillType
import com.example.game.dungeon.EnemyRoleSkill

enum class EnemyTier {
    NORMAL,
    ELITE,
    BOSS
}

enum class EnemyArchetype {
    YEU_MA,   // Crimson-obsidian horned demon warrior
    MA_THU,   // Fanged shadow spirit wolf / beast
    TA_DAO    // Corrupted violet-robed evil cultivator
}

class PlayerState {
    val position = Vec2(GameConfig.ARENA_WIDTH * 0.5f, GameConfig.ARENA_HEIGHT * 0.5f)
    val velocity = Vec2()
    var facingAngle: Float = 0f
    var moveAnimPhase: Float = 0f
    var isMoving: Boolean = false
    var isAlive: Boolean = true
    var invulnTimer: Float = 0f
    var hitFlashTimer: Float = 0f
    var slowTimer: Float = 0f
    var slowImmunityTimer: Float = 0f
    var lastDamageFrameId: Int = -1
    var levelUpGlowTimer: Float = 0f
    var expression: PlayerExpression = PlayerExpression.NEUTRAL
    var expressionTimer: Float = 0f

    fun reset() {
        position.x = GameConfig.ARENA_WIDTH * 0.5f
        position.y = GameConfig.ARENA_HEIGHT * 0.5f
        velocity.x = 0f
        velocity.y = 0f
        facingAngle = 0f
        moveAnimPhase = 0f
        isMoving = false
        isAlive = true
        invulnTimer = 0f
        hitFlashTimer = 0f
        slowTimer = 0f
        slowImmunityTimer = 0f
        lastDamageFrameId = -1
        levelUpGlowTimer = 0f
        expression = PlayerExpression.NEUTRAL
        expressionTimer = 0f
    }
}

class EnemyEntity(val poolId: Int) {
    var active: Boolean = false
    var instanceId: Int = 0
    var tier: EnemyTier = EnemyTier.NORMAL
    var archetype: EnemyArchetype = EnemyArchetype.YEU_MA
    var spriteKey: String = "enemy_1"
    var name: String = "Sơn Tặc"
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var facingAngle: Float = 0f
    var radius: Float = 22f
    var hp: Float = 30f
    var maxHp: Float = 30f
    var contactDamage: Float = 8f
    var moveSpeed: Float = 90f
    var expValue: Int = 10
    var animPhase: Float = 0f
    var hitFlashTimer: Float = 0f
    var attackCooldown: Float = 0f

    // Status effects
    var slowTimer: Float = 0f
    var slowFactor: Float = 1f
    var freezeTimer: Float = 0f
    var stunTimer: Float = 0f
    var knockbackVx: Float = 0f
    var knockbackVy: Float = 0f
    var poisonTimer: Float = 0f
    var poisonDps: Float = 0f
    var poisonTickAccum: Float = 0f
    var vulnTimer: Float = 0f // Amplified damage from Phượng Cầu Hoàng
    var baguaHitCooldown: Float = 0f // Prevents instant per-frame multi-hits from orbit blades
    var bossActionTimer: Float = 0f
    var roleSkill: EnemyRoleSkill = EnemyRoleSkill.NONE
    var skillCooldown: Float = 2.8f
    var shieldTimer: Float = 0f
    var hasteBuffTimer: Float = 0f
    var bossSkillType: BossSkillType? = null
    var bossPhase: Int = 1

    // 8-Role Combat Identity & 10-State AI FSM
    var combatRole: EnemyCombatRole = EnemyCombatRole.MELEE
    var meleeVariant: MeleeVariant = MeleeVariant.STANDARD
    var rangedPattern: RangedPattern = RangedPattern.SINGLE_BOLT
    var poisonPattern: PoisonPattern = PoisonPattern.POISON_ORB_POOL
    var controllerPattern: ControllerPattern = ControllerPattern.FROST_ZONE
    var aiState: EnemyAiState = EnemyAiState.CHASE
    var aiStateTimer: Float = 0f
    var stateLockTimer: Float = 0f
    var idealRangeMin: Float = 0f
    var idealRangeMax: Float = 70f
    var chargeDirX: Float = 1f
    var chargeDirY: Float = 0f
    var chargeHitPlayer: Boolean = false
    var summonerOwnerId: Int = 0
    var aliveTimeSec: Float = 0f
    var poisonTrailAccum: Float = 0f
    var bossSkillCursor: Int = 0
    var exploderBlastRadius: Float = 96f

    fun reset(
        newInstanceId: Int,
        tier: EnemyTier,
        archetype: EnemyArchetype,
        name: String,
        x: Float,
        y: Float,
        radius: Float,
        maxHp: Float,
        damage: Float,
        speed: Float,
        expValue: Int,
        spriteKey: String = "enemy_1",
        roleSkill: EnemyRoleSkill = EnemyRoleSkill.NONE,
        bossSkillType: BossSkillType? = null,
        combatRole: EnemyCombatRole = EnemyCombatRole.MELEE,
        meleeVariant: MeleeVariant = MeleeVariant.STANDARD,
        rangedPattern: RangedPattern = RangedPattern.SINGLE_BOLT,
        poisonPattern: PoisonPattern = PoisonPattern.POISON_ORB_POOL,
        controllerPattern: ControllerPattern = ControllerPattern.FROST_ZONE,
        summonerOwnerId: Int = 0
    ) {
        this.active = true
        this.instanceId = newInstanceId
        this.tier = tier
        this.archetype = archetype
        this.spriteKey = spriteKey
        this.name = name
        this.x = x
        this.y = y
        this.vx = 0f
        this.vy = 0f
        this.facingAngle = 0f
        this.radius = radius
        this.hp = maxHp
        this.maxHp = maxHp
        this.contactDamage = damage
        this.moveSpeed = speed
        this.expValue = expValue
        this.animPhase = (newInstanceId % 17) * 0.4f
        this.hitFlashTimer = 0f
        this.attackCooldown = 0.25f
        this.slowTimer = 0f
        this.slowFactor = 1f
        this.freezeTimer = 0f
        this.stunTimer = 0f
        this.knockbackVx = 0f
        this.knockbackVy = 0f
        this.poisonTimer = 0f
        this.poisonDps = 0f
        this.poisonTickAccum = 0f
        this.vulnTimer = 0f
        this.baguaHitCooldown = 0f
        this.bossActionTimer = 2.6f
        this.roleSkill = roleSkill
        this.skillCooldown = 1.6f + (newInstanceId % 5) * 0.32f
        this.shieldTimer = 0f
        this.hasteBuffTimer = 0f
        this.bossSkillType = bossSkillType
        this.bossPhase = 1
        this.combatRole = combatRole
        this.meleeVariant = meleeVariant
        this.rangedPattern = rangedPattern
        this.poisonPattern = poisonPattern
        this.controllerPattern = controllerPattern
        this.aiState = EnemyAiState.CHASE
        this.aiStateTimer = 0f
        this.stateLockTimer = 0f
        this.chargeDirX = 1f
        this.chargeDirY = 0f
        this.chargeHitPlayer = false
        this.summonerOwnerId = summonerOwnerId
        this.aliveTimeSec = 0f
        this.poisonTrailAccum = 0f
        this.bossSkillCursor = 0
        this.exploderBlastRadius = (radius * 4.4f).coerceIn(82f, 118f)
        when (combatRole) {
            EnemyCombatRole.RANGED -> {
                idealRangeMin = 210f
                idealRangeMax = 350f
            }
            EnemyCombatRole.POISON_DENIAL -> {
                idealRangeMin = 155f
                idealRangeMax = 300f
            }
            EnemyCombatRole.SUMMONER -> {
                idealRangeMin = 240f
                idealRangeMax = 390f
            }
            EnemyCombatRole.SUPPORT -> {
                idealRangeMin = 210f
                idealRangeMax = 360f
            }
            EnemyCombatRole.CONTROLLER -> {
                idealRangeMin = 185f
                idealRangeMax = 330f
            }
            EnemyCombatRole.CHARGER -> {
                idealRangeMin = 110f
                idealRangeMax = 310f
            }
            EnemyCombatRole.MELEE, EnemyCombatRole.EXPLODER -> {
                idealRangeMin = 0f
                idealRangeMax = 54f
            }
        }
    }
}

enum class ProjectileKind {
    FLYING_SWORD,      // Thanh Phong Kiếm / Vạn Kiếm Quy Tông
    FIRE_TALISMAN,     // Liệt Hỏa Phù / Phần Thiên Hỏa Liên
    FROST_NEEDLE,      // Băng Phách Châm / Hàn Băng Tuyệt Địa
    PEACOCK_FEATHER,   // Khổng Tước Linh / Thiên Vũ Lưu Tinh
    POISON_GOURD,      // Vạn Độc Hồ Lô / U Minh Độc Vực
    BOOMERANG_AXE,     // Thiên Cang Phủ / Khai Thiên Thần Phủ
    ICE_SHARD          // Shatter fragments from Lv5 Hàn Băng Tuyệt Địa
}

class ProjectileEntity {
    var active: Boolean = false
    var kind: ProjectileKind = ProjectileKind.FLYING_SWORD
    var weaponId: WeaponId = WeaponId.THANH_PHONG_KIEM
    var weaponLevel: Int = 1
    var evolved: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var originX: Float = 0f
    var originY: Float = 0f
    var angleRad: Float = 0f
    var spinAngleDeg: Float = 0f
    var radius: Float = 16f
    var damage: Float = 20f
    var bonusCritRate: Float = 0f
    var pierceRemaining: Int = 1
    var life: Float = 1.5f
    var maxLife: Float = 1.5f
    var areaRadius: Float = 60f
    var homingStrength: Float = 0f
    var returning: Boolean = false
    var color: Color = Color.Cyan
    val trail = ArrayDeque<Vec2>(10)
    val hitInstanceIds = HashSet<Int>(16)

    fun reset(
        kind: ProjectileKind,
        weaponId: WeaponId,
        evolved: Boolean,
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        radius: Float,
        damage: Float,
        pierce: Int,
        maxLife: Float,
        color: Color,
        areaRadius: Float = 60f,
        bonusCritRate: Float = 0f,
        homingStrength: Float = 0f,
        weaponLevel: Int = if (evolved) 5 else 1
    ) {
        this.active = true
        this.kind = kind
        this.weaponId = weaponId
        this.weaponLevel = weaponLevel.coerceIn(1, 5)
        this.evolved = evolved
        this.x = x
        this.y = y
        this.originX = x
        this.originY = y
        this.vx = vx
        this.vy = vy
        this.angleRad = kotlin.math.atan2(vy, vx)
        this.spinAngleDeg = 0f
        this.radius = radius
        this.damage = damage
        this.bonusCritRate = bonusCritRate
        this.pierceRemaining = pierce
        this.life = maxLife
        this.maxLife = maxLife
        this.areaRadius = areaRadius
        this.homingStrength = homingStrength
        this.returning = false
        this.color = color
        this.trail.clear()
        this.trail.addLast(Vec2(x, y))
        this.hitInstanceIds.clear()
    }
}

enum class HazardKind {
    FIRE_LOTUS_POOL,   // Liệt Hỏa Phù / Phần Thiên Hỏa Liên
    POISON_DOMAIN,     // Vạn Độc Hồ Lô / U Minh Độc Vực
    LIGHTNING_STRIKE,  // Ngũ Lôi Chú / Cửu Thiên Thần Lôi
    CLEAVE_ARC,        // Huyền Thiết Đao / Bá Vương Trảm
    SONIC_RING         // Thất Huyền Cầm / Phượng Cầu Hoàng
}

class HazardZoneEntity {
    var active: Boolean = false
    var kind: HazardKind = HazardKind.FIRE_LOTUS_POOL
    var weaponLevel: Int = 1
    var evolved: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var angleRad: Float = 0f
    var currentRadius: Float = 40f
    var maxRadius: Float = 90f
    var damage: Float = 20f
    var life: Float = 1f
    var maxLife: Float = 1f
    var tickTimer: Float = 0f
    var tickInterval: Float = 0.45f
    var color: Color = Color.Red
    var secondaryX: Float = 0f // Used for lightning chain arc endpoint
    var secondaryY: Float = 0f
    var hasChainArc: Boolean = false
    val hitOnceIds = HashSet<Int>(32)

    fun reset(
        kind: HazardKind,
        evolved: Boolean,
        x: Float,
        y: Float,
        currentRadius: Float,
        maxRadius: Float,
        damage: Float,
        duration: Float,
        tickInterval: Float,
        color: Color,
        angleRad: Float = 0f,
        weaponLevel: Int = if (evolved) 5 else 1
    ) {
        this.active = true
        this.kind = kind
        this.weaponLevel = weaponLevel.coerceIn(1, 5)
        this.evolved = evolved
        this.x = x
        this.y = y
        this.angleRad = angleRad
        this.currentRadius = currentRadius
        this.maxRadius = maxRadius
        this.damage = damage
        this.life = duration
        this.maxLife = duration
        this.tickTimer = 0f
        this.tickInterval = tickInterval
        this.color = color
        this.hasChainArc = false
        this.hitOnceIds.clear()
    }
}

class ExpGemEntity {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var expValue: Int = 8
    var radius: Float = 8f
    var color: Color = Color(0xFF34F5A4)
    var pulsePhase: Float = 0f
    var magnetized: Boolean = false

    fun reset(x: Float, y: Float, expValue: Int) {
        this.active = true
        this.x = x
        this.y = y
        this.expValue = expValue
        this.magnetized = false
        this.pulsePhase = (x + y) * 0.05f
        when {
            expValue >= 60 -> {
                radius = 14f
                color = Color(0xFFFFD700)
            }
            expValue >= 22 -> {
                radius = 11f
                color = Color(0xFF00F0FF)
            }
            else -> {
                radius = 8.5f
                color = Color(0xFF34F5A4)
            }
        }
    }
}

class ChestEntity(
    val id: Int,
    var x: Float,
    var y: Float,
    var fromBossOrElite: Boolean,
    var bobPhase: Float = 0f,
    var active: Boolean = true
)

enum class SupportItemKind {
    POTION_HP,
    MAGNET,
    LINH_THACH_DROP
}

class EnemyProjectileEntity {
    var active: Boolean = false
    var kind: EnemyProjectileKind = EnemyProjectileKind.BOLT
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var radius: Float = 9f
    var damage: Float = 10f
    var life: Float = 2.4f
    var color: Color = Color(0xFFFF3855)
    var homingStrength: Float = 0f
    var aoeBlastRadius: Float = 0f
    var appliesSlowSec: Float = 0f
    var spawnsPoisonPool: Boolean = false

    fun reset(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        radius: Float,
        damage: Float,
        color: Color,
        life: Float = 2.4f,
        kind: EnemyProjectileKind = EnemyProjectileKind.BOLT,
        homingStrength: Float = 0f,
        aoeBlastRadius: Float = 0f,
        appliesSlowSec: Float = 0f,
        spawnsPoisonPool: Boolean = false
    ) {
        this.active = true
        this.kind = kind
        this.x = x
        this.y = y
        this.vx = vx
        this.vy = vy
        this.radius = radius
        this.damage = damage
        this.color = color
        this.life = life
        this.homingStrength = homingStrength
        this.aoeBlastRadius = aoeBlastRadius
        this.appliesSlowSec = appliesSlowSec
        this.spawnsPoisonPool = spawnsPoisonPool
    }
}

class DangerZoneEntity {
    var active: Boolean = false
    var kind: EnemyZoneKind = EnemyZoneKind.BLAST_WARNING
    var x: Float = 0f
    var y: Float = 0f
    var radius: Float = 84f
    var delay: Float = 1.1f
    var maxDelay: Float = 1.1f
    var activeDuration: Float = 0f
    var maxActiveDuration: Float = 0f
    var tickTimer: Float = 0f
    var damage: Float = 18f
    var color: Color = Color(0xFFFF3855)
    var ownerInstanceId: Int = 0
    var appliesSlowSec: Float = 0f
    var triggered: Boolean = false

    fun reset(
        x: Float,
        y: Float,
        radius: Float,
        delay: Float,
        damage: Float,
        color: Color,
        kind: EnemyZoneKind = EnemyZoneKind.BLAST_WARNING,
        activeDuration: Float = 0f,
        ownerInstanceId: Int = 0,
        appliesSlowSec: Float = 0f
    ) {
        this.active = true
        this.kind = kind
        this.x = x
        this.y = y
        this.radius = radius
        this.delay = delay
        this.maxDelay = delay.coerceAtLeast(0.1f)
        this.activeDuration = activeDuration
        this.maxActiveDuration = activeDuration.coerceAtLeast(0.1f)
        this.tickTimer = 0f
        this.damage = damage
        this.color = color
        this.ownerInstanceId = ownerInstanceId
        this.appliesSlowSec = appliesSlowSec
        this.triggered = false
    }
}

class SupportItemEntity {
    var active: Boolean = false
    var kind: SupportItemKind = SupportItemKind.POTION_HP
    var x: Float = 0f
    var y: Float = 0f
    var bobPhase: Float = 0f

    fun reset(x: Float, y: Float, kind: SupportItemKind) {
        this.active = true
        this.kind = kind
        this.x = x
        this.y = y
        this.bobPhase = (x + y) * 0.04f
    }
}

class Particle {
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var radius: Float = 4f
    var color: Color = Color.White
    var life: Float = 0f
    var maxLife: Float = 0.5f
    var active: Boolean = false
}

class ShockwaveRing {
    var x: Float = 0f
    var y: Float = 0f
    var currentRadius: Float = 10f
    var maxRadius: Float = 120f
    var color: Color = Color.White
    var life: Float = 0f
    var maxLife: Float = 0.5f
    var strokeWidth: Float = 5f
    var active: Boolean = false
}

class FloatingText {
    var x: Float = 0f
    var y: Float = 0f
    var text: String = ""
    var color: Color = Color.White
    var scale: Float = 1f
    var isCrit: Boolean = false
    var life: Float = 0f
    var maxLife: Float = 0.8f
    var active: Boolean = false
}

data class OrbitBladeSnapshot(
    val x: Float,
    val y: Float,
    val spinDeg: Float,
    val radius: Float,
    val evolved: Boolean,
    val outerRing: Boolean,
    val color: Color,
    val weaponLevel: Int = if (evolved) 5 else 1,
    val orbitRadius: Float = 96f
)

/**
 * Fixed-capacity Object Pool Manager (Section XVI) preventing per-frame GC spikes at 60 FPS.
 */
class ObjectPoolManager {
    val enemies = Array(GameConfig.POOL_ENEMIES) { EnemyEntity(it) }
    val projectiles = Array(GameConfig.POOL_PROJECTILES) { ProjectileEntity() }
    val hazards = Array(GameConfig.POOL_HAZARDS) { HazardZoneEntity() }
    val expGems = Array(GameConfig.POOL_EXP_GEMS) { ExpGemEntity() }
    val particles = Array(GameConfig.POOL_PARTICLES) { Particle() }
    val shockwaves = Array(GameConfig.POOL_SHOCKWAVES) { ShockwaveRing() }
    val floatingTexts = Array(GameConfig.POOL_FLOATING_TEXTS) { FloatingText() }
    val supportItems = Array(24) { SupportItemEntity() }
    // Strict concurrency caps so bullets & area zones NEVER flood the screen or drop FPS
    val enemyProjectiles = Array(48) { EnemyProjectileEntity() }
    val dangerZones = Array(18) { DangerZoneEntity() }
    val chests = mutableListOf<ChestEntity>()
    val activeOrbitBlades = mutableListOf<OrbitBladeSnapshot>()

    private var nextEnemyInstanceId = 1
    private var nextChestId = 1
    private var particleCursor = 0
    private var shockwaveCursor = 0
    private var floatingTextCursor = 0
    private var enemyProjCursor = 0
    private var dangerZoneCursor = 0

    fun clearAll() {
        for (e in enemies) e.active = false
        for (p in projectiles) p.active = false
        for (h in hazards) h.active = false
        for (g in expGems) g.active = false
        for (pt in particles) pt.active = false
        for (sw in shockwaves) sw.active = false
        for (ft in floatingTexts) ft.active = false
        for (si in supportItems) si.active = false
        for (ep in enemyProjectiles) ep.active = false
        for (dz in dangerZones) dz.active = false
        chests.clear()
        activeOrbitBlades.clear()
        nextEnemyInstanceId = 1
        nextChestId = 1
    }

    fun activeEnemyProjectileCount(): Int {
        var count = 0
        for (ep in enemyProjectiles) if (ep.active) count++
        return count
    }

    fun activeAreaZoneCount(kindFilter: EnemyZoneKind? = null): Int {
        var count = 0
        for (dz in dangerZones) {
            if (dz.active && (kindFilter == null || dz.kind == kindFilter)) count++
        }
        return count
    }

    fun activeSummonsCount(ownerId: Int? = null): Int {
        var count = 0
        for (e in enemies) {
            if (e.active && e.summonerOwnerId != 0 && (ownerId == null || e.summonerOwnerId == ownerId)) {
                count++
            }
        }
        return count
    }

    fun spawnEnemyProjectile(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        radius: Float,
        damage: Float,
        color: Color,
        life: Float = 2.4f,
        kind: EnemyProjectileKind = EnemyProjectileKind.BOLT,
        homingStrength: Float = 0f,
        aoeBlastRadius: Float = 0f,
        appliesSlowSec: Float = 0f,
        spawnsPoisonPool: Boolean = false
    ): Boolean {
        // Fairness cap: never flood the screen with undodgeable bullet curtains (40 max)
        if (activeEnemyProjectileCount() >= 40) return false
        for (i in enemyProjectiles.indices) {
            val idx = (enemyProjCursor + i) % enemyProjectiles.size
            val ep = enemyProjectiles[idx]
            if (!ep.active) {
                enemyProjCursor = (idx + 1) % enemyProjectiles.size
                ep.reset(x, y, vx, vy, radius, damage, color, life, kind, homingStrength, aoeBlastRadius, appliesSlowSec, spawnsPoisonPool)
                return true
            }
        }
        return false
    }

    fun spawnDangerZone(
        x: Float,
        y: Float,
        radius: Float,
        delay: Float,
        damage: Float,
        color: Color,
        kind: EnemyZoneKind = EnemyZoneKind.BLAST_WARNING,
        activeDuration: Float = 0f,
        ownerInstanceId: Int = 0,
        appliesSlowSec: Float = 0f
    ): Boolean {
        // Fairness cap: never blanket the whole arena with persistent poison/fire/frost pools!
        if (kind == EnemyZoneKind.POISON_POOL && activeAreaZoneCount(EnemyZoneKind.POISON_POOL) >= 6) return false
        if (kind == EnemyZoneKind.FIRE_POOL && activeAreaZoneCount(EnemyZoneKind.FIRE_POOL) >= 5) return false
        if (kind == EnemyZoneKind.FROST_ZONE && activeAreaZoneCount(EnemyZoneKind.FROST_ZONE) >= 4) return false
        if (kind == EnemyZoneKind.BUFF_AURA && activeAreaZoneCount(EnemyZoneKind.BUFF_AURA) >= 3) return false

        for (i in dangerZones.indices) {
            val idx = (dangerZoneCursor + i) % dangerZones.size
            val dz = dangerZones[idx]
            if (!dz.active) {
                dangerZoneCursor = (idx + 1) % dangerZones.size
                dz.reset(x, y, radius, delay, damage, color, kind, activeDuration, ownerInstanceId, appliesSlowSec)
                return true
            }
        }
        return false
    }

    fun cancelOwnerZones(ownerInstanceId: Int) {
        if (ownerInstanceId == 0) return
        for (dz in dangerZones) {
            if (dz.active && dz.ownerInstanceId == ownerInstanceId &&
                (dz.kind == EnemyZoneKind.SUMMON_CIRCLE || dz.kind == EnemyZoneKind.BUFF_AURA)
            ) {
                dz.active = false
            }
        }
    }

    fun spawnSupportItem(x: Float, y: Float, kind: SupportItemKind) {
        for (si in supportItems) {
            if (!si.active) {
                si.reset(
                    x = x.coerceIn(GameConfig.ARENA_PADDING + 40f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 40f),
                    y = y.coerceIn(GameConfig.ARENA_PADDING + 40f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 40f),
                    kind = kind
                )
                return
            }
        }
    }

    fun acquireEnemy(): Pair<EnemyEntity, Int>? {
        for (e in enemies) {
            if (!e.active) {
                return e to nextEnemyInstanceId++
            }
        }
        return null
    }

    fun activeEnemyCount(): Int {
        var count = 0
        for (e in enemies) if (e.active) count++
        return count
    }

    fun activeBoss(): EnemyEntity? {
        for (e in enemies) {
            if (e.active && e.tier == EnemyTier.BOSS) return e
        }
        return null
    }

    fun acquireProjectile(): ProjectileEntity? {
        for (p in projectiles) {
            if (!p.active) return p
        }
        return null
    }

    fun acquireHazard(): HazardZoneEntity? {
        for (h in hazards) {
            if (!h.active) return h
        }
        return null
    }

    fun spawnExpGem(x: Float, y: Float, expValue: Int) {
        // Merge into an existing nearby gem if pool is full so EXP is never lost!
        for (g in expGems) {
            if (!g.active) {
                g.reset(x, y, expValue)
                return
            }
        }
        // Pool full: merge into nearest non-magnetized gem
        var best: ExpGemEntity? = null
        var bestDistSq = Float.MAX_VALUE
        for (g in expGems) {
            if (!g.active) continue
            val dx = g.x - x
            val dy = g.y - y
            val d2 = dx * dx + dy * dy
            if (d2 < bestDistSq) {
                bestDistSq = d2
                best = g
            }
        }
        best?.let {
            it.expValue += expValue
            if (it.expValue >= 60) {
                it.radius = 14f
                it.color = Color(0xFFFFD700)
            }
        }
    }

    fun spawnChest(x: Float, y: Float, fromBossOrElite: Boolean) {
        if (chests.size >= GameConfig.MAX_ACTIVE_CHESTS && !fromBossOrElite) return
        chests.add(
            ChestEntity(
                id = nextChestId++,
                x = x.coerceIn(GameConfig.ARENA_PADDING + 60f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 60f),
                y = y.coerceIn(GameConfig.ARENA_PADDING + 60f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 60f),
                fromBossOrElite = fromBossOrElite
            )
        )
    }

    fun spawnParticle(x: Float, y: Float, vx: Float, vy: Float, radius: Float, color: Color, life: Float) {
        // 60 FPS throttle: skip half of minor cosmetic particles only when screen has >100 active enemies
        if (activeEnemyCount() > 100 && (particleCursor and 1) == 1) {
            particleCursor = (particleCursor + 1) % particles.size
            return
        }
        val p = particles[particleCursor]
        particleCursor = (particleCursor + 1) % particles.size
        p.x = x
        p.y = y
        p.vx = vx
        p.vy = vy
        p.radius = radius
        p.color = color
        p.life = life
        p.maxLife = life
        p.active = true
    }

    fun spawnShockwave(x: Float, y: Float, maxRadius: Float, color: Color, duration: Float = 0.35f, strokeWidth: Float = 5f) {
        val sw = shockwaves[shockwaveCursor]
        shockwaveCursor = (shockwaveCursor + 1) % shockwaves.size
        sw.x = x
        sw.y = y
        sw.currentRadius = 10f
        sw.maxRadius = maxRadius
        sw.color = color
        sw.life = duration
        sw.maxLife = duration
        sw.strokeWidth = strokeWidth
        sw.active = true
    }

    fun spawnFloatingText(
        x: Float,
        y: Float,
        text: String,
        color: Color,
        scale: Float = 1f,
        isCrit: Boolean = false,
        duration: Float = 0.72f
    ) {
        val ft = floatingTexts[floatingTextCursor]
        floatingTextCursor = (floatingTextCursor + 1) % floatingTexts.size
        ft.x = x
        ft.y = y
        ft.text = text
        ft.color = color
        ft.scale = scale
        ft.isCrit = isCrit
        ft.life = duration
        ft.maxLife = duration
        ft.active = true
    }
}
