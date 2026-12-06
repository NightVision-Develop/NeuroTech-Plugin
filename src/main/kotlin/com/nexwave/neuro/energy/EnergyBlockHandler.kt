package com.nexwave.neuro.energy

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.utils.ParticleUtils
import org.bukkit.Color
import org.bukkit.Location
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.scheduler.BukkitRunnable

abstract class EnergyBlockHandler(val id: String) {

    abstract val auraColor: Color

    open fun onDoubleShift(player: Player) {}

    open fun onPassive(player: Player, event: Event) {}

    open fun onTick(player: Player) {
    }

    protected fun getSettings(): Map<String, Any>? = ItemManager.getItemById(id)?.extraSettings

    protected fun getDouble(key: String, default: Double): Double {
        val value = getSettings()?.get(key)
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull() ?: default
            else -> default
        }
    }

    protected fun getInt(key: String, default: Int): Int {
        val value = getSettings()?.get(key)
        return when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull() ?: default
            else -> default
        }
    }

    protected fun getBoolean(key: String, default: Boolean): Boolean {
        return (getSettings()?.get(key) as? Boolean) ?: default
    }

    protected fun getString(key: String, default: String): String {
        return (getSettings()?.get(key) as? String) ?: default
    }

    @Suppress("UNCHECKED_CAST")
    protected fun getStringList(key: String): List<String> {
        val value = getSettings()?.get(key) ?: return emptyList()
        return when (value) {
            is List<*> -> value.filterIsInstance<String>()
            is String -> if (value.isNotBlank()) listOf(value) else emptyList()
            else -> emptyList()
        }
    }

    /**
     * Parses "EFFECT_NAME:amplifier" → PotionEffect with given duration ticks.
     * Amplifier is 0-based (0 = level I).
     */
    protected fun parsePotionEffect(entry: String, durationTicks: Int): PotionEffect? {
        val trimmed = entry.trim()
        if (trimmed.isEmpty()) return null
        val colonIdx = trimmed.lastIndexOf(':')
        val typeName: String
        val amplifier: Int
        if (colonIdx > 0 && colonIdx < trimmed.length - 1) {
            typeName = trimmed.substring(0, colonIdx).trim()
            amplifier = trimmed.substring(colonIdx + 1).trim().toIntOrNull() ?: 0
        } else {
            typeName = trimmed
            amplifier = 0
        }
        val type = PotionEffectType.getByName(typeName.uppercase()) ?: return null
        return PotionEffect(type, durationTicks, amplifier)
    }

    protected fun spawnParticleAt(
        location: Location,
        keyBase: String,
        defaultParticle: String,
        defaultCount: Int = 1,
        defaultOffset: Double = 0.0,
        defaultExtra: Double = 0.0,
        defaultColor: Color? = null,
        defaultSize: Float = 1f
    ) {
        ParticleUtils.spawnFromSettings(
            location,
            getSettings(),
            keyBase,
            defaultParticle,
            defaultCount,
            defaultOffset,
            defaultExtra,
            defaultColor,
            defaultSize
        )
    }

    protected fun drawAura(player: Player) {
        val durationTicks = getInt("aura-duration-ticks", 20).coerceAtLeast(1)
        val periodTicks = getInt("aura-period-ticks", 2).coerceAtLeast(1)
        object : BukkitRunnable() {
            var elapsed = 0
            override fun run() {
                if (!player.isOnline || elapsed > durationTicks) {
                    cancel()
                    return
                }
                drawAuraRing(player)
                elapsed += periodTicks
            }
        }.runTaskTimer(NeuroTech.instance, 0L, periodTicks.toLong())
    }

    private fun drawAuraRing(player: Player) {
        val step = getInt("aura-particle-step", 30)
        val radius = getDouble("aura-particle-radius", 0.5)
        val loc = player.location.add(0.0, 2.2, 0.0)
        for (i in 0 until 360 step step) {
            val rad = Math.toRadians(i.toDouble())
            val x = radius * Math.cos(rad)
            val z = radius * Math.sin(rad)
            spawnParticleAt(
                loc.clone().add(x, 0.0, z),
                "aura-particle",
                "REDSTONE",
                1,
                0.0,
                0.0,
                auraColor,
                1f
            )
        }
    }
}
