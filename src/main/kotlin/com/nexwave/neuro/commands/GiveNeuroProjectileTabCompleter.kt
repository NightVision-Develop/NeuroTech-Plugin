package com.nexwave.neuro.commands

import com.nexwave.neuro.projectiles.ProjectileManager
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter

class GiveNeuroProjectileTabCompleter : TabCompleter {

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): MutableList<String>? {
        if (!sender.hasPermission("neuro.admin")) return mutableListOf()

        if (args.size == 1) {
            val players = Bukkit.getOnlinePlayers().map { it.name }.toMutableList()
            return players.filter { it.startsWith(args[0], true) }.toMutableList()
        }

        if (args.size == 2) {
            val ids = ProjectileManager.getAllIds()
            return ids.filter { it.startsWith(args[1], true) }.toMutableList()
        }

        return mutableListOf()
    }
}
