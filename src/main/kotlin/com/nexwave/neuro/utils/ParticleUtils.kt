package com.nexwave.neuro.utils

import org.bukkit.Color
import org.bukkit.Location
import org.bukkit.Particle
import kotlin.math.max
import kotlin.random.Random

object ParticleUtils {

    fun spawnFromSettings(
        location: Location,
        settings: Map<String, Any>?,
        keyBase: String,
        defaultParticle: String,
        defaultCount: Int = 1,
        defaultOffset: Double = 0.0,
        defaultExtra: Double = 0.0,
        defaultColor: Color? = null,
        defaultSize: Float = 1f
    ) {
        if (settings == null) return
        val hasKey = settings.containsKey(keyBase) || settings.containsKey("$keyBase-enabled")
        if (!hasKey) return

        val enabled = (settings["$keyBase-enabled"] as? Boolean) ?: true
        if (!enabled) return

        val chance = getDouble(settings, "$keyBase-chance", 1.0)
        if (chance < 1.0 && Random.nextDouble() > max(0.0, chance)) return

        val particleName = getString(settings, keyBase, defaultParticle)
        if (particleName.equals("none", true) || particleName.equals("false", true)) return

        val particle = runCatching { Particle.valueOf(particleName.uppercase()) }.getOrNull() ?: return
        val count = getInt(settings, "$keyBase-count", defaultCount)
        val offset = getDouble(settings, "$keyBase-offset", defaultOffset)
        val offsetX = getDouble(settings, "$keyBase-offset-x", offset)
        val offsetY = getDouble(settings, "$keyBase-offset-y", offset)
        val offsetZ = getDouble(settings, "$keyBase-offset-z", offset)
        val extra = getDouble(settings, "$keyBase-extra", defaultExtra)

        val world = location.world ?: return
        if (particle == Particle.REDSTONE) {
            val color = getColor(settings, "$keyBase-color", defaultColor ?: Color.WHITE)
            val size = getDouble(settings, "$keyBase-size", defaultSize.toDouble()).toFloat()
            val options = Particle.DustOptions(color, size)
            world.spawnParticle(Particle.REDSTONE, location, count, offsetX, offsetY, offsetZ, 0.0, options)
        } else {
            world.spawnParticle(particle, location, count, offsetX, offsetY, offsetZ, extra)
        }
    }

    private fun getString(settings: Map<String, Any>, key: String, default: String): String {
        return settings[key] as? String ?: default
    }

    private fun getInt(settings: Map<String, Any>, key: String, default: Int): Int {
        val value = settings[key]
        return when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull() ?: default
            else -> default
        }
    }

    private fun getDouble(settings: Map<String, Any>, key: String, default: Double): Double {
        val value = settings[key]
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull() ?: default
            else -> default
        }
    }

    private fun getColor(settings: Map<String, Any>, key: String, defaultColor: Color): Color {
        val value = settings[key] ?: return defaultColor
        if (value is String) {
            val trimmed = value.trim()
            if (trimmed.startsWith("#") && trimmed.length == 7) {
                return runCatching {
                    val rgb = Integer.parseInt(trimmed.substring(1), 16)
                    Color.fromRGB(rgb)
                }.getOrDefault(defaultColor)
            }
            val parts = trimmed.split(',')
            if (parts.size == 3) {
                val r = parts[0].trim().toIntOrNull()
                val g = parts[1].trim().toIntOrNull()
                val b = parts[2].trim().toIntOrNull()
                if (r != null && g != null && b != null) {
                    return Color.fromRGB(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
                }
            }
        }
        if (value is Number) {
            return Color.fromRGB(value.toInt())
        }
        return defaultColor
    }
}