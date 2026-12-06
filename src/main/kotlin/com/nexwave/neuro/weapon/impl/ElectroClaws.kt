package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import com.nexwave.neuro.enchantments.RegionProtectionService
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.weapon.WeaponHandler
import com.nexwave.neuro.utils.ParticleUtils
import org.bukkit.Bukkit
import org.bukkit.Sound
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.scheduler.BukkitRunnable

class ElectroClaws(override val id: String) : WeaponHandler() {

    override fun onTick(player: Player, item: ItemStack) {
        val offHand = player.inventory.itemInOffHand
        if (isClaw(offHand)) {
            val duration = getInt("haste-duration", 20)
            val amplifier = getInt("haste-amplifier", 1)
            player.addPotionEffect(PotionEffect(PotionEffectType.FAST_DIGGING, duration, amplifier, false, false))
        }
    }

    override fun onInteract(player: Player, item: ItemStack, event: PlayerInteractEvent) {
        val action = event.action
        if (action != org.bukkit.event.block.Action.RIGHT_CLICK_AIR && action != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return
        if (!isClaw(player.inventory.itemInMainHand)) return
        if (!isClaw(player.inventory.itemInOffHand)) return

        val cooldownKey = getAbilityCooldownKey()
        if (CooldownManager.checkAndSet(player, id, cooldownKey)) {
            val abilityEvent = NeuroAbilityUseEvent(player, id, item, "interact", null)
            Bukkit.getPluginManager().callEvent(abilityEvent)

            val backForce = getDouble("backdash-force", 1.5)
            val backUp = getDouble("backdash-up", 0.5)
            val direction = player.location.direction.multiply(-1).normalize().multiply(backForce)
            direction.y = backUp
            player.velocity = direction
            player.playSound(player.location, Sound.ENTITY_BAT_TAKEOFF, 1f, 2f)

            val loc = player.location.clone()

            object : BukkitRunnable() {
                override fun run() {
                    if (RegionProtectionService.isExplosionBlocked(loc)) return
                    ParticleUtils.spawnFromSettings(
                        loc.clone().add(0.0, 0.2, 0.0),
                        getSettings(),
                        "explosion-particle",
                        "EXPLOSION_LARGE",
                        1,
                        0.2,
                        0.0,
                        null,
                        1f
                    )
                    loc.world.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1f, 1f)

                    val radius = getDouble("explosion-radius", 3.0)
                    val nearby = loc.world.getNearbyEntities(loc, radius, radius, radius).filterIsInstance<LivingEntity>()
                    for (victim in nearby) {
                        if (victim != player && !RegionProtectionService.isExplosionBlocked(victim.location)) {
                            victim.damage(getDouble("explosion-damage", 7.0), player)
                            val knockbackForce = getDouble("explosion-knockback", 1.5)
                            val knockbackUp = getDouble("explosion-knockback-up", 0.5)
                            val knockback = victim.location.toVector().subtract(loc.toVector()).normalize().multiply(knockbackForce)
                            knockback.y = knockbackUp
                            victim.velocity = knockback
                        }
                    }
                }
            }.runTaskLater(NeuroTech.instance, getInt("explosion-delay", 20).toLong())
        }
    }
    
    private fun isClaw(item: ItemStack?): Boolean {
        if (item == null || !item.hasItemMeta()) return false
        val itemId = item.itemMeta!!.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
        return itemId == id
    }
}
