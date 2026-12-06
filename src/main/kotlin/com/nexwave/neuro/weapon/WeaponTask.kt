package com.nexwave.neuro.weapon

import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.UniqueItemRegionGuard
import org.bukkit.Bukkit

/**
 * Выполняет периодическую обработку, связанную с модулем оружия.
 */
class WeaponTask : Runnable {

    /**
     * Запускает основной цикл обработки, за который отвечает текущий компонент.
     */
    override fun run() {
        for (player in Bukkit.getOnlinePlayers()) {
            ItemManager.syncHeldCombatAttributes(player)
            val item = player.inventory.itemInMainHand
            if (UniqueItemRegionGuard.isUseBlocked(player, item)) continue
            if (!item.hasItemMeta()) continue

            val id = ItemManager.resolveCustomItemId(item) ?: continue
            val handler = WeaponRegistry.getWeapon(id) ?: continue

            handler.onTick(player, item)
        }
    }
}
