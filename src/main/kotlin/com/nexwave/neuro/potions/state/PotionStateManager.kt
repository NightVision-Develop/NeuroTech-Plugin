package com.nexwave.neuro.potions.state

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.potions.api.NeuroPotionType
import com.nexwave.neuro.potions.service.PotionsService
import com.nexwave.neuro.utils.CooldownHud
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import java.util.UUID

/**
 * Координирует состояние и операции, связанные с модулем зелий.
 */
object PotionStateManager : Listener {

    /**
     * Содержит логику, связанную с модулем зелий.
     */
    private data class ActivePotion(
        val type: NeuroPotionType,
        val expireAt: Long
    )

    private val revresAffected = mutableMapOf<UUID, Long>()
    private val calibrationActive = mutableMapOf<UUID, Long>()
    private val activePotions = mutableMapOf<UUID, MutableMap<NeuroPotionType, Long>>()

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    fun applyRevres(player: Player, durationSeconds: Double) {
        val expiry = System.currentTimeMillis() + (durationSeconds * 1000).toLong()
        revresAffected[player.uniqueId] = expiry
        trackPotion(player, NeuroPotionType.REVRES, durationSeconds)
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    fun applyCalibration(player: Player, durationSeconds: Double) {
        val expiry = System.currentTimeMillis() + (durationSeconds * 1000).toLong()
        calibrationActive[player.uniqueId] = expiry
        trackPotion(player, NeuroPotionType.CALIBRATION, durationSeconds)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun trackPotion(player: Player, type: NeuroPotionType, durationSeconds: Double) {
        val durationMs = (durationSeconds * 1000).toLong()
        if (durationMs <= 0L) return
        activePotions.getOrPut(player.uniqueId) { mutableMapOf() }[type] = System.currentTimeMillis() + durationMs
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isRevresActive(uuid: UUID): Boolean {
        val expiry = revresAffected[uuid] ?: return false
        if (System.currentTimeMillis() > expiry) {
            revresAffected.remove(uuid)
            return false
        }
        return true
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isCalibrationActive(uuid: UUID): Boolean {
        val expiry = calibrationActive[uuid] ?: return false
        if (System.currentTimeMillis() > expiry) {
            calibrationActive.remove(uuid)
            return false
        }
        return true
    }

    /**
     * Обрабатывает событие `EntityDamageEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onEntityDamage(event: EntityDamageEvent) {
        val player = event.entity as? Player ?: return
        if (!isRevresActive(player.uniqueId)) return
        val amplifier = PotionsService.getDouble(NeuroPotionType.REVRES, "damage-amplifier", 0.4)
        val remainingMultiplier = (1.0 - amplifier).coerceIn(0.05, 1.0)
        event.damage = event.damage / remainingMultiplier
    }

    /**
     * Обрабатывает событие `EntityDamageByEntityEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onEntityDamageByEntity(event: EntityDamageByEntityEvent) {
        val damager = event.damager as? Player ?: return
        if (!isCalibrationActive(damager.uniqueId)) return
        val reduction = PotionsService.getDouble(NeuroPotionType.CALIBRATION, "damage-reduction", 0.2)
        event.damage = event.damage * (1.0 - reduction)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun cleanup(uuid: UUID) {
        revresAffected.remove(uuid)
        calibrationActive.remove(uuid)
        activePotions.remove(uuid)
    }

    private val lastHudTime = mutableMapOf<UUID, Long>()

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun tickHud() {
        val plugin = NeuroTech.instance
        val now = System.currentTimeMillis()
        val entryTemplate = plugin.messagesConfig.config.getString("potions.active_entry", "{name} <gray>{duration}") ?: "{name} <gray>{duration}"
        val separator = plugin.messagesConfig.config.getString("potions.active_separator", "<dark_gray> • </dark_gray>") ?: "<dark_gray> • </dark_gray>"
        val hudTemplate = plugin.messagesConfig.config.getString("potions.active_hud", "<gray>{potions}") ?: "<gray>{potions}"

        for (player in plugin.server.onlinePlayers) {
            val uuid = player.uniqueId
            val lastTime = lastHudTime[uuid] ?: 0L
            if (now - lastTime < 10000L) continue

            val active = getActivePotions(player.uniqueId, now).filter {
                it.type == NeuroPotionType.REVRES || it.type == NeuroPotionType.CALIBRATION
            }
            if (active.isEmpty()) continue

            val entries = active.mapNotNull { potion ->
                val def = PotionsService.getPotion(potion.type.potionId) ?: return@mapNotNull null
                val remainingSeconds = ((potion.expireAt - now).coerceAtLeast(0L) / 1000L).toInt()
                entryTemplate
                    .replace("{name}", def.name)
                    .replace("{duration}", formatCompactDuration(remainingSeconds))
            }
            if (entries.isEmpty()) continue

            lastHudTime[uuid] = now
            CooldownHud.setExtraLine(
                player,
                hudTemplate.replace("{potions}", entries.joinToString(separator)),
                2500L
            )
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getActivePotions(uuid: UUID, now: Long): List<ActivePotion> {
        val states = activePotions[uuid] ?: return emptyList()
        states.entries.removeIf { it.value <= now }
        if (states.isEmpty()) {
            activePotions.remove(uuid)
            return emptyList()
        }
        return states.entries
            .map { ActivePotion(it.key, it.value) }
            .sortedWith(compareBy<ActivePotion> { it.expireAt }.thenBy { it.type.potionId })
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun formatCompactDuration(totalSeconds: Int): String {
        val safeSeconds = totalSeconds.coerceAtLeast(0)
        val minutes = safeSeconds / 60
        val seconds = safeSeconds % 60
        return if (minutes > 0) {
            "%d:%02d".format(minutes, seconds)
        } else {
            "${seconds}с"
        }
    }
}
