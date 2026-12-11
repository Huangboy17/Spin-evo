package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.assets.CachedAssetImage
import com.example.game.core.SaveProfile
import com.example.game.meta.AccountStatsManager
import com.example.game.meta.EquipmentEnhancementManager
import com.example.game.meta.EquipmentInstance
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.EquipmentSpecialEffect
import com.example.game.meta.ItemQuality
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Equipment, Inventory, Stat Comparison, and +0..+10 Enhancement Screen (Section VI, VII, VIII, XIV.3).
 */
@Composable
fun EquipmentScreen(
    profile: SaveProfile,
    onEquip: (String) -> Unit,
    onUnequip: (EquipmentSlot) -> Unit,
    onEnhance: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var slotFilter by remember { mutableStateOf<EquipmentSlot?>(null) }
    var qualityFilter by remember { mutableStateOf<ItemQuality?>(null) }
    var inspectedUid by remember { mutableStateOf<String?>(null) }

    val equippedWeapon = remember(profile) { profile.resolveEquippedWeapon() }
    val equippedAcc = remember(profile) { profile.resolveEquippedAccessories() }
    val equippedUids = remember(profile) {
        buildSet {
            add(equippedWeapon.uid)
            addAll(equippedAcc.values.map { it.uid })
        }
    }

    val filteredInventory = remember(profile.inventory, slotFilter, qualityFilter) {
        profile.inventory
            .filter { item ->
                (slotFilter == null || item.slot == slotFilter) &&
                    (qualityFilter == null || item.quality == qualityFilter)
            }
            .sortedWith(
                compareByDescending<EquipmentInstance> { it.uid in equippedUids }
                    .thenByDescending { it.quality.rank }
                    .thenByDescending { it.enhanceLevel }
            )
    }

    val inspectedItem = inspectedUid?.let { uid -> profile.inventory.firstOrNull { it.uid == uid } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1F1917), Color(0xFF110E11))))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            // Header + Currency summary
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E1918))
                            .border(1.dp, NeonGold.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = NeonGold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("TRANG BỊ & CƯỜNG HÓA", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = NeonGold)
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF17141A),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "💎 ${profile.linhThach} LT",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = NeonCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // 6 Equipped Slots Summary Bar
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF191518),
                border = BorderStroke(1.2.dp, NeonGold.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("ĐANG TRANG BỊ (BẤM ĐỂ XEM / CƯỜNG HÓA)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        EquipmentSlot.entries.forEach { slot ->
                            val item = if (slot == EquipmentSlot.WEAPON) equippedWeapon else equippedAcc[slot]
                            val col = item?.quality?.color ?: Color(0xFF3A353B)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (item != null) col.copy(alpha = 0.16f) else Color(0xFF100E13))
                                    .border(1.2.dp, col, RoundedCornerShape(10.dp))
                                    .clickable(enabled = item != null) { inspectedUid = item?.uid }
                                    .padding(vertical = 5.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (item != null) {
                                    CachedAssetImage(
                                        assetKey = item.assetKey,
                                        contentDescription = item.displayTitle,
                                        fallbackColor = col,
                                        fallbackLabel = slot.displayName.take(2),
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Text(
                                        text = if (item.enhanceLevel > 0) "+${item.enhanceLevel}" else "Mặc",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                        color = col,
                                        maxLines = 1
                                    )
                                } else {
                                    Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                                        Text("—", color = TextMuted)
                                    }
                                    Text(
                                        text = slot.displayName.split(" ").first(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                        color = TextMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Filter Chips: Slot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterPill("Tất cả ô", slotFilter == null, NeonGold) { slotFilter = null }
                EquipmentSlot.entries.forEach { slot ->
                    FilterPill(slot.displayName, slotFilter == slot, NeonCyan) { slotFilter = slot }
                }
            }

            Spacer(Modifier.height(5.dp))

            // Filter Chips: Quality
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterPill("Mọi phẩm chất", qualityFilter == null, NeonGold) { qualityFilter = null }
                ItemQuality.entries.forEach { q ->
                    FilterPill(q.displayName, qualityFilter == q, q.color) { qualityFilter = q }
                }
            }

            // Inventory List
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredInventory, key = { it.uid }) { item ->
                    val isEquipped = item.uid in equippedUids
                    val statsLines = remember(item) { item.computeStats().summaryLines() }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { inspectedUid = item.uid },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isEquipped) Color(0xFF231C1B) else Color(0xFF181519),
                        border = BorderStroke(if (isEquipped) 1.8.dp else 1.2.dp, item.quality.color.copy(alpha = if (isEquipped) 0.95f else 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(item.quality.color.copy(alpha = 0.16f))
                                    .border(1.5.dp, item.quality.color, RoundedCornerShape(12.dp))
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CachedAssetImage(
                                    assetKey = item.assetKey,
                                    contentDescription = item.displayTitle,
                                    fallbackColor = item.quality.color,
                                    fallbackLabel = item.slot.displayName.take(2),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.displayTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = item.quality.color,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isEquipped) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = NeonGold) {
                                            Text(
                                                "ĐANG MẶC",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                                                color = Color(0xFF1A0F05),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${item.slot.displayName} • ${item.quality.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                Text(
                                    text = statsLines.take(3).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Item Inspection, Stat Comparison & +0..+10 Enhancement Modal
        if (inspectedItem != null) {
            EquipmentDetailAndEnhanceModal(
                item = inspectedItem,
                profile = profile,
                isEquipped = inspectedItem.uid in equippedUids,
                onEquip = { onEquip(inspectedItem.uid) },
                onUnequip = { onUnequip(inspectedItem.slot) },
                onEnhance = { onEnhance(inspectedItem.uid) },
                onDismiss = { inspectedUid = null }
            )
        }
    }
}

@Composable
private fun EquipmentDetailAndEnhanceModal(
    item: EquipmentInstance,
    profile: SaveProfile,
    isEquipped: Boolean,
    onEquip: () -> Unit,
    onUnequip: () -> Unit,
    onEnhance: () -> Unit,
    onDismiss: () -> Unit
) {
    val currentStats = remember(item) { item.computeStats() }
    val nextCost = remember(item) { EquipmentEnhancementManager.costForNextLevel(item) }
    val nextStats = remember(item) {
        if (item.enhanceLevel < EquipmentEnhancementManager.MAX_ENHANCE_LEVEL) {
            item.computeStats(overrideEnhanceLevel = item.enhanceLevel + 1)
        } else null
    }
    val canAffordEnhance = nextCost != null && EquipmentEnhancementManager.canAfford(nextCost, profile.linhThach, profile.materials)

    // Compare Combat Power BEFORE vs AFTER equipping this item
    val currentMeta = remember(profile) { profile.computeMetaBonuses() }
    val currentPower = remember(currentMeta, profile.accountLevel) {
        AccountStatsManager.computeCombatPower(currentMeta, profile.accountLevel)
    }
    val simulatedPower = remember(profile, item) {
        val simProfile = if (item.slot == EquipmentSlot.WEAPON) {
            profile.copy(equippedWeaponUid = item.uid)
        } else {
            val acc = profile.equippedAccessories.toMutableMap()
            acc[item.slot] = item.uid
            profile.copy(equippedAccessories = acc)
        }
        AccountStatsManager.computeCombatPower(simProfile.computeMetaBonuses(), profile.accountLevel)
    }
    val powerDelta = simulatedPower - currentPower

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD80A080C))
            .clickable(onClick = onDismiss)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {}),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF1C1719),
            border = BorderStroke(2.dp, item.quality.color)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(item.quality.color.copy(alpha = 0.2f))
                            .border(1.8.dp, item.quality.color, RoundedCornerShape(14.dp))
                            .padding(5.dp)
                    ) {
                        CachedAssetImage(
                            assetKey = item.assetKey,
                            contentDescription = item.displayTitle,
                            fallbackColor = item.quality.color,
                            fallbackLabel = "TB",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.displayTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = item.quality.color)
                        Text("${item.slot.displayName} • ${item.quality.displayName}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        if (!isEquipped) {
                            val sign = if (powerDelta >= 0) "+" else ""
                            Text(
                                text = "So sánh Lực Chiến nếu mặc: $sign$powerDelta ($currentPower → $simulatedPower)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (powerDelta >= 0) NeonLime else NeonDangerRed
                            )
                        }
                    }
                }

                // Current Stats
                Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF131015), border = BorderStroke(1.dp, ArenaBorderGlow)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("CHỈ SỐ HIỆN TẠI (+${item.enhanceLevel})", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NeonCyan)
                        currentStats.summaryLines().forEach { line ->
                            Text("• $line", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        val eff = item.effectiveSpecialEffect()
                        if (eff != EquipmentSpecialEffect.NONE) {
                            Spacer(Modifier.height(3.dp))
                            Text("★ ${eff.displayName}: ${eff.description}", style = MaterialTheme.typography.labelSmall, color = NeonGold)
                        }
                    }
                }

                // Enhancement Section (+0 -> +10, guaranteed 100%)
                if (nextCost != null && nextStats != null) {
                    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF17131A), border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.55f))) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "SAU KHI CƯỜNG HÓA (+${item.enhanceLevel} → +${item.enhanceLevel + 1}) • 100% THÀNH CÔNG",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = NeonGold
                            )
                            nextStats.summaryLines().forEach { line ->
                                Text("→ $line", style = MaterialTheme.typography.bodySmall, color = NeonLime)
                            }
                            if (nextCost.milestoneNote != null) {
                                Text("★ ${nextCost.milestoneNote}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NeonGold)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Chi phí: ${nextCost.linhThach} Linh Thạch (Có: ${profile.linhThach})",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (profile.linhThach >= nextCost.linhThach) NeonCyan else NeonDangerRed
                            )
                            nextCost.materials.forEach { (mat, qty) ->
                                val owned = profile.materials[mat] ?: 0
                                Text(
                                    text = "• ${mat.displayName}: $owned / $qty",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (owned >= qty) NeonLime else NeonDangerRed
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onEnhance,
                        enabled = canAffordEnhance,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color(0xFF0A1219))
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CƯỜNG HÓA LÊN +${item.enhanceLevel + 1}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
                    }
                } else {
                    Text("★ TRANG BỊ ĐÃ ĐẠT CẤP CƯỜNG HÓA TỐI ĐA (+10)!", style = MaterialTheme.typography.labelMedium, color = NeonGold)
                }

                // Equip / Unequip / Close buttons
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isEquipped) {
                        Button(
                            onClick = onEquip,
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = Color(0xFF1A0F05))
                        ) {
                            Text("TRANG BỊ", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
                        }
                    } else if (item.slot.isAccessory) {
                        OutlinedButton(
                            onClick = onUnequip,
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, NeonDangerRed)
                        ) {
                            Text("THÁO RA", color = NeonDangerRed, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ArenaBorderGlow)
                    ) {
                        Text("ĐÓNG", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) color.copy(alpha = 0.24f) else Color(0xFF161318),
        border = BorderStroke(if (selected) 1.4.dp else 1.dp, if (selected) color else Color(0xFF332D35))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
            color = if (selected) color else TextSecondary,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
        )
    }
}
