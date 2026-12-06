package com.nexwave.neuro.pvp.handlers

import com.nexwave.neuro.pvp.api.PvpItemContext
import com.nexwave.neuro.pvp.api.PvpItemHandler
import com.nexwave.neuro.pvp.api.PvpItemType
import com.nexwave.neuro.pvp.service.PvpItemsService
import org.bukkit.event.player.PlayerItemConsumeEvent
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

/**
 * Обрабатывает профильный сценарий, связанный с модулем PvP-предметов.
 */
class AppleDefHandler : PvpItemHandler {

    override val type = PvpItemType.APPLE_DEF

    /**
     * Обрабатывает употребление предмета и применяет его эффекты.
     */
    override fun onConsume(ctx: PvpItemContext, event: PlayerItemConsumeEvent) {
        val player = ctx.player
        val resistanceSeconds = PvpItemsService.getInt(type, "resistance-seconds", 15)
        val invisSeconds = PvpItemsService.getInt(type, "invis-seconds", 60)
        val absorptionSeconds = PvpItemsService.getInt(type, "absorption-seconds", 120)

        player.addPotionEffect(PotionEffect(PotionEffectType.DAMAGE_RESISTANCE, resistanceSeconds * 20, 2), true) 
        player.addPotionEffect(PotionEffect(PotionEffectType.INVISIBILITY, invisSeconds * 20, 0), true)
        player.addPotionEffect(PotionEffect(PotionEffectType.ABSORPTION, absorptionSeconds * 20, 4), true)        
    }
}
