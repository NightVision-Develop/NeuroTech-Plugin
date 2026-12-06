package com.nexwave.neuro.items

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.enchantments.RegionProtectionService
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import java.util.UUID

/** Central policy for using non-stackable/unique NeuroTech items in protected regions. */
object UniqueItemRegionGuard {
    private const val MESSAGE_COOLDOWN_MS = 1_000L
    private val lastMessageAt = mutableMapOf<UUID, Long>()

    fun isUnique(item: ItemStack?): Boolean {
        if (item == null || item.type == Material.AIR) return false
        return !item.itemMeta?.persistentDataContainer
            ?.get(Keys.UNIQUE_ITEM_ID, PersistentDataType.STRING)
            .isNullOrBlank()
    }

    fun isUseBlocked(player: Player, item: ItemStack?): Boolean {
        if (!isUnique(item)) return false
        return isPlayerInBlockedRegion(player)
    }

    fun isPlayerInBlockedRegion(player: Player): Boolean {
        val configured = normalizedRegionIds(
            NeuroTech.instance.mainConfig.uniqueItemBlockedRegions
        )
        if (configured.isEmpty()) return false
        return intersectsBlockedRegions(
            RegionProtectionService.getRegionIds(player.location),
            configured
        )
    }

    fun denyAndNotify(player: Player, item: ItemStack?): Boolean {
        if (!isUseBlocked(player, item)) return false
        val now = System.currentTimeMillis()
        val previous = lastMessageAt[player.uniqueId] ?: 0L
        if (now - previous >= MESSAGE_COOLDOWN_MS) {
            lastMessageAt[player.uniqueId] = now
            player.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage("unique-items.region-blocked")
            )
        }
        return true
    }

    internal fun normalizedRegionIds(regionIds: Collection<String>): Set<String> =
        regionIds.asSequence()
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

    internal fun intersectsBlockedRegions(
        activeRegionIds: Collection<String>,
        blockedRegionIds: Collection<String>
    ): Boolean {
        val blocked = normalizedRegionIds(blockedRegionIds)
        return activeRegionIds.any { it.trim().lowercase() in blocked }
    }

    fun cleanup(playerId: UUID) {
        lastMessageAt.remove(playerId)
    }
}
