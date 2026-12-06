package com.nexwave.neuro.combat

import org.bukkit.entity.Player
import org.bukkit.entity.Arrow
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.PotionMeta
import org.bukkit.potion.PotionEffectType
import org.bukkit.potion.PotionType
import org.bukkit.persistence.PersistentDataType
import com.nexwave.neuro.api.Keys

class CombatListener : Listener {

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onMelee(event: EntityDamageByEntityEvent) {
        val damager = event.damager as? Player ?: return
        val item = damager.inventory.itemInMainHand
        if (!WeaponSwapManager.canUse(damager, item)) {
            event.isCancelled = true
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onGravityGunDamage(event: EntityDamageByEntityEvent) {
        val projectile = event.damager as? Projectile ?: return
        if (!projectile.hasMetadata(Keys.WEAPON_ID_TAG)) return
        val weaponId = projectile.getMetadata(Keys.WEAPON_ID_TAG).firstOrNull()?.value()?.toString() ?: return
        if (weaponId == "gravity_gun") {
            event.damage = 0.0
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onShoot(event: EntityShootBowEvent) {
        val player = event.entity as? Player ?: return
        val item = event.bow ?: return
        if (!WeaponSwapManager.canUse(player, item)) {
            event.isCancelled = true
        }

        // Block only vanilla Instant Damage arrows for custom weapons
        if (event.projectile is Arrow && isCustomWeapon(item)) {
            val consumable = getConsumableItem(event)
            val meta = consumable?.itemMeta
            if (meta is PotionMeta) {
                val baseType = meta.basePotionData?.type
                val hasHarm = meta.customEffects.any { it.type == PotionEffectType.HARM }
                if (baseType == PotionType.INSTANT_DAMAGE || hasHarm) {
                    event.isCancelled = true
                }
            }
        }
    }

    private fun getConsumableItem(event: EntityShootBowEvent): ItemStack? {
        val viaConsumable = runCatching {
            event.javaClass.getMethod("getConsumable").invoke(event) as? ItemStack
        }.getOrNull()
        if (viaConsumable != null) return viaConsumable

        return runCatching {
            event.javaClass.getMethod("getConsumeItem").invoke(event) as? ItemStack
        }.getOrNull()
    }

    private fun isCustomWeapon(item: ItemStack): Boolean {
        val meta = item.itemMeta ?: return false
        return meta.persistentDataContainer.has(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
    }
}
