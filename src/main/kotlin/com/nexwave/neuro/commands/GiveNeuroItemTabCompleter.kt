package com.nexwave.neuro.commands

import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.items.ItemManager
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter

/**
 * Подсказывает аргументы для команд плагина.
 */
class GiveNeuroItemTabCompleter : TabCompleter {

    /**
     * Формирует подсказки для автодополнения команды.
     */
    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): MutableList<String>? {
        if (!sender.hasPermission("neuro.admin")) return mutableListOf()

        if (args.size == 1) {
            val players = Bukkit.getOnlinePlayers().map { it.name }.toMutableList()
            players.add("reload")
            players.add("modeldata")
            players.add("item_all")
            players.add("pvpdebug")
            players.add("arrow")
            return players.filter { it.startsWith(args[0], true) }.toMutableList()
        }

        if (args.size == 2) {
            if (args[0].equals("reload", ignoreCase = true)) return mutableListOf()
            if (args[0].equals("modeldata", ignoreCase = true)) return mutableListOf()
            if (args[0].equals("item_all", ignoreCase = true)) return mutableListOf()
            if (args[0].equals("arrow", ignoreCase = true) || args[0].equals("pvpdebug", ignoreCase = true)) {
                return Bukkit.getOnlinePlayers()
                    .map { it.name }
                    .filter { it.startsWith(args[1], true) }
                    .toMutableList()
            }
            val items = ItemManager.getAllItems().map { it.id }
            return items.filter { it.startsWith(args[1], true) }.toMutableList()
        }

        if (args.size == 3 && args[0].equals("arrow", ignoreCase = true)) {
            val arrowIds = ArrowsService.getAllIds()
            return arrowIds.filter { it.startsWith(args[2], true) }.toMutableList()
        }

        return mutableListOf()
    }
}
