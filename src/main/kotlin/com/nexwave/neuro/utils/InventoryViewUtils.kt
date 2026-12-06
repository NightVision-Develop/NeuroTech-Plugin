package com.nexwave.neuro.utils

import org.bukkit.event.inventory.InventoryType

fun InventoryType.isPlayerInventoryView(): Boolean {
    return this == InventoryType.CRAFTING || this == InventoryType.PLAYER
}
