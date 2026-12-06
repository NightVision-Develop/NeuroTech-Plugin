package com.nexwave.neuro.manager

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.items.CustomItem
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.utils.CooldownHud
import org.bukkit.entity.Player
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.roundToLong

/**
 * Координирует состояние и операции, связанные с модулем внутренних менеджеров.
 */
object CooldownManager {

    private val cooldowns = mutableMapOf<UUID, MutableMap<String, Long>>()

    /**
     * Предоставляет типизированный доступ к настройкам модуля внутренних менеджеров.
     */
    private data class CooldownConfig(
        val enabled: Boolean,
        val itemDurationMs: Long,
        val groupDurationMs: Long,
        val hudSeconds: Int,
        val sendMessage: Boolean,
        val itemStorageId: String,
        val groupStorageId: String?
    )

    /**
     * Содержит логику, связанную с модулем внутренних менеджеров.
     */
    private data class ActiveCooldown(
        val expireAt: Long
    )

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getCooldownConfig(itemId: String, customCooldownKey: String): CooldownConfig? {
        val item = ItemManager.getItemById(itemId) ?: return null
        val enabled = getBooleanSetting(item, "cooldown-enabled", true)
        val baseSeconds = getDoubleSetting(item, customCooldownKey)
        val groupKey = resolveGroupKey(item, customCooldownKey)
        val multiplier = resolveGroupMultiplier(item, customCooldownKey)
        val itemSeconds = baseSeconds.coerceAtLeast(0.0)
        val itemDurationMs = (itemSeconds * 1000.0).roundToLong().coerceAtLeast(0L)
        val hudSeconds = if (itemSeconds <= 0.0) 0 else ceil(itemSeconds).toInt().coerceAtLeast(1)
        val sendMessage = getBooleanSetting(item, "send-cooldown-message", true)
        val itemStorageId = "$itemId:$customCooldownKey"
        val groupStorageId = groupKey
            ?.takeIf { it.isNotBlank() }
            ?.let { "group:${it.lowercase()}:$customCooldownKey" }
        val groupSeconds = if (groupStorageId == null) 0.0 else (baseSeconds * multiplier).coerceAtLeast(0.0)
        val groupDurationMs = (groupSeconds * 1000.0).roundToLong().coerceAtLeast(0L)
        return CooldownConfig(
            enabled = enabled,
            itemDurationMs = itemDurationMs,
            groupDurationMs = groupDurationMs,
            hudSeconds = hudSeconds,
            sendMessage = sendMessage,
            itemStorageId = itemStorageId,
            groupStorageId = groupStorageId
        )
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun checkAndSet(
        player: Player,
        itemId: String,
        customCooldownKey: String = "cooldown",
        messagePath: String = "energy.cooldown"
    ): Boolean {
        val cfg = getCooldownConfig(itemId, customCooldownKey) ?: return true
        if (!cfg.enabled || cfg.itemDurationMs <= 0L) return true
        val playerCooldowns = cooldowns.getOrPut(player.uniqueId) { mutableMapOf() }
        val currentTime = System.currentTimeMillis()
        val activeCooldown = resolveActiveCooldown(playerCooldowns, cfg, currentTime)

        if (activeCooldown != null) {
            if (cfg.sendMessage) {
                val timeLeft = (activeCooldown.expireAt - currentTime) / 1000.0
                CooldownHud.showBlocked(player, itemId, customCooldownKey, timeLeft, messagePath)
            }
            return false
        }

        val itemExpire = applyCooldownEntries(playerCooldowns, cfg, currentTime)
        startHud(player, itemId, customCooldownKey, currentTime, itemExpire, cfg.hudSeconds)
        return true
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isOnCooldown(
        player: Player,
        itemId: String,
        customCooldownKey: String = "cooldown",
        sendMessageIfActive: Boolean = true,
        messagePath: String = "energy.cooldown"
    ): Boolean {
        val cfg = getCooldownConfig(itemId, customCooldownKey) ?: return false
        if (!cfg.enabled || cfg.itemDurationMs <= 0L) return false

        val playerCooldowns = cooldowns[player.uniqueId] ?: return false
        val currentTime = System.currentTimeMillis()
        val activeCooldown = resolveActiveCooldown(playerCooldowns, cfg, currentTime) ?: return false

        if (sendMessageIfActive && cfg.sendMessage) {
            val timeLeft = (activeCooldown.expireAt - currentTime) / 1000.0
            val timeStr = String.format("%.1f", timeLeft)
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage(messagePath, mapOf("time" to timeStr)))
        }
        return true
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun cleanup(uuid: UUID) {
        cooldowns.remove(uuid)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun setCooldown(player: Player, itemId: String, customCooldownKey: String = "cooldown") {
        val cfg = getCooldownConfig(itemId, customCooldownKey) ?: return
        if (!cfg.enabled || cfg.itemDurationMs <= 0L) return

        val playerCooldowns = cooldowns.getOrPut(player.uniqueId) { mutableMapOf() }
        val currentTime = System.currentTimeMillis()
        val itemExpire = applyCooldownEntries(playerCooldowns, cfg, currentTime)
        startHud(player, itemId, customCooldownKey, currentTime, itemExpire, cfg.hudSeconds)
    }

    /**
     * Возвращает storage-id cooldown-group для указанного предмета и ключа кулдауна.
     */
    fun getGroupStorageId(itemId: String, customCooldownKey: String): String? {
        return getCooldownConfig(itemId, customCooldownKey)?.groupStorageId
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveActiveCooldown(
        playerCooldowns: Map<String, Long>,
        cfg: CooldownConfig,
        currentTime: Long
    ): ActiveCooldown? {
        val itemExpireAt = playerCooldowns.getOrDefault(cfg.itemStorageId, 0L)
        val groupExpireAt = cfg.groupStorageId?.let { playerCooldowns.getOrDefault(it, 0L) } ?: 0L
        val activeExpireAt = maxOf(itemExpireAt, groupExpireAt)
        return if (currentTime < activeExpireAt) ActiveCooldown(activeExpireAt) else null
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyCooldownEntries(
        playerCooldowns: MutableMap<String, Long>,
        cfg: CooldownConfig,
        currentTime: Long
    ): Long {
        val itemExpireAt = applyCooldown(
            playerCooldowns = playerCooldowns,
            storageId = cfg.itemStorageId,
            durationMs = cfg.itemDurationMs,
            currentTime = currentTime
        )
        cfg.groupStorageId?.let { groupStorageId ->
            applyCooldown(
                playerCooldowns = playerCooldowns,
                storageId = groupStorageId,
                durationMs = cfg.groupDurationMs,
                currentTime = currentTime
            )
        }
        return itemExpireAt
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyCooldown(
        playerCooldowns: MutableMap<String, Long>,
        storageId: String,
        durationMs: Long,
        currentTime: Long
    ): Long {
        if (durationMs <= 0L) return playerCooldowns.getOrDefault(storageId, 0L)
        val newExpireAt = currentTime + durationMs
        val finalExpireAt = maxOf(playerCooldowns.getOrDefault(storageId, 0L), newExpireAt)
        playerCooldowns[storageId] = finalExpireAt
        return finalExpireAt
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun startHud(
        player: Player,
        itemId: String,
        customCooldownKey: String,
        currentTime: Long,
        expireAt: Long,
        fallbackHudSeconds: Int
    ) {
        val remainingMs = (expireAt - currentTime).coerceAtLeast(0L)
        val hudSeconds = if (remainingMs <= 0L) {
            fallbackHudSeconds
        } else {
            ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
        }
        CooldownHud.start(player, itemId, customCooldownKey, hudSeconds, getGroupStorageId(itemId, customCooldownKey))
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveGroupKey(item: CustomItem, customCooldownKey: String): String? {
        val specific = getStringSetting(item, "$customCooldownKey-group")
        if (!specific.isNullOrBlank()) return specific
        if (customCooldownKey != "cooldown") {
            val fallback = getStringSetting(item, "cooldown-group")
            if (!fallback.isNullOrBlank()) return fallback
        }
        return null
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveGroupMultiplier(item: CustomItem, customCooldownKey: String): Double {
        val specific = getDoubleSetting(item, "$customCooldownKey-group-multiplier")
        if (specific > 0.0) return specific
        if (customCooldownKey != "cooldown") {
            val fallback = getDoubleSetting(item, "cooldown-group-multiplier")
            if (fallback > 0.0) return fallback
        }
        return 1.0
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getBooleanSetting(item: CustomItem, key: String, default: Boolean): Boolean {
        return when (val raw = item.extraSettings[key]) {
            is Boolean -> raw
            is Number -> raw.toInt() != 0
            is String -> when {
                raw.equals("true", true) || raw == "1" -> true
                raw.equals("false", true) || raw == "0" -> false
                else -> default
            }
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getDoubleSetting(item: CustomItem, key: String): Double {
        return when (val raw = item.extraSettings[key]) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull() ?: 0.0
            else -> 0.0
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getStringSetting(item: CustomItem, key: String): String? {
        return when (val raw = item.extraSettings[key]) {
            is String -> raw.trim()
            else -> null
        }
    }
}
