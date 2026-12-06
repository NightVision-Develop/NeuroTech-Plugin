package com.nexwave.neuro.armor

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.items.ItemManager
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType

/**
 * Содержит логику, связанную с модулем брони.
 */
object VirtualArmorDurability {

    /**
     * Содержит логику, связанную с модулем брони.
     */
    data class HudState(val current: Int, val max: Int)

    private const val FALLBACK_MAX_DURABILITY = 1000

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    fun handleItemDamage(player: Player, item: ItemStack, damage: Int): Boolean {
        if (!isNeuroArmorPiece(item)) return false
        val helmetId = getHelmetId(player) ?: return false
        if (!isVirtualDurabilityEnabled(helmetId)) return false
        applyDamage(player, helmetId, damage, null, applyUnbreaking = true)
        return true
    }

    /**
     * Синхронизирует состояние между игровыми объектами и сервисами.
     */
    fun syncPlayerArmor(player: Player) {
        val helmet = player.inventory.helmet ?: return
        if (!helmet.hasItemMeta()) return
        val meta = helmet.itemMeta ?: return
        val helmetId = meta.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) ?: return
        if (ArmorRegistry.getArmor(helmetId) == null) return
        if (!isVirtualDurabilityEnabled(helmetId)) return
        val durability = meta.persistentDataContainer.get(Keys.VIRTUAL_DURABILITY, PersistentDataType.INTEGER)
            ?: getDefaultMaxDurability()
        if (durability <= 0) {
            ArmorRegistry.getArmor(helmetId)?.onUnequip(player)
            player.inventory.helmet = null
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun collectVirtualDamage(
        player: Player,
        piece: ItemStack,
        damagePerHit: Int,
        virtualDamage: MutableMap<String, Int>
    ): Boolean {
        if (!isNeuroArmorPiece(piece)) return false
        val helmetId = getHelmetId(player) ?: return false
        if (!isVirtualDurabilityEnabled(helmetId)) return false
        virtualDamage[helmetId] = (virtualDamage[helmetId] ?: 0) + damagePerHit
        return true
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    fun applyDamage(player: Player, helmetId: String, amount: Int, event: Any?, applyUnbreaking: Boolean) {
        if (!isVirtualDurabilityEnabled(helmetId)) return
        val helmet = player.inventory.helmet ?: return
        if (!helmet.hasItemMeta()) return
        val meta = helmet.itemMeta ?: return
        val container = meta.persistentDataContainer
        val itemId = container.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) ?: return
        if (itemId != helmetId) return

        val current = container.get(Keys.VIRTUAL_DURABILITY, PersistentDataType.INTEGER) ?: getDefaultMaxDurability()
        val actualDamage = if (applyUnbreaking) {
            val unbreakingLevel = meta.getEnchantLevel(Enchantment.DURABILITY)
            if (unbreakingLevel > 0 && Math.random() < unbreakingLevel.toDouble() / (unbreakingLevel + 1)) 0 else amount
        } else amount

        val newDurability = (current - actualDamage).coerceAtLeast(0)
        val preservedName = if (meta.hasDisplayName()) meta.displayName() else null
        val preservedModel = if (meta.hasCustomModelData()) meta.customModelData else null
        container.set(Keys.VIRTUAL_DURABILITY, PersistentDataType.INTEGER, newDurability)
        if (preservedName != null) meta.displayName(preservedName)
        if (preservedModel != null) meta.setCustomModelData(preservedModel)
        helmet.itemMeta = meta
        player.inventory.helmet = helmet

        if (newDurability <= 0) {
            ArmorRegistry.getArmor(helmetId)?.onUnequip(player)
            player.inventory.helmet = null
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun collectVirtualRepair(
        player: Player,
        item: ItemStack,
        repairAmount: Int,
        virtualRepair: MutableMap<String, Int>
    ): Boolean {
        if (!isNeuroArmorPiece(item)) return false
        val helmetId = getHelmetId(player) ?: return false
        if (!isVirtualDurabilityEnabled(helmetId)) return false
        virtualRepair[helmetId] = (virtualRepair[helmetId] ?: 0) + repairAmount
        return true
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    fun applyRepair(player: Player, helmetId: String, amount: Int): Int {
        if (!isVirtualDurabilityEnabled(helmetId)) return 0
        val helmet = player.inventory.helmet ?: return 0
        if (!helmet.hasItemMeta()) return 0
        val meta = helmet.itemMeta ?: return 0
        val container = meta.persistentDataContainer
        val itemId = container.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) ?: return 0
        if (itemId != helmetId) return 0

        val max = getDefaultMaxDurability()
        val current = container.get(Keys.VIRTUAL_DURABILITY, PersistentDataType.INTEGER) ?: max
        if (current >= max) return 0

        val newDurability = (current + amount).coerceAtMost(max)
        val actualRepaired = newDurability - current
        val preservedName = if (meta.hasDisplayName()) meta.displayName() else null
        val preservedModel = if (meta.hasCustomModelData()) meta.customModelData else null
        container.set(Keys.VIRTUAL_DURABILITY, PersistentDataType.INTEGER, newDurability)
        if (preservedName != null) meta.displayName(preservedName)
        if (preservedModel != null) meta.setCustomModelData(preservedModel)
        helmet.itemMeta = meta
        player.inventory.helmet = helmet
        return actualRepaired
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getHudState(player: Player): HudState? {
        val helmet = player.inventory.helmet ?: return null
        if (!helmet.hasItemMeta()) return null

        val meta = helmet.itemMeta ?: return null
        val container = meta.persistentDataContainer
        val helmetId = container.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) ?: return null
        if (ArmorRegistry.getArmor(helmetId) == null) return null
        if (!isVirtualDurabilityEnabled(helmetId)) return null

        val max = getMaxDurabilityForHelmet(helmetId)
        if (max <= 0) return null

        val current = container.get(Keys.VIRTUAL_DURABILITY, PersistentDataType.INTEGER) ?: max
        return HudState(current.coerceIn(0, max), max)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getMaxDurabilityForHelmet(helmetId: String): Int {
        val raw = ItemManager.getItemById(helmetId)?.extraSettings?.get("virtual-durability")
        return when (raw) {
            is Number -> raw.toInt()
            is String -> raw.toIntOrNull() ?: getDefaultMaxDurability()
            else -> getDefaultMaxDurability()
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getDefaultMaxDurability(): Int {
        return runCatching { NeuroTech.instance.tuningConfig.virtualDurabilityDefault }
            .getOrDefault(FALLBACK_MAX_DURABILITY)
            .coerceAtLeast(1)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isVirtualDurabilityEnabled(helmetId: String): Boolean {
        if (helmetId.startsWith("scarlet_")) return false
        return ArmorRegistry.getArmor(helmetId) != null
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getHelmetId(player: Player): String? {
        val helmet = player.inventory.helmet ?: return null
        if (!helmet.hasItemMeta()) return null
        return helmet.itemMeta!!.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isNeuroArmorPiece(item: ItemStack?): Boolean {
        if (item == null || !item.hasItemMeta()) return false
        val id = item.itemMeta!!.persistentDataContainer
            .get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) ?: return false
        return id.contains("_chestplate") || id.contains("_leggings") || id.contains("_boots")
                || ArmorRegistry.getArmor(id) != null
    }
}
