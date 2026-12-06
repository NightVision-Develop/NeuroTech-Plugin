package com.nexwave.neuro.manager

import org.bukkit.Location
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.player.PlayerMoveEvent
import java.util.UUID

/**
 * Координирует состояние и операции, связанные с модулем внутренних менеджеров.
 */
object ShockManager : Listener {

    private val shockedPlayers = mutableMapOf<UUID, Long>()
    private val blockDamagePlayers = mutableSetOf<UUID>()

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun freezePlayer(player: Player, durationSeconds: Double, blockDamage: Boolean = true) {
        val expireTime = System.currentTimeMillis() + (durationSeconds * 1000).toLong()
        shockedPlayers[player.uniqueId] = expireTime
        if (blockDamage) blockDamagePlayers.add(player.uniqueId)
        else blockDamagePlayers.remove(player.uniqueId)
    }

    /**
     * Обрабатывает событие `PlayerMoveEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    fun onPlayerMove(event: PlayerMoveEvent) {
        val player = event.player
        val uuid = player.uniqueId

        if (!shockedPlayers.containsKey(uuid)) return

        val expireTime = shockedPlayers[uuid]!!

        if (System.currentTimeMillis() > expireTime) {
            shockedPlayers.remove(uuid)
            return
        }

        val from = event.from
        val to = event.to ?: return

        if (from.x != to.x || from.y != to.y || from.z != to.z) {
            val newLocation = Location(from.world, from.x, from.y, from.z, to.yaw, to.pitch)
            event.to = newLocation
        }
    }

    /**
     * Позволяет изменить или дополнить обработку урона в момент его нанесения.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onDamage(event: EntityDamageByEntityEvent) {

        val damager = event.damager as? Player
        if (damager != null && isFrozen(damager.uniqueId) && blockDamagePlayers.contains(damager.uniqueId)) {
            event.isCancelled = true
            return
        }

        val victim = event.entity as? Player
        if (victim != null && isFrozen(victim.uniqueId) && blockDamagePlayers.contains(victim.uniqueId)) {
            if (event.damager is org.bukkit.entity.Projectile) {
                event.damage = 0.0
            } else {
                event.isCancelled = true
            }
            return
        }
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun cleanup(uuid: UUID) {
        shockedPlayers.remove(uuid)
        blockDamagePlayers.remove(uuid)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isFrozen(uuid: UUID): Boolean {
        val expireTime = shockedPlayers[uuid] ?: return false
        if (System.currentTimeMillis() > expireTime) {
            shockedPlayers.remove(uuid)
            blockDamagePlayers.remove(uuid)
            return false
        }
        return true
    }
}
