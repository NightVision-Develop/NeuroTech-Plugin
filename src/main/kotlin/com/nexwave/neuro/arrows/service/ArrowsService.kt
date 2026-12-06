package com.nexwave.neuro.arrows.service

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.arrows.api.ArrowType
import com.nexwave.neuro.items.ItemTextComponents
import org.bukkit.Color
import org.bukkit.inventory.ItemFlag
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.PotionMeta
import org.bukkit.persistence.PersistentDataType

/**
 * Содержит логику, связанную с модулем стрел.
 */
data class ArrowDefinition(
    val id: String,
    val material: Material,
    val name: String,
    val lore: List<String>,
    val modelData: Int,
    val color: Color?
)

/**
 * Инкапсулирует сервисную логику модуля стрел.
 */
object ArrowsService {
    private val definitions = mutableMapOf<String, ArrowDefinition>()
    private val settingsByType = mutableMapOf<ArrowType, ConfigurationSection>()

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    fun reload() {
        definitions.clear()
        settingsByType.clear()

        val arrowsSection = runCatching { NeuroTech.instance.arrowsConfig.arrows }.getOrNull() ?: return
        for (id in arrowsSection.getKeys(false)) {
            val entry = arrowsSection.getConfigurationSection(id) ?: continue
            val type = ArrowType.fromProjectileId(id) ?: continue

            val materialName = entry.getString("material", "TIPPED_ARROW") ?: "TIPPED_ARROW"
            val material = Material.getMaterial(materialName.uppercase()) ?: Material.TIPPED_ARROW
            val name = entry.getString("name", type.projectileId) ?: type.projectileId
            val lore = entry.getStringList("lore")
            val modelData = entry.getInt("model-data", 0)
            val color = entry.getString("color")?.let { parseColor(it) }

            definitions[id.lowercase()] = ArrowDefinition(
                id = id.lowercase(),
                material = material,
                name = name,
                lore = lore,
                modelData = modelData,
                color = color
            )
            settingsByType[type] = entry.getConfigurationSection("settings") ?: entry
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getArrow(id: String): ArrowDefinition? = definitions[id.lowercase()]

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getAllIds(): List<String> = definitions.keys.toList()

    /**
     * Создает и настраивает объект для дальнейшего использования.
     */
    fun createItem(def: ArrowDefinition, amount: Int): ItemStack {
        val item = ItemStack(def.material, amount.coerceAtLeast(1))
        val meta = item.itemMeta
        if (meta is PotionMeta) {
            if (def.material == Material.TIPPED_ARROW) {
                meta.addItemFlags(ItemFlag.HIDE_POTION_EFFECTS)
            }
            ItemTextComponents.setName(meta, def.name)
            if (def.lore.isNotEmpty()) {
                ItemTextComponents.setLore(meta, def.lore)
            }
            if (def.modelData != 0) {
                meta.setCustomModelData(def.modelData)
            }
            if (def.color != null) {
                meta.color = def.color
            }
        } else if (meta != null) {
            if (def.name.isNotBlank()) ItemTextComponents.setName(meta, def.name)
            if (def.lore.isNotEmpty()) ItemTextComponents.setLore(meta, def.lore)
            if (def.modelData != 0) meta.setCustomModelData(def.modelData)
        }

        if (meta != null) {
            meta.persistentDataContainer.set(Keys.CUSTOM_PROJECTILE_ID, PersistentDataType.STRING, def.id)
            item.itemMeta = meta
        }

        return item
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getTypeById(projectileId: String?): ArrowType? = ArrowType.fromProjectileId(projectileId)

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getInt(type: ArrowType, path: String, default: Int): Int {
        return settingsByType[type]?.getInt(path, default) ?: default
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getDouble(type: ArrowType, path: String, default: Double): Double {
        return settingsByType[type]?.getDouble(path, default) ?: default
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getBoolean(type: ArrowType, path: String, default: Boolean): Boolean {
        return settingsByType[type]?.getBoolean(path, default) ?: default
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getString(type: ArrowType, path: String, default: String): String {
        return settingsByType[type]?.getString(path, default) ?: default
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getStringList(type: ArrowType, path: String, default: List<String> = emptyList()): List<String> {
        val section = settingsByType[type] ?: return default
        if (!section.contains(path)) return default
        return section.getStringList(path)
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseColor(hex: String): Color? {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6) return null
        return try {
            Color.fromRGB(clean.toInt(16))
        } catch (_: Exception) {
            null
        }
    }
}
