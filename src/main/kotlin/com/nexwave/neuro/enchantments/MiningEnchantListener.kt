package com.nexwave.neuro.enchantments

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.mining.BulldozerModeManager
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.block.Block
import org.bukkit.block.BlockFace
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockDropItemEvent
import org.bukkit.event.player.PlayerItemBreakEvent
import org.bukkit.event.player.PlayerItemDamageEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.Damageable
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.enchantments.Enchantment
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom
import kotlin.math.roundToInt

/**
 * Содержит обработчики игровых событий для модуля кастомных чар.
 */
class MiningEnchantListener : Listener {

    private val miningChainGuard = mutableSetOf<UUID>()
    private val miningInternalBreakGuard = mutableSetOf<UUID>()
    private val smeltCache = mutableMapOf<Material, Material?>()

    /**
     * Обрабатывает событие `BlockBreakEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onBlockBreak(event: BlockBreakEvent) {
        val player = event.player
        val tool = player.inventory.itemInMainHand
        if (tool.type == Material.AIR) return
        if (miningInternalBreakGuard.contains(player.uniqueId)) return

        val expMiner = CustomEnchantManager.getCustomEnchantLevel(tool, "experienced_miner")
        if (expMiner > 0 && isOre(event.block.type)) {
            val multiplier = EnchantSettings.getLevelDouble("experienced_miner", expMiner, "exp-multiplier", when (expMiner) {
                1 -> 1.5
                2 -> 2.0
                else -> 3.0
            })
            event.expToDrop = (event.expToDrop * multiplier).roundToInt().coerceAtLeast(event.expToDrop)
        }

        val sharpened = CustomEnchantManager.getCustomEnchantLevel(tool, "sharpened_blade")
        if (sharpened > 0) {
            val chance = EnchantSettings.getLevelDouble("sharpened_blade", sharpened, "chance", if (sharpened == 1) 0.5 else 1.0)
            if (ThreadLocalRandom.current().nextDouble() <= chance.coerceIn(0.0, 1.0)) {
                val drops = event.block.getDrops(tool, player)
                if (drops.isNotEmpty()) {
                    val smelted = drops.map { smeltDrop(it) }
                    val changed = smelted.zip(drops).any { (a, b) -> a.type != b.type }
                    if (changed) {
                        event.isDropItems = false
                        val loc = event.block.location.add(0.5, 0.5, 0.5)
                        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                            dropItemsWithMagnet(player, loc, smelted, tool)
                        })
                    }
                }
            }
        }

        val chain = CustomEnchantManager.getCustomEnchantLevel(tool, "chain_blade")
        if (chain > 0 && isOre(event.block.type) && miningChainGuard.add(player.uniqueId)) {
            try {
                val limit = EnchantSettings.getLevelInt("chain_blade", chain, "max-blocks", when (chain) {
                    1 -> 3
                    2 -> 5
                    3 -> 8
                    else -> 12
                }).coerceAtLeast(1)
                val blocks = collectConnectedOreBlocks(event.block, limit)
                if (blocks.isNotEmpty()) {
                    Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                        for (block in blocks) {
                            if (block.type == Material.AIR) continue
                            if (!canAutoBreak(block)) continue
                            if (!RegionProtectionService.canBreakBlock(player, block)) continue
                            if (!tryBreakAsPlayer(player, block, tool)) continue
                        }
                    })
                }
            } finally {
                miningChainGuard.remove(player.uniqueId)
            }
        }

        val crusher = CustomEnchantManager.getCustomEnchantLevel(tool, "crusher")
        if (crusher > 0 &&
            BulldozerModeManager.isEnabled(tool) &&
            miningChainGuard.add(player.uniqueId)
        ) {
            try {
                val size = EnchantSettings.getLevelInt("crusher", crusher, "size", if (crusher == 1) 2 else 3).coerceAtLeast(2)
                val nonBreakable = getCrusherNonBreakableMaterials()
                val allowedRegions = EnchantSettings.getStringList("crusher", "allowed-regions", emptyList())
                    .map { it.trim().lowercase() }
                    .filter { it.isNotBlank() }
                    .toSet()
                val blocks = collectFacingSquare(event.block, player, size)
                blocks.remove(event.block)
                for (block in blocks) {
                    if (block.type == Material.AIR) continue
                    if (!canAutoBreak(block, nonBreakable)) continue
                    if (!RegionProtectionService.canBreakBlock(player, block, allowedRegions)) continue
                    if (!tryBreakAsPlayer(player, block, tool)) continue
                    if (!damageCrusherTool(player)) break
                }
            } finally {
                miningChainGuard.remove(player.uniqueId)
            }
        }

        val grader = CustomEnchantManager.getCustomEnchantLevel(tool, "grader")
        if (grader > 0 && miningChainGuard.add(player.uniqueId)) {
            try {
                val size = EnchantSettings.getLevelInt("grader", grader, "size", when (grader) {
                    1 -> 2
                    2 -> 3
                    3 -> 4
                    else -> 5
                }).coerceAtLeast(2)
                val blocks = collectHorizontalSquare(event.block, size)
                blocks.remove(event.block)
                if (blocks.isNotEmpty()) {
                    Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                        for (block in blocks) {
                            if (block.type == Material.AIR) continue
                            if (!isFallingMaterial(block.type)) continue
                            if (!canAutoBreak(block)) continue
                            if (!RegionProtectionService.canBreakBlock(player, block)) continue
                            if (!tryBreakAsPlayer(player, block, tool)) continue
                        }
                    })
                }
            } finally {
                miningChainGuard.remove(player.uniqueId)
            }
        }
    }

    /**
     * Обрабатывает событие `BlockDropItemEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onBlockDrop(event: BlockDropItemEvent) {
        val player = event.player
        val tool = player.inventory.itemInMainHand

        val cleanMining = ItemManager.hasCustomEnchant(tool, "clean_mining")
        val magnet = ItemManager.hasCustomEnchant(tool, "magnet")
        if (!cleanMining && !magnet) return

        if (cleanMining) {
            val trash = EnchantSettings.getStringList(
                "clean_mining",
                "trash-materials",
                listOf(
                    "STONE", "COBBLESTONE", "DIRT", "GRAVEL", "SAND", "RED_SAND",
                    "OAK_SAPLING", "SPRUCE_SAPLING", "BIRCH_SAPLING",
                    "JUNGLE_SAPLING", "ACACIA_SAPLING", "DARK_OAK_SAPLING"
                )
            ).map { it.uppercase() }.toSet()

            event.items.removeIf { dropped ->
                val material = dropped.itemStack.type.name
                if (!trash.contains(material)) return@removeIf false
                dropped.remove()
                true
            }
        }

        if (magnet) {
            val iterator = event.items.iterator()
            while (iterator.hasNext()) {
                val dropped = iterator.next()
                val stack = dropped.itemStack
                if (!canStoreFully(player, stack)) continue
                val leftovers = player.inventory.addItem(stack)
                if (leftovers.isEmpty()) {
                    dropped.remove()
                    iterator.remove()
                }
            }
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun dropItemsWithMagnet(player: org.bukkit.entity.Player, location: org.bukkit.Location, drops: List<ItemStack>, tool: ItemStack) {
        val magnet = ItemManager.hasCustomEnchant(tool, "magnet")
        for (drop in drops) {
            if (magnet && canStoreFully(player, drop)) {
                val leftovers = player.inventory.addItem(drop)
                if (leftovers.isEmpty()) continue
                leftovers.values.forEach { location.world?.dropItemNaturally(location, it) }
                continue
            }
            location.world?.dropItemNaturally(location, drop)
        }
    }

    /**
     * Проверяет, допустимо ли действие в текущем контексте.
     */
    private fun canStoreFully(player: org.bukkit.entity.Player, stack: ItemStack): Boolean {
        var remaining = stack.amount
        val maxStack = stack.maxStackSize.coerceAtLeast(1)

        for (slot in player.inventory.storageContents) {
            if (slot == null || slot.type == Material.AIR) {
                remaining -= maxStack
            } else if (slot.isSimilar(stack)) {
                remaining -= (maxStack - slot.amount).coerceAtLeast(0)
            }
            if (remaining <= 0) return true
        }
        return false
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun smeltDrop(drop: ItemStack): ItemStack {
        val output = smeltCache.getOrPut(drop.type) {
            when (drop.type) {
                Material.IRON_ORE -> Material.IRON_INGOT
                Material.GOLD_ORE -> Material.GOLD_INGOT
                Material.NETHER_GOLD_ORE -> Material.GOLD_NUGGET
                Material.ANCIENT_DEBRIS -> Material.NETHERITE_SCRAP
                Material.SAND, Material.RED_SAND -> Material.GLASS
                else -> null
            }
        } ?: return drop.clone()

        val out = ItemStack(output)
        out.amount = drop.amount
        return out
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun collectConnectedOreBlocks(origin: Block, limit: Int): List<Block> {
        val family = oreFamily(origin.type) ?: return emptyList()
        val visited = mutableSetOf<Block>()
        val queue = ArrayDeque<Block>()
        val result = mutableListOf<Block>()

        queue.add(origin)
        visited.add(origin)

        while (queue.isNotEmpty() && result.size < limit) {
            val current = queue.removeFirst()
            if (current != origin) {
                result += current
            }
            for (face in org.bukkit.block.BlockFace.values()) {
                if (face.modX + face.modY + face.modZ == 0) continue
                if (kotlin.math.abs(face.modX) + kotlin.math.abs(face.modY) + kotlin.math.abs(face.modZ) != 1) continue
                val near = current.getRelative(face)
                if (near in visited) continue
                visited += near
                if (oreFamily(near.type) == family) {
                    queue.add(near)
                }
            }
        }
        return result
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun collectFacingSquare(center: Block, player: Player, size: Int): MutableList<Block> {
        val blocks = mutableListOf<Block>()
        val start = if (size % 2 == 0) -(size / 2) + 1 else -(size / 2)
        val end = size / 2

        val pitch = player.location.pitch

        val (axisA, axisB) = if (pitch >= 45f || pitch <= -45f) {

            Pair(intArrayOf(1, 0, 0), intArrayOf(0, 0, 1))
        } else when (player.facing) {
            BlockFace.NORTH, BlockFace.SOUTH ->

                Pair(intArrayOf(1, 0, 0), intArrayOf(0, 1, 0))
            else ->

                Pair(intArrayOf(0, 0, 1), intArrayOf(0, 1, 0))
        }

        for (a in start..end) {
            for (b in start..end) {
                val dx = a * axisA[0] + b * axisB[0]
                val dy = a * axisA[1] + b * axisB[1]
                val dz = a * axisA[2] + b * axisB[2]
                blocks += center.getRelative(dx, dy, dz)
            }
        }
        return blocks
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun collectHorizontalSquare(center: Block, size: Int): MutableList<Block> {
        val blocks = mutableListOf<Block>()
        val start = if (size % 2 == 0) -(size / 2) + 1 else -(size / 2)
        val end = if (size % 2 == 0) (size / 2) else (size / 2)
        for (dx in start..end) {
            for (dz in start..end) {
                blocks += center.getRelative(dx, 0, dz)
            }
        }
        return blocks
    }

    /**
     * Проверяет, допустимо ли действие в текущем контексте.
     */
    private fun canAutoBreak(block: Block): Boolean {
        return canAutoBreak(block, emptySet())
    }

    /**
     * Проверяет, допустимо ли действие в текущем контексте.
     */
    private fun canAutoBreak(block: Block, blockedMaterials: Set<Material>): Boolean {
        return block.type != Material.AIR &&
            block.type != Material.BEDROCK &&
            block.type != Material.BARRIER &&
            block.type != Material.END_PORTAL_FRAME &&
            !blockedMaterials.contains(block.type)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getCrusherNonBreakableMaterials(): Set<Material> {
        val blocked = mutableSetOf(
            Material.BEDROCK,
            Material.BARRIER,
            Material.END_PORTAL_FRAME
        )
        val configured = EnchantSettings.getStringList("crusher", "non-breakable-blocks", emptyList())
        for (entry in configured) {
            val material = Material.matchMaterial(entry.trim().uppercase()) ?: continue
            blocked += material
        }
        return blocked
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun tryBreakAsPlayer(player: Player, block: Block, tool: ItemStack): Boolean {
        if (block.type == Material.AIR) return false

        val uuid = player.uniqueId
        if (!miningInternalBreakGuard.add(uuid)) return false
        try {
            val breakEvent = BlockBreakEvent(block, player)
            Bukkit.getPluginManager().callEvent(breakEvent)
            if (breakEvent.isCancelled) return false

            if (breakEvent.isDropItems) {
                val broken = block.breakNaturally(tool)
                if (!broken && block.type != Material.AIR) {
                    block.type = Material.AIR
                }
            } else {
                block.type = Material.AIR
            }
            return true
        } finally {
            miningInternalBreakGuard.remove(uuid)
        }
    }

    /** Начисляет обычный износ за блок, дополнительно сломанный Дробителем. */
    private fun damageCrusherTool(player: Player): Boolean {
        if (player.gameMode == GameMode.CREATIVE) return true
        val tool = player.inventory.itemInMainHand
        val meta = tool.itemMeta as? Damageable ?: return true
        val maxDurability = tool.type.maxDurability.toInt()
        if (maxDurability <= 0 || (meta as ItemMeta).isUnbreakable) return true

        val unbreaking = tool.getEnchantmentLevel(Enchantment.DURABILITY)
        if (unbreaking > 0 && ThreadLocalRandom.current().nextInt(unbreaking + 1) != 0) return true

        val damageEvent = PlayerItemDamageEvent(player, tool, 1)
        Bukkit.getPluginManager().callEvent(damageEvent)
        if (damageEvent.isCancelled || damageEvent.damage <= 0) return true

        val newDamage = meta.damage + damageEvent.damage
        if (newDamage >= maxDurability) {
            Bukkit.getPluginManager().callEvent(PlayerItemBreakEvent(player, tool.clone()))
            player.inventory.setItemInMainHand(null)
            return false
        }

        meta.damage = newDamage
        tool.itemMeta = meta
        player.inventory.setItemInMainHand(tool)
        return true
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isFallingMaterial(type: Material): Boolean {
        if (type == Material.SAND || type == Material.RED_SAND || type == Material.GRAVEL) return true
        if (type == Material.ANVIL || type == Material.CHIPPED_ANVIL || type == Material.DAMAGED_ANVIL) return true
        return type.name.endsWith("_CONCRETE_POWDER")
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isOre(type: Material): Boolean {
        return oreFamily(type) != null
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun oreFamily(type: Material): String? {
        return when (type) {
            Material.COAL_ORE -> "coal"
            Material.IRON_ORE -> "iron"
            Material.GOLD_ORE -> "gold"
            Material.DIAMOND_ORE -> "diamond"
            Material.EMERALD_ORE -> "emerald"
            Material.LAPIS_ORE -> "lapis"
            Material.REDSTONE_ORE -> "redstone"
            Material.NETHER_QUARTZ_ORE -> "quartz"
            Material.NETHER_GOLD_ORE -> "nether_gold"
            Material.ANCIENT_DEBRIS -> "ancient_debris"
            else -> null
        }
    }
}
