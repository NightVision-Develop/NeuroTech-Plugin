package com.nexwave.neuro.pvp.state

import java.util.UUID

/**
 * Координирует состояние и операции, связанные с модулем PvP-предметов.
 */
object FakePearlManager {

    private val pendingThrowers = mutableSetOf<UUID>()

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun markThrower(uuid: UUID) {
        pendingThrowers.add(uuid)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun consumeThrower(uuid: UUID): Boolean {
        return pendingThrowers.remove(uuid)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun cleanup(uuid: UUID) {
        pendingThrowers.remove(uuid)
    }
}
