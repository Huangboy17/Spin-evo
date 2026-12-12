package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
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

/**
 * True Landscape 3-Column Xianxia Lobby (Section 6):
 * - Top Strip: Account Level/EXP/LC (Left) • SPIN EVO Crest (Center) • Currencies & Sound (Right)
 * - Left Column: Selected Dungeon Preview + Difficulty + Boss + Quick Dungeon Switch
 * - Center Column: Prominent Hero Showcase + Golden XUẤT CHIẾN CTA Button
 * - Right Column: Equipped Main Weapon & Accessories Summary + Meta Progression Hub (Shop/Bag/Quests/Collection)
 */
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
    onToggleSound: () -> Unit,
    onToggleOrientation: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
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
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFF1E1917), Color(0xFF141114), Color(0xFF1C1716))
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
                        Brush.horizontalGradient(
                            0.0f to Color(0xCC0C090E),
                            0.35f to Color(0x700B090C),
                            0.65f to Color(0x700B090C),
                            1.0f to Color(0xD80C090E)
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

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .widthIn(max = 1140.dp)
                .align(Alignment.Center)
        ) {
            val isLandscape = maxWidth >= maxHeight
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // TOP HEADER BAR (works in both Landscape & Portrait!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Account Avatar + Level + EXP + Combat Power
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onCharacterClick),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xDE1A1518),
                        border = BorderStroke(1.2.dp, NeonGold.copy(alpha = 0.72f))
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
                                        .width(if (isLandscape) 100.dp else 76.dp)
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

                    if (isLandscape) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "SPIN EVO",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 4.sp,
                                    brush = Brush.horizontalGradient(listOf(NeonGold, Color(0xFFFFF3C4), NeonDangerRed))
                                ),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.subtitle_xianxia_survivor),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.6.sp),
                                color = NeonCyan.copy(alpha = 0.92f)
                            )
                        }
                    }

                    // Currencies + Orientation Switch + Sound + Settings
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        CurrencyPill(
                            assetKey = AssetLoader.KEY_CURRENCY_LINH_THACH,
                            label = "${profile.linhThach}",
                            accent = NeonCyan,
                            fallback = "LT",
                            onClick = onShopClick
                        )
                        CurrencyPill(
                            assetKey = AssetLoader.KEY_CURRENCY_TIEN_NGOC,
                            label = "${profile.tienNgoc}",
                            accent = NeonGold,
                            fallback = "TN",
                            onClick = onShopClick
                        )
                        IconButton(
                            onClick = onToggleOrientation,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xDE1D1817))
                                .border(1.1.dp, NeonCyan.copy(alpha = 0.7f), CircleShape)
                                .testTag("orientation_toggle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenRotation,
                                contentDescription = "Đổi Ngang/Dọc",
                                tint = NeonCyan,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = onToggleSound,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xDE1D1817))
                                .border(1.1.dp, ArenaBorderGlow, CircleShape)
                                .testTag("sound_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (profile.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = stringResource(R.string.cd_toggle_sound),
                                tint = if (profile.soundEnabled) NeonGold else TextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xDE1D1817))
                                .border(1.1.dp, NeonGold.copy(alpha = 0.65f), CircleShape)
                                .testTag("menu_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Cài đặt",
                                tint = NeonGold,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                if (!isLandscape) {
                    // Portrait Title Crest
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "SPIN EVO",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 4.sp,
                                brush = Brush.horizontalGradient(listOf(NeonGold, Color(0xFFFFF3C4), NeonDangerRed))
                            ),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.subtitle_xianxia_survivor),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                            color = NeonCyan.copy(alpha = 0.92f)
                        )
                    }
                }

                if (isLandscape) {
                    // === LANDSCAPE 3-COLUMN BODY ===
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // LEFT COLUMN: Selected Dungeon Panel
                        Surface(
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight(),
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xDF181316),
                            border = BorderStroke(1.3.dp, selectedDungeon.ambientAccentColor.copy(alpha = 0.65f))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "PHÓ BẢN ĐANG CHỌN",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                        color = selectedDungeon.ambientAccentColor
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(selectedDungeon.ambientAccentColor.copy(alpha = 0.14f))
                                                .border(1.3.dp, selectedDungeon.ambientAccentColor, RoundedCornerShape(12.dp))
                                                .padding(4.dp)
                                        ) {
                                            CachedAssetImage(
                                                assetKey = selectedDungeon.finalBoss.spriteKey,
                                                contentDescription = selectedDungeon.name,
                                                fallbackColor = selectedDungeon.ambientAccentColor,
                                                fallbackLabel = "PB",
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = selectedDungeon.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Boss: ${selectedDungeon.finalBoss.name}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeonGold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = profile.selectedDifficulty.badgeColor.copy(alpha = 0.18f),
                                                border = BorderStroke(1.dp, profile.selectedDifficulty.badgeColor)
                                            ) {
                                                Text(
                                                    text = "Độ khó: ${profile.selectedDifficulty.displayName}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                                    color = profile.selectedDifficulty.badgeColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = selectedDungeon.rewardTable.rewardSummary,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = onDungeonsClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .testTag("dungeons_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.4.dp, NeonCyan.copy(alpha = 0.8f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = ArenaSurfaceCard.copy(alpha = 0.82f),
                                        contentColor = TextPrimary
                                    )
                                ) {
                                    Icon(Icons.Rounded.Map, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("CHỌN PHÓ BẢN", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold))
                                }
                            }
                        }

                        // CENTER COLUMN: Hero Showcase + Primary XUẤT CHIẾN CTA
                        Column(
                            modifier = Modifier
                                .weight(1.0f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Spacer(Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(134.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(NeonGold.copy(alpha = 0.28f), NeonCyan.copy(alpha = 0.12f), Color.Transparent)
                                        )
                                    )
                                    .border(2.dp, NeonGold.copy(alpha = 0.7f), CircleShape)
                                    .clickable(onClick = onCharacterClick)
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CachedAssetImage(
                                    assetKey = AssetLoader.KEY_HERO,
                                    contentDescription = "Nhân vật chính",
                                    fallbackColor = NeonGold,
                                    fallbackLabel = "HERO",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Button(
                                onClick = onPlayClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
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
                        }

                        // RIGHT COLUMN: Equipped Gear + Meta Hub Buttons
                        Column(
                            modifier = Modifier
                                .weight(1.15f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onEquipmentClick),
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xDF181418),
                                border = BorderStroke(1.3.dp, equippedWeapon.quality.color.copy(alpha = 0.78f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(equippedWeapon.quality.color.copy(alpha = 0.16f))
                                            .border(1.2.dp, equippedWeapon.quality.color, RoundedCornerShape(10.dp))
                                            .padding(4.dp)
                                    ) {
                                        CachedAssetImage(
                                            assetKey = equippedWeapon.assetKey,
                                            contentDescription = equippedWeapon.displayTitle,
                                            fallbackColor = equippedWeapon.quality.color,
                                            fallbackLabel = "VK",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = equippedWeapon.displayTitle,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                            color = equippedWeapon.quality.color,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${equippedWeapon.quality.displayName} • Trang sức: ${profile.equippedAccessories.size}/5 • Kho: ${profile.inventory.size}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MenuHubTile(Icons.Rounded.Person, "Nhân Vật", NeonCyan, modifier = Modifier.weight(1f), onClick = onCharacterClick)
                                    MenuHubTile(Icons.Rounded.Shield, "Trang Bị", Color(0xFFC084FC), modifier = Modifier.weight(1f), onClick = onEquipmentClick)
                                    MenuHubTile(Icons.Rounded.Storefront, "Shop", NeonGold, modifier = Modifier.weight(1f), onClick = onShopClick)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MenuHubTile(
                                        Icons.AutoMirrored.Rounded.Assignment,
                                        if (claimableQuestCount > 0) "Nhiệm Vụ ($claimableQuestCount)" else "Nhiệm Vụ",
                                        if (claimableQuestCount > 0) NeonLime else Color(0xFF4ADE80),
                                        badgeCount = claimableQuestCount,
                                        modifier = Modifier.weight(1f),
                                        onClick = onQuestsClick
                                    )
                                    MenuHubTile(Icons.Rounded.EmojiEvents, "Kinh Các", Color(0xFFFF9F1C), modifier = Modifier.weight(1f).testTag("collection_button"), onClick = onCollectionClick)
                                }
                            }
                        }
                    }
                } else {
                    // === PORTRAIT LOBBY BODY ===
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(NeonGold.copy(alpha = 0.25f), Color.Transparent)))
                            .border(2.dp, NeonGold.copy(alpha = 0.7f), CircleShape)
                            .clickable(onClick = onCharacterClick)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CachedAssetImage(
                            assetKey = AssetLoader.KEY_HERO,
                            contentDescription = "Nhân vật chính",
                            fallbackColor = NeonGold,
                            fallbackLabel = "HERO",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.weight(1f))

                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xE6191416),
                            border = BorderStroke(1.2.dp, NeonGold.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).clickable(onClick = onDungeonsClick),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CachedAssetImage(
                                        assetKey = selectedDungeon.finalBoss.spriteKey,
                                        contentDescription = selectedDungeon.name,
                                        fallbackColor = selectedDungeon.ambientAccentColor,
                                        fallbackLabel = "PB",
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Column {
                                        Text(selectedDungeon.name, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Độ khó: ${profile.selectedDifficulty.displayName} ▸", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = profile.selectedDifficulty.badgeColor)
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(equippedWeapon.quality.color.copy(alpha = 0.16f))
                                        .border(1.1.dp, equippedWeapon.quality.color, RoundedCornerShape(10.dp))
                                        .clickable(onClick = onEquipmentClick)
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    CachedAssetImage(assetKey = equippedWeapon.assetKey, contentDescription = equippedWeapon.displayTitle, fallbackColor = equippedWeapon.quality.color, fallbackLabel = "VK", modifier = Modifier.size(26.dp))
                                    Text(equippedWeapon.displayTitle, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = equippedWeapon.quality.color, maxLines = 1)
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onPlayClick,
                                modifier = Modifier.weight(1.4f).height(54.dp).testTag("play_now_button"),
                                shape = RoundedCornerShape(15.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = Color(0xFF1A0F05))
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.btn_play_now), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
                            }
                            OutlinedButton(
                                onClick = onDungeonsClick,
                                modifier = Modifier.weight(1f).height(54.dp).testTag("dungeons_button"),
                                shape = RoundedCornerShape(15.dp),
                                border = BorderStroke(1.4.dp, NeonCyan.copy(alpha = 0.78f)),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = ArenaSurfaceCard.copy(alpha = 0.82f), contentColor = TextPrimary)
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(19.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PHÓ BẢN", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            MenuHubTile(Icons.Rounded.Person, "Nhân Vật", NeonCyan, modifier = Modifier.weight(1f), onClick = onCharacterClick)
                            MenuHubTile(Icons.Rounded.Shield, "Trang Bị", Color(0xFFC084FC), modifier = Modifier.weight(1f), onClick = onEquipmentClick)
                            MenuHubTile(Icons.Rounded.Storefront, "Shop", NeonGold, modifier = Modifier.weight(1f), onClick = onShopClick)
                            MenuHubTile(Icons.AutoMirrored.Rounded.Assignment, if (claimableQuestCount > 0) "NV ($claimableQuestCount)" else "Nhiệm Vụ", if (claimableQuestCount > 0) NeonLime else Color(0xFF4ADE80), badgeCount = claimableQuestCount, modifier = Modifier.weight(1f), onClick = onQuestsClick)
                            MenuHubTile(Icons.Rounded.EmojiEvents, "Kinh Các", Color(0xFFFF9F1C), modifier = Modifier.weight(1f).testTag("collection_button"), onClick = onCollectionClick)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyPill(
    assetKey: String,
    label: String,
    accent: Color,
    fallback: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xDE16131A),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CachedAssetImage(
                assetKey = assetKey,
                contentDescription = fallback,
                fallbackColor = accent,
                fallbackLabel = fallback,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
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
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xDF181418),
        border = BorderStroke(1.2.dp, if (badgeCount > 0) NeonLime else accent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(19.dp))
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
