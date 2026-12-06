package com.nexwave.neuro.enchantments

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.util.UUID

/**
 * Содержит обработчики игровых событий для модуля кастомных чар.
 */
class PassiveEnchantListener : Listener {

    private val innerReserveNextHealAt = mutableMapOf<UUID, Long>()

    init {
        Bukkit.getScheduler().runTaskTimer(NeuroTech.instance, Runnable {
            tickPereves()
            tickInnerReserve()
        }, 20L, 20L)
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun tickPereves() {
        for (player in Bukkit.getOnlinePlayers()) {
            val main = CustomEnchantManager.getCustomEnchantLevel(player.inventory.itemInMainHand, "pereves")
            val off = CustomEnchantManager.getCustomEnchantLevel(player.inventory.itemInOffHand, "pereves")
            val level = maxOf(main, off)
            if (level <= 0) continue

            val duration = EnchantSettings.getInt("pereves", "effect-duration-ticks", 40).coerceAtLeast(20)
            player.addPotionEffect(PotionEffect(PotionEffectType.SLOW, duration, (level - 1).coerceAtLeast(0), true, false, false))
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun tickInnerReserve() {
        val now = System.currentTimeMillis()
        for (player in Bukkit.getOnlinePlayers()) {
            val chest = player.inventory.chestplate ?: continue
            val level = CustomEnchantManager.getCustomEnchantLevel(chest, "inner_reserve")
            if (level <= 0) continue

            val cooldownMs = EnchantSettings.getInt("inner_reserve", "cooldown-seconds", 25).coerceAtLeast(1) * 1000L
            val nextAt = innerReserveNextHealAt.getOrDefault(player.uniqueId, 0L)
            if (now < nextAt) continue

            val healAmount = EnchantSettings.getDouble("inner_reserve", "heal-amount", 3.0).coerceAtLeast(0.0)
            val maxHealth = player.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH)?.value ?: 20.0
            player.health = (player.health + healAmount).coerceAtMost(maxHealth)
            innerReserveNextHealAt[player.uniqueId] = now + cooldownMs
            callAbility(player, "inner_reserve", chest, player)
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun callAbility(player: Player, enchantId: String, item: org.bukkit.inventory.ItemStack?, target: org.bukkit.entity.Entity?) {
        val event = NeuroAbilityUseEvent(player, "enchant_$enchantId", item, "enchant_proc", target)
        Bukkit.getPluginManager().callEvent(event)
    }

    /**
     * Обрабатывает событие `PlayerQuitEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        innerReserveNextHealAt.remove(event.player.uniqueId)
    }
}
