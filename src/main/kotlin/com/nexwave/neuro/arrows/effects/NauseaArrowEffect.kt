package com.nexwave.neuro.arrows.effects

import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowEffect
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.arrows.service.ArrowsService
import org.bukkit.entity.LivingEntity
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

/**
 * Содержит логику, связанную с модулем стрел.
 */
class NauseaArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.NAUSEA

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    override fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {
        val hungerSeconds = ArrowsService.getInt(type, "hunger.seconds", 10)
        val hungerAmplifier = ArrowsService.getInt(type, "hunger.amplifier", 9)
        val poisonSeconds = ArrowsService.getInt(type, "poison.seconds", 10)
        val poisonAmplifier = ArrowsService.getInt(type, "poison.amplifier", 0)
        val nauseaSeconds = ArrowsService.getInt(type, "nausea.seconds", 10)
        val nauseaAmplifier = ArrowsService.getInt(type, "nausea.amplifier", 0)

        target.addPotionEffect(PotionEffect(PotionEffectType.HUNGER, hungerSeconds * 20, hungerAmplifier))
        target.addPotionEffect(PotionEffect(PotionEffectType.POISON, poisonSeconds * 20, poisonAmplifier))
        target.addPotionEffect(PotionEffect(PotionEffectType.CONFUSION, nauseaSeconds * 20, nauseaAmplifier))
    }
}
