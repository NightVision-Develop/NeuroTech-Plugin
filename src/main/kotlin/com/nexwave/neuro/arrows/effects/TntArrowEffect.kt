package com.nexwave.neuro.arrows.effects

import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowEffect
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.arrows.service.ArrowChanceService
import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.enchantments.RegionProtectionService
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.scheduler.BukkitRunnable
import kotlin.math.max

/**
 * Содержит логику, связанную с модулем стрел.
 */
class TntArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.TNT

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    override fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {
        if (target !is Player) return
        val chance = ArrowsService.getInt(type, "on-hit-player.chance-percent", 15)
        startCountdown(ctx, target.location.clone(), explode = ArrowChanceService.roll(chance))
    }

    /**
     * Срабатывает после приземления снаряда и позволяет обработать точку падения.
     */
    override fun onLand(ctx: ArrowContext, location: Location) {
        val chance = ArrowsService.getInt(type, "on-land.chance-percent", 100)
        startCountdown(ctx, location.clone(), explode = ArrowChanceService.roll(chance))
    }

    /**
     * Инкапсулирует отдельный шаг применения эффекта или обработчика.
     */
    private fun startCountdown(ctx: ArrowContext, location: Location, explode: Boolean) {
        val yOffset = ArrowsService.getDouble(type, "visual.y-offset", 0.15)
        val origin = location.add(0.0, yOffset, 0.0)
        val tickInterval = ArrowsService.getInt(type, "delay.tick-interval-ticks", 5).coerceAtLeast(1).toLong()
        val delaySeconds = ArrowsService.getDouble(type, "delay.seconds", 3.0)
        val totalSteps = ((delaySeconds * 20.0) / tickInterval.toDouble()).toInt().coerceAtLeast(1)
        val smokeCount = ArrowsService.getInt(type, "visual.smoke-count", 16)
        val smokeOffsetX = ArrowsService.getDouble(type, "visual.smoke-offset-x", 0.45)
        val smokeOffsetY = ArrowsService.getDouble(type, "visual.smoke-offset-y", 0.25)
        val smokeOffsetZ = ArrowsService.getDouble(type, "visual.smoke-offset-z", 0.45)
        val smokeExtra = ArrowsService.getDouble(type, "visual.smoke-extra", 0.01)
        val startPitch = ArrowsService.getDouble(type, "sound.start-pitch", 0.6).toFloat()
        val endPitch = ArrowsService.getDouble(type, "sound.end-pitch", 1.8).toFloat()
        val volume = ArrowsService.getDouble(type, "sound.volume", 1.0).toFloat()

        object : BukkitRunnable() {
            private var step = 0

            /**
             * Инкапсулирует отдельный шаг применения эффекта или обработчика.
             */
            override fun run() {
                val world = origin.world ?: run {
                    cancel()
                    return
                }

                world.spawnParticle(Particle.SMOKE_LARGE, origin, smokeCount, smokeOffsetX, smokeOffsetY, smokeOffsetZ, smokeExtra)
                val pitch = (startPitch + (step.toFloat() / totalSteps.toFloat()) * (endPitch - startPitch))
                    .coerceIn(0f, 2f)
                world.playSound(origin, Sound.ENTITY_CREEPER_PRIMED, volume, pitch)

                step++
                if (step < totalSteps) return

                if (explode && !RegionProtectionService.isExplosionBlocked(origin)) {
                    val power = ArrowsService.getDouble(type, "explosion.power", 4.0).toFloat()
                    val setFire = ArrowsService.getBoolean(type, "explosion.set-fire", false)
                    val breakBlocks = ArrowsService.getBoolean(type, "explosion.break-blocks", false)
                    world.createExplosion(origin.x, origin.y, origin.z, power, setFire, breakBlocks)
                    if (ArrowsService.getBoolean(type, "explosion.force-entity-damage", true)) {
                        applyExplosionDamage(ctx, origin, power.toDouble())
                    }
                }
                cancel()
            }
        }.runTaskTimer(ctx.plugin, 0L, tickInterval)
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyExplosionDamage(ctx: ArrowContext, origin: Location, power: Double) {
        val world = origin.world ?: return
        val radius = ArrowsService.getDouble(type, "explosion.damage-radius", max(2.0, power * 2.0))
        val maxDamage = ArrowsService.getDouble(type, "explosion.damage-max", power * 6.0).coerceAtLeast(0.0)
        val minDamage = ArrowsService.getDouble(type, "explosion.damage-min", 1.0).coerceAtLeast(0.0)
        val affectShooter = ArrowsService.getBoolean(type, "explosion.damage-shooter", true)

        if (radius <= 0.0 || maxDamage <= 0.0) return

        world.getNearbyEntities(origin, radius, radius, radius)
            .asSequence()
            .filterIsInstance<LivingEntity>()
            .forEach { target ->
                if (!affectShooter && target.uniqueId == ctx.shooter.uniqueId) return@forEach
                if (RegionProtectionService.isExplosionBlocked(target.location)) return@forEach

                val distance = target.location.distance(origin)
                if (distance > radius) return@forEach

                val distanceFactor = (1.0 - (distance / radius)).coerceIn(0.0, 1.0)
                val damage = (minDamage + (maxDamage - minDamage) * distanceFactor).coerceAtLeast(0.0)
                if (damage > 0.0) {
                    target.damage(damage)
                }
            }
    }
}
