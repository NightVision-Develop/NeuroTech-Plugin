package com.nexwave.neuro.api

import com.nexwave.neuro.NeuroTech
import org.bukkit.NamespacedKey

/**
 * Содержит логику, связанную с модулем модуля.
 */
object Keys {

    lateinit var CUSTOM_ITEM_ID: NamespacedKey
        private set
    lateinit var PENDING_ITEMSADDER_ITEM_ID: NamespacedKey
        private set
    lateinit var CUSTOM_PROJECTILE_ID: NamespacedKey
        private set
    lateinit var CUSTOM_ARROW_SHOOTER: NamespacedKey
        private set

    lateinit var CUSTOM_POTION_ID: NamespacedKey
        private set

    lateinit var VIRTUAL_DURABILITY: NamespacedKey
        private set
    lateinit var BULLDOZER_ENABLED: NamespacedKey
        private set

    lateinit var WEAPON_ID_TAG : String
        private set

    lateinit var SHIFT_SHOT_TAG : String 
        private set

    lateinit var PULSE_FIRE_CORE_TAG: String
        private set
    lateinit var PULSE_EMP_SHOT_TAG: String
        private set

    lateinit var PULSE_CHARGES_KEY: NamespacedKey
        private set

    lateinit var UNIQUE_ITEM_ID: NamespacedKey
    lateinit var TECH_BLOCK_ID: NamespacedKey
        private set
    lateinit var GRAVI_FUNNEL_BLOCK_ID: NamespacedKey
        private set
    lateinit var TECH_SPAWNER_MOB: NamespacedKey
        private set
    lateinit var TECH_SPAWNER_EMPTY: NamespacedKey
        private set
    lateinit var BREW_MULTIPLIED_ONCE: NamespacedKey
        private set

    lateinit var ENCHANT_NO_ROOF: NamespacedKey
    lateinit var ENCHANT_LAVA_WALKER: NamespacedKey
    lateinit var ENCHANT_SOUL_HUNTER: NamespacedKey
    lateinit var ENCHANT_AUTO_REPAIR: NamespacedKey

    lateinit var ENCHANT_ANTIDEF: NamespacedKey
    lateinit var ENCHANT_BERSERK: NamespacedKey
    lateinit var ENCHANT_BLEEDING: NamespacedKey
    lateinit var ENCHANT_SILENT_KILLER: NamespacedKey

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun init() {
        CUSTOM_ITEM_ID = NamespacedKey(NeuroTech.instance, "custom_item_id")
        PENDING_ITEMSADDER_ITEM_ID = NamespacedKey(NeuroTech.instance, "pending_itemsadder_item_id")
        CUSTOM_PROJECTILE_ID = NamespacedKey(NeuroTech.instance, "custom_projectile_id")
        CUSTOM_ARROW_SHOOTER = NamespacedKey(NeuroTech.instance, "custom_arrow_shooter")
        CUSTOM_POTION_ID = NamespacedKey(NeuroTech.instance, "custom_potion_id")
        VIRTUAL_DURABILITY = NamespacedKey(NeuroTech.instance, "virtual_durability")
        BULLDOZER_ENABLED = NamespacedKey(NeuroTech.instance, "bulldozer_enabled")
        WEAPON_ID_TAG = "neuro_weapon_id"
        SHIFT_SHOT_TAG = "neuro_shift_shot"

        PULSE_FIRE_CORE_TAG = "pulse_fire_core"
        PULSE_EMP_SHOT_TAG = "pulse_emp_shot"
        PULSE_CHARGES_KEY = NamespacedKey(NeuroTech.instance, "pulse_charges")
        UNIQUE_ITEM_ID = NamespacedKey(NeuroTech.instance, "unique_item_id")
        TECH_BLOCK_ID = NamespacedKey(NeuroTech.instance, "tech_block_id")
        GRAVI_FUNNEL_BLOCK_ID = NamespacedKey(NeuroTech.instance, "gravi_funnel_block_id")
        TECH_SPAWNER_MOB = NamespacedKey(NeuroTech.instance, "tech_spawner_mob")
        TECH_SPAWNER_EMPTY = NamespacedKey(NeuroTech.instance, "tech_spawner_empty")
        BREW_MULTIPLIED_ONCE = NamespacedKey(NeuroTech.instance, "brew_multiplied_once")

        ENCHANT_NO_ROOF = NamespacedKey(NeuroTech.instance, "enchant_no_roof")
        ENCHANT_LAVA_WALKER = NamespacedKey(NeuroTech.instance, "enchant_lava_walker")
        ENCHANT_SOUL_HUNTER = NamespacedKey(NeuroTech.instance, "enchant_soul_hunter")
        ENCHANT_AUTO_REPAIR = NamespacedKey(NeuroTech.instance, "enchant_auto_repair")

        ENCHANT_ANTIDEF = NamespacedKey(NeuroTech.instance, "enchant_antidef")
        ENCHANT_BERSERK = NamespacedKey(NeuroTech.instance, "enchant_berserk")
        ENCHANT_BLEEDING = NamespacedKey(NeuroTech.instance, "enchant_bleeding")
        ENCHANT_SILENT_KILLER = NamespacedKey(NeuroTech.instance, "enchant_silent_killer")
    }
}
