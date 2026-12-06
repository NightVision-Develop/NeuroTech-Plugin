package com.nexwave.neuro.enchantments

import com.nexwave.neuro.NeuroTech
import net.md_5.bungee.api.ChatMessageType
import net.md_5.bungee.api.chat.TextComponent
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.PrepareAnvilEvent
import org.bukkit.event.player.PlayerItemDamageEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

/**
 * Содержит обработчики игровых событий для модуля кастомных чар.
 */
class EnchantBookAnvilListener : Listener {

    private val avariykaWarnMaskKey by lazy {
        org.bukkit.NamespacedKey(NeuroTech.instance, "enchant_avariyka_warn_mask")
    }

    /**
     * Обрабатывает событие `PrepareAnvilEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onAnvil(event: PrepareAnvilEvent) {
        val inventory = event.inventory
        val left = inventory.getItem(0)
        val right = inventory.getItem(1)

        if (!CustomEnchantManager.isCustomEnchantBook(right)) return

        event.result = null
        if (left == null || left.type == Material.AIR) return
        if (CustomEnchantManager.isUniqueItem(left)) return

        val enchantId = CustomEnchantManager.getEnchantIdFromBook(right) ?: return
        val enchantLevel = CustomEnchantManager.getEnchantLevelFromBook(right)

        val preview = left.clone()
        val applied = CustomEnchantManager.applyCustomEnchant(preview, enchantId, enchantLevel)
        if (!applied) return

        val vanillaCount = preview.enchantments.size
        val customCount = CustomEnchantManager.countCustomEnchants(preview)
        val cost = vanillaCount + customCount * 5

        inventory.repairCost = cost.coerceAtLeast(0)
        setAnvilMaxCost(inventory, cost)
        event.result = preview
    }

    /**
     * Обрабатывает событие `PlayerItemDamageEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onItemDamage(event: PlayerItemDamageEvent) {
        val item = event.item

        val fragileLevel = CustomEnchantManager.getCustomEnchantLevel(item, "fragile")
        if (fragileLevel > 0) {
            val multiplier = EnchantSettings.getLevelInt("fragile", fragileLevel, "durability-multiplier", 2).coerceAtLeast(1)
            event.damage = (event.damage * multiplier).coerceAtLeast(1)
        }

        val avariykaLevel = CustomEnchantManager.getCustomEnchantLevel(item, "avariyka")
        if (avariykaLevel <= 0) return

        val maxDurability = item.type.maxDurability.toInt()
        if (maxDurability <= 0) return
        val meta = item.itemMeta as? org.bukkit.inventory.meta.Damageable ?: return
        val newDamage = (meta.damage + event.damage).coerceAtMost(maxDurability)
        val remainPercent = ((maxDurability - newDamage).toDouble() / maxDurability.toDouble()) * 100.0

        var mask = item.itemMeta?.persistentDataContainer?.get(avariykaWarnMaskKey, PersistentDataType.INTEGER) ?: 0
        if (remainPercent > 15.0) {
            mask = 0
        }

        val thresholds = listOf(15, 10, 5)
        for ((index, threshold) in thresholds.withIndex()) {
            val bit = 1 shl index
            if (remainPercent <= threshold && (mask and bit) == 0) {
                sendAvariykaWarning(event.player, item, threshold)
                mask = mask or bit
            }
        }

        val updatedMeta = item.itemMeta ?: return
        updatedMeta.persistentDataContainer.set(avariykaWarnMaskKey, PersistentDataType.INTEGER, mask)
        item.itemMeta = updatedMeta
    }

    /**
     * Отправляет данные или уведомление в нужную точку системы.
     */
    private fun sendAvariykaWarning(player: org.bukkit.entity.Player, item: ItemStack, threshold: Int) {
        val itemName = NeuroTech.instance.ruConfig.getItemName(item)
        val actionbar = NeuroTech.instance.messagesConfig.getMessage(
            "enchantments.avariyka.actionbar",
            mapOf("item" to itemName, "percent" to threshold.toString())
        )
        val chat = NeuroTech.instance.messagesConfig.getMessage(
            "enchantments.avariyka.chat",
            mapOf("item" to itemName, "percent" to threshold.toString())
        )

        if (actionbar.isNotBlank()) {
            com.nexwave.neuro.utils.CooldownHud.setExtraLine(player, actionbar, 3000L)
        }
        if (chat.isNotBlank()) {
            player.sendMessage(chat)
        }

        val soundName = EnchantSettings.getString("avariyka", "sound", "ENTITY_ENDER_DRAGON_GROWL")
        val volume = EnchantSettings.getDouble("avariyka", "sound-volume", 1.5).toFloat().coerceAtLeast(0f)
        val pitch = EnchantSettings.getDouble("avariyka", "sound-pitch", 0.8).toFloat().coerceAtLeast(0f)
        runCatching { player.playSound(player.location, Sound.valueOf(soundName.uppercase()), volume, pitch) }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun setAnvilMaxCost(inventory: org.bukkit.inventory.AnvilInventory, cost: Int) {
        runCatching {
            val setter = inventory.javaClass.getMethod("setMaximumRepairCost", Int::class.javaPrimitiveType)
            setter.invoke(inventory, cost.coerceAtLeast(40))
        }
    }
}
