package com.nexwave.neuro.enchantments

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.items.ItemManager
import org.bukkit.enchantments.Enchantment
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.inventory.ItemStack
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom

/**
 * Содержит обработчики игровых событий для модуля кастомных чар.
 */
class RetentionEnchantListener : Listener {

    private val keepOnDeath = mutableMapOf<UUID, MutableList<ItemStack>>()

    /**
     * Обрабатывает событие `PlayerDeathEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onDeath(event: PlayerDeathEvent) {
        val chance = EnchantSettings.getDouble("zakrep", "save-chance", 0.50).coerceIn(0.0, 1.0)
        if (chance <= 0.0) return

        val saved = mutableListOf<ItemStack>()
        val iterator = event.drops.iterator()
        while (iterator.hasNext()) {
            val drop = iterator.next() ?: continue
            if (!ItemManager.hasCustomEnchant(drop, "zakrep")) continue
            if (drop.containsEnchantment(Enchantment.VANISHING_CURSE)) continue
            if (ThreadLocalRandom.current().nextDouble() > chance) continue

            saved += drop.clone()
            iterator.remove()
        }

        if (saved.isNotEmpty()) {
            keepOnDeath.getOrPut(event.entity.uniqueId) { mutableListOf() }.addAll(saved)
        }
    }

    /**
     * Обрабатывает событие `PlayerRespawnEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onRespawn(event: PlayerRespawnEvent) {
        val player = event.player
        val saved = keepOnDeath.remove(player.uniqueId) ?: return
        if (saved.isEmpty()) return

        NeuroTech.instance.server.scheduler.runTaskLater(NeuroTech.instance, Runnable {
            val leftovers = mutableListOf<ItemStack>()
            for (item in saved) {
                val rest = player.inventory.addItem(item)
                if (rest.isNotEmpty()) {
                    leftovers.addAll(rest.values.map { it.clone() })
                }
            }
            for (left in leftovers) {
                player.world.dropItemNaturally(player.location, left)
            }
        }, 1L)
    }

    /**
     * Обрабатывает событие `PlayerQuitEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        keepOnDeath.remove(event.player.uniqueId)
    }
}
