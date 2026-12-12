package com.example

import com.example.game.assets.AssetLoader
import com.example.game.core.SaveProfile
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.ItemQuality
import com.example.ui.DaoistTitleResolver
import com.example.ui.HeroCosmeticRegistry
import com.example.ui.ShowcaseBackdrop
import com.example.ui.XianxiaQualityTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the Visual-First Design System, 7-tier Artifact Qualities, Hero Skins,
 * Authentic Earned Daoist Titles, and Showcase Backdrops against AssetLoader manifest.
 */
class VisualShowcaseUiTest {

    @Test
    fun test01_sevenQualityTiersAndAllSlotNames() {
        assertEquals(7, XianxiaQualityTier.entries.size)
        assertEquals(XianxiaQualityTier.PHAM_KHI, XianxiaQualityTier.from(ItemQuality.COMMON, 0))
        assertEquals(XianxiaQualityTier.LINH_KHI, XianxiaQualityTier.from(ItemQuality.UNCOMMON, 0))
        assertEquals(XianxiaQualityTier.BAO_KHI, XianxiaQualityTier.from(ItemQuality.RARE, 0))
        assertEquals(XianxiaQualityTier.PHAP_KHI, XianxiaQualityTier.from(ItemQuality.EPIC, 0))
        assertEquals(XianxiaQualityTier.TIEN_KHI, XianxiaQualityTier.from(ItemQuality.LEGENDARY, 0))
        assertEquals(XianxiaQualityTier.THAN_KHI, XianxiaQualityTier.from(ItemQuality.MYTHIC, 5))
        assertEquals(XianxiaQualityTier.HONG_MONG, XianxiaQualityTier.from(ItemQuality.MYTHIC, 10))

        // Every equipment slot maps to a unique Xianxia slot name
        val names = EquipmentSlot.entries.map { DaoistTitleResolver.xianxiaSlotName(it) }.toSet()
        assertEquals(EquipmentSlot.entries.size, names.size)
    }

    @Test
    fun test02_cosmeticSkinOwnershipGuardAndValidAssets() {
        val manifestKeys = AssetLoader.manifest.map { it.key }.toSet()

        // All 6 Showcase backdrops & all 6 Hero skins exist in AssetLoader.manifest
        ShowcaseBackdrop.entries.forEach { bg ->
            assertTrue("Backdrop ${bg.name} key '${bg.assetKey}' must exist in AssetLoader.manifest", bg.assetKey in manifestKeys)
        }
        HeroCosmeticRegistry.allSkins.forEach { skin ->
            assertTrue("Skin ${skin.displayName} key '${skin.assetKey}' must exist in AssetLoader.manifest", skin.assetKey in manifestKeys)
        }

        // Unowned skin falls back safely to default hero skin
        val cheatingProfile = SaveProfile(equippedCosmeticId = "skin_van_kiem", unlockedCosmetics = emptySet())
        assertEquals(AssetLoader.KEY_HERO, HeroCosmeticRegistry.resolveActiveSkin(cheatingProfile).assetKey)

        // Owned skin resolves to the real skin sprite
        val ownedProfile = SaveProfile(equippedCosmeticId = "skin_van_kiem", unlockedCosmetics = setOf("skin_van_kiem"))
        assertEquals(AssetLoader.KEY_SKIN_VAN_KIEM, HeroCosmeticRegistry.resolveActiveSkin(ownedProfile).assetKey)
    }

    @Test
    fun test03_authenticDaoistTitlesDerivedStrictlyFromRealProgress() {
        val rookie = SaveProfile(tuViLevel = 1, unlockedAchievements = emptySet())
        assertEquals("Thanh Vân Đệ Tử", DaoistTitleResolver.resolveBestTitle(rookie).title)

        val swordMaster = SaveProfile(tuViLevel = 12, unlockedAchievements = setOf("evo_lv5", "boss_slayer"))
        assertEquals("Kiếm Đạo Chí Tôn", DaoistTitleResolver.resolveBestTitle(swordMaster).title)

        val immortalEmperor = SaveProfile(tuViLevel = 65, unlockedAchievements = emptySet())
        assertEquals("Vạn Cổ Tiên Đế", DaoistTitleResolver.resolveBestTitle(immortalEmperor).title)

        val hongMong = SaveProfile(tuViLevel = 105, unlockedAchievements = emptySet())
        assertEquals("Hồng Mông Đạo Tôn", DaoistTitleResolver.resolveBestTitle(hongMong).title)
    }
}
