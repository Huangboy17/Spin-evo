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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.game.core.PairingEvolutionStatus
import com.example.game.core.ScreenOrientationMode
import com.example.game.core.UpgradeChoice
import com.example.game.data.PassiveId
import com.example.game.data.PassiveRegistry
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.ArenaSurfaceCard
import com.example.ui.theme.ArenaVoidBg
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * Concise numeric stat summary for Passive Level-Up cards (image-first, minimal text!).
 */
private fun shortPassiveStatSummary(passiveId: PassiveId, nextLevel: Int): String = when (passiveId) {
    PassiveId.NGU_KIEM_TAM_PHAP -> "-${(PassiveRegistry.cdrBonus(nextLevel) * 100f).roundToInt()}% Hồi chiêu"
    PassiveId.TAT_PHONG_BO -> "+${(PassiveRegistry.moveSpeedBonus(nextLevel) * 100f).roundToInt()}% Tốc chạy"
    PassiveId.CUU_DUONG_THAN_CONG -> "+${(PassiveRegistry.areaBonus(nextLevel) * 100f).roundToInt()}% Phạm vi"
    PassiveId.TU_LINH_QUYET -> "+${(PassiveRegistry.damageBonus(nextLevel) * 100f).roundToInt()}% Sát thương"
    PassiveId.LANG_BA_VI_BO -> "+${(PassiveRegistry.projectileSpeedBonus(nextLevel) * 100f).roundToInt()}% Tốc đạn"
    PassiveId.UNG_NHAN_THUAT -> "+${(PassiveRegistry.critRateBonus(nextLevel) * 100f).roundToInt()}% Chí mạng"
    PassiveId.KIM_CHUNG_TRAO -> "+${PassiveRegistry.armorBonus(nextLevel).roundToInt()} Giáp • +${(PassiveRegistry.maxHpPercentBonus(nextLevel) * 100f).roundToInt()}% HP"
    PassiveId.HAP_TINH_DAI_PHAP -> "+${(PassiveRegistry.expMagnetBonus(nextLevel) * 100f).roundToInt()}% Hút EXP"
    PassiveId.HOI_XUAN_CONG -> "+${PassiveRegistry.hpRegenPerSec(nextLevel).roundToInt()} HP/giây"
    PassiveId.NGO_DAO_KINH -> "+${(PassiveRegistry.expGainBonus(nextLevel) * 100f).roundToInt()}% EXP"
}

/**
 * Image-First Dual-Orientation Level-Up Selection Modal:
 * - Landscape: 3-5 cards side-by-side in a crisp horizontal row.
 * - Portrait: clean 2-column grid so all choices are large, visual, and effortless to tap.
 * - Focuses on large artwork + concise stat delta (+% Dame, +% Tốc chạy...) + paired Weapon/Passive artwork icon!
 */
@Composable
fun LevelUpChoiceOverlay(
    level: Int,
    pendingCount: Int,
    choices: List<UpgradeChoice>,
    onSelect: (UpgradeChoice) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDE0A080C))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("level_up_modal"),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth >= maxHeight
        val fitAllInRow = isLandscape && maxWidth >= (choices.size * 136).dp
        val cardScroll = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isLandscape) 1080.dp else 480.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val realm = com.example.game.data.CultivationRealmRegistry.forLevel(level)
            val realmBadgeColor = if (realm.auraStyle == com.example.game.data.RealmAuraStyle.BLACK_HOLE_GOLD) NeonGold else realm.primaryAuraColor
            Surface(
                shape = RoundedCornerShape(50),
                color = realmBadgeColor.copy(alpha = 0.16f),
                border = BorderStroke(1.4.dp, realmBadgeColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = realmBadgeColor, modifier = Modifier.size(15.dp))
                    Text(
                        text = if (pendingCount > 1) {
                            "LV.$level • ${realm.fullDisplayName} (+${pendingCount - 1})"
                        } else {
                            "LV.$level • ${realm.fullDisplayName}"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = realmBadgeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (isLandscape) {
                // Landscape: Horizontal Row of 3-5 Visual Cards
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (!fitAllInRow) Modifier.horizontalScroll(cardScroll) else Modifier),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    choices.forEachIndexed { index, choice ->
                        val cardModifier = if (fitAllInRow) {
                            Modifier.weight(1f).widthIn(min = 136.dp, max = 198.dp)
                        } else {
                            Modifier.width(168.dp)
                        }
                        RenderVisualUpgradeCard(choice, index, cardModifier, onSelect)
                    }
                }
            } else {
                // Portrait: Clean 2-Column Visual Grid (scrollable safely on compact phones)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val rows = choices.withIndex().chunked(2)
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                        ) {
                            rowItems.forEach { (idx, choice) ->
                                RenderVisualUpgradeCard(
                                    choice = choice,
                                    index = idx,
                                    modifier = Modifier.weight(1f),
                                    onSelect = onSelect
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(Modifier.weight(0.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderVisualUpgradeCard(
    choice: UpgradeChoice,
    index: Int,
    modifier: Modifier,
    onSelect: (UpgradeChoice) -> Unit
) {
    when (choice) {
        is UpgradeChoice.WeaponUpgrade -> VisualWeaponCard(
            choice = choice,
            tag = "upgrade_card_$index",
            modifier = modifier,
            onClick = { onSelect(choice) }
        )
        is UpgradeChoice.PassiveUpgrade -> VisualPassiveCard(
            choice = choice,
            tag = "upgrade_card_$index",
            modifier = modifier,
            onClick = { onSelect(choice) }
        )
        UpgradeChoice.Heal30Percent -> VisualFallbackCard(
            title = "Hồi Xuân Đan",
            statLine = "+30% Sinh lực",
            accent = NeonLime,
            assetKey = AssetLoader.KEY_POTION_HP,
            tag = "upgrade_card_$index",
            modifier = modifier,
            onClick = { onSelect(choice) }
        )
        UpgradeChoice.BonusScore500 -> VisualFallbackCard(
            title = "Công Đức",
            statLine = "+500 Điểm",
            accent = NeonGold,
            assetKey = AssetLoader.KEY_EXP_3,
            tag = "upgrade_card_$index",
            modifier = modifier,
            onClick = { onSelect(choice) }
        )
    }
}

@Composable
private fun VisualWeaponCard(
    choice: UpgradeChoice.WeaponUpgrade,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isGod = choice.isEvolution
    val accent = if (isGod) NeonGold else choice.weapon.primaryColor
    val borderBrush = when {
        isGod -> Brush.verticalGradient(listOf(NeonGold, NeonDangerRed, NeonGold))
        choice.pairingStatus == PairingEvolutionStatus.READY_TO_EVOLVE ->
            Brush.verticalGradient(listOf(NeonGold, Color(0xFFFF8C42), NeonGold))
        else -> Brush.verticalGradient(listOf(Color(0xFFFF6B35), accent.copy(alpha = 0.72f)))
    }
    val pairedPassive = choice.pairedPassive
    val hasPassive = choice.pairedPassiveLevel >= 1
    val conciseStat = choice.statHighlights.take(2).joinToString(" • ").ifBlank { "${choice.effectiveDamage} Dame" }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(BorderStroke(if (isGod) 2.5.dp else 1.7.dp, borderBrush), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = if (isGod) Color(0xFF2D1314) else Color(0xFF221417)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Compact Tag + Level Transition
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isGod) NeonGold else Color(0xFFDC2626)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = if (isGod) Icons.Rounded.Star else Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = if (isGod) Color(0xFF1A0F05) else Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = if (isGod) "CẤP THẦN" else "VŨ KHÍ",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold),
                            color = if (isGod) Color(0xFF1A0F05) else Color.White
                        )
                    }
                }
                Text(
                    text = when {
                        isGod -> "★ LV.5"
                        choice.currentLevel == 0 -> "MỚI"
                        else -> "Lv${choice.currentLevel}→${choice.nextLevel}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (isGod) NeonGold else Color(0xFFFF8C42)
                )
            }

            // Heroic Large Artwork (Image-First Focus!)
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.radialGradient(listOf(accent.copy(alpha = if (isGod) 0.42f else 0.26f), Color(0xFF120C0E))))
                    .border(if (isGod) 2.4.dp else 1.6.dp, accent, RoundedCornerShape(16.dp))
                    .padding(6.dp),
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

            // Skill Name (1 line)
            Text(
                text = if (isGod) choice.weapon.evolvedName else choice.weapon.name,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = if (isGod) NeonGold else TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Concise Stat Pill (e.g. +25% Dame • +1 Đòn)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = (if (isGod) NeonGold else Color(0xFFFFB703)).copy(alpha = 0.16f)
            ) {
                Text(
                    text = conciseStat,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (isGod) NeonGold else Color(0xFFFFD166),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            // Compact Paired Passive Artwork Strip (shows image of paired Võ Công!)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = if (hasPassive) Color(0xFF1C261F) else Color(0xFF171115),
                border = BorderStroke(
                    width = if (isGod || choice.pairingStatus == PairingEvolutionStatus.READY_TO_EVOLVE) 1.3.dp else 1.dp,
                    color = when (choice.pairingStatus) {
                        PairingEvolutionStatus.READY_TO_EVOLVE, PairingEvolutionStatus.ALREADY_EVOLVED -> NeonGold
                        PairingEvolutionStatus.BUILDING_PAIR -> NeonLime.copy(alpha = 0.7f)
                        else -> Color(0xFF3E2D32)
                    }
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(pairedPassive.accentColor.copy(alpha = if (hasPassive) 0.28f else 0.12f))
                            .border(1.2.dp, if (hasPassive) NeonGold else pairedPassive.accentColor.copy(alpha = 0.55f), CircleShape)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CachedAssetImage(
                            assetKey = AssetLoader.passiveKey(pairedPassive.id),
                            contentDescription = pairedPassive.name,
                            fallbackColor = pairedPassive.accentColor,
                            fallbackLabel = pairedPassive.shortCode,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGod) "★ Cấp Thần" else if (hasPassive) "Bổ trợ: Lv.${choice.pairedPassiveLevel}" else "Cần bổ trợ",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                            color = if (hasPassive) NeonLime else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        PairingStatusPill(status = choice.pairingStatus, isGod = isGod)
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualPassiveCard(
    choice: UpgradeChoice.PassiveUpgrade,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = choice.passive.accentColor
    val pairedWeapon = choice.pairedWeapon
    val hasWeapon = choice.pairedWeaponLevel >= 1
    val isReady = choice.pairingStatus == PairingEvolutionStatus.READY_TO_EVOLVE
    val isAlreadyEvo = choice.pairingStatus == PairingEvolutionStatus.ALREADY_EVOLVED
    val conciseStat = shortPassiveStatSummary(choice.passive.id, choice.nextLevel)

    val borderColor = when {
        isReady -> NeonGold
        hasWeapon -> NeonCyan
        else -> Color(0xFF22D3EE).copy(alpha = 0.65f)
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(if (isReady) 2.2.dp else 1.6.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF111C22)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Compact Tag + Level Transition
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF0E7490)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = Color(0xFFE0F2FE), modifier = Modifier.size(11.dp))
                        Text(
                            text = "VÕ CÔNG",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold),
                            color = Color(0xFFE0F2FE)
                        )
                    }
                }
                Text(
                    text = if (choice.currentLevel == 0) "MỚI" else "Lv${choice.currentLevel}→${choice.nextLevel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold),
                    color = NeonCyan
                )
            }

            // Heroic Large Circular Passive Artwork
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.34f), Color(0xFF0B141A))))
                    .border(2.dp, accent, CircleShape)
                    .padding(7.dp),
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

            // Skill Name (1 line)
            Text(
                text = choice.passive.name,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Concise Numeric Stat Pill (e.g. +8% Tốc chạy, +10% Sát thương)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accent.copy(alpha = 0.18f)
            ) {
                Text(
                    text = conciseStat,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFFE0F2FE),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            // Compact Paired Weapon Artwork Strip (shows image of paired Vũ Khí!)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = if (hasWeapon) Color(0xFF17262D) else Color(0xFF0E161B),
                border = BorderStroke(
                    width = if (isReady) 1.3.dp else 1.dp,
                    color = when {
                        isReady || isAlreadyEvo -> NeonGold
                        hasWeapon -> NeonCyan.copy(alpha = 0.7f)
                        else -> Color(0xFF283A44)
                    }
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(pairedWeapon.primaryColor.copy(alpha = if (hasWeapon) 0.28f else 0.12f))
                            .border(1.2.dp, if (hasWeapon) NeonGold else pairedWeapon.primaryColor.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CachedAssetImage(
                            assetKey = AssetLoader.weaponKey(pairedWeapon.id, isAlreadyEvo),
                            contentDescription = pairedWeapon.name,
                            fallbackColor = pairedWeapon.primaryColor,
                            fallbackLabel = pairedWeapon.shortCode,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasWeapon) "Bổ trợ: Lv.${choice.pairedWeaponLevel}" else "Bổ trợ vũ khí",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                            color = if (hasWeapon) NeonGold else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        PairingStatusPill(status = choice.pairingStatus, isGod = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun PairingStatusPill(status: PairingEvolutionStatus, isGod: Boolean) {
    val (label, bgCol, textCol) = when {
        isGod -> Triple("★ ĐỘT PHÁ ★", NeonGold, Color(0xFF1A0F05))
        status == PairingEvolutionStatus.READY_TO_EVOLVE -> Triple("ĐỦ TIẾN HÓA", NeonGold, Color(0xFF1A0F05))
        status == PairingEvolutionStatus.ALREADY_EVOLVED -> Triple("CẤP THẦN", Color(0xFF7C2D12), NeonGold)
        status == PairingEvolutionStatus.BUILDING_PAIR -> Triple("ĐÃ CÓ CẶP", Color(0xFF14532D), NeonLime)
        status == PairingEvolutionStatus.MISSING_PASSIVE -> Triple("THIẾU CÔNG PHÁP", Color(0xFF3F2329), Color(0xFFFCA5A5))
        status == PairingEvolutionStatus.MISSING_WEAPON -> Triple("THIẾU VŨ KHÍ", Color(0xFF1E293B), Color(0xFF93C5FD))
        else -> Triple("CHƯA GHÉP", Color(0xFF232028), TextSecondary)
    }
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = bgCol
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold),
            color = textCol,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun VisualFallbackCard(
    title: String,
    statLine: String,
    accent: Color,
    assetKey: String,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.6.dp, accent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1A1B1F)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.22f))
                    .border(1.5.dp, accent, CircleShape)
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                CachedAssetImage(
                    assetKey = assetKey,
                    contentDescription = title,
                    fallbackColor = accent,
                    fallbackLabel = "★",
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = accent)
            Surface(shape = RoundedCornerShape(8.dp), color = accent.copy(alpha = 0.16f)) {
                Text(
                    text = statLine,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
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
            shortPassiveStatSummary(reward.passive.id, reward.newLevel)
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
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF1F1614),
            border = BorderStroke(
                width = if (isGod) 3.dp else 2.dp,
                brush = Brush.verticalGradient(listOf(NeonGold, if (isGod) NeonDangerRed else Color(0xFFD97706)))
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                            .size(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.radialGradient(listOf(NeonGold.copy(alpha = 0.42f), Color.Transparent)))
                            .border(1.5.dp, NeonGold.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CachedAssetImage(AssetLoader.KEY_CHEST_OPEN, "Rương mở", NeonGold, "RƯƠNG", Modifier.fillMaxSize())
                    }
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .border(2.dp, accent, RoundedCornerShape(16.dp))
                            .padding(6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CachedAssetImage(rewardAssetKey, title, accent, "★", Modifier.fillMaxSize())
                    }
                }

                Text(headline, style = MaterialTheme.typography.labelLarge, color = accent, textAlign = TextAlign.Center)
                Text(title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = TextPrimary, textAlign = TextAlign.Center)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = TextSecondary, textAlign = TextAlign.Center)

                Button(
                    onClick = onClaim,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("chest_claim_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = Color(0xFF1A0F05))
                ) {
                    Text("NHẬN THƯỞNG", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold))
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
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CachedAssetImage(
                assetKey = AssetLoader.weaponKey(event.weapon.id, evolved = true),
                contentDescription = event.weapon.evolvedName,
                fallbackColor = NeonGold,
                fallbackLabel = event.weapon.shortCode,
                modifier = Modifier.size(36.dp)
            )
            Column(horizontalAlignment = Alignment.Start) {
                Text("★ TIẾN HÓA CẤP THẦN ★", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = NeonGold)
                Text(event.weapon.evolvedName.uppercase(), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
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
            .background(Color.Black.copy(alpha = 0.78f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = ArenaSurfaceCard,
            border = BorderStroke(1.5.dp, NeonGold.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.label_paused), style = MaterialTheme.typography.headlineSmall, color = NeonGold)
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onResume,
                        modifier = Modifier.weight(1.2f).height(46.dp).testTag("resume_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = ArenaVoidBg)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.btn_resume), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                    }
                    OutlinedButton(
                        onClick = onReturnMenu,
                        modifier = Modifier.weight(1f).height(46.dp).testTag("pause_menu_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ArenaBorderGlow)
                    ) {
                        Text(stringResource(R.string.btn_back_menu), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                    }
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

/**
 * Dual-Orientation Death / Revive Modal (Max 3 revives per run: Rewarded Ad hook + Escalating Linh Thạch).
 */
@Composable
fun ReviveOverlay(
    revivesRemaining: Int,
    reviveCostLinhThach: Int?,
    currentLinhThach: Int,
    adAvailable: Boolean,
    onReviveWithAd: () -> Unit,
    onReviveWithLinhThach: () -> Unit,
    onEndMatch: () -> Unit
) {
    val canAffordGold = reviveCostLinhThach != null && currentLinhThach >= reviveCostLinhThach
    val shortfall = if (reviveCostLinhThach != null) (reviveCostLinhThach - currentLinhThach).coerceAtLeast(0) else 0

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE40A070A))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("revive_modal"),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth >= maxHeight
        Surface(
            modifier = Modifier
                .widthIn(max = if (isLandscape) 660.dp else 390.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF1D1316),
            border = BorderStroke(
                width = 2.dp,
                brush = Brush.horizontalGradient(listOf(NeonDangerRed, NeonGold, NeonDangerRed))
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(NeonDangerRed.copy(alpha = 0.42f), Color.Transparent)))
                            .border(2.dp, NeonDangerRed, CircleShape)
                            .padding(5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CachedAssetImage(AssetLoader.KEY_HERO, "Nhân vật tử vong", NeonDangerRed, "☠", Modifier.fillMaxSize())
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("NHÂN VẬT TỬ VONG", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold), color = NeonDangerRed)
                        Text("Hồi sinh nhận 50% Max HP & 2 giây bất tử", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = NeonGold.copy(alpha = 0.16f),
                        border = BorderStroke(1.3.dp, NeonGold)
                    ) {
                        Text(
                            text = "CÒN $revivesRemaining LƯỢT",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = NeonGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReviveActionButtons(
                            adAvailable = adAvailable,
                            reviveCostLinhThach = reviveCostLinhThach,
                            canAffordGold = canAffordGold,
                            shortfall = shortfall,
                            onReviveWithAd = onReviveWithAd,
                            onReviveWithLinhThach = onReviveWithLinhThach,
                            adModifier = Modifier.weight(1f),
                            goldModifier = Modifier.weight(1.15f)
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReviveActionButtons(
                            adAvailable = adAvailable,
                            reviveCostLinhThach = reviveCostLinhThach,
                            canAffordGold = canAffordGold,
                            shortfall = shortfall,
                            onReviveWithAd = onReviveWithAd,
                            onReviveWithLinhThach = onReviveWithLinhThach,
                            adModifier = Modifier.fillMaxWidth(),
                            goldModifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Linh Thạch hiện có: $currentLinhThach",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (canAffordGold) NeonCyan else NeonDangerRed
                    )
                    OutlinedButton(
                        onClick = onEndMatch,
                        modifier = Modifier.height(42.dp).testTag("revive_end_match_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, ArenaBorderGlow)
                    ) {
                        Text("KẾT THÚC TRẬN", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviveActionButtons(
    adAvailable: Boolean,
    reviveCostLinhThach: Int?,
    canAffordGold: Boolean,
    shortfall: Int,
    onReviveWithAd: () -> Unit,
    onReviveWithLinhThach: () -> Unit,
    adModifier: Modifier,
    goldModifier: Modifier
) {
    Button(
        onClick = onReviveWithAd,
        modifier = adModifier.height(52.dp).testTag("revive_ad_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (adAvailable) NeonLime else Color(0xFF28242C),
            contentColor = if (adAvailable) Color(0xFF0A140B) else TextSecondary
        )
    ) {
        Text(
            text = if (adAvailable) "HỒI SINH — XEM QUẢNG CÁO" else "QUẢNG CÁO (CHỜ SDK)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    if (reviveCostLinhThach != null) {
        Button(
            onClick = onReviveWithLinhThach,
            enabled = canAffordGold,
            modifier = goldModifier.height(52.dp).testTag("revive_gold_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NeonGold,
                contentColor = Color(0xFF1A0F05),
                disabledContainerColor = Color(0xFF261E22),
                disabledContentColor = TextSecondary
            )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CachedAssetImage(AssetLoader.KEY_CURRENCY_LINH_THACH, "Linh Thạch", NeonCyan, "LT", Modifier.size(18.dp))
                Text(
                    text = if (canAffordGold) "HỒI SINH — $reviveCostLinhThach LINH THẠCH" else "THIẾU $shortfall (CẦN $reviveCostLinhThach)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * In-Match & Lobby Settings Modal:
 * - Switch freely between Landscape & Portrait orientation
 * - Master Sound toggle
 * - Independent Background Music (BGM) volume slider (Menu BGM vs Battle BGM)
 * - Independent Weapon & Combat SFX volume slider
 * - Weapon & Skill VFX Opacity slider (20%–100%) to declutter screen during intense combat!
 */
@Composable
fun GameSettingsOverlay(
    inMatch: Boolean,
    soundEnabled: Boolean,
    bgmVolume: Float,
    sfxVolume: Float,
    weaponVfxAlpha: Float,
    orientationMode: ScreenOrientationMode,
    onToggleSound: () -> Unit,
    onBgmVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onWeaponVfxAlphaChange: (Float) -> Unit,
    onSelectOrientation: (ScreenOrientationMode) -> Unit,
    onClose: () -> Unit,
    onReturnMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDF09070B))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("settings_modal"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF1A1519),
            border = BorderStroke(1.6.dp, NeonGold.copy(alpha = 0.72f))
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = NeonGold, modifier = Modifier.size(22.dp))
                        Text(
                            text = if (inMatch) "CÀI ĐẶT TRONG TRẬN" else "CÀI ĐẶT TRÒ CHƠI",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = NeonGold
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = TextSecondary)
                    }
                }

                // 1. Screen Orientation Mode Selector (Landscape <-> Portrait)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF131015),
                    border = BorderStroke(1.dp, ArenaBorderGlow)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.ScreenRotation, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                            Text("Chế độ màn hình", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ScreenOrientationMode.entries.forEach { mode ->
                                val selected = orientationMode == mode
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectOrientation(mode) }
                                        .testTag("orientation_${mode.name}"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) NeonCyan.copy(alpha = 0.22f) else Color(0xFF1C1820),
                                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) NeonCyan else Color(0xFF3A343E))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mode.displayName,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (selected) NeonCyan else TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Audio Controls: Master Switch + BGM Slider + Weapon SFX Slider
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF131015),
                    border = BorderStroke(1.dp, ArenaBorderGlow)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Bật / Tắt Âm thanh", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                                Text(
                                    text = "Nhạc sảnh & nhạc chiến đấu tách biệt tự động",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = soundEnabled,
                                onCheckedChange = { onToggleSound() },
                                colors = SwitchDefaults.colors(checkedThumbColor = NeonGold, checkedTrackColor = NeonGold.copy(alpha = 0.35f))
                            )
                        }

                        SettingsSliderRow(
                            label = "Âm thanh nền (BGM)",
                            valueText = "${(bgmVolume * 100f).roundToInt()}%",
                            value = bgmVolume,
                            valueRange = 0f..1f,
                            enabled = soundEnabled,
                            accent = NeonGold,
                            onValueChange = onBgmVolumeChange
                        )

                        SettingsSliderRow(
                            label = "Âm vũ khí & chiến đấu (SFX)",
                            valueText = "${(sfxVolume * 100f).roundToInt()}%",
                            value = sfxVolume,
                            valueRange = 0f..1f,
                            enabled = soundEnabled,
                            accent = NeonCyan,
                            onValueChange = onSfxVolumeChange
                        )
                    }
                }

                // 3. Weapon & Skill VFX Opacity Slider (declutter combat screen!)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF131015),
                    border = BorderStroke(1.dp, ArenaBorderGlow)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SettingsSliderRow(
                            label = "Độ rõ vũ khí & chiêu thức",
                            valueText = "${(weaponVfxAlpha * 100f).roundToInt()}%",
                            value = weaponVfxAlpha,
                            valueRange = 0.20f..1.0f,
                            enabled = true,
                            accent = NeonLime,
                            onValueChange = onWeaponVfxAlphaChange
                        )
                        Text(
                            text = "Giảm xuống 30%–60% để đỡ rối mắt mà vẫn nhìn rõ đạn địch & cảnh báo né đòn.",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = TextSecondary
                        )
                    }
                }

                // Action Buttons
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onClose,
                        modifier = Modifier.weight(1.2f).height(46.dp).testTag("settings_close_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = ArenaVoidBg)
                    ) {
                        Text(
                            text = if (inMatch) "TIẾP TỤC CHIẾN ĐẤU" else "LƯU & ĐÓNG",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                    if (inMatch) {
                        OutlinedButton(
                            onClick = onReturnMenu,
                            modifier = Modifier.weight(1f).height(46.dp).testTag("settings_exit_menu_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.1.dp, NeonDangerRed.copy(alpha = 0.7f))
                        ) {
                            Text("VỀ SẢNH", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = NeonDangerRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (enabled) TextPrimary else TextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold), color = if (enabled) accent else TextSecondary)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF2E2A33)
            ),
            modifier = Modifier.fillMaxWidth().height(30.dp)
        )
    }
}
