package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.plugin.java.JavaPlugin

class ProjectilesConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "projectiles.yml") {

    @ConfigPath("arrows")
    lateinit var arrows: ConfigurationSection

    @ConfigPath("potions")
    lateinit var potions: ConfigurationSection
}
