package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.core.GameScreen
import com.example.ui.AssetLoadingScreen
import com.example.ui.CharacterScreen
import com.example.ui.CollectionScreen
import com.example.ui.DungeonSelectScreen
import com.example.ui.EquipmentScreen
import com.example.ui.GameArenaScreen
import com.example.ui.GameOverScreen
import com.example.ui.GameViewModel
import com.example.ui.MainMenuScreen
import com.example.ui.QuestScreen
import com.example.ui.ShopScreen
import com.example.ui.theme.NeonGold
import com.example.ui.theme.SpinEvoTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            SpinEvoTheme {
                SpinEvoRoot(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.setPaused(true)
    }
}

@Composable
fun SpinEvoRoot(viewModel: GameViewModel) {
    val assetLoadState by viewModel.assetLoadState.collectAsStateWithLifecycle()
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val lastSummary by viewModel.lastSummary.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    if (!assetLoadState.isReady) {
        AssetLoadingScreen(state = assetLoadState)
        return
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(2600)
            viewModel.clearStatusMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (screen) {
            GameScreen.MENU -> MainMenuScreen(
                profile = profile,
                onPlayClick = { viewModel.startMatch() },
                onDungeonsClick = { viewModel.openDungeons() },
                onCharacterClick = { viewModel.openCharacter() },
                onEquipmentClick = { viewModel.openEquipment() },
                onShopClick = { viewModel.openShop() },
                onQuestsClick = { viewModel.openQuests() },
                onCollectionClick = { viewModel.openCollection() },
                onToggleSound = { viewModel.toggleSound() }
            )

            GameScreen.DUNGEONS -> DungeonSelectScreen(
                profile = profile,
                onSelectDungeon = { dId, diff -> viewModel.selectDungeon(dId, diff) },
                onStartDungeon = { dId, diff -> viewModel.startMatch(dId, diff) },
                onClose = { viewModel.returnToMenu() }
            )

            GameScreen.CHARACTER -> CharacterScreen(
                profile = profile,
                onOpenEquipment = { viewModel.openEquipment() },
                onClose = { viewModel.returnToMenu() }
            )

            GameScreen.EQUIPMENT -> EquipmentScreen(
                profile = profile,
                onEquip = { uid -> viewModel.equipItem(uid) },
                onUnequip = { slot -> viewModel.unequipAccessory(slot) },
                onEnhance = { uid -> viewModel.enhanceItem(uid) },
                onClose = { viewModel.returnToMenu() }
            )

            GameScreen.SHOP -> ShopScreen(
                profile = profile,
                onBuyOffer = { offer -> viewModel.buyShopOffer(offer) },
                onClose = { viewModel.returnToMenu() }
            )

            GameScreen.QUESTS -> QuestScreen(
                profile = profile,
                onClaimQuest = { qId -> viewModel.claimQuest(qId) },
                onClose = { viewModel.returnToMenu() }
            )

            GameScreen.PLAYING -> GameArenaScreen(
                engine = viewModel.engine,
                hud = hud,
                soundEnabled = profile.soundEnabled,
                onStepFrame = { dt -> viewModel.stepSimulation(dt) },
                onSelectUpgrade = { choice -> viewModel.selectUpgradeChoice(choice) },
                onDismissChest = { viewModel.dismissChestReward() },
                onTogglePause = { viewModel.togglePause() },
                onToggleSound = { viewModel.toggleSound() },
                onReturnMenu = { viewModel.returnToMenu() }
            )

            GameScreen.GAME_OVER -> {
                val summary = lastSummary
                if (summary != null) {
                    GameOverScreen(
                        summary = summary,
                        onPlayAgain = { viewModel.startMatch(summary.dungeonId, summary.difficulty) },
                        onReturnMenu = { viewModel.returnToMenu() }
                    )
                } else {
                    MainMenuScreen(
                        profile = profile,
                        onPlayClick = { viewModel.startMatch() },
                        onDungeonsClick = { viewModel.openDungeons() },
                        onCharacterClick = { viewModel.openCharacter() },
                        onEquipmentClick = { viewModel.openEquipment() },
                        onShopClick = { viewModel.openShop() },
                        onQuestsClick = { viewModel.openQuests() },
                        onCollectionClick = { viewModel.openCollection() },
                        onToggleSound = { viewModel.toggleSound() }
                    )
                }
            }

            GameScreen.COLLECTION -> CollectionScreen(
                profile = profile,
                onClose = { viewModel.returnToMenu() }
            )
        }

        // Global lightweight Xianxia notification toast
        if (statusMessage != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                shape = RoundedCornerShape(14.dp),
                color = androidx.compose.ui.graphics.Color(0xEE1A1417),
                border = BorderStroke(1.4.dp, NeonGold)
            ) {
                Text(
                    text = statusMessage.orEmpty(),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = NeonGold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}
