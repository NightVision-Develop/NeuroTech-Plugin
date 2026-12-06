package com.nexwave.neuro.energy.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.energy.EnergyBlockHandler
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.manager.ShockManager
import org.bukkit.Color
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

class FrostEnergyBlock(id: String) : EnergyBlockHandler(id) {

    override val auraColor: Color = Color.AQUA

    override fun onDoubleShift(player: Player) {
        val range = getInt("shift-range", 20)
        val target = getTargetPlayer(player, range)

        if (target == null) {
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.frost.shift_no_target"))
            return
        }

        if (!CooldownManager.checkAndSet(player, id, "shift-cooldown")) return

        val duration = getDouble("shift-duration", 7.0)
        ShockManager.freezePlayer(target, duration)
        target.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.frost.shift_target_frozen"))
        target.world.playSound(target.location, Sound.BLOCK_GLASS_BREAK, 1f, 0.5f)
        spawnParticleAt(
            target.location.clone().add(0.0, 1.0, 0.0),
            "shift-particle",
            "SNOW_SHOVEL",
            12,
            0.5,
            0.0
        )

        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.frost.shift_activated"))
        drawAura(player)
    }

    override fun onPassive(player: Player, event: Event) {
        if (event !is EntityDamageByEntityEvent || event.entity != player) return

        val radius = getDouble("passive-radius", 5.0)
        val targets = player.getNearbyEntities(radius, radius, radius)
            .filterIsInstance<Player>()
            .filter { it != player }

        if (targets.isEmpty()) return
        if (!CooldownManager.checkAndSet(player, id, "passive-cooldown")) return

        val duration = getDouble("passive-duration", 3.0)
        val amplifier = getInt("passive-slow-amplifier", 0)
        val durationTicks = (duration * 20).toInt()

        for (target in targets) {
            target.addPotionEffect(PotionEffect(PotionEffectType.SLOW, durationTicks, amplifier), true)
            spawnParticleAt(
                target.location.clone().add(0.0, 1.0, 0.0),
                "passive-particle",
                "SNOW_SHOVEL",
                8,
                0.4,
                0.0
            )
        }

        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.frost.passive_activated"))
        player.playSound(player.location, Sound.BLOCK_GLASS_BREAK, 1f, 1f)
    }
    
    private fun getTargetPlayer(player: Player, range: Int): Player? {
        val rayTrace = player.world.rayTraceEntities(player.eyeLocation, player.eyeLocation.direction, range.toDouble()) { it is Player && it != player }
        return rayTrace?.hitEntity as? Player
    }
}
