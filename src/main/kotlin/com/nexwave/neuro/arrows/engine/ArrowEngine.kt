package com.nexwave.neuro.arrows.engine

import com.nexwave.neuro.arrows.api.ArrowContext
import com.nexwave.neuro.arrows.api.ArrowEffect
import com.nexwave.neuro.arrows.api.ArrowType
import org.bukkit.Location
import org.bukkit.entity.LivingEntity
import org.bukkit.event.entity.EntityDamageByEntityEvent

/**
 * Координирует выполнение сценариев в модуле стрел.
 */
class ArrowEngine(
    effects: Collection<ArrowEffect>
) {
    private val byType = effects.associateBy { it.type }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    fun handleHitEntity(type: ArrowType, ctx: ArrowContext, target: LivingEntity) {
        byType[type]?.onHitEntity(ctx, target)
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    fun handleLand(type: ArrowType, ctx: ArrowContext, location: Location) {
        byType[type]?.onLand(ctx, location)
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    fun handleDamage(type: ArrowType, ctx: ArrowContext, target: LivingEntity, event: EntityDamageByEntityEvent) {
        byType[type]?.onDamage(ctx, target, event)
    }
}
