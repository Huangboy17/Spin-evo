package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.game.core.GameConfig
import com.example.game.core.MatchSummary
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.ArenaSurfaceCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GameOverScreen(
    summary: MatchSummary,
    onPlayAgain: () -> Unit,
    onReturnMenu: () -> Unit
) {
    BackHandler { onReturnMenu() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF281214), Color(0xFF161314), Color(0xFF1A1614))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (summary.isNewRecord) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = NeonGold.copy(alpha = 0.18f),
                        border = BorderStroke(1.5.dp, NeonGold)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.label_new_record),
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonGold,
                                modifier = Modifier.testTag("new_record_badge")
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                Text(
                    text = stringResource(R.string.label_game_over),
                    style = MaterialTheme.typography.displaySmall,
                    color = NeonDangerRed,
                    textAlign = TextAlign.Center
                )
            }

            // Highlight Survival Time & Wave Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xE81C1616),
                border = BorderStroke(1.5.dp, NeonGold.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 20.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.label_survival_time), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Text(
                        text = formatDurationMmSs(summary.survivalTimeSec),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp),
                        color = NeonGold,
                        modifier = Modifier.testTag("gameover_time_text")
                    )
                    Text(
                        text = "Đợt Yêu Ma ${summary.waveReached} • Điểm Công Đức: ${summary.score}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeonCyan
                    )
                }
            }

            // 2x2 Survivor Stats Grid
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        label = stringResource(R.string.label_kills),
                        value = "${summary.kills}",
                        accent = Color(0xFFFF5C77),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = stringResource(R.string.label_max_level),
                        value = "Lv.${summary.highestLevel} • ${summary.realmTitle}",
                        accent = NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        label = stringResource(R.string.label_best_weapon),
                        value = summary.strongestWeaponLabel,
                        accent = GameConfig.weaponTierColor(summary.strongestWeaponLevel),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Cấp Thần Đạt Được",
                        value = "${summary.evolvedCount} / 5",
                        accent = NeonGold,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Action Buttons
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onPlayAgain,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("play_again_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGold,
                        contentColor = Color(0xFF1A0F05)
                    )
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_play_again),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }

                OutlinedButton(
                    onClick = onReturnMenu,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("back_menu_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, ArenaBorderGlow),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ArenaSurfaceCard.copy(alpha = 0.72f),
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_back_menu), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xE01B1616),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
