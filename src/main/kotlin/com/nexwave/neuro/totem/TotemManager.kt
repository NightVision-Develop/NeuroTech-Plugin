package com.nexwave.neuro.totem

import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.UniqueItemRegionGuard
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.Player
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Координирует состояние и операции, связанные с модулем тотемов.
 */
object TotemManager {

    /**
     * Содержит логику, связанную с модулем тотемов.
     */
    internal data class PassiveAttributeSpec(
        val attribute: Attribute,
        val uuid: UUID,
        val name: String,
        val amount: Double,
        val operation: AttributeModifier.Operation,
        val slot: EquipmentSlot?
    )

    private val PLUS_ARMOR     = UUID.fromString("c1a76500-0002-0000-0000-000000000001")
    private val PLUS_HEALTH    = UUID.fromString("c1a76500-0002-0000-0000-000000000002")
    private val PLUS_ATTACK    = UUID.fromString("c1a76500-0002-0000-0000-000000000003")
    private val PLUS_ATK_SPEED = UUID.fromString("c1a76500-0002-0000-0000-000000000004")
    private val PLUS_SPEED     = UUID.fromString("c1a76500-0002-0000-0000-000000000005")

    private val HEALTH_HEALTH  = UUID.fromString("c1a76500-0002-0000-0000-000000000006")
    private val HEALTH_ARMOR   = UUID.fromString("c1a76500-0002-0000-0000-000000000007")
    private val HEALTH_SPEED   = UUID.fromString("c1a76500-0002-0000-0000-000000000008")

    private val DEFEND_KB      = UUID.fromString("c1a76500-0002-0000-0000-000000000009")
    private val DEFEND_TOUGH   = UUID.fromString("c1a76500-0002-0000-0000-00000000000a")
    private val DEFEND_ARMOR   = UUID.fromString("c1a76500-0002-0000-0000-00000000000b")
    private val DEFEND_ATTACK  = UUID.fromString("c1a76500-0002-0000-0000-00000000000c")

    private val ATTACK_ATTACK  = UUID.fromString("c1a76500-0002-0000-0000-00000000000d")
    private val ATTACK_ARMOR   = UUID.fromString("c1a76500-0002-0000-0000-00000000000e")
    private val ATTACK_ATK_SPD = UUID.fromString("c1a76500-0002-0000-0000-00000000000f")
    private val ATTACK_HEALTH  = UUID.fromString("c1a76500-0002-0000-0000-000000000010")

    private val FARM_SPEED     = UUID.fromString("c1a76500-0002-0000-0000-000000000011")
    private val FARM_LUCK      = UUID.fromString("c1a76500-0002-0000-0000-000000000012")

    private val LEGACY_ATTRIBUTE_UUIDS: Map<String, List<UUID>> = mapOf(
        "totem_reboot_plus" to listOf(PLUS_ARMOR, PLUS_HEALTH, PLUS_ATTACK, PLUS_ATK_SPEED, PLUS_SPEED),
        "totem_reboot_health" to listOf(HEALTH_HEALTH, HEALTH_ARMOR, HEALTH_SPEED),
        "totem_reboot_defend" to listOf(DEFEND_KB, DEFEND_TOUGH, DEFEND_ARMOR, DEFEND_ATTACK),
        "totem_reboot_attack" to listOf(ATTACK_ATTACK, ATTACK_ARMOR, ATTACK_ATK_SPD, ATTACK_HEALTH),
        "totem_reboot_farm" to listOf(FARM_SPEED, FARM_LUCK)
    )
    private const val TOTEM_MODIFIER_PREFIX = "NTTotem_"

    val ALL_MODIFIER_UUIDS: Set<UUID> = LEGACY_ATTRIBUTE_UUIDS.values.flatten().toSet()

    private const val SWAP_COOLDOWN_MS = 5000L

    private val activeTotemMap = mutableMapOf<UUID, Pair<String, EquipmentSlot?>>()

    private val lastAppliedAt  = mutableMapOf<UUID, Long>()

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getActiveTotemId(player: Player): String? {
        if (UniqueItemRegionGuard.isPlayerInBlockedRegion(player)) return null
        return activeTotemMap[player.uniqueId]?.first
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getSwapRemainingSeconds(player: Player): Double {
        return 0.0
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getHeldTotemId(player: Player): String? {
        val mainItem = player.inventory.itemInMainHand
        val mainId = if (UniqueItemRegionGuard.isUseBlocked(player, mainItem)) null else getNeuroId(mainItem)
        if (mainId != null && mainId.startsWith("totem_reboot_") && mainId != "totem_reboot_auto") return mainId

        val offItem = player.inventory.itemInOffHand
        val offId = if (UniqueItemRegionGuard.isUseBlocked(player, offItem)) null else getNeuroId(offItem)
        if (offId != null && offId.startsWith("totem_reboot_") && offId != "totem_reboot_auto") return offId

        return null
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    fun onHeldChanged(player: Player) {
        val uuid        = player.uniqueId
        val newTotemId  = getHeldTotemId(player)
        val newSlot     = if (newTotemId != null) getHeldTotemSlot(player, newTotemId) else null

        val currentInfo = activeTotemMap[uuid]
        val currentActive = currentInfo?.first
        val currentSlot = currentInfo?.second

        if (newTotemId == currentActive && newSlot == currentSlot) return

        if (newTotemId == null) {
            if (currentActive != null) {
                removeModifiers(player, currentActive)
                activeTotemMap.remove(uuid)
            }
            return
        }

        if (currentActive != null) {
            removeModifiers(player, currentActive)
        }
        applyModifiers(player, newTotemId)
        activeTotemMap[uuid] = newTotemId to newSlot
        lastAppliedAt[uuid]  = System.currentTimeMillis()
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun tick() {
        Bukkit.getOnlinePlayers().forEach(::onHeldChanged)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun removeAllModifiers(player: Player) {
        val uuid = player.uniqueId
        val active = activeTotemMap.remove(uuid)?.first
        if (active != null) removeModifiers(player, active)

        removeAllKnownModifiers(player)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun cleanupPlayer(uuid: UUID) {
        activeTotemMap.remove(uuid)
        lastAppliedAt.remove(uuid)
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    fun applyModifiers(player: Player, totemId: String) {
        val settings = ItemManager.getItemById(totemId)?.extraSettings ?: return
        val heldSlot = getHeldTotemSlot(player, totemId)
        for (spec in resolvePassiveAttributeSpecs(totemId, settings)) {
            if (!slotMatches(spec.slot, heldSlot)) continue
            addMod(player, spec.attribute, spec.uuid, spec.name, spec.amount, spec.operation)
        }
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun removeModifiers(player: Player, totemId: String) {
        removeConfiguredModifiers(player, totemId)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun removeAllKnownModifiers(player: Player) {
        for (attribute in Attribute.entries) {
            val attr = player.getAttribute(attribute) ?: continue
            val toRemove = attr.modifiers.filter { it.uniqueId in ALL_MODIFIER_UUIDS || it.name.startsWith(TOTEM_MODIFIER_PREFIX) }
            for (mod in toRemove) attr.removeModifier(mod)
        }
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun removeConfiguredModifiers(player: Player, totemId: String) {
        val legacyUuids = LEGACY_ATTRIBUTE_UUIDS[totemId].orEmpty().toSet()
        val prefix = modifierNamePrefix(totemId)
        for (attribute in Attribute.entries) {
            val attr = player.getAttribute(attribute) ?: continue
            val toRemove = attr.modifiers.filter { it.uniqueId in legacyUuids || it.name.startsWith(prefix) }
            for (modifier in toRemove) {
                attr.removeModifier(modifier)
            }
        }
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    internal fun resolvePassiveAttributeSpecs(totemId: String, settings: Map<String, Any>): List<PassiveAttributeSpec> {
        val configured = settings["passive-attributes"] as? List<*>
        if (!configured.isNullOrEmpty()) {
            return parseConfiguredPassiveAttributes(totemId, configured)
        }
        return resolveLegacyPassiveAttributeSpecs(totemId, settings)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    internal fun slotMatches(requiredSlot: EquipmentSlot?, heldSlot: EquipmentSlot?): Boolean {
        return requiredSlot == null || requiredSlot == heldSlot
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseConfiguredPassiveAttributes(totemId: String, configured: List<*>): List<PassiveAttributeSpec> {
        val specs = mutableListOf<PassiveAttributeSpec>()
        configured.forEachIndexed { index, raw ->
            val map = raw as? Map<*, *> ?: return@forEachIndexed
            val attributeName = map["attribute"]?.toString()?.trim()?.uppercase() ?: return@forEachIndexed
            val attribute = runCatching { Attribute.valueOf(attributeName) }.getOrNull() ?: return@forEachIndexed
            val amount = when (val value = map["amount"]) {
                is Number -> value.toDouble()
                is String -> value.toDoubleOrNull()
                else -> null
            } ?: return@forEachIndexed
            val operationName = map["operation"]?.toString()?.trim()?.uppercase() ?: "ADD_NUMBER"
            val operation = runCatching { AttributeModifier.Operation.valueOf(operationName) }.getOrNull()
                ?: AttributeModifier.Operation.ADD_NUMBER
            val slot = parseEquipmentSlot(map["slot"])
            specs += PassiveAttributeSpec(
                attribute = attribute,
                uuid = resolveModifierUuid(totemId, index),
                name = "${modifierNamePrefix(totemId)}${index}_${attribute.name}",
                amount = amount,
                operation = operation,
                slot = slot
            )
        }
        return specs
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveLegacyPassiveAttributeSpecs(totemId: String, settings: Map<String, Any>): List<PassiveAttributeSpec> {
        return when (totemId) {
            "totem_reboot_health" -> listOf(
                legacyPassiveAttributeSpec(totemId, 0, Attribute.GENERIC_MAX_HEALTH, getD(settings, "health-bonus", 8.0), AttributeModifier.Operation.ADD_NUMBER),
                legacyPassiveAttributeSpec(totemId, 1, Attribute.GENERIC_ARMOR, getD(settings, "armor-penalty", -2.0), AttributeModifier.Operation.ADD_NUMBER),
                legacyPassiveAttributeSpec(totemId, 2, Attribute.GENERIC_MOVEMENT_SPEED, getD(settings, "speed-penalty", -0.15), AttributeModifier.Operation.ADD_SCALAR)
            )
            "totem_reboot_defend" -> listOf(
                legacyPassiveAttributeSpec(totemId, 0, Attribute.GENERIC_KNOCKBACK_RESISTANCE, getD(settings, "knockback-resistance-bonus", 0.8), AttributeModifier.Operation.ADD_NUMBER),
                legacyPassiveAttributeSpec(totemId, 1, Attribute.GENERIC_ARMOR_TOUGHNESS, getD(settings, "armor-toughness-bonus", 4.0), AttributeModifier.Operation.ADD_NUMBER),
                legacyPassiveAttributeSpec(totemId, 2, Attribute.GENERIC_ARMOR, getD(settings, "armor-bonus", 4.0), AttributeModifier.Operation.ADD_NUMBER),
                legacyPassiveAttributeSpec(totemId, 3, Attribute.GENERIC_ATTACK_DAMAGE, getD(settings, "attack-penalty", -2.0), AttributeModifier.Operation.ADD_NUMBER)
            )
            "totem_reboot_attack" -> listOf(
                legacyPassiveAttributeSpec(totemId, 0, Attribute.GENERIC_ATTACK_DAMAGE, getD(settings, "attack-bonus", 4.0), AttributeModifier.Operation.ADD_NUMBER),
                legacyPassiveAttributeSpec(totemId, 1, Attribute.GENERIC_ARMOR, getD(settings, "armor-penalty", -3.0), AttributeModifier.Operation.ADD_NUMBER),
                legacyPassiveAttributeSpec(totemId, 2, Attribute.GENERIC_ATTACK_SPEED, getD(settings, "attack-speed-bonus", 0.15), AttributeModifier.Operation.ADD_SCALAR),
                legacyPassiveAttributeSpec(totemId, 3, Attribute.GENERIC_MAX_HEALTH, getD(settings, "health-penalty", -4.0), AttributeModifier.Operation.ADD_NUMBER)
            )
            "totem_reboot_farm" -> listOf(
                legacyPassiveAttributeSpec(totemId, 0, Attribute.GENERIC_MOVEMENT_SPEED, getD(settings, "speed-penalty", -0.4), AttributeModifier.Operation.ADD_SCALAR),
                legacyPassiveAttributeSpec(totemId, 1, Attribute.GENERIC_LUCK, getD(settings, "luck-bonus", 2.0), AttributeModifier.Operation.ADD_NUMBER)
            )
            else -> emptyList()
        }
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun legacyPassiveAttributeSpec(
        totemId: String,
        index: Int,
        attribute: Attribute,
        amount: Double,
        operation: AttributeModifier.Operation
    ): PassiveAttributeSpec {
        return PassiveAttributeSpec(
            attribute = attribute,
            uuid = resolveModifierUuid(totemId, index),
            name = "${modifierNamePrefix(totemId)}${index}_${attribute.name}",
            amount = amount,
            operation = operation,
            slot = null
        )
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveModifierUuid(totemId: String, index: Int): UUID {
        val legacy = LEGACY_ATTRIBUTE_UUIDS[totemId]?.getOrNull(index)
        if (legacy != null) return legacy
        return UUID.nameUUIDFromBytes("neuro:totem:$totemId:$index".toByteArray(StandardCharsets.UTF_8))
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun modifierNamePrefix(totemId: String): String {
        return "${TOTEM_MODIFIER_PREFIX}${totemId}_"
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseEquipmentSlot(value: Any?): EquipmentSlot? {
        return when (value?.toString()?.trim()?.uppercase()) {
            "HAND", "MAIN_HAND" -> EquipmentSlot.HAND
            "OFF_HAND", "OFFHAND" -> EquipmentSlot.OFF_HAND
            else -> null
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getHeldTotemSlot(player: Player, totemId: String): EquipmentSlot? {
        if (getNeuroId(player.inventory.itemInMainHand) == totemId) return EquipmentSlot.HAND
        if (getNeuroId(player.inventory.itemInOffHand) == totemId) return EquipmentSlot.OFF_HAND
        return null
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun addMod(player: Player, attribute: Attribute, uuid: UUID, name: String, value: Double, op: AttributeModifier.Operation) {
        val attr = player.getAttribute(attribute) ?: return
        if (attr.modifiers.any { it.uniqueId == uuid }) return
        attr.addModifier(AttributeModifier(uuid, name, value, op))
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getNeuroId(item: ItemStack?): String? {
        if (item == null || item.type == Material.AIR) return null
        if (!item.hasItemMeta()) return null
        return item.itemMeta!!.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getD(settings: Map<String, Any>, key: String, default: Double): Double {
        val v = settings[key] ?: return default
        return when (v) {
            is Number -> v.toDouble()
            is String -> v.toDoubleOrNull() ?: default
            else      -> default
        }
    }

}
