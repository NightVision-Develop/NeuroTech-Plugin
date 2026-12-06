package com.nexwave.neuro.mining

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.tech.TechItemService
import com.nexwave.neuro.utils.CooldownHud
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

/** Управляет сохраняемым режимом массового копания конкретного инструмента. */
object BulldozerModeManager {

    /** Возвращает true для инструментов с Дробителем и Деконструктора 3x3x3. */
    fun supports(item: ItemStack?): Boolean {
        if (item == null || item.type == Material.AIR) return false
        if (ItemManager.hasCustomEnchant(item, "crusher")) return true
        return TechItemService.getCustomId(item) == TechItemService.PICKAXE_DECONSTRUCTOR
    }

    /**
     * Возвращает сохранённый режим. При отсутствии PDC используется значение из
     * конфига, благодаря чему старые предметы продолжают работать.
     */
    fun isEnabled(item: ItemStack?): Boolean {
        val defaultEnabled = NeuroTech.instance.tuningConfig.bulldozerDefaultEnabled
        if (!NeuroTech.instance.tuningConfig.bulldozerToggleEnabled) return true
        if (item == null || !item.hasItemMeta()) return defaultEnabled

        val stored = item.itemMeta?.persistentDataContainer
            ?.get(Keys.BULLDOZER_ENABLED, PersistentDataType.BYTE)
        return resolveEnabled(stored, defaultEnabled)
    }

    /** Переключает режим и возвращает новое состояние либо null для неподдерживаемого предмета. */
    fun toggle(player: Player, item: ItemStack): Boolean? {
        val config = NeuroTech.instance.tuningConfig
        if (!config.bulldozerToggleEnabled || !supports(item)) return null

        val meta = item.itemMeta ?: return null
        val enabled = !isEnabled(item)
        meta.persistentDataContainer.set(
            Keys.BULLDOZER_ENABLED,
            PersistentDataType.BYTE,
            encodeEnabled(enabled)
        )
        item.itemMeta = meta
        player.inventory.setItemInMainHand(item)

        val messagePath = if (enabled) {
            "enchantments.bulldozer.enabled"
        } else {
            "enchantments.bulldozer.disabled"
        }
        val message = NeuroTech.instance.messagesConfig.getMessage(messagePath)
        CooldownHud.setExtraLine(
            player,
            message,
            config.bulldozerActionbarDurationMs.coerceAtLeast(1).toLong()
        )
        return enabled
    }

    internal fun resolveEnabled(stored: Byte?, defaultEnabled: Boolean): Boolean {
        return stored?.toInt()?.let { it != 0 } ?: defaultEnabled
    }

    internal fun encodeEnabled(enabled: Boolean): Byte = if (enabled) 1 else 0
}
