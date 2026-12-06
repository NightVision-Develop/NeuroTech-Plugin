package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.plugin.java.JavaPlugin

/**
 * Предоставляет типизированный доступ к настройкам модуля конфигурации.
 */
class RecipesConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "recipes.yml") {

    @ConfigPath("recipes")
    lateinit var recipes: ConfigurationSection
}
