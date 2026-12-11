package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.core.GameScreen
import com.example.ui.CollectionScreen
import com.example.ui.GameArenaScreen
import com.example.ui.GameOverScreen
import com.example.ui.GameViewModel
import com.example.ui.MainMenuScreen
import com.example.ui.theme.SpinEvoTheme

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
    val screen by viewModel.screen.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val lastSummary by viewModel.lastSummary.collectAsStateWithLifecycle()

    when (screen) {
        GameScreen.MENU -> MainMenuScreen(
            profile = profile,
            onPlayClick = { viewModel.startMatch() },
            onCollectionClick = { viewModel.openCollection() },
            onToggleSound = { viewModel.toggleSound() }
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
                    onPlayAgain = { viewModel.startMatch() },
                    onReturnMenu = { viewModel.returnToMenu() }
                )
            } else {
                MainMenuScreen(
                    profile = profile,
                    onPlayClick = { viewModel.startMatch() },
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
}
