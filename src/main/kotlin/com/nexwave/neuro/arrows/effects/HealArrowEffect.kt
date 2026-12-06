package com.nexwave.neuro.arrows.effects

import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowEffect
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.manager.ShockManager
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

/**
 * Содержит логику, связанную с модулем стрел.
 */
class HealArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.HEAL

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    override fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {
        val healAmplifier = ArrowsService.getInt(type, "heal.amplifier", 2)
        val regenerationSeconds = ArrowsService.getInt(type, "regeneration.seconds", 4)
        val regenerationAmplifier = ArrowsService.getInt(type, "regeneration.amplifier", 1)
        val weaknessSeconds = ArrowsService.getInt(type, "weakness.seconds", 6)
        val weaknessAmplifier = ArrowsService.getInt(type, "weakness.amplifier", 9)
        val blindnessSeconds = ArrowsService.getInt(type, "blindness.seconds", 6)
        val blindnessAmplifier = ArrowsService.getInt(type, "blindness.amplifier", 0)

        target.addPotionEffect(PotionEffect(PotionEffectType.HEAL, 1, healAmplifier))
        target.addPotionEffect(PotionEffect(PotionEffectType.REGENERATION, regenerationSeconds * 20, regenerationAmplifier))
        target.addPotionEffect(PotionEffect(PotionEffectType.WEAKNESS, weaknessSeconds * 20, weaknessAmplifier))
        target.addPotionEffect(PotionEffect(PotionEffectType.BLINDNESS, blindnessSeconds * 20, blindnessAmplifier))

        if (target is Player) {
            val stunSeconds = ArrowsService.getDouble(type, "stun.seconds", 6.0)
            val stunBlockDamage = ArrowsService.getBoolean(type, "stun.block-damage", true)
            ShockManager.freezePlayer(target, stunSeconds, stunBlockDamage)
        }
    }
}
