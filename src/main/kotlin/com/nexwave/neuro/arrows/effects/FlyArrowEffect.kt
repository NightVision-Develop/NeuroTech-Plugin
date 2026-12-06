package com.nexwave.neuro.arrows.effects

import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowEffect
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.arrows.service.BossGuardService
import org.bukkit.entity.LivingEntity
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

/**
 * Содержит логику, связанную с модулем стрел.
 */
class FlyArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.FLY

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    override fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {
        applyFlyEffects(target)
    }

    /**
     * Позволяет изменить или дополнить обработку урона в момент его нанесения.
     */
    override fun onDamage(ctx: ArrowContext, target: LivingEntity, event: EntityDamageByEntityEvent) {
        applyFlyEffects(target)
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyFlyEffects(target: LivingEntity) {
        if (ArrowsService.getBoolean(type, "block-on-boss", true) && BossGuardService.isBoss(target)) return
        val levitationSeconds = ArrowsService.getInt(type, "levitation.seconds", 7)
        val levitationAmplifier = ArrowsService.getInt(type, "levitation.amplifier", 4)
        val slowFallingSeconds = ArrowsService.getInt(type, "slow-falling.seconds", 15)
        val slowFallingAmplifier = ArrowsService.getInt(type, "slow-falling.amplifier", 0)
        val blindnessSeconds = ArrowsService.getInt(type, "blindness.seconds", 7)
        val blindnessAmplifier = ArrowsService.getInt(type, "blindness.amplifier", 0)
        val forceApply = ArrowsService.getBoolean(type, "force-apply-effects", true)

        target.addPotionEffect(PotionEffect(PotionEffectType.LEVITATION, levitationSeconds * 20, levitationAmplifier), forceApply)
        target.addPotionEffect(PotionEffect(PotionEffectType.SLOW_FALLING, slowFallingSeconds * 20, slowFallingAmplifier), forceApply)
        target.addPotionEffect(PotionEffect(PotionEffectType.BLINDNESS, blindnessSeconds * 20, blindnessAmplifier), forceApply)
    }
}
