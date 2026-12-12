package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.assets.AssetLoader
import com.example.game.assets.CachedAssetImage
import com.example.game.core.SaveProfile
import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.MountTier
import com.example.game.cultivation.SpiritPetTier
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.TuViProgressionConfig
import com.example.game.cultivation.WingHaloTier
import com.example.game.meta.AccountStatsManager
import com.example.game.meta.EquipmentInstance
import com.example.game.meta.EquipmentSlot
import com.example.game.render.VisualObjectRegistry
import com.example.game.stats.CharacterStats
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ShowcasePose(val label: String, val scale: Float, val floatAmp: Float, val tiltDeg: Float) {
    SWORD_EMPEROR("Ngự Kiếm", 1.04f, 6f, 0f),
    IMMORTAL_MAJESTY("Tiên Đế", 1.08f, 4f, -1.5f),
    MEDITATION("Thiền Định", 0.98f, 10f, 0f)
}

/**
 * THIÊN CUNG BẢO ĐIỆN — IMMORTAL EMPEROR CHARACTER SHOWCASE
 *
 * Default view immediately upon opening Động Phủ / Nhân Vật (ZERO extra "Show Nhân Vật" step!):
 * - Full-bleed single unified celestial painting (zero dashboard tables or text boxes!).
 * - Monumental Hero occupying 55–68% of viewport height at center stage.
 * - Towering translucent Pháp Tướng Thiên Địa Deity + spread Tiên Dực / rotating Đạo Hoàn behind Hero.
 * - Large real Tọa Kỵ hovering beneath Hero's feet on a 2.5D glowing Bagua formation.
 * - Large real Linh Sủng + floating Bản Mệnh Khí + floating Tiên Thiên Chí Bảo surrounding Hero.
 * - Curved celestial arc of 6 equipped gear relics on the left (zero grid boxes!).
 * - Radiant Golden CHIẾN LỰC calligraphy plaque + 5 floating circular treasure orbs on the right.
 * - Direct one-click Camera Capture button in the corner for clean borderless PNG Save & Share!
 */
@Composable
fun CharacterShowcaseStage(
    profile: SaveProfile,
    embeddedInHub: Boolean = false,
    onEquipCosmetic: (String?) -> Unit,
    onOpenEquipment: () -> Unit,
    onUpgradeMount: () -> Unit,
    onUpgradeWingHalo: () -> Unit,
    onUpgradeSpiritPet: () -> Unit,
    onEquipArtifact: (SupremeArtifactId) -> Unit,
    onEquipDharma: (DharmaFormId) -> Unit,
    onStartQuickMatch: (() -> Unit)? = null,
    onPhotoFeedback: (String) -> Unit = {},
    onClose: (() -> Unit)? = null
) {
    var captureControlsOpen by remember { mutableStateOf(false) }
    var backdropIdx by remember { mutableIntStateOf(5) } // Default: Thiên Cung Vàng Kim (Immortal Emperor Hall!)
    var poseIdx by remember { mutableIntStateOf(0) }
    var showGearArc by remember { mutableStateOf(true) }
    var showAuraAndEffects by remember { mutableStateOf(true) }
    var showIdentityPlaque by remember { mutableStateOf(true) }
    var inspectedGear by remember { mutableStateOf<EquipmentInstance?>(null) }
    var showStatsModal by remember { mutableStateOf(false) }
    var activePillarModal by remember { mutableStateOf<String?>(null) }
    var showSkinPicker by remember { mutableStateOf(false) }

    if (captureControlsOpen) {
        BackHandler { captureControlsOpen = false }
    } else if (!embeddedInHub && onClose != null) {
        BackHandler { onClose() }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val captureLayer = rememberGraphicsLayer()

    val backdrop = ShowcaseBackdrop.entries[backdropIdx % ShowcaseBackdrop.entries.size]
    val pose = ShowcasePose.entries[poseIdx % ShowcasePose.entries.size]
    val realm = remember(profile.tuViLevel) { TuViProgressionConfig.resolveRealm(profile.tuViLevel) }
    val title = remember(profile.tuViLevel, profile.unlockedAchievements) { DaoistTitleResolver.resolveBestTitle(profile) }
    val meta = remember(profile) { profile.computeMetaBonuses() }
    val combatPower = remember(meta, profile.tuViLevel) { AccountStatsManager.computeCombatPower(meta, profile.tuViLevel) }
    val equippedWeapon = remember(profile) { profile.resolveEquippedWeapon() }
    val equippedAcc = remember(profile) { profile.resolveEquippedAccessories() }
    val mount = MountTier.forTier(profile.mountTier)
    val wing = WingHaloTier.forTier(profile.wingHaloTier)
    val pet = SpiritPetTier.forTier(profile.spiritPetTier)
    val loadout = remember(
        profile.equippedCosmeticId,
        profile.unlockedCosmetics,
        profile.mountTier,
        profile.wingHaloTier,
        profile.spiritPetTier,
        profile.equippedArtifact,
        profile.equippedDharma
    ) {
        VisualObjectRegistry.resolveLoadout(
            equippedCosmeticId = profile.equippedCosmeticId,
            unlockedCosmetics = profile.unlockedCosmetics,
            mountTier = mount,
            wingHaloTier = wing,
            spiritPetTier = pet,
            equippedArtifact = profile.equippedArtifact,
            equippedDharma = profile.equippedDharma
        )
    }

    // Single lightweight shared infinite transition for silky 60fps floating motion
    val infinite = rememberInfiniteTransition(label = "emperor_stage")
    val floatAnim by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
        label = "float"
    )
    val slowSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(28_000, easing = LinearEasing)),
        label = "spin"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // =========================================================================
        // FULL-BLEED CAPTURED IMMORTAL EMPEROR EXHIBITION CANVAS (ZERO UI CHROME!)
        // =========================================================================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(if (embeddedInHub && !captureControlsOpen) 16.dp else 0.dp))
                .drawWithContent {
                    captureLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(captureLayer)
                }
        ) {
            // 1. Full-Bleed Scenic Thiên Cung / Tiên Sơn / Hồng Mông Backdrop
            CachedAssetImage(
                assetKey = backdrop.assetKey,
                contentDescription = null,
                fallbackColor = Color(0xFF0A0912),
                fallbackLabel = "",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Dramatic dark-luxury cinematic vignette (keeps center illuminated, frames corners richly)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0x18141024),
                                Color(0x660B0815),
                                Color(0xCC07050E)
                            )
                        )
                    )
            )

            // 2. Unified Proportional Exhibition Canvas (adapts smoothly to 16:9, 19.5:9, 20:9, Tablet, Desktop, Portrait!)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!embeddedInHub || captureControlsOpen) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
            ) {
                val stageW = maxWidth
                val stageH = maxHeight
                val isLandscape = stageW >= stageH

                // Proportional Hero & Relic Sizing (Hero commands 68–72% of viewport height with airy non-clustered spacing!)
                val heroSize = (if (isLandscape) stageH * 0.71f else stageW * 0.66f).coerceIn(198.dp, 385.dp)
                val dharmaSize = (heroSize * 1.38f).coerceIn(265.dp, 510.dp)
                val wingSize = (heroSize * 1.16f).coerceIn(220.dp, 425.dp)
                val mountSize = (heroSize * 0.62f).coerceIn(118.dp, 232.dp)
                val petSize = (heroSize * 0.42f).coerceIn(84.dp, 162.dp)
                val weaponFloatSize = (heroSize * 0.27f).coerceIn(58.dp, 112.dp)
                val artifactFloatSize = (heroSize * 0.27f).coerceIn(56.dp, 108.dp)
                val relicSlotSize = (if (isLandscape) stageH * 0.145f else stageW * 0.138f).coerceIn(46.dp, 64.dp)
                val pillarOrbSize = (if (isLandscape) stageH * 0.155f else stageW * 0.142f).coerceIn(48.dp, 68.dp)
                // Use vertical utility column along left edge (Option 2) when height allows; else Option 1 bottom bar
                val useVerticalLeftTools = isLandscape && stageH >= 300.dp

                // Hero sits slightly left-of-center in Landscape when right plaque is visible, dead-center otherwise
                val heroCenterShiftX = if (isLandscape && showIdentityPlaque) -(stageW * 0.04f) else 0.dp

                // --- BACKGROUND AMBIENT CELESTIAL FORMATION + FLOATING SPIRIT MOTES ---
                if (showAuraAndEffects) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width * 0.5f + heroCenterShiftX.toPx()
                        val cy = size.height * 0.52f
                        val footY = cy + heroSize.toPx() * 0.38f

                        // Imperial spotlight beam behind Hero
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    XianxiaPalette.Gold.copy(alpha = 0.24f),
                                    realm.primaryColor.copy(alpha = 0.14f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, cy - 12.dp.toPx()),
                                radius = heroSize.toPx() * 0.92f
                            ),
                            radius = heroSize.toPx() * 0.92f,
                            center = Offset(cx, cy - 12.dp.toPx())
                        )

                        // 2.5D Perspective Glowing Golden Bagua Pedestal under Hero's feet
                        val pedR = heroSize.toPx() * 0.54f
                        withTransform({
                            translate(left = cx, top = footY)
                            scale(scaleX = 1f, scaleY = 0.34f, pivot = Offset.Zero)
                            rotate(degrees = slowSpin, pivot = Offset.Zero)
                        }) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(loadout.mount.accentColor.copy(alpha = 0.42f), Color.Transparent)
                                ),
                                radius = pedR,
                                center = Offset.Zero
                            )
                            drawCircle(XianxiaPalette.Gold.copy(alpha = 0.85f), radius = pedR, center = Offset.Zero, style = Stroke(width = 2.6.dp.toPx()))
                            drawCircle(realm.primaryColor.copy(alpha = 0.65f), radius = pedR * 0.76f, center = Offset.Zero, style = Stroke(width = 1.6.dp.toPx()))
                            for (i in 0 until 8) {
                                val a = i * (PI.toFloat() / 4f)
                                drawLine(
                                    XianxiaPalette.Gold.copy(alpha = 0.75f),
                                    Offset(cos(a) * pedR * 0.76f, sin(a) * pedR * 0.76f),
                                    Offset(cos(a) * pedR, sin(a) * pedR),
                                    strokeWidth = 2.dp.toPx()
                                )
                            }
                        }

                        // Subtle drifting golden & jade spirit dust motes
                        for (i in 0 until 16) {
                            val mx = ((i * 67 + 23) % 100) / 100f * size.width
                            val my = (((i * 41 + 17) % 100) / 100f * size.height + floatAnim * 10.dp.toPx() * ((i % 3) + 1)).coerceIn(0f, size.height)
                            val col = if (i % 3 == 0) XianxiaPalette.Gold else if (i % 3 == 1) realm.primaryColor else XianxiaPalette.Silver
                            val r = (1.6f + (i % 3) * 0.9f).dp.toPx()
                            drawCircle(col.copy(alpha = 0.25f), radius = r * 2.5f, center = Offset(mx, my))
                            drawCircle(col.copy(alpha = 0.78f), radius = r * 0.75f, center = Offset(mx, my))
                        }
                    }
                }

                // =============================================================
                // A. MONUMENTAL CENTER STAGE: PHÁP TƯỚNG + WINGS + MOUNT + HERO + WEAPON + ARTIFACT + PET
                // =============================================================
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(x = heroCenterShiftX, y = if (isLandscape) 4.dp else (-18).dp),
                    contentAlignment = Alignment.Center
                ) {
                    // 1. Colossal Translucent Pháp Tướng Thiên Địa Deity towering behind Hero
                    if (showAuraAndEffects) {
                        CachedAssetImage(
                            assetKey = loadout.dharma.assetKey,
                            contentDescription = loadout.dharma.displayName,
                            fallbackColor = loadout.dharma.accentColor,
                            fallbackLabel = "",
                            modifier = Modifier
                                .size(dharmaSize)
                                .graphicsLayer {
                                    alpha = 0.44f
                                    translationY = (-18).dp.toPx() + floatAnim * 5.dp.toPx()
                                }
                        )
                    }

                    // 2. Rotating Celestial Halo + Spread Real Tiên Dực / Đạo Hoàn behind shoulders
                    if (showAuraAndEffects) {
                        CachedAssetImage(
                            assetKey = loadout.wingOrHalo.assetKey,
                            contentDescription = loadout.wingOrHalo.displayName,
                            fallbackColor = loadout.wingOrHalo.accentColor,
                            fallbackLabel = "",
                            modifier = Modifier
                                .size(wingSize)
                                .graphicsLayer {
                                    alpha = 0.94f
                                    rotationZ = if (loadout.wingOrHalo.displayType == com.example.game.render.VisualDisplayType.HALO) slowSpin * 0.5f else 0f
                                    scaleX = if (loadout.wingOrHalo.displayType == com.example.game.render.VisualDisplayType.BACK_WING) 0.96f + 0.06f * floatAnim else 1f
                                    translationY = (-10).dp.toPx() + floatAnim * 3.dp.toPx()
                                }
                        )
                    }

                    // 3. Large Real Tọa Kỵ hovering majestically beneath Hero's feet
                    CachedAssetImage(
                        assetKey = loadout.mount.assetKey,
                        contentDescription = loadout.mount.displayName,
                        fallbackColor = loadout.mount.accentColor,
                        fallbackLabel = "",
                        modifier = Modifier
                            .size(mountSize)
                            .offset(y = heroSize * 0.34f)
                            .graphicsLayer { translationY = floatAnim * 3.5.dp.toPx() }
                    )

                    // 4. MASSIVE FULL-BODY HERO (Exact Equipped Skin + Majestic Stance!)
                    CachedAssetImage(
                        assetKey = loadout.skin.assetKey,
                        contentDescription = profile.accountName,
                        fallbackColor = realm.primaryColor,
                        fallbackLabel = "HERO",
                        modifier = Modifier
                            .size(heroSize)
                            .graphicsLayer {
                                scaleX = pose.scale
                                scaleY = pose.scale
                                rotationZ = pose.tiltDeg
                                translationY = floatAnim * pose.floatAmp.dp.toPx()
                            }
                    )

                    // 5. Floating Equipped Bản Mệnh Khí cleanly separated in upper-left sky (zero overlap with Hero/wings!)
                    val wpTier = XianxiaQualityTier.from(equippedWeapon.quality, equippedWeapon.enhanceLevel)
                    CachedAssetImage(
                        assetKey = equippedWeapon.assetKey,
                        contentDescription = equippedWeapon.name,
                        fallbackColor = wpTier.primaryColor,
                        fallbackLabel = "VK",
                        modifier = Modifier
                            .size(weaponFloatSize)
                            .offset(x = -heroSize * 0.58f, y = -heroSize * 0.28f)
                            .graphicsLayer {
                                rotationZ = -16f + floatAnim * 3.5f
                                translationY = floatAnim * (-6).dp.toPx()
                            }
                    )

                    // 6. Floating Tiên Thiên Chí Bảo placed cleanly high-right in open sky with soft feathered halo!
                    Box(
                        modifier = Modifier
                            .size(artifactFloatSize)
                            .offset(x = heroSize * 0.68f, y = -heroSize * 0.42f)
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                alpha = 0.92f
                                translationY = floatAnim * 5.dp.toPx()
                            }
                            .drawWithContent {
                                drawContent()
                                // Soft radial edge feather eliminates any harsh bright halo rim while keeping 100% of the bell sharp!
                                drawRect(
                                    brush = Brush.radialGradient(
                                        0.0f to Color.White,
                                        0.68f to Color.White,
                                        0.86f to Color.White.copy(alpha = 0.65f),
                                        0.98f to Color.Transparent
                                    ),
                                    blendMode = BlendMode.DstIn
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CachedAssetImage(
                            assetKey = loadout.artifact.assetKey,
                            contentDescription = loadout.artifact.displayName,
                            fallbackColor = loadout.artifact.accentColor,
                            fallbackLabel = "CB",
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // 7. Large Real Linh Sủng hovering gracefully with airy spacing on left flank!
                    CachedAssetImage(
                        assetKey = loadout.spiritPet.assetKey,
                        contentDescription = loadout.spiritPet.displayName,
                        fallbackColor = loadout.spiritPet.accentColor,
                        fallbackLabel = "LS",
                        modifier = Modifier
                            .size(petSize)
                            .offset(x = -heroSize * 0.56f, y = heroSize * 0.18f)
                            .graphicsLayer {
                                translationY = floatAnim * (-6.5f).dp.toPx()
                            }
                    )
                }

                // =============================================================
                // B. LEFT CRESCENT ARC — 6 FLOATING EQUIPPED GEAR RELICS (NO GRID TABLE!)
                // =============================================================
                if (showGearArc) {
                    val orderedSlots = listOf(
                        EquipmentSlot.WEAPON,
                        EquipmentSlot.SPIRIT_TALISMAN,
                        EquipmentSlot.BRACELET,
                        EquipmentSlot.RING_RIGHT,
                        EquipmentSlot.RING_LEFT,
                        EquipmentSlot.JADE_PENDANT
                    )
                    if (isLandscape) {
                        // Graceful left crescent arc curving around the Hero (leaves room for vertical tool rail on far left!)
                        val arcAnglesDeg = listOf(-52f, -31f, -10.5f, 10.5f, 31f, 52f)
                        val arcOriginX = if (useVerticalLeftTools) (stageW * 0.088f).coerceAtLeast(52.dp) else stageW * 0.03f
                        val arcCurveDepth = (stageW * 0.072f).coerceIn(30.dp, 76.dp)
                        val verticalSpan = (stageH * 0.40f).coerceIn(106.dp, 215.dp)

                        orderedSlots.forEachIndexed { idx, slot ->
                            val item = if (slot == EquipmentSlot.WEAPON) equippedWeapon else equippedAcc[slot]
                            val tier = if (item != null) XianxiaQualityTier.from(item.quality, item.enhanceLevel) else XianxiaQualityTier.PHAM_KHI
                            val rad = arcAnglesDeg[idx] * (PI.toFloat() / 180f)
                            val xOff = arcOriginX + arcCurveDepth * (1f - cos(rad))
                            val yOff = (stageH * 0.50f) + (verticalSpan * sin(rad)) - (relicSlotSize * 0.5f)
                            val staggerBob = floatAnim * (if (idx % 2 == 0) 2.2f else -2.2f)

                            XianxiaItemFrame(
                                tier = tier,
                                assetKey = item?.assetKey,
                                fallbackLabel = DaoistTitleResolver.shortSlotLabel(slot),
                                size = relicSlotSize,
                                badgeTopRight = item?.takeIf { it.enhanceLevel > 0 }?.let { "+${it.enhanceLevel}" },
                                animateHighTier = showAuraAndEffects && !captureControlsOpen,
                                emptySlotType = slot,
                                onClick = if (captureControlsOpen) null else { { if (item != null) inspectedGear = item else onOpenEquipment() } },
                                modifier = Modifier
                                    .offset(x = xOff, y = yOff)
                                    .graphicsLayer { translationY = staggerBob.dp.toPx() }
                            )
                        }
                    } else {
                        // Portrait: clean floating horizontal arc at bottom above dock
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 58.dp, start = 8.dp, end = 8.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            orderedSlots.forEach { slot ->
                                val item = if (slot == EquipmentSlot.WEAPON) equippedWeapon else equippedAcc[slot]
                                val tier = if (item != null) XianxiaQualityTier.from(item.quality, item.enhanceLevel) else XianxiaQualityTier.PHAM_KHI
                                XianxiaItemFrame(
                                    tier = tier,
                                    assetKey = item?.assetKey,
                                    fallbackLabel = DaoistTitleResolver.shortSlotLabel(slot),
                                    size = relicSlotSize,
                                    badgeTopRight = item?.takeIf { it.enhanceLevel > 0 }?.let { "+${it.enhanceLevel}" },
                                    animateHighTier = showAuraAndEffects && !captureControlsOpen,
                                    emptySlotType = slot,
                                    onClick = if (captureControlsOpen) null else { { if (item != null) inspectedGear = item else onOpenEquipment() } }
                                )
                            }
                        }
                    }
                }

                // =============================================================
                // C. RIGHT CELESTIAL MONUMENT — RADIANT GOLDEN CHIẾN LỰC + 5 FLOATING TREASURE ORBS
                // =============================================================
                if (showIdentityPlaque) {
                    Column(
                        modifier = Modifier
                            .align(if (isLandscape) Alignment.TopEnd else Alignment.TopCenter)
                            .padding(
                                top = if (isLandscape) 12.dp else 8.dp,
                                end = if (isLandscape) 14.dp else 0.dp
                            ),
                        horizontalAlignment = if (isLandscape) Alignment.End else Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        // Hero Name + Glowing Daoist Title Seal
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = title.accent.copy(alpha = 0.20f),
                                border = BorderStroke(1.dp, title.accent.copy(alpha = 0.85f))
                            ) {
                                Text(
                                    text = "✦ ${title.title} ✦",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold),
                                    color = title.accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = profile.accountName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    shadow = Shadow(Color.Black, Offset(0f, 2f), 6f)
                                ),
                                color = XianxiaPalette.Silver
                            )
                        }

                        // RADIANT GOLDEN CHIẾN LỰC CALLIGRAPHY MONUMENT (NO duplicate Realm line when TopBar already displays Realm!)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0x88140D05), Color(0xCC1C1306), Color(0xE8241707))
                                    )
                                )
                                .border(1.4.dp, XianxiaPalette.Gold.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                                .clickable(enabled = !captureControlsOpen) { showStatsModal = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CachedAssetImage(
                                assetKey = AssetLoader.KEY_UI_COMBAT_POWER,
                                contentDescription = "Chiến Lực",
                                fallbackColor = XianxiaPalette.Gold,
                                fallbackLabel = "⚔",
                                modifier = Modifier.size(36.dp)
                            )
                            Column(
                                horizontalAlignment = if (isLandscape) Alignment.End else Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "CHIẾN LỰC",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 2.4.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = XianxiaPalette.Gold.copy(alpha = 0.88f)
                                )
                                Text(
                                    text = formatCombatPowerDisplay(combatPower),
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.8.sp,
                                        shadow = Shadow(Color(0xDDFF9F00), Offset(0f, 0f), 16f)
                                    ),
                                    color = XianxiaPalette.Gold
                                )
                                // Only show Realm inside plaque when in standalone full-screen or photo capture (no TopBar)
                                if (!embeddedInHub || captureControlsOpen) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        XianxiaRealmCrest(realm = realm, size = 22.dp)
                                        Text(
                                            text = "${realm.majorRealmName.uppercase()} • ${realm.subStage.label}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold),
                                            color = realm.primaryColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5 FLOATING CIRCULAR TREASURE SHOWPIECE ORBS (Right Side — Pure Visuals, Tap to Upgrade/Switch!)
                if (showGearArc && isLandscape) {
                    val pillarOrbs = listOf(
                        Triple("MOUNT", loadout.mount.assetKey, loadout.mount.accentColor),
                        Triple("WING", loadout.wingOrHalo.assetKey, loadout.wingOrHalo.accentColor),
                        Triple("PET", loadout.spiritPet.assetKey, loadout.spiritPet.accentColor),
                        Triple("ARTIFACT", loadout.artifact.assetKey, loadout.artifact.accentColor),
                        Triple("DHARMA", loadout.dharma.assetKey, loadout.dharma.accentColor)
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = if (captureControlsOpen) 56.dp else 14.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pillarOrbs.take(3).forEachIndexed { idx, (key, asset, col) ->
                                FloatingTreasureOrb(
                                    assetKey = asset,
                                    accent = col,
                                    size = pillarOrbSize,
                                    bobPx = floatAnim * (if (idx % 2 == 0) 2.5f else -2.5f),
                                    enabled = !captureControlsOpen,
                                    onClick = { activePillarModal = key }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pillarOrbs.drop(3).forEachIndexed { idx, (key, asset, col) ->
                                FloatingTreasureOrb(
                                    assetKey = asset,
                                    accent = col,
                                    size = pillarOrbSize,
                                    bobPx = floatAnim * (if (idx % 2 == 0) -2.5f else 2.5f),
                                    enabled = !captureControlsOpen,
                                    onClick = { activePillarModal = key }
                                )
                            }
                        }
                    }
                }

                // Minimal Luxury Watermark ONLY during Photo Capture
                if (captureControlsOpen) {
                    Text(
                        text = "SPIN EVO • THIÊN CUNG BẢO ĐIỆN",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.8.sp
                        ),
                        color = XianxiaPalette.Gold.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 14.dp, bottom = 10.dp)
                    )
                }
            }
        }

        // =========================================================================
        // BALANCED CONTROLS (Option 2: Left Vertical Column + Prominent Centered XUẤT CHIẾN;
        // Fallback Option 1 on compact screens: Full-width balanced row!)
        // =========================================================================
        if (!captureControlsOpen) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!embeddedInHub) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
            ) {
                val useVerticalRail = maxWidth >= maxHeight && maxHeight >= 300.dp

                // Standalone Back Button (only when not embedded in Động Phủ)
                if (!embeddedInHub && onClose != null) {
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = Color(0xCC120E1C),
                        border = BorderStroke(1.dp, XianxiaPalette.Gold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = XianxiaPalette.Gold, modifier = Modifier.size(19.dp))
                        }
                    }
                }

                if (useVerticalRail) {
                    // OPTION 2 (Primary): Vertical utility column on far-left edge -> completely balanced stage!
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 6.dp, top = 26.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ShowcaseCircleTool(Icons.Rounded.Checkroom, "Ngoại trang", XianxiaPalette.MysticPurple) { showSkinPicker = true }
                        ShowcaseCircleTool(Icons.Rounded.Landscape, "Cảnh nền", XianxiaPalette.Azure) { backdropIdx++ }
                        ShowcaseCircleTool(Icons.Rounded.AutoAwesome, "Tư thế", XianxiaPalette.Jade) { poseIdx++ }
                        ShowcaseAssetTool(AssetLoader.KEY_UI_BAG, "Kho đồ", XianxiaPalette.Jade, onClick = onOpenEquipment)
                        ShowcaseCircleTool(
                            icon = Icons.Rounded.CameraAlt,
                            cd = "Chụp ảnh lưu/chia sẻ",
                            tint = XianxiaPalette.Gold,
                            tag = "showcase_photo_mode_btn"
                        ) { captureControlsOpen = true }
                    }

                    // Prominent, centered, softly glowing XUẤT CHIẾN CTA
                    if (onStartQuickMatch != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = XianxiaPalette.Gold.copy(alpha = 0.18f),
                            border = BorderStroke(1.5.dp, XianxiaPalette.Gold.copy(alpha = 0.85f)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                        ) {
                            Button(
                                onClick = onStartQuickMatch,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = XianxiaPalette.Gold,
                                    contentColor = Color(0xFF1A0F05)
                                ),
                                modifier = Modifier
                                    .padding(3.dp)
                                    .width(192.dp)
                                    .height(42.dp)
                                    .testTag("play_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(21.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "XUẤT CHIẾN",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                )
                            }
                        }
                    }
                } else {
                    // OPTION 1 (Responsive Fallback on Portrait / compact height): Balanced full-width row!
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            ShowcaseCircleTool(Icons.Rounded.Checkroom, "Ngoại trang", XianxiaPalette.MysticPurple) { showSkinPicker = true }
                            ShowcaseCircleTool(Icons.Rounded.Landscape, "Cảnh nền", XianxiaPalette.Azure) { backdropIdx++ }
                            ShowcaseCircleTool(Icons.Rounded.AutoAwesome, "Tư thế", XianxiaPalette.Jade) { poseIdx++ }
                            ShowcaseAssetTool(AssetLoader.KEY_UI_BAG, "Kho đồ", XianxiaPalette.Jade, onClick = onOpenEquipment)
                            ShowcaseCircleTool(
                                icon = Icons.Rounded.CameraAlt,
                                cd = "Chụp ảnh lưu/chia sẻ",
                                tint = XianxiaPalette.Gold,
                                tag = "showcase_photo_mode_btn"
                            ) { captureControlsOpen = true }
                        }
                        if (onStartQuickMatch != null) {
                            Button(
                                onClick = onStartQuickMatch,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = XianxiaPalette.Gold,
                                    contentColor = Color(0xFF1A0F05)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("play_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("XUẤT CHIẾN", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black))
                            }
                        }
                    }
                }
            }
        } else {
            // CLEAN PHOTO CAPTURE BAR (NOT included in captureLayer!)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xE0100C18),
                border = BorderStroke(1.2.dp, XianxiaPalette.Gold.copy(alpha = 0.75f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 8.dp, start = 10.dp, end = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShowcasePhotoChip(Icons.Rounded.Landscape, backdrop.displayName, XianxiaPalette.Azure) { backdropIdx++ }
                    ShowcasePhotoChip(if (showGearArc) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, "Bảo vật", XianxiaPalette.Jade) { showGearArc = !showGearArc }
                    ShowcasePhotoChip(Icons.Rounded.AutoAwesome, if (showAuraAndEffects) "Hiệu ứng" else "Tắt hiệu ứng", XianxiaPalette.MysticPurple) { showAuraAndEffects = !showAuraAndEffects }
                    ShowcasePhotoChip(Icons.Rounded.Badge, if (showIdentityPlaque) "Danh hiệu" else "Ẩn tên", XianxiaPalette.Silver) { showIdentityPlaque = !showIdentityPlaque }

                    Button(
                        onClick = {
                            scope.launch {
                                val res = runCatching { captureLayer.toImageBitmap().asAndroidBitmap() }
                                    .fold(
                                        onSuccess = { bmp -> ShowcasePhotoExporter.saveBitmapToGallery(context, bmp) },
                                        onFailure = { Result.failure(it) }
                                    )
                                onPhotoFeedback(res.getOrElse { "Lỗi lưu ảnh: ${it.message}" })
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = XianxiaPalette.Gold, contentColor = Color(0xFF1A0F05)),
                        modifier = Modifier.height(34.dp).testTag("showcase_save_photo_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Lưu Ảnh", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold))
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val res = runCatching { captureLayer.toImageBitmap().asAndroidBitmap() }
                                    .fold(
                                        onSuccess = { bmp -> ShowcasePhotoExporter.shareBitmap(context, bmp, profile.accountName, combatPower) },
                                        onFailure = { Result.failure(it) }
                                    )
                                onPhotoFeedback(res.getOrElse { "Lỗi chia sẻ: ${it.message}" })
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = XianxiaPalette.Azure, contentColor = Color(0xFF07131C)),
                        modifier = Modifier.height(34.dp).testTag("showcase_share_photo_btn")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Chia Sẻ", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold))
                    }
                    ShowcaseCircleTool(Icons.Rounded.Close, "Đóng", XianxiaPalette.Crimson) { captureControlsOpen = false }
                }
            }
        }

        // =========================================================================
        // CLEAN DETAIL & UPGRADE POPUPS (Triggered only when tapping relics / power)
        // =========================================================================
        inspectedGear?.let { gear ->
            ShowcaseItemQuickPopup(
                item = gear,
                onOpenEquipment = { inspectedGear = null; onOpenEquipment() },
                onDismiss = { inspectedGear = null }
            )
        }
        if (showStatsModal) {
            ShowcaseStatsDetailPopup(
                profile = profile,
                combatPower = combatPower,
                onDismiss = { showStatsModal = false }
            )
        }
        if (showSkinPicker) {
            ShowcaseSkinPickerPopup(
                profile = profile,
                onSelectSkin = { onEquipCosmetic(it); showSkinPicker = false },
                onDismiss = { showSkinPicker = false }
            )
        }
        activePillarModal?.let { kind ->
            ShowcasePillarQuickPopup(
                kind = kind,
                profile = profile,
                onUpgradeMount = onUpgradeMount,
                onUpgradeWingHalo = onUpgradeWingHalo,
                onUpgradeSpiritPet = onUpgradeSpiritPet,
                onEquipArtifact = onEquipArtifact,
                onEquipDharma = onEquipDharma,
                onDismiss = { activePillarModal = null }
            )
        }
    }
}

private fun formatCombatPowerDisplay(power: Int): String =
    if (power >= 10_000) "%.2f VẠN".format(power / 10_000.0) else "%,d".format(power)

@Composable
private fun FloatingTreasureOrb(
    assetKey: String,
    accent: Color,
    size: Dp,
    bobPx: Float,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { translationY = bobPx.dp.toPx() }
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = 0.28f), Color(0xCC120D1D), Color(0xEE0B0814))
                )
            )
            .border(1.6.dp, accent.copy(alpha = 0.85f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        CachedAssetImage(
            assetKey = assetKey,
            contentDescription = null,
            fallbackColor = accent,
            fallbackLabel = "★",
            modifier = Modifier.size(size * 0.78f)
        )
    }
}

@Composable
private fun ShowcaseAssetTool(
    assetKey: String,
    cd: String,
    tint: Color,
    tag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0xDC130F1D),
        border = BorderStroke(1.2.dp, tint.copy(alpha = 0.80f)),
        modifier = Modifier
            .size(34.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
    ) {
        Box(contentAlignment = Alignment.Center) {
            CachedAssetImage(
                assetKey = assetKey,
                contentDescription = cd,
                fallbackColor = tint,
                fallbackLabel = cd.take(1),
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
private fun ShowcaseCircleTool(
    icon: ImageVector,
    cd: String,
    tint: Color,
    tag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0xDC130F1D),
        border = BorderStroke(1.1.dp, tint.copy(alpha = 0.75f)),
        modifier = Modifier
            .size(34.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = cd, tint = tint, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun ShowcasePhotoChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = Color(0xCC1B1626),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.65f)),
        modifier = Modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = tint, maxLines = 1)
        }
    }
}

@Composable
private fun ShowcaseItemQuickPopup(
    item: EquipmentInstance,
    onOpenEquipment: () -> Unit,
    onDismiss: () -> Unit
) {
    val tier = XianxiaQualityTier.from(item.quality, item.enhanceLevel)
    val stats = remember(item) { item.computeStats() }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xAA06050A)).clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xF515111F),
            border = BorderStroke(1.8.dp, tier.primaryColor),
            modifier = Modifier.padding(20.dp).clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(16.dp).width(300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    XianxiaItemFrame(tier, item.assetKey, item.name.take(2), size = 64.dp, badgeTopRight = if (item.enhanceLevel > 0) "+${item.enhanceLevel}" else null)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = tier.primaryColor)
                        Text("${tier.displayName} • ${DaoistTitleResolver.xianxiaSlotName(item.slot)}", style = MaterialTheme.typography.labelSmall, color = XianxiaPalette.Silver)
                    }
                }
                stats.summaryLines().forEach { line ->
                    Text("• $line", style = MaterialTheme.typography.labelMedium, color = XianxiaPalette.Jade)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenEquipment,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = XianxiaPalette.Gold, contentColor = Color(0xFF1A0F05))
                    ) { Text("Cường Hóa / Đổi", fontWeight = FontWeight.ExtraBold) }
                    OutlinedButton(onClick = onDismiss) { Text("Đóng", color = XianxiaPalette.Silver) }
                }
            }
        }
    }
}

@Composable
private fun ShowcaseStatsDetailPopup(
    profile: SaveProfile,
    combatPower: Int,
    onDismiss: () -> Unit
) {
    val cs = remember(profile) { CharacterStats().apply { resetToBase(profile.computeMetaBonuses()) } }
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xAA06050A)).clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xF515111F),
            border = BorderStroke(1.6.dp, XianxiaPalette.Gold),
            modifier = Modifier.padding(20.dp).clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(16.dp).width(310.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("CHI TIẾT CHIẾN LỰC • %,d".format(combatPower), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Gold)
                StatDetailLine("Sinh Lực (HP)", "${cs.maxHp.roundToInt()}", XianxiaPalette.Jade)
                StatDetailLine("Sát Thương (ATK/DMG)", "${(cs.damageMultiplier * 100f).roundToInt()}%", XianxiaPalette.FlameOrange)
                StatDetailLine("Phòng Ngự (DEF/Giáp)", "${cs.armor.roundToInt()}", XianxiaPalette.Azure)
                StatDetailLine("Bạo Kích (Crit)", "${(cs.critRate * 100f).roundToInt()}% / ${(cs.critDamage * 100f).roundToInt()}%", XianxiaPalette.Gold)
                StatDetailLine("Giảm Hồi Chiêu (CDR)", "${(cs.cooldownReduction * 100f).roundToInt()}%", XianxiaPalette.MysticPurple)
                StatDetailLine("Tốc Độ Di Chuyển", "${cs.finalMoveSpeed().roundToInt()}", XianxiaPalette.Silver)
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Đóng", color = XianxiaPalette.Gold) }
            }
        }
    }
}

@Composable
private fun StatDetailLine(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = XianxiaPalette.Muted, fontSize = 12.sp)
        Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun ShowcaseSkinPickerPopup(
    profile: SaveProfile,
    onSelectSkin: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xAA06050A)).clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xF515111F),
            border = BorderStroke(1.6.dp, XianxiaPalette.MysticPurple),
            modifier = Modifier.padding(16.dp).clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(14.dp).width(360.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("NGOẠI TRANG NHÂN VẬT", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Gold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeroCosmeticRegistry.allSkins.forEach { skin ->
                        val owned = skin.cosmeticId == null || skin.cosmeticId in profile.unlockedCosmetics
                        val selected = profile.equippedCosmeticId == skin.cosmeticId
                        val tier = XianxiaQualityTier.from(skin.quality, 0)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            XianxiaItemFrame(
                                tier = tier,
                                assetKey = skin.assetKey,
                                fallbackLabel = "SK",
                                size = 72.dp,
                                selected = selected,
                                badgeTopRight = if (!owned) "🔒" else if (selected) "✓" else null,
                                onClick = { onSelectSkin(skin.cosmeticId) }
                            )
                            Text(
                                skin.displayName,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                color = if (owned) tier.primaryColor else XianxiaPalette.Muted,
                                maxLines = 1
                            )
                        }
                    }
                }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Đóng", color = XianxiaPalette.Silver) }
            }
        }
    }
}

@Composable
private fun ShowcasePillarQuickPopup(
    kind: String,
    profile: SaveProfile,
    onUpgradeMount: () -> Unit,
    onUpgradeWingHalo: () -> Unit,
    onUpgradeSpiritPet: () -> Unit,
    onEquipArtifact: (SupremeArtifactId) -> Unit,
    onEquipDharma: (DharmaFormId) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xAA06050A)).clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xF515111F),
            border = BorderStroke(1.6.dp, XianxiaPalette.Gold),
            modifier = Modifier.padding(16.dp).clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(16.dp).width(350.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (kind) {
                    "MOUNT" -> {
                        val cur = MountTier.forTier(profile.mountTier)
                        val next = cur.next()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CachedAssetImage(XianxiaExpansionArtResolver.mountKey(cur.tier), cur.displayName, cur.color, "TK", Modifier.size(64.dp))
                            Column {
                                Text("TỌA KỴ • ${cur.displayName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = cur.color)
                                Text("+${(cur.moveSpeedBonus * 100).roundToInt()}% Tốc • +${cur.flatHpBonus.roundToInt()} HP • -${(cur.contactDamageReduction * 100).roundToInt()}% ST", color = XianxiaPalette.Silver, fontSize = 11.sp)
                            }
                        }
                        if (next != null) {
                            Button(onClick = onUpgradeMount, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = cur.color, contentColor = Color(0xFF120C14))) {
                                Text("Tiến Hóa → ${next.displayName} (${next.upgradeLinhThach} LT • ${next.upgradeLinhThao} Thảo)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            }
                        }
                    }
                    "WING" -> {
                        val cur = WingHaloTier.forTier(profile.wingHaloTier)
                        val next = cur.next()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CachedAssetImage(XianxiaExpansionArtResolver.wingKey(cur.tier), cur.displayName, cur.color, "TD", Modifier.size(64.dp))
                            Column {
                                Text("TIÊN DỰC • ${cur.displayName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = cur.color)
                                Text("+${(cur.damageBonus * 100).roundToInt()}% ST Pháp Thuật • -${(cur.cdrBonus * 100).roundToInt()}% Hồi Chiêu", color = XianxiaPalette.Silver, fontSize = 11.sp)
                            }
                        }
                        if (next != null) {
                            Button(onClick = onUpgradeWingHalo, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = cur.color, contentColor = Color(0xFF120C14))) {
                                Text("Thăng Bậc → ${next.displayName} (${next.upgradeLinhThach} LT • ${next.upgradeTienTinh} Tinh)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            }
                        }
                    }
                    "PET" -> {
                        val cur = SpiritPetTier.forTier(profile.spiritPetTier)
                        val next = cur.next()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CachedAssetImage(XianxiaExpansionArtResolver.petKey(cur.tier), cur.displayName, cur.color, "LS", Modifier.size(64.dp))
                            Column {
                                Text("LINH SỦNG • ${cur.displayName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = cur.color)
                                Text("+${(cur.critBonus * 100).roundToInt()}% Bạo Kích • +${(cur.magnetBonus * 100).roundToInt()}% Hút EXP", color = XianxiaPalette.Silver, fontSize = 11.sp)
                            }
                        }
                        if (next != null) {
                            Button(onClick = onUpgradeSpiritPet, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = cur.color, contentColor = Color(0xFF120C14))) {
                                Text("Tiến Hóa → ${next.displayName} (${next.upgradeLinhThach} LT • ${next.upgradeLinhThao} Thảo)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            }
                        }
                    }
                    "ARTIFACT" -> {
                        Text("TIÊN THIÊN CHÍ BẢO", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Gold)
                        SupremeArtifactId.entries.forEach { art ->
                            val unlocked = profile.tuViLevel >= art.unlockTuViLevel
                            val sel = profile.equippedArtifact == art
                            Surface(
                                onClick = { onEquipArtifact(art) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) art.color.copy(alpha = 0.22f) else Color(0xFF1D1829),
                                border = BorderStroke(1.dp, if (sel) art.color else Color(0xFF3E384E)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(7.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CachedAssetImage(XianxiaExpansionArtResolver.artifactKey(art), art.displayName, art.color, "CB", Modifier.size(34.dp))
                                    Text(art.displayName, color = if (unlocked) art.color else XianxiaPalette.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    Text(if (sel) "Đang dùng" else if (unlocked) "${art.cooldownSec.roundToInt()}s" else "🔒 TV ${art.unlockTuViLevel}", color = XianxiaPalette.Silver, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                    else -> {
                        Text("PHÁP TƯỚNG THIÊN ĐỊA (8s • x3 ST • Bất Tử)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Gold)
                        DharmaFormId.entries.forEach { form ->
                            val unlocked = profile.tuViLevel >= form.unlockTuViLevel
                            val sel = profile.equippedDharma == form
                            Surface(
                                onClick = { onEquipDharma(form) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) form.color.copy(alpha = 0.22f) else Color(0xFF1D1829),
                                border = BorderStroke(1.dp, if (sel) form.color else Color(0xFF3E384E)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(7.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CachedAssetImage(XianxiaExpansionArtResolver.dharmaKey(form), form.displayName, form.color, "PT", Modifier.size(34.dp))
                                    Text(form.displayName, color = if (unlocked) form.color else XianxiaPalette.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    Text(if (sel) "Đang dùng" else if (unlocked) "Chọn" else "🔒 TV ${form.unlockTuViLevel}", color = XianxiaPalette.Silver, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Đóng", color = XianxiaPalette.Silver) }
            }
        }
    }
}
