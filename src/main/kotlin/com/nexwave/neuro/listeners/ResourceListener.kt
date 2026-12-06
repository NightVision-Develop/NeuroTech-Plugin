package com.nexwave.neuro.listeners

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.utils.ActivationSettings
import com.nexwave.neuro.utils.SneakTapTracker
import com.nexwave.neuro.utils.ParticleUtils
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.UniqueItemRegionGuard
import com.nexwave.neuro.manager.CooldownManager
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerToggleSneakEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.InventoryHolder
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffect

/**
 * Содержит обработчики игровых событий для модуля игровых событий.
 */
class ResourceListener : Listener {

    private val sneakStates    = mutableMapOf<String, SneakTapTracker.State>()

    private val interactStates = mutableMapOf<String, SneakTapTracker.State>()

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH)
    fun onInteract(event: PlayerInteractEvent) {
        if (event.isCancelled) return
        if (event.hand == EquipmentSlot.OFF_HAND) return

        val player = event.player
        if (event.action != Action.RIGHT_CLICK_AIR && event.action != Action.RIGHT_CLICK_BLOCK) return
        if (event.action == Action.RIGHT_CLICK_BLOCK) {
            val block = event.clickedBlock ?: return
            if (block.type.isInteractable || block.state is InventoryHolder) return
        }

        val item = event.item ?: when (event.hand) {
            EquipmentSlot.OFF_HAND -> player.inventory.itemInOffHand
            else -> player.inventory.itemInMainHand
        }
        if (item.type == Material.AIR || !item.hasItemMeta()) return

        val cfg = NeuroTech.instance.sneakConfig
        if (!cfg.resourceInteractEnabled) return

        val allowed = when (event.action) {
            Action.RIGHT_CLICK_AIR   -> cfg.resourceRightClickAir
            Action.RIGHT_CLICK_BLOCK -> cfg.resourceRightClickBlock
            else                     -> false
        }
        if (!allowed) return

        val id = item.itemMeta!!.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) ?: return
        val customItem = ItemManager.getItemById(id) ?: return
        val effectSettings = customItem.effectSettings ?: return

        val iTaps   = ActivationSettings.get(id, "interact-taps",      cfg.resourceInteractTaps)
        val iWindow = ActivationSettings.get(id, "interact-window-ms", cfg.resourceInteractWindowMs)
        if (!SneakTapTracker.registerTap(interactStates, ActivationSettings.tapKey(player.uniqueId, id), iTaps, iWindow)) return

        if (!CooldownManager.checkAndSet(player, id, "cooldown", "resource.cooldown")) return

        val abilityEvent = NeuroAbilityUseEvent(player, id, item, "resource_interact", null)
        Bukkit.getPluginManager().callEvent(abilityEvent)

        player.addPotionEffect(PotionEffect(effectSettings.effectType, effectSettings.duration * 20, effectSettings.amplifier))
        ParticleUtils.spawnFromSettings(
            player.location.clone().add(0.0, 1.0, 0.0),
            customItem.extraSettings,
            "activation-particle",
            "ENCHANTMENT_TABLE",
            8, 0.4, 0.0, null, 1f
        )
        val effectName = NeuroTech.instance.ruConfig.getEffectName(effectSettings.effectType)
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("resource.activated", mapOf("effect" to effectName)))
        player.playSound(player.location, Sound.BLOCK_BEACON_ACTIVATE, 1f, 2f)
    }

    /**
     * Обрабатывает событие `PlayerToggleSneakEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onSneak(event: PlayerToggleSneakEvent) {
        if (!event.isSneaking) return

        val player = event.player
        val item = player.inventory.itemInMainHand
        if (UniqueItemRegionGuard.denyAndNotify(player, item)) return
        if (!item.hasItemMeta()) return

        val id = item.itemMeta!!.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING) ?: return
        val customItem = ItemManager.getItemById(id) ?: return

        val effectSettings = customItem.effectSettings ?: return

        val cfg = NeuroTech.instance.sneakConfig
        if (!cfg.resourceSneakEnabled) return

        val sTaps   = ActivationSettings.get(id, "sneak-taps",      cfg.resourceTaps)
        val sWindow = ActivationSettings.get(id, "sneak-window-ms", cfg.resourceWindowMs)
        val triggered = SneakTapTracker.registerTap(sneakStates, ActivationSettings.tapKey(player.uniqueId, id), sTaps, sWindow)
        if (!triggered) return

        if (CooldownManager.checkAndSet(player, id, "cooldown", "resource.cooldown")) {

            val abilityEvent = NeuroAbilityUseEvent(player, id, item, "resource_activation", null)
            Bukkit.getPluginManager().callEvent(abilityEvent)

            player.addPotionEffect(PotionEffect(effectSettings.effectType, effectSettings.duration * 20, effectSettings.amplifier))
            ParticleUtils.spawnFromSettings(
                player.location.clone().add(0.0, 1.0, 0.0),
                customItem.extraSettings,
                "activation-particle",
                "ENCHANTMENT_TABLE",
                8,
                0.4,
                0.0,
                null,
                1f
            )
            val effectName = NeuroTech.instance.ruConfig.getEffectName(effectSettings.effectType)
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("resource.activated", mapOf("effect" to effectName)))
            player.playSound(player.location, Sound.BLOCK_BEACON_ACTIVATE, 1f, 2f)
        }
    }
}
