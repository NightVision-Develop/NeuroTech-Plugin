package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.plugin.java.JavaPlugin

/**
 * Предоставляет типизированный доступ к настройкам модуля конфигурации.
 */
class PotionsConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "potions.yml") {

    @ConfigPath("potions")
    lateinit var potions: ConfigurationSection

    @ConfigPath("runtime.splash-fallback-radius")
    var splashFallbackRadius: Double = 4.0

    @ConfigPath("runtime.splash-fallback-radius-y")
    var splashFallbackRadiusY: Double = 2.0

    @ConfigPath("runtime.splash-hud-message")
    var splashHudMessage: String = "{name} <gray>| <white>Длительность: <yellow>{duration}"

    @ConfigPath("runtime.splash-distance-falloff-enabled")
    var splashDistanceFalloffEnabled: Boolean = true

    @ConfigPath("runtime.splash-duration-min-multiplier")
    var splashDurationMinMultiplier: Double = 0.35

    @ConfigPath("runtime.splash-duration-max-distance")
    var splashDurationMaxDistance: Double = 30.0

    @ConfigPath("runtime.splash-duration-max-flight-ticks")
    var splashDurationMaxFlightTicks: Int = 40
}
