package com.nexwave.neuro.commands

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.arrows.service.BossGuardService
import com.nexwave.neuro.combat.PvpStateProvider
import com.nexwave.neuro.enchantments.CustomEnchantManager
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.manager.RecipeManager
import com.nexwave.neuro.projectiles.ProjectileManager
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.block.Chest
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/**
 * Обрабатывает административную команду плагина.
 */
class GiveNeuroItemCommand : CommandExecutor {

    /**
     * Обрабатывает выполнение команды и валидирует входные параметры.
     */
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (!sender.hasPermission("neuro.admin")) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.no_permission"))
            playSound(sender, "error")
            return true
        }

        if (args.isEmpty()) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.usage"))
            return true
        }

        if (args[0].equals("reload", ignoreCase = true)) {
            NeuroTech.instance.reloadRuntimeState()
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.reload_success"))
            playSound(sender, "success")
            return true
        }

        if(args[0].equals("item_all", ignoreCase = true)) {
            if (sender !is Player) {
                sender.sendMessage("Эта команда только для игроков.")
                return true
            }
            val player = sender
            val location = player.location

            val block1 = location.block
            val block2 = location.clone().add(1.0, 0.0, 0.0).block

            block1.type = Material.CHEST
            block2.type = Material.CHEST

            val chestData1 = block1.blockData as org.bukkit.block.data.type.Chest
            val chestData2 = block2.blockData as org.bukkit.block.data.type.Chest

            chestData1.type = org.bukkit.block.data.type.Chest.Type.LEFT
            chestData2.type = org.bukkit.block.data.type.Chest.Type.RIGHT

            block1.blockData = chestData1
            block2.blockData = chestData2

            val chestState = block1.state as Chest
            val inventory = chestState.inventory

            ItemManager.getAllItems().forEach {
                val itemStack = ItemManager.createItemStack(it)
                inventory.addItem(itemStack)
            }

            player.sendMessage("Создан сундук со всеми уникальными предметами!")
            playSound(player, "success")
            return true
        }

        if(args[0].equals("modeldata", ignoreCase = true)) {
            if (sender !is Player) return true
            val player = sender
            val item = player.inventory.itemInMainHand
            if (item.type != Material.AIR) {
                if (item.itemMeta != null && item.itemMeta.hasCustomModelData()) {
                    player.sendMessage("[time-command] Значение: modelData: ${item.itemMeta.customModelData}")
                    return true
                }
            }
            return false
        }

        if (args[0].equals("pvpdebug", ignoreCase = true)) {
            val cfg = NeuroTech.instance.combatConfig
            val provider = cfg.pvpProvider
            val serviceAvailable = PvpStateProvider.isServiceAvailable()

            val target = when {
                args.size >= 2 -> Bukkit.getPlayer(args[1])
                sender is Player -> sender
                else -> null
            }

            sender.sendMessage("§7[PvPDebug] provider=$provider, serviceAvailable=$serviceAvailable")

            if (target == null) {
                sender.sendMessage("§7[PvPDebug] usage: /giveneuroitem pvpdebug <player>")
                return true
            }

            val inFight = PvpStateProvider.isInFight(target)
            val inPvp = PvpStateProvider.isInPvp(target)
            sender.sendMessage("§7[PvPDebug] player=${target.name}, isInFight=$inFight, isInPvp=$inPvp")
            return true
        }

        if (args[0].equals("arrow", ignoreCase = true)) {
            return handleArrowSubCommand(sender, args)
        }

        if (args.size < 2) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.usage"))
            return true
        }

        val target = Bukkit.getPlayer(args[0])
        if (target == null) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.player_not_found", mapOf("player" to args[0])))
            playSound(sender, "error")
            return true
        }

        val itemId = args[1]
        val customItem = ItemManager.getItemById(itemId)
        if (customItem == null) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.item_not_found", mapOf("item_id" to itemId)))
            playSound(sender, "error")
            return true
        }

        var amount = 1
        if (args.size >= 3) {
            try {
                amount = args[2].toInt()
                if (amount <= 0) throw NumberFormatException()
            } catch (e: NumberFormatException) {
                sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.invalid_amount", mapOf("amount" to args[2])))
                playSound(sender, "error")
                return true
            }
        }

        repeat(amount) {
            val itemStack = ItemManager.createItemStack(customItem)
            ItemManager.giveOrDrop(target, itemStack)
        }

        sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.success_sender", mapOf(
            "amount" to amount.toString(),
            "item_name" to customItem.name,
            "player" to target.name
        )))

        playSound(sender, "success")
        playSound(target, "receive")

        return true
    }

    /**
     * Запускает сопутствующий визуальный или звуковой эффект.
     */
    private fun playSound(sender: CommandSender, type: String) {
        if (sender is Player) {
            val soundName = NeuroTech.instance.messagesConfig.config.getString("sounds.$type")
            if (soundName != null) {
                try {
                    sender.playSound(sender.location, Sound.valueOf(soundName), 1f, 1f)
                } catch (e: IllegalArgumentException) {
                }
            }
        }
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleArrowSubCommand(sender: CommandSender, args: Array<out String>): Boolean {
        if (args.size < 3) {
            sender.sendMessage("§7Использование: /giveneuroitem arrow <игрок> <arrow_id> [количество]")
            return true
        }

        val target = Bukkit.getPlayer(args[1])
        if (target == null) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.player_not_found", mapOf("player" to args[1])))
            playSound(sender, "error")
            return true
        }

        val arrowId = args[2]
        val def = ArrowsService.getArrow(arrowId)
        if (def == null) {
            sender.sendMessage("§cСтрела с ID §f$arrowId§c не найдена.")
            playSound(sender, "error")
            return true
        }

        var amount = 1
        if (args.size >= 4) {
            amount = args[3].toIntOrNull()?.takeIf { it > 0 } ?: run {
                sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.invalid_amount", mapOf("amount" to args[3])))
                playSound(sender, "error")
                return true
            }
        }

        val item = ArrowsService.createItem(def, amount)
        ItemManager.giveOrDrop(target, item)

        sender.sendMessage("§aВыдано §f$amount§a стрелы(стрел) §f${def.id}§a игроку §f${target.name}§a.")
        playSound(sender, "success")
        playSound(target, "receive")
        return true
    }
}
