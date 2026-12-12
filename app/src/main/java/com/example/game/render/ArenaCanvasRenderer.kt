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
import com.example.game.systems.DangerZoneEntity
import com.example.game.systems.EnemyAiState
import com.example.game.systems.EnemyCombatRole
import com.example.game.systems.EnemyEntity
import com.example.game.systems.EnemyProjectileEntity
import com.example.game.systems.EnemyProjectileKind
import com.example.game.systems.EnemyTier
import com.example.game.systems.EnemyZoneKind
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

    fun computeLandscapeEffectiveZoom(screenW: Float, screenH: Float, cameraZoom: Float): Float =
        com.example.game.core.GameConfig.computeLandscapeEffectiveZoom(screenW, screenH, cameraZoom)

    fun DrawScope.renderArena(
        engine: GameEngine,
        timeSec: Float,
        weaponVfxAlpha: Float = 1.0f
    ) {
        val screenW = size.width
        val screenH = size.height
        if (screenW <= 0f || screenH <= 0f) return

        val vfxAlpha = weaponVfxAlpha.coerceIn(0.20f, 1.0f)
        val effectiveZoom = com.example.game.core.GameConfig.computeAdaptiveEffectiveZoom(screenW, screenH, engine.cameraZoom)

        val camX = engine.cameraX + engine.shakeOffsetX
        val camY = engine.cameraY + engine.shakeOffsetY

        // 1. Dark ancient stone void backdrop
        drawRect(color = StoneBaseVoid, size = size)

        val rawHalfW = (screenW * 0.5f) / effectiveZoom
        val rawHalfH = (screenH * 0.5f) / effectiveZoom
        engine.updateViewportBounds(rawHalfW, rawHalfH)

        val halfWorldW = rawHalfW + 180f
        val halfWorldH = rawHalfH + 180f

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

            // 2.5 Unified Enemy Warnings & Persistent Area Effects (Poison/Fire/Frost/Buff/Summon/Blast)
            for (dz in engine.pools.dangerZones) {
                if (!dz.active) continue
                if (abs(dz.x - camX) > halfWorldW + dz.radius || abs(dz.y - camY) > halfWorldH + dz.radius) continue
                drawEnemyAreaZone(dz, timeSec)
            }

            // 2.6 Live Charger Locked-Direction Corridors & Exploder Growing Blast Warnings
            for (e in engine.pools.enemies) {
                if (!e.active) continue
                if (abs(e.x - camX) > halfWorldW + 240f || abs(e.y - camY) > halfWorldH + 240f) continue
                if (e.aiState == EnemyAiState.ATTACK_PREPARE) {
                    if (e.combatRole == EnemyCombatRole.CHARGER || e.tier == EnemyTier.BOSS) {
                        drawChargerTelegraphLine(e)
                    } else if (e.combatRole == EnemyCombatRole.EXPLODER) {
                        val fillFrac = (1f - e.aiStateTimer / 1.05f).coerceIn(0f, 1f)
                        val ec = Offset(e.x, e.y)
                        val r = e.exploderBlastRadius
                        drawCircle(Color(0xFFFF5E1A).copy(alpha = 0.14f + 0.24f * fillFrac), radius = r, center = ec)
                        drawCircle(Color(0xFFFF2B4A).copy(alpha = 0.42f), radius = r * fillFrac, center = ec)
                        drawCircle(Color(0xFFFFD43B).copy(alpha = 0.92f), radius = r, center = ec, style = Stroke(width = 3.4f))
                    }
                }
            }

            // 3. Ground Hazard Zones (Fire Lotus pools, Poison Domains, Sonic Rings — respects user VFX opacity)
            for (h in engine.pools.hazards) {
                if (!h.active) continue
                if (h.kind == HazardKind.FIRE_LOTUS_POOL || h.kind == HazardKind.POISON_DOMAIN || h.kind == HazardKind.SONIC_RING) {
                    drawHazardZone(h, timeSec, vfxAlpha)
                }
            }

            // 4. Shockwave Rings (scaled by user VFX opacity)
            for (sw in engine.pools.shockwaves) {
                if (!sw.active) continue
                val alpha = (sw.life / sw.maxLife).coerceIn(0f, 1f) * vfxAlpha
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

            val loadout = engine.visualLoadout
            val skinIdleKey = loadout.skin.assetKey
            val skinWalkKey = loadout.skin.walkAssetKey ?: skinIdleKey

            for (e in visibleEnemiesBuffer) {
                if (!playerDrawn && engine.player.isAlive && e.y >= playerY) {
                    drawHeroXianxiaBackPillars(engine, timeSec, vfxAlpha)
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
                        isMoving = engine.player.isMoving,
                        reviveAuraTimer = engine.reviveAuraTimer,
                        skinIdleKey = skinIdleKey,
                        skinWalkKey = skinWalkKey
                    )
                    drawFloatingArtifactAndPet(engine, timeSec, vfxAlpha)
                    playerDrawn = true
                }
                drawManhuaEnemy(e, timeSec)
            }
            if (!playerDrawn && engine.player.isAlive) {
                drawHeroXianxiaBackPillars(engine, timeSec, vfxAlpha)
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
                    isMoving = engine.player.isMoving,
                    reviveAuraTimer = engine.reviveAuraTimer,
                    skinIdleKey = skinIdleKey,
                    skinWalkKey = skinWalkKey
                )
                drawFloatingArtifactAndPet(engine, timeSec, vfxAlpha)
            }

            // 8. Orbiting Bát Quái Luân / Lv5 Thái Cực Vô Cực Luân (respects user VFX opacity)
            val orbitBlades = engine.pools.activeOrbitBlades
            if (orbitBlades.isNotEmpty()) {
                drawBaguaOrbitRing(
                    center = Offset(engine.player.position.x, engine.player.position.y),
                    sample = orbitBlades[0],
                    timeSec = timeSec,
                    vfxAlpha = vfxAlpha
                )
                for (blade in orbitBlades) {
                    drawBaguaOrbitBlade(blade, engine.player.position.x, engine.player.position.y, vfxAlpha)
                }
            }

            // 9. Upper-layer Hazards (Cleave Arcs & Sky Lightning Bolts)
            for (h in engine.pools.hazards) {
                if (!h.active) continue
                if (h.kind == HazardKind.CLEAVE_ARC || h.kind == HazardKind.LIGHTNING_STRIKE) {
                    drawHazardZone(h, timeSec, vfxAlpha)
                }
            }

            // 10. All Active Projectiles with Real Weapon Sprites & Motion Trails (respects user VFX opacity)
            for (p in engine.pools.projectiles) {
                if (!p.active) continue
                if (abs(p.x - camX) > halfWorldW + 120f || abs(p.y - camY) > halfWorldH + 120f) continue
                drawProjectileWithTrail(p, vfxAlpha)
            }

            // 10.5 Distinct Enemy & Boss Projectiles (ALWAYS 100% opaque so dodging stays crystal clear!)
            for (ep in engine.pools.enemyProjectiles) {
                if (!ep.active) continue
                if (abs(ep.x - camX) > halfWorldW + 60f || abs(ep.y - camY) > halfWorldH + 60f) continue
                drawEnemyProjectile(ep, timeSec)
            }

            // 11. Sharp Cel-Shaded Sparks (respects user VFX opacity)
            for (p in engine.pools.particles) {
                if (!p.active) continue
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f) * vfxAlpha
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

    private fun DrawScope.drawHeroXianxiaBackPillars(engine: GameEngine, timeSec: Float, vfxAlpha: Float) {
        val px = engine.player.position.x
        val py = engine.player.position.y
        val flipX = cos(engine.player.facingAngle) < -0.05f
        val walkBounce = if (engine.player.isMoving) abs(sin(engine.player.moveAnimPhase * 1.15f)) * 5.5f else sin(timeSec * 2.6f) * 1.8f
        val alphaScale = (0.65f + 0.35f * vfxAlpha).coerceIn(0.45f, 1f)
        val loadout = engine.visualLoadout

        // LAYER 2: PHÁP TƯỚNG THIÊN ĐỊA — Giant towering real Deity Avatar PNG behind Hero during 8s activation!
        if (engine.dharmaActiveTimer > 0f) {
            val dSpec = loadout.dharma
            val dCol = dSpec.accentColor
            val totalDur = com.example.game.cultivation.DharmaFormId.DURATION_SEC
            val elapsed = (totalDur - engine.dharmaActiveTimer).coerceAtLeast(0f)
            val fadeIn = (elapsed / 0.40f).coerceIn(0f, 1f)
            val fadeOut = (engine.dharmaActiveTimer / 0.45f).coerceIn(0f, 1f)
            val dAlpha = (fadeIn * fadeOut).coerceIn(0f, 1f)
            val riseY = (1f - fadeIn) * 34f + sin(timeSec * 3.8f) * 6f
            val dSize = dSpec.gameplaySizePx * (0.86f + 0.14f * fadeIn)
            val dCenter = Offset(px + dSpec.offsetX, py + dSpec.offsetY + riseY - walkBounce * 0.4f)

            // Celestial golden/elemental backdrop aura ring
            drawCircle(dCol.copy(alpha = 0.22f * dAlpha * alphaScale), radius = dSize * 0.56f, center = dCenter)
            drawCircle(Color(0xFFFFD700).copy(alpha = 0.72f * dAlpha * alphaScale), radius = dSize * 0.52f, center = dCenter, style = Stroke(width = 4.2f))

            // Real towering Pháp Tướng Deity PNG sprite!
            drawSpriteCentered(
                key = dSpec.assetKey,
                center = dCenter,
                widthPx = dSize,
                heightPx = dSize,
                flipX = flipX,
                alpha = 0.84f * dAlpha,
                fallbackColor = dCol,
                fallbackCircle = true
            )
        }

        // LAYER 3: TIÊN DỰC & ĐẠO HOÀN — Real Wing / Halo PNG locked behind Hero's back/head!
        val wingSpec = loadout.wingOrHalo
        val wingCenter = Offset(px + wingSpec.offsetX, py + wingSpec.offsetY - walkBounce)
        val wingSpinDeg = if (wingSpec.idleAnim == VisualAnimationKind.SLOW_SPIN) (timeSec * 38f) % 360f else 0f
        val wingFlapScaleX = if (wingSpec.idleAnim == VisualAnimationKind.WING_FLAP) {
            val freq = if (engine.player.isMoving) 9.5f else 4.8f
            0.90f + 0.14f * sin(timeSec * freq)
        } else 1.0f
        drawSpriteCentered(
            key = wingSpec.assetKey,
            center = wingCenter,
            widthPx = wingSpec.gameplaySizePx * wingFlapScaleX,
            heightPx = wingSpec.gameplaySizePx,
            rotationDeg = wingSpinDeg,
            flipX = flipX && wingSpec.displayType == VisualDisplayType.BACK_WING,
            alpha = 0.92f * alphaScale,
            fallbackColor = wingSpec.accentColor,
            fallbackCircle = true
        )

        // LAYER 4: TỌA KỴ — Real Mount PNG rendered directly beneath Hero's feet with hover/flight motion!
        val mountSpec = loadout.mount
        val mountBob = if (engine.player.isMoving) sin(engine.player.moveAnimPhase * 1.4f) * 4.5f else sin(timeSec * 3.4f) * 3.0f
        val mountCenter = Offset(px + mountSpec.offsetX, py + mountSpec.offsetY + mountBob)
        drawOval(
            color = mountSpec.accentColor.copy(alpha = 0.24f * alphaScale),
            topLeft = Offset(mountCenter.x - 42f, mountCenter.y + 8f),
            size = Size(84f, 22f)
        )
        drawSpriteCentered(
            key = mountSpec.assetKey,
            center = mountCenter,
            widthPx = mountSpec.gameplaySizePx,
            heightPx = mountSpec.gameplaySizePx * 0.78f,
            flipX = flipX,
            alpha = 0.96f,
            fallbackColor = mountSpec.accentColor,
            fallbackCircle = true
        )
    }

    private fun DrawScope.drawFloatingArtifactAndPet(engine: GameEngine, timeSec: Float, vfxAlpha: Float) {
        val px = engine.player.position.x
        val py = engine.player.position.y
        val loadout = engine.visualLoadout
        val alphaScale = (0.65f + 0.35f * vfxAlpha).coerceIn(0.45f, 1f)

        // LAYER 6: TIÊN THIÊN CHÍ BẢO — Real Artifact PNG (Orbiting Idle -> Dramatic Active Cast Spectacle!)
        val artSpec = loadout.artifact
        val artCol = artSpec.accentColor
        if (engine.artifactActiveVisualTimer > 0f) {
            val frac = (engine.artifactActiveVisualTimer / 2.4f).coerceIn(0f, 1f)
            val activeSize = when (engine.activeArtifact) {
                com.example.game.cultivation.SupremeArtifactId.THAI_CUC_DO -> 170f
                com.example.game.cultivation.SupremeArtifactId.TRU_TIEN_KIEM_TRAN -> 152f
                else -> 124f
            } * (0.88f + 0.22f * sin(frac * PI.toFloat()))
            val artCenter = when (engine.activeArtifact) {
                com.example.game.cultivation.SupremeArtifactId.THAI_CUC_DO -> Offset(px, py + 6f)
                else -> Offset(px, py - 62f + sin(timeSec * 10f) * 4f)
            }
            val rotDeg = when (artSpec.activeAnim) {
                VisualAnimationKind.RING_SHAKE -> sin(timeSec * 36f) * 16f
                VisualAnimationKind.SLOW_SPIN -> (timeSec * 145f) % 360f
                else -> 0f
            }
            // Radiant cast halo + expanding energy ring
            drawCircle(artCol.copy(alpha = 0.24f * frac * alphaScale), radius = activeSize * 0.64f, center = artCenter)
            drawCircle(artCol.copy(alpha = 0.85f * frac * alphaScale), radius = activeSize * (0.55f + (1f - frac) * 0.9f), center = artCenter, style = Stroke(width = 3.8f))
            drawSpriteCentered(
                key = artSpec.assetKey,
                center = artCenter,
                widthPx = activeSize,
                heightPx = activeSize,
                rotationDeg = rotDeg,
                alpha = (0.95f * (frac * 1.4f).coerceIn(0f, 1f)),
                fallbackColor = artCol,
                fallbackCircle = true
            )
        } else {
            // Subtle floating companion artifact near Hero's shoulder when equipped & ready/recharging
            val orbitX = px + cos(timeSec * 1.6f + 2.4f) * 46f
            val orbitY = py - 30f + sin(timeSec * 2.8f) * 6f
            drawCircle(artCol.copy(alpha = 0.20f * alphaScale), radius = 22f, center = Offset(orbitX, orbitY))
            drawSpriteCentered(
                key = artSpec.assetKey,
                center = Offset(orbitX, orbitY),
                widthPx = artSpec.gameplaySizePx,
                heightPx = artSpec.gameplaySizePx,
                alpha = 0.92f,
                fallbackColor = artCol,
                fallbackCircle = true
            )
        }

        // LAYER 7: LINH SỦNG — Real Spirit Pet PNG smoothly following Hero with idle bob & cast flash!
        val petSpec = loadout.spiritPet
        val bob = sin(timeSec * 6.0f) * 4.5f
        val petCenter = Offset(engine.petX, engine.petY + bob)
        val castBoost = if (engine.petAttackFlashTimer > 0f) 1.18f else 1.0f
        // Grounded shadow beneath Spirit Pet
        drawOval(
            color = DropShadowColor,
            topLeft = Offset(petCenter.x - 18f, petCenter.y + petSpec.gameplaySizePx * 0.36f),
            size = Size(36f, 11f)
        )
        if (engine.petAttackFlashTimer > 0f) {
            drawCircle(petSpec.accentColor.copy(alpha = 0.38f), radius = petSpec.gameplaySizePx * 0.56f, center = petCenter)
        }
        drawSpriteCentered(
            key = petSpec.assetKey,
            center = petCenter,
            widthPx = petSpec.gameplaySizePx * castBoost,
            heightPx = petSpec.gameplaySizePx * castBoost,
            flipX = engine.petFacingLeft,
            alpha = 0.98f,
            fallbackColor = petSpec.accentColor,
            fallbackCircle = true
        )
    }

    private fun DrawScope.drawEnemyAreaZone(dz: DangerZoneEntity, timeSec: Float) {
        val c = Offset(dz.x, dz.y)
        if (!dz.triggered) {
            // Telegraph warning phase (distinct visual per zone type)
            val progress = (1f - dz.delay / dz.maxDelay).coerceIn(0f, 1f)
            drawCircle(dz.color.copy(alpha = 0.12f + 0.18f * progress), radius = dz.radius, center = c)
            drawCircle(dz.color.copy(alpha = 0.34f), radius = dz.radius * progress, center = c)
            drawCircle(dz.color.copy(alpha = 0.92f), radius = dz.radius, center = c, style = Stroke(width = 3.0f))

            if (dz.kind == EnemyZoneKind.SUMMON_CIRCLE) {
                // Rotating ritual rune spokes for Summoner circle
                for (k in 0 until 5) {
                    val a = timeSec * 2.8f + k * (2f * PI.toFloat() / 5f)
                    val p1 = Offset(c.x + cos(a) * dz.radius * 0.4f, c.y + sin(a) * dz.radius * 0.4f)
                    val p2 = Offset(c.x + cos(a) * dz.radius, c.y + sin(a) * dz.radius)
                    drawLine(Color(0xFFE9D5FF).copy(alpha = 0.85f), p1, p2, strokeWidth = 2.4f)
                }
            }
            return
        }

        // Active Persistent Area Effect phase
        val fade = (dz.activeDuration / dz.maxActiveDuration).coerceIn(0f, 1f).let { min(1f, it * 3f) }
        val r = dz.radius
        when (dz.kind) {
            EnemyZoneKind.POISON_POOL -> {
                drawOval(
                    color = Color(0xFF16A34A).copy(alpha = 0.32f * fade),
                    topLeft = Offset(c.x - r, c.y - r * 0.78f),
                    size = Size(r * 2f, r * 1.56f)
                )
                drawOval(
                    color = Color(0xFF4ADE80).copy(alpha = 0.85f * fade),
                    topLeft = Offset(c.x - r, c.y - r * 0.78f),
                    size = Size(r * 2f, r * 1.56f),
                    style = Stroke(width = 2.8f)
                )
                for (i in 0 until 4) {
                    val a = timeSec * 1.5f + i * 1.57f
                    val bx = c.x + cos(a) * r * 0.48f
                    val by = c.y + sin(a) * r * 0.34f - ((timeSec * 16f + i * 5f) % 10f)
                    drawCircle(Color(0xFF86EFAC).copy(alpha = 0.80f * fade), radius = 4.2f, center = Offset(bx, by))
                }
            }
            EnemyZoneKind.FIRE_POOL -> {
                drawOval(
                    color = Color(0xFFFF5E1A).copy(alpha = 0.34f * fade),
                    topLeft = Offset(c.x - r, c.y - r * 0.78f),
                    size = Size(r * 2f, r * 1.56f)
                )
                drawOval(
                    color = Color(0xFFFFD43B).copy(alpha = 0.85f * fade),
                    topLeft = Offset(c.x - r, c.y - r * 0.78f),
                    size = Size(r * 2f, r * 1.56f),
                    style = Stroke(width = 3.0f)
                )
                for (i in 0 until 4) {
                    val a = timeSec * 2.4f + i * 1.57f
                    val fx = c.x + cos(a) * r * 0.52f
                    val fy = c.y + sin(a) * r * 0.36f
                    drawCircle(Color(0xFFFFD43B).copy(alpha = 0.82f * fade), radius = 5.5f, center = Offset(fx, fy))
                }
            }
            EnemyZoneKind.FROST_ZONE -> {
                drawOval(
                    color = Color(0xFF38BDF8).copy(alpha = 0.28f * fade),
                    topLeft = Offset(c.x - r, c.y - r * 0.78f),
                    size = Size(r * 2f, r * 1.56f)
                )
                drawOval(
                    color = Color(0xFFBAE6FD).copy(alpha = 0.90f * fade),
                    topLeft = Offset(c.x - r, c.y - r * 0.78f),
                    size = Size(r * 2f, r * 1.56f),
                    style = Stroke(width = 2.8f)
                )
                drawOval(
                    color = Color.White.copy(alpha = 0.55f * fade),
                    topLeft = Offset(c.x - r * 0.62f, c.y - r * 0.48f),
                    size = Size(r * 1.24f, r * 0.96f),
                    style = Stroke(width = 1.8f)
                )
            }
            EnemyZoneKind.BUFF_AURA -> {
                drawCircle(Color(0xFFFFD700).copy(alpha = 0.14f * fade), radius = r, center = c)
                drawCircle(Color(0xFFFFD700).copy(alpha = 0.78f * fade), radius = r, center = c, style = Stroke(width = 2.6f))
            }
            else -> Unit
        }
    }

    private fun DrawScope.drawChargerTelegraphLine(e: EnemyEntity) {
        val len = if (e.tier == EnemyTier.BOSS) 250f else 195f
        val start = Offset(e.x, e.y)
        val end = Offset(e.x + e.chargeDirX * len, e.y + e.chargeDirY * len)
        val corridorW = e.radius * 1.5f
        drawLine(Color(0xFFFF2B4A).copy(alpha = 0.22f), start, end, strokeWidth = corridorW, cap = StrokeCap.Round)
        drawLine(Color(0xFFFF5E1A).copy(alpha = 0.85f), start, end, strokeWidth = 4.2f, cap = StrokeCap.Round)
        // Arrowhead at end of locked charge line
        val perpX = -e.chargeDirY
        val perpY = e.chargeDirX
        val tipL = Offset(end.x - e.chargeDirX * 16f + perpX * 12f, end.y - e.chargeDirY * 16f + perpY * 12f)
        val tipR = Offset(end.x - e.chargeDirX * 16f - perpX * 12f, end.y - e.chargeDirY * 16f - perpY * 12f)
        drawLine(Color(0xFFFFD43B), end, tipL, strokeWidth = 3.5f, cap = StrokeCap.Round)
        drawLine(Color(0xFFFFD43B), end, tipR, strokeWidth = 3.5f, cap = StrokeCap.Round)
    }

    private fun DrawScope.drawEnemyProjectile(ep: EnemyProjectileEntity, timeSec: Float) {
        val ec = Offset(ep.x, ep.y)
        when (ep.kind) {
            EnemyProjectileKind.HEAVY_AOE_ORB -> {
                drawCircle(ep.color.copy(alpha = 0.28f), radius = ep.radius * 1.65f, center = ec)
                drawCircle(InkBlack, radius = ep.radius + 3f, center = ec)
                drawCircle(ep.color, radius = ep.radius, center = ec)
                drawCircle(Color(0xFFFFD43B), radius = ep.radius * 0.55f, center = ec)
            }
            EnemyProjectileKind.HOMING_ORB -> {
                val pulse = 1.25f + 0.18f * sin(timeSec * 10f)
                drawCircle(ep.color.copy(alpha = 0.35f), radius = ep.radius * pulse, center = ec, style = Stroke(width = 2.4f))
                drawCircle(InkBlack, radius = ep.radius + 2.2f, center = ec)
                drawCircle(ep.color, radius = ep.radius, center = ec)
                drawCircle(Color.White.copy(alpha = 0.9f), radius = ep.radius * 0.45f, center = ec)
            }
            EnemyProjectileKind.POISON_SAC -> {
                drawCircle(Color(0xFF16A34A).copy(alpha = 0.35f), radius = ep.radius * 1.38f, center = ec)
                drawCircle(InkBlack, radius = ep.radius + 2.2f, center = ec)
                drawCircle(Color(0xFF4ADE80), radius = ep.radius, center = ec)
                drawCircle(Color(0xFFC084FC), radius = ep.radius * 0.40f, center = ec)
            }
            EnemyProjectileKind.FROST_CHAIN -> {
                drawCircle(Color(0xFFBAE6FD).copy(alpha = 0.42f), radius = ep.radius * 1.45f, center = ec)
                drawCircle(InkBlack, radius = ep.radius + 2.2f, center = ec)
                drawCircle(Color(0xFF38BDF8), radius = ep.radius, center = ec)
                drawCircle(Color.White, radius = ep.radius * 0.48f, center = ec)
            }
            else -> {
                drawCircle(InkBlack, radius = ep.radius + 2.5f, center = ec)
                drawCircle(ep.color, radius = ep.radius, center = ec)
                drawCircle(Color.White.copy(alpha = 0.85f), radius = ep.radius * 0.42f, center = ec)
            }
        }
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

    private fun DrawScope.drawBaguaOrbitRing(
        center: Offset,
        sample: OrbitBladeSnapshot,
        timeSec: Float,
        vfxAlpha: Float = 1f
    ) {
        val r = sample.orbitRadius
        val lv = sample.weaponLevel
        val pulse = 0.72f + 0.28f * sin(timeSec * 5.2f)
        val ringAlpha = when {
            sample.evolved -> 0.56f * pulse
            lv >= 4 -> 0.40f * pulse
            lv >= 2 -> 0.26f
            else -> 0.16f
        } * vfxAlpha
        drawCircle(
            color = sample.color.copy(alpha = ringAlpha),
            radius = r,
            center = center,
            style = Stroke(width = if (sample.evolved) 3.8f else if (lv >= 3) 2.4f else 1.5f)
        )
        if (lv >= 3 || sample.evolved) {
            drawCircle(
                color = (if (sample.evolved) NeonCyan else Color.White).copy(alpha = ringAlpha * 0.65f),
                radius = r * 0.90f,
                center = center,
                style = Stroke(width = 1.6f)
            )
        }
    }

    private fun DrawScope.drawBaguaOrbitBlade(
        blade: OrbitBladeSnapshot,
        heroX: Float,
        heroY: Float,
        vfxAlpha: Float = 1f
    ) {
        val c = Offset(blade.x, blade.y)
        val lvScale = 1f + (blade.weaponLevel - 1).coerceAtLeast(0) * 0.06f
        val spriteSize = (if (blade.evolved) blade.radius * 2.65f else blade.radius * 2.25f) * lvScale

        // Sweeping orbital motion arc behind each chakram (Lv2+)
        if (blade.weaponLevel >= 2) {
            val r = blade.orbitRadius
            val angleDeg = atan2(blade.y - heroY, blade.x - heroX) * 180f / PI.toFloat()
            val sweep = if (blade.evolved) -44f else -28f
            drawArc(
                color = blade.color.copy(alpha = (if (blade.evolved) 0.55f else 0.34f) * vfxAlpha),
                startAngle = angleDeg,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(heroX - r, heroY - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = if (blade.evolved) 9f else 5.5f, cap = StrokeCap.Round)
            )
        }

        // Glow halo (stronger per level, golden on Lv5 God-Tier)
        drawCircle(
            color = blade.color.copy(alpha = (if (blade.evolved) 0.38f else 0.16f + blade.weaponLevel * 0.04f) * vfxAlpha),
            radius = spriteSize * 0.58f,
            center = c
        )
        if (blade.weaponLevel >= 4) {
            drawCircle(
                color = (if (blade.evolved) NeonGold else Color.White).copy(alpha = 0.68f * vfxAlpha),
                radius = spriteSize * 0.52f,
                center = c,
                style = Stroke(width = if (blade.evolved) 2.6f else 1.6f)
            )
        }
        drawSpriteCentered(
            key = AssetLoader.weaponKey(WeaponId.BAT_QUAI_LUAN, blade.evolved),
            center = c,
            widthPx = spriteSize,
            heightPx = spriteSize,
            rotationDeg = blade.spinDeg,
            alpha = vfxAlpha,
            fallbackColor = blade.color,
            fallbackCircle = true
        )
    }

    private fun DrawScope.drawHazardZone(h: HazardZoneEntity, timeSec: Float, vfxAlpha: Float = 1f) {
        val alpha = (h.life / h.maxLife).coerceIn(0f, 1f) * vfxAlpha
        val c = Offset(h.x, h.y)
        val lv = h.weaponLevel

        when (h.kind) {
            HazardKind.FIRE_LOTUS_POOL -> {
                val r = h.currentRadius
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            if (h.evolved) Color(0xDDFFD43B) else Color(0xCCFF6B1A),
                            Color(0x77FF2442),
                            Color.Transparent
                        ),
                        center = c,
                        radius = r
                    ),
                    topLeft = Offset(c.x - r, c.y - r * 0.72f),
                    size = Size(r * 2f, r * 1.44f)
                )
                drawOval(
                    color = h.color.copy(alpha = alpha * 0.88f),
                    topLeft = Offset(c.x - r, c.y - r * 0.72f),
                    size = Size(r * 2f, r * 1.44f),
                    style = Stroke(width = if (h.evolved) 5.0f else 2.2f + lv * 0.5f)
                )
                if (lv >= 3) {
                    drawOval(
                        color = Color(0xFFFFD43B).copy(alpha = alpha * 0.52f),
                        topLeft = Offset(c.x - r * 0.68f, c.y - r * 0.48f),
                        size = Size(r * 1.36f, r * 0.96f),
                        style = Stroke(width = 2.0f)
                    )
                }
                val petals = when {
                    h.evolved -> 8
                    lv >= 4 -> 6
                    lv >= 2 -> 5
                    else -> 3
                }
                for (i in 0 until petals) {
                    val a = timeSec * (if (h.evolved) 2.5f else 1.8f) + i * (2f * PI.toFloat() / petals)
                    val px = c.x + cos(a) * r * 0.58f
                    val py = c.y + sin(a) * r * 0.42f
                    val flameR = if (h.evolved) 12.5f else 5.5f + lv * 1.2f
                    drawCircle(Color(0xFFFFD43B).copy(alpha = alpha * 0.85f), radius = flameR, center = Offset(px, py))
                    if (lv >= 3) {
                        drawCircle(Color.White.copy(alpha = alpha * 0.65f), radius = flameR * 0.42f, center = Offset(px, py))
                    }
                }
            }

            HazardKind.POISON_DOMAIN -> {
                val r = h.currentRadius
                val core = if (h.evolved) Color(0xAA9333EA) else Color(0x8822C55E)
                val mid = if (lv >= 3) Color(0x66A855F7) else Color(0x4416A34A)
                val edge = if (h.evolved) Color(0xDD4ADE80) else Color(0xBB16A34A)
                drawOval(
                    brush = Brush.radialGradient(listOf(core, mid, Color.Transparent), center = c, radius = r),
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
                    color = edge.copy(alpha = alpha * 0.92f),
                    topLeft = Offset(c.x - r, c.y - r * 0.74f),
                    size = Size(r * 2f, r * 1.48f),
                    style = Stroke(width = if (h.evolved) 3.8f else 2.6f)
                )
                // Animated swirling toxic bubbles inside the poison cloud (Lv2+)
                val bubbleCount = when {
                    h.evolved -> 7
                    lv >= 3 -> 5
                    lv >= 2 -> 3
                    else -> 2
                }
                for (i in 0 until bubbleCount) {
                    val a = timeSec * (1.2f + (i % 3) * 0.35f) + i * (2f * PI.toFloat() / bubbleCount)
                    val radialFrac = 0.25f + 0.50f * ((i * 37 % 10) / 10f)
                    val bx = c.x + cos(a) * r * radialFrac
                    val by = c.y + sin(a) * r * radialFrac * 0.70f - ((timeSec * 18f + i * 7f) % 14f)
                    val bCol = if (i % 2 == 0) Color(0xFF4ADE80) else Color(0xFFC084FC)
                    val br = if (h.evolved) 6.5f else 4.2f + (i % 2) * 1.5f
                    drawCircle(bCol.copy(alpha = alpha * 0.80f), radius = br, center = Offset(bx, by))
                    drawCircle(Color.White.copy(alpha = alpha * 0.55f), radius = br * 0.35f, center = Offset(bx - 1.2f, by - 1.2f))
                }
            }

            HazardKind.SONIC_RING -> {
                val r = h.currentRadius
                val tl = Offset(c.x - r, c.y - r * 0.78f)
                val sz = Size(r * 2f, r * 1.56f)
                drawOval(InkBlack.copy(alpha = alpha * 0.8f), tl, sz, style = Stroke(width = if (h.evolved) 12f else 6.5f + lv * 0.8f))
                drawOval(h.color.copy(alpha = alpha * 0.95f), tl, sz, style = Stroke(width = if (h.evolved) 7f else 3.5f + lv * 0.6f))
                drawOval(Color.White.copy(alpha = alpha * 0.78f), tl, sz, style = Stroke(width = 2f))
                // Harmonic inner resonance wave(s) scaling with weapon level
                if (lv >= 2) {
                    val r2 = r * 0.76f
                    drawOval(
                        color = (if (h.evolved) NeonGold else Color(0xFFE879F9)).copy(alpha = alpha * 0.72f),
                        topLeft = Offset(c.x - r2, c.y - r2 * 0.78f),
                        size = Size(r2 * 2f, r2 * 1.56f),
                        style = Stroke(width = if (h.evolved) 4.2f else 2.6f)
                    )
                }
                if (lv >= 4 || h.evolved) {
                    val r3 = r * 0.52f
                    drawOval(
                        color = (if (h.evolved) Color(0xFFFF6B9D) else Color.White).copy(alpha = alpha * 0.58f),
                        topLeft = Offset(c.x - r3, c.y - r3 * 0.78f),
                        size = Size(r3 * 2f, r3 * 1.56f),
                        style = Stroke(width = 2.2f)
                    )
                }
                // Thất Huyền Cầm resonance emblem at pulse origin
                if (alpha > 0.35f) {
                    val guqinSize = if (h.evolved) 72f else 48f + lv * 3f
                    drawSpriteCentered(
                        key = AssetLoader.weaponKey(WeaponId.THAT_HUYEN_CAM, h.evolved),
                        center = Offset(c.x, c.y - 24f),
                        widthPx = guqinSize,
                        heightPx = guqinSize,
                        alpha = alpha * 0.88f,
                        fallbackColor = h.color
                    )
                }
            }

            HazardKind.CLEAVE_ARC -> {
                val r = h.currentRadius
                val sweep = if (h.evolved) 360f else (122f + lv * 6f)
                val startDeg = (h.angleRad * 180f / PI.toFloat()) - sweep * 0.5f
                val tl = Offset(c.x - r, c.y - r)
                val sz = Size(r * 2f, r * 2f)
                val thick = if (h.evolved) 34f else (18f + lv * 2.4f)
                drawArc(InkBlack.copy(alpha = alpha * 0.88f), startDeg, sweep, false, tl, sz, style = Stroke(width = thick, cap = StrokeCap.Round))
                drawArc(h.color.copy(alpha = alpha * 0.95f), startDeg, sweep, false, tl, sz, style = Stroke(width = thick * 0.68f, cap = StrokeCap.Round))
                drawArc(Color.White.copy(alpha = alpha * 0.9f), startDeg, sweep, false, tl, sz, style = Stroke(width = thick * 0.24f, cap = StrokeCap.Round))
                // Outer shockwave crescent on Lv3+ heavy cleave
                if (lv >= 3) {
                    val outerR = r * 1.14f
                    drawArc(
                        color = (if (h.evolved) NeonGold else Color(0xFFFFB4A2)).copy(alpha = alpha * 0.65f),
                        startAngle = startDeg + 8f,
                        sweepAngle = (sweep - 16f).coerceAtLeast(40f),
                        useCenter = false,
                        topLeft = Offset(c.x - outerR, c.y - outerR),
                        size = Size(outerR * 2f, outerR * 2f),
                        style = Stroke(width = if (h.evolved) 5.5f else 3.2f, cap = StrokeCap.Round)
                    )
                }

                // Swinging Huyền Thiết Đao / Bá Vương Trảm blade sprite riding the slash wave
                val progress = 1f - alpha
                val bladeAngleRad = h.angleRad + ((progress - 0.5f) * (if (h.evolved) 2f * PI.toFloat() else 2.1f))
                val bx = c.x + cos(bladeAngleRad) * (r * 0.72f)
                val by = c.y + sin(bladeAngleRad) * (r * 0.72f)
                val bladeSize = if (h.evolved) 100f else 68f + lv * 4f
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
                val mainW = if (h.evolved) 17f else 8.5f + lv * 1.4f
                drawPath(bolt, InkBlack.copy(alpha = alpha * 0.9f), style = Stroke(width = mainW + 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(bolt, h.color.copy(alpha = alpha), style = Stroke(width = mainW, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(bolt, Color.White.copy(alpha = alpha), style = Stroke(width = mainW * 0.42f, cap = StrokeCap.Round, join = StrokeJoin.Round))

                // Forked secondary lightning branches on Lv2+
                if (lv >= 2) {
                    val forkL = Path().apply {
                        moveTo(h.x - 18f, topY + 230f)
                        lineTo(h.x - 54f, topY + 285f)
                        lineTo(h.x - 38f, topY + 345f)
                    }
                    drawPath(forkL, h.color.copy(alpha = alpha * 0.82f), style = Stroke(width = mainW * 0.45f, cap = StrokeCap.Round))
                    if (lv >= 4 || h.evolved) {
                        val forkR = Path().apply {
                            moveTo(h.x + 22f, topY + 115f)
                            lineTo(h.x + 62f, topY + 185f)
                            lineTo(h.x + 44f, topY + 255f)
                        }
                        drawPath(forkR, (if (h.evolved) NeonGold else Color.White).copy(alpha = alpha * 0.78f), style = Stroke(width = mainW * 0.40f, cap = StrokeCap.Round))
                    }
                }

                // Ground electric discharge ring on Lv3+
                if (lv >= 3) {
                    val gr = h.currentRadius * 0.78f
                    drawOval(
                        color = h.color.copy(alpha = alpha * 0.62f),
                        topLeft = Offset(h.x - gr, h.y - gr * 0.45f),
                        size = Size(gr * 2f, gr * 0.90f),
                        style = Stroke(width = if (h.evolved) 4.2f else 2.6f)
                    )
                }

                // Ngũ Lôi Chú / Cửu Thiên Thần Lôi sprite at strike impact
                val thunderSize = if (h.evolved) 90f else 58f + lv * 4f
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

    private val peacockTrailPalette = arrayOf(
        Color(0xFF10B981),
        Color(0xFF00F0FF),
        Color(0xFFA855F7),
        Color(0xFFFFD43B)
    )

    private fun DrawScope.drawProjectileWithTrail(p: ProjectileEntity, vfxAlpha: Float = 1f) {
        val lv = p.weaponLevel
        // Sweeping weapon-signature motion trail scaling cleanly from Lv1 -> Lv4 -> Lv5 God-Tier
        val trailSize = p.trail.size
        if (trailSize >= 2) {
            val levelWidthScale = when {
                p.evolved -> 1.55f
                lv >= 4 -> 1.28f
                lv >= 3 -> 1.15f
                lv >= 2 -> 1.05f
                else -> 0.88f
            }
            var prev = p.trail.first()
            var idx = 0
            for (pt in p.trail) {
                if (idx > 0) {
                    val frac = (idx.toFloat() / trailSize) * vfxAlpha
                    val a = Offset(prev.x, prev.y)
                    val b = Offset(pt.x, pt.y)
                    val w = (p.radius * 0.82f * (idx.toFloat() / trailSize) * levelWidthScale).coerceAtLeast(3f)
                    val segColor = when (p.kind) {
                        ProjectileKind.PEACOCK_FEATHER -> if (p.evolved) NeonGold else peacockTrailPalette[idx % peacockTrailPalette.size]
                        ProjectileKind.FLYING_SWORD -> if (p.evolved) NeonGold else if (lv >= 4) Color(0xFF7DD3FC) else Color(0xFFCBEFFF)
                        ProjectileKind.FROST_NEEDLE, ProjectileKind.ICE_SHARD -> Color(0xFF7DD3FC)
                        ProjectileKind.POISON_GOURD -> if (idx % 2 == 0) Color(0xFF4ADE80) else Color(0xFFA855F7)
                        else -> p.color
                    }
                    drawLine(InkBlack.copy(alpha = frac * 0.48f), a, b, strokeWidth = w + 3.0f, cap = StrokeCap.Round)
                    drawLine(segColor.copy(alpha = frac * (if (p.evolved) 0.96f else 0.72f + lv * 0.05f)), a, b, strokeWidth = w, cap = StrokeCap.Round)
                    // Bright inner luminous core on Lv2+ trails
                    if (lv >= 2) {
                        drawLine(Color.White.copy(alpha = frac * (if (p.evolved) 0.78f else 0.45f)), a, b, strokeWidth = (w * 0.36f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
                    }
                }
                prev = pt
                idx++
            }
        }

        val c = Offset(p.x, p.y)
        val travelDeg = atan2(p.vy, p.vx) * 180f / PI.toFloat()
        val evoScale = when {
            p.evolved -> 1.38f
            lv >= 4 -> 1.14f
            lv >= 3 -> 1.07f
            else -> 1.0f
        }

        // Level-scaled aura halo behind projectile (Lv3+ glow, Lv4 golden hint, Lv5 God-Tier)
        if (p.evolved) {
            drawCircle(
                color = p.color.copy(alpha = 0.32f * vfxAlpha),
                radius = p.radius * 1.55f,
                center = c
            )
            drawCircle(
                color = NeonGold.copy(alpha = 0.65f * vfxAlpha),
                radius = p.radius * 1.25f,
                center = c,
                style = Stroke(width = 2.2f)
            )
        } else if (lv >= 3) {
            drawCircle(
                color = p.color.copy(alpha = (if (lv >= 4) 0.24f else 0.16f) * vfxAlpha),
                radius = p.radius * 1.28f,
                center = c
            )
            if (lv >= 4) {
                drawCircle(
                    color = NeonGold.copy(alpha = 0.42f * vfxAlpha),
                    radius = p.radius * 1.12f,
                    center = c,
                    style = Stroke(width = 1.5f)
                )
            }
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
                    alpha = vfxAlpha,
                    fallbackColor = p.color,
                    fallbackCircle = false
                )
            }

            ProjectileKind.FROST_NEEDLE, ProjectileKind.ICE_SHARD -> {
                val baseSz = if (p.kind == ProjectileKind.ICE_SHARD) 34f else 50f
                val sz = baseSz * evoScale
                if (lv >= 3) {
                    // Crystalline frost ring around needle
                    drawCircle(Color(0xFFBAE6FD).copy(alpha = 0.45f * vfxAlpha), radius = sz * 0.34f, center = c, style = Stroke(width = 1.8f))
                }
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.BANG_PHACH_CHAM, p.evolved),
                    center = c,
                    widthPx = sz,
                    heightPx = sz,
                    rotationDeg = travelDeg + 90f,
                    alpha = vfxAlpha,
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
                    alpha = vfxAlpha,
                    fallbackColor = p.color,
                    fallbackCircle = true
                )
            }

            ProjectileKind.BOOMERANG_AXE -> {
                val sz = (p.radius.coerceIn(26f, 54f) * 2.1f) * (if (p.evolved) 1.24f else if (lv >= 4) 1.08f else 1.0f)
                if (lv >= 2) {
                    // Kinetic spinning slash ring around heavy war-axe
                    drawCircle(
                        color = (if (p.evolved) NeonGold else Color(0xFFF59E0B)).copy(alpha = (if (p.evolved) 0.65f else 0.38f) * vfxAlpha),
                        radius = sz * 0.50f,
                        center = c,
                        style = Stroke(width = if (p.evolved) 4.2f else 2.6f)
                    )
                }
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.THIEN_CANG_PHU, p.evolved),
                    center = c,
                    widthPx = sz,
                    heightPx = sz,
                    rotationDeg = p.spinAngleDeg,
                    alpha = vfxAlpha,
                    fallbackColor = p.color,
                    fallbackCircle = true
                )
            }

            ProjectileKind.FIRE_TALISMAN -> {
                val sz = 48f * evoScale
                drawCircle(
                    color = Color(0xFFFF6B1A).copy(alpha = (if (p.evolved) 0.38f else 0.22f) * vfxAlpha),
                    radius = sz * 0.44f,
                    center = c
                )
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.LIET_HOA_PHU, p.evolved),
                    center = c,
                    widthPx = sz,
                    heightPx = sz,
                    rotationDeg = p.spinAngleDeg,
                    alpha = vfxAlpha,
                    fallbackColor = p.color,
                    fallbackCircle = false
                )
            }

            ProjectileKind.POISON_GOURD -> {
                val sz = 46f * evoScale
                drawCircle(
                    color = Color(0xFF4ADE80).copy(alpha = 0.22f * vfxAlpha),
                    radius = sz * 0.44f,
                    center = c
                )
                drawSpriteCentered(
                    key = AssetLoader.weaponKey(WeaponId.VAN_DOC_HO_LO, p.evolved),
                    center = c,
                    widthPx = sz,
                    heightPx = sz,
                    rotationDeg = p.spinAngleDeg,
                    alpha = vfxAlpha,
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
