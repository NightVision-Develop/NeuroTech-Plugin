package com.nexwave.neuro.enchantments

import com.nexwave.neuro.NeuroTech
import com.sk89q.worldedit.bukkit.BukkitAdapter
import com.sk89q.worldedit.math.BlockVector3
import com.sk89q.worldguard.WorldGuard
import com.sk89q.worldguard.bukkit.WorldGuardPlugin
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.block.Block
import org.bukkit.entity.Player

/**
 * Инкапсулирует сервисную логику модуля кастомных чар.
 */
object RegionProtectionService {

    private const val GLOBAL_REGION_ID = "__global__"

    private var worldGuardWarned = false

    /**
     * Проверяет, допустимо ли действие в текущем контексте.
     */
    fun canBreakBlock(player: Player, block: Block, allowedForeignRegions: Set<String> = emptySet()): Boolean {
        val wgPlugin = Bukkit.getPluginManager().getPlugin("WorldGuard") as? WorldGuardPlugin ?: return true
        if (!wgPlugin.isEnabled) return true

        val regionContainer = runCatching { WorldGuard.getInstance().platform.regionContainer }.getOrNull()
        if (regionContainer == null) {
            warnWorldGuardAccess()
            return true
        }
        val regionManager = regionContainer.get(BukkitAdapter.adapt(block.world)) ?: return true
        val regions = regionManager.getApplicableRegions(BlockVector3.at(block.x, block.y, block.z))

        var hasRegions = false
        val localPlayer = wgPlugin.wrapPlayer(player)
        for (region in regions) {
            if (region.id.equals(GLOBAL_REGION_ID, ignoreCase = true)) continue
            hasRegions = true
            val isTrusted = region.isOwner(localPlayer) || region.isMember(localPlayer)
            if (isTrusted) continue
            if (allowedForeignRegions.contains(region.id.lowercase())) continue
            return false
        }

        if (!hasRegions) return true
        return true
    }

    /**
     * Проверяет, допустимо ли действие в текущем контексте.
     */
    fun canUseCrusherAt(player: Player, block: Block, allowedForeignRegions: Set<String>): Boolean {
        return canBreakBlock(player, block, allowedForeignRegions)
    }

    /** Returns lowercase WorldGuard region IDs at a location, excluding __global__. */
    fun getRegionIds(location: Location): Set<String> {
        val world = location.world ?: return emptySet()
        val wgPlugin = Bukkit.getPluginManager().getPlugin("WorldGuard") as? WorldGuardPlugin
            ?: return emptySet()
        if (!wgPlugin.isEnabled) return emptySet()

        val regionContainer = runCatching {
            WorldGuard.getInstance().platform.regionContainer
        }.getOrNull() ?: run {
            warnWorldGuardAccess()
            return emptySet()
        }
        val regionManager = regionContainer.get(BukkitAdapter.adapt(world)) ?: return emptySet()
        return regionManager
            .getApplicableRegions(BlockVector3.at(location.blockX, location.blockY, location.blockZ))
            .asSequence()
            .map { it.id.lowercase() }
            .filterNot { it == GLOBAL_REGION_ID }
            .toSet()
    }

    /** Взрывы разрешены вне регионов и в регионах, ID которых начинается с ar. */
    fun isExplosionBlocked(location: Location): Boolean =
        getRegionIds(location).any { !it.startsWith("ar") }

    /**
     * True, если точка пересекается с любым из [protectedRegionIds] (WorldGuard).
     * Пустой список → всегда false. Без WorldGuard → false (взрыв не режем).
     */
    fun isInProtectedRegion(location: Location, protectedRegionIds: Collection<String>): Boolean {
        if (protectedRegionIds.isEmpty()) return false
        val protected = protectedRegionIds
            .asSequence()
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
        if (protected.isEmpty()) return false
        return getRegionIds(location).any { it in protected }
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun warnWorldGuardAccess() {
        if (worldGuardWarned) return
        worldGuardWarned = true
        NeuroTech.instance.logger.warning("RegionProtectionService: failed to read WorldGuard regions, falling back to allowed behavior.")
    }
}
