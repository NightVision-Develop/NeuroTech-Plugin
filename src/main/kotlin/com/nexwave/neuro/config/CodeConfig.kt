package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.plugin.java.JavaPlugin

/**
 * Предоставляет типизированный доступ к настройкам модуля конфигурации.
 */
class CodeConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "code.yml") {

    @ConfigPath("enable-scripts")
    var enableScripts: Boolean = false

    @ConfigPath("denied-interact-materials")
    var deniedMaterials: List<String> = listOf(
        "ENDER_EYE",
        "ENDER_PEARL",
        "FIREWORK_ROCKET",
        "EGG",
        "SNOWBALL",
        "SPLASH_POTION",
        "LINGERING_POTION",
        "EXPERIENCE_BOTTLE",
        "PLAYER_HEAD",
        "CREEPER_HEAD",
        "DRAGON_HEAD",
        "ZOMBIE_HEAD",
        "SKELETON_SKULL",
        "WITHER_SKELETON_SKULL"
    )

    @ConfigPath("code_onInteract")
    var interactScript: String = """
        // Пример дополнительной логики:
        // if (item.getType().toString() == "DIAMOND") {
        //     event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        // }
    """.trimIndent()
}
