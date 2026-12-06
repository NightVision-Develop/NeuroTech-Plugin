package com.nexwave.neuro.enchantments

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.ItemTextComponents
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.EnchantmentStorageMeta
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.persistence.PersistentDataType

/**
 * Содержит логику, связанную с модулем кастомных чар.
 */
data class CustomEnchantDefinition(
    val id: String,
    val name: String,
    val description: List<String>,
    val maxLevel: Int,
    val allowedCategories: Set<String>,
    val allowedMaterials: Set<String>,
    val allowedItemIds: Set<String>,
    val conflicts: Set<String>
)

/**
 * Координирует состояние и операции, связанные с модулем кастомных чар.
 */
object CustomEnchantManager {

    private const val KEY_PREFIX = "custom_enchant_"
    private const val BOOK_ENCHANT_ID_KEY = "custom_enchant_book_id"
    private const val BOOK_ENCHANT_LEVEL_KEY = "custom_enchant_book_level"
    private const val BASE_LORE_KEY = "custom_enchant_base_lore"

    private val definitions = mutableMapOf<String, CustomEnchantDefinition>()

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun legacyKeys(): Map<String, NamespacedKey> {
        return mapOf(
            "no_roof" to Keys.ENCHANT_NO_ROOF,
            "lava_walker" to Keys.ENCHANT_LAVA_WALKER,
            "soul_hunter" to Keys.ENCHANT_SOUL_HUNTER,
            "auto_repair" to Keys.ENCHANT_AUTO_REPAIR,
            "antidef" to Keys.ENCHANT_ANTIDEF,
            "berserk" to Keys.ENCHANT_BERSERK,
            "bleeding" to Keys.ENCHANT_BLEEDING,
            "silent_killer" to Keys.ENCHANT_SILENT_KILLER
        )
    }

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    fun reload() {
        definitions.clear()
        val cfg = NeuroTech.instance.customEnchantsConfig

        val ench = cfg.enchantments ?: return

        for (id in ench.getKeys(false)) {
            val section = ench.getConfigurationSection(id) ?: continue

            val name = section.getString("name", id) ?: id
            val description = readDescription(section)
            val maxLevel = section.getInt("max-level", 1).coerceAtLeast(1)

            val allowedCategories = section.getStringList("allowed-categories").map { it.lowercase() }.toSet()
            val allowedMaterials = section.getStringList("allowed-materials").map { it.uppercase() }.toSet()
            val allowedItemIds = section.getStringList("allowed-item-ids").map { it.lowercase() }.toSet()
            val conflicts = section.getStringList("conflicts").map { it.lowercase() }.toSet()

            definitions[id.lowercase()] = CustomEnchantDefinition(
                id = id.lowercase(),
                name = name,
                description = description,
                maxLevel = maxLevel,
                allowedCategories = allowedCategories,
                allowedMaterials = allowedMaterials,
                allowedItemIds = allowedItemIds,
                conflicts = conflicts
            )
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getDefinition(id: String): CustomEnchantDefinition? = definitions[id.lowercase()]

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getAllEnchantIds(): List<String> = definitions.keys.sorted()

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getKey(id: String): NamespacedKey {
        return NamespacedKey(NeuroTech.instance, KEY_PREFIX + id.lowercase())
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getBookEnchantIdKey(): NamespacedKey {
        return NamespacedKey(NeuroTech.instance, BOOK_ENCHANT_ID_KEY)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getBookEnchantLevelKey(): NamespacedKey {
        return NamespacedKey(NeuroTech.instance, BOOK_ENCHANT_LEVEL_KEY)
    }

    /**
     * Создает и настраивает объект для дальнейшего использования.
     */
    fun createEnchantBook(id: String, level: Int): ItemStack? {
        val def = getDefinition(id) ?: return null
        val clampedLevel = level.coerceIn(1, def.maxLevel)
        val item = ItemStack(Material.ENCHANTED_BOOK)
        val meta = item.itemMeta as? EnchantmentStorageMeta ?: return null
        val levelSuffix = if (def.maxLevel > 1) " ${toRoman(clampedLevel)}" else ""
        ItemTextComponents.setName(meta, "<light_purple>${def.name}$levelSuffix")
        if (def.description.isNotEmpty()) {
            ItemTextComponents.setLore(meta, def.description)
        }
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS)
        meta.persistentDataContainer.set(getBookEnchantIdKey(), PersistentDataType.STRING, def.id)
        meta.persistentDataContainer.set(getBookEnchantLevelKey(), PersistentDataType.INTEGER, clampedLevel)
        item.itemMeta = meta
        return item
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isCustomEnchantBook(item: ItemStack?): Boolean {
        if (item == null || item.type != Material.ENCHANTED_BOOK || !item.hasItemMeta()) return false
        return item.itemMeta!!.persistentDataContainer.has(getBookEnchantIdKey(), PersistentDataType.STRING)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getEnchantIdFromBook(item: ItemStack?): String? {
        if (!isCustomEnchantBook(item)) return null
        return item!!.itemMeta!!.persistentDataContainer.get(getBookEnchantIdKey(), PersistentDataType.STRING)?.lowercase()
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getEnchantLevelFromBook(item: ItemStack?): Int {
        if (!isCustomEnchantBook(item)) return 0
        return item!!.itemMeta!!.persistentDataContainer.get(getBookEnchantLevelKey(), PersistentDataType.INTEGER)?.coerceAtLeast(1) ?: 1
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isUniqueItem(item: ItemStack?): Boolean {
        if (item == null || !item.hasItemMeta()) return false
        return item.itemMeta!!.persistentDataContainer.has(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getCustomEnchantLevel(item: ItemStack?, id: String): Int {
        if (item == null || !item.hasItemMeta()) return 0
        val key = getKey(id)
        val container = item.itemMeta!!.persistentDataContainer
        val value = readStoredEnchantLevel(container, key)
        if (value != null && value > 0) return value
        val legacyKey = legacyKeys()[id.lowercase()]
        return if (legacyKey != null && container.has(legacyKey, PersistentDataType.INTEGER)) 1 else 0
    }

    /**
     * Проверяет наличие состояния или свойства, важного для текущей логики.
     */
    fun hasCustomEnchant(item: ItemStack?, id: String): Boolean {
        return getCustomEnchantLevel(item, id) > 0
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getCustomEnchants(item: ItemStack?): Map<String, Int> {
        if (item == null || !item.hasItemMeta()) return emptyMap()
        val meta = item.itemMeta!!
        val result = mutableMapOf<String, Int>()
        for (key in meta.persistentDataContainer.keys) {
            if (key.key.startsWith(KEY_PREFIX)) {
                val id = key.key.removePrefix(KEY_PREFIX)
                val lvl = readStoredEnchantLevel(meta.persistentDataContainer, key) ?: continue
                if (lvl <= 0) continue
                result[id] = lvl
            }
        }
        for ((id, legacyKey) in legacyKeys()) {
            if (!result.containsKey(id) && meta.persistentDataContainer.has(legacyKey, PersistentDataType.INTEGER)) {
                result[id] = 1
            }
        }
        return result
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun countCustomEnchants(item: ItemStack?): Int {
        val enchants = getCustomEnchants(item)
        return enchants.count { it.key != "pereves" && it.key != "fragile" }
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    fun applyCustomEnchant(
        item: ItemStack,
        id: String,
        level: Int,
        ignoreLimits: Boolean = false,
        refreshLore: Boolean = true
    ): Boolean {
        val def = getDefinition(id)
        val allowUnknown = NeuroTech.instance.customEnchantsConfig.allowUnknown

        if (def == null && !allowUnknown) {
            return false
        }

        if (def != null) {
            if (!isAllowed(def, item)) return false
            if (level > def.maxLevel) return false
            if (hasConflict(def, item)) return false
        }

        if (!ignoreLimits) {
            val max = NeuroTech.instance.customEnchantsConfig.maxCustomEnchantsPerItem
            val existing = getCustomEnchants(item)
            val validCount = existing.count { it.key != "pereves" && it.key != "fragile" }
            val isNegative = id.lowercase() == "pereves" || id.lowercase() == "fragile"
            if (!existing.containsKey(id.lowercase()) && validCount >= max && !isNegative) {
                return false
            }
        }

        val meta = item.itemMeta ?: return false
        meta.persistentDataContainer.set(getKey(id), PersistentDataType.INTEGER, level.coerceAtLeast(1))
        item.itemMeta = meta
        if (refreshLore) {
            refreshCustomEnchantLore(item)
        }
        return true
    }

    /** Публичная обёртка для одноразового обновления lore после пакетной записи чар. */
    fun refreshLoreIfNeeded(item: ItemStack) {
        refreshCustomEnchantLore(item)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isAllowed(def: CustomEnchantDefinition, item: ItemStack): Boolean {
        val materialName = item.type.name
        val customId = item.itemMeta?.persistentDataContainer?.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
        if (def.allowedItemIds.isNotEmpty() && customId != null && def.allowedItemIds.contains(customId.lowercase())) {
            return true
        }
        if (def.allowedMaterials.isNotEmpty() && def.allowedMaterials.contains(materialName)) {
            return true
        }

        if (def.allowedCategories.isEmpty()) {
            return def.allowedItemIds.isEmpty() && def.allowedMaterials.isEmpty()
        }

        if (def.allowedCategories.contains("any") || def.allowedCategories.contains("all")) {
            return true
        }

        val categories = getItemCategories(item, customId)
        if (def.allowedCategories.contains("weapon") && (categories.contains("melee") || categories.contains("ranged"))) {
            return true
        }
        return categories.any { def.allowedCategories.contains(it) }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getItemCategories(item: ItemStack, customId: String?): Set<String> {
        val categories = mutableSetOf<String>()

        val material = item.type
        if (isMeleeMaterial(material)) categories.add("melee")
        if (isRangedMaterial(material)) categories.add("ranged")
        if (material.name.endsWith("_SWORD")) categories.add("sword")
        if (material.name.endsWith("_AXE")) categories.add("axe")
        if (material.name.endsWith("_PICKAXE")) categories.add("pickaxe")
        if (material.name.endsWith("_SHOVEL")) categories.add("shovel")
        if (material == Material.TRIDENT) categories.add("trident")
        if (material == Material.BOW) categories.add("bow")
        if (material == Material.CROSSBOW) categories.add("crossbow")
        if (material.name.endsWith("_AXE") || material.name.endsWith("_PICKAXE") || material.name.endsWith("_SHOVEL")) {
            categories.add("tool")
        }
        if (material.name.endsWith("_HELMET")) categories.add("helmet")
        if (material.name.endsWith("_CHESTPLATE")) categories.add("chestplate")
        if (material.name.endsWith("_LEGGINGS")) categories.add("leggings")
        if (material.name.endsWith("_BOOTS")) categories.add("boots")
        if (material.name.endsWith("_HELMET") || material.name.endsWith("_CHESTPLATE") ||
            material.name.endsWith("_LEGGINGS") || material.name.endsWith("_BOOTS")) {
            categories.add("armor")
        }

        if (customId != null) {
            val customItem = ItemManager.getItemById(customId)
            val weaponType = (customItem?.extraSettings?.get("weapon-type") as? String)?.lowercase()
            if (weaponType == "melee") categories.add("melee")
            if (weaponType == "ranged") categories.add("ranged")
            val category = (customItem?.extraSettings?.get("item-category") as? String)?.lowercase()
            if (!category.isNullOrBlank()) categories.add(category)
        }

        return categories
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isMeleeMaterial(material: Material): Boolean {
        return material.name.endsWith("_SWORD") || material.name.endsWith("_AXE")
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isRangedMaterial(material: Material): Boolean {
        return material == Material.BOW || material == Material.CROSSBOW || material == Material.TRIDENT
    }

    /**
     * Проверяет наличие состояния или свойства, важного для текущей логики.
     */
    private fun hasConflict(def: CustomEnchantDefinition, item: ItemStack): Boolean {
        val current = getCustomEnchants(item)
        if (current.isEmpty()) return false
        for (existingId in current.keys) {
            val normalizedExisting = existingId.lowercase()
            if (def.conflicts.contains(normalizedExisting)) {
                return true
            }
            val existingDef = getDefinition(normalizedExisting)
            if (existingDef != null && existingDef.conflicts.contains(def.id)) {
                return true
            }
        }
        return false
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun toRoman(value: Int): String {
        val numerals = arrayOf(
            1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
            100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
            10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I"
        )
        var n = value.coerceAtLeast(1)
        val out = StringBuilder()
        for ((arabic, roman) in numerals) {
            while (n >= arabic) {
                out.append(roman)
                n -= arabic
            }
        }
        return out.toString()
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun readDescription(section: org.bukkit.configuration.ConfigurationSection): List<String> {
        if (section.isList("description")) {
            return section.getStringList("description")
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }
        val single = section.getString("description")?.trim()
        return if (single.isNullOrBlank()) emptyList() else listOf(single)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun readStoredEnchantLevel(
        container: org.bukkit.persistence.PersistentDataContainer,
        key: NamespacedKey
    ): Int? {
        if (container.has(key, PersistentDataType.INTEGER)) {
            return container.get(key, PersistentDataType.INTEGER)
        }
        if (container.has(key, PersistentDataType.STRING)) {
            return container.get(key, PersistentDataType.STRING)?.trim()?.toIntOrNull()
        }
        return null
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun refreshCustomEnchantLore(item: ItemStack) {
        val meta = item.itemMeta ?: return
        val loreCfg = readLoreConfig()
        if (!loreCfg.enabled) return

        val preservedName = if (meta.hasDisplayName()) meta.displayName() else null
        val baseLore = resolveBaseLore(meta)
        val customEnchants = getCustomEnchants(item)

        if (customEnchants.isEmpty()) {
            meta.lore(if (baseLore.isEmpty()) null else baseLore)
            if (preservedName != null) meta.displayName(preservedName)
            com.nexwave.neuro.debug.ItemMetaCorruptionProbe.logWrite(
                "CustomEnchantManager.refreshCustomEnchantLore.empty",
                item
            )
            item.itemMeta = meta
            return
        }

        val generated = buildCustomLoreLines(customEnchants, loreCfg)
        val finalLore = mutableListOf<Component>()
        if (baseLore.isNotEmpty()) {
            finalLore.addAll(baseLore)
        }
        if (generated.isNotEmpty()) {
            if (loreCfg.separatorBefore && finalLore.isNotEmpty()) {
                finalLore.add(ItemTextComponents.parse(loreCfg.separatorLine))
            }
            finalLore.addAll(generated.map(ItemTextComponents::parse))
        }

        meta.lore(finalLore)
        if (preservedName != null) meta.displayName(preservedName)
        com.nexwave.neuro.debug.ItemMetaCorruptionProbe.logWrite(
            "CustomEnchantManager.refreshCustomEnchantLore",
            item
        )
        item.itemMeta = meta
    }

    fun refreshCustomEnchantLorePublic(item: ItemStack) {
        refreshCustomEnchantLore(item)
    }

    /**
     * Пишет блок lore кастомных чар прямо в [meta] без setItemMeta.
     * Ожидает, что ключи чар уже лежат в PDC этой meta.
     */
    fun buildEnchantLoreOnto(meta: ItemMeta) {
        val loreCfg = readLoreConfig()
        if (!loreCfg.enabled) return

        val customEnchants = readCustomEnchantsFromMeta(meta)
        val baseLore = resolveBaseLore(meta)

        if (customEnchants.isEmpty()) {
            meta.lore(if (baseLore.isEmpty()) null else baseLore)
            return
        }

        val generated = buildCustomLoreLines(customEnchants, loreCfg)
        val finalLore = mutableListOf<Component>()
        if (baseLore.isNotEmpty()) {
            finalLore.addAll(baseLore)
        }
        if (generated.isNotEmpty()) {
            if (loreCfg.separatorBefore && finalLore.isNotEmpty()) {
                finalLore.add(ItemTextComponents.parse(loreCfg.separatorLine))
            }
            finalLore.addAll(generated.map(ItemTextComponents::parse))
        }
        meta.lore(finalLore)
    }

    private fun readCustomEnchantsFromMeta(meta: ItemMeta): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        for (key in meta.persistentDataContainer.keys) {
            if (key.key.startsWith(KEY_PREFIX)) {
                val id = key.key.removePrefix(KEY_PREFIX)
                val lvl = readStoredEnchantLevel(meta.persistentDataContainer, key) ?: continue
                if (lvl <= 0) continue
                result[id] = lvl
            }
        }
        for ((id, legacyKey) in legacyKeys()) {
            if (!result.containsKey(id) &&
                meta.persistentDataContainer.has(legacyKey, PersistentDataType.INTEGER)
            ) {
                result[id] = 1
            }
        }
        return result
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveBaseLore(meta: ItemMeta): List<Component> {
        val key = getBaseLoreKey()
        val compressed = meta.persistentDataContainer.get(key, PersistentDataType.BYTE_ARRAY)
        if (compressed != null) {
            return ItemTextComponents.decodeStoredLore(compressed)
        }
        val old = meta.persistentDataContainer.get(key, PersistentDataType.STRING)
        if (old != null) {
            val baseLore = ItemTextComponents.decodeStoredLore(old)
            meta.persistentDataContainer.set(key, PersistentDataType.BYTE_ARRAY, ItemTextComponents.encodeStoredLore(baseLore))
            return baseLore
        }

        val current = meta.lore()?.toList() ?: emptyList()
        meta.persistentDataContainer.set(key, PersistentDataType.BYTE_ARRAY, ItemTextComponents.encodeStoredLore(current))
        return current
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getBaseLoreKey(): NamespacedKey {
        return NamespacedKey(NeuroTech.instance, BASE_LORE_KEY)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun readLoreConfig(): CustomLoreConfig {
        val cfg = NeuroTech.instance.customEnchantsConfig.config
        return CustomLoreConfig(
            enabled = cfg.getBoolean("lore.enabled", true),
            separatorBefore = cfg.getBoolean("lore.separator-before", true),
            separatorLine = cfg.getString("lore.separator-line", "") ?: "",
            header = cfg.getString("lore.header", "<dark_gray>Кастомные зачарования:") ?: "",
            enchantLineFormat = cfg.getString("lore.enchant-line-format", "<gray>• <gold>{name} <gray>{level_roman}") ?: "",
            descriptionLineFormat = cfg.getString("lore.description-line-format", "<dark_gray>  {text}") ?: "",
            includeDescription = cfg.getBoolean("lore.include-description", true)
        )
    }

    /**
     * Собирает итоговый объект из подготовленных данных.
     */
    private fun buildCustomLoreLines(enchants: Map<String, Int>, config: CustomLoreConfig): List<String> {
        val lines = mutableListOf<String>()
        if (config.header.isNotBlank()) {
            lines.add(config.header)
        }

        val ordered = enchants.entries.sortedWith(
            compareBy<Map.Entry<String, Int>> {
                getDefinition(it.key)?.name?.lowercase() ?: it.key.lowercase()
            }.thenBy { it.key.lowercase() }
        )

        for ((id, level) in ordered) {
            val def = getDefinition(id)
            val name = def?.name ?: id
            val roman = toRoman(level)
            val enchantLineFormat = if (def?.maxLevel == 1) {
                config.enchantLineFormat
                    .replace(Regex("\\s*(?:<[^>]+>)*\\{level_roman\\}"), "")
                    .replace(Regex("\\s*(?:<[^>]+>)*\\{level\\}"), "")
            } else {
                config.enchantLineFormat
            }
            lines.add(
                applyLorePlaceholders(
                    enchantLineFormat,
                    id = id,
                    name = name,
                    level = level,
                    levelRoman = roman,
                    text = ""
                )
            )

            if (!config.includeDescription) continue
            val description = def?.description ?: emptyList()
            for (rawDesc in description) {
                val descLine = applyLorePlaceholders(
                    config.descriptionLineFormat,
                    id = id,
                    name = name,
                    level = level,
                    levelRoman = roman,
                    text = rawDesc
                )
                if (descLine.isNotBlank()) {
                    lines.add(descLine)
                }
            }
        }

        return lines
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyLorePlaceholders(
        template: String,
        id: String,
        name: String,
        level: Int,
        levelRoman: String,
        text: String
    ): String {
        return template
            .replace("{id}", id, ignoreCase = false)
            .replace("{name}", name, ignoreCase = false)
            .replace("{level}", level.toString(), ignoreCase = false)
            .replace("{level_roman}", levelRoman, ignoreCase = false)
            .replace("{text}", text, ignoreCase = false)
    }

    /**
     * Предоставляет типизированный доступ к настройкам модуля кастомных чар.
     */
    private data class CustomLoreConfig(
        val enabled: Boolean,
        val separatorBefore: Boolean,
        val separatorLine: String,
        val header: String,
        val enchantLineFormat: String,
        val descriptionLineFormat: String,
        val includeDescription: Boolean
    )
}
