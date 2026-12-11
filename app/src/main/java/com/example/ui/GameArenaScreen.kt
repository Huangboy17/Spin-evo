package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.assets.AssetLoader
import com.example.game.assets.CachedAssetImage
import com.example.game.core.BossHudUi
import com.example.game.core.GameConfig
import com.example.game.core.HudSnapshot
import com.example.game.core.PassiveSlotUi
import com.example.game.core.UpgradeChoice
import com.example.game.core.WeaponSlotUi
import com.example.game.engine.GameEngine
import com.example.game.render.ArenaCanvasRenderer.renderArena
import com.example.ui.theme.ArenaBorderGlow
import com.example.ui.theme.ArenaSurfaceCard
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonLime
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun GameArenaScreen(
    engine: GameEngine,
    hud: HudSnapshot,
    soundEnabled: Boolean,
    onStepFrame: (Float) -> Unit,
    onSelectUpgrade: (UpgradeChoice) -> Unit,
    onDismissChest: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleSound: () -> Unit,
    onReturnMenu: () -> Unit
) {
    BackHandler {
        if (hud.activeLevelUpChoices == null && hud.activeChestReward == null) {
            onTogglePause()
        }
    }

    val isModalOpen = hud.isPaused || hud.activeLevelUpChoices != null || hud.activeChestReward != null
    var frameTick by remember { mutableLongStateOf(0L) }
    var joyActive by remember { mutableStateOf(false) }
    var joyOrigin by remember { mutableStateOf(Offset.Zero) }
    var joyKnob by remember { mutableStateOf(Offset.Zero) }
    var hasEverMoved by remember { mutableStateOf(false) }

    val maxJoyRadiusPx = with(LocalDensity.current) { 62.dp.toPx() }

    // 60 FPS frame-synchronized game loop (halts cleanly when paused or modal open)
    LaunchedEffect(isModalOpen) {
        if (isModalOpen) {
            joyActive = false
            engine.releaseJoystick()
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.0001f, 0.05f)
                    onStepFrame(dt)
                    frameTick = now
                }
                lastNanos = now
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1F1C1A))) {
        // 1. Live 2.5D Manhua Arena Canvas + Floating Virtual Joystick Layer
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("arena_joystick_layer")
                .pointerInput(isModalOpen) {
                    if (isModalOpen) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val primaryId = down.id
                        joyActive = true
                        hasEverMoved = true
                        joyOrigin = down.position
                        joyKnob = down.position

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pointer = event.changes.firstOrNull { it.id == primaryId }
                            if (pointer == null || !pointer.pressed) {
                                joyActive = false
                                engine.releaseJoystick()
                                break
                            }
                            val dx = pointer.position.x - joyOrigin.x
                            val dy = pointer.position.y - joyOrigin.y
                            val dist = hypot(dx, dy)
                            if (dist > maxJoyRadiusPx) {
                                val nx = dx / dist
                                val ny = dy / dist
                                joyKnob = Offset(joyOrigin.x + nx * maxJoyRadiusPx, joyOrigin.y + ny * maxJoyRadiusPx)
                                engine.setJoystickInput(nx, ny)
                            } else {
                                joyKnob = pointer.position
                                if (dist > 6f) {
                                    engine.setJoystickInput(dx / dist, dy / dist)
                                } else {
                                    engine.releaseJoystick()
                                }
                            }
                            pointer.consume()
                        }
                    }
                }
        ) {
            val tick = frameTick
            @Suppress("UNUSED_EXPRESSION")
            tick
            renderArena(engine, engine.elapsedMatchSec)

            // Floating Manhua Jade-Gold Virtual Joystick
            if (joyActive && !isModalOpen) {
                drawCircle(NeonGold.copy(alpha = 0.14f), radius = maxJoyRadiusPx, center = joyOrigin)
                drawCircle(Color(0xFF0A0B0F), radius = maxJoyRadiusPx, center = joyOrigin, style = Stroke(width = 4.dp.toPx()))
                drawCircle(NeonGold.copy(alpha = 0.72f), radius = maxJoyRadiusPx, center = joyOrigin, style = Stroke(width = 2.dp.toPx()))
                drawLine(NeonGold.copy(alpha = 0.55f), start = joyOrigin, end = joyKnob, strokeWidth = 3.dp.toPx())
                drawCircle(Color(0xFF0A0B0F), radius = 20.dp.toPx(), center = joyKnob)
                drawCircle(NeonGold, radius = 17.dp.toPx(), center = joyKnob)
                drawCircle(Color.White, radius = 6.dp.toPx(), center = joyKnob)
            }
        }

        // 2. Compact Safe-Area HUD Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Full-width top EXP Bar + Level
                TopExpProgressStrip(hud = hud)

                // Second row: Wave + Timer + Kills + Pause/Sound
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: HP Bar + Wave & Survival Stats
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        PlayerHpHudBar(currentHp = hud.currentHp, maxHp = hud.maxHp)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HudStatChip(label = "GĐ ${hud.stageNumber}/5", color = NeonGold)
                            HudStatChip(
                                label = if (hud.bossCountdownSec > 0f) "Boss ${formatDurationMmSs(hud.bossCountdownSec)}" else formatDurationMmSs(hud.survivalTimeSec),
                                color = if (hud.bossCountdownSec in 0.1f..20f) NeonDangerRed else TextPrimary,
                                tag = "hud_survival_timer"
                            )
                            HudStatChip(
                                label = "⚔ ${hud.kills}",
                                color = Color(0xFFFF6B6B),
                                tag = "hud_kills_counter"
                            )
                            if (hud.runLinhThachEarned > 0) {
                                HudStatChip(
                                    label = "💎 ${hud.runLinhThachEarned}",
                                    color = NeonCyan
                                )
                            }
                        }
                    }

                    // Right: Pause & Sound
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(
                            onClick = onToggleSound,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xCC18151A))
                                .border(1.2.dp, ArenaBorderGlow, RoundedCornerShape(12.dp))
                                .testTag("hud_sound_button")
                        ) {
                            Icon(
                                imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = stringResource(R.string.cd_toggle_sound),
                                tint = if (soundEnabled) NeonCyan else TextSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xCC18151A))
                                .border(1.2.dp, NeonGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                .testTag("pause_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = stringResource(R.string.cd_pause_game),
                                tint = NeonGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // Dedicated Boss HP Bar whenever a Boss is active!
                hud.bossHud?.let { boss ->
                    BossHealthBar(boss = boss)
                }

                // God-Tier Evolution Celebration Banner
                AnimatedVisibility(
                    visible = hud.activeEvolutionBanner != null,
                    enter = fadeIn() + scaleIn(initialScale = 0.85f),
                    exit = fadeOut() + scaleOut(targetScale = 0.92f),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    hud.activeEvolutionBanner?.let { EvolutionCelebrationBanner(it) }
                }

                // Event Banner (Wave / Chest / Upgrade)
                AnimatedVisibility(
                    visible = hud.bannerText != null && hud.activeEvolutionBanner == null,
                    enter = fadeIn() + scaleIn(initialScale = 0.88f),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xDF1B1618),
                        border = BorderStroke(1.2.dp, NeonGold)
                    ) {
                        Text(
                            text = hud.bannerText.orEmpty(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = NeonGold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // BOTTOM HUD: First-touch hint + 5 Weapon Slots + 5 Passive Slots
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(
                    visible = !hasEverMoved && hud.survivalTimeSec < 5f,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xCC181519),
                        border = BorderStroke(1.dp, NeonGold.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = stringResource(R.string.hint_drag_move),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                EquipmentSlotsBar(
                    weapons = hud.weaponSlots,
                    passives = hud.passiveSlots
                )
            }
        }

        // 3. Roguelike 5-Card Level-Up Modal (freezes combat completely)
        val choices = hud.activeLevelUpChoices
        if (choices != null && !hud.isPaused && hud.activeChestReward == null) {
            LevelUpChoiceOverlay(
                level = hud.level,
                pendingCount = hud.pendingLevelUpCount,
                choices = choices,
                onSelect = onSelectUpgrade
            )
        }

        // 4. Golden Treasure Chest Reward Modal (freezes combat completely)
        val chestReward = hud.activeChestReward
        if (chestReward != null && !hud.isPaused) {
            ChestRewardOverlay(
                reward = chestReward,
                onClaim = onDismissChest
            )
        }

        // 5. Pause Overlay with Live CharacterStats Readout
        if (hud.isPaused) {
            PauseStatsOverlay(
                hud = hud,
                onResume = onTogglePause,
                onReturnMenu = onReturnMenu
            )
        }
    }
}

@Composable
private fun TopExpProgressStrip(hud: HudSnapshot) {
    val progress = (hud.exp.toFloat() / hud.expToNext.coerceAtLeast(1)).coerceIn(0f, 1f)
    val realm = hud.realmState
    val realmColor = if (realm.auraStyle == com.example.game.data.RealmAuraStyle.BLACK_HOLE_GOLD) {
        NeonGold
    } else {
        realm.primaryAuraColor
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xD8171419),
        border = BorderStroke(1.2.dp, realmColor.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "LV.${hud.level}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = NeonGold,
                        modifier = Modifier.testTag("hud_level_text")
                    )
                    Text(
                        text = "• ${realm.fullDisplayName}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = realmColor,
                        modifier = Modifier.testTag("hud_realm_text")
                    )
                }
                Text(
                    text = "${hud.exp}/${hud.expToNext}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0E0C10))
                    .border(1.dp, Color(0xFF332D2A), RoundedCornerShape(50))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(realmColor, realm.secondaryAuraColor)))
                )
            }
        }
    }
}

@Composable
private fun PlayerHpHudBar(currentHp: Float, maxHp: Float) {
    val ratio = (currentHp / maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val hpColor = when {
        ratio > 0.5f -> Color(0xFF22C55E)
        ratio > 0.25f -> Color(0xFFF59E0B)
        else -> NeonDangerRed
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xDD1A1114))
            .border(1.2.dp, Color(0xFF0A0B0F), RoundedCornerShape(8.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(ratio)
                .height(18.dp)
                .background(hpColor)
        )
        Text(
            text = "HP ${currentHp.roundToInt()} / ${maxHp.roundToInt()}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold),
            color = Color.White,
            modifier = Modifier
                .align(Alignment.Center)
                .testTag("hud_hp_text")
        )
    }
}

@Composable
private fun HudStatChip(label: String, color: Color, tag: String? = null) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xCC181519),
        border = BorderStroke(1.dp, Color(0xFF3B342E))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .then(if (tag != null) Modifier.testTag(tag) else Modifier)
        )
    }
}

@Composable
private fun BossHealthBar(boss: BossHudUi) {
    val ratio = (boss.currentHp / boss.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("boss_hp_bar"),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xE6220D12),
        border = BorderStroke(1.5.dp, NeonDangerRed)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "MA TÔN: ${boss.name.uppercase()}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = NeonGold
                )
                Text(
                    text = "${boss.currentHp.roundToInt()} / ${boss.maxHp.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFB4B4)
                )
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF14070A))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(NeonDangerRed, NeonGold)))
                )
            }
        }
    }
}

@Composable
private fun EquipmentSlotsBar(
    weapons: List<WeaponSlotUi>,
    passives: List<PassiveSlotUi>
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xD4171418),
        border = BorderStroke(1.dp, Color(0xFF3D3530))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // 5 Weapon Slots Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VK",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = NeonGold,
                    modifier = Modifier.width(20.dp)
                )
                for (i in 0 until GameConfig.MAX_WEAPON_SLOTS) {
                    val slot = weapons.getOrNull(i)
                    WeaponHudSlotBox(slot = slot, modifier = Modifier.weight(1f))
                }
            }

            // 5 Passive Slots Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VC",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = NeonCyan,
                    modifier = Modifier.width(20.dp)
                )
                for (i in 0 until GameConfig.MAX_PASSIVE_SLOTS) {
                    val slot = passives.getOrNull(i)
                    PassiveHudSlotBox(slot = slot, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun WeaponHudSlotBox(slot: WeaponSlotUi?, modifier: Modifier = Modifier) {
    val isGod = slot?.isEvolved == true
    val borderCol = when {
        slot == null -> Color(0xFF332D2A)
        isGod -> NeonGold
        else -> slot.color.copy(alpha = 0.85f)
    }
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (isGod) Color(0xFF351916)
                else if (slot != null) slot.color.copy(alpha = 0.16f)
                else Color(0xFF100E12)
            )
            .border(if (isGod) 1.8.dp else 1.dp, borderCol, RoundedCornerShape(8.dp))
            .padding(horizontal = 3.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        if (slot != null) {
            CachedAssetImage(
                assetKey = AssetLoader.weaponKey(slot.id, isGod),
                contentDescription = slot.name,
                fallbackColor = if (isGod) NeonGold else slot.color,
                fallbackLabel = slot.shortCode,
                modifier = Modifier.size(30.dp)
            )
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd),
                shape = RoundedCornerShape(4.dp),
                color = if (isGod) NeonGold else Color(0xDE100E12)
            ) {
                Text(
                    text = if (isGod) "★5" else "${slot.level}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (isGod) Color(0xFF1A0F05) else Color.White,
                    modifier = Modifier.padding(horizontal = 3.dp)
                )
            }
        } else {
            Text(
                text = "—",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF47403B)
            )
        }
    }
}

@Composable
private fun PassiveHudSlotBox(slot: PassiveSlotUi?, modifier: Modifier = Modifier) {
    val isMax = slot?.level == GameConfig.MAX_PASSIVE_LEVEL
    val borderCol = when {
        slot == null -> Color(0xFF2D2A30)
        isMax -> NeonGold
        else -> slot.color.copy(alpha = 0.75f)
    }
    Box(
        modifier = modifier
            .height(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                if (slot != null) slot.color.copy(alpha = 0.14f)
                else Color(0xFF100E12)
            )
            .border(if (isMax) 1.5.dp else 1.dp, borderCol, RoundedCornerShape(7.dp))
            .padding(horizontal = 2.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        if (slot != null) {
            CachedAssetImage(
                assetKey = AssetLoader.passiveKey(slot.id),
                contentDescription = slot.name,
                fallbackColor = if (isMax) NeonGold else slot.color,
                fallbackLabel = slot.shortCode,
                modifier = Modifier.size(25.dp)
            )
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd),
                shape = RoundedCornerShape(4.dp),
                color = if (isMax) NeonGold else Color(0xDE100E12)
            ) {
                Text(
                    text = "${slot.level}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (isMax) Color(0xFF1A0F05) else Color.White,
                    modifier = Modifier.padding(horizontal = 3.dp)
                )
            }
        } else {
            Text(
                text = "·",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF47403B)
            )
        }
    }
}
