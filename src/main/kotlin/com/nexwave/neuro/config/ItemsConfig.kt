package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.config.framework.ConfigPath
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

/**
 * Предоставляет типизированный доступ к настройкам модуля конфигурации.
 */
class ItemsConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "items.yml") {

    @ConfigPath("items")
    lateinit var items: ConfigurationSection

    @ConfigPath("defaults.unbreakable")
    var defaultUnbreakable: Boolean = false

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun migrateLegacyItemsAdderIds(): Boolean {
        val currentItems = config.getConfigurationSection("items") ?: return false
        val defaults = loadDefaultItemsConfig() ?: return false

        var changed = false
        for (itemId in currentItems.getKeys(false)) {
            val path = "items.$itemId.itemsadder-id"
            val currentId = config.getString(path)?.trim()?.ifBlank { null } ?: continue
            val defaultId = defaults.getString(path)?.trim()?.ifBlank { null } ?: continue
            val migratedId = resolveLegacyItemsAdderId(currentId, defaultId) ?: continue

            config.set(path, migratedId)
            plugin.logger.info("[Config] items.yml: migrated $path from '$currentId' to '$migratedId'.")
            changed = true
        }

        if (changed) {
            save()
        }

        return changed
    }

    /**
     * Загружает данные и подготавливает их к дальнейшему использованию.
     */
    private fun loadDefaultItemsConfig(): YamlConfiguration? {
        val resource = plugin.getResource("items.yml") ?: return null
        resource.use { input ->
            InputStreamReader(input, StandardCharsets.UTF_8).use { reader ->
                return YamlConfiguration.loadConfiguration(reader)
            }
        }
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveLegacyItemsAdderId(currentId: String, defaultId: String): String? {
        if (currentId.equals(defaultId, ignoreCase = true)) {
            return null
        }

        if (!currentId.contains(':') && defaultId.endsWith(":$currentId", ignoreCase = true)) {
            return defaultId
        }

        val typoFixed = currentId

        if (!typoFixed.contains(':') && defaultId.endsWith(":$typoFixed", ignoreCase = true)) {
            return defaultId
        }

        return null
    }
}
