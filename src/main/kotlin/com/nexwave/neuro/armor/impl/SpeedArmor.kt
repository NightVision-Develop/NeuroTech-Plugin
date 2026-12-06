package com.nexwave.neuro.armor.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.armor.ArmorHandler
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
class SpeedArmor(id: String) : ArmorHandler(id) {

    /**
     * Содержит логику, связанную с модулем брони.
     */
    private data class DashState(
        var charges: Int,
        var nextRechargeAt: Long?
    )

    private val dashStates = mutableMapOf<UUID, DashState>()

    private val SPEED_MODIFIER_UUID = UUID.fromString("c1a76500-0000-0000-0000-000000000001")
    private val ATTACK_SPEED_MODIFIER_UUID = UUID.fromString("c1a76500-0000-0000-0000-000000000002")

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    override fun applyModifiers(player: Player) {
        val speedBonus = getDouble("speed-bonus", 0.1)
        val attackSpeedBonus = getDouble("attack-speed-bonus", 0.1)

        val speedAttr = player.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED)
        if (speedAttr != null && speedAttr.modifiers.none { it.uniqueId == SPEED_MODIFIER_UUID }) {
            speedAttr.addModifier(AttributeModifier(SPEED_MODIFIER_UUID, "NeuroSpeed", speedBonus, AttributeModifier.Operation.ADD_SCALAR))
        }

        val attackSpeedAttr = player.getAttribute(Attribute.GENERIC_ATTACK_SPEED)
        if (attackSpeedAttr != null && attackSpeedAttr.modifiers.none { it.uniqueId == ATTACK_SPEED_MODIFIER_UUID }) {
            attackSpeedAttr.addModifier(AttributeModifier(ATTACK_SPEED_MODIFIER_UUID, "NeuroAttackSpeed", attackSpeedBonus, AttributeModifier.Operation.ADD_SCALAR))
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    override fun removeModifiers(player: Player) {
        player.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED)?.let { attr ->
            attr.modifiers.find { it.uniqueId == SPEED_MODIFIER_UUID }?.let { attr.removeModifier(it) }
        }
        player.getAttribute(Attribute.GENERIC_ATTACK_SPEED)?.let { attr ->
            attr.modifiers.find { it.uniqueId == ATTACK_SPEED_MODIFIER_UUID }?.let { attr.removeModifier(it) }
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    override fun cleanupPlayer(uuid: UUID) {
        dashStates.remove(uuid)
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onEquip(player: Player) {
        super.onEquip(player)
        applyModifiers(player)
        dashStates[player.uniqueId] = DashState(getMaxCharges(), null)
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onUnequip(player: Player) {
        super.onUnequip(player)
        removeModifiers(player)
        cleanupPlayer(player.uniqueId)
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onTick(player: Player, tick: Long) {
        restoreCharges(player.uniqueId, tick)
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onEvent(event: Event) {
        if (event is EntityDamageByEntityEvent) {
            if (event.entity is Player) {
                val reductionPercent = getDouble("damage-reduction-percent", 15.0)
                val multiplier = 1.0 - (reductionPercent / 100.0)
                event.damage = event.damage * multiplier
            }
        }

        if (event is PlayerToggleSneakEvent) {
            if (!event.isSneaking) return

            handleDash(event.player)
        }
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleDash(player: Player) {
        val uuid = player.uniqueId
        val currentTime = System.currentTimeMillis()
        val dashForce = getDouble("dash-force", 1.5)

        val state = restoreCharges(uuid, currentTime)
        if (state.charges <= 0) {
            val nextRechargeAt = state.nextRechargeAt ?: currentTime
            val remainingSeconds = ((nextRechargeAt - currentTime).coerceAtLeast(0L)) / 1000.0
            player.sendMessage(
                NeuroTech.instance.messagesConfig.getMessage(
                    "armor.speed.dash_cooldown",
                    mapOf("time" to String.format("%.1f", remainingSeconds))
                )
            )
            return
        }

        state.charges -= 1
        if (state.charges < getMaxCharges() && state.nextRechargeAt == null) {
            state.nextRechargeAt = currentTime + getRechargeMillis()
        }

        performDash(player, dashForce, state.charges)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun performDash(player: Player, dashForce: Double, chargesLeft: Int) {
        val direction = player.location.direction.normalize().multiply(dashForce)
        direction.y = getDouble("dash-up", 0.2)

        NeuroTech.instance.server.scheduler.runTask(NeuroTech.instance, Runnable {
            player.velocity = direction
        })

        player.playSound(player.location, Sound.ENTITY_BAT_TAKEOFF, 1f, 1.5f)
        ParticleUtils.spawnFromSettings(
            player.location.clone().add(0.0, 1.0, 0.0),
            getSettings(),
            "dash-particle",
            "CLOUD",
            8,
            0.3,
            0.0,
            null,
            1f
        )

        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("armor.speed.dash_used", mapOf("charges" to chargesLeft.toString())))
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun restoreCharges(uuid: UUID, now: Long): DashState {
        val state = dashStates.getOrPut(uuid) { DashState(getMaxCharges(), null) }
        val rechargeMillis = getRechargeMillis()
        val maxCharges = getMaxCharges()

        while (state.charges < maxCharges && state.nextRechargeAt != null && now >= state.nextRechargeAt!!) {
            state.charges += 1
            state.nextRechargeAt = if (state.charges >= maxCharges) {
                null
            } else {
                state.nextRechargeAt!! + rechargeMillis
            }
        }

        if (state.charges >= maxCharges) {
            state.charges = maxCharges
            state.nextRechargeAt = null
        }

        return state
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getMaxCharges(): Int {
        return getInt("dash-charges", 2).coerceAtLeast(1)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getRechargeMillis(): Long {
        return getInt("dash-cooldown", 20).coerceAtLeast(1) * 1000L
    }
}
