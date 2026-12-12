package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Replay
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
import com.example.game.assets.CachedAssetImage
import com.example.game.core.GameConfig
import com.example.game.core.MatchSummary
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.ArenaSurfaceCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Dungeon Result Screen supporting both Victory & Defeat with detailed rewards,
 * Account EXP/Level-Up, Linh Thạch, Materials, Dropped Equipment, and Unlocks (Section XIV.5).
 */
@Composable
fun GameOverScreen(
    summary: MatchSummary,
    onPlayAgain: () -> Unit,
    onReturnMenu: () -> Unit
) {
    BackHandler { onReturnMenu() }

    val victory = summary.victory
    val reward = summary.rewardReport
    val headerColor = if (victory) NeonGold else NeonDangerRed

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (victory) {
                        listOf(Color(0xFF282012), Color(0xFF151316), Color(0xFF1A1614))
                    } else {
                        listOf(Color(0xFF281214), Color(0xFF161314), Color(0xFF1A1614))
                    }
                )
            )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .widthIn(max = 1040.dp)
                .align(Alignment.Center)
        ) {
            val isLandscape = maxWidth >= maxHeight
            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GameOverSummaryPane(summary, headerColor, victory, onPlayAgain, onReturnMenu, Modifier.weight(1f))
                    if (reward != null) {
                        GameOverRewardPane(reward, victory, Modifier.weight(1.1f))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GameOverSummaryPane(summary, headerColor, victory, onPlayAgain, onReturnMenu, Modifier.fillMaxWidth(), scrollable = false)
                    if (reward != null) {
                        GameOverRewardPane(reward, victory, Modifier.fillMaxWidth(), scrollable = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun GameOverSummaryPane(
    summary: MatchSummary,
    headerColor: Color,
    victory: Boolean,
    onPlayAgain: () -> Unit,
    onReturnMenu: () -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    Column(
        modifier = modifier.then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (summary.isNewRecord) {
            Surface(
                shape = RoundedCornerShape(50),
                color = NeonGold.copy(alpha = 0.18f),
                border = BorderStroke(1.5.dp, NeonGold)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonGold, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.label_new_record),
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonGold,
                        modifier = Modifier.testTag("new_record_badge")
                    )
                }
            }
        }

        Text(
            text = if (victory) "CHIẾN THẮNG PHÓ BẢN!" else stringResource(R.string.label_game_over),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = headerColor,
            textAlign = TextAlign.Center
        )
        Text(
            text = "${summary.dungeonName} • Độ khó: ${summary.difficulty.displayName}",
            style = MaterialTheme.typography.labelLarge,
            color = summary.difficulty.badgeColor
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xE81C1616),
            border = BorderStroke(1.5.dp, headerColor.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = formatDurationMmSs(summary.survivalTimeSec),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = NeonGold,
                    modifier = Modifier.testTag("gameover_time_text")
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    MiniStat("Yêu ma", "${summary.kills}", Color(0xFFFF6B6B))
                    MiniStat("Boss hạ", "${summary.bossesDefeated}", NeonGold)
                    MiniStat("Lv Trận", "Lv.${summary.highestLevel}", NeonCyan)
                    MiniStat("Cấp Thần", "${summary.evolvedCount}/5", NeonLime)
                }
                Text(
                    text = "Tuyệt kỹ mạnh nhất: ${summary.strongestWeaponLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = GameConfig.weaponTierColor(summary.strongestWeaponLevel)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onPlayAgain,
                modifier = Modifier
                    .weight(1.25f)
                    .height(48.dp)
                    .testTag("play_again_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = Color(0xFF1A0F05))
            ) {
                Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.btn_play_again), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
            }

            OutlinedButton(
                onClick = onReturnMenu,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("back_menu_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, ArenaBorderGlow),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = ArenaSurfaceCard.copy(alpha = 0.72f), contentColor = TextPrimary)
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.btn_back_menu), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun GameOverRewardPane(
    reward: com.example.game.dungeon.RunRewardReport,
    victory: Boolean,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true
) {
    Surface(
        modifier = modifier.then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xE818151A),
        border = BorderStroke(1.4.dp, NeonCyan.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (victory) "PHẦN THƯỞNG HOÀN THÀNH PHÓ BẢN" else "PHẦN THƯỞNG TIẾN TRÌNH",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = NeonGold
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RewardChip("Tu Vi Nhận", "+${reward.tuViGained}", NeonLime, Modifier.weight(1f))
                RewardChip("Linh Thạch", "+${reward.linhThachGained}", NeonCyan, Modifier.weight(1f))
                if (reward.firstClearTienNgoc > 0) {
                    RewardChip("Tiên Ngọc", "+${reward.firstClearTienNgoc}", NeonGold, Modifier.weight(0.9f))
                }
            }

            // Detailed Weighted Tu Vi Breakdown (Section V)
            reward.tuViBreakdown?.let { tb ->
                val penaltyPct = (tb.overLevelMultiplier * 100f).toInt()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF1D1829),
                    border = BorderStroke(1.dp, if (penaltyPct < 100) Color(0xFFFFB703) else NeonLime.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "CHI TIẾT TU VI (Hệ số cấp phó bản: $penaltyPct%)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (penaltyPct < 100) Color(0xFFFFB703) else NeonLime
                        )
                        Text(
                            text = "Quái: +${tb.fromMobs} • Tinh Anh: +${tb.fromElites} • Boss: +${tb.fromBoss} • Hoàn thành: +${tb.fromCompletion} • Thành tích: +${tb.fromPerformance}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextSecondary
                        )
                        if (tb.isFirstClear) {
                            Text(
                                text = "★ THƯỞNG LẦN ĐẦU VƯỢT PHÓ BẢN: +${tb.fromFirstClear} Tu Vi, +${reward.firstClearTienNgoc} Tiên Ngọc, +${reward.firstClearLinhDan} Linh Đan, +${reward.firstClearTienTinh} Tiên Tinh!",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = NeonGold
                            )
                        }
                        if (reward.awaitingTribulation) {
                            Text(
                                text = "⚡ Đã đạt Đại Viên Mãn! Vào tab [Tu Đạo] để tiến hành nghi thức ĐỘ KIẾP!",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
                                color = NeonGold
                            )
                        }
                    }
                }
            }

            if (reward.accountLevelsGained > 0) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NeonGold.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, NeonGold)
                ) {
                    Text(
                        text = "★ LÊN CẤP TÀI KHOẢN! Đạt Lv.${reward.accountLevelAfter} (+${reward.accountLevelsGained})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = NeonGold,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (reward.materialsGained.isNotEmpty()) {
                Text("Nguyên liệu nhận được:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                reward.materialsGained.forEach { (mat, qty) ->
                    Text("• +$qty ${mat.displayName}", style = MaterialTheme.typography.bodySmall, color = mat.accentColor)
                }
            }

            if (reward.droppedEquipment.isNotEmpty()) {
                Text("Trang bị rơi:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                reward.droppedEquipment.forEach { gear ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(gear.quality.color.copy(alpha = 0.14f))
                            .border(1.3.dp, gear.quality.color, RoundedCornerShape(12.dp))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CachedAssetImage(
                            assetKey = gear.assetKey,
                            contentDescription = gear.displayTitle,
                            fallbackColor = gear.quality.color,
                            fallbackLabel = "TB",
                            modifier = Modifier.size(38.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${gear.name} (${gear.quality.displayName})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = gear.quality.color,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${gear.slot.displayName} • Đã lưu vào Kho Đồ",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            if (reward.unlockedNextDifficulty != null) {
                Text("🔓 Mở khóa độ khó mới: ${reward.unlockedNextDifficulty.displayName}!", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = NeonLime)
            }
            if (reward.unlockedNextDungeonName != null) {
                Text("🔓 Mở khóa phó bản mới: ${reward.unlockedNextDungeonName}!", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = NeonGold)
            }
            if (reward.newAchievements.isNotEmpty()) {
                Text("🏆 Thành tích mới: ${reward.newAchievements.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = NeonGold)
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = color)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextSecondary)
    }
}

@Composable
private fun RewardChip(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = color)
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextSecondary)
        }
    }
}
