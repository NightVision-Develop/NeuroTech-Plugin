package com.nexwave.neuro.mining

import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot

/** Обрабатывает переключение режима массового копания по Shift+ПКМ. */
class BulldozerModeListener : Listener {

    @EventHandler(priority = EventPriority.HIGHEST)
    fun onToggle(event: PlayerInteractEvent) {
        if (!event.player.isSneaking) return
        if (event.action != Action.RIGHT_CLICK_AIR && event.action != Action.RIGHT_CLICK_BLOCK) return
        if (event.hand != EquipmentSlot.HAND) return

        val item = event.item ?: event.player.inventory.itemInMainHand
        BulldozerModeManager.toggle(event.player, item) ?: return

        event.isCancelled = true
        event.setUseItemInHand(Event.Result.DENY)
        event.setUseInteractedBlock(Event.Result.DENY)
    }
}
