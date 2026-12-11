package com.example.game.data

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.sin

/**
 * 5 World Tiers (Ngũ Giới) governing the 40 Major Realms (Lv 1..400)
 * plus Tier 5 Infinite Realm (Lv 401 -> ∞).
 */
enum class WorldTier(
    val tierNumber: Int,
    val title: String,
    val levelRangeLabel: String,
    val auraSummary: String,
    val badgeColor: Color
) {
    PHAM_GIOI(
        1,
        "Tầng 1: Phàm Giới – Nhập Đạo",
        "Lv 1 – 100",
        "Trắng → Xanh lá → Xanh dương → Tím",
        Color(0xFFA855F7)
    ),
    TIEN_GIOI(
        2,
        "Tầng 2: Tiên Giới – Phi Thăng",
        "Lv 101 – 200",
        "Vàng kim → Cam rực",
        Color(0xFFFFD700)
    ),
    THAN_GIOI(
        3,
        "Tầng 3: Thần Giới – Chưởng Khống",
        "Lv 201 – 300",
        "Đỏ rực → Tím hồng Neon",
        Color(0xFFFF2E63)
    ),
    HON_DON_HONG_MONG(
        4,
        "Tầng 4: Hỗn Độn & Hồng Mông",
        "Lv 301 – 400",
        "Đen viền vàng (Hố đen) → Cầu vồng đa sắc",
        Color(0xFF00F0FF)
    ),
    VO_HAN_CANH(
        5,
        "Tầng 5: Vô Hạn Cảnh",
        "Lv 401 → ∞",
        "Hào quang Vô Cực Cầu Vồng +5% Công & Máu mỗi tầng",
        Color(0xFFFFB703)
    )
}

enum class RealmAuraStyle {
    SOLID_GLOW,      // Standard radiant glow
    LIGHTNING_TRIB,  // Độ Kiếp (Lv 91-100+) crackling lightning bolts around hero
    SOLAR_FLAME,     // Tiên Giới golden-orange solar corona
    DIVINE_CRIMSON,  // Thần Giới crimson-neon divine flames
    BLACK_HOLE_GOLD, // Hỗn Độn (Lv 301-350) obsidian void core with golden event-horizon rim
    RAINBOW_PRISM    // Hồng Mông (Lv 351-400) & Vô Hạn Cảnh (Lv 401+) multi-color rainbow aura
}

data class MajorRealmDef(
    val index: Int, // 1..40
    val name: String,
    val worldTier: WorldTier,
    val minLevel: Int,
    val maxLevel: Int,
    val primaryColor: Color,
    val secondaryColor: Color,
    val auraStyle: RealmAuraStyle,
    val note: String = ""
)

data class CultivationRealmState(
    val level: Int,
    val worldTier: WorldTier,
    val majorRealmIndex: Int,      // 1..40 for Lv 1..400, 41 for Tier 5 Infinite
    val majorRealmName: String,
    val subStageNumber: Int,       // 1..10 for Lv 1..400; Phá Giới N (>=1) for Lv 401+
    val subStageLabel: String,     // "Tầng 1".."Tầng 9", "Đại Viên Mãn", or "Phá Giới Tầng N"
    val fullDisplayName: String,   // e.g. "Luyện Khí Tầng 1", "Độ Kiếp Đại Viên Mãn", "Vô Cực Đạo Tổ - Phá Giới Tầng 1"
    val primaryAuraColor: Color,
    val secondaryAuraColor: Color,
    val auraStyle: RealmAuraStyle,
    val hasLightningSparks: Boolean,
    val phaGioiTier: Int           // 0 for Lv <= 400; N = level - 400 for Lv >= 401
) {
    val phaGioiDamageBonus: Float get() = phaGioiTier * 0.05f
    val phaGioiMaxHpBonus: Float get() = phaGioiTier * 0.05f
}

/**
 * Single source of truth for all 40 Major Cultivation Realms (Lv 1..400)
 * and the Tier 5 Infinite Realm generator (Lv 401 -> ∞).
 */
object CultivationRealmRegistry {

    const val LEVELS_PER_MAJOR_REALM = 10
    const val MAX_FINITE_LEVEL = 400

    val majorRealms: List<MajorRealmDef> = listOf(
        // Tầng 1: Phàm Giới – Nhập Đạo (Lv 1–100): Trắng -> Xanh lá -> Xanh dương -> Tím
        MajorRealmDef(1, "Phàm Thai", WorldTier.PHAM_GIOI, 1, 10, Color(0xFFF1F5F9), Color(0xFF94A3B8), RealmAuraStyle.SOLID_GLOW, "Người thường mới nhập môn"),
        MajorRealmDef(2, "Luyện Khí", WorldTier.PHAM_GIOI, 11, 20, Color(0xFFE2E8F0), Color(0xFFCBD5E1), RealmAuraStyle.SOLID_GLOW),
        MajorRealmDef(3, "Trúc Cơ", WorldTier.PHAM_GIOI, 21, 30, Color(0xFF86EFAC), Color(0xFF22C55E), RealmAuraStyle.SOLID_GLOW),
        MajorRealmDef(4, "Kim Đan", WorldTier.PHAM_GIOI, 31, 40, Color(0xFF34F5A4), Color(0xFF10B981), RealmAuraStyle.SOLID_GLOW),
        MajorRealmDef(5, "Nguyên Anh", WorldTier.PHAM_GIOI, 41, 50, Color(0xFF38BDF8), Color(0xFF0284C7), RealmAuraStyle.SOLID_GLOW),
        MajorRealmDef(6, "Hóa Thần", WorldTier.PHAM_GIOI, 51, 60, Color(0xFF00E5FF), Color(0xFF2563EB), RealmAuraStyle.SOLID_GLOW),
        MajorRealmDef(7, "Luyện Hư", WorldTier.PHAM_GIOI, 61, 70, Color(0xFF60A5FA), Color(0xFF4F46E5), RealmAuraStyle.SOLID_GLOW),
        MajorRealmDef(8, "Hợp Thể", WorldTier.PHAM_GIOI, 71, 80, Color(0xFFA78BFA), Color(0xFF7C3AED), RealmAuraStyle.SOLID_GLOW),
        MajorRealmDef(9, "Đại Thừa", WorldTier.PHAM_GIOI, 81, 90, Color(0xFFC084FC), Color(0xFF9333EA), RealmAuraStyle.SOLID_GLOW),
        MajorRealmDef(10, "Độ Kiếp", WorldTier.PHAM_GIOI, 91, 100, Color(0xFFD946EF), Color(0xFF38E8FF), RealmAuraStyle.LIGHTNING_TRIB, "Bắt đầu có tia sét nhỏ quanh người"),

        // Tầng 2: Tiên Giới – Phi Thăng (Lv 101–200): Vàng kim -> Cam rực
        MajorRealmDef(11, "Tán Tiên", WorldTier.TIEN_GIOI, 101, 110, Color(0xFFFEF08A), Color(0xFFEAB308), RealmAuraStyle.SOLAR_FLAME),
        MajorRealmDef(12, "Địa Tiên", WorldTier.TIEN_GIOI, 111, 120, Color(0xFFFDE047), Color(0xFFD97706), RealmAuraStyle.SOLAR_FLAME),
        MajorRealmDef(13, "Thiên Tiên", WorldTier.TIEN_GIOI, 121, 130, Color(0xFFFACC15), Color(0xFFF59E0B), RealmAuraStyle.SOLAR_FLAME),
        MajorRealmDef(14, "Chân Tiên", WorldTier.TIEN_GIOI, 131, 140, Color(0xFFFFD700), Color(0xFFF97316), RealmAuraStyle.SOLAR_FLAME),
        MajorRealmDef(15, "Huyền Tiên", WorldTier.TIEN_GIOI, 141, 150, Color(0xFFFFC300), Color(0xFFEA580C), RealmAuraStyle.SOLAR_FLAME),
        MajorRealmDef(16, "Kim Tiên", WorldTier.TIEN_GIOI, 151, 160, Color(0xFFFFB703), Color(0xFFFF6B1A), RealmAuraStyle.SOLAR_FLAME),
        MajorRealmDef(17, "Thái Ất Kim Tiên", WorldTier.TIEN_GIOI, 161, 170, Color(0xFFFFA200), Color(0xFFFF5E1A), RealmAuraStyle.SOLAR_FLAME),
        MajorRealmDef(18, "Đại La Kim Tiên", WorldTier.TIEN_GIOI, 171, 180, Color(0xFFFF8C00), Color(0xFFFF4500), RealmAuraStyle.SOLAR_FLAME),
        MajorRealmDef(19, "Tiên Vương", WorldTier.TIEN_GIOI, 181, 190, Color(0xFFFF7A00), Color(0xFFFFD700), RealmAuraStyle.SOLAR_FLAME),
        MajorRealmDef(20, "Tiên Đế", WorldTier.TIEN_GIOI, 191, 200, Color(0xFFFF5E00), Color(0xFFFFE066), RealmAuraStyle.SOLAR_FLAME),

        // Tầng 3: Thần Giới – Chưởng Khống (Lv 201–300): Đỏ rực -> Tím hồng Neon
        MajorRealmDef(21, "Bán Thần", WorldTier.THAN_GIOI, 201, 210, Color(0xFFFF4D4D), Color(0xFFDC2626), RealmAuraStyle.DIVINE_CRIMSON),
        MajorRealmDef(22, "Hạ Vị Thần", WorldTier.THAN_GIOI, 211, 220, Color(0xFFFF3344), Color(0xFFB91C1C), RealmAuraStyle.DIVINE_CRIMSON),
        MajorRealmDef(23, "Trung Vị Thần", WorldTier.THAN_GIOI, 221, 230, Color(0xFFFF2442), Color(0xFF991B1B), RealmAuraStyle.DIVINE_CRIMSON),
        MajorRealmDef(24, "Thượng Vị Thần", WorldTier.THAN_GIOI, 231, 240, Color(0xFFFF1E56), Color(0xFFE11D48), RealmAuraStyle.DIVINE_CRIMSON),
        MajorRealmDef(25, "Chân Thần", WorldTier.THAN_GIOI, 241, 250, Color(0xFFFF1A66), Color(0xFFDB2777), RealmAuraStyle.DIVINE_CRIMSON),
        MajorRealmDef(26, "Thiên Thần", WorldTier.THAN_GIOI, 251, 260, Color(0xFFFF2E93), Color(0xFFEC4899), RealmAuraStyle.DIVINE_CRIMSON),
        MajorRealmDef(27, "Thần Vương", WorldTier.THAN_GIOI, 261, 270, Color(0xFFFF38B8), Color(0xFFC026D3), RealmAuraStyle.DIVINE_CRIMSON),
        MajorRealmDef(28, "Thần Hoàng", WorldTier.THAN_GIOI, 271, 280, Color(0xFFF43F9E), Color(0xFFA855F7), RealmAuraStyle.DIVINE_CRIMSON),
        MajorRealmDef(29, "Thần Đế", WorldTier.THAN_GIOI, 281, 290, Color(0xFFE838FF), Color(0xFFFF2E93), RealmAuraStyle.DIVINE_CRIMSON),
        MajorRealmDef(30, "Chí Tôn Thần", WorldTier.THAN_GIOI, 291, 300, Color(0xFFFF2EFF), Color(0xFFFF1E56), RealmAuraStyle.DIVINE_CRIMSON),

        // Tầng 4: Hỗn Độn & Hồng Mông (Lv 301–400): Đen viền vàng (Hố đen) -> Cầu vồng đa sắc
        MajorRealmDef(31, "Đạo Nguyên", WorldTier.HON_DON_HONG_MONG, 301, 310, Color(0xFF141218), Color(0xFFFFD700), RealmAuraStyle.BLACK_HOLE_GOLD, "Hào quang Hố Đen viền vàng"),
        MajorRealmDef(32, "Đạo Quân", WorldTier.HON_DON_HONG_MONG, 311, 320, Color(0xFF121016), Color(0xFFFFC300), RealmAuraStyle.BLACK_HOLE_GOLD),
        MajorRealmDef(33, "Đạo Tôn", WorldTier.HON_DON_HONG_MONG, 321, 330, Color(0xFF0E0C12), Color(0xFFFFD700), RealmAuraStyle.BLACK_HOLE_GOLD),
        MajorRealmDef(34, "Đạo Tổ", WorldTier.HON_DON_HONG_MONG, 331, 340, Color(0xFF0A090F), Color(0xFFFFE066), RealmAuraStyle.BLACK_HOLE_GOLD),
        MajorRealmDef(35, "Hỗn Độn Cảnh", WorldTier.HON_DON_HONG_MONG, 341, 350, Color(0xFF07060B), Color(0xFFFFB703), RealmAuraStyle.BLACK_HOLE_GOLD, "Hố đen Hỗn Độn rực kim quang"),
        MajorRealmDef(36, "Thái Sơ Cảnh", WorldTier.HON_DON_HONG_MONG, 351, 360, Color(0xFF00F0FF), Color(0xFFFF2E93), RealmAuraStyle.RAINBOW_PRISM, "Khởi nguyên hào quang Cầu Vồng"),
        MajorRealmDef(37, "Thái Thủy Cảnh", WorldTier.HON_DON_HONG_MONG, 361, 370, Color(0xFF34F5A4), Color(0xFFC084FC), RealmAuraStyle.RAINBOW_PRISM),
        MajorRealmDef(38, "Hồng Mông Cảnh", WorldTier.HON_DON_HONG_MONG, 371, 380, Color(0xFFFFD700), Color(0xFF00F0FF), RealmAuraStyle.RAINBOW_PRISM),
        MajorRealmDef(39, "Sáng Thế Thần", WorldTier.HON_DON_HONG_MONG, 381, 390, Color(0xFFFF6B9D), Color(0xFF34F5A4), RealmAuraStyle.RAINBOW_PRISM),
        MajorRealmDef(40, "Siêu Thoát Đại Đạo", WorldTier.HON_DON_HONG_MONG, 391, 400, Color(0xFFFFFFFF), Color(0xFFFFD700), RealmAuraStyle.RAINBOW_PRISM, "Đỉnh cao trước Vô Hạn Cảnh")
    )

    /**
     * Resolves exact Cultivation Realm state for any player level (1 .. ∞).
     * - Lv 1..400: 40 Major Realms × 10 Sub-Stages (Tầng 1 .. Tầng 9 -> Đại Viên Mãn).
     * - Lv 401+: Infinite Tier 5 ("Vô Cực Đạo Tổ - Phá Giới Tầng [N]", N = level - 400).
     */
    fun forLevel(rawLevel: Int): CultivationRealmState {
        val level = rawLevel.coerceAtLeast(1)
        if (level > MAX_FINITE_LEVEL) {
            val phaGioiN = level - MAX_FINITE_LEVEL
            return CultivationRealmState(
                level = level,
                worldTier = WorldTier.VO_HAN_CANH,
                majorRealmIndex = 41,
                majorRealmName = "Vô Cực Đạo Tổ",
                subStageNumber = phaGioiN,
                subStageLabel = "Phá Giới Tầng $phaGioiN",
                fullDisplayName = "Vô Cực Đạo Tổ - Phá Giới Tầng $phaGioiN",
                primaryAuraColor = Color(0xFFFFD700),
                secondaryAuraColor = Color(0xFF00F0FF),
                auraStyle = RealmAuraStyle.RAINBOW_PRISM,
                hasLightningSparks = true,
                phaGioiTier = phaGioiN
            )
        }

        val majorIdxZeroBased = ((level - 1) / LEVELS_PER_MAJOR_REALM).coerceIn(0, majorRealms.lastIndex)
        val major = majorRealms[majorIdxZeroBased]
        val subStage = ((level - 1) % LEVELS_PER_MAJOR_REALM) + 1 // 1..10
        val subLabel = if (subStage == LEVELS_PER_MAJOR_REALM) "Đại Viên Mãn" else "Tầng $subStage"
        val fullName = "${major.name} $subLabel"

        return CultivationRealmState(
            level = level,
            worldTier = major.worldTier,
            majorRealmIndex = major.index,
            majorRealmName = major.name,
            subStageNumber = subStage,
            subStageLabel = subLabel,
            fullDisplayName = fullName,
            primaryAuraColor = major.primaryColor,
            secondaryAuraColor = major.secondaryColor,
            auraStyle = major.auraStyle,
            hasLightningSparks = level >= 91, // Độ Kiếp (Lv 91+) awakens lightning sparks
            phaGioiTier = 0
        )
    }

    /** Returns true if leveling from (level - 1) to level crossed into a new Major Realm or Phá Giới tier. */
    fun isMajorBreakthrough(newLevel: Int): Boolean {
        if (newLevel <= 1) return false
        if (newLevel > MAX_FINITE_LEVEL) return true // Every Phá Giới tier is a breakthrough!
        return ((newLevel - 1) % LEVELS_PER_MAJOR_REALM) == 0
    }

    /** Smooth animated rainbow color for Rainbow Prism / Vô Hạn Cảnh VFX. */
    fun rainbowColor(timeSec: Float, phaseOffset: Float = 0f): Color {
        val t = timeSec * 2.4f + phaseOffset
        val r = (0.5f + 0.5f * sin(t)).coerceIn(0f, 1f)
        val g = (0.5f + 0.5f * sin(t + (2f * PI.toFloat() / 3f))).coerceIn(0f, 1f)
        val b = (0.5f + 0.5f * sin(t + (4f * PI.toFloat() / 3f))).coerceIn(0f, 1f)
        return Color(r, g, b, 1f)
    }
}
