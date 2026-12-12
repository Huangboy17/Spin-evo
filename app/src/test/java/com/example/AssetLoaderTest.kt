package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.game.assets.AssetLoader
import com.example.game.data.PassiveId
import com.example.game.data.WeaponId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AssetLoaderTest {

    @Test
    fun `manifest contains all 89 required assets and maps every weapon and passive`() {
        assertEquals(89, AssetLoader.manifest.size)
        val keys = AssetLoader.manifest.map { it.key }.toSet()
        assertEquals(89, keys.size)

        for (w in WeaponId.entries) {
            assertTrue("Missing base key for $w", AssetLoader.weaponKey(w, false) in keys)
            assertTrue("Missing evo key for $w", AssetLoader.weaponKey(w, true) in keys)
        }
        for (p in PassiveId.entries) {
            assertTrue("Missing passive key for $p", AssetLoader.passiveKey(p) in keys)
        }
        assertEquals(AssetLoader.KEY_EXP_1, AssetLoader.expGemKey(10))
        assertEquals(AssetLoader.KEY_EXP_2, AssetLoader.expGemKey(25))
        assertEquals(AssetLoader.KEY_EXP_3, AssetLoader.expGemKey(60))
    }

    @Test
    fun `preloadAll loads all 89 bundled assets without crashing and handles missing keys safely`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AssetLoader.preloadAll(context)

        val state = AssetLoader.loadState.value
        assertTrue("AssetLoader should be ready", state.isReady)
        assertEquals(89, state.loadedCount)
        assertEquals(89, state.totalCount)
        assertTrue("Expected zero missing assets, got: ${state.missingAssets}", state.missingAssets.isEmpty())

        // Verify original + expansion assets are all cached
        assertNotNull(AssetLoader.get(AssetLoader.KEY_MENU_BG))
        assertNotNull(AssetLoader.get(AssetLoader.KEY_MAP_FLOOR))
        assertNotNull(AssetLoader.get(AssetLoader.KEY_DUNGEON_5_BG))
        assertNotNull(AssetLoader.get(AssetLoader.KEY_FLOOR_5))
        assertNotNull(AssetLoader.get(AssetLoader.KEY_BOSS_THIEN_MA))
        assertNotNull(AssetLoader.get(AssetLoader.KEY_ACC_JADE_THANH_LONG))
        assertNotNull(AssetLoader.get(AssetLoader.KEY_CURRENCY_LINH_THACH))
        assertNotNull(AssetLoader.get(AssetLoader.KEY_CURRENCY_TIEN_NGOC))
        assertNotNull(AssetLoader.get(AssetLoader.KEY_MAT_CELESTIAL_CORE))
        assertNotNull(AssetLoader.get(AssetLoader.KEY_HERO_KIM_LONG))
        assertNotNull(AssetLoader.get(AssetLoader.KEY_SKIN_VAN_KIEM))

        // Verify all 58 Visual-First Showcase, Cultivation, Gear & Unified UI expansion PNGs loaded cleanly (147 total PNGs!)
        assertEquals(58, AssetLoader.optionalExpansionManifest.size)
        for (entry in AssetLoader.optionalExpansionManifest) {
            assertNotNull("Expansion asset '${entry.key}' (${entry.assetPath}) should be loaded", AssetLoader.get(entry.key))
        }

        // Missing key returns null safely without throwing
        assertNull(AssetLoader.get("non_existent_sprite_xyz"))
    }
}
