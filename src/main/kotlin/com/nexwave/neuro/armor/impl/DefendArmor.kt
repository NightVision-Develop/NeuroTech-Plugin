package com.nexwave.neuro.armor.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.armor.ArmorHandler
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.utils.ParticleUtils
import org.bukkit.Color
import org.bukkit.Sound
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.player.PlayerToggleSneakEvent
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

/**
 * Содержит логику, связанную с модулем брони.
 */
class DefendArmor(id: String) : ArmorHandler(id) {

    private val activeAbilities = mutableMapOf<UUID, Long>()

    private val ATTACK_SPEED_MODIFIER_UUID = UUID.fromString("c1a76500-0000-0000-0000-000000000004")

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    override fun applyModifiers(player: Player) {
        val attackSpeedPenalty = getDouble("attack-speed-penalty", -0.1)
        val attackSpeedAttr = player.getAttribute(Attribute.GENERIC_ATTACK_SPEED)
        if (attackSpeedAttr != null && attackSpeedAttr.modifiers.none { it.uniqueId == ATTACK_SPEED_MODIFIER_UUID }) {
            attackSpeedAttr.addModifier(AttributeModifier(ATTACK_SPEED_MODIFIER_UUID, "NeuroDefendSlow", attackSpeedPenalty, AttributeModifier.Operation.ADD_SCALAR))
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    override fun removeModifiers(player: Player) {
        player.getAttribute(Attribute.GENERIC_ATTACK_SPEED)?.let { attr ->
            attr.modifiers.find { it.uniqueId == ATTACK_SPEED_MODIFIER_UUID }?.let { attr.removeModifier(it) }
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
            val interval = getInt("shield-particle-interval", 2)
            if (interval <= 1 || tick % interval == 0L) {
                drawShield(player)
            }
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun drawShield(player: Player) {
        val radius = getDouble("shield-radius", 4.0)
        val step = getInt("shield-particle-step", 20)
        val location = player.location.add(0.0, 1.0, 0.0)

        for (i in 0 until 360 step step) {
            val rad = Math.toRadians(i.toDouble())
            val x = radius * cos(rad)
            val z = radius * sin(rad)

            val particleLoc = location.clone().add(x, 0.0, z)
            ParticleUtils.spawnFromSettings(
                particleLoc,
                getSettings(),
                "shield-particle",
                "REDSTONE",
                1,
                0.0,
                0.0,
                Color.PURPLE,
                1f
            )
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
            val shieldDuration = getInt("shield-duration", 10)

            if (!CooldownManager.checkAndSet(player, id, "shield-cooldown")) return

            activeAbilities[uuid] = currentTime + (shieldDuration * 1000L)
            player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("armor.defend.shield_activated", mapOf("duration" to shieldDuration.toString())))
            player.playSound(player.location, Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.5f)
            CooldownManager.setCooldown(player, id, "cooldown")
        }

        if (event is EntityDamageByEntityEvent) {
            if (event.entity is Player) {
                val player = event.entity as Player
                val uuid = player.uniqueId
                val currentTime = System.currentTimeMillis()

                val reductionPercent = getDouble("damage-reduction-percent", 15.0)
                val multiplier = 1.0 - (reductionPercent / 100.0)
                event.damage = event.damage * multiplier

                if (activeAbilities.getOrDefault(uuid, 0) > currentTime) {
                    val shieldRadius = getDouble("shield-radius", 4.0)
                    val attacker = getAttacker(event.damager)
                    if (attacker != null) {
                        val distance = attacker.location.distance(player.location)
                        if (distance > shieldRadius) {
                            event.isCancelled = true
                            player.playSound(player.location, Sound.BLOCK_BEACON_DEACTIVATE, 1f, 2f)
                            attacker.sendMessage(NeuroTech.instance.messagesConfig.getMessage("armor.defend.damage_blocked"))
                            return
                        }
                    } else if (event.damager is Projectile) {

                        val projectileLoc = event.damager.location
                        val distance = projectileLoc.distance(player.location)
                        if (distance > shieldRadius) {
                            event.isCancelled = true
                            return
                        }
                    }
                }
            }
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getAttacker(entity: Entity): Entity? {
        if (entity is Projectile) {
            return entity.shooter as? Entity
        }
        return entity
    }
}
