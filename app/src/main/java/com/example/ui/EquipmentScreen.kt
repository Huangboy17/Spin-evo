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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.Sort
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.assets.AssetLoader
import com.example.game.core.SaveProfile
import com.example.game.cultivation.EquipmentSynthesisManager
import com.example.game.meta.EquipmentEnhancementManager
import com.example.game.meta.EquipmentInstance
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.ItemQuality
import com.example.game.meta.MaterialId

private enum class VaultCategory(val label: String, val icon: ImageVector) {
    GEAR("Trang Bị", Icons.Rounded.Inventory2),
    MATERIALS("Nguyên Liệu", Icons.Rounded.Diamond),
    PILLS("Đan Dược", Icons.Rounded.LocalPharmacy),
    COSMETICS("Ngoại Trang", Icons.Rounded.Checkroom)
}

private enum class VaultSortMode(val label: String) {
    QUALITY("Phẩm Chất"),
    ENHANCE("Cường Hóa"),
    SLOT("Loại Ô")
}

/**
 * Visual-First Treasure Vault Inventory & Enhancement Screen (Section 6):
 * - Large ornate 7-tier quality icon grid (zero prose clutter inside grid!)
 * - Icon category filters (Trang Bị, Nguyên Liệu, Đan Dược, Ngoại Trang) + Sort modes
 * - Tap any item for clean Detail Popup (Equip/Unequip, Enhance +0..+10, 3->1 Synthesis).
 */
@Composable
fun EquipmentScreen(
    profile: SaveProfile,
    onEquip: (String) -> Unit,
    onUnequip: (EquipmentSlot) -> Unit,
    onEnhance: (String) -> Unit,
    onSynthesize: (EquipmentSynthesisManager.SynthesisCandidate) -> Unit = {},
    onEquipCosmetic: (String?) -> Unit = {},
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var category by remember { mutableStateOf(VaultCategory.GEAR) }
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
    val synthCandidates = remember(profile.inventory, equippedUids) {
        EquipmentSynthesisManager.findSynthesizableGroups(profile.inventory, equippedUids)
    }

    val sortedGear = remember(profile.inventory, sortMode, equippedUids) {
        when (sortMode) {
            VaultSortMode.QUALITY -> profile.inventory.sortedWith(
                compareByDescending<EquipmentInstance> { it.uid in equippedUids }
                    .thenByDescending { it.quality.rank }
                    .thenByDescending { it.enhanceLevel }
            )
            VaultSortMode.ENHANCE -> profile.inventory.sortedWith(
                compareByDescending<EquipmentInstance> { it.enhanceLevel }
                    .thenByDescending { it.quality.rank }
            )
            VaultSortMode.SLOT -> profile.inventory.sortedWith(
                compareBy<EquipmentInstance> { it.slot.ordinal }
                    .thenByDescending { it.quality.rank }
            )
        }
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
                .widthIn(max = 1080.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Visual Header: Back + Icon Category Tabs + Sort + Currencies
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        VaultCategory.entries.forEach { cat ->
                            val sel = cat == category
                            Surface(
                                onClick = { category = cat },
                                shape = RoundedCornerShape(11.dp),
                                color = if (sel) XianxiaPalette.Gold.copy(alpha = 0.22f) else Color(0xCC171322),
                                border = BorderStroke(1.dp, if (sel) XianxiaPalette.Gold else Color(0xFF3E384E))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(cat.icon, contentDescription = cat.label, tint = if (sel) XianxiaPalette.Gold else XianxiaPalette.Muted, modifier = Modifier.size(15.dp))
                                    Text(cat.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold), color = if (sel) XianxiaPalette.Gold else XianxiaPalette.Muted)
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (category == VaultCategory.GEAR) {
                        Surface(
                            onClick = {
                                val nextOrd = (sortMode.ordinal + 1) % VaultSortMode.entries.size
                                sortMode = VaultSortMode.entries[nextOrd]
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xCC1A1526),
                            border = BorderStroke(1.dp, XianxiaPalette.Azure.copy(alpha = 0.65f))
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.Sort, contentDescription = "Sắp xếp", tint = XianxiaPalette.Azure, modifier = Modifier.size(14.dp))
                                Text(sortMode.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = XianxiaPalette.Azure)
                            }
                        }
                    }
                    XianxiaAssetPill(AssetLoader.KEY_CURRENCY_LINH_THACH, "${profile.linhThach}", XianxiaPalette.Jade)
                }
            }

            // Optional compact 3->1 Synthesis Quick Bar when eligible
            if (category == VaultCategory.GEAR && synthCandidates.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    synthCandidates.forEach { cand ->
                        val nextT = cand.quality.next()?.let { XianxiaQualityTier.from(it) } ?: XianxiaQualityTier.LINH_KHI
                        Surface(
                            onClick = { onSynthesize(cand) },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xDD221830),
                            border = BorderStroke(1.dp, nextT.primaryColor)
                        ) {
                            Text(
                                "✦ Hợp Thành 3× ${DaoistTitleResolver.xianxiaSlotName(cand.slot)} → ${nextT.displayName}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                color = nextT.primaryColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Main Vault Grid Area
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val cols = (maxWidth / 76.dp).toInt().coerceIn(4, 11)
                when (category) {
                    VaultCategory.GEAR -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols),
                            contentPadding = PaddingValues(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(sortedGear, key = { it.uid }) { item ->
                                val isEq = item.uid in equippedUids
                                val tier = XianxiaQualityTier.from(item.quality, item.enhanceLevel)
                                XianxiaItemFrame(
                                    tier = tier,
                                    assetKey = item.assetKey,
                                    fallbackLabel = item.name.take(2),
                                    size = 68.dp,
                                    selected = isEq,
                                    badgeTopRight = if (item.enhanceLevel > 0) "+${item.enhanceLevel}" else null,
                                    badgeBottomLeft = if (isEq) "Mặc" else null,
                                    onClick = { inspectedUid = item.uid }
                                )
                            }
                        }
                    }
                    VaultCategory.MATERIALS -> {
                        val matEntries = listOf(
                            Triple(MaterialId.ENHANCE_STONE.displayName, MaterialId.ENHANCE_STONE.assetKey, (profile.materials[MaterialId.ENHANCE_STONE] ?: 0) to XianxiaQualityTier.LINH_KHI),
                            Triple(MaterialId.SPIRIT_ESSENCE.displayName, MaterialId.SPIRIT_ESSENCE.assetKey, (profile.materials[MaterialId.SPIRIT_ESSENCE] ?: 0) to XianxiaQualityTier.BAO_KHI),
                            Triple(MaterialId.DIVINE_CRYSTAL.displayName, MaterialId.DIVINE_CRYSTAL.assetKey, (profile.materials[MaterialId.DIVINE_CRYSTAL] ?: 0) to XianxiaQualityTier.PHAP_KHI),
                            Triple(MaterialId.CELESTIAL_CORE.displayName, MaterialId.CELESTIAL_CORE.assetKey, (profile.materials[MaterialId.CELESTIAL_CORE] ?: 0) to XianxiaQualityTier.TIEN_KHI),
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
                                    XianxiaItemFrame(tier = tier, assetKey = key, fallbackLabel = name.take(2), size = 68.dp, badgeTopRight = "×$qty")
                                    Text(name, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = tier.primaryColor, maxLines = 1)
                                }
                            }
                        }
                    }
                    VaultCategory.PILLS -> {
                        val pillEntries = listOf(
                            Triple("Linh Đan", XianxiaExpansionArtResolver.linhDanKey(), profile.linhDan to XianxiaQualityTier.LINH_KHI),
                            Triple("Tiên Tinh", XianxiaExpansionArtResolver.tienTinhKey(), profile.tienTinh to XianxiaQualityTier.PHAP_KHI),
                            Triple("Linh Thạch", AssetLoader.KEY_CURRENCY_LINH_THACH, profile.linhThach to XianxiaQualityTier.BAO_KHI),
                            Triple("Tiên Ngọc", AssetLoader.KEY_CURRENCY_TIEN_NGOC, profile.tienNgoc to XianxiaQualityTier.HONG_MONG)
                        )
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            contentPadding = PaddingValues(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(pillEntries) { (name, key, qtyPair) ->
                                val (qty, tier) = qtyPair
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    XianxiaItemFrame(tier = tier, assetKey = key, fallbackLabel = name.take(2), size = 72.dp, badgeTopRight = "×$qty")
                                    Text(name, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = tier.primaryColor)
                                }
                            }
                        }
                    }
                    VaultCategory.COSMETICS -> {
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
                                        size = 74.dp,
                                        selected = active,
                                        badgeTopRight = if (!owned) "🔒" else if (active) "✓" else null,
                                        onClick = { onEquipCosmetic(skin.cosmeticId) }
                                    )
                                    Text(skin.displayName, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = if (owned) tier.primaryColor else XianxiaPalette.Muted, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Clean Detail & Enhancement Popup when tapping any Gear Icon
        if (inspectedItem != null) {
            VaultItemDetailPopup(
                item = inspectedItem,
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
private fun VaultItemDetailPopup(
    item: EquipmentInstance,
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
            Column(modifier = Modifier.padding(16.dp).width(330.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
