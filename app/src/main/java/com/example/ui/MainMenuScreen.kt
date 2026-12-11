package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.core.CosmeticTier
import com.example.game.core.PlayerExpression
import com.example.game.core.SaveProfile
import com.example.game.data.WeaponId
import com.example.game.render.ArenaCanvasRenderer.drawWeaponEmblem
import com.example.game.render.ManhuaActorRenderer.drawManhuaHero
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.ArenaSurfaceCard
import com.example.ui.theme.ArenaVoidBg
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MainMenuScreen(
    profile: SaveProfile,
    onPlayClick: () -> Unit,
    onCollectionClick: () -> Unit,
    onToggleSound: () -> Unit
) {
    var animTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    animTime += dt
                }
                lastNanos = now
            }
        }
    }

    val unlockedCosmetic = remember(profile.highestLevel) {
        CosmeticTier.forLevel(profile.highestLevel)
    }
    val highestRealm = remember(profile.highestLevel) {
        com.example.game.data.CultivationRealmRegistry.forLevel(profile.highestLevel)
    }
    val realmBadgeColor = if (highestRealm.auraStyle == com.example.game.data.RealmAuraStyle.BLACK_HOLE_GOLD) {
        NeonGold
    } else {
        highestRealm.primaryAuraColor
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
        // Ancient stone courtyard flagstone backdrop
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar with Realm Badge & Sound Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xD81D1817),
                    border = BorderStroke(1.2.dp, realmBadgeColor.copy(alpha = 0.78f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = realmBadgeColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = highestRealm.fullDisplayName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = realmBadgeColor
                        )
                    }
                }

                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xD81D1817))
                        .border(1.2.dp, ArenaBorderGlow, CircleShape)
                        .testTag("sound_toggle_button")
                ) {
                    Icon(
                        imageVector = if (profile.soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = stringResource(R.string.cd_toggle_sound),
                        tint = if (profile.soundEnabled) NeonGold else TextSecondary
                    )
                }
            }

            // Xianxia Manhua Title Header
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "SPIN EVO",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 48.sp,
                        letterSpacing = 4.sp,
                        brush = Brush.horizontalGradient(listOf(NeonGold, Color(0xFFFFF3C4), NeonDangerRed))
                    ),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.subtitle_xianxia_survivor),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.5.sp),
                    color = NeonCyan.copy(alpha = 0.92f)
                )
            }

            // Live 2.5D Manhua Cultivator Preview with Orbiting Immortal Weapons
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width * 0.5f, size.height * 0.52f)
                    val orbitR = 86.dp.toPx()

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(NeonGold.copy(alpha = 0.22f), Color.Transparent),
                            center = center,
                            radius = orbitR * 1.45f
                        ),
                        radius = orbitR * 1.45f,
                        center = center
                    )
                    drawCircle(
                        color = NeonGold.copy(alpha = 0.34f),
                        radius = orbitR,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )

                    val previewWeapons = listOf(
                        WeaponId.THANH_PHONG_KIEM,
                        WeaponId.BAT_QUAI_LUAN,
                        WeaponId.LIET_HOA_PHU,
                        WeaponId.THIEN_CANG_PHU
                    )
                    val baseAngle = animTime * 1.8f
                    previewWeapons.forEachIndexed { idx, wId ->
                        val a = baseAngle + idx * (PI.toFloat() * 0.5f)
                        val wx = center.x + cos(a) * orbitR
                        val wy = center.y + sin(a) * orbitR
                        drawWeaponEmblem(
                            weaponId = wId,
                            evolved = profile.highestWeaponLevel >= 5,
                            center = Offset(wx, wy),
                            sizePx = 38.dp.toPx(),
                            angleDeg = (a * 180f / PI.toFloat()) + 90f
                        )
                    }

                    drawManhuaHero(
                        center = center,
                        bodyRadius = 32.dp.toPx(),
                        facingAngleRad = sin(animTime * 0.8f) * 0.4f,
                        moveAnimPhase = animTime * 4.2f,
                        cosmetic = unlockedCosmetic,
                        expression = PlayerExpression.NEUTRAL,
                        hitFlash = false,
                        invulnFlash = false,
                        levelUpGlow = 0f,
                        hpRatio = null,
                        timeSec = animTime,
                        realm = highestRealm
                    )
                }
            }

            // Record Summary Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color(0xE01B1616),
                border = BorderStroke(1.2.dp, NeonGold.copy(alpha = 0.42f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NeonGold.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, tint = NeonGold, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(stringResource(R.string.label_best_survival), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(formatDurationMmSs(profile.bestSurvivalSec), style = MaterialTheme.typography.headlineMedium, color = NeonGold)
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text("Đợt ${profile.bestWave} • Lv.${profile.highestLevel}", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                        Spacer(Modifier.height(2.dp))
                        Text("${profile.totalKills} yêu ma", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }

            // Primary Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onPlayClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("play_now_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGold,
                        contentColor = Color(0xFF1A0F05)
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_play_now),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                    )
                }

                OutlinedButton(
                    onClick = onCollectionClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("collection_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, NeonCyan.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ArenaSurfaceCard.copy(alpha = 0.65f),
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_collection), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
