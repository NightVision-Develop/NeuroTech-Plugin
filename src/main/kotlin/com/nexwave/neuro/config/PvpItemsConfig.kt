package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.plugin.java.JavaPlugin

/**
 * Предоставляет типизированный доступ к настройкам модуля конфигурации.
 */
class PvpItemsConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "pvp_items.yml") {

    @ConfigPath("pvp_items")
    lateinit var pvpItems: ConfigurationSection
}
