package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.weapon.WeaponHandler
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.metadata.FixedMetadataValue
import org.bukkit.entity.AbstractArrow

class GravityGun(override val id: String) : WeaponHandler() {

    override fun onShoot(player: Player, item: ItemStack, event: Event) {
        if (event is EntityShootBowEvent) {
            val minForce = getDouble("min-force", 0.9)
            if (event.force < minForce) return

            val projectile = event.projectile
            val arrow = projectile as? AbstractArrow
            if (arrow != null) {
                arrow.damage = 0.0
                arrow.knockbackStrength = 0
            }
            projectile.setMetadata(GRAVITY_READY_TAG, FixedMetadataValue(NeuroTech.instance, true))
            if (player.isSneaking) {
                projectile.setMetadata(Keys.SHIFT_SHOT_TAG, FixedMetadataValue(NeuroTech.instance, true))
            }

            playSound(player, "shoot-sound", "ENTITY_ENDER_DRAGON_FLAP", 0.5f, 2.0f)
        }
    }

    override fun onHit(player: Player, target: Entity?, event: Event) {
        if (event !is ProjectileHitEvent) return
        val projectile = event.entity
        if (!projectile.hasMetadata(GRAVITY_READY_TAG)) return

        val hitEntity = target ?: return
        if (hitEntity == player) return

        if (projectile.hasMetadata(Keys.SHIFT_SHOT_TAG)) {
            pullEntity(player, hitEntity)
        } else {
            pushEntity(player, hitEntity)
        }
        // Remove the arrow so it doesn't deal damage on disappear
        projectile.remove()
    }

    private fun pushEntity(player: Player, target: Entity) {
        val direction = player.location.direction.normalize()
        val force = getDouble("push-force", 1.5)
        target.velocity = direction.multiply(force)
        
        playSound(target.location, "push-sound", "ENTITY_IRON_GOLEM_ATTACK", 1.0f, 1.0f)
        spawnParticle(target, "push-particle", "EXPLOSION_LARGE", 1)
    }

    private fun pullEntity(player: Player, target: Entity) {
        val direction = player.location.toVector().subtract(target.location.toVector()).normalize()
        val force = getDouble("pull-force", 1.2)
        target.velocity = direction.multiply(force)

        playSound(target.location, "pull-sound", "ENTITY_ENDERMAN_TELEPORT", 1.0f, 1.0f)
        spawnParticle(target, "pull-particle", "PORTAL", 10)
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

    private companion object {
        private const val GRAVITY_READY_TAG = "neuro_gravity_ready"
    }
}
