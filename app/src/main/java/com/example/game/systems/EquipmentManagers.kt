package com.example.game.systems

import com.example.game.core.ChestReward
import com.example.game.core.GameConfig
import com.example.game.core.PairingEvolutionStatus
import com.example.game.core.UpgradeChoice
import com.example.game.data.PassiveId
import com.example.game.data.PassiveRegistry
import com.example.game.data.WeaponId
import com.example.game.data.WeaponRegistry
import com.example.game.stats.CharacterStats
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Manages the player's 5 independent Weapon slots (Lv1..Lv5).
 */
class WeaponManager {
    private val ownedWeapons = LinkedHashMap<WeaponId, Int>()
    private val cooldownTimers = HashMap<WeaponId, Float>()
    var orbitPhaseRad: Float = 0f

    fun reset(startingWeapon: WeaponId = WeaponId.THANH_PHONG_KIEM) {
        ownedWeapons.clear()
        cooldownTimers.clear()
        orbitPhaseRad = 0f
        ownedWeapons[startingWeapon] = 1
        cooldownTimers[startingWeapon] = 0.15f
    }

    fun getOwnedMap(): Map<WeaponId, Int> = ownedWeapons

    fun getLevel(id: WeaponId): Int = ownedWeapons[id] ?: 0

    fun isOwned(id: WeaponId): Boolean = ownedWeapons.containsKey(id)

    fun ownedCount(): Int = ownedWeapons.size

    fun isFull(): Boolean = ownedWeapons.size >= GameConfig.MAX_WEAPON_SLOTS

    fun canAddOrUpgrade(id: WeaponId, passiveManager: PassiveManager): Boolean {
        val current = getLevel(id)
        if (current >= WeaponRegistry.MAX_LEVEL) return false
        if (current == 0) return !isFull()
        if (current == WeaponRegistry.EVOLUTION_REQUIRED_LEVEL) {
            return EvolutionManager.canEvolve(id, this, passiveManager)
        }
        return true
    }

    /**
     * Strictly enforces slot cap (5) and Lv5 God-Tier evolution prerequisites.
     * Returns the resulting weapon level if upgraded, or null if blocked.
     */
    fun upgradeOrAdd(id: WeaponId, passiveManager: PassiveManager): Int? {
        if (!canAddOrUpgrade(id, passiveManager)) return null
        val nextLevel = getLevel(id) + 1
        ownedWeapons[id] = nextLevel
        if (nextLevel == 1) {
            cooldownTimers[id] = 0.1f
        }
        return nextLevel
    }

    /** Direct setter used strictly for unit test setup or debug verification. */
    fun setLevelForTest(id: WeaponId, level: Int) {
        if (level <= 0) {
            ownedWeapons.remove(id)
            cooldownTimers.remove(id)
        } else {
            ownedWeapons[id] = level.coerceIn(1, WeaponRegistry.MAX_LEVEL)
            cooldownTimers.putIfAbsent(id, 0.1f)
        }
    }

    fun getCooldown(id: WeaponId): Float = cooldownTimers[id] ?: 0f

    fun setCooldown(id: WeaponId, value: Float) {
        cooldownTimers[id] = value
    }

    fun strongestWeapon(): Pair<WeaponId, Int> {
        val best = ownedWeapons.entries.maxByOrNull { it.value }
        return if (best != null) best.key to best.value else WeaponId.THANH_PHONG_KIEM to 1
    }

    fun evolvedCount(): Int = ownedWeapons.values.count { it >= WeaponRegistry.MAX_LEVEL }
}

/**
 * Manages the player's 5 independent Passive slots (Võ Công, Lv1..Lv5).
 */
class PassiveManager {
    private val ownedPassives = LinkedHashMap<PassiveId, Int>()

    fun reset() {
        ownedPassives.clear()
    }

    fun getOwnedMap(): Map<PassiveId, Int> = ownedPassives

    fun getLevel(id: PassiveId): Int = ownedPassives[id] ?: 0

    fun isOwned(id: PassiveId): Boolean = ownedPassives.containsKey(id)

    fun ownedCount(): Int = ownedPassives.size

    fun isFull(): Boolean = ownedPassives.size >= GameConfig.MAX_PASSIVE_SLOTS

    fun canAddOrUpgrade(id: PassiveId): Boolean {
        val current = getLevel(id)
        if (current >= PassiveRegistry.MAX_LEVEL) return false
        if (current == 0) return !isFull()
        return true
    }

    fun upgradeOrAdd(id: PassiveId, stats: CharacterStats): Int? {
        if (!canAddOrUpgrade(id)) return null
        val nextLevel = getLevel(id) + 1
        ownedPassives[id] = nextLevel
        stats.recalculate(ownedPassives)
        return nextLevel
    }

    /** Direct setter used strictly for unit test setup. */
    fun setLevelForTest(id: PassiveId, level: Int, stats: CharacterStats) {
        if (level <= 0) {
            ownedPassives.remove(id)
        } else {
            ownedPassives[id] = level.coerceIn(1, PassiveRegistry.MAX_LEVEL)
        }
        stats.recalculate(ownedPassives)
    }
}

/**
 * Enforces the mandatory God-Tier Lv5 Evolution rule:
 * Weapon Level == 4 AND paired Passive Level >= 1.
 * No system (Level-Up or Chest) may bypass this rule.
 */
object EvolutionManager {

    fun canEvolve(
        weaponId: WeaponId,
        weaponManager: WeaponManager,
        passiveManager: PassiveManager
    ): Boolean {
        val weaponLevel = weaponManager.getLevel(weaponId)
        if (weaponLevel != WeaponRegistry.EVOLUTION_REQUIRED_LEVEL) return false
        val pairedPassive = WeaponRegistry.get(weaponId).pairedPassiveId
        return passiveManager.getLevel(pairedPassive) >= 1
    }

    fun getEvolvableWeapons(
        weaponManager: WeaponManager,
        passiveManager: PassiveManager
    ): List<WeaponId> {
        return weaponManager.getOwnedMap().keys.filter { weaponId ->
            canEvolve(weaponId, weaponManager, passiveManager)
        }
    }
}

/**
 * Strict Roguelike Level-Up 5-card generator (Section IX).
 * - Weapon pool: all 10 if <5 owned, else strictly owned 5; excludes Lv5 and Lv4 missing paired passive.
 * - Passive pool: all 10 if <5 owned, else strictly owned 5; excludes Lv5.
 * - Allocation: prioritize 3 weapons + 2 passives (no duplicates), backfill from the other pool.
 * - If BOTH pools are empty: return Heal 30% HP and +500 Bonus Score.
 * - Never fabricates fake cards if fewer than 5 valid options remain.
 */
object UpgradePoolManager {

    fun buildValidWeaponPool(
        weaponManager: WeaponManager,
        passiveManager: PassiveManager
    ): List<WeaponId> {
        val candidates = if (weaponManager.ownedCount() < GameConfig.MAX_WEAPON_SLOTS) {
            WeaponRegistry.all.map { it.id }
        } else {
            weaponManager.getOwnedMap().keys.toList()
        }

        return candidates.filter { id ->
            val lv = weaponManager.getLevel(id)
            when {
                lv >= WeaponRegistry.MAX_LEVEL -> false
                lv == WeaponRegistry.EVOLUTION_REQUIRED_LEVEL ->
                    EvolutionManager.canEvolve(id, weaponManager, passiveManager)
                else -> true
            }
        }
    }

    fun buildValidPassivePool(passiveManager: PassiveManager): List<PassiveId> {
        val candidates = if (passiveManager.ownedCount() < GameConfig.MAX_PASSIVE_SLOTS) {
            PassiveRegistry.all.map { it.id }
        } else {
            passiveManager.getOwnedMap().keys.toList()
        }

        return candidates.filter { id ->
            passiveManager.getLevel(id) < PassiveRegistry.MAX_LEVEL
        }
    }

    fun generateChoices(
        weaponManager: WeaponManager,
        passiveManager: PassiveManager,
        stats: CharacterStats,
        rng: Random = Random.Default
    ): List<UpgradeChoice> {
        val validWeapons = buildValidWeaponPool(weaponManager, passiveManager).toMutableList()
        val validPassives = buildValidPassivePool(passiveManager).toMutableList()

        if (validWeapons.isEmpty() && validPassives.isEmpty()) {
            return listOf(UpgradeChoice.Heal30Percent, UpgradeChoice.BonusScore500)
        }

        // Prioritize evolvable weapons slightly within random shuffle while preserving fair variety
        validWeapons.shuffle(rng)
        validPassives.shuffle(rng)

        val targetTotal = GameConfig.LEVEL_UP_CARD_COUNT
        val selectedWeapons = mutableListOf<WeaponId>()
        val selectedPassives = mutableListOf<PassiveId>()

        // Step 1: Up to 3 weapons
        val initialWeaponTake = minOf(3, validWeapons.size)
        for (i in 0 until initialWeaponTake) {
            selectedWeapons.add(validWeapons.removeAt(0))
        }

        // Step 2: Up to 2 passives
        val initialPassiveTake = minOf(2, validPassives.size)
        for (i in 0 until initialPassiveTake) {
            selectedPassives.add(validPassives.removeAt(0))
        }

        // Step 3: Backfill missing weapon slots with remaining passives
        while (selectedWeapons.size + selectedPassives.size < targetTotal && validPassives.isNotEmpty()) {
            selectedPassives.add(validPassives.removeAt(0))
        }

        // Step 4: Backfill missing passive slots with remaining weapons
        while (selectedWeapons.size + selectedPassives.size < targetTotal && validWeapons.isNotEmpty()) {
            selectedWeapons.add(validWeapons.removeAt(0))
        }

        val choices = mutableListOf<UpgradeChoice>()

        for (wId in selectedWeapons) {
            val data = WeaponRegistry.get(wId)
            val currentLv = weaponManager.getLevel(wId)
            val nextLv = currentLv + 1
            val nextStats = data.statsForLevel(nextLv)
            val curStats = if (currentLv >= 1) data.statsForLevel(currentLv) else null
            val effectiveDmg = stats.finalDamage(nextStats.damage).roundToInt()
            val curEffectiveDmg = curStats?.let { stats.finalDamage(it.damage).roundToInt() }
            val isEvo = (currentLv == WeaponRegistry.EVOLUTION_REQUIRED_LEVEL && nextLv == WeaponRegistry.MAX_LEVEL)

            val pairedPassiveData = PassiveRegistry.get(data.pairedPassiveId)
            val pairedPassiveLv = passiveManager.getLevel(data.pairedPassiveId)
            val status = when {
                isEvo -> PairingEvolutionStatus.READY_TO_EVOLVE
                nextLv >= WeaponRegistry.MAX_LEVEL -> PairingEvolutionStatus.ALREADY_EVOLVED
                pairedPassiveLv >= 1 && nextLv >= WeaponRegistry.EVOLUTION_REQUIRED_LEVEL -> PairingEvolutionStatus.READY_TO_EVOLVE
                pairedPassiveLv >= 1 -> PairingEvolutionStatus.BUILDING_PAIR
                currentLv >= 1 -> PairingEvolutionStatus.MISSING_PASSIVE
                else -> PairingEvolutionStatus.NONE_OWNED
            }

            val highlights = buildList {
                if (curEffectiveDmg != null && effectiveDmg > curEffectiveDmg) {
                    val pct = (((effectiveDmg - curEffectiveDmg) * 100f) / curEffectiveDmg.coerceAtLeast(1)).roundToInt()
                    add("+$pct% Dame")
                } else {
                    add("$effectiveDmg Dame")
                }
                if (curStats != null && nextStats.projectileCount > curStats.projectileCount) {
                    val delta = nextStats.projectileCount - curStats.projectileCount
                    add("+$delta Đòn")
                }
                if (curStats != null && nextStats.cooldownSec < curStats.cooldownSec) {
                    val cdPct = (((curStats.cooldownSec - nextStats.cooldownSec) * 100f) / curStats.cooldownSec.coerceAtLeast(0.01f)).roundToInt()
                    if (cdPct > 0) add("-$cdPct% Hồi")
                }
                if (curStats != null && nextStats.area > curStats.area) {
                    val areaPct = (((nextStats.area - curStats.area) * 100f) / curStats.area.coerceAtLeast(1f)).roundToInt()
                    if (areaPct > 0) add("+$areaPct% Phạm vi")
                }
            }

            choices.add(
                UpgradeChoice.WeaponUpgrade(
                    weapon = data,
                    currentLevel = currentLv,
                    nextLevel = nextLv,
                    effectiveDamage = effectiveDmg,
                    isEvolution = isEvo,
                    pairedPassive = pairedPassiveData,
                    pairedPassiveLevel = pairedPassiveLv,
                    pairingStatus = status,
                    statHighlights = highlights.take(3)
                )
            )
        }

        for (pId in selectedPassives) {
            val data = PassiveRegistry.get(pId)
            val currentLv = passiveManager.getLevel(pId)
            val nextLv = currentLv + 1
            val pairedWeapon = WeaponRegistry.get(data.pairedWeaponId)
            val pairedWeaponLv = weaponManager.getLevel(data.pairedWeaponId)
            // Strictly show ĐỘT PHÁ badge ONLY if player ALREADY owns the paired weapon
            val breakthroughWeaponData = if (pairedWeaponLv >= 1) pairedWeapon else null
            val status = when {
                pairedWeaponLv >= WeaponRegistry.MAX_LEVEL -> PairingEvolutionStatus.ALREADY_EVOLVED
                pairedWeaponLv == WeaponRegistry.EVOLUTION_REQUIRED_LEVEL -> PairingEvolutionStatus.READY_TO_EVOLVE
                pairedWeaponLv >= 1 -> PairingEvolutionStatus.BUILDING_PAIR
                currentLv >= 1 -> PairingEvolutionStatus.MISSING_WEAPON
                else -> PairingEvolutionStatus.NONE_OWNED
            }
            choices.add(
                UpgradeChoice.PassiveUpgrade(
                    passive = data,
                    currentLevel = currentLv,
                    nextLevel = nextLv,
                    breakthroughWeapon = breakthroughWeaponData,
                    pairedWeapon = pairedWeapon,
                    pairedWeaponLevel = pairedWeaponLv,
                    pairingStatus = status
                )
            )
        }

        return choices
    }
}

/**
 * Sequential Level-Up Queue Manager (Section XII).
 * Guarantees that multi-level EXP gains process every single level-up choice in order,
 * pausing combat throughout without ever skipping a level.
 */
class LevelUpManager {
    var level: Int = 1
        private set
    var exp: Int = 0
        private set
    var pendingLevelUps: Int = 0
        private set
    var activeChoices: List<UpgradeChoice>? = null
        private set

    fun reset() {
        level = 1
        exp = 0
        pendingLevelUps = 0
        activeChoices = null
    }

    fun expRequiredForCurrentLevel(): Int = GameConfig.expRequiredForNextLevel(level)

    val isWaitingForChoice: Boolean get() = activeChoices != null

    /**
     * Adds EXP (already multiplied by Ngộ Đạo Kinh) and queues any number of sequential level-ups.
     * Returns the number of levels gained in this grant.
     */
    fun addExp(
        rawExp: Int,
        stats: CharacterStats,
        weaponManager: WeaponManager,
        passiveManager: PassiveManager,
        rng: Random = Random.Default
    ): Int {
        val gained = (rawExp * stats.expGainMultiplier).roundToInt().coerceAtLeast(1)
        exp += gained
        var levelsGained = 0
        while (exp >= expRequiredForCurrentLevel()) {
            exp -= expRequiredForCurrentLevel()
            level++
            pendingLevelUps++
            levelsGained++
        }
        if (pendingLevelUps > 0 && activeChoices == null) {
            openNextChoice(weaponManager, passiveManager, stats, rng)
        }
        return levelsGained
    }

    fun openNextChoice(
        weaponManager: WeaponManager,
        passiveManager: PassiveManager,
        stats: CharacterStats,
        rng: Random = Random.Default
    ) {
        if (pendingLevelUps <= 0) {
            activeChoices = null
            return
        }
        activeChoices = UpgradePoolManager.generateChoices(weaponManager, passiveManager, stats, rng)
    }

    /**
     * Applies the chosen card, decrements pendingLevelUps, and immediately opens the next
     * choice if more queued level-ups remain.
     */
    fun applyChoice(
        choice: UpgradeChoice,
        weaponManager: WeaponManager,
        passiveManager: PassiveManager,
        stats: CharacterStats,
        onBonusScore: (Int) -> Unit,
        onWeaponEvolved: (WeaponId) -> Unit,
        rng: Random = Random.Default
    ): Boolean {
        val current = activeChoices ?: return false
        if (choice !in current) return false

        when (choice) {
            is UpgradeChoice.WeaponUpgrade -> {
                val upgradedLv = weaponManager.upgradeOrAdd(choice.weapon.id, passiveManager)
                    ?: return false
                if (upgradedLv == WeaponRegistry.MAX_LEVEL) {
                    onWeaponEvolved(choice.weapon.id)
                }
            }
            is UpgradeChoice.PassiveUpgrade -> {
                passiveManager.upgradeOrAdd(choice.passive.id, stats) ?: return false
            }
            UpgradeChoice.Heal30Percent -> {
                stats.healPercent(0.30f)
            }
            UpgradeChoice.BonusScore500 -> {
                onBonusScore(500)
            }
        }

        pendingLevelUps = (pendingLevelUps - 1).coerceAtLeast(0)
        if (pendingLevelUps > 0) {
            openNextChoice(weaponManager, passiveManager, stats, rng)
        } else {
            activeChoices = null
        }
        return true
    }
}

/**
 * Treasure Chest Manager (Section X).
 * Priority 1: Evolve an owned Lv4 weapon whose paired passive is Lv>=1 directly to Lv5.
 * Priority 2: 70% upgrade a valid owned equipment (+1 level, NEVER Lv4->Lv5 without passive),
 *             30% bonus reward (large EXP or Heal 30% HP).
 * If all owned equipment is maxed or blocked by missing passive: 100% bonus reward.
 */
object ChestManager {

    fun openChest(
        weaponManager: WeaponManager,
        passiveManager: PassiveManager,
        stats: CharacterStats,
        currentLevel: Int,
        rng: Random = Random.Default
    ): ChestReward {
        // Priority 1: Check all weapons eligible for God-Tier Lv5 Evolution
        val evolvable = EvolutionManager.getEvolvableWeapons(weaponManager, passiveManager)
        if (evolvable.isNotEmpty()) {
            val chosenId = evolvable[rng.nextInt(evolvable.size)]
            val newLv = weaponManager.upgradeOrAdd(chosenId, passiveManager)
            if (newLv == WeaponRegistry.MAX_LEVEL) {
                return ChestReward.GodTierEvolution(WeaponRegistry.get(chosenId))
            }
        }

        // Priority 2: Collect strictly valid upgradable owned equipment
        // Note: Owned Lv4 weapons missing paired passive are STRICTLY EXCLUDED!
        val upgradableWeapons = weaponManager.getOwnedMap().entries
            .filter { (id, lv) ->
                lv < WeaponRegistry.EVOLUTION_REQUIRED_LEVEL &&
                    weaponManager.canAddOrUpgrade(id, passiveManager)
            }
            .map { it.key }

        val upgradablePassives = passiveManager.getOwnedMap().entries
            .filter { (id, lv) ->
                lv < PassiveRegistry.MAX_LEVEL && passiveManager.canAddOrUpgrade(id)
            }
            .map { it.key }

        val totalUpgradable = upgradableWeapons.size + upgradablePassives.size
        if (totalUpgradable > 0 && rng.nextFloat() < 0.70f) {
            val pickIdx = rng.nextInt(totalUpgradable)
            return if (pickIdx < upgradableWeapons.size) {
                val wId = upgradableWeapons[pickIdx]
                val nextLv = weaponManager.upgradeOrAdd(wId, passiveManager)!!
                ChestReward.WeaponLevelUp(WeaponRegistry.get(wId), nextLv)
            } else {
                val pId = upgradablePassives[pickIdx - upgradableWeapons.size]
                val nextLv = passiveManager.upgradeOrAdd(pId, stats)!!
                ChestReward.PassiveLevelUp(PassiveRegistry.get(pId), nextLv)
            }
        }

        // Fallback / 30% Bonus Reward: Large EXP or Heal 30% HP
        return if (stats.currentHp < stats.maxHp * 0.85f && rng.nextBoolean()) {
            val healed = stats.healPercent(0.30f).roundToInt().coerceAtLeast(1)
            ChestReward.BonusHeal(healed)
        } else {
            val bigExp = (GameConfig.expRequiredForNextLevel(currentLevel) * 0.65f).roundToInt().coerceAtLeast(45)
            ChestReward.BonusExp(bigExp)
        }
    }
}
