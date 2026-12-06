package com.nexwave.neuro.api

import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import org.bukkit.inventory.ItemStack

/**
 * Событие, вызываемое при использовании способности или кастомного предмета.
 *
 * @param player Игрок, использовавший способность
 * @param itemId ID кастомного предмета (из конфигурации)
 * @param item Сам предмет (ItemStack), может быть null (например, при попадании снаряда)
 * @param abilityType Тип способности (например, "right_click", "hit", "passive" и т.д.)
 * @param target Цель способности (если есть), иначе null
 */
class NeuroAbilityUseEvent(
    val player: Player,
    val itemId: String,
    val item: ItemStack?,
    val abilityType: String,
    val target: Entity? = null
) : Event() {

    companion object {
        @JvmField
        val HANDLERS = HandlerList()

        @JvmStatic
        fun getHandlerList(): HandlerList {
            return HANDLERS
        }
    }

    override fun getHandlers(): HandlerList {
        return HANDLERS
    }
}
