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
class ProtocolArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.PROTOCOL

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    override fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {
        val fatigueSeconds = ArrowsService.getInt(type, "mining-fatigue.seconds", 10)
        val fatigueAmplifier = ArrowsService.getInt(type, "mining-fatigue.amplifier", 4)
        val witherSeconds = ArrowsService.getInt(type, "wither.seconds", 7)
        val witherAmplifier = ArrowsService.getInt(type, "wither.amplifier", 1)
        val slowSeconds = ArrowsService.getInt(type, "slow.seconds", 10)
        val slowAmplifier = ArrowsService.getInt(type, "slow.amplifier", 9)
        val blindnessSeconds = ArrowsService.getInt(type, "blindness.seconds", 10)
        val blindnessAmplifier = ArrowsService.getInt(type, "blindness.amplifier", 0)

        target.addPotionEffect(PotionEffect(PotionEffectType.SLOW_DIGGING, fatigueSeconds * 20, fatigueAmplifier))
        target.addPotionEffect(PotionEffect(PotionEffectType.WITHER, witherSeconds * 20, witherAmplifier))
        target.addPotionEffect(PotionEffect(PotionEffectType.SLOW, slowSeconds * 20, slowAmplifier))
        target.addPotionEffect(PotionEffect(PotionEffectType.BLINDNESS, blindnessSeconds * 20, blindnessAmplifier))
    }
}
