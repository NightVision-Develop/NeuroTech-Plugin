package com.nexwave.neuro.projectiles

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.items.ItemTextComponents
import org.bukkit.Color
import org.bukkit.inventory.ItemFlag
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.PotionMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType

/**
 * Содержит логику, связанную с модулем снарядов.
 */
data class ProjectileEffect(
    val type: PotionEffectType,
    val durationSeconds: Int,
    val amplifier: Int
)

/**
 * Содержит логику, связанную с модулем снарядов.
 */
data class ProjectileDefinition(
    val id: String,
    val material: Material,
    val name: String,
    val lore: List<String>,
    val modelData: Int,
    val color: Color?,
    val effects: List<ProjectileEffect>
)

/**
 * Координирует состояние и операции, связанные с модулем снарядов.
 */
object ProjectileManager {

    private val projectiles = mutableMapOf<String, ProjectileDefinition>()

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    fun reload() {
        projectiles.clear()
        val cfg = NeuroTech.instance.projectilesConfig

        val arrows = runCatching { cfg.arrows }.getOrNull()
        if (arrows != null) {
            loadSection(arrows, defaultMaterial = Material.TIPPED_ARROW)
        }

        val potions = runCatching { cfg.potions }.getOrNull()
        if (potions != null) {
            loadSection(potions, defaultMaterial = Material.POTION)
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getProjectile(id: String): ProjectileDefinition? {
        return projectiles[id.lowercase()]
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getAllIds(): List<String> {
        return projectiles.keys.toList()
    }

    /**
     * Создает и настраивает объект для дальнейшего использования.
     */
    fun createItem(def: ProjectileDefinition, amount: Int): ItemStack {
        val item = ItemStack(def.material, amount.coerceAtLeast(1))
        val meta = item.itemMeta
        if (meta is PotionMeta) {
            if (def.material == Material.TIPPED_ARROW) {
                meta.addItemFlags(ItemFlag.HIDE_POTION_EFFECTS)
            }
            if (def.name.isNotBlank()) {
                ItemTextComponents.setName(meta, def.name)
            }
            if (def.lore.isNotEmpty()) {
                ItemTextComponents.setLore(meta, def.lore)
            }
            if (def.modelData != 0) {
                meta.setCustomModelData(def.modelData)
            }
            if (def.color != null) {
                meta.color = def.color
            }
            for (effect in def.effects) {
                val ticks = effect.durationSeconds * 20
                meta.addCustomEffect(PotionEffect(effect.type, ticks, effect.amplifier), true)
            }
        }

        item.itemMeta = meta
        val finalMeta = item.itemMeta
        if (finalMeta != null) {
            finalMeta.persistentDataContainer.set(Keys.CUSTOM_PROJECTILE_ID, PersistentDataType.STRING, def.id)
            item.itemMeta = finalMeta
        }
        return item
    }

    /**
     * Загружает данные и подготавливает их к дальнейшему использованию.
     */
    private fun loadSection(section: ConfigurationSection, defaultMaterial: Material) {
        for (key in section.getKeys(false)) {
            val entry = section.getConfigurationSection(key) ?: continue

            val materialName = entry.getString("material")
            val material = materialName?.let { Material.getMaterial(it.uppercase()) } ?: defaultMaterial

            val name = entry.getString("name", "") ?: ""
            val lore = entry.getStringList("lore")
            val modelData = entry.getInt("model-data", 0)
            val color = entry.getString("color")?.let { parseColor(it) }
            val effects = parseEffects(entry.getMapList("effects"))

            val def = ProjectileDefinition(
                id = key.lowercase(),
                material = material,
                name = name,
                lore = lore,
                modelData = modelData,
                color = color,
                effects = effects
            )

            projectiles[key.lowercase()] = def
        }
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseEffects(raw: List<Map<*, *>>): List<ProjectileEffect> {
        val effects = mutableListOf<ProjectileEffect>()
        for (map in raw) {
            val typeName = (map["type"] as? String) ?: continue
            val type = PotionEffectType.getByName(typeName.uppercase()) ?: continue
            val duration = (map["duration"] as? Number)?.toInt()
                ?: (map["durationSeconds"] as? Number)?.toInt()
                ?: 0
            val amplifier = (map["amplifier"] as? Number)?.toInt() ?: 0
            effects.add(ProjectileEffect(type, duration, amplifier))
        }
        return effects
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseColor(hex: String): Color? {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6) return null
        return try {
            val rgb = clean.toInt(16)
            Color.fromRGB(rgb)
        } catch (e: Exception) {
            null
        }
    }
}
