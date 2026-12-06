package com.nexwave.neuro.listeners

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.manager.ScriptManager
import com.nexwave.neuro.pvp.api.PvpItemType
import org.bukkit.entity.FallingBlock
import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.EntityChangeBlockEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.InventoryHolder
import org.bukkit.persistence.PersistentDataType

/**
 * Содержит обработчики игровых событий для модуля игровых событий.
 */
class BlockListener : Listener {

    /**
     * Обрабатывает событие `BlockPlaceEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    fun onBlockPlace(event: BlockPlaceEvent) {
        if (event.isCancelled) return
        val item = event.itemInHand
        val meta = item.itemMeta ?: return

        val customId = meta.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) ?: return

        if (PvpItemType.fromItemId(customId) != null) return
        val customItem = ItemManager.getItemById(customId)
        val allowPlace = when (val raw = customItem?.extraSettings?.get("allow-place")) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> raw.equals("true", true) || raw == "1"
            else -> false
        }
        if (allowPlace) return

        if (meta.persistentDataContainer.has(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)) {
            event.isCancelled = true
            event.player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("block.place_denied"))
        }
    }

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    fun onInteract(event: PlayerInteractEvent) {
        if (event.isCancelled) return
        val item = when (event.hand) {
            EquipmentSlot.OFF_HAND -> event.item ?: event.player.inventory.itemInOffHand
            else -> event.item ?: event.player.inventory.itemInMainHand
        }
        if (item.type.isAir) return
        val meta = item.itemMeta ?: return

        if (meta.persistentDataContainer.has(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)) {
            val customId = meta.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
            if (customId != null && PvpItemType.fromItemId(customId) != null) {
                return
            }

            if (event.action == Action.RIGHT_CLICK_AIR || event.action == Action.RIGHT_CLICK_BLOCK) {
                if (shouldSkipRightClick(event)) return

                val deniedMaterials = NeuroTech.instance.codeConfig.deniedMaterials
                if (deniedMaterials.contains(item.type.name)) {
                    event.setUseItemInHand(Event.Result.DENY)
                }

                ScriptManager.executeInteractScript(event, event.player, item)
            }
        }
    }

    /**
     * Определяет, должен ли модуль выполнить дополнительное действие.
     */
    private fun shouldSkipRightClick(event: PlayerInteractEvent): Boolean {
        if (event.action != Action.RIGHT_CLICK_BLOCK) return false
        val block = event.clickedBlock ?: return false
        return block.type.isInteractable || block.state is InventoryHolder
    }
}
