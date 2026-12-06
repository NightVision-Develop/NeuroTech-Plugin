package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.weapon.WeaponHandler
import com.nexwave.neuro.utils.ParticleUtils
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.util.Vector
import java.util.UUID

class AstralEdge(override val id: String) : WeaponHandler() {

    override fun onSneak(player: Player, item: ItemStack, isDoubleSneak: Boolean) {
        val cooldownKey = getAbilityCooldownKey()
        if (CooldownManager.isOnCooldown(player, id, cooldownKey)) return

        val range = getInt("range", 10)
        val target = getTarget(player, range)

        if (target == null) {
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.astral.no_target"))
            return
        }

        val loc = findSafeLocation(player, target)
        if (loc == null) {
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.astral.no_space"))
            return
        }

        val invisDuration = getInt("invisibility-duration", 200)
        val invisAmplifier = getInt("invisibility-amplifier", 0)
        player.addPotionEffect(PotionEffect(PotionEffectType.INVISIBILITY, invisDuration, invisAmplifier))

        // Устанавливаем угол обзора ровно в спину врагу (по его yaw)
        loc.yaw = target.location.yaw
        loc.pitch = 10f // слегка опускаем взгляд на тело

        val from = player.location.clone().add(0.0, 1.0, 0.0)

        player.velocity = Vector(0, 0, 0)
        player.fallDistance = 0f

        player.teleport(loc)

        ParticleUtils.spawnFromSettings(
            from,
            getSettings(),
            "teleport-particle",
            "PORTAL",
            16,
            0.4,
            0.1,
            null,
            1f
        )
        ParticleUtils.spawnFromSettings(
            loc.clone().add(0.0, 1.0, 0.0),
            getSettings(),
            "teleport-particle",
            "PORTAL",
            16,
            0.4,
            0.1,
            null,
            1f
        )

        player.playSound(player.location, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 2f)
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.astral.shadow_step"))
        CooldownManager.setCooldown(player, id, cooldownKey)
    }

    private fun findSafeLocation(player: Player, target: LivingEntity): Location? {
        val distances = mutableListOf(
            getDouble("backstep-distance", 1.5),
            getDouble("backstep-distance-close", 0.5)
        )

        val maxDistance = getDouble("backstep-max-distance", 3.0)
        var d = 0.5
        while (d <= maxDistance) {
            if (!distances.contains(d)) distances.add(d)
            d += 0.5
        }

        val directions = mutableListOf<Vector>()

        val targetDir = target.location.direction
        targetDir.y = 0.0
        if (targetDir.lengthSquared() > 0.0001) {
            directions.add(targetDir.normalize().multiply(-1))
        }

        val awayFromPlayer = target.location.toVector().subtract(player.location.toVector())
        awayFromPlayer.y = 0.0
        if (awayFromPlayer.lengthSquared() > 0.0001) {
            val normAway = awayFromPlayer.normalize()
            directions.add(normAway.clone())

            // Добавляем боковые направления на случай, если сзади нет места
            val right = normAway.clone().crossProduct(Vector(0, 1, 0)).normalize()
            val left = right.clone().multiply(-1)

            directions.add(right)
            directions.add(left)
        }

        for (dir in directions) {
            for (dist in distances) {
                val loc = target.location.clone().add(dir.clone().multiply(dist))
                if (isSafeLocation(loc)) return loc
            }
        }

        return null
    }

    private fun getTarget(player: Player, range: Int): LivingEntity? {
        val rayTrace = player.world.rayTraceEntities(player.eyeLocation, player.location.direction, range.toDouble(), 1.5) { it is LivingEntity && it != player }
        return rayTrace?.hitEntity as? LivingEntity
    }

    private fun isSafeLocation(location: Location): Boolean {
        val feet = location.block
        val head = feet.getRelative(0, 1, 0)
        return feet.isPassable && head.isPassable
    }
    
}
