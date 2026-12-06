package com.nexwave.neuro.arrows.effects

import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowEffect
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.arrows.service.BossGuardService
import org.bukkit.Location
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player

/**
 * Содержит логику, связанную с модулем стрел.
 */
class TeleportArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.TELEPORT

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    override fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {
        if (ArrowsService.getBoolean(type, "block-on-boss", true) && BossGuardService.isBoss(target)) return

        if (!ArrowsService.getBoolean(type, "swap-on-hit-player", true)) return
        val targetPlayer = target as? Player ?: return
        val shooterLocation = ctx.shooter.location.clone()
        val targetLocation = targetPlayer.location.clone()

        ctx.shooter.teleport(targetLocation)
        targetPlayer.teleport(shooterLocation)
    }

    /**
     * Срабатывает после приземления снаряда и позволяет обработать точку падения.
     */
    override fun onLand(ctx: ArrowContext, location: Location) {
        val yOffset = ArrowsService.getDouble(type, "land-y-offset", 0.25)
        val destination = findSafeLocation(location.clone().add(0.0, yOffset, 0.0))
        ctx.shooter.teleport(destination)
    }

    /**
     * Ищет подходящий объект по доступному контексту.
     */
    private fun findSafeLocation(location: Location): Location {
        if (!ArrowsService.getBoolean(type, "safe-teleport", true)) return location
        location.world ?: return location
        val destination = location.clone()
        var attempts = 0

        while (attempts < 3 && destination.block.type.isSolid) {
            destination.add(0.0, 1.0, 0.0)
            attempts++
        }
        return destination
    }
}
