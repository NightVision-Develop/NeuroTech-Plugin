package com.nexwave.neuro.armor

import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.UniqueItemRegionGuard
import org.bukkit.Bukkit

/**
 * Выполняет периодическую обработку, связанную с модулем брони.
 */
class ArmorTask : Runnable {
    private val standaloneSetBases = setOf("scarlet", "carbon")

    /**
     * Запускает основной цикл обработки, за который отвечает текущий компонент.
     */
    override fun run() {
        val currentTime = System.currentTimeMillis()

        for (player in Bukkit.getOnlinePlayers()) {
            val helmet = player.inventory.helmet
            if (helmet == null || helmet.type == org.bukkit.Material.AIR) {
                removeLinkedNeurovisorParts(player)
                continue
            }
            // Только чтение id — никаких записей meta из фонового таска.
            val armorId = ItemManager.resolveCustomItemId(helmet)
            if (armorId == null) {
                removeLinkedNeurovisorParts(player)
                continue
            }

            if (UniqueItemRegionGuard.isUseBlocked(player, helmet)) {
                ArmorRegistry.getArmor(armorId)?.removeModifiers(player)
                continue
            }

            cleanupArmorParts(player, armorId)
            VirtualArmorDurability.syncPlayerArmor(player)

            val handler = ArmorRegistry.getArmor(armorId) ?: continue

            if (isLinkedSetBaseForHelmet(armorId) &&
                ArmorInventoryHelper.hasConflictingLinkedArmor(player, handler)
            ) {
                handler.removeModifiers(player)
                handler.cleanupPlayer(player.uniqueId)
                val rejectedHelmet = helmet.clone()
                player.inventory.helmet = null
                val leftovers = player.inventory.addItem(rejectedHelmet)
                leftovers.values.forEach { player.world.dropItemNaturally(player.location, it) }
                player.updateInventory()
                continue
            }

            if (isLinkedSetBaseForHelmet(armorId) &&
                !ArmorInventoryHelper.hasConflictingLinkedArmor(player, handler) &&
                !handler.hasCompleteLinkedSet(player)
            ) {
                handler.ensureLinkedParts(player)
            }

            if (ArmorRegistry.isArmorDisabled(player.uniqueId)) {

                handler.removeModifiers(player)
                continue
            }

            handler.applyModifiers(player)
            handler.onTick(player, currentTime)
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun cleanupArmorParts(player: org.bukkit.entity.Player, helmetId: String) {
        if (ArmorRegistry.getArmor(helmetId) == null) {
            removeLinkedNeurovisorParts(player)
            return
        }
        val base = when {
            helmetId.endsWith("_neirovisor") -> helmetId.removeSuffix("_neirovisor")
            helmetId.endsWith("_helmet") -> helmetId.removeSuffix("_helmet")
            else -> null
        }
        if (base == null) {
            removeLinkedNeurovisorParts(player)
            return
        }
        if (!isLinkedSetBase(base)) {

            return
        }
        val expectedChest = "${base}_chestplate"
        val expectedLegs = "${base}_leggings"
        val expectedBoots = "${base}_boots"

        val inv = player.inventory
        if (shouldRemovePart(inv.chestplate, expectedChest)) inv.chestplate = null
        if (shouldRemovePart(inv.leggings, expectedLegs)) inv.leggings = null
        if (shouldRemovePart(inv.boots, expectedBoots)) inv.boots = null
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun removeLinkedNeurovisorParts(player: org.bukkit.entity.Player) {
        val inv = player.inventory
        if (isLinkedNeuroArmorPart(inv.chestplate)) inv.chestplate = null
        if (isLinkedNeuroArmorPart(inv.leggings)) inv.leggings = null
        if (isLinkedNeuroArmorPart(inv.boots)) inv.boots = null
    }

    /**
     * Определяет, должен ли модуль выполнить дополнительное действие.
     */
    private fun shouldRemovePart(item: org.bukkit.inventory.ItemStack?, expectedId: String): Boolean {
        if (!isLinkedNeuroArmorPart(item)) return false
        val id = getArmorId(item) ?: return false
        return id != expectedId
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isLinkedNeuroArmorPart(item: org.bukkit.inventory.ItemStack?): Boolean {
        if (item == null || !item.hasItemMeta()) return false
        val id = getArmorId(item) ?: return false
        return isLinkedPartId(id)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getArmorId(item: org.bukkit.inventory.ItemStack?): String? {
        return ItemManager.resolveCustomItemId(item)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isLinkedPartId(id: String): Boolean {
        val base = when {
            id.endsWith("_chestplate") -> id.removeSuffix("_chestplate")
            id.endsWith("_leggings") -> id.removeSuffix("_leggings")
            id.endsWith("_boots") -> id.removeSuffix("_boots")
            else -> return false
        }
        return isLinkedSetBase(base)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isLinkedSetBase(base: String): Boolean {
        if (base in standaloneSetBases) return false
        return ArmorRegistry.getArmor("${base}_neirovisor") != null
    }

    private fun isLinkedSetBaseForHelmet(helmetId: String): Boolean {
        val base = when {
            helmetId.endsWith("_neirovisor") -> helmetId.removeSuffix("_neirovisor")
            helmetId.endsWith("_helmet") -> helmetId.removeSuffix("_helmet")
            else -> return false
        }
        return isLinkedSetBase(base)
    }
}
