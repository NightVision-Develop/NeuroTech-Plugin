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
import java.util.Random

class ChaosEnergyBlock(id: String) : EnergyBlockHandler(id) {

    override val auraColor: Color = Color.LIME
    private val random = Random()

    override fun onDoubleShift(player: Player) {
        if (!CooldownManager.checkAndSet(player, id, "shift-cooldown")) return
        val durationTicks = getInt("shift-duration", 6) * 20
        val effects = getStringList("shift-effects")
            .mapNotNull { parsePotionEffect(it, durationTicks) }
            .takeIf { it.isNotEmpty() }
            ?: listOf(
                PotionEffect(PotionEffectType.INCREASE_DAMAGE,   durationTicks, 3),
                PotionEffect(PotionEffectType.SPEED,             durationTicks, 2),
                PotionEffect(PotionEffectType.JUMP,              durationTicks, 4),
                PotionEffect(PotionEffectType.DAMAGE_RESISTANCE, durationTicks, 2)
            )
        player.addPotionEffect(effects[random.nextInt(effects.size)], true)
        drawAura(player)
        spawnParticleAt(player.location.clone().add(0.0, 1.0, 0.0), "shift-particle", "SPELL_WITCH", 10, 0.4, 0.0)
        player.playSound(player.location, Sound.BLOCK_BEACON_ACTIVATE, 1f, 2f)
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.chaos.shift_activated"))
    }

    override fun onPassive(player: Player, event: Event) {
        if (event !is EntityDamageByEntityEvent || event.damager != player) return
        val target = event.entity as? Player ?: return
        if (!CooldownManager.checkAndSet(player, id, "passive-cooldown")) return
        val chance = getDouble("passive-chance", 0.3)
        if (random.nextDouble() >= chance) return
        val durationTicks = getInt("passive-duration", 3) * 20
        val debuffs = getStringList("passive-debuffs")
            .mapNotNull { parsePotionEffect(it, durationTicks) }
            .takeIf { it.isNotEmpty() }
            ?: listOf(
                PotionEffect(PotionEffectType.LEVITATION, durationTicks, 1),
                PotionEffect(PotionEffectType.WEAKNESS,   durationTicks, 1),
                PotionEffect(PotionEffectType.BLINDNESS,  durationTicks, 1),
                PotionEffect(PotionEffectType.SLOW,       durationTicks, 1)
            )
        target.addPotionEffect(debuffs[random.nextInt(debuffs.size)], true)
        spawnParticleAt(target.location.clone().add(0.0, 1.0, 0.0), "passive-particle", "CRIT_MAGIC", 8, 0.3, 0.1)
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.chaos.passive_attacker"))
        target.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.chaos.passive_victim"))
    }
}
