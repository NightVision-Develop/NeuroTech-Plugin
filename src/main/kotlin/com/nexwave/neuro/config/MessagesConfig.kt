package com.nexwave.neuro.config

import com.nexwave.neuro.config.framework.BaseConfiguration
import com.nexwave.neuro.utils.colorize
import org.bukkit.plugin.java.JavaPlugin

/**
 * Предоставляет типизированный доступ к настройкам модуля конфигурации.
 */
class MessagesConfig(plugin: JavaPlugin) : BaseConfiguration(plugin, "messages.yml") {

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getMessage(path: String, placeholders: Map<String, String> = emptyMap()): String {
        return resolveMessage(path, placeholders).colorize()
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveMessage(path: String, placeholders: Map<String, String>): String {
        var message = config.getString(path, "") ?: ""

        for ((key, value) in placeholders) {
            message = message.replace("{$key}", value)
        }

        return message
    }
}
