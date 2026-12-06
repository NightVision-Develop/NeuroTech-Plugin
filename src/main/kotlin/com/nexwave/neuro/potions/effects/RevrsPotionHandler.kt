package com.nexwave.neuro.potions.effects

import com.nexwave.neuro.potions.api.NeuroPotionType
import com.nexwave.neuro.potions.api.PotionContext
import com.nexwave.neuro.potions.api.PotionHandler
import com.nexwave.neuro.potions.service.PotionsService
import com.nexwave.neuro.potions.state.PotionStateManager
import org.bukkit.Location
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player

/**
 * Обрабатывает профильный сценарий, связанный с модулем зелий.
 */
class RevrsPotionHandler : PotionHandler {
    override val type = NeuroPotionType.REVRES

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    override fun onSplashHit(ctx: PotionContext, affected: Collection<LivingEntity>, location: Location) {
        val baseDuration = PotionsService.getDouble(type, "duration-seconds", 90.0)
        for (entity in affected) {
            val player = entity as? Player ?: continue
            val duration = baseDuration * ctx.durationMultiplierFor(player)
            if (duration <= 0.0) continue
            PotionStateManager.applyRevres(player, duration)
        }
    }
}
