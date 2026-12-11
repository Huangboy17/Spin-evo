package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.assets.AssetLoader
import com.example.game.assets.CachedAssetImage
import com.example.game.core.SaveProfile
import com.example.game.dungeon.DungeonRegistry
import com.example.game.economy.QuestManager
import com.example.game.meta.AccountProgressionManager
import com.example.game.meta.AccountStatsManager
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.ArenaSurfaceCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MainMenuScreen(
    profile: SaveProfile,
    onPlayClick: () -> Unit,
    onDungeonsClick: () -> Unit = {},
    onCharacterClick: () -> Unit = {},
    onEquipmentClick: () -> Unit = {},
    onShopClick: () -> Unit = {},
    onQuestsClick: () -> Unit = {},
    onCollectionClick: () -> Unit,
    onToggleSound: () -> Unit
) {
    val menuBgBitmap = AssetLoader.get(AssetLoader.KEY_MENU_BG)
    val equippedWeapon = remember(profile) { profile.resolveEquippedWeapon() }
    val selectedDungeon = remember(profile.selectedDungeonId) { DungeonRegistry.get(profile.selectedDungeonId) }
    val meta = remember(profile) { profile.computeMetaBonuses() }
    val combatPower = remember(meta, profile.accountLevel) { AccountStatsManager.computeCombatPower(meta, profile.accountLevel) }
    val expReq = AccountProgressionManager.expRequiredForLevel(profile.accountLevel)
    val expRatio = (profile.accountExp.toFloat() / expReq.coerceAtLeast(1)).coerceIn(0f, 1f)
    val claimableQuestCount = remember(profile) {
        QuestManager.allQuests.count { q -> q.id !in profile.claimedQuestIds && q.progressProvider(profile) >= q.targetValue }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF221D1A), Color(0xFF151211), Color(0xFF1C1715))
                )
            )
    ) {
        if (menuBgBitmap != null) {
            Image(
                bitmap = menuBgBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0xB40B090C),
                            0.28f to Color(0x360B090C),
                            0.58f to Color(0x520B090C),
                            1.0f to Color(0xE80B090C)
                        )
                    )
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val tileW = 72.dp.toPx()
                val tileH = 48.dp.toPx()
                val mortarColor = Color(0xFF3E3731).copy(alpha = 0.28f)
                var row = 0
                var y = 0f
                while (y < size.height) {
                    drawLine(mortarColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.2f)
                    val offsetX = if (row % 2 == 0) 0f else tileW * 0.5f
                    var x = -offsetX
                    while (x < size.width) {
                        drawLine(mortarColor, Offset(x, y), Offset(x, y + tileH), strokeWidth = 1.2f)
                        x += tileW
                    }
                    y += tileH
                    row++
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP BAR: Account Level + EXP bar + Linh Thạch + Tiên Ngọc + Sound
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Account Avatar + Level badge (tappable -> CharacterScreen)
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onCharacterClick),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xDE1A1518),
                        border = BorderStroke(1.2.dp, NeonGold.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            CachedAssetImage(
                                assetKey = AssetLoader.KEY_HERO,
                                contentDescription = "Nhân vật",
                                fallbackColor = NeonGold,
                                fallbackLabel = "LV",
                                modifier = Modifier.size(30.dp)
                            )
                            Column {
                                Text(
                                    text = "LV.${profile.accountLevel} • LC $combatPower",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = NeonGold
                                )
                                Box(
                                    modifier = Modifier
                                        .width(86.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xFF0E0C10))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(expRatio)
                                            .height(5.dp)
                                            .background(Brush.horizontalGradient(listOf(NeonGold, NeonCyan)))
                                    )
                                }
                            }
                        }
                    }

                    // Dual Currencies + Sound toggle
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onShopClick),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xDE16131A),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                CachedAssetImage(
                                    assetKey = AssetLoader.KEY_CURRENCY_LINH_THACH,
                                    contentDescription = "Linh Thạch",
                                    fallbackColor = NeonCyan,
                                    fallbackLabel = "LT",
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${profile.linhThach}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = NeonCyan
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onShopClick),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xDE16131A),
                            border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                CachedAssetImage(
                                    assetKey = AssetLoader.KEY_CURRENCY_TIEN_NGOC,
                                    contentDescription = "Tiên Ngọc",
                                    fallbackColor = NeonGold,
                                    fallbackLabel = "TN",
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${profile.tienNgoc}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = NeonGold
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleSound,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xDE1D1817))
                                .border(1.2.dp, ArenaBorderGlow, CircleShape)
                                .testTag("sound_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (profile.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = stringResource(R.string.cd_toggle_sound),
                                tint = if (profile.soundEnabled) NeonGold else TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Xianxia Title Header
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "SPIN EVO",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 44.sp,
                            letterSpacing = 4.sp,
                            brush = Brush.horizontalGradient(listOf(NeonGold, Color(0xFFFFF3C4), NeonDangerRed))
                        ),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.subtitle_xianxia_survivor),
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.2.sp),
                        color = NeonCyan.copy(alpha = 0.92f)
                    )
                }
            }

            // Open showcase space for the 9:16 menu_bg.png cover art
            Spacer(modifier = Modifier.weight(1f))

            // BOTTOM CONTROL STACK: Active Dungeon + Equipped Weapon + Play Actions + 5 Meta Tabs
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Selected Dungeon & Equipped Main Weapon Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xE6191416),
                    border = BorderStroke(1.2.dp, NeonGold.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: Selected Dungeon (tap -> Dungeon Select)
                        Row(
                            modifier = Modifier.weight(1f).clickable(onClick = onDungeonsClick),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.2.dp, selectedDungeon.ambientAccentColor, RoundedCornerShape(10.dp))
                            ) {
                                CachedAssetImage(
                                    assetKey = selectedDungeon.finalBoss.spriteKey,
                                    contentDescription = selectedDungeon.name,
                                    fallbackColor = selectedDungeon.ambientAccentColor,
                                    fallbackLabel = "PB",
                                    modifier = Modifier.fillMaxSize().padding(3.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = selectedDungeon.name,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Độ khó: ${profile.selectedDifficulty.displayName} • Đổi phó bản ▸",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = profile.selectedDifficulty.badgeColor,
                                    maxLines = 1
                                )
                            }
                        }

                        // Right: Equipped Main Weapon (tap -> Equipment)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(equippedWeapon.quality.color.copy(alpha = 0.16f))
                                .border(1.2.dp, equippedWeapon.quality.color, RoundedCornerShape(10.dp))
                                .clickable(onClick = onEquipmentClick)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            CachedAssetImage(
                                assetKey = equippedWeapon.assetKey,
                                contentDescription = equippedWeapon.displayTitle,
                                fallbackColor = equippedWeapon.quality.color,
                                fallbackLabel = "VK",
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = equippedWeapon.displayTitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = equippedWeapon.quality.color,
                                    maxLines = 1
                                )
                                Text(
                                    text = equippedWeapon.quality.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                // Primary Actions Row: XUẤT CHIẾN + CHỌN PHÓ BẢN
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onPlayClick,
                        modifier = Modifier
                            .weight(1.45f)
                            .height(56.dp)
                            .testTag("play_now_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonGold,
                            contentColor = Color(0xFF1A0F05)
                        )
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.btn_play_now),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }

                    OutlinedButton(
                        onClick = onDungeonsClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("dungeons_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, NeonCyan.copy(alpha = 0.75f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ArenaSurfaceCard.copy(alpha = 0.82f),
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("PHÓ BẢN", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                }

                // Bottom 5-Item Meta Progression Hub
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MenuHubTile(
                        icon = Icons.Rounded.Person,
                        label = "Nhân Vật",
                        accent = NeonCyan,
                        modifier = Modifier.weight(1f),
                        onClick = onCharacterClick
                    )
                    MenuHubTile(
                        icon = Icons.Rounded.Shield,
                        label = "Trang Bị",
                        accent = Color(0xFFC084FC),
                        modifier = Modifier.weight(1f),
                        onClick = onEquipmentClick
                    )
                    MenuHubTile(
                        icon = Icons.Rounded.Storefront,
                        label = "Shop",
                        accent = NeonGold,
                        modifier = Modifier.weight(1f),
                        onClick = onShopClick
                    )
                    MenuHubTile(
                        icon = Icons.Rounded.Assignment,
                        label = if (claimableQuestCount > 0) "Nhiệm Vụ ($claimableQuestCount)" else "Nhiệm Vụ",
                        accent = if (claimableQuestCount > 0) NeonLime else Color(0xFF4ADE80),
                        badgeCount = claimableQuestCount,
                        modifier = Modifier.weight(1f),
                        onClick = onQuestsClick
                    )
                    MenuHubTile(
                        icon = Icons.Rounded.EmojiEvents,
                        label = "Kinh Các",
                        accent = Color(0xFFFF9F1C),
                        modifier = Modifier.weight(1f).testTag("collection_button"),
                        onClick = onCollectionClick
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuHubTile(
    icon: ImageVector,
    label: String,
    accent: Color,
    badgeCount: Int = 0,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xDF181418),
        border = BorderStroke(1.2.dp, if (badgeCount > 0) NeonLime else accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(21.dp))
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
