package com.nexwave.neuro.energy.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.energy.EnergyBlockHandler
import com.nexwave.neuro.armor.VirtualArmorDurability
import com.nexwave.neuro.manager.CooldownManager
import org.bukkit.Color
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.inventory.meta.Damageable
import org.bukkit.inventory.meta.ItemMeta
import java.util.UUID

class VoidEnergyBlock(id: String) : EnergyBlockHandler(id) {

    override val auraColor: Color = Color.BLACK

    override fun onDoubleShift(player: Player) {
        if (CooldownManager.checkAndSet(player, id, "shift-cooldown")) {
            val savedLoc = player.location.clone()
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.void.shift_set"))
            player.playSound(player.location, Sound.BLOCK_PORTAL_TRIGGER, 1f, 0.5f)
            spawnParticleAt(
                player.location.clone().add(0.0, 1.0, 0.0),
                "shift-set-particle",
                "PORTAL",
                20,
                0.6,
                0.1
            )
            drawAura(player)
            
            NeuroTech.instance.server.scheduler.runTaskLater(NeuroTech.instance, Runnable {
                if (player.isOnline) {
                    player.teleport(savedLoc)
                    player.playSound(player.location, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f)
                    spawnParticleAt(
                        player.location.clone().add(0.0, 1.0, 0.0),
                        "shift-teleport-particle",
                        "PORTAL",
                        24,
                        0.6,
                        0.1
                    )
                    player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.void.shift_teleport"))
                }
            }, (getInt("teleport-delay", 10) * 20L))
        }
    }

    override fun onPassive(player: Player, event: Event) {
        if (event is EntityDamageByEntityEvent && event.damager == player) {
            val loc = player.location
            val blockType = loc.block.type
            val isClimbing = blockType == Material.LADDER || blockType == Material.VINE || 
                             blockType == Material.TWISTING_VINES || blockType == Material.WEEPING_VINES || 
                             blockType == Material.SCAFFOLDING

            if (player.fallDistance > 0.0F && !player.isOnGround && !isClimbing && !player.isInWater) {
                
                if (CooldownManager.checkAndSet(player, id, "passive-cooldown")) {
                    val repairAmount = getInt("repair-amount", 15)
                    val armor = player.inventory.armorContents
                    var repaired = false
                    val virtualRepair = mutableMapOf<String, Int>()
                    
                    for (item in armor) {
                        if (item == null || !item.hasItemMeta()) continue
                        if (VirtualArmorDurability.collectVirtualRepair(player, item, repairAmount, virtualRepair)) {
                            continue
                        }
                        val meta = item.itemMeta
                        if (meta is Damageable) {
                            if (meta.hasDamage()) {
                                val newDamage = (meta.damage - repairAmount).coerceAtLeast(0)
                                meta.damage = newDamage
                                item.itemMeta = meta as ItemMeta
                                repaired = true
                            }
                        }
                    }

                    if (virtualRepair.isNotEmpty()) {
                        for ((helmetId, amount) in virtualRepair) {
                            val applied = VirtualArmorDurability.applyRepair(player, helmetId, amount)
                            if (applied > 0) repaired = true
                        }
                    }
                    
                    if (repaired) {
                        player.inventory.setArmorContents(armor)
                        player.playSound(player.location, Sound.BLOCK_ANVIL_USE, 0.5f, 2f)
                        spawnParticleAt(
                            player.location.clone().add(0.0, 1.0, 0.0),
                            "passive-particle",
                            "SMOKE_NORMAL",
                            8,
                            0.4,
                            0.02
                        )
                        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("energy.void.passive_repaired"))
                    }
                }
            }
        }
    }
}
