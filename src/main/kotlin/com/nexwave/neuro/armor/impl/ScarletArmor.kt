package com.nexwave.neuro.armor.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.armor.ArmorHandler
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.util.UUID

/**
 * Содержит логику, связанную с модулем брони.
 */
class ScarletArmor(id: String) : ArmorHandler(id) {

    private val fullSetActive = mutableSetOf<UUID>()

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onEquip(player: Player) {}

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onUnequip(player: Player) {
        removeEffects(player)
        removeModifiers(player)
        fullSetActive.remove(player.uniqueId)
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onTick(player: Player, tick: Long) {
        val uuid = player.uniqueId
        if (isFullSetWorn(player)) {
            if (!fullSetActive.contains(uuid)) {
                fullSetActive.add(uuid)
                applyModifiers(player)
            }

            applyEffects(player)
        } else {
            if (fullSetActive.contains(uuid)) {
                fullSetActive.remove(uuid)
                removeModifiers(player)
                removeEffects(player)
            }
        }
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    override fun applyModifiers(player: Player) {}

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    override fun removeModifiers(player: Player) {}

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    override fun cleanupPlayer(uuid: UUID) {
        fullSetActive.remove(uuid)
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyEffects(player: Player) {
        applyPassiveEffect(player, PotionEffectType.INCREASE_DAMAGE, 60, 0)   
        applyPassiveEffect(player, PotionEffectType.SPEED, 60, 0)             
        applyPassiveEffect(player, PotionEffectType.DAMAGE_RESISTANCE, 60, 0) 
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun removeEffects(player: Player) {
        removePassiveEffectIfLevel(player, PotionEffectType.INCREASE_DAMAGE, 0)
        removePassiveEffectIfLevel(player, PotionEffectType.SPEED, 0)
        removePassiveEffectIfLevel(player, PotionEffectType.DAMAGE_RESISTANCE, 0)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isFullSetWorn(player: Player): Boolean {
        val base = baseId() ?: return false
        return hasId(player.inventory.chestplate, "${base}_chestplate") &&
                hasId(player.inventory.leggings, "${base}_leggings") &&
                hasId(player.inventory.boots, "${base}_boots")
    }

    /**
     * Проверяет наличие состояния или свойства, важного для текущей логики.
     */
    private fun hasId(item: ItemStack?, expectedId: String): Boolean {
        val meta = item?.itemMeta ?: return false
        return meta.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) == expectedId
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun baseId(): String? {
        return when {
            id.endsWith("_neirovisor") -> id.removeSuffix("_neirovisor")
            id.endsWith("_helmet") -> id.removeSuffix("_helmet")
            else -> null
        }
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyPassiveEffect(player: Player, type: PotionEffectType, durationTicks: Int, amplifier: Int) {
        val current = player.getPotionEffect(type)
        if (current == null) {
            player.addPotionEffect(PotionEffect(type, durationTicks, amplifier, false, false), true)
            return
        }
        if (current.amplifier < amplifier) {
            player.addPotionEffect(PotionEffect(type, durationTicks, amplifier, false, false), true)
            return
        }
        if (current.amplifier == amplifier && current.duration < durationTicks / 2) {
            player.addPotionEffect(PotionEffect(type, durationTicks, amplifier, false, false), true)
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun removePassiveEffectIfLevel(player: Player, type: PotionEffectType, amplifier: Int) {
        val current = player.getPotionEffect(type) ?: return
        if (current.amplifier == amplifier) {
            player.removePotionEffect(type)
        }
    }
}
