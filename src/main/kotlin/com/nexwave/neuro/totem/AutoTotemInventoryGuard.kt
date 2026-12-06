package com.nexwave.neuro.totem

import com.nexwave.neuro.combat.SwapPolicy
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.ItemStack

/**
 * Содержит логику, связанную с модулем тотемов.
 */
object AutoTotemInventoryGuard {

    /**
     * Определяет, должен ли модуль выполнить дополнительное действие.
     */
    fun shouldBlockSelection(player: Player, newSlot: Int): Boolean {
        return false
    }

    /**
     * Определяет, должен ли модуль выполнить дополнительное действие.
     */
    fun shouldBlockHandSwap(mainHandItem: ItemStack?, offHandItem: ItemStack?): Boolean {
        return false
    }

    /**
     * Определяет, должен ли модуль выполнить дополнительное действие.
     */
    fun shouldBlockDrop(item: ItemStack?): Boolean {
        return false
    }

    /**
     * Определяет, должен ли модуль выполнить дополнительное действие.
     */
    fun shouldBlockClick(event: InventoryClickEvent, player: Player): Boolean {
        if (event.action == InventoryAction.COLLECT_TO_CURSOR &&
            (SwapPolicy.isAutoTotem(event.cursor) ||
                (event.cursor?.type == Material.TOTEM_OF_UNDYING && countAutoTotems(player) > 0))
        ) {
            return true
        }

        return false
    }

    /**
     * Определяет, должен ли модуль выполнить дополнительное действие.
     */
    fun shouldBlockDrag(event: InventoryDragEvent, player: Player): Boolean {
        return false
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun countAutoTotems(player: Player): Int {
        val inventory = player.inventory
        var count = 0
        for (slot in 0 until 36) {
            if (SwapPolicy.isAutoTotem(inventory.getItem(slot))) {
                count++
            }
        }
        if (SwapPolicy.isAutoTotem(inventory.itemInOffHand)) {
            count++
        }
        return count
    }

}
