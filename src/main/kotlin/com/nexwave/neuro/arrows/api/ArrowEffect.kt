package com.nexwave.neuro.arrows.api

import org.bukkit.Location
import org.bukkit.entity.LivingEntity
import org.bukkit.event.entity.EntityDamageByEntityEvent

/**
 * Описывает контракт эффекта стрелы и точки его жизненного цикла.
 */
interface ArrowEffect {
    val type: ArrowType

    /**
     * Срабатывает при попадании по живой цели и позволяет применить эффект стрелы.
     */
    fun onHitEntity(ctx: ArrowContext, target: LivingEntity) {}

    /**
     * Срабатывает после приземления снаряда и позволяет обработать точку падения.
     */
    fun onLand(ctx: ArrowContext, location: Location) {}

    /**
     * Позволяет изменить или дополнить обработку урона в момент его нанесения.
     */
    fun onDamage(ctx: ArrowContext, target: LivingEntity, event: EntityDamageByEntityEvent) {}
}
