package com.nexwave.neuro.commands

import com.nexwave.neuro.potions.service.PotionsService
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter

/**
 * Подсказывает аргументы для команд плагина.
 */
class GiveNeuroPotionTabCompleter : TabCompleter {

    /**
     * Формирует подсказки для автодополнения команды.
     */
    override fun onTabComplete(
        sender: CommandSender,
        command: Command,
        alias: String,
        args: Array<out String>
    ): MutableList<String>? {
        if (!sender.hasPermission("neuro.admin")) return mutableListOf()

        if (args.size == 1) {
            return Bukkit.getOnlinePlayers()
                .map { it.name }
                .filter { it.startsWith(args[0], true) }
                .toMutableList()
        }

        if (args.size == 2) {
            return PotionsService.getAllIds()
                .filter { it.startsWith(args[1], true) }
                .toMutableList()
        }

        return mutableListOf()
    }
}
