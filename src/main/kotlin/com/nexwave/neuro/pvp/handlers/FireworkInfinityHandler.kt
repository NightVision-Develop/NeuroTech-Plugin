package com.nexwave.neuro.pvp.handlers

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.pvp.api.PvpItemContext
import com.nexwave.neuro.pvp.api.PvpItemHandler
import com.nexwave.neuro.pvp.api.PvpItemType
import com.nexwave.neuro.pvp.service.PvpItemsService
import org.bukkit.entity.Firework
import org.bukkit.event.block.Action
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.player.PlayerInteractEvent
import java.util.UUID

/**
 * Обрабатывает профильный сценарий, связанный с модулем PvP-предметов.
 */
class FireworkInfinityHandler : PvpItemHandler {

    override val type = PvpItemType.FIREWORK_INFINITY

    private val cooldowns = mutableMapOf<UUID, Long>()

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    override fun onRightClick(ctx: PvpItemContext, event: PlayerInteractEvent) {
        if (event.action == Action.RIGHT_CLICK_BLOCK) {
            event.isCancelled = true
        }
    }

    /**
     * Обрабатывает событие `ProjectileLaunchEvent` и запускает профильную реакцию модуля.
     */
    override fun onProjectileLaunch(ctx: PvpItemContext, event: ProjectileLaunchEvent) {
        if (event.entity !is Firework) return

        val player = ctx.player
        val uuid = player.uniqueId
        val now = System.currentTimeMillis()
        val cooldownMs = (PvpItemsService.getDouble(type, "cooldown-seconds", 12.0) * 1000).toLong()

        val lastUse = cooldowns.getOrDefault(uuid, 0L)
        if (now - lastUse < cooldownMs) {
            event.isCancelled = true
            val remaining = ((cooldownMs - (now - lastUse)) / 1000 + 1).toInt()
            player.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage(
                    "pvp.firework_infinity.cooldown",
                    mapOf("time" to remaining.toString())
                )
            )
            return
        }

        cooldowns[uuid] = now

        val def = PvpItemsService.getItem(type.itemId) ?: return
        NeuroTech.instance.server.scheduler.runTaskLater(NeuroTech.instance, Runnable {
            if (player.isOnline) PvpItemsService.giveOrDrop(player, PvpItemsService.createItem(def, 1))
        }, 2L)
    }
}
