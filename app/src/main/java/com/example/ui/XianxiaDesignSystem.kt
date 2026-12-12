package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.assets.AssetLoader
import com.example.game.assets.CachedAssetImage
import com.example.game.core.SaveProfile
import com.example.game.cultivation.TuViRealmInfo
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.ItemQuality
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// =============================================================================
// XIANXIA VISUAL-FIRST DESIGN SYSTEM (MMORPG Palette, 7-Tier Artifact Frames,
// Celestial Realm Crests, Cosmetic Skins & Real Earned Daoist Titles)
// =============================================================================

object XianxiaPalette {
    val Gold = Color(0xFFF5C84B)
    val GoldDeep = Color(0xFFB8860B)
    val Obsidian = Color(0xFF0A0910)
    val ObsidianCard = Color(0xE614111D)
    val Jade = Color(0xFF34E5A4)
    val Azure = Color(0xFF38BDF8)
    val MysticPurple = Color(0xFFC084FC)
    val Crimson = Color(0xFFFF3855)
    val FlameOrange = Color(0xFFFF8C2E)
    val Silver = Color(0xFFE6EEFA)
    val Muted = Color(0xFF9CA3B8)
}

/**
 * Authentic 7-Tier Xianxia Artifact Quality Styling (Section 4.2):
 * Phàm Khí (Trắng) -> Linh Khí (Xanh lục) -> Bảo Khí (Xanh lam) -> Pháp Khí (Tím)
 * -> Tiên Khí (Cam) -> Thần Khí (Đỏ) -> Hồng Mông Chí Bảo (Vàng kim phát sáng).
 */
enum class XianxiaQualityTier(
    val rankIndex: Int,
    val displayName: String,
    val primaryColor: Color,
    val glowColor: Color,
    val bgTop: Color,
    val bgBottom: Color,
    val ornamentLevel: Int // 0=simple, 1=corners, 2=double-border, 3=radiant-animated
) {
    PHAM_KHI(0, "Phàm Khí", Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF1F222A), Color(0xFF121318), 0),
    LINH_KHI(1, "Linh Khí", Color(0xFF4ADE80), Color(0xFF22C55E), Color(0xFF13261E), Color(0xFF0D1714), 1),
    BAO_KHI(2, "Bảo Khí", Color(0xFF38BDF8), Color(0xFF0EA5E9), Color(0xFF112333), Color(0xFF0C1520), 1),
    PHAP_KHI(3, "Pháp Khí", Color(0xFFC084FC), Color(0xFFA855F7), Color(0xFF231633), Color(0xFF130E1D), 2),
    TIEN_KHI(4, "Tiên Khí", Color(0xFFFF8C2E), Color(0xFFFF6B1A), Color(0xFF301C10), Color(0xFF19100C), 2),
    THAN_KHI(5, "Thần Khí", Color(0xFFFF3355), Color(0xFFFF1744), Color(0xFF33111A), Color(0xFF1B0B10), 3),
    HONG_MONG(6, "Hồng Mông Chí Bảo", Color(0xFFFFD700), Color(0xFFFFF099), Color(0xFF36290B), Color(0xFF1A1408), 3);

    companion object {
        fun from(quality: ItemQuality, enhanceLevel: Int = 0): XianxiaQualityTier = when {
            quality == ItemQuality.MYTHIC && enhanceLevel >= 9 -> HONG_MONG
            quality == ItemQuality.MYTHIC -> THAN_KHI
            quality == ItemQuality.LEGENDARY -> TIEN_KHI
            quality == ItemQuality.EPIC -> PHAP_KHI
            quality == ItemQuality.RARE -> BAO_KHI
            quality == ItemQuality.UNCOMMON -> LINH_KHI
            else -> PHAM_KHI
        }
    }
}

/**
 * Six Showcase Backdrops for Character Showcase & Photo Capture (Section 4.1).
 */
enum class ShowcaseBackdrop(
    val displayName: String,
    val preferredAssetKey: String,
    val fallbackAssetKey: String,
    val topTint: Color,
    val bottomTint: Color,
    val accentColor: Color
) {
    TIEN_SON("Đỉnh Núi Tiên Giới", AssetLoader.KEY_BG_TIEN_SON, AssetLoader.KEY_MENU_BG, Color(0x88101A2B), Color(0xCC090B14), Color(0xFF38BDF8)),
    VAN_CUNG("Cung Điện Trên Mây", AssetLoader.KEY_BG_VAN_CUNG, AssetLoader.KEY_DUNGEON_4_BG, Color(0x78142038), Color(0xCC0A101E), Color(0xFFE0F2FE)),
    CO_TRAN_PHAP("Trận Pháp Cổ Xưa", AssetLoader.KEY_BG_CO_TRAN_PHAP, AssetLoader.KEY_DUNGEON_1_BG, Color(0x801A141E), Color(0xD00B0910), Color(0xFFF5C84B)),
    HO_SEN_TRANG("Hồ Sen Ánh Trăng", AssetLoader.KEY_BG_HO_SEN_TRANG, AssetLoader.KEY_DUNGEON_2_BG, Color(0x7A0C241E), Color(0xD0081412), Color(0xFF34E5A4)),
    HONG_MONG("Không Gian Hồng Mông", AssetLoader.KEY_BG_HONG_MONG, AssetLoader.KEY_DUNGEON_5_BG, Color(0x7A220F38), Color(0xD40C0818), Color(0xFFC084FC)),
    THIEN_CUNG_KIM("Thiên Cung Vàng Kim", AssetLoader.KEY_BG_THIEN_CUNG_KIM, AssetLoader.KEY_DUNGEON_3_BG, Color(0x80331A0A), Color(0xD4140B08), Color(0xFFFFD700));

    /** Backward-compatible resolved key: uses custom backdrop PNG if present, else existing dungeon/menu art! */
    val assetKey: String
        get() = AssetLoader.resolveKeyOrFallback(preferredAssetKey, fallbackAssetKey)
}

/**
 * Maps Mounts, Wings, Pets, Artifacts, Dharmas, Spirit Roots, and Cultivation supplies to their
 * dedicated optional PNGs in `public/assets/...`, falling back cleanly to bundled art if absent.
 */
object XianxiaExpansionArtResolver {
    fun mountKey(tier: Int): String = AssetLoader.resolveKeyOrFallback(
        when (tier) {
            1 -> AssetLoader.KEY_MOUNT_1
            2 -> AssetLoader.KEY_MOUNT_2
            3 -> AssetLoader.KEY_MOUNT_3
            4 -> AssetLoader.KEY_MOUNT_4
            else -> AssetLoader.KEY_MOUNT_5
        },
        AssetLoader.KEY_PS_SPEED
    )

    fun wingKey(tier: Int): String = AssetLoader.resolveKeyOrFallback(
        when (tier) {
            1 -> AssetLoader.KEY_WING_1
            2 -> AssetLoader.KEY_WING_2
            3 -> AssetLoader.KEY_WING_3
            4 -> AssetLoader.KEY_WING_4
            else -> AssetLoader.KEY_WING_5
        },
        AssetLoader.KEY_PS_AREA
    )

    fun petKey(tier: Int): String = AssetLoader.resolveKeyOrFallback(
        when (tier) {
            1 -> AssetLoader.KEY_PET_1
            2 -> AssetLoader.KEY_PET_2
            3 -> AssetLoader.KEY_PET_3
            4 -> AssetLoader.KEY_PET_4
            else -> AssetLoader.KEY_PET_5
        },
        AssetLoader.KEY_PS_CRIT
    )

    fun artifactKey(id: com.example.game.cultivation.SupremeArtifactId): String = AssetLoader.resolveKeyOrFallback(
        when (id) {
            com.example.game.cultivation.SupremeArtifactId.DONG_HOANG_CHUNG -> AssetLoader.KEY_ART_DONG_HOANG
            com.example.game.cultivation.SupremeArtifactId.HIEN_VIEN_DINH -> AssetLoader.KEY_ART_HIEN_VIEN
            com.example.game.cultivation.SupremeArtifactId.TRU_TIEN_KIEM_TRAN -> AssetLoader.KEY_ART_TRU_TIEN
            com.example.game.cultivation.SupremeArtifactId.HON_DON_CHAU -> AssetLoader.KEY_ART_HON_DON
            com.example.game.cultivation.SupremeArtifactId.THAI_CUC_DO -> AssetLoader.KEY_ART_THAI_CUC
        },
        AssetLoader.KEY_CHEST_OPEN
    )

    fun dharmaKey(id: com.example.game.cultivation.DharmaFormId): String = AssetLoader.resolveKeyOrFallback(
        when (id) {
            com.example.game.cultivation.DharmaFormId.KIEM_TIEN_PHAP_TUONG -> AssetLoader.KEY_DHARMA_1
            com.example.game.cultivation.DharmaFormId.KIM_THAN_PHAP_TUONG -> AssetLoader.KEY_DHARMA_2
            com.example.game.cultivation.DharmaFormId.THIEN_LOI_PHAP_TUONG -> AssetLoader.KEY_DHARMA_3
            com.example.game.cultivation.DharmaFormId.HONG_MONG_PHAP_TUONG -> AssetLoader.KEY_DHARMA_4
        },
        AssetLoader.KEY_PS_DAMAGE
    )

    fun rootKey(id: com.example.game.cultivation.SpiritRootId, fallbackWeaponKey: String): String = AssetLoader.resolveKeyOrFallback(
        when (id) {
            com.example.game.cultivation.SpiritRootId.KIM -> AssetLoader.KEY_ROOT_KIM
            com.example.game.cultivation.SpiritRootId.MOC -> AssetLoader.KEY_ROOT_MOC
            com.example.game.cultivation.SpiritRootId.THUY -> AssetLoader.KEY_ROOT_THUY
            com.example.game.cultivation.SpiritRootId.HOA -> AssetLoader.KEY_ROOT_HOA
            com.example.game.cultivation.SpiritRootId.THO -> AssetLoader.KEY_ROOT_THO
            com.example.game.cultivation.SpiritRootId.PHONG -> AssetLoader.KEY_ROOT_PHONG
            com.example.game.cultivation.SpiritRootId.LOI -> AssetLoader.KEY_ROOT_LOI
            com.example.game.cultivation.SpiritRootId.BANG -> AssetLoader.KEY_ROOT_BANG
        },
        fallbackWeaponKey
    )

    fun linhDanKey(): String = AssetLoader.resolveKeyOrFallback(AssetLoader.KEY_ITEM_LINH_DAN, AssetLoader.KEY_POTION_HP)
    fun tienTinhKey(): String = AssetLoader.resolveKeyOrFallback(AssetLoader.KEY_ITEM_TIEN_TINH, AssetLoader.KEY_MAT_DIVINE_CRYSTAL)
    fun linhThaoKey(): String = AssetLoader.resolveKeyOrFallback(AssetLoader.KEY_ITEM_LINH_THAO, AssetLoader.KEY_PS_REGEN)
    fun tienLucKey(): String = AssetLoader.resolveKeyOrFallback(AssetLoader.KEY_ITEM_TIEN_LUC, AssetLoader.KEY_MAGNET)
    fun gearShardKey(): String = AssetLoader.resolveKeyOrFallback(AssetLoader.KEY_ITEM_GEAR_SHARD, AssetLoader.KEY_CHEST_CLOSED)
}

/**
 * Clean vector silhouettes for the 6 Equipment Slots when empty (Sword, Robe, Belt, Boots, Ring, Jade Pendant).
 * Subtle contrast so empty slots stay unmistakable without competing with real equipped artifacts.
 */
@Composable
fun EquipmentSlotSilhouette(
    slot: EquipmentSlot,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val stroke = Stroke(width = (w * 0.085f).coerceAtLeast(1.4f))

        when (slot) {
            EquipmentSlot.WEAPON -> {
                // Diagonal Xianxia Flying Sword silhouette
                val blade = Path().apply {
                    moveTo(w * 0.84f, h * 0.14f)
                    lineTo(w * 0.66f, h * 0.18f)
                    lineTo(w * 0.30f, h * 0.58f)
                    lineTo(w * 0.42f, h * 0.70f)
                    lineTo(w * 0.80f, h * 0.32f)
                    close()
                }
                drawPath(blade, tint)
                drawLine(tint, Offset(w * 0.24f, h * 0.52f), Offset(w * 0.48f, h * 0.76f), strokeWidth = w * 0.11f)
                drawLine(tint, Offset(w * 0.32f, h * 0.68f), Offset(w * 0.18f, h * 0.84f), strokeWidth = w * 0.10f)
            }
            EquipmentSlot.SPIRIT_TALISMAN -> {
                // Tiên Y / Immortal Robe silhouette
                val robe = Path().apply {
                    moveTo(w * 0.36f, h * 0.14f)
                    lineTo(w * 0.64f, h * 0.14f)
                    lineTo(w * 0.90f, h * 0.36f)
                    lineTo(w * 0.76f, h * 0.52f)
                    lineTo(w * 0.68f, h * 0.44f)
                    lineTo(w * 0.74f, h * 0.88f)
                    lineTo(w * 0.26f, h * 0.88f)
                    lineTo(w * 0.32f, h * 0.44f)
                    lineTo(w * 0.24f, h * 0.52f)
                    lineTo(w * 0.10f, h * 0.36f)
                    close()
                }
                drawPath(robe, tint)
            }
            EquipmentSlot.BRACELET -> {
                // Càn Khôn Đái (Waist Sash / Belt with central jade buckle)
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.10f, h * 0.36f),
                    size = Size(w * 0.80f, h * 0.26f),
                    cornerRadius = CornerRadius(h * 0.10f, h * 0.10f)
                )
                drawCircle(Color(0xFF14111E), radius = h * 0.17f, center = Offset(cx, cy))
                drawCircle(tint, radius = h * 0.17f, center = Offset(cx, cy), style = stroke)
            }
            EquipmentSlot.RING_RIGHT -> {
                // Ngự Phong Hài (Cloud Boot silhouette)
                val boot = Path().apply {
                    moveTo(w * 0.34f, h * 0.16f)
                    lineTo(w * 0.58f, h * 0.16f)
                    lineTo(w * 0.58f, h * 0.56f)
                    lineTo(w * 0.86f, h * 0.64f)
                    lineTo(w * 0.86f, h * 0.82f)
                    lineTo(w * 0.22f, h * 0.82f)
                    lineTo(w * 0.28f, h * 0.54f)
                    close()
                }
                drawPath(boot, tint)
            }
            EquipmentSlot.RING_LEFT -> {
                // Tụ Linh Giới (Spirit Ring with top gem)
                drawCircle(tint, radius = w * 0.28f, center = Offset(cx, h * 0.58f), style = Stroke(width = w * 0.12f))
                val gem = Path().apply {
                    moveTo(cx, h * 0.12f)
                    lineTo(cx + w * 0.16f, h * 0.26f)
                    lineTo(cx, h * 0.38f)
                    lineTo(cx - w * 0.16f, h * 0.26f)
                    close()
                }
                drawPath(gem, tint)
            }
            EquipmentSlot.JADE_PENDANT -> {
                // Hộ Hồn Ngọc (Circular Jade Bi-Disc Pendant + tassel)
                drawCircle(tint, radius = w * 0.28f, center = Offset(cx, h * 0.44f), style = Stroke(width = w * 0.14f))
                drawLine(tint, Offset(cx, h * 0.72f), Offset(cx, h * 0.90f), strokeWidth = w * 0.08f)
                drawLine(tint, Offset(cx - w * 0.08f, h * 0.74f), Offset(cx - w * 0.12f, h * 0.88f), strokeWidth = w * 0.05f)
                drawLine(tint, Offset(cx + w * 0.08f, h * 0.74f), Offset(cx + w * 0.12f, h * 0.88f), strokeWidth = w * 0.05f)
            }
        }
    }
}

/**
 * Maps real SaveProfile cosmetic IDs (from ShopManager) to real AssetLoader hero skins.
 */
data class HeroSkinSpec(
    val cosmeticId: String?,
    val displayName: String,
    val assetKey: String,
    val quality: ItemQuality
)

object HeroCosmeticRegistry {
    val allSkins: List<HeroSkinSpec> = listOf(
        HeroSkinSpec(null, "Kiếm Tu Sơ Tâm", AssetLoader.KEY_HERO, ItemQuality.COMMON),
        HeroSkinSpec("skin_thanh_y", "Thanh Y Kiếm Khách", AssetLoader.KEY_SKIN_THANH_Y, ItemQuality.RARE),
        HeroSkinSpec("skin_lang_khach", "Đấu Lạp Lãng Khách", AssetLoader.KEY_SKIN_LANG_KHACH, ItemQuality.EPIC),
        HeroSkinSpec("kim_long_robe", "Kim Long Chí Tôn", AssetLoader.KEY_HERO_KIM_LONG, ItemQuality.LEGENDARY),
        HeroSkinSpec("skin_tu_kim", "Tử Kim Đạo Tôn", AssetLoader.KEY_SKIN_TU_KIM, ItemQuality.LEGENDARY),
        HeroSkinSpec("skin_van_kiem", "Vạn Kiếm Tiên Đế", AssetLoader.KEY_SKIN_VAN_KIEM, ItemQuality.MYTHIC)
    )

    fun resolveActiveSkin(profile: SaveProfile): HeroSkinSpec {
        val equipped = profile.equippedCosmeticId
        return allSkins.firstOrNull { it.cosmeticId == equipped && (equipped == null || equipped in profile.unlockedCosmetics) }
            ?: allSkins.first()
    }

    fun ownedSkins(profile: SaveProfile): List<HeroSkinSpec> =
        allSkins.filter { it.cosmeticId == null || it.cosmeticId in profile.unlockedCosmetics }
}

/**
 * Real Daoist Titles derived strictly from actual SaveProfile achievements & Tu Vi progress (zero fake titles!).
 */
data class DaoistTitle(
    val id: String,
    val title: String,
    val accent: Color
)

object DaoistTitleResolver {
    fun resolveBestTitle(profile: SaveProfile): DaoistTitle {
        val ach = profile.unlockedAchievements
        val tv = profile.tuViLevel
        return when {
            tv >= 100 -> DaoistTitle("hong_mong_dao_ton", "Hồng Mông Đạo Tôn", Color(0xFF00F0FF))
            tv >= 60 -> DaoistTitle("van_co_tien_de", "Vạn Cổ Tiên Đế", Color(0xFFFFD700))
            tv >= 32 -> DaoistTitle("cuu_thien_than_quan", "Cửu Thiên Thần Quân", Color(0xFFFF6B35))
            "evo_lv5" in ach && "boss_slayer" in ach -> DaoistTitle("kiem_dao_chi_ton", "Kiếm Đạo Chí Tôn", Color(0xFFFFD700))
            "boss_slayer" in ach -> DaoistTitle("tram_yeu_chan_quan", "Trảm Yêu Chân Quân", Color(0xFFFF3855))
            "evo_lv5" in ach -> DaoistTitle("than_binh_kiem_chu", "Thần Binh Kiếm Chủ", Color(0xFFC084FC))
            "survivor_180" in ach -> DaoistTitle("bat_tu_kim_than", "Bất Tử Kim Thân", Color(0xFF34E5A4))
            "slayer_100" in ach -> DaoistTitle("do_ma_kiem_tien", "Đồ Ma Kiếm Tiên", Color(0xFF38BDF8))
            "first_blood" in ach -> DaoistTitle("thien_menh_tu_si", "Thiên Mệnh Tu Sĩ", Color(0xFF4ADE80))
            else -> DaoistTitle("thanh_van_de_tu", "Thanh Vân Đệ Tử", Color(0xFFE2E8F0))
        }
    }

    fun xianxiaSlotName(slot: EquipmentSlot): String = when (slot) {
        EquipmentSlot.WEAPON -> "Bản Mệnh Khí"
        EquipmentSlot.JADE_PENDANT -> "Hộ Hồn Ngọc"
        EquipmentSlot.RING_LEFT -> "Tụ Linh Giới"
        EquipmentSlot.RING_RIGHT -> "Ngự Phong Hài"
        EquipmentSlot.SPIRIT_TALISMAN -> "Tiên Y / Linh Phù"
        EquipmentSlot.BRACELET -> "Càn Khôn Đái"
    }

    /** Crisp 1-2 word non-truncating Vietnamese labels for empty equipment slots. */
    fun shortSlotLabel(slot: EquipmentSlot): String = when (slot) {
        EquipmentSlot.WEAPON -> "Kiếm"
        EquipmentSlot.SPIRIT_TALISMAN -> "Tiên Y"
        EquipmentSlot.BRACELET -> "Đai"
        EquipmentSlot.RING_RIGHT -> "Giày"
        EquipmentSlot.RING_LEFT -> "Nhẫn"
        EquipmentSlot.JADE_PENDANT -> "Ngọc"
    }
}

/**
 * Ornate 7-tier Xianxia Artifact Slot Frame (Section 4.2 & 6):
 * Visual-first: renders ornate corners, double rim for Pháp/Tiên/Thần/Hồng Mông, subtle radiance,
 * crisp real icon, and minimal badge (+enhance or count).
 */
@Composable
fun XianxiaItemFrame(
    tier: XianxiaQualityTier,
    assetKey: String?,
    fallbackLabel: String,
    size: Dp = 64.dp,
    badgeTopRight: String? = null,
    badgeBottomLeft: String? = null,
    selected: Boolean = false,
    showEmptyGlow: Boolean = false,
    animateHighTier: Boolean = true,
    emptySlotType: EquipmentSlot? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val pulse = if (animateHighTier && tier.ornamentLevel >= 3) {
        val tr = rememberInfiniteTransition(label = "frame_pulse")
        tr.animateFloat(
            initialValue = 0.65f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
            label = "p"
        ).value
    } else 0.85f

    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (assetKey != null) listOf(tier.bgTop, tier.bgBottom)
                    else listOf(Color(0xBB161322), Color(0xCC0D0B14))
                )
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        // Ornate Xianxia frame & corner filigree canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val col = if (assetKey != null || showEmptyGlow) tier.primaryColor else Color(0xFF433C54)

            if (assetKey != null && tier.ornamentLevel >= 2) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tier.glowColor.copy(alpha = 0.28f * pulse), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.5f),
                        radius = w * 0.62f
                    )
                )
            }

            // Outer rim
            drawRoundRect(
                color = if (selected) XianxiaPalette.Gold else col.copy(alpha = if (assetKey != null) 0.92f * pulse else 0.45f),
                topLeft = Offset(1.5f, 1.5f),
                size = Size(w - 3f, h - 3f),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(width = if (selected) 2.8.dp.toPx() else if (tier.ornamentLevel >= 2) 2.dp.toPx() else 1.3.dp.toPx())
            )

            // Inner double border for Pháp Khí / Tiên Khí / Thần Khí / Hồng Mông
            if (assetKey != null && tier.ornamentLevel >= 2) {
                drawRoundRect(
                    color = tier.glowColor.copy(alpha = 0.42f * pulse),
                    topLeft = Offset(5.dp.toPx(), 5.dp.toPx()),
                    size = Size(w - 10.dp.toPx(), h - 10.dp.toPx()),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Corner Daoist accents for Linh Khí+
            if (assetKey != null && tier.ornamentLevel >= 1) {
                val cLen = 7.dp.toPx()
                val pad = 3.dp.toPx()
                val cCol = tier.glowColor.copy(alpha = 0.9f * pulse)
                val sw = 2.dp.toPx()
                // Top-left & Top-right & Bottom-left & Bottom-right brackets
                drawLine(cCol, Offset(pad, pad + cLen), Offset(pad, pad), sw)
                drawLine(cCol, Offset(pad, pad), Offset(pad + cLen, pad), sw)
                drawLine(cCol, Offset(w - pad - cLen, pad), Offset(w - pad, pad), sw)
                drawLine(cCol, Offset(w - pad, pad), Offset(w - pad, pad + cLen), sw)
                drawLine(cCol, Offset(pad, h - pad - cLen), Offset(pad, h - pad), sw)
                drawLine(cCol, Offset(pad, h - pad), Offset(pad + cLen, h - pad), sw)
                drawLine(cCol, Offset(w - pad - cLen, h - pad), Offset(w - pad, h - pad), sw)
                drawLine(cCol, Offset(w - pad, h - pad), Offset(w - pad, h - pad - cLen), sw)
            }
        }

        if (assetKey != null) {
            CachedAssetImage(
                assetKey = assetKey,
                contentDescription = fallbackLabel,
                fallbackColor = tier.primaryColor,
                fallbackLabel = fallbackLabel.take(2),
                modifier = Modifier.size(size * 0.72f)
            )
        } else if (emptySlotType != null) {
            // Subtle translucent equipment silhouette + crisp short non-truncated label
            androidx.compose.foundation.layout.Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().padding(vertical = 4.dp, horizontal = 2.dp)
            ) {
                EquipmentSlotSilhouette(
                    slot = emptySlotType,
                    tint = Color(0xFF9EA6BE).copy(alpha = 0.50f),
                    modifier = Modifier.size(size * 0.44f)
                )
                Text(
                    text = DaoistTitleResolver.shortSlotLabel(emptySlotType),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold),
                    color = Color(0xFFB5BCD2).copy(alpha = 0.72f),
                    maxLines = 1,
                    softWrap = false
                )
            }
        } else {
            Text(
                text = fallbackLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = XianxiaPalette.Muted.copy(alpha = 0.72f),
                maxLines = 1,
                softWrap = false
            )
        }

        if (!badgeTopRight.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xDD100C18),
                border = BorderStroke(0.9.dp, tier.primaryColor.copy(alpha = 0.85f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
            ) {
                Text(
                    text = badgeTopRight,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                    color = tier.glowColor,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }

        if (!badgeBottomLeft.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color(0xDD0B0912),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(3.dp)
            ) {
                Text(
                    text = badgeBottomLeft,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                    color = XianxiaPalette.Silver,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

/**
 * Visual-first Currency Pill using real PNG assets (`currency_linh_thach`, `currency_tien_ngoc`, etc.)
 * instead of generic unicode emoji!
 */
@Composable
fun XianxiaAssetPill(
    assetKey: String,
    valueText: String,
    accent: Color,
    fallbackCode: String = "★",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Color(0xDD14101D),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.60f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            CachedAssetImage(
                assetKey = assetKey,
                contentDescription = null,
                fallbackColor = accent,
                fallbackLabel = fallbackCode,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
                color = accent,
                maxLines = 1
            )
        }
    }
}

/**
 * Celestial Daoist Realm Crest (distinct emblem for each of the 40 Major Realms).
 */
@Composable
fun XianxiaRealmCrest(
    realm: TuViRealmInfo,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val r = this.size.minDimension * 0.45f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(realm.primaryColor.copy(alpha = 0.36f), Color(0xFF120E1A))
                ),
                radius = r,
                center = c
            )
            drawCircle(realm.primaryColor, radius = r, center = c, style = Stroke(width = 2.dp.toPx()))
            // 8-point celestial Bagua / Lotus petals
            val petals = 4 + (realm.epoch.index.coerceIn(1, 10) / 2)
            for (i in 0 until petals) {
                val a = i * (2f * PI.toFloat() / petals)
                val p1 = Offset(c.x + cos(a) * r * 0.52f, c.y + sin(a) * r * 0.52f)
                val p2 = Offset(c.x + cos(a) * r * 0.96f, c.y + sin(a) * r * 0.96f)
                drawLine(realm.secondaryColor.copy(alpha = 0.85f), p1, p2, strokeWidth = 1.6.dp.toPx())
            }
            // Inner diamond seal
            val d = r * 0.46f
            val path = Path().apply {
                moveTo(c.x, c.y - d)
                lineTo(c.x + d, c.y)
                lineTo(c.x, c.y + d)
                lineTo(c.x - d, c.y)
                close()
            }
            drawPath(path, realm.primaryColor.copy(alpha = 0.28f))
            drawPath(path, realm.primaryColor, style = Stroke(width = 1.4.dp.toPx()))
        }
        Text(
            text = "${realm.majorRealmIndex}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.ExtraBold),
            color = XianxiaPalette.Silver
        )
    }
}

/**
 * Rotating Celestial Formation (Trận Pháp) drawn behind Hero on Character Showcase.
 */
@Composable
fun CelestialFormationHalo(
    primaryColor: Color,
    secondaryColor: Color,
    animate: Boolean = true,
    modifier: Modifier = Modifier
) {
    val angle = if (animate) {
        val tr = rememberInfiniteTransition(label = "halo_rot")
        tr.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
            label = "deg"
        ).value
    } else 22f

    Canvas(modifier = modifier) {
        val c = Offset(size.width * 0.5f, size.height * 0.5f)
        val r = size.minDimension * 0.46f

        // Soft ambient celestial core glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = 0.28f), secondaryColor.copy(alpha = 0.10f), Color.Transparent),
                center = c,
                radius = r * 1.15f
            ),
            radius = r * 1.15f,
            center = c
        )

        // Outer rotating Bagua ring
        rotate(angle, pivot = c) {
            drawCircle(primaryColor.copy(alpha = 0.65f), radius = r, center = c, style = Stroke(width = 2.dp.toPx()))
            drawCircle(secondaryColor.copy(alpha = 0.40f), radius = r * 0.84f, center = c, style = Stroke(width = 1.2.dp.toPx()))
            for (i in 0 until 8) {
                val rad = i * (PI.toFloat() / 4f)
                val p1 = Offset(c.x + cos(rad) * r * 0.84f, c.y + sin(rad) * r * 0.84f)
                val p2 = Offset(c.x + cos(rad) * r * 1.03f, c.y + sin(rad) * r * 1.03f)
                drawLine(primaryColor.copy(alpha = 0.8f), p1, p2, strokeWidth = 2.dp.toPx())
                drawCircle(XianxiaPalette.Gold.copy(alpha = 0.85f), radius = 2.6.dp.toPx(), center = p2)
            }
        }

        // Counter-rotating inner hexagram star
        rotate(-angle * 0.7f, pivot = c) {
            for (tri in 0..1) {
                val baseOff = tri * (PI.toFloat() / 3f)
                val p = Path()
                for (k in 0..2) {
                    val rad = baseOff + k * (2f * PI.toFloat() / 3f)
                    val pt = Offset(c.x + cos(rad) * r * 0.74f, c.y + sin(rad) * r * 0.74f)
                    if (k == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
                }
                p.close()
                drawPath(p, secondaryColor.copy(alpha = 0.45f), style = Stroke(width = 1.3.dp.toPx()))
            }
        }
    }
}
