package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.weapon.WeaponHandler
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.metadata.FixedMetadataValue
import org.bukkit.entity.AbstractArrow

class EmBow(override val id: String) : WeaponHandler() {

    override fun onShoot(player: Player, item: ItemStack, event: Event) {
        if (event is EntityShootBowEvent) {
            val arrow = event.projectile
            val speedMultiplier = getDouble("arrow-speed-multiplier", 2.0)
            arrow.velocity = arrow.velocity.multiply(speedMultiplier)

            val damageMultiplier = getDouble("damage-multiplier", 0.7)
            val damageFlatModifier = getDouble("damage-flat-modifier", 0.0)
            val abstractArrow = event.projectile as? AbstractArrow
            if (abstractArrow != null) {
                var finalDamage = abstractArrow.damage
                if (damageMultiplier > 0.0 && damageMultiplier < 1.0) {
                    finalDamage *= damageMultiplier
                }
                finalDamage += damageFlatModifier
                abstractArrow.damage = finalDamage.coerceAtLeast(0.0)
            }
            
            if (player.isSneaking) {
                arrow.setMetadata(Keys.SHIFT_SHOT_TAG, FixedMetadataValue(NeuroTech.instance, true))
            }
            
            playSound(player, "shoot-sound", "ENTITY_FIREWORK_ROCKET_LAUNCH", 1f, 2f)
        }
    }

    override fun onHit(player: Player, target: org.bukkit.entity.Entity?, event: Event) {
        if (event is ProjectileHitEvent) {
            val hitEntity = event.hitEntity
            val projectile = event.entity
            
            if (hitEntity is LivingEntity) {
                val piercingDamage = getDouble("piercing-damage-per-piece", 1.5)
                val piercingFlatModifier = getDouble("piercing-flat-modifier", 0.0)
                var armorCount = 0
                
                if (hitEntity.equipment != null) {
                    for (armor in hitEntity.equipment!!.armorContents) {
                        if (armor != null && armor.type != org.bukkit.Material.AIR) {
                            armorCount++
                        }
                    }
                }
                
                if (armorCount > 0) {
                    val extraDamage = (armorCount * piercingDamage + piercingFlatModifier).coerceAtLeast(0.0)
                    if (extraDamage > 0.0) {
                        hitEntity.damage(extraDamage)
                    }
                    
                    spawnParticle(hitEntity, "piercing-particle", "CRIT_MAGIC", 10)
                    playSound(hitEntity.location, "piercing-sound", "ITEM_TRIDENT_THUNDER", 1f, 2f)
                }
            }
            
            if (projectile.hasMetadata(Keys.SHIFT_SHOT_TAG)) {
                val loc = event.hitEntity?.location ?: event.hitBlock?.location
                if (loc != null) {
                    if (CooldownManager.checkAndSet(player, id, "shock-cooldown")) {
                        val radius = getDouble("shock-radius", 3.0)
                        val duration = getDouble("shock-duration", 3.0)
                        
                        spawnParticleAt(loc, "shock-particle", "FIREWORKS_SPARK", 40, radius, 0.1)
                        playSound(loc, "shock-sound", "ENTITY_GENERIC_EXPLODE", 1f, 2f)
                        
                        val nearby = loc.world?.getNearbyEntities(loc, radius, radius, radius)
                        nearby?.forEach { entity ->
                            if (entity is LivingEntity && entity != player) {
                                entity.addPotionEffect(org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SLOW, (duration * 20).toInt(), 10))
                                entity.addPotionEffect(org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.JUMP, (duration * 20).toInt(), 128))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun playSound(player: Player, keyBase: String, defaultSound: String, defaultVol: Float, defaultPitch: Float) {
        val soundName = getString(keyBase, defaultSound)
        if (soundName.equals("NONE", ignoreCase = true)) return
        try {
            player.playSound(player.location, Sound.valueOf(soundName.uppercase()), getDouble("$keyBase-volume", defaultVol.toDouble()).toFloat(), getDouble("$keyBase-pitch", defaultPitch.toDouble()).toFloat())
        } catch (e: Exception) {}
    }

    private fun playSound(location: org.bukkit.Location, keyBase: String, defaultSound: String, defaultVol: Float, defaultPitch: Float) {
        val soundName = getString(keyBase, defaultSound)
        if (soundName.equals("NONE", ignoreCase = true)) return
        try {
            location.world?.playSound(location, Sound.valueOf(soundName.uppercase()), getDouble("$keyBase-volume", defaultVol.toDouble()).toFloat(), getDouble("$keyBase-pitch", defaultPitch.toDouble()).toFloat())
        } catch (e: Exception) {}
    }

    private fun spawnParticle(entity: org.bukkit.entity.Entity, keyBase: String, defaultParticle: String, defaultCount: Int) {
        spawnParticleAt(entity.location, keyBase, defaultParticle, defaultCount, 0.5, 0.1)
    }

    private fun spawnParticleAt(location: Location, keyBase: String, defaultParticle: String, defaultCount: Int, defaultOffset: Double, defaultExtra: Double) {
        val particleName = getString(keyBase, defaultParticle)
        if (particleName.equals("NONE", ignoreCase = true)) return
        try {
            val particle = Particle.valueOf(particleName.uppercase())
            val count = getDouble("$keyBase-count", defaultCount.toDouble()).toInt()
            val offset = getDouble("$keyBase-offset", defaultOffset)
            val offsetX = getDouble("$keyBase-offset-x", offset)
            val offsetY = getDouble("$keyBase-offset-y", offset)
            val offsetZ = getDouble("$keyBase-offset-z", offset)
            val extra = getDouble("$keyBase-extra", defaultExtra)
            location.world?.spawnParticle(particle, location, count, offsetX, offsetY, offsetZ, extra)
        } catch (e: Exception) {}
    }
}
