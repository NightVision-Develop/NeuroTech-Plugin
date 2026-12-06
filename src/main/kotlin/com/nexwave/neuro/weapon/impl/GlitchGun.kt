package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.armor.ArmorRegistry
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.weapon.WeaponHandler
import com.nexwave.neuro.utils.ParticleUtils
import org.bukkit.Sound
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.metadata.FixedMetadataValue
import java.util.Random

/**
 * Содержит логику, связанную с модулем оружия.
 */
class GlitchGun(override val id: String) : WeaponHandler() {

    private val random = Random()

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onShoot(player: Player, item: ItemStack, event: Event) {
        if (event is EntityShootBowEvent) {
            if (player.isSneaking) {
                event.projectile.setMetadata(Keys.SHIFT_SHOT_TAG, FixedMetadataValue(NeuroTech.instance, true))
            }
            player.playSound(player.location, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 0.5f)
        }
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onHit(player: Player, target: Entity?, event: Event) {
        if (event is ProjectileHitEvent && target is LivingEntity) {
            val projectile = event.entity
            val isShiftShot = projectile.hasMetadata(Keys.SHIFT_SHOT_TAG)

            if (isShiftShot && target is Player) {
                val disableChance = getDouble("disable-chance", 20.0)
                val disableDuration = getInt("disable-duration", 15)

                if (CooldownManager.checkAndSet(player, id, "ability-cooldown")) {
                    if (random.nextDouble() * 100 < disableChance) {
                        ArmorRegistry.disableArmor(target.uniqueId, disableDuration * 1000L)
                        target.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.glitch.implants_disabled_target"))
                        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.glitch.implants_disabled_shooter"))

                        ParticleUtils.spawnFromSettings(
                        target.location.clone().add(0.0, 1.0, 0.0),
                        getSettings(),
                        "disable-particle",
                        "SMOKE_LARGE",
                        12,
                        0.5,
                        0.1,
                        null,
                        1f
                    )
                        target.world.playSound(target.location, Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.5f)
                    }
                }
            }

            if (!isShiftShot) {
                val glitchChance = getDouble("glitch-chance", 50.0)

                if (random.nextDouble() * 100 < glitchChance) {
                    if (target is Player) {
                        val newYaw = random.nextFloat() * 360
                        val newPitch = random.nextFloat() * 180 - 90

                        val newLoc = target.location.clone()
                        newLoc.yaw = newYaw
                        newLoc.pitch = newPitch

                        target.teleport(newLoc)
                        target.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.glitch.glitch_effect"))
                        target.playSound(target.location, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 2f)
                        ParticleUtils.spawnFromSettings(
                            target.location.clone().add(0.0, 1.0, 0.0),
                            getSettings(),
                            "glitch-particle",
                            "PORTAL",
                            10,
                            0.5,
                            0.1,
                            null,
                            1f
                        )
                    }
                }
            }
        }
    }
}
