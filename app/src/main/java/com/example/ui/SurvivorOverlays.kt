package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.game.core.ChestReward
import com.example.game.core.EvolutionBannerEvent
import com.example.game.core.HudSnapshot
import com.example.game.core.UpgradeChoice
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.ArenaSurfaceCard
import com.example.ui.theme.ArenaVoidBg
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Roguelike 5-Card Level-Up Selection Modal (Section IX).
 * Pauses gameplay completely and displays up to 5 real filtered choices (3 Weapons + 2 Passives priority).
 */
@Composable
fun LevelUpChoiceOverlay(
    level: Int,
    pendingCount: Int,
    choices: List<UpgradeChoice>,
    onSelect: (UpgradeChoice) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD80A080C))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("level_up_modal"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header with Live Cultivation Realm
            val realm = com.example.game.data.CultivationRealmRegistry.forLevel(level)
            val realmBadgeColor = if (realm.auraStyle == com.example.game.data.RealmAuraStyle.BLACK_HOLE_GOLD) NeonGold else realm.primaryAuraColor
            Surface(
                shape = RoundedCornerShape(50),
                color = realmBadgeColor.copy(alpha = 0.16f),
                border = BorderStroke(1.5.dp, realmBadgeColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = realmBadgeColor, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (pendingCount > 1) {
                            "LV.$level • ${realm.fullDisplayName} (+${pendingCount - 1} CHỜ)"
                        } else {
                            "LV.$level • ${realm.fullDisplayName}"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = realmBadgeColor
                    )
                }
            }

            // Up to 5 crisp cards
            choices.forEachIndexed { index, choice ->
                when (choice) {
                    is UpgradeChoice.WeaponUpgrade -> WeaponUpgradeCard(
                        choice = choice,
                        tag = "upgrade_card_$index",
                        onClick = { onSelect(choice) }
                    )
                    is UpgradeChoice.PassiveUpgrade -> PassiveUpgradeCard(
                        choice = choice,
                        tag = "upgrade_card_$index",
                        onClick = { onSelect(choice) }
                    )
                    UpgradeChoice.Heal30Percent -> FallbackRewardCard(
                        title = "Đan Dược Hồi Xuân",
                        subtitle = "Hồi ngay 30% Sinh Lực tối đa",
                        accent = NeonLime,
                        badge = "HỒI PHỤC",
                        assetKey = AssetLoader.KEY_POTION_HP,
                        tag = "upgrade_card_$index",
                        onClick = { onSelect(choice) }
                    )
                    UpgradeChoice.BonusScore500 -> FallbackRewardCard(
                        title = "Thiên Đạo Ban Thưởng",
                        subtitle = "Nhận ngay +500 Điểm Công Đức",
                        accent = NeonGold,
                        badge = "+500 ĐIỂM",
                        assetKey = AssetLoader.KEY_EXP_3,
                        tag = "upgrade_card_$index",
                        onClick = { onSelect(choice) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WeaponUpgradeCard(
    choice: UpgradeChoice.WeaponUpgrade,
    tag: String,
    onClick: () -> Unit
) {
    val isGod = choice.isEvolution
    val accent = if (isGod) NeonGold else choice.weapon.primaryColor
    val borderBrush = if (isGod) {
        Brush.horizontalGradient(listOf(NeonGold, NeonDangerRed, NeonGold))
    } else {
        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.85f), accent.copy(alpha = 0.45f)))
    }
    val nextStats = choice.weapon.statsForLevel(choice.nextLevel)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(BorderStroke(if (isGod) 2.5.dp else 1.5.dp, borderBrush), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = if (isGod) Color(0xFF261414) else Color(0xFF1A171B)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Weapon sprite icon (wp_[ten].png for Lv1-4, wp_[ten]_evo.png for Lv5 Cấp Thần)
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = if (isGod) 0.28f else 0.16f))
                    .border(if (isGod) 2.dp else 1.5.dp, accent, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                CachedAssetImage(
                    assetKey = AssetLoader.weaponKey(choice.weapon.id, isGod),
                    contentDescription = if (isGod) choice.weapon.evolvedName else choice.weapon.name,
                    fallbackColor = accent,
                    fallbackLabel = choice.weapon.shortCode,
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
                        text = if (isGod) choice.weapon.evolvedName else choice.weapon.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (isGod) NeonGold else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isGod) NeonDangerRed else accent.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = when {
                                isGod -> "★ CẤP THẦN LV.5"
                                choice.currentLevel == 0 -> "MỚI • LV.1"
                                else -> "LV.${choice.currentLevel} → LV.${choice.nextLevel}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                            color = if (isGod) Color.White else accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = "VŨ KHÍ • Sát thương: ${choice.effectiveDamage} • ${choice.weapon.mechanicTag}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (isGod) Color(0xFFFFB703) else NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = nextStats.upgradeDescription,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PassiveUpgradeCard(
    choice: UpgradeChoice.PassiveUpgrade,
    tag: String,
    onClick: () -> Unit
) {
    val accent = choice.passive.accentColor
    val hasBreakthrough = choice.breakthroughWeapon != null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                BorderStroke(if (hasBreakthrough) 2.dp else 1.4.dp, if (hasBreakthrough) NeonGold else accent.copy(alpha = 0.65f)),
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF171A21)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.5.dp, accent, RoundedCornerShape(12.dp))
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                CachedAssetImage(
                    assetKey = AssetLoader.passiveKey(choice.passive.id),
                    contentDescription = choice.passive.name,
                    fallbackColor = accent,
                    fallbackLabel = choice.passive.shortCode,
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
                        text = choice.passive.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = if (choice.currentLevel == 0) "VÕ CÔNG • LV.1" else "LV.${choice.currentLevel} → LV.${choice.nextLevel}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = choice.passive.descriptionForLevel(choice.nextLevel),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Strictly displayed ONLY when player ALREADY owns the paired weapon!
                if (choice.breakthroughWeapon != null) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = NeonGold
                        ) {
                            Text(
                                text = "ĐỘT PHÁ",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                                color = Color(0xFF1A0E06),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                        Text(
                            text = "Mở khóa tiến hóa: ${choice.breakthroughWeapon.name}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = NeonGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FallbackRewardCard(
    title: String,
    subtitle: String,
    accent: Color,
    badge: String,
    assetKey: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.5.dp, accent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1A1B1F)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f))
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                CachedAssetImage(
                    assetKey = assetKey,
                    contentDescription = title,
                    fallbackColor = accent,
                    fallbackLabel = badge.take(3),
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = accent)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Text(badge, style = MaterialTheme.typography.labelSmall, color = accent)
        }
    }
}

/**
 * Golden Treasure Chest Reward Modal (Section X).
 */
@Composable
fun ChestRewardOverlay(
    reward: ChestReward,
    onClaim: () -> Unit
) {
    val isGod = reward is ChestReward.GodTierEvolution
    val accent = if (isGod) NeonGold else Color(0xFFFFB703)

    val (headline, title, desc) = when (reward) {
        is ChestReward.GodTierEvolution -> Triple(
            "★ BẢO RƯƠNG ĐỘT PHÁ CẤP THẦN ★",
            reward.weapon.evolvedName,
            reward.weapon.evolvedMechanicDesc
        )
        is ChestReward.WeaponLevelUp -> Triple(
            "BẢO RƯƠNG CƯỜNG HÓA VŨ KHÍ",
            "${reward.weapon.name} → Lv.${reward.newLevel}",
            reward.weapon.statsForLevel(reward.newLevel).upgradeDescription
        )
        is ChestReward.PassiveLevelUp -> Triple(
            "BẢO RƯƠNG TĂNG CẤP VÕ CÔNG",
            "${reward.passive.name} → Lv.${reward.newLevel}",
            reward.passive.descriptionForLevel(reward.newLevel)
        )
        is ChestReward.BonusExp -> Triple(
            "LINH THẠCH TỤ KHÍ",
            "+${reward.expAmount} EXP",
            "Hấp thụ tinh hoa linh khí từ Bảo Rương Tiên Gia!"
        )
        is ChestReward.BonusHeal -> Triple(
            "TIÊN ĐAN HỒI PHỤC",
            "+${reward.healAmount} SINH LỰC",
            "Hồi phục ngay 30% máu tối đa để tiếp tục chinh chiến!"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDC0B080A))
            .testTag("chest_reward_modal"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF1F1614),
            border = BorderStroke(
                width = if (isGod) 3.dp else 2.dp,
                brush = Brush.verticalGradient(listOf(NeonGold, if (isGod) NeonDangerRed else Color(0xFFD97706)))
            )
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Opened Treasure Chest graphic (/assets/items/chest_open.png) + Reward Sprite
                val rewardAssetKey = when (reward) {
                    is ChestReward.GodTierEvolution -> AssetLoader.weaponKey(reward.weapon.id, evolved = true)
                    is ChestReward.WeaponLevelUp -> AssetLoader.weaponKey(reward.weapon.id, evolved = reward.newLevel >= 5)
                    is ChestReward.PassiveLevelUp -> AssetLoader.passiveKey(reward.passive.id)
                    is ChestReward.BonusExp -> AssetLoader.KEY_EXP_3
                    is ChestReward.BonusHeal -> AssetLoader.KEY_POTION_HP
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.radialGradient(listOf(NeonGold.copy(alpha = 0.42f), Color.Transparent)))
                            .border(1.5.dp, NeonGold.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CachedAssetImage(
                            assetKey = AssetLoader.KEY_CHEST_OPEN,
                            contentDescription = "Rương mở",
                            fallbackColor = NeonGold,
                            fallbackLabel = "RƯƠNG",
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .border(2.dp, accent, RoundedCornerShape(16.dp))
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CachedAssetImage(
                            assetKey = rewardAssetKey,
                            contentDescription = title,
                            fallbackColor = accent,
                            fallbackLabel = "★",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Text(
                    text = headline,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onClaim,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("chest_claim_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = Color(0xFF1A0F05))
                ) {
                    Text(
                        text = "NHẬN THƯỞNG",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }
            }
        }
    }
}

@Composable
fun EvolutionCelebrationBanner(event: EvolutionBannerEvent) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xEE2B1212),
        border = BorderStroke(2.dp, Brush.horizontalGradient(listOf(NeonGold, NeonDangerRed, NeonGold)))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CachedAssetImage(
                assetKey = AssetLoader.weaponKey(event.weapon.id, evolved = true),
                contentDescription = event.weapon.evolvedName,
                fallbackColor = NeonGold,
                fallbackLabel = event.weapon.shortCode,
                modifier = Modifier.size(40.dp)
            )
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = "★ TIẾN HÓA CẤP THẦN ★",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = NeonGold
                )
                Text(
                    text = event.weapon.evolvedName.uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun PauseStatsOverlay(
    hud: HudSnapshot,
    onResume: () -> Unit,
    onReturnMenu: () -> Unit
) {
    val st = hud.statsSummary
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = ArenaSurfaceCard,
            border = BorderStroke(1.5.dp, NeonGold.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.label_paused),
                    style = MaterialTheme.typography.headlineSmall,
                    color = NeonGold
                )
                Text(
                    text = hud.realmState.fullDisplayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (hud.realmState.auraStyle == com.example.game.data.RealmAuraStyle.BLACK_HOLE_GOLD) NeonGold else hud.realmState.primaryAuraColor
                )
                Text(
                    text = "Đợt ${hud.wave} • Lv.${hud.level} • ${formatDurationMmSs(hud.survivalTimeSec)} • ${hud.kills} yêu ma",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                // Live CharacterStats readout
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF141216),
                    border = BorderStroke(1.dp, ArenaBorderGlow)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatPairRow("Sinh lực tối đa", "${st.maxHp}", "Giáp", "${st.armor}")
                        StatPairRow("Tốc độ chạy", "${st.moveSpeed}", "Hồi máu", "${st.regenPerSec}/s")
                        StatPairRow("Sát thương", "${st.damagePercent}%", "Phạm vi", "${st.areaPercent}%")
                        StatPairRow("Giảm hồi chiêu", "${st.cdrPercent}%", "Chí mạng", "${st.critRatePercent}%")
                        StatPairRow("Hút EXP", "${st.magnetRadius}px", "Nhận EXP", "${st.expGainPercent}%")
                        if (st.phaGioiTier > 0) {
                            Text(
                                text = "Phá Giới Tầng ${st.phaGioiTier}: +${st.phaGioiTier * 5}% Sát thương & +${st.phaGioiTier * 5}% Máu tối đa",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = NeonGold
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("resume_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = ArenaVoidBg)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_resume), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
                OutlinedButton(
                    onClick = onReturnMenu,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_menu_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ArenaBorderGlow)
                ) {
                    Text(stringResource(R.string.btn_back_menu), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun StatPairRow(l1: String, v1: String, l2: String, v2: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("$l1: ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(v1, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NeonCyan)
        Spacer(Modifier.width(12.dp))
        Text("$l2: ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(v2, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = NeonGold)
    }
}
