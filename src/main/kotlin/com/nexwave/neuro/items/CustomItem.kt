package com.nexwave.neuro.items

import org.bukkit.Material
import org.bukkit.potion.PotionEffectType

data class CustomItem(
    val id: String,
    val material: Material,
    val name: String,
    val modelData: Int,
    val lore: List<String>,
    val pdcKey: String? = null,
    val glow: Boolean = false,
    val effectSettings: ItemEffectSettings?,
    val extraSettings: Map<String, Any> = emptyMap(),
    val customEnchantments: List<String> = emptyList(),
    val enchantments: List<String> = emptyList(),
    val itemFlags: List<String> = emptyList(),
    val itemsadderId: String? = null,
    val texture: String? = null
)

data class ItemEffectSettings(
    val effectType: PotionEffectType,
    val duration: Int,
    val amplifier: Int
)
