package com.nexwave.neuro.arrows.service

import java.util.concurrent.ThreadLocalRandom

/**
 * Инкапсулирует сервисную логику модуля стрел.
 */
object ArrowChanceService {

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    fun roll(percent: Int): Boolean {
        val chance = percent.coerceIn(0, 100)
        return ThreadLocalRandom.current().nextInt(100) < chance
    }
}
