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
class MomentalkaArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.MOMENTALKA

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    override fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {
        val amplifier = ArrowsService.getInt(type, "harm.amplifier", 2)
        target.addPotionEffect(PotionEffect(PotionEffectType.HARM, 1, amplifier))
    }
}
