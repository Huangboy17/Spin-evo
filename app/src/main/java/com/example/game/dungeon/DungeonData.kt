package com.example.game.dungeon

import androidx.compose.ui.graphics.Color
import com.example.game.assets.AssetLoader
import com.example.game.meta.ItemQuality
import com.example.game.meta.MaterialId
import com.example.game.systems.ControllerPattern
import com.example.game.systems.EnemyArchetype
import com.example.game.systems.EnemyCombatRole
import com.example.game.systems.MeleeVariant
import com.example.game.systems.PoisonPattern
import com.example.game.systems.RangedPattern

/**
 * Distinct combat roles & special skills for enemies across dungeons & difficulties (Section IV.4).
 */
enum class EnemyRoleSkill {
    NONE,
    DASHER,          // Periodically charges at the player
    FAN_SHOOTER,     // Fires fan-shaped enemy projectiles
    POISON_SPAWNER,  // Leaves a toxic hazard zone on attack/death
    SHIELDER,        // Grants brief protective shield aura to nearby allies
    SELF_HEALER,     // Periodically regenerates HP
    DEATH_EXPLODER,  // Detonates a danger blast on death
    ELITE_BUFFER     // Elite aura boosting nearby enemies' speed/aggression
}

/**
 * Boss signature mechanic profiles matching each of the 5 dungeons.
 */
enum class BossSkillType {
    SUMMON_MINIONS,   // Boss 1: Cương Thi Vương summons undead minions + slam
    POISON_AMBUSH,    // Boss 2: Xà Vương dashes + toxic pools + fan venom
    INFERNO_AOE,      // Boss 3: Xích Viêm Ma Quân volcanic danger rings + fire fan
    FROST_NOVA,       // Boss 4: Hàn Băng Thánh Chủ slowing frost telegraphs + ice fan
    VOID_METEOR       // Boss 5: Thiên Ma Đế multi-zone void telegraphs + elite summons + bullet fan
}

data class DungeonEnemyTemplate(
    val name: String,
    val spriteKey: String,
    val archetype: EnemyArchetype,
    val baseHp: Float,
    val baseDamage: Float,
    val baseSpeed: Float,
    val baseRadius: Float,
    val roleSkill: EnemyRoleSkill,
    val combatRole: EnemyCombatRole = EnemyCombatRole.MELEE,
    val meleeVariant: MeleeVariant = MeleeVariant.STANDARD,
    val rangedPattern: RangedPattern = RangedPattern.SINGLE_BOLT,
    val poisonPattern: PoisonPattern = PoisonPattern.POISON_ORB_POOL,
    val controllerPattern: ControllerPattern = ControllerPattern.FROST_ZONE
)

data class DungeonBossTemplate(
    val name: String,
    val spriteKey: String,
    val archetype: EnemyArchetype,
    val hpMultiplier: Float,
    val baseDamage: Float,
    val baseSpeed: Float,
    val skillType: BossSkillType,
    val skillSummary: String
)

data class DungeonRewardTable(
    val baseLinhThach: Int,
    val baseAccountExp: Int,
    val primaryMaterial: MaterialId,
    val secondaryMaterial: MaterialId?,
    val baseMaterialCount: Int,
    val equipmentDropChanceOnClear: Float,
    val minQuality: ItemQuality,
    val maxQuality: ItemQuality,
    val rewardSummary: String
)

/**
 * Pure data configuration for any Dungeon stage.
 * Adding a new dungeon only requires adding a new DungeonConfig to DungeonRegistry.all
 * (plus optional custom art in AssetLoader with automatic safe fallback).
 */
data class DungeonConfig(
    val id: String,
    val index: Int,
    val name: String,
    val subtitle: String,
    val description: String,
    val recommendedAccountLevel: Int,
    val unlockPreviousDungeonId: String?,
    val durationSec: Float,
    val bossSpawnSec: Float,
    val previewAssetKey: String,
    val floorAssetKey: String,
    val floorTintColor: Color,
    val ambientAccentColor: Color,
    val normalEnemies: List<DungeonEnemyTemplate>,
    val eliteEnemies: List<DungeonEnemyTemplate>,
    val finalBoss: DungeonBossTemplate,
    val rewardTable: DungeonRewardTable,
    val featuresSummary: List<String>
)

/**
 * Single source of truth for the 5 starter Xianxia Dungeons (Section IV.2).
 * Reuses existing verified AssetLoader keys cleanly without duplicating any image assets.
 */
object DungeonRegistry {

    val all: List<DungeonConfig> = listOf(
        // 1. Cổ Trấn Hoang Tàn
        DungeonConfig(
            id = "dungeon_1",
            index = 1,
            name = "Cổ Trấn Hoang Tàn",
            subtitle = "Phó Bản 1 • Sương Mù Cổ Trấn",
            description = "Khu cổ trấn đổ nát với tường đá, sân gạch cũ và sương mù u ám. Cương thi và quỷ binh kéo tới theo từng đợt ngày càng đông.",
            recommendedAccountLevel = 1,
            unlockPreviousDungeonId = null,
            durationSec = 480f, // 8 phút
            bossSpawnSec = 180f, // Boss cuối xuất hiện theo giai đoạn 5 (có thể chỉnh bằng dữ liệu)
            previewAssetKey = AssetLoader.KEY_DUNGEON_1_BG,
            floorAssetKey = AssetLoader.KEY_MAP_FLOOR,
            floorTintColor = Color(0x142A241E),
            ambientAccentColor = Color(0xFFD97706),
            normalEnemies = listOf(
                DungeonEnemyTemplate("Cương Thi", AssetLoader.KEY_ENEMY_4, EnemyArchetype.YEU_MA, 46f, 10f, 70f, 22f, EnemyRoleSkill.NONE, combatRole = EnemyCombatRole.MELEE, meleeVariant = MeleeVariant.HEAVY_ARMORED),
                DungeonEnemyTemplate("Quỷ Binh", AssetLoader.KEY_ENEMY_1, EnemyArchetype.YEU_MA, 34f, 8f, 92f, 20f, EnemyRoleSkill.NONE, combatRole = EnemyCombatRole.MELEE, meleeVariant = MeleeVariant.STANDARD),
                DungeonEnemyTemplate("Yêu Lang", AssetLoader.KEY_ENEMY_3, EnemyArchetype.MA_THU, 32f, 11f, 104f, 20f, EnemyRoleSkill.DASHER, combatRole = EnemyCombatRole.CHARGER),
                DungeonEnemyTemplate("Âm Hồn Xạ Thủ", AssetLoader.KEY_ENEMY_5, EnemyArchetype.TA_DAO, 28f, 8f, 96f, 19f, EnemyRoleSkill.FAN_SHOOTER, combatRole = EnemyCombatRole.RANGED, rangedPattern = RangedPattern.SINGLE_BOLT)
            ),
            eliteEnemies = listOf(
                DungeonEnemyTemplate("Hắc Phong Đầu Lĩnh", AssetLoader.KEY_ELITE_1, EnemyArchetype.YEU_MA, 52f, 11f, 92f, 22f, EnemyRoleSkill.ELITE_BUFFER, combatRole = EnemyCombatRole.SUPPORT)
            ),
            finalBoss = DungeonBossTemplate(
                name = "Cương Thi Vương",
                spriteKey = AssetLoader.KEY_BOSS_CUONG_THI,
                archetype = EnemyArchetype.YEU_MA,
                hpMultiplier = 1.0f,
                baseDamage = 20f,
                baseSpeed = 98f,
                skillType = BossSkillType.SUMMON_MINIONS,
                skillSummary = "4 kỹ năng: Giậm chấn cận chiến, Phóng Cốt Đạn quạt, Vòng Tử Khí AoE và Triệu hồi Tiểu Cương Thi."
            ),
            rewardTable = DungeonRewardTable(
                baseLinhThach = 110,
                baseAccountExp = 130,
                primaryMaterial = MaterialId.ENHANCE_STONE,
                secondaryMaterial = null,
                baseMaterialCount = 4,
                equipmentDropChanceOnClear = 0.55f,
                minQuality = ItemQuality.COMMON,
                maxQuality = ItemQuality.RARE,
                rewardSummary = "Linh Thạch • EXP Tài Khoản • Trang bị Phổ Thông → Hiếm"
            ),
            featuresSummary = listOf(
                "Quái di chuyển tương đối chậm, áp lực tăng dần",
                "Boss Cương Thi Vương triệu hồi đàn quái nhỏ"
            )
        ),

        // 2. U Minh Trúc Lâm
        DungeonConfig(
            id = "dungeon_2",
            index = 2,
            name = "U Minh Trúc Lâm",
            subtitle = "Phó Bản 2 • Sương Độc Rừng Trúc",
            description = "Rừng trúc âm u phủ kín sương độc và ánh sáng lục lam kỳ bí. Độc xà và thích khách di chuyển nhanh, phục kích áp sát.",
            recommendedAccountLevel = 4,
            unlockPreviousDungeonId = "dungeon_1",
            durationSec = 540f, // 9 phút
            bossSpawnSec = 210f,
            previewAssetKey = AssetLoader.KEY_DUNGEON_2_BG,
            floorAssetKey = AssetLoader.KEY_FLOOR_2,
            floorTintColor = Color(0x120C3B2E),
            ambientAccentColor = Color(0xFF34D399),
            normalEnemies = listOf(
                DungeonEnemyTemplate("Độc Xà", AssetLoader.KEY_ENEMY_DOC_XA, EnemyArchetype.MA_THU, 36f, 9f, 112f, 19f, EnemyRoleSkill.POISON_SPAWNER, combatRole = EnemyCombatRole.POISON_DENIAL, poisonPattern = PoisonPattern.POISON_CONE),
                DungeonEnemyTemplate("Yêu Thú", AssetLoader.KEY_ENEMY_3, EnemyArchetype.MA_THU, 42f, 11f, 110f, 20f, EnemyRoleSkill.DASHER, combatRole = EnemyCombatRole.CHARGER),
                DungeonEnemyTemplate("Thích Khách", AssetLoader.KEY_ENEMY_5, EnemyArchetype.TA_DAO, 34f, 10f, 118f, 19f, EnemyRoleSkill.FAN_SHOOTER, combatRole = EnemyCombatRole.RANGED, rangedPattern = RangedPattern.FAN_TRIPLE),
                DungeonEnemyTemplate("Độc Phong Quái", AssetLoader.KEY_ENEMY_2, EnemyArchetype.MA_THU, 35f, 9f, 106f, 19f, EnemyRoleSkill.POISON_SPAWNER, combatRole = EnemyCombatRole.POISON_DENIAL, poisonPattern = PoisonPattern.POISON_ORB_POOL)
            ),
            eliteEnemies = listOf(
                DungeonEnemyTemplate("U Minh Ám Sát Giả", AssetLoader.KEY_ELITE_1, EnemyArchetype.TA_DAO, 54f, 12f, 104f, 22f, EnemyRoleSkill.ELITE_BUFFER, combatRole = EnemyCombatRole.CONTROLLER, controllerPattern = ControllerPattern.SNARE_CHAIN)
            ),
            finalBoss = DungeonBossTemplate(
                name = "Xà Vương",
                spriteKey = AssetLoader.KEY_BOSS_XA_VUONG,
                archetype = EnemyArchetype.TA_DAO,
                hpMultiplier = 1.25f,
                baseDamage = 24f,
                baseSpeed = 114f,
                skillType = BossSkillType.POISON_AMBUSH,
                skillSummary = "4 kỹ năng: Lao phục kích khóa hướng, Phun nọc độc 5 tia, Vùng Độc Trận AoE và Ném Độc Vật phân tán."
            ),
            rewardTable = DungeonRewardTable(
                baseLinhThach = 175,
                baseAccountExp = 210,
                primaryMaterial = MaterialId.ENHANCE_STONE,
                secondaryMaterial = MaterialId.SPIRIT_ESSENCE,
                baseMaterialCount = 6,
                equipmentDropChanceOnClear = 0.62f,
                minQuality = ItemQuality.UNCOMMON,
                maxQuality = ItemQuality.EPIC,
                rewardSummary = "Linh Thạch • Linh Hồn Tinh Hoa • Trang bị Hiếm → Sử Thi"
            ),
            featuresSummary = listOf(
                "Quái tốc độ cao, phục kích áp sát & bắn ám khí độc",
                "Vùng độc gây sát thương theo thời gian buộc di chuyển liên tục"
            )
        ),

        // 3. Liệt Diệm Sơn
        DungeonConfig(
            id = "dungeon_3",
            index = 3,
            name = "Liệt Diệm Sơn",
            subtitle = "Phó Bản 3 • Dung Nham Hỏa Vực",
            description = "Núi lửa rực cháy với đá nóng và dòng dung nham sôi sục. Hỏa yêu tự cường hóa và phát nổ khi bị hạ gục.",
            recommendedAccountLevel = 9,
            unlockPreviousDungeonId = "dungeon_2",
            durationSec = 600f, // 10 phút
            bossSpawnSec = 240f,
            previewAssetKey = AssetLoader.KEY_DUNGEON_3_BG,
            floorAssetKey = AssetLoader.KEY_FLOOR_3,
            floorTintColor = Color(0x144C140A),
            ambientAccentColor = Color(0xFFFF6B2B),
            normalEnemies = listOf(
                DungeonEnemyTemplate("Hỏa Yêu", AssetLoader.KEY_ENEMY_HOA_YEU, EnemyArchetype.YEU_MA, 44f, 15f, 110f, 21f, EnemyRoleSkill.DEATH_EXPLODER, combatRole = EnemyCombatRole.EXPLODER),
                DungeonEnemyTemplate("Ma Binh", AssetLoader.KEY_ENEMY_4, EnemyArchetype.YEU_MA, 52f, 14f, 114f, 21f, EnemyRoleSkill.SELF_HEALER, combatRole = EnemyCombatRole.MELEE, meleeVariant = MeleeVariant.BERSERKER),
                DungeonEnemyTemplate("Hỏa Linh", AssetLoader.KEY_ENEMY_2, EnemyArchetype.TA_DAO, 42f, 13f, 104f, 20f, EnemyRoleSkill.FAN_SHOOTER, combatRole = EnemyCombatRole.RANGED, rangedPattern = RangedPattern.HEAVY_AOE_ORB),
                DungeonEnemyTemplate("Viêm Pháp Sư", AssetLoader.KEY_ENEMY_5, EnemyArchetype.TA_DAO, 46f, 11f, 94f, 20f, EnemyRoleSkill.NONE, combatRole = EnemyCombatRole.SUMMONER)
            ),
            eliteEnemies = listOf(
                DungeonEnemyTemplate("Hỏa Diễm Yêu Hầu", AssetLoader.KEY_ELITE_2, EnemyArchetype.MA_THU, 66f, 15f, 106f, 22f, EnemyRoleSkill.ELITE_BUFFER, combatRole = EnemyCombatRole.SUPPORT)
            ),
            finalBoss = DungeonBossTemplate(
                name = "Xích Viêm Ma Quân",
                spriteKey = AssetLoader.KEY_BOSS_XICH_VIEM,
                archetype = EnemyArchetype.YEU_MA,
                hpMultiplier = 1.55f,
                baseDamage = 29f,
                baseSpeed = 112f,
                skillType = BossSkillType.INFERNO_AOE,
                skillSummary = "4 kỹ năng: Đập Hỏa Ngục cận chiến, Loạt Hỏa Cầu tầm xa, Hồ Dung Nham cháy liên tục và Bùng Nổ 3 vòng lửa."
            ),
            rewardTable = DungeonRewardTable(
                baseLinhThach = 260,
                baseAccountExp = 320,
                primaryMaterial = MaterialId.SPIRIT_ESSENCE,
                secondaryMaterial = MaterialId.DIVINE_CRYSTAL,
                baseMaterialCount = 7,
                equipmentDropChanceOnClear = 0.68f,
                minQuality = ItemQuality.RARE,
                maxQuality = ItemQuality.LEGENDARY,
                rewardSummary = "Linh Thạch • Thần Tinh Thạch • Trang bị Sử Thi → Huyền Thoại"
            ),
            featuresSummary = listOf(
                "Hỏa yêu phát nổ khi chết & vùng lửa thiêu đốt",
                "Boss Xích Viêm Ma Quân tung đòn đánh dung nham diện rộng"
            )
        ),

        // 4. Hàn Băng Cấm Địa
        DungeonConfig(
            id = "dungeon_4",
            index = 4,
            name = "Hàn Băng Cấm Địa",
            subtitle = "Phó Bản 4 • Tuyết Sơn Băng Cung",
            description = "Núi tuyết vĩnh cửu và băng cung cổ đại. Quái vật mang hàn khí làm chậm, hộ vệ tạo khiên và Boss nhiều giai đoạn.",
            recommendedAccountLevel = 16,
            unlockPreviousDungeonId = "dungeon_3",
            durationSec = 660f, // 11 phút
            bossSpawnSec = 270f,
            previewAssetKey = AssetLoader.KEY_DUNGEON_4_BG,
            floorAssetKey = AssetLoader.KEY_FLOOR_4,
            floorTintColor = Color(0x120B2847),
            ambientAccentColor = Color(0xFF38BDF8),
            normalEnemies = listOf(
                DungeonEnemyTemplate("Băng Linh", AssetLoader.KEY_ENEMY_BANG_LINH, EnemyArchetype.TA_DAO, 52f, 14f, 106f, 20f, EnemyRoleSkill.FAN_SHOOTER, combatRole = EnemyCombatRole.RANGED, rangedPattern = RangedPattern.SLOW_HOMING),
                DungeonEnemyTemplate("Tuyết Ma", AssetLoader.KEY_ENEMY_3, EnemyArchetype.MA_THU, 60f, 16f, 110f, 21f, EnemyRoleSkill.DASHER, combatRole = EnemyCombatRole.CHARGER),
                DungeonEnemyTemplate("Hộ Vệ Băng", AssetLoader.KEY_ENEMY_4, EnemyArchetype.YEU_MA, 84f, 16f, 82f, 23f, EnemyRoleSkill.SHIELDER, combatRole = EnemyCombatRole.MELEE, meleeVariant = MeleeVariant.HEAVY_ARMORED),
                DungeonEnemyTemplate("Băng Pháp Sư", AssetLoader.KEY_ENEMY_5, EnemyArchetype.TA_DAO, 54f, 13f, 98f, 20f, EnemyRoleSkill.NONE, combatRole = EnemyCombatRole.CONTROLLER, controllerPattern = ControllerPattern.FROST_ZONE)
            ),
            eliteEnemies = listOf(
                DungeonEnemyTemplate("Hàn Băng Tướng Quân", AssetLoader.KEY_ELITE_1, EnemyArchetype.YEU_MA, 80f, 17f, 100f, 22f, EnemyRoleSkill.ELITE_BUFFER, combatRole = EnemyCombatRole.SUPPORT),
                DungeonEnemyTemplate("Băng Sương Yêu Vương", AssetLoader.KEY_ELITE_2, EnemyArchetype.MA_THU, 74f, 16f, 102f, 22f, EnemyRoleSkill.SELF_HEALER, combatRole = EnemyCombatRole.SUMMONER)
            ),
            finalBoss = DungeonBossTemplate(
                name = "Hàn Băng Thánh Chủ",
                spriteKey = AssetLoader.KEY_BOSS_HAN_BANG,
                archetype = EnemyArchetype.TA_DAO,
                hpMultiplier = 1.95f,
                baseDamage = 34f,
                baseSpeed = 116f,
                skillType = BossSkillType.FROST_NOVA,
                skillSummary = "4 kỹ năng đa pha: Chém Hàn Kiếm cận chiến, Bão Băng Châm tỏa tròn, Vùng Băng Giá làm chậm và Đóng Băng khu vực."
            ),
            rewardTable = DungeonRewardTable(
                baseLinhThach = 370,
                baseAccountExp = 460,
                primaryMaterial = MaterialId.DIVINE_CRYSTAL,
                secondaryMaterial = MaterialId.CELESTIAL_CORE,
                baseMaterialCount = 8,
                equipmentDropChanceOnClear = 0.75f,
                minQuality = ItemQuality.EPIC,
                maxQuality = ItemQuality.MYTHIC,
                rewardSummary = "Thần Tinh Thạch • Trang bị Huyền Thoại • Cơ hội Thần Thoại"
            ),
            featuresSummary = listOf(
                "Hộ vệ băng tạo khiên bảo vệ đồng đội & đòn băng làm chậm",
                "Boss Hàn Băng Thánh Chủ chuyển nhiều giai đoạn chiến đấu"
            )
        ),

        // 5. Thiên Ma Cổ Giới
        DungeonConfig(
            id = "dungeon_5",
            index = 5,
            name = "Thiên Ma Cổ Giới",
            subtitle = "Phó Bản 5 • Cổ Giới Hỗn Mang",
            description = "Không gian cổ giới với di tích tiên cung đổ nát, ma khí cuồn cuộn và cổng hư không. Tinh Anh xuất hiện dày đặc cùng Thiên Ma Đế tối thượng.",
            recommendedAccountLevel = 25,
            unlockPreviousDungeonId = "dungeon_4",
            durationSec = 720f, // 12 phút
            bossSpawnSec = 300f,
            previewAssetKey = AssetLoader.KEY_DUNGEON_5_BG,
            floorAssetKey = AssetLoader.KEY_FLOOR_5,
            floorTintColor = Color(0x16260B3F),
            ambientAccentColor = Color(0xFFC084FC),
            normalEnemies = listOf(
                DungeonEnemyTemplate("Thiên Ma", AssetLoader.KEY_ENEMY_THIEN_MA, EnemyArchetype.TA_DAO, 66f, 18f, 120f, 21f, EnemyRoleSkill.DASHER, combatRole = EnemyCombatRole.CHARGER),
                DungeonEnemyTemplate("Ma Tướng", AssetLoader.KEY_ENEMY_1, EnemyArchetype.YEU_MA, 76f, 22f, 112f, 22f, EnemyRoleSkill.DEATH_EXPLODER, combatRole = EnemyCombatRole.EXPLODER),
                DungeonEnemyTemplate("Cổ Thần Pháp Sư", AssetLoader.KEY_ENEMY_4, EnemyArchetype.YEU_MA, 88f, 17f, 92f, 23f, EnemyRoleSkill.SELF_HEALER, combatRole = EnemyCombatRole.SUMMONER),
                DungeonEnemyTemplate("Hư Không Ma Pháp", AssetLoader.KEY_ENEMY_5, EnemyArchetype.TA_DAO, 68f, 17f, 108f, 20f, EnemyRoleSkill.FAN_SHOOTER, combatRole = EnemyCombatRole.RANGED, rangedPattern = RangedPattern.FAN_TRIPLE)
            ),
            eliteEnemies = listOf(
                DungeonEnemyTemplate("Hắc Phong Ma Tướng", AssetLoader.KEY_ELITE_1, EnemyArchetype.YEU_MA, 98f, 20f, 108f, 23f, EnemyRoleSkill.ELITE_BUFFER, combatRole = EnemyCombatRole.SUPPORT),
                DungeonEnemyTemplate("Hỏa Ngục Cổ Yêu", AssetLoader.KEY_ELITE_2, EnemyArchetype.MA_THU, 92f, 20f, 114f, 23f, EnemyRoleSkill.POISON_SPAWNER, combatRole = EnemyCombatRole.POISON_DENIAL, poisonPattern = PoisonPattern.POISON_SCATTER)
            ),
            finalBoss = DungeonBossTemplate(
                name = "Thiên Ma Đế",
                spriteKey = AssetLoader.KEY_BOSS_THIEN_MA,
                archetype = EnemyArchetype.MA_THU,
                hpMultiplier = 2.45f,
                baseDamage = 40f,
                baseSpeed = 124f,
                skillType = BossSkillType.VOID_METEOR,
                skillSummary = "4 kỹ năng tối thượng: Dịch chuyển áp sát chém, Loạt Ma Đạn 7 tia, Thiên Thạch Hư Không AoE và Triệu hồi Ma Binh."
            ),
            rewardTable = DungeonRewardTable(
                baseLinhThach = 520,
                baseAccountExp = 650,
                primaryMaterial = MaterialId.DIVINE_CRYSTAL,
                secondaryMaterial = MaterialId.CELESTIAL_CORE,
                baseMaterialCount = 10,
                equipmentDropChanceOnClear = 0.85f,
                minQuality = ItemQuality.EPIC,
                maxQuality = ItemQuality.MYTHIC,
                rewardSummary = "Thiên Đạo Hạch Tâm • Trang bị cao cấp • Tỷ lệ Thần Thoại cao nhất"
            ),
            featuresSummary = listOf(
                "Tinh Anh xuất hiện thường xuyên với đầy đủ kỹ năng phối hợp",
                "Boss Thiên Ma Đế nhiều giai đoạn cùng vùng nguy hiểm cần né tránh"
            )
        )
    )

    private val byId: Map<String, DungeonConfig> = all.associateBy { it.id }

    fun get(id: String?): DungeonConfig = byId[id] ?: all.first()

    fun defaultDungeon(): DungeonConfig = all.first()
}
