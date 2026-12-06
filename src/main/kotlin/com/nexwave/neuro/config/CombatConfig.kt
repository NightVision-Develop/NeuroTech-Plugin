package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.plugin.java.JavaPlugin

class CombatConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "combat.yml") {

    @ConfigPath("weapon-swap.enabled")
    var weaponSwapEnabled: Boolean = true

    @ConfigPath("weapon-swap.melee-to-melee")
    var meleeToMelee: Double = 1.0

    @ConfigPath("weapon-swap.ranged-to-ranged")
    var rangedToRanged: Double = 1.2

    @ConfigPath("weapon-swap.melee-to-ranged")
    var meleeToRanged: Double = 0.6

    @ConfigPath("weapon-swap.ranged-to-melee")
    var rangedToMelee: Double = 0.9

    @ConfigPath("armor-swap.enabled")
    var armorSwapEnabled: Boolean = true

    @ConfigPath("armor-swap.cooldown")
    var armorSwapCooldown: Double = 5.0

    @ConfigPath("armor-swap.block-in-pvp")
    var armorSwapBlockInPvp: Boolean = true

    @ConfigPath("pvp.provider")
    var pvpProvider: String = "stub"

    @ConfigPath("pvp.metadata-key")
    var pvpMetadataKey: String = "in_pvp"

    @ConfigPath("pvp.scoreboard-tag")
    var pvpScoreboardTag: String = "pvp"
}
