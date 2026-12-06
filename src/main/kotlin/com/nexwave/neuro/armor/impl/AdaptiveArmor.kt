package com.nexwave.neuro.armor.impl

import com.nexwave.neuro.armor.ArmorHandler
import com.nexwave.neuro.utils.ParticleUtils
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

class AdaptiveArmor(id: String) : ArmorHandler(id) {

    override fun onTick(player: Player, tick: Long) {
        val loc = player.location
        val interval = getInt("env-particle-interval", 20)
        val canSpawn = interval <= 1 || tick % interval == 0L

        if (loc.block.type == Material.WATER) {
            val duration = getInt("water-breathing-duration", 40)
            val amplifier = getInt("water-breathing-amplifier", 0)
            player.addPotionEffect(PotionEffect(PotionEffectType.WATER_BREATHING, duration, amplifier, false, false))
            if (canSpawn) {
                ParticleUtils.spawnFromSettings(
                    player.location.clone().add(0.0, 1.0, 0.0),
                    getSettings(),
                    "water-particle",
                    "WATER_SPLASH",
                    4,
                    0.3,
                    0.0,
                    null,
                    1f
                )
            }
        }

        if (loc.block.type == Material.LAVA) {
            val duration = getInt("fire-resistance-duration", 40)
            val amplifier = getInt("fire-resistance-amplifier", 0)
            player.addPotionEffect(PotionEffect(PotionEffectType.FIRE_RESISTANCE, duration, amplifier, false, false))
            if (canSpawn) {
                ParticleUtils.spawnFromSettings(
                    player.location.clone().add(0.0, 1.0, 0.0),
                    getSettings(),
                    "lava-particle",
                    "FLAME",
                    3,
                    0.2,
                    0.0,
                    null,
                    1f
                )
            }
        }

        val minY = getInt("night-vision-min-y", 40)
        if (loc.y < minY) {
            val duration = getInt("night-vision-duration", 240)
            val amplifier = getInt("night-vision-amplifier", 0)
            player.addPotionEffect(PotionEffect(PotionEffectType.NIGHT_VISION, duration, amplifier, false, false))
            if (canSpawn) {
                ParticleUtils.spawnFromSettings(
                    player.location.clone().add(0.0, 1.0, 0.0),
                    getSettings(),
                    "night-particle",
                    "END_ROD",
                    2,
                    0.2,
                    0.0,
                    null,
                    1f
                )
            }
        }
    }

    override fun onEvent(event: Event) {
        if (event is EntityDamageByEntityEvent) {
            if (event.entity is Player) {
                val reductionPercent = getDouble("damage-reduction-percent", 10.0)
                val multiplier = 1.0 - (reductionPercent / 100.0)

                event.damage = event.damage * multiplier
            }
        }
    }
}