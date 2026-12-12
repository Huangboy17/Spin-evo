package com.example.game.systems

/**
 * 8 Distinct Combat Roles forming the tactical enemy ecosystem of SPIN EVO (Section II).
 */
enum class EnemyCombatRole {
    MELEE,          // 1. Cận chiến (Standard, Berserker, Heavy Armored)
    RANGED,         // 2. Đánh xa (Single, Fan-3, Slow Homing, Heavy AoE Orb)
    POISON_DENIAL,  // 3. Thả độc / Chiếm khu vực (Cone, Orb Pool, Line, Trail, Scatter)
    CHARGER,        // 4. Lao nhanh khóa hướng, hụt bị choáng
    SUMMONER,       // 5. Triệu hồi quái nhỏ có giới hạn & trận pháp báo hiệu
    SUPPORT,        // 6. Hỗ trợ đồng đội (Speed Aura, Mini Heal non-Boss, Single Shield)
    CONTROLLER,     // 7. Khống chế (Snare bolt, Frost slow zone, Danger circle — capped CC)
    EXPLODER        // 8. Tự sát tích năng lượng + cảnh báo nổ (bị hạ sớm = hủy nổ)
}

enum class MeleeVariant {
    STANDARD,
    BERSERKER,      // Fast, high damage
    HEAVY_ARMORED   // Slow, high HP, heavy damage
}

enum class RangedPattern {
    SINGLE_BOLT,
    FAN_TRIPLE,
    SLOW_HOMING,
    HEAVY_AOE_ORB
}

enum class PoisonPattern {
    POISON_CONE,
    POISON_ORB_POOL,
    POISON_LINE,
    POISON_TRAIL,
    POISON_SCATTER
}

enum class ControllerPattern {
    SNARE_CHAIN,
    FROST_ZONE,
    DANGER_CIRCLE
}

/**
 * 10-State Finite State Machine for all enemy AI behaviors (Section IV).
 * Each role uses only the states appropriate to its combat identity, guarded by stateLockTimer
 * so enemies never jitter rapidly between states.
 */
enum class EnemyAiState {
    IDLE,
    CHASE,
    MAINTAIN_DISTANCE,
    ATTACK_PREPARE,
    ATTACK,
    RETREAT,
    CAST_SKILL,
    STUNNED,
    RECOVER,
    DEAD
}

/**
 * Unified EnemyProjectile variants (Section V.1).
 */
enum class EnemyProjectileKind {
    BOLT,           // Straight fast shot
    HOMING_ORB,     // Gentle slow homing orb (dodgeable)
    HEAVY_AOE_ORB,  // Large orb that detonates into AoE shockwave
    POISON_SAC,     // Thrown toxic sac spawning a Poison Pool on landing/expiry
    FROST_CHAIN,    // Controller projectile applying capped slow
    VOID_SHARD      // Boss void/flame/ice shard
}

/**
 * Unified EnemyAreaEffect & EnemyWarning kinds (Section V.2 & V.3).
 */
enum class EnemyZoneKind {
    BLAST_WARNING,  // Telegraphed AoE blast (detonates once at delay <= 0)
    POISON_POOL,    // Telegraph -> persistent Poison DoT pool
    FIRE_POOL,      // Telegraph -> persistent Burning Fire/Lava DoT pool
    FROST_ZONE,     // Telegraph -> persistent Chilling/Slowing Frost zone
    BUFF_AURA,      // Support aura boosting nearby allies' movement speed
    SUMMON_CIRCLE   // Summoner ritual circle -> spawns minion when completed
}

/**
 * 5 Coordinated Tactical Squad Formations distributed across dungeon stages (Section VI).
 */
enum class SquadFormationType {
    ENCIRCLEMENT,   // Đội hình 1: Bao vây (Melee surround + Ranged outer ring)
    POISON_TRAP,    // Đội hình 2: Độc trận (Poison casters + Melee pressure)
    MAGE_PHALANX,   // Đội hình 3: Hộ vệ pháp sư (Heavy Melee front + Ranged/Summoner back + Support)
    PURSUIT_SQUAD,  // Đội hình 4: Truy sát (Chargers + Berserker Melee + Ranged harasser)
    SUMMON_COVEN    // Đội hình 5: Triệu hồi (Summoner + Melee/Support guards)
}
