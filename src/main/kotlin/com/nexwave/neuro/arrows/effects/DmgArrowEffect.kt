package com.nexwave.neuro.arrows.effects

import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowEffect
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.arrows.service.ArrowChanceService
import com.nexwave.neuro.arrows.service.ArrowsService
import org.bukkit.Sound
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.entity.EntityDamageByEntityEvent

/**
 * Содержит логику, связанную с модулем стрел.
 */
class DmgArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.DMG

    /**
     * Позволяет изменить или дополнить обработку урона в момент его нанесения.
     */
    override fun onDamage(ctx: ArrowContext, target: LivingEntity, event: EntityDamageByEntityEvent) {
        if (target !is Player) return
        val chance = ArrowsService.getInt(type, "chance-percent", 50)
        if (!ArrowChanceService.roll(chance)) return

        val multiplier = ArrowsService.getDouble(type, "damage-multiplier", 2.0)
        event.damage *= multiplier

        if (ArrowsService.getBoolean(type, "sound.enabled", true)) {
            val soundName = ArrowsService.getString(type, "sound.name", "ENTITY_ARROW_HIT_PLAYER")
            val volume = ArrowsService.getDouble(type, "sound.volume", 1.0).toFloat()
            val pitch = ArrowsService.getDouble(type, "sound.pitch", 0.5).toFloat()
            runCatching {
                val sound = Sound.valueOf(soundName.uppercase())
                target.world.playSound(target.location, sound, volume, pitch)
            }
        }
    }
}
