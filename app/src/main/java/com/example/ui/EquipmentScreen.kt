package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.assets.AssetLoader
import com.example.game.assets.CachedAssetImage
import com.example.game.balance.CombatPowerManager
import com.example.game.core.SaveProfile
import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.EquipmentSynthesisManager
import com.example.game.cultivation.MountTier
import com.example.game.cultivation.SpiritPetTier
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.WingHaloTier
import com.example.game.meta.EquipmentEnhancementManager
import com.example.game.meta.EquipmentInstance
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.MaterialId
import kotlin.math.roundToInt

/**
 * Strict slot-by-slot Equipment & Treasure Vault Categories (Section 3.2).
 * Selecting any slot displays ONLY items compatible with that exact slot — zero mixing!
 */
enum class EquipmentVaultTab(
    val label: String,
    val slotFilter: EquipmentSlot? = null,
    val iconAssetKey: String
) {
    WEAPON("Bản Mệnh Khí", EquipmentSlot.WEAPON, AssetLoader.KEY_WP_SWORD),
    ROBE("Tiên Y", EquipmentSlot.SPIRIT_TALISMAN, AssetLoader.KEY_GEAR_ROBE_2),
    BELT("Càn Khôn Đái", EquipmentSlot.BRACELET, AssetLoader.KEY_GEAR_BELT_2),
    BOOTS("Ngự Phong Hài", EquipmentSlot.RING_RIGHT, AssetLoader.KEY_GEAR_BOOTS_2),
    RING("Tụ Linh Giới", EquipmentSlot.RING_LEFT, AssetLoader.KEY_ACC_RING_HUYET_NGOC),
    JADE("Hộ Hồn Ngọc", EquipmentSlot.JADE_PENDANT, AssetLoader.KEY_ACC_JADE_THANH_LONG),
    MOUNT("Tọa Kỵ", null, AssetLoader.KEY_MOUNT_1),
    WING("Tiên Dực", null, AssetLoader.KEY_WING_2),
    PET("Linh Sủng", null, AssetLoader.KEY_PET_1),
    ARTIFACT("Chí Bảo", null, AssetLoader.KEY_ART_DONG_HOANG),
    DHARMA("Pháp Tướng", null, AssetLoader.KEY_DHARMA_1),
    COSMETICS("Ngoại Trang", null, AssetLoader.KEY_HERO_KIM_LONG),
    MATERIALS("Nguyên Liệu", null, AssetLoader.KEY_MAT_ENHANCE_STONE)
}

enum class GearSubFilter(val label: String) {
    ALL("Tất cả"),
    EQUIPPED("Đang mặc"),
    UNEQUIPPED("Chưa mặc"),
    ENHANCEABLE("Nâng được")
}

private enum class VaultSortMode(val label: String) {
    QUALITY("Phẩm Chất"),
    ENHANCE("Cường Hóa")
}

/**
 * Strict 13-Category Visual-First Equipment & Treasure Vault (Section 3):
 * - Tap any slot tab -> displays ONLY compatible items for that exact slot!
 * - Sub-filters: Tất cả / Đang mặc / Chưa mặc / Nâng được.
 * - Tap any item -> Clean Detail & Stat/Combat Power Comparison Popup against the currently equipped item in that slot!
 */
@Composable
fun EquipmentScreen(
    profile: SaveProfile,
    onEquip: (String) -> Unit,
    onUnequip: (EquipmentSlot) -> Unit,
    onEnhance: (String) -> Unit,
    onSynthesize: (EquipmentSynthesisManager.SynthesisCandidate) -> Unit = {},
    onEquipCosmetic: (String?) -> Unit = {},
    onUpgradeMount: () -> Unit = {},
    onUpgradeWingHalo: () -> Unit = {},
    onUpgradeSpiritPet: () -> Unit = {},
    onEquipArtifact: (SupremeArtifactId) -> Unit = {},
    onEquipDharma: (DharmaFormId) -> Unit = {},
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var activeTab by remember { mutableStateOf(EquipmentVaultTab.WEAPON) }
    var subFilter by remember { mutableStateOf(GearSubFilter.ALL) }
    var sortMode by remember { mutableStateOf(VaultSortMode.QUALITY) }
    var inspectedUid by remember { mutableStateOf<String?>(null) }

    val equippedWeapon = remember(profile) { profile.resolveEquippedWeapon() }
    val equippedAcc = remember(profile) { profile.resolveEquippedAccessories() }
    val equippedUids = remember(profile) {
        buildSet {
            add(equippedWeapon.uid)
            addAll(equippedAcc.values.map { it.uid })
        }
    }
    val synthCandidates = remember(profile.inventory, equippedUids, activeTab) {
        val slot = activeTab.slotFilter
        EquipmentSynthesisManager.findSynthesizableGroups(profile.inventory, equippedUids)
            .filter { slot == null || it.slot == slot }
    }

    val filteredGear = remember(profile.inventory, activeTab, subFilter, sortMode, equippedUids, profile.linhThach, profile.materials) {
        val targetSlot = activeTab.slotFilter ?: return@remember emptyList()
        profile.inventory
            .filter { item ->
                if (item.slot != targetSlot) return@filter false
                when (subFilter) {
                    GearSubFilter.ALL -> true
                    GearSubFilter.EQUIPPED -> item.uid in equippedUids
                    GearSubFilter.UNEQUIPPED -> item.uid !in equippedUids
                    GearSubFilter.ENHANCEABLE -> {
                        val c = EquipmentEnhancementManager.costForNextLevel(item)
                        c != null && EquipmentEnhancementManager.canAfford(c, profile.linhThach, profile.materials)
                    }
                }
            }
            .sortedWith(
                when (sortMode) {
                    VaultSortMode.QUALITY -> compareByDescending<EquipmentInstance> { it.uid in equippedUids }
                        .thenByDescending { it.quality.rank }
                        .thenByDescending { it.enhanceLevel }
                    VaultSortMode.ENHANCE -> compareByDescending<EquipmentInstance> { it.enhanceLevel }
                        .thenByDescending { it.quality.rank }
                }
            )
    }

    val inspectedItem = inspectedUid?.let { uid -> profile.inventory.firstOrNull { it.uid == uid } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF15101F), XianxiaPalette.Obsidian)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 1120.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // === TOP BAR: BACK + STRICT SLOT ICON TABS (Real PNG artwork!) + CURRENCY ===
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1C1628))
                        .border(1.dp, XianxiaPalette.Gold.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = XianxiaPalette.Gold, modifier = Modifier.size(19.dp))
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    EquipmentVaultTab.entries.forEach { tab ->
                        val sel = tab == activeTab
                        Surface(
                            onClick = { activeTab = tab },
                            shape = RoundedCornerShape(12.dp),
                            color = if (sel) XianxiaPalette.Gold.copy(alpha = 0.22f) else Color(0xCC171322),
                            border = BorderStroke(if (sel) 1.3.dp else 1.dp, if (sel) XianxiaPalette.Gold else Color(0xFF3E384E))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                CachedAssetImage(
                                    assetKey = AssetLoader.resolveKeyOrFallback(tab.iconAssetKey, AssetLoader.KEY_CHEST_CLOSED),
                                    contentDescription = tab.label,
                                    fallbackColor = if (sel) XianxiaPalette.Gold else XianxiaPalette.Azure,
                                    fallbackLabel = tab.label.take(2),
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    tab.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                    color = if (sel) XianxiaPalette.Gold else XianxiaPalette.Silver,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                XianxiaAssetPill(AssetLoader.KEY_CURRENCY_LINH_THACH, "${profile.linhThach}", XianxiaPalette.Jade)
            }

            // === SUB-FILTER & SORT ROW (Only for the 6 Gear Slot Tabs) ===
            if (activeTab.slotFilter != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        GearSubFilter.entries.forEach { f ->
                            val sel = f == subFilter
                            Surface(
                                onClick = { subFilter = f },
                                shape = RoundedCornerShape(9.dp),
                                color = if (sel) XianxiaPalette.Azure.copy(alpha = 0.24f) else Color(0xAA171322),
                                border = BorderStroke(1.dp, if (sel) XianxiaPalette.Azure else Color(0xFF3A3449))
                            ) {
                                Text(
                                    f.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                    color = if (sel) XianxiaPalette.Azure else XianxiaPalette.Muted,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        synthCandidates.forEach { cand ->
                            val nextT = cand.quality.next()?.let { XianxiaQualityTier.from(it) } ?: XianxiaQualityTier.LINH_KHI
                            Surface(
                                onClick = { onSynthesize(cand) },
                                shape = RoundedCornerShape(9.dp),
                                color = Color(0xDD251833),
                                border = BorderStroke(1.dp, nextT.primaryColor)
                            ) {
                                Text(
                                    "✦ Hợp 3→1 (${nextT.displayName})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold),
                                    color = nextT.primaryColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = {
                            sortMode = if (sortMode == VaultSortMode.QUALITY) VaultSortMode.ENHANCE else VaultSortMode.QUALITY
                        },
                        shape = RoundedCornerShape(9.dp),
                        color = Color(0xCC1A1526),
                        border = BorderStroke(1.dp, XianxiaPalette.Gold.copy(alpha = 0.6f))
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sắp xếp", tint = XianxiaPalette.Gold, modifier = Modifier.size(14.dp))
                            Text(sortMode.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = XianxiaPalette.Gold)
                        }
                    }
                }
            }

            // === MAIN CONTENT GRID ===
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val cols = (maxWidth / 82.dp).toInt().coerceIn(4, 10)
                when {
                    activeTab.slotFilter != null -> {
                        if (filteredGear.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    XianxiaItemFrame(
                                        tier = XianxiaQualityTier.PHAM_KHI,
                                        assetKey = null,
                                        fallbackLabel = DaoistTitleResolver.shortSlotLabel(activeTab.slotFilter!!),
                                        size = 76.dp,
                                        emptySlotType = activeTab.slotFilter
                                    )
                                    Text(
                                        "Chưa có vật phẩm thuộc nhóm ${activeTab.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = XianxiaPalette.Muted
                                    )
                                }
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(cols),
                                contentPadding = PaddingValues(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredGear, key = { it.uid }) { item ->
                                    val isEq = item.uid in equippedUids
                                    val tier = XianxiaQualityTier.from(item.quality, item.enhanceLevel)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        XianxiaItemFrame(
                                            tier = tier,
                                            assetKey = item.assetKey,
                                            fallbackLabel = item.name.take(2),
                                            size = 72.dp,
                                            selected = isEq,
                                            badgeTopRight = if (item.enhanceLevel > 0) "+${item.enhanceLevel}" else null,
                                            badgeBottomLeft = if (isEq) "Mặc" else null,
                                            onClick = { inspectedUid = item.uid }
                                        )
                                        Text(
                                            item.name,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                            color = tier.primaryColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    activeTab == EquipmentVaultTab.MOUNT -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols.coerceAtMost(5)),
                            contentPadding = PaddingValues(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(MountTier.entries) { m ->
                                val owned = profile.mountTier >= m.tier
                                val active = profile.mountTier == m.tier
                                val isNext = profile.mountTier + 1 == m.tier
                                PillarCatalogCard(
                                    name = m.displayName,
                                    statLine = "+${(m.moveSpeedBonus * 100).roundToInt()}% Tốc • +${m.flatHpBonus.roundToInt()} HP",
                                    assetKey = XianxiaExpansionArtResolver.mountKey(m.tier),
                                    accent = m.color,
                                    owned = owned,
                                    active = active,
                                    actionLabel = if (isNext) "Tiến Hóa (${m.upgradeLinhThach}LT)" else if (active) "Đang Cưỡi" else if (owned) "Đã Mở" else "TV ${m.unlockTuViLevel}",
                                    actionEnabled = isNext,
                                    onAction = onUpgradeMount
                                )
                            }
                        }
                    }

                    activeTab == EquipmentVaultTab.WING -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols.coerceAtMost(5)),
                            contentPadding = PaddingValues(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(WingHaloTier.entries) { w ->
                                val owned = profile.wingHaloTier >= w.tier
                                val active = profile.wingHaloTier == w.tier
                                val isNext = profile.wingHaloTier + 1 == w.tier
                                PillarCatalogCard(
                                    name = w.displayName,
                                    statLine = "+${(w.damageBonus * 100).roundToInt()}% ST • -${(w.cdrBonus * 100).roundToInt()}% Hồi",
                                    assetKey = XianxiaExpansionArtResolver.wingKey(w.tier),
                                    accent = w.color,
                                    owned = owned,
                                    active = active,
                                    actionLabel = if (isNext) "Thăng (${w.upgradeLinhThach}LT)" else if (active) "Đang Đeo" else if (owned) "Đã Mở" else "TV ${w.unlockTuViLevel}",
                                    actionEnabled = isNext,
                                    onAction = onUpgradeWingHalo
                                )
                            }
                        }
                    }

                    activeTab == EquipmentVaultTab.PET -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols.coerceAtMost(5)),
                            contentPadding = PaddingValues(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(SpiritPetTier.entries) { pet ->
                                val owned = profile.spiritPetTier >= pet.tier
                                val active = profile.spiritPetTier == pet.tier
                                val isNext = profile.spiritPetTier + 1 == pet.tier
                                PillarCatalogCard(
                                    name = pet.displayName,
                                    statLine = "+${(pet.critBonus * 100).roundToInt()}% Bạo • Linh Tiễn ${pet.boltDamageBase.roundToInt()}",
                                    assetKey = XianxiaExpansionArtResolver.petKey(pet.tier),
                                    accent = pet.color,
                                    owned = owned,
                                    active = active,
                                    actionLabel = if (isNext) "Tiến Hóa (${pet.upgradeLinhThach}LT)" else if (active) "Hộ Vệ" else if (owned) "Đã Mở" else "TV ${pet.unlockTuViLevel}",
                                    actionEnabled = isNext,
                                    onAction = onUpgradeSpiritPet
                                )
                            }
                        }
                    }

                    activeTab == EquipmentVaultTab.ARTIFACT -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols.coerceAtMost(5)),
                            contentPadding = PaddingValues(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(SupremeArtifactId.entries) { art ->
                                val owned = profile.tuViLevel >= art.unlockTuViLevel
                                val active = profile.equippedArtifact == art
                                PillarCatalogCard(
                                    name = art.displayName,
                                    statLine = "Chủ động • Hồi ${art.cooldownSec.roundToInt()}s",
                                    assetKey = XianxiaExpansionArtResolver.artifactKey(art),
                                    accent = art.color,
                                    owned = owned,
                                    active = active,
                                    actionLabel = if (active) "Đang Dùng" else if (owned) "Trang Bị" else "🔒 TV ${art.unlockTuViLevel}",
                                    actionEnabled = owned && !active,
                                    onAction = { onEquipArtifact(art) }
                                )
                            }
                        }
                    }

                    activeTab == EquipmentVaultTab.DHARMA -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols.coerceAtMost(4)),
                            contentPadding = PaddingValues(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(DharmaFormId.entries) { form ->
                                val owned = profile.tuViLevel >= form.unlockTuViLevel
                                val active = profile.equippedDharma == form
                                PillarCatalogCard(
                                    name = form.displayName,
                                    statLine = "8s • x3 Sát Thương • Bất Tử",
                                    assetKey = XianxiaExpansionArtResolver.dharmaKey(form),
                                    accent = form.color,
                                    owned = owned,
                                    active = active,
                                    actionLabel = if (active) "Đang Chọn" else if (owned) "Chọn" else "🔒 TV ${form.unlockTuViLevel}",
                                    actionEnabled = owned && !active,
                                    onAction = { onEquipDharma(form) }
                                )
                            }
                        }
                    }

                    activeTab == EquipmentVaultTab.COSMETICS -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols.coerceAtMost(6)),
                            contentPadding = PaddingValues(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(HeroCosmeticRegistry.allSkins) { skin ->
                                val owned = skin.cosmeticId == null || skin.cosmeticId in profile.unlockedCosmetics
                                val active = profile.equippedCosmeticId == skin.cosmeticId
                                val tier = XianxiaQualityTier.from(skin.quality)
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    XianxiaItemFrame(
                                        tier = tier,
                                        assetKey = skin.assetKey,
                                        fallbackLabel = "NT",
                                        size = 78.dp,
                                        selected = active,
                                        badgeTopRight = if (!owned) "🔒" else if (active) "✓" else null,
                                        onClick = { onEquipCosmetic(skin.cosmeticId) }
                                    )
                                    Text(skin.displayName, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = if (owned) tier.primaryColor else XianxiaPalette.Muted, maxLines = 1)
                                }
                            }
                        }
                    }

                    else -> {
                        val matEntries = listOf(
                            Triple(MaterialId.ENHANCE_STONE.displayName, MaterialId.ENHANCE_STONE.assetKey, (profile.materials[MaterialId.ENHANCE_STONE] ?: 0) to XianxiaQualityTier.LINH_KHI),
                            Triple(MaterialId.SPIRIT_ESSENCE.displayName, MaterialId.SPIRIT_ESSENCE.assetKey, (profile.materials[MaterialId.SPIRIT_ESSENCE] ?: 0) to XianxiaQualityTier.BAO_KHI),
                            Triple(MaterialId.DIVINE_CRYSTAL.displayName, MaterialId.DIVINE_CRYSTAL.assetKey, (profile.materials[MaterialId.DIVINE_CRYSTAL] ?: 0) to XianxiaQualityTier.PHAP_KHI),
                            Triple(MaterialId.CELESTIAL_CORE.displayName, MaterialId.CELESTIAL_CORE.assetKey, (profile.materials[MaterialId.CELESTIAL_CORE] ?: 0) to XianxiaQualityTier.TIEN_KHI),
                            Triple("Linh Đan", XianxiaExpansionArtResolver.linhDanKey(), profile.linhDan to XianxiaQualityTier.LINH_KHI),
                            Triple("Tiên Tinh", XianxiaExpansionArtResolver.tienTinhKey(), profile.tienTinh to XianxiaQualityTier.PHAP_KHI),
                            Triple("Linh Thảo", XianxiaExpansionArtResolver.linhThaoKey(), profile.linhThao to XianxiaQualityTier.LINH_KHI),
                            Triple("Mảnh Bảo Khí", XianxiaExpansionArtResolver.gearShardKey(), profile.gearShards to XianxiaQualityTier.PHAP_KHI)
                        )
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols.coerceAtMost(6)),
                            contentPadding = PaddingValues(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(matEntries) { (name, key, qtyPair) ->
                                val (qty, tier) = qtyPair
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    XianxiaItemFrame(tier = tier, assetKey = key, fallbackLabel = name.take(2), size = 72.dp, badgeTopRight = "×$qty")
                                    Text(name, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = tier.primaryColor, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // === DETAIL & LIVE COMBAT POWER COMPARISON POPUP ===
        if (inspectedItem != null) {
            val currentlyInSlot = if (inspectedItem.slot == EquipmentSlot.WEAPON) equippedWeapon else equippedAcc[inspectedItem.slot]
            VaultItemDetailPopup(
                item = inspectedItem,
                currentlyEquippedInSlot = currentlyInSlot,
                isEquipped = inspectedItem.uid in equippedUids,
                profile = profile,
                onEquip = { onEquip(inspectedItem.uid) },
                onUnequip = { onUnequip(inspectedItem.slot) },
                onEnhance = { onEnhance(inspectedItem.uid) },
                onDismiss = { inspectedUid = null }
            )
        }
    }
}

@Composable
private fun PillarCatalogCard(
    name: String,
    statLine: String,
    assetKey: String,
    accent: Color,
    owned: Boolean,
    active: Boolean,
    actionLabel: String,
    actionEnabled: Boolean,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xE8161222),
        border = BorderStroke(if (active) 1.8.dp else 1.dp, if (active) XianxiaPalette.Gold else accent.copy(alpha = if (owned) 0.7f else 0.25f))
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            CachedAssetImage(
                assetKey = assetKey,
                contentDescription = name,
                fallbackColor = accent,
                fallbackLabel = name.take(2),
                modifier = Modifier.size(64.dp).alpha(if (owned) 1f else 0.42f)
            )
            Text(name, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = if (owned) accent else XianxiaPalette.Muted, maxLines = 1)
            Text(statLine, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = XianxiaPalette.Silver, maxLines = 1)
            Button(
                onClick = onAction,
                enabled = actionEnabled,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (active) XianxiaPalette.Gold else accent,
                    contentColor = Color(0xFF100C14)
                ),
                modifier = Modifier.fillMaxWidth().height(32.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold), maxLines = 1)
            }
        }
    }
}

@Composable
private fun VaultItemDetailPopup(
    item: EquipmentInstance,
    currentlyEquippedInSlot: EquipmentInstance?,
    isEquipped: Boolean,
    profile: SaveProfile,
    onEquip: () -> Unit,
    onUnequip: () -> Unit,
    onEnhance: () -> Unit,
    onDismiss: () -> Unit
) {
    val tier = XianxiaQualityTier.from(item.quality, item.enhanceLevel)
    val stats = remember(item) { item.computeStats() }
    val cost = remember(item) { EquipmentEnhancementManager.costForNextLevel(item) }
    val canAfford = cost != null && EquipmentEnhancementManager.canAfford(cost, profile.linhThach, profile.materials)

    // Exact Combat Power preview delta if player equips this item into its compatible slot!
    val powerDelta = remember(profile, item, isEquipped) {
        if (isEquipped) 0
        else {
            val currentCp = CombatPowerManager.computeTotalPower(profile.computeMetaBonuses(), profile.tuViLevel)
            val simulatedProfile = if (item.slot == EquipmentSlot.WEAPON) {
                profile.copy(equippedWeaponUid = item.uid)
            } else {
                profile.copy(equippedAccessories = profile.equippedAccessories + (item.slot to item.uid))
            }
            val nextCp = CombatPowerManager.computeTotalPower(simulatedProfile.computeMetaBonuses(), profile.tuViLevel)
            nextCp - currentCp
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xAA06050A)).clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xF7161122),
            border = BorderStroke(1.8.dp, tier.primaryColor),
            modifier = Modifier.padding(18.dp).clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(16.dp).width(340.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    XianxiaItemFrame(
                        tier = tier,
                        assetKey = item.assetKey,
                        fallbackLabel = item.name.take(2),
                        size = 74.dp,
                        badgeTopRight = if (item.enhanceLevel > 0) "+${item.enhanceLevel}" else null
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = tier.primaryColor)
                        Text("${tier.displayName} • ${DaoistTitleResolver.xianxiaSlotName(item.slot)}", style = MaterialTheme.typography.labelSmall, color = XianxiaPalette.Silver)
                        if (isEquipped) {
                            Text("✦ Đang Trang Bị", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = XianxiaPalette.Gold)
                        } else {
                            val deltaColor = if (powerDelta >= 0) XianxiaPalette.Jade else XianxiaPalette.Crimson
                            val sign = if (powerDelta >= 0) "+" else ""
                            Text(
                                "So với ${currentlyEquippedInSlot?.name ?: "ô trống"}: $sign$powerDelta Chiến Lực",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = deltaColor
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    stats.summaryLines().forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.labelMedium, color = XianxiaPalette.Jade)
                    }
                }

                if (cost != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        XianxiaAssetPill(AssetLoader.KEY_CURRENCY_LINH_THACH, "${cost.linhThach}", XianxiaPalette.Azure)
                        cost.materials.forEach { (mat, qty) ->
                            val owned = profile.materials[mat] ?: 0
                            XianxiaAssetPill(mat.assetKey, "$owned/$qty", if (owned >= qty) XianxiaPalette.Jade else XianxiaPalette.Crimson)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isEquipped && item.slot.isAccessory) {
                        OutlinedButton(onClick = onUnequip, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                            Text("Tháo", color = XianxiaPalette.Silver)
                        }
                    } else if (!isEquipped) {
                        Button(
                            onClick = onEquip,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = XianxiaPalette.Azure, contentColor = Color(0xFF07131C))
                        ) { Text("Trang Bị", fontWeight = FontWeight.ExtraBold) }
                    }
                    if (cost != null) {
                        Button(
                            onClick = onEnhance,
                            enabled = canAfford,
                            modifier = Modifier.weight(1.2f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = XianxiaPalette.Gold, contentColor = Color(0xFF1A0F05))
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cường Hóa +${item.enhanceLevel + 1}", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
