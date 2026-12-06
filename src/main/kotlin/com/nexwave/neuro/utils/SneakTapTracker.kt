package com.nexwave.neuro.utils

import java.util.UUID

/**
 * Содержит логику, связанную с модулем вспомогательной логики.
 */
object SneakTapTracker {

    /**
     * Содержит логику, связанную с модулем вспомогательной логики.
     */
    data class State(var count: Int, var lastTime: Long)

    fun <K> registerTap(states: MutableMap<K, State>, uuid: K, tapsRequired: Int, windowMs: Int): Boolean {
        val required = if (tapsRequired <= 1) 1 else tapsRequired
        val window = if (windowMs < 0) 0 else windowMs
        val now = System.currentTimeMillis()

        val state = states[uuid]
        if (state == null || now - state.lastTime > window) {
            if (required == 1) {
                states.remove(uuid)
                return true
            }
            states[uuid] = State(1, now)
            return false
        }

        val newCount = state.count + 1
        if (newCount >= required) {
            states.remove(uuid)
            return true
        }

        state.count = newCount
        state.lastTime = now
        return false
    }
}
