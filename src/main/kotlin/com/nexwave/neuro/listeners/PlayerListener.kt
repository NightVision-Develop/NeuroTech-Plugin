package com.nexwave.neuro.listeners

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.armor.ArmorRegistry
import com.nexwave.neuro.combat.ArmorSwapManager
import com.nexwave.neuro.combat.WeaponSwapManager
import com.nexwave.neuro.hud.ArmorDurabilityHud
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.UniqueItemRegionGuard
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.manager.ShockManager
import com.nexwave.neuro.potions.state.PotionStateManager
import com.nexwave.neuro.pvp.state.FakePearlManager
import com.nexwave.neuro.pvp.state.GraviFunnelManager
import com.nexwave.neuro.totem.TotemManager
import com.nexwave.neuro.weapon.WeaponListener
import org.bukkit.Bukkit
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.entity.EntityPickupItemEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerChangedWorldEvent
import org.bukkit.event.player.PlayerItemHeldEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import java.util.UUID

/**
 * Содержит обработчики игровых событий для модуля игровых событий.
 */
class PlayerListener : Listener {
    companion object {
        private val PLUGIN_MODIFIER_UUIDS = setOf(
            UUID.fromString("c1a76500-0000-0000-0000-000000000001"), 
            UUID.fromString("c1a76500-0000-0000-0000-000000000002"), 
            UUID.fromString("c1a76500-0000-0000-0000-000000000003"), 
            UUID.fromString("c1a76500-0000-0000-0000-000000000004"), 
            UUID.fromString("c1a76500-0000-0000-0000-000000000005"), 
            UUID.fromString("c1a76500-0000-0000-0000-000000000006"), 
            UUID.fromString("c1a76500-0000-0000-0000-000000000012"), 
            UUID.fromString("c1a76500-0000-0000-0000-000000000013"), 
            UUID.fromString("c1a76500-0000-0000-0000-000000000007"), 
            UUID.fromString("c1a76500-0000-0000-0000-000000000008")  
        )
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
        WeaponSwapManager.onWeaponSwitch(player, oldItem, newItem)
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            ItemManager.syncHeldCombatAttributes(player)
        })
    }

    /**
     * Обрабатывает событие `PlayerSwapHandItemsEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onSwapHands(event: PlayerSwapHandItemsEvent) {
        if (event.isCancelled) return
        val player = event.player
        val oldItem = event.mainHandItem
        val newItem = event.offHandItem
        WeaponSwapManager.onWeaponSwitch(player, oldItem, newItem)
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            ItemManager.syncHeldCombatAttributes(player)
        })
    }

    /**
     * Обрабатывает событие `PlayerJoinEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        val player = event.player
        removePluginAttributeModifiers(player)
        TotemManager.removeAllModifiers(player)
        ArmorRegistry.removeModifiersIfWearing(player)
        ArmorRegistry.applyModifiersIfWearing(player)
        TotemManager.onHeldChanged(player)
        ItemManager.syncHeldCombatAttributes(player)
        ArmorDurabilityHud.tick(player)
    }

    /**
     * Обрабатывает событие `PlayerDeathEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onDeath(event: PlayerDeathEvent) {
        val player = event.entity
        ArmorDurabilityHud.hide(player)
        cleanupPlayerState(player)
    }

    /**
     * Обрабатывает событие `PlayerRespawnEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onRespawn(event: PlayerRespawnEvent) {
        val player = event.player
        removePluginAttributeModifiers(player)
        TotemManager.removeAllModifiers(player)
        ArmorRegistry.removeModifiersIfWearing(player)
        ArmorRegistry.applyModifiersIfWearing(player)

        Bukkit.getScheduler().runTaskLater(NeuroTech.instance, Runnable {
            if (!player.isOnline) return@Runnable
            TotemManager.onHeldChanged(player)
            ItemManager.syncHeldCombatAttributes(player)
            ArmorDurabilityHud.tick(player)
        }, 2L)
    }

    /**
     * Обрабатывает событие `PlayerChangedWorldEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onWorldChange(event: PlayerChangedWorldEvent) {
        val player = event.player
        removePluginAttributeModifiers(player)
        TotemManager.removeAllModifiers(player)
        ArmorRegistry.removeModifiersIfWearing(player)
        ArmorRegistry.cleanupPlayer(player.uniqueId)
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            if (!player.isOnline) return@Runnable
            ArmorRegistry.applyModifiersIfWearing(player)
            TotemManager.onHeldChanged(player)
            ItemManager.syncHeldCombatAttributes(player)
            ArmorDurabilityHud.tick(player)
        })
    }

    /**
     * Обрабатывает событие `InventoryClickEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            ItemManager.syncHeldCombatAttributes(player)
            ArmorDurabilityHud.tick(player)
        })
    }

    /**
     * Обрабатывает событие `InventoryDragEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInventoryDrag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            ItemManager.syncHeldCombatAttributes(player)
            ArmorDurabilityHud.tick(player)
        })
    }

    /**
     * Обрабатывает событие `InventoryCloseEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onInventoryClose(event: InventoryCloseEvent) {
        val player = event.player as? Player ?: return
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            ItemManager.syncHeldCombatAttributes(player)
            ArmorDurabilityHud.tick(player)
        })
    }

    /**
     * Обрабатывает событие `EntityPickupItemEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onPickup(event: EntityPickupItemEvent) {
        val player = event.entity as? Player ?: return
        Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
            ItemManager.syncHeldCombatAttributes(player)
        })
    }

    /**
     * Обрабатывает событие `PlayerQuitEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        val player = event.player
        ArmorDurabilityHud.hide(player)
        ArmorDurabilityHud.forget(player)
        cleanupPlayerState(player)
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun cleanupPlayerState(player: Player) {
        val uuid = player.uniqueId

        removePluginAttributeModifiers(player)
        TotemManager.removeAllModifiers(player)
        ArmorRegistry.removeModifiersIfWearing(player)

        ArmorRegistry.cleanupPlayer(uuid)
        WeaponSwapManager.cleanup(uuid)
        ArmorSwapManager.cleanup(uuid)
        WeaponListener.cleanup(uuid)
        CooldownManager.cleanup(uuid)
        ShockManager.cleanup(uuid)
        PotionStateManager.cleanup(uuid)
        TotemManager.cleanupPlayer(uuid)
        FakePearlManager.cleanup(uuid)
        GraviFunnelManager.cleanup(uuid)
        UniqueItemRegionGuard.cleanup(uuid)
        NeuroTech.instance.enchantmentListener.cleanupPlayer(uuid)
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun removePluginAttributeModifiers(player: Player) {
        for (attribute in Attribute.values()) {
            val attr = player.getAttribute(attribute) ?: continue
            val toRemove = attr.modifiers.filter { modifier ->
                modifier.uniqueId in PLUGIN_MODIFIER_UUIDS
            }
            for (modifier in toRemove) {
                attr.removeModifier(modifier)
            }
        }
    }
}
