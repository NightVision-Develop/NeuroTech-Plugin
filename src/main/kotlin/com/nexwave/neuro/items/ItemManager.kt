package com.nexwave.neuro.items

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.debug.ItemMetaCorruptionProbe
import com.nexwave.neuro.enchantments.CustomEnchantManager
import net.kyori.adventure.text.serializer.plain.PlainComponentSerializer
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.util.UUID
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.Damageable
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffectType
import org.bukkit.plugin.Plugin

/**
 * Координирует состояние и операции, связанные с модулем предметов.
 */
object ItemManager {
    var itemsAdderLoaded = false
    private var itemsAdderPresentationModifierRegistered = false
    val HELD_WEAPON_ATTACK_SPEED_MODIFIER_UUID: UUID =
            UUID.fromString("c1a76500-0000-0000-0000-000000000013")

    private val customItems = mutableMapOf<String, CustomItem>()

    /**
     * Загружает данные и подготавливает их к дальнейшему использованию.
     */
    fun loadItems(itemsSection: ConfigurationSection) {
        customItems.clear()

        for (key in itemsSection.getKeys(false)) {
            val itemSection = itemsSection.getConfigurationSection(key) ?: continue

            val materialName = itemSection.getString("material", "STONE")
            val material = materialName?.let { Material.getMaterial(it) } ?: Material.STONE
            val name = itemSection.getString("name", "") ?: ""
            val modelData = itemSection.getInt("model-data", 0)
            val lore = itemSection.getStringList("lore")
            val pdcKey = itemSection.getString("pdc-key")?.trim()?.ifBlank { null }
            val glow = itemSection.getBoolean("glow", false)
            val texture = itemSection.getString("texture")?.trim()?.ifBlank { null }

            val settingsSection = itemSection.getConfigurationSection("settings")

            var effectSettings: ItemEffectSettings? = null
            val effectTypeStr = settingsSection?.getString("effect-type")
            if (effectTypeStr != null) {
                val effectType = PotionEffectType.getByName(effectTypeStr)
                if (effectType != null) {
                    val duration = settingsSection.getInt("duration", 30)
                    val amplifier = settingsSection.getInt("amplifier", 0)
                    effectSettings = ItemEffectSettings(effectType, duration, amplifier)
                }
            }

            val extraSettings = mutableMapOf<String, Any>()
            if (settingsSection != null) {
                for (settingKey in settingsSection.getKeys(false)) {
                    if (settingKey == "effect-type" ||
                                    settingKey == "duration" ||
                                    settingKey == "amplifier"
                    )
                            continue
                    val value = settingsSection.get(settingKey)
                    if (value != null) {
                        extraSettings[settingKey] = value
                    }
                }
            }
            if (!extraSettings.containsKey("stackable") && itemSection.contains("stackable")) {
                extraSettings["stackable"] = itemSection.getBoolean("stackable")
            }

            val customEnchantments = itemSection.getStringList("custom-enchantments")
            val enchantments = itemSection.getStringList("enchantments")
            val itemFlags = itemSection.getStringList("item-flags")
            val itemsadderEnabled = itemSection.getBoolean("itemsadder-enabled", true)
            val itemsadderId = if (itemsadderEnabled) {
                itemSection.getString("itemsadder-id")?.trim()?.ifBlank { null }
            } else {
                null
            }
            val customItem =
                    CustomItem(
                            key,
                            material,
                            name,
                            modelData,
                            lore,
                            pdcKey,
                            glow,
                            effectSettings,
                            extraSettings,
                            customEnchantments,
                            enchantments,
                            itemFlags,
                            itemsadderId,
                            texture
                    )
            customItems[key] = customItem
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getItemById(id: String): CustomItem? {
        return customItems[id]
    }

    /**
     * Возвращает стабильный идентификатор NeuroTech-предмета для интеграций.
     */
    fun getItemId(item: ItemStack?): String? {
        return resolveCustomItemId(item)
    }

    /**
     * Проверяет, является ли предмет предметом NeuroTech.
     */
    fun isNeuroItem(item: ItemStack?): Boolean {
        return getItemId(item) != null
    }

    /**
     * Создает предмет по идентификатору для интеграций с другими плагинами.
     */
    fun createItem(id: String): ItemStack? {
        val customItem = getItemById(id) ?: return null
        return createItemStack(customItem)
    }

    /**
     * Сравнивает предмет с определением по стабильному custom_item_id, а не по всему ItemMeta.
     */
    fun matchesDefinition(item: ItemStack?, id: String): Boolean {
        return getItemId(item) == id
    }

    /**
     * Только читает id. Никогда не пишет itemMeta — иначе ItemsAdder PAPER
     * теряет NBT и превращается в ванильную «Бумагу».
     */
    fun resolveCustomItemId(item: ItemStack?): String? {
        if (item == null || item.type == Material.AIR) return null
        val meta = item.itemMeta ?: return null
        val existing =
                meta.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
        if (!existing.isNullOrBlank()) {
            return existing
        }

        if (!itemsAdderLoaded) return null

        val itemsAdderId = resolveItemsAdderId(item) ?: return null
        return customItems.values
                .firstOrNull {
                    !it.itemsadderId.isNullOrBlank() &&
                            it.itemsadderId.equals(itemsAdderId, ignoreCase = true)
                }
                ?.id
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getAllItems(): List<CustomItem> {
        return customItems.values.toList()
    }

    /**
     * Создает и настраивает объект для дальнейшего использования.
     *
     * Keeps the ItemsAdder stack and its model/NBT, applying NeuroTech metadata in one commit.
     */
    fun createItemStack(customItem: CustomItem): ItemStack {
        val itemsAdderId = customItem.itemsadderId
        if (!itemsAdderId.isNullOrBlank() && itemsAdderLoaded) {
            val iaItem = createItemsAdderItemStack(itemsAdderId)
            if (iaItem != null) {
                return finalizeItemsAdderItem(iaItem.clone(), customItem)
            }
            NeuroTech.instance.logger.warning(
                "ItemsAdder item '$itemsAdderId' not found for '${customItem.id}'. Creating a pending fallback which will not be treated as a valid NeuroTech item."
            )
            if (requiresItemsAdderAppearance(customItem)) {
                return createPendingItemsAdderFallback(customItem)
            }
        } else if (requiresItemsAdderAppearance(customItem)) {
            return createPendingItemsAdderFallback(customItem)
        }

        return finalizeVanillaItem(buildVanillaItem(customItem), customItem)
    }

    /**
     * The ItemsAdder stack supplies its model/NBT; items.yml supplies name and lore.
     */
    private fun finalizeItemsAdderItem(iaSource: ItemStack, customItem: CustomItem): ItemStack {
        return stampNeuroOnItemsAdderItem(iaSource, customItem)
    }

    /**
     * Клеит Neuro-идентичность и функциональные мета-данные на полный ItemsAdder ItemStack.
     */
    private fun stampNeuroOnItemsAdderItem(iaSource: ItemStack, customItem: CustomItem): ItemStack {
        val item = iaSource.clone().also { it.amount = 1 }
        val meta = item.itemMeta
        if (meta == null) {
            NeuroTech.instance.logger.warning(
                "ItemsAdder stack for '${customItem.id}' has no ItemMeta; using pending fallback"
            )
            return createPendingItemsAdderFallback(customItem)
        }

        meta.persistentDataContainer.remove(Keys.PENDING_ITEMSADDER_ITEM_ID)
        meta.persistentDataContainer.set(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING, customItem.id)
        applyOptionalPdcKey(meta, customItem)
        applyConfiguredCombatAttributes(meta, customItem, item.type)
        applyVirtualDurability(meta, customItem)
        applyArmorAttributes(meta, customItem)
        applyVanillaEnchants(meta, customItem)
        if (customItem.glow && meta.enchants.isEmpty()) {
            meta.addEnchant(Enchantment.LUCK, 1, true)
        }
        applyItemFlags(meta, customItem)
        applyUnbreakableFlag(meta, customItem)
        applyConfiguredDurability(item, meta, customItem)
        stampCustomEnchantKeys(meta, customItem)
        applyNeuroPresentation(meta, customItem)
        if (!isStackable(customItem)) {
            meta.persistentDataContainer.set(
                Keys.UNIQUE_ITEM_ID,
                PersistentDataType.STRING,
                java.util.UUID.randomUUID().toString()
            )
        }

        ItemMetaCorruptionProbe.logWrite(
            "ItemManager.stampNeuroOnItemsAdderItem",
            item,
            "id=${customItem.id}"
        )
        item.itemMeta = meta
        if (!isStackable(customItem)) item.amount = 1

        if (ItemMetaCorruptionProbe.ENABLED) {
            val verify = item.itemMeta
            NeuroTech.instance.logger.info(
                "[META-PROBE] stamp IA-item OK ${customItem.id} " +
                    "type=${item.type} hasDisplay=${verify?.hasDisplayName()} " +
                    "lore=${verify?.lore()?.size ?: 0} " +
                    "iaId=${resolveItemsAdderId(item)}"
            )
        }
        return item
    }

    /** Keeps ItemsAdder's own refreshes aligned with the names and lore in items.yml. */
    fun registerItemsAdderPresentationModifier(plugin: Plugin) {
        if (itemsAdderPresentationModifierRegistered) return
        runCatching {
            val handlerClass = Class.forName("dev.lone.itemsadder.api.ItemsAdder\$Advanced\$ModifierHandler")
            val advancedClass = Class.forName("dev.lone.itemsadder.api.ItemsAdder\$Advanced")
            val handler = Proxy.newProxyInstance(handlerClass.classLoader, arrayOf(handlerClass)) { proxy, method, args ->
                when (method.name) {
                    "call" -> {
                        val id = args?.getOrNull(0) as? String
                        val item = args?.getOrNull(1) as? ItemStack
                        if (id != null && item != null && plugin.isEnabled &&
                            (plugin as? NeuroTech)?.mainConfig?.itemsAdderItemsEnabled == true
                        ) {
                            applyItemsAdderPresentation(id, item)
                        }
                        item
                    }
                    "toString" -> "NeuroTech ItemsAdder presentation modifier"
                    "hashCode" -> System.identityHashCode(proxy)
                    "equals" -> proxy === args?.getOrNull(0)
                    else -> null
                }
            }
            advancedClass.getMethod("injectItemModifier", Plugin::class.java, handlerClass)
                .invoke(null, plugin, handler)
            itemsAdderPresentationModifierRegistered = true
        }.onFailure { error ->
            plugin.logger.warning("Cannot register ItemsAdder name/lore modifier: ${error.message}")
        }
    }

    internal fun applyItemsAdderPresentation(itemsAdderId: String, item: ItemStack): ItemStack {
        val customItem = customItems.values.firstOrNull {
            it.itemsadderId?.equals(itemsAdderId, ignoreCase = true) == true
        } ?: return item
        val meta = item.itemMeta ?: return item
        applyNeuroPresentation(meta, customItem)
        item.itemMeta = meta
        return item
    }

    private fun extractItemsAdderVisual(iaSource: ItemStack, customItem: CustomItem): ItemStack {
        val srcMeta = iaSource.itemMeta
        if (srcMeta == null) {
            return buildVanillaItem(customItem)
        }

        val item = ItemStack(iaSource.type, 1)
        val meta = item.itemMeta ?: return buildVanillaItem(customItem)

        if (srcMeta.hasCustomModelData()) {
            meta.setCustomModelData(srcMeta.customModelData)
        }

        val srcLeather = srcMeta as? org.bukkit.inventory.meta.LeatherArmorMeta
        val dstLeather = meta as? org.bukkit.inventory.meta.LeatherArmorMeta
        if (srcLeather != null && dstLeather != null) {
            dstLeather.setColor(srcLeather.color)
        }

        val srcSkull = srcMeta as? SkullMeta
        val dstSkull = meta as? SkullMeta
        if (srcSkull != null && dstSkull != null) {
            srcSkull.playerProfile?.let { dstSkull.playerProfile = it }
        }

        ItemMetaCorruptionProbe.logWrite("ItemManager.extractItemsAdderVisual", item, "id=${customItem.id}")
        item.itemMeta = meta
        return item
    }

    private fun finalizeVanillaItem(item: ItemStack, customItem: CustomItem): ItemStack {
        val meta = item.itemMeta ?: return item
        meta.persistentDataContainer.remove(Keys.PENDING_ITEMSADDER_ITEM_ID)
        meta.persistentDataContainer.set(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING, customItem.id)
        applyOptionalPdcKey(meta, customItem)
        applyConfiguredCombatAttributes(meta, customItem, item.type)
        applyVirtualDurability(meta, customItem)
        applyArmorAttributes(meta, customItem)
        applyVanillaEnchants(meta, customItem)
        if (customItem.glow && meta.enchants.isEmpty()) {
            meta.addEnchant(Enchantment.LUCK, 1, true)
        }
        applyItemFlags(meta, customItem)
        applyUnbreakableFlag(meta, customItem)
        applyConfiguredDurability(item, meta, customItem)
        stampCustomEnchantKeys(meta, customItem)
        if (!isStackable(customItem)) {
            meta.persistentDataContainer.set(
                Keys.UNIQUE_ITEM_ID,
                PersistentDataType.STRING,
                java.util.UUID.randomUUID().toString()
            )
        }

        // Имя/lore из конфига + блок кастомных чар — одним setItemMeta.
        applyNeuroPresentation(meta, customItem)
        CustomEnchantManager.buildEnchantLoreOnto(meta)

        ItemMetaCorruptionProbe.logWrite("ItemManager.finalizeVanillaItem", item, "id=${customItem.id}")
        item.itemMeta = meta
        if (!isStackable(customItem)) item.amount = 1

        if (ItemMetaCorruptionProbe.ENABLED && customItem.name.isNotBlank()) {
            val verify = item.itemMeta
            val raw = if (verify?.hasDisplayName() == true) verify.displayName()?.let(PlainComponentSerializer.plain()::serialize) else null
            val stripped = raw?.trim().orEmpty()
            if (stripped.isBlank()) {
                NeuroTech.instance.logger.warning(
                    "[META-PROBE] DISPLAY NAME LOST after setItemMeta for ${customItem.id}! " +
                        "hasDisplay=${verify?.hasDisplayName()} raw='$raw' " +
                        "expectedFromConfig len=${PlainComponentSerializer.plain().serialize(ItemTextComponents.parse(customItem.name)).length}"
                )
                // Повторная попытка: иногда первый setItemMeta на PLAYER_HEAD глотает имя.
                val retry = item.itemMeta ?: return item
                ItemTextComponents.setName(retry, customItem.name)
                item.itemMeta = retry
                val again = item.itemMeta
                val againRaw = if (again?.hasDisplayName() == true) again.displayName()?.let(PlainComponentSerializer.plain()::serialize) else null
                NeuroTech.instance.logger.warning(
                    "[META-PROBE] retry setDisplayName for ${customItem.id}: " +
                        "hasDisplay=${again?.hasDisplayName()} " +
                        "stripped='${againRaw?.trim()}'"
                )
            } else {
                NeuroTech.instance.logger.info(
                    "[META-PROBE] create OK ${customItem.id} name='$stripped'"
                )
            }
        }
        return item
    }

    private fun createPendingItemsAdderFallback(customItem: CustomItem): ItemStack {
        val item = buildVanillaItem(customItem)
        val meta = item.itemMeta ?: return item
        meta.persistentDataContainer.remove(Keys.CUSTOM_ITEM_ID)
        meta.persistentDataContainer.set(
            Keys.PENDING_ITEMSADDER_ITEM_ID,
            PersistentDataType.STRING,
            customItem.id
        )
        item.itemMeta = meta
        return item
    }

    private fun applyOptionalPdcKey(meta: org.bukkit.inventory.meta.ItemMeta, customItem: CustomItem) {
        if (customItem.pdcKey == null) return
        val pdc = runCatching { NamespacedKey(NeuroTech.instance, customItem.pdcKey) }.getOrNull()
        if (pdc != null) {
            meta.persistentDataContainer.set(pdc, PersistentDataType.BYTE, 1.toByte())
        } else {
            NeuroTech.instance.logger.warning(
                "Invalid pdc-key '${customItem.pdcKey}' for item ${customItem.id}"
            )
        }
    }

    private fun applyUnbreakableFlag(meta: org.bukkit.inventory.meta.ItemMeta, customItem: CustomItem) {
        val defaultUnbreakable = NeuroTech.instance.itemsConfig.defaultUnbreakable
        val unbreakable =
            when (val raw = customItem.extraSettings["unbreakable"]) {
                is Boolean -> raw
                is Number -> raw.toInt() != 0
                is String ->
                    when {
                        raw.equals("true", true) || raw == "1" -> true
                        raw.equals("false", true) || raw == "0" -> false
                        else -> defaultUnbreakable
                    }
                else -> defaultUnbreakable
            }
        val finalUnbreakable = if (isVirtualDurabilityItem(customItem)) false else unbreakable
        if (finalUnbreakable) {
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE)
            meta.isUnbreakable = true
        } else {
            meta.isUnbreakable = false
        }
    }

    /** Name and lore from items.yml for both vanilla and ItemsAdder items. */
    private fun applyNeuroPresentation(
        meta: org.bukkit.inventory.meta.ItemMeta,
        customItem: CustomItem
    ) {
        if (customItem.name.isNotBlank()) {
            val plainName = PlainComponentSerializer.plain().serialize(ItemTextComponents.parse(customItem.name))
            ItemTextComponents.setName(meta, customItem.name)
            if (ItemMetaCorruptionProbe.ENABLED) {
                val stripped = plainName.trim()
                NeuroTech.instance.logger.info(
                    "[META-PROBE] applyNeuroPresentation id=${customItem.id} " +
                        "rawLen=${customItem.name.length} stripped='$stripped' hasDisplay=${meta.hasDisplayName()}"
                )
            }
        }
        if (customItem.lore.isNotEmpty()) {
            ItemTextComponents.setLore(meta, customItem.lore)
        }
    }

    private fun stampCustomEnchantKeys(
        meta: org.bukkit.inventory.meta.ItemMeta,
        customItem: CustomItem
    ) {
        for (enchantEntry in customItem.customEnchantments) {
            val (enchantId, level) = parseEnchantEntry(enchantEntry)
            if (enchantId.isBlank()) continue
            meta.persistentDataContainer.set(
                CustomEnchantManager.getKey(enchantId),
                PersistentDataType.INTEGER,
                level.coerceAtLeast(1)
            )
        }
    }

    fun giveOrDrop(player: Player, item: ItemStack) {
        if (item.type == Material.AIR || item.amount <= 0) return
        if (player.inventory.firstEmpty() == -1) {
            player.world.dropItemNaturally(player.location, item)
            return
        }

        val leftovers = player.inventory.addItem(item)
        leftovers.values.forEach { leftover ->
            player.world.dropItemNaturally(player.location, leftover)
        }
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun ensureUniqueItem(item: ItemStack) {
        val meta = item.itemMeta ?: return
        val customId =
                meta.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
                        ?: return
        if (customId.isBlank()) return
        val ci = customItems[customId]
        if (ci != null && isStackable(ci)) return
        if (meta.persistentDataContainer.has(Keys.UNIQUE_ITEM_ID, PersistentDataType.STRING)) return

        meta.persistentDataContainer.set(
                Keys.UNIQUE_ITEM_ID,
                PersistentDataType.STRING,
                java.util.UUID.randomUUID().toString()
        )
        ItemMetaCorruptionProbe.logWrite("ItemManager.ensureUniqueItem", item, "id=$customId")
        item.itemMeta = meta
        item.amount = 1
    }

    private fun clearUniqueItem(item: ItemStack) {
        val meta = item.itemMeta ?: return
        if (!meta.persistentDataContainer.has(Keys.UNIQUE_ITEM_ID, PersistentDataType.STRING)) return
        meta.persistentDataContainer.remove(Keys.UNIQUE_ITEM_ID)
        ItemMetaCorruptionProbe.logWrite("ItemManager.clearUniqueItem", item)
        item.itemMeta = meta
    }

    private fun readStoredCustomItemId(item: ItemStack?): String? {
        if (item == null || item.type == Material.AIR) return null
        val meta = item.itemMeta ?: return null
        return meta.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isStackable(customItem: CustomItem): Boolean {
        return when (val raw = customItem.extraSettings["stackable"]) {
            is Boolean -> raw
            is String -> raw.equals("true", true)
            else -> false
        }
    }

    /**
     * Синхронизирует состояние между игровыми объектами и сервисами.
     */
    fun syncHeldCombatAttributes(player: Player) {
        val attackSpeedAttr = player.getAttribute(Attribute.GENERIC_ATTACK_SPEED) ?: return
        val current =
                attackSpeedAttr.modifiers.firstOrNull {
                    it.uniqueId == HELD_WEAPON_ATTACK_SPEED_MODIFIER_UUID
                }
        if (current != null) {
            attackSpeedAttr.removeModifier(current)
        }
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isCustomItem(item: ItemStack): Boolean {
        return !resolveCustomItemId(item).isNullOrBlank()
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveItemsAdderId(item: ItemStack): String? {
        if (!itemsAdderLoaded) return null

        val customStackClass =
                runCatching { Class.forName("dev.lone.itemsadder.api.CustomStack") }.getOrNull()
                        ?: return null

        val byItemStack =
                customStackClass.methods.firstOrNull {
                    Modifier.isStatic(it.modifiers) &&
                            it.parameterCount == 1 &&
                            it.parameterTypes[0] == ItemStack::class.java &&
                            it.name == "byItemStack"
                }
                        ?: return null

        val customStack = runCatching { byItemStack.invoke(null, item) }.getOrNull() ?: return null
        return listOf("getNamespacedID", "getNamespacedId")
                .asSequence()
                .mapNotNull { methodName ->
                    customStack.javaClass.methods.firstOrNull {
                        it.parameterCount == 0 && it.name == methodName
                    }
                }
                .mapNotNull { method ->
                    runCatching { method.invoke(customStack) as? String }.getOrNull()
                }
                .firstOrNull { it.isNotBlank() }
    }

    /**
     * Создает ItemsAdder ItemStack без жесткой runtime-зависимости от ItemsAdder.
     */
    private fun createItemsAdderItemStack(itemsAdderId: String): ItemStack? {
        if (!itemsAdderLoaded) return null

        val customStackClass =
                runCatching { Class.forName("dev.lone.itemsadder.api.CustomStack") }.getOrNull()
                        ?: return null
        val customStack =
                runCatching {
                    customStackClass.getMethod("getInstance", String::class.java)
                            .invoke(null, itemsAdderId)
                }.getOrNull()
                        ?: return null

        return runCatching {
            customStack.javaClass.getMethod("getItemStack").invoke(customStack) as? ItemStack
        }.getOrNull()
    }

    /**
     * Собирает итоговый объект из подготовленных данных.
     */
    private fun buildVanillaItem(customItem: CustomItem): ItemStack {
        val builder = ItemBuilder(customItem.material).name(customItem.name)
        if (customItem.modelData != 0) {
            builder.modelData(customItem.modelData)
        }
        if (customItem.lore.isNotEmpty()) {
            builder.lore(*customItem.lore.toTypedArray())
        }
        val item = builder.build()
        if (customItem.material == Material.PLAYER_HEAD && !customItem.texture.isNullOrBlank()) {
            applySkullTexture(item, customItem.texture)
        }
        return item
    }

    internal fun mergeConfiguredLore(
        currentLore: List<String>?,
        configuredLore: List<String>
    ): List<String>? {
        if (configuredLore.isEmpty()) {
            return currentLore
        }

        if (currentLore.isNullOrEmpty()) {
            return configuredLore.toList()
        }

        val cleanedLore = currentLore.toMutableList()

        var index = 0

        while (index <= cleanedLore.size - configuredLore.size) {
            val endIndex = index + configuredLore.size

            if (cleanedLore.subList(index, endIndex) == configuredLore) {
                repeat(configuredLore.size) {
                    cleanedLore.removeAt(index)
                }
            } else {
                index++
            }
        }
        return configuredLore + cleanedLore
    }

    /**
     * Применяет base64-текстуру головы к предмету типа PLAYER_HEAD.
     */
    private fun applySkullTexture(item: ItemStack, texture: String) {
        val meta = item.itemMeta as? SkullMeta ?: return
        val profile = org.bukkit.Bukkit.createProfile(
            UUID.nameUUIDFromBytes("neuro-head:$texture".toByteArray(Charsets.UTF_8))
        )
        profile.setProperty(com.destroystokyo.paper.profile.ProfileProperty("textures", texture))
        meta.playerProfile = profile
        ItemMetaCorruptionProbe.logWrite("ItemManager.applySkullTexture", item)
        item.itemMeta = meta
    }

    /**
     * A head which only has an ItemsAdder definition has no valid vanilla appearance. Such a
     * fallback is deliberately marked as pending and must not enter normal NeuroTech processing.
     */
    internal fun requiresItemsAdderAppearance(customItem: CustomItem): Boolean {
        return customItem.material == Material.PLAYER_HEAD &&
            !customItem.itemsadderId.isNullOrBlank() &&
            customItem.texture.isNullOrBlank()
    }

    /**
     * Проверяет наличие состояния или свойства, важного для текущей логики.
     */
    fun hasCustomEnchant(item: ItemStack?, id: String): Boolean {
        return CustomEnchantManager.hasCustomEnchant(item, id)
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseEnchantEntry(entry: String): Pair<String, Int> {
        val raw = entry.trim()
        if (raw.isEmpty()) return "" to 1

        val lastColon = raw.lastIndexOf(':')
        if (lastColon <= 0 || lastColon == raw.length - 1) {
            return raw to 1
        }

        val maybeLevel = raw.substring(lastColon + 1).trim().toIntOrNull()
        if (maybeLevel == null) {
            return raw to 1
        }

        val id = raw.substring(0, lastColon).trim()
        return id to maybeLevel
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyVanillaEnchants(
            meta: org.bukkit.inventory.meta.ItemMeta,
            customItem: CustomItem
    ) {
        for (entry in customItem.enchantments) {
            val (id, level) = parseEnchantEntry(entry)
            val enchant = resolveEnchantment(id)
            if (enchant == null) {
                NeuroTech.instance.logger.warning(
                        "Unknown enchant '$entry' for item ${customItem.id}"
                )
                continue
            }
            meta.addEnchant(enchant, level, true)
        }
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyItemFlags(meta: org.bukkit.inventory.meta.ItemMeta, customItem: CustomItem) {
        if (customItem.itemFlags.isNotEmpty()) {
            for (flagName in customItem.itemFlags) {
                val flag = runCatching { ItemFlag.valueOf(flagName.uppercase().trim()) }.getOrNull()
                if (flag != null) {
                    meta.addItemFlags(flag)
                } else {
                    NeuroTech.instance.logger.warning(
                            "Unknown item flag '$flagName' for item ${customItem.id}"
                    )
                }
            }
        } else {
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES)
        }
        val hideEnchants =
                when (val raw = customItem.extraSettings["hide-enchants"]) {
                    is Boolean -> raw
                    is String -> raw.equals("true", true)
                    else -> false
                }
        if (hideEnchants) meta.addItemFlags(ItemFlag.HIDE_ENCHANTS)
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveEnchantment(id: String): Enchantment? {
        val trimmed = id.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.contains(":")) {
            val parts = trimmed.split(":", limit = 2)
            val namespace = parts[0].lowercase()
            val key = parts[1].lowercase()
            if (namespace == "minecraft") {
                return Enchantment.getByKey(NamespacedKey.minecraft(key))
            }
            return Enchantment.getByKey(NamespacedKey(namespace, key))
        }
        return Enchantment.getByKey(NamespacedKey.minecraft(trimmed.lowercase()))
                ?: Enchantment.getByName(trimmed.uppercase())
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyArmorAttributes(
            meta: org.bukkit.inventory.meta.ItemMeta,
            customItem: CustomItem
    ) {
        val slot = armorSlotFor(customItem) ?: return

        val armor = getDoubleSetting(customItem, "armor")
        if (armor != 0.0) {
            val uuid = UUID.nameUUIDFromBytes("neuro_armor_${customItem.id}_$slot".toByteArray())
            meta.addAttributeModifier(
                    Attribute.GENERIC_ARMOR,
                    AttributeModifier(
                            uuid,
                            "NeuroArmor",
                            armor,
                            AttributeModifier.Operation.ADD_NUMBER,
                            slot
                    )
            )
        }

        val toughness = getDoubleSetting(customItem, "armor-toughness")
        if (toughness != 0.0) {
            val uuid = UUID.nameUUIDFromBytes("neuro_tough_${customItem.id}_$slot".toByteArray())
            meta.addAttributeModifier(
                    Attribute.GENERIC_ARMOR_TOUGHNESS,
                    AttributeModifier(
                            uuid,
                            "NeuroToughness",
                            toughness,
                            AttributeModifier.Operation.ADD_NUMBER,
                            slot
                    )
            )
        }

        val knockback = getDoubleSetting(customItem, "knockback-resistance")
        if (knockback != 0.0) {
            val uuid =
                    UUID.nameUUIDFromBytes("neuro_knockback_${customItem.id}_$slot".toByteArray())
            meta.addAttributeModifier(
                    Attribute.GENERIC_KNOCKBACK_RESISTANCE,
                    AttributeModifier(
                            uuid,
                            "NeuroKnockback",
                            knockback,
                            AttributeModifier.Operation.ADD_NUMBER,
                            slot
                    )
            )
        }
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun armorSlotFor(customItem: CustomItem): EquipmentSlot? {
        return armorSlotFor(customItem.material, customItem.id)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun armorSlotFor(material: Material, itemId: String? = null): EquipmentSlot? {
        val name = material.name
        return when {
            itemId != null && (itemId.endsWith("_neirovisor") || itemId.endsWith("_helmet")) ->
                    EquipmentSlot.HEAD
            itemId != null && itemId.endsWith("_chestplate") -> EquipmentSlot.CHEST
            itemId != null && itemId.endsWith("_leggings") -> EquipmentSlot.LEGS
            itemId != null && itemId.endsWith("_boots") -> EquipmentSlot.FEET
            name.endsWith("_HELMET") -> EquipmentSlot.HEAD
            name.endsWith("_CHESTPLATE") -> EquipmentSlot.CHEST
            name.endsWith("_LEGGINGS") -> EquipmentSlot.LEGS
            name.endsWith("_BOOTS") -> EquipmentSlot.FEET
            else -> null
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getDoubleSetting(customItem: CustomItem, key: String): Double {
        val raw = customItem.extraSettings[key] ?: return 0.0
        return when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getIntSetting(customItem: CustomItem, key: String): Int {
        val raw = customItem.extraSettings[key] ?: return 0
        return when (raw) {
            is Number -> raw.toInt()
            is String -> raw.toIntOrNull() ?: 0
            else -> 0
        }
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyConfiguredCombatAttributes(
            meta: org.bukkit.inventory.meta.ItemMeta,
            customItem: CustomItem,
            actualMaterial: Material
    ) {
        val attackDamageRaw = customItem.extraSettings["attack-damage"]
        val attackDamage =
                when (attackDamageRaw) {
                    is Number -> attackDamageRaw.toDouble()
                    is String -> attackDamageRaw.toDoubleOrNull() ?: 0.0
                    else -> 0.0
                }

        val attackSpeedModifier = resolveHeldAttackSpeedModifier(customItem, actualMaterial) ?: 0.0

        // Только Neuro-модификаторы — чужие (ItemsAdder/ваниль) не трогаем.
        upsertHandModifier(
                meta = meta,
                attribute = Attribute.GENERIC_ATTACK_DAMAGE,
                uniqueId =
                        UUID.nameUUIDFromBytes(
                                "neuro_attack_damage_${customItem.id}".toByteArray()
                ),
                name = "NeuroAttackDamage",
                amount = attackDamage
        )

        upsertHandModifier(
                meta = meta,
                attribute = Attribute.GENERIC_ATTACK_SPEED,
                uniqueId =
                        UUID.nameUUIDFromBytes(
                                "neuro_attack_speed_${customItem.id}".toByteArray()
                        ),
                name = "NeuroAttackSpeed",
                amount = attackSpeedModifier
        )
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun upsertHandModifier(
            meta: org.bukkit.inventory.meta.ItemMeta,
            attribute: Attribute,
            uniqueId: UUID,
            name: String,
            amount: Double
    ) {
        meta.attributeModifiers?.get(attribute)?.filter { it.uniqueId == uniqueId }?.forEach {
            meta.removeAttributeModifier(attribute, it)
        }

        if (amount == 0.0) return

        meta.addAttributeModifier(
                attribute,
                AttributeModifier(
                        uniqueId,
                        name,
                        amount,
                        AttributeModifier.Operation.ADD_NUMBER,
                        EquipmentSlot.HAND
                )
        )
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    internal fun resolveHeldAttackSpeedModifier(
            customItem: CustomItem,
            actualMaterial: Material = customItem.material
    ): Double? {
        val desiredFinalSpeed = resolveDesiredAttackSpeed(customItem) ?: return null
        return desiredFinalSpeed - resolveVanillaAttackSpeed(actualMaterial)
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveDesiredAttackSpeed(customItem: CustomItem): Double? {
        resolveConfiguredAttackSpeedFinal(customItem)?.let {
            return it
        }
        val attackSpeedBonus = resolveConfiguredAttackSpeedBonus(customItem) ?: return null
        return resolveVanillaAttackSpeed(customItem.material) + attackSpeedBonus
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveConfiguredAttackSpeedFinal(customItem: CustomItem): Double? {
        val attackSpeedFinalRaw = customItem.extraSettings["attack-speed-final"] ?: return null
        return when (attackSpeedFinalRaw) {
            is Number -> attackSpeedFinalRaw.toDouble()
            is String -> attackSpeedFinalRaw.toDoubleOrNull()
            else -> null
        }
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveConfiguredAttackSpeedBonus(customItem: CustomItem): Double? {
        if (customItem.id == "resonator") {
            return NeuroTech.instance.tuningConfig.resonatorAttackSpeedBonus
        }

        if (!customItem.extraSettings.containsKey("attack-speed-bonus")) return null

        val attackSpeedBonusRaw = customItem.extraSettings["attack-speed-bonus"]
        return when (attackSpeedBonusRaw) {
            is Number -> attackSpeedBonusRaw.toDouble()
            is String -> attackSpeedBonusRaw.toDoubleOrNull()
            else -> null
        }
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveVanillaAttackSpeed(material: Material): Double {
        return when (material) {
            Material.WOODEN_SWORD,
            Material.STONE_SWORD,
            Material.IRON_SWORD,
            Material.GOLDEN_SWORD,
            Material.DIAMOND_SWORD,
            Material.NETHERITE_SWORD -> 1.6
            Material.WOODEN_SHOVEL,
            Material.STONE_SHOVEL,
            Material.IRON_SHOVEL,
            Material.GOLDEN_SHOVEL,
            Material.DIAMOND_SHOVEL,
            Material.NETHERITE_SHOVEL -> 1.0
            Material.WOODEN_PICKAXE,
            Material.STONE_PICKAXE,
            Material.IRON_PICKAXE,
            Material.GOLDEN_PICKAXE,
            Material.DIAMOND_PICKAXE,
            Material.NETHERITE_PICKAXE -> 1.2
            Material.WOODEN_AXE, Material.STONE_AXE -> 0.8
            Material.IRON_AXE -> 0.9
            Material.GOLDEN_AXE, Material.DIAMOND_AXE, Material.NETHERITE_AXE -> 1.0
            Material.WOODEN_HOE, Material.GOLDEN_HOE -> 1.0
            Material.STONE_HOE -> 2.0
            Material.IRON_HOE -> 3.0
            Material.DIAMOND_HOE, Material.NETHERITE_HOE -> 4.0
            Material.TRIDENT -> 1.1
            else -> 4.0
        }
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyVirtualDurability(
            meta: org.bukkit.inventory.meta.ItemMeta,
            customItem: CustomItem
    ) {
        if (!customItem.id.endsWith("_neirovisor") && !customItem.id.endsWith("_helmet")) return
        val max = getIntSetting(customItem, "virtual-durability")
        if (max <= 0) return
        meta.persistentDataContainer.set(Keys.VIRTUAL_DURABILITY, PersistentDataType.INTEGER, max)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isVirtualDurabilityItem(customItem: CustomItem): Boolean {
        val id = customItem.id
        if (id.endsWith("_neirovisor") || id.endsWith("_helmet")) {
            return getIntSetting(customItem, "virtual-durability") > 0
        }
        val helmetId =
                when {
                    id.endsWith("_chestplate") -> id.removeSuffix("_chestplate") + "_neirovisor"
                    id.endsWith("_leggings") -> id.removeSuffix("_leggings") + "_neirovisor"
                    id.endsWith("_boots") -> id.removeSuffix("_boots") + "_neirovisor"
                    else -> null
                }
        val helmet =
                (helmetId?.let { getItemById(it) }
                        ?: run {
                            val altHelmetId =
                                    when {
                                        id.endsWith("_chestplate") ->
                                                id.removeSuffix("_chestplate") + "_helmet"
                                        id.endsWith("_leggings") ->
                                                id.removeSuffix("_leggings") + "_helmet"
                                        id.endsWith("_boots") ->
                                                id.removeSuffix("_boots") + "_helmet"
                                        else -> null
                                    }
                            altHelmetId?.let { getItemById(it) }
                        })
                        ?: return false
        return getIntSetting(helmet, "virtual-durability") > 0
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyConfiguredDurability(
            item: ItemStack,
            meta: org.bukkit.inventory.meta.ItemMeta,
            customItem: CustomItem
    ) {
        val damageable = meta as? Damageable ?: return
        val configuredDurability = getIntSetting(customItem, "durability")
        if (configuredDurability <= 0) return
        val max = item.type.maxDurability.toInt()
        if (max <= 0) return
        val clamped = configuredDurability.coerceIn(1, max)
        damageable.damage = (max - clamped).coerceAtLeast(0)
    }
}
