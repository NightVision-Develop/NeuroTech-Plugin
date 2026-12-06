package com.nexwave.neuro.arrows.effects

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowEffect
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.arrows.service.ArrowsService
import com.nexwave.neuro.manager.ShockManager
import org.bukkit.Sound
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player

/**
 * Содержит логику, связанную с модулем стрел.
 */
class FreezeArrowEffect : ArrowEffect {
    override val type: ArrowType = ArrowType.FREEZE

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    override fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {
        val player = target as? Player ?: return
        val seconds = ArrowsService.getDouble(type, "freeze-seconds", 5.0)
        val blockDamage = ArrowsService.getBoolean(type, "freeze-block-damage", true)
        ShockManager.freezePlayer(player, seconds, blockDamage)

        player.playSound(player.location, Sound.BLOCK_GLASS_BREAK, 1.0f, 1.0f)
        val targetMsg = NeuroTech.instance.messagesConfig.getMessage("arrows.freeze.hit_target")
        if (targetMsg.isNotBlank()) player.sendMessage(targetMsg)

        val shooter = ctx.shooter as? Player
        if (shooter != null) {
            shooter.playSound(shooter.location, Sound.ENTITY_ARROW_HIT_PLAYER, 1.0f, 1.0f)
            val shooterMsg = NeuroTech.instance.messagesConfig.getMessage(
                "arrows.freeze.hit_shooter",
                mapOf("target" to player.name)
            )
            if (shooterMsg.isNotBlank()) shooter.sendMessage(shooterMsg)
        }
    }
}
