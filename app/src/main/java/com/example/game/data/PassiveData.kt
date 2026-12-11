package com.example.game.data

import androidx.compose.ui.graphics.Color

/**
 * Single source of truth for all 10 Cultivation Passives (Võ Công).
 * Separated cleanly from gameplay and stat calculation logic.
 */
enum class PassiveId {
    NGU_KIEM_TAM_PHAP,
    TAT_PHONG_BO,
    CUU_DUONG_THAN_CONG,
    TU_LINH_QUYET,
    LANG_BA_VI_BO,
    UNG_NHAN_THUAT,
    KIM_CHUNG_TRAO,
    HAP_TINH_DAI_PHAP,
    HOI_XUAN_CONG,
    NGO_DAO_KINH
}

data class PassiveData(
    val id: PassiveId,
    val name: String,
    val shortCode: String,
    val pairedWeaponId: WeaponId,
    val accentColor: Color,
    val statSummary: String,
    val levelDescriptions: List<String> // index 0 = Lv1 .. index 4 = Lv5
) {
    fun descriptionForLevel(level: Int): String =
        levelDescriptions[(level - 1).coerceIn(0, levelDescriptions.lastIndex)]
}

object PassiveRegistry {
    const val MAX_LEVEL = 5

    val all: List<PassiveData> = listOf(
        PassiveData(
            id = PassiveId.NGU_KIEM_TAM_PHAP,
            name = "Ngự Kiếm Tâm Pháp",
            shortCode = "NK",
            pairedWeaponId = WeaponId.THANH_PHONG_KIEM,
            accentColor = Color(0xFF38E8FF),
            statSummary = "Giảm hồi chiêu -8% mỗi cấp",
            levelDescriptions = listOf(
                "Giảm 8% thời gian hồi chiêu (CDR)",
                "Giảm 16% thời gian hồi chiêu (CDR)",
                "Giảm 24% thời gian hồi chiêu (CDR)",
                "Giảm 32% thời gian hồi chiêu (CDR)",
                "Giảm 40% thời gian hồi chiêu (Tối đa)"
            )
        ),
        PassiveData(
            id = PassiveId.TAT_PHONG_BO,
            name = "Tật Phong Bộ",
            shortCode = "TP",
            pairedWeaponId = WeaponId.BAT_QUAI_LUAN,
            accentColor = Color(0xFF34F5A4),
            statSummary = "Tốc độ chạy +8% mỗi cấp",
            levelDescriptions = listOf(
                "Tốc độ di chuyển +8%",
                "Tốc độ di chuyển +16%",
                "Tốc độ di chuyển +24%",
                "Tốc độ di chuyển +32%",
                "Tốc độ di chuyển +40%"
            )
        ),
        PassiveData(
            id = PassiveId.CUU_DUONG_THAN_CONG,
            name = "Cửu Dương Thần Công",
            shortCode = "CD",
            pairedWeaponId = WeaponId.LIET_HOA_PHU,
            accentColor = Color(0xFFFF6B2B),
            statSummary = "Phạm vi chiêu thức +10% mỗi cấp",
            levelDescriptions = listOf(
                "Phạm vi công kích & vùng ảnh hưởng +10%",
                "Phạm vi công kích & vùng ảnh hưởng +20%",
                "Phạm vi công kích & vùng ảnh hưởng +30%",
                "Phạm vi công kích & vùng ảnh hưởng +40%",
                "Phạm vi công kích & vùng ảnh hưởng +50%"
            )
        ),
        PassiveData(
            id = PassiveId.TU_LINH_QUYET,
            name = "Tụ Linh Quyết",
            shortCode = "TL",
            pairedWeaponId = WeaponId.NGU_LOI_CHU,
            accentColor = Color(0xFFC084FC),
            statSummary = "Sát thương tổng +10% mỗi cấp",
            levelDescriptions = listOf(
                "Sát thương toàn bộ vũ khí +10%",
                "Sát thương toàn bộ vũ khí +20%",
                "Sát thương toàn bộ vũ khí +30%",
                "Sát thương toàn bộ vũ khí +40%",
                "Sát thương toàn bộ vũ khí +50%"
            )
        ),
        PassiveData(
            id = PassiveId.LANG_BA_VI_BO,
            name = "Lăng Ba Vi Bộ",
            shortCode = "LB",
            pairedWeaponId = WeaponId.BANG_PHACH_CHAM,
            accentColor = Color(0xFF60D5FF),
            statSummary = "Tốc độ bay đạn +12% mỗi cấp",
            levelDescriptions = listOf(
                "Tốc độ bay đạn & xoay vũ khí +12%",
                "Tốc độ bay đạn & xoay vũ khí +24%",
                "Tốc độ bay đạn & xoay vũ khí +36%",
                "Tốc độ bay đạn & xoay vũ khí +48%",
                "Tốc độ bay đạn & xoay vũ khí +60%"
            )
        ),
        PassiveData(
            id = PassiveId.UNG_NHAN_THUAT,
            name = "Ưng Nhãn Thuật",
            shortCode = "UN",
            pairedWeaponId = WeaponId.KHONG_TUOC_LINH,
            accentColor = Color(0xFFFFD43B),
            statSummary = "Tỷ lệ chí mạng +6% mỗi cấp",
            levelDescriptions = listOf(
                "Tỷ lệ chí mạng +6%",
                "Tỷ lệ chí mạng +12%",
                "Tỷ lệ chí mạng +18%",
                "Tỷ lệ chí mạng +24%",
                "Tỷ lệ chí mạng +30%"
            )
        ),
        PassiveData(
            id = PassiveId.KIM_CHUNG_TRAO,
            name = "Kim Chung Trạo",
            shortCode = "KC",
            pairedWeaponId = WeaponId.HUYEN_THIET_DAO,
            accentColor = Color(0xFFF59E0B),
            statSummary = "Giáp +2 và Max HP +15% mỗi cấp",
            levelDescriptions = listOf(
                "Giáp +2, Máu tối đa +15%",
                "Giáp +4, Máu tối đa +30%",
                "Giáp +6, Máu tối đa +45%",
                "Giáp +8, Máu tối đa +60%",
                "Giáp +10, Máu tối đa +75%"
            )
        ),
        PassiveData(
            id = PassiveId.HAP_TINH_DAI_PHAP,
            name = "Hấp Tinh Đại Pháp",
            shortCode = "HT",
            pairedWeaponId = WeaponId.VAN_DOC_HO_LO,
            accentColor = Color(0xFF4ADE80),
            statSummary = "Bán kính hút EXP +25%/cấp (Lv5 +150%)",
            levelDescriptions = listOf(
                "Bán kính hút linh thạch EXP +25%",
                "Bán kính hút linh thạch EXP +50%",
                "Bán kính hút linh thạch EXP +75%",
                "Bán kính hút linh thạch EXP +100%",
                "Bán kính hút linh thạch EXP +150%"
            )
        ),
        PassiveData(
            id = PassiveId.HOI_XUAN_CONG,
            name = "Hồi Xuân Công",
            shortCode = "HX",
            pairedWeaponId = WeaponId.THIEN_CANG_PHU,
            accentColor = Color(0xFF2DD4BF),
            statSummary = "Hồi máu 1 / 2 / 3 / 4 / 6 HP/s",
            levelDescriptions = listOf(
                "Tự động hồi 1 HP mỗi giây",
                "Tự động hồi 2 HP mỗi giây",
                "Tự động hồi 3 HP mỗi giây",
                "Tự động hồi 4 HP mỗi giây",
                "Tự động hồi 6 HP mỗi giây"
            )
        ),
        PassiveData(
            id = PassiveId.NGO_DAO_KINH,
            name = "Ngộ Đạo Kinh",
            shortCode = "ND",
            pairedWeaponId = WeaponId.THAT_HUYEN_CAM,
            accentColor = Color(0xFFF472B6),
            statSummary = "EXP nhận thêm +10% mỗi cấp",
            levelDescriptions = listOf(
                "Lượng EXP nhận được +10%",
                "Lượng EXP nhận được +20%",
                "Lượng EXP nhận được +30%",
                "Lượng EXP nhận được +40%",
                "Lượng EXP nhận được +50%"
            )
        )
    )

    private val byId: Map<PassiveId, PassiveData> = all.associateBy { it.id }

    fun get(id: PassiveId): PassiveData = byId.getValue(id)

    /** Exact numeric lookup helpers so CharacterStats never hardcodes magic numbers. */
    fun cdrBonus(level: Int): Float = (level.coerceIn(0, MAX_LEVEL) * 0.08f)

    fun moveSpeedBonus(level: Int): Float = (level.coerceIn(0, MAX_LEVEL) * 0.08f)

    fun areaBonus(level: Int): Float = (level.coerceIn(0, MAX_LEVEL) * 0.10f)

    fun damageBonus(level: Int): Float = (level.coerceIn(0, MAX_LEVEL) * 0.10f)

    fun projectileSpeedBonus(level: Int): Float = (level.coerceIn(0, MAX_LEVEL) * 0.12f)

    fun critRateBonus(level: Int): Float = (level.coerceIn(0, MAX_LEVEL) * 0.06f)

    fun armorBonus(level: Int): Float = (level.coerceIn(0, MAX_LEVEL) * 2f)

    fun maxHpPercentBonus(level: Int): Float = (level.coerceIn(0, MAX_LEVEL) * 0.15f)

    fun expMagnetBonus(level: Int): Float = when (level.coerceIn(0, MAX_LEVEL)) {
        0 -> 0f
        1 -> 0.25f
        2 -> 0.50f
        3 -> 0.75f
        4 -> 1.00f
        else -> 1.50f
    }

    fun hpRegenPerSec(level: Int): Float = when (level.coerceIn(0, MAX_LEVEL)) {
        0 -> 0f
        1 -> 1f
        2 -> 2f
        3 -> 3f
        4 -> 4f
        else -> 6f
    }

    fun expGainBonus(level: Int): Float = (level.coerceIn(0, MAX_LEVEL) * 0.10f)
}
