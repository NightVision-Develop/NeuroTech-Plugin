package com.nexwave.neuro.potions.service

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.potions.api.NeuroPotionType
import com.nexwave.neuro.items.ItemTextComponents
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.entity.LivingEntity
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.PotionMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionData
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.potion.PotionType as BukkitPotionType

/**
 * Содержит логику, связанную с модулем зелий.
 */
data class PotionDefinition(
    val id: String,
    val material: Material,
    val name: String,
    val lore: List<String>,
    val modelData: Int,
    val color: Color?,
    val defaultAmount: Int,
    val enchantments: List<String> = emptyList(),
    val itemFlags: List<String> = emptyList()
)

/**
 * Инкапсулирует сервисную логику модуля зелий.
 */
object PotionsService {
    private val definitions = mutableMapOf<String, PotionDefinition>()
    private val settingsByType = mutableMapOf<NeuroPotionType, ConfigurationSection>()

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    fun reload() {
        definitions.clear()
        settingsByType.clear()

        val log = NeuroTech.instance.logger

        val section = runCatching { NeuroTech.instance.potionsConfig.potions }.onFailure { ex ->
            log.severe("[PotionsService] Failed to access potionsConfig.potions: ${ex::class.simpleName}: ${ex.message}")
        }.getOrNull()
        if (section == null) {
            log.severe("[PotionsService] potions section is null — no potions will be loaded! Check potions.yml key 'potions:'")
            return
        }

        val keys = section.getKeys(false)
        log.info("[PotionsService] Found ${keys.size} entries in potions.yml under 'potions:'")

        for (id in keys) {
            val entry = section.getConfigurationSection(id)
            if (entry == null) {
                log.warning("[PotionsService] Entry '$id' is not a section, skipping")
                continue
            }
            val type = NeuroPotionType.fromPotionId(id)
            if (type == null) {
                log.warning("[PotionsService] No NeuroPotionType found for id '$id' — check NeuroPotionType enum. Skipping.")
                continue
            }

            val materialName = entry.getString("material", "SPLASH_POTION") ?: "SPLASH_POTION"
            val material = Material.getMaterial(materialName.uppercase()) ?: run {
                log.warning("[PotionsService] Unknown material '$materialName' for '$id', using SPLASH_POTION")
                Material.SPLASH_POTION
            }
            val name = entry.getString("name", id) ?: id
            val lore = entry.getStringList("lore")
            val modelData = entry.getInt("model-data", 0)
            val color = entry.getString("color")?.let { parseColor(it) }
            val defaultAmount = entry.getInt("default-amount", 1).coerceAtLeast(1)
            val enchantments = entry.getStringList("enchantments")
            val itemFlags = entry.getStringList("item-flags")

            definitions[id.lowercase()] = PotionDefinition(
                id = id.lowercase(),
                material = material,
                name = name,
                lore = lore,
                modelData = modelData,
                color = color,
                defaultAmount = defaultAmount,
                enchantments = enchantments,
                itemFlags = itemFlags
            )
            settingsByType[type] = entry.getConfigurationSection("settings") ?: entry
            log.info("[PotionsService] Loaded potion '$id' -> type=$type, material=$material")
        }

        log.info("[PotionsService] Reload complete: ${definitions.size} potions loaded, ${settingsByType.size} settings entries")
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getPotion(id: String): PotionDefinition? = definitions[id.lowercase()]

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getAllIds(): List<String> = definitions.keys.toList()

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getTypeById(id: String?): NeuroPotionType? = NeuroPotionType.fromPotionId(id)

    /**
     * Создает и настраивает объект для дальнейшего использования.
     */
    fun createItem(def: PotionDefinition, amount: Int): ItemStack {
        val item = ItemStack(def.material, amount.coerceAtLeast(1))
        val meta = item.itemMeta
        if (meta is PotionMeta) {

            meta.basePotionData = PotionData(BukkitPotionType.WATER)
            meta.addItemFlags(ItemFlag.HIDE_POTION_EFFECTS)
            ItemTextComponents.setName(meta, def.name)
            if (def.lore.isNotEmpty()) ItemTextComponents.setLore(meta, def.lore)
            if (def.modelData != 0) meta.setCustomModelData(def.modelData)
            if (def.color != null) meta.color = def.color
            meta.persistentDataContainer.set(Keys.CUSTOM_POTION_ID, PersistentDataType.STRING, def.id)
        } else if (meta != null) {
            if (def.name.isNotBlank()) ItemTextComponents.setName(meta, def.name)
            if (def.lore.isNotEmpty()) ItemTextComponents.setLore(meta, def.lore)
            if (def.modelData != 0) meta.setCustomModelData(def.modelData)
            meta.persistentDataContainer.set(Keys.CUSTOM_POTION_ID, PersistentDataType.STRING, def.id)
        }

        if (meta != null) {
            for (enchStr in def.enchantments) {
                val parts = enchStr.split(":", limit = 2)
                val enchName = parts[0].trim()
                val level = parts.getOrNull(1)?.toIntOrNull() ?: 1
                val ench = org.bukkit.enchantments.Enchantment.getByKey(org.bukkit.NamespacedKey.minecraft(enchName.lowercase()))
                    ?: org.bukkit.enchantments.Enchantment.getByName(enchName.uppercase())
                if (ench != null) {
                    meta.addEnchant(ench, level, true)
                } else {
                    NeuroTech.instance.logger.warning("[PotionsService] Unknown enchantment '$enchName' for potion ${def.id}")
                }
            }
            for (flagStr in def.itemFlags) {
                val flag = runCatching { ItemFlag.valueOf(flagStr.uppercase().trim()) }.getOrNull()
                if (flag != null) {
                    meta.addItemFlags(flag)
                } else {
                    NeuroTech.instance.logger.warning("[PotionsService] Unknown item flag '$flagStr' for potion ${def.id}")
                }
            }
            item.itemMeta = meta
        }
        return item
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    fun applyEffects(type: NeuroPotionType, entity: LivingEntity, durationMultiplier: Double = 1.0) {
        if (durationMultiplier <= 0.0) return
        val specs = getStringList(type, "effects")
        for (spec in specs) {
            val parts = spec.split(":")
            if (parts.size < 3) continue
            val effectType = PotionEffectType.getByName(parts[0].trim().uppercase()) ?: continue
            val amplifier = parts[1].trim().toIntOrNull() ?: continue
            val seconds = parts[2].trim().toIntOrNull() ?: continue
            val scaledSeconds = if (seconds <= 1) seconds else kotlin.math.round(seconds * durationMultiplier).toInt().coerceAtLeast(1)
            entity.addPotionEffect(PotionEffect(effectType, scaledSeconds * 20, amplifier), true)
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getInt(type: NeuroPotionType, path: String, default: Int): Int =
        settingsByType[type]?.getInt(path, default) ?: default

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getDouble(type: NeuroPotionType, path: String, default: Double): Double =
        settingsByType[type]?.getDouble(path, default) ?: default

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getBoolean(type: NeuroPotionType, path: String, default: Boolean): Boolean =
        settingsByType[type]?.getBoolean(path, default) ?: default

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getString(type: NeuroPotionType, path: String, default: String = ""): String =
        settingsByType[type]?.getString(path, default) ?: default

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getStringList(type: NeuroPotionType, path: String, default: List<String> = emptyList()): List<String> {
        val section = settingsByType[type] ?: return default
        if (!section.contains(path)) return default
        return section.getStringList(path)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getSettingsMap(type: NeuroPotionType): Map<String, Any>? {
        return settingsByType[type]?.getValues(false)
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
