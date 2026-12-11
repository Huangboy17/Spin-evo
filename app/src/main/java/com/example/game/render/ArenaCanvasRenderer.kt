package com.example.game.render

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.game.assets.AssetLoader
import com.example.game.assets.AssetLoader.drawSpriteCentered
import com.example.game.core.CosmeticTier
import com.example.game.data.WeaponId
import com.example.game.engine.GameEngine
import com.example.game.render.ManhuaActorRenderer.DropShadowColor
import com.example.game.render.ManhuaActorRenderer.InkBlack
import com.example.game.render.ManhuaActorRenderer.StoneBaseVoid
import com.example.game.render.ManhuaActorRenderer.drawAncientStoneCourtyard
import com.example.game.render.ManhuaActorRenderer.drawArenaBoundary
import com.example.game.render.ManhuaActorRenderer.drawManhuaEnemy
import com.example.game.render.ManhuaActorRenderer.drawManhuaHero
import com.example.game.render.ManhuaActorRenderer.drawTreasureChest
import com.example.game.systems.EnemyEntity
import com.example.game.systems.HazardKind
import com.example.game.systems.HazardZoneEntity
import com.example.game.systems.OrbitBladeSnapshot
import com.example.game.systems.ProjectileEntity
import com.example.game.systems.ProjectileKind
import com.example.game.systems.SupportItemEntity
import com.example.game.systems.SupportItemKind
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Top-Down 2.5D Sprite Arena Renderer for SPIN EVO Survivor.
 * Renders seamless tiled floor, all 10 weapons' sprites/trails/hazards/Lv5 God-Tier VFX,
 * Y-sorted enemies & hero, EXP spirit crystals, support pickups (potion/magnet),
 * treasure chests, and crisp outlined damage numbers at locked 60 FPS.
 */
object ArenaCanvasRenderer {

    private val damageStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(8, 9, 12)
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val damageFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    // Reusable Y-sort buffer to avoid per-frame ArrayList allocation
    private val visibleEnemiesBuffer = ArrayList<EnemyEntity>(128)

    fun DrawScope.renderArena(engine: GameEngine, timeSec: Float) {
        val screenW = size.width
        val screenH = size.height
        if (screenW <= 0f || screenH <= 0f) return

        val densityScale = min(screenW / 760f, screenH / 1350f).coerceIn(0.45f, 1.85f)
        val effectiveZoom = engine.cameraZoom * densityScale

        val camX = engine.cameraX + engine.shakeOffsetX
        val camY = engine.cameraY + engine.shakeOffsetY

        // 1. Dark ancient stone void backdrop
        drawRect(color = StoneBaseVoid, size = size)

        val halfWorldW = (screenW * 0.5f) / effectiveZoom + 180f
        val halfWorldH = (screenH * 0.5f) / effectiveZoom + 180f

        withTransform({
            translate(left = screenW * 0.5f, top = screenH * 0.5f)
            scale(scaleX = effectiveZoom, scaleY = effectiveZoom, pivot = Offset.Zero)
            translate(left = -camX, top = -camY)
        }) {
            // 2. Seamless infinite dungeon floor tiles (map_floor / floor_2..5) + subtle mood tint
            drawAncientStoneCourtyard(camX, camY, halfWorldW, halfWorldH, engine.activeDungeon.floorAssetKey)
            if (engine.activeDungeon.floorTintColor.alpha > 0.01f) {
                drawRect(
                    color = engine.activeDungeon.floorTintColor,
                    topLeft = Offset(camX - halfWorldW, camY - halfWorldH),
                    size = Size(halfWorldW * 2f, halfWorldH * 2f)
                )
            }
            drawArenaBoundary(timeSec)

            // 2.5 Telegraphed Danger Zones (Boss AoE & Exploders — forces active dodging!)
            for (dz in engine.pools.dangerZones) {
                if (!dz.active) continue
                val progress = (1f - dz.delay / dz.maxDelay).coerceIn(0f, 1f)
                val c = Offset(dz.x, dz.y)
                drawCircle(dz.color.copy(alpha = 0.14f + 0.18f * progress), radius = dz.radius, center = c)
                drawCircle(dz.color.copy(alpha = 0.36f), radius = dz.radius * progress, center = c)
                drawCircle(dz.color.copy(alpha = 0.90f), radius = dz.radius, center = c, style = Stroke(width = 3.2f))
            }

            // 3. Ground Hazard Zones (Fire Lotus pools, Poison Domains, Sonic Rings)
            for (h in engine.pools.hazards) {
                if (!h.active) continue
                if (h.kind == HazardKind.FIRE_LOTUS_POOL || h.kind == HazardKind.POISON_DOMAIN || h.kind == HazardKind.SONIC_RING) {
                    drawHazardZone(h, timeSec)
                }
            }

            // 4. Shockwave Rings
            for (sw in engine.pools.shockwaves) {
                if (!sw.active) continue
                val alpha = (sw.life / sw.maxLife).coerceIn(0f, 1f)
                val rx = sw.currentRadius
                val ry = sw.currentRadius * 0.72f
                val tl = Offset(sw.x - rx, sw.y - ry)
                val sz = Size(rx * 2f, ry * 2f)
                drawOval(InkBlack.copy(alpha = alpha * 0.7f), tl, sz, style = Stroke(width = sw.strokeWidth * alpha + 5f))
                drawOval(sw.color.copy(alpha = alpha * 0.92f), tl, sz, style = Stroke(width = sw.strokeWidth * alpha + 2f))
            }

            // 5. EXP Spirit Crystals (exp_1, exp_2, exp_3)
            for (g in engine.pools.expGems) {
                if (!g.active) continue
                if (abs(g.x - camX) > halfWorldW || abs(g.y - camY) > halfWorldH) continue
                drawSpiritGem(g.x, g.y, g.expValue, g.radius, g.color, g.pulsePhase)
            }

            // 5.5 Support Items (potion_hp & magnet)
            for (si in engine.pools.supportItems) {
                if (!si.active) continue
                if (abs(si.x - camX) > halfWorldW || abs(si.y - camY) > halfWorldH) continue
                drawSupportItem(si, timeSec)
            }

            // 6. Golden Treasure Chests (chest_closed.png)
            for (chest in engine.pools.chests) {
                if (abs(chest.x - camX) > halfWorldW || abs(chest.y - camY) > halfWorldH) continue
                drawTreasureChest(chest, timeSec)
            }

            // 7. Depth Y-sorted Enemies + Player
            visibleEnemiesBuffer.clear()
            for (e in engine.pools.enemies) {
                if (!e.active) continue
                if (abs(e.x - camX) > halfWorldW + 110f || abs(e.y - camY) > halfWorldH + 110f) continue
                visibleEnemiesBuffer.add(e)
            }
            visibleEnemiesBuffer.sortBy { it.y }

            var playerDrawn = false
            val playerY = engine.player.position.y
            val hpRatio = (engine.stats.currentHp / engine.stats.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val heroRealm = com.example.game.data.CultivationRealmRegistry.forLevel(engine.levelUpManager.level)

            for (e in visibleEnemiesBuffer) {
                if (!playerDrawn && engine.player.isAlive && e.y >= playerY) {
                    drawManhuaHero(
                        center = Offset(engine.player.position.x, engine.player.position.y),
                        bodyRadius = 24f,
                        facingAngleRad = engine.player.facingAngle,
                        moveAnimPhase = engine.player.moveAnimPhase,
                        cosmetic = CosmeticTier.forLevel(engine.levelUpManager.level),
                        expression = engine.player.expression,
                        hitFlash = engine.player.hitFlashTimer > 0f,
                        invulnFlash = engine.player.invulnTimer > 0f,
                        levelUpGlow = engine.player.levelUpGlowTimer,
                        hpRatio = hpRatio,
                        timeSec = timeSec,
                        realm = heroRealm,
                        isMoving = engine.player.isMoving
                    )
                    playerDrawn = true
                }
                drawManhuaEnemy(e, timeSec)
            }
            if (!playerDrawn && engine.player.isAlive) {
                drawManhuaHero(
                    center = Offset(engine.player.position.x, engine.player.position.y),
                    bodyRadius = 24f,
                    facingAngleRad = engine.player.facingAngle,
                    moveAnimPhase = engine.player.moveAnimPhase,
                    cosmetic = CosmeticTier.forLevel(engine.levelUpManager.level),
                    expression = engine.player.expression,
                    hitFlash = engine.player.hitFlashTimer > 0f,
                    invulnFlash = engine.player.invulnTimer > 0f,
                    levelUpGlow = engine.player.levelUpGlowTimer,
                    hpRatio = hpRatio,
                    timeSec = timeSec,
                    realm = heroRealm,
                    isMoving = engine.player.isMoving
                )
            }

            // 8. Orbiting Bát Quái Luân / Lv5 Thái Cực Vô Cực Luân (wp_chakram / wp_chakram_evo)
            for (blade in engine.pools.activeOrbitBlades) {
                drawBaguaOrbitBlade(blade)
            }

            // 9. Upper-layer Hazards (Cleave Arcs & Sky Lightning Bolts)
            for (h in engine.pools.hazards) {
                if (!h.active) continue
                if (h.kind == HazardKind.CLEAVE_ARC || h.kind == HazardKind.LIGHTNING_STRIKE) {
                    drawHazardZone(h, timeSec)
                }
            }

            // 10. All Active Projectiles with Real Weapon Sprites & Motion Trails
            for (p in engine.pools.projectiles) {
                if (!p.active) continue
                if (abs(p.x - camX) > halfWorldW + 120f || abs(p.y - camY) > halfWorldH + 120f) continue
                drawProjectileWithTrail(p)
            }

            // 10.5 Enemy / Boss Projectiles
            for (ep in engine.pools.enemyProjectiles) {
                if (!ep.active) continue
                if (abs(ep.x - camX) > halfWorldW + 60f || abs(ep.y - camY) > halfWorldH + 60f) continue
                val ec = Offset(ep.x, ep.y)
                drawCircle(InkBlack, radius = ep.radius + 2.5f, center = ec)
                drawCircle(ep.color, radius = ep.radius, center = ec)
                drawCircle(Color.White.copy(alpha = 0.85f), radius = ep.radius * 0.42f, center = ec)
            }

            // 11. Sharp Cel-Shaded Sparks
            for (p in engine.pools.particles) {
                if (!p.active) continue
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                val speed = hypot(p.vx, p.vy)
                if (speed > 40f) {
                    val angle = atan2(p.vy, p.vx)
                    val len = (p.radius * 3.0f * alpha).coerceAtLeast(4f)
                    val tail = Offset(p.x - cos(angle) * len, p.y - sin(angle) * len)
                    val head = Offset(p.x + cos(angle) * len * 0.4f, p.y + sin(angle) * len * 0.4f)
                    drawLine(InkBlack.copy(alpha = alpha * 0.85f), tail, head, strokeWidth = p.radius * 1.5f + 2.5f, cap = StrokeCap.Round)
                    drawLine(p.color.copy(alpha = alpha), tail, head, strokeWidth = p.radius * 1.15f, cap = StrokeCap.Round)
                } else {
                    val r = p.radius * alpha
                    drawCircle(InkBlack.copy(alpha = alpha * 0.8f), radius = r + 1.5f, center = Offset(p.x, p.y))
                    drawCircle(p.color.copy(alpha = alpha), radius = r, center = Offset(p.x, p.y))
                }
            }

            // 12. Crisp Bold Black-Outlined Damage Numbers
            val nativeCanvas = drawContext.canvas.nativeCanvas
            for (ft in engine.pools.floatingTexts) {
                if (!ft.active) continue
                val alpha = (ft.life / ft.maxLife).coerceIn(0f, 1f)
                val alphaInt = (alpha * 255f).toInt().coerceIn(0, 255)
                val fontSize = (28f * ft.scale).coerceIn(22f, 44f)

                damageStrokePaint.textSize = fontSize
                damageStrokePaint.strokeWidth = (fontSize * 0.24f).coerceAtLeast(5.5f)
                damageStrokePaint.alpha = alphaInt

                damageFillPaint.textSize = fontSize
                damageFillPaint.color = ft.color.toArgb()
                damageFillPaint.alpha = alphaInt

                nativeCanvas.drawText(ft.text, ft.x, ft.y, damageStrokePaint)
                nativeCanvas.drawText(ft.text, ft.x, ft.y, damageFillPaint)
            }
        }

        // 13. Screen-Edge Direction Indicators for Off-Screen Chests & Boss
        drawOffscreenPointers(engine, camX, camY, effectiveZoom, screenW, screenH)
    }

    private fun DrawScope.drawSpiritGem(
        x: Float,
        y: Float,
        expValue: Int,
        radius: Float,
        color: Color,
        phase: Float
    ) {
        val bob = sin(phase) * 2.5f
        val cy = y + bob
        val spriteSize = when {
            expValue >= 60 -> 34f
            expValue >= 22 -> 28f
            else -> 22f
        }
        drawOval(
            color = DropShadowColor,
            topLeft = Offset(x - spriteSize * 0.34f, y + spriteSize * 0.28f),
            size = Size(spriteSize * 0.68f, spriteSize * 0.24f)
        )
        drawSpriteCentered(
            key = AssetLoader.expGemKey(expValue),
            center = Offset(x, cy),
            widthPx = spriteSize,
            heightPx = spriteSize,
            fallbackColor = color,
            fallbackCircle = true
        )
    }

    private fun DrawScope.drawSupportItem(item: SupportItemEntity, timeSec: Float) {
        val bob = sin(item.bobPhase) * 4f
        val cx = item.x
        val cy = item.y + bob
        val pulse = 0.72f + 0.28f * sin(timeSec * 6.5f)
        val (key, glowCol) = when (item.kind) {
            SupportItemKind.POTION_HP -> AssetLoader.KEY_POTION_HP to Color(0xFFFF4D6D)
            SupportItemKind.MAGNET -> AssetLoader.KEY_MAGNET to NeonCyan
            SupportItemKind.LINH_THACH_DROP -> AssetLoader.KEY_CURRENCY_LINH_THACH to Color(0xFF38BDF8)
        }

        drawCircle(
            color = glowCol.copy(alpha = 0.24f * pulse),
            radius = 28f,
            center = Offset(cx, cy)
        )
        drawOval(
            color = DropShadowColor,
            topLeft = Offset(cx - 18f, item.y + 15f),
            size = Size(36f, 12f)
        )
        drawSpriteCentered(
            key = key,
            center = Offset(cx, cy),
            widthPx = 44f,
            heightPx = 44f,
            fallbackColor = glowCol,
            fallbackCircle = true
        )
    }

    private fun DrawScope.drawBaguaOrbitBlade(blade: OrbitBladeSnapshot) {
        val c = Offset(blade.x, blade.y)
        val spriteSize = if (blade.evolved) blade.radius * 2.65f else blade.radius * 2.25f

        // Subtle aura glow (stronger on Lv5 God-Tier)
        drawCircle(
            color = blade.color.copy(alpha = if (blade.evolved) 0.34f else 0.20f),
            radius = spriteSize * 0.56f,
            center = c
        )
        drawSpriteCentered(
            key = AssetLoader.weaponKey(WeaponId.BAT_QUAI_LUAN, blade.evolved),
            center = c,
            widthPx = spriteSize,
            heightPx = spriteSize,
            rotationDeg = blade.spinDeg,
            fallbackColor = blade.color,
            fallbackCircle = true
        )
    }

    private fun DrawScope.drawHazardZone(h: HazardZoneEntity, timeSec: Float) {
        val alpha = (h.life / h.maxLife).coerceIn(0f, 1f)
        val c = Offset(h.x, h.y)

        when (h.kind) {
            HazardKind.FIRE_LOTUS_POOL -> {
                val r = h.currentRadius
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xCCFF6B1A), Color(0x66FF2442), Color.Transparent),
                        center = c,
                        radius = r
                    ),
                    topLeft = Offset(c.x - r, c.y - r * 0.72f),
                    size = Size(r * 2f, r * 1.44f)
                )
                drawOval(
                    color = h.color.copy(alpha = alpha * 0.85f),
                    topLeft = Offset(c.x - r, c.y - r * 0.72f),
                    size = Size(r * 2f, r * 1.44f),
                    style = Stroke(width = if (h.evolved) 4.5f else 2.8f)
                )
                val petals = if (h.evolved) 8 else 4
                for (i in 0 until petals) {
                    val a = timeSec * 1.8f + i * (2f * PI.toFloat() / petals)
                    val px = c.x + cos(a) * r * 0.58f
                    val py = c.y + sin(a) * r * 0.42f
                    drawCircle(Color(0xFFFFD43B).copy(alpha = alpha * 0.85f), radius = if (h.evolved) 12f else 7f, center = Offset(px, py))
                }
            }

            HazardKind.POISON_DOMAIN -> {
                val r = h.currentRadius
                val core = if (h.evolved) Color(0x999333EA) else Color(0x8822C55E)
                val edge = if (h.evolved) Color(0xCC4ADE80) else Color(0xBB16A34A)
                drawOval(
                    brush = Brush.radialGradient(listOf(core, edge.copy(alpha = 0.25f), Color.Transparent), center = c, radius = r),
                    topLeft = Offset(c.x - r, c.y - r * 0.74f),
                    size = Size(r * 2f, r * 1.48f)
                )
                drawOval(
                    color = InkBlack.copy(alpha = alpha * 0.65f),
                    topLeft = Offset(c.x - r, c.y - r * 0.74f),
                    size = Size(r * 2f, r * 1.48f),
                    style = Stroke(width = 4.5f)
                )
                drawOval(
                    color = edge.copy(alpha = alpha * 0.9f),
                    topLeft = Offset(c.x - r, c.y - r * 0.74f),
                    size = Size(r * 2f, r * 1.48f),
                    style = Stroke(width = 2.6f)
                )
            }

            HazardKind.SONIC_RING -> {
                val r = h.currentRadius
                val tl = Offset(c.x - r, c.y - r * 0.78f)
                val sz = Size(r * 2f, r * 1.56f)
                drawOval(InkBlack.copy(alpha = alpha * 0.8f), tl, sz, style = Stroke(width = if (h.evolved) 11f else 7f))
                drawOval(h.color.copy(alpha = alpha * 0.95f), tl, sz, style = Stroke(width = if (h.evolved) 6.5f else 4f))
                drawOval(Color.White.copy(alpha = alpha * 0.75f), tl, sz, style = Stroke(width = 2f))
                // Thất Huyền Cầm resonance emblem at pulse origin
                if (alpha > 0.35f) {
                    val guqinSize = if (h.evolved) 68f else 50f
                    drawSpriteCentered(
                        key = AssetLoader.weaponKey(WeaponId.THAT_HUYEN_CAM, h.evolved),
                        center = Offset(c.x, c.y - 24f),
                        widthPx = guqinSize,
                        heightPx = guqinSize,
                        alpha = alpha * 0.85f,
                        fallbackColor = h.color
                    )
                }
            }

            HazardKind.CLEAVE_ARC -> {
                val r = h.currentRadius
                val sweep = if (h.evolved) 360f else 128f
                val startDeg = (h.angleRad * 180f / PI.toFloat()) - sweep * 0.5f
                val tl = Offset(c.x - r, c.y - r)
                val sz = Size(r * 2f, r * 2f)
                drawArc(InkBlack.copy(alpha = alpha * 0.88f), startDeg, sweep, false, tl, sz, style = Stroke(width = if (h.evolved) 32f else 22f, cap = StrokeCap.Round))
                drawArc(h.color.copy(alpha = alpha * 0.95f), startDeg, sweep, false, tl, sz, style = Stroke(width = if (h.evolved) 22f else 15f, cap = StrokeCap.Round))
                drawArc(Color.White.copy(alpha = alpha * 0.9f), startDeg, sweep, false, tl, sz, style = Stroke(width = if (h.evolved) 8f else 5f, cap = StrokeCap.Round))

                // Swinging Huyền Thiết Đao / Bá Vương Trảm blade sprite riding the slash wave
                val progress = 1f - alpha
                val bladeAngleRad = h.angleRad + ((progress - 0.5f) * (if (h.evolved) 2f * PI.toFloat() else 2.1f))
                val bx = c.x + cos(bladeAngleRad) * (r * 0.72f)
                val by = c.y + sin(bladeAngleRad) * (r * 0.72f)
                val bladeSize = if (h.evolved) 96f else 72f
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.HUYEN_THIET_DAO, h.evolved),
                    center = Offset(bx, by),
                    widthPx = bladeSize,
                    heightPx = bladeSize,
                    rotationDeg = (bladeAngleRad * 180f / PI.toFloat()) + 90f,
                    alpha = alpha.coerceIn(0.25f, 1f),
                    fallbackColor = h.color
                )
            }

            HazardKind.LIGHTNING_STRIKE -> {
                val topY = h.y - 420f
                val bolt = Path().apply {
                    moveTo(h.x - 16f, topY)
                    lineTo(h.x + 22f, topY + 115f)
                    lineTo(h.x - 18f, topY + 230f)
                    lineTo(h.x + 14f, topY + 335f)
                    lineTo(h.x, h.y)
                }
                val mainW = if (h.evolved) 16f else 10f
                drawPath(bolt, InkBlack.copy(alpha = alpha * 0.9f), style = Stroke(width = mainW + 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(bolt, h.color.copy(alpha = alpha), style = Stroke(width = mainW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(bolt, Color.White.copy(alpha = alpha), style = Stroke(width = mainW * 0.42f, cap = StrokeCap.Round, join = StrokeJoin.Round))

                // Ngũ Lôi Chú / Cửu Thiên Thần Lôi sprite at strike impact
                val thunderSize = if (h.evolved) 88f else 62f
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.NGU_LOI_CHU, h.evolved),
                    center = Offset(h.x, h.y - 16f),
                    widthPx = thunderSize,
                    heightPx = thunderSize,
                    alpha = alpha,
                    fallbackColor = h.color
                )

                // Lv5 Chain Lightning arc to secondary enemy
                if (h.hasChainArc) {
                    val midX = (h.x + h.secondaryX) * 0.5f + 18f
                    val midY = (h.y + h.secondaryY) * 0.5f - 18f
                    val arc = Path().apply {
                        moveTo(h.x, h.y)
                        lineTo(midX, midY)
                        lineTo(h.secondaryX, h.secondaryY)
                    }
                    drawPath(arc, InkBlack.copy(alpha = alpha), style = Stroke(width = 11f, cap = StrokeCap.Round))
                    drawPath(arc, NeonGold.copy(alpha = alpha), style = Stroke(width = 6.5f, cap = StrokeCap.Round))
                    drawPath(arc, Color.White.copy(alpha = alpha), style = Stroke(width = 2.5f, cap = StrokeCap.Round))
                }
            }
        }
    }

    private fun DrawScope.drawProjectileWithTrail(p: ProjectileEntity) {
        // Sweeping motion trail (enhanced brightness & width on Lv5 God-Tier Evolution!)
        val trailSize = p.trail.size
        if (trailSize >= 2) {
            val trailBoost = if (p.evolved) 1.45f else 1.0f
            var prev = p.trail.first()
            var idx = 0
            for (pt in p.trail) {
                if (idx > 0) {
                    val frac = idx.toFloat() / trailSize
                    val a = Offset(prev.x, prev.y)
                    val b = Offset(pt.x, pt.y)
                    val w = (p.radius * 0.85f * frac * trailBoost).coerceAtLeast(3f)
                    drawLine(InkBlack.copy(alpha = frac * 0.50f), a, b, strokeWidth = w + 3.2f, cap = StrokeCap.Round)
                    drawLine(p.color.copy(alpha = frac * (if (p.evolved) 0.95f else 0.78f)), a, b, strokeWidth = w, cap = StrokeCap.Round)
                }
                prev = pt
                idx++
            }
        }

        val c = Offset(p.x, p.y)
        val travelDeg = atan2(p.vy, p.vx) * 180f / PI.toFloat()
        val evoScale = if (p.evolved) 1.35f else 1.0f

        // Subtle Lv5 God-Tier halo behind evolved projectiles
        if (p.evolved) {
            drawCircle(
                color = p.color.copy(alpha = 0.28f),
                radius = p.radius * 1.45f,
                center = c
            )
        }

        when (p.kind) {
            // wp_sword & wp_needle point straight UP -> rotate by atan2(vy, vx) + PI/2
            ProjectileKind.FLYING_SWORD -> {
                val sz = (56f * evoScale)
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.THANH_PHONG_KIEM, p.evolved),
                    center = c,
                    widthPx = sz,
                    heightPx = sz,
                    rotationDeg = travelDeg + 90f,
                    fallbackColor = p.color,
                    fallbackCircle = false
                )
            }

            ProjectileKind.FROST_NEEDLE, ProjectileKind.ICE_SHARD -> {
                val baseSz = if (p.kind == ProjectileKind.ICE_SHARD) 34f else 50f
                val sz = baseSz * evoScale
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.BANG_PHACH_CHAM, p.evolved),
                    center = c,
                    widthPx = sz,
                    heightPx = sz,
                    rotationDeg = travelDeg + 90f,
                    fallbackColor = p.color,
                    fallbackCircle = false
                )
            }

            // wp_shuriken & wp_axe spin continuously around sprite center
            ProjectileKind.PEACOCK_FEATHER -> {
                val sz = 44f * evoScale
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.KHONG_TUOC_LINH, p.evolved),
                    center = c,
                    widthPx = sz,
                    heightPx = sz,
                    rotationDeg = p.spinAngleDeg * 1.6f,
                    fallbackColor = p.color,
                    fallbackCircle = true
                )
            }

            ProjectileKind.BOOMERANG_AXE -> {
                val sz = (p.radius.coerceIn(26f, 54f) * 2.1f) * (if (p.evolved) 1.22f else 1.0f)
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.THIEN_CANG_PHU, p.evolved),
                    center = c,
                    widthPx = sz,
                    heightPx = sz,
                    rotationDeg = p.spinAngleDeg,
                    fallbackColor = p.color,
                    fallbackCircle = true
                )
            }

            ProjectileKind.FIRE_TALISMAN -> {
                val sz = 48f * evoScale
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.LIET_HOA_PHU, p.evolved),
                    center = c,
                    widthPx = sz,
                    heightPx = sz,
                    rotationDeg = p.spinAngleDeg,
                    fallbackColor = p.color,
                    fallbackCircle = false
                )
            }

            ProjectileKind.POISON_GOURD -> {
                val sz = 46f * evoScale
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.VAN_DOC_HO_LO, p.evolved),
                    center = c,
                    widthPx = sz,
                    heightPx = sz,
                    rotationDeg = p.spinAngleDeg,
                    fallbackColor = p.color,
                    fallbackCircle = true
                )
            }
        }
    }

    private fun DrawScope.drawOffscreenPointers(
        engine: GameEngine,
        camX: Float,
        camY: Float,
        zoom: Float,
        screenW: Float,
        screenH: Float
    ) {
        val margin = 52f
        val halfScreenW = screenW * 0.5f
        val halfScreenH = screenH * 0.5f

        fun drawArrowIfOffscreen(wx: Float, wy: Float, color: Color) {
            val sx = halfScreenW + (wx - camX) * zoom
            val sy = halfScreenH + (wy - camY) * zoom
            if (sx in 24f..(screenW - 24f) && sy in 24f..(screenH - 24f)) return
            val ang = atan2(wy - camY, wx - camX)
            val px = (halfScreenW + cos(ang) * (halfScreenW - margin)).coerceIn(margin, screenW - margin)
            val py = (halfScreenH + sin(ang) * (halfScreenH - margin * 2.2f)).coerceIn(margin * 2.2f, screenH - margin * 2.4f)
            rotate(degrees = ang * 180f / PI.toFloat(), pivot = Offset(px, py)) {
                val arrow = Path().apply {
                    moveTo(px + 14f, py)
                    lineTo(px - 10f, py - 10f)
                    lineTo(px - 5f, py)
                    lineTo(px - 10f, py + 10f)
                    close()
                }
                drawPath(arrow, InkBlack, style = Stroke(width = 5f, join = StrokeJoin.Round))
                drawPath(arrow, color)
            }
        }

        for (chest in engine.pools.chests) {
            drawArrowIfOffscreen(chest.x, chest.y, NeonGold)
        }
        engine.pools.activeBoss()?.let { boss ->
            drawArrowIfOffscreen(boss.x, boss.y, NeonDangerRed)
        }
    }

    /**
     * Reusable weapon sprite renderer for MainMenu preview & Collection cards.
     */
    fun DrawScope.drawWeaponEmblem(
        weaponId: WeaponId,
        evolved: Boolean,
        center: Offset,
        sizePx: Float,
        angleDeg: Float = 0f
    ) {
        val data = com.example.game.data.WeaponRegistry.get(weaponId)
        val col = if (evolved) data.evolvedColor else data.primaryColor
        drawSpriteCentered(
            key = AssetLoader.weaponKey(weaponId, evolved),
            center = center,
            widthPx = sizePx,
            heightPx = sizePx,
            rotationDeg = angleDeg,
            fallbackColor = col,
            fallbackCircle = true
        )
    }
}
