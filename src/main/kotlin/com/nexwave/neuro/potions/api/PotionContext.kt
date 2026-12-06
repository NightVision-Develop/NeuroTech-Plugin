package com.nexwave.neuro.potions.api

import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin
import java.util.UUID

/**
 * Содержит контекст использования нейро-зелья.
 */
data class PotionContext(
    val player: Player,
    val plugin: JavaPlugin,
    val durationMultiplier: Double = 1.0,
    val splashDurationMultipliers: Map<UUID, Double> = emptyMap()
) {

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun durationMultiplierFor(entity: LivingEntity): Double =
        splashDurationMultipliers[entity.uniqueId] ?: durationMultiplier
}
