package com.nexwave.neuro.pvp.handlers

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.armor.ArmorInventoryHelper
import com.nexwave.neuro.pvp.api.PvpItemContext
import com.nexwave.neuro.pvp.api.PvpItemHandler
import com.nexwave.neuro.pvp.api.PvpItemType
import org.bukkit.Sound
import org.bukkit.event.Event
import org.bukkit.event.block.Action
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot

/**
 * Обрабатывает профильный сценарий, связанный с модулем PvP-предметов.
 */
class ElytraInfinityHandler : PvpItemHandler {

    override val type = PvpItemType.ELYTRA_INFINITY

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    override fun onRightClick(ctx: PvpItemContext, event: PlayerInteractEvent) {
        if (event.hand != EquipmentSlot.HAND) return
        if (event.action != Action.RIGHT_CLICK_AIR && event.action != Action.RIGHT_CLICK_BLOCK) return
        event.isCancelled = true
        event.setUseItemInHand(Event.Result.DENY)
        event.setUseInteractedBlock(Event.Result.DENY)

        val player = ctx.player

        ctx.plugin.server.scheduler.runTask(ctx.plugin, Runnable {
            if (!player.isOnline) return@Runnable

            val previousChestplate = player.inventory.chestplate?.clone()
            val hadVirtualLinkedChest = ArmorInventoryHelper.isVisibleLinkedChestForCurrentHelmet(player)
            ArmorInventoryHelper.equipUniqueElytraFromHand(player, EquipmentSlot.HAND)
                ?: return@Runnable
            player.updateInventory()

            player.playSound(player.location, Sound.ITEM_ARMOR_EQUIP_ELYTRA, 1f, 1f)
            val path = if (!ArmorInventoryHelper.isEmpty(previousChestplate) && !hadVirtualLinkedChest) {
                "pvp.elytra_infinity.swapped"
            } else {
                "pvp.elytra_infinity.equipped"
            }
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage(path))
        })
    }
}
