package com.nexwave.neuro.energy

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.utils.ActivationSettings
import com.nexwave.neuro.utils.SneakTapTracker
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.UniqueItemRegionGuard
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.player.PlayerToggleSneakEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import java.util.UUID

/**
 * Содержит обработчики игровых событий для модуля энергетических блоков.
 */
class EnergyBlockListener : Listener {

    private val sneakStates = mutableMapOf<String, SneakTapTracker.State>()

    /**
     * Обрабатывает событие `BlockPlaceEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onBlockPlace(event: BlockPlaceEvent) {
        val item = event.itemInHand
        if (isEnergyBlock(item)) {
            event.isCancelled = true
        }
    }

    /**
     * Обрабатывает событие `PlayerToggleSneakEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onSneak(event: PlayerToggleSneakEvent) {
        if (!event.isSneaking) return

        val player = event.player
        if (UniqueItemRegionGuard.denyAndNotify(player, player.inventory.itemInOffHand)) return

        val openType = player.openInventory.type
        if (openType != InventoryType.CRAFTING && openType != InventoryType.CREATIVE) return

        val handlers = getHandlersFromHands(player)
        if (handlers.isEmpty()) return

        val cfg = NeuroTech.instance.sneakConfig
        if (!cfg.energyBlockSneakEnabled) return

        for (handler in handlers) {

            val sTaps   = ActivationSettings.get(handler.id, "sneak-taps",      cfg.energyBlockTaps)
            val sWindow = ActivationSettings.get(handler.id, "sneak-window-ms", cfg.energyBlockWindowMs)
            val sKey    = ActivationSettings.tapKey(player.uniqueId, handler.id)
            if (!SneakTapTracker.registerTap(sneakStates, sKey, sTaps, sWindow)) continue

            val abilityEvent = NeuroAbilityUseEvent(player, handler.id, null, "energy_double_shift", null)
            Bukkit.getPluginManager().callEvent(abilityEvent)
            handler.onDoubleShift(player)
        }
    }

    /**
     * Позволяет изменить или дополнить обработку урона в момент его нанесения.
     */
    @EventHandler
    fun onDamage(event: EntityDamageByEntityEvent) {
        if (event.isCancelled) return
        if (event.damager is Player) {
            val player = event.damager as Player
            if (UniqueItemRegionGuard.isUseBlocked(player, player.inventory.itemInOffHand)) return
            val handlers = getHandlersFromHands(player)
            for (handler in handlers) {
                handler.onPassive(player, event)
            }
        }

        if (event.entity is Player) {
            val player = event.entity as Player
            if (UniqueItemRegionGuard.isUseBlocked(player, player.inventory.itemInOffHand)) return
            val handlers = getHandlersFromHands(player)
            for (handler in handlers) {
                handler.onPassive(player, event)
            }
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getHandlersFromHands(player: Player): List<EnergyBlockHandler> {

        val off = getHandler(player.inventory.itemInOffHand) ?: return emptyList()
        return listOf(off)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getHandler(item: ItemStack?): EnergyBlockHandler? {
        if (item == null || !item.hasItemMeta()) return null
        val id = item.itemMeta!!.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) ?: return null
        return EnergyBlockRegistry.getHandler(id.lowercase())
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isEnergyBlock(item: ItemStack?): Boolean {
        if (item == null || !item.hasItemMeta()) return false
        val id = item.itemMeta!!.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) ?: return false
        return id.contains("energyblock")
    }
}
