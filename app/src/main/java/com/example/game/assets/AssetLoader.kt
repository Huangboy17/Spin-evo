package com.example.game.assets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.data.PassiveId
import com.example.game.data.WeaponId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Progress snapshot emitted during initial asset preloading.
 */
data class AssetLoadState(
    val loadedCount: Int = 0,
    val totalCount: Int = AssetLoader.manifest.size,
    val currentAsset: String = "",
    val isReady: Boolean = false,
    val missingAssets: List<String> = emptyList()
) {
    val progress: Float
        get() = if (totalCount <= 0) 1f else (loadedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
}

data class AssetEntry(
    val key: String,
    val assetPath: String // Relative to Android assets/, e.g. "assets/hero.png"
)

/**
 * Centralized 60-FPS-safe Image Asset Preloader & Cache for SPIN EVO.
 *
 * - Decodes all 51 sprites/icons ONCE into memory at startup (off the UI thread).
 * - Never allocates new Bitmap/ImageBitmap objects inside the Canvas render loop.
 * - Guarantees safe fallback (never crashes if a file is missing/corrupt) and logs warnings.
 */
object AssetLoader {

    private const val TAG = "AssetLoader"

    // Menu & Map
    const val KEY_MENU_BG = "menu_bg"
    const val KEY_MAP_FLOOR = "map_floor"

    // Hero
    const val KEY_HERO = "hero"
    const val KEY_HERO_WALK = "hero_walk"

    // Enemies (10)
    const val KEY_ENEMY_1 = "enemy_1"
    const val KEY_ENEMY_2 = "enemy_2"
    const val KEY_ENEMY_3 = "enemy_3"
    const val KEY_ENEMY_4 = "enemy_4"
    const val KEY_ENEMY_5 = "enemy_5"
    const val KEY_ELITE_1 = "elite_1"
    const val KEY_ELITE_2 = "elite_2"
    const val KEY_BOSS_1 = "boss_1"
    const val KEY_BOSS_2 = "boss_2"
    const val KEY_BOSS_3 = "boss_3"

    // Weapons (10 base + 10 _evo)
    const val KEY_WP_SWORD = "wp_sword"
    const val KEY_WP_CHAKRAM = "wp_chakram"
    const val KEY_WP_TALISMAN = "wp_talisman"
    const val KEY_WP_THUNDER = "wp_thunder"
    const val KEY_WP_NEEDLE = "wp_needle"
    const val KEY_WP_SHURIKEN = "wp_shuriken"
    const val KEY_WP_BLADE = "wp_blade"
    const val KEY_WP_GOURD = "wp_gourd"
    const val KEY_WP_AXE = "wp_axe"
    const val KEY_WP_GUQIN = "wp_guqin"

    // Passives (10)
    const val KEY_PS_CDR = "ps_cdr"
    const val KEY_PS_SPEED = "ps_speed"
    const val KEY_PS_AREA = "ps_area"
    const val KEY_PS_DAMAGE = "ps_damage"
    const val KEY_PS_PROJ_SPEED = "ps_proj_speed"
    const val KEY_PS_CRIT = "ps_crit"
    const val KEY_PS_ARMOR_HP = "ps_armor_hp"
    const val KEY_PS_MAGNET = "ps_magnet"
    const val KEY_PS_REGEN = "ps_regen"
    const val KEY_PS_EXP = "ps_exp"

    // Items (7 base + 6 currencies & materials)
    const val KEY_EXP_1 = "exp_1"
    const val KEY_EXP_2 = "exp_2"
    const val KEY_EXP_3 = "exp_3"
    const val KEY_CHEST_CLOSED = "chest_closed"
    const val KEY_CHEST_OPEN = "chest_open"
    const val KEY_POTION_HP = "potion_hp"
    const val KEY_MAGNET = "magnet"
    const val KEY_CURRENCY_LINH_THACH = "currency_linh_thach"
    const val KEY_CURRENCY_TIEN_NGOC = "currency_tien_ngoc"
    const val KEY_MAT_ENHANCE_STONE = "mat_enhance_stone"
    const val KEY_MAT_SPIRIT_ESSENCE = "mat_spirit_essence"
    const val KEY_MAT_DIVINE_CRYSTAL = "mat_divine_crystal"
    const val KEY_MAT_CELESTIAL_CORE = "mat_celestial_core"

    // Dungeon Banners & Seamless Floors (9)
    const val KEY_DUNGEON_1_BG = "dungeon_1_bg"
    const val KEY_DUNGEON_2_BG = "dungeon_2_bg"
    const val KEY_DUNGEON_3_BG = "dungeon_3_bg"
    const val KEY_DUNGEON_4_BG = "dungeon_4_bg"
    const val KEY_DUNGEON_5_BG = "dungeon_5_bg"
    const val KEY_FLOOR_2 = "floor_2"
    const val KEY_FLOOR_3 = "floor_3"
    const val KEY_FLOOR_4 = "floor_4"
    const val KEY_FLOOR_5 = "floor_5"

    // Dungeon Bosses & Signature Enemies (9)
    const val KEY_BOSS_CUONG_THI = "boss_cuong_thi"
    const val KEY_BOSS_XA_VUONG = "boss_xa_vuong"
    const val KEY_BOSS_XICH_VIEM = "boss_xich_viem"
    const val KEY_BOSS_HAN_BANG = "boss_han_bang"
    const val KEY_BOSS_THIEN_MA = "boss_thien_ma"
    const val KEY_ENEMY_DOC_XA = "enemy_doc_xa"
    const val KEY_ENEMY_HOA_YEU = "enemy_hoa_yeu"
    const val KEY_ENEMY_BANG_LINH = "enemy_bang_linh"
    const val KEY_ENEMY_THIEN_MA = "enemy_thien_ma"

    // Accessories (8)
    const val KEY_ACC_JADE_THANH_LONG = "acc_jade_thanh_long"
    const val KEY_ACC_JADE_BACH_NGOC = "acc_jade_bach_ngoc"
    const val KEY_ACC_RING_HUYET_NGOC = "acc_ring_huyet_ngoc"
    const val KEY_ACC_RING_THIEN_LOI = "acc_ring_thien_loi"
    const val KEY_ACC_TALISMAN_TU_LINH = "acc_talisman_tu_linh"
    const val KEY_ACC_TALISMAN_THAI_CUC = "acc_talisman_thai_cuc"
    const val KEY_ACC_BRACELET_TAT_PHONG = "acc_bracelet_tat_phong"
    const val KEY_ACC_BRACELET_KIM_CUONG = "acc_bracelet_kim_cuong"

    // Hero Cosmetics (6)
    const val KEY_HERO_KIM_LONG = "hero_kim_long"
    const val KEY_HERO_KIM_LONG_WALK = "hero_kim_long_walk"
    const val KEY_SKIN_THANH_Y = "skin_thanh_y"
    const val KEY_SKIN_LANG_KHACH = "skin_lang_khach"
    const val KEY_SKIN_TU_KIM = "skin_tu_kim"
    const val KEY_SKIN_VAN_KIEM = "skin_van_kiem"

    // --- Optional Visual-First Showcase & Cultivation Expansion Assets (43 PNGs in 8 folders) ---
    // Mounts (5): assets/mounts/
    const val KEY_MOUNT_1 = "mount_1_sword"
    const val KEY_MOUNT_2 = "mount_2_lotus"
    const val KEY_MOUNT_3 = "mount_3_phoenix"
    const val KEY_MOUNT_4 = "mount_4_qilin"
    const val KEY_MOUNT_5 = "mount_5_dragon"
    // Wings & Halos (5): assets/wings/
    const val KEY_WING_1 = "wing_1_thanh_quang"
    const val KEY_WING_2 = "wing_2_linh_vu"
    const val KEY_WING_3 = "wing_3_tu_tieu"
    const val KEY_WING_4 = "wing_4_kim_phuong"
    const val KEY_WING_5 = "wing_5_hong_mong"
    // Spirit Pets (5): assets/pets/
    const val KEY_PET_1 = "pet_1_fox"
    const val KEY_PET_2 = "pet_2_crane"
    const val KEY_PET_3 = "pet_3_phoenix"
    const val KEY_PET_4 = "pet_4_qilin"
    const val KEY_PET_5 = "pet_5_dragon"
    // Supreme Artifacts (5): assets/artifacts/
    const val KEY_ART_DONG_HOANG = "art_dong_hoang_chung"
    const val KEY_ART_HIEN_VIEN = "art_hien_vien_dinh"
    const val KEY_ART_TRU_TIEN = "art_tru_tien_kiem"
    const val KEY_ART_HON_DON = "art_hon_don_chau"
    const val KEY_ART_THAI_CUC = "art_thai_cuc_do"
    // Dharma Forms (4): assets/dharmas/
    const val KEY_DHARMA_1 = "dharma_1_kiem_tien"
    const val KEY_DHARMA_2 = "dharma_2_kim_than"
    const val KEY_DHARMA_3 = "dharma_3_thien_loi"
    const val KEY_DHARMA_4 = "dharma_4_hong_mong"
    // Cultivation Items (5): assets/cultivation/
    const val KEY_ITEM_LINH_DAN = "item_linh_dan"
    const val KEY_ITEM_TIEN_TINH = "item_tien_tinh"
    const val KEY_ITEM_LINH_THAO = "item_linh_thao"
    const val KEY_ITEM_TIEN_LUC = "item_tien_luc"
    const val KEY_ITEM_GEAR_SHARD = "item_gear_shard"
    // Showcase Backdrops (6): assets/backdrops/
    const val KEY_BG_TIEN_SON = "bg_tien_son"
    const val KEY_BG_VAN_CUNG = "bg_van_cung"
    const val KEY_BG_CO_TRAN_PHAP = "bg_co_tran_phap"
    const val KEY_BG_HO_SEN_TRANG = "bg_ho_sen_trang"
    const val KEY_BG_HONG_MONG = "bg_hong_mong"
    const val KEY_BG_THIEN_CUNG_KIM = "bg_thien_cung_kim"
    // 8 Spirit Roots (8): assets/roots/
    const val KEY_ROOT_KIM = "root_kim"
    const val KEY_ROOT_MOC = "root_moc"
    const val KEY_ROOT_THUY = "root_thuy"
    const val KEY_ROOT_HOA = "root_hoa"
    const val KEY_ROOT_THO = "root_tho"
    const val KEY_ROOT_PHONG = "root_phong"
    const val KEY_ROOT_LOI = "root_loi"
    const val KEY_ROOT_BANG = "root_bang"
    // Dedicated Equipment Gear (6): assets/gear/
    const val KEY_GEAR_ROBE_1 = "gear_robe_1"
    const val KEY_GEAR_ROBE_2 = "gear_robe_2"
    const val KEY_GEAR_BELT_1 = "gear_belt_1"
    const val KEY_GEAR_BELT_2 = "gear_belt_2"
    const val KEY_GEAR_BOOTS_1 = "gear_boots_1"
    const val KEY_GEAR_BOOTS_2 = "gear_boots_2"
    // Unified Xianxia Navigation & HUD Icons (9): assets/ui/
    const val KEY_NAV_SHOP = "nav_shop"
    const val KEY_NAV_ABODE = "nav_abode"
    const val KEY_NAV_BATTLE = "nav_battle"
    const val KEY_NAV_CULTIVATE = "nav_cultivate"
    const val KEY_NAV_SECT = "nav_sect"
    const val KEY_UI_COMBAT_POWER = "ui_combat_power"
    const val KEY_UI_BAG = "ui_bag"
    const val KEY_UI_SPEED = "ui_speed"
    const val KEY_UI_SETTINGS = "ui_settings"

    val optionalExpansionManifest: List<AssetEntry> = listOf(
        AssetEntry(KEY_MOUNT_1, "assets/mounts/mount_1_sword.png"),
        AssetEntry(KEY_MOUNT_2, "assets/mounts/mount_2_lotus.png"),
        AssetEntry(KEY_MOUNT_3, "assets/mounts/mount_3_phoenix.png"),
        AssetEntry(KEY_MOUNT_4, "assets/mounts/mount_4_qilin.png"),
        AssetEntry(KEY_MOUNT_5, "assets/mounts/mount_5_dragon.png"),
        AssetEntry(KEY_WING_1, "assets/wings/wing_1_thanh_quang.png"),
        AssetEntry(KEY_WING_2, "assets/wings/wing_2_linh_vu.png"),
        AssetEntry(KEY_WING_3, "assets/wings/wing_3_tu_tieu.png"),
        AssetEntry(KEY_WING_4, "assets/wings/wing_4_kim_phuong.png"),
        AssetEntry(KEY_WING_5, "assets/wings/wing_5_hong_mong.png"),
        AssetEntry(KEY_PET_1, "assets/pets/pet_1_fox.png"),
        AssetEntry(KEY_PET_2, "assets/pets/pet_2_crane.png"),
        AssetEntry(KEY_PET_3, "assets/pets/pet_3_phoenix.png"),
        AssetEntry(KEY_PET_4, "assets/pets/pet_4_qilin.png"),
        AssetEntry(KEY_PET_5, "assets/pets/pet_5_dragon.png"),
        AssetEntry(KEY_ART_DONG_HOANG, "assets/artifacts/art_dong_hoang_chung.png"),
        AssetEntry(KEY_ART_HIEN_VIEN, "assets/artifacts/art_hien_vien_dinh.png"),
        AssetEntry(KEY_ART_TRU_TIEN, "assets/artifacts/art_tru_tien_kiem.png"),
        AssetEntry(KEY_ART_HON_DON, "assets/artifacts/art_hon_don_chau.png"),
        AssetEntry(KEY_ART_THAI_CUC, "assets/artifacts/art_thai_cuc_do.png"),
        AssetEntry(KEY_DHARMA_1, "assets/dharmas/dharma_1_kiem_tien.png"),
        AssetEntry(KEY_DHARMA_2, "assets/dharmas/dharma_2_kim_than.png"),
        AssetEntry(KEY_DHARMA_3, "assets/dharmas/dharma_3_thien_loi.png"),
        AssetEntry(KEY_DHARMA_4, "assets/dharmas/dharma_4_hong_mong.png"),
        AssetEntry(KEY_ITEM_LINH_DAN, "assets/cultivation/item_linh_dan.png"),
        AssetEntry(KEY_ITEM_TIEN_TINH, "assets/cultivation/item_tien_tinh.png"),
        AssetEntry(KEY_ITEM_LINH_THAO, "assets/cultivation/item_linh_thao.png"),
        AssetEntry(KEY_ITEM_TIEN_LUC, "assets/cultivation/item_tien_luc.png"),
        AssetEntry(KEY_ITEM_GEAR_SHARD, "assets/cultivation/item_gear_shard.png"),
        AssetEntry(KEY_BG_TIEN_SON, "assets/backdrops/bg_tien_son.png"),
        AssetEntry(KEY_BG_VAN_CUNG, "assets/backdrops/bg_van_cung.png"),
        AssetEntry(KEY_BG_CO_TRAN_PHAP, "assets/backdrops/bg_co_tran_phap.png"),
        AssetEntry(KEY_BG_HO_SEN_TRANG, "assets/backdrops/bg_ho_sen_trang.png"),
        AssetEntry(KEY_BG_HONG_MONG, "assets/backdrops/bg_hong_mong.png"),
        AssetEntry(KEY_BG_THIEN_CUNG_KIM, "assets/backdrops/bg_thien_cung_kim.png"),
        AssetEntry(KEY_ROOT_KIM, "assets/roots/root_kim.png"),
        AssetEntry(KEY_ROOT_MOC, "assets/roots/root_moc.png"),
        AssetEntry(KEY_ROOT_THUY, "assets/roots/root_thuy.png"),
        AssetEntry(KEY_ROOT_HOA, "assets/roots/root_hoa.png"),
        AssetEntry(KEY_ROOT_THO, "assets/roots/root_tho.png"),
        AssetEntry(KEY_ROOT_PHONG, "assets/roots/root_phong.png"),
        AssetEntry(KEY_ROOT_LOI, "assets/roots/root_loi.png"),
        AssetEntry(KEY_ROOT_BANG, "assets/roots/root_bang.png"),
        AssetEntry(KEY_GEAR_ROBE_1, "assets/gear/gear_robe_1.png"),
        AssetEntry(KEY_GEAR_ROBE_2, "assets/gear/gear_robe_2.png"),
        AssetEntry(KEY_GEAR_BELT_1, "assets/gear/gear_belt_1.png"),
        AssetEntry(KEY_GEAR_BELT_2, "assets/gear/gear_belt_2.png"),
        AssetEntry(KEY_GEAR_BOOTS_1, "assets/gear/gear_boots_1.png"),
        AssetEntry(KEY_GEAR_BOOTS_2, "assets/gear/gear_boots_2.png"),
        AssetEntry(KEY_NAV_SHOP, "assets/ui/nav_shop.png"),
        AssetEntry(KEY_NAV_ABODE, "assets/ui/nav_abode.png"),
        AssetEntry(KEY_NAV_BATTLE, "assets/ui/nav_battle.png"),
        AssetEntry(KEY_NAV_CULTIVATE, "assets/ui/nav_cultivate.png"),
        AssetEntry(KEY_NAV_SECT, "assets/ui/nav_sect.png"),
        AssetEntry(KEY_UI_COMBAT_POWER, "assets/ui/ui_combat_power.png"),
        AssetEntry(KEY_UI_BAG, "assets/ui/ui_bag.png"),
        AssetEntry(KEY_UI_SPEED, "assets/ui/ui_speed.png"),
        AssetEntry(KEY_UI_SETTINGS, "assets/ui/ui_settings.png")
    )

    /** Returns [preferredKey] if loaded in RAM, otherwise cleanly falls back to [fallbackKey]. */
    fun resolveKeyOrFallback(preferredKey: String, fallbackKey: String): String =
        if (imageCache.containsKey(preferredKey)) preferredKey else fallbackKey

    private val weaponBaseKeys = listOf(
        KEY_WP_SWORD,
        KEY_WP_CHAKRAM,
        KEY_WP_TALISMAN,
        KEY_WP_THUNDER,
        KEY_WP_NEEDLE,
        KEY_WP_SHURIKEN,
        KEY_WP_BLADE,
        KEY_WP_GOURD,
        KEY_WP_AXE,
        KEY_WP_GUQIN
    )

    private val passiveKeys = listOf(
        KEY_PS_CDR,
        KEY_PS_SPEED,
        KEY_PS_AREA,
        KEY_PS_DAMAGE,
        KEY_PS_PROJ_SPEED,
        KEY_PS_CRIT,
        KEY_PS_ARMOR_HP,
        KEY_PS_MAGNET,
        KEY_PS_REGEN,
        KEY_PS_EXP
    )

    private val enemyKeys = listOf(
        KEY_ENEMY_1, KEY_ENEMY_2, KEY_ENEMY_3, KEY_ENEMY_4, KEY_ENEMY_5,
        KEY_ELITE_1, KEY_ELITE_2,
        KEY_BOSS_1, KEY_BOSS_2, KEY_BOSS_3,
        KEY_BOSS_CUONG_THI, KEY_BOSS_XA_VUONG, KEY_BOSS_XICH_VIEM, KEY_BOSS_HAN_BANG, KEY_BOSS_THIEN_MA,
        KEY_ENEMY_DOC_XA, KEY_ENEMY_HOA_YEU, KEY_ENEMY_BANG_LINH, KEY_ENEMY_THIEN_MA
    )

    private val itemKeys = listOf(
        KEY_EXP_1, KEY_EXP_2, KEY_EXP_3,
        KEY_CHEST_CLOSED, KEY_CHEST_OPEN,
        KEY_POTION_HP, KEY_MAGNET,
        KEY_CURRENCY_LINH_THACH, KEY_CURRENCY_TIEN_NGOC,
        KEY_MAT_ENHANCE_STONE, KEY_MAT_SPIRIT_ESSENCE, KEY_MAT_DIVINE_CRYSTAL, KEY_MAT_CELESTIAL_CORE
    )

    private val dungeonKeys = listOf(
        KEY_DUNGEON_1_BG, KEY_DUNGEON_2_BG, KEY_DUNGEON_3_BG, KEY_DUNGEON_4_BG, KEY_DUNGEON_5_BG,
        KEY_FLOOR_2, KEY_FLOOR_3, KEY_FLOOR_4, KEY_FLOOR_5
    )

    private val accessoryKeys = listOf(
        KEY_ACC_JADE_THANH_LONG, KEY_ACC_JADE_BACH_NGOC,
        KEY_ACC_RING_HUYET_NGOC, KEY_ACC_RING_THIEN_LOI,
        KEY_ACC_TALISMAN_TU_LINH, KEY_ACC_TALISMAN_THAI_CUC,
        KEY_ACC_BRACELET_TAT_PHONG, KEY_ACC_BRACELET_KIM_CUONG
    )

    private val cosmeticKeys = listOf(
        KEY_HERO_KIM_LONG, KEY_HERO_KIM_LONG_WALK,
        KEY_SKIN_THANH_Y, KEY_SKIN_LANG_KHACH, KEY_SKIN_TU_KIM, KEY_SKIN_VAN_KIEM
    )

    /** Complete 89-asset manifest matching /assets/ directory hierarchy. */
    val manifest: List<AssetEntry> = buildList {
        add(AssetEntry(KEY_MENU_BG, "assets/menu_bg.png"))
        add(AssetEntry(KEY_MAP_FLOOR, "assets/map_floor.png"))
        add(AssetEntry(KEY_HERO, "assets/hero.png"))
        add(AssetEntry(KEY_HERO_WALK, "assets/hero_walk.png"))
        enemyKeys.forEach { add(AssetEntry(it, "assets/enemies/$it.png")) }
        weaponBaseKeys.forEach { base ->
            add(AssetEntry(base, "assets/weapons/$base.png"))
            add(AssetEntry("${base}_evo", "assets/weapons/${base}_evo.png"))
        }
        passiveKeys.forEach { add(AssetEntry(it, "assets/passives/$it.png")) }
        itemKeys.forEach { add(AssetEntry(it, "assets/items/$it.png")) }
        dungeonKeys.forEach { add(AssetEntry(it, "assets/dungeons/$it.png")) }
        accessoryKeys.forEach { add(AssetEntry(it, "assets/accessories/$it.png")) }
        cosmeticKeys.forEach { add(AssetEntry(it, "assets/cosmetics/$it.png")) }
    }

    private val imageCache = ConcurrentHashMap<String, ImageBitmap>(64)
    private val warnedMissingKeys = ConcurrentHashMap.newKeySet<String>()

    private val _loadState = MutableStateFlow(AssetLoadState(totalCount = manifest.size))
    val loadState: StateFlow<AssetLoadState> = _loadState.asStateFlow()

    @Volatile
    private var preloadedStarted = false

    fun weaponKey(id: WeaponId, evolved: Boolean): String {
        val base = when (id) {
            WeaponId.THANH_PHONG_KIEM -> KEY_WP_SWORD
            WeaponId.BAT_QUAI_LUAN -> KEY_WP_CHAKRAM
            WeaponId.LIET_HOA_PHU -> KEY_WP_TALISMAN
            WeaponId.NGU_LOI_CHU -> KEY_WP_THUNDER
            WeaponId.BANG_PHACH_CHAM -> KEY_WP_NEEDLE
            WeaponId.KHONG_TUOC_LINH -> KEY_WP_SHURIKEN
            WeaponId.HUYEN_THIET_DAO -> KEY_WP_BLADE
            WeaponId.VAN_DOC_HO_LO -> KEY_WP_GOURD
            WeaponId.THIEN_CANG_PHU -> KEY_WP_AXE
            WeaponId.THAT_HUYEN_CAM -> KEY_WP_GUQIN
        }
        return if (evolved) "${base}_evo" else base
    }

    fun passiveKey(id: PassiveId): String = when (id) {
        PassiveId.NGU_KIEM_TAM_PHAP -> KEY_PS_CDR
        PassiveId.TAT_PHONG_BO -> KEY_PS_SPEED
        PassiveId.CUU_DUONG_THAN_CONG -> KEY_PS_AREA
        PassiveId.TU_LINH_QUYET -> KEY_PS_DAMAGE
        PassiveId.LANG_BA_VI_BO -> KEY_PS_PROJ_SPEED
        PassiveId.UNG_NHAN_THUAT -> KEY_PS_CRIT
        PassiveId.KIM_CHUNG_TRAO -> KEY_PS_ARMOR_HP
        PassiveId.HAP_TINH_DAI_PHAP -> KEY_PS_MAGNET
        PassiveId.HOI_XUAN_CONG -> KEY_PS_REGEN
        PassiveId.NGO_DAO_KINH -> KEY_PS_EXP
    }

    fun expGemKey(expValue: Int): String = when {
        expValue >= 60 -> KEY_EXP_3
        expValue >= 22 -> KEY_EXP_2
        else -> KEY_EXP_1
    }

    /**
     * Preloads all 51 images into RAM once at startup on IO dispatcher.
     * Safe to invoke multiple times; subsequent calls return immediately once loaded.
     */
    suspend fun preloadAll(context: Context) {
        if (_loadState.value.isReady) return
        if (preloadedStarted) return
        preloadedStarted = true

        val appContext = context.applicationContext
        val total = manifest.size
        val missing = mutableListOf<String>()

        withContext(Dispatchers.IO) {
            val decodeOptions = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inScaled = false
            }

            manifest.forEachIndexed { index, entry ->
                // Opportunistically preload any optional Visual-First expansion PNGs dropped into the 8 folders
            optionalExpansionManifest.forEach { entry ->
                val decoded = decodeAssetWithExtensionFallback(appContext, entry.assetPath, decodeOptions)
                if (decoded != null) {
                    imageCache[entry.key] = decoded.asImageBitmap()
                }
            }

            _loadState.value = AssetLoadState(
                    loadedCount = index,
                    totalCount = total,
                    currentAsset = "/${entry.assetPath}",
                    isReady = false,
                    missingAssets = missing.toList()
                )

                val decoded = decodeAssetWithExtensionFallback(appContext, entry.assetPath, decodeOptions)
                if (decoded != null) {
                    imageCache[entry.key] = decoded.asImageBitmap()
                } else {
                    missing.add("/${entry.assetPath}")
                    warnMissing(entry.key, "/${entry.assetPath}")
                }
            }

            // Opportunistically preload any optional Visual-First expansion PNGs dropped into the 8 folders
            optionalExpansionManifest.forEach { entry ->
                val decoded = decodeAssetWithExtensionFallback(appContext, entry.assetPath, decodeOptions)
                if (decoded != null) {
                    imageCache[entry.key] = decoded.asImageBitmap()
                }
            }

            _loadState.value = AssetLoadState(
                loadedCount = total,
                totalCount = total,
                currentAsset = "Hoàn tất",
                isReady = true,
                missingAssets = missing.toList()
            )
        }
    }

    private fun decodeAssetWithExtensionFallback(
        context: Context,
        primaryPath: String,
        options: BitmapFactory.Options
    ): Bitmap? {
        val candidates = buildList {
            add(primaryPath)
            if (primaryPath.endsWith(".png")) {
                add(primaryPath.removeSuffix(".png") + ".jpg")
                add("$primaryPath.jpg")
            }
        }
        val am = context.assets
        for (path in candidates) {
            try {
                am.open(path).use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream, null, options)
                    if (bmp != null) return bmp
                }
            } catch (_: Throwable) {
                // Try next fallback candidate quietly
            }
        }
        return null
    }

    /**
     * Zero-allocation O(1) cache lookup for 60 FPS Canvas & Compose rendering.
     * Logs a single warning if the requested key is unavailable.
     */
    fun get(key: String): ImageBitmap? {
        val bmp = imageCache[key]
        if (bmp == null && _loadState.value.isReady) {
            warnMissing(key, "assets/$key.png")
        }
        return bmp
    }

    private fun warnMissing(key: String, path: String) {
        if (warnedMissingKeys.add(key)) {
            val msg = "[AssetLoader] Missing or failed image asset: $path (key=$key) — using safe color fallback."
            try {
                Log.w(TAG, msg)
            } catch (_: Throwable) {
                // Unit test JVM fallback where android.util.Log may not be mocked
                println(msg)
            }
        }
    }

    /**
     * Renders a cached sprite centered at [center] with optional horizontal flip, rotation,
     * alpha, and ColorFilter tint. Falls back to a crisp colored circle or square if the
     * image is missing so gameplay NEVER crashes.
     */
    fun DrawScope.drawSpriteCentered(
        key: String,
        center: Offset,
        widthPx: Float,
        heightPx: Float = widthPx,
        rotationDeg: Float = 0f,
        flipX: Boolean = false,
        alpha: Float = 1f,
        colorFilter: ColorFilter? = null,
        fallbackColor: Color = Color(0xFFFFD700),
        fallbackCircle: Boolean = true
    ) {
        val img = get(key)
        if (img != null) {
            val dstW = widthPx.roundToInt().coerceAtLeast(1)
            val dstH = heightPx.roundToInt().coerceAtLeast(1)
            val halfW = dstW / 2
            val halfH = dstH / 2

            if (rotationDeg == 0f && !flipX) {
                drawImage(
                    image = img,
                    dstOffset = IntOffset(
                        (center.x - halfW).roundToInt(),
                        (center.y - halfH).roundToInt()
                    ),
                    dstSize = IntSize(dstW, dstH),
                    alpha = alpha,
                    colorFilter = colorFilter,
                    filterQuality = FilterQuality.Low
                )
            } else {
                withTransform({
                    translate(left = center.x, top = center.y)
                    if (rotationDeg != 0f) {
                        rotate(degrees = rotationDeg, pivot = Offset.Zero)
                    }
                    if (flipX) {
                        scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
                    }
                }) {
                    drawImage(
                        image = img,
                        dstOffset = IntOffset(-halfW, -halfH),
                        dstSize = IntSize(dstW, dstH),
                        alpha = alpha,
                        colorFilter = colorFilter,
                        filterQuality = FilterQuality.Low
                    )
                }
            }
        } else {
            // Safe fallback shape when sprite is missing
            if (fallbackCircle) {
                val r = (minOf(widthPx, heightPx) * 0.42f).coerceAtLeast(4f)
                drawCircle(color = fallbackColor.copy(alpha = alpha), radius = r, center = center)
                drawCircle(color = Color(0xFF0A0B0F).copy(alpha = alpha), radius = r, center = center, style = Stroke(width = 2.5f))
            } else {
                val tl = Offset(center.x - widthPx * 0.4f, center.y - heightPx * 0.4f)
                val sz = Size(widthPx * 0.8f, heightPx * 0.8f)
                drawRect(color = fallbackColor.copy(alpha = alpha), topLeft = tl, size = sz)
                drawRect(color = Color(0xFF0A0B0F).copy(alpha = alpha), topLeft = tl, size = sz, style = Stroke(width = 2.5f))
            }
        }
    }
}

/**
 * Reusable Compose icon renderer backed by the preloaded [AssetLoader] cache.
 * Falls back cleanly to a tinted badge with [fallbackLabel] if the asset is missing.
 */
@Composable
fun CachedAssetImage(
    assetKey: String,
    contentDescription: String?,
    fallbackColor: Color,
    fallbackLabel: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit
) {
    val bmp = AssetLoader.get(assetKey)
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = contentDescription,
            contentScale = contentScale,
            filterQuality = FilterQuality.Medium,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(fallbackColor.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = fallbackLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = fallbackColor,
                maxLines = 1
            )
        }
    }
}
