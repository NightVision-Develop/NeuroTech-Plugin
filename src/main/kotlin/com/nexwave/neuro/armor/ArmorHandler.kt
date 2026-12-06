package com.nexwave.neuro.armor

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.combat.PvpStateProvider
import com.nexwave.neuro.hud.ArmorDurabilityHud
import com.nexwave.neuro.items.ItemManager
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.inventory.ItemStack
import java.util.UUID

/**
 * Обрабатывает профильный сценарий, связанный с модулем брони.
 */
abstract class ArmorHandler(val id: String) {

    open val chestplateId: String
        get() = when {
            id.endsWith("_neirovisor") -> id.removeSuffix("_neirovisor") + "_chestplate"
            id.endsWith("_helmet") -> id.removeSuffix("_helmet") + "_chestplate"
            else -> id.replace("neirovisor", "chestplate")
        }

    open val leggingsId: String
        get() = when {
            id.endsWith("_neirovisor") -> id.removeSuffix("_neirovisor") + "_leggings"
            id.endsWith("_helmet") -> id.removeSuffix("_helmet") + "_leggings"
            else -> id.replace("neirovisor", "leggings")
        }

    open val bootsId: String
        get() = when {
            id.endsWith("_neirovisor") -> id.removeSuffix("_neirovisor") + "_boots"
            id.endsWith("_helmet") -> id.removeSuffix("_helmet") + "_boots"
            else -> id.replace("neirovisor", "boots")
        }

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onEquip(player: Player) {
        ensureLinkedParts(player)
        val armorName = NeuroTech.instance.ruConfig.getNeirovisorName(id)
        player.sendMessage(
            NeuroTech.instance.messagesConfig.getMessage(
                "armor.equip",
                mapOf("armor_id" to armorName)
            )
        )
    }

    /**
     * Добивает недостающие части сета без сообщения (для ПКМ/фонового таска).
     */
    open fun ensureLinkedParts(player: Player): Boolean {
        val chest = ItemManager.getItemById(chestplateId)?.let { ItemManager.createItemStack(it) }
        val legs = ItemManager.getItemById(leggingsId)?.let { ItemManager.createItemStack(it) }
        val boots = ItemManager.getItemById(bootsId)?.let { ItemManager.createItemStack(it) }

        var added = false
        fun equipMissingPart(slot: ArmorInventoryHelper.ArmorSlot, item: ItemStack?) {
            if (item == null) return
            val current = ArmorInventoryHelper.getArmorItem(player, slot)
            if (ArmorInventoryHelper.isLinkedPart(this, slot, current)) return
            if (!ArmorInventoryHelper.isEmpty(current)) return
            ArmorInventoryHelper.setArmorItem(player, slot, item)
            added = true
        }

        equipMissingPart(ArmorInventoryHelper.ArmorSlot.CHESTPLATE, chest)
        equipMissingPart(ArmorInventoryHelper.ArmorSlot.LEGGINGS, legs)
        equipMissingPart(ArmorInventoryHelper.ArmorSlot.BOOTS, boots)
        return added
    }

    fun hasCompleteLinkedSet(player: Player): Boolean {
        return listOf(
            ArmorInventoryHelper.ArmorSlot.CHESTPLATE,
            ArmorInventoryHelper.ArmorSlot.LEGGINGS,
            ArmorInventoryHelper.ArmorSlot.BOOTS
        ).all { slot ->
            ArmorInventoryHelper.isLinkedPart(this, slot, ArmorInventoryHelper.getArmorItem(player, slot))
        }
    }

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onUnequip(player: Player) {
        ArmorInventoryHelper.clearLinkedPart(player, ArmorInventoryHelper.ArmorSlot.CHESTPLATE, chestplateId)
        ArmorInventoryHelper.clearLinkedPart(player, ArmorInventoryHelper.ArmorSlot.LEGGINGS, leggingsId)
        ArmorInventoryHelper.clearLinkedPart(player, ArmorInventoryHelper.ArmorSlot.BOOTS, bootsId)

        ArmorDurabilityHud.syncAfterArmorChange(player)
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("armor.unequip"))
    }

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onTick(player: Player, tick: Long) {}

    /**
     * Обрабатывает основной сценарий обработчика и применяет нужный эффект.
     */
    open fun onEvent(event: Event) {}

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    open fun applyModifiers(player: Player) {}

    /**
     * Инкапсулирует отдельный шаг применения эффекта или обработчика.
     */
    open fun removeModifiers(player: Player) {}

    /**
     * Инкапсулирует отдельный шаг применения эффекта или обработчика.
     */
    open fun cleanupPlayer(uuid: UUID) {}

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    protected fun getSettings(): Map<String, Any>? = ItemManager.getItemById(id)?.extraSettings

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    protected fun getDouble(key: String, default: Double): Double {
        val value = getSettings()?.get(key)
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull() ?: default
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    protected fun getInt(key: String, default: Int): Int {
        val value = getSettings()?.get(key)
        return when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull() ?: default
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    protected fun getBoolean(key: String, default: Boolean): Boolean {
        return (getSettings()?.get(key) as? Boolean) ?: default
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    protected fun getString(key: String, default: String): String {
        return (getSettings()?.get(key) as? String) ?: default
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    protected fun isInCombat(player: Player): Boolean {
        return PvpStateProvider.isInPvp(player)
    }
}
