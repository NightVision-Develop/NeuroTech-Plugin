package com.nexwave.neuro.pvp.handlers

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.pvp.api.PvpItemContext
import com.nexwave.neuro.pvp.api.PvpItemHandler
import com.nexwave.neuro.pvp.api.PvpItemType
import org.bukkit.Sound
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.block.data.Bisected
import org.bukkit.block.data.Openable
import org.bukkit.event.Event
import org.bukkit.event.block.Action
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack

/**
 * Обрабатывает профильный сценарий, связанный с модулем PvP-предметов.
 */
class IronKeyHandler : PvpItemHandler {

    private companion object {
        val ALLOWED_WORLDS = setOf("world", "world_nether", "world_the_end")
    }

    override val type = PvpItemType.IRON_KEY

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    override fun onRightClick(ctx: PvpItemContext, event: PlayerInteractEvent) {
        if (event.action != Action.RIGHT_CLICK_BLOCK) return
        if (event.hand != EquipmentSlot.HAND) return

        val clickedBlock = event.clickedBlock ?: return
        if (!canHandle(clickedBlock)) return
        if (clickedBlock.world.name !in ALLOWED_WORLDS) return

        val player = ctx.player

        event.isCancelled = true
        event.setUseItemInHand(Event.Result.DENY)
        event.setUseInteractedBlock(Event.Result.DENY)

        ctx.plugin.server.scheduler.runTask(ctx.plugin, Runnable {
            if (!player.isOnline) return@Runnable

            val liveBlock = clickedBlock.world.getBlockAt(clickedBlock.location)
            val handled = handleOpenable(player, liveBlock)

            if (handled) {
                consumeItem(player.inventory.itemInMainHand, player)
            }
        })
    }

    /**
     * Проверяет, допустимо ли действие в текущем контексте.
     */
    private fun canHandle(block: Block): Boolean {
        if (block.blockData !is Openable) return false
        val typeName = block.type.name
        return typeName.endsWith("_DOOR") || typeName.endsWith("_TRAPDOOR")
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleOpenable(player: org.bukkit.entity.Player, block: Block): Boolean {
        val openable = block.blockData as? Openable ?: return false
        val newState = !openable.isOpen
        setOpenState(block, newState)

        val bisected = block.blockData as? Bisected
        if (bisected != null) {
            val other = if (bisected.half == Bisected.Half.TOP) {
                block.getRelative(BlockFace.DOWN)
            } else {
                block.getRelative(BlockFace.UP)
            }

            if (other.blockData is Openable) {
                setOpenState(other, newState)
            }
        }

        val (openSound, closeSound) = if (block.type.name.contains("IRON")) {
            Sound.BLOCK_IRON_DOOR_OPEN to Sound.BLOCK_IRON_DOOR_CLOSE
        } else {
            Sound.BLOCK_WOODEN_DOOR_OPEN to Sound.BLOCK_WOODEN_DOOR_CLOSE
        }

        block.world.playSound(block.location, if (newState) openSound else closeSound, 1f, 1f)

        val path = if (newState) "pvp.iron_key.opened" else "pvp.iron_key.closed"
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage(path))
        return true
    }

    /**
     * Инкапсулирует отдельный шаг применения эффекта или обработчика.
     */
    private fun setOpenState(block: Block, open: Boolean) {
        val data = block.blockData as? Openable ?: return
        data.isOpen = open
        block.blockData = data
    }

    /**
     * Инкапсулирует отдельный шаг применения эффекта или обработчика.
     */
    private fun consumeItem(item: ItemStack, player: org.bukkit.entity.Player) {
        if (item.type.isAir) return

        if (item.amount <= 1) {
            player.inventory.setItemInMainHand(null)
        } else {
            item.amount = item.amount - 1
            player.inventory.setItemInMainHand(item)
        }

        player.updateInventory()
    }
}
