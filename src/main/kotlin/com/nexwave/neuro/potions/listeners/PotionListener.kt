package com.nexwave.neuro.potions.listeners

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.potions.api.PotionContext
import com.nexwave.neuro.potions.api.NeuroPotionType
import com.nexwave.neuro.potions.effects.BiohimikPotionHandler
import com.nexwave.neuro.potions.effects.BoosterPotionHandler
import com.nexwave.neuro.potions.effects.CalibrationPotionHandler
import com.nexwave.neuro.potions.effects.JammerPotionHandler
import com.nexwave.neuro.potions.effects.JumpPotionHandler
import com.nexwave.neuro.potions.effects.LifePotionHandler
import com.nexwave.neuro.potions.effects.NeoFlashPotionHandler
import com.nexwave.neuro.potions.effects.PeregrevPotionHandler
import com.nexwave.neuro.potions.effects.PhantomkaPotionHandler
import com.nexwave.neuro.potions.effects.RevrsPotionHandler
import com.nexwave.neuro.potions.effects.SpeedPotionHandler
import com.nexwave.neuro.potions.effects.StackFireResistancePotionHandler
import com.nexwave.neuro.potions.effects.StackHealPotionHandler
import com.nexwave.neuro.potions.effects.StackRegenerationPotionHandler
import com.nexwave.neuro.potions.effects.StackSpeedPotionHandler
import com.nexwave.neuro.potions.effects.StackStrengthPotionHandler
import com.nexwave.neuro.potions.effects.TaranPotionHandler
import com.nexwave.neuro.potions.effects.UptimePotionHandler
import com.nexwave.neuro.potions.effects.VoltagePotionHandler
import com.nexwave.neuro.potions.effects.ZakalPotionHandler
import com.nexwave.neuro.potions.engine.PotionEngine
import com.nexwave.neuro.potions.service.PotionsService
import com.nexwave.neuro.potions.state.PotionStateManager
import com.nexwave.neuro.utils.CooldownHud
import com.nexwave.neuro.utils.ParticleUtils
import org.bukkit.Color
import org.bukkit.Sound
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.entity.ThrownPotion
import org.bukkit.event.block.Action
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.PotionSplashEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerItemConsumeEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.InventoryHolder
import org.bukkit.Material
import org.bukkit.persistence.PersistentDataType
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Содержит обработчики игровых событий для модуля зелий.
 */
class PotionListener(
    private val plugin: NeuroTech
) : Listener {

    private val log = plugin.logger

    /**
     * Содержит логику, связанную с модулем зелий.
     */
    private data class PendingThrownPotion(
        val id: String,
        val expireAt: Long,
        val launchLocation: org.bukkit.Location
    )

    private val pendingThrownPotions = mutableMapOf<UUID, PendingThrownPotion>()
    private val activeThrownPotions = mutableMapOf<UUID, PendingThrownPotion>()

    init {

        plugin.server.scheduler.runTaskTimer(plugin, Runnable {
            val now = System.currentTimeMillis()
            val staleThreshold = 30_000L 

            val removedActive = activeThrownPotions.entries.removeAll { (_, v) -> v.expireAt + staleThreshold < now }
            val removedPending = pendingThrownPotions.entries.removeAll { (_, v) -> v.expireAt + staleThreshold < now }
            if (removedActive || removedPending) {
                log.info("[PotionListener] Cleanup: removed stale entries (active=$removedActive, pending=$removedPending)")
            }
        }, 100L, 100L)
    }

    private val engine = PotionEngine(
        listOf(
            RevrsPotionHandler(),
            CalibrationPotionHandler(),
            BoosterPotionHandler(),
            NeoFlashPotionHandler(),
            BiohimikPotionHandler(),
            UptimePotionHandler(),
            JumpPotionHandler(),
            TaranPotionHandler(),
            SpeedPotionHandler(),
            VoltagePotionHandler(),
            PeregrevPotionHandler(),
            ZakalPotionHandler(),
            PhantomkaPotionHandler(),
            LifePotionHandler(),
            JammerPotionHandler(),
            StackStrengthPotionHandler(),
            StackRegenerationPotionHandler(),
            StackHealPotionHandler(),
            StackSpeedPotionHandler(),
            StackFireResistancePotionHandler()
        )
    )

    /**
     * Обрабатывает употребление предмета и применяет его эффекты.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onConsume(event: PlayerItemConsumeEvent) {
        var id = event.item.itemMeta
            ?.persistentDataContainer
            ?.get(Keys.CUSTOM_POTION_ID, PersistentDataType.STRING)
        if (id == null) {
            id = event.item.itemMeta
                ?.persistentDataContainer
                ?.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
        }
        if (id == null) {
            return
        }
        log.info("[PotionListener] onConsume: player=${event.player.name}, id=$id")
        val type = PotionsService.getTypeById(id)
        if (type == null) {
            log.warning("[PotionListener] onConsume: no NeuroPotionType for id='$id'")
            return
        }
        val ctx = PotionContext(event.player, plugin)
        log.info("[PotionListener] onConsume: firing handleConsume for type=$type")
        engine.handleConsume(type, ctx)
        trackDirectPotionState(type, listOf(event.player), ctx)
    }

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH)
    fun onInteract(event: PlayerInteractEvent) {
        if (event.isCancelled) return
        if (event.action != Action.RIGHT_CLICK_AIR && event.action != Action.RIGHT_CLICK_BLOCK) return
        if (event.action == Action.RIGHT_CLICK_BLOCK) {
            val block = event.clickedBlock ?: return
            if (block.type.isInteractable || block.state is InventoryHolder) return
        }
        val item = when (event.hand) {
            EquipmentSlot.OFF_HAND -> event.item ?: event.player.inventory.itemInOffHand
            else -> event.item ?: event.player.inventory.itemInMainHand
        }
        if (item.type.isAir) return
        if (item.type != Material.SPLASH_POTION && item.type != Material.LINGERING_POTION) return
        var id = item.itemMeta
            ?.persistentDataContainer
            ?.get(Keys.CUSTOM_POTION_ID, PersistentDataType.STRING)
        if (id == null) {
            id = item.itemMeta?.persistentDataContainer?.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
        }
        if (id == null) {
            log.info("[PotionListener] onInteract: player=${event.player.name} threw ${item.type} but no CUSTOM_POTION_ID/ITEM_ID in PDC")
            return
        }
        log.info("[PotionListener] onInteract: player=${event.player.name}, id=$id, action=${event.action}, cancelled=${event.isCancelled}")
        val now = System.currentTimeMillis()
        pendingThrownPotions[event.player.uniqueId] = PendingThrownPotion(
            id = id,
            expireAt = now + 1500L,
            launchLocation = event.player.eyeLocation.clone()
        )
    }

    /**
     * Обрабатывает событие `ProjectileLaunchEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH)
    fun onProjectileLaunch(event: ProjectileLaunchEvent) {
        if (event.isCancelled) return
        val thrownPotion = event.entity as? ThrownPotion ?: return
        val shooter = thrownPotion.shooter as? Player ?: return
        val pending = pendingThrownPotions.remove(shooter.uniqueId)
        if (pending == null) {
            log.info("[PotionListener] onProjectileLaunch: ${shooter.name} launched ${thrownPotion.entityId} but no pending entry (not a custom potion?)")
            return
        }
        if (pending.expireAt < System.currentTimeMillis()) {
            log.warning("[PotionListener] onProjectileLaunch: pending entry for ${shooter.name} expired, id=${pending.id}")
            return
        }
        thrownPotion.persistentDataContainer.set(Keys.CUSTOM_POTION_ID, PersistentDataType.STRING, pending.id)
        activeThrownPotions[thrownPotion.uniqueId] = pending
        log.info("[PotionListener] onProjectileLaunch: tagged entity ${thrownPotion.uniqueId} with id=${pending.id} for ${shooter.name}")
    }

    /**
     * Обрабатывает событие `PotionSplashEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    fun onSplash(event: PotionSplashEvent) {
        val thrownPotion = event.entity as? ThrownPotion ?: return
        val shooter = thrownPotion.shooter as? Player ?: return
        log.info("[PotionListener] onSplash: entity=${thrownPotion.uniqueId}, shooter=${shooter.name}")

        val active = activeThrownPotions.remove(thrownPotion.uniqueId)
        val pendingForSplash = active ?: consumePendingPotion(shooter.uniqueId)

        var idFromItemMeta = thrownPotion.item.itemMeta
            ?.persistentDataContainer
            ?.get(Keys.CUSTOM_POTION_ID, PersistentDataType.STRING)
        if (idFromItemMeta == null) {
            idFromItemMeta = thrownPotion.item.itemMeta
                ?.persistentDataContainer
                ?.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
        }
        var idFromEntityPdc = thrownPotion.persistentDataContainer.get(Keys.CUSTOM_POTION_ID, PersistentDataType.STRING)
        if (idFromEntityPdc == null) {
            idFromEntityPdc = thrownPotion.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
        }

        val id = when {
            idFromItemMeta != null -> {
                log.info("[PotionListener] onSplash: id resolved via item meta PDC: $idFromItemMeta")
                idFromItemMeta
            }
            idFromEntityPdc != null -> {
                log.info("[PotionListener] onSplash: id resolved via entity PDC: $idFromEntityPdc")
                idFromEntityPdc
            }
            active != null -> {
                log.info("[PotionListener] onSplash: id resolved via activeThrownPotions: ${active.id}")
                active.id
            }
            else -> {
                if (pendingForSplash != null) {
                    log.info("[PotionListener] onSplash: id resolved via pendingThrownPotions fallback: ${pendingForSplash.id}")
                    pendingForSplash.id
                } else {
                    log.info("[PotionListener] onSplash: all fallbacks exhausted — not a custom potion, skipping")
                    return
                }
            }
        }

        val type = PotionsService.getTypeById(id)
        if (type == null) {
            log.warning("[PotionListener] onSplash: no NeuroPotionType for id='$id'")
            return
        }
        val affected = resolveAffectedEntities(event, thrownPotion)
        val baseDurationMultiplier = resolveSplashDurationMultiplier(pendingForSplash, thrownPotion)
        val splashDurationMultipliers = resolveSplashDurationMultipliers(
            event = event,
            thrownPotion = thrownPotion,
            affected = affected,
            baseDurationMultiplier = baseDurationMultiplier
        )
        val effectiveAffected = affected.filter { (splashDurationMultipliers[it.uniqueId] ?: 0.0) > 0.0 }
        val ctx = PotionContext(shooter, plugin, baseDurationMultiplier, splashDurationMultipliers)

        event.affectedEntities.forEach { event.setIntensity(it, 0.0) }

        log.info("[PotionListener] onSplash: type=$type, affected=${effectiveAffected.size} entities")
        engine.handleSplashHit(type, ctx, effectiveAffected, thrownPotion.location)
        trackDirectPotionState(type, effectiveAffected.filterIsInstance<Player>(), ctx)
        playSplashFeedback(type, thrownPotion.location, effectiveAffected)
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveAffectedEntities(event: PotionSplashEvent, thrownPotion: ThrownPotion): Collection<LivingEntity> {
        val radius = plugin.potionsConfig.splashFallbackRadius.coerceAtLeast(0.5)
        val radiusY = plugin.potionsConfig.splashFallbackRadiusY.coerceAtLeast(0.5)
        val fromEvent = event.affectedEntities.toHashSet()
        val fromProximity = thrownPotion.getNearbyEntities(radius, radiusY, radius)
            .filterIsInstance<LivingEntity>()
        return (fromEvent + fromProximity)
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveSplashDurationMultipliers(
        event: PotionSplashEvent,
        thrownPotion: ThrownPotion,
        affected: Collection<LivingEntity>,
        baseDurationMultiplier: Double
    ): Map<UUID, Double> {
        if (affected.isEmpty() || baseDurationMultiplier <= 0.0) return emptyMap()

        val result = HashMap<UUID, Double>(affected.size)
        for (entity in affected) {
            val centerMultiplier = resolveCenterSplashMultiplier(event, thrownPotion, entity)
            val combinedMultiplier = (baseDurationMultiplier * centerMultiplier).coerceIn(0.0, 1.0)
            if (combinedMultiplier > 0.0) {
                result[entity.uniqueId] = combinedMultiplier
            }
        }
        return result
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveCenterSplashMultiplier(
        event: PotionSplashEvent,
        thrownPotion: ThrownPotion,
        entity: LivingEntity
    ): Double {
        val eventIntensity = event.getIntensity(entity).coerceIn(0.0, 1.0)
        if (eventIntensity > 0.0) return eventIntensity
        if (entity.world != thrownPotion.world) return 0.0

        val splashLocation = thrownPotion.location
        val radius = plugin.potionsConfig.splashFallbackRadius.coerceAtLeast(0.5)
        val radiusY = plugin.potionsConfig.splashFallbackRadiusY.coerceAtLeast(0.5)
        val entityLocation = entity.location

        val closestY = splashLocation.y.coerceIn(entityLocation.y, entityLocation.y + entity.height)

        val dx = (entityLocation.x - splashLocation.x) / radius
        val dy = (closestY - splashLocation.y) / radiusY
        val dz = (entityLocation.z - splashLocation.z) / radius

        val normalizedDistance = sqrt(dx * dx + dy * dy + dz * dz)
        return (1.0 - normalizedDistance).coerceIn(0.0, 1.0)
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun consumePendingPotion(uuid: UUID): PendingThrownPotion? {
        val pending = pendingThrownPotions.remove(uuid) ?: return null
        if (pending.expireAt < System.currentTimeMillis()) return null
        return pending
    }

    /**
     * Запускает сопутствующий визуальный или звуковой эффект.
     */
    private fun playSplashFeedback(
        type: NeuroPotionType,
        location: org.bukkit.Location,
        affected: Collection<LivingEntity>
    ) {
        val settings = PotionsService.getSettingsMap(type) ?: return
        val world = location.world ?: return

        val splashSound = PotionsService.getString(type, "splash-sound", "").trim()
        val sound = parseSound(splashSound)
        if (sound != null) {
            val volume = PotionsService.getDouble(type, "splash-sound-volume", 1.0).toFloat()
            val pitch = PotionsService.getDouble(type, "splash-sound-pitch", 1.0).toFloat()
            world.playSound(location, sound, volume, pitch)
        }

        ParticleUtils.spawnFromSettings(
            location,
            settings,
            "splash-particle",
            "SPELL_WITCH",
            14,
            0.35,
            0.05,
            Color.fromRGB(255, 255, 255),
            1f
        )

        for (entity in affected) {
            ParticleUtils.spawnFromSettings(
                entity.location.clone().add(0.0, 1.0, 0.0),
                settings,
                "hit-particle",
                "SPELL_WITCH",
                8,
                0.25,
                0.02,
                Color.fromRGB(255, 255, 255),
                1f
            )
        }
    }

    /**
     * Отправляет данные или уведомление в нужную точку системы.
     */
    private fun sendPotionSplashHud(shooter: Player, type: NeuroPotionType, durationMultiplier: Double) {
        val def = PotionsService.getPotion(type.potionId) ?: return
        val durationSec = getEffectiveDuration(type, durationMultiplier)
        if (durationSec <= 0) return
        val durationText = formatDuration(durationSec)
        val template = plugin.potionsConfig.splashHudMessage
        val msg = template
            .replace("{name}", def.name)
            .replace("{duration}", durationText)
        CooldownHud.setExtraLine(shooter, msg, 4000L)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getEffectiveDuration(type: NeuroPotionType, durationMultiplier: Double = 1.0): Int {
        val direct = PotionsService.getDouble(type, "duration-seconds", 0.0)
        if (direct > 0) return scaleDurationSeconds(direct, durationMultiplier)
        val effects = PotionsService.getStringList(type, "effects")
        return effects.mapNotNull { spec ->
            val parts = spec.split(":")
            if (parts.size >= 3) parts[2].trim().toIntOrNull() else null
        }.maxOrNull()?.let { scaleDurationSeconds(it.toDouble(), durationMultiplier) } ?: 0
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun formatDuration(seconds: Int): String {
        if (seconds < 60) return "$seconds ${pluralizeSeconds(seconds)}"
        val minutes = (seconds + 30) / 60
        return "$minutes ${pluralizeMinutes(minutes)}"
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun pluralizeMinutes(n: Int): String = when {
        n % 100 in 11..19 -> "минут"
        n % 10 == 1 -> "минута"
        n % 10 in 2..4 -> "минуты"
        else -> "минут"
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun pluralizeSeconds(n: Int): String = when {
        n % 100 in 11..19 -> "секунд"
        n % 10 == 1 -> "секунда"
        n % 10 in 2..4 -> "секунды"
        else -> "секунд"
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveSplashDurationMultiplier(pending: PendingThrownPotion?, thrownPotion: ThrownPotion): Double {
        if (!plugin.potionsConfig.splashDistanceFalloffEnabled || pending == null) {
            return 1.0
        }

        val minMultiplier = plugin.potionsConfig.splashDurationMinMultiplier.coerceIn(0.05, 1.0)
        val maxDistance = plugin.potionsConfig.splashDurationMaxDistance.coerceAtLeast(1.0)

        val distance = if (pending.launchLocation.world == thrownPotion.world) {
            pending.launchLocation.distance(thrownPotion.location)
        } else {
            maxDistance
        }

        val distanceRatio = (distance / maxDistance).coerceIn(0.0, 1.0)

        return (1.0 - distanceRatio * (1.0 - minMultiplier)).coerceIn(minMultiplier, 1.0)
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun scaleDurationSeconds(seconds: Double, multiplier: Double): Int {
        if (seconds <= 0.0) return 0
        if (seconds <= 1.0) return 1
        return (seconds * multiplier).roundToInt().coerceAtLeast(1)
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun trackDirectPotionState(type: NeuroPotionType, players: Collection<Player>, ctx: PotionContext) {
        if (type !in setOf(NeuroPotionType.REVRES, NeuroPotionType.CALIBRATION)) {
            return
        }
        players.forEach { player ->
            val durationSec = getEffectiveDuration(type, ctx.durationMultiplierFor(player))
            if (durationSec <= 0) return@forEach
            PotionStateManager.trackPotion(player, type, durationSec.toDouble())
        }
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseSound(name: String): Sound? {
        if (name.isBlank() || name.equals("none", true) || name.equals("false", true)) return null
        return runCatching { Sound.valueOf(name.uppercase()) }.getOrNull()
    }
}
