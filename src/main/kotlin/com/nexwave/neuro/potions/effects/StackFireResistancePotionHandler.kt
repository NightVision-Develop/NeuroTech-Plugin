package com.nexwave.neuro.potions.effects

import com.nexwave.neuro.potions.api.NeuroPotionType
import com.nexwave.neuro.potions.api.PotionContext
import com.nexwave.neuro.potions.api.PotionHandler
import com.nexwave.neuro.potions.service.PotionsService

/**
 * Обрабатывает профильный сценарий, связанный с модулем зелий.
 */
class StackFireResistancePotionHandler : PotionHandler {
    override val type = NeuroPotionType.STACK_FIRE_RESISTANCE

    /**
     * Обрабатывает употребление предмета и применяет его эффекты.
     */
    override fun onConsume(ctx: PotionContext) {
        PotionsService.applyEffects(type, ctx.player, ctx.durationMultiplier)
    }
}
