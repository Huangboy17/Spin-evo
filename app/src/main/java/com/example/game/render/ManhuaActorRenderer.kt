package com.example.game.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.assets.AssetLoader
import com.example.game.assets.AssetLoader.drawSpriteCentered
import com.example.game.core.CosmeticTier
import com.example.game.core.GameConfig
import com.example.game.core.PlayerExpression
import com.example.game.data.CultivationRealmRegistry
import com.example.game.data.CultivationRealmState
import com.example.game.data.RealmAuraStyle
import com.example.game.systems.ChestEntity
import com.example.game.systems.EnemyAiState
import com.example.game.systems.EnemyCombatRole
import com.example.game.systems.EnemyEntity
import com.example.game.systems.EnemyTier
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Top-Down 2.5D Sprite & Environment Renderer for SPIN EVO Survivor.
 * Uses preloaded AssetLoader ImageBitmaps with grounded rgba(0,0,0,0.35) shadows,
 * seamless camera-tracked floor tiling, directional flipping, and safe shape fallbacks.
 */
object ManhuaActorRenderer {

    val InkBlack = Color(0xFF0A0B0F)

    /** Grounded elliptical drop shadow: rgba(0, 0, 0, 0.35). */
    val DropShadowColor = Color(0x59000000)

    val StoneBaseVoid = Color(0xFF1F1C1A)
    private val StoneMortar = Color(0xFF161312)
    private val StoneBevelHighlight = Color(0xFF3E3833)
    private val StoneTiles = arrayOf(
        Color(0xFF2D2926),
        Color(0xFF322D29),
        Color(0xFF292523),
        Color(0xFF35302B)
    )

    // Pre-allocated ColorFilters (zero per-frame GC allocation at 60 FPS)
    private val HitFlashFilter = ColorFilter.tint(Color(0xBBFFFFFF), BlendMode.SrcAtop)
    private val SlowTintFilter = ColorFilter.tint(Color(0x6638BDF8), BlendMode.SrcAtop)
    private val FreezeTintFilter = ColorFilter.tint(Color(0x997DD3FC), BlendMode.SrcAtop)

    /**
     * Renders seamless infinite tiled floor (/assets/map_floor.png) aligned to camera world coordinates.
     * Falls back cleanly to procedural ancient flagstones if map_floor.png is missing.
     */
    fun DrawScope.drawAncientStoneCourtyard(
        camX: Float,
        camY: Float,
        halfW: Float,
        halfH: Float,
        floorKey: String = AssetLoader.KEY_MAP_FLOOR
    ) {
        val floorImg = AssetLoader.get(floorKey) ?: AssetLoader.get(AssetLoader.KEY_MAP_FLOOR)
        if (floorImg != null) {
            val tileSize = 320
            val tileSizeF = tileSize.toFloat()
            val startCol = floor((camX - halfW) / tileSizeF).toInt()
            val endCol = floor((camX + halfW) / tileSizeF).toInt() + 1
            val startRow = floor((camY - halfH) / tileSizeF).toInt()
            val endRow = floor((camY + halfH) / tileSizeF).toInt() + 1
            val dstSize = IntSize(tileSize + 1, tileSize + 1) // +1px overlap eliminates subpixel tile seams

            for (row in startRow..endRow) {
                val ty = row * tileSize
                for (col in startCol..endCol) {
                    val tx = col * tileSize
                    drawImage(
                        image = floorImg,
                        dstOffset = IntOffset(tx, ty),
                        dstSize = dstSize,
                        filterQuality = FilterQuality.Low
                    )
                }
            }
            return
        }

        // Safe procedural fallback if map_floor.png is unavailable
        val minX = (camX - halfW).coerceAtLeast(0f)
        val maxX = (camX + halfW).coerceAtMost(GameConfig.ARENA_WIDTH)
        val minY = (camY - halfH).coerceAtLeast(0f)
        val maxY = (camY + halfH).coerceAtMost(GameConfig.ARENA_HEIGHT)

        drawRect(
            color = StoneMortar,
            topLeft = Offset(minX, minY),
            size = Size((maxX - minX).coerceAtLeast(0f), (maxY - minY).coerceAtLeast(0f))
        )

        val tileW = 148f
        val tileH = 104f
        val gap = 3.5f
        val startRow = floor(minY / tileH).toInt().coerceAtLeast(0)
        val endRow = floor(maxY / tileH).toInt().coerceAtMost((GameConfig.ARENA_HEIGHT / tileH).toInt())

        for (row in startRow..endRow) {
            val stagger = if (row % 2 == 0) 0f else tileW * 0.5f
            val startCol = floor((minX - stagger) / tileW).toInt() - 1
            val endCol = floor((maxX - stagger) / tileW).toInt() + 1
            val y0 = row * tileH
            val y1 = (y0 + tileH).coerceAtMost(GameConfig.ARENA_HEIGHT)
            val h = y1 - y0 - gap
            if (h <= 2f) continue

            for (col in startCol..endCol) {
                val rawX0 = col * tileW + stagger
                val x0 = rawX0.coerceAtLeast(0f)
                val x1 = (rawX0 + tileW).coerceAtMost(GameConfig.ARENA_WIDTH)
                val w = x1 - x0 - gap
                if (w <= 2f) continue
                val hash = ((col * 73856093) xor (row * 19349663)) and 0x7FFFFFFF
                drawRect(StoneTiles[hash % StoneTiles.size], Offset(x0 + gap * 0.5f, y0 + gap * 0.5f), Size(w, h))
                drawLine(StoneBevelHighlight.copy(alpha = 0.28f), Offset(x0 + gap, y0 + gap + 1f), Offset(x0 + w - gap * 0.5f, y0 + gap + 1f), strokeWidth = 1.6f)
            }
        }
    }

    fun DrawScope.drawArenaBoundary(timeSec: Float) {
        val p = GameConfig.ARENA_PADDING * 0.45f
        val w = GameConfig.ARENA_WIDTH - p * 2f
        val h = GameConfig.ARENA_HEIGHT - p * 2f
        val pulse = 0.65f + 0.35f * sin(timeSec * 2.5f)
        drawRect(
            color = InkBlack,
            topLeft = Offset(p, p),
            size = Size(w, h),
            style = Stroke(width = 14f)
        )
        drawRect(
            color = Color(0xFFB45309).copy(alpha = 0.85f),
            topLeft = Offset(p, p),
            size = Size(w, h),
            style = Stroke(width = 6f)
        )
        drawRect(
            color = NeonGold.copy(alpha = 0.55f * pulse),
            topLeft = Offset(p + 10f, p + 10f),
            size = Size(w - 20f, h - 20f),
            style = Stroke(width = 2.4f)
        )
    }

    /**
     * Renders the Hero using /assets/hero.png (idle) & /assets/hero_walk.png (alternating when moving + bounce).
     * Original sprite faces RIGHT -> automatically flipped horizontally when facing LEFT.
     */
    fun DrawScope.drawManhuaHero(
        center: Offset,
        bodyRadius: Float,
        facingAngleRad: Float,
        moveAnimPhase: Float,
        cosmetic: CosmeticTier,
        expression: PlayerExpression,
        hitFlash: Boolean,
        invulnFlash: Boolean,
        levelUpGlow: Float,
        hpRatio: Float?,
        timeSec: Float,
        realm: CultivationRealmState = CultivationRealmRegistry.forLevel(cosmetic.requiredLevel),
        isMoving: Boolean = false,
        reviveAuraTimer: Float = 0f,
        skinIdleKey: String = AssetLoader.KEY_HERO,
        skinWalkKey: String = AssetLoader.KEY_HERO_WALK
    ) {
        val alpha = if (invulnFlash && ((timeSec * 20f).toInt() % 2 == 0)) 0.55f else 1f
        // Original hero sprite faces RIGHT; flip horizontally when moving/facing LEFT
        val flipX = cos(facingAngleRad) < -0.05f
        val u = bodyRadius * 1.12f
        val spriteSize = bodyRadius * 3.45f
        val walkBounce = if (isMoving) abs(sin(moveAnimPhase * 1.15f)) * 6.5f else sin(timeSec * 2.6f) * 1.6f
        val footY = center.y + spriteSize * 0.38f

        val dynamicPrimary = if (realm.auraStyle == RealmAuraStyle.RAINBOW_PRISM) {
            CultivationRealmRegistry.rainbowColor(timeSec, 0f)
        } else {
            realm.primaryAuraColor
        }
        val dynamicSecondary = if (realm.auraStyle == RealmAuraStyle.RAINBOW_PRISM) {
            CultivationRealmRegistry.rainbowColor(timeSec, 2.1f)
        } else {
            realm.secondaryAuraColor
        }

        // 1. Grounded Elliptical Drop Shadow rgba(0,0,0,0.35)
        drawOval(
            color = DropShadowColor,
            topLeft = Offset(center.x - spriteSize * 0.34f, footY - spriteSize * 0.11f),
            size = Size(spriteSize * 0.68f, spriteSize * 0.22f)
        )

        // 2. Realm Spirit Array Ring beneath feet (subtle 2.5D perspective glow)
        val arrayR = u * (if (realm.level >= 21) 1.52f else 1.24f)
        if (levelUpGlow > 0f || realm.level >= 11) {
            withTransform({
                translate(left = center.x, top = footY - 2f)
                scale(scaleX = 1f, scaleY = 0.54f, pivot = Offset.Zero)
                rotate(degrees = (timeSec * 38f) % 360f, pivot = Offset.Zero)
            }) {
                drawCircle(
                    color = dynamicPrimary.copy(alpha = (if (levelUpGlow > 0f) 0.72f else 0.44f) * alpha),
                    radius = arrayR,
                    center = Offset.Zero,
                    style = Stroke(width = 2.6f)
                )
            }
        }

        // 2.5 Revive Tụ Linh Trận Pháp & 2-Second Invulnerability Shield Aura
        if (reviveAuraTimer > 0f) {
            val reviveAlpha = (reviveAuraTimer / GameConfig.REVIVE_INVULN_SEC).coerceIn(0.25f, 1f)
            val formationR = u * 2.35f
            withTransform({
                translate(left = center.x, top = footY - 2f)
                scale(scaleX = 1f, scaleY = 0.54f, pivot = Offset.Zero)
                rotate(degrees = (timeSec * 110f) % 360f, pivot = Offset.Zero)
            }) {
                drawCircle(
                    color = NeonGold.copy(alpha = 0.22f * reviveAlpha),
                    radius = formationR,
                    center = Offset.Zero
                )
                drawCircle(
                    color = NeonGold.copy(alpha = 0.92f * reviveAlpha),
                    radius = formationR,
                    center = Offset.Zero,
                    style = Stroke(width = 3.8f)
                )
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = 0.85f * reviveAlpha),
                    radius = formationR * 0.74f,
                    center = Offset.Zero,
                    style = Stroke(width = 2.6f)
                )
                for (i in 0 until 6) {
                    val a = i * (2f * PI.toFloat() / 6f)
                    drawLine(
                        color = NeonGold.copy(alpha = 0.72f * reviveAlpha),
                        start = Offset(cos(a) * formationR * 0.74f, sin(a) * formationR * 0.74f),
                        end = Offset(cos(a) * formationR, sin(a) * formationR),
                        strokeWidth = 2.4f
                    )
                }
            }
            // Converging spirit orbs circling hero during invulnerability
            for (i in 0 until 6) {
                val a = timeSec * 5.8f + i * (2f * PI.toFloat() / 6f)
                val pull = 0.72f + 0.28f * sin(timeSec * 9f + i)
                val ox = center.x + cos(a) * (u * 1.85f * pull)
                val oy = center.y + sin(a) * (u * 1.45f * pull) - 6f
                drawCircle(Color(0xFF38BDF8).copy(alpha = 0.75f * reviveAlpha), radius = 4.6f, center = Offset(ox, oy))
                drawCircle(Color.White.copy(alpha = 0.9f * reviveAlpha), radius = 2.2f, center = Offset(ox, oy))
            }
            // Visible invulnerability bubble around hero
            drawCircle(
                color = Color(0xFF67E8F9).copy(alpha = 0.55f * reviveAlpha),
                radius = spriteSize * 0.56f,
                center = Offset(center.x, center.y - walkBounce),
                style = Stroke(width = 3.0f)
            )
        }

        // 3. Hero Sprite (respects equipped cosmetic skin + alternating walk frame when moving!)
        val hasWalkVariant = skinWalkKey != skinIdleKey && AssetLoader.get(skinWalkKey) != null
        val useWalkFrame = isMoving && hasWalkVariant && (((moveAnimPhase * 0.85f).toInt() and 1) == 1)
        val resolvedIdleKey = if (AssetLoader.get(skinIdleKey) != null) skinIdleKey else AssetLoader.KEY_HERO
        val heroKey = if (useWalkFrame) skinWalkKey else resolvedIdleKey

        drawSpriteCentered(
            key = heroKey,
            center = Offset(center.x, center.y - walkBounce),
            widthPx = spriteSize,
            heightPx = spriteSize,
            flipX = flipX,
            alpha = alpha,
            colorFilter = if (hitFlash) HitFlashFilter else null,
            fallbackColor = dynamicPrimary,
            fallbackCircle = true
        )

        // 4. Độ Kiếp (Lv 91+) & Higher Realms: Crackling Mini Lightning Arcs
        if (realm.hasLightningSparks) {
            val sparkCount = if (realm.level >= 301) 4 else 3
            val sparkCol = when (realm.auraStyle) {
                RealmAuraStyle.BLACK_HOLE_GOLD -> NeonGold
                RealmAuraStyle.RAINBOW_PRISM -> dynamicSecondary
                else -> Color(0xFF67E8F9)
            }
            for (i in 0 until sparkCount) {
                val baseA = timeSec * 5.2f + i * (2f * PI.toFloat() / sparkCount)
                val r1 = u * 1.15f
                val r2 = u * 1.62f
                val p1 = Offset(center.x + cos(baseA) * r1, center.y + sin(baseA) * r1 * 0.82f)
                val midA = baseA + 0.24f * sin(timeSec * 19f + i * 3.1f)
                val pm = Offset(center.x + cos(midA) * ((r1 + r2) * 0.5f), center.y + sin(midA) * ((r1 + r2) * 0.42f))
                val p2 = Offset(center.x + cos(baseA + 0.34f) * r2, center.y + sin(baseA + 0.34f) * r2 * 0.82f)
                val arc = Path().apply {
                    moveTo(p1.x, p1.y)
                    lineTo(pm.x, pm.y)
                    lineTo(p2.x, p2.y)
                }
                drawPath(arc, InkBlack.copy(alpha = 0.85f), style = Stroke(width = 4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(arc, sparkCol, style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        // 5. Compact HP Bar directly below Hero's feet
        if (hpRatio != null) {
            val barW = u * 2.2f
            val barH = 7.5f
            val bx = center.x - barW * 0.5f
            val by = footY + 10f
            drawRoundRect(InkBlack, Offset(bx - 2f, by - 2f), Size(barW + 4f, barH + 4f), CornerRadius(4f, 4f))
            drawRoundRect(Color(0xFF28181D), Offset(bx, by), Size(barW, barH), CornerRadius(3f, 3f))
            val hpCol = when {
                hpRatio > 0.5f -> Color(0xFF22C55E)
                hpRatio > 0.25f -> Color(0xFFF59E0B)
                else -> Color(0xFFFF2B4A)
            }
            drawRoundRect(hpCol, Offset(bx, by), Size((barW * hpRatio.coerceIn(0f, 1f)), barH), CornerRadius(3f, 3f))
        }
    }

    /**
     * Renders all 10 Enemies (5 Normal, 2 Elite at 1.5x scale + warning ring, 3 Bosses at 2.2-2.5x scale).
     * Original enemy sprites face LEFT -> automatically flipped horizontally when moving RIGHT.
     * Zero shadowBlur usage for locked 60 FPS across large hordes.
     */
    fun DrawScope.drawManhuaEnemy(enemy: EnemyEntity, timeSec: Float) {
        val center = Offset(enemy.x, enemy.y)
        val spriteSize = when (enemy.tier) {
            EnemyTier.NORMAL -> 66f
            EnemyTier.ELITE -> 100f  // ~1.5x Normal
            EnemyTier.BOSS -> 156f   // ~2.36x Normal (2.2-2.5x spec)
        }
        val bob = abs(sin(enemy.animPhase)) * (when (enemy.tier) {
            EnemyTier.NORMAL -> 3.2f
            EnemyTier.ELITE -> 4.2f
            EnemyTier.BOSS -> 5.0f
        })
        val footY = center.y + spriteSize * 0.37f

        // 1. Grounded Elliptical Drop Shadow rgba(0,0,0,0.35)
        drawOval(
            color = DropShadowColor,
            topLeft = Offset(center.x - spriteSize * 0.35f, footY - spriteSize * 0.11f),
            size = Size(spriteSize * 0.70f, spriteSize * 0.22f)
        )

        // 2. Elite / Boss Warning Ring under feet (no shadowBlur!)
        if (enemy.tier == EnemyTier.ELITE || enemy.tier == EnemyTier.BOSS) {
            val ringCol = if (enemy.tier == EnemyTier.BOSS) NeonDangerRed else NeonGold
            val ringR = spriteSize * (if (enemy.tier == EnemyTier.BOSS) 0.50f else 0.46f)
            val pulse = 0.72f + 0.28f * sin(timeSec * 8f)
            drawOval(
                color = ringCol.copy(alpha = 0.22f * pulse),
                topLeft = Offset(center.x - ringR, footY - ringR * 0.42f),
                size = Size(ringR * 2f, ringR * 0.84f)
            )
            drawOval(
                color = ringCol.copy(alpha = 0.92f),
                topLeft = Offset(center.x - ringR, footY - ringR * 0.42f),
                size = Size(ringR * 2f, ringR * 0.84f),
                style = Stroke(width = if (enemy.tier == EnemyTier.BOSS) 4.0f else 2.8f)
            )
        }

        val hitFlash = enemy.hitFlashTimer > 0f
        val frozen = enemy.freezeTimer > 0f
        val slowed = enemy.slowTimer > 0f

        val tintFilter = when {
            hitFlash -> HitFlashFilter
            frozen -> FreezeTintFilter
            slowed -> SlowTintFilter
            else -> null
        }

        // Original enemy sprites face LEFT -> flip horizontally when moving RIGHT
        val movingRight = if (abs(enemy.vx) > 2f) enemy.vx > 0f else cos(enemy.facingAngle) > 0.05f

        val fallbackColor = when (enemy.tier) {
            EnemyTier.NORMAL -> Color(0xFFB91C1C)
            EnemyTier.ELITE -> NeonGold
            EnemyTier.BOSS -> NeonDangerRed
        }

        val bodyC = Offset(center.x, center.y - bob)
        drawSpriteCentered(
            key = enemy.spriteKey,
            center = bodyC,
            widthPx = spriteSize,
            heightPx = spriteSize,
            flipX = movingRight,
            colorFilter = tintFilter,
            fallbackColor = fallbackColor,
            fallbackCircle = true
        )

        val u = enemy.radius

        // Status Visuals: Support Haste Buff Ring under feet
        if (enemy.hasteBuffTimer > 0f && enemy.tier != EnemyTier.BOSS) {
            val br = spriteSize * 0.42f
            drawOval(
                color = NeonGold.copy(alpha = 0.72f),
                topLeft = Offset(center.x - br, footY - br * 0.36f),
                size = Size(br * 2f, br * 0.72f),
                style = Stroke(width = 2.2f)
            )
        }

        // Status Visuals: Casting / Charging Aura Indicator (Ranged / Summoner / Support / Controller / Exploder)
        if (enemy.aiState == EnemyAiState.CAST_SKILL ||
            (enemy.aiState == EnemyAiState.ATTACK_PREPARE && enemy.combatRole != EnemyCombatRole.MELEE)
        ) {
            val castCol = when (enemy.combatRole) {
                EnemyCombatRole.SUMMONER -> Color(0xFFC084FC)
                EnemyCombatRole.SUPPORT -> NeonGold
                EnemyCombatRole.POISON_DENIAL -> Color(0xFF4ADE80)
                EnemyCombatRole.CONTROLLER -> Color(0xFF38BDF8)
                EnemyCombatRole.EXPLODER, EnemyCombatRole.CHARGER -> Color(0xFFFF5E1A)
                else -> Color(0xFFFFD43B)
            }
            val pulseR = spriteSize * (0.48f + 0.08f * sin(timeSec * 14f))
            drawCircle(
                color = castCol.copy(alpha = 0.75f),
                radius = pulseR,
                center = bodyC,
                style = Stroke(width = 2.6f)
            )
        }

        // Status Visuals: Protective Shield Aura (Shielder/Support role)
        if (enemy.shieldTimer > 0f) {
            drawCircle(
                color = Color(0x5538BDF8),
                radius = spriteSize * 0.46f,
                center = bodyC
            )
            drawCircle(
                color = Color(0xFF38BDF8),
                radius = spriteSize * 0.46f,
                center = bodyC,
                style = Stroke(width = 2.6f)
            )
        }

        // Status Visuals: Frozen Crystal Outline
        if (frozen) {
            val iceR = spriteSize * 0.42f
            val icePath = Path().apply {
                moveTo(bodyC.x, bodyC.y - iceR)
                lineTo(bodyC.x + iceR * 0.8f, bodyC.y - iceR * 0.2f)
                lineTo(bodyC.x + iceR * 0.65f, bodyC.y + iceR * 0.72f)
                lineTo(bodyC.x - iceR * 0.65f, bodyC.y + iceR * 0.72f)
                lineTo(bodyC.x - iceR * 0.8f, bodyC.y - iceR * 0.2f)
                close()
            }
            drawPath(icePath, color = Color(0x4438BDF8))
            drawPath(icePath, color = Color(0xFFE0F2FE), style = Stroke(width = 2.4f, join = StrokeJoin.Round))
        }

        // Status Visuals: Stunned Lightning Stars above head
        if (enemy.stunTimer > 0f) {
            val sy = bodyC.y - spriteSize * 0.52f
            for (i in 0 until 3) {
                val a = timeSec * 8f + i * (2f * PI.toFloat() / 3f)
                val sx = bodyC.x + cos(a) * (u * 0.65f)
                val oy = sy + sin(a) * (u * 0.18f)
                drawCircle(InkBlack, radius = 6f, center = Offset(sx, oy))
                drawCircle(NeonGold, radius = 4f, center = Offset(sx, oy))
            }
        }

        // Status Visuals: Poisoned Toxic Bubbles
        if (enemy.poisonTimer > 0f) {
            val py = bodyC.y - spriteSize * 0.15f - ((timeSec * 32f + enemy.poolId * 9f) % (spriteSize * 0.45f))
            drawCircle(InkBlack, radius = 5f, center = Offset(bodyC.x + spriteSize * 0.18f, py))
            drawCircle(Color(0xFF4ADE80), radius = 3.4f, center = Offset(bodyC.x + spriteSize * 0.18f, py))
        }

        // Mini HP Bar for damaged Elites and damaged Normals
        if (enemy.tier != EnemyTier.BOSS && (enemy.tier == EnemyTier.ELITE || enemy.hp < enemy.maxHp)) {
            val barW = spriteSize * 0.62f
            val barH = if (enemy.tier == EnemyTier.ELITE) 6.5f else 4.5f
            val bx = center.x - barW * 0.5f
            val by = bodyC.y - spriteSize * 0.54f
            val ratio = (enemy.hp / enemy.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            drawRect(InkBlack, Offset(bx - 1.5f, by - 1.5f), Size(barW + 3f, barH + 3f))
            drawRect(Color(0xFF26161B), Offset(bx, by), Size(barW, barH))
            val fill = if (enemy.tier == EnemyTier.ELITE) NeonGold else Color(0xFFFF4D6D)
            drawRect(fill, Offset(bx, by), Size(barW * ratio, barH))
        }
    }

    /**
     * Renders a closed Golden Treasure Chest on the map using /assets/items/chest_closed.png.
     */
    fun DrawScope.drawTreasureChest(chest: ChestEntity, timeSec: Float) {
        val bobY = sin(chest.bobPhase) * 4.5f
        val cx = chest.x
        val cy = chest.y + bobY
        val pulse = 0.7f + 0.3f * sin(timeSec * 6f)

        // Subtle golden aura behind chest
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(NeonGold.copy(alpha = 0.42f * pulse), Color.Transparent),
                center = Offset(cx, cy),
                radius = 52f
            ),
            radius = 52f,
            center = Offset(cx, cy)
        )

        // Drop shadow
        drawOval(DropShadowColor, Offset(cx - 28f, chest.y + 18f), Size(56f, 17f))

        drawSpriteCentered(
            key = AssetLoader.KEY_CHEST_CLOSED,
            center = Offset(cx, cy),
            widthPx = 64f,
            heightPx = 64f,
            fallbackColor = NeonGold,
            fallbackCircle = false
        )
    }
}
