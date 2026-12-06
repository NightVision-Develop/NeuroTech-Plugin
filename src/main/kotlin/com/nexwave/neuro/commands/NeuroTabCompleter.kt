package com.nexwave.neuro.commands

import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.enchantments.CustomEnchantManager
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.potions.service.PotionsService
import com.nexwave.neuro.projectiles.ProjectileManager
import com.nexwave.neuro.pvp.service.PvpItemsService
import com.nexwave.neuro.tech.TechItemService
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter

/**
 * Подсказывает аргументы для команд плагина.
 */
class NeuroTabCompleter : TabCompleter {

    private val subcommands = listOf(
        "reload", "item", "enchant", "arrow", "projectile", "potion", "pvpitem",
        "item_all", "modeldata", "pvpdebug"
    )

    private val noPlayerSubs = setOf("reload", "item_all", "modeldata")

    /**
     * Формирует подсказки для автодополнения команды.
     */
    override fun onTabComplete(
        sender: CommandSender, command: Command, alias: String, args: Array<out String>
    ): MutableList<String> {
        if (!sender.hasPermission("neuro.admin")) return mutableListOf()

        return when (args.size) {
            1 -> subcommands.filter { it.startsWith(args[0], true) }.toMutableList()

            2 -> {
                val sub = args[0].lowercase()
                if (sub in noPlayerSubs) return mutableListOf()
                Bukkit.getOnlinePlayers()
                    .map { it.name }
                    .filter { it.startsWith(args[1], true) }
                    .toMutableList()
            }

            3 -> {
                val ids = when (args[0].lowercase()) {
                    "item"       -> ItemManager.getAllItems().map { it.id }
                    "enchant"    -> CustomEnchantManager.getAllEnchantIds()
                    "arrow"      -> ArrowsService.getAllIds()
                    "projectile" -> ProjectileManager.getAllIds()
                    "potion"     -> PotionsService.getAllIds()
                    "pvpitem"    -> PvpItemsService.getAllIds()
                    else         -> emptyList()
                }
                ids.filter { it.startsWith(args[2], true) }.toMutableList()
            }

            4 -> {
                if (args[0].equals("enchant", true)) {
                    val def = CustomEnchantManager.getDefinition(args[2]) ?: return mutableListOf()
                    return (1..def.maxLevel).map { it.toString() }
                        .filter { it.startsWith(args[3], true) }
                        .toMutableList()
                }
                if (args[0].equals("item", true) && args[2].equals(TechItemService.SPAWNER_UNIQ, true)) {
                    val suggestions = mutableListOf("1", "8", "16")
                    suggestions.addAll(TechItemService.allowedMobsForSpawner())
                    return suggestions.filter { it.startsWith(args[3], true) }.toMutableList()
                }
                mutableListOf()
            }

            5 -> {
                if (args[0].equals("enchant", true)) {
                    return mutableListOf("1", "8", "16", "32")
                        .filter { it.startsWith(args[4], true) }
                        .toMutableList()
                }
                if (args[0].equals("item", true) && args[2].equals(TechItemService.SPAWNER_UNIQ, true)) {
                    if (args[3].toIntOrNull() != null) {
                        return TechItemService.allowedMobsForSpawner()
                            .filter { it.startsWith(args[4], true) }
                            .toMutableList()
                    }
                    return mutableListOf("1", "8", "16")
                        .filter { it.startsWith(args[4], true) }
                        .toMutableList()
                }
                mutableListOf()
            }

            else -> mutableListOf()
        }
    }
}
