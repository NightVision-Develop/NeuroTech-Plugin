package com.nexwave.neuro.potions.api

/**
 * Описывает поддерживаемые типы нейро-зелий.
 */
enum class NeuroPotionType(val potionId: String, val colorHex: String) {
    REVRES("potion_revres", "#16d2af"),
    CALIBRATION("potion_calibration", "#c8d41d"),
    BOOSTER("potion_booster", "#ba32b8"),
    NEO_FLASH("potion_neo-flash", "#af9d97"),
    BIOHIMIK("potion_biohimik", "#FF2958"),
    UPTIME("potion_uptime", "#FF2958"),
    JUMP("potion_jump", "#af9d97"),
    TARAN("potion_taran", "#af9d97"),
    SPEED("potion_speed", "#af9d97"),
    VOLTAGE("potion_voltage", "#16d2af"),
    PEREGREV("potion_peregrev", "#c8d41d"),
    ZAKAL("potion_zakal", "#ba32b8"),
    PHANTOMKA("potion_phantomka", "#af9d97"),
    LIFE("potion_life", "#FF2958"),
    JAMMER("potion_jammer", "#FF2958"),
    STACK_STRENGTH("potion_stack_strength", "#932423"),
    STACK_REGENERATION("potion_stack_regeneration", "#CD5CAB"),
    STACK_HEAL("potion_stack_heal", "#F82423"),
    STACK_SPEED("potion_stack_speed", "#7CAFC6"),
    STACK_FIRE_RESISTANCE("potion_stack_fire_resistance", "#E49A3A");

    companion object {
        private val byPotionId = entries.associateBy { it.potionId }

        /**
         * Инкапсулирует отдельный шаг внутренней логики модуля.
         */
        fun fromPotionId(id: String?): NeuroPotionType? {
            if (id.isNullOrBlank()) return null
            return byPotionId[id.lowercase()]
        }
    }
}
