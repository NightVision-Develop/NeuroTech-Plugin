package com.nexwave.neuro.combat

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.items.CustomItem
import com.nexwave.neuro.items.ItemManager
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import java.util.UUID

/**
 * Описывает набор типов, используемых в модуле боевой системы.
 */
enum class WeaponType {
    NONE,
    MELEE,
    RANGED
}

/**
 * Координирует состояние и операции, связанные с модулем боевой системы.
 */
object WeaponSwapManager {

    private val cooldowns = mutableMapOf<UUID, MutableMap<WeaponType, Long>>()
    private val lastMessageTime = mutableMapOf<UUID, Long>()

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    @Suppress("UNUSED_PARAMETER")
    fun onWeaponSwitch(player: Player, oldItem: ItemStack?, newItem: ItemStack?) {

    }

    /**
     * Проверяет, допустимо ли действие в текущем контексте.
     */
    fun canUse(player: Player, item: ItemStack?): Boolean {
        val cfg = NeuroTech.instance.combatConfig
        if (!cfg.weaponSwapEnabled) return true

        val type = getWeaponType(item)
        if (type == WeaponType.NONE) return true

        val playerCooldowns = cooldowns[player.uniqueId] ?: return true
        val expire = playerCooldowns[type] ?: return true
        val now = System.currentTimeMillis()

        if (now >= expire) return true

        val lastMsg = lastMessageTime[player.uniqueId] ?: 0L
        if (now - lastMsg >= 1500L) {
            lastMessageTime[player.uniqueId] = now
            val timeLeft = (expire - now) / 1000.0
            val timeStr = String.format("%.1f", timeLeft)
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("combat.weapon_swap_cooldown", mapOf("time" to timeStr)))
        }
        return false
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    fun onAbilityUsed(player: Player, item: ItemStack?) {
        val cfg = NeuroTech.instance.combatConfig
        if (!cfg.weaponSwapEnabled) return
        val usedType = getWeaponType(item)
        if (usedType == WeaponType.NONE) return
        val playerCooldowns = cooldowns.getOrPut(player.uniqueId) { mutableMapOf() }
        for (targetType in listOf(WeaponType.MELEE, WeaponType.RANGED)) {
            val cd = when {
                usedType == WeaponType.MELEE  && targetType == WeaponType.MELEE   -> cfg.meleeToMelee
                usedType == WeaponType.RANGED && targetType == WeaponType.RANGED  -> cfg.rangedToRanged
                usedType == WeaponType.MELEE  && targetType == WeaponType.RANGED  -> cfg.meleeToRanged
                usedType == WeaponType.RANGED && targetType == WeaponType.MELEE   -> cfg.rangedToMelee
                else -> 0.0
            }
            if (cd > 0) {
                playerCooldowns[targetType] = System.currentTimeMillis() + (cd * 1000.0).toLong()
            }
        }
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun cleanup(uuid: UUID) {
        cooldowns.remove(uuid)
        lastMessageTime.remove(uuid)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getWeaponType(item: ItemStack?): WeaponType {
        if (item == null) return WeaponType.NONE
        if (item.type.isAir) return WeaponType.NONE

        val meta = item.itemMeta
        if (meta != null) {
            val customId = meta.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
            if (customId != null) {
                val customItem = ItemManager.getItemById(customId)
                if (customItem != null && isWeaponSwapExempt(customItem)) {
                    return WeaponType.NONE
                }
                val weaponType = (customItem?.extraSettings?.get("weapon-type") as? String)?.lowercase()
                if (weaponType == "melee") return WeaponType.MELEE
                if (weaponType == "ranged") return WeaponType.RANGED

                return WeaponType.NONE
            }
        }

        return WeaponType.NONE
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isWeaponSwapExempt(customItem: CustomItem): Boolean {
        val raw = customItem.extraSettings["weapon-swap-exempt"] ?: return false
        return when (raw) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> {
                raw.equals("true", ignoreCase = true) ||
                    raw.equals("yes", ignoreCase = true) ||
                    raw == "1"
            }
            else -> false
        }
    }
}
