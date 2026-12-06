package com.nexwave.neuro.arrows.effects

import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowEffect
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.arrows.service.ArrowChanceService
import com.nexwave.neuro.arrows.service.ArrowsService
import org.bukkit.Location
import org.bukkit.entity.LivingEntity
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

/**
 * Содержит логику, связанную с модулем стрел.
 */
class DischargeArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.DISCHARGE

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    override fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {
        val chance = ArrowsService.getInt(type, "on-hit.chance-percent", 50)
        if (!ArrowChanceService.roll(chance)) return

        if (ArrowsService.getBoolean(type, "on-hit.lightning", true)) {
            target.world.strikeLightning(target.location)
        }
        val slowSeconds = ArrowsService.getInt(type, "on-hit.slow-seconds", 2)
        val slowAmplifier = ArrowsService.getInt(type, "on-hit.slow-amplifier", 3)
        target.addPotionEffect(PotionEffect(PotionEffectType.SLOW, slowSeconds * 20, slowAmplifier))
    }

    /**
     * Срабатывает после приземления снаряда и позволяет обработать точку падения.
     */
    override fun onLand(ctx: ArrowContext, location: Location) {
        val chance = ArrowsService.getInt(type, "on-land.chance-percent", 60)
        if (!ArrowChanceService.roll(chance)) return

        val world = location.world ?: return
        if (ArrowsService.getBoolean(type, "on-land.lightning", true)) {
            world.strikeLightning(location)
        }

        val radius = ArrowsService.getDouble(type, "on-land.radius", 4.0)
        val slowSeconds = ArrowsService.getInt(type, "on-land.slow-seconds", 5)
        val slowAmplifier = ArrowsService.getInt(type, "on-land.slow-amplifier", 0)
        world.getNearbyEntities(location, radius, radius, radius)
            .asSequence()
            .filterIsInstance<LivingEntity>()
            .forEach { entity ->
                entity.addPotionEffect(PotionEffect(PotionEffectType.SLOW, slowSeconds * 20, slowAmplifier))
            }
    }
}
