package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.assets.AssetLoader
import com.example.game.assets.CachedAssetImage
import com.example.game.core.AchievementDef
import com.example.game.core.CosmeticTier
import com.example.game.core.GameConfig
import com.example.game.core.SaveProfile
import com.example.game.data.PassiveRegistry
import com.example.game.data.WeaponRegistry
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CollectionScreen(
    profile: SaveProfile,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.label_tab_weapons),
        stringResource(R.string.label_tab_passives),
        stringResource(R.string.label_tab_skins),
        stringResource(R.string.label_tab_records)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF211C19), Color(0xFF141110)))
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 1040.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1E1918))
                        .border(1.dp, NeonGold.copy(alpha = 0.55f), CircleShape)
                        .testTag("collection_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_close_collection),
                        tint = NeonGold
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.label_collection_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonGold
                )
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = NeonGold,
                edgePadding = 16.dp,
                divider = {}
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        modifier = Modifier.testTag("collection_tab_$index"),
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selectedTab == index) NeonGold else TextSecondary
                            )
                        }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            when (selectedTab) {
                0 -> WeaponsCompendiumList()
                1 -> PassivesCompendiumList()
                2 -> CosmeticsGalleryList(profile)
                else -> RecordsAndAchievementsList(profile)
            }
        }
    }
}

@Composable
private fun WeaponsCompendiumList() {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(WeaponRegistry.all) { weapon ->
            val pairedPassive = PassiveRegistry.get(weapon.pairedPassiveId)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1C1717),
                border = BorderStroke(1.2.dp, weapon.primaryColor.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(weapon.primaryColor.copy(alpha = 0.14f))
                                .border(1.2.dp, weapon.primaryColor, RoundedCornerShape(10.dp))
                                .padding(4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CachedAssetImage(
                                assetKey = AssetLoader.weaponKey(weapon.id, evolved = false),
                                contentDescription = weapon.name,
                                fallbackColor = weapon.primaryColor,
                                fallbackLabel = weapon.shortCode,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = weapon.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = weapon.primaryColor
                            )
                            Text(weapon.mechanicTag, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = weapon.primaryColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = weapon.shortCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = weapon.primaryColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // God-Tier Evolution Recipe Box
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF281615),
                        border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NeonGold.copy(alpha = 0.18f))
                                    .border(1.4.dp, NeonGold, RoundedCornerShape(10.dp))
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CachedAssetImage(
                                    assetKey = AssetLoader.weaponKey(weapon.id, evolved = true),
                                    contentDescription = weapon.evolvedName,
                                    fallbackColor = NeonGold,
                                    fallbackLabel = "${weapon.shortCode}★",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = NeonGold, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "CẤP THẦN LV.5: ${weapon.evolvedName}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = NeonGold
                                    )
                                }
                                Text(
                                    text = "Công thức: ${weapon.name} Lv.4 + ${pairedPassive.name} Lv.1",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = NeonCyan
                                )
                                Text(
                                    text = weapon.evolvedMechanicDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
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
private fun PassivesCompendiumList() {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(PassiveRegistry.all) { passive ->
            val pairedWeapon = WeaponRegistry.get(passive.pairedWeaponId)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1A181C),
                border = BorderStroke(1.2.dp, passive.accentColor.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(passive.accentColor.copy(alpha = 0.16f))
                            .border(1.5.dp, passive.accentColor, RoundedCornerShape(12.dp))
                            .padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CachedAssetImage(
                            assetKey = AssetLoader.passiveKey(passive.id),
                            contentDescription = passive.name,
                            fallbackColor = passive.accentColor,
                            fallbackLabel = passive.shortCode,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(passive.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(passive.statSummary, style = MaterialTheme.typography.bodySmall, color = passive.accentColor)
                        Text(
                            text = "Đột phá vũ khí: ${pairedWeapon.name} → ${pairedWeapon.evolvedName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonGold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CosmeticsGalleryList(profile: SaveProfile) {
    val currentHighestRealm = remember(profile.highestLevel) {
        com.example.game.data.CultivationRealmRegistry.forLevel(profile.highestLevel)
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Player's Current Highest Achieved Realm Banner
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF231917),
                border = BorderStroke(1.5.dp, NeonGold)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "CẢNH GIỚI CAO NHẤT ĐÃ ĐẠT",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "Lv.${profile.highestLevel} • ${currentHighestRealm.fullDisplayName}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = NeonGold
                    )
                    Text(
                        text = "Quy tắc: Mỗi Đại Cảnh Giới chia 10 Tiểu Cảnh Giới (Tầng 1 → Tầng 9 → Đại Viên Mãn).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // All 5 World Tiers (Ngũ Giới)
        items(com.example.game.data.WorldTier.entries) { worldTier ->
            val realmsInTier = com.example.game.data.CultivationRealmRegistry.majorRealms.filter { it.worldTier == worldTier }
            val tierMinLevel = when (worldTier) {
                com.example.game.data.WorldTier.PHAM_GIOI -> 1
                com.example.game.data.WorldTier.TIEN_GIOI -> 101
                com.example.game.data.WorldTier.THAN_GIOI -> 201
                com.example.game.data.WorldTier.HON_DON_HONG_MONG -> 301
                com.example.game.data.WorldTier.VO_HAN_CANH -> 401
            }
            val tierUnlocked = profile.highestLevel >= tierMinLevel

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1C1717),
                border = BorderStroke(1.3.dp, if (tierUnlocked) worldTier.badgeColor.copy(alpha = 0.8f) else ArenaBorderGlow)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(58.dp)
                                .height(74.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF120F10))
                                .border(1.2.dp, worldTier.badgeColor, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = worldTier.portraitDrawableRes()),
                                contentDescription = worldTier.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = worldTier.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = worldTier.badgeColor
                            )
                            Text(
                                text = worldTier.levelRangeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonGold
                            )
                            Text(
                                text = "Hào quang: ${worldTier.auraSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    if (worldTier == com.example.game.data.WorldTier.VO_HAN_CANH) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF281A14),
                            border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.7f))
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Vô Cực Đạo Tổ - Phá Giới Tầng [N] (N = 1, 2, 3... ∞)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = NeonGold
                                )
                                Text(
                                    text = "Mỗi tầng Phá Giới tự động cộng vĩnh viễn +5% Sát thương tổng và +5% Máu tối đa trong ván chơi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            realmsInTier.forEach { major ->
                                val reached = profile.highestLevel >= major.minLevel
                                val dotCol = if (major.auraStyle == com.example.game.data.RealmAuraStyle.BLACK_HOLE_GOLD) NeonGold else major.primaryColor
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (reached) dotCol.copy(alpha = 0.12f) else Color(0xFF141112))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (major.auraStyle == com.example.game.data.RealmAuraStyle.BLACK_HOLE_GOLD) Color.Black
                                                    else major.primaryColor
                                                )
                                                .border(1.5.dp, major.secondaryColor, CircleShape)
                                        )
                                        Column {
                                            Text(
                                                text = "${major.index}. ${major.name}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (reached) TextPrimary else TextSecondary
                                            )
                                            if (major.note.isNotEmpty()) {
                                                Text(
                                                    text = major.note,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = dotCol
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Lv ${major.minLevel}–${major.maxLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (reached) NeonGold else TextMuted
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
private fun RecordsAndAchievementsList(profile: SaveProfile) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1C1717),
                border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RecordLine(stringResource(R.string.label_best_survival), formatDurationMmSs(profile.bestSurvivalSec), NeonGold)
                    RecordLine(stringResource(R.string.label_best_wave), "Đợt ${profile.bestWave}", NeonDangerRed)
                    RecordLine(stringResource(R.string.label_games_played), "${profile.gamesPlayed}", TextPrimary)
                    RecordLine(stringResource(R.string.label_total_kills), "${profile.totalKills}", Color(0xFFFF6B81))
                    RecordLine(stringResource(R.string.label_max_level), "Lv.${profile.highestLevel}", NeonCyan)
                    RecordLine(stringResource(R.string.label_best_weapon), profile.highestWeaponLabel, GameConfig.weaponTierColor(profile.highestWeaponLevel))
                }
            }
        }

        items(AchievementDef.all) { ach ->
            val unlocked = ach.id in profile.unlockedAchievements
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1C1717),
                border = BorderStroke(1.dp, if (unlocked) NeonLime.copy(alpha = 0.55f) else ArenaBorderGlow)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (unlocked) NeonLime else TextMuted,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(ach.title, style = MaterialTheme.typography.titleMedium, color = if (unlocked) TextPrimary else TextSecondary)
                        Text(ach.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordLine(label: String, value: String, valueColor: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor)
    }
}
