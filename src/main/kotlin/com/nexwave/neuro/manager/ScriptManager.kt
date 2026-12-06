package com.nexwave.neuro.manager

import com.nexwave.neuro.NeuroTech
import org.bukkit.entity.Player
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.ItemStack
import javax.script.ScriptEngine
import javax.script.ScriptEngineManager
import javax.script.ScriptException

/**
 * Координирует состояние и операции, связанные с модулем внутренних менеджеров.
 */
object ScriptManager {

    private var engine: ScriptEngine? = null
    private var isAvailable = false
    private var initialized = false

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    fun reload() {
        engine = null
        isAvailable = false
        initialized = false
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun init() {
        if (initialized) return

        if (!NeuroTech.instance.codeConfig.enableScripts) {
            initialized = true
            return
        }

        try {
            val manager = ScriptEngineManager()
            engine = manager.getEngineByName("nashorn")

            if (engine == null) {
                engine = manager.getEngineByName("js")
            }
            if (engine != null) {
                isAvailable = true
                NeuroTech.instance.logger.info("ScriptEngine успешно инициализирован.")
            } else {
                NeuroTech.instance.logger.warning("ScriptEngine (Nashorn/JS) не найден! Скрипты в code.yml НЕ будут работать.")
                NeuroTech.instance.logger.warning("Если вам не нужны скрипты, вы можете отключить их в code.yml (enable-scripts: false) или установите библиотеку JS движка.")
            }
        } catch (e: Exception) {
            NeuroTech.instance.logger.severe("Не удалось инициализировать ScriptEngine: ${e.message}")
        }

        initialized = true
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun executeInteractScript(event: PlayerInteractEvent, player: Player, item: ItemStack) {
        if (!initialized) init()

        if (!NeuroTech.instance.codeConfig.enableScripts) return
        if (!isAvailable || engine == null) return

        val script = NeuroTech.instance.codeConfig.interactScript
        if (script.isBlank()) return

        try {
            engine!!.put("event", event)
            engine!!.put("player", player)
            engine!!.put("item", item)
            engine!!.put("action", event.action.toString())
            engine!!.put("plugin", NeuroTech.instance)

            engine!!.eval(script)
        } catch (e: ScriptException) {
            NeuroTech.instance.logger.severe("Ошибка выполнения скрипта code_onInteract: ${e.message}")
            e.printStackTrace()
        } catch (e: Exception) {
            NeuroTech.instance.logger.severe("Неожиданная ошибка в скрипте: ${e.message}")
            e.printStackTrace()
        }
    }
}
