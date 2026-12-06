package com.nexwave.neuro.arrows.api

import org.bukkit.entity.Arrow
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin

/**
 * Содержит контекст применения эффекта стрелы.
 */
data class ArrowContext (
    val shooter: Player,
    val arrow: Arrow,
    val plugin: JavaPlugin
)