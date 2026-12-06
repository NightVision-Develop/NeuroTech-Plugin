package com.nexwave.neuro.arrows.effects

import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowEffect
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.manager.ShockManager
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.potion.PotionEffectType

/**
 * Содержит логику, связанную с модулем стрел.
 */
class ClearArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.CLEAR

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    override fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {
        val raw = ArrowsService.getStringList(type, "remove-effects", emptyList())
        val effects = if (raw.isEmpty()) DEFAULT_NEGATIVE_EFFECTS else raw.mapNotNull(PotionEffectType::getByName)
        effects.forEach(target::removePotionEffect)

        if (target is Player && ArrowsService.getBoolean(type, "clear-shock-state", true)) {
            ShockManager.cleanup(target.uniqueId)
        }
    }

    companion object {
        private val DEFAULT_NEGATIVE_EFFECTS = setOf(
            PotionEffectType.BLINDNESS,
            PotionEffectType.CONFUSION,
            PotionEffectType.HARM,
            PotionEffectType.HUNGER,
            PotionEffectType.LEVITATION,
            PotionEffectType.POISON,
            PotionEffectType.SLOW,
            PotionEffectType.SLOW_DIGGING,
            PotionEffectType.UNLUCK,
            PotionEffectType.WEAKNESS,
            PotionEffectType.WITHER,
            PotionEffectType.BAD_OMEN
        )
    }
}
