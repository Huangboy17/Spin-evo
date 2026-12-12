package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Castle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.assets.AssetLoader
import com.example.game.assets.CachedAssetImage
import com.example.game.core.SaveProfile
import com.example.game.core.ScreenOrientationMode
import com.example.game.cultivation.AfkRewardPreview
import com.example.game.cultivation.CultivationEpoch
import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.DungeonTuViPolicy
import com.example.game.cultivation.EquipmentSynthesisManager
import com.example.game.cultivation.SpiritRootId
import com.example.game.cultivation.SpiritRootManager
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.TienLucManager
import com.example.game.cultivation.TuViProgressionConfig
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonRegistry
import com.example.game.economy.QuestManager
import com.example.game.meta.AccountStatsManager
import com.example.game.meta.ItemQuality
import kotlin.math.roundToInt

enum class XianxiaHubTab(val index: Int, val label: String, val icon: ImageVector) {
    TANG_BAO_CAC(0, "Bảo Các", Icons.Rounded.Storefront),
    DONG_PHU(1, "Động Phủ", Icons.Rounded.Castle),
    LICH_LUYEN(2, "Luyện", Icons.Rounded.LocalFireDepartment),
    TU_DAO(3, "Tu Đạo", Icons.Rounded.AutoAwesome),
    TONG_MON(4, "Tông Môn", Icons.Rounded.Groups)
}

/**
 * Visual-First Xianxia MMORPG 5-Tab Main Hub (Landscape 16:9..20:9 & Portrait compatible).
 * Động Phủ defaults directly into the full-featured Character Showcase!
 */
@Composable
fun XianxiaHubScreen(
    profile: SaveProfile,
    afkPreview: AfkRewardPreview,
    nowMs: Long,
    onStartMatch: (String?, DungeonDifficulty?) -> Unit,
    onSelectDungeon: (String, DungeonDifficulty) -> Unit,
    onAttemptTribulation: (Int) -> Unit,
    onUpgradeSpiritRoot: (SpiritRootId) -> Unit,
    onUpgradeMount: () -> Unit,
    onUpgradeWingHalo: () -> Unit,
    onUpgradeSpiritPet: () -> Unit,
    onEquipArtifact: (SupremeArtifactId) -> Unit,
    onEquipDharma: (DharmaFormId) -> Unit,
    onEquipCosmetic: (String?) -> Unit = {},
    onSynthesize: (EquipmentSynthesisManager.SynthesisCandidate) -> Unit,
    onClaimAfk: () -> Unit,
    onClaimDailyTienLuc: () -> Unit,
    onPullChest: (Boolean) -> Unit,
    onBuySupply: (String) -> Unit,
    onOpenEquipment: () -> Unit,
    onOpenCharacter: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenQuests: () -> Unit,
    onOpenCollection: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleOrientation: () -> Unit,
    onOpenSettings: () -> Unit,
    onPhotoFeedback: (String) -> Unit = {}
) {
    var activeTabOrdinal by rememberSaveable { mutableIntStateOf(XianxiaHubTab.DONG_PHU.ordinal) }
    val activeTab = XianxiaHubTab.entries[activeTabOrdinal.coerceIn(0, XianxiaHubTab.entries.lastIndex)]
    var showAfkPopup by remember { mutableStateOf(false) }

    val realm = TuViProgressionConfig.resolveRealm(profile.tuViLevel)
    val maxTienLuc = TienLucManager.maxTienLucForTuVi(profile.tuViLevel)
    val syncedTl = TienLucManager.syncTienLuc(profile.tienLuc, profile.tuViLevel, profile.lastTienLucRegenMs, nowMs)
    val metaBonuses = profile.computeMetaBonuses()
    val combatPower = AccountStatsManager.computeCombatPower(metaBonuses, profile.tuViLevel)

    Box(modifier = Modifier.fillMaxSize().background(XianxiaPalette.Obsidian)) {
        // Atmospheric Xianxia backdrop
        CachedAssetImage(
            assetKey = AssetLoader.KEY_MENU_BG,
            contentDescription = null,
            fallbackColor = XianxiaPalette.Obsidian,
            fallbackLabel = "",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xCC0B0912), Color(0xB80E0B18), Color(0xEC090710))
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            val isLandscape = maxWidth >= maxHeight
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                // === COMPACT VISUAL-FIRST TOP BAR (Real Asset Icons + Minimal Numbers) ===
                VisualXianxiaTopBar(
                    profile = profile,
                    realm = realm,
                    tienLuc = syncedTl.current,
                    maxTienLuc = maxTienLuc,
                    onOpenCharacter = onOpenCharacter,
                    onToggleOrientation = onToggleOrientation,
                    onToggleSound = onToggleSound,
                    onOpenSettings = onOpenSettings
                )

                // === ACTIVE TAB CONTENT ===
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (activeTab) {
                        XianxiaHubTab.TANG_BAO_CAC -> VisualTangBaoCacTab(
                            profile = profile,
                            isLandscape = isLandscape,
                            onPullChest = onPullChest,
                            onBuySupply = onBuySupply,
                            onSynthesize = onSynthesize,
                            onOpenFullShop = onOpenShop,
                            onOpenEquipment = onOpenEquipment
                        )
                        XianxiaHubTab.DONG_PHU -> {
                            // ĐỘNG PHỦ = CHARACTER SHOWCASE AS VISUAL CENTERPIECE!
                            Box(modifier = Modifier.fillMaxSize()) {
                                CharacterShowcaseStage(
                                    profile = profile,
                                    embeddedInHub = true,
                                    onEquipCosmetic = onEquipCosmetic,
                                    onOpenEquipment = onOpenEquipment,
                                    onUpgradeMount = onUpgradeMount,
                                    onUpgradeWingHalo = onUpgradeWingHalo,
                                    onUpgradeSpiritPet = onUpgradeSpiritPet,
                                    onEquipArtifact = onEquipArtifact,
                                    onEquipDharma = onEquipDharma,
                                    onStartQuickMatch = { onStartMatch(null, null) },
                                    onPhotoFeedback = onPhotoFeedback
                                )
                                // Floating compact Tụ Linh Trận AFK Orb (Top-Start)
                                Surface(
                                    onClick = { showAfkPopup = true },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xE0101D1A),
                                    border = BorderStroke(
                                        width = if (afkPreview.accumulatedMinutes > 0) 1.5.dp else 1.dp,
                                        color = if (afkPreview.accumulatedMinutes > 0) XianxiaPalette.Jade else Color(0xFF3E4E4A)
                                    ),
                                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Rounded.HourglassTop, contentDescription = "Tụ Linh Trận", tint = XianxiaPalette.Jade, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = if (afkPreview.accumulatedMinutes > 0) "Tụ Linh ${afkPreview.accumulatedMinutes}p" else "Tụ Linh",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                            color = XianxiaPalette.Jade
                                        )
                                    }
                                }
                            }
                        }
                        XianxiaHubTab.LICH_LUYEN -> VisualLichLuyenTab(
                            profile = profile,
                            currentTienLuc = syncedTl.current,
                            isLandscape = isLandscape,
                            onSelectDungeon = onSelectDungeon,
                            onStartDungeon = { dId, diff -> onStartMatch(dId, diff) }
                        )
                        XianxiaHubTab.TU_DAO -> VisualTuDaoTab(
                            profile = profile,
                            isLandscape = isLandscape,
                            onAttemptTribulation = onAttemptTribulation,
                            onUpgradeSpiritRoot = onUpgradeSpiritRoot
                        )
                        XianxiaHubTab.TONG_MON -> VisualTongMonTab(
                            profile = profile,
                            combatPower = combatPower,
                            nowMs = nowMs,
                            isLandscape = isLandscape,
                            onClaimDailyTienLuc = onClaimDailyTienLuc,
                            onOpenQuests = onOpenQuests,
                            onOpenCollection = onOpenCollection
                        )
                    }
                }

                // === SLEEK 5-TAB NAVIGATION DOCK (Unified Real Xianxia PNG Artwork Icons + Clear Short Labels!) ===
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xF2120E1A),
                    border = BorderStroke(1.2.dp, XianxiaPalette.Gold.copy(alpha = 0.60f))
                ) {
                    val activeHeroSkinKey = HeroCosmeticRegistry.resolveActiveSkin(profile).assetKey
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        XianxiaHubTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            val tabAssetKey = when (tab) {
                                XianxiaHubTab.TANG_BAO_CAC -> AssetLoader.resolveKeyOrFallback(AssetLoader.KEY_NAV_SHOP, AssetLoader.KEY_CHEST_OPEN)
                                XianxiaHubTab.DONG_PHU -> AssetLoader.resolveKeyOrFallback(AssetLoader.KEY_NAV_ABODE, activeHeroSkinKey)
                                XianxiaHubTab.LICH_LUYEN -> AssetLoader.resolveKeyOrFallback(
                                    AssetLoader.KEY_NAV_BATTLE,
                                    AssetLoader.weaponKey(com.example.game.data.WeaponId.THANH_PHONG_KIEM, evolved = true)
                                )
                                XianxiaHubTab.TU_DAO -> AssetLoader.resolveKeyOrFallback(AssetLoader.KEY_NAV_CULTIVATE, XianxiaExpansionArtResolver.linhDanKey())
                                XianxiaHubTab.TONG_MON -> AssetLoader.resolveKeyOrFallback(AssetLoader.KEY_NAV_SECT, AssetLoader.KEY_ART_DONG_HOANG)
                            }
                            Surface(
                                onClick = { activeTabOrdinal = tab.ordinal },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) XianxiaPalette.Gold.copy(alpha = 0.22f) else Color.Transparent,
                                border = if (selected) BorderStroke(1.2.dp, XianxiaPalette.Gold) else null,
                                modifier = Modifier.weight(1f).testTag("hub_tab_${tab.name}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 3.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    CachedAssetImage(
                                        assetKey = tabAssetKey,
                                        contentDescription = tab.label,
                                        fallbackColor = if (selected) XianxiaPalette.Gold else XianxiaPalette.Azure,
                                        fallbackLabel = tab.label.take(2),
                                        modifier = Modifier
                                            .size(if (selected) 28.dp else 25.dp)
                                            .alpha(if (selected) 1f else 0.78f)
                                    )
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                        ),
                                        color = if (selected) XianxiaPalette.Gold else Color(0xFFC2C8DC),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // AFK Tụ Linh Trận Quick Claim Popup
        if (showAfkPopup) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xAA06050A)).clickable { showAfkPopup = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xF5111B19),
                    border = BorderStroke(1.6.dp, XianxiaPalette.Jade),
                    modifier = Modifier.padding(20.dp).clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp).width(310.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("TỤ LINH TRẬN (${afkPreview.accumulatedMinutes}p / ${afkPreview.maxHours}h)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Jade)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            XianxiaAssetPill(AssetLoader.KEY_CURRENCY_LINH_THACH, "+${afkPreview.linhThach}", XianxiaPalette.Azure)
                            XianxiaAssetPill(AssetLoader.KEY_MAT_SPIRIT_ESSENCE, "+${afkPreview.linhThao}", XianxiaPalette.Jade)
                            XianxiaAssetPill(AssetLoader.KEY_EXP_3, "+${afkPreview.tuViBonus} TV", XianxiaPalette.Gold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onClaimAfk(); showAfkPopup = false },
                                enabled = afkPreview.accumulatedMinutes > 0 && !afkPreview.clockTamperDetected,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = XianxiaPalette.Jade, contentColor = Color(0xFF071A12))
                            ) { Text("THU LINH KHÍ", fontWeight = FontWeight.ExtraBold) }
                            OutlinedButton(onClick = { showAfkPopup = false }) { Text("Đóng", color = XianxiaPalette.Silver) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualXianxiaTopBar(
    profile: SaveProfile,
    realm: com.example.game.cultivation.TuViRealmInfo,
    tienLuc: Int,
    maxTienLuc: Int,
    onOpenCharacter: () -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xE614101D),
        border = BorderStroke(1.dp, realm.primaryColor.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.clickable { onOpenCharacter() }
            ) {
                XianxiaRealmCrest(realm = realm, size = 30.dp)
                Column {
                    Text(
                        text = realm.majorRealmName,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = realm.primaryColor,
                        maxLines = 1
                    )
                    Text(
                        text = "${realm.subStage.label} • TV.${profile.tuViLevel}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = XianxiaPalette.Silver
                    )
                }
            }

            Row(
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                XianxiaAssetPill(XianxiaExpansionArtResolver.tienLucKey(), "$tienLuc/$maxTienLuc", XianxiaPalette.Azure, "TL")
                XianxiaAssetPill(AssetLoader.KEY_CURRENCY_LINH_THACH, "${profile.linhThach}", XianxiaPalette.Jade, "LT")
                XianxiaAssetPill(AssetLoader.KEY_CURRENCY_TIEN_NGOC, "${profile.tienNgoc}", XianxiaPalette.Gold, "TN")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CompactVisualBtn(onToggleOrientation, XianxiaPalette.Gold) {
                    Icon(
                        Icons.Rounded.ScreenRotation,
                        contentDescription = if (profile.orientationMode == ScreenOrientationMode.LANDSCAPE) "Dọc" else "Ngang",
                        tint = XianxiaPalette.Gold,
                        modifier = Modifier.size(16.dp)
                    )
                }
                CompactVisualBtn(onToggleSound, XianxiaPalette.Azure) {
                    Icon(
                        if (profile.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Âm thanh",
                        tint = if (profile.soundEnabled) XianxiaPalette.Azure else XianxiaPalette.Muted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                CompactVisualBtn(onOpenSettings, XianxiaPalette.Gold) {
                    CachedAssetImage(
                        assetKey = AssetLoader.KEY_UI_SETTINGS,
                        contentDescription = "Cài đặt",
                        fallbackColor = XianxiaPalette.Gold,
                        fallbackLabel = "⚙",
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactVisualBtn(onClick: () -> Unit, border: Color, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = Color(0xCC1C1726),
        border = BorderStroke(1.dp, border.copy(alpha = 0.6f)),
        modifier = Modifier.size(29.dp)
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

// =============================================================================
// TAB 1: TÀNG BẢO CÁC (Visual Treasure Chests, Supplies & 3->1 Synthesis)
// =============================================================================
@Composable
private fun VisualTangBaoCacTab(
    profile: SaveProfile,
    isLandscape: Boolean,
    onPullChest: (Boolean) -> Unit,
    onBuySupply: (String) -> Unit,
    onSynthesize: (EquipmentSynthesisManager.SynthesisCandidate) -> Unit,
    onOpenFullShop: () -> Unit,
    onOpenEquipment: () -> Unit
) {
    val equippedUids = buildSet {
        profile.equippedWeaponUid?.let { add(it) }
        addAll(profile.equippedAccessories.values)
    }
    val synthGroups = EquipmentSynthesisManager.findSynthesizableGroups(profile.inventory, equippedUids)

    val chestsBlock: @Composable () -> Unit = {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TreasureChestBanner(
                title = "BẢO RƯƠNG LINH THẠCH",
                tier = XianxiaQualityTier.BAO_KHI,
                assetKey = AssetLoader.KEY_CHEST_CLOSED,
                currencyAsset = AssetLoader.KEY_CURRENCY_LINH_THACH,
                price = "220",
                enabled = profile.linhThach >= 220,
                onOpen = { onPullChest(false) },
                modifier = Modifier.weight(1f)
            )
            TreasureChestBanner(
                title = "CHÍ BẢO HỒNG MÔNG",
                tier = XianxiaQualityTier.HONG_MONG,
                assetKey = AssetLoader.KEY_CHEST_OPEN,
                currencyAsset = AssetLoader.KEY_CURRENCY_TIEN_NGOC,
                price = "35",
                enabled = profile.tienNgoc >= 35,
                onOpen = { onPullChest(true) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    val suppliesAndSynthBlock: @Composable () -> Unit = {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SupplyIconCard("Linh Đan x2", XianxiaExpansionArtResolver.linhDanKey(), "120 LT", XianxiaQualityTier.LINH_KHI, { onBuySupply("LINH_DAN") }, Modifier.weight(1f))
            SupplyIconCard("Tiên Tinh x2", XianxiaExpansionArtResolver.tienTinhKey(), "180 LT", XianxiaQualityTier.PHAP_KHI, { onBuySupply("TIEN_TINH") }, Modifier.weight(1f))
            SupplyIconCard("Tiên Lực +20", XianxiaExpansionArtResolver.tienLucKey(), "150 LT", XianxiaQualityTier.BAO_KHI, { onBuySupply("TIEN_LUC_DAN") }, Modifier.weight(1f))
            SupplyIconCard("Cửa Hàng", AssetLoader.KEY_WP_SWORD, "4 Tab", XianxiaQualityTier.TIEN_KHI, onOpenFullShop, Modifier.weight(1f))
            SupplyIconCard("Kho Đồ", AssetLoader.KEY_MAT_ENHANCE_STONE, "${profile.inventory.size}", XianxiaQualityTier.THAN_KHI, onOpenEquipment, Modifier.weight(1f))
        }

        if (synthGroups.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xE0181224),
                border = BorderStroke(1.2.dp, XianxiaPalette.MysticPurple.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    synthGroups.forEach { cand ->
                        val curTier = XianxiaQualityTier.from(cand.quality)
                        val nextTier = cand.quality.next()?.let { XianxiaQualityTier.from(it) } ?: curTier
                        Surface(
                            onClick = { onSynthesize(cand) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF211930),
                            border = BorderStroke(1.2.dp, nextTier.primaryColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                XianxiaItemFrame(curTier, cand.items.first().assetKey, "3×", size = 44.dp, badgeTopRight = "×3")
                                Text("→", color = XianxiaPalette.Gold, fontWeight = FontWeight.ExtraBold)
                                XianxiaItemFrame(nextTier, cand.items.first().assetKey, "1×", size = 48.dp, badgeTopRight = "Hợp")
                            }
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp, if (isLandscape) Alignment.CenterVertically else Alignment.Top)
    ) {
        chestsBlock()
        suppliesAndSynthBlock()
    }
}

@Composable
private fun TreasureChestBanner(
    title: String,
    tier: XianxiaQualityTier,
    assetKey: String,
    currencyAsset: String,
    price: String,
    enabled: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onOpen,
        enabled = enabled,
        modifier = modifier.height(148.dp),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xEA171222),
        border = BorderStroke(1.6.dp, tier.primaryColor.copy(alpha = if (enabled) 0.9f else 0.35f))
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(tier.bgTop, tier.bgBottom)))) {
            Column(
                modifier = Modifier.fillMaxSize().padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = tier.primaryColor)
                CachedAssetImage(assetKey = assetKey, contentDescription = title, fallbackColor = tier.primaryColor, fallbackLabel = "R", modifier = Modifier.size(68.dp))
                XianxiaAssetPill(assetKey = currencyAsset, valueText = "Mở • $price", accent = tier.glowColor)
            }
        }
    }
}

@Composable
private fun SupplyIconCard(
    label: String,
    assetKey: String,
    costLabel: String,
    tier: XianxiaQualityTier,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xE215111F),
        border = BorderStroke(1.1.dp, tier.primaryColor.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            XianxiaItemFrame(tier = tier, assetKey = assetKey, fallbackLabel = label.take(2), size = 46.dp, animateHighTier = false)
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = XianxiaPalette.Silver, maxLines = 1)
            Text(costLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold), color = tier.primaryColor, maxLines = 1)
        }
    }
}

// =============================================================================
// TAB 3: LỊCH LUYỆN (Visual Scenic Full-Art Dungeon Cards + Boss Portrait)
// =============================================================================
@Composable
private fun VisualLichLuyenTab(
    profile: SaveProfile,
    currentTienLuc: Int,
    isLandscape: Boolean,
    onSelectDungeon: (String, DungeonDifficulty) -> Unit,
    onStartDungeon: (String, DungeonDifficulty) -> Unit
) {
    if (isLandscape) {
        Row(
            modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DungeonRegistry.all.forEach { dungeon ->
                ScenicDungeonCard(
                    dungeon = dungeon,
                    profile = profile,
                    currentTienLuc = currentTienLuc,
                    onSelectDungeon = onSelectDungeon,
                    onStartDungeon = onStartDungeon,
                    modifier = Modifier.width(268.dp).fillMaxHeight()
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DungeonRegistry.all.forEach { dungeon ->
                ScenicDungeonCard(
                    dungeon = dungeon,
                    profile = profile,
                    currentTienLuc = currentTienLuc,
                    onSelectDungeon = onSelectDungeon,
                    onStartDungeon = onStartDungeon,
                    modifier = Modifier.fillMaxWidth().height(190.dp)
                )
            }
        }
    }
}

@Composable
private fun ScenicDungeonCard(
    dungeon: com.example.game.dungeon.DungeonConfig,
    profile: SaveProfile,
    currentTienLuc: Int,
    onSelectDungeon: (String, DungeonDifficulty) -> Unit,
    onStartDungeon: (String, DungeonDifficulty) -> Unit,
    modifier: Modifier = Modifier
) {
    val spec = DungeonTuViPolicy.specFor(dungeon.id)
    val unlocked = DungeonTuViPolicy.isDungeonUnlockedByTuVi(dungeon, profile.tuViLevel, profile.dungeonRecords)
    val penaltyPct = (DungeonTuViPolicy.overLevelPenaltyMultiplier(profile.tuViLevel, spec) * 100f).roundToInt()
    val firstCleared = dungeon.id in profile.firstClearDungeonIds ||
        ((profile.dungeonRecords[dungeon.id]?.highestClearedDifficultyOrder ?: -1) >= 0)
    val selectedDiff = if (profile.selectedDungeonId == dungeon.id) profile.selectedDifficulty else DungeonDifficulty.NORMAL
    val playerPower = remember(profile) { AccountStatsManager.computeCombatPower(profile.computeMetaBonuses(), profile.tuViLevel) }
    val recPower = com.example.game.balance.CombatPowerManager.requirementFor(dungeon.id).recommendedFor(selectedDiff)
    val readiness = com.example.game.balance.CombatPowerManager.evaluateReadiness(playerPower, dungeon.id, selectedDiff)
    val readinessColor = when (readiness) {
        com.example.game.balance.PowerReadinessTier.BELOW_MINIMUM -> XianxiaPalette.Crimson
        com.example.game.balance.PowerReadinessTier.CHALLENGING -> XianxiaPalette.FlameOrange
        com.example.game.balance.PowerReadinessTier.BALANCED -> XianxiaPalette.Jade
        com.example.game.balance.PowerReadinessTier.DOMINANT -> XianxiaPalette.Gold
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = XianxiaPalette.ObsidianCard,
        border = BorderStroke(
            width = if (profile.selectedDungeonId == dungeon.id) 2.dp else 1.2.dp,
            color = if (unlocked) dungeon.ambientAccentColor else Color(0xFF3E384E)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Full-bleed Scenic Dungeon Artwork
            CachedAssetImage(
                assetKey = dungeon.previewAssetKey,
                contentDescription = dungeon.name,
                fallbackColor = dungeon.ambientAccentColor,
                fallbackLabel = "PB",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(if (unlocked) 0.85f else 0.28f)
            )
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0x55090710), Color(0x880B0912), Color(0xEE0B0912)))
                )
            )

            // Boss Avatar Seal (Top-End)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color(0xCC120D1B))
                    .border(1.6.dp, dungeon.ambientAccentColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CachedAssetImage(
                    assetKey = dungeon.finalBoss.spriteKey,
                    contentDescription = dungeon.finalBoss.name,
                    fallbackColor = dungeon.ambientAccentColor,
                    fallbackLabel = "BOSS",
                    modifier = Modifier.size(48.dp).alpha(if (unlocked) 1f else 0.4f)
                )
            }

            // Tu Vi Badge & First-Clear Tag (Top-Start)
            Column(
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(shape = RoundedCornerShape(50), color = Color(0xDD110D1B), border = BorderStroke(1.dp, dungeon.ambientAccentColor)) {
                    Text(
                        "Tu Vi ${spec.recTuViMin}–${spec.recTuViMax}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold),
                        color = dungeon.ambientAccentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Surface(shape = RoundedCornerShape(50), color = Color(0xDD14101C), border = BorderStroke(1.dp, readinessColor)) {
                    Text(
                        "CL Đề Xuất: %,d • %s".format(recPower, readiness.label),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                        color = readinessColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                if (!firstCleared && unlocked) {
                    Surface(shape = RoundedCornerShape(50), color = XianxiaPalette.Gold.copy(alpha = 0.22f), border = BorderStroke(1.dp, XianxiaPalette.Gold)) {
                        Text(
                            "★ Lần Đầu +${spec.firstClearBonusTuVi} TV",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                            color = XianxiaPalette.Gold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                } else if (unlocked && penaltyPct < 100) {
                    Surface(shape = RoundedCornerShape(50), color = Color(0xDD2E1B08), border = BorderStroke(1.dp, XianxiaPalette.FlameOrange)) {
                        Text(
                            "Tu Vi $penaltyPct%",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                            color = XianxiaPalette.FlameOrange,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Locked Seal Overlay
            if (!unlocked) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Khóa", tint = XianxiaPalette.Gold, modifier = Modifier.size(34.dp))
                    Text("Tu Vi ≥ ${spec.minTuViToUnlock}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Gold)
                }
            }

            // Bottom Overlay: Title + Difficulty Icons + Start Button
            Column(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(dungeon.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Silver, maxLines = 1)
                if (unlocked) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DungeonDifficulty.entries.forEach { diff ->
                            val prev = diff.previousDifficulty()
                            val diffOk = prev == null || (profile.dungeonRecords[dungeon.id]?.hasCleared(prev) == true)
                            val sel = profile.selectedDungeonId == dungeon.id && selectedDiff == diff
                            Surface(
                                onClick = { onSelectDungeon(dungeon.id, diff) },
                                enabled = diffOk,
                                shape = RoundedCornerShape(8.dp),
                                color = if (sel) diff.badgeColor.copy(alpha = 0.30f) else Color(0xCC171222),
                                border = BorderStroke(1.dp, if (sel) diff.badgeColor else if (diffOk) Color(0xFF4B435E) else Color(0xFF282334))
                            ) {
                                Text(
                                    diff.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = if (diffOk) diff.badgeColor else XianxiaPalette.Muted,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { onStartDungeon(dungeon.id, selectedDiff) },
                        enabled = currentTienLuc >= spec.tienLucCost,
                        modifier = Modifier.fillMaxWidth().height(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = XianxiaPalette.Gold, contentColor = Color(0xFF1A0F05))
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("VÀO • ${spec.tienLucCost}⚡", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold))
                    }
                }
            }
        }
    }
}

// =============================================================================
// TAB 4: TU ĐẠO (Visual 40-Realm Ascension Ladder, Độ Kiếp & 8 Spirit Root Seals)
// =============================================================================
@Composable
private fun VisualTuDaoTab(
    profile: SaveProfile,
    isLandscape: Boolean,
    onAttemptTribulation: (Int) -> Unit,
    onUpgradeSpiritRoot: (SpiritRootId) -> Unit
) {
    val realm = TuViProgressionConfig.resolveRealm(profile.tuViLevel)
    val reqExp = TuViProgressionConfig.tuViRequiredForNext(profile.tuViLevel)
    val progress = (profile.tuViExp.toFloat() / reqExp.coerceAtLeast(1)).coerceIn(0f, 1f)
    var extraPills by remember { mutableIntStateOf(0) }
    val chancePct = (TuViProgressionConfig.tribulationSuccessChance(realm.majorRealmIndex, extraPills, profile.tribulationPity) * 100f).roundToInt()
    val readyForTribulation = realm.isAtMajorPeak && profile.tuViExp >= reqExp

    val cultivationAltar: @Composable () -> Unit = {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xEA161122),
            border = BorderStroke(1.4.dp, realm.primaryColor)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    XianxiaRealmCrest(realm = realm, size = 56.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(realm.fullTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = realm.primaryColor)
                        Text("${realm.epoch.title} • Đại Cảnh Giới ${realm.majorRealmIndex}/40", style = MaterialTheme.typography.labelSmall, color = XianxiaPalette.Gold)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(5.dp)),
                            color = realm.primaryColor,
                            trackColor = Color(0xFF282236)
                        )
                        Text("${profile.tuViExp} / $reqExp Tu Vi", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = XianxiaPalette.Silver)
                    }
                }

                // Visual 10-Epoch Ascension Path (40 Major Realms)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CultivationEpoch.entries.forEach { ep ->
                        val reached = realm.epoch.index >= ep.index
                        val current = realm.epoch == ep
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (current) ep.accent.copy(alpha = 0.25f) else if (reached) Color(0xFF1E1A2B) else Color(0xFF120F1A),
                            border = BorderStroke(if (current) 1.5.dp else 1.dp, if (reached) ep.accent else Color(0xFF342E44))
                        ) {
                            Text(
                                text = "${ep.index}. ${ep.title.replace(" Cảnh", "")}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = if (current) FontWeight.ExtraBold else FontWeight.Medium),
                                color = if (reached) ep.accent else XianxiaPalette.Muted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Độ Kiếp Tribulation Ritual Pedestal
                if (realm.isAtMajorPeak) {
                    val basePills = TuViProgressionConfig.tribulationLinhDanCost(realm.majorRealmIndex)
                    val crystals = TuViProgressionConfig.tribulationTienTinhCost(realm.majorRealmIndex)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        XianxiaAssetPill(AssetLoader.KEY_POTION_HP, "${basePills + extraPills}/${profile.linhDan}", XianxiaPalette.Jade)
                        XianxiaAssetPill(AssetLoader.KEY_MAT_DIVINE_CRYSTAL, "$crystals/${profile.tienTinh}", XianxiaPalette.MysticPurple)
                        OutlinedButton(onClick = { extraPills = (extraPills + 1) % 6 }, shape = RoundedCornerShape(8.dp)) {
                            Text("+Đan ($extraPills)", color = XianxiaPalette.Gold, fontSize = 10.sp)
                        }
                    }
                    Button(
                        onClick = { onAttemptTribulation(extraPills) },
                        enabled = readyForTribulation,
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = XianxiaPalette.Gold, contentColor = Color(0xFF1A0F05))
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ĐỘ KIẾP ĐỘT PHÁ ($chancePct%)", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }

    val spiritRootsGrid: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SpiritRootId.entries.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pair.forEach { root ->
                        val lv = profile.spiritRoots[root] ?: 0
                        val unlocked = profile.tuViLevel >= root.unlockTuViLevel
                        val cost = SpiritRootManager.upgradeCostLinhThach(lv, root.isVariantRoot)
                        val sampleWp = root.affectedWeapons.first()
                        Surface(
                            onClick = { if (unlocked) onUpgradeSpiritRoot(root) },
                            enabled = unlocked && lv < SpiritRootId.MAX_ROOT_LEVEL && profile.linhThach >= cost,
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xE4161221),
                            border = BorderStroke(1.1.dp, root.color.copy(alpha = if (unlocked) 0.72f else 0.25f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                CachedAssetImage(
                                    assetKey = XianxiaExpansionArtResolver.rootKey(root, AssetLoader.weaponKey(sampleWp, evolved = lv >= 10)),
                                    contentDescription = root.displayName,
                                    fallbackColor = root.color,
                                    fallbackLabel = root.name.take(2),
                                    modifier = Modifier.size(32.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(root.displayName.replace(" Linh Căn", ""), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = root.color, maxLines = 1)
                                    Text(
                                        if (!unlocked) "🔒 TV ${root.unlockTuViLevel}" else "Lv.$lv • +${lv * 4}% • ${cost}LT",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = XianxiaPalette.Silver,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isLandscape) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) { cultivationAltar() }
            Column(modifier = Modifier.weight(1.05f).fillMaxHeight().verticalScroll(rememberScrollState())) { spiritRootsGrid() }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cultivationAltar()
            spiritRootsGrid()
        }
    }
}

// =============================================================================
// TAB 5: TÔNG MÔN (Visual Sect Hall — Daily Stamina, Quests, Crests, Leaderboard)
// =============================================================================
@Composable
private fun VisualTongMonTab(
    profile: SaveProfile,
    combatPower: Int,
    nowMs: Long,
    isLandscape: Boolean,
    onClaimDailyTienLuc: () -> Unit,
    onOpenQuests: () -> Unit,
    onOpenCollection: () -> Unit
) {
    val today = nowMs / 86_400_000L
    val canClaimDaily = profile.lastDailyTienLucDay < today
    val claimableQuests = QuestManager.allQuests.count { q ->
        q.id !in profile.claimedQuestIds && q.progressProvider(profile) >= q.targetValue
    }
    val mySkin = HeroCosmeticRegistry.resolveActiveSkin(profile)
    val myTitle = DaoistTitleResolver.resolveBestTitle(profile)

    val leaderboard = remember(profile.tuViLevel, combatPower, profile.accountName) {
        listOf(
            Triple("Thanh Vân Chưởng Môn", 28, 3200),
            Triple("Tử Tiêu Trưởng Lão", 21, 2250),
            Triple("Hàn Băng Thánh Nữ", 15, 1480),
            Triple("Xích Viêm Chân Truyền", 9, 860),
            Triple("${profile.accountName} (Bạn)", profile.tuViLevel, combatPower)
        ).sortedByDescending { it.second * 10000 + it.third }
    }

    val actionsGrid: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SectBannerTile(
                    icon = Icons.Rounded.Bolt,
                    title = if (canClaimDaily) "Nhận +30⚡ & +1 Đan" else "Đã Nhận Bổng Lộc",
                    accent = XianxiaPalette.Azure,
                    enabled = canClaimDaily,
                    onClick = onClaimDailyTienLuc,
                    modifier = Modifier.weight(1f)
                )
                SectBannerTile(
                    icon = Icons.Rounded.TaskAlt,
                    title = if (claimableQuests > 0) "Nhiệm Vụ ($claimableQuests)" else "Nhiệm Vụ",
                    accent = XianxiaPalette.Gold,
                    enabled = true,
                    onClick = onOpenQuests,
                    modifier = Modifier.weight(1f)
                )
            }
            SectBannerTile(
                icon = Icons.Rounded.EmojiEvents,
                title = "Thành Tựu & Đồ Giám (${profile.unlockedAchievements.size}/7)",
                accent = XianxiaPalette.MysticPurple,
                enabled = true,
                onClick = onOpenCollection,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    val boardCard: @Composable () -> Unit = {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xE8161120),
            border = BorderStroke(1.2.dp, XianxiaPalette.Gold.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("BẢNG PHONG THẦN", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Gold)
                leaderboard.forEachIndexed { idx, (name, tv, cp) ->
                    val isMe = name.endsWith("(Bạn)")
                    val r = TuViProgressionConfig.resolveRealm(tv)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isMe) XianxiaPalette.Gold.copy(alpha = 0.16f) else Color(0x661C1728))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("#${idx + 1}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = if (idx == 0) XianxiaPalette.Gold else XianxiaPalette.Silver)
                        CachedAssetImage(
                            assetKey = if (isMe) mySkin.assetKey else AssetLoader.KEY_HERO,
                            contentDescription = name,
                            fallbackColor = r.primaryColor,
                            fallbackLabel = "TV",
                            modifier = Modifier.size(28.dp).clip(CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = if (isMe) XianxiaPalette.Gold else XianxiaPalette.Silver, maxLines = 1)
                            Text(if (isMe) myTitle.title else r.majorRealmName, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = r.primaryColor)
                        }
                        Text("%,d".format(cp), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Gold)
                    }
                }
            }
        }
    }

    if (isLandscape) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(0.95f).fillMaxHeight().verticalScroll(rememberScrollState())) { actionsGrid() }
            Column(modifier = Modifier.weight(1.15f).fillMaxHeight().verticalScroll(rememberScrollState())) { boardCard() }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            actionsGrid()
            boardCard()
        }
    }
}

@Composable
private fun SectBannerTile(
    icon: ImageVector,
    title: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(78.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xE4171222),
        border = BorderStroke(1.2.dp, accent.copy(alpha = if (enabled) 0.75f else 0.25f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = title, tint = if (enabled) accent else XianxiaPalette.Muted, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(4.dp))
            Text(title, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = if (enabled) accent else XianxiaPalette.Muted, maxLines = 1)
        }
    }
}
