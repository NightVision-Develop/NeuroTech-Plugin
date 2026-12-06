package com.nexwave.neuro.potions.effects

import com.nexwave.neuro.potions.api.NeuroPotionType
import com.nexwave.neuro.potions.api.PotionContext
import com.nexwave.neuro.potions.api.PotionHandler
import com.nexwave.neuro.potions.service.PotionsService
import org.bukkit.Location
import org.bukkit.entity.LivingEntity

/**
 * Обрабатывает профильный сценарий, связанный с модулем зелий.
 */
class NeoFlashPotionHandler : PotionHandler {
    override val type = NeuroPotionType.NEO_FLASH

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    override fun onSplashHit(ctx: PotionContext, affected: Collection<LivingEntity>, location: Location) {
        for (entity in affected) {
            PotionsService.applyEffects(type, entity, ctx.durationMultiplierFor(entity))
        }
    }
}
