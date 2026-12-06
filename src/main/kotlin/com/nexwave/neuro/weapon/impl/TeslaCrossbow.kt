package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.manager.ShockManager
import com.nexwave.neuro.weapon.WeaponHandler
import org.bukkit.Color
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.AbstractArrow
import org.bukkit.entity.Arrow
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.metadata.FixedMetadataValue
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.util.Vector

class TeslaCrossbow(override val id: String) : WeaponHandler() {

    override fun onShoot(player: Player, item: ItemStack, event: Event) {
        if (event is EntityShootBowEvent) {
            val mainProjectile = event.projectile
            val isShift = player.isSneaking
            
            if (isShift) {
                mainProjectile.setMetadata(Keys.SHIFT_SHOT_TAG, FixedMetadataValue(NeuroTech.instance, true))
            }
            
            if (getBoolean("triple-shot", true)) {
                val velocity = mainProjectile.velocity
                val speed = velocity.length()
                val direction = velocity.clone().normalize()
                
                val spreadDegrees = getDouble("triple-shot-spread", 10.0)
                val spreadRad = Math.toRadians(spreadDegrees)

                val leftDir = rotateVector(direction.clone(), spreadRad)
                spawnArrow(player, leftDir.multiply(speed), isShift)

                val rightDir = rotateVector(direction.clone(), -spreadRad)
                spawnArrow(player, rightDir.multiply(speed), isShift)
            }

            playSound(player, "shoot-sound", "ITEM_CROSSBOW_SHOOT", 1f, 1f)
        }
    }

    private fun spawnArrow(player: Player, velocity: Vector, isShift: Boolean) {
        val arrow = player.launchProjectile(Arrow::class.java, velocity)
        arrow.setMetadata(Keys.WEAPON_ID_TAG, FixedMetadataValue(NeuroTech.instance, id))
        if (isShift) {
            arrow.setMetadata(Keys.SHIFT_SHOT_TAG, FixedMetadataValue(NeuroTech.instance, true))
        }
        arrow.pickupStatus = AbstractArrow.PickupStatus.DISALLOWED
    }

    private fun rotateVector(vector: Vector, angle: Double): Vector {
        val sin = Math.sin(angle)
        val cos = Math.cos(angle)
        val x = vector.x * cos - vector.z * sin
        val z = vector.x * sin + vector.z * cos
        return vector.setX(x).setZ(z)
    }

    override fun onHit(player: Player, target: Entity?, event: Event) {
        if (event is ProjectileHitEvent && target is LivingEntity) {
            val projectile = event.entity
            // Remove arrow immediately to prevent vanilla shield deflection
            projectile.remove()

            if (projectile.hasMetadata(Keys.SHIFT_SHOT_TAG)) {
                if (!CooldownManager.checkAndSet(player, id, "stun-cooldown")) {
                    return
                }

                val duration = getDouble("stun-duration", 1.0)
                val slowAmp = getInt("stun-slow-amplifier", 10)
                val weaknessAmp = getInt("stun-weakness-amplifier", 255)
                
                if (target is Player) {
                    val alreadyFrozen = ShockManager.isFrozen(target.uniqueId)
                    ShockManager.freezePlayer(target, duration)
                    if (!alreadyFrozen) {
                        target.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.tesla.stunned"))
                    }
                } else {
                    target.addPotionEffect(PotionEffect(PotionEffectType.SLOW, (duration * 20).toInt(), slowAmp))
                }

                target.addPotionEffect(PotionEffect(PotionEffectType.WEAKNESS, (duration * 20).toInt(), weaknessAmp))
                
                spawnParticle(target, "stun-particle", "CRIT_MAGIC", 20)
                playSound(target.location, "stun-sound", "ENTITY_ELDER_GUARDIAN_CURSE", 1f, 2f)

                if (getBoolean("shift-chain-lightning", false)) {
                    executeChainLightning(player, target)
                }
            } else {
                executeChainLightning(player, target)
            }
        }
    }

    private fun executeChainLightning(player: Player, target: LivingEntity) {
        val radius = getDouble("lightning-radius", 10.0)
        val damageRatio = getDouble("lightning-damage-ratio", 0.7)
        val maxTargets = getDouble("lightning-max-targets", 3.0).toInt()

        val nearby = target.getNearbyEntities(radius, radius, radius)
            .filterIsInstance<LivingEntity>()
            .filter { it != target && it != player }
            .sortedBy { it.location.distanceSquared(target.location) }
            .take(maxTargets)

        if (nearby.isEmpty()) return

        val baseDamage = getDouble("lightning-base-damage", 5.0)

        for (victim in nearby) {
            victim.damage(baseDamage * damageRatio, player)
            drawLightningLine(target.location.add(0.0, 1.0, 0.0), victim.location.add(0.0, 1.0, 0.0))
            playSound(victim.location, "lightning-hit-sound", "ENTITY_LIGHTNING_BOLT_IMPACT", 0.5f, 2f)
        }
    }

    private fun drawLightningLine(start: Location, end: Location) {
        val distance = start.distance(end)
        val vector = end.toVector().subtract(start.toVector()).normalize().multiply(0.3)
        val current = start.clone()

        var covered = 0.0
        while (covered < distance) {
            val options = Particle.DustOptions(Color.AQUA, 1f)
            current.world.spawnParticle(Particle.REDSTONE, current, 1, options)
            
            current.add(vector)
            covered += 0.3
        }
    }

    private fun playSound(player: Player, keyBase: String, defaultSound: String, defaultVol: Float, defaultPitch: Float) {
        val soundName = getString(keyBase, defaultSound)
        if (soundName.equals("NONE", ignoreCase = true)) return
        try {
            player.playSound(player.location, Sound.valueOf(soundName.uppercase()), getDouble("$keyBase-volume", defaultVol.toDouble()).toFloat(), getDouble("$keyBase-pitch", defaultPitch.toDouble()).toFloat())
        } catch (e: Exception) {}
    }

    private fun playSound(location: Location, keyBase: String, defaultSound: String, defaultVol: Float, defaultPitch: Float) {
        val soundName = getString(keyBase, defaultSound)
        if (soundName.equals("NONE", ignoreCase = true)) return
        try {
            location.world?.playSound(location, Sound.valueOf(soundName.uppercase()), getDouble("$keyBase-volume", defaultVol.toDouble()).toFloat(), getDouble("$keyBase-pitch", defaultPitch.toDouble()).toFloat())
        } catch (e: Exception) {}
    }

    private fun spawnParticle(entity: Entity, keyBase: String, defaultParticle: String, defaultCount: Int) {
        val particleName = getString(keyBase, defaultParticle)
        if (particleName.equals("NONE", ignoreCase = true)) return
        try {
            entity.world.spawnParticle(Particle.valueOf(particleName.uppercase()), entity.location, getDouble("$keyBase-count", defaultCount.toDouble()).toInt(), 0.5, 0.5, 0.5, 0.1)
        } catch (e: Exception) {}
    }
}
