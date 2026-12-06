package com.nexwave.neuro.pvp.service

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.pvp.api.PvpItemType
import com.nexwave.neuro.items.ItemTextComponents
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.entity.Player
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.PotionMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionData
import org.bukkit.potion.PotionType as BukkitPotionType

data class PvpItemDefinition(
    val id: String,
    val material: Material,
    val name: String,
    val lore: List<String>,
    val modelData: Int,
    val color: Color?,
    val unbreakable: Boolean,
    val enchantments: Map<Enchantment, Int>,
    val itemFlags: List<String>,
    val hideUnbreakable: Boolean,
    val stackable: Boolean
)

object PvpItemsService {
    private val definitions = mutableMapOf<String, PvpItemDefinition>()
    private val settingsByType = mutableMapOf<PvpItemType, ConfigurationSection>()

    fun reload() {
        definitions.clear()
        settingsByType.clear()

        val section = runCatching { NeuroTech.instance.pvpItemsConfig.pvpItems }.getOrNull() ?: return
        for (id in section.getKeys(false)) {
            val entry = section.getConfigurationSection(id) ?: continue
            val type = PvpItemType.fromItemId(id) ?: continue

            val materialName = entry.getString("material", "IRON_NUGGET") ?: "IRON_NUGGET"
            val material = Material.getMaterial(materialName.uppercase()) ?: continue
            val name = entry.getString("name", id) ?: id
            val lore = entry.getStringList("lore")
            val modelData = entry.getInt("model-data", 0)
            val color = entry.getString("color")?.let { parseColor(it) }
            val settings = entry.getConfigurationSection("settings")
            val unbreakable = settings?.getBoolean("unbreakable", false) ?: false
            val hideUnbreakable = settings?.getBoolean("hide-unbreakable", true) ?: true
            val stackable = resolveStackable(entry, settings, material)
            val enchants = parseEnchantments(entry.getStringList("enchantments"))
            val itemFlags = entry.getStringList("item-flags")

            definitions[id.lowercase()] = PvpItemDefinition(
                id = id.lowercase(),
                material = material,
                name = name,
                lore = lore,
                modelData = modelData,
                color = color,
                unbreakable = unbreakable,
                enchantments = enchants,
                itemFlags = itemFlags,
                hideUnbreakable = hideUnbreakable,
                stackable = stackable
            )
            settingsByType[type] = settings ?: entry
        }
    }

    fun getItem(id: String): PvpItemDefinition? = definitions[id.lowercase()]

    fun getAllIds(): List<String> = definitions.keys.toList()

    fun getTypeById(id: String?): PvpItemType? = PvpItemType.fromItemId(id)

    fun createItem(def: PvpItemDefinition, amount: Int = 1): ItemStack {
        val finalAmount = if (def.stackable) amount.coerceAtLeast(1) else 1
        val item = ItemStack(def.material, finalAmount)
        val meta = item.itemMeta ?: return item

        ItemTextComponents.setName(meta, def.name)
        if (def.lore.isNotEmpty()) ItemTextComponents.setLore(meta, def.lore)
        if (def.modelData != 0) meta.setCustomModelData(def.modelData)
        if (def.unbreakable) meta.isUnbreakable = true

        val flags = def.itemFlags.asSequence()
            .mapNotNull { raw ->
                runCatching { ItemFlag.valueOf(raw.trim().uppercase()) }.getOrNull()
            }
            .toMutableSet()
        if (def.unbreakable && def.hideUnbreakable) {
            flags += ItemFlag.HIDE_UNBREAKABLE
        }
        if (flags.isNotEmpty()) {
            meta.addItemFlags(*flags.toTypedArray())
        }

        if (meta is PotionMeta) {
            meta.basePotionData = PotionData(BukkitPotionType.WATER)
            meta.addItemFlags(ItemFlag.HIDE_POTION_EFFECTS)
            if (def.color != null) meta.color = def.color
        }

        meta.persistentDataContainer.set(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING, def.id)

        for ((enchant, level) in def.enchantments) {
            meta.addEnchant(enchant, level, true)
        }
        item.itemMeta = meta
        if (def.stackable) {
            clearUniqueItem(item)
        } else {
            ensureUniqueItem(item)
        }

        return item
    }

    fun createItems(def: PvpItemDefinition, amount: Int = 1): List<ItemStack> {
        val finalAmount = amount.coerceAtLeast(1)
        if (def.stackable) {
            return listOf(createItem(def, finalAmount))
        }
        return List(finalAmount) { createItem(def, 1) }
    }

    fun giveOrDrop(player: Player, item: ItemStack) {
        ItemManager.giveOrDrop(player, item)
    }

    fun giveOrDrop(player: Player, items: Iterable<ItemStack>) {
        items.forEach { giveOrDrop(player, it) }
    }

    fun getInt(type: PvpItemType, path: String, default: Int): Int =
        settingsByType[type]?.getInt(path, default) ?: default

    fun getDouble(type: PvpItemType, path: String, default: Double): Double =
        settingsByType[type]?.getDouble(path, default) ?: default

    fun getBoolean(type: PvpItemType, path: String, default: Boolean): Boolean =
        settingsByType[type]?.getBoolean(path, default) ?: default

    fun getString(type: PvpItemType, path: String, default: String): String =
        settingsByType[type]?.getString(path, default) ?: default

    fun getStringList(type: PvpItemType, path: String, default: List<String> = emptyList()): List<String> {
        val section = settingsByType[type] ?: return default
        if (!section.contains(path)) return default
        return section.getStringList(path)
    }

    private fun parseEnchantments(specs: List<String>): Map<Enchantment, Int> {
        val result = mutableMapOf<Enchantment, Int>()
        for (spec in specs) {
            val parts = spec.split(":")
            if (parts.isEmpty()) continue
            val enchantName = parts[0].trim().uppercase()
            val level = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 1
            val enchant = runCatching { Enchantment.getByName(enchantName) }.getOrNull() ?: continue
            result[enchant] = level
        }
        return result
    }

    private fun parseColor(hex: String): Color? {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6) return null
        return try {
            Color.fromRGB(clean.toInt(16))
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveStackable(
        entry: ConfigurationSection,
        settings: ConfigurationSection?,
        material: Material
    ): Boolean {
        readBooleanSetting(settings, "stackable", "stackble")?.let { return it }
        readBooleanSetting(entry, "stackable", "stackble")?.let { return it }
        return material.maxStackSize > 1
    }

    private fun readBooleanSetting(section: ConfigurationSection?, vararg keys: String): Boolean? {
        if (section == null) return null

        for (key in keys) {
            if (!section.contains(key)) continue
            return when (val raw = section.get(key)) {
                is Boolean -> raw
                is Number -> raw.toInt() != 0
                is String -> when {
                    raw.equals("true", true) || raw == "1" -> true
                    raw.equals("false", true) || raw == "0" -> false
                    else -> null
                }

                else -> null
            }
        }

        return null
    }

    private fun getDefinition(item: ItemStack): PvpItemDefinition? {
        val customId = item.itemMeta?.persistentDataContainer?.get(
            Keys.CUSTOM_ITEM_ID,
            PersistentDataType.STRING
        ) ?: return null
        return getItem(customId)
    }

    private fun ensureUniqueItem(item: ItemStack) {
        val meta = item.itemMeta ?: return
        val def = getDefinition(item) ?: return
        if (def.stackable) return

        meta.persistentDataContainer.set(
            Keys.UNIQUE_ITEM_ID,
            PersistentDataType.STRING,
            java.util.UUID.randomUUID().toString()
        )
        item.itemMeta = meta
        item.amount = 1
    }

    private fun clearUniqueItem(item: ItemStack): Boolean {
        val meta = item.itemMeta ?: return false
        if (!meta.persistentDataContainer.has(Keys.UNIQUE_ITEM_ID, PersistentDataType.STRING)) return false
        meta.persistentDataContainer.remove(Keys.UNIQUE_ITEM_ID)
        item.itemMeta = meta
        return true
    }
}
