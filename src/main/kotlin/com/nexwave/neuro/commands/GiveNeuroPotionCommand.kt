package com.nexwave.neuro.commands

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.potions.service.PotionsService
import org.bukkit.Bukkit
import org.bukkit.Sound
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/**
 * Обрабатывает административную команду плагина.
 */
class GiveNeuroPotionCommand : CommandExecutor {

    /**
     * Обрабатывает выполнение команды и валидирует входные параметры.
     */
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (!sender.hasPermission("neuro.admin")) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.no_permission"))
            playSound(sender, "error")
            return true
        }

        if (args.size < 2) {
            sender.sendMessage(NeuroTech.instance.ruConfig.getText("potion_command.legacy_usage"))
            return true
        }

        val target = Bukkit.getPlayer(args[0])
        if (target == null) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.player_not_found", mapOf("player" to args[0])))
            playSound(sender, "error")
            return true
        }

        val potionId = args[1]
        val def = PotionsService.getPotion(potionId)
        if (def == null) {
            sender.sendMessage(NeuroTech.instance.ruConfig.getText("potion_command.not_found", mapOf("id" to potionId)))
            playSound(sender, "error")
            return true
        }

        var amount = def.defaultAmount
        if (args.size >= 3) {
            amount = args[2].toIntOrNull()?.takeIf { it > 0 } ?: run {
                sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.invalid_amount", mapOf("amount" to args[2])))
                playSound(sender, "error")
                return true
            }
        }

        val item = PotionsService.createItem(def, amount)
        val itemName = NeuroTech.instance.ruConfig.getPotionName(def.id, NeuroTech.instance.ruConfig.getItemName(item).ifBlank { def.id })
        ItemManager.giveOrDrop(target, item)
        sender.sendMessage(NeuroTech.instance.ruConfig.getText("potion_command.success_sender", mapOf(
                "amount" to amount.toString(),
                "item_name" to itemName,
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
                } catch (_: IllegalArgumentException) {
                }
            }
        }
    }
}
