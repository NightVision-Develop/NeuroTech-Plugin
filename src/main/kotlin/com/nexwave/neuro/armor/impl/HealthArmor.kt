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
import org.bukkit.event.player.PlayerToggleSneakEvent
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.scheduler.BukkitTask
import java.util.UUID

/**
 * Содержит логику, связанную с модулем брони.
 */
class HealthArmor(id: String) : ArmorHandler(id) {

    private val MAX_HEALTH_MODIFIER_UUID = UUID.fromString("c1a76500-0000-0000-0000-000000000005")
    private val SPEED_MODIFIER_UUID = UUID.fromString("c1a76500-0000-0000-0000-000000000006")
    private val activeHealTasks = mutableMapOf<UUID, BukkitTask>()

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    override fun applyModifiers(player: Player) {
        val healthBonus = getDouble("health-bonus", 4.0)
        val speedPenalty = getDouble("speed-penalty", -0.15)

        val healthAttr = player.getAttribute(Attribute.GENERIC_MAX_HEALTH)
        if (healthAttr != null && healthAttr.modifiers.none { it.uniqueId == MAX_HEALTH_MODIFIER_UUID }) {
            healthAttr.addModifier(AttributeModifier(MAX_HEALTH_MODIFIER_UUID, "NeuroHealth", healthBonus, AttributeModifier.Operation.ADD_NUMBER))
        }

        val speedAttr = player.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED)
        if (speedAttr != null && speedAttr.modifiers.none { it.uniqueId == SPEED_MODIFIER_UUID }) {
            speedAttr.addModifier(AttributeModifier(SPEED_MODIFIER_UUID, "NeuroSlow", speedPenalty, AttributeModifier.Operation.ADD_SCALAR))
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    override fun removeModifiers(player: Player) {
        player.getAttribute(Attribute.GENERIC_MAX_HEALTH)?.let { attr ->
            attr.modifiers.find { it.uniqueId == MAX_HEALTH_MODIFIER_UUID }?.let { attr.removeModifier(it) }
        }
        player.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED)?.let { attr ->
            attr.modifiers.find { it.uniqueId == SPEED_MODIFIER_UUID }?.let { attr.removeModifier(it) }
        }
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
        activeHealTasks.remove(player.uniqueId)?.cancel()
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    override fun cleanupPlayer(uuid: UUID) {
        activeHealTasks.remove(uuid)?.cancel()
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onEvent(event: Event) {
        if (event is PlayerToggleSneakEvent) {
            if (!event.isSneaking) return
            activateHealing(event.player)
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun activateHealing(player: Player) {
        if (!CooldownManager.checkAndSet(player, id, "heal-cooldown")) return

        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("armor.health.emergency_heal"))
        player.playSound(player.location, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1f)

        val regenDurationSec = getInt("regen-duration", 10)
        val regenAmplifier = getInt("regen-amplifier", 1)
        val healAmplifier = getInt("heal-amplifier", 1)
        val healRepeatDelaySec = getInt("heal-repeat-delay", 5)

        player.addPotionEffect(PotionEffect(PotionEffectType.REGENERATION, regenDurationSec * 20, regenAmplifier))
        player.addPotionEffect(PotionEffect(PotionEffectType.HEAL, 1, healAmplifier))

        spawnHeartParticles(player)

        val uuid = player.uniqueId
        activeHealTasks.remove(uuid)?.cancel()
        val task = NeuroTech.instance.server.scheduler.runTaskLater(NeuroTech.instance, Runnable {
            activeHealTasks.remove(uuid)
            if (player.isOnline) {
                player.addPotionEffect(PotionEffect(PotionEffectType.HEAL, 1, healAmplifier))
                player.playSound(player.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f)
                spawnHeartParticles(player)
            }
        }, (healRepeatDelaySec * 20L))
        activeHealTasks[uuid] = task

        CooldownManager.setCooldown(player, id, "cooldown")
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun spawnHeartParticles(player: Player) {
        ParticleUtils.spawnFromSettings(
            player.location.clone().add(0.0, 2.0, 0.0),
            getSettings(),
            "heal-particle",
            "HEART",
            6,
            0.4,
            0.0,
            null,
            1f
        )
    }
}
