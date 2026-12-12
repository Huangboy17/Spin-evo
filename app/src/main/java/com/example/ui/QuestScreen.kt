package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.core.SaveProfile
import com.example.game.economy.QuestManager
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Progression & Combat Quests Screen (one-time claimable Account EXP, Linh Thạch, Tiên Ngọc & Materials).
 */
@Composable
fun QuestScreen(
    profile: SaveProfile,
    onClaimQuest: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1F1917), Color(0xFF110E11))))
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
                Text("NHIỆM VỤ TÔNG MÔN", style = MaterialTheme.typography.titleLarge, color = NeonGold)
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(QuestManager.allQuests) { quest ->
                    val progress = quest.progressProvider(profile).coerceAtMost(quest.targetValue)
                    val claimed = quest.id in profile.claimedQuestIds
                    val ready = !claimed && progress >= quest.targetValue
                    val ratio = (progress.toFloat() / quest.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF1A1619),
                        border = BorderStroke(
                            width = if (ready) 1.8.dp else 1.dp,
                            color = when {
                                ready -> NeonGold
                                claimed -> NeonLime.copy(alpha = 0.4f)
                                else -> ArenaBorderGlow
                            }
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(quest.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
                                Text(
                                    text = "$progress / ${quest.targetValue}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (ready || claimed) NeonLime else NeonCyan
                                )
                            }

                            Text(quest.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF0E0C10))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (claimed) NeonLime else NeonGold)
                                )
                            }

                            val rewardParts = buildList {
                                add("+${quest.rewardAccountExp} EXP")
                                add("+${quest.rewardLinhThach} Linh Thạch")
                                if (quest.rewardTienNgoc > 0) add("+${quest.rewardTienNgoc} Tiên Ngọc")
                                quest.rewardMaterials.forEach { (m, qty) -> add("+${qty} ${m.displayName}") }
                            }
                            Text(
                                text = "Thưởng: ${rewardParts.joinToString(" • ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonGold
                            )

                            when {
                                claimed -> Text("✓ ĐÃ NHẬN THƯỞNG", style = MaterialTheme.typography.labelMedium, color = NeonLime)
                                ready -> Button(
                                    onClick = { onClaimQuest(quest.id) },
                                    modifier = Modifier.fillMaxWidth().height(42.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = Color(0xFF1A0F05))
                                ) {
                                    Text("NHẬN THƯỞNG", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold))
                                }
                                else -> Text("Chưa hoàn thành", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
