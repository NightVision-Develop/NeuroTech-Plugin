package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.plugin.java.JavaPlugin

class CustomEnchantsConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "custom_enchants.yml") {

    @ConfigPath("max-custom-enchants-per-item")
    var maxCustomEnchantsPerItem: Int = 2

    @ConfigPath("allow-unknown")
    var allowUnknown: Boolean = false

    @ConfigPath("enchantments")
    var enchantments: ConfigurationSection? = null
}
