package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import com.nexwave.neuro.manager.CooldownManager
import com.nexwave.neuro.weapon.WeaponHandler
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.Bukkit
import org.bukkit.Color
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.ArmorStand
import org.bukkit.entity.EntityType
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.scheduler.BukkitRunnable
import java.lang.reflect.Modifier
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

/**
 * Содержит логику, связанную с модулем оружия.
 */
class SynchroKatana(override val id: String) : WeaponHandler() {

    /**
     * Предоставляет типизированный доступ к настройкам модуля оружия.
     */
    private data class HeldEffectConfig(
        val type: PotionEffectType,
        val amplifier: Int,
        val durationTicks: Int
    )

    private val heldEffects by lazy(LazyThreadSafetyMode.NONE) {
        resolveHeldEffects()
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onTick(player: Player, item: ItemStack) {
        applyHeldEffects(player)
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onHeld(player: Player) {
        applyHeldEffects(player)
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyHeldEffects(player: Player) {
        for (effect in heldEffects) {
            player.addPotionEffect(PotionEffect(effect.type, effect.durationTicks, effect.amplifier), true)
        }
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onUnheld(player: Player) {
        for (effectType in heldEffects.map(HeldEffectConfig::type).distinct()) {
            player.removePotionEffect(effectType)
        }
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveHeldEffects(): List<HeldEffectConfig> {
        val settings = getSettings()
        return if (settings?.containsKey("held-effects") == true) {
            parseConfiguredHeldEffects(settings["held-effects"])
        } else {
            legacyHasteEffect()?.let(::listOf) ?: emptyList()
        }
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseConfiguredHeldEffects(rawEffects: Any?): List<HeldEffectConfig> {
        val values = rawEffects as? Iterable<*> ?: return emptyList()
        return values.mapNotNull(::parseHeldEffect)
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseHeldEffect(raw: Any?): HeldEffectConfig? {
        val entry = (raw as? String)?.trim().orEmpty()
        if (entry.isEmpty()) return null

        val parts = entry.split(':').map(String::trim)
        if (parts.size != 2) {
            pluginLoggerWarning("Invalid held effect entry '$entry'. Expected EFFECT:LEVEL.")
            return null
        }

        val effectType = resolvePotionEffectType(parts[0])
        if (effectType == null) {
            pluginLoggerWarning("Unknown potion effect '${parts[0]}' in held effect entry '$entry'.")
            return null
        }

        val level = parts[1].toIntOrNull()
        if (level == null || level <= 0) {
            pluginLoggerWarning("Invalid potion level '${parts[1]}' in held effect entry '$entry'.")
            return null
        }

        val durationTicks = getInt("held-effect-duration-ticks", 40).coerceAtLeast(1)
        return HeldEffectConfig(effectType, level - 1, durationTicks)
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolvePotionEffectType(name: String): PotionEffectType? {
        return PotionEffectType::class.java.fields
            .asSequence()
            .filter { Modifier.isStatic(it.modifiers) }
            .filter { it.type == PotionEffectType::class.java }
            .firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?.get(null) as? PotionEffectType
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun legacyHasteEffect(): HeldEffectConfig? {
        val amp = getInt("haste-amplifier", 0)
        if (amp <= 0) return null

        val durationTicks = (getInt("haste-duration", 9999) * 20).coerceAtLeast(1)
        return HeldEffectConfig(PotionEffectType.FAST_DIGGING, amp - 1, durationTicks)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun pluginLoggerWarning(message: String) {
        runCatching {
            NeuroTech.instance.logger.warning("[SynchroKatana] $message")
        }
    }

    /**
     * Обрабатывает событие `PlayerInteractEvent` и запускает профильную реакцию модуля.
     */
    override fun onInteract(player: Player, item: ItemStack, event: PlayerInteractEvent) {
        if (event.action.name.contains("LEFT")) return
        tryActivate(player, item, "interact", null)
    }

    /**
     * Обрабатывает событие `PlayerInteractEntityEvent` и запускает профильную реакцию модуля.
     */
    override fun onInteractEntity(player: Player, item: ItemStack, event: PlayerInteractEntityEvent) {
        tryActivate(player, item, "interact_entity", event.rightClicked)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun tryActivate(player: Player, item: ItemStack, abilityType: String, target: org.bukkit.entity.Entity?) {
        val cooldownKey = getAbilityCooldownKey()
        if (CooldownManager.checkAndSet(player, id, cooldownKey)) {
            val abilityEvent = NeuroAbilityUseEvent(player, id, item, abilityType, target)
            Bukkit.getPluginManager().callEvent(abilityEvent)
            launchOrbitingSword(player, item)
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun launchOrbitingSword(player: Player, item: ItemStack) {
        val stand = player.world.spawnEntity(player.location, EntityType.ARMOR_STAND) as ArmorStand
        stand.isVisible = false
        stand.isSmall = true
        stand.setGravity(false)
        stand.setArms(true)
        stand.isMarker = true
        stand.equipment?.setItemInMainHand(item.clone().also { it.amount = 1 })

        playSound(player.location, "orbit-start-sound", "ENTITY_ENDER_DRAGON_FLAP", 0.6f, 1.8f)

        object : BukkitRunnable() {
            var angle = 0.0
            var ticks = 0
            val hitCooldowns = mutableMapOf<UUID, Int>()

            /**
             * Инкапсулирует отдельный шаг внутренней логики модуля.
             */
            override fun run() {
                val maxTicks = getInt("orbit-duration-ticks", 100)
                if (!player.isOnline || ticks > maxTicks) {
                    stand.remove()
                    playSound(player.location, "orbit-end-sound", "ENTITY_ENDERMAN_TELEPORT", 0.6f, 1.2f)
                    this.cancel()
                    return
                }

                angle += getDouble("orbit-angle-step", 0.5)
                val radius = getDouble("orbit-radius", 2.0)
                val x = radius * cos(angle)
                val z = radius * sin(angle)

                val height = getDouble("orbit-height", 1.0)
                val loc = player.location.clone().add(x, height, z)
                stand.teleport(loc)

                spawnOrbitParticles(loc, player.location)

                val loopEvery = getInt("orbit-loop-sound-interval", 10)
                if (loopEvery > 0 && ticks % loopEvery == 0) {
                    playSound(loc, "orbit-loop-sound", "ENTITY_PLAYER_ATTACK_SWEEP", 0.4f, 1.4f)
                }

                val hitRadius = getDouble("orbit-hit-radius", 1.0)
                val nearby = stand.getNearbyEntities(hitRadius, hitRadius, hitRadius).filterIsInstance<LivingEntity>()
                for (victim in nearby) {
                    if (victim != player && victim != stand) {
                        val uuid = victim.uniqueId
                        val lastHit = hitCooldowns[uuid] ?: -9999
                        val hitCooldown = getInt("orbit-hit-cooldown-ticks", 4)
                        if (ticks - lastHit >= hitCooldown) {
                            hitCooldowns[uuid] = ticks
                            victim.damage(getDouble("orbit-damage", 4.0), player)
                            spawnHitParticles(victim.location)
                            playSound(victim.location, "orbit-hit-sound", "ENTITY_PLAYER_ATTACK_CRIT", 0.8f, 1.8f)
                        }
                    }
                }

                ticks++
            }
        }.runTaskTimer(NeuroTech.instance, 0L, 1L)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun spawnOrbitParticles(orbitLoc: Location, center: Location) {
        val particleName = getString("orbit-particle", "END_ROD")
        if (particleName.equals("NONE", ignoreCase = true)) return

        val count = getInt("orbit-particle-count", 6)
        val offset = getDouble("orbit-particle-offset", 0.05)
        val particle = runCatching { Particle.valueOf(particleName.uppercase()) }.getOrNull() ?: return

        if (particle == Particle.REDSTONE) {
            val color = getColor("orbit-particle-color", Color.fromRGB(90, 255, 160))
            val size = getDouble("orbit-particle-size", 1.0).toFloat()
            val options = Particle.DustOptions(color, size)
            orbitLoc.world.spawnParticle(Particle.REDSTONE, orbitLoc, count, offset, offset, offset, 0.0, options)
        } else {
            orbitLoc.world.spawnParticle(particle, orbitLoc, count, offset, offset, offset, 0.01)
        }

        val lineParticle = getString("orbit-trail-particle", "SWEEP_ATTACK")
        if (!lineParticle.equals("NONE", ignoreCase = true)) {
            val p = runCatching { Particle.valueOf(lineParticle.uppercase()) }.getOrNull()
            if (p != null) {
                val dir = orbitLoc.toVector().subtract(center.toVector()).normalize().multiply(0.2)
                val trail = orbitLoc.clone().subtract(dir)
                orbitLoc.world.spawnParticle(p, trail, 1, 0.0, 0.0, 0.0, 0.0)
            }
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun spawnHitParticles(location: Location) {
        val particleName = getString("orbit-hit-particle", "SWEEP_ATTACK")
        if (particleName.equals("NONE", ignoreCase = true)) return
        val particle = runCatching { Particle.valueOf(particleName.uppercase()) }.getOrNull() ?: return
        location.world.spawnParticle(particle, location.add(0.0, 1.0, 0.0), getInt("orbit-hit-particle-count", 1), 0.2, 0.2, 0.2, 0.0)
    }

    /**
     * Запускает сопутствующий визуальный или звуковой эффект.
     */
    private fun playSound(location: Location, keyBase: String, defaultSound: String, defaultVol: Float, defaultPitch: Float) {
        val soundName = getString(keyBase, defaultSound)
        if (soundName.equals("NONE", ignoreCase = true)) return
        try {
            location.world?.playSound(location, Sound.valueOf(soundName.uppercase()), getDouble("$keyBase-volume", defaultVol.toDouble()).toFloat(), getDouble("$keyBase-pitch", defaultPitch.toDouble()).toFloat())
        } catch (e: Exception) {}
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getColor(key: String, fallback: Color): Color {
        val raw = getSettings()?.get(key) ?: return fallback
        return when (raw) {
            is String -> parseColor(raw) ?: fallback
            else -> fallback
        }
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseColor(input: String): Color? {
        val text = input.trim()
        return when {
            text.startsWith("#") && text.length == 7 -> {
                val r = text.substring(1, 3).toIntOrNull(16) ?: return null
                val g = text.substring(3, 5).toIntOrNull(16) ?: return null
                val b = text.substring(5, 7).toIntOrNull(16) ?: return null
                Color.fromRGB(r, g, b)
            }
            text.contains(",") -> {
                val parts = text.split(",").map { it.trim() }
                if (parts.size != 3) return null
                val r = parts[0].toIntOrNull() ?: return null
                val g = parts[1].toIntOrNull() ?: return null
                val b = parts[2].toIntOrNull() ?: return null
                Color.fromRGB(r, g, b)
            }
            else -> null
        }
    }
}
