package com.nexwave.neuro.items

import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ItemMeta

class ItemBuilder(material: Material) {
    private val item: ItemStack = ItemStack(material)
    private val meta: ItemMeta? = item.itemMeta

    fun name(name: String): ItemBuilder {
        meta?.let { ItemTextComponents.setName(it, name) }
        return this
    }

    fun lore(vararg lore: String): ItemBuilder {
        meta?.let { ItemTextComponents.setLore(it, lore.toList()) }
        return this
    }

    fun modelData(data: Int): ItemBuilder {
        meta?.setCustomModelData(data)
        return this
    }

    fun build(): ItemStack {
        item.itemMeta = meta
        return item
    }
}