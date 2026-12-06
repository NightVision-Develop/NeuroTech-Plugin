package com.nexwave.neuro.arrows.service

import com.nexwave.neuro.NeuroTech
import org.bukkit.plugin.Plugin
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

        val nightBosses = getNightBossesPlugin()
        if (nightBosses != null && nightBosses.isEnabled) {
            if (isNightBossesBoss(nightBosses, entity)) {
                return true
            }
        }

        if (!fallbackEnabled) return false

        if (entity.type in fallbackBossTypes) return true
        val tags = entity.scoreboardTags.map { it.lowercase() }
        if (tags.any { it in fallbackTagMatches }) return true
        return tags.any { tag -> fallbackTagPrefixes.any { prefix -> tag.startsWith(prefix) } }
    }

    private fun getNightBossesPlugin(): Plugin? =
        NeuroTech.instance.server.pluginManager.getPlugin("NightBosses")

    /**
     * Asks the optional NightBosses plugin whether [entity] is one of its active bosses.
     * NightBosses is accessed via reflection so NeuroTech has no compile-time dependency on it.
     */
    private fun isNightBossesBoss(nightBosses: Plugin, entity: LivingEntity): Boolean {
        return runCatching {
            val dungeonManager = call(nightBosses, "getDungeonManager")
            val bossManager = call(nightBosses, "getBossManager")
            val dungeons = call(dungeonManager, "getAllDungeons") as? Iterable<*> ?: return@runCatching false
            dungeons.any { dungeon ->
                val boss = call(bossManager, "getBoss", dungeon) ?: return@any false
                val bossEntity = call(boss, "getEntity") as? org.bukkit.entity.Entity ?: return@any false
                (call(boss, "isActive") as? Boolean ?: false) && bossEntity.uniqueId == entity.uniqueId
            }
        }.getOrDefault(false)
    }

    private fun call(target: Any?, name: String, vararg args: Any?): Any? {
        if (target == null) return null
        val method = target.javaClass.methods.firstOrNull { it.name == name && it.parameterCount == args.size }
            ?: return null
        return method.invoke(target, *args)
    }
}
