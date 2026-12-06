package com.nexwave.neuro.energy.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.energy.EnergyBlockHandler
import com.nexwave.neuro.manager.CooldownManager
import org.bukkit.Color
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.util.UUID

/**
 * Содержит логику, связанную с модулем энергетических блоков.
 */
class RetributionEnergyBlock(id: String) : EnergyBlockHandler(id) {

    override val auraColor: Color = Color.RED

    private val activeShiftWindowUntil = mutableMapOf<UUID, Long>()

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onDoubleShift(player: Player) {
        if (CooldownManager.checkAndSet(player, id, "shift-cooldown")) {
            val buffDuration = getInt("shift-buff-duration", 15)
            activeShiftWindowUntil[player.uniqueId] = System.currentTimeMillis() + (buffDuration * 1000L)

            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.retribution.shift_activated"))
            drawAura(player)
            player.playSound(player.location, Sound.ITEM_SHIELD_BLOCK, 1f, 0.5f)
            spawnParticleAt(
                player.location.clone().add(0.0, 1.0, 0.0),
                "shift-particle",
                "REDSTONE",
                10,
                0.5,
                0.0,
                auraColor,
                1.2f
            )
        }
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onPassive(player: Player, event: Event) {
        if (event is EntityDamageByEntityEvent && event.entity == player) {
            val uuid = player.uniqueId
            val currentTime = System.currentTimeMillis()

            if (activeShiftWindowUntil.getOrDefault(uuid, 0L) > currentTime) {
                applyShiftBuff(player)
                player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.retribution.passive_triggered"))
                player.playSound(player.location, Sound.ENTITY_IRON_GOLEM_ATTACK, 1f, 0.5f)
                spawnParticleAt(
                    player.location.clone().add(0.0, 1.0, 0.0),
                    "passive-particle",
                    "CRIT",
                    10,
                    0.5,
                    0.1
                )
                activeShiftWindowUntil.remove(uuid)
                return
            }

            if (!CooldownManager.checkAndSet(player, id, "passive-cooldown")) return
            applyPassiveBuff(player)
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.retribution.passive_rage"))
            spawnParticleAt(
                player.location.clone().add(0.0, 1.0, 0.0),
                "passive-particle",
                "CRIT",
                10,
                0.5,
                0.1
            )
        }
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyShiftBuff(player: Player) {
        val resDur = getInt("shift-resistance-duration", 3) * 20
        val resAmp = getInt("shift-resistance-amplifier", 4)
        val strDur = getInt("shift-strength-duration", 4) * 20
        val strAmp = getInt("shift-strength-amplifier", 2)
        player.addPotionEffect(PotionEffect(PotionEffectType.DAMAGE_RESISTANCE, resDur, resAmp), true)
        player.addPotionEffect(PotionEffect(PotionEffectType.INCREASE_DAMAGE, strDur, strAmp), true)
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyPassiveBuff(player: Player) {
        val resDur = getInt("passive-resistance-duration", 3) * 20
        val resAmp = getInt("passive-resistance-amplifier", 2)
        val strDur = getInt("passive-strength-duration", 3) * 20
        val strAmp = getInt("passive-strength-amplifier", 4)
        player.addPotionEffect(PotionEffect(PotionEffectType.DAMAGE_RESISTANCE, resDur, resAmp), true)
        player.addPotionEffect(PotionEffect(PotionEffectType.INCREASE_DAMAGE, strDur, strAmp), true)
    }
}
