package com.nexwave.neuro.armor

import com.nexwave.neuro.items.ItemManager
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack

/**
 * Содержит логику, связанную с модулем брони.
 */
object ArmorInventoryHelper {
    private val standaloneSetBases = setOf("scarlet", "carbon")
    private val uniqueElytraIds = setOf("elytra_infinity", "elytra_shtoorm")

    /**
     * Содержит логику, связанную с модулем брони.
     */
    enum class ArmorSlot {
        HELMET,
        CHESTPLATE,
        LEGGINGS,
        BOOTS
    }

    /**
     * Содержит логику, связанную с модулем брони.
     */
    data class EquipResult(
        val previousArmor: ItemStack?,
        val sourceRemainder: ItemStack?
    )

    /**
     * Содержит логику, связанную с модулем брони.
     */
    data class CursorEquipResult(
        val previousArmor: ItemStack?,
        val newCursor: ItemStack?
    )

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isEmpty(item: ItemStack?): Boolean {
        return item == null || item.type == Material.AIR
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getArmorItem(player: Player, slot: ArmorSlot): ItemStack? {
        return when (slot) {
            ArmorSlot.HELMET -> player.inventory.helmet
            ArmorSlot.CHESTPLATE -> player.inventory.chestplate
            ArmorSlot.LEGGINGS -> player.inventory.leggings
            ArmorSlot.BOOTS -> player.inventory.boots
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun setArmorItem(player: Player, slot: ArmorSlot, item: ItemStack?) {
        val copy = item?.clone()?.takeIf { !isEmpty(it) }
        when (slot) {
            ArmorSlot.HELMET -> player.inventory.helmet = copy
            ArmorSlot.CHESTPLATE -> player.inventory.chestplate = copy
            ArmorSlot.LEGGINGS -> player.inventory.leggings = copy
            ArmorSlot.BOOTS -> player.inventory.boots = copy
        }
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isArmorSlotEmpty(player: Player, slot: ArmorSlot): Boolean {
        return isEmpty(getArmorItem(player, slot))
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isUniqueElytra(item: ItemStack?): Boolean {
        return getCustomId(item) in uniqueElytraIds
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getLinkedChestIdForCurrentHelmet(player: Player): String? {
        val helmetId = getCustomId(player.inventory.helmet) ?: return null
        val handler = ArmorRegistry.getArmor(helmetId) ?: return null
        val base = when {
            helmetId.endsWith("_neirovisor") -> helmetId.removeSuffix("_neirovisor")
            helmetId.endsWith("_helmet") -> helmetId.removeSuffix("_helmet")
            else -> return null
        }
        if (base in standaloneSetBases) return null
        return handler.chestplateId
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isVisibleLinkedChestForCurrentHelmet(player: Player, item: ItemStack? = player.inventory.chestplate): Boolean {
        val linkedChestId = getLinkedChestIdForCurrentHelmet(player) ?: return false
        return getCustomId(item) == linkedChestId
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isManagedUniqueElytra(player: Player, item: ItemStack? = player.inventory.chestplate): Boolean {
        return isUniqueElytra(item) && getLinkedChestIdForCurrentHelmet(player) != null
    }

    /**
     * Создает и настраивает объект для дальнейшего использования.
     */
    fun createLinkedChestForCurrentHelmet(player: Player): ItemStack? {
        val linkedChestId = getLinkedChestIdForCurrentHelmet(player) ?: return null
        val definition = ItemManager.getItemById(linkedChestId) ?: return null
        return ItemManager.createItemStack(definition)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun equipOneFromHand(player: Player, hand: EquipmentSlot, slot: ArmorSlot): EquipResult? {
        val sourceItem = when (hand) {
            EquipmentSlot.OFF_HAND -> player.inventory.itemInOffHand
            else -> player.inventory.itemInMainHand
        }
        if (isEmpty(sourceItem)) return null

        val result = equipOne(player, slot, sourceItem)
        val replacement = result.sourceRemainder

        when (hand) {
            EquipmentSlot.OFF_HAND -> player.inventory.setItemInOffHand(replacement ?: result.previousArmor ?: ItemStack(Material.AIR))
            else -> player.inventory.setItemInMainHand(replacement ?: result.previousArmor ?: ItemStack(Material.AIR))
        }

        if (replacement != null && result.previousArmor != null) {
            giveBack(player, result.previousArmor)
        }

        return result
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun equipUniqueElytraFromHand(player: Player, hand: EquipmentSlot): EquipResult? {
        val sourceItem = when (hand) {
            EquipmentSlot.OFF_HAND -> player.inventory.itemInOffHand
            else -> player.inventory.itemInMainHand
        }
        if (!isUniqueElytra(sourceItem) || !isVisibleLinkedChestForCurrentHelmet(player)) {
            return equipOneFromHand(player, hand, ArmorSlot.CHESTPLATE)
        }

        val previousChestplate = player.inventory.chestplate?.clone()?.takeIf { !isEmpty(it) }
        val equipped = sourceItem.clone().apply { amount = 1 }
        val remainder = if (sourceItem.amount > 1) {
            sourceItem.clone().apply { amount = sourceItem.amount - 1 }
        } else {
            null
        }

        player.inventory.chestplate = equipped
        when (hand) {
            EquipmentSlot.OFF_HAND -> player.inventory.setItemInOffHand(remainder ?: ItemStack(Material.AIR))
            else -> player.inventory.setItemInMainHand(remainder ?: ItemStack(Material.AIR))
        }

        return EquipResult(previousChestplate, remainder)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun equipOneFromInventorySlot(player: Player, sourceSlot: Int, slot: ArmorSlot): EquipResult? {
        val sourceItem = player.inventory.getItem(sourceSlot)
        if (isEmpty(sourceItem)) return null
        val source = sourceItem ?: return null

        val result = equipOne(player, slot, source)
        if (result.sourceRemainder != null) {
            player.inventory.setItem(sourceSlot, result.sourceRemainder)
            if (result.previousArmor != null) {
                giveBack(player, result.previousArmor)
            }
        } else {
            player.inventory.setItem(sourceSlot, result.previousArmor)
        }

        return result
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun equipUniqueElytraFromInventorySlot(player: Player, sourceSlot: Int): EquipResult? {
        val sourceItem = player.inventory.getItem(sourceSlot)
        if (isEmpty(sourceItem)) return null
        val source = sourceItem ?: return null
        if (!isUniqueElytra(source) || !isVisibleLinkedChestForCurrentHelmet(player)) {
            return equipOneFromInventorySlot(player, sourceSlot, ArmorSlot.CHESTPLATE)
        }

        val previousChestplate = player.inventory.chestplate?.clone()?.takeIf { !isEmpty(it) }
        val equipped = source.clone().apply { amount = 1 }
        val remainder = if (source.amount > 1) {
            source.clone().apply { amount = source.amount - 1 }
        } else {
            null
        }

        player.inventory.chestplate = equipped
        player.inventory.setItem(sourceSlot, remainder)
        return EquipResult(previousChestplate, remainder)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun equipOneFromCursor(player: Player, cursor: ItemStack?, slot: ArmorSlot): CursorEquipResult? {
        if (isEmpty(cursor)) return null
        val source = cursor ?: return null

        val result = equipOne(player, slot, source)
        val newCursor = result.sourceRemainder ?: result.previousArmor
        if (result.sourceRemainder != null && result.previousArmor != null) {
            giveBack(player, result.previousArmor)
        }

        return CursorEquipResult(result.previousArmor, newCursor)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun equipUniqueElytraFromCursor(player: Player, cursor: ItemStack?): CursorEquipResult? {
        if (isEmpty(cursor)) return null
        val source = cursor ?: return null
        if (!isUniqueElytra(source) || !isVisibleLinkedChestForCurrentHelmet(player)) {
            return equipOneFromCursor(player, cursor, ArmorSlot.CHESTPLATE)
        }

        val previousChestplate = player.inventory.chestplate?.clone()?.takeIf { !isEmpty(it) }
        val equipped = source.clone().apply { amount = 1 }
        val newCursor = if (source.amount > 1) {
            source.clone().apply { amount = source.amount - 1 }
        } else {
            null
        }

        player.inventory.chestplate = equipped
        return CursorEquipResult(previousChestplate, newCursor)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun restoreManagedUniqueElytraToCursor(player: Player): CursorEquipResult? {
        val currentChestplate = player.inventory.chestplate?.clone()?.takeIf { isManagedUniqueElytra(player, it) } ?: return null
        player.inventory.chestplate = createLinkedChestForCurrentHelmet(player)
        return CursorEquipResult(currentChestplate, currentChestplate)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun restoreManagedUniqueElytraToInventory(player: Player): Boolean {
        val currentChestplate = player.inventory.chestplate?.clone()?.takeIf { isManagedUniqueElytra(player, it) } ?: return false
        val leftovers = player.inventory.addItem(currentChestplate)
        if (leftovers.isNotEmpty()) return false
        player.inventory.chestplate = createLinkedChestForCurrentHelmet(player)
        return true
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun restoreManagedUniqueElytraToHotbar(player: Player, hotbarSlot: Int): Boolean {
        val hotbarItem = player.inventory.getItem(hotbarSlot)
        if (!isEmpty(hotbarItem)) return false

        val currentChestplate = player.inventory.chestplate?.clone()?.takeIf { isManagedUniqueElytra(player, it) } ?: return false
        player.inventory.chestplate = createLinkedChestForCurrentHelmet(player)
        player.inventory.setItem(hotbarSlot, currentChestplate)
        return true
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun wouldLinkedSlotsBeFree(player: Player, replacingHelmetId: String?): Boolean {
        val replacingHandler = replacingHelmetId?.let { ArmorRegistry.getArmor(it) }
        return listOf(ArmorSlot.CHESTPLATE, ArmorSlot.LEGGINGS, ArmorSlot.BOOTS).none { slot ->
            val current = getArmorItem(player, slot)
            if (isEmpty(current) || (slot == ArmorSlot.CHESTPLATE && isUniqueElytra(current))) {
                false
            } else {
                replacingHandler == null || !isLinkedPart(replacingHandler, slot, current)
            }
        }
    }

    fun hasConflictingLinkedArmor(player: Player, handler: ArmorHandler): Boolean {
        return listOf(ArmorSlot.CHESTPLATE, ArmorSlot.LEGGINGS, ArmorSlot.BOOTS).any { slot ->
            val current = getArmorItem(player, slot)
            if (isEmpty(current) || isLinkedPart(handler, slot, current)) {
                false
            } else {
                slot != ArmorSlot.CHESTPLATE || !isUniqueElytra(current)
            }
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun clearLinkedPart(player: Player, slot: ArmorSlot, expectedCustomId: String) {
        val current = getArmorItem(player, slot)
        if (getCustomId(current) != expectedCustomId) return
        setArmorItem(player, slot, null)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isLinkedPart(handler: ArmorHandler, slot: ArmorSlot, item: ItemStack?): Boolean {
        val expectedId = when (slot) {
            ArmorSlot.HELMET -> handler.id
            ArmorSlot.CHESTPLATE -> handler.chestplateId
            ArmorSlot.LEGGINGS -> handler.leggingsId
            ArmorSlot.BOOTS -> handler.bootsId
        }
        return getCustomId(item) == expectedId
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun equipOne(player: Player, slot: ArmorSlot, sourceItem: ItemStack): EquipResult {
        val equipped = sourceItem.clone().apply { amount = 1 }
        val previous = getArmorItem(player, slot)?.clone()?.takeIf { !isEmpty(it) }
        val remainder = if (sourceItem.amount > 1) {
            sourceItem.clone().apply { amount = sourceItem.amount - 1 }
        } else {
            null
        }

        setArmorItem(player, slot, equipped)
        return EquipResult(previous, remainder)
    }

    /**
     * Выдает целевой объект и сообщает о результате операции.
     */
    private fun giveBack(player: Player, item: ItemStack) {
        val leftover = player.inventory.addItem(item.clone())
        leftover.values.forEach { player.world.dropItemNaturally(player.location, it) }
    }

    private fun getCustomId(item: ItemStack?): String? {
        return ItemManager.resolveCustomItemId(item)
    }
}
