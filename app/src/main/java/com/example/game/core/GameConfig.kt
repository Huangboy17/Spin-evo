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
    const val PLAYER_HIT_INVULN_SEC = 0.38f

    // Revive System (Max 3 additional revives per run — strictly per-match!)
    const val MAX_REVIVES_PER_RUN = 3
    const val REVIVE_HP_RESTORE_RATIO = 0.50f
    const val REVIVE_INVULN_SEC = 2.0f

    fun reviveCostLinhThach(revivesUsedSoFar: Int): Int? = when (revivesUsedSoFar) {
        0 -> 500
        1 -> 1000
        2 -> 2000
        else -> null
    }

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

    // Wave & Boss Pacing (Landscape 16:9 / 20:9 off-screen spawn ring)
    const val WAVE_DURATION_SEC = 30f
    const val BOSS_INTERVAL_SEC = 90f
    const val ENEMY_SPAWN_RING_MIN = 660f
    const val ENEMY_SPAWN_RING_MAX = 880f

    // Object Pool Fixed Capacities (60 FPS zero-GC optimization)
    const val POOL_ENEMIES = 220
    const val POOL_PROJECTILES = 280
    const val POOL_HAZARDS = 56
    const val POOL_EXP_GEMS = 260
    const val POOL_PARTICLES = 220
    const val POOL_SHOCKWAVES = 36
    const val POOL_FLOATING_TEXTS = 48

    // Camera (16:9 Reference Viewport 1280x720)
    const val CAMERA_FOLLOW_LERP = 8.2f
    const val CAMERA_ZOOM_BASE = 0.88f
    const val LANDSCAPE_REF_WIDTH = 1280f
    const val LANDSCAPE_REF_HEIGHT = 720f
    const val SCREEN_SHAKE_DECAY = 26f

    /**
     * Adaptive 16:9 Landscape uniform viewport zoom calculator (1280x720 reference).
     * - 16:9 (1280x720, 1920x1080): exact reference framing.
     * - Ultrawide phones (18:9, 19.5:9, 20:9): height-anchored uniform scale so horizontal view
     *   widens organically with zero stretching, zero distortion, and zero cropping.
     * - Tablets / narrower windows (< 16:9): fits full horizontal width cleanly.
     */
    fun computeLandscapeEffectiveZoom(screenW: Float, screenH: Float, cameraZoom: Float = CAMERA_ZOOM_BASE): Float {
        if (screenW <= 0f || screenH <= 0f) return cameraZoom
        val aspect = screenW / screenH
        val refAspect = LANDSCAPE_REF_WIDTH / LANDSCAPE_REF_HEIGHT
        val densityScale = if (aspect >= refAspect) {
            screenH / LANDSCAPE_REF_HEIGHT
        } else {
            minOf(screenW / LANDSCAPE_REF_WIDTH, screenH / LANDSCAPE_REF_HEIGHT)
        }.coerceIn(0.45f, 2.4f)
        return cameraZoom * densityScale
    }

    /**
     * Dual-Orientation uniform zoom calculator supporting both Landscape (1280x720) and Portrait (720x1280)
     * with exact 1:1 sprite aspect ratio and zero stretching.
     */
    fun computeAdaptiveEffectiveZoom(screenW: Float, screenH: Float, cameraZoom: Float = CAMERA_ZOOM_BASE): Float {
        if (screenW <= 0f || screenH <= 0f) return cameraZoom
        return if (screenW >= screenH) {
            computeLandscapeEffectiveZoom(screenW, screenH, cameraZoom)
        } else {
            val densityScale = minOf(screenW / 760f, screenH / 1350f).coerceIn(0.45f, 2.2f)
            cameraZoom * densityScale
        }
    }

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
