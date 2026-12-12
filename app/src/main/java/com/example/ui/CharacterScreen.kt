package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.assets.AssetLoader
import com.example.game.assets.CachedAssetImage
import com.example.game.core.SaveProfile
import com.example.game.meta.AccountProgressionManager
import com.example.game.meta.AccountStatsManager
import com.example.game.meta.EquipmentSlot
import com.example.game.stats.CharacterStats
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * Character Profile & Account Level Screen (Section V.4 & XIV.2).
 */
@Composable
fun CharacterScreen(
    profile: SaveProfile,
    onOpenEquipment: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    val meta = remember(profile) { profile.computeMetaBonuses() }
    val combatPower = remember(meta, profile.accountLevel) { AccountStatsManager.computeCombatPower(meta, profile.accountLevel) }
    val previewStats = remember(meta) { CharacterStats().apply { resetToBase(meta) } }
    val equippedWeapon = remember(profile) { profile.resolveEquippedWeapon() }
    val equippedAcc = remember(profile) { profile.resolveEquippedAccessories() }
    val expReq = AccountProgressionManager.expRequiredForLevel(profile.accountLevel)
    val expProgress = (profile.accountExp.toFloat() / expReq.coerceAtLeast(1)).coerceIn(0f, 1f)
    val totalClears = profile.dungeonRecords.values.sumOf { it.clearCount }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF201A18), Color(0xFF110E11))))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                Text("HỒ SƠ NHÂN VẬT", style = MaterialTheme.typography.titleLarge, color = NeonGold)
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Hero Avatar + Account Level + EXP Bar + Combat Power
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFF1B1618),
                        border = BorderStroke(1.5.dp, NeonGold.copy(alpha = 0.65f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(84.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Brush.radialGradient(listOf(NeonGold.copy(alpha = 0.28f), Color(0xFF100E12))))
                                        .border(1.8.dp, NeonGold, RoundedCornerShape(18.dp))
                                        .padding(4.dp)
                                ) {
                                    CachedAssetImage(
                                        assetKey = AssetLoader.KEY_HERO,
                                        contentDescription = profile.accountName,
                                        fallbackColor = NeonGold,
                                        fallbackLabel = "HERO",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = profile.accountName,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Level Tài Khoản: Lv.${profile.accountLevel} / ${AccountProgressionManager.MAX_ACCOUNT_LEVEL}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = NeonCyan
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = NeonGold.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, NeonGold)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonGold, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "LỰC CHIẾN: $combatPower",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = NeonGold
                                            )
                                        }
                                    }
                                }
                            }

                            // Account EXP Bar
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Kinh nghiệm Tài Khoản", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text("${profile.accountExp} / $expReq EXP", style = MaterialTheme.typography.labelSmall, color = NeonGold)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xFF0E0C10))
                                        .border(1.dp, Color(0xFF3A312C), RoundedCornerShape(50))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(expProgress)
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Brush.horizontalGradient(listOf(NeonGold, NeonCyan)))
                                    )
                                }
                            }
                        }
                    }
                }

                // Equipped Main Weapon + 5 Accessory Slots Preview
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF191518),
                        border = BorderStroke(1.2.dp, ArenaBorderGlow)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TRANG BỊ XUẤT TRẬN", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = NeonGold)
                                Button(
                                    onClick = onOpenEquipment,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = Color(0xFF1A0F05))
                                ) {
                                    Text("QUẢN LÝ & CƯỜNG HÓA", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold))
                                }
                            }

                            // Main Weapon Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(equippedWeapon.quality.color.copy(alpha = 0.14f))
                                    .border(1.4.dp, equippedWeapon.quality.color, RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenEquipment)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CachedAssetImage(
                                    assetKey = equippedWeapon.assetKey,
                                    contentDescription = equippedWeapon.displayTitle,
                                    fallbackColor = equippedWeapon.quality.color,
                                    fallbackLabel = "VK",
                                    modifier = Modifier.size(46.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = equippedWeapon.displayTitle,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = equippedWeapon.quality.color
                                    )
                                    Text(
                                        text = "Vũ Khí Chính • ${equippedWeapon.quality.displayName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }

                            // 5 Accessories Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EquipmentSlot.accessorySlots.forEach { slot ->
                                    val acc = equippedAcc[slot]
                                    val col = acc?.quality?.color ?: Color(0xFF3A353B)
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (acc != null) col.copy(alpha = 0.14f) else Color(0xFF110F14))
                                            .border(1.2.dp, col, RoundedCornerShape(10.dp))
                                            .clickable(onClick = onOpenEquipment)
                                            .padding(6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        if (acc != null) {
                                            CachedAssetImage(
                                                assetKey = acc.assetKey,
                                                contentDescription = acc.displayTitle,
                                                fallbackColor = col,
                                                fallbackLabel = "TS",
                                                modifier = Modifier.size(32.dp)
                                            )
                                            Text(
                                                text = if (acc.enhanceLevel > 0) "+${acc.enhanceLevel}" else acc.quality.displayName.take(4),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                color = col,
                                                maxLines = 1
                                            )
                                        } else {
                                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = TextMuted, modifier = Modifier.size(22.dp))
                                            Text(
                                                text = slot.displayName.split(" ").first(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                                color = TextMuted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Total Aggregated Combat Stats Card
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF191518),
                        border = BorderStroke(1.2.dp, NeonCyan.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("CHỈ SỐ XUẤT TRẬN (TÀI KHOẢN + TRANG BỊ)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = NeonCyan)
                            CharStatRow("Máu tối đa", "${previewStats.maxHp.roundToInt()}", "Giáp", "${previewStats.armor.roundToInt()}")
                            CharStatRow("Sát thương", "${(previewStats.damageMultiplier * 100f).roundToInt()}%", "Tốc độ chạy", "${previewStats.moveSpeed.roundToInt()}")
                            CharStatRow("Tỷ lệ chí mạng", "${(previewStats.critRate * 100f).roundToInt()}%", "ST chí mạng", "${(previewStats.critDamage * 100f).roundToInt()}%")
                            CharStatRow("Giảm hồi chiêu", "${(previewStats.cooldownReduction * 100f).roundToInt()}%", "Phạm vi", "${(previewStats.areaMultiplier * 100f).roundToInt()}%")
                            CharStatRow("Hồi máu/giây", String.format("%.1f", previewStats.hpRegenPerSec), "EXP nhận thêm", "${(previewStats.expGainMultiplier * 100f).roundToInt()}%")

                            if (meta.activeEffects.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text("HIỆU ỨNG TRANG BỊ ĐANG KÍCH HOẠT:", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NeonGold)
                                meta.activeEffects.forEach { eff ->
                                    Text("• ${eff.displayName}: ${eff.description}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                }
                            }
                        }
                    }
                }

                // Lifetime Combat Stats + Account Milestones
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF191518),
                        border = BorderStroke(1.dp, ArenaBorderGlow)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("THÀNH TÍCH & MỐC MỞ KHÓA", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = NeonGold)
                            CharStatRow("Tổng yêu ma trảm", "${profile.totalKills}", "Boss đã hạ", "${profile.bossesDefeatedTotal}")
                            CharStatRow("Phó bản hoàn thành", "$totalClears", "Lv trận cao nhất", "Lv.${profile.highestLevel}")
                            Spacer(Modifier.height(6.dp))
                            AccountProgressionManager.milestones.take(8).forEach { ms ->
                                val reached = profile.accountLevel >= ms.requiredLevel
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Lv.${ms.requiredLevel} • ${ms.title}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (reached) NeonLime else TextSecondary
                                    )
                                    Text(
                                        text = if (reached) "✓ Đã mở" else "+${ms.rewardLinhThach} LT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (reached) NeonLime else NeonGold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharStatRow(l1: String, v1: String, l2: String, v2: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Row {
            Text("$l1: ", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(v1, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = NeonCyan)
        }
        Row {
            Text("$l2: ", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(v2, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = NeonGold)
        }
    }
}
