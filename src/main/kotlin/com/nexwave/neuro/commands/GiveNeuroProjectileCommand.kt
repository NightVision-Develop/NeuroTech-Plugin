package com.nexwave.neuro.commands

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.projectiles.ProjectileManager
import org.bukkit.Bukkit
import org.bukkit.Sound
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class GiveNeuroProjectileCommand : CommandExecutor {

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (!sender.hasPermission("neuro.admin")) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.no_permission"))
            playSound(sender, "error")
            return true
        }

        if (args.isEmpty()) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.usage"))
            return true
        }

        if (args.size < 2) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.usage"))
            return true
        }

        val target = Bukkit.getPlayer(args[0])
        if (target == null) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.player_not_found", mapOf("player" to args[0])))
            playSound(sender, "error")
            return true
        }

        val projectileId = args[1]
        val def = ProjectileManager.getProjectile(projectileId)
        if (def == null) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.projectile_not_found", mapOf("projectile_id" to projectileId)))
            playSound(sender, "error")
            return true
        }

        var amount = 1
        if (args.size >= 3) {
            try {
                amount = args[2].toInt()
            } catch (e: NumberFormatException) {
                sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.invalid_amount", mapOf("amount" to args[2])))
                playSound(sender, "error")
                return true
            }
        }

        val item = ProjectileManager.createItem(def, amount)
        ItemManager.giveOrDrop(target, item)

        sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.success_sender", mapOf(
            "amount" to amount.toString(),
            "item_name" to def.name,
            "player" to target.name
        )))
        playSound(sender, "success")
        playSound(target, "receive")
        return true
    }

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
}
