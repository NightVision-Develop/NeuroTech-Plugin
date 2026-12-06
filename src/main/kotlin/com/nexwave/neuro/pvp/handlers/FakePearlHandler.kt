package com.nexwave.neuro.pvp.handlers

import com.nexwave.neuro.pvp.api.PvpItemContext
import com.nexwave.neuro.pvp.api.PvpItemHandler
import com.nexwave.neuro.pvp.api.PvpItemType
import com.nexwave.neuro.pvp.state.FakePearlManager
import org.bukkit.entity.EntityType
import org.bukkit.event.entity.ProjectileLaunchEvent

/**
 * Обрабатывает профильный сценарий, связанный с модулем PvP-предметов.
 */
class FakePearlHandler : PvpItemHandler {

    override val type = PvpItemType.ENDERPEARL_FAKE

    /**
     * Обрабатывает событие `ProjectileLaunchEvent` и запускает профильную реакцию модуля.
     */
    override fun onProjectileLaunch(ctx: PvpItemContext, event: ProjectileLaunchEvent) {
        if (event.entity.type != EntityType.ENDER_PEARL) return

        FakePearlManager.markThrower(ctx.player.uniqueId)
    }
}
