package com.nexwave.neuro.weapon

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import com.nexwave.neuro.combat.SwapPolicy
import com.nexwave.neuro.combat.WeaponSwapManager
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.UniqueItemRegionGuard
import com.nexwave.neuro.utils.SneakTapTracker
import com.nexwave.neuro.utils.ActivationSettings
import com.nexwave.neuro.utils.CooldownHud
import com.nexwave.neuro.weapon.impl.PulseRifle
import io.papermc.paper.event.entity.EntityLoadCrossbowEvent
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.LivingEntity
import org.bukkit.inventory.meta.CrossbowMeta
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.player.PlayerAnimationEvent
import org.bukkit.event.player.PlayerAnimationType
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.event.player.PlayerItemHeldEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.event.player.PlayerToggleSneakEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.InventoryHolder
import org.bukkit.metadata.FixedMetadataValue
import org.bukkit.persistence.PersistentDataType
import java.util.UUID

/**
 * Содержит обработчики игровых событий для модуля оружия.
 */
class WeaponListener : Listener {
    companion object {

        private val chargeLockedUntil = mutableMapOf<UUID, Long>()

        /**
         * Инкапсулирует отдельный шаг обработки игрового события.
         */
        fun cleanup(uuid: UUID) {
            chargeLockedUntil.remove(uuid)
        }
    }

    private val sneakStates    = mutableMapOf<String, SneakTapTracker.State>()

    private val interactStates = mutableMapOf<String, SneakTapTracker.State>()

    /**
     * Обрабатывает событие `EntityLoadCrossbowEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onLoadCrossbow(event: EntityLoadCrossbowEvent) {
        val player = event.entity as? Player ?: return
        val item = event.crossbow ?: return
        if (UniqueItemRegionGuard.denyAndNotify(player, item)) {
            event.isCancelled = true
            return
        }
        val handler = getHandler(item) as? PulseRifle ?: return

        event.setConsumeItem(false)
        event.isCancelled = true
        handler.onCrossbowLoad(player, item)
        NeuroTech.instance.server.scheduler.runTask(NeuroTech.instance, Runnable {
            player.updateInventory()
        })
    }

    /**
     * Обрабатывает событие `EntityShootBowEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onShoot(event: EntityShootBowEvent) {
        if (event.isCancelled) return
        if (event.entity !is Player) return
        val player = event.entity as Player
        val item = event.bow ?: return

        if (!WeaponSwapManager.canUse(player, item)) {
            event.isCancelled = true
            return
        }

        val handler = getHandler(item)
        if (handler != null) {

            val abilityEvent = NeuroAbilityUseEvent(player, handler.id, item, "shoot", null)
            Bukkit.getPluginManager().callEvent(abilityEvent)

            event.projectile.setMetadata(Keys.WEAPON_ID_TAG, FixedMetadataValue(NeuroTech.instance, handler.id))
            handler.onShoot(player, item, event)
            if (hasOverridden(handler, "onShoot", Player::class.java, ItemStack::class.java, Event::class.java)) {
                WeaponSwapManager.onAbilityUsed(player, item)
            }

            if (!NeuroTech.instance.sneakConfig.bowShiftShotEnabled) {
                event.projectile.removeMetadata(Keys.SHIFT_SHOT_TAG, NeuroTech.instance)
            }
        }

        if (item.type == Material.CROSSBOW) {
            val lockoutMs = getChargeLockoutMs(getCustomId(item))
            if (lockoutMs > 0) {
                val lockoutTicks = ((lockoutMs + 49L) / 50L).toInt().coerceAtLeast(1)
                player.setCooldown(Material.CROSSBOW, lockoutTicks)
                chargeLockedUntil[player.uniqueId] = System.currentTimeMillis() + lockoutMs
            }
        }
    }

    /**
     * Обрабатывает событие `ProjectileHitEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onHit(event: ProjectileHitEvent) {
        val projectile = event.entity
        if (!projectile.hasMetadata(Keys.WEAPON_ID_TAG)) return

        val weaponId = projectile.getMetadata(Keys.WEAPON_ID_TAG)[0].value().toString()
        val handler = WeaponRegistry.getWeapon(weaponId) ?: return
        val shooter = projectile.shooter as? Player ?: return

        val abilityEvent = NeuroAbilityUseEvent(shooter, weaponId, null, "projectile_hit", event.hitEntity)
        Bukkit.getPluginManager().callEvent(abilityEvent)

        handler.onHit(shooter, event.hitEntity, event)
    }

    /**
     * Обрабатывает событие `EntityDamageByEntityEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onAttack(event: EntityDamageByEntityEvent) {
        if (event.isCancelled) return
        if (event.damager !is Player) return
        val player = event.damager as Player
        val item = player.inventory.itemInMainHand
        if (!WeaponSwapManager.canUse(player, item)) {
            event.isCancelled = true
            return
        }
        val handler = getHandler(item) ?: return

        if (event.entity is LivingEntity) {
            val damageOverride = getAttackDamageOverride(item)
            if (damageOverride != null && damageOverride > 0.0) {
                event.damage = damageOverride
            }

            val abilityEvent = NeuroAbilityUseEvent(player, handler.id, item, "attack", event.entity)
            Bukkit.getPluginManager().callEvent(abilityEvent)

            handler.onAttack(player, event.entity as LivingEntity, item, event)
            if (hasOverridden(handler, "onAttack", Player::class.java, LivingEntity::class.java, ItemStack::class.java, EntityDamageByEntityEvent::class.java)) {
                WeaponSwapManager.onAbilityUsed(player, item)
            }
        }
    }

    /**
     * Обрабатывает событие `EntityDamageByEntityEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onProjectileDamage(event: EntityDamageByEntityEvent) {
        if (event.isCancelled) return
        val projectile = event.damager as? org.bukkit.entity.Projectile ?: return
        if (!projectile.hasMetadata(Keys.WEAPON_ID_TAG)) return

        val weaponId = projectile.getMetadata(Keys.WEAPON_ID_TAG)[0].value().toString()
        val handler = WeaponRegistry.getWeapon(weaponId) ?: return
        val shooter = projectile.shooter as? Player ?: return

        val abilityEvent = NeuroAbilityUseEvent(shooter, weaponId, null, "projectile_damage", event.entity)
        Bukkit.getPluginManager().callEvent(abilityEvent)

        handler.onHit(shooter, event.entity, event)
    }

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInteract(event: PlayerInteractEvent) {
        val player = event.player
        val item = event.item ?: run {
            when (event.hand) {
                EquipmentSlot.OFF_HAND -> player.inventory.itemInOffHand
                else -> player.inventory.itemInMainHand
            }
        }
        if (item.type == Material.AIR) return

        if (event.hand == EquipmentSlot.OFF_HAND) return
        // Resolve ItemsAdder identity before checking the unique-item region policy.
        ItemManager.resolveCustomItemId(item)
        // Paper can pre-cancel an air interaction when vanilla has no use for the item
        // (notably swords). Region-denied custom items still must not activate.
        if (UniqueItemRegionGuard.denyAndNotify(player, item)) return
        if (event.useItemInHand() == Event.Result.DENY) return
        if (event.isCancelled && event.action != Action.RIGHT_CLICK_AIR) return
        if (event.action == Action.RIGHT_CLICK_AIR || event.action == Action.RIGHT_CLICK_BLOCK) {
            if (isRangedItem(item)) {
                val rangedHandler = getHandler(item) ?: return

                if (item.type == Material.CROSSBOW) {
                    val cbMeta = item.itemMeta as? CrossbowMeta
                    val isCharged = cbMeta?.hasChargedProjectiles() ?: false
                    if (!isCharged) {
                        val lockedUntil = chargeLockedUntil[player.uniqueId] ?: 0L
                        if (System.currentTimeMillis() < lockedUntil) {
                            event.isCancelled = true
                            val remaining = (lockedUntil - System.currentTimeMillis()) / 1000.0
                            CooldownHud.showBlocked(player, getCustomId(item) ?: "crossbow", "charge-lockout", remaining)
                            return
                        }

                        if (rangedHandler is PulseRifle) {
                            // Vanilla only starts loading a crossbow when an arrow or a firework is
                            // available. The pulse rifle uses its configured core instead, so load
                            // its technical projectile directly from the interaction event.
                            event.isCancelled = true
                            event.setUseItemInHand(Event.Result.DENY)
                            rangedHandler.onCrossbowLoad(player, item)
                            NeuroTech.instance.server.scheduler.runTask(
                                NeuroTech.instance,
                                Runnable { if (player.isOnline) player.updateInventory() }
                            )
                            return
                        }
                    }
                }
                if (rangedHandler.id != "pulse_rifle") return
            }
        }
        val handlerForSkip = getHandler(item)
        if (shouldSkipRightClick(event)) {
            if (handlerForSkip == null || handlerForSkip.id != "resonator") return
        }
        val handler = handlerForSkip ?: return

        val cfg = NeuroTech.instance.sneakConfig
        if (!cfg.weaponInteractEnabled) return

        val allowed = when (event.action) {
            Action.RIGHT_CLICK_AIR   -> cfg.weaponRightClickAir
            Action.RIGHT_CLICK_BLOCK -> cfg.weaponRightClickBlock
            Action.LEFT_CLICK_AIR    -> cfg.weaponLeftClickAir
            Action.LEFT_CLICK_BLOCK  -> cfg.weaponLeftClickBlock
            else                     -> false
        }
        if (!allowed) return

        val iTaps   = ActivationSettings.get(handler.id, "interact-taps",      cfg.weaponInteractTaps)
        val iWindow = ActivationSettings.get(handler.id, "interact-window-ms", cfg.weaponInteractWindowMs)
        val iKey    = ActivationSettings.tapKey(player.uniqueId, handler.id)
        if (!SneakTapTracker.registerTap(interactStates, iKey, iTaps, iWindow)) return

        handler.onInteract(player, item, event)
        if (!isRangedItem(item) || handler.id == "pulse_rifle") {
            if (hasOverridden(handler, "onInteract", Player::class.java, ItemStack::class.java, Event::class.java) ||
                hasOverridden(handler, "onInteract", Player::class.java, ItemStack::class.java, PlayerInteractEvent::class.java)) {
                WeaponSwapManager.onAbilityUsed(player, item)
            }
        }
    }

    /**
     * Обрабатывает событие `PlayerAnimationEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onPlayerAnimation(event: PlayerAnimationEvent) {
        if (event.isCancelled) return
        if (event.animationType != PlayerAnimationType.ARM_SWING) return

        val player = event.player
        val item = player.inventory.itemInMainHand
        if (UniqueItemRegionGuard.denyAndNotify(player, item)) {
            event.isCancelled = true
            return
        }
        if (item.type == Material.AIR || !item.hasItemMeta()) return

        val handler = getHandler(item) ?: return

        if (handler.id != "resonator") return

        if (!WeaponSwapManager.canUse(player, item)) {
            return
        }

        handler.onPlayerAnimation(player, event)
    }

    /**
     * Обрабатывает событие `PlayerInteractEntityEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInteractEntity(event: PlayerInteractEntityEvent) {
        if (event.isCancelled) return
        val player = event.player
        val item = if (event.hand == EquipmentSlot.OFF_HAND) player.inventory.itemInOffHand else player.inventory.itemInMainHand
        if (item.type == Material.AIR) return
        if (event.hand == EquipmentSlot.OFF_HAND && SwapPolicy.isResonator(item)) {
            event.isCancelled = true
            sendResonatorMessage(player, "weapon.resonator.main_hand_only")
            return
        }
        if (isRangedItem(item)) return
        if (!WeaponSwapManager.canUse(player, item)) {
            event.isCancelled = true
            return
        }
        val handler = getHandler(item) ?: return

        handler.onInteractEntity(player, item, event)
    }

    /**
     * Обрабатывает событие `PlayerToggleSneakEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onSneak(event: PlayerToggleSneakEvent) {
        if (!event.isSneaking) return
        if (event.isCancelled) return
        val player = event.player

        if (player.openInventory.type != InventoryType.CRAFTING && player.openInventory.type != InventoryType.CREATIVE) return

        val item = player.inventory.itemInMainHand
        if (UniqueItemRegionGuard.denyAndNotify(player, item)) return
        if (!WeaponSwapManager.canUse(player, item)) {
            event.isCancelled = true
            return
        }
        val handler = getHandler(item) ?: return

        val cfg = NeuroTech.instance.sneakConfig
        if (!cfg.weaponSneakEnabled) return

        val sTaps   = ActivationSettings.get(handler.id, "sneak-taps",      cfg.weaponTaps)
        val sWindow = ActivationSettings.get(handler.id, "sneak-window-ms", cfg.weaponWindowMs)
        val sKey    = ActivationSettings.tapKey(player.uniqueId, handler.id)
        val triggered = SneakTapTracker.registerTap(sneakStates, sKey, sTaps, sWindow)
        if (!triggered) return

        val abilityEvent = NeuroAbilityUseEvent(player, handler.id, item, if (sTaps <= 1) "sneak" else "double_sneak", null)
        Bukkit.getPluginManager().callEvent(abilityEvent)

        handler.onSneak(player, item, true)
        if (hasOverridden(handler, "onSneak", Player::class.java, ItemStack::class.java, Boolean::class.java)) {
            WeaponSwapManager.onAbilityUsed(player, item)
        }
    }

    /**
     * Обрабатывает событие `PlayerDeathEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onKill(event: PlayerDeathEvent) {
        val victim = event.entity
        val killer = victim.killer ?: return
        val item = killer.inventory.itemInMainHand
        val handler = getHandler(item) ?: return

        handler.onKill(killer, victim, item, event)
    }

    /**
     * Обрабатывает событие `PlayerItemHeldEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onItemHeld(event: PlayerItemHeldEvent) {
        if (event.isCancelled) return
        val player = event.player
        val oldItem = player.inventory.getItem(event.previousSlot)
        val newItem = player.inventory.getItem(event.newSlot)

        getHandler(oldItem)?.onUnheld(player)
        getHandler(newItem)?.onHeld(player)

        val reason = SwapPolicy.checkHands(newItem, player.inventory.itemInOffHand)
        if (reason == SwapPolicy.HandRuleViolation.RESONATOR_OFFHAND_LOCKED) {
            event.isCancelled = true
            sendResonatorMessage(player, reason.messagePath ?: return)
        }
    }

    /**
     * Обрабатывает событие `PlayerSwapHandItemsEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onSwapHands(event: PlayerSwapHandItemsEvent) {
        if (event.isCancelled) return
    }

    /**
     * Обрабатывает событие `InventoryClickEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return

        if (isOffHandSlot(event)) {
            return
        }

        if (!hasUsableOffHandItem(player)) return
        if (!isSelectedHotbarSlot(event, player)) return

        val cursorReason = SwapPolicy.checkHands(event.cursor, player.inventory.itemInOffHand)
        if (cursorReason == SwapPolicy.HandRuleViolation.RESONATOR_OFFHAND_LOCKED) {
            event.isCancelled = true
            sendResonatorMessage(player, cursorReason.messagePath ?: return)
            return
        }

        if (event.click == ClickType.NUMBER_KEY) {
            val hotbarItem = player.inventory.getItem(event.hotbarButton)
            val numberReason = SwapPolicy.checkHands(hotbarItem, player.inventory.itemInOffHand)
            if (numberReason == SwapPolicy.HandRuleViolation.RESONATOR_OFFHAND_LOCKED) {
                event.isCancelled = true
                sendResonatorMessage(player, numberReason.messagePath ?: return)
            }
        }
    }

    /**
     * Обрабатывает событие `InventoryDragEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInventoryDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return

        if (!hasUsableOffHandItem(player)) return
        if (event.rawSlots.any { isSelectedHotbarRawSlot(event, player, it) } &&
            SwapPolicy.checkHands(event.oldCursor, player.inventory.itemInOffHand) == SwapPolicy.HandRuleViolation.RESONATOR_OFFHAND_LOCKED
        ) {
            event.isCancelled = true
            sendResonatorMessage(player, "weapon.resonator.offhand_locked")
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getHandler(item: ItemStack?): WeaponHandler? {
        val id = ItemManager.resolveCustomItemId(item) ?: return null
        return WeaponRegistry.getWeapon(id)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getAttackDamageOverride(item: ItemStack?): Double? {
        val id = ItemManager.resolveCustomItemId(item) ?: return null
        val customItem = ItemManager.getItemById(id) ?: return null
        val raw = customItem.extraSettings["attack-damage"] ?: return null
        return when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull()
            else -> null
        }
    }

    /**
     * Определяет, должен ли модуль выполнить дополнительное действие.
     */
    private fun shouldSkipRightClick(event: PlayerInteractEvent): Boolean {
        if (event.action != Action.RIGHT_CLICK_BLOCK) return false
        val block = event.clickedBlock ?: return false
        return block.type.isInteractable || block.state is InventoryHolder
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isRangedItem(item: ItemStack): Boolean {
        val customId = ItemManager.resolveCustomItemId(item)
        if (customId != null) {
            val customItem = ItemManager.getItemById(customId)
            val weaponType = (customItem?.extraSettings?.get("weapon-type") as? String)?.lowercase()
            if (weaponType == "ranged") return true
        }

        return item.type == Material.BOW || item.type == Material.CROSSBOW || item.type == Material.TRIDENT
    }

    /**
     * Проверяет наличие состояния или свойства, важного для текущей логики.
     */
    private fun hasUsableOffHandItem(player: Player): Boolean {
        return !isAir(player.inventory.itemInOffHand)
    }

    /**
     * Проверяет наличие состояния или свойства, важного для текущей логики.
     */
    private fun hasRealItem(item: ItemStack?): Boolean {
        return !isAir(item)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isAir(item: ItemStack?): Boolean {
        return item == null || item.type == Material.AIR
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isOffHandSlot(event: InventoryClickEvent): Boolean {
        return event.slot == 40 && event.clickedInventory?.type == InventoryType.PLAYER
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isOffHandRawSlot(view: org.bukkit.inventory.InventoryView, rawSlot: Int): Boolean {
        val inv = view.getInventory(rawSlot)
        return inv != null && inv.type == InventoryType.PLAYER && view.convertSlot(rawSlot) == 40
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isSelectedHotbarSlot(event: InventoryClickEvent, player: Player): Boolean {
        if (event.clickedInventory?.type != InventoryType.PLAYER) return false
        val heldSlot = player.inventory.heldItemSlot
        return event.slot == heldSlot || event.rawSlot == heldSlot + 36
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isSelectedHotbarRawSlot(event: InventoryDragEvent, player: Player, rawSlot: Int): Boolean {
        val heldSlot = player.inventory.heldItemSlot
        val converted = event.view.convertSlot(rawSlot)
        return converted == heldSlot || rawSlot == heldSlot + 36
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getCustomId(item: ItemStack?): String? {
        return ItemManager.resolveCustomItemId(item)
    }

    /**
     * Отправляет данные или уведомление в нужную точку системы.
     */
    private fun sendResonatorMessage(player: Player, path: String) {
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage(path))
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getChargeLockoutMs(id: String?): Long {
        val perItem = if (id.isNullOrBlank()) -1 else ActivationSettings.get(id, "charge-lockout", -1)
        val seconds = if (perItem >= 0) perItem.toLong()
                      else NeuroTech.instance.sneakConfig.crossbowChargeLockout.toLong()
        return seconds * 1000L
    }

    private val overriddenCache = mutableMapOf<String, Boolean>()

    /**
     * Проверяет наличие состояния или свойства, важного для текущей логики.
     */
    private fun hasOverridden(handler: WeaponHandler, methodName: String, vararg paramTypes: Class<*>): Boolean {
        val signature = paramTypes.joinToString(",") { it.name }
        val key = "${handler.javaClass.name}::$methodName($signature)"
        return overriddenCache.getOrPut(key) {
            try {
                val method = handler.javaClass.getMethod(methodName, *paramTypes)
                method.declaringClass != WeaponHandler::class.java
            } catch (e: Exception) {
                false
            }
        }
    }
}
