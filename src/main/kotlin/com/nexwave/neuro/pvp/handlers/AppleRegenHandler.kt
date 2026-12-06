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
class AppleRegenHandler : PvpItemHandler {

    override val type = PvpItemType.APPLE_REGEN

    /**
     * Обрабатывает употребление предмета и применяет его эффекты.
     */
    override fun onConsume(ctx: PvpItemContext, event: PlayerItemConsumeEvent) {
        val player = ctx.player
        val regenSeconds = PvpItemsService.getInt(type, "regen-seconds", 15)
        val invisSeconds = PvpItemsService.getInt(type, "invis-seconds", 60)

        player.addPotionEffect(PotionEffect(PotionEffectType.REGENERATION, regenSeconds * 20, 2), true) 
        player.addPotionEffect(PotionEffect(PotionEffectType.INVISIBILITY, invisSeconds * 20, 0), true)
        player.addPotionEffect(PotionEffect(PotionEffectType.HEAL, 1, 0), true)                          
    }
}
