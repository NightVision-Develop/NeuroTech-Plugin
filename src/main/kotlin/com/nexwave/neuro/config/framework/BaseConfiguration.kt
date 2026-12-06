package com.nexwave.neuro.config.framework

import org.bukkit.configuration.file.FileConfiguration
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

/**
 * Содержит логику, связанную с модулем конфигурации.
 */
data class ConfigReloadResult(
    val fileName: String,
    val addedPaths: List<String> = emptyList()
) {
    val addedEntriesCount: Int
        get() = addedPaths.size

    val hasChanges: Boolean
        get() = addedPaths.isNotEmpty()
}

/**
 * Содержит логику, связанную с модулем конфигурации.
 */
abstract class BaseConfiguration(protected val plugin: JavaPlugin, private val fileName: String) {
    private val file = File(plugin.dataFolder, fileName)

    lateinit var config: FileConfiguration
        private set

    init {
        createFile()
    }

    /**
     * Создает и настраивает объект для дальнейшего использования.
     */
    private fun createFile() {
        if (!file.exists()) {
            file.parentFile.mkdirs()
            if (plugin.getResource(fileName) != null) {
                plugin.saveResource(fileName, false)
            } else {
                try {
                    file.createNewFile()
                } catch (e: IOException) {
                    plugin.logger.severe("Failed to create $fileName: ${e.message}")
                }
            }
        }
    }

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    fun reload(): ConfigReloadResult {
        val reloadResult = mergeMissingDefaults()
        config = YamlConfiguration.loadConfiguration(file)
        loadFields()
        return reloadResult
    }

    /**
     * Сохраняет текущее состояние для последующего использования.
     */
    fun save() {
        saveFields()
        try {
            config.save(file)
        } catch (e: IOException) {
            plugin.logger.severe("Failed to save $fileName: ${e.message}")
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun mergeMissingDefaults(): ConfigReloadResult {
        val defaults = loadDefaults() ?: return ConfigReloadResult(fileName)
        val currentConfig = YamlConfiguration.loadConfiguration(file)
        val missingPaths = defaults.getKeys(true)
            .asSequence()
            .filterNot(defaults::isConfigurationSection)
            .filterNot(currentConfig::contains)
            .sorted()
            .toList()
        val reloadResult = ConfigReloadResult(fileName, missingPaths)

        if (missingPaths.isEmpty()) {
            return reloadResult
        }

        currentConfig.setDefaults(defaults)
        currentConfig.options().copyDefaults(true)

        try {
            currentConfig.save(file)
            logAddedPaths(reloadResult)
        } catch (e: IOException) {
            plugin.logger.severe("Failed to merge defaults into $fileName: ${e.message}")
        }

        return reloadResult
    }

    /**
     * Загружает данные и подготавливает их к дальнейшему использованию.
     */
    private fun loadDefaults(): YamlConfiguration? {
        val resource = plugin.getResource(fileName) ?: return null

        resource.use { input ->
            InputStreamReader(input, StandardCharsets.UTF_8).use { reader ->
                return YamlConfiguration.loadConfiguration(reader)
            }
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun logAddedPaths(reloadResult: ConfigReloadResult) {
        plugin.logger.info("[Config] ${reloadResult.fileName}: added ${reloadResult.addedEntriesCount} missing entries.")
        reloadResult.addedPaths.forEach { path ->
            plugin.logger.info("[Config]   + $path")
        }
    }

    /**
     * Загружает данные и подготавливает их к дальнейшему использованию.
     */
    private fun loadFields() {
        for (field in this::class.java.declaredFields) {
            val annotation = field.getAnnotation(ConfigPath::class.java) ?: continue

            field.isAccessible = true
            val path = annotation.value

            if (config.contains(path)) {
                try {
                    val value = config.getConfigurationSection(path) ?: config.get(path)
                    field.set(this, value)
                } catch (e: Exception) {
                    plugin.logger.warning("Failed to load ${field.name} from $path")
                    e.printStackTrace()
                }
            }
        }
    }

    /**
     * Сохраняет текущее состояние для последующего использования.
     */
    private fun saveFields() {
        for (field in this::class.java.declaredFields) {
            val annotation = field.getAnnotation(ConfigPath::class.java) ?: continue

            field.isAccessible = true
            val path = annotation.value

            try {
                val valueToSave = field.get(this)
                config.set(path, valueToSave)
            } catch (e: Exception) {
                plugin.logger.warning("Failed to save ${field.name} to $path")
                e.printStackTrace()
            }
        }
    }
}
