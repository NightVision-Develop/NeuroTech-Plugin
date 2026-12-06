package com.nexwave.neuro.combat

import com.nexwave.neuro.api.Keys
import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

/**
 * Содержит логику, связанную с модулем боевой системы.
 */
object SwapPolicy {
    private const val AUTO_TOTEM_ID = "totem_reboot_auto"
    private const val RESONATOR_ID = "resonator"

    /**
     * Содержит логику, связанную с модулем боевой системы.
     */
    enum class HandRuleViolation(val messagePath: String?) {
        NONE(null),
        OFFHAND_ITEM_NOT_ALLOWED(null),
        RESONATOR_MAIN_HAND_ONLY("weapon.resonator.main_hand_only"),
        RESONATOR_OFFHAND_LOCKED("weapon.resonator.offhand_locked")
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun checkHands(mainHand: ItemStack?, offHand: ItemStack?): HandRuleViolation {
        if (isResonator(offHand)) {
            return HandRuleViolation.RESONATOR_MAIN_HAND_ONLY
        }
        if (isResonator(mainHand) && !isEmpty(offHand)) {
            return HandRuleViolation.RESONATOR_OFFHAND_LOCKED
        }
        return HandRuleViolation.NONE
    }

    /**
     * Проверяет, допустимо ли действие в текущем контексте.
     */
    fun canBePlacedInOffhand(item: ItemStack?): Boolean {
        if (isEmpty(item)) return true
        return isTotem(item) || isEnergyBlock(item)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isAutoTotem(item: ItemStack?): Boolean {
        return getCustomId(item) == AUTO_TOTEM_ID
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isTotem(item: ItemStack?): Boolean {
        if (isEmpty(item)) return false
        val customId = getCustomId(item)
        if (customId != null && customId.startsWith("totem_reboot")) return true
        return item?.type == Material.TOTEM_OF_UNDYING
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isEnergyBlock(item: ItemStack?): Boolean {
        val id = getCustomId(item) ?: return false
        return id.contains("energyblock")
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isResonator(item: ItemStack?): Boolean {
        return getCustomId(item) == RESONATOR_ID
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isEmpty(item: ItemStack?): Boolean {
        return item == null || item.type == Material.AIR
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getCustomId(item: ItemStack?): String? {
        if (item == null || !item.hasItemMeta()) return null
        return item.itemMeta!!.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
    }
}
