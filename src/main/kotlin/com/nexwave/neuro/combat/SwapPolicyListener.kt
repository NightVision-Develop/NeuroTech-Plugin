package com.nexwave.neuro.combat

import com.nexwave.neuro.NeuroTech
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent

/**
 * Содержит обработчики игровых событий для модуля боевой системы.
 */
class SwapPolicyListener : Listener {

    /**
     * Обрабатывает событие `PlayerSwapHandItemsEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onSwapHands(event: PlayerSwapHandItemsEvent) {
        val reason = SwapPolicy.checkHands(event.offHandItem, event.mainHandItem)
        if (reason != SwapPolicy.HandRuleViolation.NONE) {
            event.isCancelled = true
            sendBlockMessage(event.player, reason)
        }
    }

    /**
     * Обрабатывает событие `InventoryClickEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onInventoryClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return

        if (event.slot == OFFHAND_SLOT && event.clickedInventory?.type == org.bukkit.event.inventory.InventoryType.PLAYER) {
            val reason = when (event.click) {
                ClickType.NUMBER_KEY -> {
                    SwapPolicy.checkHands(player.inventory.itemInMainHand, player.inventory.getItem(event.hotbarButton))
                }
                ClickType.SWAP_OFFHAND -> {
                    SwapPolicy.checkHands(player.inventory.itemInOffHand, player.inventory.itemInMainHand)
                }
                else -> {
                    SwapPolicy.checkHands(player.inventory.itemInMainHand, event.cursor)
                }
            }
            if (reason != SwapPolicy.HandRuleViolation.NONE) {
                event.isCancelled = true
                sendBlockMessage(player, reason)
            }
            return
        }

        if (event.click == ClickType.SWAP_OFFHAND) {
            val reason = SwapPolicy.checkHands(player.inventory.itemInMainHand, event.currentItem)
            if (reason == SwapPolicy.HandRuleViolation.NONE) return
            event.isCancelled = true
            sendBlockMessage(player, reason)
        }
    }

    /**
     * Обрабатывает событие `InventoryDragEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onInventoryDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        val offHandRawSlot = event.rawSlots.firstOrNull { rawSlot ->
            event.view.getInventory(rawSlot)?.type == org.bukkit.event.inventory.InventoryType.PLAYER && event.view.convertSlot(rawSlot) == OFFHAND_SLOT
        } ?: return
        val offHandResult = event.newItems[offHandRawSlot] ?: event.oldCursor
        val reason = SwapPolicy.checkHands(player.inventory.itemInMainHand, offHandResult)
        if (reason != SwapPolicy.HandRuleViolation.NONE) {
            event.isCancelled = true
            sendBlockMessage(player, reason)
        }
    }

    /**
     * Отправляет данные или уведомление в нужную точку системы.
     */
    private fun sendBlockMessage(player: Player, reason: SwapPolicy.HandRuleViolation) {
        val path = reason.messagePath ?: return
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage(path))
    }

    private companion object {
        private const val OFFHAND_SLOT = 40
    }
}
