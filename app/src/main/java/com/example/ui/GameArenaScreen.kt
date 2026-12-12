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
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonDangerRed
import com.example.ui.theme.NeonGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Landscape-native Combat Arena Screen (16:9 / 18:9 / 19.5:9 / 20:9 / Tablet / Desktop):
 * - Top-Left: HP + EXP bar + Cultivation Realm
 * - Top-Center: Level + Survival Timer / Boss Countdown + Active Dungeon & Stage + Boss HP Bar
 * - Top-Right: Linh Thạch + Kills + Sound + Pause
 * - Bottom-Left: Dedicated multi-touch Virtual Joystick (never covers center combat)
 * - Bottom-Center: Single-row compact Weapon (5) + Passive (5) bar
 * - Full PC/Keyboard support (WASD + Arrow Keys + Esc/P pause)
 */
@Composable
fun GameArenaScreen(
    engine: GameEngine,
    hud: HudSnapshot,
    soundEnabled: Boolean,
    weaponVfxAlpha: Float = 1.0f,
    currentLinhThach: Int = 0,
    adAvailable: Boolean = false,
    onStepFrame: (Float) -> Unit,
    onSelectUpgrade: (UpgradeChoice) -> Unit,
    onDismissChest: () -> Unit,
    onReviveWithAd: () -> Unit = {},
    onReviveWithLinhThach: () -> Unit = {},
    onDeclineRevive: () -> Unit = {},
    onTogglePause: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onToggleSound: () -> Unit,
    onActivateArtifact: () -> Unit = {},
    onActivateDharma: () -> Unit = {},
    onCycleBattleSpeed: () -> Unit = {},
    onReturnMenu: () -> Unit
) {
    BackHandler {
        if (hud.activeLevelUpChoices == null && hud.activeChestReward == null && !hud.awaitingRevive) {
            onTogglePause()
        }
    }

    val isModalOpen = hud.isPaused || hud.activeLevelUpChoices != null || hud.activeChestReward != null || hud.awaitingRevive
    var frameTick by remember { mutableLongStateOf(0L) }
    var joyActive by remember { mutableStateOf(false) }
    var joyOrigin by remember { mutableStateOf(Offset.Zero) }
    var joyKnob by remember { mutableStateOf(Offset.Zero) }
    var hasEverMoved by remember { mutableStateOf(false) }

    // Keyboard WASD / Arrow Keys state (for PC / Chromebook / Emulator play)
    val pressedKeys = remember { mutableSetOf<Key>() }
    val focusRequester = remember { FocusRequester() }

    fun syncKeyboardMovement() {
        if (isModalOpen || joyActive) return
        var kx = 0f
        var ky = 0f
        if (Key.A in pressedKeys || Key.DirectionLeft in pressedKeys) kx -= 1f
        if (Key.D in pressedKeys || Key.DirectionRight in pressedKeys) kx += 1f
        if (Key.W in pressedKeys || Key.DirectionUp in pressedKeys) ky -= 1f
        if (Key.S in pressedKeys || Key.DirectionDown in pressedKeys) ky += 1f
        if (kx != 0f || ky != 0f) {
            hasEverMoved = true
            engine.setJoystickInput(kx, ky)
        } else {
            engine.releaseJoystick()
        }
    }

    val maxJoyRadiusPx = with(LocalDensity.current) { 56.dp.toPx() }
    val defaultJoyOffsetX = with(LocalDensity.current) { 96.dp.toPx() }
    val defaultJoyOffsetY = with(LocalDensity.current) { 92.dp.toPx() }

    LaunchedEffect(isModalOpen) {
        if (isModalOpen) {
            joyActive = false
            pressedKeys.clear()
            engine.releaseJoystick()
            return@LaunchedEffect
        }
        runCatching { focusRequester.requestFocus() }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1F1C1A))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (isModalOpen) return@onPreviewKeyEvent false
                val k = keyEvent.key
                when (keyEvent.type) {
                    KeyEventType.KeyDown -> {
                        if (k == Key.Escape || k == Key.P) {
                            onTogglePause()
                            true
                        } else if (k == Key.Q) {
                            onActivateArtifact()
                            true
                        } else if (k == Key.E) {
                            onActivateDharma()
                            true
                        } else if (k == Key.W || k == Key.A || k == Key.S || k == Key.D ||
                            k == Key.DirectionUp || k == Key.DirectionDown || k == Key.DirectionLeft || k == Key.DirectionRight
                        ) {
                            pressedKeys.add(k)
                            syncKeyboardMovement()
                            true
                        } else {
                            false
                        }
                    }
                    KeyEventType.KeyUp -> {
                        if (pressedKeys.remove(k)) {
                            syncKeyboardMovement()
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
    ) {
        // 1. Live 16:9 Landscape 2.5D Arena Canvas + Multi-Touch Virtual Joystick (Left-Anchored)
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
                                syncKeyboardMovement()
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
            renderArena(engine, engine.elapsedMatchSec, weaponVfxAlpha)

            // Virtual Joystick: subtle bottom-left anchor when idle, responsive floating pad while dragging
            if (!isModalOpen) {
                if (joyActive) {
                    drawCircle(NeonGold.copy(alpha = 0.14f), radius = maxJoyRadiusPx, center = joyOrigin)
                    drawCircle(Color(0xFF0A0B0F), radius = maxJoyRadiusPx, center = joyOrigin, style = Stroke(width = 3.5.dp.toPx()))
                    drawCircle(NeonGold.copy(alpha = 0.72f), radius = maxJoyRadiusPx, center = joyOrigin, style = Stroke(width = 2.dp.toPx()))
                    drawLine(NeonGold.copy(alpha = 0.55f), start = joyOrigin, end = joyKnob, strokeWidth = 2.6.dp.toPx())
                    drawCircle(Color(0xFF0A0B0F), radius = 19.dp.toPx(), center = joyKnob)
                    drawCircle(NeonGold, radius = 16.dp.toPx(), center = joyKnob)
                    drawCircle(Color.White, radius = 5.5.dp.toPx(), center = joyKnob)
                } else {
                    val idleCenter = Offset(defaultJoyOffsetX, size.height - defaultJoyOffsetY)
                    drawCircle(NeonGold.copy(alpha = 0.08f), radius = maxJoyRadiusPx * 0.82f, center = idleCenter)
                    drawCircle(NeonGold.copy(alpha = 0.32f), radius = maxJoyRadiusPx * 0.82f, center = idleCenter, style = Stroke(width = 1.6.dp.toPx()))
                    drawCircle(NeonGold.copy(alpha = 0.35f), radius = 14.dp.toPx(), center = idleCenter)
                }
            }
        }

        // 2. Dual-Orientation Safe-Area Combat HUD (adapts cleanly between Landscape & Portrait!)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val isLandscapeHud = maxWidth >= maxHeight

            if (isLandscapeHud) {
                // === LANDSCAPE HUD ===
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .widthIn(min = 186.dp, max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PlayerHpHudBar(currentHp = hud.currentHp, maxHp = hud.maxHp)
                    CompactExpBar(hud = hud)
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 340.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xD8171419),
                        border = BorderStroke(1.1.dp, NeonGold.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "LV.${hud.level}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = NeonGold,
                                modifier = Modifier.testTag("hud_level_text")
                            )
                            Text(
                                text = if (hud.bossCountdownSec > 0f) "⏱ ${formatDurationMmSs(hud.bossCountdownSec)}" else "⏱ ${formatDurationMmSs(hud.survivalTimeSec)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (hud.bossCountdownSec in 0.1f..20f) NeonDangerRed else TextPrimary,
                                modifier = Modifier.testTag("hud_survival_timer")
                            )
                            Text(
                                text = "${hud.dungeonName}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = NeonCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    hud.bossHud?.let { boss -> BossHealthBar(boss = boss) }

                    AnimatedVisibility(
                        visible = hud.activeEvolutionBanner != null,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.92f)
                    ) {
                        hud.activeEvolutionBanner?.let { EvolutionCelebrationBanner(it) }
                    }

                    AnimatedVisibility(
                        visible = hud.bannerText != null && hud.activeEvolutionBanner == null,
                        enter = fadeIn() + scaleIn(initialScale = 0.88f),
                        exit = fadeOut()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xDF1B1618),
                            border = BorderStroke(1.1.dp, NeonGold)
                        ) {
                            Text(
                                text = hud.bannerText.orEmpty(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = NeonGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Top-Right: Visual PNG Currencies + Kills + Sound + Settings + Pause
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    XianxiaAssetPill(AssetLoader.KEY_CURRENCY_LINH_THACH, "${hud.runLinhThachEarned}", NeonCyan)
                    HudStatChip(label = "⚔ ${hud.kills}", color = Color(0xFFFF6B6B), tag = "hud_kills_counter")
                    BattleSpeedHudButton(
                        speed = hud.battleSpeed,
                        onClick = onCycleBattleSpeed
                    )
                    HudIconBtn(
                        onClick = onToggleSound,
                        borderCol = ArenaBorderGlow,
                        tag = "hud_sound_button"
                    ) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = stringResource(R.string.cd_toggle_sound),
                            tint = if (soundEnabled) NeonCyan else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    HudIconBtn(
                        onClick = onOpenSettings,
                        borderCol = NeonGold.copy(alpha = 0.70f),
                        tag = "hud_settings_button"
                    ) {
                        CachedAssetImage(
                            assetKey = AssetLoader.KEY_UI_SETTINGS,
                            contentDescription = "Cài đặt",
                            fallbackColor = NeonGold,
                            fallbackLabel = "⚙",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    HudIconBtn(
                        onClick = onTogglePause,
                        borderCol = NeonGold.copy(alpha = 0.65f),
                        tag = "pause_button"
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pause,
                            contentDescription = stringResource(R.string.cd_pause_game),
                            tint = NeonGold,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            } else {
                // === PORTRAIT HUD ===
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CompactExpBar(hud = hud, showLevelPrefix = true)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PlayerHpHudBar(currentHp = hud.currentHp, maxHp = hud.maxHp)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                HudStatChip(label = "GĐ ${hud.stageNumber}/5", color = NeonGold)
                                HudStatChip(
                                    label = if (hud.bossCountdownSec > 0f) "Boss ${formatDurationMmSs(hud.bossCountdownSec)}" else formatDurationMmSs(hud.survivalTimeSec),
                                    color = if (hud.bossCountdownSec in 0.1f..20f) NeonDangerRed else TextPrimary,
                                    tag = "hud_survival_timer"
                                )
                                HudStatChip(label = "⚔ ${hud.kills}", color = Color(0xFFFF6B6B), tag = "hud_kills_counter")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            BattleSpeedHudButton(speed = hud.battleSpeed, onClick = onCycleBattleSpeed)
                            HudIconBtn(onClick = onToggleSound, borderCol = ArenaBorderGlow, tag = "hud_sound_button") {
                                Icon(
                                    imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = stringResource(R.string.cd_toggle_sound),
                                    tint = if (soundEnabled) NeonCyan else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            HudIconBtn(onClick = onOpenSettings, borderCol = NeonGold.copy(alpha = 0.70f), tag = "hud_settings_button") {
                                CachedAssetImage(
                                    assetKey = AssetLoader.KEY_UI_SETTINGS,
                                    contentDescription = "Cài đặt",
                                    fallbackColor = NeonGold,
                                    fallbackLabel = "⚙",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            HudIconBtn(onClick = onTogglePause, borderCol = NeonGold.copy(alpha = 0.65f), tag = "pause_button") {
                                Icon(Icons.Rounded.Pause, contentDescription = stringResource(R.string.cd_pause_game), tint = NeonGold, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                    hud.bossHud?.let { boss -> BossHealthBar(boss = boss) }
                    AnimatedVisibility(
                        visible = hud.activeEvolutionBanner != null,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.92f),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        hud.activeEvolutionBanner?.let { EvolutionCelebrationBanner(it) }
                    }
                    AnimatedVisibility(
                        visible = hud.bannerText != null && hud.activeEvolutionBanner == null,
                        enter = fadeIn() + scaleIn(initialScale = 0.88f),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xDF1B1618),
                            border = BorderStroke(1.1.dp, NeonGold)
                        ) {
                            Text(
                                text = hud.bannerText.orEmpty(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = NeonGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // BOTTOM-RIGHT: Visual Icon-First Active Skill Orbs (Chí Bảo & Pháp Tướng)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = if (isLandscapeHud) 10.dp else 72.dp, end = 4.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val dharmaReady = hud.daoVanProgress >= 100f && hud.dharmaActiveRemainingSec <= 0f
                val dharmaActive = hud.dharmaActiveRemainingSec > 0f
                Surface(
                    onClick = onActivateDharma,
                    enabled = dharmaReady,
                    shape = CircleShape,
                    color = when {
                        dharmaActive || dharmaReady -> Color(0xE8382506)
                        else -> Color(0xCC14101C)
                    },
                    border = BorderStroke(
                        width = if (dharmaReady || dharmaActive) 2.2.dp else 1.2.dp,
                        color = if (dharmaActive) NeonGold else if (dharmaReady) hud.dharmaId.color else ArenaBorderGlow
                    ),
                    modifier = Modifier.size(56.dp).testTag("hud_dharma_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CachedAssetImage(
                            assetKey = XianxiaExpansionArtResolver.dharmaKey(hud.dharmaId),
                            contentDescription = "Pháp Tướng",
                            fallbackColor = hud.dharmaId.color,
                            fallbackLabel = "PT",
                            modifier = Modifier.size(30.dp)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xDD0B0912),
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                        ) {
                            Text(
                                text = if (dharmaActive) "${hud.dharmaActiveRemainingSec.roundToInt()}s" else "${hud.daoVanProgress.roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                                color = if (dharmaReady || dharmaActive) NeonGold else TextPrimary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }

                val artReady = hud.artifactCooldownSec <= 0.05f
                Surface(
                    onClick = onActivateArtifact,
                    enabled = artReady,
                    shape = CircleShape,
                    color = if (artReady) Color(0xE6142330) else Color(0xCC14101C),
                    border = BorderStroke(
                        width = if (artReady) 2.dp else 1.2.dp,
                        color = if (artReady) hud.artifactId.color else ArenaBorderGlow
                    ),
                    modifier = Modifier.size(52.dp).testTag("hud_artifact_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CachedAssetImage(
                            assetKey = XianxiaExpansionArtResolver.artifactKey(hud.artifactId),
                            contentDescription = hud.artifactId.displayName,
                            fallbackColor = hud.artifactId.color,
                            fallbackLabel = "CB",
                            modifier = Modifier.size(28.dp)
                        )
                        if (!artReady) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xDD0B0912),
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                            ) {
                                Text(
                                    text = "${hud.artifactCooldownSec.roundToInt()}s",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                                    color = TextSecondary,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // BOTTOM-CENTER: Adaptive Equipment Bar (1-row in Landscape, 2-row in Portrait)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = if (isLandscapeHud) 520.dp else 380.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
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
                            text = "Kéo để di chuyển",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = NeonGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                if (isLandscapeHud) {
                    LandscapeEquipmentStrip(weapons = hud.weaponSlots, passives = hud.passiveSlots)
                } else {
                    PortraitEquipmentStrip(weapons = hud.weaponSlots, passives = hud.passiveSlots)
                }
            }
        }

        // 3. Roguelike Horizontal Level-Up Modal (freezes combat completely)
        val choices = hud.activeLevelUpChoices
        if (choices != null && !hud.isPaused && hud.activeChestReward == null && !hud.awaitingRevive) {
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

        // 5. Horizontal Revive Decision Modal on Death (max 3 revives per run, freezes combat completely)
        if (hud.awaitingRevive && !hud.isPaused) {
            ReviveOverlay(
                revivesRemaining = hud.revivesRemaining,
                reviveCostLinhThach = hud.nextReviveCostLinhThach,
                currentLinhThach = currentLinhThach,
                adAvailable = adAvailable,
                onReviveWithAd = onReviveWithAd,
                onReviveWithLinhThach = onReviveWithLinhThach,
                onEndMatch = onDeclineRevive
            )
        }

        // 6. Pause Overlay with Live CharacterStats Readout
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
private fun BattleSpeedHudButton(
    speed: com.example.game.balance.BattleSpeedOption,
    onClick: () -> Unit
) {
    val isFast = speed == com.example.game.balance.BattleSpeedOption.X2
    val isMid = speed == com.example.game.balance.BattleSpeedOption.X1_5
    val accent = when {
        isFast -> Color(0xFFFF6B2B)
        isMid -> NeonGold
        else -> NeonCyan
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isFast) Color(0xE8381508) else if (isMid) Color(0xE02A2008) else Color(0xD8171419),
        border = BorderStroke(if (isFast) 1.6.dp else 1.dp, accent),
        modifier = Modifier.height(34.dp).testTag("hud_speed_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CachedAssetImage(
                assetKey = AssetLoader.KEY_UI_SPEED,
                contentDescription = "Tốc độ",
                fallbackColor = accent,
                fallbackLabel = "⏩",
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = speed.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HudIconBtn(
    onClick: () -> Unit,
    borderCol: Color,
    tag: String,
    content: @Composable () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xCC18151A))
            .border(1.1.dp, borderCol, RoundedCornerShape(10.dp))
            .testTag(tag)
    ) {
        content()
    }
}

@Composable
private fun CompactExpBar(hud: HudSnapshot, showLevelPrefix: Boolean = false) {
    val progress = (hud.exp.toFloat() / hud.expToNext.coerceAtLeast(1)).coerceIn(0f, 1f)
    val realm = hud.realmState
    val realmColor = if (realm.auraStyle == com.example.game.data.RealmAuraStyle.BLACK_HOLE_GOLD) {
        NeonGold
    } else {
        realm.primaryAuraColor
    }
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = Color(0xD4171419),
        border = BorderStroke(1.dp, realmColor.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showLevelPrefix) {
                        Text(
                            text = "LV.${hud.level}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = NeonGold,
                            modifier = Modifier.testTag("hud_level_text")
                        )
                    }
                    Text(
                        text = realm.fullDisplayName,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = realmColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("hud_realm_text")
                    )
                }
                Text(
                    text = "${hud.exp}/${hud.expToNext}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = TextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0E0C10))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(realmColor, realm.secondaryAuraColor)))
                )
            }
        }
    }
}

@Composable
private fun PortraitEquipmentStrip(
    weapons: List<WeaponSlotUi>,
    passives: List<PassiveSlotUi>
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xD4171418),
        border = BorderStroke(1.dp, Color(0xFF3D3530))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("VK", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold), color = NeonGold)
                for (i in 0 until GameConfig.MAX_WEAPON_SLOTS) WeaponHudSlotBox(slot = weapons.getOrNull(i))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("VC", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold), color = NeonCyan)
                for (i in 0 until GameConfig.MAX_PASSIVE_SLOTS) PassiveHudSlotBox(slot = passives.getOrNull(i))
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
            .height(17.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xDD1A1114))
            .border(1.1.dp, Color(0xFF0A0B0F), RoundedCornerShape(8.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(ratio)
                .height(17.dp)
                .background(hpColor)
        )
        Text(
            text = "HP ${currentHp.roundToInt()} / ${maxHp.roundToInt()}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold),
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
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .then(if (tag != null) Modifier.testTag(tag) else Modifier)
        )
    }
}

@Composable
private fun BossHealthBar(boss: BossHudUi) {
    val ratio = (boss.currentHp / boss.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("boss_hp_bar"),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xE6220D12),
        border = BorderStroke(1.3.dp, NeonDangerRed)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = "MA TÔN: ${boss.name.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = NeonGold
                )
                Text(
                    text = "${boss.currentHp.roundToInt()} / ${boss.maxHp.roundToInt()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = Color(0xFFFFB4B4)
                )
            }
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF14070A))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(ratio)
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(NeonDangerRed, NeonGold)))
                )
            }
        }
    }
}

/**
 * Slim single-row Landscape Equipment Strip (5 Weapons + divider + 5 Passives)
 * keeping the bottom edge compact so combat visibility stays wide open.
 */
@Composable
private fun LandscapeEquipmentStrip(
    weapons: List<WeaponSlotUi>,
    passives: List<PassiveSlotUi>
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xD4171418),
        border = BorderStroke(1.dp, Color(0xFF3D3530))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "VK",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold),
                color = NeonGold
            )
            for (i in 0 until GameConfig.MAX_WEAPON_SLOTS) {
                WeaponHudSlotBox(slot = weapons.getOrNull(i))
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .width(1.dp)
                    .height(26.dp)
                    .background(Color(0xFF4A403A))
            )
            Text(
                text = "VC",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold),
                color = NeonCyan
            )
            for (i in 0 until GameConfig.MAX_PASSIVE_SLOTS) {
                PassiveHudSlotBox(slot = passives.getOrNull(i))
            }
        }
    }
}

@Composable
private fun WeaponHudSlotBox(slot: WeaponSlotUi?) {
    val isGod = slot?.isEvolved == true
    val borderCol = when {
        slot == null -> Color(0xFF332D2A)
        isGod -> NeonGold
        else -> slot.color.copy(alpha = 0.85f)
    }
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                if (isGod) Color(0xFF351916)
                else if (slot != null) slot.color.copy(alpha = 0.16f)
                else Color(0xFF100E12)
            )
            .border(if (isGod) 1.6.dp else 1.dp, borderCol, RoundedCornerShape(7.dp))
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        if (slot != null) {
            CachedAssetImage(
                assetKey = AssetLoader.weaponKey(slot.id, isGod),
                contentDescription = slot.name,
                fallbackColor = if (isGod) NeonGold else slot.color,
                fallbackLabel = slot.shortCode,
                modifier = Modifier.size(26.dp)
            )
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd),
                shape = RoundedCornerShape(3.dp),
                color = if (isGod) NeonGold else Color(0xDE100E12)
            ) {
                Text(
                    text = if (isGod) "★5" else "${slot.level}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (isGod) Color(0xFF1A0F05) else Color.White,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        } else {
            Text(text = "—", style = MaterialTheme.typography.labelSmall, color = Color(0xFF47403B))
        }
    }
}

@Composable
private fun PassiveHudSlotBox(slot: PassiveSlotUi?) {
    val isMax = slot?.level == GameConfig.MAX_PASSIVE_LEVEL
    val borderCol = when {
        slot == null -> Color(0xFF2D2A30)
        isMax -> NeonGold
        else -> slot.color.copy(alpha = 0.75f)
    }
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (slot != null) slot.color.copy(alpha = 0.14f) else Color(0xFF100E12))
            .border(if (isMax) 1.4.dp else 1.dp, borderCol, RoundedCornerShape(6.dp))
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        if (slot != null) {
            CachedAssetImage(
                assetKey = AssetLoader.passiveKey(slot.id),
                contentDescription = slot.name,
                fallbackColor = if (isMax) NeonGold else slot.color,
                fallbackLabel = slot.shortCode,
                modifier = Modifier.size(22.dp)
            )
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd),
                shape = RoundedCornerShape(3.dp),
                color = if (isMax) NeonGold else Color(0xDE100E12)
            ) {
                Text(
                    text = "${slot.level}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (isMax) Color(0xFF1A0F05) else Color.White,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        } else {
            Text(text = "·", style = MaterialTheme.typography.labelSmall, color = Color(0xFF47403B))
        }
    }
}
