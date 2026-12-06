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
class CalibrationPotionHandler : PotionHandler {
    override val type = NeuroPotionType.CALIBRATION

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    override fun onSplashHit(ctx: PotionContext, affected: Collection<LivingEntity>, location: Location) {
        val delaySeconds = PotionsService.getDouble(type, "delay-seconds", 60.0)
        val baseDurationSeconds = PotionsService.getDouble(type, "duration-seconds", 60.0)
        val delayTicks = (delaySeconds * 20).toLong()

        for (entity in affected) {
            val player = entity as? Player ?: continue
            val durationSeconds = baseDurationSeconds * ctx.durationMultiplierFor(player)
            if (durationSeconds <= 0.0) continue
            ctx.plugin.server.scheduler.runTaskLater(ctx.plugin, Runnable {
                if (player.isOnline) {
                    PotionStateManager.applyCalibration(player, durationSeconds)
                }
            }, delayTicks)
        }
    }
}
