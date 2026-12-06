package com.nexwave.neuro.combat

import com.nexwave.neuro.NeuroTech
import org.bukkit.entity.Player
import java.util.UUID

enum class ArmorSwapBlockReason {
    NONE,
    COOLDOWN,
    PVP
}

object ArmorSwapManager {

    private val lastChange = mutableMapOf<UUID, Long>()

    fun check(player: Player): ArmorSwapBlockReason {
        val cfg = NeuroTech.instance.combatConfig
        if (!cfg.armorSwapEnabled) return ArmorSwapBlockReason.NONE

        val inPvp = PvpStateProvider.isInPvp(player)
        if (!inPvp) return ArmorSwapBlockReason.NONE

        val cooldownMs = (cfg.armorSwapCooldown * 1000.0).toLong()
        if (cooldownMs > 0) {
            val last = lastChange[player.uniqueId] ?: return ArmorSwapBlockReason.NONE
            val now = System.currentTimeMillis()
            return if (now < last + cooldownMs) ArmorSwapBlockReason.COOLDOWN else ArmorSwapBlockReason.NONE
        }

        if (cfg.armorSwapBlockInPvp) {
            return ArmorSwapBlockReason.PVP
        }
        return ArmorSwapBlockReason.NONE
    }

    fun getRemainingSeconds(player: Player): Double {
        if (!PvpStateProvider.isInPvp(player)) return 0.0
        val cfg = NeuroTech.instance.combatConfig
        val cooldownMs = (cfg.armorSwapCooldown * 1000.0).toLong()
        val last = lastChange[player.uniqueId] ?: return 0.0
        val now = System.currentTimeMillis()
        val remain = (last + cooldownMs) - now
        return if (remain > 0) remain / 1000.0 else 0.0
    }

    fun markChanged(player: Player) {
        if (!PvpStateProvider.isInPvp(player)) return
        lastChange[player.uniqueId] = System.currentTimeMillis()
    }

    fun cleanup(uuid: UUID) {
        lastChange.remove(uuid)
    }
}
