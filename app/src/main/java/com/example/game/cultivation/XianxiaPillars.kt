package com.example.game.cultivation

import androidx.compose.ui.graphics.Color
import com.example.game.data.WeaponId
import com.example.game.meta.EquipmentInstance
import com.example.game.meta.ItemQuality
import com.example.game.meta.StatBonusBlock
import kotlin.math.roundToInt

// =============================================================================
// 1. NGŨ HÀNH & DỊ LINH CĂN (8 SPIRIT ROOTS MAPPED 1-TO-1 TO THE 10 WEAPONS)
// =============================================================================

enum class SpiritRootId(
    val displayName: String,
    val isVariantRoot: Boolean,
    val unlockTuViLevel: Int,
    val color: Color,
    val affectedWeapons: Set<WeaponId>,
    val weaponSummary: String
) {
    KIM("Kim Linh Căn", false, 1, Color(0xFFFFD700), setOf(WeaponId.HUYEN_THIET_DAO, WeaponId.THIEN_CANG_PHU), "Huyền Thiết Đao, Thiên Cang Phủ"),
    MOC("Mộc Linh Căn", false, 1, Color(0xFF4ADE80), setOf(WeaponId.VAN_DOC_HO_LO, WeaponId.THAT_HUYEN_CAM), "Vạn Độc Hồ Lô, Thất Huyền Cầm"),
    THUY("Thủy Linh Căn", false, 1, Color(0xFF38BDF8), setOf(WeaponId.BAT_QUAI_LUAN), "Bát Quái Luân"),
    HOA("Hỏa Linh Căn", false, 1, Color(0xFFFF6B2B), setOf(WeaponId.LIET_HOA_PHU), "Liệt Hỏa Phù"),
    THO("Thổ Linh Căn", false, 1, Color(0xFFD97706), setOf(WeaponId.KHONG_TUOC_LINH), "Khổng Tước Linh"),
    PHONG("Phong Dị Linh Căn", true, 5, Color(0xFF34F5A4), setOf(WeaponId.THANH_PHONG_KIEM), "Thanh Phong Kiếm"),
    LOI("Lôi Dị Linh Căn", true, 9, Color(0xFFC084FC), setOf(WeaponId.NGU_LOI_CHU), "Ngũ Lôi Chú"),
    BANG("Băng Dị Linh Căn", true, 13, Color(0xFF7DD3FC), setOf(WeaponId.BANG_PHACH_CHAM), "Băng Phách Châm");

    companion object {
        const val MAX_ROOT_LEVEL = 20

        fun forWeapon(weaponId: WeaponId): SpiritRootId =
            entries.first { weaponId in it.affectedWeapons }

        fun fromNameOrNull(raw: String?): SpiritRootId? =
            entries.firstOrNull { it.name == raw }
    }
}

object SpiritRootManager {
    fun upgradeCostLinhThach(currentLevel: Int, isVariant: Boolean): Int {
        val base = if (isVariant) 140 else 90
        return base + currentLevel * (if (isVariant) 95 else 65)
    }

    /** Exact weapon-specific elemental damage multiplier (+4% per root level, capped at +80%). */
    fun weaponElementalDamageBonus(weaponId: WeaponId, rootLevels: Map<SpiritRootId, Int>): Float {
        val root = SpiritRootId.forWeapon(weaponId)
        val lv = (rootLevels[root] ?: 0).coerceIn(0, SpiritRootId.MAX_ROOT_LEVEL)
        return lv * 0.04f
    }

    /** Small global resonance bonus across all upgraded roots (+1 HP & +0.1% Crit per total root level, bounded). */
    fun aggregateGlobalResonance(rootLevels: Map<SpiritRootId, Int>): StatBonusBlock {
        val totalLevels = rootLevels.values.sum().coerceAtMost(120)
        return StatBonusBlock(
            flatHp = (totalLevels * 1.0f).coerceAtMost(90f),
            critRate = (totalLevels * 0.0005f).coerceAtMost(0.05f)
        )
    }
}

// =============================================================================
// 2. SÁU TRỤ CỘT TU TIÊN (Mounts, Wings/Halos, Spirit Pets, Supreme Artifacts, Dharma Form, 3-to-1 Synthesis)
// =============================================================================

/** Pillar 2: Tọa Kỵ (5 Xianxia Mount Tiers). */
enum class MountTier(
    val tier: Int,
    val displayName: String,
    val color: Color,
    val moveSpeedBonus: Float,
    val flatHpBonus: Float,
    val contactDamageReduction: Float,
    val unlockTuViLevel: Int,
    val upgradeLinhThach: Int,
    val upgradeLinhThao: Int
) {
    THANH_TRUC_PHI_KIEM(1, "Thanh Trúc Phi Kiếm", Color(0xFF4ADE80), 0.04f, 15f, 0.04f, 1, 0, 0),
    BACH_NGOC_LIEN_DAI(2, "Bạch Ngọc Liên Đài", Color(0xFFE0F2FE), 0.08f, 35f, 0.08f, 5, 400, 15),
    THANH_LOAN(3, "Thanh Loan Thần Điểu", Color(0xFF38BDF8), 0.12f, 60f, 0.12f, 10, 950, 35),
    HOA_KY_LAN(4, "Hỏa Kỳ Lân", Color(0xFFFF6B2B), 0.16f, 90f, 0.16f, 16, 1800, 65),
    THAI_CO_THAN_LONG(5, "Thái Cổ Thần Long", Color(0xFFFFD700), 0.22f, 130f, 0.22f, 22, 3200, 110);

    fun next(): MountTier? = entries.firstOrNull { it.tier == tier + 1 }

    companion object {
        fun forTier(tier: Int): MountTier = entries.firstOrNull { it.tier == tier } ?: THANH_TRUC_PHI_KIEM
    }
}

/** Pillar 3: Tiên Dực & Đạo Hoàn (5 Tiers worn behind Hero). */
enum class WingHaloTier(
    val tier: Int,
    val displayName: String,
    val color: Color,
    val damageBonus: Float,
    val cdrBonus: Float,
    val unlockTuViLevel: Int,
    val upgradeLinhThach: Int,
    val upgradeTienTinh: Int
) {
    THANH_QUANG_HOAN(1, "Thanh Quang Đạo Hoàn", Color(0xFF94A3B8), 0.03f, 0.02f, 1, 0, 0),
    LINH_VU_TIEN_DUC(2, "Linh Vũ Tiên Dực", Color(0xFF4ADE80), 0.07f, 0.04f, 6, 480, 4),
    TU_TIEU_DAO_HOAN(3, "Tử Tiêu Đạo Hoàn", Color(0xFFC084FC), 0.12f, 0.06f, 12, 1100, 8),
    KIM_PHUONG_THAN_DUC(4, "Kim Phượng Thần Dực", Color(0xFFFFD700), 0.18f, 0.09f, 18, 2200, 14),
    HONG_MONG_THAI_CUC_HOAN(5, "Hồng Mông Thái Cực Hoàn", Color(0xFF00F0FF), 0.25f, 0.12f, 25, 3800, 22);

    fun next(): WingHaloTier? = entries.firstOrNull { it.tier == tier + 1 }

    companion object {
        fun forTier(tier: Int): WingHaloTier = entries.firstOrNull { it.tier == tier } ?: THANH_QUANG_HOAN
    }
}

/** Pillar 4: Linh Sủng (5 Spirit Pet evolutions flying beside Hero & auto-attacking!). */
enum class SpiritPetTier(
    val tier: Int,
    val displayName: String,
    val color: Color,
    val critBonus: Float,
    val magnetBonus: Float,
    val boltDamageBase: Float,
    val attackIntervalSec: Float,
    val unlockTuViLevel: Int,
    val upgradeLinhThach: Int,
    val upgradeLinhThao: Int
) {
    THANH_HO(1, "Tiểu Thanh Hồ", Color(0xFF34F5A4), 0.03f, 0.10f, 14f, 1.85f, 1, 0, 0),
    LINH_HAC(2, "Bạch Ngọc Linh Hạc", Color(0xFF38BDF8), 0.06f, 0.18f, 22f, 1.55f, 6, 450, 18),
    BANG_PHUONG(3, "Hàn Băng Linh Phượng", Color(0xFF7DD3FC), 0.09f, 0.26f, 32f, 1.30f, 12, 1050, 40),
    LOI_KY_LAN(4, "Cửu Thiên Lôi Lân", Color(0xFFC084FC), 0.12f, 0.34f, 46f, 1.10f, 18, 2000, 75),
    HON_DON_LONG(5, "Hỗn Độn Ấu Long", Color(0xFFFFD700), 0.16f, 0.45f, 64f, 0.90f, 24, 3500, 120);

    fun next(): SpiritPetTier? = entries.firstOrNull { it.tier == tier + 1 }

    companion object {
        fun forTier(tier: Int): SpiritPetTier = entries.firstOrNull { it.tier == tier } ?: THANH_HO
    }
}

/** Pillar 5: Tiên Thiên Chí Bảo (Active Skill usable inside combat with 30-42s cooldown). */
enum class SupremeArtifactId(
    val displayName: String,
    val shortTitle: String,
    val description: String,
    val color: Color,
    val cooldownSec: Float,
    val unlockTuViLevel: Int
) {
    DONG_HOANG_CHUNG(
        "Đông Hoàng Chung", "Đông Hoàng",
        "Chấn chuông định thiên: Choáng toàn bộ quái quanh 360px trong 2.4s & gây sát thương lớn.",
        Color(0xFFFFD700), 34f, 1
    ),
    HIEN_VIEN_DINH(
        "Hiên Viên Đỉnh", "Hiên Viên",
        "Hồi ngay 35% Max HP & kích nổ vòng lửa thanh tẩy đạn địch xung quanh.",
        Color(0xFFFF6B2B), 38f, 6
    ),
    TRU_TIEN_KIEM_TRAN(
        "Tru Tiên Kiếm Trận", "Tru Tiên",
        "Triệu hồi 12 thanh Tru Tiên Kiếm giáng sát thương cực lớn trên phạm vi 420px.",
        Color(0xFF38BDF8), 36f, 11
    ),
    HON_DON_CHAU(
        "Hỗn Độn Châu", "Hỗn Độn",
        "Hút toàn bộ Linh Thạch EXP trên bản đồ & bùng nổ sát thương Hỗn Độn.",
        Color(0xFFC084FC), 40f, 16
    ),
    THAI_CUC_DO(
        "Thái Cực Đồ", "Thái Cực",
        "Bất tử 2.5s, xóa toàn bộ đạn địch & làm chậm 50% mọi quái trong 4s.",
        Color(0xFF34F5A4), 42f, 21
    );

    companion object {
        fun fromNameOrDefault(raw: String?): SupremeArtifactId =
            entries.firstOrNull { it.name == raw } ?: DONG_HOANG_CHUNG
    }
}

/** Pillar 6: Pháp Tướng Thiên Địa (Charged by Đạo Vận 0..100 -> 8s transformation: x3 DMG, x1.5 Area, Invuln!). */
enum class DharmaFormId(
    val displayName: String,
    val color: Color,
    val unlockTuViLevel: Int
) {
    KIEM_TIEN_PHAP_TUONG("Kiếm Tiên Pháp Tướng", Color(0xFF38BDF8), 1),
    KIM_THAN_PHAP_TUONG("Bất Diệt Kim Thân", Color(0xFFFFD700), 8),
    THIEN_LOI_PHAP_TUONG("Cửu Thiên Lôi Đế", Color(0xFFC084FC), 16),
    HONG_MONG_PHAP_TUONG("Hồng Mông Đạo Tôn", Color(0xFF00F0FF), 24);

    companion object {
        const val MAX_DAO_VAN = 100f
        const val DURATION_SEC = 8.0f
        const val DAMAGE_MULTIPLIER = 3.0f
        const val AREA_MULTIPLIER = 1.5f

        fun fromNameOrDefault(raw: String?): DharmaFormId =
            entries.firstOrNull { it.name == raw } ?: KIEM_TIEN_PHAP_TUONG
    }
}

/**
 * Pillar 1 Extension: 7-Tier Xianxia Equipment Quality Naming & Safe 3-Into-1 Synthesis (Hợp Thành).
 * Never consumes currently equipped weapon or accessories!
 */
object EquipmentSynthesisManager {

    /** Maps existing 6 ItemQuality tiers + Mythic+10 to authentic Xianxia artifact ranks. */
    fun xianxiaRankName(quality: ItemQuality, enhanceLevel: Int): String = when {
        quality == ItemQuality.MYTHIC && enhanceLevel >= 9 -> "Hồng Mông Chí Bảo"
        quality == ItemQuality.MYTHIC -> "Thần Khí"
        quality == ItemQuality.LEGENDARY -> "Tiên Khí"
        quality == ItemQuality.EPIC -> "Pháp Khí"
        quality == ItemQuality.RARE -> "Bảo Khí"
        quality == ItemQuality.UNCOMMON -> "Linh Khí"
        else -> "Phàm Khí"
    }

    data class SynthesisCandidate(
        val slot: com.example.game.meta.EquipmentSlot,
        val quality: ItemQuality,
        val items: List<EquipmentInstance>
    )

    /** Finds groups of 3+ unequipped items sharing exact slot & quality that can merge into next quality! */
    fun findSynthesizableGroups(
        inventory: List<EquipmentInstance>,
        equippedUids: Set<String>
    ): List<SynthesisCandidate> {
        return inventory
            .filter { it.uid !in equippedUids && it.quality.next() != null }
            .groupBy { it.slot to it.quality }
            .filter { (_, list) -> list.size >= 3 }
            .map { (key, list) -> SynthesisCandidate(key.first, key.second, list.take(3)) }
    }

    /** Merges 3 identical-slot & identical-quality unequipped items into 1 next-tier item. */
    fun synthesizeThreeIntoOne(
        inventory: List<EquipmentInstance>,
        equippedUids: Set<String>,
        candidate: SynthesisCandidate,
        newUid: String
    ): Pair<List<EquipmentInstance>, EquipmentInstance>? {
        val nextQuality = candidate.quality.next() ?: return null
        val consumedUids = candidate.items.map { it.uid }.toSet()
        if (consumedUids.size < 3 || consumedUids.any { it in equippedUids }) return null
        val verified = inventory.filter { it.uid in consumedUids }
        if (verified.size < 3) return null

        val base = verified.first()
        val upgraded = base.copy(
            uid = newUid,
            quality = nextQuality,
            enhanceLevel = verified.maxOf { it.enhanceLevel }
        )
        val remaining = inventory.filterNot { it.uid in consumedUids } + upgraded
        return remaining to upgraded
    }
}

// =============================================================================
// 3. TỤ LINH TRẬN — AFK OFFLINE CULTIVATION ARRAY (Section X)
// =============================================================================

/**
 * Injectable time source so AFK calculations run offline cleanly today and can be swapped
 * to a server-authoritative NTP/backend timestamp provider in the future without touching logic.
 */
interface TimeSourceProvider {
    fun currentTimeMs(): Long
    val isServerAuthoritative: Boolean
}

class LocalSystemTimeProvider : TimeSourceProvider {
    override fun currentTimeMs(): Long = System.currentTimeMillis()
    override val isServerAuthoritative: Boolean = false
}

data class AfkRewardPreview(
    val accumulatedMinutes: Int,
    val maxHours: Int,
    val linhThach: Int,
    val linhThao: Int,
    val gearShards: Int,
    val tuViBonus: Int,
    val clockTamperDetected: Boolean
)

object AfkSpiritArrayManager {
    const val MAX_AFK_HOURS = 12
    const val MAX_AFK_MS = MAX_AFK_HOURS * 3_600_000L

    fun previewRewards(
        tuViLevel: Int,
        lastClaimMs: Long,
        highestObservedMs: Long,
        nowMs: Long
    ): AfkRewardPreview {
        // Basic offline anti-clock-rollback check: if system clock went backwards below highestObservedMs,
        // yield 0 until clock catches up (note: full tamper immunity requires server-authoritative TimeSourceProvider).
        if (lastClaimMs <= 0L || nowMs < highestObservedMs - 60_000L || nowMs < lastClaimMs) {
            return AfkRewardPreview(
                accumulatedMinutes = 0,
                maxHours = MAX_AFK_HOURS,
                linhThach = 0,
                linhThao = 0,
                gearShards = 0,
                tuViBonus = 0,
                clockTamperDetected = nowMs < highestObservedMs - 60_000L
            )
        }
        val elapsedMs = (nowMs - lastClaimMs).coerceIn(0L, MAX_AFK_MS)
        val minutes = (elapsedMs / 60_000L).toInt()
        if (minutes <= 0) {
            return AfkRewardPreview(0, MAX_AFK_HOURS, 0, 0, 0, 0, false)
        }
        val majorIdx = TuViProgressionConfig.resolveRealm(tuViLevel).majorRealmIndex
        val realmFactor = 1f + (majorIdx - 1) * 0.22f
        val hours = minutes / 60f

        return AfkRewardPreview(
            accumulatedMinutes = minutes,
            maxHours = MAX_AFK_HOURS,
            linhThach = (hours * 32f * realmFactor).roundToInt().coerceAtLeast(1),
            linhThao = (hours * 3.5f * realmFactor).roundToInt(),
            gearShards = (hours * 2.2f * realmFactor).roundToInt(),
            tuViBonus = (hours * 16f * realmFactor).roundToInt(),
            clockTamperDetected = false
        )
    }
}
