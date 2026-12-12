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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.game.stats.CharacterStats
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ShowcasePose(val label: String, val scale: Float, val floatAmp: Float) {
    MAJESTIC("Uy Nghi", 1.0f, 5f),
    SWORD_STANCE("Ngự Kiếm", 1.06f, 9f),
    MEDITATION("Thiền Định", 0.96f, 12f)
}

enum class ShowcasePhotoLayout(val label: String) {
    FULL_PROFILE("Toàn Cảnh 16:9"),
    CINEMATIC_PORTRAIT("Chân Dung")
}

/**
 * Premium Visual-First MMORPG Character Showcase & Photo Capture/Share Stage (Section 4).
 * Can be embedded directly as the Hero Showcase inside Động Phủ OR opened full-screen.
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
    var photoMode by remember { mutableStateOf(false) }
    var backdropIdx by remember { mutableIntStateOf(0) }
    var poseIdx by remember { mutableIntStateOf(0) }
    var showGear by remember { mutableStateOf(true) }
    var showAura by remember { mutableStateOf(true) }
    var photoLayout by remember { mutableStateOf(ShowcasePhotoLayout.FULL_PROFILE) }
    var inspectedGear by remember { mutableStateOf<EquipmentInstance?>(null) }
    var showStatsModal by remember { mutableStateOf(false) }
    var activePillarModal by remember { mutableStateOf<String?>(null) }
    var showSkinPicker by remember { mutableStateOf(false) }

    if (photoMode) {
        BackHandler { photoMode = false }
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
    val skin = remember(profile.equippedCosmeticId, profile.unlockedCosmetics) { HeroCosmeticRegistry.resolveActiveSkin(profile) }
    val meta = remember(profile) { profile.computeMetaBonuses() }
    val combatPower = remember(meta, profile.tuViLevel) { AccountStatsManager.computeCombatPower(meta, profile.tuViLevel) }
    val equippedWeapon = remember(profile) { profile.resolveEquippedWeapon() }
    val equippedAcc = remember(profile) { profile.resolveEquippedAccessories() }
    val mount = MountTier.forTier(profile.mountTier)
    val wing = WingHaloTier.forTier(profile.wingHaloTier)
    val pet = SpiritPetTier.forTier(profile.spiritPetTier)

    val floatAnim = rememberInfiniteTransition(label = "hero_float").animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
        label = "bob"
    ).value

    Box(modifier = Modifier.fillMaxSize()) {
        // =========================================================================
        // CAPTURED SHOWCASE POSTER CANVAS (Zero controls or navigation buttons!)
        // =========================================================================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(if (embeddedInHub && !photoMode) 18.dp else 0.dp))
                .drawWithContent {
                    captureLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(captureLayer)
                }
        ) {
            // 1. Scenic Xianxia Backdrop Artwork + Atmospheric Depth
            CachedAssetImage(
                assetKey = backdrop.assetKey,
                contentDescription = null,
                fallbackColor = Color(0xFF100E19),
                fallbackLabel = "",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(backdrop.topTint, Color(0x550D0B16), backdrop.bottomTint)
                        )
                    )
            )
            // Subtle drifting spirit particles (static-lightweight for 60fps)
            if (showAura) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    for (i in 0 until 14) {
                        val px = ((i * 73 + 31) % 100) / 100f * w
                        val py = (((i * 47 + 19) % 100) / 100f * h + floatAnim * 12f * ((i % 3) + 1)).coerceIn(0f, h)
                        val r = (2f + (i % 3) * 1.4f).dp.toPx()
                        drawCircle(backdrop.accentColor.copy(alpha = 0.28f), radius = r * 2.2f, center = Offset(px, py))
                        drawCircle(XianxiaPalette.Silver.copy(alpha = 0.7f), radius = r * 0.7f, center = Offset(px, py))
                    }
                }
            }

            // 2. Responsive 3-Zone Showcase Layout (Landscape 16:9..20:9 + Portrait fallback)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!embeddedInHub || photoMode) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                val isLandscape = maxWidth >= maxHeight
                val compactCinematic = photoMode && photoLayout == ShowcasePhotoLayout.CINEMATIC_PORTRAIT

                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // LEFT ZONE: 6 Ornate Equipment Slots
                        if (showGear && !compactCinematic) {
                            ShowcaseGearColumn(
                                equippedWeapon = equippedWeapon,
                                equippedAcc = equippedAcc,
                                photoMode = photoMode,
                                onInspect = { inspectedGear = it },
                                onOpenEquipment = onOpenEquipment,
                                modifier = Modifier.weight(0.72f)
                            )
                        }

                        // CENTER ZONE (46–55%): Full-Body Hero Pedestal, Halos, Weapon & Title
                        ShowcaseHeroCenterStage(
                            profile = profile,
                            skin = skin,
                            realm = realm,
                            title = title,
                            equippedWeapon = equippedWeapon,
                            mount = mount,
                            wing = wing,
                            pet = pet,
                            pose = pose,
                            floatAnim = floatAnim,
                            showAura = showAura,
                            combatPower = if (compactCinematic) combatPower else null,
                            modifier = Modifier.weight(if (compactCinematic) 1.8f else 1.25f)
                        )

                        // RIGHT ZONE: Radiant Combat Power, Realm Crest & 5 Immortal Pillars
                        if (!compactCinematic) {
                            ShowcasePowerAndPillarsColumn(
                                profile = profile,
                                realm = realm,
                                combatPower = combatPower,
                                mount = mount,
                                wing = wing,
                                pet = pet,
                                photoMode = photoMode,
                                onOpenStats = { showStatsModal = true },
                                onOpenPillar = { activePillarModal = it },
                                modifier = Modifier.weight(0.92f)
                            )
                        }
                    }
                } else {
                    // Portrait responsive layout (no squishing, clean 2-band showcase)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ShowcaseHeroCenterStage(
                            profile = profile,
                            skin = skin,
                            realm = realm,
                            title = title,
                            equippedWeapon = equippedWeapon,
                            mount = mount,
                            wing = wing,
                            pet = pet,
                            pose = pose,
                            floatAnim = floatAnim,
                            showAura = showAura,
                            combatPower = combatPower,
                            modifier = Modifier.fillMaxWidth().height(275.dp)
                        )
                        if (showGear && !compactCinematic) {
                            ShowcaseGearHorizontalRow(
                                equippedWeapon = equippedWeapon,
                                equippedAcc = equippedAcc,
                                photoMode = photoMode,
                                onInspect = { inspectedGear = it },
                                onOpenEquipment = onOpenEquipment
                            )
                        }
                        if (!compactCinematic) {
                            ShowcasePowerAndPillarsColumn(
                                profile = profile,
                                realm = realm,
                                combatPower = combatPower,
                                mount = mount,
                                wing = wing,
                                pet = pet,
                                photoMode = photoMode,
                                onOpenStats = { showStatsModal = true },
                                onOpenPillar = { activePillarModal = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Subtle Elegant Watermark ONLY in Photo Capture Mode
                if (photoMode) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "SPIN EVO • TU TIÊN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.6.sp
                            ),
                            color = XianxiaPalette.Gold.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }

        // =========================================================================
        // FLOATING INTERACTIVE CONTROLS (Excluded completely from captureLayer!)
        // =========================================================================
        if (!photoMode) {
            // Top-Left Back (if standalone) + Top-Right Icon Action Strip (Skin, Backdrop, Pose, Photo)
            if (!embeddedInHub && onClose != null) {
                Surface(
                    onClick = onClose,
                    shape = CircleShape,
                    color = Color(0xCC14101D),
                    border = BorderStroke(1.dp, XianxiaPalette.Gold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(12.dp)
                        .size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = XianxiaPalette.Gold)
                    }
                }
            }

            // Minimal Visual-First Floating Showcase Toolbar (Top-End)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(if (!embeddedInHub) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ShowcaseIconTool(Icons.Rounded.Checkroom, "Ngoại trang", XianxiaPalette.MysticPurple) { showSkinPicker = true }
                ShowcaseIconTool(Icons.Rounded.Landscape, "Cảnh nền", XianxiaPalette.Azure) { backdropIdx++ }
                ShowcaseIconTool(Icons.Rounded.AutoAwesome, "Tư thế", XianxiaPalette.Jade) { poseIdx++ }
                ShowcaseIconTool(Icons.Rounded.Inventory2, "Kho đồ", XianxiaPalette.FlameOrange, onOpenEquipment)
                // Primary Photo / Share Showcase Trigger
                Surface(
                    onClick = { photoMode = true },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xE82A1E0A),
                    border = BorderStroke(1.4.dp, XianxiaPalette.Gold),
                    modifier = Modifier.height(34.dp).testTag("showcase_photo_mode_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = "Chụp ảnh", tint = XianxiaPalette.Gold, modifier = Modifier.size(16.dp))
                        Text("Khoe Ảnh", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Gold)
                    }
                }
            }

            // Bottom-Center Quick Battle Launch CTA (when embedded inside Động Phủ)
            if (onStartQuickMatch != null) {
                Button(
                    onClick = onStartQuickMatch,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = XianxiaPalette.Gold, contentColor = Color(0xFF1A0F05)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .height(40.dp)
                        .testTag("play_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("XUẤT CHIẾN", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold))
                }
            }
        } else {
            // CLEAN PHOTO MODE OVERLAY CONTROLS (NOT included in captureLayer PNG!)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xDD100C18),
                border = BorderStroke(1.2.dp, XianxiaPalette.Gold.copy(alpha = 0.7f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 10.dp, start = 10.dp, end = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShowcasePhotoChip(Icons.Rounded.Landscape, backdrop.displayName, XianxiaPalette.Azure) { backdropIdx++ }
                    ShowcasePhotoChip(if (showGear) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, "Trang bị", XianxiaPalette.Jade) { showGear = !showGear }
                    ShowcasePhotoChip(Icons.Rounded.AutoAwesome, if (showAura) "Hào quang" else "Tắt quang", XianxiaPalette.MysticPurple) { showAura = !showAura }
                    ShowcasePhotoChip(Icons.Rounded.BarChart, photoLayout.label, XianxiaPalette.Silver) {
                        photoLayout = if (photoLayout == ShowcasePhotoLayout.FULL_PROFILE) ShowcasePhotoLayout.CINEMATIC_PORTRAIT else ShowcasePhotoLayout.FULL_PROFILE
                    }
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
                    ShowcaseIconTool(Icons.Rounded.Close, "Thoát chụp", XianxiaPalette.Crimson) { photoMode = false }
                }
            }
        }

        // =========================================================================
        // CLEAN POPUPS (Item Detail, Combat Power Stats, Pillar Upgrade, Skin Picker)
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

@Composable
private fun ShowcaseGearColumn(
    equippedWeapon: EquipmentInstance,
    equippedAcc: Map<EquipmentSlot, EquipmentInstance>,
    photoMode: Boolean,
    onInspect: (EquipmentInstance) -> Unit,
    onOpenEquipment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val orderedSlots = listOf(
        EquipmentSlot.WEAPON,
        EquipmentSlot.SPIRIT_TALISMAN,
        EquipmentSlot.BRACELET,
        EquipmentSlot.RING_RIGHT,
        EquipmentSlot.RING_LEFT,
        EquipmentSlot.JADE_PENDANT
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        orderedSlots.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { slot ->
                    val item = if (slot == EquipmentSlot.WEAPON) equippedWeapon else equippedAcc[slot]
                    val tier = if (item != null) XianxiaQualityTier.from(item.quality, item.enhanceLevel) else XianxiaQualityTier.PHAM_KHI
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        XianxiaItemFrame(
                            tier = tier,
                            assetKey = item?.assetKey,
                            fallbackLabel = DaoistTitleResolver.xianxiaSlotName(slot).take(4),
                            size = 58.dp,
                            badgeTopRight = item?.takeIf { it.enhanceLevel > 0 }?.let { "+${it.enhanceLevel}" },
                            animateHighTier = !photoMode,
                            onClick = if (photoMode) null else { { if (item != null) onInspect(item) else onOpenEquipment() } }
                        )
                        Text(
                            text = DaoistTitleResolver.xianxiaSlotName(slot),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                            color = if (item != null) tier.primaryColor else XianxiaPalette.Muted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShowcaseGearHorizontalRow(
    equippedWeapon: EquipmentInstance,
    equippedAcc: Map<EquipmentSlot, EquipmentInstance>,
    photoMode: Boolean,
    onInspect: (EquipmentInstance) -> Unit,
    onOpenEquipment: () -> Unit
) {
    val orderedSlots = listOf(
        EquipmentSlot.WEAPON,
        EquipmentSlot.SPIRIT_TALISMAN,
        EquipmentSlot.BRACELET,
        EquipmentSlot.RING_RIGHT,
        EquipmentSlot.RING_LEFT,
        EquipmentSlot.JADE_PENDANT
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
    ) {
        orderedSlots.forEach { slot ->
            val item = if (slot == EquipmentSlot.WEAPON) equippedWeapon else equippedAcc[slot]
            val tier = if (item != null) XianxiaQualityTier.from(item.quality, item.enhanceLevel) else XianxiaQualityTier.PHAM_KHI
            XianxiaItemFrame(
                tier = tier,
                assetKey = item?.assetKey,
                fallbackLabel = DaoistTitleResolver.xianxiaSlotName(slot).take(3),
                size = 54.dp,
                badgeTopRight = item?.takeIf { it.enhanceLevel > 0 }?.let { "+${it.enhanceLevel}" },
                animateHighTier = !photoMode,
                onClick = if (photoMode) null else { { if (item != null) onInspect(item) else onOpenEquipment() } }
            )
        }
    }
}

@Composable
private fun ShowcaseHeroCenterStage(
    profile: SaveProfile,
    skin: HeroSkinSpec,
    realm: com.example.game.cultivation.TuViRealmInfo,
    title: DaoistTitle,
    equippedWeapon: EquipmentInstance,
    mount: MountTier,
    wing: WingHaloTier,
    pet: SpiritPetTier,
    pose: ShowcasePose,
    floatAnim: Float,
    showAura: Boolean,
    combatPower: Int?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Hero Name + Glowing Daoist Title Seal
        Text(
            text = profile.accountName,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp),
            color = XianxiaPalette.Silver
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = title.accent.copy(alpha = 0.16f),
            border = BorderStroke(1.1.dp, title.accent.copy(alpha = 0.85f))
        ) {
            Text(
                text = "✦ ${title.title} ✦",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                color = title.accent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
            )
        }

        // Large Full-Body Hero Pedestal
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (showAura) {
                CelestialFormationHalo(
                    primaryColor = wing.color,
                    secondaryColor = realm.primaryColor,
                    animate = true,
                    modifier = Modifier.size(210.dp)
                )
                // Real Tiên Dực / Đạo Hoàn artwork floating gracefully behind Hero!
                CachedAssetImage(
                    assetKey = XianxiaExpansionArtResolver.wingKey(wing.tier),
                    contentDescription = wing.displayName,
                    fallbackColor = wing.color,
                    fallbackLabel = "",
                    modifier = Modifier
                        .size(182.dp)
                        .graphicsLayer {
                            alpha = 0.88f
                            translationY = -10f + floatAnim * 4f
                        }
                )
            }

            // Real Tọa Kỵ artwork + luminous pedestal under Hero's feet!
            if (showAura) {
                Canvas(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).size(156.dp, 34.dp)) {
                    drawOval(
                        brush = Brush.radialGradient(listOf(mount.color.copy(alpha = 0.42f), Color.Transparent)),
                        topLeft = Offset.Zero,
                        size = size
                    )
                    drawOval(mount.color.copy(alpha = 0.80f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.8.dp.toPx()))
                }
                CachedAssetImage(
                    assetKey = XianxiaExpansionArtResolver.mountKey(mount.tier),
                    contentDescription = mount.displayName,
                    fallbackColor = mount.color,
                    fallbackLabel = "",
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                        .size(92.dp)
                        .graphicsLayer { translationY = floatAnim * 3f }
                )
            }

            // Full-Body Hero Sprite (Reflects real owned cosmetic skin!)
            CachedAssetImage(
                assetKey = skin.assetKey,
                contentDescription = profile.accountName,
                fallbackColor = realm.primaryColor,
                fallbackLabel = "HERO",
                modifier = Modifier
                    .size(164.dp)
                    .graphicsLayer {
                        scaleX = pose.scale
                        scaleY = pose.scale
                        translationY = floatAnim * pose.floatAmp
                    }
            )

            // Floating Equipped Main Weapon beside Hero
            val wpTier = XianxiaQualityTier.from(equippedWeapon.quality, equippedWeapon.enhanceLevel)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = (-16).dp, y = (floatAnim * -6f).dp)
            ) {
                CachedAssetImage(
                    assetKey = equippedWeapon.assetKey,
                    contentDescription = equippedWeapon.name,
                    fallbackColor = wpTier.primaryColor,
                    fallbackLabel = "VK",
                    modifier = Modifier.size(56.dp)
                )
            }

            // Real Linh Sủng (Spirit Pet) floating beside Hero!
            if (showAura) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 18.dp, y = (18f + floatAnim * 7f).dp)
                        .size(58.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CachedAssetImage(
                        assetKey = XianxiaExpansionArtResolver.petKey(pet.tier),
                        contentDescription = pet.displayName,
                        fallbackColor = pet.color,
                        fallbackLabel = "LS",
                        modifier = Modifier.size(56.dp)
                    )
                }
            }
        }

        if (combatPower != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xCC18120B),
                border = BorderStroke(1.2.dp, XianxiaPalette.Gold)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(realm.fullTitle, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = realm.primaryColor)
                    Text("CHIẾN LỰC $combatPower", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Gold)
                }
            }
        }
    }
}

@Composable
private fun ShowcasePowerAndPillarsColumn(
    profile: SaveProfile,
    realm: com.example.game.cultivation.TuViRealmInfo,
    combatPower: Int,
    mount: MountTier,
    wing: WingHaloTier,
    pet: SpiritPetTier,
    photoMode: Boolean,
    onOpenStats: () -> Unit,
    onOpenPillar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Prominent Combat Power Plaque
        Surface(
            onClick = if (photoMode) ({}) else onOpenStats,
            shape = RoundedCornerShape(16.dp),
            color = Color(0xDD1A130C),
            border = BorderStroke(1.6.dp, XianxiaPalette.Gold),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "CHIẾN LỰC",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold),
                    color = XianxiaPalette.Gold.copy(alpha = 0.85f)
                )
                Text(
                    text = "%,d".format(combatPower),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp),
                    color = XianxiaPalette.Gold
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    XianxiaRealmCrest(realm = realm, size = 30.dp)
                    Column {
                        Text(realm.majorRealmName, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = realm.primaryColor)
                        Text("${realm.subStage.label} • TV ${profile.tuViLevel}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = XianxiaPalette.Silver)
                    }
                }
            }
        }

        // 5 Visual Pillar Tiles (Tọa Kỵ, Tiên Dực, Linh Sủng, Chí Bảo, Pháp Tướng)
        val pillarItems = listOf(
            Triple("MOUNT", mount.displayName, mount.color to XianxiaExpansionArtResolver.mountKey(mount.tier)),
            Triple("WING", wing.displayName, wing.color to XianxiaExpansionArtResolver.wingKey(wing.tier)),
            Triple("PET", pet.displayName, pet.color to XianxiaExpansionArtResolver.petKey(pet.tier)),
            Triple("ARTIFACT", profile.equippedArtifact.shortTitle, profile.equippedArtifact.color to XianxiaExpansionArtResolver.artifactKey(profile.equippedArtifact)),
            Triple("DHARMA", profile.equippedDharma.displayName, profile.equippedDharma.color to XianxiaExpansionArtResolver.dharmaKey(profile.equippedDharma))
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            pillarItems.chunked(2).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { (key, label, pair) ->
                        val (col, assetKey) = pair
                        Surface(
                            onClick = if (photoMode) ({}) else { { onOpenPillar(key) } },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xD814111E),
                            border = BorderStroke(1.1.dp, col.copy(alpha = 0.7f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CachedAssetImage(
                                    assetKey = assetKey,
                                    contentDescription = label,
                                    fallbackColor = col,
                                    fallbackLabel = label.take(2),
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                    color = col,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShowcaseIconTool(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    cd: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = Color(0xDC14101D),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.65f)),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = cd, tint = tint, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun ShowcasePhotoChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = Color(0xCC1B1626),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.6f)),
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
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Sinh Lực", color = XianxiaPalette.Muted, fontSize = 12.sp)
                    Text("${cs.maxHp.roundToInt()} HP", color = XianxiaPalette.Jade, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Sát Thương", color = XianxiaPalette.Muted, fontSize = 12.sp)
                    Text("${(cs.damageMultiplier * 100f).roundToInt()}%", color = XianxiaPalette.FlameOrange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Phòng Ngự / Giáp", color = XianxiaPalette.Muted, fontSize = 12.sp)
                    Text("${cs.armor.roundToInt()}", color = XianxiaPalette.Azure, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tỷ Lệ / ST Bạo Kích", color = XianxiaPalette.Muted, fontSize = 12.sp)
                    Text("${(cs.critRate * 100f).roundToInt()}% / ${(cs.critDamage * 100f).roundToInt()}%", color = XianxiaPalette.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Giảm Hồi Chiêu", color = XianxiaPalette.Muted, fontSize = 12.sp)
                    Text("${(cs.cooldownReduction * 100f).roundToInt()}%", color = XianxiaPalette.MysticPurple, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tốc Độ Di Chuyển", color = XianxiaPalette.Muted, fontSize = 12.sp)
                    Text("${cs.finalMoveSpeed().roundToInt()}", color = XianxiaPalette.Silver, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Đóng", color = XianxiaPalette.Gold) }
            }
        }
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
            Column(modifier = Modifier.padding(14.dp).width(350.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            Column(modifier = Modifier.padding(16.dp).width(340.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (kind) {
                    "MOUNT" -> {
                        val cur = MountTier.forTier(profile.mountTier)
                        val next = cur.next()
                        Text("TỌA KỴ • ${cur.displayName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = cur.color)
                        Text("+${(cur.moveSpeedBonus * 100).roundToInt()}% Tốc • +${cur.flatHpBonus.roundToInt()} HP • -${(cur.contactDamageReduction * 100).roundToInt()}% ST Va Chạm", color = XianxiaPalette.Silver, fontSize = 12.sp)
                        if (next != null) {
                            Button(onClick = onUpgradeMount, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = cur.color, contentColor = Color(0xFF120C14))) {
                                Text("Tiến Hóa → ${next.displayName} (${next.upgradeLinhThach} LT • ${next.upgradeLinhThao} Thảo)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            }
                        }
                    }
                    "WING" -> {
                        val cur = WingHaloTier.forTier(profile.wingHaloTier)
                        val next = cur.next()
                        Text("TIÊN DỰC • ${cur.displayName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = cur.color)
                        Text("+${(cur.damageBonus * 100).roundToInt()}% ST Pháp Thuật • -${(cur.cdrBonus * 100).roundToInt()}% Hồi Chiêu", color = XianxiaPalette.Silver, fontSize = 12.sp)
                        if (next != null) {
                            Button(onClick = onUpgradeWingHalo, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = cur.color, contentColor = Color(0xFF120C14))) {
                                Text("Thăng Bậc → ${next.displayName} (${next.upgradeLinhThach} LT • ${next.upgradeTienTinh} Tinh)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            }
                        }
                    }
                    "PET" -> {
                        val cur = SpiritPetTier.forTier(profile.spiritPetTier)
                        val next = cur.next()
                        Text("LINH SỦNG • ${cur.displayName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = cur.color)
                        Text("+${(cur.critBonus * 100).roundToInt()}% Bạo Kích • +${(cur.magnetBonus * 100).roundToInt()}% Hút EXP • Linh Tiễn ${cur.boltDamageBase.roundToInt()} DMG", color = XianxiaPalette.Silver, fontSize = 12.sp)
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
                                Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(art.displayName, color = if (unlocked) art.color else XianxiaPalette.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
                                Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(form.displayName, color = if (unlocked) form.color else XianxiaPalette.Muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
