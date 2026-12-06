package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.utils.colorize
import org.bukkit.Material
import org.bukkit.entity.EntityType
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.potion.PotionEffectType

/**
 * Предоставляет типизированный доступ к настройкам модуля конфигурации.
 */
class RuConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "ru.yml") {

    fun getText(path: String, placeholders: Map<String, String> = emptyMap(), fallback: String = ""): String {
        var message = config.getString(path, fallback) ?: fallback
        for ((key, value) in placeholders) {
            message = message.replace("{$key}", value)
        }
        return message.colorize()
    }

    fun getPvpItemName(itemId: String, fallback: String = itemId): String {
        return (config.getString("pvp_items.$itemId") ?: fallback).colorize()
    }

    fun getArrowName(arrowId: String, fallback: String = arrowId): String {
        return (config.getString("arrows.$arrowId") ?: fallback).colorize()
    }

    fun getPotionName(potionId: String, fallback: String = potionId): String {
        return (config.getString("potions.$potionId") ?: fallback).colorize()
    }

    /**
     * Возвращает локализованное имя нейровизора по ID предмета.
     */
    fun getNeirovisorName(armorId: String): String {
        val key = armorId.removeSuffix("_neirovisor").removeSuffix("_helmet")
        return config.getString("neirovisor.$key") ?: armorId
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getEffectName(effectType: PotionEffectType): String {
        val key = effectType.name
        val value = config.getString("effects.$key", key) ?: key
        return value.colorize()
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getMobName(entityType: EntityType): String {
        val key = entityType.name
        return config.getString("mobs.$key") ?: entityType.name.lowercase().replace('_', ' ')
    }

    @Suppress("DEPRECATION")
    fun getItemName(item: ItemStack): String {
        val meta = item.itemMeta
        if (meta != null && meta.hasDisplayName()) {
            return meta.displayName
        }
        return getMaterialName(item.type)
    }

    fun getMaterialName(material: Material): String {
        val key = material.name
        return config.getString("materials.$key") ?: material.name.lowercase().replace('_', ' ')
    }
}
