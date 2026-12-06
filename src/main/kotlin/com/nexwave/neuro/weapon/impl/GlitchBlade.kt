package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import com.nexwave.neuro.enchantments.RegionProtectionService
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.manager.ShockManager
import com.nexwave.neuro.utils.BlockUtils
import com.nexwave.neuro.utils.ParticleUtils
import com.nexwave.neuro.weapon.WeaponHandler
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.ArmorStand
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.block.Action
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.scheduler.BukkitRunnable

class GlitchBlade(override val id: String) : WeaponHandler() {

    override fun onInteract(player: Player, item: ItemStack, event: PlayerInteractEvent) {
        activateAbility(player, item, "interact", null)
    }

    override fun onInteractEntity(player: Player, item: ItemStack, event: PlayerInteractEntityEvent) {
        activateAbility(player, item, "interact_entity", event.rightClicked)
    }

    override fun onAttack(player: Player, target: LivingEntity, item: ItemStack, event: EntityDamageByEntityEvent) {
        val baseDamage = event.damage
        if (baseDamage <= 0.0) return

        val equipment = target.equipment
        val armorPieces = equipment?.armorContents?.count { stack ->
            stack != null && stack.type != Material.AIR
        } ?: 0

        if (armorPieces <= 0) {
            event.damage = baseDamage * 1.05
            return
        }

        val multiplier = 1.0 + 0.05 + 0.20 * armorPieces
        event.damage = baseDamage * multiplier
    }

    private fun activateAbility(player: Player, item: ItemStack, abilityType: String, target: org.bukkit.entity.Entity?) {
        val cooldownKey = getAbilityCooldownKey()
        if (!CooldownManager.checkAndSet(player, id, cooldownKey)) return
        val abilityEvent = NeuroAbilityUseEvent(player, id, item, abilityType, target)
        Bukkit.getPluginManager().callEvent(abilityEvent)

        val velocity = player.velocity
        velocity.y = getDouble("launch-height", 1.5)
        player.velocity = velocity
        player.playSound(player.location, Sound.ENTITY_ENDER_DRAGON_FLAP, 1f, 2f)

        object : BukkitRunnable() {
            var ticks = 0
            val maxTicks = 100 // Защита: максимум 5 секунд ожидания приземления

            override fun run() {
                ticks += 2
                if (!player.isOnline || ticks >= maxTicks) {
                    this.cancel()
                    return
                }
                if (player.isOnGround) {
                    performSlam(player)
                    this.cancel()
                }
            }
        }.runTaskTimer(
            NeuroTech.instance,
            getInt("slam-check-delay", 10).toLong(),
            getInt("slam-check-interval", 2).toLong()
        )
    }

    private fun performSlam(player: Player) {
        if (RegionProtectionService.isExplosionBlocked(player.location)) return
        val radius = getDouble("slam-radius", 7.0)
        val yRadius = getDouble("slam-radius-y", 3.0)
        val damage = getDouble("slam-damage", 10.0)
        val knockUp = getDouble("slam-knockup", 1.0)
        val reclining = getDouble("slam-reclining", 1.0)

        val radiusSquared = radius * radius

        val nearby = player.getNearbyEntities(radius, yRadius, radius)
            .asSequence()
            .filterIsInstance<LivingEntity>()
            .filter { it !is ArmorStand }
            .filter { it.uniqueId != player.uniqueId && !it.isDead }
            .filter { if (it is Player) it.gameMode == GameMode.SURVIVAL || it.gameMode == GameMode.ADVENTURE else true }
            .filter { it.location.distanceSquared(player.location) <= radiusSquared }
            .toList()

        ParticleUtils.spawnFromSettings(
            player.location.clone(),
            getSettings(),
            "slam-particle",
            "EXPLOSION_HUGE",
            1,
            0.0,
            0.0,
            null,
            1f
        )
        player.playSound(player.location, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1f)

        // Вызываем оптимизированное подбрасывание блоков
        BlockUtils.createPoppingBlocks(player.location, radius)

        for (victim in nearby) {
            if (RegionProtectionService.isExplosionBlocked(victim.location)) continue
            val healthBefore = victim.health

            victim.damage(damage, player)

            if (victim.health >= healthBefore && !victim.isDead) {
                continue
            }
            val direction = victim.location.toVector().subtract(player.location.toVector())

            if (direction.lengthSquared() > 0) {
                direction.normalize()
            } else {
                direction.setX(1.0)
            }

            direction.multiply(reclining)
            direction.y = knockUp

            victim.velocity = direction

            ParticleUtils.spawnFromSettings(
                victim.location.clone().add(0.0, 1.0, 0.0),
                getSettings(),
                "slam-hit-particle",
                "CLOUD",
                8,
                0.5,
                0.0,
                null,
                1f
            )

            if (victim is Player) {
                ShockManager.freezePlayer(victim, getDouble("slam-freeze-duration", 3.0), blockDamage = false)
                victim.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.glitch_blade.frozen"))
            }
        }
    }
}
