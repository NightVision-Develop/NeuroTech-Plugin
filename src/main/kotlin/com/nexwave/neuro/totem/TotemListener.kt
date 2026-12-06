package com.nexwave.neuro.totem

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.combat.SwapPolicy
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.utils.ParticleUtils
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.EnderCrystal
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityPickupItemEvent
import org.bukkit.event.entity.EntityResurrectEvent
import org.bukkit.event.entity.FoodLevelChangeEvent
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.event.player.PlayerItemHeldEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.util.UUID

/**
 * Содержит обработчики игровых событий для модуля тотемов.
 */
class TotemListener : Listener {
    private val autoTotemId = "totem_reboot_auto"
    private val autoLimitMessageAt = mutableMapOf<UUID, Long>()
    private val autoLimitMessageCooldownMs = 2000L

    private val pendingTotemActivation = mutableSetOf<UUID>()

    /**
     * Обрабатывает событие `PlayerItemHeldEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onItemHeld(event: PlayerItemHeldEvent) {
        val player = event.player
        if (AutoTotemInventoryGuard.shouldBlockSelection(player, event.newSlot)) {
            event.isCancelled = true
            return
        }
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            if (player.isOnline) TotemManager.onHeldChanged(player)
        })
    }

    /**
     * Обрабатывает событие `PlayerSwapHandItemsEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onSwapHands(event: PlayerSwapHandItemsEvent) {
        val player = event.player

        if (AutoTotemInventoryGuard.shouldBlockHandSwap(event.mainHandItem, event.offHandItem)) {
            event.isCancelled = true
            return
        }

        if(TotemManager.getActiveTotemId(player) != null && TotemManager.getSwapRemainingSeconds(player) > 0) {
            event.isCancelled = true
            val rem = TotemManager.getSwapRemainingSeconds(player)
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage(
                "totem.swap_cooldown", mapOf("time" to String.format("%.1f", rem))
            ))
            return
        }

        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            if (player.isOnline) TotemManager.onHeldChanged(player)
        })
    }

    /**
     * Обрабатывает событие `InventoryClickEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return

        if (AutoTotemInventoryGuard.shouldBlockClick(event, player)) {
            event.isCancelled = true
            return
        }

        val cursorId  = TotemManager.getNeuroId(event.cursor)
        val clickedId = TotemManager.getNeuroId(event.currentItem)

        val isTotemRelated =
            (cursorId != null && cursorId.startsWith("totem_reboot")) ||
                    (clickedId != null && clickedId.startsWith("totem_reboot")) ||
                    (event.slot == 40 && event.clickedInventory?.type == InventoryType.PLAYER)

        if (!isTotemRelated) return

        if (TotemManager.getSwapRemainingSeconds(player) > 0) {
            event.isCancelled = true
            val rem = TotemManager.getSwapRemainingSeconds(player)
            player.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage(
                    "totem.swap_cooldown",
                    mapOf("time" to String.format("%.1f", rem))
                )
            )
            return
        }

        if (!event.isCancelled) handleAutoTotemLimit(event, player)

        if (!event.isCancelled) {
            Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                if (player.isOnline) TotemManager.onHeldChanged(player)
            })
        }
    }

    /**
     * Обрабатывает событие `InventoryDragEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInventoryDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return

        if (AutoTotemInventoryGuard.shouldBlockDrag(event, player)) {
            event.isCancelled = true
            return
        }

        if (handleAutoTotemLimit(event, player)) {
            event.isCancelled = true
            return
        }

        if (!touchesHeldTotemSlots(event, player)) return
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            if (player.isOnline) TotemManager.onHeldChanged(player)
        })
    }

    /**
     * Обрабатывает событие `PlayerDropItemEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onDrop(event: PlayerDropItemEvent) {
        val player = event.player
        if (AutoTotemInventoryGuard.shouldBlockDrop(event.itemDrop.itemStack)) {
            event.isCancelled = true
            return
        }

        if (!isRebootTotem(event.itemDrop.itemStack)) return
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            if (player.isOnline) TotemManager.onHeldChanged(player)
        })
    }

    /**
     * Позволяет изменить или дополнить обработку урона в момент его нанесения.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    fun onDamage(event: EntityDamageEvent) {
        val player = event.entity as? Player ?: return
        if (event.isCancelled) return
        if (player.health - event.finalDamage > 0.0) return

        if (pendingTotemActivation.contains(player.uniqueId)) {
            event.isCancelled = true
            return
        }

        if (tryActivateHeldTotem(player, event)) return
        if (tryActivateAutoTotem(player, event)) return
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun tryActivateHeldTotem(player: Player, event: EntityDamageEvent): Boolean {
        val totemId = TotemManager.getHeldTotemId(player) ?: return false
        val slot = findHeldTotemSlot(player, totemId) ?: return false
        val settings = ItemManager.getItemById(totemId)?.extraSettings ?: emptyMap()

        event.isCancelled = true
        pendingTotemActivation.add(player.uniqueId)

        player.playEffect(org.bukkit.EntityEffect.TOTEM_RESURRECT)

        Bukkit.getScheduler().runTaskLater(NeuroTech.instance, Runnable {
            if (player.isOnline) {
                consumeTotem(player, slot)
                TotemManager.onHeldChanged(player)
            }
        }, 1L)

        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            pendingTotemActivation.remove(player.uniqueId)
            if (player.isOnline) applyDeathSaveEffects(player, totemId, settings)
        })

        spawnActivationParticles(player, settings)
        player.playSound(player.location, Sound.ITEM_TOTEM_USE, 0.8f, 1.3f)
        if (totemId == "totem_reboot_plus") {
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("totem.plus.activated"))
        }
        return true
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun tryActivateAutoTotem(player: Player, event: EntityDamageEvent): Boolean {
        val mainItem = player.inventory.itemInMainHand
        val offItem  = player.inventory.itemInOffHand
        if (mainItem.type == Material.TOTEM_OF_UNDYING || offItem.type == Material.TOTEM_OF_UNDYING) return false

        val (slot, _) = findAutoTotemInInventory(player) ?: return false
        val settings = ItemManager.getItemById("totem_reboot_auto")?.extraSettings ?: emptyMap()

        event.isCancelled = true
        pendingTotemActivation.add(player.uniqueId)

        val oldOffHand = player.inventory.itemInOffHand.clone()
        val totemStack = player.inventory.getItem(slot)?.clone() ?: ItemStack(Material.TOTEM_OF_UNDYING)

        player.inventory.setItemInOffHand(totemStack)
        player.playEffect(org.bukkit.EntityEffect.TOTEM_RESURRECT)

        consumeTotem(player, slot)

        Bukkit.getScheduler().runTaskLater(NeuroTech.instance, Runnable {
            if (player.isOnline) {
                player.inventory.setItemInOffHand(oldOffHand)
                TotemManager.onHeldChanged(player)
            }
        }, 1L)

        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            pendingTotemActivation.remove(player.uniqueId)
            if (player.isOnline) applyDeathSaveEffects(player, "totem_reboot_auto", settings)
        })

        spawnActivationParticles(player, settings)
        player.playSound(player.location, Sound.ITEM_TOTEM_USE, 1.0f, 1.0f)
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("totem.auto.activated"))
        return true
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyDeathSaveEffects(player: Player, totemId: String, settings: Map<String, Any>) {
        player.health = 1.0

        val customEffects = settings["death-effects"] as? List<*>
        if (customEffects != null && customEffects.isNotEmpty()) {
            for (effectStr in customEffects) {
                if (effectStr !is String) continue
                val parts = effectStr.split(";")
                if (parts.size >= 3) {
                    try {
                        val typeName = parts[0].trim().uppercase()
                        val type = PotionEffectType.getByName(typeName)
                        val durationSeconds = parts[1].trim().toIntOrNull() ?: 0
                        val amplifier = parts[2].trim().toIntOrNull() ?: 0

                        if (type != null && durationSeconds > 0) {
                            player.addPotionEffect(PotionEffect(type, durationSeconds * 20, amplifier, false, true))
                        }
                    } catch (e: Exception) { }
                }
            }
        } else if (totemId == "totem_reboot_plus" && applyLegacyPlusActivationEffects(player, settings)) {
            return
        } else {
            val defaultAbsAmp = 1
            val defaultAbsDur = 100
            val defaultRegAmp = 1
            val defaultRegDur = 900

            val absAmp = getI(settings, "death-absorption-amplifier", defaultAbsAmp)
            val absDur = getI(settings, "death-absorption-duration", defaultAbsDur)
            val regAmp = getI(settings, "death-regen-amplifier", defaultRegAmp)
            val regDur = getI(settings, "death-regen-duration", defaultRegDur)
            val fireAmp = getI(settings, "death-fire-resistance-amplifier", 0)
            val fireDur = getI(settings, "death-fire-resistance-duration", 800)

            if (absDur > 0) {
                player.addPotionEffect(PotionEffect(PotionEffectType.ABSORPTION, absDur, absAmp, false, true))
            }
            if (regDur > 0) {
                player.addPotionEffect(PotionEffect(PotionEffectType.REGENERATION, regDur, regAmp, false, true))
            }
            if (fireDur > 0) {
                player.addPotionEffect(PotionEffect(PotionEffectType.FIRE_RESISTANCE, fireDur, fireAmp, false, true))
            }
        }
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyLegacyPlusActivationEffects(player: Player, settings: Map<String, Any>): Boolean {
        val hasLegacyActiveSettings =
            settings.containsKey("active-absorption-duration") ||
                    settings.containsKey("active-absorption-amplifier") ||
                    settings.containsKey("active-regen-duration") ||
                    settings.containsKey("active-regen-amplifier")
        if (!hasLegacyActiveSettings) return false

        val absAmp = getI(settings, "active-absorption-amplifier", 3)
        val absDur = getI(settings, "active-absorption-duration", 300)
        val regAmp = getI(settings, "active-regen-amplifier", 1)
        val regDur = getI(settings, "active-regen-duration", 1200)

        if (absDur > 0) {
            player.addPotionEffect(PotionEffect(PotionEffectType.ABSORPTION, absDur, absAmp, false, true))
        }
        if (regDur > 0) {
            player.addPotionEffect(PotionEffect(PotionEffectType.REGENERATION, regDur, regAmp, false, true))
        }
        return true
    }

    /**
     * Обрабатывает событие `EntityDamageByEntityEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onCrystalDamage(event: EntityDamageByEntityEvent) {
        val player = event.entity as? Player ?: return
        if (event.damager !is EnderCrystal) return
        if (TotemManager.getActiveTotemId(player) != "totem_reboot_crys") return

        val settings  = ItemManager.getItemById("totem_reboot_crys")?.extraSettings ?: return
        val reduction = getD(settings, "crystal-damage-reduction", 0.5)
        event.damage *= (1.0 - reduction)

        val resAmp    = getI(settings, "resistance-amplifier", 2)
        val resDur    = getI(settings, "resistance-duration",  200)
        val current   = player.getPotionEffect(PotionEffectType.DAMAGE_RESISTANCE)
        if (current == null || current.amplifier < resAmp) {
            player.addPotionEffect(PotionEffect(PotionEffectType.DAMAGE_RESISTANCE, resDur, resAmp, false, true))
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("totem.crys.resistance"))
        }
    }

    /**
     * Обрабатывает событие `EntityDamageByEntityEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onMobDamage(event: EntityDamageByEntityEvent) {
        val damager = event.damager as? Player ?: return
        if (event.entity is Player) return
        if (TotemManager.getActiveTotemId(damager) != "totem_reboot_farm") return

        val settings = ItemManager.getItemById("totem_reboot_farm")?.extraSettings ?: return
        event.damage += getD(settings, "mob-damage-bonus", 5.0)
    }

    /**
     * Обрабатывает событие `FoodLevelChangeEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onFoodLevel(event: FoodLevelChangeEvent) {
        val player = event.entity as? Player ?: return
        if (event.foodLevel >= player.foodLevel) return
        if (TotemManager.getActiveTotemId(player) != "totem_reboot_farm") return
        event.isCancelled = true
    }

    /**
     * Обрабатывает событие `EntityResurrectEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    fun onResurrect(event: EntityResurrectEvent) {
        val player = event.entity as? Player ?: return
        val mainId = TotemManager.getNeuroId(player.inventory.itemInMainHand)
        val offId  = TotemManager.getNeuroId(player.inventory.itemInOffHand)

        val totemId = when {
            mainId != null && mainId.startsWith("totem_reboot") -> mainId
            offId  != null && offId.startsWith("totem_reboot")  -> offId
            else -> return
        }

        val settings = ItemManager.getItemById(totemId)?.extraSettings ?: emptyMap()
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            if (!player.isOnline) return@Runnable
            player.removePotionEffect(PotionEffectType.ABSORPTION)
            player.removePotionEffect(PotionEffectType.REGENERATION)
            player.removePotionEffect(PotionEffectType.FIRE_RESISTANCE)
            applyDeathSaveEffects(player, totemId, settings)
            TotemManager.onHeldChanged(player)
            if (totemId == "totem_reboot_plus") {
                player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("totem.plus.activated"))
            }
        })
    }

    /**
     * Обрабатывает событие `EntityPickupItemEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onPickup(event: EntityPickupItemEvent) {
        val player = event.entity as? Player ?: return
        if (TotemManager.getNeuroId(event.item.itemStack) != autoTotemId) return

        val max = getAutoTotemMaxInInventory()
        if (AutoTotemInventoryGuard.countAutoTotems(player) >= max) {
            event.isCancelled = true
            sendAutoLimitMessage(player)
        }
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleAutoTotemLimit(event: InventoryClickEvent, player: Player) {
        val max = getAutoTotemMaxInInventory()
        val currentCount = AutoTotemInventoryGuard.countAutoTotems(player)

        if (event.isShiftClick) {
            val clicked = event.currentItem ?: return
            if (TotemManager.getNeuroId(clicked) != autoTotemId) return
            if (event.clickedInventory?.holder is Player) return
            if (currentCount >= max) {
                event.isCancelled = true
                sendAutoLimitMessage(player)
            }
            return
        }

        if (event.click == ClickType.NUMBER_KEY) {
            val clicked = event.currentItem ?: return
            if (TotemManager.getNeuroId(clicked) != autoTotemId) return
            if (event.clickedInventory?.holder is Player) return
            val hotbarItem = player.inventory.getItem(event.hotbarButton)
            if (TotemManager.getNeuroId(hotbarItem) == autoTotemId) return
            if (currentCount >= max) {
                event.isCancelled = true
                sendAutoLimitMessage(player)
            }
            return
        }

        val cursor = event.cursor ?: return
        if (cursor.type == Material.AIR) return
        if (TotemManager.getNeuroId(cursor) != autoTotemId) return
        if (event.clickedInventory?.holder !is Player) return
        val targetAlreadyHasAuto = TotemManager.getNeuroId(event.currentItem) == autoTotemId
        if (!targetAlreadyHasAuto && currentCount >= max) {
            event.isCancelled = true
            sendAutoLimitMessage(player)
        }
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleAutoTotemLimit(event: InventoryDragEvent, player: Player): Boolean {
        if (TotemManager.getNeuroId(event.oldCursor) != autoTotemId) return false

        val playerTargets = event.newItems.keys.filter { rawSlot ->
            val inv = event.view.getInventory(rawSlot)
            (inv != null && inv.type == InventoryType.PLAYER && event.view.convertSlot(rawSlot) == 40) || rawSlot >= event.view.topInventory.size
        }
        if (playerTargets.isEmpty()) return false

        val currentCount = AutoTotemInventoryGuard.countAutoTotems(player)
        val newAutoSlots = playerTargets.count { rawSlot ->
            val inv = event.view.getInventory(rawSlot)
            if (inv != null && inv.type == InventoryType.PLAYER && event.view.convertSlot(rawSlot) == 40) {
                !SwapPolicy.isAutoTotem(player.inventory.itemInOffHand)
            } else {
                val convertedSlot = event.view.convertSlot(rawSlot)
                !SwapPolicy.isAutoTotem(player.inventory.getItem(convertedSlot))
            }
        }

        if (newAutoSlots <= 0) return false
        if (currentCount + newAutoSlots <= getAutoTotemMaxInInventory()) return false

        sendAutoLimitMessage(player)
        return true
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun touchesHeldTotemSlots(event: InventoryDragEvent, player: Player): Boolean {
        val heldSlot = player.inventory.heldItemSlot
        return event.rawSlots.any { rawSlot ->
            val inv = event.view.getInventory(rawSlot)
            if (inv != null && inv.type == InventoryType.PLAYER && event.view.convertSlot(rawSlot) == 40) return@any true
            if (rawSlot < event.view.topInventory.size) return@any false
            event.view.convertSlot(rawSlot) == heldSlot
        }
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isRebootTotem(item: ItemStack?): Boolean {
        val id = TotemManager.getNeuroId(item) ?: return false
        return id.startsWith("totem_reboot")
    }

    /**
     * Ищет подходящий объект по доступному контексту.
     */
    private fun findAutoTotemInInventory(player: Player): Pair<Int, ItemStack>? {
        val inv = player.inventory
        for (i in 0 until 36) {
            val item = inv.getItem(i) ?: continue
            if (item.type == Material.AIR) continue
            if (TotemManager.getNeuroId(item) == "totem_reboot_auto") return Pair(i, item)
        }
        return null
    }

    /**
     * Ищет подходящий объект по доступному контексту.
     */
    private fun findHeldTotemSlot(player: Player, totemId: String): Int? {
        val inv = player.inventory
        val mainSlot = inv.heldItemSlot
        val mainHand = inv.itemInMainHand
        if (mainHand.type != Material.AIR && TotemManager.getNeuroId(mainHand) == totemId) return mainSlot

        val offHand = inv.itemInOffHand
        if (offHand.type != Material.AIR && TotemManager.getNeuroId(offHand) == totemId) return -1

        return null
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun consumeTotem(player: Player, slot: Int) {
        if (slot == -1) {
            val offHand = player.inventory.itemInOffHand
            if (offHand.type == Material.AIR) return
            if (offHand.amount <= 1) {
                player.inventory.setItemInOffHand(ItemStack(Material.AIR))
            } else {
                val updated = offHand.clone()
                updated.amount = offHand.amount - 1
                player.inventory.setItemInOffHand(updated)
            }
        } else {
            val current = player.inventory.getItem(slot) ?: return
            if (current.type == Material.AIR) return
            if (current.amount <= 1) {
                player.inventory.setItem(slot, null)
            } else {
                current.amount--
            }
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun spawnActivationParticles(player: Player, settings: Map<String, Any>) {
        val location = player.location.clone().add(0.0, 1.0, 0.0)
        val hasActivationConfig =
            settings.containsKey("activation-particle") || settings.containsKey("activation-particle-enabled")

        if (!hasActivationConfig) {
            player.world.spawnParticle(Particle.TOTEM, location, 30, 0.5, 0.5, 0.5, 0.1)
            return
        }

        ParticleUtils.spawnFromSettings(
            location = location,
            settings = settings,
            keyBase = "activation-particle",
            defaultParticle = "TOTEM",
            defaultCount = 30,
            defaultOffset = 0.5,
            defaultExtra = 0.1
        )
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getAutoTotemMaxInInventory(): Int {
        val settings = ItemManager.getItemById(autoTotemId)?.extraSettings ?: return 5
        return getI(settings, "max-in-inventory", 5)
    }

    /**
     * Отправляет данные или уведомление в нужную точку системы.
     */
    private fun sendAutoLimitMessage(player: Player) {
        val now = System.currentTimeMillis()
        val lastSentAt = autoLimitMessageAt[player.uniqueId] ?: 0L
        if (now - lastSentAt < autoLimitMessageCooldownMs) return
        autoLimitMessageAt[player.uniqueId] = now
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("totem.auto.max_reached"))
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

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getI(settings: Map<String, Any>, key: String, default: Int): Int {
        val v = settings[key] ?: return default
        return when (v) {
            is Number -> v.toInt()
            is String -> v.toIntOrNull() ?: default
            else      -> default
        }
    }
}