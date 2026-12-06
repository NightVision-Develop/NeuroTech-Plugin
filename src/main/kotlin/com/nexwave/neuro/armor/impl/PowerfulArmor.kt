package com.nexwave.neuro.armor.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.armor.ArmorHandler
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.utils.ParticleUtils
import org.bukkit.Sound
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.player.PlayerToggleSneakEvent
import java.util.UUID

/**
 * Содержит логику, связанную с модулем брони.
 */
class PowerfulArmor(id: String) : ArmorHandler(id) {

    private val activeAbilities = mutableMapOf<UUID, Long>()

    private val ATTACK_DAMAGE_MODIFIER_UUID = UUID.fromString("c1a76500-0000-0000-0000-000000000003")

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    override fun applyModifiers(player: Player) {
        val damageBonus = getDouble("damage-bonus", 0.1)
        val damageAttr = player.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE)
        if (damageAttr != null && damageAttr.modifiers.none { it.uniqueId == ATTACK_DAMAGE_MODIFIER_UUID }) {
            damageAttr.addModifier(AttributeModifier(ATTACK_DAMAGE_MODIFIER_UUID, "NeuroPower", damageBonus, AttributeModifier.Operation.ADD_SCALAR))
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    override fun removeModifiers(player: Player) {
        player.getAttribute(Attribute.GENERIC_ATTACK_DAMAGE)?.let { attr ->
            attr.modifiers.find { it.uniqueId == ATTACK_DAMAGE_MODIFIER_UUID }?.let { attr.removeModifier(it) }
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    override fun cleanupPlayer(uuid: UUID) {
        activeAbilities.remove(uuid)
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onEquip(player: Player) {
        super.onEquip(player)
        applyModifiers(player)
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onUnequip(player: Player) {
        super.onUnequip(player)
        removeModifiers(player)
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onTick(player: Player, tick: Long) {
        val uuid = player.uniqueId
        val currentTime = System.currentTimeMillis()

        if (activeAbilities.getOrDefault(uuid, 0) > currentTime) {
            val interval = getInt("rage-particle-interval", 4)
            if (interval <= 1 || tick % interval == 0L) {
                ParticleUtils.spawnFromSettings(
                    player.location.clone().add(0.0, 1.0, 0.0),
                    getSettings(),
                    "rage-particle",
                    "VILLAGER_ANGRY",
                    1,
                    0.2,
                    0.0,
                    null,
                    1f
                )
            }
        }
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onEvent(event: Event) {
        if (event is PlayerToggleSneakEvent) {
            if (!event.isSneaking) return
            val player = event.player
            val uuid = player.uniqueId
            val currentTime = System.currentTimeMillis()
            val rageMultiplier = getDouble("rage-damage-multiplier", 1.3)
            val rageDuration = getInt("rage-duration", 7)

            if (!CooldownManager.checkAndSet(player, id, "rage-cooldown")) return

            activeAbilities[uuid] = currentTime + (rageDuration * 1000L)
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("armor.powerful.rage_activated", mapOf(
                "multiplier" to rageMultiplier.toString(),
                "duration" to rageDuration.toString()
            )))
            player.playSound(player.location, Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 0.8f)

            ParticleUtils.spawnFromSettings(
                player.location.clone().add(0.0, 1.0, 0.0),
                getSettings(),
                "rage-activate-particle",
                "FLAME",
                20,
                0.4,
                0.1,
                null,
                1f
            )

            CooldownManager.setCooldown(player, id, "cooldown")
        }

        if (event is EntityDamageByEntityEvent) {
            if (event.damager is Player) {
                val player = event.damager as Player
                val uuid = player.uniqueId
                val currentTime = System.currentTimeMillis()
                val rageMultiplier = getDouble("rage-damage-multiplier", 1.3)

                if (activeAbilities.getOrDefault(uuid, 0) > currentTime) {
                    event.damage = event.damage * rageMultiplier
                    player.world.playSound(player.location, Sound.ENTITY_ZOMBIE_ATTACK_IRON_DOOR, 0.5f, 2f)
                }
            }

            if (event.entity is Player) {
                val player = event.entity as Player
                val uuid = player.uniqueId
                val currentTime = System.currentTimeMillis()
                if (activeAbilities.getOrDefault(uuid, 0) > currentTime) {
                    val penaltyPercent = getDouble("defense-penalty-percent", 15.0)
                    val multiplier = 1.0 + (penaltyPercent / 100.0)
                    event.damage = event.damage * multiplier
                }
            }
        }
    }
}
