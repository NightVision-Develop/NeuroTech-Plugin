package com.nexwave.neuro.special

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.utils.CooldownHud
import com.nexwave.neuro.utils.ParticleUtils
import com.nexwave.neuro.utils.isPlayerInventoryView
import org.bukkit.Bukkit
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.InventoryHolder
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.scheduler.BukkitRunnable
import java.util.UUID

/**
 * Содержит обработчики игровых событий для модуля особых предметов.
 */
class SpecialItemListener : Listener {

    private val rightClickItems = setOf("datacube", "infrared_vision")

    private val trackingTasks = mutableMapOf<UUID, Int>()
    private val recallTasks = mutableMapOf<UUID, Int>()

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInteract(event: PlayerInteractEvent) {
        if (event.isCancelled) return
        val player = event.player
        val item = when (event.hand) {
            EquipmentSlot.OFF_HAND -> event.item ?: player.inventory.itemInOffHand
            else -> event.item ?: player.inventory.itemInMainHand
        }
        if (item.type.isAir) return
        val id = getNeuroId(item) ?: return

        if (event.action == Action.RIGHT_CLICK_AIR || event.action == Action.RIGHT_CLICK_BLOCK) {
            if (id == "datacube") {
                event.isCancelled = true
            }
            if (!rightClickItems.contains(id)) return
            if (id != "datacube" && shouldSkipRightClick(event)) return
            handleRightClick(player, id, item, event.hand)
        }
    }

    /**
     * Обрабатывает событие `InventoryClickEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        if (!event.view.topInventory.type.isPlayerInventoryView()) return

        val player = event.whoClicked as? Player ?: return

        if (isHelmetSlot(event)) {
            if (isDatacube(event.cursor)) {
                event.isCancelled = true
                return
            }
            if (event.click == ClickType.NUMBER_KEY) {
                val hotbarItem = player.inventory.getItem(event.hotbarButton)
                if (isDatacube(hotbarItem)) {
                    event.isCancelled = true
                    return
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
        if (!isDatacube(event.oldCursor) && !isDatacube(event.cursor)) return

        if (event.rawSlots.any { isHelmetRawSlot(event, it) }) {
            event.isCancelled = true
        }
    }

    /**
     * Обрабатывает событие `EntityDamageByEntityEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onHit(event: EntityDamageByEntityEvent) {
        if (event.isCancelled) return
        if (event.damager !is Player) return
        if (event.entity !is LivingEntity) return

        val player = event.damager as Player
        val target = event.entity as LivingEntity
        val item = player.inventory.itemInMainHand
        val id = getNeuroId(item) ?: return

        handleAttack(player, target, id, item)
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleRightClick(player: Player, id: String, item: ItemStack, hand: EquipmentSlot?) {
        if (!CooldownManager.checkAndSet(player, id, "cooldown")) return

        val abilityEvent = NeuroAbilityUseEvent(player, id, item, "right_click", null)
        Bukkit.getPluginManager().callEvent(abilityEvent)

        when (id) {
            "datacube" -> activateDatacubeRecall(player, id)
            "infrared_vision" -> {
                activateInfraredVision(player, id)
                consumeItem(player, hand, item)
            }
        }
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleAttack(player: Player, target: LivingEntity, id: String, item: ItemStack) {
        when (id) {
            "datacube" -> {
                startDatacubeTracking(player, target, id)
                val abilityEvent = NeuroAbilityUseEvent(player, id, item, "hit", target)
                Bukkit.getPluginManager().callEvent(abilityEvent)
            }
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun activateDatacubeRecall(player: Player, id: String) {
        val delaySeconds = getIntSetting(id, "teleport-delay", 120)
        val loc = player.location.clone()

        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("special.datacube.set", mapOf("time" to delaySeconds.toString())))
        val recallSound = parseSound(NeuroTech.instance.tuningConfig.datacubeRecallSound, Sound.BLOCK_BEACON_ACTIVATE)
        player.playSound(
            player.location,
            recallSound,
            NeuroTech.instance.tuningConfig.datacubeRecallSoundVolume.toFloat(),
            NeuroTech.instance.tuningConfig.datacubeRecallSoundPitch.toFloat()
        )

        cancelTask(recallTasks, player.uniqueId)

        val taskId = object : BukkitRunnable() {
            var ticks = 0

            /**
             * Инкапсулирует отдельный шаг обработки игрового события.
             */
            override fun run() {
                if (!player.isOnline) {
                    this.cancel()
                    return
                }

                val headLoc = player.location.add(0.0, NeuroTech.instance.tuningConfig.datacubeRecallHeadOffsetY, 0.0)
                ParticleUtils.spawnFromSettings(
                    headLoc,
                    getSettings(id),
                    "recall-particle",
                    "REDSTONE",
                    1,
                    0.1,
                    0.0,
                    parseColor(NeuroTech.instance.tuningConfig.datacubeRecallColor, Color.fromRGB(0, 85, 255)),
                    1f
                )

                ticks++
                if (ticks >= delaySeconds * 20) {
                    performTeleport(player, loc)
                    this.cancel()
                    recallTasks.remove(player.uniqueId)
                }
            }
        }.runTaskTimer(NeuroTech.instance, 0L, 1L).taskId

        recallTasks[player.uniqueId] = taskId
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun performTeleport(player: Player, location: org.bukkit.Location) {
        player.teleport(location)
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("special.datacube.teleport"))
        val teleportSound = parseSound(NeuroTech.instance.tuningConfig.datacubeTeleportSound, Sound.ENTITY_ENDERMAN_TELEPORT)
        player.playSound(
            player.location,
            teleportSound,
            NeuroTech.instance.tuningConfig.datacubeTeleportSoundVolume.toFloat(),
            NeuroTech.instance.tuningConfig.datacubeTeleportSoundPitch.toFloat()
        )
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun startDatacubeTracking(player: Player, target: LivingEntity, id: String) {
        val duration = getIntSetting(id, "tracking-duration", 30)

        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("special.datacube.tracking", mapOf("target" to target.name)))

        cancelTask(trackingTasks, player.uniqueId)
        CooldownHud.clearExtraLine(player)

        val taskId = object : BukkitRunnable() {
            var ticks = 0

            /**
             * Инкапсулирует отдельный шаг обработки игрового события.
             */
            override fun run() {
                if (!player.isOnline || !target.isValid || target.isDead) {
                    CooldownHud.clearExtraLine(player)
                    this.cancel()
                    trackingTasks.remove(player.uniqueId)
                    return
                }

                val loc = target.location
                val msg = NeuroTech.instance.messagesConfig.getMessage("special.datacube.actionbar", mapOf(
                    "x" to loc.blockX.toString(),
                    "y" to loc.blockY.toString(),
                    "z" to loc.blockZ.toString()
                ))
                CooldownHud.setExtraLine(player, msg, 1500L)

                ticks += 20
                if (ticks >= duration * 20) {
                    CooldownHud.clearExtraLine(player)
                    this.cancel()
                    trackingTasks.remove(player.uniqueId)
                }
            }
        }.runTaskTimer(NeuroTech.instance, 0L, 20L).taskId

        trackingTasks[player.uniqueId] = taskId
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun activateInfraredVision(player: Player, id: String) {
        val radius = getDoubleSetting(id, "scan-radius", 30.0)
        val duration = getIntSetting(id, "highlight-duration", 10)

        player.playSound(player.location, Sound.ENTITY_ENDER_EYE_DEATH, 1f, 0.5f)
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("special.infrared.scan"))

        val nearby = player.getNearbyEntities(radius, radius, radius).filterIsInstance<Player>()
        for (target in nearby) {
            if (target == player) continue

            target.addPotionEffect(PotionEffect(PotionEffectType.GLOWING, duration * 20, 0))
            target.fireTicks = duration * 20 

            ParticleUtils.spawnFromSettings(
                target.location.clone().add(0.0, 1.0, 0.0),
                getSettings(id),
                "found-particle",
                "END_ROD",
                6,
                0.4,
                0.0,
                null,
                1f
            )
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getNeuroId(item: ItemStack): String? {
        if (!item.hasItemMeta()) return null
        return item.itemMeta!!.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isDatacube(item: ItemStack?): Boolean {
        if (item == null || item.type == Material.AIR) return false
        return getNeuroId(item) == "datacube"
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isHelmetSlot(event: InventoryClickEvent): Boolean {
        if (event.slotType != InventoryType.SlotType.ARMOR) return false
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
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseSound(name: String, fallback: Sound): Sound {
        return runCatching { Sound.valueOf(name.uppercase()) }.getOrElse { fallback }
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseColor(value: String, fallback: Color): Color {
        val trimmed = value.trim()
        if (trimmed.startsWith("#") && trimmed.length == 7) {
            val r = trimmed.substring(1, 3).toIntOrNull(16) ?: return fallback
            val g = trimmed.substring(3, 5).toIntOrNull(16) ?: return fallback
            val b = trimmed.substring(5, 7).toIntOrNull(16) ?: return fallback
            return Color.fromRGB(r, g, b)
        }

        val parts = trimmed.split(",").map { it.trim() }
        if (parts.size != 3) return fallback
        val r = parts[0].toIntOrNull() ?: return fallback
        val g = parts[1].toIntOrNull() ?: return fallback
        val b = parts[2].toIntOrNull() ?: return fallback
        return Color.fromRGB(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }

    /**
     * Проверяет, допустимо ли действие в текущем контексте.
     */
    private fun cancelTask(map: MutableMap<UUID, Int>, uuid: UUID) {
        map[uuid]?.let { Bukkit.getScheduler().cancelTask(it) }
        map.remove(uuid)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getSettings(id: String): Map<String, Any>? = ItemManager.getItemById(id)?.extraSettings

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getDoubleSetting(id: String, key: String, default: Double): Double {
        val value = getSettings(id)?.get(key)
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull() ?: default
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getIntSetting(id: String, key: String, default: Int): Int {
        val value = getSettings(id)?.get(key)
        return when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull() ?: default
            else -> default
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
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun consumeItem(player: Player, hand: EquipmentSlot?, item: ItemStack) {
        if (item.amount <= 1) {
            if (hand == EquipmentSlot.OFF_HAND) {
                player.inventory.setItemInOffHand(null)
            } else {
                player.inventory.setItemInMainHand(null)
            }
        } else {
            item.amount = item.amount - 1
        }
    }
}
