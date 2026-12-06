package com.nexwave.neuro.arrows.service

import com.nexwave.neuro.NeuroTech
import org.bukkit.entity.EntityType
import org.bukkit.entity.LivingEntity

/**
 * Инкапсулирует сервисную логику модуля стрел.
 */
object BossGuardService {
    private var enabled = true
    private var fallbackEnabled = false
    private var fallbackBossTypes: Set<EntityType> = setOf(
        EntityType.ENDER_DRAGON,
        EntityType.WITHER,
        EntityType.ELDER_GUARDIAN
    )
    private var fallbackTagMatches: Set<String> = setOf("boss")
    private var fallbackTagPrefixes: Set<String> = setOf("boss:", "boss_")

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    fun reload() {
        val cfg = NeuroTech.instance.arrowsConfig.config
        enabled = cfg.getBoolean("boss-guard.enabled", true)
        fallbackEnabled = cfg.getBoolean("boss-guard.fallback-enabled", false)

        val typeNames = cfg.getStringList("boss-guard.types")
        if (typeNames.isNotEmpty()) {
            fallbackBossTypes = typeNames
                .mapNotNull { name -> runCatching { EntityType.valueOf(name.uppercase()) }.getOrNull() }
                .toSet()
        }

        val exactTags = cfg.getStringList("boss-guard.tags")
        if (exactTags.isNotEmpty()) {
            fallbackTagMatches = exactTags.map { it.lowercase() }.toSet()
        }

        val prefixes = cfg.getStringList("boss-guard.tag-prefixes")
        if (prefixes.isNotEmpty()) {
            fallbackTagPrefixes = prefixes.map { it.lowercase() }.toSet()
        }
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isBoss(entity: LivingEntity): Boolean {
        if (!enabled) return false

        if (!fallbackEnabled) return false

        if (entity.type in fallbackBossTypes) return true
        val tags = entity.scoreboardTags.map { it.lowercase() }
        if (tags.any { it in fallbackTagMatches }) return true
        return tags.any { tag -> fallbackTagPrefixes.any { prefix -> tag.startsWith(prefix) } }
    }
}
