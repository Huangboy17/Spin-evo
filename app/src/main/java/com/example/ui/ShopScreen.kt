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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.game.economy.CurrencyType
import com.example.game.economy.ShopManager
import com.example.game.economy.ShopOffer
import com.example.game.economy.ShopOfferReward
import com.example.game.economy.ShopTab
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
 * 4-Tab Xianxia Shop Screen (Vũ Khí, Trang Sức, Vật Phẩm, Tiên Ngọc)
 * with purchase confirmation dialog, accessory filters, and transaction history (Section X).
 */
@Composable
fun ShopScreen(
    profile: SaveProfile,
    onBuyOffer: (ShopOffer) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var accessoryQualityFilter by remember { mutableStateOf<ItemQuality?>(null) }
    var accessoryStatFilter by remember { mutableStateOf("Tất cả") }
    var pendingConfirmOffer by remember { mutableStateOf<ShopOffer?>(null) }
    var showHistory by remember { mutableStateOf(false) }

    val activeTab = ShopTab.entries[selectedTabIndex]
    val offers = remember(activeTab, accessoryQualityFilter, accessoryStatFilter) {
        ShopManager.offersForTab(activeTab).filter { offer ->
            if (activeTab != ShopTab.ACCESSORIES) true
            else {
                (accessoryQualityFilter == null || offer.quality == accessoryQualityFilter) &&
                    (accessoryStatFilter == "Tất cả" || offer.statCategoryTag == accessoryStatFilter)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF211A18), Color(0xFF110E11))))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            // Header + Dual Currencies + History button
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E1918))
                            .border(1.dp, NeonGold.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = NeonGold)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("THƯƠNG HỘI", style = MaterialTheme.typography.titleLarge, color = NeonGold)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CurrencyPill(com.example.game.assets.AssetLoader.KEY_CURRENCY_LINH_THACH, "${profile.linhThach}", NeonCyan)
                    CurrencyPill(com.example.game.assets.AssetLoader.KEY_CURRENCY_TIEN_NGOC, "${profile.tienNgoc}", NeonGold)
                    IconButton(
                        onClick = { showHistory = true },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1B171D))
                            .border(1.dp, ArenaBorderGlow, CircleShape)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = "Lịch sử", tint = TextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // 4 Shop Tabs
            ScrollableTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = Color.Transparent,
                contentColor = NeonGold,
                edgePadding = 16.dp,
                divider = {}
            ) {
                ShopTab.entries.forEachIndexed { idx, tab ->
                    Tab(
                        selected = selectedTabIndex == idx,
                        onClick = { selectedTabIndex = idx },
                        text = {
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selectedTabIndex == idx) NeonGold else TextSecondary
                            )
                        }
                    )
                }
            }

            // Accessory Filters (Tab 2)
            if (activeTab == ShopTab.ACCESSORIES) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Tất cả", "Sinh tồn", "Chí mạng", "Tiện ích", "Tốc độ").forEach { cat ->
                        ShopFilterChip(cat, accessoryStatFilter == cat, NeonCyan) { accessoryStatFilter = cat }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShopFilterChip("Mọi phẩm chất", accessoryQualityFilter == null, NeonGold) { accessoryQualityFilter = null }
                    listOf(ItemQuality.UNCOMMON, ItemQuality.RARE, ItemQuality.EPIC).forEach { q ->
                        ShopFilterChip(q.displayName, accessoryQualityFilter == q, q.color) { accessoryQualityFilter = q }
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(offers, key = { it.id }) { offer ->
                    val owned = ShopManager.isOfferAlreadyOwned(offer, profile)
                    val equipped = ShopManager.isOfferEquipped(offer, profile)
                    val levelMet = profile.accountLevel >= offer.minAccountLevel
                    val isBillingPack = offer.reward is ShopOfferReward.BillingTienNgocPack
                    val canAfford = isBillingPack || when (offer.currency) {
                        CurrencyType.LINH_THACH -> profile.linhThach >= offer.price
                        CurrencyType.TIEN_NGOC -> profile.tienNgoc >= offer.price
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF191519),
                        border = BorderStroke(1.2.dp, offer.quality.color.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(offer.quality.color.copy(alpha = 0.16f))
                                    .border(1.5.dp, offer.quality.color, RoundedCornerShape(12.dp))
                                    .padding(4.dp)
                            ) {
                                CachedAssetImage(
                                    assetKey = offer.assetKey,
                                    contentDescription = offer.title,
                                    fallbackColor = offer.quality.color,
                                    fallbackLabel = "SP",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = offer.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = offer.quality.color,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = offer.subtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!levelMet) {
                                    Text(
                                        text = "🔒 Mở ở Level tài khoản ${offer.minAccountLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonDangerRed
                                    )
                                }
                            }

                            val btnLabel = when {
                                equipped -> "ĐANG MẶC"
                                owned -> "ĐÃ CÓ"
                                isBillingPack -> (offer.reward as ShopOfferReward.BillingTienNgocPack).displayPriceVnd
                                else -> if (offer.currency == CurrencyType.LINH_THACH) "💎 ${offer.price}" else "✨ ${offer.price}"
                            }
                            val enabled = !owned && !equipped && levelMet && canAfford

                            Button(
                                onClick = { pendingConfirmOffer = offer },
                                enabled = enabled,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (offer.currency == CurrencyType.TIEN_NGOC) NeonGold else NeonCyan,
                                    contentColor = Color(0xFF140E08),
                                    disabledContainerColor = Color(0xFF28232A),
                                    disabledContentColor = if (equipped || owned) NeonLime else TextMuted
                                )
                            ) {
                                Text(btnLabel, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold))
                            }
                        }
                    }
                }
            }
        }

        // Purchase Confirmation Dialog (Section X mandatory rule!)
        pendingConfirmOffer?.let { offer ->
            val isBilling = offer.reward is ShopOfferReward.BillingTienNgocPack
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD80A080C))
                    .clickable { pendingConfirmOffer = null }
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth().clickable(enabled = false, onClick = {}),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF1D171B),
                    border = BorderStroke(1.8.dp, offer.quality.color)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isBilling) "THÔNG BÁO THANH TOÁN" else "XÁC NHẬN MUA HÀNG",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = NeonGold
                        )
                        Text(offer.title, style = MaterialTheme.typography.titleSmall, color = offer.quality.color)
                        Text(offer.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        if (!isBilling) {
                            Text(
                                text = "Giá: ${offer.price} ${offer.currency.displayName}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = offer.currency.accentColor
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { pendingConfirmOffer = null },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("HỦY", color = TextPrimary)
                            }
                            Button(
                                onClick = {
                                    onBuyOffer(offer)
                                    pendingConfirmOffer = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = Color(0xFF1A0F05))
                            ) {
                                Text(if (isBilling) "KIỂM TRA" else "MUA NGAY", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }

        // Transaction History Modal
        if (showHistory) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD80A080C))
                    .clickable { showHistory = false }
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth().clickable(enabled = false, onClick = {}),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF1B161A),
                    border = BorderStroke(1.5.dp, NeonGold.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("LỊCH SỬ GIAO DỊCH", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = NeonGold)
                        if (profile.transactionHistory.isEmpty()) {
                            Text("Chưa có giao dịch nào.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        } else {
                            LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(profile.transactionHistory) { tx ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF120F14)).padding(8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(tx.title, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(tx.summary, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextSecondary, maxLines = 1)
                                        }
                                        Text(
                                            text = "${tx.amount} ${if (tx.currency == CurrencyType.TIEN_NGOC) "TN" else "LT"}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = tx.currency.accentColor
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedButton(onClick = { showHistory = false }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                            Text("ĐÓNG", color = TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyPill(assetKey: String, text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF16131A),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CachedAssetImage(
                assetKey = assetKey,
                contentDescription = null,
                fallbackColor = color,
                fallbackLabel = "",
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
    }
}

@Composable
private fun ShopFilterChip(label: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) color.copy(alpha = 0.24f) else Color(0xFF161318),
        border = BorderStroke(1.dp, if (selected) color else Color(0xFF342E36))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) color else TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
