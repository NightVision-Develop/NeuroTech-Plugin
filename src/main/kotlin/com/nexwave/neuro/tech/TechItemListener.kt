package com.nexwave.neuro.tech

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.combat.PvpStateProvider
import com.nexwave.neuro.enchantments.RegionProtectionService
import com.nexwave.neuro.mining.BulldozerModeManager
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.block.CreatureSpawner
import org.bukkit.block.ShulkerBox
import org.bukkit.entity.EntityType
import org.bukkit.entity.Item
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.SpawnerSpawnEvent
import org.bukkit.event.inventory.BrewEvent
import org.bukkit.event.inventory.BrewingStandFuelEvent
import org.bukkit.event.inventory.FurnaceBurnEvent
import org.bukkit.event.inventory.FurnaceSmeltEvent
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.inventory.PrepareAnvilEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.BlockStateMeta
import org.bukkit.inventory.meta.Damageable
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.inventory.meta.PotionMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.entity.Player
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom
import kotlin.math.ceil

/**
 * Содержит обработчики игровых событий для модуля технических предметов.
 */
class TechItemListener : Listener {

    /**
     * Содержит логику, связанную с модулем технических предметов.
     */
    private data class PendingBrewBonus(
        val items: MutableList<ItemStack>,
        var expiresAtMillis: Long
    )

    /**
     * Содержит логику, связанную с модулем технических предметов.
     */
    private data class PortableShulkerSession(
        val inventory: Inventory,
        val sourceSlot: Int
    )

    private val deconstructorChain = mutableSetOf<UUID>()
    private val pendingBrewBonusByBlock = mutableMapOf<TechBlockKey, PendingBrewBonus>()
    private val portableShulkerSessions = mutableMapOf<UUID, PortableShulkerSession>()

    private val freshBrewSlots = mutableMapOf<TechBlockKey, MutableSet<Int>>()

    /**
     * Обрабатывает событие `BlockPlaceEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onTechBlockPlace(event: BlockPlaceEvent) {
        val id = TechItemService.getCustomId(event.itemInHand) ?: return
        if (!TechItemService.isTechPlaceable(id)) return

        val limit = TechItemService.checkPlacementLimit(event.blockPlaced.location, id)
        if (limit != null) {
            event.isCancelled = true
            event.player.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage(
                    "tech.limits.reached",
                    mapOf("limit" to limit.toString())
                )
            )
            return
        }

        if (id == TechItemService.SPAWNER_UNIQ) {
            val state = event.blockPlaced.state as? CreatureSpawner ?: return
            val forcedMob = TechItemService.extractSpawnerMob(event.itemInHand)
            val resolvedMob = forcedMob ?: TechItemService.resolveSpawnerPlacement(event.itemInHand)
            if (resolvedMob != null) {
                state.spawnedType = resolvedMob
                state.update(true, false)
                TechItemService.markSpawnerRecord(event.blockPlaced, resolvedMob)
                if (forcedMob == null) {
                    event.player.sendMessage(
                        NeuroTech.instance.messagesConfig.getMessage(
                            "tech.spawner_uniq.random_filled",
                            mapOf("mob" to TechItemService.prettyMob(resolvedMob))
                        )
                    )
                }
            } else {
                TechItemService.applyEmptySpawnerVisual(state)
                state.update(true, false)
                TechItemService.markSpawnerRecord(event.blockPlaced, null)
            }
            return
        }

        TechItemService.registerBlock(event.blockPlaced, id)
    }

    /**
     * Обрабатывает событие `BlockBreakEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onTechBlockBreak(event: BlockBreakEvent) {
        val record = TechItemService.getRecord(event.block) ?: return
        if (record.id == TechItemService.BREWSTAND_HAB) {
            dropAndClearPendingBrewBonus(event.block, event.block.location.add(0.5, 0.9, 0.5))
            freshBrewSlots.remove(TechBlockKey.fromBlock(event.block))
        }
        if (TechItemService.isUniqueFurnace(record.id)) {
            val state = event.block.state as? org.bukkit.block.Furnace
            val dropLocation = event.block.location.add(0.5, 0.5, 0.5)
            state?.inventory?.contents
                ?.filterNotNull()
                ?.filter { it.type != Material.AIR }
                ?.forEach { stack ->
                    event.block.world.dropItemNaturally(dropLocation, stack.clone())
                }
            state?.inventory?.clear()
        }

        val drop = when (record.id) {
            TechItemService.SELECTOR, TechItemService.SELECTOR_FILTER -> {
                val state = event.block.state as? org.bukkit.block.ShulkerBox
                if (state != null) {
                    TechItemService.createSelectorDrop(record.id, state.inventory.contents)
                } else {
                    TechItemService.createTechItem(record.id)
                }
            }

            TechItemService.SPAWNER_UNIQ -> {
                TechItemService.createSpawnerItem(TechItemService.mobFromRecord(record))
            }

            else -> TechItemService.createTechItem(record.id)
        }

        event.isDropItems = false
        event.expToDrop = 0
        if (drop != null) {
            event.block.world.dropItemNaturally(event.block.location.add(0.5, 0.5, 0.5), drop)
        }
        TechItemService.unregisterBlock(event.block)
    }

    /**
     * Обрабатывает событие `BlockBreakEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onSpawnerBreakByDemolisher(event: BlockBreakEvent) {
        if (event.block.type != Material.SPAWNER) return
        if (TechItemService.getRecord(event.block) != null) return

        val held = event.player.inventory.itemInMainHand
        val id = TechItemService.getCustomId(held) ?: return
        if (!TechItemService.isSpawnerPickaxe(id)) return

        val chanceDefault = if (id == TechItemService.PICKAXE_SPAWNER_CORE) 1.0 else 0.70
        val chance = TechItemService.getDouble(id, "break-chance", chanceDefault).coerceIn(0.0, 1.0)
        val success = ThreadLocalRandom.current().nextDouble() <= chance

        event.isDropItems = false
        event.expToDrop = 0

        if (success) {
            val keepEggChance = TechItemService.getDouble(id, "preserve-egg-chance", 0.0).coerceIn(0.0, 1.0)
            val preserveEgg = ThreadLocalRandom.current().nextDouble() <= keepEggChance
            val mob = if (preserveEgg) {
                (event.block.state as? CreatureSpawner)?.spawnedType
            } else {
                null
            }
            val drop = TechItemService.createSpawnerItem(mob)
            if (drop != null) {
                event.block.world.dropItemNaturally(event.block.location.add(0.5, 0.5, 0.5), drop)
            }

            val msgPath = if (mob != null) "tech.pickaxe_spawner.success_with_egg" else "tech.pickaxe_spawner.success"
            event.player.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage(
                    msgPath,
                    mapOf("mob" to (mob?.let { TechItemService.prettyMob(it) } ?: ""))
                )
            )
        } else {
            event.player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("tech.pickaxe_spawner.fail"))
        }

        consumeOneUseTool(event.player)
    }

    /**
     * Обрабатывает событие `BlockBreakEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onDeconstructorBreak(event: BlockBreakEvent) {
        if (deconstructorChain.contains(event.player.uniqueId)) return

        val held = event.player.inventory.itemInMainHand
        val id = TechItemService.getCustomId(held) ?: return
        if (id != TechItemService.PICKAXE_DECONSTRUCTOR) return
        if (!BulldozerModeManager.isEnabled(held)) return

        val radius = TechItemService.getInt(id, "cube-radius", 1).coerceIn(1, 2)
        deconstructorChain.add(event.player.uniqueId)
        try {
            for (x in -radius..radius) {
                for (y in -radius..radius) {
                    for (z in -radius..radius) {
                        if (x == 0 && y == 0 && z == 0) continue
                        val target = event.block.location.clone().add(x.toDouble(), y.toDouble(), z.toDouble()).block
                        if (target.type == Material.AIR) continue
                        if (target.type == Material.BEDROCK || target.type == Material.BARRIER || target.type == Material.END_PORTAL_FRAME) continue
                        if (!RegionProtectionService.canBreakBlock(event.player, target)) continue
                        tryBreakAsPlayer(event.player, target, held)
                    }
                }
            }
        } finally {
            deconstructorChain.remove(event.player.uniqueId)
        }

        applyFragileDamage(held, event.player, id)
    }

    /**
     * Обрабатывает событие `FurnaceBurnEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onFurnaceBurn(event: FurnaceBurnEvent) {
        val record = TechItemService.getRecord(event.block) ?: return
        if (!TechItemService.isUniqueFurnace(record.id)) return

        val multiplier = TechItemService.getDouble(record.id, "fuel-multiplier", 1.0)
        if (multiplier <= 1.0) return
        event.burnTime = ceil(event.burnTime * multiplier).toInt().coerceAtLeast(event.burnTime)
    }

    /**
     * Обрабатывает событие `FurnaceSmeltEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onFurnaceSmelt(event: FurnaceSmeltEvent) {
        val record = TechItemService.getRecord(event.block) ?: return
        if (!TechItemService.isUniqueFurnace(record.id)) return

        val multiplier = TechItemService.getInt(record.id, "output-multiplier", 1).coerceAtLeast(1)
        if (multiplier <= 1) return
        val result = event.result.clone()
        result.amount = (result.amount * multiplier).coerceAtMost(result.maxStackSize)
        event.result = result
    }

    /**
     * Обрабатывает событие `BrewingStandFuelEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onBrewingFuel(event: BrewingStandFuelEvent) {
        val record = TechItemService.getRecord(event.block) ?: return
        if (record.id != TechItemService.BREWSTAND_HAB) return

        val multiplier = TechItemService.getDouble(record.id, "fuel-multiplier", 1.0)
        if (multiplier <= 1.0) return
        event.fuelPower = ceil(event.fuelPower * multiplier).toInt().coerceAtLeast(event.fuelPower)
    }

    /**
     * Обрабатывает событие `BrewEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onBrewComplete(event: BrewEvent) {
        cleanupExpiredPendingBrewBonuses()
        val record = TechItemService.getRecord(event.block) ?: return
        if (record.id != TechItemService.BREWSTAND_HAB) return

        val blockKey = TechBlockKey.fromBlock(event.block)
        pendingBrewBonusByBlock.remove(blockKey)

        val multiplier = TechItemService.getInt(record.id, "output-multiplier", 1).coerceAtLeast(1)
        if (multiplier <= 1) {
            freshBrewSlots.remove(blockKey)
            return
        }

        val active = (0..2).filterTo(mutableSetOf()) { slot ->
            val item = event.contents.getItem(slot)
            item != null && item.type != Material.AIR
        }
        if (active.isNotEmpty()) freshBrewSlots[blockKey] = active
        else freshBrewSlots.remove(blockKey)
    }

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    fun onPortableShulkerOpen(event: PlayerInteractEvent) {
        if (event.isCancelled) return
        if (event.action != Action.RIGHT_CLICK_AIR && event.action != Action.RIGHT_CLICK_BLOCK) return

        val player = event.player
        if (player.isSneaking) return

        val shulkerPermission = NeuroTech.instance.mainConfig.shulkerOpenPermission.trim().ifBlank { "neuro.shulker.open" }
        if (!player.hasPermission(shulkerPermission)) return

        val hand = event.hand ?: EquipmentSlot.HAND
        if (hand == EquipmentSlot.OFF_HAND && isPortableShulkerItem(player.inventory.itemInMainHand)) return

        val item = when (hand) {
            EquipmentSlot.OFF_HAND -> player.inventory.itemInOffHand
            else -> event.item ?: player.inventory.itemInMainHand
        }
        if (!isPortableShulkerItem(item)) return

        val meta = item.itemMeta as? BlockStateMeta ?: return
        val state = meta.blockState as? ShulkerBox ?: return
        val title = meta.displayName ?: item.type.name.replace('_', ' ')
        val inventory = Bukkit.createInventory(player, InventoryType.SHULKER_BOX, title)
        state.inventory.contents.forEachIndexed { index, stack ->
            inventory.setItem(index, stack?.clone())
        }

        val sourceSlot = if (hand == EquipmentSlot.OFF_HAND) 40 else player.inventory.heldItemSlot
        portableShulkerSessions[player.uniqueId] = PortableShulkerSession(inventory, sourceSlot)
        player.openInventory(inventory)
        event.isCancelled = true
        event.setUseItemInHand(org.bukkit.event.Event.Result.DENY)
        event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY)
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onSelectorCollect(event: org.bukkit.event.player.PlayerInteractEvent) {
        if (event.action != Action.LEFT_CLICK_AIR && event.action != Action.LEFT_CLICK_BLOCK) return
        val item = when (event.hand) {
            EquipmentSlot.OFF_HAND -> event.item ?: event.player.inventory.itemInOffHand
            else -> event.item ?: event.player.inventory.itemInMainHand
        }
        if (item.type.isAir) return
        val id = TechItemService.getCustomId(item) ?: return
        if (id != TechItemService.SELECTOR && id != TechItemService.SELECTOR_FILTER) return

        val meta = item.itemMeta as? BlockStateMeta ?: return
        val state = meta.blockState as? org.bukkit.block.ShulkerBox ?: return

        val center = event.clickedBlock?.location?.add(0.5, 0.5, 0.5) ?: event.player.location
        val radius = TechItemService.getDouble(id, "pickup-radius", 8.0).coerceAtLeast(1.0)
        val nearby = center.world?.getNearbyEntities(center, radius, radius, radius)
            ?.filterIsInstance<Item>()
            ?: emptyList()
        val denyShulkerBoxes = TechItemService.getBoolean(id, "deny-shulker-boxes", true)

        var collected = 0
        for (entityItem in nearby) {
            val stack = entityItem.itemStack
            if (denyShulkerBoxes && isShulkerBoxItem(stack.type)) continue
            if (id == TechItemService.SELECTOR_FILTER && !passesSelectorFilter(stack)) continue
            val leftovers = state.inventory.addItem(stack.clone())
            val remaining = leftovers.values.sumOf { it.amount }
            val added = stack.amount - remaining
            if (added > 0) {
                collected += added
            }
            if (remaining <= 0) {
                entityItem.remove()
            } else {
                val newStack = stack.clone()
                newStack.amount = remaining
                entityItem.itemStack = newStack
            }
        }

        if (collected > 0) {
            meta.blockState = state
            item.itemMeta = meta
            event.player.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage(
                    "tech.selector.collected",
                    mapOf("amount" to collected.toString())
                )
            )
        }
        event.isCancelled = true
    }

    /**
     * Обрабатывает событие `SpawnerSpawnEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onSpawnerSpawn(event: SpawnerSpawnEvent) {
        if (!TechItemService.isSpawnerMarkedEmpty(event.spawner.block)) return
        event.isCancelled = true
    }

    /**
     * Обрабатывает событие `InventoryClickEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onPortableShulkerClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? org.bukkit.entity.Player ?: return
        val session = portableShulkerSessions[player.uniqueId] ?: return
        if (event.view.topInventory != session.inventory) return

        if (event.clickedInventory?.type == InventoryType.PLAYER && event.slot == session.sourceSlot) {
            event.isCancelled = true
            return
        }

        if (event.click == ClickType.NUMBER_KEY && event.hotbarButton == session.sourceSlot) {
            event.isCancelled = true
            return
        }

        if (session.sourceSlot == 40 && event.click == ClickType.SWAP_OFFHAND) {
            event.isCancelled = true
            return
        }

        if (PvpStateProvider.isInFight(player) && shouldBlockPortableShulkerWithdrawal(event, session)) {
            event.isCancelled = true
        }
    }

    /**
     * Обрабатывает событие `InventoryDragEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onPortableShulkerDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? org.bukkit.entity.Player ?: return
        val session = portableShulkerSessions[player.uniqueId] ?: return
        if (event.view.topInventory != session.inventory) return

        if (event.rawSlots.any { rawSlot ->
                rawSlot >= event.view.topInventory.size && event.view.convertSlot(rawSlot) == session.sourceSlot
            }) {
            event.isCancelled = true
        }
    }

    /**
     * Обрабатывает событие `PrepareAnvilEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onAnvilRepair(event: PrepareAnvilEvent) {
        val leftId = TechItemService.getCustomId(event.inventory.getItem(0))
        val rightId = TechItemService.getCustomId(event.inventory.getItem(1))
        val isOneUse = leftId == TechItemService.PICKAXE_SPAWNER ||
            leftId == TechItemService.PICKAXE_SPAWNER_CORE ||
            rightId == TechItemService.PICKAXE_SPAWNER ||
            rightId == TechItemService.PICKAXE_SPAWNER_CORE
        if (isOneUse) {
            event.result = null
        }
        restoreAnvilPress(event.inventory.location)
    }

    /**
     * Обрабатывает событие `InventoryClickEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    fun onAnvilClick(event: InventoryClickEvent) {
        cleanupExpiredPendingBrewBonuses()

        if (isBrewingResultPickup(event)) {
            val location = event.view.topInventory.location
            val player = event.whoClicked as? org.bukkit.entity.Player
            if (location != null && player != null) {
                val block = location.block
                val record = TechItemService.getRecord(block)
                if (record?.id == TechItemService.BREWSTAND_HAB) {
                    val blockKey = TechBlockKey.fromBlock(block)
                    val slots = freshBrewSlots[blockKey]

                    if (slots != null && event.slot in slots) {
                        slots.remove(event.slot)
                        if (slots.isEmpty()) freshBrewSlots.remove(blockKey)

                        val pickedUp = event.currentItem?.clone()
                        val multiplier = TechItemService.getInt(record.id, "output-multiplier", 1).coerceAtLeast(1)
                        val extraAmount = multiplier - 1
                        val potionMeta = pickedUp?.itemMeta as? PotionMeta
                        if (pickedUp != null && extraAmount > 0 && potionMeta != null) {
                            val blockedBaseTypes = TechItemService.getStringList(record.id, "output-blocked-base-types")
                                .map { it.trim().uppercase() }
                                .filter { it.isNotEmpty() }
                                .toSet()
                            if (blockedBaseTypes.isEmpty() || potionMeta.basePotionData.type.name !in blockedBaseTypes) {
                                val extra = pickedUp.clone().also { it.amount = 1 }
                                val dropLoc = block.location.add(0.5, 0.9, 0.5)
                                Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                                    if (!player.isOnline) return@Runnable
                                    repeat(extraAmount) {
                                        val leftovers = player.inventory.addItem(extra.clone())
                                        leftovers.values.forEach { leftover ->
                                            block.world.dropItemNaturally(dropLoc, leftover)
                                        }
                                    }
                                })
                            }
                        }
                    }
                }
            }
        }

        if (event.view.topInventory.type == InventoryType.ANVIL) {
            restoreAnvilPress(event.view.topInventory.location)
        }
    }

    /**
     * Обрабатывает событие `InventoryCloseEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    fun onInventoryClose(event: InventoryCloseEvent) {
        val player = event.player as? org.bukkit.entity.Player
        if (player != null) {
            val session = portableShulkerSessions[player.uniqueId]
            if (session != null && event.inventory == session.inventory) {
                portableShulkerSessions.remove(player.uniqueId)
                val sourceItem = getPortableShulkerSourceItem(player, session.sourceSlot)
                val meta = sourceItem?.itemMeta as? BlockStateMeta
                val state = meta?.blockState as? org.bukkit.block.ShulkerBox
                if (sourceItem != null && meta != null && state != null) {
                    event.inventory.contents.forEachIndexed { index, stack ->
                        state.inventory.setItem(index, stack?.clone())
                    }
                    meta.blockState = state
                    sourceItem.itemMeta = meta
                    setPortableShulkerSourceItem(player, session.sourceSlot, sourceItem)
                }
            }
        }

        if (event.inventory.type != InventoryType.BREWING) return
        cleanupExpiredPendingBrewBonuses()
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun restoreAnvilPress(location: org.bukkit.Location?) {
        val loc = location ?: return
        val block = loc.block
        val record = TechItemService.getRecord(block) ?: return
        if (record.id != TechItemService.ANVIL_PRESS) return
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            if (block.type == Material.CHIPPED_ANVIL || block.type == Material.DAMAGED_ANVIL) {
                block.type = Material.ANVIL
            }
        })
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyFragileDamage(item: ItemStack, player: org.bukkit.entity.Player, id: String) {
        val meta = item.itemMeta as? Damageable ?: return
        val maxDurability = item.type.maxDurability.toInt()
        if (maxDurability <= 0) return
        val extraDamage = TechItemService.getInt(id, "fragile-damage-per-use", 20).coerceAtLeast(1)
        val newDamage = meta.damage + extraDamage
        if (newDamage >= maxDurability) {
            player.inventory.setItemInMainHand(null)
            return
        }
        meta.damage = newDamage
        item.itemMeta = meta as ItemMeta
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun consumeOneUseTool(player: org.bukkit.entity.Player) {
        val item = player.inventory.itemInMainHand
        if (item.type == Material.AIR) return
        if (item.amount <= 1) {
            player.inventory.setItemInMainHand(null)
        } else {
            item.amount = item.amount - 1
            player.inventory.setItemInMainHand(item)
        }
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isBrewingResultPickup(event: InventoryClickEvent): Boolean {
        if (event.isCancelled) return false
        if (event.view.topInventory.type != InventoryType.BREWING) return false
        if (event.clickedInventory != event.view.topInventory) return false
        if (event.slot !in 0..2) return false
        return when (event.action) {
            InventoryAction.PICKUP_ALL,
            InventoryAction.PICKUP_HALF,
            InventoryAction.PICKUP_ONE,
            InventoryAction.PICKUP_SOME,
            InventoryAction.MOVE_TO_OTHER_INVENTORY,
            InventoryAction.HOTBAR_SWAP -> true
            else -> false
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun enqueuePendingBrewBonus(blockKey: TechBlockKey, template: ItemStack, extraAmount: Int) {
        if (extraAmount <= 0) return
        val pending = pendingBrewBonusByBlock.getOrPut(blockKey) {
            PendingBrewBonus(mutableListOf(), System.currentTimeMillis() + getPendingBrewBonusTtlMillis())
        }
        pending.expiresAtMillis = System.currentTimeMillis() + getPendingBrewBonusTtlMillis()

        var remaining = extraAmount
        val maxStack = template.maxStackSize.coerceAtLeast(1)
        while (remaining > 0) {
            val chunk = remaining.coerceAtMost(maxStack)
            val extra = template.clone()
            extra.amount = chunk
            pending.items += extra
            remaining -= chunk
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun flushPendingBrewBonusToPlayer(block: org.bukkit.block.Block, player: org.bukkit.entity.Player) {
        val key = TechBlockKey.fromBlock(block)
        val pending = pendingBrewBonusByBlock[key] ?: return
        if (pending.items.isEmpty()) {
            pendingBrewBonusByBlock.remove(key)
            return
        }

        val leftovers = mutableListOf<ItemStack>()
        for (stack in pending.items) {
            val notInserted = player.inventory.addItem(stack)
            if (notInserted.isNotEmpty()) {
                leftovers.addAll(notInserted.values.map { it.clone() })
            }
        }

        if (leftovers.isEmpty()) {
            pendingBrewBonusByBlock.remove(key)
        } else {
            pending.items.clear()
            pending.items.addAll(leftovers)
            pending.expiresAtMillis = System.currentTimeMillis() + getPendingBrewBonusTtlMillis()
            pendingBrewBonusByBlock[key] = pending
            val dropLocation = block.location.add(0.5, 0.9, 0.5)
            for (leftover in leftovers) {
                block.world.dropItemNaturally(dropLocation, leftover)
            }
            pendingBrewBonusByBlock.remove(key)
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun dropAndClearPendingBrewBonus(block: org.bukkit.block.Block, dropLocation: Location) {
        val key = TechBlockKey.fromBlock(block)
        val pending = pendingBrewBonusByBlock.remove(key) ?: return
        if (pending.items.isEmpty()) return
        for (stack in pending.items) {
            block.world.dropItemNaturally(dropLocation, stack)
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun cleanupExpiredPendingBrewBonuses() {
        if (pendingBrewBonusByBlock.isEmpty()) return
        val now = System.currentTimeMillis()
        val iterator = pendingBrewBonusByBlock.iterator()
        while (iterator.hasNext()) {
            val (key, pending) = iterator.next()
            if (pending.expiresAtMillis > now) continue

            if (pending.items.isNotEmpty()) {
                val world = Bukkit.getWorld(key.world)
                if (world != null) {
                    val dropLocation = Location(world, key.x + 0.5, key.y + 0.9, key.z + 0.5)
                    for (stack in pending.items) {
                        world.dropItemNaturally(dropLocation, stack)
                    }
                }
            }
            iterator.remove()
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getPendingBrewBonusTtlMillis(): Long {
        val seconds = TechItemService.getInt(
            TechItemService.BREWSTAND_HAB,
            "pending-bonus-expire-seconds",
            300
        ).coerceAtLeast(30)
        return seconds * 1000L
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun passesSelectorFilter(stack: ItemStack): Boolean {
        val customId = stack.itemMeta?.persistentDataContainer?.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
        val allowCustom = TechItemService.getInt(TechItemService.SELECTOR_FILTER, "filter-allow-custom-items", 1) != 0
        if (allowCustom && !customId.isNullOrBlank()) return true

        val type = stack.type
        val allowDiamNether = TechItemService.getInt(TechItemService.SELECTOR_FILTER, "filter-allow-diamond-netherite", 1) != 0
        if (allowDiamNether) {
            val name = type.name
            if (name.startsWith("DIAMOND_") || name.startsWith("NETHERITE_")) return true
        }

        val allowedMaterials = TechItemService.getStringList(TechItemService.SELECTOR_FILTER, "filter-materials")
            .map { it.uppercase() }
            .toSet()
        return allowedMaterials.contains(type.name)
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun tryBreakAsPlayer(player: Player, block: org.bukkit.block.Block, tool: ItemStack): Boolean {
        if (block.type == Material.AIR) return false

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
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getPortableShulkerSourceItem(player: org.bukkit.entity.Player, sourceSlot: Int): ItemStack? {
        return if (sourceSlot == 40) {
            player.inventory.itemInOffHand
        } else {
            player.inventory.getItem(sourceSlot)
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun setPortableShulkerSourceItem(player: org.bukkit.entity.Player, sourceSlot: Int, item: ItemStack) {
        if (sourceSlot == 40) {
            player.inventory.setItemInOffHand(item)
        } else {
            player.inventory.setItem(sourceSlot, item)
        }
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isPortableShulkerItem(item: ItemStack?): Boolean {
        if (item == null || item.type == Material.AIR) return false
        if (!isShulkerBoxItem(item.type)) return false
        return item.itemMeta is BlockStateMeta
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun shouldBlockPortableShulkerWithdrawal(
        event: InventoryClickEvent,
        session: PortableShulkerSession
    ): Boolean {
        if (event.view.topInventory != session.inventory) return false
        if (event.click == ClickType.DOUBLE_CLICK) return true

        val clickedInventory = event.clickedInventory ?: return false
        if (clickedInventory != event.view.topInventory) return false

        if (event.action == InventoryAction.NOTHING) return false
        if (event.action in PORTABLE_SHULKER_INSERT_ACTIONS) return false

        val topSlotIsEmpty = event.currentItem == null || event.currentItem!!.type == Material.AIR
        if (topSlotIsEmpty && (event.click == ClickType.NUMBER_KEY || event.click == ClickType.SWAP_OFFHAND)) {
            return false
        }

        return true
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isShulkerBoxItem(type: Material): Boolean {
        return type.name.endsWith("SHULKER_BOX")
    }

    companion object {
        private val PORTABLE_SHULKER_INSERT_ACTIONS = setOf(
            InventoryAction.PLACE_ALL,
            InventoryAction.PLACE_ONE,
            InventoryAction.PLACE_SOME
        )
    }
}
