    package com.nexwave.neuro.armor

    import com.nexwave.neuro.NeuroTech
    import com.nexwave.neuro.api.Keys
    import com.nexwave.neuro.api.NeuroAbilityUseEvent
    import com.nexwave.neuro.armor.ArmorInventoryHelper.ArmorSlot
    import com.nexwave.neuro.combat.ArmorSwapBlockReason
    import com.nexwave.neuro.combat.ArmorSwapManager
    import com.nexwave.neuro.items.ItemManager
    import com.nexwave.neuro.items.UniqueItemRegionGuard
    import com.nexwave.neuro.manager.CooldownManager
    import com.nexwave.neuro.utils.isPlayerInventoryView
    import org.bukkit.Bukkit
    import org.bukkit.Material
    import org.bukkit.enchantments.Enchantment
    import org.bukkit.entity.Player
    import org.bukkit.event.EventHandler
    import org.bukkit.event.EventPriority
    import org.bukkit.event.Listener
    import org.bukkit.event.block.Action
    import org.bukkit.event.entity.EntityDamageByEntityEvent
    import org.bukkit.event.entity.PlayerDeathEvent
    import org.bukkit.event.inventory.InventoryClickEvent
    import org.bukkit.event.inventory.InventoryDragEvent
    import org.bukkit.event.inventory.InventoryType
    import org.bukkit.event.inventory.PrepareSmithingEvent
    import org.bukkit.event.player.PlayerDropItemEvent
    import org.bukkit.event.player.PlayerExpChangeEvent
    import org.bukkit.event.player.PlayerInteractEvent
    import org.bukkit.event.player.PlayerItemDamageEvent
    import org.bukkit.event.player.PlayerToggleSneakEvent
    import org.bukkit.inventory.ItemStack
    import org.bukkit.inventory.SmithingInventory
    import org.bukkit.persistence.PersistentDataType

    /**
     * Содержит обработчики игровых событий для модуля брони.
     */
    class ArmorListener : Listener {
        private val standaloneSetBases = setOf("scarlet", "carbon")

        private val armorSneakStates =
            mutableMapOf<String, com.nexwave.neuro.utils.SneakTapTracker.State>()

        private val processingArmorChange = mutableSetOf<java.util.UUID>()

        /**
         * Обрабатывает событие `InventoryClickEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler
        fun onInventoryClickProtection(event: InventoryClickEvent) {
            val player = event.whoClicked as? Player ?: return

            if (event.slotType == InventoryType.SlotType.ARMOR &&
                isChestplateSlot(event) &&
                shouldAllowUniqueElytraChestInteraction(player, event)
            ) {
                return
            }

            if (event.slotType == InventoryType.SlotType.ARMOR && !isHelmetSlot(event)) {
                val item = event.currentItem
                if (isNeuroArmorPart(item)) {
                    event.isCancelled = true
                    player.sendMessage(
                        NeuroTech.instance.messagesConfig.getMessage("armor.cant_remove")
                    )
                }
            }

            if (event.action.name.contains("MOVE_TO_OTHER_INVENTORY") &&
                event.slotType == InventoryType.SlotType.ARMOR &&
                !isHelmetSlot(event)
            ) {
                val item = event.currentItem
                if (isNeuroArmorPart(item)) {
                    event.isCancelled = true
                }
            }
        }

        /**
         * Обрабатывает событие `PlayerDropItemEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler
        fun onDropItem(event: PlayerDropItemEvent) {
            val item = event.itemDrop.itemStack
            if (isNeuroArmorPart(item) && !isNeuroHelmet(item)) {
                event.isCancelled = true
                event.player.sendMessage(
                    NeuroTech.instance.messagesConfig.getMessage("armor.cant_drop")
                )
            }
        }

        /**
         * Обрабатывает событие `PlayerDeathEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler(priority = EventPriority.HIGH)
        fun onDeath(event: PlayerDeathEvent) {
            val iterator = event.drops.iterator()
            while (iterator.hasNext()) {
                val item = iterator.next()
                if (isNeuroArmorPart(item) && !isNeuroHelmet(item)) {
                    iterator.remove()
                }
            }
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isNeuroArmorPart(item: ItemStack?): Boolean {
            val id = getCustomId(item) ?: return false
            return isLinkedPartId(id)
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isNeuroHelmet(item: ItemStack?): Boolean {
            val id = getCustomId(item) ?: return false
            return (id.endsWith("_neirovisor") || id.endsWith("_helmet")) &&
                    ArmorRegistry.getArmor(id) != null
        }

        /**
         * Обрабатывает событие `InventoryClickEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler(priority = EventPriority.LOWEST)
        fun onInventoryClick(event: InventoryClickEvent) {
            val player = event.whoClicked as? Player ?: return

            if (player.uniqueId in processingArmorChange &&
                event.slotType == InventoryType.SlotType.ARMOR &&
                isHelmetSlot(event)) {
                event.isCancelled = true
                return
            }

            val playerInventoryView = event.view.topInventory.type.isPlayerInventoryView()

            if (handleUniqueElytraChestSlotClick(event, player)) return

            if (playerInventoryView &&
                event.clickedInventory?.type == InventoryType.PLAYER &&
                event.click.isRightClick &&
                event.slotType != InventoryType.SlotType.ARMOR
            ) {
                val item = event.currentItem ?: return
                if (item.type == Material.AIR) return
                if (ArmorInventoryHelper.isUniqueElytra(item)) {
                    val requiresSafeChestSwap =
                        ArmorInventoryHelper.isVisibleLinkedChestForCurrentHelmet(player) ||
                                ArmorInventoryHelper.isManagedUniqueElytra(player)
                    if (requiresSafeChestSwap) {
                        ArmorInventoryHelper.equipUniqueElytraFromInventorySlot(player, event.slot)
                            ?: run {
                                event.isCancelled = true
                                return
                            }
                        event.isCancelled = true
                        return
                    }
                }
                if (isEnergyBlock(item)) {
                    event.isCancelled = true
                    return
                }
                if (getArmorId(item) == null) return
                val slot = getArmorSlot(item) ?: return
                val armorId = getArmorId(item)
                val currentHelmetId =
                    if (slot == ArmorSlot.HELMET) getCustomId(player.inventory.helmet) else null
                val deferHelmetEquip =
                    slot == ArmorSlot.HELMET && armorId != null && isHelmetArmorId(armorId)
                if (slot != ArmorSlot.HELMET && !ArmorInventoryHelper.isArmorSlotEmpty(player, slot))
                    return

                if (!handleEquip(
                        player,
                        item,
                        performEquip = !deferHelmetEquip,
                        currentHelmetId = currentHelmetId
                    )
                ) {
                    event.isCancelled = true
                    return
                }

                ArmorInventoryHelper.equipOneFromInventorySlot(player, event.slot, slot) ?: return
                event.isCancelled = true
                if (deferHelmetEquip && armorId != null) {
                    scheduleHelmetSideEffects(player, currentHelmetId, armorId)
                }
                return
            }

            if (playerInventoryView &&
                event.slotType == InventoryType.SlotType.ARMOR &&
                isHelmetSlot(event)
            ) {
                val currentHelmet = event.currentItem
                val cursor = event.cursor
                val cursorArmorId =
                    cursor?.takeIf { it.type != Material.AIR }?.let { getArmorId(it) }
                val cursorIsEmpty = cursor == null || cursor.type == Material.AIR
                val cursorIsHelmet = cursor != null && cursor.type != Material.AIR && isHelmet(cursor)

                if (cursor != null && cursor.type != Material.AIR && isEnergyBlock(cursor)) {
                    event.isCancelled = true
                    return
                }

                if (event.click == org.bukkit.event.inventory.ClickType.NUMBER_KEY) {
                    val hotbarItem = player.inventory.getItem(event.hotbarButton)

                    if (isEnergyBlock(hotbarItem)) {
                        event.isCancelled = true
                        return
                    }

                    val uuid = player.uniqueId
                    if (!processingArmorChange.add(uuid)) return

                    try {
                        val hotbarArmorId = hotbarItem?.let { getArmorId(it) }
                        val currentArmorId = currentHelmet?.let { getArmorId(it) }
                        val hotbarHandler = hotbarArmorId?.let { ArmorRegistry.getArmor(it) }
                        val currentNbHandler = currentArmorId?.let { ArmorRegistry.getArmor(it) }
                        val isCurrentNeuro = currentArmorId != null && isHelmetArmorId(currentArmorId)
                        val isHotbarNeuro = hotbarArmorId != null && isHelmetArmorId(hotbarArmorId)

                        if (hotbarHandler != null || currentNbHandler != null || isCurrentNeuro || isHotbarNeuro) {
                            if (hotbarItem != null && hotbarItem.type != Material.AIR && !isHelmet(hotbarItem)) {
                                event.isCancelled = true
                                return
                            }

                            val reason = ArmorSwapManager.check(player)
                            if (reason != ArmorSwapBlockReason.NONE) {
                                sendSwapBlocked(player, reason)
                                event.isCancelled = true
                                return
                            }

                            if (!ArmorInventoryHelper.isEmpty(hotbarItem)) {
                                if (!handleEquip(player, hotbarItem!!, performEquip = false, currentHelmetId = currentArmorId)) {
                                    event.isCancelled = true
                                    return
                                }
                            }

                            if (ArmorInventoryHelper.isEmpty(hotbarItem)) {
                                val oldHelmet = currentHelmet?.takeIf { it.type != Material.AIR }?.clone()
                                ArmorInventoryHelper.setArmorItem(player, ArmorSlot.HELMET, null)
                                player.inventory.setItem(event.hotbarButton, oldHelmet)
                            } else {
                                ArmorInventoryHelper.equipOneFromInventorySlot(player, event.hotbarButton, ArmorSlot.HELMET)
                            }
                            event.isCancelled = true

                            scheduleHelmetSideEffects(player, currentArmorId, hotbarArmorId)
                            return
                        }
                        return
                    } catch (e: Exception) {
                        NeuroTech.instance.logger.severe("Error in NUMBER_KEY logic: ${e.message}")
                        e.printStackTrace()
                    } finally {
                        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                            processingArmorChange.remove(uuid)
                            if (player.isOnline) player.updateInventory()
                        })
                    }
                }

                if (!cursorIsEmpty && !cursorIsHelmet) return

                val uuid = player.uniqueId
                if (!processingArmorChange.add(uuid)) return

                try {
                    val currentHandler = getArmorHandler(currentHelmet)
                    val currentArmorId = currentHelmet?.let { getArmorId(it) }
                    val currentNeuroHelmet = currentHelmet?.let { isHelmetArmorId(getArmorId(it)) } ?: false
                    val cursorNeuroHelmet = isHelmetArmorId(cursorArmorId)
                    val cursorHandler = cursorArmorId?.let { ArmorRegistry.getArmor(it) }

                    if (currentHandler == null && cursorHandler == null && !currentNeuroHelmet && !cursorNeuroHelmet) {
                        return
                    }

                    if (cursorIsEmpty) {
                        scheduleHelmetSideEffects(player, currentArmorId, null)
                    } else {
                        val reason = ArmorSwapManager.check(player)
                        if (reason != ArmorSwapBlockReason.NONE) {
                            sendSwapBlocked(player, reason)
                            event.isCancelled = true
                        } else {
                            val equipAllowed =
                                handleEquip(
                                    player,
                                    cursor!!,
                                    performEquip = false,
                                    currentHelmetId = currentArmorId
                                )
                            if (!equipAllowed) {
                                event.isCancelled = true
                                event.result = org.bukkit.event.Event.Result.DENY
                                if (cursorArmorId != null && isHelmetArmorId(cursorArmorId)) {
                                    scheduleRejectedCursorHelmetRollback(
                                        player,
                                        cursorArmorId,
                                        currentHelmet?.clone()
                                    )
                                }
                            } else {
                                val result =
                                    ArmorInventoryHelper.equipOneFromCursor(
                                        player,
                                        cursor,
                                        ArmorSlot.HELMET
                                    )
                                if (result != null) {
                                    player.setItemOnCursor(result.newCursor)
                                    event.isCancelled = true
                                    scheduleHelmetSideEffects(
                                        player,
                                        currentArmorId,
                                        cursorArmorId?.takeIf { isHelmetArmorId(it) }
                                    )
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    NeuroTech.instance.logger.severe("Error in ArmorListener: ${e.message}")
                    e.printStackTrace()
                } finally {
                    Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                        processingArmorChange.remove(uuid)
                        if (player.isOnline) player.updateInventory()
                    })
                }
            }

            if (playerInventoryView &&
                event.action.name.contains("MOVE_TO_OTHER_INVENTORY") &&
                event.clickedInventory?.type == InventoryType.PLAYER &&
                event.slotType != InventoryType.SlotType.ARMOR
            ) {
                val item = event.currentItem ?: return
                val blocksHelmetAutofill =
                    event.view.topInventory.type == InventoryType.CRAFTING &&
                            ArmorInventoryHelper.isArmorSlotEmpty(player, ArmorSlot.HELMET)

                // PLAYER_HEAD (энергоблоки) иначе уезжает в слот шлема на shift-клике.
                // Нельзя cancel + ручной addItem в GUI: ломает имя/лор до «Player Head».
                if (isEnergyBlock(item) || isDatacube(item)) {
                    if (blocksHelmetAutofill) {
                        event.isCancelled = true
                    }
                    return
                }
                if (ArmorInventoryHelper.isUniqueElytra(item)) {
                    val requiresSafeChestSwap =
                        ArmorInventoryHelper.isVisibleLinkedChestForCurrentHelmet(player) ||
                                ArmorInventoryHelper.isManagedUniqueElytra(player)
                    if (requiresSafeChestSwap) {
                        ArmorInventoryHelper.equipUniqueElytraFromInventorySlot(player, event.slot)
                            ?: run {
                                event.isCancelled = true
                                return
                            }
                        event.isCancelled = true
                    }
                    return
                }
                val slot = getArmorSlot(item) ?: return
                if (ArmorInventoryHelper.isArmorSlotEmpty(player, slot)) {
                    val armorId = getArmorId(item)
                    val currentHelmetId = if (slot == ArmorSlot.HELMET) getCustomId(player.inventory.helmet) else null
                    if (!handleEquip(player, item, performEquip = false, currentHelmetId = currentHelmetId)) {
                        event.isCancelled = true
                    } else {

                        val uuid = player.uniqueId
                        if (!processingArmorChange.add(uuid)) return

                        try {
                            ArmorInventoryHelper.setArmorItem(player, slot, item)
                            event.currentItem = null
                            event.isCancelled = true
                            if (armorId != null && isHelmetArmorId(armorId)) {
                                scheduleHelmetSideEffects(player, currentHelmetId, armorId)
                            }
                        } catch (e: Exception) {
                            NeuroTech.instance.logger.severe("Error in shift-click equip: ${e.message}")
                            throw e
                        } finally {
                            Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                                processingArmorChange.remove(uuid)
                                if (player.isOnline) player.updateInventory()
                            })
                        }
                    }
                }
            }
        }

        /**
         * Обрабатывает событие `InventoryDragEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler
        fun onInventoryDrag(event: InventoryDragEvent) {
            if (!event.view.topInventory.type.isPlayerInventoryView()) return

            val player = event.whoClicked as? Player ?: return
            val touchesChestSlot = event.rawSlots.any { isChestplateRawSlot(event, it) }
            val touchesHelmetSlot = event.rawSlots.any { isHelmetRawSlot(event, it) }

            if (touchesChestSlot) {
                val currentChestplate = player.inventory.chestplate
                val blocksUniqueElytraDrag =
                    ArmorInventoryHelper.isManagedUniqueElytra(player, currentChestplate) ||
                            (ArmorInventoryHelper.isVisibleLinkedChestForCurrentHelmet(
                                player,
                                currentChestplate
                            ) && ArmorInventoryHelper.isUniqueElytra(event.oldCursor))
                if (blocksUniqueElytraDrag) {
                    event.isCancelled = true
                    return
                }
            }

            if ((isEnergyBlock(event.oldCursor) || isEnergyBlock(event.cursor)) && touchesHelmetSlot) {
                event.isCancelled = true
                return
            }

            if (!touchesHelmetSlot) return

            val cursor = event.oldCursor
            val armorId = getArmorId(cursor)
            val isNeurovisor = armorId != null && isHelmetArmorId(armorId)

            if (!isNeurovisor && getArmorSlot(cursor) != ArmorSlot.HELMET) return

            if (event.rawSlots.size != 1) {
                event.isCancelled = true
                return
            }

            val currentHelmetId = getCustomId(player.inventory.helmet)
            if (!handleEquip(player, cursor, performEquip = false, currentHelmetId = currentHelmetId)) {
                event.isCancelled = true
                return
            }

            val uuid = player.uniqueId
            if (!processingArmorChange.add(uuid)) return

            try {

                val result = ArmorInventoryHelper.equipOneFromCursor(player, cursor, ArmorSlot.HELMET)
                if (result != null) {
                    player.setItemOnCursor(result.newCursor)
                    event.isCancelled = true
                    val newHelmetId = player.inventory.helmet?.let { getArmorId(it) }
                    scheduleHelmetSideEffects(player, currentHelmetId, newHelmetId)
                }
            } catch (e: Exception) {
                NeuroTech.instance.logger.severe("Error in inventory drag: ${e.message}")
                throw e
            } finally {
                Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                    processingArmorChange.remove(uuid)
                    if (player.isOnline) player.updateInventory()
                })
            }
        }

        @EventHandler(priority = EventPriority.MONITOR)
        fun verifyNeurovisorAfterInventoryClick(event: InventoryClickEvent) {
            val player = event.whoClicked as? Player ?: return

            if (event.slotType == InventoryType.SlotType.ARMOR && isHelmetSlot(event)) {
                val candidate = when (event.click) {
                    org.bukkit.event.inventory.ClickType.NUMBER_KEY ->
                        player.inventory.getItem(event.hotbarButton)
                    else -> event.cursor
                }
                val candidateId = candidate?.let { getArmorId(it) }
                val currentHelmetId = getCustomId(player.inventory.helmet)
                if (candidateId != null &&
                    isHelmetArmorId(candidateId) &&
                    !isStandaloneSet(candidateId) &&
                    !ArmorInventoryHelper.wouldLinkedSlotsBeFree(player, currentHelmetId)
                ) {
                    event.isCancelled = true
                    event.result = org.bukkit.event.Event.Result.DENY
                }
            }
            scheduleInvalidNeurovisorRemoval(player)
        }

        @EventHandler(priority = EventPriority.MONITOR)
        fun verifyNeurovisorAfterInventoryDrag(event: InventoryDragEvent) {
            val player = event.whoClicked as? Player ?: return
            scheduleInvalidNeurovisorRemoval(player)
        }

        /**
         * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler(priority = EventPriority.LOWEST)
        fun onInteract(event: PlayerInteractEvent) {
            val player = event.player
            val item = when (event.hand) {
                org.bukkit.inventory.EquipmentSlot.OFF_HAND -> event.item ?: player.inventory.itemInOffHand
                else -> event.item ?: player.inventory.itemInMainHand
            }
            if (item.type.isAir) return
            if (event.action == Action.RIGHT_CLICK_AIR || event.action == Action.RIGHT_CLICK_BLOCK) {
                // An ItemsAdder stack can arrive without NeuroTech's unique PDC yet.
                val armorId = getArmorId(item)
                if (UniqueItemRegionGuard.denyAndNotify(player, item)) {
                    event.isCancelled = true
                    event.setUseItemInHand(org.bukkit.event.Event.Result.DENY)
                    return
                }
                if (event.useItemInHand() == org.bukkit.event.Event.Result.DENY) return
                if (event.isCancelled && event.action == Action.RIGHT_CLICK_BLOCK) return
                if (event.action == Action.RIGHT_CLICK_BLOCK) {
                    val block = event.clickedBlock
                    if (block != null && block.type.isInteractable) return
                }

                if (isEnergyBlock(item)) {
                    event.isCancelled = true
                    return
                }
                if (armorId == null) return
                val slot = getArmorSlot(item) ?: return
                val currentHelmetId =
                    if (slot == ArmorSlot.HELMET) getCustomId(player.inventory.helmet) else null
                val deferHelmetEquip =
                    slot == ArmorSlot.HELMET && isHelmetArmorId(armorId)
                if (slot != ArmorSlot.HELMET && !ArmorInventoryHelper.isArmorSlotEmpty(player, slot))
                    return

                // Нейровизор одеваем только сами: отменяем vanilla/IA-equip ДО экипировки,
                // чтобы в слот попал наш стак с метой, а не подмена ItemsAdder.
                if (deferHelmetEquip) {
                    event.isCancelled = true
                    event.setUseItemInHand(org.bukkit.event.Event.Result.DENY)
                }

                val hand = event.hand ?: org.bukkit.inventory.EquipmentSlot.HAND
                val helmetBeforeAttempt = player.inventory.helmet?.clone()
                val handBeforeAttempt = item.clone()

                if (!handleEquip(
                        player,
                        item,
                        performEquip = !deferHelmetEquip,
                        currentHelmetId = currentHelmetId
                    )
                ) {
                    event.isCancelled = true
                    event.setUseItemInHand(org.bukkit.event.Event.Result.DENY)
                    if (deferHelmetEquip) {
                        scheduleRejectedHelmetRollback(
                            player,
                            armorId,
                            helmetBeforeAttempt,
                            hand,
                            handBeforeAttempt
                        )
                    }
                    return
                }

                if (slot == ArmorSlot.HELMET && !deferHelmetEquip) {
                    getArmorHandler(helmetBeforeAttempt)?.onUnequip(player)
                }

                val equippedFromHand = ArmorInventoryHelper.equipOneFromHand(player, hand, slot)
                val alreadyEquippedByAnotherListener =
                    deferHelmetEquip && getCustomId(player.inventory.helmet) == armorId
                if (equippedFromHand == null && !alreadyEquippedByAnotherListener) {
                    // IA мог уже одеть шлем — всё равно добьём сет на MONITOR/next tick
                    if (deferHelmetEquip) {
                        scheduleCompleteLinkedSet(player, armorId)
                    }
                    return
                }

                event.isCancelled = true
                if (deferHelmetEquip) {
                    scheduleHelmetSideEffects(player, currentHelmetId, armorId)
                }
            }
        }

        @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
        fun verifyNeurovisorAfterInteract(event: PlayerInteractEvent) {
            if (event.action != Action.RIGHT_CLICK_AIR && event.action != Action.RIGHT_CLICK_BLOCK) {
                return
            }
            val player = event.player
            Bukkit.getScheduler().runTask(
                NeuroTech.instance,
                Runnable {
                    if (!player.isOnline) return@Runnable
                    val helmet = player.inventory.helmet ?: return@Runnable
                    val armorId = getCustomId(helmet) ?: return@Runnable
                    if (!isHelmetArmorId(armorId) || isStandaloneSet(armorId)) return@Runnable
                    scheduleCompleteLinkedSet(player, armorId)
                    scheduleInvalidNeurovisorRemoval(player)
                }
            )
        }

        /**
         * Если на голове нейровизор, а частей сета нет — добивает chest/legs/boots.
         */
        private fun scheduleCompleteLinkedSet(player: Player, armorId: String) {
            Bukkit.getScheduler().runTask(
                NeuroTech.instance,
                Runnable {
                    if (!player.isOnline) return@Runnable
                    val handler = ArmorRegistry.getArmor(armorId) ?: return@Runnable
                    if (isStandaloneSet(armorId)) return@Runnable
                    if (ArmorInventoryHelper.hasConflictingLinkedArmor(player, handler)) return@Runnable
                    if (handler.hasCompleteLinkedSet(player)) return@Runnable
                    val added = handler.ensureLinkedParts(player)
                    if (added) {
                        ArmorSwapManager.markChanged(player)
                        player.updateInventory()
                    }
                }
            )
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isHelmet(item: ItemStack): Boolean {
            val armorId = getArmorId(item)
            return isHelmetArmorId(armorId) ||
                    item.type.name.endsWith("_HELMET")
        }

        /**
         * Возвращает данные, которыми управляет текущий модуль.
         */
        private fun getArmorSlot(item: ItemStack): ArmorSlot? {
            if (isEnergyBlock(item)) return null
            val armorId = getArmorId(item)
            return when {
                isHelmetArmorId(armorId) -> ArmorSlot.HELMET
                armorId?.contains("_chestplate") == true -> ArmorSlot.CHESTPLATE
                armorId?.contains("_leggings") == true -> ArmorSlot.LEGGINGS
                armorId?.contains("_boots") == true -> ArmorSlot.BOOTS
                // Не маппим голый PLAYER_HEAD в шлем: энергоблоки и декоративные головы
                // без custom_item_id иначе попадают в armor-логику и портят meta.
                item.type.name.endsWith("_HELMET") -> ArmorSlot.HELMET
                item.type.name.endsWith("_CHESTPLATE") -> ArmorSlot.CHESTPLATE
                item.type.name.endsWith("_LEGGINGS") -> ArmorSlot.LEGGINGS
                item.type.name.endsWith("_BOOTS") -> ArmorSlot.BOOTS
                else -> null
            }
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isEnergyBlock(item: ItemStack?): Boolean {
            val id = getCustomId(item) ?: return false
            return id.contains("energyblock")
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isDatacube(item: ItemStack?): Boolean {
            if (item == null || item.type == Material.AIR) return false
            val id = getCustomId(item) ?: return false
            return id == "datacube"
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isHelmetSlot(event: InventoryClickEvent): Boolean {
            val slots = NeuroTech.instance.tuningConfig.helmetSlots.toSet()
            return event.slot in slots || event.rawSlot in slots
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isHelmetRawSlot(event: InventoryDragEvent, rawSlot: Int): Boolean {
            val converted = event.view.convertSlot(rawSlot)
            val slots = NeuroTech.instance.tuningConfig.helmetSlots.toSet()
            return converted in slots || rawSlot in slots
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isChestplateSlot(event: InventoryClickEvent): Boolean {
            return event.slot == 38 || event.rawSlot == 6
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isChestplateRawSlot(event: InventoryDragEvent, rawSlot: Int): Boolean {
            val converted = event.view.convertSlot(rawSlot)
            return converted == 38 || rawSlot == 6
        }

        /**
         * Определяет, должен ли модуль выполнить дополнительное действие.
         */
        private fun shouldAllowUniqueElytraChestInteraction(
            player: Player,
            event: InventoryClickEvent
        ): Boolean {
            val currentChestplate = event.currentItem
            if (!ArmorInventoryHelper.isVisibleLinkedChestForCurrentHelmet(player, currentChestplate))
                return false

            if (event.click == org.bukkit.event.inventory.ClickType.NUMBER_KEY) {
                return ArmorInventoryHelper.isUniqueElytra(player.inventory.getItem(event.hotbarButton))
            }

            return ArmorInventoryHelper.isUniqueElytra(event.cursor)
        }

        /**
         * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
         */
        private fun handleUniqueElytraChestSlotClick(
            event: InventoryClickEvent,
            player: Player
        ): Boolean {
            if (event.slotType != InventoryType.SlotType.ARMOR || !isChestplateSlot(event)) return false

            val currentChestplate = event.currentItem
            val managedUniqueElytra =
                ArmorInventoryHelper.isManagedUniqueElytra(player, currentChestplate)
            val visibleLinkedChest =
                ArmorInventoryHelper.isVisibleLinkedChestForCurrentHelmet(player, currentChestplate)
            if (!managedUniqueElytra && !visibleLinkedChest) return false

            if (event.click == org.bukkit.event.inventory.ClickType.NUMBER_KEY) {
                val hotbarItem = player.inventory.getItem(event.hotbarButton)
                if (managedUniqueElytra) {
                    when {
                        ArmorInventoryHelper.isUniqueElytra(hotbarItem) -> {
                            ArmorInventoryHelper.equipUniqueElytraFromInventorySlot(
                                player,
                                event.hotbarButton
                            )
                        }
                        ArmorInventoryHelper.isEmpty(hotbarItem) -> {
                            if (!ArmorInventoryHelper.restoreManagedUniqueElytraToHotbar(
                                    player,
                                    event.hotbarButton
                                )
                            ) {
                                event.isCancelled = true
                                return true
                            }
                        }
                        else -> {
                            event.isCancelled = true
                            return true
                        }
                    }
                    event.isCancelled = true
                    return true
                }

                if (ArmorInventoryHelper.isUniqueElytra(hotbarItem)) {
                    ArmorInventoryHelper.equipUniqueElytraFromInventorySlot(player, event.hotbarButton)
                    event.isCancelled = true
                    return true
                }
                return false
            }

            if (managedUniqueElytra) {
                when {
                    event.isShiftClick -> {
                        event.isCancelled = true
                        ArmorInventoryHelper.restoreManagedUniqueElytraToInventory(player)
                        return true
                    }
                    ArmorInventoryHelper.isUniqueElytra(event.cursor) -> {
                        val result =
                            ArmorInventoryHelper.equipUniqueElytraFromCursor(player, event.cursor)
                                ?: run {
                                    event.isCancelled = true
                                    return true
                                }
                        event.cursor = result.newCursor
                        event.isCancelled = true
                        return true
                    }
                    ArmorInventoryHelper.isEmpty(event.cursor) -> {
                        val result =
                            ArmorInventoryHelper.restoreManagedUniqueElytraToCursor(player)
                                ?: run {
                                    event.isCancelled = true
                                    return true
                                }
                        event.cursor = result.newCursor
                        event.isCancelled = true
                        return true
                    }
                    else -> {
                        event.isCancelled = true
                        return true
                    }
                }
            }

            if (ArmorInventoryHelper.isUniqueElytra(event.cursor)) {
                val result =
                    ArmorInventoryHelper.equipUniqueElytraFromCursor(player, event.cursor)
                        ?: run {
                            event.isCancelled = true
                            return true
                        }
                event.cursor = result.newCursor
                event.isCancelled = true
                return true
            }

            return false
        }

        /**
         * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
         */
        private fun handleEquip(
            player: Player,
            item: ItemStack,
            performEquip: Boolean = true,
            currentHelmetId: String? = null
        ): Boolean {
            val armorId = getArmorId(item) ?: return true
            if (UniqueItemRegionGuard.denyAndNotify(player, item)) return false
            if (isHelmetArmorId(armorId) && ArmorRegistry.getArmor(armorId) != null) {
                if (CooldownManager.isOnCooldown(
                        player,
                        armorId,
                        "cooldown",
                        sendMessageIfActive = true,
                        messagePath = "armor.helmet_equip_cooldown"
                    )
                ) {
                    return false
                }
            }
            if (isHelmetArmorId(armorId) && !isStandaloneSet(armorId)) {
                if (!ArmorInventoryHelper.wouldLinkedSlotsBeFree(player, currentHelmetId)) {
                    player.sendMessage(
                        NeuroTech.instance.messagesConfig.getMessage("armor.slot_occupied")
                    )
                    return false
                }
            }
            val reason = ArmorSwapManager.check(player)
            if (reason != ArmorSwapBlockReason.NONE) {
                sendSwapBlocked(player, reason)
                return false
            }
            if (performEquip) {
                val handler = ArmorRegistry.getArmor(armorId)
                handler?.onEquip(player)
                ArmorSwapManager.markChanged(player)
            }
            return true
        }

        /**
         * Инкапсулирует отдельный шаг обработки игрового события.
         */
        private fun scheduleHelmetSideEffects(
            player: Player,
            previousHelmetId: String?,
            newHelmetId: String?
        ) {
            if (previousHelmetId == null && newHelmetId == null) return

            if (previousHelmetId != newHelmetId) {
                previousHelmetId
                    ?.let { ArmorRegistry.getArmor(it) }
                    ?.onUnequip(player)
            }

            newHelmetId
                ?.let { ArmorRegistry.getArmor(it) }
                ?.onEquip(player)

            ArmorSwapManager.markChanged(player)
            Bukkit.getScheduler().runTask(
                NeuroTech.instance,
                Runnable {
                    if (!player.isOnline) return@Runnable
                    player.updateInventory()
                    com.nexwave.neuro.hud.ArmorDurabilityHud.syncAfterArmorChange(player)
                }
            )
        }

        /**
         * Some custom-item plugins complete their own helmet equip after the interaction
         * has been denied. Restore both affected slots if that happened.
         */
        private fun scheduleRejectedHelmetRollback(
            player: Player,
            rejectedArmorId: String,
            previousHelmet: ItemStack?,
            hand: org.bukkit.inventory.EquipmentSlot,
            previousHandItem: ItemStack
        ) {
            Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                if (!player.isOnline) return@Runnable

                if (getCustomId(player.inventory.helmet) == rejectedArmorId) {
                    ArmorInventoryHelper.setArmorItem(player, ArmorSlot.HELMET, previousHelmet)
                    when (hand) {
                        org.bukkit.inventory.EquipmentSlot.OFF_HAND ->
                            player.inventory.setItemInOffHand(previousHandItem.clone())
                        else -> player.inventory.setItemInMainHand(previousHandItem.clone())
                    }
                }
                player.updateInventory()
            })
        }

        private fun scheduleRejectedCursorHelmetRollback(
            player: Player,
            rejectedArmorId: String,
            previousHelmet: ItemStack?
        ) {
            Bukkit.getScheduler().runTaskLater(NeuroTech.instance, Runnable {
                if (!player.isOnline) return@Runnable

                val equippedHelmet = player.inventory.helmet ?: return@Runnable
                if (getCustomId(equippedHelmet) != rejectedArmorId) return@Runnable

                ArmorRegistry.getArmor(rejectedArmorId)?.let { handler ->
                    handler.removeModifiers(player)
                    handler.cleanupPlayer(player.uniqueId)
                }
                ArmorInventoryHelper.setArmorItem(player, ArmorSlot.HELMET, previousHelmet)

                val returnedHelmet = equippedHelmet.clone()
                if (ArmorInventoryHelper.isEmpty(player.itemOnCursor)) {
                    player.setItemOnCursor(returnedHelmet)
                } else {
                    val leftovers = player.inventory.addItem(returnedHelmet)
                    leftovers.values.forEach { player.world.dropItemNaturally(player.location, it) }
                }
                player.updateInventory()
            }, 2L)
        }

        private fun scheduleInvalidNeurovisorRemoval(player: Player) {
            Bukkit.getScheduler().runTaskLater(NeuroTech.instance, Runnable {
                if (!player.isOnline) return@Runnable

                val helmet = player.inventory.helmet ?: return@Runnable
                val armorId = getArmorId(helmet) ?: return@Runnable
                if (!isHelmetArmorId(armorId) || isStandaloneSet(armorId)) return@Runnable
                val handler = ArmorRegistry.getArmor(armorId) ?: return@Runnable
                if (!ArmorInventoryHelper.hasConflictingLinkedArmor(player, handler)) return@Runnable

                handler.removeModifiers(player)
                handler.cleanupPlayer(player.uniqueId)
                player.inventory.helmet = null
                val leftovers = player.inventory.addItem(helmet.clone())
                leftovers.values.forEach { player.world.dropItemNaturally(player.location, it) }
                player.updateInventory()
            }, 2L)
        }

        /**
         * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
         */
        private fun handleUnequip(player: Player, item: ItemStack): Boolean {
            val armorId = getArmorId(item) ?: return true
            val reason = ArmorSwapManager.check(player)
            if (reason != ArmorSwapBlockReason.NONE) {
                sendSwapBlocked(player, reason)
                return false
            }
            val handler = ArmorRegistry.getArmor(armorId)
            handler?.onUnequip(player)
            ArmorSwapManager.markChanged(player)
            return true
        }

        /**
         * Отправляет данные или уведомление в нужную точку системы.
         */
        private fun sendSwapBlocked(player: Player, reason: ArmorSwapBlockReason) {
            when (reason) {
                ArmorSwapBlockReason.PVP ->
                    player.sendMessage(
                        NeuroTech.instance.messagesConfig.getMessage("combat.armor_swap_pvp")
                    )
                ArmorSwapBlockReason.COOLDOWN -> {
                    val time = String.format("%.1f", ArmorSwapManager.getRemainingSeconds(player))
                    player.sendMessage(
                        NeuroTech.instance.messagesConfig.getMessage(
                            "combat.armor_swap_cooldown",
                            mapOf("time" to time)
                        )
                    )
                }
                ArmorSwapBlockReason.NONE -> {}
            }
        }

        /**
         * Возвращает данные, которыми управляет текущий модуль.
         */
        private fun getArmorId(item: ItemStack): String? {
            val id = getCustomId(item) ?: return null

            if ((id.endsWith("_neirovisor") || id.endsWith("_helmet")) &&
                ArmorRegistry.getArmor(id) != null
            )
                return id
            if (id.contains("_chestplate") || id.contains("_leggings") || id.contains("_boots"))
                return id
            return null
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isHelmetArmorId(id: String?): Boolean {
            if (id == null) return false
            return id.endsWith("_neirovisor") || id.endsWith("_helmet")
        }

        /**
         * Обрабатывает событие `PrepareSmithingEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler(ignoreCancelled = true)
        fun onPrepareSmithing(event: PrepareSmithingEvent) {
            val inventory = event.inventory
            val base = inventory.getItem(0)
            if (!isScarletItem(base)) return
            event.result = null
        }

        /**
         * Обрабатывает событие `InventoryClickEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        fun onSmithingClick(event: InventoryClickEvent) {
            val player = event.whoClicked as? Player ?: return
            if (event.inventory.type != InventoryType.SMITHING) return
            if (event.slotType != InventoryType.SlotType.RESULT) return

            val smithing = event.inventory as? SmithingInventory ?: return
            val base = smithing.getItem(0)
            if (!isScarletItem(base)) return

            event.isCancelled = true
            player.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage("armor.scarlet.no_netherite_upgrade")
            )
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isScarletItem(item: ItemStack?): Boolean {
            val id = getCustomId(item) ?: return false
            return id == "scarlet_helmet" ||
                    id == "scarlet_neirovisor" ||
                    id == "scarlet_chestplate" ||
                    id == "scarlet_leggings" ||
                    id == "scarlet_boots"
        }

        /**
         * Возвращает данные, которыми управляет текущий модуль.
         */
        private fun getCustomId(item: ItemStack?): String? {
            return ItemManager.resolveCustomItemId(item)
        }

        /**
         * Возвращает данные, которыми управляет текущий модуль.
         */
        private fun getArmorHandler(item: ItemStack?): ArmorHandler? {
            if (item == null || !item.hasItemMeta()) return null
            val armorId = getArmorId(item) ?: return null
            return ArmorRegistry.getArmor(armorId)
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isStandaloneSet(id: String): Boolean {
            return standaloneSetBases.any { id.startsWith(it) }
        }

        /**
         * Проверяет, выполняется ли условие, важное для текущей логики.
         */
        private fun isLinkedPartId(id: String): Boolean {
            val base =
                when {
                    id.endsWith("_chestplate") -> id.removeSuffix("_chestplate")
                    id.endsWith("_leggings") -> id.removeSuffix("_leggings")
                    id.endsWith("_boots") -> id.removeSuffix("_boots")
                    else -> return false
                }
            if (base in standaloneSetBases) return false
            return ArmorRegistry.getArmor("${base}_neirovisor") != null
        }

        /**
         * Обрабатывает событие `PlayerToggleSneakEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler
        fun onSneak(event: PlayerToggleSneakEvent) {
            if (!event.isSneaking) return
            val player = event.player

            if (player.openInventory.type != InventoryType.CRAFTING) return

            if (ArmorRegistry.isArmorDisabled(player.uniqueId)) return

            val helmet = player.inventory.helmet ?: return
            if (UniqueItemRegionGuard.denyAndNotify(player, helmet)) return
            val armorId = getArmorId(helmet) ?: return

            val cfg = NeuroTech.instance.sneakConfig
            if (!cfg.armorSneakEnabled) return
            val sTaps =
                com.nexwave.neuro.utils.ActivationSettings.get(
                    armorId,
                    "sneak-taps",
                    cfg.armorDashTaps
                )
            val sWindow =
                com.nexwave.neuro.utils.ActivationSettings.get(
                    armorId,
                    "sneak-window-ms",
                    cfg.armorDashWindowMs
                )
            val sKey = com.nexwave.neuro.utils.ActivationSettings.tapKey(player.uniqueId, armorId)
            val triggered =
                com.nexwave.neuro.utils.SneakTapTracker.registerTap(
                    armorSneakStates,
                    sKey,
                    sTaps,
                    sWindow
                )
            if (!triggered) return
            val handler = ArmorRegistry.getArmor(armorId) ?: return

            val abilityEvent = NeuroAbilityUseEvent(player, armorId, helmet, "armor_sneak", null)
            Bukkit.getPluginManager().callEvent(abilityEvent)

            handler.onEvent(event)
        }

        /**
         * Позволяет изменить или дополнить обработку урона в момент его нанесения.
         */
        @EventHandler
        fun onDamage(event: EntityDamageByEntityEvent) {
            if (event.isCancelled) return
            if (event.damager is Player) {
                val player = event.damager as Player
                if (!ArmorRegistry.isArmorDisabled(player.uniqueId)) {
                    val helmet = player.inventory.helmet
                    if (helmet != null && !UniqueItemRegionGuard.isUseBlocked(player, helmet)) {
                        val armorId = getArmorId(helmet)
                        if (armorId != null) {
                            ArmorRegistry.getArmor(armorId)?.onEvent(event)
                        }
                    }
                }
            }

            if (event.entity is Player) {
                val player = event.entity as Player
                if (!ArmorRegistry.isArmorDisabled(player.uniqueId)) {
                    val helmet = player.inventory.helmet
                    if (helmet != null && !UniqueItemRegionGuard.isUseBlocked(player, helmet)) {
                        val armorId = getArmorId(helmet)
                        if (armorId != null) {
                            ArmorRegistry.getArmor(armorId)?.onEvent(event)
                        }
                    }
                }
            }
        }

        /**
         * Обрабатывает событие `PlayerItemDamageEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler(ignoreCancelled = true)
        fun onItemDamage(event: PlayerItemDamageEvent) {
            val item = event.item
            if (VirtualArmorDurability.handleItemDamage(event.player, item, event.damage)) {
                event.isCancelled = true
            }
        }

        /**
         * Обрабатывает событие `PlayerExpChangeEvent` и запускает профильную реакцию модуля.
         */
        @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
        fun onExpChange(event: PlayerExpChangeEvent) {
            if (event.amount <= 0) return
            val player = event.player

            val helmet = player.inventory.helmet ?: return
            if (!helmet.hasItemMeta()) return
            val meta = helmet.itemMeta ?: return

            val helmetId =
                meta.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
                    ?: return
            if (ArmorRegistry.getArmor(helmetId) == null) return

            if (meta.getEnchantLevel(Enchantment.MENDING) <= 0) return

            val hudState = VirtualArmorDurability.getHudState(player) ?: return
            if (hudState.current >= hudState.max) return

            val rawRepair =
                ItemManager.getItemById(helmetId)?.extraSettings?.get("mending-repair-per-xp")
            val repairPerXp =
                when (rawRepair) {
                    is Number -> rawRepair.toInt().coerceAtLeast(1)
                    is String -> rawRepair.toIntOrNull()?.coerceAtLeast(1) ?: 2
                    else -> 2
                }
            val maxRepairable = event.amount * repairPerXp
            val actualRepaired = VirtualArmorDurability.applyRepair(player, helmetId, maxRepairable)
            if (actualRepaired <= 0) return

            val xpConsumed = (actualRepaired + repairPerXp - 1) / repairPerXp
            event.amount = (event.amount - xpConsumed).coerceAtLeast(0)
        }
    }
