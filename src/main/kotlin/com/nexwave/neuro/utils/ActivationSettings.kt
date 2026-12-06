package com.nexwave.neuro.utils

import com.nexwave.neuro.items.ItemManager
import java.util.UUID

/**
 * Содержит логику, связанную с модулем вспомогательной логики.
 */
object ActivationSettings {

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun get(itemId: String, key: String, default: Int): Int {
        val raw = ItemManager.getItemById(itemId)?.extraSettings?.get(key) ?: return default
        return when (raw) {
            is Number -> raw.toInt()
            is String -> raw.toIntOrNull() ?: default
            else      -> default
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun tapKey(uuid: UUID, itemId: String): String = "$uuid:$itemId"
}
