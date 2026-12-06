package com.nexwave.neuro.energy.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.energy.EnergyBlockHandler
import com.nexwave.neuro.manager.CooldownManager
import org.bukkit.Color
import org.bukkit.Sound
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityDamageByEntityEvent

class SoulEnergyBlock(id: String) : EnergyBlockHandler(id) {

    override val auraColor: Color = Color.PURPLE

    override fun onDoubleShift(player: Player) {
        val radius = getDouble("steal-radius", 10.0)
        val targets = player.getNearbyEntities(radius, radius, radius)
            .filterIsInstance<Player>()
            .filter { it != player }

        if (targets.isEmpty()) {
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.soul.shift_no_targets"))
            return
        }

        if (!CooldownManager.checkAndSet(player, id, "shift-cooldown")) return

        var stolenTotal = 0.0
        val stealPercent = getDouble("steal-percent", 0.10)
        
        for (victim in targets) {
            val maxHp = victim.getAttribute(Attribute.GENERIC_MAX_HEALTH)?.value ?: 20.0
            val stealAmount = maxHp * stealPercent
            
            val actualSteal = stealAmount.coerceAtMost(victim.health)
            victim.health = (victim.health - actualSteal).coerceAtLeast(0.0)
            stolenTotal += actualSteal
            
            drawLine(victim.location.add(0.0, 1.0, 0.0), player.location.add(0.0, 1.0, 0.0))
        }
        
        val newHealth = (player.health + stolenTotal).coerceAtMost(player.getAttribute(Attribute.GENERIC_MAX_HEALTH)!!.value)
        player.health = newHealth
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.soul.shift_activated", mapOf("amount" to String.format("%.1f", stolenTotal))))
        player.playSound(player.location, Sound.ENTITY_WITCH_DRINK, 1f, 0.5f)
        drawAura(player)
        spawnParticleAt(
            player.location.clone().add(0.0, 1.0, 0.0),
            "shift-particle",
            "SOUL_FIRE_FLAME",
            6,
            0.4,
            0.0
        )
    }

    override fun onPassive(player: Player, event: Event) {
        if (event is EntityDamageByEntityEvent && event.damager == player) {
            val target = event.entity as? Player ?: return
            
            val threshold = getDouble("passive-health-threshold", 6.0)
            if (player.health <= threshold) {
                if (CooldownManager.checkAndSet(player, id, "passive-cooldown")) {
                    val stealAmount = getDouble("passive-steal-amount", 4.0)
                    val actualSteal = stealAmount.coerceAtMost(target.health)
                    target.health = (target.health - actualSteal).coerceAtLeast(0.0)
                    val newHealth = (player.health + actualSteal).coerceAtMost(player.getAttribute(Attribute.GENERIC_MAX_HEALTH)!!.value)
                    player.health = newHealth
                    
                    player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.soul.passive_activated"))
                    player.playSound(player.location, Sound.ENTITY_PHANTOM_BITE, 1f, 1f)
                    spawnParticleAt(
                        target.location.clone().add(0.0, 1.0, 0.0),
                        "passive-particle",
                        "SOUL",
                        6,
                        0.3,
                        0.0
                    )
                }
            }
        }
    }
    
    private fun drawLine(start: org.bukkit.Location, end: org.bukkit.Location) {
        val distance = start.distance(end)
        val step = getDouble("drain-line-step", 0.5)
        val vector = end.toVector().subtract(start.toVector()).normalize().multiply(step)
        val current = start.clone()
        
        var covered = 0.0
        while (covered < distance) {
            spawnParticleAt(
                current,
                "drain-line-particle",
                "SOUL",
                1,
                0.0,
                0.0
            )
            current.add(vector)
            covered += step
        }
    }
}
