package com.example.game.systems

import androidx.compose.ui.graphics.Color
import com.example.game.assets.AssetLoader
import com.example.game.core.GameConfig
import com.example.game.core.SoundEffect
import com.example.game.core.SoundPlayer
import com.example.game.dungeon.BossSkillType
import com.example.game.dungeon.DifficultyManager
import com.example.game.dungeon.DungeonConfig
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonEnemyTemplate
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
 * Time-based survival pressure curve (0-2m Easy -> 2-5m Medium -> 5-8m Hard -> 8-12m Very Hard
 * -> 12-15m Extreme -> 15m+ Challenge) combined cleanly with Dungeon DifficultyManager.
 */
data class SurvivalTimeScaling(
    val tierLabel: String,
    val hpMult: Float,
    val dmgMult: Float,
    val speedMult: Float,
    val spawnRateMult: Float,
    val packBonus: Int,
    val eliteChanceBonus: Float
)

/**
 * Unified Dungeon WaveManager + 8-Role 10-State AI FSM + 5 Tactical Squad Formations
 * + Unified EnemyProjectile/AreaEffect/Warning Manager + Multi-Phase 4-Skill Boss AI.
 */
class WaveAndBossManager(private val rng: Random = Random.Default) {

    companion object {
        const val MAX_SUMMONS_PER_SUMMONER = 3
        const val MAX_TOTAL_SUMMONS = 14
        const val MAX_RANGED_ENGAGE_DIST = 450f // Never shoot player from off-screen!
        const val MAX_PLAYER_SLOW_SEC = 1.75f
        const val PLAYER_SLOW_IMMUNITY_SEC = 2.25f

        fun computeSurvivalTimeScaling(elapsedSec: Float): SurvivalTimeScaling {
            val sec = elapsedSec.coerceAtLeast(0f)
            return when {
                sec < 120f -> {
                    val t = sec / 120f
                    SurvivalTimeScaling(
                        tierLabel = "Dễ (0-2p)",
                        hpMult = 1.00f + t * 0.18f,
                        dmgMult = 1.05f + t * 0.15f,
                        speedMult = 1.04f + t * 0.06f,
                        spawnRateMult = 1.00f + t * 0.12f,
                        packBonus = 0,
                        eliteChanceBonus = 0.00f
                    )
                }
                sec < 300f -> {
                    val t = (sec - 120f) / 180f
                    SurvivalTimeScaling(
                        tierLabel = "Trung Bình (2-5p)",
                        hpMult = 1.25f + t * 0.45f,
                        dmgMult = 1.25f + t * 0.28f,
                        speedMult = 1.12f + t * 0.10f,
                        spawnRateMult = 1.18f + t * 0.22f,
                        packBonus = 1,
                        eliteChanceBonus = 0.04f
                    )
                }
                sec < 480f -> {
                    val t = (sec - 300f) / 180f
                    SurvivalTimeScaling(
                        tierLabel = "Khó (5-8p)",
                        hpMult = 1.75f + t * 0.55f,
                        dmgMult = 1.55f + t * 0.30f,
                        speedMult = 1.22f + t * 0.10f,
                        spawnRateMult = 1.42f + t * 0.20f,
                        packBonus = 2,
                        eliteChanceBonus = 0.08f
                    )
                }
                sec < 720f -> {
                    val t = (sec - 480f) / 240f
                    SurvivalTimeScaling(
                        tierLabel = "Rất Khó (8-12p)",
                        hpMult = 2.35f + t * 0.65f,
                        dmgMult = 1.88f + t * 0.35f,
                        speedMult = 1.32f + t * 0.10f,
                        spawnRateMult = 1.62f + t * 0.20f,
                        packBonus = 3,
                        eliteChanceBonus = 0.12f
                    )
                }
                sec < 900f -> {
                    val t = (sec - 720f) / 180f
                    SurvivalTimeScaling(
                        tierLabel = "Cực Khó (12-15p)",
                        hpMult = 3.05f + t * 0.55f,
                        dmgMult = 2.25f + t * 0.30f,
                        speedMult = 1.42f + t * 0.08f,
                        spawnRateMult = 1.82f + t * 0.18f,
                        packBonus = 4,
                        eliteChanceBonus = 0.16f
                    )
                }
                else -> {
                    val extraMin = ((sec - 900f) / 60f).coerceAtMost(10f)
                    SurvivalTimeScaling(
                        tierLabel = "Thử Thách (15p+)",
                        hpMult = (3.65f + extraMin * 0.20f).coerceAtMost(5.65f),
                        dmgMult = (2.58f + extraMin * 0.14f).coerceAtMost(4.00f),
                        speedMult = (1.50f + extraMin * 0.02f).coerceAtMost(1.68f),
                        spawnRateMult = (2.00f + extraMin * 0.06f).coerceAtMost(2.45f),
                        packBonus = 5,
                        eliteChanceBonus = 0.20f
                    )
                }
            }
        }
    }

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
    var lastSpawnedFormation: SquadFormationType? = null
        private set

    private var spawnTimer: Float = 0.25f
    private var formationTimer: Float = 18f
    private var nextChestTimeSec: Float = 48f
    private var simFrameId: Int = 0
    var viewportHalfW: Float = 720f
        private set
    var viewportHalfH: Float = 410f
        private set

    fun updateViewportBounds(halfW: Float, halfH: Float) {
        viewportHalfW = halfW.coerceIn(280f, 1300f)
        viewportHalfH = halfH.coerceIn(280f, 1300f)
    }

    /**
     * Computes an off-screen spawn position strictly outside the rectangular Landscape camera viewport
     * (including all 4 diagonal corners!) using ray-to-padded-rectangle intersection,
     * so enemies & bosses never pop in visibly on 16:9 / 20:9 / tablet / desktop screens.
     */
    fun computeOffscreenSpawnPoint(
        playerX: Float,
        playerY: Float,
        angle: Float,
        extraMargin: Float = 100f
    ): Pair<Float, Float> {
        val padW = maxOf(GameConfig.ENEMY_SPAWN_RING_MIN, viewportHalfW + extraMargin)
        val padH = maxOf(460f, viewportHalfH + extraMargin)
        val cx = cos(angle)
        val syDir = sin(angle)
        val absCx = kotlin.math.abs(cx)
        val absSy = kotlin.math.abs(syDir)
        val tx = if (absCx > 0.001f) padW / absCx else Float.MAX_VALUE
        val ty = if (absSy > 0.001f) padH / absSy else Float.MAX_VALUE
        val distToPerimeter = minOf(tx, ty)
        val sx = (playerX + cx * distToPerimeter)
            .coerceIn(GameConfig.ARENA_PADDING + 36f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 36f)
        val sy = (playerY + syDir * distToPerimeter)
            .coerceIn(GameConfig.ARENA_PADDING + 36f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 36f)
        return sx to sy
    }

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
        lastSpawnedFormation = null
        spawnTimer = 0.25f
        formationTimer = 16f
        simFrameId = 0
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
        simFrameId++
        val scaling = DifficultyManager.computeScaling(activeDungeon, activeDifficulty)
        val timeScaling = computeSurvivalTimeScaling(elapsedSec)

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

        // 2. Final Dungeon Boss Spawn at Stage 5
        if (!finalBossSpawned && elapsedSec >= activeDungeon.bossSpawnSec && pools.activeBoss() == null) {
            finalBossSpawned = true
            spawnBoss(player, pools, elapsedSec, sound, onBanner)
        }

        // 3. Coordinated Tactical Squad Formations (distributed cleanly across stages!)
        formationTimer -= dt
        if (formationTimer <= 0f && elapsedSec >= 24f && pools.activeEnemyCount() < GameConfig.POOL_ENEMIES - 22) {
            val formation = pickFormationForStage(currentStage, activeDungeon.index)
            spawnTacticalFormation(formation, player, pools, elapsedSec, scaling, timeScaling)
            formationTimer = (22f - currentStage * 2.2f).coerceIn(11f, 22f)
        }

        // 4. Stage, Difficulty & Survival-Time scaled Regular & Elite spawning
        spawnTimer -= dt
        val effectiveDensity = (scaling.densityMult * timeScaling.spawnRateMult).coerceAtMost(3.2f)
        val maxDesired = ((20 + currentWave * 10 + timeScaling.packBonus * 4) * scaling.densityMult).toInt()
            .coerceAtMost(GameConfig.POOL_ENEMIES - 12)
        val spawnInterval = ((0.96f - currentWave * 0.06f) / effectiveDensity).coerceIn(0.18f, 0.98f)
        if (spawnTimer <= 0f) {
            spawnTimer = spawnInterval
            val activeCount = pools.activeEnemyCount()
            if (activeCount < maxDesired) {
                val stagePackBoost = if (currentStage >= 4) 2 else 0
                val batchSize = ((3 + currentWave / 2 + stagePackBoost + timeScaling.packBonus) * scaling.densityMult)
                    .toInt().coerceIn(3, 12)
                val eliteChance = (0.05f + currentStage * 0.025f + scaling.eliteChanceBonus + timeScaling.eliteChanceBonus)
                    .coerceIn(0.05f, 0.42f)
                val surroundBaseAngle = if (elapsedSec >= 75f) player.facingAngle else rng.nextFloat() * (2f * PI.toFloat())
                for (i in 0 until batchSize) {
                    if (pools.activeEnemyCount() >= maxDesired) break
                    val isElite = (currentStage >= 2 || currentWave >= 2) && (rng.nextFloat() < eliteChance) && (i == 0)
                    val angleHint = if (elapsedSec >= 75f) {
                        surroundBaseAngle + i * (2f * PI.toFloat() / batchSize) + (rng.nextFloat() * 0.35f - 0.175f)
                    } else {
                        null
                    }
                    spawnRegularOrElite(player, pools, elapsedSec, isElite, scaling, timeScaling, angleHint)
                }
            }
        }

        // 5. Update 10-State AI FSM, Unified EnemyProjectiles, and Unified EnemyAreaEffects/Warnings
        updateEnemies(dt, elapsedSec, player, stats, pools, scaling, timeScaling, onPlayerDamaged, onEnemyKilled)
        updateEnemyProjectiles(dt, player, stats, pools, onPlayerDamaged)
        updateDangerZones(dt, elapsedSec, player, stats, pools, scaling, timeScaling, onPlayerDamaged)
    }

    // -------------------------------------------------------------------------
    // 5 TACTICAL SQUAD FORMATIONS (Section VI)
    // -------------------------------------------------------------------------

    fun pickFormationForStage(stage: Int, dungeonIndex: Int): SquadFormationType {
        val pool = when {
            stage <= 1 -> listOf(SquadFormationType.ENCIRCLEMENT)
            stage == 2 -> when (dungeonIndex) {
                2 -> listOf(SquadFormationType.ENCIRCLEMENT, SquadFormationType.POISON_TRAP)
                else -> listOf(SquadFormationType.ENCIRCLEMENT, SquadFormationType.PURSUIT_SQUAD)
            }
            stage == 3 -> listOf(
                SquadFormationType.ENCIRCLEMENT,
                SquadFormationType.POISON_TRAP,
                SquadFormationType.MAGE_PHALANX,
                SquadFormationType.PURSUIT_SQUAD
            )
            else -> SquadFormationType.entries
        }
        return pool[rng.nextInt(pool.size)]
    }

    /**
     * Spawns a coordinated multi-role squad formation around the player (callable directly in tests!).
     */
    fun spawnTacticalFormation(
        formation: SquadFormationType,
        player: PlayerState,
        pools: ObjectPoolManager,
        elapsedSec: Float,
        scaling: DifficultyManager.EffectiveScaling = DifficultyManager.computeScaling(activeDungeon, activeDifficulty),
        timeScaling: SurvivalTimeScaling = computeSurvivalTimeScaling(elapsedSec)
    ): List<EnemyEntity> {
        lastSpawnedFormation = formation
        val spawned = mutableListOf<EnemyEntity>()
        val baseAngle = rng.nextFloat() * (2f * PI.toFloat())
        val baseDist = GameConfig.ENEMY_SPAWN_RING_MIN + 40f

        fun spawnWithRole(
            role: EnemyCombatRole,
            angle: Float,
            dist: Float,
            meleeVariant: MeleeVariant = MeleeVariant.STANDARD,
            rangedPattern: RangedPattern = RangedPattern.SINGLE_BOLT,
            poisonPattern: PoisonPattern = PoisonPattern.POISON_ORB_POOL,
            controllerPattern: ControllerPattern = ControllerPattern.FROST_ZONE,
            customName: String? = null
        ) {
            val tpl = findTemplateForRole(role)
            val entity = spawnEnemyFromTemplate(
                template = tpl.copy(
                    name = customName ?: tpl.name,
                    combatRole = role,
                    meleeVariant = meleeVariant,
                    rangedPattern = rangedPattern,
                    poisonPattern = poisonPattern,
                    controllerPattern = controllerPattern
                ),
                tier = EnemyTier.NORMAL,
                player = player,
                pools = pools,
                elapsedSec = elapsedSec,
                scaling = scaling,
                timeScaling = timeScaling,
                angleOverride = angle,
                distOverride = dist
            )
            if (entity != null) spawned.add(entity)
        }

        when (formation) {
            SquadFormationType.ENCIRCLEMENT -> {
                // Đội hình 1 – Bao vây: 4 Melee encircling + 2 Ranged on outer perimeter
                for (i in 0 until 4) {
                    spawnWithRole(EnemyCombatRole.MELEE, baseAngle + i * (PI.toFloat() * 0.5f), baseDist)
                }
                spawnWithRole(EnemyCombatRole.RANGED, baseAngle + 0.4f, baseDist + 90f, rangedPattern = RangedPattern.SINGLE_BOLT)
                spawnWithRole(EnemyCombatRole.RANGED, baseAngle + PI.toFloat() + 0.4f, baseDist + 90f, rangedPattern = RangedPattern.FAN_TRIPLE)
            }
            SquadFormationType.POISON_TRAP -> {
                // Đội hình 2 – Độc trận: 2 Poison Denial casters + 3 aggressive Melee pushing player into pools
                spawnWithRole(EnemyCombatRole.POISON_DENIAL, baseAngle, baseDist + 50f, poisonPattern = PoisonPattern.POISON_ORB_POOL)
                spawnWithRole(EnemyCombatRole.POISON_DENIAL, baseAngle + PI.toFloat(), baseDist + 50f, poisonPattern = PoisonPattern.POISON_CONE)
                for (i in 0 until 3) {
                    spawnWithRole(EnemyCombatRole.MELEE, baseAngle + 0.8f + i * 2.1f, baseDist - 20f, meleeVariant = MeleeVariant.BERSERKER)
                }
            }
            SquadFormationType.MAGE_PHALANX -> {
                // Đội hình 3 – Hộ vệ pháp sư: 2 Heavy Armored frontline + 2 Ranged backline + 1 Support buffer
                spawnWithRole(EnemyCombatRole.MELEE, baseAngle - 0.16f, baseDist - 35f, meleeVariant = MeleeVariant.HEAVY_ARMORED)
                spawnWithRole(EnemyCombatRole.MELEE, baseAngle + 0.16f, baseDist - 35f, meleeVariant = MeleeVariant.HEAVY_ARMORED)
                spawnWithRole(EnemyCombatRole.RANGED, baseAngle - 0.12f, baseDist + 75f, rangedPattern = RangedPattern.FAN_TRIPLE)
                spawnWithRole(EnemyCombatRole.RANGED, baseAngle + 0.12f, baseDist + 75f, rangedPattern = RangedPattern.SLOW_HOMING)
                spawnWithRole(EnemyCombatRole.SUPPORT, baseAngle, baseDist + 40f)
            }
            SquadFormationType.PURSUIT_SQUAD -> {
                // Đội hình 4 – Truy sát: 2 Chargers + 2 Berserker Melee + 1 Ranged harasser
                spawnWithRole(EnemyCombatRole.CHARGER, baseAngle - 0.25f, baseDist + 20f)
                spawnWithRole(EnemyCombatRole.CHARGER, baseAngle + 0.25f, baseDist + 20f)
                spawnWithRole(EnemyCombatRole.MELEE, baseAngle + 0.6f, baseDist - 10f, meleeVariant = MeleeVariant.BERSERKER)
                spawnWithRole(EnemyCombatRole.MELEE, baseAngle - 0.6f, baseDist - 10f, meleeVariant = MeleeVariant.BERSERKER)
                spawnWithRole(EnemyCombatRole.RANGED, baseAngle, baseDist + 95f, rangedPattern = RangedPattern.SINGLE_BOLT)
            }
            SquadFormationType.SUMMON_COVEN -> {
                // Đội hình 5 – Triệu hồi: 1 Summoner + 2 Heavy/Standard bodyguards + 1 Support
                spawnWithRole(EnemyCombatRole.SUMMONER, baseAngle, baseDist + 80f)
                spawnWithRole(EnemyCombatRole.MELEE, baseAngle - 0.22f, baseDist - 15f, meleeVariant = MeleeVariant.HEAVY_ARMORED)
                spawnWithRole(EnemyCombatRole.MELEE, baseAngle + 0.22f, baseDist - 15f, meleeVariant = MeleeVariant.STANDARD)
                spawnWithRole(EnemyCombatRole.SUPPORT, baseAngle + 0.08f, baseDist + 45f)
            }
        }
        return spawned
    }

    private fun findTemplateForRole(role: EnemyCombatRole): DungeonEnemyTemplate {
        val all = activeDungeon.normalEnemies + activeDungeon.eliteEnemies
        all.firstOrNull { it.combatRole == role }?.let { return it }
        // Safe fallback reusing verified dungeon sprites
        val fallbackKey = when (role) {
            EnemyCombatRole.RANGED, EnemyCombatRole.SUMMONER, EnemyCombatRole.CONTROLLER -> AssetLoader.KEY_ENEMY_5
            EnemyCombatRole.POISON_DENIAL -> AssetLoader.KEY_ENEMY_2
            EnemyCombatRole.CHARGER -> AssetLoader.KEY_ENEMY_3
            EnemyCombatRole.SUPPORT -> AssetLoader.KEY_ELITE_1
            EnemyCombatRole.EXPLODER -> AssetLoader.KEY_ENEMY_HOA_YEU
            EnemyCombatRole.MELEE -> AssetLoader.KEY_ENEMY_4
        }
        return activeDungeon.normalEnemies.first().copy(
            spriteKey = fallbackKey,
            combatRole = role
        )
    }

    // -------------------------------------------------------------------------
    // SPAWNING HELPERS
    // -------------------------------------------------------------------------

    private fun spawnRegularOrElite(
        player: PlayerState,
        pools: ObjectPoolManager,
        elapsedSec: Float,
        isElite: Boolean,
        scaling: DifficultyManager.EffectiveScaling,
        timeScaling: SurvivalTimeScaling = computeSurvivalTimeScaling(elapsedSec),
        angleOverride: Float? = null
    ) {
        if (isElite) {
            val elites = activeDungeon.eliteEnemies
            val spec = elites[rng.nextInt(elites.size)]
            spawnEnemyFromTemplate(spec, EnemyTier.ELITE, player, pools, elapsedSec, scaling, timeScaling, angleOverride)
        } else {
            val normals = activeDungeon.normalEnemies
            // Stage 1 focuses mostly on Melee + light Ranged; Stage 2+ unlocks full dungeon tactical roster
            val spec = if (currentStage <= 1 && elapsedSec < 35f) {
                val early = normals.filter { it.combatRole == EnemyCombatRole.MELEE || it.combatRole == EnemyCombatRole.RANGED }
                val list = if (early.isNotEmpty()) early else normals
                list[rng.nextInt(list.size)]
            } else {
                normals[rng.nextInt(normals.size)]
            }
            spawnEnemyFromTemplate(spec, EnemyTier.NORMAL, player, pools, elapsedSec, scaling, timeScaling, angleOverride)
        }
    }

    fun spawnEnemyFromTemplate(
        template: DungeonEnemyTemplate,
        tier: EnemyTier,
        player: PlayerState,
        pools: ObjectPoolManager,
        elapsedSec: Float,
        scaling: DifficultyManager.EffectiveScaling = DifficultyManager.computeScaling(activeDungeon, activeDifficulty),
        timeScaling: SurvivalTimeScaling = computeSurvivalTimeScaling(elapsedSec),
        angleOverride: Float? = null,
        distOverride: Float? = null,
        xOverride: Float? = null,
        yOverride: Float? = null,
        summonerOwnerId: Int = 0
    ): EnemyEntity? {
        val acquired = pools.acquireEnemy() ?: return null
        val (enemy, instanceId) = acquired

        val timeHpScale = timeScaling.hpMult * (1.03f.pow((currentWave - 1).coerceAtMost(12)))
        val timeDmgScale = timeScaling.dmgMult
        val speedScale = (scaling.speedMult * timeScaling.speedMult).coerceAtMost(2.05f)

        val sx: Float
        val sy: Float
        if (xOverride != null && yOverride != null) {
            sx = xOverride.coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 30f)
            sy = yOverride.coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 30f)
        } else if (distOverride != null) {
            val angle = angleOverride ?: (rng.nextFloat() * (2f * PI.toFloat()))
            val safeDist = maxOf(distOverride, viewportHalfH + 95f)
            sx = (player.position.x + cos(angle) * safeDist)
                .coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 30f)
            sy = (player.position.y + sin(angle) * safeDist)
                .coerceIn(GameConfig.ARENA_PADDING + 30f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 30f)
        } else {
            val angle = angleOverride ?: (rng.nextFloat() * (2f * PI.toFloat()))
            val extra = 85f + rng.nextFloat() * 140f
            val (px, py) = computeOffscreenSpawnPoint(player.position.x, player.position.y, angle, extraMargin = extra)
            sx = px
            sy = py
        }

        // Apply Melee sub-variant stat profiles cleanly
        var hpMult = if (tier == EnemyTier.ELITE) 4.8f else 1.0f
        var dmgMult = if (tier == EnemyTier.ELITE) 1.55f else 1.12f
        var spdMult = if (tier == EnemyTier.ELITE) 1.08f else 1.0f
        var radMult = if (tier == EnemyTier.ELITE) 1.50f else 1.0f

        if (tier == EnemyTier.NORMAL && template.combatRole == EnemyCombatRole.MELEE) {
            when (template.meleeVariant) {
                MeleeVariant.STANDARD -> Unit
                MeleeVariant.BERSERKER -> {
                    hpMult *= 0.85f
                    dmgMult *= 1.32f
                    spdMult *= 1.24f
                }
                MeleeVariant.HEAVY_ARMORED -> {
                    hpMult *= 1.65f
                    dmgMult *= 1.35f
                    spdMult *= 0.80f
                    radMult *= 1.14f
                }
            }
        }
        if (summonerOwnerId != 0) {
            // Summoned minions are smaller & lighter so player can clear them cleanly
            hpMult *= 0.62f
            dmgMult *= 0.82f
            radMult *= 0.86f
        }

        enemy.reset(
            newInstanceId = instanceId,
            tier = tier,
            archetype = template.archetype,
            name = template.name,
            x = sx,
            y = sy,
            radius = template.baseRadius * radMult,
            maxHp = template.baseHp * timeHpScale * scaling.hpMult * hpMult,
            damage = template.baseDamage * timeDmgScale * scaling.dmgMult * dmgMult,
            speed = template.baseSpeed * speedScale * spdMult,
            expValue = if (summonerOwnerId != 0) 4 else if (tier == EnemyTier.ELITE) 38 + currentWave * 6 else 9 + currentWave * 2,
            spriteKey = template.spriteKey,
            roleSkill = template.roleSkill,
            combatRole = template.combatRole,
            meleeVariant = template.meleeVariant,
            rangedPattern = template.rangedPattern,
            poisonPattern = template.poisonPattern,
            controllerPattern = template.controllerPattern,
            summonerOwnerId = summonerOwnerId
        )
        return enemy
    }

    /**
     * Spawns the active Dungeon's Final Boss (signature kept 100% compatible with existing tests!).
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
        val (sx, sy) = computeOffscreenSpawnPoint(player.position.x, player.position.y, angle, extraMargin = 110f)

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
            bossSkillType = spec.skillType,
            combatRole = EnemyCombatRole.MELEE
        )
        sound.play(SoundEffect.BOSS_SPAWN)
        pools.spawnShockwave(sx, sy, 230f, Color(0xFFFF2B4A), duration = 0.6f, strokeWidth = 8f)
        onBanner("BOSS CUỐI: ${spec.name.uppercase()} GIÁNG LÂM!")
        return boss
    }

    /**
     * Called by GameEngine when an enemy is killed by the player.
     * - Cancels active Summon Circles & Support Buff Auras belonging to the slain enemy.
     * - Note: EXPLODER killed BEFORE finishing ATTACK_PREPARE has its explosion CANCELLED (Section II.8)!
     */
    fun onEnemyDiedSpecial(enemy: EnemyEntity, pools: ObjectPoolManager) {
        enemy.aiState = EnemyAiState.DEAD
        pools.cancelOwnerZones(enemy.instanceId)
        if (enemy.combatRole == EnemyCombatRole.EXPLODER) {
            // Player killed Exploder before detonation -> explosion prevented!
            pools.spawnFloatingText(enemy.x, enemy.y - enemy.radius, "ĐÃ NGẮT NỔ!", Color(0xFF38BDF8), scale = 0.85f, duration = 0.55f)
            return
        }
        if (enemy.combatRole == EnemyCombatRole.POISON_DENIAL && enemy.poisonPattern == PoisonPattern.POISON_SCATTER) {
            pools.spawnDangerZone(
                x = enemy.x,
                y = enemy.y,
                radius = 68f,
                delay = 0.70f,
                damage = enemy.contactDamage * 0.55f,
                color = Color(0xFF22C55E),
                kind = EnemyZoneKind.POISON_POOL,
                activeDuration = 3.5f
            )
        }
    }

    // -------------------------------------------------------------------------
    // SAFE SINGLE-FRAME PLAYER DAMAGE & CAPPED SLOW HELPERS
    // -------------------------------------------------------------------------

    private fun tryDamagePlayer(
        player: PlayerState,
        stats: CharacterStats,
        rawDamage: Float,
        onPlayerDamaged: (Float) -> Unit,
        knockbackX: Float = 0f,
        knockbackY: Float = 0f
    ): Boolean {
        if (!player.isAlive || player.invulnTimer > 0f || player.lastDamageFrameId == simFrameId) {
            return false
        }
        player.lastDamageFrameId = simFrameId
        if (knockbackX != 0f || knockbackY != 0f) {
            player.position.x = (player.position.x + knockbackX)
                .coerceIn(GameConfig.ARENA_PADDING + GameConfig.PLAYER_BODY_RADIUS, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - GameConfig.PLAYER_BODY_RADIUS)
            player.position.y = (player.position.y + knockbackY)
                .coerceIn(GameConfig.ARENA_PADDING + GameConfig.PLAYER_BODY_RADIUS, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - GameConfig.PLAYER_BODY_RADIUS)
        }
        val actual = stats.applyDamage(rawDamage)
        onPlayerDamaged(actual)
        return true
    }

    private fun trySlowPlayer(player: PlayerState, durationSec: Float) {
        if (durationSec <= 0f || player.slowImmunityTimer > 0f) return
        val capped = durationSec.coerceAtMost(MAX_PLAYER_SLOW_SEC)
        player.slowTimer = maxOf(player.slowTimer, capped)
        player.slowImmunityTimer = capped + PLAYER_SLOW_IMMUNITY_SEC
    }

    // -------------------------------------------------------------------------
    // 10-STATE AI FINITE STATE MACHINE FOR ALL 8 ROLES & BOSSES
    // -------------------------------------------------------------------------

    private fun updateEnemies(
        dt: Float,
        elapsedSec: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        scaling: DifficultyManager.EffectiveScaling,
        timeScaling: SurvivalTimeScaling,
        onPlayerDamaged: (Float) -> Unit,
        onEnemyKilled: (EnemyEntity) -> Unit
    ) {
        val enemies = pools.enemies
        for (i in enemies.indices) {
            val e = enemies[i]
            if (!e.active) continue

            e.aliveTimeSec += dt
            if (e.hitFlashTimer > 0f) e.hitFlashTimer = (e.hitFlashTimer - dt).coerceAtLeast(0f)
            if (e.attackCooldown > 0f) e.attackCooldown = (e.attackCooldown - dt).coerceAtLeast(0f)
            if (e.baguaHitCooldown > 0f) e.baguaHitCooldown = (e.baguaHitCooldown - dt).coerceAtLeast(0f)
            if (e.vulnTimer > 0f) e.vulnTimer = (e.vulnTimer - dt).coerceAtLeast(0f)
            if (e.shieldTimer > 0f) e.shieldTimer = (e.shieldTimer - dt).coerceAtLeast(0f)
            if (e.hasteBuffTimer > 0f) e.hasteBuffTimer = (e.hasteBuffTimer - dt).coerceAtLeast(0f)
            if (e.stateLockTimer > 0f) e.stateLockTimer = (e.stateLockTimer - dt).coerceAtLeast(0f)
            if (e.skillCooldown > 0f) e.skillCooldown = (e.skillCooldown - dt * scaling.attackRateMult).coerceAtLeast(0f)

            // Poison DoT ticking (from player weapons)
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
            if (e.stunTimer > 0f) {
                e.stunTimer = (e.stunTimer - dt).coerceAtLeast(0f)
                if (e.stunTimer <= 0f && e.aiState == EnemyAiState.STUNNED) {
                    e.aiState = EnemyAiState.CHASE
                }
            }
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
                val hasteBoost = if (e.hasteBuffTimer > 0f) 1.24f else 1.0f
                val effectiveSpeed = e.moveSpeed * e.slowFactor * hasteBoost

                if (e.tier == EnemyTier.BOSS) {
                    updateBossAi(dt, elapsedSec, e, dx, dy, dist, effectiveSpeed, player, stats, pools, scaling, timeScaling, onPlayerDamaged)
                } else {
                    // Performance: far-away normal enemies throttle heavy FSM branching every other tick
                    val farThrottled = e.tier == EnemyTier.NORMAL && dist > 640f && ((e.poolId + simFrameId) and 1) == 1
                    if (farThrottled) {
                        e.vx = (dx / dist) * effectiveSpeed
                        e.vy = (dy / dist) * effectiveSpeed
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                    } else {
                        updateRoleStateMachine(dt, e, dx, dy, dist, effectiveSpeed, player, stats, pools, scaling, onPlayerDamaged)
                    }
                }
                if (!e.active) continue // e.g., Exploder self-detonated!
                e.animPhase += dt * (hypot(e.vx, e.vy).coerceAtLeast(20f) / 22f)
            }

            // Soft separation from neighbors (skipped for far throttled units for 60 FPS)
            val skipSep = dist > 640f && ((e.poolId + simFrameId) and 1) == 1
            if (!skipSep) {
                var sepX = 0f
                var sepY = 0f
                var checked = 0
                var j = (i + 1) % enemies.size
                while (checked < 7 && j != i) {
                    val other = enemies[j]
                    if (other.active) {
                        val sdx = e.x - other.x
                        val sdy = e.y - other.y
                        val minDist = (e.radius + other.radius) * 0.78f
                        val dSq = sdx * sdx + sdy * sdy
                        if (dSq > 0.01f && dSq < minDist * minDist) {
                            val d = kotlin.math.sqrt(dSq)
                            val push = (minDist - d) * 0.34f
                            sepX += (sdx / d) * push
                            sepY += (sdy / d) * push
                        }
                    }
                    j = (j + 1) % enemies.size
                    checked++
                }
                e.x += sepX
                e.y += sepY
            }
            e.x = e.x.coerceIn(GameConfig.ARENA_PADDING + e.radius, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - e.radius)
            e.y = e.y.coerceIn(GameConfig.ARENA_PADDING + e.radius, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - e.radius)

            // Reposition far-away normal monsters cleanly outside the Landscape camera perimeter
            val maxDespawnDist = maxOf(1480f, viewportHalfW * 1.95f)
            if (e.tier == EnemyTier.NORMAL && dist > maxDespawnDist) {
                val respawnAngle = rng.nextFloat() * (2f * PI.toFloat())
                val (rx, ry) = computeOffscreenSpawnPoint(player.position.x, player.position.y, respawnAngle, extraMargin = 110f)
                e.x = rx
                e.y = ry
                e.aiState = EnemyAiState.CHASE
            }

            // Fallback body contact damage (for Bosses or direct overlap outside specialized attack states)
            val hitDist = e.radius + GameConfig.PLAYER_BODY_RADIUS
            if (dist < hitDist && e.attackCooldown <= 0f && e.combatRole != EnemyCombatRole.EXPLODER) {
                e.attackCooldown = (0.58f / scaling.attackRateMult).coerceAtLeast(0.34f)
                tryDamagePlayer(player, stats, e.contactDamage, onPlayerDamaged)
            }
        }
    }

    private fun updateRoleStateMachine(
        dt: Float,
        e: EnemyEntity,
        dx: Float,
        dy: Float,
        dist: Float,
        speed: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        scaling: DifficultyManager.EffectiveScaling,
        onPlayerDamaged: (Float) -> Unit
    ) {
        val nx = dx / dist
        val ny = dy / dist
        e.facingAngle = atan2(dy, dx)

        when (e.combatRole) {
            // 1. MELEE (Standard / Berserker / Heavy Armored) — flank surround + wind-up strike + recover
            EnemyCombatRole.MELEE -> {
                val strikeRange = e.radius + GameConfig.PLAYER_BODY_RADIUS + 18f
                when (e.aiState) {
                    EnemyAiState.ATTACK_PREPARE -> {
                        e.vx = nx * speed * 0.22f
                        e.vy = ny * speed * 0.22f
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) {
                            e.aiState = EnemyAiState.ATTACK
                            e.aiStateTimer = 0.14f
                            if (dist <= strikeRange + 14f) {
                                val mult = if (e.meleeVariant == MeleeVariant.HEAVY_ARMORED) 1.25f else 1.0f
                                tryDamagePlayer(player, stats, e.contactDamage * mult, onPlayerDamaged)
                            }
                            pools.spawnShockwave(e.x + nx * e.radius, e.y + ny * e.radius, e.radius * 1.4f, activeDungeon.ambientAccentColor, 0.18f, 3f)
                        }
                    }
                    EnemyAiState.ATTACK -> {
                        e.vx = nx * speed * 0.45f
                        e.vy = ny * speed * 0.45f
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) {
                            e.aiState = EnemyAiState.RECOVER
                            e.aiStateTimer = 0.34f
                            e.attackCooldown = (0.68f / scaling.attackRateMult).coerceAtLeast(0.38f)
                        }
                    }
                    EnemyAiState.RECOVER -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) e.aiState = EnemyAiState.CHASE
                    }
                    else -> {
                        // Subtle angular flank offset per poolId so melee packs wrap around player
                        val flankAngle = ((e.poolId % 5) - 2) * 0.16f
                        val fx = nx * cos(flankAngle) - ny * sin(flankAngle)
                        val fy = nx * sin(flankAngle) + ny * cos(flankAngle)
                        e.vx = fx * speed
                        e.vy = fy * speed
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        if (dist <= strikeRange && e.attackCooldown <= 0f) {
                            e.aiState = EnemyAiState.ATTACK_PREPARE
                            e.aiStateTimer = when (e.meleeVariant) {
                                MeleeVariant.BERSERKER -> 0.18f
                                MeleeVariant.HEAVY_ARMORED -> 0.38f
                                MeleeVariant.STANDARD -> 0.25f
                            }
                        }
                    }
                }
            }

            // 2. RANGED — maintains distance, retreats when close, casts telegraph, fires dodgeable projectiles
            EnemyCombatRole.RANGED -> {
                when (e.aiState) {
                    EnemyAiState.CAST_SKILL -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) {
                            fireRangedPattern(e, dx, dy, dist, pools, scaling)
                            e.skillCooldown = 2.8f
                            e.aiState = EnemyAiState.RECOVER
                            e.aiStateTimer = 0.42f
                        }
                    }
                    EnemyAiState.RECOVER -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                    }
                    EnemyAiState.RETREAT -> {
                        e.vx = -nx * speed * 0.92f
                        e.vy = -ny * speed * 0.92f
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        if (dist >= e.idealRangeMin + 35f && e.stateLockTimer <= 0f) {
                            e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                            e.stateLockTimer = 0.45f
                        }
                    }
                    else -> {
                        if (dist < e.idealRangeMin && e.stateLockTimer <= 0f) {
                            e.aiState = EnemyAiState.RETREAT
                            e.stateLockTimer = 0.55f
                        } else if (dist > e.idealRangeMax) {
                            e.aiState = EnemyAiState.CHASE
                            e.vx = nx * speed
                            e.vy = ny * speed
                            e.x += e.vx * dt
                            e.y += e.vy * dt
                        } else {
                            e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                            // Gentle tangential strafe
                            val sign = if ((e.poolId and 1) == 0) 1f else -1f
                            e.vx = -ny * sign * speed * 0.48f
                            e.vy = nx * sign * speed * 0.48f
                            e.x += e.vx * dt
                            e.y += e.vy * dt
                            if (e.skillCooldown <= 0f && dist <= MAX_RANGED_ENGAGE_DIST) {
                                e.aiState = EnemyAiState.CAST_SKILL
                                e.aiStateTimer = 0.46f
                            }
                        }
                    }
                }
            }

            // 3. POISON / AREA DENIAL — spawns capped, telegraphed poison pools / cones / lines / trails
            EnemyCombatRole.POISON_DENIAL -> {
                if (e.poisonPattern == PoisonPattern.POISON_TRAIL && dist < MAX_RANGED_ENGAGE_DIST) {
                    e.poisonTrailAccum += dt
                    if (e.poisonTrailAccum >= 2.2f) {
                        e.poisonTrailAccum = 0f
                        pools.spawnDangerZone(
                            x = e.x, y = e.y, radius = 58f, delay = 0.55f,
                            damage = e.contactDamage * 0.48f, color = Color(0xFF22C55E),
                            kind = EnemyZoneKind.POISON_POOL, activeDuration = 3.6f
                        )
                    }
                }
                when (e.aiState) {
                    EnemyAiState.CAST_SKILL -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) {
                            castPoisonPattern(e, dx, dy, dist, player, pools, scaling)
                            e.skillCooldown = 3.8f
                            e.aiState = EnemyAiState.RECOVER
                            e.aiStateTimer = 0.45f
                        }
                    }
                    EnemyAiState.RECOVER -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                    }
                    EnemyAiState.RETREAT -> {
                        e.vx = -nx * speed * 0.85f
                        e.vy = -ny * speed * 0.85f
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        if (dist >= e.idealRangeMin + 30f && e.stateLockTimer <= 0f) {
                            e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                            e.stateLockTimer = 0.45f
                        }
                    }
                    else -> {
                        if (dist < e.idealRangeMin && e.stateLockTimer <= 0f) {
                            e.aiState = EnemyAiState.RETREAT
                            e.stateLockTimer = 0.50f
                        } else if (dist > e.idealRangeMax) {
                            e.aiState = EnemyAiState.CHASE
                            e.vx = nx * speed
                            e.vy = ny * speed
                            e.x += e.vx * dt
                            e.y += e.vy * dt
                        } else {
                            e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                            e.vx = -ny * speed * 0.42f
                            e.vy = nx * speed * 0.42f
                            e.x += e.vx * dt
                            e.y += e.vy * dt
                            if (e.skillCooldown <= 0f && dist <= MAX_RANGED_ENGAGE_DIST) {
                                e.aiState = EnemyAiState.CAST_SKILL
                                e.aiStateTimer = 0.50f
                            }
                        }
                    }
                }
            }

            // 4. CHARGER — wind-up locks straight direction -> bursts straight -> STUNNED if dash misses!
            EnemyCombatRole.CHARGER -> {
                when (e.aiState) {
                    EnemyAiState.ATTACK_PREPARE -> {
                        // Wind-up: hold still, direction ALREADY locked on entry!
                        e.vx = 0f
                        e.vy = 0f
                        e.facingAngle = atan2(e.chargeDirY, e.chargeDirX)
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) {
                            e.aiState = EnemyAiState.ATTACK
                            e.aiStateTimer = 0.48f
                            e.chargeHitPlayer = false
                        }
                    }
                    EnemyAiState.ATTACK -> {
                        // Straight locked-direction sprint — NEVER steers mid-charge!
                        val dashSpeed = (speed * 3.35f).coerceIn(290f, 440f)
                        e.vx = e.chargeDirX * dashSpeed
                        e.vy = e.chargeDirY * dashSpeed
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        e.facingAngle = atan2(e.chargeDirY, e.chargeDirX)

                        if (!e.chargeHitPlayer && dist <= e.radius + GameConfig.PLAYER_BODY_RADIUS + 6f) {
                            e.chargeHitPlayer = true
                            tryDamagePlayer(
                                player, stats, e.contactDamage * 1.45f, onPlayerDamaged,
                                knockbackX = e.chargeDirX * 26f, knockbackY = e.chargeDirY * 26f
                            )
                            pools.spawnShockwave(e.x, e.y, 76f, Color(0xFFFF5E1A), 0.25f, 4.5f)
                        }
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) {
                            e.skillCooldown = 3.6f
                            if (!e.chargeHitPlayer) {
                                // Missed dash -> staggered/stunned briefly!
                                e.aiState = EnemyAiState.STUNNED
                                e.stunTimer = 0.85f
                                e.vx = 0f
                                e.vy = 0f
                            } else {
                                e.aiState = EnemyAiState.RECOVER
                                e.aiStateTimer = 0.45f
                            }
                        }
                    }
                    EnemyAiState.RECOVER -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) e.aiState = EnemyAiState.CHASE
                    }
                    else -> {
                        e.vx = nx * speed * 0.82f
                        e.vy = ny * speed * 0.82f
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        if (e.skillCooldown <= 0f && dist in 105f..360f) {
                            // Lock target direction right at wind-up start!
                            e.chargeDirX = nx
                            e.chargeDirY = ny
                            e.aiState = EnemyAiState.ATTACK_PREPARE
                            e.aiStateTimer = 0.65f
                        }
                    }
                }
            }

            // 5. SUMMONER — keeps distance, channels summoning circle with strict per-summoner & global caps
            EnemyCombatRole.SUMMONER -> {
                when (e.aiState) {
                    EnemyAiState.CAST_SKILL -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) {
                            e.skillCooldown = 6.4f
                            e.aiState = EnemyAiState.RECOVER
                            e.aiStateTimer = 0.55f
                        }
                    }
                    EnemyAiState.RECOVER -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                    }
                    EnemyAiState.RETREAT -> {
                        e.vx = -nx * speed * 0.90f
                        e.vy = -ny * speed * 0.90f
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        if (dist >= e.idealRangeMin + 35f && e.stateLockTimer <= 0f) {
                            e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                            e.stateLockTimer = 0.50f
                        }
                    }
                    else -> {
                        if (dist < e.idealRangeMin && e.stateLockTimer <= 0f) {
                            e.aiState = EnemyAiState.RETREAT
                            e.stateLockTimer = 0.55f
                        } else if (dist > e.idealRangeMax) {
                            e.aiState = EnemyAiState.CHASE
                            e.vx = nx * speed
                            e.vy = ny * speed
                            e.x += e.vx * dt
                            e.y += e.vy * dt
                        } else {
                            e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                            e.vx = 0f
                            e.vy = 0f
                            val ownedSummons = pools.activeSummonsCount(e.instanceId)
                            val totalSummons = pools.activeSummonsCount(null)
                            if (e.skillCooldown <= 0f && dist <= MAX_RANGED_ENGAGE_DIST &&
                                ownedSummons < MAX_SUMMONS_PER_SUMMONER && totalSummons < MAX_TOTAL_SUMMONS
                            ) {
                                val ang = rng.nextFloat() * 2f * PI.toFloat()
                                val sx = (e.x + cos(ang) * 72f).coerceIn(GameConfig.ARENA_PADDING + 40f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 40f)
                                val sy = (e.y + sin(ang) * 72f).coerceIn(GameConfig.ARENA_PADDING + 40f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 40f)
                                pools.spawnDangerZone(
                                    x = sx, y = sy, radius = 44f, delay = 0.95f, damage = 0f,
                                    color = Color(0xFFC084FC), kind = EnemyZoneKind.SUMMON_CIRCLE,
                                    activeDuration = 0f, ownerInstanceId = e.instanceId
                                )
                                e.aiState = EnemyAiState.CAST_SKILL
                                e.aiStateTimer = 0.95f
                            }
                        }
                    }
                }
            }

            // 6. SUPPORT / BUFFER — stays near allies, casts Speed Aura / Mini-Heal (non-Boss!) / Single Ally Shield
            EnemyCombatRole.SUPPORT -> {
                when (e.aiState) {
                    EnemyAiState.CAST_SKILL -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) {
                            castSupportSkill(e, pools)
                            e.skillCooldown = 4.8f
                            e.aiState = EnemyAiState.RECOVER
                            e.aiStateTimer = 0.45f
                        }
                    }
                    EnemyAiState.RECOVER -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                    }
                    EnemyAiState.RETREAT -> {
                        e.vx = -nx * speed * 0.95f
                        e.vy = -ny * speed * 0.95f
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        if (dist >= e.idealRangeMin + 35f && e.stateLockTimer <= 0f) {
                            e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                            e.stateLockTimer = 0.50f
                        }
                    }
                    else -> {
                        if (dist < e.idealRangeMin && e.stateLockTimer <= 0f) {
                            e.aiState = EnemyAiState.RETREAT
                            e.stateLockTimer = 0.55f
                        } else {
                            // Drift toward nearest non-Boss ally to support them
                            val ally = findNearestNonBossAlly(e, pools, 380f)
                            if (ally != null) {
                                val adx = ally.x - e.x
                                val ady = ally.y - e.y
                                val ad = hypot(adx, ady).coerceAtLeast(1f)
                                if (ad > 85f) {
                                    e.vx = (adx / ad) * speed * 0.85f
                                    e.vy = (ady / ad) * speed * 0.85f
                                } else {
                                    e.vx = 0f
                                    e.vy = 0f
                                }
                                e.x += e.vx * dt
                                e.y += e.vy * dt
                                e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                            } else if (dist > e.idealRangeMax) {
                                e.vx = nx * speed * 0.85f
                                e.vy = ny * speed * 0.85f
                                e.x += e.vx * dt
                                e.y += e.vy * dt
                            }
                            if (e.skillCooldown <= 0f && dist <= MAX_RANGED_ENGAGE_DIST) {
                                e.aiState = EnemyAiState.CAST_SKILL
                                e.aiStateTimer = 0.55f
                            }
                        }
                    }
                }
            }

            // 7. CONTROLLER — mid-range crowd control (Snare chain, Frost slow zone, Danger circle; never chain-locks!)
            EnemyCombatRole.CONTROLLER -> {
                when (e.aiState) {
                    EnemyAiState.CAST_SKILL -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) {
                            castControllerSkill(e, dx, dy, dist, player, pools, scaling)
                            e.skillCooldown = 4.4f
                            e.aiState = EnemyAiState.RECOVER
                            e.aiStateTimer = 0.45f
                        }
                    }
                    EnemyAiState.RECOVER -> {
                        e.vx = 0f
                        e.vy = 0f
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                    }
                    EnemyAiState.RETREAT -> {
                        e.vx = -nx * speed * 0.88f
                        e.vy = -ny * speed * 0.88f
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        if (dist >= e.idealRangeMin + 30f && e.stateLockTimer <= 0f) {
                            e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                            e.stateLockTimer = 0.50f
                        }
                    }
                    else -> {
                        if (dist < e.idealRangeMin && e.stateLockTimer <= 0f) {
                            e.aiState = EnemyAiState.RETREAT
                            e.stateLockTimer = 0.50f
                        } else if (dist > e.idealRangeMax) {
                            e.aiState = EnemyAiState.CHASE
                            e.vx = nx * speed
                            e.vy = ny * speed
                            e.x += e.vx * dt
                            e.y += e.vy * dt
                        } else {
                            e.aiState = EnemyAiState.MAINTAIN_DISTANCE
                            e.vx = -ny * speed * 0.40f
                            e.vy = nx * speed * 0.40f
                            e.x += e.vx * dt
                            e.y += e.vy * dt
                            if (e.skillCooldown <= 0f && dist <= MAX_RANGED_ENGAGE_DIST) {
                                e.aiState = EnemyAiState.CAST_SKILL
                                e.aiStateTimer = 0.55f
                            }
                        }
                    }
                }
            }

            // 8. EXPLODER — rushes close -> charges 1.05s with warning blast circle -> detonates & dies!
            //    Never explodes right after spawn (aliveTimeSec >= 1.25s); killing it early cancels blast!
            EnemyCombatRole.EXPLODER -> {
                when (e.aiState) {
                    EnemyAiState.ATTACK_PREPARE -> {
                        // Slow creeping while charging up
                        e.vx = nx * speed * 0.25f
                        e.vy = ny * speed * 0.25f
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        e.aiStateTimer -= dt
                        if (e.aiStateTimer <= 0f) {
                            // Detonate and self-destruct!
                            pools.spawnShockwave(e.x, e.y, e.exploderBlastRadius, Color(0xFFFF5E1A), 0.36f, 7f)
                            for (k in 0 until 10) {
                                val a = k * (2f * PI.toFloat() / 10f)
                                pools.spawnParticle(e.x, e.y, cos(a) * 180f, sin(a) * 180f, 5f, Color(0xFFFF6B2B), 0.35f)
                            }
                            if (dist <= e.exploderBlastRadius + GameConfig.PLAYER_BODY_RADIUS * 0.5f) {
                                tryDamagePlayer(
                                    player, stats, e.contactDamage * 1.65f, onPlayerDamaged,
                                    knockbackX = nx * 24f, knockbackY = ny * 24f
                                )
                            }
                            e.aiState = EnemyAiState.DEAD
                            e.active = false
                        }
                    }
                    else -> {
                        e.vx = nx * speed * 1.12f
                        e.vy = ny * speed * 1.12f
                        e.x += e.vx * dt
                        e.y += e.vy * dt
                        if (e.aliveTimeSec >= 1.25f && dist <= e.exploderBlastRadius * 0.72f) {
                            e.aiState = EnemyAiState.ATTACK_PREPARE
                            e.aiStateTimer = 1.05f
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // SPECIALIZED ROLE SKILL EXECUTION
    // -------------------------------------------------------------------------

    private fun fireRangedPattern(
        e: EnemyEntity,
        dx: Float,
        dy: Float,
        dist: Float,
        pools: ObjectPoolManager,
        scaling: DifficultyManager.EffectiveScaling
    ) {
        val baseA = atan2(dy, dx)
        val spd = (240f * scaling.speedMult).coerceAtMost(310f)
        when (e.rangedPattern) {
            RangedPattern.SINGLE_BOLT -> {
                pools.spawnEnemyProjectile(
                    e.x, e.y, cos(baseA) * spd, sin(baseA) * spd,
                    radius = 8.5f, damage = e.contactDamage * 0.90f,
                    color = activeDungeon.ambientAccentColor, life = 2.4f,
                    kind = EnemyProjectileKind.BOLT
                )
            }
            RangedPattern.FAN_TRIPLE -> {
                for (k in -1..1) {
                    val a = baseA + k * 0.24f
                    pools.spawnEnemyProjectile(
                        e.x, e.y, cos(a) * spd, sin(a) * spd,
                        radius = 8.5f, damage = e.contactDamage * 0.80f,
                        color = activeDungeon.ambientAccentColor, life = 2.2f,
                        kind = EnemyProjectileKind.BOLT
                    )
                }
            }
            RangedPattern.SLOW_HOMING -> {
                // Slow, gently curving orb — completely dodgeable!
                val slowSpd = 165f
                pools.spawnEnemyProjectile(
                    e.x, e.y, cos(baseA) * slowSpd, sin(baseA) * slowSpd,
                    radius = 11f, damage = e.contactDamage * 0.95f,
                    color = Color(0xFF38BDF8), life = 3.2f,
                    kind = EnemyProjectileKind.HOMING_ORB,
                    homingStrength = 1.25f,
                    appliesSlowSec = 1.15f
                )
            }
            RangedPattern.HEAVY_AOE_ORB -> {
                val orbSpd = 185f
                pools.spawnEnemyProjectile(
                    e.x, e.y, cos(baseA) * orbSpd, sin(baseA) * orbSpd,
                    radius = 14f, damage = e.contactDamage * 1.15f,
                    color = Color(0xFFFF6B2B), life = (dist / orbSpd).coerceIn(0.8f, 2.0f),
                    kind = EnemyProjectileKind.HEAVY_AOE_ORB,
                    aoeBlastRadius = 78f
                )
            }
        }
    }

    private fun castPoisonPattern(
        e: EnemyEntity,
        dx: Float,
        dy: Float,
        dist: Float,
        player: PlayerState,
        pools: ObjectPoolManager,
        scaling: DifficultyManager.EffectiveScaling
    ) {
        val baseA = atan2(dy, dx)
        when (e.poisonPattern) {
            PoisonPattern.POISON_CONE -> {
                val spd = 215f * scaling.speedMult
                for (k in -1..1) {
                    val a = baseA + k * 0.28f
                    pools.spawnEnemyProjectile(
                        e.x, e.y, cos(a) * spd, sin(a) * spd,
                        radius = 9f, damage = e.contactDamage * 0.72f,
                        color = Color(0xFF22C55E), life = 1.45f,
                        kind = EnemyProjectileKind.POISON_SAC,
                        spawnsPoisonPool = (k == 0)
                    )
                }
            }
            PoisonPattern.POISON_ORB_POOL -> {
                val spd = 205f
                pools.spawnEnemyProjectile(
                    e.x, e.y, cos(baseA) * spd, sin(baseA) * spd,
                    radius = 11f, damage = e.contactDamage * 0.70f,
                    color = Color(0xFF4ADE80), life = (dist / spd).coerceIn(0.75f, 1.8f),
                    kind = EnemyProjectileKind.POISON_SAC,
                    spawnsPoisonPool = true
                )
            }
            PoisonPattern.POISON_LINE -> {
                for (step in 1..2) {
                    val d = step * 95f
                    pools.spawnDangerZone(
                        x = e.x + cos(baseA) * d, y = e.y + sin(baseA) * d,
                        radius = 60f, delay = 0.65f, damage = e.contactDamage * 0.55f,
                        color = Color(0xFF22C55E), kind = EnemyZoneKind.POISON_POOL, activeDuration = 4.0f
                    )
                }
            }
            PoisonPattern.POISON_TRAIL, PoisonPattern.POISON_SCATTER -> {
                for (k in 0 until 2) {
                    val ox = if (k == 0) 0f else (rng.nextFloat() * 170f - 85f)
                    val oy = if (k == 0) 0f else (rng.nextFloat() * 170f - 85f)
                    pools.spawnDangerZone(
                        x = player.position.x + ox, y = player.position.y + oy,
                        radius = 66f, delay = 0.72f, damage = e.contactDamage * 0.55f,
                        color = Color(0xFF22C55E), kind = EnemyZoneKind.POISON_POOL, activeDuration = 4.2f
                    )
                }
            }
        }
    }

    private fun castSupportSkill(e: EnemyEntity, pools: ObjectPoolManager) {
        val choice = (e.bossSkillCursor++) % 3
        when (choice) {
            0 -> {
                // Speed Buff Aura (visual ground zone; ends if Support dies; non-stacking cap)
                pools.spawnDangerZone(
                    x = e.x, y = e.y, radius = 155f, delay = 0.25f, damage = 0f,
                    color = Color(0xFFFFD700), kind = EnemyZoneKind.BUFF_AURA,
                    activeDuration = 3.5f, ownerInstanceId = e.instanceId
                )
                pools.spawnShockwave(e.x, e.y, 155f, Color(0xFFFFD700), 0.35f, 4f)
            }
            1 -> {
                // Mini-Heal up to 3 nearby NON-BOSS allies (never heals Bosses!)
                var healed = 0
                for (ally in pools.enemies) {
                    if (!ally.active || ally.tier == EnemyTier.BOSS || ally.instanceId == e.instanceId) continue
                    if (ally.hp < ally.maxHp * 0.95f && hypot(ally.x - e.x, ally.y - e.y) <= 210f) {
                        val amt = ally.maxHp * 0.10f
                        ally.hp = (ally.hp + amt).coerceAtMost(ally.maxHp)
                        pools.spawnFloatingText(ally.x, ally.y - ally.radius - 6f, "+${amt.toInt()}", Color(0xFF4ADE80), 0.78f, duration = 0.45f)
                        healed++
                        if (healed >= 3) break
                    }
                }
                pools.spawnShockwave(e.x, e.y, 165f, Color(0xFF4ADE80), 0.32f, 3.8f)
            }
            else -> {
                // Protective shield for ONE nearby non-Boss ally (non-stacking cap)
                val target = findNearestNonBossAlly(e, pools, 230f)
                if (target != null) {
                    target.shieldTimer = maxOf(target.shieldTimer, 3.0f).coerceAtMost(3.2f)
                    pools.spawnShockwave(target.x, target.y, target.radius * 2.2f, Color(0xFF38BDF8), 0.30f, 4f)
                }
            }
        }
    }

    private fun castControllerSkill(
        e: EnemyEntity,
        dx: Float,
        dy: Float,
        dist: Float,
        player: PlayerState,
        pools: ObjectPoolManager,
        scaling: DifficultyManager.EffectiveScaling
    ) {
        val baseA = atan2(dy, dx)
        when (e.controllerPattern) {
            ControllerPattern.SNARE_CHAIN -> {
                val spd = (245f * scaling.speedMult).coerceAtMost(300f)
                pools.spawnEnemyProjectile(
                    e.x, e.y, cos(baseA) * spd, sin(baseA) * spd,
                    radius = 10f, damage = e.contactDamage * 0.85f,
                    color = Color(0xFF38BDF8), life = 2.1f,
                    kind = EnemyProjectileKind.FROST_CHAIN,
                    appliesSlowSec = 1.45f
                )
            }
            ControllerPattern.FROST_ZONE -> {
                pools.spawnDangerZone(
                    x = player.position.x, y = player.position.y,
                    radius = 78f, delay = 0.78f, damage = e.contactDamage * 0.45f,
                    color = Color(0xFF38BDF8), kind = EnemyZoneKind.FROST_ZONE,
                    activeDuration = 3.8f, appliesSlowSec = 1.35f
                )
            }
            ControllerPattern.DANGER_CIRCLE -> {
                pools.spawnDangerZone(
                    x = player.position.x, y = player.position.y,
                    radius = 82f, delay = 0.95f, damage = e.contactDamage * 1.15f,
                    color = Color(0xFFC084FC), kind = EnemyZoneKind.BLAST_WARNING,
                    appliesSlowSec = 1.10f
                )
            }
        }
    }

    private fun findNearestNonBossAlly(self: EnemyEntity, pools: ObjectPoolManager, maxRange: Float): EnemyEntity? {
        var best: EnemyEntity? = null
        var bestDist = maxRange
        for (other in pools.enemies) {
            if (!other.active || other.instanceId == self.instanceId || other.tier == EnemyTier.BOSS) continue
            if (other.combatRole == EnemyCombatRole.SUPPORT) continue
            val d = hypot(other.x - self.x, other.y - self.y)
            if (d < bestDist) {
                bestDist = d
                best = other
            }
        }
        return best
    }

    // -------------------------------------------------------------------------
    // MULTI-PHASE 4-SKILL BOSS AI (Section VII)
    // -------------------------------------------------------------------------

    private fun updateBossAi(
        dt: Float,
        elapsedSec: Float,
        boss: EnemyEntity,
        dx: Float,
        dy: Float,
        dist: Float,
        effectiveSpeed: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        scaling: DifficultyManager.EffectiveScaling,
        timeScaling: SurvivalTimeScaling,
        onPlayerDamaged: (Float) -> Unit
    ) {
        val hpFrac = (boss.hp / boss.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val desiredPhase = when {
            hpFrac <= 0.33f -> 3
            hpFrac <= 0.65f -> 2
            else -> 1
        }
        if (desiredPhase > boss.bossPhase) {
            boss.bossPhase = desiredPhase
            pools.spawnShockwave(boss.x, boss.y, 260f, Color(0xFFFF2B4A), duration = 0.55f, strokeWidth = 9f)
            boss.bossActionTimer = minOf(boss.bossActionTimer, 0.8f)
        }

        // Boss locked-direction charge handling
        if (boss.aiState == EnemyAiState.ATTACK_PREPARE) {
            boss.vx = 0f
            boss.vy = 0f
            boss.aiStateTimer -= dt
            if (boss.aiStateTimer <= 0f) {
                boss.aiState = EnemyAiState.ATTACK
                boss.aiStateTimer = 0.52f
                boss.chargeHitPlayer = false
            }
            return
        }
        if (boss.aiState == EnemyAiState.ATTACK) {
            val dashSpd = (effectiveSpeed * 3.1f).coerceIn(300f, 430f)
            boss.vx = boss.chargeDirX * dashSpd
            boss.vy = boss.chargeDirY * dashSpd
            boss.x += boss.vx * dt
            boss.y += boss.vy * dt
            boss.facingAngle = atan2(boss.chargeDirY, boss.chargeDirX)
            if (!boss.chargeHitPlayer && dist <= boss.radius + GameConfig.PLAYER_BODY_RADIUS + 8f) {
                boss.chargeHitPlayer = true
                tryDamagePlayer(
                    player, stats, boss.contactDamage * 1.35f, onPlayerDamaged,
                    knockbackX = boss.chargeDirX * 32f, knockbackY = boss.chargeDirY * 32f
                )
            }
            boss.aiStateTimer -= dt
            if (boss.aiStateTimer <= 0f) {
                boss.aiState = EnemyAiState.CHASE
            }
            return
        }

        // Normal Boss pursuit movement
        val nx = dx / dist
        val ny = dy / dist
        boss.vx = nx * effectiveSpeed
        boss.vy = ny * effectiveSpeed
        boss.x += boss.vx * dt
        boss.y += boss.vy * dt
        boss.facingAngle = atan2(dy, dx)

        boss.bossActionTimer -= dt * (1f + (boss.bossPhase - 1) * 0.22f)
        if (boss.bossActionTimer > 0f) return
        boss.bossActionTimer = (scaling.bossSkillCooldownSec * (if (boss.bossPhase >= 3) 0.84f else 1.0f)).coerceAtLeast(1.85f)

        val baseA = atan2(dy, dx)
        val skillSlot = (boss.bossSkillCursor++) % 4

        when (boss.bossSkillType ?: BossSkillType.SUMMON_MINIONS) {
            BossSkillType.SUMMON_MINIONS -> { // Cương Thi Vương (4 skills)
                when (skillSlot) {
                    0 -> { // 1. Melee Ground Slam + short charge
                        boss.chargeDirX = nx; boss.chargeDirY = ny
                        boss.aiState = EnemyAiState.ATTACK_PREPARE; boss.aiStateTimer = 0.55f
                        pools.spawnDangerZone(boss.x, boss.y, 125f, 0.90f, boss.contactDamage * 1.15f, Color(0xFFD97706))
                    }
                    1 -> { // 2. Ranged Bone-Shard Fan
                        val count = 3 + boss.bossPhase
                        val half = (count - 1) * 0.5f
                        for (k in 0 until count) {
                            val a = baseA + (k - half) * 0.24f
                            pools.spawnEnemyProjectile(boss.x, boss.y, cos(a) * 265f, sin(a) * 265f, 10f, boss.contactDamage * 0.85f, Color(0xFFD97706), kind = EnemyProjectileKind.BOLT)
                        }
                    }
                    2 -> { // 3. AoE Corpse Miasma Pools
                        for (z in 0 until 2) {
                            val ox = if (z == 0) 0f else (rng.nextFloat() * 180f - 90f)
                            val oy = if (z == 0) 0f else (rng.nextFloat() * 180f - 90f)
                            pools.spawnDangerZone(player.position.x + ox, player.position.y + oy, 84f, 0.95f, boss.contactDamage * 0.65f, Color(0xFF4ADE80), EnemyZoneKind.POISON_POOL, activeDuration = 4.0f)
                        }
                    }
                    else -> { // 4. Signature: Summon Undead Minions via Ritual Circles (capped!)
                        val count = minOf(1 + boss.bossPhase, (MAX_TOTAL_SUMMONS - pools.activeSummonsCount(null)).coerceAtLeast(0))
                        repeat(count) { idx ->
                            val a = baseA + idx * 2.1f
                            pools.spawnDangerZone(boss.x + cos(a) * 105f, boss.y + sin(a) * 105f, 46f, 0.90f, 0f, Color(0xFFC084FC), EnemyZoneKind.SUMMON_CIRCLE, ownerInstanceId = boss.instanceId)
                        }
                    }
                }
            }

            BossSkillType.POISON_AMBUSH -> { // Xà Vương (4 skills)
                when (skillSlot) {
                    0 -> { // 1. Locked Ambush Dash
                        boss.chargeDirX = nx; boss.chargeDirY = ny
                        boss.aiState = EnemyAiState.ATTACK_PREPARE; boss.aiStateTimer = 0.55f
                    }
                    1 -> { // 2. Venom 5-7 Fan Spray
                        val count = 4 + boss.bossPhase
                        val half = (count - 1) * 0.5f
                        for (k in 0 until count) {
                            val a = baseA + (k - half) * 0.20f
                            pools.spawnEnemyProjectile(boss.x, boss.y, cos(a) * 280f, sin(a) * 280f, 10f, boss.contactDamage * 0.85f, Color(0xFF22C55E), kind = EnemyProjectileKind.BOLT)
                        }
                    }
                    2 -> { // 3. Twin Toxic Domains
                        for (z in 0 until 2) {
                            val ox = if (z == 0) 0f else (rng.nextFloat() * 200f - 100f)
                            val oy = if (z == 0) 0f else (rng.nextFloat() * 200f - 100f)
                            pools.spawnDangerZone(player.position.x + ox, player.position.y + oy, 90f, 0.90f, boss.contactDamage * 0.65f, Color(0xFF22C55E), EnemyZoneKind.POISON_POOL, activeDuration = 4.4f)
                        }
                    }
                    else -> { // 4. Signature: Scattered Venom Sacs
                        for (k in -1..1) {
                            val a = baseA + k * 0.36f
                            pools.spawnEnemyProjectile(boss.x, boss.y, cos(a) * 215f, sin(a) * 215f, 11.5f, boss.contactDamage * 0.78f, Color(0xFF4ADE80), life = 1.35f, kind = EnemyProjectileKind.POISON_SAC, spawnsPoisonPool = true)
                        }
                    }
                }
            }

            BossSkillType.INFERNO_AOE -> { // Xích Viêm Ma Quân (4 skills)
                when (skillSlot) {
                    0 -> { // 1. Melee Magma Smash + Charge
                        boss.chargeDirX = nx; boss.chargeDirY = ny
                        boss.aiState = EnemyAiState.ATTACK_PREPARE; boss.aiStateTimer = 0.60f
                        pools.spawnDangerZone(boss.x, boss.y, 130f, 0.95f, boss.contactDamage * 1.25f, Color(0xFFFF5E1A))
                    }
                    1 -> { // 2. Heavy Fireball Orbs (explode into AoE)
                        for (k in -1..1) {
                            val a = baseA + k * 0.28f
                            pools.spawnEnemyProjectile(boss.x, boss.y, cos(a) * 225f, sin(a) * 225f, 13.5f, boss.contactDamage * 0.95f, Color(0xFFFF6B2B), life = 1.65f, kind = EnemyProjectileKind.HEAVY_AOE_ORB, aoeBlastRadius = 82f)
                        }
                    }
                    2 -> { // 3. Persistent Lava Pools
                        for (z in 0 until 2) {
                            val ox = if (z == 0) 0f else (rng.nextFloat() * 210f - 105f)
                            val oy = if (z == 0) 0f else (rng.nextFloat() * 210f - 105f)
                            pools.spawnDangerZone(player.position.x + ox, player.position.y + oy, 88f, 0.95f, boss.contactDamage * 0.70f, Color(0xFFFF5E1A), EnemyZoneKind.FIRE_POOL, activeDuration = 4.2f)
                        }
                    }
                    else -> { // 4. Signature: 3-Ring Volcanic Eruption (with dodge gaps!)
                        val rings = (2 + boss.bossPhase).coerceAtMost(4)
                        for (r in 0 until rings) {
                            val ang = baseA + r * (2f * PI.toFloat() / rings)
                            val offset = if (r == 0) 0f else 135f
                            pools.spawnDangerZone(player.position.x + cos(ang) * offset, player.position.y + sin(ang) * offset, 92f, 1.15f, boss.contactDamage * 1.25f, Color(0xFFFF2B4A))
                        }
                    }
                }
            }

            BossSkillType.FROST_NOVA -> { // Hàn Băng Thánh Chủ (4 skills)
                when (skillSlot) {
                    0 -> { // 1. Melee Frost Blade Dash + Nova
                        boss.chargeDirX = nx; boss.chargeDirY = ny
                        boss.aiState = EnemyAiState.ATTACK_PREPARE; boss.aiStateTimer = 0.58f
                        pools.spawnDangerZone(boss.x, boss.y, 128f, 0.92f, boss.contactDamage * 1.15f, Color(0xFF38BDF8), appliesSlowSec = 1.4f)
                    }
                    1 -> { // 2. Radial Ice Shard Storm
                        val shards = 6 + boss.bossPhase * 2
                        for (k in 0 until shards) {
                            val a = baseA + k * (2f * PI.toFloat() / shards)
                            pools.spawnEnemyProjectile(boss.x, boss.y, cos(a) * 250f, sin(a) * 250f, 10f, boss.contactDamage * 0.85f, Color(0xFF38BDF8), kind = EnemyProjectileKind.FROST_CHAIN, appliesSlowSec = 1.2f)
                        }
                    }
                    2 -> { // 3. Persistent Blizzard Slow Zones
                        for (z in 0 until 2) {
                            val ox = if (z == 0) 0f else (rng.nextFloat() * 200f - 100f)
                            val oy = if (z == 0) 0f else (rng.nextFloat() * 200f - 100f)
                            pools.spawnDangerZone(player.position.x + ox, player.position.y + oy, 92f, 0.90f, boss.contactDamage * 0.55f, Color(0xFF38BDF8), EnemyZoneKind.FROST_ZONE, activeDuration = 4.2f, appliesSlowSec = 1.4f)
                        }
                    }
                    else -> { // 4. Signature: Shattering Glacier Multi-Circles
                        val zones = (2 + boss.bossPhase).coerceAtMost(4)
                        for (z in 0 until zones) {
                            val ang = baseA + z * (2f * PI.toFloat() / zones)
                            val offset = if (z == 0) 0f else 140f
                            pools.spawnDangerZone(player.position.x + cos(ang) * offset, player.position.y + sin(ang) * offset, 88f, 1.10f, boss.contactDamage * 1.20f, Color(0xFF7DD3FC), appliesSlowSec = 1.4f)
                        }
                    }
                }
            }

            BossSkillType.VOID_METEOR -> { // Thiên Ma Đế (4 skills)
                when (skillSlot) {
                    0 -> { // 1. Signature: Void Blink Teleport (appears at safe 175px flank + telegraphed slash!)
                        val blinkA = rng.nextFloat() * 2f * PI.toFloat()
                        val tx = (player.position.x + cos(blinkA) * 175f)
                            .coerceIn(GameConfig.ARENA_PADDING + 80f, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - 80f)
                        val ty = (player.position.y + sin(blinkA) * 175f)
                            .coerceIn(GameConfig.ARENA_PADDING + 80f, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - 80f)
                        pools.spawnShockwave(boss.x, boss.y, 120f, Color(0xFFC084FC), 0.35f, 6f)
                        boss.x = tx; boss.y = ty
                        pools.spawnShockwave(tx, ty, 150f, Color(0xFFC084FC), 0.40f, 7f)
                        pools.spawnDangerZone(tx, ty, 130f, 0.95f, boss.contactDamage * 1.25f, Color(0xFFC084FC))
                    }
                    1 -> { // 2. Ranged Void Barrage Fan
                        val bullets = 5 + boss.bossPhase
                        val half = (bullets - 1) * 0.5f
                        for (k in 0 until bullets) {
                            val a = baseA + (k - half) * 0.19f
                            pools.spawnEnemyProjectile(boss.x, boss.y, cos(a) * 290f, sin(a) * 290f, 10.5f, boss.contactDamage * 0.88f, Color(0xFFC084FC), kind = EnemyProjectileKind.VOID_SHARD)
                        }
                    }
                    2 -> { // 3. Void Meteor Rain (with guaranteed dodge spacing)
                        val zones = (2 + boss.bossPhase).coerceAtMost(4)
                        for (z in 0 until zones) {
                            val ang = baseA + z * (2f * PI.toFloat() / zones)
                            val offset = if (z == 0) 0f else 145f
                            pools.spawnDangerZone(player.position.x + cos(ang) * offset, player.position.y + sin(ang) * offset, 90f, 1.05f, boss.contactDamage * 1.28f, Color(0xFFC084FC))
                        }
                    }
                    else -> { // 4. Summon Demon Guards via Void Circles (capped!)
                        val count = minOf(2, (MAX_TOTAL_SUMMONS - pools.activeSummonsCount(null)).coerceAtLeast(0))
                        repeat(count) { idx ->
                            val a = baseA + idx * PI.toFloat()
                            pools.spawnDangerZone(boss.x + cos(a) * 115f, boss.y + sin(a) * 115f, 48f, 0.95f, 0f, Color(0xFFC084FC), EnemyZoneKind.SUMMON_CIRCLE, ownerInstanceId = boss.instanceId)
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // UNIFIED ENEMY PROJECTILE & AREA EFFECT SIMULATION (Section V)
    // -------------------------------------------------------------------------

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
                onEnemyProjectileExpired(ep, pools)
                ep.active = false
                continue
            }

            // Gentle dodgeable homing for SLOW_HOMING orbs only
            if (ep.homingStrength > 0f && player.isAlive) {
                val desired = atan2(player.position.y - ep.y, player.position.x - ep.x)
                val cur = atan2(ep.vy, ep.vx)
                var diff = desired - cur
                while (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
                while (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
                val spd = hypot(ep.vx, ep.vy).coerceAtLeast(80f)
                val nextA = cur + diff.coerceIn(-ep.homingStrength * dt, ep.homingStrength * dt)
                ep.vx = cos(nextA) * spd
                ep.vy = sin(nextA) * spd
            }

            ep.x += ep.vx * dt
            ep.y += ep.vy * dt

            if (player.isAlive) {
                val dx = player.position.x - ep.x
                val dy = player.position.y - ep.y
                val hitR = ep.radius + GameConfig.PLAYER_BODY_RADIUS * 0.82f
                if (dx * dx + dy * dy <= hitR * hitR) {
                    ep.active = false
                    if (ep.appliesSlowSec > 0f) trySlowPlayer(player, ep.appliesSlowSec)
                    if (ep.spawnsPoisonPool) {
                        pools.spawnDangerZone(ep.x, ep.y, 64f, 0.45f, ep.damage * 0.55f, Color(0xFF22C55E), EnemyZoneKind.POISON_POOL, activeDuration = 4.0f)
                    }
                    if (ep.aoeBlastRadius > 0f) {
                        pools.spawnShockwave(ep.x, ep.y, ep.aoeBlastRadius, ep.color, 0.30f, 5.5f)
                    }
                    tryDamagePlayer(player, stats, ep.damage, onPlayerDamaged)
                }
            }
        }
    }

    private fun onEnemyProjectileExpired(ep: EnemyProjectileEntity, pools: ObjectPoolManager) {
        if (ep.spawnsPoisonPool) {
            pools.spawnDangerZone(
                x = ep.x, y = ep.y, radius = 64f, delay = 0.55f,
                damage = ep.damage * 0.55f, color = Color(0xFF22C55E),
                kind = EnemyZoneKind.POISON_POOL, activeDuration = 4.0f
            )
        } else if (ep.aoeBlastRadius > 0f) {
            pools.spawnDangerZone(
                x = ep.x, y = ep.y, radius = ep.aoeBlastRadius, delay = 0.45f,
                damage = ep.damage, color = ep.color, kind = EnemyZoneKind.BLAST_WARNING
            )
        }
    }

    private fun updateDangerZones(
        dt: Float,
        elapsedSec: Float,
        player: PlayerState,
        stats: CharacterStats,
        pools: ObjectPoolManager,
        scaling: DifficultyManager.EffectiveScaling,
        timeScaling: SurvivalTimeScaling,
        onPlayerDamaged: (Float) -> Unit
    ) {
        for (dz in pools.dangerZones) {
            if (!dz.active) continue

            // Phase 1: Telegraph Warning Countdown
            if (!dz.triggered) {
                dz.delay -= dt
                if (dz.delay > 0f) continue
                dz.triggered = true

                when (dz.kind) {
                    EnemyZoneKind.BLAST_WARNING -> {
                        dz.active = false
                        pools.spawnShockwave(dz.x, dz.y, dz.radius, dz.color, duration = 0.34f, strokeWidth = 6f)
                        val dist = hypot(player.position.x - dz.x, player.position.y - dz.y)
                        if (dist <= dz.radius + GameConfig.PLAYER_BODY_RADIUS * 0.55f) {
                            if (dz.appliesSlowSec > 0f) trySlowPlayer(player, dz.appliesSlowSec)
                            tryDamagePlayer(player, stats, dz.damage, onPlayerDamaged)
                        }
                    }
                    EnemyZoneKind.SUMMON_CIRCLE -> {
                        dz.active = false
                        if (pools.activeSummonsCount(null) < MAX_TOTAL_SUMMONS) {
                            val minionTemplate = activeDungeon.normalEnemies.firstOrNull { it.combatRole == EnemyCombatRole.MELEE }
                                ?: activeDungeon.normalEnemies.first()
                            spawnEnemyFromTemplate(
                                template = minionTemplate.copy(combatRole = EnemyCombatRole.MELEE, meleeVariant = MeleeVariant.STANDARD),
                                tier = EnemyTier.NORMAL,
                                player = player,
                                pools = pools,
                                elapsedSec = elapsedSec,
                                scaling = scaling,
                                timeScaling = timeScaling,
                                xOverride = dz.x,
                                yOverride = dz.y,
                                summonerOwnerId = dz.ownerInstanceId
                            )
                            pools.spawnShockwave(dz.x, dz.y, dz.radius * 1.4f, Color(0xFFC084FC), 0.30f, 4.5f)
                        }
                    }
                    EnemyZoneKind.POISON_POOL, EnemyZoneKind.FIRE_POOL, EnemyZoneKind.FROST_ZONE, EnemyZoneKind.BUFF_AURA -> {
                        dz.tickTimer = 0f
                        pools.spawnShockwave(dz.x, dz.y, dz.radius, dz.color, duration = 0.25f, strokeWidth = 4f)
                    }
                }
                continue
            }

            // Phase 2: Persistent Active Area Effect (Poison / Fire / Frost / Support Buff Aura)
            dz.activeDuration -= dt
            if (dz.activeDuration <= 0f) {
                dz.active = false
                continue
            }
            dz.tickTimer -= dt
            if (dz.tickTimer > 0f) continue
            dz.tickTimer = 0.55f

            when (dz.kind) {
                EnemyZoneKind.POISON_POOL, EnemyZoneKind.FIRE_POOL -> {
                    val dist = hypot(player.position.x - dz.x, player.position.y - dz.y)
                    if (dist <= dz.radius + GameConfig.PLAYER_BODY_RADIUS * 0.45f) {
                        tryDamagePlayer(player, stats, dz.damage, onPlayerDamaged)
                    }
                }
                EnemyZoneKind.FROST_ZONE -> {
                    val dist = hypot(player.position.x - dz.x, player.position.y - dz.y)
                    if (dist <= dz.radius + GameConfig.PLAYER_BODY_RADIUS * 0.45f) {
                        trySlowPlayer(player, dz.appliesSlowSec.coerceAtLeast(1.1f))
                        if (dz.damage > 0f) {
                            tryDamagePlayer(player, stats, dz.damage, onPlayerDamaged)
                        }
                    }
                }
                EnemyZoneKind.BUFF_AURA -> {
                    // Buff nearby non-Boss allies with bounded non-stacking speed boost
                    for (ally in pools.enemies) {
                        if (!ally.active || ally.tier == EnemyTier.BOSS) continue
                        if (hypot(ally.x - dz.x, ally.y - dz.y) <= dz.radius) {
                            ally.hasteBuffTimer = maxOf(ally.hasteBuffTimer, 1.2f).coerceAtMost(2.5f)
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}
