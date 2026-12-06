package com.nexwave.neuro.pvp.api

import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerItemConsumeEvent

/**
 * Описывает контракт обработчика PvP-предмета.
 */
interface PvpItemHandler {
    val type: PvpItemType

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    fun onRightClick(ctx: PvpItemContext, event: PlayerInteractEvent) {}

    /**
     * Обрабатывает событие `BlockPlaceEvent` и запускает профильную реакцию модуля.
     */
    fun onBlockPlace(ctx: PvpItemContext, event: BlockPlaceEvent) {}

    /**
     * Обрабатывает употребление предмета и применяет его эффекты.
     */
    fun onConsume(ctx: PvpItemContext, event: PlayerItemConsumeEvent) {}

    /**
     * Обрабатывает событие `ProjectileLaunchEvent` и запускает профильную реакцию модуля.
     */
    fun onProjectileLaunch(ctx: PvpItemContext, event: ProjectileLaunchEvent) {}
}
