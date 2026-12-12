package com.example.game.meta

import androidx.compose.ui.graphics.Color
import com.example.game.assets.AssetLoader
import com.example.game.data.WeaponId
import com.example.game.data.WeaponRegistry
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Six Equipment Quality tiers (Section VI.1).
 * Strictly distinct from in-run Weapon Lv1..Lv5 and Equipment Enhance +0..+10.
 */
enum class ItemQuality(
    val rank: Int,
    val displayName: String,
    val color: Color,
    val baseStatMultiplier: Float,
    val subStatCount: Int,
    val hasSpecialEffect: Boolean,
    val sellLinhThach: Int
) {
    COMMON(
        rank = 0,
        displayName = "Phổ Thông",
        color = Color(0xFF9CA3AF),
        baseStatMultiplier = 1.00f,
        subStatCount = 0,
        hasSpecialEffect = false,
        sellLinhThach = 20
    ),
    UNCOMMON(
        rank = 1,
        displayName = "Tinh Lương",
        color = Color(0xFF4ADE80),
        baseStatMultiplier = 1.20f,
        subStatCount = 1,
        hasSpecialEffect = false,
        sellLinhThach = 45
    ),
    RARE(
        rank = 2,
        displayName = "Hiếm",
        color = Color(0xFF38BDF8),
        baseStatMultiplier = 1.45f,
        subStatCount = 2,
        hasSpecialEffect = false,
        sellLinhThach = 95
    ),
    EPIC(
        rank = 3,
        displayName = "Sử Thi",
        color = Color(0xFFC084FC),
        baseStatMultiplier = 1.75f,
        subStatCount = 2,
        hasSpecialEffect = true,
        sellLinhThach = 200
    ),
    LEGENDARY(
        rank = 4,
        displayName = "Huyền Thoại",
        color = Color(0xFFFFD700),
        baseStatMultiplier = 2.10f,
        subStatCount = 3,
        hasSpecialEffect = true,
        sellLinhThach = 420
    ),
    MYTHIC(
        rank = 5,
        displayName = "Thần Thoại",
        color = Color(0xFFFF3855),
        baseStatMultiplier = 2.55f,
        subStatCount = 3,
        hasSpecialEffect = true,
        sellLinhThach = 850
    );

    fun next(): ItemQuality? = entries.firstOrNull { it.rank == rank + 1 }

    companion object {
        fun fromNameOrDefault(raw: String?): ItemQuality =
            entries.firstOrNull { it.name == raw } ?: COMMON
    }
}

/**
 * Equipment slots (1 Main Weapon + 5 Accessories: Section VI & VII).
 */
enum class EquipmentSlot(val displayName: String, val isAccessory: Boolean) {
    WEAPON("Vũ Khí Chính", false),
    JADE_PENDANT("Ngọc Bội", true),
    RING_LEFT("Giới Chỉ Trái", true),
    RING_RIGHT("Giới Chỉ Phải", true),
    SPIRIT_TALISMAN("Linh Phù", true),
    BRACELET("Vòng Tay", true);

    companion object {
        val accessorySlots: List<EquipmentSlot> = listOf(
            JADE_PENDANT, RING_LEFT, RING_RIGHT, SPIRIT_TALISMAN, BRACELET
        )

        fun fromNameOrNull(raw: String?): EquipmentSlot? =
            entries.firstOrNull { it.name == raw }
    }
}

/**
 * Unified upgrade material types dropped from dungeons/elites/bosses and sold in Shop.
 */
enum class MaterialId(
    val displayName: String,
    val description: String,
    val assetKey: String,
    val accentColor: Color
) {
    ENHANCE_STONE(
        "Cường Hóa Thạch",
        "Nguyên liệu cơ bản dùng để cường hóa trang bị từ +0 đến +10.",
        AssetLoader.KEY_MAT_ENHANCE_STONE,
        Color(0xFFFF9F1C)
    ),
    SPIRIT_ESSENCE(
        "Linh Hồn Tinh Hoa",
        "Tinh hoa rơi từ Tinh Anh và Phó Bản 2+, dùng cho mốc cường hóa +4 trở lên.",
        AssetLoader.KEY_MAT_SPIRIT_ESSENCE,
        Color(0xFF38BDF8)
    ),
    DIVINE_CRYSTAL(
        "Thần Tinh Thạch",
        "Nguyên liệu cao cấp từ Liệt Diệm Sơn & Hàn Băng Cấm Địa, cần cho mốc +7 đến +10.",
        AssetLoader.KEY_MAT_DIVINE_CRYSTAL,
        Color(0xFFC084FC)
    ),
    CELESTIAL_CORE(
        "Thiên Đạo Hạch Tâm",
        "Nguyên liệu tối thượng rơi từ Thiên Ma Cổ Giới & Boss Địa Ngục, mở sức mạnh +9/+10.",
        AssetLoader.KEY_MAT_CELESTIAL_CORE,
        Color(0xFFFFD700)
    );

    companion object {
        fun fromNameOrNull(raw: String?): MaterialId? =
            entries.firstOrNull { it.name == raw }
    }
}

/**
 * Bounded, deterministic stat bonus container used for Equipment, Account Level, and Meta Aggregation.
 */
data class StatBonusBlock(
    val flatHp: Float = 0f,
    val hpPercent: Float = 0f,
    val damagePercent: Float = 0f,
    val armor: Float = 0f,
    val moveSpeedPercent: Float = 0f,
    val critRate: Float = 0f,
    val critDamage: Float = 0f,
    val cdr: Float = 0f,
    val areaPercent: Float = 0f,
    val projectileSpeedPercent: Float = 0f,
    val expGainPercent: Float = 0f,
    val magnetPercent: Float = 0f,
    val hpRegenPerSec: Float = 0f
) {
    operator fun plus(other: StatBonusBlock): StatBonusBlock = StatBonusBlock(
        flatHp = flatHp + other.flatHp,
        hpPercent = hpPercent + other.hpPercent,
        damagePercent = damagePercent + other.damagePercent,
        armor = armor + other.armor,
        moveSpeedPercent = moveSpeedPercent + other.moveSpeedPercent,
        critRate = critRate + other.critRate,
        critDamage = critDamage + other.critDamage,
        cdr = cdr + other.cdr,
        areaPercent = areaPercent + other.areaPercent,
        projectileSpeedPercent = projectileSpeedPercent + other.projectileSpeedPercent,
        expGainPercent = expGainPercent + other.expGainPercent,
        magnetPercent = magnetPercent + other.magnetPercent,
        hpRegenPerSec = hpRegenPerSec + other.hpRegenPerSec
    )

    fun scale(mult: Float): StatBonusBlock = StatBonusBlock(
        flatHp = flatHp * mult,
        hpPercent = hpPercent * mult,
        damagePercent = damagePercent * mult,
        armor = armor * mult,
        moveSpeedPercent = moveSpeedPercent * mult,
        critRate = critRate * mult,
        critDamage = critDamage * mult,
        cdr = cdr * mult,
        areaPercent = areaPercent * mult,
        projectileSpeedPercent = projectileSpeedPercent * mult,
        expGainPercent = expGainPercent * mult,
        magnetPercent = magnetPercent * mult,
        hpRegenPerSec = hpRegenPerSec * mult
    )

    fun summaryLines(): List<String> = buildList {
        if (damagePercent > 0.001f) add("Sát thương +${(damagePercent * 100f).roundToInt()}%")
        if (flatHp > 0.5f) add("Máu tối đa +${flatHp.roundToInt()}")
        if (hpPercent > 0.001f) add("Máu tối đa +${(hpPercent * 100f).roundToInt()}%")
        if (armor > 0.1f) add("Giáp +${armor.roundToInt()}")
        if (critRate > 0.001f) add("Tỷ lệ chí mạng +${(critRate * 100f).roundToInt()}%")
        if (critDamage > 0.001f) add("Sát thương chí mạng +${(critDamage * 100f).roundToInt()}%")
        if (cdr > 0.001f) add("Giảm hồi chiêu +${(cdr * 100f).roundToInt()}%")
        if (areaPercent > 0.001f) add("Phạm vi +${(areaPercent * 100f).roundToInt()}%")
        if (projectileSpeedPercent > 0.001f) add("Tốc độ đạn/đánh +${(projectileSpeedPercent * 100f).roundToInt()}%")
        if (moveSpeedPercent > 0.001f) add("Tốc độ chạy +${(moveSpeedPercent * 100f).roundToInt()}%")
        if (hpRegenPerSec > 0.05f) add("Hồi máu +${String.format("%.1f", hpRegenPerSec)}/s")
        if (magnetPercent > 0.001f) add("Bán kính hút EXP +${(magnetPercent * 100f).roundToInt()}%")
        if (expGainPercent > 0.001f) add("EXP nhận thêm +${(expGainPercent * 100f).roundToInt()}%")
    }

    companion object {
        val ZERO = StatBonusBlock()
    }
}

/**
 * Bounded special effect tags activated by Epic/Legendary/Mythic weapons & +9/+10 enhancements.
 * Executed cleanly inside WeaponCombatSystem using existing projectile & shockwave pools.
 */
enum class EquipmentSpecialEffect(val displayName: String, val description: String) {
    NONE("Không", ""),
    EXTRA_PROJECTILE_CHANCE(
        "Linh Kiếm Phân Thân",
        "18% xác suất phóng thêm +1 đạn/kiếm phụ mỗi lần xuất chiêu (tối đa +1)."
    ),
    SWORD_QI_BURST(
        "Kiếm Khí Xung Thiên",
        "Đòn chí mạng phóng sóng kiếm khí gây thêm 25% sát thương diện nhỏ (hồi 1.2s)."
    ),
    MYTHIC_RESONANCE(
        "Thần Binh Cộng Hưởng",
        "25% xác suất phóng thêm +1 đạn phụ & chí mạng kích nổ Thần Quang +35% sát thương (hồi 1.0s)."
    ),
    RING_CRIT_FURY(
        "Cuồng Bạo Giới Chỉ",
        "Mỗi đòn chí mạng tăng nhẹ sát thương bộc phát (+10% Crit DMG, không cộng dồn trùng)."
    ),
    PENDANT_GUARD(
        "Hộ Tâm Ngọc Bội",
        "Khi máu dưới 35%, tự động tăng hiệu quả hồi máu thêm +40%."
    ),
    TALISMAN_FLOW(
        "Tụ Linh Pháp Ấn",
        "Nhặt Linh Thạch hồi nhẹ +1% sát thương cộng hưởng trong thời gian ngắn (giới hạn an toàn)."
    ),
    BRACELET_SWIFT(
        "Phong Hành Chiến Hoàn",
        "Tăng nhẹ tốc độ đạn & phạm vi chiêu thức thêm +5%."
    );

    companion object {
        fun fromNameOrNone(raw: String?): EquipmentSpecialEffect =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

/**
 * Concrete owned equipment item stored in player inventory & save file.
 */
data class EquipmentInstance(
    val uid: String,
    val templateId: String,
    val slot: EquipmentSlot,
    val weaponId: WeaponId? = null,
    val name: String,
    val quality: ItemQuality,
    val enhanceLevel: Int = 0,
    val subStatSeed: Int = 1,
    val specialEffect: EquipmentSpecialEffect = EquipmentSpecialEffect.NONE
) {
    val displayTitle: String
        get() = if (enhanceLevel > 0) "$name +$enhanceLevel" else name

    val assetKey: String
        get() = when {
            weaponId != null -> AssetLoader.weaponKey(weaponId, evolved = quality == ItemQuality.MYTHIC || enhanceLevel >= 10)
            slot == EquipmentSlot.SPIRIT_TALISMAN -> {
                val highTier = quality.rank >= ItemQuality.EPIC.rank || enhanceLevel >= 6 || templateId == "acc_talisman_thai_cuc"
                AssetLoader.resolveKeyOrFallback(
                    if (highTier) AssetLoader.KEY_GEAR_ROBE_2 else AssetLoader.KEY_GEAR_ROBE_1,
                    templateId
                )
            }
            slot == EquipmentSlot.BRACELET -> {
                val highTier = quality.rank >= ItemQuality.EPIC.rank || enhanceLevel >= 6 || templateId == "acc_bracelet_kim_cuong"
                AssetLoader.resolveKeyOrFallback(
                    if (highTier) AssetLoader.KEY_GEAR_BELT_2 else AssetLoader.KEY_GEAR_BELT_1,
                    templateId
                )
            }
            slot == EquipmentSlot.RING_RIGHT -> {
                val highTier = quality.rank >= ItemQuality.EPIC.rank || enhanceLevel >= 6
                AssetLoader.resolveKeyOrFallback(
                    if (highTier) AssetLoader.KEY_GEAR_BOOTS_2 else AssetLoader.KEY_GEAR_BOOTS_1,
                    templateId
                )
            }
            slot.isAccessory -> templateId
            else -> AssetLoader.KEY_EXP_3
        }

    /** Computes deterministic effective stats for this item at its current (or overridden) enhance level. */
    fun computeStats(overrideEnhanceLevel: Int = enhanceLevel): StatBonusBlock {
        val lv = overrideEnhanceLevel.coerceIn(0, EquipmentEnhancementManager.MAX_ENHANCE_LEVEL)
        val base = EquipmentCatalog.baseStatsForTemplate(templateId, slot, weaponId)
        val qualityMult = quality.baseStatMultiplier
        // Each enhance level adds +8% base stats; +6 milestone grants extra +12%; +10 grants extra +15%
        var enhanceMult = 1.0f + lv * 0.08f
        if (lv >= 6) enhanceMult += 0.12f
        if (lv >= 10) enhanceMult += 0.15f

        var total = base.scale(qualityMult * enhanceMult)

        // Substats based on quality (0..3 substats) + +3 milestone bonus substat
        val subCount = quality.subStatCount
        if (subCount > 0) {
            val subBonus = EquipmentCatalog.subStatsForSeed(slot, subStatSeed, subCount, quality)
            val subScale = if (lv >= 3) 1.25f else 1.0f
            total += subBonus.scale(subScale)
        } else if (lv >= 3) {
            // Even Common items unlock a modest substat at +3 milestone
            total += EquipmentCatalog.subStatsForSeed(slot, subStatSeed, 1, ItemQuality.COMMON)
        }

        // +9 milestone enhances primary focus stat cleanly
        if (lv >= 9) {
            total += when (slot) {
                EquipmentSlot.WEAPON -> StatBonusBlock(damagePercent = 0.06f, critRate = 0.02f)
                EquipmentSlot.JADE_PENDANT -> StatBonusBlock(flatHp = 18f, armor = 2f)
                EquipmentSlot.RING_LEFT, EquipmentSlot.RING_RIGHT -> StatBonusBlock(critDamage = 0.10f, critRate = 0.02f)
                EquipmentSlot.SPIRIT_TALISMAN -> StatBonusBlock(cdr = 0.03f, expGainPercent = 0.05f)
                EquipmentSlot.BRACELET -> StatBonusBlock(moveSpeedPercent = 0.04f, areaPercent = 0.04f)
            }
        }
        return total
    }

    /** Effective special effect unlocked by quality or +9 enhancement milestone. */
    fun effectiveSpecialEffect(): EquipmentSpecialEffect {
        if (specialEffect != EquipmentSpecialEffect.NONE) return specialEffect
        if (enhanceLevel >= 9) {
            return when (slot) {
                EquipmentSlot.WEAPON -> EquipmentSpecialEffect.EXTRA_PROJECTILE_CHANCE
                EquipmentSlot.JADE_PENDANT -> EquipmentSpecialEffect.PENDANT_GUARD
                EquipmentSlot.RING_LEFT, EquipmentSlot.RING_RIGHT -> EquipmentSpecialEffect.RING_CRIT_FURY
                EquipmentSlot.SPIRIT_TALISMAN -> EquipmentSpecialEffect.TALISMAN_FLOW
                EquipmentSlot.BRACELET -> EquipmentSpecialEffect.BRACELET_SWIFT
            }
        }
        return EquipmentSpecialEffect.NONE
    }
}

/**
 * Single source of truth for Weapon & Accessory templates, quality effects, and rolling drops.
 */
object EquipmentCatalog {

    data class AccessoryTemplate(
        val templateId: String,
        val slot: EquipmentSlot,
        val name: String,
        val baseStats: StatBonusBlock,
        val specialEffect: EquipmentSpecialEffect
    )

    val accessoryTemplates: List<AccessoryTemplate> = listOf(
        AccessoryTemplate(
            "acc_jade_thanh_long", EquipmentSlot.JADE_PENDANT, "Thanh Long Ngọc Bội",
            StatBonusBlock(flatHp = 16f, armor = 1.5f, hpRegenPerSec = 0.4f),
            EquipmentSpecialEffect.PENDANT_GUARD
        ),
        AccessoryTemplate(
            "acc_jade_bach_ngoc", EquipmentSlot.JADE_PENDANT, "Bạch Ngọc Hộ Tâm Bội",
            StatBonusBlock(flatHp = 22f, armor = 1.0f, hpRegenPerSec = 0.6f),
            EquipmentSpecialEffect.PENDANT_GUARD
        ),
        AccessoryTemplate(
            "acc_ring_huyet_ngoc", EquipmentSlot.RING_LEFT, "Huyết Ngọc Giới Chỉ",
            StatBonusBlock(damagePercent = 0.04f, critRate = 0.02f, critDamage = 0.06f),
            EquipmentSpecialEffect.RING_CRIT_FURY
        ),
        AccessoryTemplate(
            "acc_ring_thien_loi", EquipmentSlot.RING_RIGHT, "Thiên Lôi Chiến Giới",
            StatBonusBlock(damagePercent = 0.05f, critRate = 0.025f, critDamage = 0.05f),
            EquipmentSpecialEffect.RING_CRIT_FURY
        ),
        AccessoryTemplate(
            "acc_talisman_tu_linh", EquipmentSlot.SPIRIT_TALISMAN, "Tụ Linh Bảo Phù",
            StatBonusBlock(expGainPercent = 0.06f, magnetPercent = 0.12f, cdr = 0.025f),
            EquipmentSpecialEffect.TALISMAN_FLOW
        ),
        AccessoryTemplate(
            "acc_talisman_thai_cuc", EquipmentSlot.SPIRIT_TALISMAN, "Thái Cực Hộ Mệnh Phù",
            StatBonusBlock(expGainPercent = 0.05f, magnetPercent = 0.15f, cdr = 0.03f),
            EquipmentSpecialEffect.TALISMAN_FLOW
        ),
        AccessoryTemplate(
            "acc_bracelet_tat_phong", EquipmentSlot.BRACELET, "Tật Phong Linh Hoàn",
            StatBonusBlock(moveSpeedPercent = 0.04f, areaPercent = 0.045f, projectileSpeedPercent = 0.05f),
            EquipmentSpecialEffect.BRACELET_SWIFT
        ),
        AccessoryTemplate(
            "acc_bracelet_kim_cuong", EquipmentSlot.BRACELET, "Kim Cương Chiến Hoàn",
            StatBonusBlock(moveSpeedPercent = 0.03f, areaPercent = 0.06f, projectileSpeedPercent = 0.06f),
            EquipmentSpecialEffect.BRACELET_SWIFT
        )
    )

    fun baseStatsForTemplate(templateId: String, slot: EquipmentSlot, weaponId: WeaponId?): StatBonusBlock {
        if (slot == EquipmentSlot.WEAPON && weaponId != null) {
            // Tailored attributes per weapon matching Section VI.4
            return when (weaponId) {
                WeaponId.THANH_PHONG_KIEM -> StatBonusBlock(damagePercent = 0.06f, projectileSpeedPercent = 0.06f, critRate = 0.02f, cdr = 0.02f)
                WeaponId.BAT_QUAI_LUAN -> StatBonusBlock(damagePercent = 0.05f, areaPercent = 0.06f, projectileSpeedPercent = 0.07f, flatHp = 10f)
                WeaponId.LIET_HOA_PHU -> StatBonusBlock(damagePercent = 0.07f, areaPercent = 0.07f, critDamage = 0.06f)
                WeaponId.NGU_LOI_CHU -> StatBonusBlock(damagePercent = 0.07f, cdr = 0.03f, critRate = 0.025f)
                WeaponId.BANG_PHACH_CHAM -> StatBonusBlock(damagePercent = 0.055f, projectileSpeedPercent = 0.08f, cdr = 0.025f)
                WeaponId.KHONG_TUOC_LINH -> StatBonusBlock(damagePercent = 0.05f, critRate = 0.04f, critDamage = 0.08f)
                WeaponId.HUYEN_THIET_DAO -> StatBonusBlock(damagePercent = 0.075f, areaPercent = 0.06f, armor = 1.5f)
                WeaponId.VAN_DOC_HO_LO -> StatBonusBlock(damagePercent = 0.06f, areaPercent = 0.08f, magnetPercent = 0.08f)
                WeaponId.THIEN_CANG_PHU -> StatBonusBlock(damagePercent = 0.075f, critDamage = 0.07f, flatHp = 12f)
                WeaponId.THAT_HUYEN_CAM -> StatBonusBlock(damagePercent = 0.055f, areaPercent = 0.07f, cdr = 0.03f, expGainPercent = 0.04f)
            }
        }
        return accessoryTemplates.firstOrNull { it.templateId == templateId }?.baseStats
            ?: StatBonusBlock(flatHp = 12f, damagePercent = 0.03f)
    }

    fun subStatsForSeed(slot: EquipmentSlot, seed: Int, count: Int, quality: ItemQuality): StatBonusBlock {
        val mult = 0.65f + quality.rank * 0.22f
        val pool: List<StatBonusBlock> = when (slot) {
            EquipmentSlot.WEAPON -> listOf(
                StatBonusBlock(damagePercent = 0.025f * mult),
                StatBonusBlock(critRate = 0.012f * mult),
                StatBonusBlock(critDamage = 0.04f * mult),
                StatBonusBlock(cdr = 0.012f * mult),
                StatBonusBlock(projectileSpeedPercent = 0.035f * mult)
            )
            EquipmentSlot.JADE_PENDANT -> listOf(
                StatBonusBlock(flatHp = 10f * mult),
                StatBonusBlock(armor = 1.0f * mult),
                StatBonusBlock(hpRegenPerSec = 0.35f * mult),
                StatBonusBlock(hpPercent = 0.03f * mult)
            )
            EquipmentSlot.RING_LEFT, EquipmentSlot.RING_RIGHT -> listOf(
                StatBonusBlock(damagePercent = 0.025f * mult),
                StatBonusBlock(critRate = 0.015f * mult),
                StatBonusBlock(critDamage = 0.05f * mult),
                StatBonusBlock(cdr = 0.01f * mult)
            )
            EquipmentSlot.SPIRIT_TALISMAN -> listOf(
                StatBonusBlock(expGainPercent = 0.035f * mult),
                StatBonusBlock(magnetPercent = 0.08f * mult),
                StatBonusBlock(cdr = 0.015f * mult),
                StatBonusBlock(flatHp = 8f * mult)
            )
            EquipmentSlot.BRACELET -> listOf(
                StatBonusBlock(moveSpeedPercent = 0.022f * mult),
                StatBonusBlock(areaPercent = 0.03f * mult),
                StatBonusBlock(projectileSpeedPercent = 0.035f * mult),
                StatBonusBlock(damagePercent = 0.02f * mult)
            )
        }
        var acc = StatBonusBlock.ZERO
        val start = (seed and 0x7FFFFFFF) % pool.size
        for (i in 0 until count.coerceAtMost(pool.size)) {
            acc += pool[(start + i) % pool.size]
        }
        return acc
    }

    fun weaponSpecialEffectForQuality(quality: ItemQuality): EquipmentSpecialEffect = when (quality) {
        ItemQuality.EPIC -> EquipmentSpecialEffect.EXTRA_PROJECTILE_CHANCE
        ItemQuality.LEGENDARY -> EquipmentSpecialEffect.SWORD_QI_BURST
        ItemQuality.MYTHIC -> EquipmentSpecialEffect.MYTHIC_RESONANCE
        else -> EquipmentSpecialEffect.NONE
    }

    fun createStarterWeapon(): EquipmentInstance = createWeaponInstance(
        weaponId = WeaponId.THANH_PHONG_KIEM,
        quality = ItemQuality.COMMON,
        uid = "starter_wp_sword",
        subStatSeed = 1
    )

    fun createWeaponInstance(
        weaponId: WeaponId,
        quality: ItemQuality,
        uid: String,
        enhanceLevel: Int = 0,
        subStatSeed: Int = (weaponId.ordinal + 1) * 13 + quality.rank * 7
    ): EquipmentInstance {
        val data = WeaponRegistry.get(weaponId)
        return EquipmentInstance(
            uid = uid,
            templateId = "wp_${weaponId.name.lowercase()}",
            slot = EquipmentSlot.WEAPON,
            weaponId = weaponId,
            name = data.name,
            quality = quality,
            enhanceLevel = enhanceLevel.coerceIn(0, EquipmentEnhancementManager.MAX_ENHANCE_LEVEL),
            subStatSeed = subStatSeed,
            specialEffect = weaponSpecialEffectForQuality(quality)
        )
    }

    fun createAccessoryInstance(
        template: AccessoryTemplate,
        quality: ItemQuality,
        uid: String,
        enhanceLevel: Int = 0,
        subStatSeed: Int = template.templateId.hashCode() and 0x7FFF
    ): EquipmentInstance {
        return EquipmentInstance(
            uid = uid,
            templateId = template.templateId,
            slot = template.slot,
            weaponId = null,
            name = template.name,
            quality = quality,
            enhanceLevel = enhanceLevel.coerceIn(0, EquipmentEnhancementManager.MAX_ENHANCE_LEVEL),
            subStatSeed = subStatSeed,
            specialEffect = if (quality.hasSpecialEffect) template.specialEffect else EquipmentSpecialEffect.NONE
        )
    }

    fun rollRandomDrop(
        quality: ItemQuality,
        uid: String,
        rng: Random = Random.Default
    ): EquipmentInstance {
        return if (rng.nextFloat() < 0.42f) {
            val w = WeaponId.entries[rng.nextInt(WeaponId.entries.size)]
            createWeaponInstance(w, quality, uid, subStatSeed = rng.nextInt(1, 9999))
        } else {
            val tpl = accessoryTemplates[rng.nextInt(accessoryTemplates.size)]
            createAccessoryInstance(tpl, quality, uid, subStatSeed = rng.nextInt(1, 9999))
        }
    }
}

/**
 * Equipment Enhancement System (+0 to +10, guaranteed 100% success, escalating costs).
 * Milestones at +3, +6, +9, +10 (Section VIII).
 */
data class EnhanceCost(
    val linhThach: Int,
    val materials: Map<MaterialId, Int>,
    val milestoneNote: String? = null
)

object EquipmentEnhancementManager {
    const val MAX_ENHANCE_LEVEL = 10

    fun costForNextLevel(item: EquipmentInstance): EnhanceCost? {
        if (item.enhanceLevel >= MAX_ENHANCE_LEVEL) return null
        val targetLv = item.enhanceLevel + 1
        val qualityFactor = 1.0f + item.quality.rank * 0.35f
        val baseGold = (45 * targetLv * targetLv * 0.55f + 35 * targetLv) * qualityFactor
        val mats = linkedMapOf<MaterialId, Int>()
        mats[MaterialId.ENHANCE_STONE] = (2 + targetLv * 2)
        if (targetLv >= 4) {
            mats[MaterialId.SPIRIT_ESSENCE] = (targetLv - 2)
        }
        if (targetLv >= 7) {
            mats[MaterialId.DIVINE_CRYSTAL] = (targetLv - 5)
        }
        if (targetLv >= 9) {
            mats[MaterialId.CELESTIAL_CORE] = (targetLv - 8)
        }
        val milestone = when (targetLv) {
            3 -> "Mốc +3: Mở khóa/tăng cường thuộc tính phụ +25%!"
            6 -> "Mốc +6: Tăng mạnh +12% hiệu quả thuộc tính chính!"
            9 -> "Mốc +9: Kích hoạt hiệu ứng đặc biệt & chỉ số đột phá!"
            10 -> "Mốc +10 TỐI ĐA: Bùng nổ +15% sức mạnh & hào quang Thần Binh!"
            else -> null
        }
        return EnhanceCost(
            linhThach = baseGold.roundToInt(),
            materials = mats,
            milestoneNote = milestone
        )
    }

    fun canAfford(cost: EnhanceCost, linhThach: Int, ownedMaterials: Map<MaterialId, Int>): Boolean {
        if (linhThach < cost.linhThach) return false
        return cost.materials.all { (mat, needed) -> (ownedMaterials[mat] ?: 0) >= needed }
    }
}
