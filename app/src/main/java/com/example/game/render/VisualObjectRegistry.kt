package com.example.game.render

import androidx.compose.ui.graphics.Color
import com.example.game.assets.AssetLoader
import com.example.game.cultivation.DharmaFormId
import com.example.game.cultivation.MountTier
import com.example.game.cultivation.SpiritPetTier
import com.example.game.cultivation.SupremeArtifactId
import com.example.game.cultivation.WingHaloTier

enum class VisualDisplayType {
    CHARACTER_ATTACHMENT,
    FOLLOW_PET,
    MOUNT,
    BACK_WING,
    HALO,
    FLOATING_ARTIFACT,
    ACTIVE_SUMMON,
    TRANSFORMATION,
    AURA
}

enum class VisualRenderLayer(val zOrder: Int) {
    BACK_AURA(10),
    TRANSFORMATION(20),
    BACK_WING_OR_HALO(30),
    MOUNT_UNDER(40),
    HERO_BODY(50),
    FLOATING_ARTIFACT(60),
    FOLLOW_PET(70),
    ACTIVE_SKILL_VFX(80)
}

enum class VisualAnchor {
    HERO_FEET,
    HERO_BACK,
    HERO_HEAD,
    HERO_CENTER,
    HERO_ORBIT,
    FOLLOW_OFFSET,
    WORLD_AOE
}

enum class VisualAnimationKind {
    NONE,
    GENTLE_FLOAT,
    WING_FLAP,
    SLOW_SPIN,
    RING_SHAKE,
    ORBIT_HOVER,
    DIVINE_RISE,
    PET_BOUND
}

enum class VisualVisibilityCondition {
    ALWAYS_WHEN_EQUIPPED,
    ONLY_WHEN_ACTIVE,
    IDLE_AND_ACTIVE_SURGE
}

/**
 * Unified declarative visual spec shared between Character Showcase and live 60-FPS Arena rendering.
 * Guarantees 100% synchronization between equipped state, active skills, and real PNG assets.
 */
data class VisualObjectSpec(
    val itemId: String,
    val displayName: String,
    val assetKey: String,
    val walkAssetKey: String? = null,
    val displayType: VisualDisplayType,
    val renderLayer: VisualRenderLayer,
    val anchor: VisualAnchor,
    val gameplaySizePx: Float,
    val showcaseSizeDp: Float,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val zIndex: Int = renderLayer.zOrder,
    val idleAnim: VisualAnimationKind = VisualAnimationKind.GENTLE_FLOAT,
    val moveAnim: VisualAnimationKind = VisualAnimationKind.GENTLE_FLOAT,
    val activeAnim: VisualAnimationKind = VisualAnimationKind.NONE,
    val accentColor: Color = Color(0xFFFFD700),
    val visibilityCondition: VisualVisibilityCondition = VisualVisibilityCondition.ALWAYS_WHEN_EQUIPPED
)

/**
 * Snapshot of all visual objects currently active for the player in combat or Character Showcase.
 */
data class ResolvedVisualLoadout(
    val skin: VisualObjectSpec,
    val mount: VisualObjectSpec,
    val wingOrHalo: VisualObjectSpec,
    val spiritPet: VisualObjectSpec,
    val artifact: VisualObjectSpec,
    val dharma: VisualObjectSpec
) {
    fun orderedForRender(dharmaActive: Boolean): List<VisualObjectSpec> = buildList {
        if (dharmaActive) add(dharma)
        add(wingOrHalo)
        add(mount)
        add(skin)
        add(artifact)
        add(spiritPet)
    }.sortedBy { it.zIndex }
}

/**
 * Central Single Source of Truth mapping every Skin, Mount, Wing/Halo, Spirit Pet, Supreme Artifact,
 * and Dharma Form to its exact real PNG asset, render layer, anchor, size, and animation profile.
 */
object VisualObjectRegistry {

    // -------------------------------------------------------------------------
    // 1. HERO SKINS / COSMETICS (Idle + Walk frames where available)
    // -------------------------------------------------------------------------
    fun skinSpec(cosmeticId: String?, unlockedCosmetics: Set<String> = emptySet()): VisualObjectSpec {
        val validId = if (cosmeticId != null && (unlockedCosmetics.isEmpty() || cosmeticId in unlockedCosmetics)) {
            cosmeticId
        } else {
            null
        }
        return when (validId) {
            "kim_long_robe" -> VisualObjectSpec(
                itemId = "kim_long_robe",
                displayName = "Đạo Bào Kim Long Chí Tôn",
                assetKey = AssetLoader.KEY_HERO_KIM_LONG,
                walkAssetKey = AssetLoader.KEY_HERO_KIM_LONG_WALK,
                displayType = VisualDisplayType.CHARACTER_ATTACHMENT,
                renderLayer = VisualRenderLayer.HERO_BODY,
                anchor = VisualAnchor.HERO_CENTER,
                gameplaySizePx = 83f,
                showcaseSizeDp = 178f,
                accentColor = Color(0xFFFFD700)
            )
            "skin_thanh_y" -> VisualObjectSpec(
                itemId = "skin_thanh_y",
                displayName = "Thanh Y Kiếm Khách",
                assetKey = AssetLoader.KEY_SKIN_THANH_Y,
                walkAssetKey = AssetLoader.KEY_SKIN_THANH_Y,
                displayType = VisualDisplayType.CHARACTER_ATTACHMENT,
                renderLayer = VisualRenderLayer.HERO_BODY,
                anchor = VisualAnchor.HERO_CENTER,
                gameplaySizePx = 83f,
                showcaseSizeDp = 178f,
                accentColor = Color(0xFF38BDF8)
            )
            "skin_lang_khach" -> VisualObjectSpec(
                itemId = "skin_lang_khach",
                displayName = "Đấu Lạp Lãng Khách",
                assetKey = AssetLoader.KEY_SKIN_LANG_KHACH,
                walkAssetKey = AssetLoader.KEY_SKIN_LANG_KHACH,
                displayType = VisualDisplayType.CHARACTER_ATTACHMENT,
                renderLayer = VisualRenderLayer.HERO_BODY,
                anchor = VisualAnchor.HERO_CENTER,
                gameplaySizePx = 83f,
                showcaseSizeDp = 178f,
                accentColor = Color(0xFFC084FC)
            )
            "skin_tu_kim" -> VisualObjectSpec(
                itemId = "skin_tu_kim",
                displayName = "Tử Kim Đạo Tôn",
                assetKey = AssetLoader.KEY_SKIN_TU_KIM,
                walkAssetKey = AssetLoader.KEY_SKIN_TU_KIM,
                displayType = VisualDisplayType.CHARACTER_ATTACHMENT,
                renderLayer = VisualRenderLayer.HERO_BODY,
                anchor = VisualAnchor.HERO_CENTER,
                gameplaySizePx = 83f,
                showcaseSizeDp = 178f,
                accentColor = Color(0xFFFFD700)
            )
            "skin_van_kiem" -> VisualObjectSpec(
                itemId = "skin_van_kiem",
                displayName = "Vạn Kiếm Tiên Đế",
                assetKey = AssetLoader.KEY_SKIN_VAN_KIEM,
                walkAssetKey = AssetLoader.KEY_SKIN_VAN_KIEM,
                displayType = VisualDisplayType.CHARACTER_ATTACHMENT,
                renderLayer = VisualRenderLayer.HERO_BODY,
                anchor = VisualAnchor.HERO_CENTER,
                gameplaySizePx = 84f,
                showcaseSizeDp = 182f,
                accentColor = Color(0xFFFF3855)
            )
            else -> VisualObjectSpec(
                itemId = "default_hero",
                displayName = "Kiếm Tu Sơ Tâm",
                assetKey = AssetLoader.KEY_HERO,
                walkAssetKey = AssetLoader.KEY_HERO_WALK,
                displayType = VisualDisplayType.CHARACTER_ATTACHMENT,
                renderLayer = VisualRenderLayer.HERO_BODY,
                anchor = VisualAnchor.HERO_CENTER,
                gameplaySizePx = 83f,
                showcaseSizeDp = 178f,
                accentColor = Color(0xFF34F5A4)
            )
        }
    }

    // -------------------------------------------------------------------------
    // 2. TỌA KỴ (5 MOUNTS — Rendered under/around Hero's feet in Gameplay & Showcase)
    // -------------------------------------------------------------------------
    fun mountSpec(tier: MountTier): VisualObjectSpec = when (tier) {
        MountTier.THANH_TRUC_PHI_KIEM -> VisualObjectSpec(
            itemId = "mount_1_sword",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_MOUNT_1,
            displayType = VisualDisplayType.MOUNT,
            renderLayer = VisualRenderLayer.MOUNT_UNDER,
            anchor = VisualAnchor.HERO_FEET,
            gameplaySizePx = 88f,
            showcaseSizeDp = 112f,
            offsetX = 0f,
            offsetY = 24f,
            idleAnim = VisualAnimationKind.GENTLE_FLOAT,
            moveAnim = VisualAnimationKind.GENTLE_FLOAT,
            accentColor = tier.color
        )
        MountTier.BACH_NGOC_LIEN_DAI -> VisualObjectSpec(
            itemId = "mount_2_lotus",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_MOUNT_2,
            displayType = VisualDisplayType.MOUNT,
            renderLayer = VisualRenderLayer.MOUNT_UNDER,
            anchor = VisualAnchor.HERO_FEET,
            gameplaySizePx = 92f,
            showcaseSizeDp = 120f,
            offsetX = 0f,
            offsetY = 26f,
            idleAnim = VisualAnimationKind.GENTLE_FLOAT,
            moveAnim = VisualAnimationKind.GENTLE_FLOAT,
            accentColor = tier.color
        )
        MountTier.THANH_LOAN -> VisualObjectSpec(
            itemId = "mount_3_phoenix",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_MOUNT_3,
            displayType = VisualDisplayType.MOUNT,
            renderLayer = VisualRenderLayer.MOUNT_UNDER,
            anchor = VisualAnchor.HERO_FEET,
            gameplaySizePx = 104f,
            showcaseSizeDp = 128f,
            offsetX = 0f,
            offsetY = 22f,
            idleAnim = VisualAnimationKind.WING_FLAP,
            moveAnim = VisualAnimationKind.WING_FLAP,
            accentColor = tier.color
        )
        MountTier.HOA_KY_LAN -> VisualObjectSpec(
            itemId = "mount_4_qilin",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_MOUNT_4,
            displayType = VisualDisplayType.MOUNT,
            renderLayer = VisualRenderLayer.MOUNT_UNDER,
            anchor = VisualAnchor.HERO_FEET,
            gameplaySizePx = 104f,
            showcaseSizeDp = 128f,
            offsetX = 0f,
            offsetY = 22f,
            idleAnim = VisualAnimationKind.PET_BOUND,
            moveAnim = VisualAnimationKind.PET_BOUND,
            accentColor = tier.color
        )
        MountTier.THAI_CO_THAN_LONG -> VisualObjectSpec(
            itemId = "mount_5_dragon",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_MOUNT_5,
            displayType = VisualDisplayType.MOUNT,
            renderLayer = VisualRenderLayer.MOUNT_UNDER,
            anchor = VisualAnchor.HERO_FEET,
            gameplaySizePx = 114f,
            showcaseSizeDp = 138f,
            offsetX = 0f,
            offsetY = 20f,
            idleAnim = VisualAnimationKind.GENTLE_FLOAT,
            moveAnim = VisualAnimationKind.WING_FLAP,
            accentColor = tier.color
        )
    }

    // -------------------------------------------------------------------------
    // 3. TIÊN DỰC & ĐẠO HOÀN (5 WINGS/HALOS — Attached behind Hero's back/head!)
    // -------------------------------------------------------------------------
    fun wingHaloSpec(tier: WingHaloTier): VisualObjectSpec = when (tier) {
        WingHaloTier.THANH_QUANG_HOAN -> VisualObjectSpec(
            itemId = "wing_1_thanh_quang",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_WING_1,
            displayType = VisualDisplayType.HALO,
            renderLayer = VisualRenderLayer.BACK_WING_OR_HALO,
            anchor = VisualAnchor.HERO_HEAD,
            gameplaySizePx = 88f,
            showcaseSizeDp = 186f,
            offsetX = 0f,
            offsetY = -14f,
            idleAnim = VisualAnimationKind.SLOW_SPIN,
            moveAnim = VisualAnimationKind.SLOW_SPIN,
            accentColor = tier.color
        )
        WingHaloTier.LINH_VU_TIEN_DUC -> VisualObjectSpec(
            itemId = "wing_2_linh_vu",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_WING_2,
            displayType = VisualDisplayType.BACK_WING,
            renderLayer = VisualRenderLayer.BACK_WING_OR_HALO,
            anchor = VisualAnchor.HERO_BACK,
            gameplaySizePx = 104f,
            showcaseSizeDp = 204f,
            offsetX = 0f,
            offsetY = -6f,
            idleAnim = VisualAnimationKind.WING_FLAP,
            moveAnim = VisualAnimationKind.WING_FLAP,
            accentColor = tier.color
        )
        WingHaloTier.TU_TIEU_DAO_HOAN -> VisualObjectSpec(
            itemId = "wing_3_tu_tieu",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_WING_3,
            displayType = VisualDisplayType.HALO,
            renderLayer = VisualRenderLayer.BACK_WING_OR_HALO,
            anchor = VisualAnchor.HERO_HEAD,
            gameplaySizePx = 96f,
            showcaseSizeDp = 194f,
            offsetX = 0f,
            offsetY = -14f,
            idleAnim = VisualAnimationKind.SLOW_SPIN,
            moveAnim = VisualAnimationKind.SLOW_SPIN,
            accentColor = tier.color
        )
        WingHaloTier.KIM_PHUONG_THAN_DUC -> VisualObjectSpec(
            itemId = "wing_4_kim_phuong",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_WING_4,
            displayType = VisualDisplayType.BACK_WING,
            renderLayer = VisualRenderLayer.BACK_WING_OR_HALO,
            anchor = VisualAnchor.HERO_BACK,
            gameplaySizePx = 114f,
            showcaseSizeDp = 216f,
            offsetX = 0f,
            offsetY = -6f,
            idleAnim = VisualAnimationKind.WING_FLAP,
            moveAnim = VisualAnimationKind.WING_FLAP,
            accentColor = tier.color
        )
        WingHaloTier.HONG_MONG_THAI_CUC_HOAN -> VisualObjectSpec(
            itemId = "wing_5_hong_mong",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_WING_5,
            displayType = VisualDisplayType.HALO,
            renderLayer = VisualRenderLayer.BACK_WING_OR_HALO,
            anchor = VisualAnchor.HERO_HEAD,
            gameplaySizePx = 108f,
            showcaseSizeDp = 208f,
            offsetX = 0f,
            offsetY = -14f,
            idleAnim = VisualAnimationKind.SLOW_SPIN,
            moveAnim = VisualAnimationKind.SLOW_SPIN,
            accentColor = tier.color
        )
    }

    // -------------------------------------------------------------------------
    // 4. LINH SỦNG (5 SPIRIT PETS — Distinct real sprites following Hero!)
    // -------------------------------------------------------------------------
    fun petSpec(tier: SpiritPetTier): VisualObjectSpec = when (tier) {
        SpiritPetTier.THANH_HO -> VisualObjectSpec(
            itemId = "pet_1_fox",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_PET_1,
            displayType = VisualDisplayType.FOLLOW_PET,
            renderLayer = VisualRenderLayer.FOLLOW_PET,
            anchor = VisualAnchor.FOLLOW_OFFSET,
            gameplaySizePx = 56f,
            showcaseSizeDp = 90f,
            idleAnim = VisualAnimationKind.PET_BOUND,
            moveAnim = VisualAnimationKind.PET_BOUND,
            accentColor = tier.color
        )
        SpiritPetTier.LINH_HAC -> VisualObjectSpec(
            itemId = "pet_2_crane",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_PET_2,
            displayType = VisualDisplayType.FOLLOW_PET,
            renderLayer = VisualRenderLayer.FOLLOW_PET,
            anchor = VisualAnchor.FOLLOW_OFFSET,
            gameplaySizePx = 60f,
            showcaseSizeDp = 94f,
            idleAnim = VisualAnimationKind.WING_FLAP,
            moveAnim = VisualAnimationKind.WING_FLAP,
            accentColor = tier.color
        )
        SpiritPetTier.BANG_PHUONG -> VisualObjectSpec(
            itemId = "pet_3_phoenix",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_PET_3,
            displayType = VisualDisplayType.FOLLOW_PET,
            renderLayer = VisualRenderLayer.FOLLOW_PET,
            anchor = VisualAnchor.FOLLOW_OFFSET,
            gameplaySizePx = 64f,
            showcaseSizeDp = 98f,
            idleAnim = VisualAnimationKind.WING_FLAP,
            moveAnim = VisualAnimationKind.WING_FLAP,
            accentColor = tier.color
        )
        SpiritPetTier.LOI_KY_LAN -> VisualObjectSpec(
            itemId = "pet_4_qilin",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_PET_4,
            displayType = VisualDisplayType.FOLLOW_PET,
            renderLayer = VisualRenderLayer.FOLLOW_PET,
            anchor = VisualAnchor.FOLLOW_OFFSET,
            gameplaySizePx = 64f,
            showcaseSizeDp = 98f,
            idleAnim = VisualAnimationKind.PET_BOUND,
            moveAnim = VisualAnimationKind.PET_BOUND,
            accentColor = tier.color
        )
        SpiritPetTier.HON_DON_LONG -> VisualObjectSpec(
            itemId = "pet_5_dragon",
            displayName = tier.displayName,
            assetKey = AssetLoader.KEY_PET_5,
            displayType = VisualDisplayType.FOLLOW_PET,
            renderLayer = VisualRenderLayer.FOLLOW_PET,
            anchor = VisualAnchor.FOLLOW_OFFSET,
            gameplaySizePx = 68f,
            showcaseSizeDp = 104f,
            idleAnim = VisualAnimationKind.GENTLE_FLOAT,
            moveAnim = VisualAnimationKind.GENTLE_FLOAT,
            accentColor = tier.color
        )
    }

    // -------------------------------------------------------------------------
    // 5. TIÊN THIÊN CHÍ BẢO (5 SUPREME ARTIFACTS — Orbiting Idle + Spectacle Active!)
    // -------------------------------------------------------------------------
    fun artifactSpec(id: SupremeArtifactId): VisualObjectSpec = when (id) {
        SupremeArtifactId.DONG_HOANG_CHUNG -> VisualObjectSpec(
            itemId = "art_dong_hoang_chung",
            displayName = id.displayName,
            assetKey = AssetLoader.KEY_ART_DONG_HOANG,
            displayType = VisualDisplayType.FLOATING_ARTIFACT,
            renderLayer = VisualRenderLayer.FLOATING_ARTIFACT,
            anchor = VisualAnchor.HERO_ORBIT,
            gameplaySizePx = 44f,
            showcaseSizeDp = 64f,
            offsetX = -38f,
            offsetY = -36f,
            idleAnim = VisualAnimationKind.ORBIT_HOVER,
            activeAnim = VisualAnimationKind.RING_SHAKE,
            accentColor = id.color,
            visibilityCondition = VisualVisibilityCondition.IDLE_AND_ACTIVE_SURGE
        )
        SupremeArtifactId.HIEN_VIEN_DINH -> VisualObjectSpec(
            itemId = "art_hien_vien_dinh",
            displayName = id.displayName,
            assetKey = AssetLoader.KEY_ART_HIEN_VIEN,
            displayType = VisualDisplayType.FLOATING_ARTIFACT,
            renderLayer = VisualRenderLayer.FLOATING_ARTIFACT,
            anchor = VisualAnchor.HERO_ORBIT,
            gameplaySizePx = 44f,
            showcaseSizeDp = 64f,
            offsetX = -38f,
            offsetY = -36f,
            idleAnim = VisualAnimationKind.ORBIT_HOVER,
            activeAnim = VisualAnimationKind.DIVINE_RISE,
            accentColor = id.color,
            visibilityCondition = VisualVisibilityCondition.IDLE_AND_ACTIVE_SURGE
        )
        SupremeArtifactId.TRU_TIEN_KIEM_TRAN -> VisualObjectSpec(
            itemId = "art_tru_tien_kiem",
            displayName = id.displayName,
            assetKey = AssetLoader.KEY_ART_TRU_TIEN,
            displayType = VisualDisplayType.ACTIVE_SUMMON,
            renderLayer = VisualRenderLayer.FLOATING_ARTIFACT,
            anchor = VisualAnchor.HERO_ORBIT,
            gameplaySizePx = 48f,
            showcaseSizeDp = 68f,
            offsetX = -38f,
            offsetY = -36f,
            idleAnim = VisualAnimationKind.ORBIT_HOVER,
            activeAnim = VisualAnimationKind.SLOW_SPIN,
            accentColor = id.color,
            visibilityCondition = VisualVisibilityCondition.IDLE_AND_ACTIVE_SURGE
        )
        SupremeArtifactId.HON_DON_CHAU -> VisualObjectSpec(
            itemId = "art_hon_don_chau",
            displayName = id.displayName,
            assetKey = AssetLoader.KEY_ART_HON_DON,
            displayType = VisualDisplayType.FLOATING_ARTIFACT,
            renderLayer = VisualRenderLayer.FLOATING_ARTIFACT,
            anchor = VisualAnchor.HERO_ORBIT,
            gameplaySizePx = 42f,
            showcaseSizeDp = 62f,
            offsetX = -38f,
            offsetY = -36f,
            idleAnim = VisualAnimationKind.ORBIT_HOVER,
            activeAnim = VisualAnimationKind.SLOW_SPIN,
            accentColor = id.color,
            visibilityCondition = VisualVisibilityCondition.IDLE_AND_ACTIVE_SURGE
        )
        SupremeArtifactId.THAI_CUC_DO -> VisualObjectSpec(
            itemId = "art_thai_cuc_do",
            displayName = id.displayName,
            assetKey = AssetLoader.KEY_ART_THAI_CUC,
            displayType = VisualDisplayType.ACTIVE_SUMMON,
            renderLayer = VisualRenderLayer.FLOATING_ARTIFACT,
            anchor = VisualAnchor.HERO_ORBIT,
            gameplaySizePx = 46f,
            showcaseSizeDp = 66f,
            offsetX = -38f,
            offsetY = -36f,
            idleAnim = VisualAnimationKind.ORBIT_HOVER,
            activeAnim = VisualAnimationKind.SLOW_SPIN,
            accentColor = id.color,
            visibilityCondition = VisualVisibilityCondition.IDLE_AND_ACTIVE_SURGE
        )
    }

    // -------------------------------------------------------------------------
    // 6. PHÁP TƯỚNG THIÊN ĐỊA (4 GIANT DEITY AVATARS — Towering behind Hero!)
    // -------------------------------------------------------------------------
    fun dharmaSpec(id: DharmaFormId): VisualObjectSpec = when (id) {
        DharmaFormId.KIEM_TIEN_PHAP_TUONG -> VisualObjectSpec(
            itemId = "dharma_1_kiem_tien",
            displayName = id.displayName,
            assetKey = AssetLoader.KEY_DHARMA_1,
            displayType = VisualDisplayType.TRANSFORMATION,
            renderLayer = VisualRenderLayer.TRANSFORMATION,
            anchor = VisualAnchor.HERO_BACK,
            gameplaySizePx = 235f,
            showcaseSizeDp = 248f,
            offsetX = 0f,
            offsetY = -44f,
            idleAnim = VisualAnimationKind.DIVINE_RISE,
            activeAnim = VisualAnimationKind.DIVINE_RISE,
            accentColor = id.color,
            visibilityCondition = VisualVisibilityCondition.ONLY_WHEN_ACTIVE
        )
        DharmaFormId.KIM_THAN_PHAP_TUONG -> VisualObjectSpec(
            itemId = "dharma_2_kim_than",
            displayName = id.displayName,
            assetKey = AssetLoader.KEY_DHARMA_2,
            displayType = VisualDisplayType.TRANSFORMATION,
            renderLayer = VisualRenderLayer.TRANSFORMATION,
            anchor = VisualAnchor.HERO_BACK,
            gameplaySizePx = 245f,
            showcaseSizeDp = 252f,
            offsetX = 0f,
            offsetY = -46f,
            idleAnim = VisualAnimationKind.DIVINE_RISE,
            activeAnim = VisualAnimationKind.DIVINE_RISE,
            accentColor = id.color,
            visibilityCondition = VisualVisibilityCondition.ONLY_WHEN_ACTIVE
        )
        DharmaFormId.THIEN_LOI_PHAP_TUONG -> VisualObjectSpec(
            itemId = "dharma_3_thien_loi",
            displayName = id.displayName,
            assetKey = AssetLoader.KEY_DHARMA_3,
            displayType = VisualDisplayType.TRANSFORMATION,
            renderLayer = VisualRenderLayer.TRANSFORMATION,
            anchor = VisualAnchor.HERO_BACK,
            gameplaySizePx = 245f,
            showcaseSizeDp = 252f,
            offsetX = 0f,
            offsetY = -46f,
            idleAnim = VisualAnimationKind.DIVINE_RISE,
            activeAnim = VisualAnimationKind.DIVINE_RISE,
            accentColor = id.color,
            visibilityCondition = VisualVisibilityCondition.ONLY_WHEN_ACTIVE
        )
        DharmaFormId.HONG_MONG_PHAP_TUONG -> VisualObjectSpec(
            itemId = "dharma_4_hong_mong",
            displayName = id.displayName,
            assetKey = AssetLoader.KEY_DHARMA_4,
            displayType = VisualDisplayType.TRANSFORMATION,
            renderLayer = VisualRenderLayer.TRANSFORMATION,
            anchor = VisualAnchor.HERO_BACK,
            gameplaySizePx = 258f,
            showcaseSizeDp = 262f,
            offsetX = 0f,
            offsetY = -48f,
            idleAnim = VisualAnimationKind.DIVINE_RISE,
            activeAnim = VisualAnimationKind.DIVINE_RISE,
            accentColor = id.color,
            visibilityCondition = VisualVisibilityCondition.ONLY_WHEN_ACTIVE
        )
    }

    fun resolveLoadout(
        equippedCosmeticId: String?,
        unlockedCosmetics: Set<String>,
        mountTier: MountTier,
        wingHaloTier: WingHaloTier,
        spiritPetTier: SpiritPetTier,
        equippedArtifact: SupremeArtifactId,
        equippedDharma: DharmaFormId
    ): ResolvedVisualLoadout = ResolvedVisualLoadout(
        skin = skinSpec(equippedCosmeticId, unlockedCosmetics),
        mount = mountSpec(mountTier),
        wingOrHalo = wingHaloSpec(wingHaloTier),
        spiritPet = petSpec(spiritPetTier),
        artifact = artifactSpec(equippedArtifact),
        dharma = dharmaSpec(equippedDharma)
    )
}
