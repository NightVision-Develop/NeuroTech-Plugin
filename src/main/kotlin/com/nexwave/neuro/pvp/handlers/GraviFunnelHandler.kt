package com.nexwave.neuro.pvp.handlers

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.pvp.api.PvpItemContext
import com.nexwave.neuro.pvp.api.PvpItemHandler
import com.nexwave.neuro.pvp.api.PvpItemType
import com.nexwave.neuro.pvp.service.PvpItemsService
import com.nexwave.neuro.pvp.state.GraviFunnelManager
import org.bukkit.event.block.BlockPlaceEvent
import java.util.UUID

/**
 * Обрабатывает профильный сценарий, связанный с модулем PvP-предметов.
 */
class GraviFunnelHandler : PvpItemHandler {

    override val type = PvpItemType.GRAVI_FUNNEL

    private val cooldowns = mutableMapOf<UUID, Long>()

    /**
     * Обрабатывает событие `BlockPlaceEvent` и запускает профильную реакцию модуля.
     */
    override fun onBlockPlace(ctx: PvpItemContext, event: BlockPlaceEvent) {
        val player = ctx.player
        val uuid = player.uniqueId
        val now = System.currentTimeMillis()
        val cooldownMs = (PvpItemsService.getDouble(type, "cooldown-seconds", 180.0) * 1000).toLong()

        val lastUse = cooldowns.getOrDefault(uuid, 0L)
        if (now - lastUse < cooldownMs) {
            event.isCancelled = true
            val remaining = ((cooldownMs - (now - lastUse)) / 1000 + 1).toInt()
            player.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage(
                    "pvp.gravi_funnel.cooldown",
                    mapOf("time" to remaining.toString())
                )
            )
            return
        }

        cooldowns[uuid] = now
        GraviFunnelManager.markPlacedBlock(event.blockPlaced)
        val center = event.blockPlaced.location.clone().add(0.5, 0.5, 0.5)
        GraviFunnelManager.activate(center, player, NeuroTech.instance, isBlock = true)
    }
}
