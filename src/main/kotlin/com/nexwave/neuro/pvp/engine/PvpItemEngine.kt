package com.nexwave.neuro.pvp.engine

import com.nexwave.neuro.pvp.api.PvpItemContext
import com.nexwave.neuro.pvp.api.PvpItemHandler
import com.nexwave.neuro.pvp.api.PvpItemType
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerItemConsumeEvent

/**
 * Координирует выполнение сценариев в модуле PvP-предметов.
 */
class PvpItemEngine(handlers: Collection<PvpItemHandler>) {
    private val byType = handlers.associateBy { it.type }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    fun handleRightClick(type: PvpItemType, ctx: PvpItemContext, event: PlayerInteractEvent) {
        byType[type]?.onRightClick(ctx, event)
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    fun handleBlockPlace(type: PvpItemType, ctx: PvpItemContext, event: BlockPlaceEvent) {
        byType[type]?.onBlockPlace(ctx, event)
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    fun handleConsume(type: PvpItemType, ctx: PvpItemContext, event: PlayerItemConsumeEvent) {
        byType[type]?.onConsume(ctx, event)
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    fun handleProjectileLaunch(type: PvpItemType, ctx: PvpItemContext, event: ProjectileLaunchEvent) {
        byType[type]?.onProjectileLaunch(ctx, event)
    }
}
