package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.plugin.java.JavaPlugin

/**
 * Предоставляет типизированный доступ к настройкам модуля конфигурации.
 */
class MainConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "config.yml") {

    @ConfigPath("permissions.shulker-open")
    var shulkerOpenPermission: String = "neuro.shulker.open"

    @ConfigPath("integrations.itemsadder-items")
    var itemsAdderItemsEnabled: Boolean = true

    @ConfigPath("unique-items.blocked-regions")
    var uniqueItemBlockedRegions: List<String> = listOf("spawn")
}
