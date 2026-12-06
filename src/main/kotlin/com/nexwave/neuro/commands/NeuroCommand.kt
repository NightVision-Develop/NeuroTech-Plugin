package com.nexwave.neuro.commands

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.arrows.service.BossGuardService
import com.nexwave.neuro.combat.PvpStateProvider
import com.nexwave.neuro.enchantments.CustomEnchantManager
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.manager.RecipeManager
import com.nexwave.neuro.potions.service.PotionsService
import com.nexwave.neuro.projectiles.ProjectileManager
import com.nexwave.neuro.pvp.service.PvpItemsService
import com.nexwave.neuro.tech.TechItemService
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.block.Chest
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.EntityType
import org.bukkit.entity.Player

/**
 * Обрабатывает административную команду плагина.
 */
class NeuroCommand : CommandExecutor {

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
            sendHelp(sender)
            return true
        }

        return when (args[0].lowercase()) {
            "reload"     -> handleReload(sender)
            "item"       -> handleItem(sender, args.drop(1).toTypedArray())
            "enchant"    -> handleEnchant(sender, args.drop(1).toTypedArray())
            "arrow"      -> handleArrow(sender, args.drop(1).toTypedArray())
            "projectile" -> handleProjectile(sender, args.drop(1).toTypedArray())
            "potion"     -> handlePotion(sender, args.drop(1).toTypedArray())
            "pvpitem"    -> handlePvpItem(sender, args.drop(1).toTypedArray())
            "item_all"   -> handleItemAll(sender)
            "modeldata"  -> handleModelData(sender)
            "pvpdebug"   -> handlePvpDebug(sender, args.drop(1).toTypedArray())
            else -> { sendHelp(sender); true }
        }
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleReload(sender: CommandSender): Boolean {
        val plugin = NeuroTech.instance

        plugin.reloadRuntimeState()

        sender.sendMessage(plugin.messagesConfig.getMessage("give_command.reload_success"))
        playSound(sender, "success")
        return true
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleEnchant(sender: CommandSender, args: Array<out String>): Boolean {
        if (args.size < 3) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("enchantments.command.usage"))
            playSound(sender, "error")
            return true
        }

        val target = Bukkit.getPlayer(args[0]) ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.player_not_found", mapOf("player" to args[0])))
            playSound(sender, "error")
            return true
        }

        val enchantId = args[1].lowercase()
        val definition = CustomEnchantManager.getDefinition(enchantId) ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("enchantments.command.unknown_enchant", mapOf("enchant_id" to enchantId)))
            playSound(sender, "error")
            return true
        }

        val level = args[2].toIntOrNull()?.takeIf { it in 1..definition.maxLevel } ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("enchantments.command.invalid_level", mapOf("max" to definition.maxLevel.toString())))
            playSound(sender, "error")
            return true
        }

        val amount = parseAmount(sender, args.getOrNull(3)) ?: return true
        val book = CustomEnchantManager.createEnchantBook(enchantId, level) ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("enchantments.command.cannot_create_book"))
            playSound(sender, "error")
            return true
        }
        book.amount = amount
        ItemManager.giveOrDrop(target, book)

        sender.sendMessage(
            NeuroTech.instance.messagesConfig.getMessage(
                "enchantments.command.success_sender",
                mapOf(
                    "player" to target.name,
                    "enchant" to definition.name,
                    "level" to level.toString(),
                    "amount" to amount.toString()
                )
            )
        )
        playSound(sender, "success")
        playSound(target, "receive")
        return true
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleItem(sender: CommandSender, args: Array<out String>): Boolean {
        if (args.size < 2) {
            sender.sendMessage("§7Использование: /neuro item <игрок> <item_id> [количество]")
            return true
        }
        val target = Bukkit.getPlayer(args[0]) ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.player_not_found", mapOf("player" to args[0])))
            playSound(sender, "error")
            return true
        }
        val customItem = ItemManager.getItemById(args[1]) ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.item_not_found", mapOf("item_id" to args[1])))
            playSound(sender, "error")
            return true
        }
        if (customItem.id.equals(TechItemService.SPAWNER_UNIQ, true)) {
            val parsed = parseSpawnerGiveArgs(sender, args.drop(2).toTypedArray()) ?: return true
            repeat(parsed.amount) {
                val stack = TechItemService.createSpawnerItem(parsed.mob) ?: ItemManager.createItemStack(customItem)
                ItemManager.giveOrDrop(target, stack)
            }

            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.success_sender", mapOf(
                "amount" to parsed.amount.toString(), "item_name" to customItem.name, "player" to target.name
            )))
            playSound(sender, "success")
            playSound(target, "receive")
            return true
        }
        val amount = parseAmount(sender, args.getOrNull(2)) ?: return true

        repeat(amount) { ItemManager.giveOrDrop(target, ItemManager.createItemStack(customItem)) }

        sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.success_sender", mapOf(
            "amount" to amount.toString(), "item_name" to customItem.name, "player" to target.name
        )))
        playSound(sender, "success")
        playSound(target, "receive")
        return true
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleArrow(sender: CommandSender, args: Array<out String>): Boolean {
        if (args.size < 2) {
            sender.sendMessage(NeuroTech.instance.ruConfig.getText("arrow_command.usage"))
            return true
        }
        val target = Bukkit.getPlayer(args[0]) ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.player_not_found", mapOf("player" to args[0])))
            playSound(sender, "error")
            return true
        }
        val def = ArrowsService.getArrow(args[1]) ?: run {
            sender.sendMessage(NeuroTech.instance.ruConfig.getText("arrow_command.not_found", mapOf("id" to args[1])))
            playSound(sender, "error")
            return true
        }
        val amount = parseAmount(sender, args.getOrNull(2)) ?: return true

        val item = ArrowsService.createItem(def, amount)
        val itemName = NeuroTech.instance.ruConfig.getArrowName(def.id, NeuroTech.instance.ruConfig.getItemName(item).ifBlank { def.id })
        ItemManager.giveOrDrop(target, item)
        sender.sendMessage(NeuroTech.instance.ruConfig.getText("arrow_command.success_sender", mapOf(
                "amount" to amount.toString(),
                "item_name" to itemName,
                "player" to target.name
        )))
        playSound(sender, "success")
        playSound(target, "receive")
        return true
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleProjectile(sender: CommandSender, args: Array<out String>): Boolean {
        if (args.size < 2) {
            sender.sendMessage("§7Использование: /neuro projectile <игрок> <projectile_id> [количество]")
            return true
        }
        val target = Bukkit.getPlayer(args[0]) ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.player_not_found", mapOf("player" to args[0])))
            playSound(sender, "error")
            return true
        }
        val def = ProjectileManager.getProjectile(args[1]) ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.projectile_not_found", mapOf("projectile_id" to args[1])))
            playSound(sender, "error")
            return true
        }
        val amount = parseAmount(sender, args.getOrNull(2)) ?: return true

        ItemManager.giveOrDrop(target, ProjectileManager.createItem(def, amount))
        sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.success_sender", mapOf(
            "amount" to amount.toString(), "item_name" to def.name, "player" to target.name
        )))
        playSound(sender, "success")
        playSound(target, "receive")
        return true
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handlePotion(sender: CommandSender, args: Array<out String>): Boolean {
        if (args.size < 2) {
            sender.sendMessage(NeuroTech.instance.ruConfig.getText("potion_command.usage"))
            return true
        }
        val target = Bukkit.getPlayer(args[0]) ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("projectile_command.errors.player_not_found", mapOf("player" to args[0])))
            playSound(sender, "error")
            return true
        }
        val def = PotionsService.getPotion(args[1]) ?: run {
            sender.sendMessage(NeuroTech.instance.ruConfig.getText("potion_command.not_found", mapOf("id" to args[1])))
            playSound(sender, "error")
            return true
        }
        val amount = parseAmount(sender, args.getOrNull(2), def.defaultAmount) ?: return true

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
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handlePvpItem(sender: CommandSender, args: Array<out String>): Boolean {
        if (args.size < 2) {
            sender.sendMessage("§7Использование: /neuro pvpitem <игрок> <item_id> [количество]")
            return true
        }
        val target = Bukkit.getPlayer(args[0]) ?: run {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.player_not_found", mapOf("player" to args[0])))
            playSound(sender, "error")
            return true
        }
        val def = PvpItemsService.getItem(args[1]) ?: run {
            sender.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage(
                    "give_command.errors.item_not_found",
                    mapOf("item_id" to args[1])
                )
            )
            playSound(sender, "error")
            return true
        }
        val amount = parseAmount(sender, args.getOrNull(2)) ?: return true
        val localizedName = NeuroTech.instance.ruConfig.getPvpItemName(def.id, def.name)

        PvpItemsService.giveOrDrop(target, PvpItemsService.createItems(def, amount))
        sender.sendMessage(
            NeuroTech.instance.messagesConfig.getMessage(
                "give_command.success_sender",
                mapOf(
                    "amount" to amount.toString(),
                    "item_name" to localizedName,
                    "player" to target.name
                )
            )
        )
        playSound(sender, "success")
        playSound(target, "receive")
        return true
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleItemAll(sender: CommandSender): Boolean {
        if (sender !is Player) { sender.sendMessage("Эта команда только для игроков."); return true }

        val location = sender.location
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

        val inventory = (block1.state as Chest).inventory
        ItemManager.getAllItems().forEach { inventory.addItem(ItemManager.createItemStack(it)) }

        sender.sendMessage("§aСоздан сундук со всеми уникальными предметами!")
        playSound(sender, "success")
        return true
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleModelData(sender: CommandSender): Boolean {
        if (sender !is Player) { sender.sendMessage("Эта команда только для игроков."); return true }
        val item = sender.inventory.itemInMainHand
        if (item.type == Material.AIR || item.itemMeta == null || !item.itemMeta.hasCustomModelData()) {
            sender.sendMessage("§cПредмет в руке не имеет CustomModelData.")
            return true
        }
        sender.sendMessage("§7[NeuroTech] §fmodelData: §a${item.itemMeta.customModelData}")
        return true
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handlePvpDebug(sender: CommandSender, args: Array<out String>): Boolean {
        val cfg = NeuroTech.instance.combatConfig
        val provider = cfg.pvpProvider
        val serviceAvailable = PvpStateProvider.isServiceAvailable()
        sender.sendMessage("§7[PvPDebug] provider=$provider, serviceAvailable=$serviceAvailable")

        val target = when {
            args.isNotEmpty() -> Bukkit.getPlayer(args[0])
            sender is Player  -> sender
            else              -> null
        }
        if (target == null) {
            sender.sendMessage("§7[PvPDebug] использование: /neuro pvpdebug [player]")
            return true
        }
        sender.sendMessage("§7[PvPDebug] player=${target.name}, isInFight=${PvpStateProvider.isInFight(target)}, isInPvp=${PvpStateProvider.isInPvp(target)}")
        return true
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseAmount(sender: CommandSender, raw: String?, defaultAmount: Int = 1): Int? {
        if (raw == null) return defaultAmount.coerceAtLeast(1)
        val n = raw.toIntOrNull()?.takeIf { it > 0 }
        if (n == null) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.invalid_amount", mapOf("amount" to raw)))
            playSound(sender, "error")
            return null
        }
        return n
    }

    /**
     * Содержит логику, связанную с модулем команд.
     */
    private data class SpawnerGiveArgs(val amount: Int, val mob: EntityType?)

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseSpawnerGiveArgs(sender: CommandSender, args: Array<out String>): SpawnerGiveArgs? {
        if (args.isEmpty()) return SpawnerGiveArgs(1, null)
        if (args.size > 2) {
            sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.spawner_usage"))
            playSound(sender, "error")
            return null
        }

        var amount = 1
        var mobRaw: String? = null

        if (args.size == 1) {
            val numeric = args[0].toIntOrNull()
            if (numeric != null) {
                amount = numeric
            } else {
                mobRaw = args[0]
            }
        } else {
            val firstNum = args[0].toIntOrNull()
            val secondNum = args[1].toIntOrNull()
            when {
                firstNum != null && secondNum == null -> {
                    amount = firstNum
                    mobRaw = args[1]
                }

                firstNum == null && secondNum != null -> {
                    amount = secondNum
                    mobRaw = args[0]
                }

                else -> {
                    sender.sendMessage(NeuroTech.instance.messagesConfig.getMessage("give_command.errors.spawner_usage"))
                    playSound(sender, "error")
                    return null
                }
            }
        }

        if (amount <= 0) {
            sender.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage(
                    "give_command.errors.invalid_amount",
                    mapOf("amount" to amount.toString())
                )
            )
            playSound(sender, "error")
            return null
        }

        val mob = if (mobRaw != null) {
            val parsed = TechItemService.parseSpawnerMob(mobRaw)
            if (parsed == null) {
                sender.sendMessage(
                    NeuroTech.instance.messagesConfig.getMessage(
                        "give_command.errors.invalid_spawner_mob",
                        mapOf("mob" to mobRaw)
                    )
                )
                playSound(sender, "error")
                return null
            }
            parsed
        } else {
            null
        }

        return SpawnerGiveArgs(amount, mob)
    }

    /**
     * Запускает сопутствующий визуальный или звуковой эффект.
     */
    private fun playSound(sender: CommandSender, type: String) {
        if (sender !is Player) return
        val soundName = NeuroTech.instance.messagesConfig.config.getString("sounds.$type") ?: return
        try { sender.playSound(sender.location, Sound.valueOf(soundName), 1f, 1f) } catch (_: IllegalArgumentException) {}
    }

    /**
     * Отправляет данные или уведомление в нужную точку системы.
     */
    private fun sendHelp(sender: CommandSender) {
        sender.sendMessage("""
            §8§m──────────────────────────────
            §6§lNeuroTech §7— команды
            §e/neuro reload §7— перезагрузить конфиги
            §e/neuro item §f<игрок> <id> [кол] §7— выдать предмет
            §e/neuro enchant §f<игрок> <id> <уровень> [кол] §7— выдать книгу зачарования
            §e/neuro arrow §f<игрок> <id> [кол] §7— выдать стрелу
            §e/neuro projectile §f<игрок> <id> [кол] §7— выдать снаряд
            §e/neuro potion §f<игрок> <id> [кол] §7— выдать зелье
            §e/neuro pvpitem §f<игрок> <id> [кол] §7— выдать PVP-предмет
            §e/neuro item_all §7— сундук со всеми предметами
            §e/neuro modeldata §7— model-data предмета в руке
            §e/neuro pvpdebug §f[игрок] §7— отладка PvP-состояния
            §8§m──────────────────────────────
        """.trimIndent())
    }
}
