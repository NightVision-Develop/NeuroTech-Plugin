package com.nexwave.neuro.enchantments

import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockExplodeEvent
import org.bukkit.event.block.BlockIgniteEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityExplodeEvent

/** Запрещает взрывы в регионах WorldGuard, ID которых не начинается с ar. */
class RegionExplosionListener : Listener {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onEntityExplode(event: EntityExplodeEvent) {
        if (isProtected(event.location)) {
            event.isCancelled = true
            return
        }
        event.blockList().removeIf { isProtected(it.location) }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onBlockExplode(event: BlockExplodeEvent) {
        if (isProtected(event.block.location)) {
            event.isCancelled = true
            return
        }
        event.blockList().removeIf { isProtected(it.location) }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onExplosionIgnite(event: BlockIgniteEvent) {
        if (event.cause == BlockIgniteEvent.IgniteCause.EXPLOSION && isProtected(event.block.location)) {
            event.isCancelled = true
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onExplosionDamage(event: EntityDamageEvent) {
        if (event.cause != EntityDamageEvent.DamageCause.BLOCK_EXPLOSION &&
            event.cause != EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
        ) return
        if (isProtected(event.entity.location)) event.isCancelled = true
    }

    private fun isProtected(location: org.bukkit.Location): Boolean =
        RegionProtectionService.isExplosionBlocked(location)
}
