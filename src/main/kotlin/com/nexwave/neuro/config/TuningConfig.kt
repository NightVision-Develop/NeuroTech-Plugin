package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.plugin.java.JavaPlugin

/**
 * Предоставляет типизированный доступ к настройкам модуля конфигурации.
 */
class TuningConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "tuning.yml") {

    @ConfigPath("runtime.armor-task-period-ticks")
    var armorTaskPeriodTicks: Int = 20

    @ConfigPath("runtime.weapon-task-period-ticks")
    var weaponTaskPeriodTicks: Int = 5

    @ConfigPath("runtime.hud-task-period-ticks")
    var hudTaskPeriodTicks: Int = 10

    @ConfigPath("hud.time-decimals")
    var hudTimeDecimals: Int = 1

    @ConfigPath("hud.separator")
    var hudSeparator: String = "<dark_gray>|"

    @ConfigPath("hud.armor.enabled")
    var armorHudEnabled: Boolean = true

    @ConfigPath("hud.armor.itemsadder-id")
    var armorHudItemsAdderId: String = "nightvision:neirovisors"

    @ConfigPath("hud.armor.segments")
    var armorHudSegments: Int = 10

    @ConfigPath("bulldozer.toggle-enabled")
    var bulldozerToggleEnabled: Boolean = true

    @ConfigPath("bulldozer.default-enabled")
    var bulldozerDefaultEnabled: Boolean = true

    @ConfigPath("bulldozer.actionbar-duration-ms")
    var bulldozerActionbarDurationMs: Int = 1500

    @ConfigPath("armor.virtual-durability-default")
    var virtualDurabilityDefault: Int = 1000

    @ConfigPath("inventory.helmet-slots")
    var helmetSlots: List<Int> = listOf(5, 39)

    @ConfigPath("special.datacube.recall-sound")
    var datacubeRecallSound: String = "BLOCK_BEACON_ACTIVATE"

    @ConfigPath("special.datacube.recall-sound-volume")
    var datacubeRecallSoundVolume: Double = 1.0

    @ConfigPath("special.datacube.recall-sound-pitch")
    var datacubeRecallSoundPitch: Double = 2.0

    @ConfigPath("special.datacube.teleport-sound")
    var datacubeTeleportSound: String = "ENTITY_ENDERMAN_TELEPORT"

    @ConfigPath("special.datacube.teleport-sound-volume")
    var datacubeTeleportSoundVolume: Double = 1.0

    @ConfigPath("special.datacube.teleport-sound-pitch")
    var datacubeTeleportSoundPitch: Double = 1.0

    @ConfigPath("special.datacube.recall-color")
    var datacubeRecallColor: String = "0,85,255"

    @ConfigPath("special.datacube.recall-head-offset-y")
    var datacubeRecallHeadOffsetY: Double = 2.2

    @ConfigPath("weapon.resonator.vanilla-reach")
    var resonatorVanillaReach: Double = 3.5

    @ConfigPath("weapon.resonator.max-look-angle")
    var resonatorMaxLookAngle: Double = 45.0

    @ConfigPath("weapon.resonator.attack-speed-bonus")
    var resonatorAttackSpeedBonus: Double = -0.6
}
