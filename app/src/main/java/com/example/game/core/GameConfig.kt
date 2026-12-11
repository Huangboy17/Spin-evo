package com.example.game.core

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.Tier1Silver
import com.example.ui.theme.Tier2NeonBlue
import com.example.ui.theme.Tier3FireOrange
import com.example.ui.theme.Tier4ElectricPurple
import com.example.ui.theme.Tier5SolarGold
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Centralized game configuration for SPIN EVO – Xianxia Action Roguelike / Survivor.
 */
object GameConfig {
    // Ancient Courtyard Arena Dimensions
    const val ARENA_WIDTH = 3600f
    const val ARENA_HEIGHT = 3600f
    const val ARENA_PADDING = 56f

    // Player Physics & Survival
    const val PLAYER_BODY_RADIUS = 24f
    const val PLAYER_HIT_INVULN_SEC = 0.42f

    // Equipment Slot Caps
    const val MAX_WEAPON_SLOTS = 5
    const val MAX_PASSIVE_SLOTS = 5
    const val MAX_WEAPON_LEVEL = 5
    const val MAX_PASSIVE_LEVEL = 5
    const val LEVEL_UP_CARD_COUNT = 5

    // Chest Spawning (every 45-60s + Elite/Boss drops)
    const val CHEST_SPAWN_MIN_SEC = 45f
    const val CHEST_SPAWN_MAX_SEC = 60f
    const val MAX_ACTIVE_CHESTS = 6
    const val CHEST_PICKUP_RADIUS = 46f

    // Wave & Boss Pacing
    const val WAVE_DURATION_SEC = 30f
    const val BOSS_INTERVAL_SEC = 90f
    const val ENEMY_SPAWN_RING_MIN = 460f
    const val ENEMY_SPAWN_RING_MAX = 660f

    // Object Pool Fixed Capacities (60 FPS zero-GC optimization)
    const val POOL_ENEMIES = 220
    const val POOL_PROJECTILES = 280
    const val POOL_HAZARDS = 56
    const val POOL_EXP_GEMS = 260
    const val POOL_PARTICLES = 220
    const val POOL_SHOCKWAVES = 36
    const val POOL_FLOATING_TEXTS = 48

    // Camera
    const val CAMERA_FOLLOW_LERP = 8.2f
    const val CAMERA_ZOOM_BASE = 0.80f
    const val SCREEN_SHAKE_DECAY = 26f

    // EXP Curve
    fun expRequiredForNextLevel(level: Int): Int {
        val safeLevel = level.coerceAtLeast(1)
        return (26.0 + 18.0 * safeLevel.toDouble().pow(1.38)).roundToInt()
    }

    fun weaponTierColor(level: Int): Color = when (level.coerceIn(1, 5)) {
        1 -> Tier1Silver
        2 -> Tier2NeonBlue
        3 -> Tier3FireOrange
        4 -> Tier4ElectricPurple
        else -> Tier5SolarGold
    }
}
