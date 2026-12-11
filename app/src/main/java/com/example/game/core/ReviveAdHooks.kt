package com.example.game.core

/**
 * Extensible Rewarded Ad Revive hook (MVP keeps it unimplemented per Section VI.3).
 * Future monetization SDKs can plug into this interface without altering GameEngine or CombatSystem.
 */
interface ReviveAdProvider {
    fun isReviveAvailable(): Boolean
    fun requestRevive(onRewardEarned: () -> Unit, onDismissed: () -> Unit)
}

class NoOpReviveAdProvider : ReviveAdProvider {
    override fun isReviveAvailable(): Boolean = false
    override fun requestRevive(onRewardEarned: () -> Unit, onDismissed: () -> Unit) {
        onDismissed()
    }
}
