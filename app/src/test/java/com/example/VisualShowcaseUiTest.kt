package com.example

import com.example.game.assets.AssetLoader
import com.example.game.core.SaveProfile
import com.example.game.core.SilentSoundPlayer
import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.MountTier
import com.example.game.cultivation.SpiritPetTier
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.WingHaloTier
import com.example.game.engine.GameEngine
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.ItemQuality
import com.example.game.render.VisualObjectRegistry
import com.example.game.render.VisualRenderLayer
import com.example.ui.DaoistTitleResolver
import com.example.ui.HeroCosmeticRegistry
import com.example.ui.ShowcaseBackdrop
import com.example.ui.XianxiaQualityTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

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

        // Every equipment slot maps to a unique Xianxia slot name & crisp non-truncated short label
        val names = EquipmentSlot.entries.map { DaoistTitleResolver.xianxiaSlotName(it) }.toSet()
        assertEquals(EquipmentSlot.entries.size, names.size)
        val shortLabels = EquipmentSlot.entries.map { DaoistTitleResolver.shortSlotLabel(it) }
        assertEquals(setOf("Kiếm", "Tiên Y", "Đai", "Giày", "Nhẫn", "Ngọc"), shortLabels.toSet())
        shortLabels.forEach { lbl -> assertTrue("Short label '$lbl' must stay concise", lbl.length <= 7) }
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

    @Test
    fun test04_allMountsWingsPetsArtifactsDharmasAndSkinsHaveDistinctRealVisualSpecs() {
        val allKeys = (AssetLoader.manifest + AssetLoader.optionalExpansionManifest).map { it.key }.toSet()

        // 5 distinct Mounts
        val mountKeys = MountTier.entries.map { VisualObjectRegistry.mountSpec(it).assetKey }.toSet()
        assertEquals(5, mountKeys.size)
        mountKeys.forEach { assertTrue("Mount key $it missing", it in allKeys) }

        // 5 distinct Wings & Halos
        val wingKeys = WingHaloTier.entries.map { VisualObjectRegistry.wingHaloSpec(it).assetKey }.toSet()
        assertEquals(5, wingKeys.size)
        wingKeys.forEach { assertTrue("Wing key $it missing", it in allKeys) }

        // 5 distinct Spirit Pets (never shared sprite!)
        val petKeys = SpiritPetTier.entries.map { VisualObjectRegistry.petSpec(it).assetKey }.toSet()
        assertEquals(5, petKeys.size)
        petKeys.forEach { assertTrue("Pet key $it missing", it in allKeys) }

        // 5 distinct Supreme Artifacts
        val artKeys = SupremeArtifactId.entries.map { VisualObjectRegistry.artifactSpec(it).assetKey }.toSet()
        assertEquals(5, artKeys.size)
        artKeys.forEach { assertTrue("Artifact key $it missing", it in allKeys) }

        // 4 distinct Giant Dharma Avatars (all towering >= 230px in gameplay!)
        val dharmaSpecs = DharmaFormId.entries.map { VisualObjectRegistry.dharmaSpec(it) }
        assertEquals(4, dharmaSpecs.map { it.assetKey }.toSet().size)
        dharmaSpecs.forEach { spec ->
            assertTrue("Dharma key ${spec.assetKey} missing", spec.assetKey in allKeys)
            assertTrue("Dharma must be giant (>220px), got ${spec.gameplaySizePx}", spec.gameplaySizePx >= 230f)
            assertEquals(VisualRenderLayer.TRANSFORMATION, spec.renderLayer)
        }
    }

    @Test
    fun test05_inGameVisualLoadoutSynchronizesSkinMountWingPetArtifactAndDharmaLifecycle() {
        val profile = SaveProfile(
            tuViLevel = 25,
            mountTier = MountTier.THANH_LOAN.tier,
            wingHaloTier = WingHaloTier.KIM_PHUONG_THAN_DUC.tier,
            spiritPetTier = SpiritPetTier.HON_DON_LONG.tier,
            equippedArtifact = SupremeArtifactId.TRU_TIEN_KIEM_TRAN,
            equippedDharma = DharmaFormId.KIM_THAN_PHAP_TUONG,
            unlockedCosmetics = setOf("kim_long_robe", "skin_van_kiem"),
            equippedCosmeticId = "kim_long_robe"
        )
        val meta = profile.computeMetaBonuses()
        val engine = GameEngine(SilentSoundPlayer(), Random(2026))
        engine.startNewMatch(metaBonuses = meta)

        // Exact equipped skin, mount, wing, pet, artifact, dharma synced into live combat!
        assertEquals(AssetLoader.KEY_HERO_KIM_LONG, engine.visualLoadout.skin.assetKey)
        assertEquals(AssetLoader.KEY_HERO_KIM_LONG_WALK, engine.visualLoadout.skin.walkAssetKey)
        assertEquals(AssetLoader.KEY_MOUNT_3, engine.visualLoadout.mount.assetKey)
        assertEquals(AssetLoader.KEY_WING_4, engine.visualLoadout.wingOrHalo.assetKey)
        assertEquals(AssetLoader.KEY_PET_5, engine.visualLoadout.spiritPet.assetKey)
        assertEquals(AssetLoader.KEY_ART_TRU_TIEN, engine.visualLoadout.artifact.assetKey)
        assertEquals(AssetLoader.KEY_DHARMA_2, engine.visualLoadout.dharma.assetKey)

        // Layer ordering: Dharma (when active) -> Wing -> Mount -> Hero -> Artifact -> Pet
        val inactiveLayers = engine.visualLoadout.orderedForRender(dharmaActive = false).map { it.renderLayer }
        assertFalse(VisualRenderLayer.TRANSFORMATION in inactiveLayers)
        val activeLayers = engine.visualLoadout.orderedForRender(dharmaActive = true).map { it.renderLayer }
        assertEquals(VisualRenderLayer.TRANSFORMATION, activeLayers.first())

        // Activating Tru Tiên Kiếm Trận triggers 2.4s visual cast spectacle then cleanly returns to idle
        assertTrue(engine.activateSupremeArtifact())
        assertTrue(engine.artifactActiveVisualTimer > 2.0f)
        repeat(60) { engine.step(0.05f) } // 3.0s elapsed
        assertEquals(0f, engine.artifactActiveVisualTimer, 0.001f)

        // Activating Pháp Tướng triggers 8.0s giant transformation and resets cleanly when expired
        engine.setDaoVanForTest(100f)
        assertTrue(engine.activateDharmaForm())
        assertTrue(engine.dharmaActiveTimer > 7.5f)
        assertTrue(engine.stats.dharmaActive)
        repeat(170) { engine.step(0.05f) } // 8.5s elapsed
        assertEquals(0f, engine.dharmaActiveTimer, 0.001f)
        assertFalse(engine.stats.dharmaActive)
    }
}
