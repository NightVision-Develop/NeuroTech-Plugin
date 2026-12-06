package com.nexwave.neuro.armor

import com.nexwave.neuro.armor.impl.AdaptiveArmor
import com.nexwave.neuro.armor.impl.CarbonArmor
import com.nexwave.neuro.armor.impl.DefendArmor
import com.nexwave.neuro.armor.impl.HealthArmor
import com.nexwave.neuro.armor.impl.PowerfulArmor
import com.nexwave.neuro.armor.impl.ScarletArmor
import com.nexwave.neuro.armor.impl.SpeedArmor
import org.bukkit.entity.Player
import java.util.UUID

/**
 * Хранит и выдает зарегистрированные элементы модуля брони.
 */
object ArmorRegistry {

    private val armors = mutableMapOf<String, ArmorHandler>()
    private val disabledPlayers = mutableMapOf<UUID, Long>()

    /**
     * Регистрирует объект или обработчик в инфраструктуре плагина.
     */
    fun register(handler: ArmorHandler) {
        armors[handler.id] = handler
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getArmor(id: String): ArmorHandler? {
        return armors[id]
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun init() {
        register(AdaptiveArmor("adaptive_neirovisor"))
        register(SpeedArmor("speed_neirovisor"))
        register(PowerfulArmor("power_neirovisor"))
        register(DefendArmor("defend_neirovisor"))
        register(HealthArmor("health_neirovisor"))

        register(ScarletArmor("scarlet_helmet"))
        register(ScarletArmor("scarlet_neirovisor"))
        register(CarbonArmor("carbon_helmet"))
        register(CarbonArmor("carbon_neirovisor"))
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun disableArmor(uuid: UUID, durationMillis: Long) {
        val expireTime = System.currentTimeMillis() + durationMillis
        disabledPlayers[uuid] = expireTime
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun cleanupPlayer(uuid: UUID) {
        armors.values.forEach { it.cleanupPlayer(uuid) }
        disabledPlayers.remove(uuid)
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    fun applyModifiersIfWearing(player: Player) {
        val helmet = player.inventory.helmet ?: return
        if (!helmet.hasItemMeta()) return
        val armorId = helmet.itemMeta!!.persistentDataContainer
            .get(com.nexwave.neuro.api.Keys.CUSTOM_ITEM_ID, org.bukkit.persistence.PersistentDataType.STRING) ?: return
        getArmor(armorId)?.applyModifiers(player)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun removeModifiersIfWearing(player: Player) {
        val helmet = player.inventory.helmet ?: return
        if (!helmet.hasItemMeta()) return
        val armorId = helmet.itemMeta!!.persistentDataContainer
            .get(com.nexwave.neuro.api.Keys.CUSTOM_ITEM_ID, org.bukkit.persistence.PersistentDataType.STRING) ?: return
        getArmor(armorId)?.removeModifiers(player)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isArmorDisabled(uuid: UUID): Boolean {
        val expireTime = disabledPlayers[uuid] ?: return false
        if (System.currentTimeMillis() > expireTime) {
            disabledPlayers.remove(uuid)
            return false
        }
        return true
    }
}
