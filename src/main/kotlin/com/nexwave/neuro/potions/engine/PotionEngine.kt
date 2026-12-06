package com.nexwave.neuro.potions.engine

import com.nexwave.neuro.potions.api.NeuroPotionType
import com.nexwave.neuro.potions.api.PotionContext
import com.nexwave.neuro.potions.api.PotionHandler
import org.bukkit.Location
import org.bukkit.entity.LivingEntity

/**
 * Координирует выполнение сценариев в модуле зелий.
 */
class PotionEngine(handlers: Collection<PotionHandler>) {
    private val byType = handlers.associateBy { it.type }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    fun handleConsume(type: NeuroPotionType, ctx: PotionContext) {
        byType[type]?.onConsume(ctx)
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    fun handleSplashHit(type: NeuroPotionType, ctx: PotionContext, affected: Collection<LivingEntity>, location: Location) {
        byType[type]?.onSplashHit(ctx, affected, location)
    }
}
