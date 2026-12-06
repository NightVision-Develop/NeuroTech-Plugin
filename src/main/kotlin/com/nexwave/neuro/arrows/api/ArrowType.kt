package com.nexwave.neuro.arrows.api

/**
 * Описывает поддерживаемые типы нейро-стрел.
 */
enum class ArrowType(
    val projectileId: String,
    val colorHex: String
) {
    FREEZE("arrow_freeze", "#16d2af"),
    DISCHARGE("arrow_discharge", "#c8d41d"),
    TELEPORT("arrow_teleport", "#ba32b8"),
    CLEAR("arrow_clear", "#af9d97"),
    TNT("arrow_tnt", "#ff2958"),
    DMG("arrow_dmg", "#5a4436"),
    FLY("arrow_fly", "#ffffff"),
    HEAL("arrow_heal", "#ffc0cb"),
    MOMENTALKA("arrow_momentalka", "#800020"),
    NAUSEA("arrow_nausea", "#0f3d2e"),
    PROTOCOL("arrow_protocolka", "#c77dff");

    companion object {
        private val byProjectileId = entries.associateBy { it.projectileId }

        /**
         * Инкапсулирует отдельный шаг внутренней логики модуля.
         */
        fun fromProjectileId(projectileId: String?): ArrowType? {
            if (projectileId.isNullOrBlank()) return null
            return byProjectileId[projectileId.lowercase()]
        }
    }
}
