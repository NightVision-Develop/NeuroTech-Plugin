package com.nexwave.neuro.combat

import com.nexwave.neuro.NeuroTech
import com.nexwave.pvpMode.api.PvpModeService
import org.bukkit.Bukkit
import org.bukkit.entity.Player

object PvpStateProvider {

    private var warnedServiceMissing = false
    private var warnedServiceError = false

    fun isInFight(player: Player): Boolean {
        return isInFightByService(player)
    }

    fun isInFightByService(player: Player): Boolean {
        return isInPvpByPvpMode(player)
    }

    fun isServiceAvailable(): Boolean {
        return loadService() != null
    }

    fun isInPvp(player: Player): Boolean {
        val cfg = NeuroTech.instance.combatConfig
        return when (cfg.pvpProvider.lowercase()) {
            "pvpmode", "pvp-mode" -> isInPvpByPvpMode(player)
            "metadata" -> isInPvpByMetadata(player, cfg.pvpMetadataKey)
            "scoreboard-tag" -> player.scoreboardTags.contains(cfg.pvpScoreboardTag)
            else -> false // stub
        }
    }

    private fun isInPvpByPvpMode(player: Player): Boolean {
        val api = loadService()
        if (api == null) {
            if (!warnedServiceMissing) {
                warnedServiceMissing = true
                NeuroTech.instance.logger.warning("PvpModeService is not available in Bukkit ServicesManager. PvP checks are disabled.")
            }
            return false
        }
        return runCatching { api.isInFight(player) }.getOrElse {
            if (!warnedServiceError) {
                warnedServiceError = true
                NeuroTech.instance.logger.warning("Error while calling PvpModeService.isInFight: ${it.message}")
            }
            false
        }
    }

    private fun loadService(): PvpModeService? {
        return Bukkit.getServicesManager().load(PvpModeService::class.java)
    }

    private fun isInPvpByMetadata(player: Player, key: String): Boolean {
        if (!player.hasMetadata(key)) return false
        return player.getMetadata(key).any { it.asBoolean() }
    }
}
