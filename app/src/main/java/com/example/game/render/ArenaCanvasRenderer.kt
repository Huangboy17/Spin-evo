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
 * Top-Down 2.5D Modern Manhua Xianxia Arena Renderer for SPIN EVO Survivor.
 * Renders courtyard, all 10 weapons' projectiles/trails/hazards/God-Tier VFX,
 * Y-sorted enemies & hero, EXP spirit crystals, treasure chests, and bold black-outlined damage text.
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
            // 2. Muted warm gray-brown ancient stone courtyard
            drawAncientStoneCourtyard(camX, camY, halfWorldW, halfWorldH)
            drawArenaBoundary(timeSec)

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

            // 5. EXP Spirit Crystals
            for (g in engine.pools.expGems) {
                if (!g.active) continue
                if (abs(g.x - camX) > halfWorldW || abs(g.y - camY) > halfWorldH) continue
                drawSpiritGem(g.x, g.y, g.radius, g.color, g.pulsePhase)
            }

            // 6. Golden Treasure Chests
            for (chest in engine.pools.chests) {
                if (abs(chest.x - camX) > halfWorldW || abs(chest.y - camY) > halfWorldH) continue
                drawTreasureChest(chest, timeSec)
            }

            // 7. Depth Y-sorted Enemies + Player
            val visibleEnemies = ArrayList<EnemyEntity>(64)
            for (e in engine.pools.enemies) {
                if (!e.active) continue
                if (abs(e.x - camX) > halfWorldW + 90f || abs(e.y - camY) > halfWorldH + 90f) continue
                visibleEnemies.add(e)
            }
            visibleEnemies.sortBy { it.y }

            var playerDrawn = false
            val playerY = engine.player.position.y
            val hpRatio = (engine.stats.currentHp / engine.stats.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val heroRealm = com.example.game.data.CultivationRealmRegistry.forLevel(engine.levelUpManager.level)

            for (e in visibleEnemies) {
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
                        realm = heroRealm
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
                    realm = heroRealm
                )
            }

            // 8. Orbiting Bát Quái Luân / Lv5 Thái Cực Vô Cực Luân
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

            // 10. All Active Projectiles with Vibrant Sweeping Manhua Trails
            for (p in engine.pools.projectiles) {
                if (!p.active) continue
                if (abs(p.x - camX) > halfWorldW + 120f || abs(p.y - camY) > halfWorldH + 120f) continue
                drawProjectileWithTrail(p)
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

            // 12. Crisp Bold Black-Outlined Damage Numbers (White normal / Gold-Red Crit)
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

    private fun DrawScope.drawSpiritGem(x: Float, y: Float, radius: Float, color: Color, phase: Float) {
        val bob = sin(phase) * 2.5f
        val r = radius * 1.15f
        val cy = y + bob
        drawOval(DropShadowColor, Offset(x - r * 0.8f, y + r * 0.65f), Size(r * 1.6f, r * 0.6f))
        val crystal = Path().apply {
            moveTo(x, cy - r * 1.18f)
            lineTo(x + r * 0.86f, cy)
            lineTo(x, cy + r * 1.05f)
            lineTo(x - r * 0.86f, cy)
            close()
        }
        drawPath(crystal, color = color)
        drawPath(crystal, color = InkBlack, style = Stroke(width = 2.4f, join = StrokeJoin.Round))
        drawCircle(Color.White.copy(alpha = 0.85f), radius = r * 0.25f, center = Offset(x - r * 0.18f, cy - r * 0.30f))
    }

    private fun DrawScope.drawBaguaOrbitBlade(blade: OrbitBladeSnapshot) {
        val c = Offset(blade.x, blade.y)
        val r = blade.radius
        // Outer glow
        drawCircle(blade.color.copy(alpha = 0.26f), radius = r * 1.38f, center = c)
        rotate(degrees = blade.spinDeg, pivot = c) {
            // Octagonal Bagua Chakram
            val oct = Path()
            for (i in 0 until 8) {
                val a = (i * PI / 4.0).toFloat()
                val rad = if (i % 2 == 0) r * 1.08f else r * 0.84f
                val px = c.x + cos(a) * rad
                val py = c.y + sin(a) * rad
                if (i == 0) oct.moveTo(px, py) else oct.lineTo(px, py)
            }
            oct.close()
            drawPath(oct, color = blade.color)
            drawPath(oct, color = InkBlack, style = Stroke(width = 3.2f, join = StrokeJoin.Round))

            // Yin-Yang core (especially vivid at Lv5 Thái Cực Vô Cực Luân!)
            drawCircle(if (blade.evolved) Color(0xFF14161F) else Color(0xFF1E293B), radius = r * 0.48f, center = c)
            drawArc(
                color = if (blade.evolved) Color.White else blade.color.copy(alpha = 0.7f),
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(c.x - r * 0.48f, c.y - r * 0.48f),
                size = Size(r * 0.96f, r * 0.96f)
            )
            drawCircle(InkBlack, radius = r * 0.48f, center = c, style = Stroke(width = 2.4f))
        }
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
                // Blooming Lotus Petals at Lv5 Phần Thiên Hỏa Liên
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
            }

            HazardKind.LIGHTNING_STRIKE -> {
                // Jagged bolt descending from the sky onto (h.x, h.y)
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
        // Sweeping Manhua tapered ink + glow motion trail
        if (p.trail.size >= 2) {
            val pts = p.trail.toList()
            for (i in 1 until pts.size) {
                val frac = i.toFloat() / pts.size
                val a = Offset(pts[i - 1].x, pts[i - 1].y)
                val b = Offset(pts[i].x, pts[i].y)
                val w = (p.radius * 0.95f * frac).coerceAtLeast(3f)
                drawLine(InkBlack.copy(alpha = frac * 0.55f), a, b, strokeWidth = w + 3.5f, cap = StrokeCap.Round)
                drawLine(p.color.copy(alpha = frac * 0.85f), a, b, strokeWidth = w, cap = StrokeCap.Round)
            }
        }

        val c = Offset(p.x, p.y)
        val deg = p.angleRad * 180f / PI.toFloat()

        when (p.kind) {
            ProjectileKind.FLYING_SWORD -> {
                rotate(degrees = deg, pivot = c) {
                    val len = if (p.evolved) 36f else 26f
                    val blade = Path().apply {
                        moveTo(c.x + len, c.y)
                        lineTo(c.x - len * 0.45f, c.y - 7.5f)
                        lineTo(c.x - len * 0.75f, c.y)
                        lineTo(c.x - len * 0.45f, c.y + 7.5f)
                        close()
                    }
                    drawPath(blade, color = p.color)
                    drawPath(blade, color = InkBlack, style = Stroke(width = 3f, join = StrokeJoin.Round))
                    drawLine(Color.White, Offset(c.x - len * 0.35f, c.y), Offset(c.x + len * 0.7f, c.y), strokeWidth = 2.4f)
                }
            }

            ProjectileKind.FIRE_TALISMAN -> {
                rotate(degrees = p.spinAngleDeg, pivot = c) {
                    drawCircle(p.color.copy(alpha = 0.35f), radius = 22f, center = c)
                    drawRect(Color(0xFFFFD43B), Offset(c.x - 9f, c.y - 14f), Size(18f, 28f))
                    drawRect(Color(0xFFFF2442), Offset(c.x - 4f, c.y - 9f), Size(8f, 18f))
                    drawRect(InkBlack, Offset(c.x - 9f, c.y - 14f), Size(18f, 28f), style = Stroke(width = 3f))
                }
            }

            ProjectileKind.FROST_NEEDLE, ProjectileKind.ICE_SHARD -> {
                rotate(degrees = deg, pivot = c) {
                    val len = if (p.kind == ProjectileKind.ICE_SHARD) 15f else 24f
                    val needle = Path().apply {
                        moveTo(c.x + len, c.y)
                        lineTo(c.x - len * 0.3f, c.y - 5.5f)
                        lineTo(c.x - len, c.y)
                        lineTo(c.x - len * 0.3f, c.y + 5.5f)
                        close()
                    }
                    drawPath(needle, color = p.color)
                    drawPath(needle, color = InkBlack, style = Stroke(width = 2.6f, join = StrokeJoin.Round))
                }
            }

            ProjectileKind.PEACOCK_FEATHER -> {
                rotate(degrees = deg, pivot = c) {
                    val feather = Path().apply {
                        moveTo(c.x + 22f, c.y)
                        lineTo(c.x + 4f, c.y - 8f)
                        lineTo(c.x - 18f, c.y)
                        lineTo(c.x + 4f, c.y + 8f)
                        close()
                    }
                    drawPath(feather, color = p.color)
                    drawPath(feather, color = InkBlack, style = Stroke(width = 2.6f, join = StrokeJoin.Round))
                    drawCircle(Color(0xFF00F0FF), radius = 3.6f, center = Offset(c.x + 6f, c.y))
                }
            }

            ProjectileKind.POISON_GOURD -> {
                rotate(degrees = p.spinAngleDeg, pivot = c) {
                    drawCircle(p.color, radius = 11f, center = Offset(c.x, c.y + 4f))
                    drawCircle(p.color, radius = 7.5f, center = Offset(c.x, c.y - 6f))
                    drawCircle(InkBlack, radius = 11f, center = Offset(c.x, c.y + 4f), style = Stroke(width = 2.8f))
                    drawCircle(InkBlack, radius = 7.5f, center = Offset(c.x, c.y - 6f), style = Stroke(width = 2.8f))
                }
            }

            ProjectileKind.BOOMERANG_AXE -> {
                val r = p.radius.coerceIn(22f, 54f)
                rotate(degrees = p.spinAngleDeg, pivot = c) {
                    drawLine(Color(0xFF8B5A2B), Offset(c.x - r * 0.7f, c.y), Offset(c.x + r * 0.7f, c.y), strokeWidth = 6f, cap = StrokeCap.Round)
                    val axeHead = Path().apply {
                        moveTo(c.x + r * 0.1f, c.y - r * 0.78f)
                        lineTo(c.x + r * 0.82f, c.y - r * 0.35f)
                        lineTo(c.x + r * 0.82f, c.y + r * 0.35f)
                        lineTo(c.x + r * 0.1f, c.y + r * 0.78f)
                        lineTo(c.x + r * 0.32f, c.y)
                        close()
                    }
                    drawPath(axeHead, color = p.color)
                    drawPath(axeHead, color = InkBlack, style = Stroke(width = 3.2f, join = StrokeJoin.Round))
                    if (p.evolved) {
                        val backBlade = Path().apply {
                            moveTo(c.x - r * 0.1f, c.y - r * 0.72f)
                            lineTo(c.x - r * 0.78f, c.y - r * 0.30f)
                            lineTo(c.x - r * 0.78f, c.y + r * 0.30f)
                            lineTo(c.x - r * 0.1f, c.y + r * 0.72f)
                            close()
                        }
                        drawPath(backBlade, color = Color(0xFFFFF3B0))
                        drawPath(backBlade, color = InkBlack, style = Stroke(width = 3.2f, join = StrokeJoin.Round))
                    }
                }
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
     * Reusable Manhua weapon emblem for MainMenu live preview and Collection cards.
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
        val r = sizePx * 0.45f
        rotate(degrees = angleDeg, pivot = center) {
            when (weaponId) {
                WeaponId.THANH_PHONG_KIEM -> {
                    val path = Path().apply {
                        moveTo(center.x + r, center.y)
                        lineTo(center.x - r * 0.4f, center.y - r * 0.34f)
                        lineTo(center.x - r * 0.85f, center.y)
                        lineTo(center.x - r * 0.4f, center.y + r * 0.34f)
                        close()
                    }
                    drawPath(path, col)
                    drawPath(path, InkBlack, style = Stroke(width = 3f, join = StrokeJoin.Round))
                }
                WeaponId.BAT_QUAI_LUAN -> {
                    drawCircle(col, radius = r * 0.88f, center = center)
                    drawCircle(InkBlack, radius = r * 0.88f, center = center, style = Stroke(width = 3f))
                    drawCircle(Color(0xFF161822), radius = r * 0.42f, center = center)
                }
                else -> {
                    val diamond = Path().apply {
                        moveTo(center.x, center.y - r)
                        lineTo(center.x + r * 0.78f, center.y)
                        lineTo(center.x, center.y + r)
                        lineTo(center.x - r * 0.78f, center.y)
                        close()
                    }
                    drawPath(diamond, col)
                    drawPath(diamond, InkBlack, style = Stroke(width = 3f, join = StrokeJoin.Round))
                    drawCircle(Color.White.copy(alpha = 0.8f), radius = r * 0.25f, center = center)
                }
            }
        }
    }
}
