package com.nexwave.neuro.enchantments

import com.nexwave.neuro.NeuroTech
import org.bukkit.configuration.ConfigurationSection

/**
 * Содержит логику, связанную с модулем кастомных чар.
 */
object EnchantSettings {

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun section(id: String): ConfigurationSection? {
        return NeuroTech.instance.customEnchantsConfig.config.getConfigurationSection("enchantments.$id.settings")
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun levelSection(id: String, level: Int): ConfigurationSection? {
        return NeuroTech.instance.customEnchantsConfig.config.getConfigurationSection("enchantments.$id.levels.$level")
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getInt(id: String, key: String, default: Int): Int {
        val value = section(id)?.get(key)
        return when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull() ?: default
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getDouble(id: String, key: String, default: Double): Double {
        val value = section(id)?.get(key)
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull() ?: default
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getBoolean(id: String, key: String, default: Boolean): Boolean {
        val value = section(id)?.get(key)
        return when (value) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            is String -> value.equals("true", true) || value == "1"
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getString(id: String, key: String, default: String): String {
        return section(id)?.getString(key, default) ?: default
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getStringList(id: String, key: String, default: List<String> = emptyList()): List<String> {
        val values = section(id)?.getStringList(key) ?: return default
        return if (values.isEmpty()) default else values
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getLevelInt(id: String, level: Int, key: String, default: Int): Int {
        val value = levelSection(id, level)?.get(key)
        val parsed = when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull()
            else -> null
        }
        return parsed ?: getInt(id, key, default)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getLevelDouble(id: String, level: Int, key: String, default: Double): Double {
        val value = levelSection(id, level)?.get(key)
        val parsed = when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull()
            else -> null
        }
        return parsed ?: getDouble(id, key, default)
    }
}
