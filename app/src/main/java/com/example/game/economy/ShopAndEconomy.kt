package com.example.game.economy

import androidx.compose.ui.graphics.Color
import com.example.game.assets.AssetLoader
import com.example.game.core.SaveProfile
import com.example.game.data.WeaponId
import com.example.game.data.WeaponRegistry
import com.example.game.meta.AccountProgressionManager
import com.example.game.meta.EquipmentCatalog
import com.example.game.meta.EquipmentInstance
import com.example.game.meta.EquipmentSlot
import com.example.game.meta.ItemQuality
import com.example.game.meta.MaterialId
import kotlin.random.Random

/**
 * Dual-currency economy (Section IX):
 * - LINH_THACH: Free earned gameplay currency.
 * - TIEN_NGOC: Premium currency (separates earned milestone rewards vs future Play Billing IAP).
 */
enum class CurrencyType(val displayName: String, val accentColor: Color) {
    LINH_THACH("Linh Thạch", Color(0xFF38BDF8)),
    TIEN_NGOC("Tiên Ngọc", Color(0xFFFFD700));

    companion object {
        fun fromNameOrDefault(raw: String?): CurrencyType =
            entries.firstOrNull { it.name == raw } ?: LINH_THACH
    }
}

enum class ShopTab(val title: String) {
    WEAPONS("Vũ Khí"),
    ACCESSORIES("Trang Sức"),
    ITEMS("Vật Phẩm"),
    TIEN_NGOC("Tiên Ngọc")
}

sealed class ShopOfferReward {
    data class WeaponGrant(val weaponId: WeaponId, val quality: ItemQuality) : ShopOfferReward()
    data class AccessoryGrant(val template: EquipmentCatalog.AccessoryTemplate, val quality: ItemQuality) : ShopOfferReward()
    data class MaterialPack(val materials: Map<MaterialId, Int>) : ShopOfferReward()
    data class MysteryGearChest(val minQuality: ItemQuality, val maxQuality: ItemQuality) : ShopOfferReward()
    data class CosmeticUnlock(val cosmeticId: String, val displayName: String) : ShopOfferReward()
    data class BillingTienNgocPack(val skuId: String, val tienNgocAmount: Int, val displayPriceVnd: String) : ShopOfferReward()
}

data class ShopOffer(
    val id: String,
    val tab: ShopTab,
    val title: String,
    val subtitle: String,
    val assetKey: String,
    val quality: ItemQuality,
    val currency: CurrencyType,
    val price: Int,
    val minAccountLevel: Int = 1,
    val statCategoryTag: String = "Tất cả",
    val reward: ShopOfferReward
)

data class TransactionRecord(
    val id: String,
    val timestampMs: Long,
    val offerId: String,
    val title: String,
    val currency: CurrencyType,
    val amount: Int,
    val summary: String
)

/**
 * Payment verification hook prepared for future Google Play Billing + backend verification.
 * Offline implementation NEVER simulates a successful real-money transaction (Section IX.3).
 */
sealed class BillingPurchaseResult {
    data class UnavailableOffline(val message: String) : BillingPurchaseResult()
    data class VerifiedSuccess(val orderId: String, val tienNgocGranted: Int) : BillingPurchaseResult()
    data class Failed(val reason: String) : BillingPurchaseResult()
}

interface BillingProvider {
    fun requestTienNgocPack(skuId: String): BillingPurchaseResult
}

class OfflineSafeBillingProvider : BillingProvider {
    override fun requestTienNgocPack(skuId: String): BillingPurchaseResult =
        BillingPurchaseResult.UnavailableOffline(
            "Chức năng nạp Tiên Ngọc ($skuId) yêu cầu kết nối Google Play Billing & xác minh máy chủ. " +
                "Hệ thống hiện ở chế độ offline nên không tạo giao dịch giả lập."
        )
}

sealed class PurchaseOutcome {
    data class Success(val updatedProfile: SaveProfile, val message: String, val grantedItem: EquipmentInstance? = null) : PurchaseOutcome()
    data class Rejected(val reason: String) : PurchaseOutcome()
}

/**
 * Atomic Shop & Currency Manager (Section IX & X).
 * Guarantees: no negative balances, no deducting without granting, no duplicate purchase of unique owned/equipped items.
 */
object ShopManager {

    const val MAX_HISTORY_RECORDS = 50

    val allOffers: List<ShopOffer> = buildList {
        // --- TAB 1: WEAPONS (all 10 existing Xianxia weapons across balanced tiers) ---
        val weaponOffersSpec = listOf(
            Triple(WeaponId.THANH_PHONG_KIEM, ItemQuality.UNCOMMON, 180),
            Triple(WeaponId.BAT_QUAI_LUAN, ItemQuality.UNCOMMON, 200),
            Triple(WeaponId.LIET_HOA_PHU, ItemQuality.RARE, 380),
            Triple(WeaponId.NGU_LOI_CHU, ItemQuality.RARE, 400),
            Triple(WeaponId.BANG_PHACH_CHAM, ItemQuality.RARE, 390),
            Triple(WeaponId.KHONG_TUOC_LINH, ItemQuality.EPIC, 820),
            Triple(WeaponId.HUYEN_THIET_DAO, ItemQuality.EPIC, 860),
            Triple(WeaponId.VAN_DOC_HO_LO, ItemQuality.EPIC, 840),
            Triple(WeaponId.THIEN_CANG_PHU, ItemQuality.LEGENDARY, 1850),
            Triple(WeaponId.THAT_HUYEN_CAM, ItemQuality.LEGENDARY, 1900)
        )
        weaponOffersSpec.forEach { (wId, qual, price) ->
            val data = WeaponRegistry.get(wId)
            val minLv = when (qual) {
                ItemQuality.UNCOMMON -> 1
                ItemQuality.RARE -> 3
                ItemQuality.EPIC -> 6
                ItemQuality.LEGENDARY -> 14
                else -> 1
            }
            add(
                ShopOffer(
                    id = "shop_wp_${wId.name.lowercase()}_${qual.name.lowercase()}",
                    tab = ShopTab.WEAPONS,
                    title = "${data.name} (${qual.displayName})",
                    subtitle = data.mechanicTag,
                    assetKey = AssetLoader.weaponKey(wId, evolved = qual == ItemQuality.MYTHIC),
                    quality = qual,
                    currency = CurrencyType.LINH_THACH,
                    price = price,
                    minAccountLevel = minLv,
                    statCategoryTag = "Sát thương",
                    reward = ShopOfferReward.WeaponGrant(wId, qual)
                )
            )
        }

        // --- TAB 2: ACCESSORIES (Ngọc Bội, Giới Chỉ, Linh Phù, Vòng Tay) ---
        val accQualities = listOf(
            ItemQuality.UNCOMMON to 160,
            ItemQuality.RARE to 360,
            ItemQuality.EPIC to 780
        )
        EquipmentCatalog.accessoryTemplates.forEachIndexed { idx, tpl ->
            val (qual, price) = accQualities[idx % accQualities.size]
            val statCat = when (tpl.slot) {
                EquipmentSlot.JADE_PENDANT -> "Sinh tồn"
                EquipmentSlot.RING_LEFT, EquipmentSlot.RING_RIGHT -> "Chí mạng"
                EquipmentSlot.SPIRIT_TALISMAN -> "Tiện ích"
                EquipmentSlot.BRACELET -> "Tốc độ"
                else -> "Tất cả"
            }
            val minLv = if (qual == ItemQuality.EPIC) 6 else if (qual == ItemQuality.RARE) 3 else 1
            val preview = EquipmentCatalog.createAccessoryInstance(tpl, qual, "preview_${tpl.templateId}")
            add(
                ShopOffer(
                    id = "shop_acc_${tpl.templateId}_${qual.name.lowercase()}",
                    tab = ShopTab.ACCESSORIES,
                    title = "${tpl.name} (${qual.displayName})",
                    subtitle = "${tpl.slot.displayName} • ${preview.computeStats().summaryLines().take(2).joinToString(" • ")}",
                    assetKey = preview.assetKey,
                    quality = qual,
                    currency = CurrencyType.LINH_THACH,
                    price = price,
                    minAccountLevel = minLv,
                    statCategoryTag = statCat,
                    reward = ShopOfferReward.AccessoryGrant(tpl, qual)
                )
            )
        }

        // --- TAB 3: ITEMS & MATERIALS ---
        add(
            ShopOffer(
                id = "shop_mat_stone_10",
                tab = ShopTab.ITEMS,
                title = "Túi Cường Hóa Thạch x10",
                subtitle = "Dùng cường hóa vũ khí & trang sức từ +0 đến +10.",
                assetKey = MaterialId.ENHANCE_STONE.assetKey,
                quality = ItemQuality.UNCOMMON,
                currency = CurrencyType.LINH_THACH,
                price = 120,
                minAccountLevel = 1,
                reward = ShopOfferReward.MaterialPack(mapOf(MaterialId.ENHANCE_STONE to 10))
            )
        )
        add(
            ShopOffer(
                id = "shop_mat_essence_5",
                tab = ShopTab.ITEMS,
                title = "Linh Hồn Tinh Hoa x5",
                subtitle = "Nguyên liệu cần cho mốc cường hóa +4 trở lên.",
                assetKey = MaterialId.SPIRIT_ESSENCE.assetKey,
                quality = ItemQuality.RARE,
                currency = CurrencyType.LINH_THACH,
                price = 220,
                minAccountLevel = 4,
                reward = ShopOfferReward.MaterialPack(mapOf(MaterialId.SPIRIT_ESSENCE to 5))
            )
        )
        add(
            ShopOffer(
                id = "shop_mat_crystal_3",
                tab = ShopTab.ITEMS,
                title = "Thần Tinh Thạch x3",
                subtitle = "Nguyên liệu cao cấp cần cho mốc cường hóa +7 đến +10.",
                assetKey = MaterialId.DIVINE_CRYSTAL.assetKey,
                quality = ItemQuality.EPIC,
                currency = CurrencyType.LINH_THACH,
                price = 420,
                minAccountLevel = 12,
                reward = ShopOfferReward.MaterialPack(mapOf(MaterialId.DIVINE_CRYSTAL to 3))
            )
        )
        add(
            ShopOffer(
                id = "shop_mat_core_1",
                tab = ShopTab.ITEMS,
                title = "Thiên Đạo Hạch Tâm x1",
                subtitle = "Nguyên liệu tối thượng mở mốc cường hóa +9 / +10.",
                assetKey = MaterialId.CELESTIAL_CORE.assetKey,
                quality = ItemQuality.LEGENDARY,
                currency = CurrencyType.LINH_THACH,
                price = 680,
                minAccountLevel = 16,
                reward = ShopOfferReward.MaterialPack(mapOf(MaterialId.CELESTIAL_CORE to 1))
            )
        )
        add(
            ShopOffer(
                id = "shop_chest_rare_epic",
                tab = ShopTab.ITEMS,
                title = "Bảo Rương Tiên Gia (Hiếm → Sử Thi)",
                subtitle = "Mở ngẫu nhiên 1 Vũ Khí hoặc Trang Sức phẩm chất Hiếm hoặc Sử Thi.",
                assetKey = AssetLoader.KEY_CHEST_CLOSED,
                quality = ItemQuality.EPIC,
                currency = CurrencyType.LINH_THACH,
                price = 480,
                minAccountLevel = 3,
                reward = ShopOfferReward.MysteryGearChest(ItemQuality.RARE, ItemQuality.EPIC)
            )
        )

        // --- TAB 4: TIÊN NGỌC (Cosmetics, Special Weapon FX, & Honest Billing SKU Stubs) ---
        add(
            ShopOffer(
                id = "shop_cosmetic_kim_long_robe",
                tab = ShopTab.TIEN_NGOC,
                title = "Đạo Bào Kim Long Chí Tôn",
                subtitle = "Ngoại hình độc quyền cho nhân vật trên giao diện chính & hồ sơ.",
                assetKey = AssetLoader.KEY_HERO_KIM_LONG,
                quality = ItemQuality.LEGENDARY,
                currency = CurrencyType.TIEN_NGOC,
                price = 120,
                reward = ShopOfferReward.CosmeticUnlock("kim_long_robe", "Đạo Bào Kim Long Chí Tôn")
            )
        )
        add(
            ShopOffer(
                id = "shop_cosmetic_thanh_y",
                tab = ShopTab.TIEN_NGOC,
                title = "Thanh Y Kiếm Khách",
                subtitle = "Ngoại trang đạo bào thanh y cổ điển — mở khóa bằng Linh Thạch!",
                assetKey = AssetLoader.KEY_SKIN_THANH_Y,
                quality = ItemQuality.RARE,
                currency = CurrencyType.LINH_THACH,
                price = 450,
                reward = ShopOfferReward.CosmeticUnlock("skin_thanh_y", "Thanh Y Kiếm Khách")
            )
        )
        add(
            ShopOffer(
                id = "shop_cosmetic_lang_khach",
                tab = ShopTab.TIEN_NGOC,
                title = "Đấu Lạp Lãng Khách",
                subtitle = "Ngoại trang hiệp khách giang hồ đội nón trúc — mở khóa bằng Linh Thạch!",
                assetKey = AssetLoader.KEY_SKIN_LANG_KHACH,
                quality = ItemQuality.EPIC,
                currency = CurrencyType.LINH_THACH,
                price = 750,
                reward = ShopOfferReward.CosmeticUnlock("skin_lang_khach", "Đấu Lạp Lãng Khách")
            )
        )
        add(
            ShopOffer(
                id = "shop_cosmetic_tu_kim",
                tab = ShopTab.TIEN_NGOC,
                title = "Tử Kim Đạo Tôn",
                subtitle = "Ngoại trang chiến giáp Tử Kim kèm vòng Bát Quái Thần Quang.",
                assetKey = AssetLoader.KEY_SKIN_TU_KIM,
                quality = ItemQuality.LEGENDARY,
                currency = CurrencyType.TIEN_NGOC,
                price = 150,
                reward = ShopOfferReward.CosmeticUnlock("skin_tu_kim", "Tử Kim Đạo Tôn")
            )
        )
        add(
            ShopOffer(
                id = "shop_cosmetic_van_kiem",
                tab = ShopTab.TIEN_NGOC,
                title = "Vạn Kiếm Tiên Đế",
                subtitle = "Ngoại trang Thần Thoại tối thượng với vòng linh kiếm & lôi điện quanh thân.",
                assetKey = AssetLoader.KEY_SKIN_VAN_KIEM,
                quality = ItemQuality.MYTHIC,
                currency = CurrencyType.TIEN_NGOC,
                price = 220,
                reward = ShopOfferReward.CosmeticUnlock("skin_van_kiem", "Vạn Kiếm Tiên Đế")
            )
        )
        add(
            ShopOffer(
                id = "shop_tn_sword_legendary",
                tab = ShopTab.TIEN_NGOC,
                title = "Thanh Phong Kiếm (Huyền Thoại)",
                subtitle = "Vũ khí Huyền Thoại — người chơi miễn phí vẫn có thể săn từ Phó Bản 3–5.",
                assetKey = AssetLoader.KEY_WP_SWORD,
                quality = ItemQuality.LEGENDARY,
                currency = CurrencyType.TIEN_NGOC,
                price = 260,
                reward = ShopOfferReward.WeaponGrant(WeaponId.THANH_PHONG_KIEM, ItemQuality.LEGENDARY)
            )
        )
        add(
            ShopOffer(
                id = "sku_tien_ngoc_100",
                tab = ShopTab.TIEN_NGOC,
                title = "Gói 100 Tiên Ngọc",
                subtitle = "Chuẩn bị Google Play Billing • Chưa kích hoạt nạp tiền thật khi offline.",
                assetKey = AssetLoader.KEY_CURRENCY_TIEN_NGOC,
                quality = ItemQuality.EPIC,
                currency = CurrencyType.TIEN_NGOC,
                price = 0,
                reward = ShopOfferReward.BillingTienNgocPack("com.spin.evo.tien_ngoc_100", 100, "25.000₫")
            )
        )
        add(
            ShopOffer(
                id = "sku_tien_ngoc_500",
                tab = ShopTab.TIEN_NGOC,
                title = "Gói 500 Tiên Ngọc",
                subtitle = "Chuẩn bị Google Play Billing • Xác minh giao dịch qua máy chủ khi phát hành.",
                assetKey = AssetLoader.KEY_CURRENCY_TIEN_NGOC,
                quality = ItemQuality.LEGENDARY,
                currency = CurrencyType.TIEN_NGOC,
                price = 0,
                reward = ShopOfferReward.BillingTienNgocPack("com.spin.evo.tien_ngoc_500", 500, "109.000₫")
            )
        )
    }

    fun offersForTab(tab: ShopTab): List<ShopOffer> = allOffers.filter { it.tab == tab }

    fun isOfferAlreadyOwned(offer: ShopOffer, profile: SaveProfile): Boolean = when (val r = offer.reward) {
        is ShopOfferReward.WeaponGrant -> profile.inventory.any {
            it.slot == EquipmentSlot.WEAPON && it.weaponId == r.weaponId && it.quality.rank >= r.quality.rank
        }
        is ShopOfferReward.AccessoryGrant -> profile.inventory.any {
            it.templateId == r.template.templateId && it.quality.rank >= r.quality.rank
        }
        is ShopOfferReward.CosmeticUnlock -> r.cosmeticId in profile.unlockedCosmetics
        else -> false
    }

    fun isOfferEquipped(offer: ShopOffer, profile: SaveProfile): Boolean {
        val equippedIds = buildSet {
            profile.equippedWeaponUid?.let { add(it) }
            addAll(profile.equippedAccessories.values)
        }
        return when (val r = offer.reward) {
            is ShopOfferReward.WeaponGrant -> profile.inventory.any {
                it.uid in equippedIds && it.weaponId == r.weaponId && it.quality == r.quality
            }
            is ShopOfferReward.AccessoryGrant -> profile.inventory.any {
                it.uid in equippedIds && it.templateId == r.template.templateId && it.quality == r.quality
            }
            is ShopOfferReward.CosmeticUnlock -> profile.equippedCosmeticId == r.cosmeticId
            else -> false
        }
    }

    /**
     * Executes an atomic purchase: verifies level, ownership, balance, then deducts & grants in one step.
     */
    fun purchase(
        profile: SaveProfile,
        offer: ShopOffer,
        billingProvider: BillingProvider = OfflineSafeBillingProvider(),
        nowMs: Long = System.currentTimeMillis(),
        rng: Random = Random.Default
    ): PurchaseOutcome {
        // 1. Real-money IAP packs MUST go through verified BillingProvider (never fake success!)
        if (offer.reward is ShopOfferReward.BillingTienNgocPack) {
            return when (val res = billingProvider.requestTienNgocPack(offer.reward.skuId)) {
                is BillingPurchaseResult.UnavailableOffline -> PurchaseOutcome.Rejected(res.message)
                is BillingPurchaseResult.Failed -> PurchaseOutcome.Rejected(res.reason)
                is BillingPurchaseResult.VerifiedSuccess -> {
                    val tx = TransactionRecord(
                        id = "tx_${nowMs}_${rng.nextInt(1000, 9999)}",
                        timestampMs = nowMs,
                        offerId = offer.id,
                        title = offer.title,
                        currency = CurrencyType.TIEN_NGOC,
                        amount = res.tienNgocGranted,
                        summary = "Nạp xác minh (${res.orderId})"
                    )
                    val updated = profile.copy(
                        tienNgoc = profile.tienNgoc + res.tienNgocGranted,
                        purchasedTienNgocTotal = profile.purchasedTienNgocTotal + res.tienNgocGranted,
                        transactionHistory = (listOf(tx) + profile.transactionHistory).take(MAX_HISTORY_RECORDS)
                    )
                    PurchaseOutcome.Success(updated, "Đã nhận +${res.tienNgocGranted} Tiên Ngọc!")
                }
            }
        }

        // 2. Account level requirement
        if (profile.accountLevel < offer.minAccountLevel) {
            return PurchaseOutcome.Rejected("Cần Level tài khoản ≥ ${offer.minAccountLevel} để mở mua vật phẩm này.")
        }

        // 3. Prevent buying already-equipped or already-owned unique gear/cosmetics
        if (isOfferEquipped(offer, profile)) {
            return PurchaseOutcome.Rejected("Bạn đang trang bị vật phẩm này rồi.")
        }
        if (isOfferAlreadyOwned(offer, profile)) {
            return PurchaseOutcome.Rejected("Bạn đã sở hữu trang bị cùng phẩm chất hoặc cao hơn.")
        }

        // 4. Balance verification (strictly forbids negative balance)
        if (offer.price < 0) return PurchaseOutcome.Rejected("Giá sản phẩm không hợp lệ.")
        when (offer.currency) {
            CurrencyType.LINH_THACH -> if (profile.linhThach < offer.price) {
                return PurchaseOutcome.Rejected("Không đủ Linh Thạch (cần ${offer.price}, hiện có ${profile.linhThach}).")
            }
            CurrencyType.TIEN_NGOC -> if (profile.tienNgoc < offer.price) {
                return PurchaseOutcome.Rejected("Không đủ Tiên Ngọc (cần ${offer.price}, hiện có ${profile.tienNgoc}).")
            }
        }

        // 5. Atomic deduct + grant
        val newLinhThach = if (offer.currency == CurrencyType.LINH_THACH) profile.linhThach - offer.price else profile.linhThach
        val newTienNgoc = if (offer.currency == CurrencyType.TIEN_NGOC) profile.tienNgoc - offer.price else profile.tienNgoc
        if (newLinhThach < 0 || newTienNgoc < 0) {
            return PurchaseOutcome.Rejected("Số dư không hợp lệ.")
        }

        val newInventory = profile.inventory.toMutableList()
        val newMaterials = profile.materials.toMutableMap()
        val newCosmetics = profile.unlockedCosmetics.toMutableSet()
        var grantedGear: EquipmentInstance? = null
        var summaryMsg = "Mua thành công: ${offer.title}"

        when (val r = offer.reward) {
            is ShopOfferReward.WeaponGrant -> {
                val item = EquipmentCatalog.createWeaponInstance(
                    weaponId = r.weaponId,
                    quality = r.quality,
                    uid = "shop_${r.weaponId.name.lowercase()}_${nowMs}_${rng.nextInt(100, 999)}",
                    subStatSeed = rng.nextInt(1, 9999)
                )
                newInventory.add(item)
                grantedGear = item
            }
            is ShopOfferReward.AccessoryGrant -> {
                val item = EquipmentCatalog.createAccessoryInstance(
                    template = r.template,
                    quality = r.quality,
                    uid = "shop_${r.template.templateId}_${nowMs}_${rng.nextInt(100, 999)}",
                    subStatSeed = rng.nextInt(1, 9999)
                )
                newInventory.add(item)
                grantedGear = item
            }
            is ShopOfferReward.MaterialPack -> {
                r.materials.forEach { (mat, qty) ->
                    newMaterials[mat] = (newMaterials[mat] ?: 0) + qty
                }
            }
            is ShopOfferReward.MysteryGearChest -> {
                val q = if (rng.nextFloat() < 0.35f) r.maxQuality else r.minQuality
                val item = EquipmentCatalog.rollRandomDrop(q, "chest_${nowMs}_${rng.nextInt(1000, 9999)}", rng)
                newInventory.add(item)
                grantedGear = item
                summaryMsg = "Mở Rương nhận: ${item.name} (${item.quality.displayName})!"
            }
            is ShopOfferReward.CosmeticUnlock -> {
                newCosmetics.add(r.cosmeticId)
            }
            is ShopOfferReward.BillingTienNgocPack -> Unit
        }

        val tx = TransactionRecord(
            id = "tx_${nowMs}_${rng.nextInt(1000, 9999)}",
            timestampMs = nowMs,
            offerId = offer.id,
            title = offer.title,
            currency = offer.currency,
            amount = -offer.price,
            summary = summaryMsg
        )

        val updated = profile.copy(
            linhThach = newLinhThach,
            tienNgoc = newTienNgoc,
            inventory = newInventory,
            materials = newMaterials,
            unlockedCosmetics = newCosmetics,
            transactionHistory = (listOf(tx) + profile.transactionHistory).take(MAX_HISTORY_RECORDS)
        )
        return PurchaseOutcome.Success(updated, summaryMsg, grantedGear)
    }
}

/**
 * Progression & Combat Quests (one-time claimable, prevents infinite currency farming).
 */
data class QuestDef(
    val id: String,
    val title: String,
    val description: String,
    val targetValue: Int,
    val rewardAccountExp: Int,
    val rewardLinhThach: Int,
    val rewardTienNgoc: Int = 0,
    val rewardMaterials: Map<MaterialId, Int> = emptyMap(),
    val progressProvider: (SaveProfile) -> Int
)

object QuestManager {
    val allQuests: List<QuestDef> = listOf(
        QuestDef(
            id = "q_kills_30",
            title = "Khởi Đầu Trừ Ma",
            description = "Tiêu diệt tổng cộng 30 yêu ma trong các phó bản.",
            targetValue = 30,
            rewardAccountExp = 80,
            rewardLinhThach = 100,
            rewardMaterials = mapOf(MaterialId.ENHANCE_STONE to 5),
            progressProvider = { it.totalKills }
        ),
        QuestDef(
            id = "q_clear_d1",
            title = "Bình Định Cổ Trấn",
            description = "Hoàn thành Phó Bản 1: Cổ Trấn Hoang Tàn (từ mức Thường trở lên).",
            targetValue = 1,
            rewardAccountExp = 150,
            rewardLinhThach = 200,
            rewardTienNgoc = 15,
            rewardMaterials = mapOf(MaterialId.ENHANCE_STONE to 8),
            progressProvider = { if ((it.dungeonRecords["dungeon_1"]?.clearCount ?: 0) >= 1) 1 else 0 }
        ),
        QuestDef(
            id = "q_enhance_3",
            title = "Rèn Đúc Linh Binh",
            description = "Cường hóa bất kỳ trang bị nào đạt mốc +3.",
            targetValue = 3,
            rewardAccountExp = 120,
            rewardLinhThach = 180,
            rewardMaterials = mapOf(MaterialId.SPIRIT_ESSENCE to 3),
            progressProvider = { it.inventory.maxOfOrNull { item -> item.enhanceLevel } ?: 0 }
        ),
        QuestDef(
            id = "q_kills_200",
            title = "Kiếm Khí Tung Hoành",
            description = "Tiêu diệt tổng cộng 200 yêu ma.",
            targetValue = 200,
            rewardAccountExp = 200,
            rewardLinhThach = 280,
            rewardTienNgoc = 20,
            rewardMaterials = mapOf(MaterialId.ENHANCE_STONE to 12),
            progressProvider = { it.totalKills }
        ),
        QuestDef(
            id = "q_boss_3",
            title = "Chinh Phạt Ma Tôn",
            description = "Hạ gục tổng cộng 3 Boss cuối phó bản.",
            targetValue = 3,
            rewardAccountExp = 280,
            rewardLinhThach = 360,
            rewardTienNgoc = 30,
            rewardMaterials = mapOf(MaterialId.SPIRIT_ESSENCE to 6),
            progressProvider = { it.bossesDefeatedTotal }
        ),
        QuestDef(
            id = "q_clear_d2",
            title = "Phá Giải Trúc Lâm",
            description = "Hoàn thành Phó Bản 2: U Minh Trúc Lâm.",
            targetValue = 1,
            rewardAccountExp = 260,
            rewardLinhThach = 350,
            rewardTienNgoc = 25,
            rewardMaterials = mapOf(MaterialId.SPIRIT_ESSENCE to 6),
            progressProvider = { if ((it.dungeonRecords["dungeon_2"]?.clearCount ?: 0) >= 1) 1 else 0 }
        ),
        QuestDef(
            id = "q_account_lv10",
            title = "Trúc Cơ Xuất Thế",
            description = "Đạt Level Tài Khoản cấp 10.",
            targetValue = 10,
            rewardAccountExp = 300,
            rewardLinhThach = 500,
            rewardTienNgoc = 50,
            rewardMaterials = mapOf(MaterialId.DIVINE_CRYSTAL to 4),
            progressProvider = { it.accountLevel }
        )
    )

    fun claimQuest(profile: SaveProfile, questId: String): SaveProfile? {
        if (questId in profile.claimedQuestIds) return null
        val quest = allQuests.firstOrNull { it.id == questId } ?: return null
        if (quest.progressProvider(profile) < quest.targetValue) return null

        val levelOutcome = AccountProgressionManager.applyAccountExp(
            currentLevel = profile.accountLevel,
            currentExp = profile.accountExp,
            gainedExp = quest.rewardAccountExp
        )
        val newMaterials = profile.materials.toMutableMap()
        quest.rewardMaterials.forEach { (m, qty) ->
            newMaterials[m] = (newMaterials[m] ?: 0) + qty
        }
        return profile.copy(
            accountLevel = levelOutcome.newLevel,
            accountExp = levelOutcome.newExp,
            linhThach = profile.linhThach + quest.rewardLinhThach + levelOutcome.milestoneLinhThachBonus,
            tienNgoc = profile.tienNgoc + quest.rewardTienNgoc,
            earnedTienNgocTotal = profile.earnedTienNgocTotal + quest.rewardTienNgoc,
            materials = newMaterials,
            claimedQuestIds = profile.claimedQuestIds + questId
        )
    }
}
