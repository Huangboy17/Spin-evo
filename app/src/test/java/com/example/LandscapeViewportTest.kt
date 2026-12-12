package com.example

import com.example.game.core.BgmMode
import com.example.game.core.GameConfig
import com.example.game.core.SaveManager
import com.example.game.core.SaveProfile
import com.example.game.core.ScreenOrientationMode
import com.example.game.core.SilentSoundPlayer
import com.example.game.engine.GameEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.io.path.createTempDirectory
import kotlin.math.PI
import kotlin.math.abs

/**
 * Verifies Dual-Orientation (Landscape 16:9 / 20:9 / Tablet + Portrait 9:16) viewport math,
 * off-screen spawn ring safety, audio BGM/SFX separation, and Settings persistence.
 */
class LandscapeViewportTest {

    @Test
    fun test01_adaptiveViewportScalesUniformlyInBothLandscapeAndPortrait() {
        val zoomBase = GameConfig.CAMERA_ZOOM_BASE

        // 16:9 1280x720 -> exact reference 1.0x density scale
        val z720 = GameConfig.computeAdaptiveEffectiveZoom(1280f, 720f, zoomBase)
        assertEquals(zoomBase, z720, 0.001f)

        // 16:9 1920x1080 -> exact 1.5x density scale
        val z1080 = GameConfig.computeAdaptiveEffectiveZoom(1920f, 1080f, zoomBase)
        assertEquals(zoomBase * 1.5f, z1080, 0.001f)

        // 20:9 ultrawide phone (2400x1080) -> height-anchored 1.5x scale (wider horizontal view, zero stretch!)
        val zUltra = GameConfig.computeAdaptiveEffectiveZoom(2400f, 1080f, zoomBase)
        assertEquals(z1080, zUltra, 0.001f)
        val halfWorldW169 = (1920f * 0.5f) / z1080
        val halfWorldW209 = (2400f * 0.5f) / zUltra
        assertTrue("20:9 ultrawide must show wider horizontal world than 16:9", halfWorldW209 > halfWorldW169 + 120f)

        // Portrait 9:16 phone (1080x1920) -> uniform portrait scaling with zero distortion
        val zPortrait = GameConfig.computeAdaptiveEffectiveZoom(1080f, 1920f, zoomBase)
        assertTrue("Portrait zoom must stay cleanly bounded", zPortrait in 0.45f..2.2f)
    }

    @Test
    fun test02_offscreenSpawnPointsStayStrictlyOutsideVisibleCameraInBothOrientations() {
        val engine = GameEngine(SilentSoundPlayer())
        engine.startNewMatch()

        val resolutions = listOf(
            1280f to 720f,  // 16:9 HD Landscape
            1920f to 1080f, // 16:9 FHD Landscape
            2400f to 1080f, // 20:9 Ultrawide Landscape
            1024f to 768f,  // Tablet Landscape
            1080f to 1920f, // 9:16 Portrait
            1080f to 2400f  // 9:20 Tall Portrait
        )

        for ((w, h) in resolutions) {
            val z = GameConfig.computeAdaptiveEffectiveZoom(w, h, engine.cameraZoom)
            val halfW = (w * 0.5f) / z
            val halfH = (h * 0.5f) / z
            engine.updateViewportBounds(halfW, halfH)

            for (k in 0 until 16) {
                val angle = k * (2f * PI.toFloat() / 16f)
                val (sx, sy) = engine.waveManager.computeOffscreenSpawnPoint(
                    engine.player.position.x, engine.player.position.y, angle, extraMargin = 95f
                )
                val dx = abs(sx - engine.player.position.x)
                val dy = abs(sy - engine.player.position.y)
                val outsideHorizontally = dx >= halfW - 1f
                val outsideVertically = dy >= halfH - 1f
                assertTrue(
                    "Spawn ($sx, $sy) at angle $k must be outside viewport (${w}x${h} -> halfW=$halfW, halfH=$halfH)",
                    outsideHorizontally || outsideVertically
                )
            }
        }
    }

    @Test
    fun test03_settingsPersistenceAndAudioChannelSeparation() {
        val dir = createTempDirectory("spin_evo_settings").toFile()
        try {
            val sm = SaveManager(dir)
            val saved = SaveProfile(
                soundEnabled = true,
                bgmVolume = 0.42f,
                sfxVolume = 0.75f,
                weaponVfxAlpha = 0.35f,
                orientationMode = ScreenOrientationMode.PORTRAIT
            )
            sm.save(saved)
            val loaded = sm.load()
            assertEquals(0.42f, loaded.bgmVolume, 0.01f)
            assertEquals(0.75f, loaded.sfxVolume, 0.01f)
            assertEquals(0.35f, loaded.weaponVfxAlpha, 0.01f)
            assertEquals(ScreenOrientationMode.PORTRAIT, loaded.orientationMode)
        } finally {
            dir.deleteRecursively()
        }

        // Verify distinct Menu BGM vs Battle BGM & battle SFX cutoff
        val audio = SilentSoundPlayer()
        audio.setBgmMode(BgmMode.MENU)
        assertEquals(BgmMode.MENU, audio.currentBgmMode)
        assertFalse(audio.battleSfxActive)

        audio.battleSfxActive = true
        audio.setBgmMode(BgmMode.BATTLE)
        assertEquals(BgmMode.BATTLE, audio.currentBgmMode)
        assertTrue(audio.battleSfxActive)

        audio.stopAllBattleSfx()
        audio.setBgmMode(BgmMode.MENU)
        assertFalse("Exiting match must disable Battle SFX immediately", audio.battleSfxActive)
        assertEquals("Exiting match must restore Menu BGM", BgmMode.MENU, audio.currentBgmMode)
    }
}
