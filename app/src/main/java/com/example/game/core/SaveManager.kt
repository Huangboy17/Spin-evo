package com.example.game.core

import java.io.File

/**
 * Local offline JSON persistence (equivalent to SaveManager.gd).
 * Uses pure-Kotlin JSON formatting/parsing so it runs identically on Android and JVM
 * with atomic writes, corruption recovery, and forward-compatible schema reads.
 */
class SaveManager(private val saveDir: File) {

    companion object {
        private const val SAVE_FILE_NAME = "spin_evo_save.json"
        private const val TMP_FILE_NAME = "spin_evo_save.tmp"
        private const val SCHEMA_VERSION = 2
    }

    private val saveFile: File get() = File(saveDir, SAVE_FILE_NAME)
    private val tmpFile: File get() = File(saveDir, TMP_FILE_NAME)

    fun load(): SaveProfile {
        return try {
            if (!saveFile.exists()) return SaveProfile()
            val raw = saveFile.readText(Charsets.UTF_8).trim()
            if (!raw.startsWith("{") || !raw.endsWith("}")) return SaveProfile()

            val bestSurvival = extractNumber(raw, "bestSurvivalSec")?.toFloat()?.coerceAtLeast(0f)
                ?: return SaveProfile()
            val bestWave = extractNumber(raw, "bestWave")?.toInt()?.coerceAtLeast(1) ?: 1
            val bestScore = extractNumber(raw, "bestScore")?.toInt()?.coerceAtLeast(0) ?: 0
            val gamesPlayed = extractNumber(raw, "gamesPlayed")?.toInt()?.coerceAtLeast(0)
                ?: return SaveProfile()
            val totalKills = extractNumber(raw, "totalKills")?.toInt()?.coerceAtLeast(0) ?: 0
            val highestLevel = extractNumber(raw, "highestLevel")?.toInt()?.coerceAtLeast(1) ?: 1
            val highestWeaponLevel = extractNumber(raw, "highestWeaponLevel")?.toInt()
                ?.coerceIn(1, GameConfig.MAX_WEAPON_LEVEL) ?: 1
            val highestWeaponLabel = extractString(raw, "highestWeaponLabel")?.ifBlank { "Thanh Phong Kiếm Lv1" }
                ?: "Thanh Phong Kiếm Lv1"
            val soundEnabled = extractBoolean(raw, "soundEnabled") ?: true
            val achievements = extractStringArray(raw, "unlockedAchievements")

            SaveProfile(
                bestSurvivalSec = bestSurvival,
                bestWave = bestWave,
                bestScore = bestScore,
                gamesPlayed = gamesPlayed,
                totalKills = totalKills,
                highestLevel = highestLevel,
                highestWeaponLevel = highestWeaponLevel,
                highestWeaponLabel = highestWeaponLabel,
                soundEnabled = soundEnabled,
                unlockedAchievements = achievements
            )
        } catch (_: Exception) {
            SaveProfile()
        }
    }

    fun save(profile: SaveProfile) {
        try {
            if (!saveDir.exists()) saveDir.mkdirs()
            val json = buildString {
                append("{\n")
                append("  \"schemaVersion\": $SCHEMA_VERSION,\n")
                append("  \"bestSurvivalSec\": ${profile.bestSurvivalSec},\n")
                append("  \"bestWave\": ${profile.bestWave},\n")
                append("  \"bestScore\": ${profile.bestScore},\n")
                append("  \"gamesPlayed\": ${profile.gamesPlayed},\n")
                append("  \"totalKills\": ${profile.totalKills},\n")
                append("  \"highestLevel\": ${profile.highestLevel},\n")
                append("  \"highestWeaponLevel\": ${profile.highestWeaponLevel},\n")
                append("  \"highestWeaponLabel\": \"${escapeJson(profile.highestWeaponLabel)}\",\n")
                append("  \"soundEnabled\": ${profile.soundEnabled},\n")
                append("  \"unlockedAchievements\": [")
                append(profile.unlockedAchievements.joinToString(", ") { "\"${escapeJson(it)}\"" })
                append("]\n")
                append("}\n")
            }
            tmpFile.writeText(json, Charsets.UTF_8)
            if (!tmpFile.renameTo(saveFile)) {
                saveFile.writeText(json, Charsets.UTF_8)
                tmpFile.delete()
            }
        } catch (_: Exception) {
            // Ignore IO errors gracefully so gameplay continues seamlessly
        }
    }

    fun recordMatchResult(
        current: SaveProfile,
        summary: MatchSummary,
        bossesDefeated: Int = 0
    ): Pair<SaveProfile, Boolean> {
        val isNewRecord = summary.survivalTimeSec > current.bestSurvivalSec && summary.survivalTimeSec >= 1f
        val newTotalKills = current.totalKills + summary.kills
        val newHighestLevel = maxOf(current.highestLevel, summary.highestLevel)
        val newHighestWeaponLevel = maxOf(current.highestWeaponLevel, summary.strongestWeaponLevel)
        val newBestWeaponLabel = if (summary.strongestWeaponLevel >= current.highestWeaponLevel) {
            summary.strongestWeaponLabel
        } else {
            current.highestWeaponLabel
        }

        val unlocked = current.unlockedAchievements.toMutableSet()
        if (newTotalKills >= 1) unlocked.add("first_blood")
        if (summary.survivalTimeSec >= 60f) unlocked.add("survivor_60")
        if (summary.survivalTimeSec >= 180f) unlocked.add("survivor_180")
        if (summary.evolvedCount >= 1 || newHighestWeaponLevel >= 5) unlocked.add("evo_lv5")
        if (newTotalKills >= 100) unlocked.add("slayer_100")
        if (bossesDefeated >= 1) unlocked.add("boss_slayer")
        if (newHighestLevel >= 10) unlocked.add("level_10")

        val updated = current.copy(
            bestSurvivalSec = maxOf(current.bestSurvivalSec, summary.survivalTimeSec),
            bestWave = maxOf(current.bestWave, summary.waveReached),
            bestScore = maxOf(current.bestScore, summary.score),
            gamesPlayed = current.gamesPlayed + 1,
            totalKills = newTotalKills,
            highestLevel = newHighestLevel,
            highestWeaponLevel = newHighestWeaponLevel,
            highestWeaponLabel = newBestWeaponLabel,
            unlockedAchievements = unlocked
        )
        save(updated)
        return updated to isNewRecord
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun extractNumber(json: String, key: String): Double? {
        val regex = Regex("\"$key\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")
        return regex.find(json)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
    }

    private fun extractBoolean(json: String, key: String): Boolean? {
        val regex = Regex("\"$key\"\\s*:\\s*(true|false)")
        return regex.find(json)?.groupValues?.getOrNull(1)?.toBooleanStrictOrNull()
    }

    private fun extractString(json: String, key: String): String? {
        val regex = Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
        return regex.find(json)?.groupValues?.getOrNull(1)
            ?.replace("\\\"", "\"")
            ?.replace("\\\\", "\\")
    }

    private fun extractStringArray(json: String, key: String): Set<String> {
        val arrayRegex = Regex("\"$key\"\\s*:\\s*\\[([^\\]]*)]")
        val content = arrayRegex.find(json)?.groupValues?.getOrNull(1) ?: return emptySet()
        val itemRegex = Regex("\"((?:\\\\.|[^\"\\\\])*)\"")
        return itemRegex.findAll(content).map { it.groupValues[1] }.filter { it.isNotBlank() }.toSet()
    }
}
