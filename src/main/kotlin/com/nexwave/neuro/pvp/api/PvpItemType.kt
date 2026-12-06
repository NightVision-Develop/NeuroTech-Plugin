package com.nexwave.neuro.pvp.api

/**
 * Описывает поддерживаемые типы PvP-предметов.
 */
enum class PvpItemType(val itemId: String) {
    FIREWORK_INFINITY("firework_infinity"),
    ELYTRA_SHTOORM("elytra_shtoorm"),
    ELYTRA_INFINITY("elytra_infinity"),
    GRAVI_FUNNEL("gravi_funnel"),
    ENDERPEARL_FAKE("enderpearl_fake"),
    IRON_KEY("iron_key"),
    APPLE_REGEN("apple_regen"),
    APPLE_DEF("apple_def");

    companion object {
        private val byItemId = entries.associateBy { it.itemId }

        /**
         * Инкапсулирует отдельный шаг внутренней логики модуля.
         */
        fun fromItemId(id: String?): PvpItemType? {
            if (id.isNullOrBlank()) return null
            return byItemId[id.lowercase()]
        }
    }
}
