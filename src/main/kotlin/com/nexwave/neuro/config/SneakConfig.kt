package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.plugin.java.JavaPlugin

/**
 * Предоставляет типизированный доступ к настройкам модуля конфигурации.
 */
class SneakConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "sneak.yml") {

    @ConfigPath("activation.weapon.interact.enabled")
    var weaponInteractEnabled: Boolean = true

    @ConfigPath("activation.weapon.interact.right-click-air")
    var weaponRightClickAir: Boolean = true

    @ConfigPath("activation.weapon.interact.right-click-block")
    var weaponRightClickBlock: Boolean = true

    @ConfigPath("activation.weapon.interact.left-click-air")
    var weaponLeftClickAir: Boolean = false

    @ConfigPath("activation.weapon.interact.left-click-block")
    var weaponLeftClickBlock: Boolean = false

    @ConfigPath("activation.weapon.interact.taps")
    var weaponInteractTaps: Int = 1

    @ConfigPath("activation.weapon.interact.window-ms")
    var weaponInteractWindowMs: Int = 300

    @ConfigPath("activation.weapon.sneak.enabled")
    var weaponSneakEnabled: Boolean = true

    @ConfigPath("activation.weapon.sneak.taps")
    var weaponTaps: Int = 2

    @ConfigPath("activation.weapon.sneak.window-ms")
    var weaponWindowMs: Int = 500

    @ConfigPath("activation.bow.shift-shot.enabled")
    var bowShiftShotEnabled: Boolean = true

    @ConfigPath("activation.energy-block.sneak.enabled")
    var energyBlockSneakEnabled: Boolean = true

    @ConfigPath("activation.energy-block.sneak.taps")
    var energyBlockTaps: Int = 2

    @ConfigPath("activation.energy-block.sneak.window-ms")
    var energyBlockWindowMs: Int = 500

    @ConfigPath("activation.armor.sneak.enabled")
    var armorSneakEnabled: Boolean = true

    @ConfigPath("activation.armor.sneak.taps")
    var armorDashTaps: Int = 3

    @ConfigPath("activation.armor.sneak.window-ms")
    var armorDashWindowMs: Int = 600

    @ConfigPath("activation.resource.interact.enabled")
    var resourceInteractEnabled: Boolean = true

    @ConfigPath("activation.resource.interact.right-click-air")
    var resourceRightClickAir: Boolean = true

    @ConfigPath("activation.resource.interact.right-click-block")
    var resourceRightClickBlock: Boolean = false

    @ConfigPath("activation.resource.interact.taps")
    var resourceInteractTaps: Int = 1

    @ConfigPath("activation.resource.interact.window-ms")
    var resourceInteractWindowMs: Int = 300

    @ConfigPath("activation.resource.sneak.enabled")
    var resourceSneakEnabled: Boolean = false

    @ConfigPath("activation.resource.sneak.taps")
    var resourceTaps: Int = 2

    @ConfigPath("activation.resource.sneak.window-ms")
    var resourceWindowMs: Int = 500

    @ConfigPath("activation.crossbow.charge-lockout")
    var crossbowChargeLockout: Int = 2
}
