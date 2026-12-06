package com.nexwave.neuro.items

import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerItemConsumeEvent

/** Cancels vanilla use before NeuroTech's feature listeners process the same action. */
class UniqueItemRegionListener : Listener {

    @EventHandler(priority = EventPriority.LOWEST)
    fun onInteract(event: PlayerInteractEvent) {
        val item = event.item ?: when (event.hand) {
            org.bukkit.inventory.EquipmentSlot.OFF_HAND -> event.player.inventory.itemInOffHand
            else -> event.player.inventory.itemInMainHand
        }
        if (!UniqueItemRegionGuard.denyAndNotify(event.player, item)) return
        event.isCancelled = true
        event.setUseItemInHand(Event.Result.DENY)
        event.setUseInteractedBlock(Event.Result.DENY)
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onInteractEntity(event: PlayerInteractEntityEvent) {
        val item = if (event.hand == org.bukkit.inventory.EquipmentSlot.OFF_HAND) {
            event.player.inventory.itemInOffHand
        } else {
            event.player.inventory.itemInMainHand
        }
        if (UniqueItemRegionGuard.denyAndNotify(event.player, item)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onPlace(event: BlockPlaceEvent) {
        if (UniqueItemRegionGuard.denyAndNotify(event.player, event.itemInHand)) {
            event.isCancelled = true
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onBreak(event: BlockBreakEvent) {
        if (UniqueItemRegionGuard.denyAndNotify(event.player, event.player.inventory.itemInMainHand)) {
            event.isCancelled = true
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onConsume(event: PlayerItemConsumeEvent) {
        if (UniqueItemRegionGuard.denyAndNotify(event.player, event.item)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onShoot(event: EntityShootBowEvent) {
        val player = event.entity as? Player ?: return
        if (UniqueItemRegionGuard.denyAndNotify(player, event.bow)) event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onAttack(event: EntityDamageByEntityEvent) {
        val player = event.damager as? Player ?: return
        if (UniqueItemRegionGuard.denyAndNotify(player, player.inventory.itemInMainHand)) {
            event.isCancelled = true
        }
    }
}
