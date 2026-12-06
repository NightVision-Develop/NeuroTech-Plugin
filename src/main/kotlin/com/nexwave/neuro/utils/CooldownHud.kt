package com.nexwave.neuro.utils

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.hud.ArmorDurabilityHud
import com.nexwave.neuro.items.ItemManager
import org.bukkit.Material
import org.bukkit.entity.Player
import java.util.Locale
import java.util.UUID

/**
 * Содержит логику, связанную с модулем вспомогательной логики.
 */
object CooldownHud {

    /**
     * Содержит логику, связанную с модулем вспомогательной логики.
     */
    private data class Entry(
        val itemId: String,
        val key: String,
        val groupStorageId: String?,
        var expireAt: Long
    )

    /**
     * Содержит логику, связанную с модулем вспомогательной логики.
     */
    private data class ExtraLine(
        val text: String,
        var expireAt: Long
    )

    private val entries: MutableMap<UUID, MutableMap<String, Entry>> = mutableMapOf()
    private val extraLines: MutableMap<UUID, ExtraLine> = mutableMapOf()

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun start(player: Player, itemId: String, key: String, durationSeconds: Int, groupStorageId: String?) {
        if (durationSeconds <= 0) return
        val now = System.currentTimeMillis()
        val expireAt = now + durationSeconds * 1000L
        val playerEntries = entries.getOrPut(player.uniqueId) { mutableMapOf() }
        val id = "$itemId:$key"
        playerEntries[id] = Entry(itemId, key, groupStorageId, expireAt)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    @Suppress("UNUSED_PARAMETER")
    fun showBlocked(
        player: Player,
        _itemId: String,
        _key: String,
        remainingSeconds: Double,
        messagePath: String = "energy.cooldown"
    ) {
        if (remainingSeconds <= 0.0) return
        val msg = NeuroTech.instance.messagesConfig.getMessage(
            messagePath,
            mapOf("time" to formatSeconds(remainingSeconds))
        )
        player.sendActionBarCompat(msg)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun setExtraLine(player: Player, text: String, durationMs: Long = 1500L) {
        if (text.isBlank()) return
        val expireAt = System.currentTimeMillis() + durationMs.coerceAtLeast(1L)
        extraLines[player.uniqueId] = ExtraLine(text.colorize(), expireAt)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun clearExtraLine(player: Player) {
        extraLines.remove(player.uniqueId)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    fun tick() {
        val now = System.currentTimeMillis()
        for (player in NeuroTech.instance.server.onlinePlayers) {
            ArmorDurabilityHud.tick(player)

            val extraText = getExtraText(player.uniqueId, now)
            val cooldownText = getCooldownText(player, now)
            val separator = NeuroTech.instance.tuningConfig.hudSeparator.colorize()

            val parts = listOfNotNull(extraText, cooldownText)
            if (parts.isEmpty()) continue
            val hudText = parts.joinToString(" $separator ")

            player.sendActionBarCompat(hudText)
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getExtraText(uuid: UUID, now: Long): String? {
        val entry = extraLines[uuid] ?: return null
        if (entry.expireAt <= now) {
            extraLines.remove(uuid)
            return null
        }
        return entry.text
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getCooldownText(player: Player, now: Long): String? {
        val map = entries[player.uniqueId] ?: return null
        val active = map.values.filter { it.expireAt > now }
        if (active.isEmpty()) {
            entries.remove(player.uniqueId)
            return null
        }

        val relevantItemIds = collectRelevantItemIds(player)
        val visible = active.filter { entry ->
            entry.itemId in relevantItemIds
        }
        if (visible.isEmpty()) return null

        val closest = visible.minByOrNull { it.expireAt } ?: return null
        val remaining = (closest.expireAt - now) / 1000.0
        return NeuroTech.instance.messagesConfig.getMessage(
            "energy.cooldown",
            mapOf("time" to formatSeconds(remaining))
        )
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun formatSeconds(value: Double): String {
        val decimals = NeuroTech.instance.tuningConfig.hudTimeDecimals.coerceIn(0, 3)
        return String.format(Locale.US, "%.${decimals}f", value)
    }

    /**
     * Собирает релевантные custom item id из рук и надетой брони игрока.
     */
    private fun collectRelevantItemIds(player: Player): Set<String> {
        val relevantItems = buildList {
            add(player.inventory.itemInMainHand)
            add(player.inventory.itemInOffHand)
            addAll(player.inventory.armorContents)
        }

        return relevantItems.asSequence()
            .filterNotNull()
            .filter { it.type != Material.AIR }
            .mapNotNull { ItemManager.resolveCustomItemId(it) }
            .toSet()
    }
}
