package com.nexwave.neuro.pvp.api

import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin

/**
 * Содержит контекст использования PvP-предмета.
 */
data class PvpItemContext(
    val player: Player,
    val plugin: JavaPlugin
)
