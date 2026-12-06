package com.nexwave.neuro.pvp.listeners

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.pvp.api.PvpItemContext
import com.nexwave.neuro.pvp.api.PvpItemType
import com.nexwave.neuro.pvp.engine.PvpItemEngine
import com.nexwave.neuro.pvp.handlers.*
import com.nexwave.neuro.pvp.state.FakePearlManager
import org.bukkit.entity.EntityType
import org.bukkit.Material
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerItemConsumeEvent
import org.bukkit.event.player.PlayerTeleportEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.java.JavaPlugin

/**
 * Содержит обработчики игровых событий для модуля PvP-предметов.
 */
class PvpItemListener(private val plugin: JavaPlugin) : Listener {

    private val engine = PvpItemEngine(
        listOf(
            FireworkInfinityHandler(),
            ElytraShtoormHandler(),
            ElytraInfinityHandler(),
            GraviFunnelHandler(),
            FakePearlHandler(),
            IronKeyHandler(),
            AppleRegenHandler(),
            AppleDefHandler()
        )
    )

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onRightClick(event: PlayerInteractEvent) {
        val item = event.item ?: resolveHandItem(event)
        val id = getCustomId(item) ?: return
        val type = PvpItemType.fromItemId(id) ?: return

        if (type == PvpItemType.IRON_KEY) return
        engine.handleRightClick(type, PvpItemContext(event.player, plugin), event)
    }

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onRightClickIronKey(event: PlayerInteractEvent) {

        if (event.hand != null && event.hand != EquipmentSlot.HAND) return

        val mainId = getCustomId(event.player.inventory.itemInMainHand) ?: return
        val type = PvpItemType.fromItemId(mainId) ?: return
        if (type != PvpItemType.IRON_KEY) return
        engine.handleRightClick(PvpItemType.IRON_KEY, PvpItemContext(event.player, plugin), event)
    }

    /**
     * Обрабатывает событие `BlockPlaceEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onBlockPlace(event: BlockPlaceEvent) {
        val id = getCustomId(event.itemInHand) ?: return
        val type = PvpItemType.fromItemId(id) ?: return
        engine.handleBlockPlace(type, PvpItemContext(event.player, plugin), event)
    }

    /**
     * Обрабатывает употребление предмета и применяет его эффекты.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onConsume(event: PlayerItemConsumeEvent) {
        val id = getCustomId(event.item) ?: return
        val type = PvpItemType.fromItemId(id) ?: return
        engine.handleConsume(type, PvpItemContext(event.player, plugin), event)
    }

    /**
     * Обрабатывает событие `ProjectileLaunchEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onProjectileLaunch(event: ProjectileLaunchEvent) {
        val player = event.entity.shooter as? org.bukkit.entity.Player ?: return
        val type = resolveProjectileType(player, event) ?: return
        engine.handleProjectileLaunch(type, PvpItemContext(player, plugin), event)
    }

    /**
     * Обрабатывает событие `PlayerTeleportEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onFakePearlTeleport(event: PlayerTeleportEvent) {
        if (event.cause != PlayerTeleportEvent.TeleportCause.ENDER_PEARL) return
        if (!FakePearlManager.consumeThrower(event.player.uniqueId)) return
        event.isCancelled = true
        event.player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("pvp.fake_pearl.no_teleport"))
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getCustomId(item: ItemStack?): String? {
        if (item == null || item.type == Material.AIR) return null
        return item.itemMeta?.persistentDataContainer?.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveHandItem(event: PlayerInteractEvent): ItemStack? {
        return when (event.hand) {
            EquipmentSlot.HAND -> event.player.inventory.itemInMainHand
            EquipmentSlot.OFF_HAND -> event.player.inventory.itemInOffHand
            else -> null
        }
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveProjectileType(
        player: org.bukkit.entity.Player,
        event: ProjectileLaunchEvent
    ): PvpItemType? {
        val mainType = PvpItemType.fromItemId(getCustomId(player.inventory.itemInMainHand))
        val offType = PvpItemType.fromItemId(getCustomId(player.inventory.itemInOffHand))

        return when (event.entity.type) {
            EntityType.FIREWORK -> when {
                mainType == PvpItemType.FIREWORK_INFINITY -> mainType
                offType == PvpItemType.FIREWORK_INFINITY -> offType
                else -> null
            }

            EntityType.ENDER_PEARL -> when {
                mainType == PvpItemType.ENDERPEARL_FAKE -> mainType
                offType == PvpItemType.ENDERPEARL_FAKE -> offType
                else -> null
            }

            else -> mainType ?: offType
        }
    }
}
