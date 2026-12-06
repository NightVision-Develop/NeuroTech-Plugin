package com.nexwave.neuro.arrows.listeners

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.arrows.engine.ArrowEngine
import com.nexwave.neuro.arrows.effects.ClearArrowEffect
import com.nexwave.neuro.arrows.effects.DischargeArrowEffect
import com.nexwave.neuro.arrows.effects.DmgArrowEffect
import com.nexwave.neuro.arrows.effects.FlyArrowEffect
import com.nexwave.neuro.arrows.effects.FreezeArrowEffect
import com.nexwave.neuro.arrows.effects.HealArrowEffect
import com.nexwave.neuro.arrows.effects.MomentalkaArrowEffect
import com.nexwave.neuro.arrows.effects.NauseaArrowEffect
import com.nexwave.neuro.arrows.effects.ProtocolArrowEffect
import com.nexwave.neuro.arrows.effects.TeleportArrowEffect
import com.nexwave.neuro.arrows.effects.TntArrowEffect
import com.nexwave.neuro.arrows.service.ArrowsService
import org.bukkit.Bukkit
import org.bukkit.entity.AbstractArrow
import org.bukkit.entity.Arrow
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.event.player.PlayerPickupArrowEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import java.util.UUID

/**
 * Содержит обработчики игровых событий для модуля стрел.
 */
class ArrowListener(
    private val plugin: NeuroTech
) : Listener {
    private val engine = ArrowEngine(
        listOf(
            FreezeArrowEffect(),
            DischargeArrowEffect(),
            TeleportArrowEffect(),
            ClearArrowEffect(),
            TntArrowEffect(),
            DmgArrowEffect(),
            FlyArrowEffect(),
            HealArrowEffect(),
            MomentalkaArrowEffect(),
            NauseaArrowEffect(),
            ProtocolArrowEffect()
        )
    )

    /**
     * Обрабатывает событие `EntityShootBowEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onShoot(event: EntityShootBowEvent) {
        val shooter = event.entity as? Player ?: return
        val projectile = event.projectile as? Arrow ?: return
        val consumable = getConsumableItem(event) ?: return
        val projectileId = consumable.itemMeta
            ?.persistentDataContainer
            ?.get(Keys.CUSTOM_PROJECTILE_ID, PersistentDataType.STRING)
            ?: return
        val type = ArrowsService.getTypeById(projectileId) ?: return

        projectile.persistentDataContainer.set(
            Keys.CUSTOM_PROJECTILE_ID,
            PersistentDataType.STRING,
            type.projectileId
        )

        projectile.persistentDataContainer.set(
            Keys.CUSTOM_ARROW_SHOOTER,
            PersistentDataType.STRING,
            shooter.uniqueId.toString()
        )

        projectile.shooter = null

        projectile.pierceLevel = 0
        if (type == ArrowType.TNT) {
            projectile.pickupStatus = AbstractArrow.PickupStatus.DISALLOWED
        } else {
            projectile.pickupStatus = AbstractArrow.PickupStatus.ALLOWED
        }
    }

    /**
     * Обрабатывает событие `ProjectileHitEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onHit(event: ProjectileHitEvent) {
        val arrow = event.entity as? Arrow ?: return
        val shooter = getShooter(arrow) ?: return
        val type = getArrowType(arrow) ?: return
        val ctx = ArrowContext(shooter, arrow, plugin)

        val target = event.hitEntity as? LivingEntity
        if (target != null) {
            engine.handleHitEntity(type, ctx, target)
            if (target.uniqueId == shooter.uniqueId) {
                arrow.remove()
            }
            return
        }

        val location = event.hitBlock?.location?.clone()?.add(0.5, 0.5, 0.5) ?: arrow.location.clone()

        val shooterCenter = shooter.location.clone().add(0.0, 0.9, 0.0)
        if (arrow.location.distance(shooterCenter) <= 1.2) {
            engine.handleHitEntity(type, ctx, shooter)
            applySelfHitDamage(shooter, arrow)
            arrow.remove()
            return
        }

        engine.handleLand(type, ctx, location)
    }

    /**
     * Позволяет изменить или дополнить обработку урона в момент его нанесения.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDamage(event: EntityDamageByEntityEvent) {
        val arrow = event.damager as? Arrow ?: return
        val target = event.entity as? LivingEntity ?: return
        val shooter = getShooter(arrow) ?: return
        val type = getArrowType(arrow) ?: return
        val ctx = ArrowContext(shooter, arrow, plugin)

        engine.handleDamage(type, ctx, target, event)
    }

    /**
     * Обрабатывает событие `PlayerPickupArrowEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onPickup(event: PlayerPickupArrowEvent) {
        val arrow = event.arrow as? Arrow ?: return
        val projectileId = arrow.persistentDataContainer
            .get(Keys.CUSTOM_PROJECTILE_ID, PersistentDataType.STRING)
            ?: return
        val def = ArrowsService.getArrow(projectileId) ?: return

        event.isCancelled = true
        val returned = ArrowsService.createItem(def, 1)
        val leftovers = event.player.inventory.addItem(returned)
        for (item in leftovers.values) {
            event.player.world.dropItemNaturally(event.player.location, item)
        }

        event.item.remove()
        arrow.remove()
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getShooter(arrow: Arrow): Player? {
        val uuidStr = arrow.persistentDataContainer
            .get(Keys.CUSTOM_ARROW_SHOOTER, PersistentDataType.STRING)
            ?: return null
        return runCatching { Bukkit.getPlayer(UUID.fromString(uuidStr)) }.getOrNull()
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applySelfHitDamage(shooter: Player, arrow: Arrow) {
        val damage = arrow.damage
        if (damage <= 0.0) return
        shooter.damage(damage, arrow)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getArrowType(arrow: Arrow) = ArrowsService.getTypeById(
        arrow.persistentDataContainer.get(Keys.CUSTOM_PROJECTILE_ID, PersistentDataType.STRING)
    )

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getConsumableItem(event: EntityShootBowEvent): ItemStack? {
        val viaConsumable = runCatching {
            event.javaClass.getMethod("getConsumable").invoke(event) as? ItemStack
        }.getOrNull()
        if (viaConsumable != null) return viaConsumable

        return runCatching {
            event.javaClass.getMethod("getConsumeItem").invoke(event) as? ItemStack
        }.getOrNull()
    }
}
