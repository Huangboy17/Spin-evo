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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.assets.CachedAssetImage
import com.example.game.core.SaveProfile
import com.example.game.dungeon.DungeonConfig
import com.example.game.dungeon.DungeonDifficulty
import com.example.game.dungeon.DungeonManager
import com.example.game.dungeon.DungeonRegistry
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Dungeon & Difficulty Selection Screen (Section IV).
 */
@Composable
fun DungeonSelectScreen(
    profile: SaveProfile,
    onSelectDungeon: (String, DungeonDifficulty) -> Unit,
    onStartDungeon: (String, DungeonDifficulty) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }

    var activeDungeonId by remember(profile.selectedDungeonId) { mutableStateOf(profile.selectedDungeonId) }
    var activeDifficulty by remember(profile.selectedDifficulty) { mutableStateOf(profile.selectedDifficulty) }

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
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Column {
                        Text("CHỌN PHÓ BẢN", style = MaterialTheme.typography.titleLarge, color = NeonGold)
                        Text(
                            "Level tài khoản: Lv.${profile.accountLevel} • 5 Phó bản • 5 Độ khó",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(DungeonRegistry.all) { dungeon ->
                    val unlocked = DungeonManager.isDungeonUnlocked(dungeon, profile.accountLevel, profile.dungeonRecords)
                    val lockReason = DungeonManager.dungeonLockReason(dungeon, profile.accountLevel, profile.dungeonRecords)
                    val isSelected = activeDungeonId == dungeon.id
                    val record = profile.dungeonRecords[dungeon.id]

                    DungeonCard(
                        dungeon = dungeon,
                        unlocked = unlocked,
                        lockReason = lockReason,
                        isSelected = isSelected,
                        selectedDifficulty = if (isSelected) activeDifficulty else DungeonDifficulty.NORMAL,
                        profile = profile,
                        recordClearCount = record?.clearCount ?: 0,
                        bestTimeSec = record?.bestClearTimeSec ?: 0f,
                        onSelectCard = {
                            if (unlocked) {
                                activeDungeonId = dungeon.id
                                val safeDiff = if (DungeonManager.isDifficultyUnlocked(dungeon, activeDifficulty, profile.accountLevel, profile.dungeonRecords)) {
                                    activeDifficulty
                                } else {
                                    DungeonDifficulty.NORMAL
                                }
                                activeDifficulty = safeDiff
                                onSelectDungeon(dungeon.id, safeDiff)
                            }
                        },
                        onSelectDiff = { diff ->
                            if (DungeonManager.isDifficultyUnlocked(dungeon, diff, profile.accountLevel, profile.dungeonRecords)) {
                                activeDungeonId = dungeon.id
                                activeDifficulty = diff
                                onSelectDungeon(dungeon.id, diff)
                            }
                        },
                        onStart = {
                            onStartDungeon(dungeon.id, if (isSelected) activeDifficulty else DungeonDifficulty.NORMAL)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DungeonCard(
    dungeon: DungeonConfig,
    unlocked: Boolean,
    lockReason: String?,
    isSelected: Boolean,
    selectedDifficulty: DungeonDifficulty,
    profile: SaveProfile,
    recordClearCount: Int,
    bestTimeSec: Float,
    onSelectCard: () -> Unit,
    onSelectDiff: (DungeonDifficulty) -> Unit,
    onStart: () -> Unit
) {
    val accent = if (unlocked) dungeon.ambientAccentColor else TextMuted
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = unlocked, onClick = onSelectCard),
        shape = RoundedCornerShape(20.dp),
        color = if (isSelected) Color(0xFF231B1A) else Color(0xFF191517),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) NeonGold else accent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Top Row: Map preview + Title + Lock/Clear status
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.5.dp, accent, RoundedCornerShape(14.dp))
                ) {
                    CachedAssetImage(
                        assetKey = dungeon.previewAssetKey,
                        contentDescription = dungeon.name,
                        fallbackColor = accent,
                        fallbackLabel = "PB${dungeon.index}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.fillMaxSize().background(dungeon.floorTintColor))
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(28.dp)
                    ) {
                        CachedAssetImage(
                            assetKey = dungeon.finalBoss.spriteKey,
                            contentDescription = dungeon.finalBoss.name,
                            fallbackColor = NeonDangerRed,
                            fallbackLabel = "B",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${dungeon.index}. ${dungeon.name}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (unlocked) TextPrimary else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (unlocked) accent.copy(alpha = 0.2f) else Color(0xFF261D20)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (unlocked) NeonLime else NeonDangerRed,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Đề xuất Lv.${dungeon.recommendedAccountLevel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (unlocked) NeonGold else TextMuted
                                )
                            }
                        }
                    }

                    Text(
                        text = dungeon.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Enemy Roster + Final Boss + Rewards
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF120F13),
                border = BorderStroke(1.dp, ArenaBorderGlow.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Quái: ${dungeon.normalEnemies.joinToString(", ") { it.name }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "Boss cuối: ${dungeon.finalBoss.name} — ${dungeon.finalBoss.skillSummary}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = NeonDangerRed
                    )
                    Text(
                        text = "Phần thưởng: ${dungeon.rewardTable.rewardSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                    if (recordClearCount > 0) {
                        Text(
                            text = "Thành tích: Đã vượt $recordClearCount lần • Kỷ lục: ${formatDurationMmSs(bestTimeSec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonLime
                        )
                    }
                }
            }

            if (!unlocked && lockReason != null) {
                Text(
                    text = "🔒 $lockReason",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonDangerRed
                )
            } else {
                // 5 Difficulty Selector Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    DungeonDifficulty.entries.forEach { diff ->
                        val diffOpen = DungeonManager.isDifficultyUnlocked(dungeon, diff, profile.accountLevel, profile.dungeonRecords)
                        val active = isSelected && selectedDifficulty == diff
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = diffOpen) { onSelectDiff(diff) },
                            shape = RoundedCornerShape(8.dp),
                            color = when {
                                active -> diff.badgeColor.copy(alpha = 0.28f)
                                diffOpen -> Color(0xFF151218)
                                else -> Color(0xFF0E0C10)
                            },
                            border = BorderStroke(
                                width = if (active) 1.6.dp else 1.dp,
                                color = if (active) diff.badgeColor else if (diffOpen) diff.badgeColor.copy(alpha = 0.45f) else Color(0xFF2A252A)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 5.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (diffOpen) diff.displayName else "🔒",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                    color = if (active) diff.badgeColor else if (diffOpen) TextPrimary else TextMuted,
                                    maxLines = 1
                                )
                                Text(
                                    text = "x${diff.rewardMultiplier}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = if (diffOpen) NeonGold else TextMuted
                                )
                            }
                        }
                    }
                }

                if (isSelected) {
                    Button(
                        onClick = onStart,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGold, contentColor = Color(0xFF1A0F05))
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "VÀO PHÓ BẢN (${selectedDifficulty.displayName.uppercase()})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold)
                        )
                    }
                }
            }
        }
    }
}
