package com.example.game.data

import androidx.compose.ui.graphics.Color

/**
 * Single source of truth for all 10 Xianxia Weapons and their Lv5 God-Tier Evolutions.
 * Pure data model decoupled from WeaponCombatSystem.
 */
enum class WeaponId {
    THANH_PHONG_KIEM,
    BAT_QUAI_LUAN,
    LIET_HOA_PHU,
    NGU_LOI_CHU,
    BANG_PHACH_CHAM,
    KHONG_TUOC_LINH,
    HUYEN_THIET_DAO,
    VAN_DOC_HO_LO,
    THIEN_CANG_PHU,
    THAT_HUYEN_CAM
}

data class WeaponLevelStats(
    val damage: Float,
    val cooldownSec: Float,
    val area: Float,
    val projectileSpeed: Float,
    val projectileCount: Int,
    val pierce: Int,
    val upgradeDescription: String
)

data class WeaponData(
    val id: WeaponId,
    val name: String,
    val evolvedName: String,
    val shortCode: String,
    val pairedPassiveId: PassiveId,
    val mechanicTag: String,
    val evolvedMechanicDesc: String,
    val primaryColor: Color,
    val evolvedColor: Color,
    val levels: List<WeaponLevelStats> // index 0 = Lv1 .. index 4 = Lv5 (God-Tier)
) {
    fun statsForLevel(level: Int): WeaponLevelStats =
        levels[(level - 1).coerceIn(0, levels.lastIndex)]

    fun displayNameForLevel(level: Int): String =
        if (level >= 5) evolvedName else name
}

object WeaponRegistry {
    const val MAX_LEVEL = 5
    const val EVOLUTION_REQUIRED_LEVEL = 4

    val all: List<WeaponData> = listOf(
        // 1. Thanh Phong Kiếm + Ngự Kiếm Tâm Pháp -> Vạn Kiếm Quy Tông
        WeaponData(
            id = WeaponId.THANH_PHONG_KIEM,
            name = "Thanh Phong Kiếm",
            evolvedName = "Vạn Kiếm Quy Tông",
            shortCode = "TPK",
            pairedPassiveId = PassiveId.NGU_KIEM_TAM_PHAP,
            mechanicTag = "Phi kiếm tự động tầm nhiệt",
            evolvedMechanicDesc = "Liên hoàn kiếm vũ dẫn đường xuyên phá + nổ kiếm khí Hoàng Kim.",
            primaryColor = Color(0xFF00F0FF),
            evolvedColor = Color(0xFFFFD700),
            levels = listOf(
                WeaponLevelStats(24f, 1.05f, 18f, 540f, 1, 2, "Phóng 1 thanh phi kiếm khóa mục tiêu gần nhất."),
                WeaponLevelStats(31f, 0.96f, 20f, 570f, 2, 2, "+1 phi kiếm, tăng sát thương & tốc độ phóng."),
                WeaponLevelStats(39f, 0.88f, 22f, 600f, 3, 3, "Bắn loạt 3 phi kiếm xuyên qua 3 kẻ địch."),
                WeaponLevelStats(48f, 0.80f, 24f, 640f, 4, 4, "4 phi kiếm tốc độ cao, sẵn sàng đột phá Cấp Thần."),
                WeaponLevelStats(68f, 0.42f, 30f, 760f, 6, 8, "CẤP THẦN: Vạn Kiếm Quy Tông – mưa 6 linh kiếm tầm nhiệt kích nổ kiếm khí!")
            )
        ),
        // 2. Bát Quái Luân + Tật Phong Bộ -> Thái Cực Vô Cực Luân
        WeaponData(
            id = WeaponId.BAT_QUAI_LUAN,
            name = "Bát Quái Luân",
            evolvedName = "Thái Cực Vô Cực Luân",
            shortCode = "BQL",
            pairedPassiveId = PassiveId.TAT_PHONG_BO,
            mechanicTag = "Pháp luân hộ thân xoay quanh",
            evolvedMechanicDesc = "Song vòng Thái Cực âm-dương xoay ngược chiều bất tận, đốt cháy mọi địch chạm phải.",
            primaryColor = Color(0xFF38BDF8),
            evolvedColor = Color(0xFFFFE066),
            levels = listOf(
                WeaponLevelStats(18f, 0.25f, 96f, 2.7f, 2, 99, "Triệu hồi 2 Bát Quái Luân xoay quanh thân đẩy lùi quái."),
                WeaponLevelStats(23f, 0.23f, 106f, 3.0f, 3, 99, "Tăng lên 3 pháp luân, quỹ đạo rộng hơn."),
                WeaponLevelStats(29f, 0.21f, 116f, 3.35f, 4, 99, "4 pháp luân xoay tốc độ cao nghiền nát đàn quái."),
                WeaponLevelStats(36f, 0.19f, 126f, 3.7f, 5, 99, "5 pháp luân hộ thể siêu tốc, sẵn sàng tiến hóa."),
                WeaponLevelStats(52f, 0.14f, 146f, 4.4f, 8, 99, "CẤP THẦN: Thái Cực Vô Cực Luân – 2 tầng âm-dương 8 luân xoay nghịch chiều vĩnh viễn!")
            )
        ),
        // 3. Liệt Hỏa Phù + Cửu Dương Thần Công -> Phần Thiên Hỏa Liên
        WeaponData(
            id = WeaponId.LIET_HOA_PHU,
            name = "Liệt Hỏa Phù",
            evolvedName = "Phần Thiên Hỏa Liên",
            shortCode = "LHP",
            pairedPassiveId = PassiveId.CUU_DUONG_THAN_CONG,
            mechanicTag = "Bùa nổ hỏa diệm thiêu đốt",
            evolvedMechanicDesc = "Nở rộ Hỏa Liên Cửu Dương khổng lồ liên hoàn nổ lan, thiêu rụi diện rộng.",
            primaryColor = Color(0xFFFF5E1A),
            evolvedColor = Color(0xFFFF2442),
            levels = listOf(
                WeaponLevelStats(32f, 1.95f, 78f, 420f, 1, 1, "Phóng Liệt Hỏa Phù phát nổ và để lại vùng lửa thiêu đốt."),
                WeaponLevelStats(42f, 1.80f, 90f, 440f, 1, 1, "Tăng mạnh sát thương nổ và bán kính biển lửa."),
                WeaponLevelStats(52f, 1.65f, 102f, 460f, 2, 1, "Phóng 2 lá Liệt Hỏa Phù vào các cụm quái."),
                WeaponLevelStats(64f, 1.50f, 114f, 480f, 2, 1, "Hỏa diệm bùng phát dữ dội, hồi chiêu nhanh hơn."),
                WeaponLevelStats(92f, 1.15f, 152f, 530f, 3, 2, "CẤP THẦN: Phần Thiên Hỏa Liên – 3 đóa sen lửa khổng lồ liên hoàn kích nổ thiêu trụi chiến trường!")
            )
        ),
        // 4. Ngũ Lôi Chú + Tụ Linh Quyết -> Cửu Thiên Thần Lôi
        WeaponData(
            id = WeaponId.NGU_LOI_CHU,
            name = "Ngũ Lôi Chú",
            evolvedName = "Cửu Thiên Thần Lôi",
            shortCode = "NLC",
            pairedPassiveId = PassiveId.TU_LINH_QUYET,
            mechanicTag = "Thiên lôi giáng đỉnh gây choáng",
            evolvedMechanicDesc = "Giáng trụ Cửu Thiên Thần Lôi phóng điện lan truyền liên hoàn sang nhiều mục tiêu.",
            primaryColor = Color(0xFFC04DFF),
            evolvedColor = Color(0xFFFFD600),
            levels = listOf(
                WeaponLevelStats(42f, 1.85f, 64f, 0f, 1, 99, "Giáng 1 tia Ngũ Lôi xuống quái, gây choáng 0.5s."),
                WeaponLevelStats(54f, 1.70f, 72f, 0f, 2, 99, "Giáng 2 tia sét liên tiếp, mở rộng vùng điện giật."),
                WeaponLevelStats(68f, 1.55f, 80f, 0f, 3, 99, "Giáng 3 tia lôi điện đánh choáng đám đông."),
                WeaponLevelStats(82f, 1.40f, 88f, 0f, 4, 99, "4 tia Ngũ Lôi uy lực cực lớn, choáng 0.7s."),
                WeaponLevelStats(118f, 0.95f, 112f, 0f, 5, 99, "CẤP THẦN: Cửu Thiên Thần Lôi – 5 cột thiên kiếp giật lan hồ quang làm tê liệt cả màn hình!")
            )
        ),
        // 5. Băng Phách Châm + Lăng Ba Vi Bộ -> Hàn Băng Tuyệt Địa
        WeaponData(
            id = WeaponId.BANG_PHACH_CHAM,
            name = "Băng Phách Châm",
            evolvedName = "Hàn Băng Tuyệt Địa",
            shortCode = "BPC",
            pairedPassiveId = PassiveId.LANG_BA_VI_BO,
            mechanicTag = "Băng châm tốc độ cao làm chậm",
            evolvedMechanicDesc = "Bão băng châm đóng băng cứng kẻ địch và vỡ tan thành mảnh băng sắc nhọn.",
            primaryColor = Color(0xFF67E8F9),
            evolvedColor = Color(0xFF00D4FF),
            levels = listOf(
                WeaponLevelStats(19f, 0.90f, 15f, 650f, 2, 2, "Bắn 2 mũi Băng Phách Châm làm chậm kẻ địch 35%."),
                WeaponLevelStats(24f, 0.82f, 16f, 690f, 3, 3, "Bắn 3 băng châm xuyên thấu mạnh hơn."),
                WeaponLevelStats(30f, 0.74f, 18f, 730f, 4, 3, "Loạt 4 băng châm phủ rộng, làm chậm lâu hơn."),
                WeaponLevelStats(37f, 0.66f, 19f, 780f, 5, 4, "5 băng châm siêu tốc cắt ngang đội hình yêu ma."),
                WeaponLevelStats(50f, 0.44f, 23f, 900f, 7, 6, "CẤP THẦN: Hàn Băng Tuyệt Địa – 7 băng châm đóng băng toàn bộ kẻ địch & kích nổ mảnh băng!")
            )
        ),
        // 6. Khổng Tước Linh + Ưng Nhãn Thuật -> Thiên Vũ Lưu Tinh
        WeaponData(
            id = WeaponId.KHONG_TUOC_LINH,
            name = "Khổng Tước Linh",
            evolvedName = "Thiên Vũ Lưu Tinh",
            shortCode = "KTL",
            pairedPassiveId = PassiveId.UNG_NHAN_THUAT,
            mechanicTag = "Ám khí hình quạt chí mạng cao",
            evolvedMechanicDesc = "Phóng vòng tròn 360° Vũ Mao Lưu Tinh tăng +25% tỷ lệ chí mạng và nổ bạo kích.",
            primaryColor = Color(0xFF10F5A0),
            evolvedColor = Color(0xFFFFB703),
            levels = listOf(
                WeaponLevelStats(17f, 1.15f, 14f, 580f, 3, 1, "Rải 3 ám khí Khổng Tước hình quạt (+10% chí mạng)."),
                WeaponLevelStats(22f, 1.08f, 15f, 610f, 5, 2, "Mở rộng quạt 5 ám khí, xuyên 2 mục tiêu."),
                WeaponLevelStats(28f, 1.00f, 16f, 640f, 6, 2, "6 ám khí (+15% chí mạng), sát thương bùng nổ."),
                WeaponLevelStats(35f, 0.92f, 17f, 680f, 8, 3, "Quạt 8 ám khí sắc lẹm quét sạch tiền tuyến."),
                WeaponLevelStats(48f, 0.72f, 20f, 780f, 14, 4, "CẤP THẦN: Thiên Vũ Lưu Tinh – mưa 14 lông công 360° (+25% chí mạng) kích nổ bạo kích!")
            )
        ),
        // 7. Huyền Thiết Đao + Kim Chung Trạo -> Bá Vương Trảm
        WeaponData(
            id = WeaponId.HUYEN_THIET_DAO,
            name = "Huyền Thiết Đao",
            evolvedName = "Bá Vương Trảm",
            shortCode = "HTD",
            pairedPassiveId = PassiveId.KIM_CHUNG_TRAO,
            mechanicTag = "Trảm kích cận chiến đẩy lùi mạnh",
            evolvedMechanicDesc = "Trảm sóng đao khí Bá Vương đỏ đen 360° cực đại, thổi bay toàn bộ quái vây quanh.",
            primaryColor = Color(0xFFE2E8F0),
            evolvedColor = Color(0xFFFF2E4C),
            levels = listOf(
                WeaponLevelStats(38f, 1.25f, 118f, 0f, 1, 99, "Chém vầng đao khí rộng phía trước, đẩy lùi mạnh."),
                WeaponLevelStats(49f, 1.16f, 132f, 0f, 2, 99, "Chém song hướng trước & sau, phá vây cực tốt."),
                WeaponLevelStats(62f, 1.06f, 148f, 0f, 2, 99, "Đao khí dày đặc hơn, tăng tầm chém và lực đẩy."),
                WeaponLevelStats(76f, 0.96f, 165f, 0f, 3, 99, "Liên trảm 3 hướng càn quét cận chiến."),
                WeaponLevelStats(115f, 0.74f, 215f, 0f, 4, 99, "CẤP THẦN: Bá Vương Trảm – sóng đao huyết sắc 360° đẩy văng toàn quân & chém xuyên giáp!")
            )
        ),
        // 8. Vạn Độc Hồ Lô + Hấp Tinh Đại Pháp -> U Minh Độc Vực
        WeaponData(
            id = WeaponId.VAN_DOC_HO_LO,
            name = "Vạn Độc Hồ Lô",
            evolvedName = "U Minh Độc Vực",
            shortCode = "VDH",
            pairedPassiveId = PassiveId.HAP_TINH_DAI_PHAP,
            mechanicTag = "Hồ lô tạo vùng độc ăn mòn & làm chậm",
            evolvedMechanicDesc = "Mở rộng U Minh Độc Vực kéo hút yêu ma, ăn mòn sát thương liên tục và phát độc khi chết.",
            primaryColor = Color(0xFF4ADE80),
            evolvedColor = Color(0xFFA855F7),
            levels = listOf(
                WeaponLevelStats(16f, 2.15f, 88f, 360f, 1, 99, "Ném bầu độc tạo đầm chướng khí gây độc & làm chậm."),
                WeaponLevelStats(22f, 1.98f, 102f, 380f, 1, 99, "Độc vực rộng hơn, sát thương ăn mòn mạnh hơn."),
                WeaponLevelStats(28f, 1.82f, 114f, 400f, 2, 99, "Ném 2 bầu độc khóa chặt lối di chuyển của quái."),
                WeaponLevelStats(35f, 1.66f, 128f, 420f, 2, 99, "2 vùng độc đậm đặc ăn mòn cực nhanh."),
                WeaponLevelStats(52f, 1.30f, 168f, 460f, 3, 99, "CẤP THẦN: U Minh Độc Vực – 3 vực độc tím xanh hút quái vào tâm & gây bộc phát độc tố!")
            )
        ),
        // 9. Thiên Cang Phủ + Hồi Xuân Công -> Khai Thiên Thần Phủ
        WeaponData(
            id = WeaponId.THIEN_CANG_PHU,
            name = "Thiên Cang Phủ",
            evolvedName = "Khai Thiên Thần Phủ",
            shortCode = "TCP",
            pairedPassiveId = PassiveId.HOI_XUAN_CONG,
            mechanicTag = "Chiến phủ ném vòng cung hồi về",
            evolvedMechanicDesc = "Ném Song Thần Phủ khổng lồ xuyên vô hạn theo quỹ đạo xoáy và hút sinh lực khi chém trúng.",
            primaryColor = Color(0xFFFF9F1C),
            evolvedColor = Color(0xFFFFD700),
            levels = listOf(
                WeaponLevelStats(40f, 1.55f, 28f, 490f, 1, 5, "Ném 1 Thiên Cang Phủ xoay vòng cung quay về tay."),
                WeaponLevelStats(52f, 1.44f, 32f, 515f, 2, 6, "Ném 2 chiến phủ tả hữu bổ xuyên đàn quái."),
                WeaponLevelStats(66f, 1.32f, 36f, 540f, 2, 8, "Phủ lớn hơn, sát thương bổ cực mạnh."),
                WeaponLevelStats(80f, 1.20f, 40f, 570f, 3, 10, "Ném 3 chiến phủ cày nát chiến tuyến."),
                WeaponLevelStats(116f, 0.90f, 52f, 640f, 4, 99, "CẤP THẦN: Khai Thiên Thần Phủ – 4 Thần Phủ hoàng kim xuyên vô hạn & hồi 1 HP mỗi lần hạ địch!")
            )
        ),
        // 10. Thất Huyền Cầm + Ngộ Đạo Kinh -> Phượng Cầu Hoàng
        WeaponData(
            id = WeaponId.THAT_HUYEN_CAM,
            name = "Thất Huyền Cầm",
            evolvedName = "Phượng Cầu Hoàng",
            shortCode = "THC",
            pairedPassiveId = PassiveId.NGO_DAO_KINH,
            mechanicTag = "Sóng âm lan tỏa toàn hướng & đẩy lùi",
            evolvedMechanicDesc = "Gảy khúc Phượng Cầu Hoàng phóng 3 đợt sóng âm phượng hoàng liên hoàn đẩy lùi và làm chậm.",
            primaryColor = Color(0xFFF472B6),
            evolvedColor = Color(0xFFFF6B9D),
            levels = listOf(
                WeaponLevelStats(22f, 1.75f, 145f, 360f, 1, 99, "Gảy sóng âm lan tỏa quanh thân đẩy nhẹ và làm chậm."),
                WeaponLevelStats(29f, 1.62f, 168f, 390f, 1, 99, "Mở rộng âm vực và tăng uy lực chấn động."),
                WeaponLevelStats(37f, 1.48f, 192f, 420f, 2, 99, "Phát 2 đợt âm ba cộng hưởng liên tiếp."),
                WeaponLevelStats(46f, 1.34f, 215f, 450f, 2, 99, "Âm ba xuyên thấu rộng, đẩy lùi mạnh đám đông."),
                WeaponLevelStats(68f, 1.05f, 275f, 520f, 3, 99, "CẤP THẦN: Phượng Cầu Hoàng – 3 vòng sóng âm Phượng Hoàng rực lửa quét sạch & khống chế toàn màn hình!")
            )
        )
    )

    private val byId: Map<WeaponId, WeaponData> = all.associateBy { it.id }

    fun get(id: WeaponId): WeaponData = byId.getValue(id)
}
