package com.example.game.engine

import androidx.compose.ui.graphics.Color
import com.example.game.core.BossHudUi
import com.example.game.core.ChestReward
import com.example.game.core.CosmeticTier
import com.example.game.core.EvolutionBannerEvent
import com.example.game.core.GameConfig
import com.example.game.core.HudSnapshot
import com.example.game.core.MatchSummary
import com.example.game.core.PassiveSlotUi
import com.example.game.core.PlayerExpression
import com.example.game.core.SoundEffect
import com.example.game.core.SoundPlayer
import com.example.game.core.StatsSummaryUi
import com.example.game.core.UpgradeChoice
import com.example.game.core.WeaponSlotUi
import com.example.game.data.CultivationRealmRegistry
import com.example.game.data.PassiveRegistry
import com.example.game.data.WeaponId
import com.example.game.data.WeaponRegistry
import com.example.game.dungeon.DungeonConfig
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonManager
import com.example.game.dungeon.DungeonRegistry
import com.example.game.meta.MetaStatBonuses
import com.example.game.stats.CharacterStats
import com.example.game.systems.ChestManager
import com.example.game.systems.EnemyEntity
import com.example.game.systems.EnemyTier
import com.example.game.systems.LevelUpManager
import com.example.game.systems.ObjectPoolManager
import com.example.game.systems.PassiveManager
import com.example.game.systems.PlayerState
import com.example.game.systems.SupportItemKind
import com.example.game.systems.WaveAndBossManager
import com.example.game.systems.WeaponCombatSystem
import com.example.game.systems.WeaponManager
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Single Unified GameManager / Simulation Engine for SPIN EVO – Xianxia Action Roguelike / Survivor.
 * Strictly freezes gameplay simulation whenever Pause, Level-Up modal, or Chest Reward modal is open.
 */
class GameEngine(
    private val sound: SoundPlayer,
    private val rng: Random = Random.Default
) {
    val player = PlayerState()
    val stats = CharacterStats()
    val weaponManager = WeaponManager()
    val passiveManager = PassiveManager()
    val levelUpManager = LevelUpManager()
    val pools = ObjectPoolManager()
    val waveManager = WaveAndBossManager(rng)
    val combatSystem = WeaponCombatSystem(rng)

    // Camera & Screen Shake
    var cameraX: Float = GameConfig.ARENA_WIDTH * 0.5f
    var cameraY: Float = GameConfig.ARENA_HEIGHT * 0.5f
    var cameraZoom: Float = GameConfig.CAMERA_ZOOM_BASE
    var shakeIntensity: Float = 0f
    var shakeOffsetX: Float = 0f
    var shakeOffsetY: Float = 0f

    // Match & Active Dungeon State
    var activeDungeon: DungeonConfig = DungeonRegistry.defaultDungeon()
        private set
    var activeDifficulty: DungeonDifficulty = DungeonDifficulty.NORMAL
        private set
    var activeRunId: String = ""
        private set
    var elapsedMatchSec: Float = 0f
        private set
    var kills: Int = 0
        private set
    var elitesKilled: Int = 0
        private set
    var runLinhThachPickedUp: Int = 0
        private set
    var score: Int = 0
        private set
    var isPaused: Boolean = false
        private set
    private var matchEndedFired: Boolean = false

    // Active Overlays & Banners
    var activeChestReward: ChestReward? = null
        private set
    var activeEvolutionBanner: EvolutionBannerEvent? = null
        private set
    var bannerText: String? = null
        private set
    private var bannerTimer: Float = 0f

    // Virtual Joystick Free-Movement Input
    private var joyX: Float = 0f
    private var joyY: Float = 0f

    var onMatchEnded: ((MatchSummary, Int) -> Unit)? = null

    /**
     * True whenever combat simulation MUST remain completely frozen (Pause, Level-Up, or Chest Modal).
     */
    val isSimulationFrozen: Boolean
        get() = isPaused || levelUpManager.isWaitingForChoice || activeChestReward != null

    fun startNewMatch(
        startingWeapon: WeaponId = WeaponId.THANH_PHONG_KIEM,
        dungeon: DungeonConfig = DungeonRegistry.defaultDungeon(),
        difficulty: DungeonDifficulty = DungeonDifficulty.NORMAL,
        metaBonuses: MetaStatBonuses = MetaStatBonuses.EMPTY
    ) {
        activeDungeon = dungeon
        activeDifficulty = difficulty
        activeRunId = "run_${System.currentTimeMillis()}_${rng.nextInt(10000, 99999)}"

        player.reset()
        stats.resetToBase(metaBonuses)
        weaponManager.reset(startingWeapon)
        passiveManager.reset()
        levelUpManager.reset()
        pools.clearAll()
        waveManager.configureDungeon(dungeon, difficulty)

        elapsedMatchSec = 0f
        kills = 0
        elitesKilled = 0
        runLinhThachPickedUp = 0
        score = 0
        isPaused = false
        matchEndedFired = false
        activeChestReward = null
        activeEvolutionBanner = null
        bannerText = "${dungeon.name.uppercase()} • ${difficulty.displayName.uppercase()}"
        bannerTimer = 2.6f
        joyX = 0f
        joyY = 0f

        cameraX = player.position.x
        cameraY = player.position.y
        cameraZoom = GameConfig.CAMERA_ZOOM_BASE
        shakeIntensity = 0f
        shakeOffsetX = 0f
        shakeOffsetY = 0f
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
        if (paused) releaseJoystick()
    }

    fun setJoystickInput(dx: Float, dy: Float) {
        val len = hypot(dx, dy)
        if (len > 0.05f) {
            joyX = (dx / len).coerceIn(-1f, 1f)
            joyY = (dy / len).coerceIn(-1f, 1f)
        } else {
            joyX = 0f
            joyY = 0f
        }
    }

    fun releaseJoystick() {
        joyX = 0f
        joyY = 0f
    }

    fun showBanner(text: String, durationSec: Float = 2.2f) {
        bannerText = text
        bannerTimer = durationSec
    }

    /**
     * Selects one of the presented Roguelike Level-Up cards.
     * Automatically advances to the next level-up if multiple levels are queued!
     */
    fun selectLevelUpChoice(choice: UpgradeChoice): Boolean {
        val applied = levelUpManager.applyChoice(
            choice = choice,
            weaponManager = weaponManager,
            passiveManager = passiveManager,
            stats = stats,
            onBonusScore = { pts ->
                score += pts
                pools.spawnFloatingText(player.position.x, player.position.y - 44f, "+$pts ĐIỂM!", Color(0xFFFFD700), scale = 1.25f)
            },
            onWeaponEvolved = { evolvedWeaponId ->
                triggerGodTierEvolutionVfx(evolvedWeaponId)
            },
            rng = rng
        )
        if (applied) {
            when (choice) {
                is UpgradeChoice.WeaponUpgrade -> {
                    if (!choice.isEvolution) {
                        sound.play(SoundEffect.WEAPON_PICKUP)
                        showBanner("${choice.weapon.name} Lv.${choice.nextLevel}!")
                    }
                }
                is UpgradeChoice.PassiveUpgrade -> {
                    sound.play(SoundEffect.POWERUP_PICKUP)
                    showBanner("${choice.passive.name} Lv.${choice.nextLevel}!")
                }
                UpgradeChoice.Heal30Percent -> {
                    sound.play(SoundEffect.POWERUP_PICKUP)
                    showBanner("HỒI PHỤC 30% SINH LỰC!")
                }
                UpgradeChoice.BonusScore500 -> {
                    sound.play(SoundEffect.POWERUP_PICKUP)
                    showBanner("+500 ĐIỂM CÔNG ĐỨC!")
                }
            }
            if (!levelUpManager.isWaitingForChoice) {
                // Brief grace invulnerability when returning to combat
                player.invulnTimer = maxOf(player.invulnTimer, 0.55f)
            }
        }
        return applied
    }

    /**
     * Dismisses the Chest Reward celebration modal and resumes combat (or opens queued Level-Up if EXP leveled up).
     */
    fun dismissChestReward() {
        val reward = activeChestReward ?: return
        activeChestReward = null
        if (reward is ChestReward.BonusExp) {
            grantPlayerExp(reward.expAmount)
        }
        player.invulnTimer = maxOf(player.invulnTimer, 0.65f)
    }

    /**
     * Opens a chest directly using ChestManager priority rules (callable in-game and in tests).
     */
    fun openTreasureChest(): ChestReward {
        val reward = ChestManager.openChest(
            weaponManager = weaponManager,
            passiveManager = passiveManager,
            stats = stats,
            currentLevel = levelUpManager.level,
            rng = rng
        )
        activeChestReward = reward
        sound.play(SoundEffect.CHEST_OPEN)
        pools.spawnShockwave(player.position.x, player.position.y, 190f, Color(0xFFFFD700), duration = 0.5f, strokeWidth = 7f)
        if (reward is ChestReward.GodTierEvolution) {
            triggerGodTierEvolutionVfx(reward.weapon.id)
        }
        return reward
    }

    private fun triggerGodTierEvolutionVfx(weaponId: WeaponId) {
        val weapon = WeaponRegistry.get(weaponId)
        activeEvolutionBanner = EvolutionBannerEvent(weapon = weapon, remainingSec = 2.6f, totalSec = 2.6f)
        player.levelUpGlowTimer = 2.4f
        shakeIntensity = maxOf(shakeIntensity, 13f)
        sound.play(SoundEffect.WEAPON_EVOLVE)
        pools.spawnShockwave(player.position.x, player.position.y, 260f, Color(0xFFFFD700), duration = 0.55f, strokeWidth = 9f)
        pools.spawnShockwave(player.position.x, player.position.y, 210f, Color(0xFFFF2E4C), duration = 0.45f, strokeWidth = 6f)
        for (i in 0 until 24) {
            val a = i * (2f * PI.toFloat() / 24f)
            val spd = 160f + rng.nextFloat() * 190f
            pools.spawnParticle(player.position.x, player.position.y, cos(a) * spd, sin(a) * spd, 6f, Color(0xFFFFD700), 0.55f)
        }
        showBanner("TIẾN HÓA CẤP THẦN: ${weapon.evolvedName.uppercase()}!", 2.8f)
    }

    /**
     * Grants EXP with Ngộ Đạo Kinh multiplier and triggers sequential Level-Up pause.
     */
    fun grantPlayerExp(rawExp: Int): Int {
        val gainedLevels = levelUpManager.addExp(
            rawExp = rawExp,
            stats = stats,
            weaponManager = weaponManager,
            passiveManager = passiveManager,
            rng = rng
        )
        if (gainedLevels > 0) {
            stats.syncLevel(levelUpManager.level, passiveManager.getOwnedMap())
            val realm = CultivationRealmRegistry.forLevel(levelUpManager.level)
            player.levelUpGlowTimer = 1.8f
            player.expression = PlayerExpression.HAPPY
            player.expressionTimer = 1.2f
            sound.play(SoundEffect.LEVEL_UP)
            pools.spawnShockwave(player.position.x, player.position.y, 185f, realm.primaryAuraColor, duration = 0.44f, strokeWidth = 6.5f)
            if (realm.phaGioiTier > 0) {
                showBanner("PHÁ GIỚI TẦNG ${realm.phaGioiTier}! (+5% CÔNG & +5% MÁU)", 3.0f)
            } else if (CultivationRealmRegistry.isMajorBreakthrough(levelUpManager.level)) {
                showBanner("ĐỘT PHÁ CẢNH GIỚI: ${realm.fullDisplayName.uppercase()}!", 2.8f)
            }
            releaseJoystick()
        }
        return gainedLevels
    }

    /**
     * Single fixed-dt simulation step (called at 60 FPS from GameArenaScreen).
     */
    fun step(rawDt: Float) {
        if (!player.isAlive && !matchEndedFired) {
            finishMatch()
            return
        }
        // Strict Pause Invariant: never move enemies, tick timers, or attack while frozen!
        if (isSimulationFrozen) return

        val dt = rawDt.coerceIn(0.0001f, 0.05f)
        elapsedMatchSec += dt

        // Banners & Evolution Celebration Timer
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerText = null
        }
        activeEvolutionBanner?.let { ev ->
            val rem = ev.remainingSec - dt
            activeEvolutionBanner = if (rem > 0f) ev.copy(remainingSec = rem) else null
        }

        // 1. Player Movement (Free Virtual Joystick) + HP Regen
        updatePlayer(dt)

        // 2. Auto-Attack Weapons, Projectiles & Hazards
        combatSystem.update(
            dt = dt,
            player = player,
            stats = stats,
            weaponManager = weaponManager,
            pools = pools,
            sound = sound,
            onEnemyKilled = { enemy -> handleEnemyKilled(enemy) }
        )

        // 3. Wave, Elite & Boss Spawning + Enemy AI
        waveManager.update(
            dt = dt,
            elapsedSec = elapsedMatchSec,
            player = player,
            stats = stats,
            pools = pools,
            sound = sound,
            onBanner = { msg -> showBanner(msg, 2.5f) },
            onPlayerDamaged = { dmg -> handlePlayerDamaged(dmg) },
            onEnemyKilled = { enemy -> handleEnemyKilled(enemy) }
        )

        // 4. EXP Magnet Collection & Chest Pickup
        updatePickups(dt)

        // 5. Particles, Shockwaves, Floating Text & Smooth Camera
        updateVisualEffects(dt)
        updateCamera(dt)

        if (!player.isAlive && !matchEndedFired) {
            finishMatch()
        }
    }

    private fun updatePlayer(dt: Float) {
        if (player.invulnTimer > 0f) player.invulnTimer = (player.invulnTimer - dt).coerceAtLeast(0f)
        if (player.hitFlashTimer > 0f) player.hitFlashTimer = (player.hitFlashTimer - dt).coerceAtLeast(0f)
        if (player.levelUpGlowTimer > 0f) player.levelUpGlowTimer = (player.levelUpGlowTimer - dt).coerceAtLeast(0f)
        if (player.expressionTimer > 0f) {
            player.expressionTimer -= dt
            if (player.expressionTimer <= 0f) player.expression = PlayerExpression.NEUTRAL
        }

        // Hồi Xuân Công passive HP regeneration
        if (stats.hpRegenPerSec > 0f && stats.currentHp > 0f && stats.currentHp < stats.maxHp) {
            stats.heal(stats.hpRegenPerSec * dt)
        }

        val inputLen = hypot(joyX, joyY)
        if (inputLen > 0.05f) {
            val speed = stats.finalMoveSpeed()
            player.velocity.x = joyX * speed
            player.velocity.y = joyY * speed
            player.position.x = (player.position.x + player.velocity.x * dt)
                .coerceIn(GameConfig.ARENA_PADDING + GameConfig.PLAYER_BODY_RADIUS, GameConfig.ARENA_WIDTH - GameConfig.ARENA_PADDING - GameConfig.PLAYER_BODY_RADIUS)
            player.position.y = (player.position.y + player.velocity.y * dt)
                .coerceIn(GameConfig.ARENA_PADDING + GameConfig.PLAYER_BODY_RADIUS, GameConfig.ARENA_HEIGHT - GameConfig.ARENA_PADDING - GameConfig.PLAYER_BODY_RADIUS)
            player.facingAngle = atan2(joyY, joyX)
            player.moveAnimPhase += dt * (speed / 24f)
            player.isMoving = true
        } else {
            player.velocity.x = 0f
            player.velocity.y = 0f
            player.isMoving = false
        }
    }

    private fun handlePlayerDamaged(actualDamage: Float) {
        player.invulnTimer = GameConfig.PLAYER_HIT_INVULN_SEC
        player.hitFlashTimer = 0.22f
        player.expression = PlayerExpression.PANIC
        player.expressionTimer = 0.65f
        shakeIntensity = maxOf(shakeIntensity, 9f)
        sound.play(SoundEffect.PLAYER_HIT)
        pools.spawnFloatingText(
            x = player.position.x,
            y = player.position.y - 36f,
            text = "-${actualDamage.roundToInt()}",
            color = Color(0xFFFF3855),
            scale = 1.15f,
            duration = 0.65f
        )
        if (stats.currentHp <= 0f) {
            player.isAlive = false
            sound.play(SoundEffect.GAME_OVER)
            finishMatch()
        }
    }

    private fun handleEnemyKilled(enemy: EnemyEntity) {
        if (!enemy.active) return
        enemy.active = false
        kills++
        score += when (enemy.tier) {
            EnemyTier.NORMAL -> 10
            EnemyTier.ELITE -> 100
            EnemyTier.BOSS -> 500
        }

        // Drop EXP Spirit Stone(s)
        pools.spawnExpGem(enemy.x, enemy.y, enemy.expValue)
        waveManager.onEnemyDiedSpecial(enemy, pools)

        // Support item & Linh Thạch drops
        if (enemy.tier == EnemyTier.NORMAL) {
            val roll = rng.nextFloat()
            if (roll < 0.022f) {
                pools.spawnSupportItem(enemy.x + 14f, enemy.y - 8f, SupportItemKind.POTION_HP)
            } else if (roll < 0.032f) {
                pools.spawnSupportItem(enemy.x - 14f, enemy.y + 8f, SupportItemKind.MAGNET)
            } else if (roll < 0.055f) {
                pools.spawnSupportItem(enemy.x, enemy.y + 14f, SupportItemKind.LINH_THACH_DROP)
            }
        }

        // Elite / Boss Treasure Chest drops
        if (enemy.tier == EnemyTier.ELITE) {
            elitesKilled++
            if (rng.nextFloat() < 0.75f) {
                pools.spawnChest(enemy.x, enemy.y, fromBossOrElite = true)
            }
            pools.spawnSupportItem(enemy.x - 24f, enemy.y + 14f, SupportItemKind.LINH_THACH_DROP)
            if (rng.nextFloat() < 0.45f) {
                val kind = if (rng.nextBoolean()) SupportItemKind.POTION_HP else SupportItemKind.MAGNET
                pools.spawnSupportItem(enemy.x + 34f, enemy.y + 12f, kind)
            }
            pools.spawnShockwave(enemy.x, enemy.y, 120f, Color(0xFFFFD700), duration = 0.38f, strokeWidth = 6f)
        } else if (enemy.tier == EnemyTier.BOSS) {
            waveManager.recordBossDefeated()
            for (i in 0 until 6) {
                val a = i * (2f * PI.toFloat() / 6f)
                pools.spawnExpGem(enemy.x + cos(a) * 44f, enemy.y + sin(a) * 44f, 45)
            }
            pools.spawnShockwave(enemy.x, enemy.y, 260f, Color(0xFFFFD700), duration = 0.6f, strokeWidth = 9f)
            shakeIntensity = maxOf(shakeIntensity, 14f)
            showBanner("CHIẾN THẮNG! ĐÃ TRẢM ${enemy.name.uppercase()}!", 3.0f)
            if (!matchEndedFired && waveManager.finalBossSpawned) {
                finishMatch(victory = true)
                return
            }
        }

        // Death burst particles
        val sparkCol = when (enemy.tier) {
            EnemyTier.NORMAL -> Color(0xFFFF6B4A)
            EnemyTier.ELITE -> Color(0xFFFFD700)
            EnemyTier.BOSS -> Color(0xFFFF2E63)
        }
        val sparkCount = when (enemy.tier) {
            EnemyTier.NORMAL -> 5
            EnemyTier.ELITE -> 12
            EnemyTier.BOSS -> 24
        }
        for (i in 0 until sparkCount) {
            val a = rng.nextFloat() * 2f * PI.toFloat()
            val spd = 70f + rng.nextFloat() * 190f
            pools.spawnParticle(enemy.x, enemy.y, cos(a) * spd, sin(a) * spd, 4.5f, sparkCol, 0.35f)
        }
        sound.play(SoundEffect.KILL_BOT)
    }

    private fun updatePickups(dt: Float) {
        val magnetRadius = stats.expMagnetRadius
        val magnetSq = magnetRadius * magnetRadius
        val collectDistSq = (GameConfig.PLAYER_BODY_RADIUS + 14f) * (GameConfig.PLAYER_BODY_RADIUS + 14f)

        // 1. EXP Spirit Gems
        for (g in pools.expGems) {
            if (!g.active) continue
            g.pulsePhase += dt * 4.5f
            val dx = player.position.x - g.x
            val dy = player.position.y - g.y
            val distSq = dx * dx + dy * dy
            if (distSq <= magnetSq) {
                g.magnetized = true
            }
            if (g.magnetized) {
                val dist = hypot(dx, dy).coerceAtLeast(1f)
                val pullSpeed = 520f + (1f - (dist / (magnetRadius + 1f)).coerceIn(0f, 1f)) * 220f
                g.x += (dx / dist) * pullSpeed * dt
                g.y += (dy / dist) * pullSpeed * dt
            }
            val ndx = player.position.x - g.x
            val ndy = player.position.y - g.y
            if (ndx * ndx + ndy * ndy <= collectDistSq) {
                g.active = false
                sound.play(SoundEffect.EXP_PICKUP)
                grantPlayerExp(g.expValue)
                if (isSimulationFrozen) return // Stop immediately if Level-Up triggered!
            }
        }

        // 2. Support Item Pickups (potion_hp & magnet)
        val supportPickupR = GameConfig.PLAYER_BODY_RADIUS + 24f
        val supportPickupSq = supportPickupR * supportPickupR
        for (si in pools.supportItems) {
            if (!si.active) continue
            si.bobPhase += dt * 4.2f
            val dx = player.position.x - si.x
            val dy = player.position.y - si.y
            if (dx * dx + dy * dy <= supportPickupSq) {
                si.active = false
                sound.play(SoundEffect.POWERUP_PICKUP)
                when (si.kind) {
                    SupportItemKind.POTION_HP -> {
                        val healAmount = (stats.maxHp * 0.30f).coerceAtLeast(30f)
                        stats.heal(healAmount)
                        pools.spawnShockwave(player.position.x, player.position.y, 110f, Color(0xFF22C55E), duration = 0.34f, strokeWidth = 5f)
                        pools.spawnFloatingText(
                            player.position.x,
                            player.position.y - 38f,
                            "+${healAmount.roundToInt()} HP",
                            Color(0xFF4ADE80),
                            scale = 1.15f
                        )
                    }
                    SupportItemKind.MAGNET -> {
                        for (g in pools.expGems) {
                            if (g.active) g.magnetized = true
                        }
                        pools.spawnShockwave(player.position.x, player.position.y, 240f, Color(0xFF00F0FF), duration = 0.45f, strokeWidth = 6.5f)
                        showBanner("NAM CHÂM HÚT TOÀN BỘ LINH THẠCH!", 1.8f)
                    }
                    SupportItemKind.LINH_THACH_DROP -> {
                        val gained = 6 + activeDungeon.index * 3 + activeDifficulty.order * 2
                        runLinhThachPickedUp += gained
                        pools.spawnFloatingText(
                            player.position.x,
                            player.position.y - 36f,
                            "+$gained Linh Thạch",
                            Color(0xFF38BDF8),
                            scale = 1.0f
                        )
                    }
                }
            }
        }

        // 3. Golden Treasure Chests
        val iter = pools.chests.iterator()
        while (iter.hasNext()) {
            val chest = iter.next()
            chest.bobPhase += dt * 3.8f
            val dx = player.position.x - chest.x
            val dy = player.position.y - chest.y
            val pickupR = GameConfig.CHEST_PICKUP_RADIUS
            if (dx * dx + dy * dy <= pickupR * pickupR) {
                iter.remove()
                releaseJoystick()
                openTreasureChest()
                return
            }
        }
    }

    private fun updateVisualEffects(dt: Float) {
        for (p in pools.particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= (1f - 3.5f * dt).coerceAtLeast(0f)
            p.vy *= (1f - 3.5f * dt).coerceAtLeast(0f)
        }

        for (sw in pools.shockwaves) {
            if (!sw.active) continue
            sw.life -= dt
            if (sw.life <= 0f) {
                sw.active = false
                continue
            }
            val t = 1f - (sw.life / sw.maxLife).coerceIn(0f, 1f)
            sw.currentRadius = 10f + (sw.maxRadius - 10f) * t
        }

        for (ft in pools.floatingTexts) {
            if (!ft.active) continue
            ft.life -= dt
            if (ft.life <= 0f) {
                ft.active = false
                continue
            }
            ft.y -= 48f * dt
        }
    }

    private fun updateCamera(dt: Float) {
        val followT = (GameConfig.CAMERA_FOLLOW_LERP * dt).coerceIn(0f, 1f)
        cameraX += (player.position.x - cameraX) * followT
        cameraY += (player.position.y - cameraY) * followT
        cameraZoom = GameConfig.CAMERA_ZOOM_BASE

        if (shakeIntensity > 0.1f) {
            shakeOffsetX = (rng.nextFloat() * 2f - 1f) * shakeIntensity
            shakeOffsetY = (rng.nextFloat() * 2f - 1f) * shakeIntensity
            shakeIntensity = (shakeIntensity - GameConfig.SCREEN_SHAKE_DECAY * dt).coerceAtLeast(0f)
        } else {
            shakeOffsetX = 0f
            shakeOffsetY = 0f
        }
    }

    private fun finishMatch(victory: Boolean = false) {
        if (matchEndedFired) return
        matchEndedFired = true
        val (bestWeaponId, bestWeaponLv) = weaponManager.strongestWeapon()
        val bestWeaponData = WeaponRegistry.get(bestWeaponId)
        val bestLabel = if (bestWeaponLv >= 5) {
            "${bestWeaponData.evolvedName} (Cấp Thần)"
        } else {
            "${bestWeaponData.name} Lv.$bestWeaponLv"
        }

        val summary = MatchSummary(
            survivalTimeSec = elapsedMatchSec,
            waveReached = waveManager.currentWave,
            kills = kills,
            score = score + (elapsedMatchSec * 5f).roundToInt() + (if (victory) 1000 else 0),
            highestLevel = levelUpManager.level,
            strongestWeaponLabel = bestLabel,
            strongestWeaponLevel = bestWeaponLv,
            evolvedCount = weaponManager.evolvedCount(),
            isNewRecord = false,
            runId = activeRunId,
            victory = victory,
            dungeonId = activeDungeon.id,
            dungeonName = activeDungeon.name,
            difficulty = activeDifficulty,
            elitesKilled = elitesKilled,
            bossesDefeated = waveManager.bossesDefeated,
            bonusLinhThachPickedUp = runLinhThachPickedUp
        )
        onMatchEnded?.invoke(summary, waveManager.bossesDefeated)
    }

    fun buildHudSnapshot(): HudSnapshot {
        val weaponSlots = weaponManager.getOwnedMap().entries.map { (id, lv) ->
            val data = WeaponRegistry.get(id)
            WeaponSlotUi(
                id = id,
                name = data.displayNameForLevel(lv),
                shortCode = data.shortCode,
                level = lv,
                isEvolved = lv >= 5,
                color = if (lv >= 5) data.evolvedColor else data.primaryColor
            )
        }

        val passiveSlots = passiveManager.getOwnedMap().entries.map { (id, lv) ->
            val data = PassiveRegistry.get(id)
            PassiveSlotUi(
                id = id,
                name = data.name,
                shortCode = data.shortCode,
                level = lv,
                color = data.accentColor
            )
        }

        val activeBoss = pools.activeBoss()
        val bossHud = activeBoss?.let {
            BossHudUi(name = it.name, currentHp = it.hp.coerceAtLeast(0f), maxHp = it.maxHp)
        }

        val realmState = CultivationRealmRegistry.forLevel(levelUpManager.level)
        val statsSummary = StatsSummaryUi(
            maxHp = stats.maxHp.roundToInt(),
            armor = stats.armor.roundToInt(),
            moveSpeed = stats.finalMoveSpeed().roundToInt(),
            damagePercent = (stats.damageMultiplier * 100f).roundToInt(),
            areaPercent = (stats.areaMultiplier * 100f).roundToInt(),
            cdrPercent = (stats.cooldownReduction * 100f).roundToInt(),
            critRatePercent = (stats.critRate * 100f).roundToInt(),
            magnetRadius = stats.expMagnetRadius.roundToInt(),
            regenPerSec = stats.hpRegenPerSec.roundToInt(),
            expGainPercent = (stats.expGainMultiplier * 100f).roundToInt(),
            phaGioiTier = stats.phaGioiTier
        )

        return HudSnapshot(
            level = levelUpManager.level,
            exp = levelUpManager.exp,
            expToNext = levelUpManager.expRequiredForCurrentLevel(),
            currentHp = stats.currentHp,
            maxHp = stats.maxHp,
            kills = kills,
            score = score,
            wave = waveManager.currentWave,
            survivalTimeSec = elapsedMatchSec,
            weaponSlots = weaponSlots,
            passiveSlots = passiveSlots,
            currentCosmetic = CosmeticTier.forLevel(levelUpManager.level),
            realmState = realmState,
            bossHud = bossHud,
            bannerText = bannerText,
            activeLevelUpChoices = levelUpManager.activeChoices,
            pendingLevelUpCount = levelUpManager.pendingLevelUps,
            activeChestReward = activeChestReward,
            activeEvolutionBanner = activeEvolutionBanner,
            statsSummary = statsSummary,
            isPaused = isPaused,
            dungeonName = activeDungeon.name,
            difficultyName = activeDifficulty.displayName,
            stageNumber = waveManager.currentStage,
            stageLabel = DungeonManager.stageLabel(waveManager.currentStage),
            bossCountdownSec = waveManager.bossCountdownSec(elapsedMatchSec),
            runLinhThachEarned = runLinhThachPickedUp
        )
    }
}
