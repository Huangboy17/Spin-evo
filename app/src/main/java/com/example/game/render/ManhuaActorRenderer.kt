package com.example.game.render

import androidx.compose.ui.geometry.CornerRadius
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
import com.example.game.core.CosmeticTier
import com.example.game.core.GameConfig
import com.example.game.core.PlayerExpression
import com.example.game.data.CultivationRealmRegistry
import com.example.game.data.CultivationRealmState
import com.example.game.data.RealmAuraStyle
import com.example.game.data.WorldTier
import com.example.game.systems.ChestEntity
import com.example.game.systems.EnemyArchetype
import com.example.game.systems.EnemyEntity
import com.example.game.systems.EnemyTier
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Top-Down 2.5D Modern Manhua Xianxia actor & environment renderer.
 * Bold black ink outlines, 2-tone flat cel shading, grounded elliptical drop shadows,
 * ancient gray-brown stone flagstones, and distinct Yêu Ma / Ma Thú / Tà Đạo / Boss silhouettes.
 */
object ManhuaActorRenderer {

    val InkBlack = Color(0xFF0A0B0F)
    val DropShadowColor = Color(0x7A050406)
    val StoneBaseVoid = Color(0xFF1F1C1A)
    private val StoneMortar = Color(0xFF161312)
    private val StoneBevelHighlight = Color(0xFF3E3833)
    private val StoneTiles = arrayOf(
        Color(0xFF2D2926),
        Color(0xFF322D29),
        Color(0xFF292523),
        Color(0xFF35302B)
    )

    fun DrawScope.drawAncientStoneCourtyard(camX: Float, camY: Float, halfW: Float, halfH: Float) {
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
                val tileColor = StoneTiles[hash % StoneTiles.size]

                drawRect(
                    color = tileColor,
                    topLeft = Offset(x0 + gap * 0.5f, y0 + gap * 0.5f),
                    size = Size(w, h)
                )
                drawLine(
                    color = StoneBevelHighlight.copy(alpha = 0.28f),
                    start = Offset(x0 + gap, y0 + gap + 1f),
                    end = Offset(x0 + w - gap * 0.5f, y0 + gap + 1f),
                    strokeWidth = 1.6f
                )
                // Sparse weathered hairline cracks
                if (hash % 13 == 0 && w > 60f) {
                    val cx = x0 + w * 0.36f
                    val cy = y0 + h * 0.44f
                    drawLine(
                        color = StoneMortar.copy(alpha = 0.65f),
                        start = Offset(cx, cy),
                        end = Offset(cx + 22f, cy + 12f),
                        strokeWidth = 1.6f
                    )
                    drawLine(
                        color = StoneMortar.copy(alpha = 0.55f),
                        start = Offset(cx + 22f, cy + 12f),
                        end = Offset(cx + 34f, cy + 28f),
                        strokeWidth = 1.2f
                    )
                }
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
     * Renders the Hero in crisp Top-Down 2.5D Modern Manhua Xianxia style (non-chibi).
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
        realm: CultivationRealmState = CultivationRealmRegistry.forLevel(cosmetic.requiredLevel)
    ) {
        val alpha = if (invulnFlash && ((timeSec * 20f).toInt() % 2 == 0)) 0.55f else 1f
        val facingLeft = cos(facingAngleRad) < -0.15f
        val leanX = cos(facingAngleRad) * (bodyRadius * 0.09f)
        val strideBob = sin(moveAnimPhase) * 2.4f
        val u = bodyRadius * 1.12f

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

        val (robeLight, robeShadow, accentTrim, sashColor) = when (realm.worldTier) {
            WorldTier.PHAM_GIOI -> QuadColor(Color(0xFFECFEFF), Color(0xFF2B6E8C), dynamicPrimary, dynamicSecondary)
            WorldTier.TIEN_GIOI -> QuadColor(Color(0xFFFFF7DB), Color(0xFFD98A1A), dynamicPrimary, dynamicSecondary)
            WorldTier.THAN_GIOI -> QuadColor(Color(0xFFFFE4EC), Color(0xFF881337), dynamicPrimary, dynamicSecondary)
            WorldTier.HON_DON_HONG_MONG -> if (realm.auraStyle == RealmAuraStyle.BLACK_HOLE_GOLD) {
                QuadColor(Color(0xFF1A1722), Color(0xFF0A080E), NeonGold, Color(0xFFFFB703))
            } else {
                QuadColor(Color(0xFFFDF4FF), Color(0xFF4C1D95), dynamicPrimary, dynamicSecondary)
            }
            WorldTier.VO_HAN_CANH -> QuadColor(Color(0xFFFFFFFF), Color(0xFF312E81), dynamicPrimary, NeonGold)
        }

        val outlineW = (u * 0.115f).coerceIn(2.6f, 3.8f)
        val footY = center.y + u * 0.96f

        // 1. Elliptical ground drop shadow
        drawOval(
            color = DropShadowColor,
            topLeft = Offset(center.x - u * 0.98f, footY - u * 0.28f),
            size = Size(u * 1.96f, u * 0.66f)
        )

        // 1.5. World-Tier Signature Aura Halo behind/under hero
        when (realm.auraStyle) {
            RealmAuraStyle.BLACK_HOLE_GOLD -> {
                // Hỗn Độn Black Hole: pitch-black void core + razor-sharp golden accretion rim
                val bhR = u * 1.78f
                drawCircle(Color(0xE0050408), radius = bhR * 0.86f, center = center)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF050408), Color(0xCC0A0810), NeonGold.copy(alpha = 0.72f), Color.Transparent),
                        center = center,
                        radius = bhR * 1.22f
                    ),
                    radius = bhR * 1.22f,
                    center = center
                )
                drawCircle(NeonGold.copy(alpha = 0.92f), radius = bhR * 0.88f, center = center, style = Stroke(width = 3.2f))
            }
            RealmAuraStyle.RAINBOW_PRISM -> {
                // Hồng Mông & Vô Hạn Cảnh: shimmering multi-color prismatic aura rings
                val prismR = u * 2.05f
                val c1 = CultivationRealmRegistry.rainbowColor(timeSec, 0f)
                val c2 = CultivationRealmRegistry.rainbowColor(timeSec, 2.09f)
                val c3 = CultivationRealmRegistry.rainbowColor(timeSec, 4.18f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c1.copy(alpha = 0.42f), c2.copy(alpha = 0.24f), Color.Transparent),
                        center = center,
                        radius = prismR
                    ),
                    radius = prismR,
                    center = center
                )
                drawCircle(c1.copy(alpha = 0.75f), radius = u * 1.48f, center = center, style = Stroke(width = 2.8f))
                drawCircle(c3.copy(alpha = 0.65f), radius = u * 1.74f, center = center, style = Stroke(width = 2.0f))
            }
            RealmAuraStyle.SOLAR_FLAME, RealmAuraStyle.DIVINE_CRIMSON -> {
                val auraR = u * 1.95f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(dynamicPrimary.copy(alpha = 0.40f), dynamicSecondary.copy(alpha = 0.16f), Color.Transparent),
                        center = center,
                        radius = auraR
                    ),
                    radius = auraR,
                    center = center
                )
            }
            else -> {
                val glowAlpha = if (levelUpGlow > 0f) 0.40f else 0.22f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(dynamicPrimary.copy(alpha = glowAlpha), Color.Transparent),
                        center = center,
                        radius = u * 1.85f
                    ),
                    radius = u * 1.85f,
                    center = center
                )
            }
        }

        // 2. 2.5D Perspective Ground Spirit Array colored by Realm Aura
        val arrayR = u * (if (realm.level >= 21) 1.56f else 1.28f)
        withTransform({
            translate(left = center.x, top = footY - u * 0.04f)
            scale(scaleX = 1f, scaleY = 0.56f, pivot = Offset.Zero)
            rotate(degrees = (timeSec * 38f) % 360f, pivot = Offset.Zero)
        }) {
            drawCircle(
                color = accentTrim.copy(alpha = 0.58f * alpha),
                radius = arrayR,
                center = Offset.Zero,
                style = Stroke(width = 2.8f)
            )
            val ticks = if (realm.level >= 21) 8 else 4
            for (i in 0 until ticks) {
                val a = (i * 2.0 * PI / ticks).toFloat()
                drawLine(
                    color = accentTrim.copy(alpha = 0.78f * alpha),
                    start = Offset(cos(a) * (arrayR - 6f), sin(a) * (arrayR - 6f)),
                    end = Offset(cos(a) * (arrayR + 6f), sin(a) * (arrayR + 6f)),
                    strokeWidth = 2.6f
                )
            }
        }

        // 3. Flowing ink-outlined cape trailing opposite facing
        val backAngle = facingAngleRad + PI.toFloat()
        val flutter = sin(timeSec * 12f + moveAnimPhase) * 0.24f
        val ribbonLen = u * (if (realm.level >= 41) 2.1f else 1.58f)
        val capeColor = when (realm.worldTier) {
            WorldTier.PHAM_GIOI -> dynamicSecondary
            WorldTier.TIEN_GIOI -> NeonGold
            WorldTier.THAN_GIOI -> dynamicPrimary
            WorldTier.HON_DON_HONG_MONG -> if (realm.auraStyle == RealmAuraStyle.BLACK_HOLE_GOLD) Color(0xFF14111A) else dynamicPrimary
            WorldTier.VO_HAN_CANH -> dynamicPrimary
        }
        val capePath = Path().apply {
            val ax1 = center.x + cos(backAngle - 0.65f) * u * 0.55f
            val ay1 = center.y + sin(backAngle - 0.65f) * u * 0.45f
            val tip1x = center.x + cos(backAngle - 0.35f + flutter) * ribbonLen
            val tip1y = center.y + sin(backAngle - 0.35f + flutter) * ribbonLen * 0.82f
            val midx = center.x + cos(backAngle + flutter * 0.4f) * ribbonLen * 0.74f
            val midy = center.y + sin(backAngle + flutter * 0.4f) * ribbonLen * 0.65f
            val tip2x = center.x + cos(backAngle + 0.35f - flutter) * ribbonLen
            val tip2y = center.y + sin(backAngle + 0.35f - flutter) * ribbonLen * 0.82f
            val ax2 = center.x + cos(backAngle + 0.65f) * u * 0.55f
            val ay2 = center.y + sin(backAngle + 0.65f) * u * 0.45f
            moveTo(ax1, ay1)
            lineTo(tip1x, tip1y)
            lineTo(midx, midy)
            lineTo(tip2x, tip2y)
            lineTo(ax2, ay2)
            close()
        }
        drawPath(capePath, color = (if (hitFlash) Color(0xFFFF6B6B) else capeColor).copy(alpha = 0.94f * alpha))
        drawPath(capePath, color = InkBlack.copy(alpha = alpha), style = Stroke(width = outlineW, join = StrokeJoin.Round))

        val bodyCenter = Offset(center.x + leanX, center.y - strideBob * 0.6f)
        val stepOffset = sin(moveAnimPhase) * (u * 0.16f)

        // 4. Planted martial boots
        for (side in listOf(-1f, 1f)) {
            val bootX = bodyCenter.x + side * u * 0.32f
            val bootY = bodyCenter.y + u * 0.88f + side * stepOffset
            drawOval(Color(0xFF1A1A22).copy(alpha = alpha), Offset(bootX - u * 0.22f, bootY - u * 0.14f), Size(u * 0.44f, u * 0.28f))
            drawOval(InkBlack.copy(alpha = alpha), Offset(bootX - u * 0.22f, bootY - u * 0.14f), Size(u * 0.44f, u * 0.28f), style = Stroke(width = outlineW * 0.85f))
        }

        // 5. Broad Angular Martial Robe Torso (2-tone cel shaded)
        val torsoPath = Path().apply {
            moveTo(bodyCenter.x - u * 0.84f, bodyCenter.y - u * 0.18f)
            lineTo(bodyCenter.x - u * 0.56f, bodyCenter.y - u * 0.38f)
            lineTo(bodyCenter.x + u * 0.56f, bodyCenter.y - u * 0.38f)
            lineTo(bodyCenter.x + u * 0.84f, bodyCenter.y - u * 0.18f)
            lineTo(bodyCenter.x + u * 0.96f, bodyCenter.y + u * 0.34f)
            lineTo(bodyCenter.x + u * 0.62f, bodyCenter.y + u * 0.40f)
            lineTo(bodyCenter.x + u * 0.72f, bodyCenter.y + u * 0.86f)
            lineTo(bodyCenter.x, bodyCenter.y + u * 0.95f)
            lineTo(bodyCenter.x - u * 0.72f, bodyCenter.y + u * 0.86f)
            lineTo(bodyCenter.x - u * 0.62f, bodyCenter.y + u * 0.40f)
            lineTo(bodyCenter.x - u * 0.96f, bodyCenter.y + u * 0.34f)
            close()
        }
        drawPath(torsoPath, color = (if (hitFlash) Color.White else robeLight).copy(alpha = alpha))

        val shadowSide = Path().apply {
            moveTo(bodyCenter.x + u * 0.08f, bodyCenter.y - u * 0.38f)
            lineTo(bodyCenter.x + u * 0.56f, bodyCenter.y - u * 0.38f)
            lineTo(bodyCenter.x + u * 0.84f, bodyCenter.y - u * 0.18f)
            lineTo(bodyCenter.x + u * 0.96f, bodyCenter.y + u * 0.34f)
            lineTo(bodyCenter.x + u * 0.62f, bodyCenter.y + u * 0.40f)
            lineTo(bodyCenter.x + u * 0.72f, bodyCenter.y + u * 0.86f)
            lineTo(bodyCenter.x + u * 0.04f, bodyCenter.y + u * 0.94f)
            close()
        }
        drawPath(shadowSide, color = (if (hitFlash) Color(0xFFFFCDD2) else robeShadow).copy(alpha = 0.88f * alpha))

        // Crossed V-collar lapel + crimson belt sash
        drawLine(accentTrim.copy(alpha = alpha), Offset(bodyCenter.x - u * 0.32f, bodyCenter.y - u * 0.32f), Offset(bodyCenter.x + u * 0.18f, bodyCenter.y + u * 0.24f), strokeWidth = u * 0.14f, cap = StrokeCap.Round)
        drawLine(accentTrim.copy(alpha = alpha), Offset(bodyCenter.x + u * 0.32f, bodyCenter.y - u * 0.32f), Offset(bodyCenter.x - u * 0.12f, bodyCenter.y + u * 0.16f), strokeWidth = u * 0.12f, cap = StrokeCap.Round)
        drawRect(sashColor.copy(alpha = alpha), Offset(bodyCenter.x - u * 0.56f, bodyCenter.y + u * 0.24f), Size(u * 1.12f, u * 0.19f))
        drawRect(InkBlack.copy(alpha = alpha), Offset(bodyCenter.x - u * 0.56f, bodyCenter.y + u * 0.24f), Size(u * 1.12f, u * 0.19f), style = Stroke(width = outlineW * 0.65f))
        drawPath(torsoPath, color = InkBlack.copy(alpha = alpha), style = Stroke(width = outlineW, join = StrokeJoin.Round))

        // 6. Angular Manhua Head, Fierce Eyes & Topknot Hairpin
        val headC = Offset(bodyCenter.x, bodyCenter.y - u * 0.68f)
        val backHair = Path().apply {
            moveTo(headC.x - u * 0.54f, headC.y - u * 0.16f)
            lineTo(headC.x - u * 0.68f, headC.y + u * 0.42f)
            lineTo(headC.x - u * 0.38f, headC.y + u * 0.52f)
            lineTo(headC.x + u * 0.38f, headC.y + u * 0.52f)
            lineTo(headC.x + u * 0.68f, headC.y + u * 0.42f)
            lineTo(headC.x + u * 0.54f, headC.y - u * 0.16f)
            close()
        }
        drawPath(backHair, color = Color(0xFF151824).copy(alpha = alpha))
        drawPath(backHair, color = InkBlack.copy(alpha = alpha), style = Stroke(width = outlineW * 0.9f, join = StrokeJoin.Round))

        // Sculpted V-jaw Manhua face
        val facePath = Path().apply {
            moveTo(headC.x - u * 0.42f, headC.y - u * 0.26f)
            lineTo(headC.x + u * 0.42f, headC.y - u * 0.26f)
            lineTo(headC.x + u * 0.38f, headC.y + u * 0.16f)
            lineTo(headC.x, headC.y + u * 0.38f)
            lineTo(headC.x - u * 0.38f, headC.y + u * 0.16f)
            close()
        }
        drawPath(facePath, color = Color(0xFFFFE5CF).copy(alpha = alpha))
        drawPath(facePath, color = InkBlack.copy(alpha = alpha), style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))

        // Fierce slanted eyes
        val eyeDir = if (facingLeft) -u * 0.06f else u * 0.06f
        val eyeY = headC.y + u * 0.02f
        val eyeColor = if (cosmetic.requiredLevel >= 15) NeonGold else NeonCyan
        for (side in listOf(-1f, 1f)) {
            val ex = headC.x + side * u * 0.18f + eyeDir
            drawLine(InkBlack.copy(alpha = alpha), Offset(ex - u * 0.10f, eyeY - u * 0.08f * side), Offset(ex + u * 0.10f, eyeY + u * 0.03f * side), strokeWidth = u * 0.075f, cap = StrokeCap.Round)
            drawCircle(eyeColor.copy(alpha = alpha), radius = u * 0.055f, center = Offset(ex, eyeY + u * 0.02f))
        }

        // Sharp bangs & topknot with jade/gold hairpin
        val bangs = Path().apply {
            moveTo(headC.x - u * 0.48f, headC.y - u * 0.12f)
            lineTo(headC.x - u * 0.34f, headC.y - u * 0.50f)
            lineTo(headC.x, headC.y - u * 0.56f)
            lineTo(headC.x + u * 0.34f, headC.y - u * 0.50f)
            lineTo(headC.x + u * 0.48f, headC.y - u * 0.12f)
            lineTo(headC.x + u * 0.24f, headC.y - u * 0.26f)
            lineTo(headC.x, headC.y - u * 0.04f)
            lineTo(headC.x - u * 0.24f, headC.y - u * 0.26f)
            close()
        }
        drawPath(bangs, color = Color(0xFF1A1E2E).copy(alpha = alpha))
        drawPath(bangs, color = InkBlack.copy(alpha = alpha), style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))

        // Topknot bun + hairpin
        val bunC = Offset(headC.x, headC.y - u * 0.62f)
        drawCircle(Color(0xFF1A1E2E).copy(alpha = alpha), radius = u * 0.20f, center = bunC)
        drawCircle(InkBlack.copy(alpha = alpha), radius = u * 0.20f, center = bunC, style = Stroke(width = outlineW * 0.8f))
        drawLine(NeonGold.copy(alpha = alpha), Offset(bunC.x - u * 0.42f, bunC.y - u * 0.04f), Offset(bunC.x + u * 0.42f, bunC.y + u * 0.04f), strokeWidth = u * 0.10f, cap = StrokeCap.Round)

        // Realm Crown starting from Tiên Giới (Lv 101+) or Tier 5
        if (realm.level >= 101) {
            val cy = bunC.y - u * 0.24f
            val crown = Path().apply {
                moveTo(headC.x - u * 0.34f, cy + u * 0.12f)
                lineTo(headC.x - u * 0.22f, cy - u * 0.18f)
                lineTo(headC.x, cy - u * 0.28f)
                lineTo(headC.x + u * 0.22f, cy - u * 0.18f)
                lineTo(headC.x + u * 0.34f, cy + u * 0.12f)
                close()
            }
            drawPath(crown, color = if (realm.auraStyle == RealmAuraStyle.RAINBOW_PRISM) dynamicPrimary else NeonGold)
            drawPath(crown, color = InkBlack, style = Stroke(width = outlineW * 0.7f, join = StrokeJoin.Round))
        }

        // Độ Kiếp (Lv 91+) & Higher Realms: Crackling Mini Lightning Arcs around hero!
        if (realm.hasLightningSparks) {
            val sparkCount = if (realm.level >= 301) 4 else 3
            val sparkCol = when (realm.auraStyle) {
                RealmAuraStyle.BLACK_HOLE_GOLD -> NeonGold
                RealmAuraStyle.RAINBOW_PRISM -> dynamicSecondary
                else -> Color(0xFF67E8F9)
            }
            for (i in 0 until sparkCount) {
                val baseA = timeSec * 5.2f + i * (2f * PI.toFloat() / sparkCount)
                val r1 = u * 1.12f
                val r2 = u * 1.58f
                val p1 = Offset(center.x + cos(baseA) * r1, center.y + sin(baseA) * r1 * 0.82f)
                val midA = baseA + 0.24f * sin(timeSec * 19f + i * 3.1f)
                val pm = Offset(center.x + cos(midA) * ((r1 + r2) * 0.5f), center.y + sin(midA) * ((r1 + r2) * 0.42f))
                val p2 = Offset(center.x + cos(baseA + 0.34f) * r2, center.y + sin(baseA + 0.34f) * r2 * 0.82f)
                val arc = Path().apply {
                    moveTo(p1.x, p1.y)
                    lineTo(pm.x, pm.y)
                    lineTo(p2.x, p2.y)
                }
                drawPath(arc, InkBlack.copy(alpha = 0.85f), style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(arc, sparkCol, style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(arc, Color.White, style = Stroke(width = 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        // Compact HP Bar directly below Hero's feet for zero-eye-travel survival clarity
        if (hpRatio != null) {
            val barW = u * 2.15f
            val barH = 7.5f
            val bx = center.x - barW * 0.5f
            val by = footY + u * 0.40f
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
     * Renders Yêu Ma, Ma Thú, Tà Đạo Tu Sĩ, Elite, and Boss monsters in sharp Manhua 2.5D style.
     */
    fun DrawScope.drawManhuaEnemy(enemy: EnemyEntity, timeSec: Float) {
        val center = Offset(enemy.x, enemy.y)
        val u = enemy.radius
        val outlineW = when (enemy.tier) {
            EnemyTier.NORMAL -> 2.8f
            EnemyTier.ELITE -> 3.6f
            EnemyTier.BOSS -> 4.8f
        }
        val bob = sin(enemy.animPhase) * (u * 0.10f)
        val footY = center.y + u * 0.85f

        // 1. Grounded Elliptical Drop Shadow
        drawOval(
            color = DropShadowColor,
            topLeft = Offset(center.x - u * 0.96f, footY - u * 0.26f),
            size = Size(u * 1.92f, u * 0.62f)
        )

        // 2. Elite / Boss Fiery Celestial Ring under feet
        if (enemy.tier == EnemyTier.ELITE || enemy.tier == EnemyTier.BOSS) {
            val ringCol = if (enemy.tier == EnemyTier.BOSS) NeonDangerRed else NeonGold
            val ringR = u * (if (enemy.tier == EnemyTier.BOSS) 1.55f else 1.32f)
            val pulse = 0.72f + 0.28f * sin(timeSec * 8f)
            drawOval(
                color = ringCol.copy(alpha = 0.20f * pulse),
                topLeft = Offset(center.x - ringR, footY - ringR * 0.45f),
                size = Size(ringR * 2f, ringR * 0.9f)
            )
            drawOval(
                color = ringCol.copy(alpha = 0.92f),
                topLeft = Offset(center.x - ringR, footY - ringR * 0.45f),
                size = Size(ringR * 2f, ringR * 0.9f),
                style = Stroke(width = if (enemy.tier == EnemyTier.BOSS) 4.2f else 3f)
            )
        }

        val hitFlash = enemy.hitFlashTimer > 0f
        val slowed = enemy.slowTimer > 0f
        val frozen = enemy.freezeTimer > 0f
        val bodyC = Offset(center.x, center.y - bob)

        when (enemy.archetype) {
            EnemyArchetype.YEU_MA -> drawYeuMaBody(bodyC, u, outlineW, enemy.tier, hitFlash, slowed)
            EnemyArchetype.MA_THU -> drawMaThuBody(bodyC, u, outlineW, enemy.tier, enemy.facingAngle, hitFlash, slowed)
            EnemyArchetype.TA_DAO -> drawTaDaoBody(bodyC, u, outlineW, enemy.tier, hitFlash, slowed)
        }

        // Status Visuals: Frozen Crystal Block
        if (frozen) {
            val icePath = Path().apply {
                moveTo(bodyC.x, bodyC.y - u * 1.25f)
                lineTo(bodyC.x + u * 0.95f, bodyC.y - u * 0.25f)
                lineTo(bodyC.x + u * 0.78f, bodyC.y + u * 0.85f)
                lineTo(bodyC.x - u * 0.78f, bodyC.y + u * 0.85f)
                lineTo(bodyC.x - u * 0.95f, bodyC.y - u * 0.25f)
                close()
            }
            drawPath(icePath, color = Color(0x8838BDF8))
            drawPath(icePath, color = Color(0xFFE0F2FE), style = Stroke(width = 2.6f, join = StrokeJoin.Round))
        }

        // Status Visuals: Stunned Lightning Stars above head
        if (enemy.stunTimer > 0f) {
            val sy = bodyC.y - u * 1.32f
            for (i in 0 until 3) {
                val a = timeSec * 8f + i * (2f * PI.toFloat() / 3f)
                val sx = bodyC.x + cos(a) * (u * 0.55f)
                val oy = sy + sin(a) * (u * 0.18f)
                drawCircle(InkBlack, radius = 6.5f, center = Offset(sx, oy))
                drawCircle(NeonGold, radius = 4.4f, center = Offset(sx, oy))
            }
        }

        // Status Visuals: Poisoned Toxic Bubbles
        if (enemy.poisonTimer > 0f) {
            val py = bodyC.y - u * 0.4f - ((timeSec * 32f + enemy.poolId * 9f) % (u * 0.8f))
            drawCircle(InkBlack, radius = 5.5f, center = Offset(bodyC.x + u * 0.35f, py))
            drawCircle(Color(0xFF4ADE80), radius = 3.8f, center = Offset(bodyC.x + u * 0.35f, py))
        }

        // Mini HP Bar for damaged Elites and damaged Normals
        if (enemy.tier != EnemyTier.BOSS && (enemy.tier == EnemyTier.ELITE || enemy.hp < enemy.maxHp)) {
            val barW = u * 1.9f
            val barH = if (enemy.tier == EnemyTier.ELITE) 6.5f else 4.5f
            val bx = center.x - barW * 0.5f
            val by = bodyC.y - u * 1.48f
            val ratio = (enemy.hp / enemy.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            drawRect(InkBlack, Offset(bx - 1.5f, by - 1.5f), Size(barW + 3f, barH + 3f))
            drawRect(Color(0xFF26161B), Offset(bx, by), Size(barW, barH))
            val fill = if (enemy.tier == EnemyTier.ELITE) NeonGold else Color(0xFFFF4D6D)
            drawRect(fill, Offset(bx, by), Size(barW * ratio, barH))
        }
    }

    private fun DrawScope.drawYeuMaBody(c: Offset, u: Float, outlineW: Float, tier: EnemyTier, hitFlash: Boolean, slowed: Boolean) {
        val armorLight = when {
            hitFlash -> Color.White
            slowed -> Color(0xFF386688)
            tier == EnemyTier.BOSS -> Color(0xFF681426)
            else -> Color(0xFF3A1E28)
        }
        val armorDark = if (hitFlash) Color(0xFFFFD6D6) else Color(0xFF1F1016)
        val trim = if (tier == EnemyTier.BOSS) NeonGold else Color(0xFFFF3855)

        // Spiked angular armored torso
        val torso = Path().apply {
            moveTo(c.x - u * 0.88f, c.y - u * 0.25f)
            lineTo(c.x - u * 0.45f, c.y - u * 0.48f)
            lineTo(c.x + u * 0.45f, c.y - u * 0.48f)
            lineTo(c.x + u * 0.88f, c.y - u * 0.25f)
            lineTo(c.x + u * 0.72f, c.y + u * 0.78f)
            lineTo(c.x, c.y + u * 0.90f)
            lineTo(c.x - u * 0.72f, c.y + u * 0.78f)
            close()
        }
        drawPath(torso, color = armorLight)
        val rightHalf = Path().apply {
            moveTo(c.x, c.y - u * 0.48f)
            lineTo(c.x + u * 0.45f, c.y - u * 0.48f)
            lineTo(c.x + u * 0.88f, c.y - u * 0.25f)
            lineTo(c.x + u * 0.72f, c.y + u * 0.78f)
            lineTo(c.x, c.y + u * 0.90f)
            close()
        }
        drawPath(rightHalf, color = armorDark)
        drawPath(torso, color = InkBlack, style = Stroke(width = outlineW, join = StrokeJoin.Round))

        // Horned Demon Head
        val headC = Offset(c.x, c.y - u * 0.62f)
        for (side in listOf(-1f, 1f)) {
            val horn = Path().apply {
                moveTo(headC.x + side * u * 0.25f, headC.y - u * 0.20f)
                lineTo(headC.x + side * u * 0.74f, headC.y - u * 0.76f)
                lineTo(headC.x + side * u * 0.44f, headC.y - u * 0.05f)
                close()
            }
            drawPath(horn, color = trim)
            drawPath(horn, color = InkBlack, style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))
        }
        val skull = Path().apply {
            moveTo(headC.x - u * 0.42f, headC.y - u * 0.24f)
            lineTo(headC.x + u * 0.42f, headC.y - u * 0.24f)
            lineTo(headC.x + u * 0.34f, headC.y + u * 0.28f)
            lineTo(headC.x, headC.y + u * 0.42f)
            lineTo(headC.x - u * 0.34f, headC.y + u * 0.28f)
            close()
        }
        drawPath(skull, color = if (hitFlash) Color.White else Color(0xFF4A2530))
        drawPath(skull, color = InkBlack, style = Stroke(width = outlineW * 0.9f, join = StrokeJoin.Round))

        // Glowing fierce crimson eyes
        drawCircle(Color(0xFFFFD43B), radius = u * 0.09f, center = Offset(headC.x - u * 0.16f, headC.y + u * 0.02f))
        drawCircle(Color(0xFFFFD43B), radius = u * 0.09f, center = Offset(headC.x + u * 0.16f, headC.y + u * 0.02f))
    }

    private fun DrawScope.drawMaThuBody(c: Offset, u: Float, outlineW: Float, tier: EnemyTier, facingAngle: Float, hitFlash: Boolean, slowed: Boolean) {
        val furLight = when {
            hitFlash -> Color.White
            slowed -> Color(0xFF3E6A85)
            tier == EnemyTier.BOSS -> Color(0xFF3C255A)
            else -> Color(0xFF2E2A38)
        }
        val furDark = if (hitFlash) Color(0xFFE0E7FF) else Color(0xFF191620)
        val eyeCol = if (tier == EnemyTier.BOSS) NeonGold else Color(0xFF34F5A4)

        // Beast body with angular spiked mane
        val body = Path().apply {
            moveTo(c.x - u * 0.92f, c.y)
            lineTo(c.x - u * 0.55f, c.y - u * 0.56f)
            lineTo(c.x, c.y - u * 0.72f)
            lineTo(c.x + u * 0.55f, c.y - u * 0.56f)
            lineTo(c.x + u * 0.92f, c.y)
            lineTo(c.x + u * 0.65f, c.y + u * 0.70f)
            lineTo(c.x, c.y + u * 0.85f)
            lineTo(c.x - u * 0.65f, c.y + u * 0.70f)
            close()
        }
        drawPath(body, color = furLight)
        val shadow = Path().apply {
            moveTo(c.x, c.y - u * 0.72f)
            lineTo(c.x + u * 0.55f, c.y - u * 0.56f)
            lineTo(c.x + u * 0.92f, c.y)
            lineTo(c.x + u * 0.65f, c.y + u * 0.70f)
            lineTo(c.x, c.y + u * 0.85f)
            close()
        }
        drawPath(shadow, color = furDark)
        drawPath(body, color = InkBlack, style = Stroke(width = outlineW, join = StrokeJoin.Round))

        // Sharp wolf ears + snarling snout
        for (side in listOf(-1f, 1f)) {
            val ear = Path().apply {
                moveTo(c.x + side * u * 0.24f, c.y - u * 0.52f)
                lineTo(c.x + side * u * 0.62f, c.y - u * 1.12f)
                lineTo(c.x + side * u * 0.56f, c.y - u * 0.34f)
                close()
            }
            drawPath(ear, color = furLight)
            drawPath(ear, color = InkBlack, style = Stroke(width = outlineW * 0.85f, join = StrokeJoin.Round))
        }
        val lookX = cos(facingAngle) * u * 0.14f
        drawCircle(eyeCol, radius = u * 0.11f, center = Offset(c.x - u * 0.22f + lookX, c.y - u * 0.14f))
        drawCircle(eyeCol, radius = u * 0.11f, center = Offset(c.x + u * 0.22f + lookX, c.y - u * 0.14f))
        // White fangs
        drawLine(Color.White, Offset(c.x - u * 0.18f + lookX, c.y + u * 0.18f), Offset(c.x - u * 0.14f + lookX, c.y + u * 0.36f), strokeWidth = 3f)
        drawLine(Color.White, Offset(c.x + u * 0.18f + lookX, c.y + u * 0.18f), Offset(c.x + u * 0.14f + lookX, c.y + u * 0.36f), strokeWidth = 3f)
    }

    private fun DrawScope.drawTaDaoBody(c: Offset, u: Float, outlineW: Float, tier: EnemyTier, hitFlash: Boolean, slowed: Boolean) {
        val robeLight = when {
            hitFlash -> Color.White
            slowed -> Color(0xFF3E6A85)
            tier == EnemyTier.BOSS -> Color(0xFF4C1D95)
            else -> Color(0xFF2B2042)
        }
        val robeDark = if (hitFlash) Color(0xFFEDE9FE) else Color(0xFF171026)
        val accent = if (tier == EnemyTier.BOSS) Color(0xFFFF2E63) else Color(0xFFC084FC)

        // Flowing corrupted cultivator robe
        val robe = Path().apply {
            moveTo(c.x - u * 0.72f, c.y - u * 0.24f)
            lineTo(c.x + u * 0.72f, c.y - u * 0.24f)
            lineTo(c.x + u * 0.90f, c.y + u * 0.78f)
            lineTo(c.x, c.y + u * 0.92f)
            lineTo(c.x - u * 0.90f, c.y + u * 0.78f)
            close()
        }
        drawPath(robe, color = robeLight)
        val right = Path().apply {
            moveTo(c.x, c.y - u * 0.24f)
            lineTo(c.x + u * 0.72f, c.y - u * 0.24f)
            lineTo(c.x + u * 0.90f, c.y + u * 0.78f)
            lineTo(c.x, c.y + u * 0.92f)
            close()
        }
        drawPath(right, color = robeDark)
        drawLine(accent, Offset(c.x - u * 0.42f, c.y + u * 0.25f), Offset(c.x + u * 0.42f, c.y + u * 0.25f), strokeWidth = u * 0.16f)
        drawPath(robe, color = InkBlack, style = Stroke(width = outlineW, join = StrokeJoin.Round))

        // Conical Bamboo Hat (Đẩu Lạp) casting shadow over glowing eyes
        val hatC = Offset(c.x, c.y - u * 0.62f)
        drawOval(Color(0xFF12101A), Offset(hatC.x - u * 0.45f, hatC.y - u * 0.1f), Size(u * 0.90f, u * 0.46f))
        drawCircle(accent, radius = u * 0.08f, center = Offset(hatC.x - u * 0.16f, hatC.y + u * 0.16f))
        drawCircle(accent, radius = u * 0.08f, center = Offset(hatC.x + u * 0.16f, hatC.y + u * 0.16f))

        val hat = Path().apply {
            moveTo(hatC.x, hatC.y - u * 0.56f)
            lineTo(hatC.x + u * 0.98f, hatC.y + u * 0.06f)
            lineTo(hatC.x, hatC.y + u * 0.18f)
            lineTo(hatC.x - u * 0.98f, hatC.y + u * 0.06f)
            close()
        }
        drawPath(hat, color = if (hitFlash) Color.White else Color(0xFF473A32))
        drawPath(hat, color = InkBlack, style = Stroke(width = outlineW, join = StrokeJoin.Round))
    }

    fun DrawScope.drawTreasureChest(chest: ChestEntity, timeSec: Float) {
        val bobY = sin(chest.bobPhase) * 5f
        val cx = chest.x
        val cy = chest.y + bobY
        val pulse = 0.7f + 0.3f * sin(timeSec * 6f)

        // Radiant golden pillar glow behind chest
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(NeonGold.copy(alpha = 0.45f * pulse), Color.Transparent),
                center = Offset(cx, cy),
                radius = 58f
            ),
            radius = 58f,
            center = Offset(cx, cy)
        )
        // Drop shadow
        drawOval(DropShadowColor, Offset(cx - 26f, chest.y + 14f), Size(52f, 16f))

        // Chest body (red-gold lacquered Xianxia relic box with bold ink outlines)
        val w = 44f
        val h = 32f
        val left = cx - w * 0.5f
        val top = cy - h * 0.5f
        drawRoundRect(Color(0xFF991B1B), Offset(left, top + 8f), Size(w, h - 8f), CornerRadius(6f, 6f))
        drawRoundRect(Color(0xFFDC2626), Offset(left - 2f, top), Size(w + 4f, 14f), CornerRadius(6f, 6f))
        // Gold bands & central jade lock
        drawRect(NeonGold, Offset(left + 6f, top), Size(6f, h))
        drawRect(NeonGold, Offset(left + w - 12f, top), Size(6f, h))
        drawRect(NeonGold, Offset(left - 2f, top + 11f), Size(w + 4f, 4.5f))
        drawRoundRect(InkBlack, Offset(left - 2f, top), Size(w + 4f, h), CornerRadius(6f, 6f), style = Stroke(width = 3.5f))
        drawCircle(InkBlack, radius = 7.5f, center = Offset(cx, top + 14f))
        drawCircle(NeonCyan, radius = 4.8f, center = Offset(cx, top + 14f))
    }

    private data class QuadColor(
        val light: Color,
        val shadow: Color,
        val trim: Color,
        val sash: Color
    )
}
