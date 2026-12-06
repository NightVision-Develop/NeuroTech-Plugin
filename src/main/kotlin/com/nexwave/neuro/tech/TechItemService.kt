package com.nexwave.neuro.tech

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.UniqueItemRegionGuard
import com.nexwave.neuro.items.ItemTextComponents
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.block.Block
import org.bukkit.block.BrewingStand
import org.bukkit.block.CreatureSpawner
import org.bukkit.block.Furnace
import org.bukkit.block.ShulkerBox
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.EntityType
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.BlockStateMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.io.File
import java.util.concurrent.ThreadLocalRandom
import kotlin.math.ceil
import kotlin.math.max

/**
 * Содержит логику, связанную с модулем технических предметов.
 */
data class TechBlockKey(val world: String, val x: Int, val y: Int, val z: Int) {
    companion object {

        /**
         * Инкапсулирует отдельный шаг сервисной логики модуля.
         */
        fun fromBlock(block: Block): TechBlockKey {
            return TechBlockKey(block.world.name, block.x, block.y, block.z)
        }
    }
}

/**
 * Содержит логику, связанную с модулем технических предметов.
 */
data class TechBlockRecord(val id: String, val mob: String? = null)

/**
 * Инкапсулирует сервисную логику модуля технических предметов.
 */
object TechItemService {
    const val ANVIL_PRESS = "anvil_press"
    const val BREWSTAND_HAB = "brewstand_hab"
    const val FURNACE_1 = "furnace_1lvl"
    const val FURNACE_2 = "furnace_2lvl"
    const val FURNACE_3 = "furnace_3lvl"
    const val FURNACE_4 = "furnace_4lvl"
    const val FURNACE_ULTRA = "furnace_ultra"
    const val PICKAXE_SPAWNER = "pickaxe_spawner"
    const val PICKAXE_SPAWNER_CORE = "pickaxe_spawner_core"
    const val PICKAXE_DECONSTRUCTOR = "pickaxe_deconstructor"
    const val SELECTOR = "selector"
    const val SELECTOR_FILTER = "selector_filtr"
    const val GIDRO_HELMET = "gidro_helmet"
    const val SPAWNER_UNIQ = "spawner_uniq"

    private const val EMPTY_MOB_MARKER = "__empty__"
    private const val WORLDGUARD_PLUGIN = "WorldGuard"
    private const val GLOBAL_REGION_ID = "__global__"

    private val placeableIds = setOf(
        ANVIL_PRESS,
        BREWSTAND_HAB,
        FURNACE_1,
        FURNACE_2,
        FURNACE_3,
        FURNACE_4,
        FURNACE_ULTRA,
        SELECTOR,
        SELECTOR_FILTER,
        SPAWNER_UNIQ
    )

    private val uniqueFurnaceIds = setOf(FURNACE_1, FURNACE_2, FURNACE_3, FURNACE_4, FURNACE_ULTRA)
    private val fatiguePickaxeIds = setOf(PICKAXE_SPAWNER, PICKAXE_SPAWNER_CORE)
    private val records = mutableMapOf<TechBlockKey, TechBlockRecord>()
    private val recordRegionIdsCache = mutableMapOf<TechBlockKey, Set<String>>()

    private var queuedSaveTaskId: Int? = null
    @Volatile
    private var saveInProgress = false
    @Volatile
    private var saveDirty = false
    private var worldGuardLookupFailedLogged = false

    /**
     * Перечитывает данные и синхронизирует внутреннее состояние.
     */
    fun reload() {
        queuedSaveTaskId?.let { Bukkit.getScheduler().cancelTask(it) }
        queuedSaveTaskId = null
        saveInProgress = false
        saveDirty = false
        records.clear()
        recordRegionIdsCache.clear()
        val cfg = YamlConfiguration()
        val file = storageFile()
        if (!file.exists()) return

        runCatching { cfg.load(file) }.onFailure {
            NeuroTech.instance.logger.warning("Failed to load tech_blocks.yml: ${it.message}")
            return
        }

        val section = cfg.getConfigurationSection("blocks") ?: return
        for (rawKey in section.getKeys(false)) {
            val parts = rawKey.split(";")
            if (parts.size != 4) continue
            val world = parts[0]
            val x = parts[1].toIntOrNull() ?: continue
            val y = parts[2].toIntOrNull() ?: continue
            val z = parts[3].toIntOrNull() ?: continue
            val id = section.getString("$rawKey.id")?.lowercase() ?: continue
            val mob = section.getString("$rawKey.mob")
            records[TechBlockKey(world, x, y, z)] = TechBlockRecord(id, mob)
        }
        cleanupStaleRecords()
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    fun shutdown() {
        queuedSaveTaskId?.let { Bukkit.getScheduler().cancelTask(it) }
        queuedSaveTaskId = null
        saveSync()
    }

    /**
     * Сохраняет текущее состояние для последующего использования.
     */
    fun save() {
        queueSave()
    }

    /**
     * Сохраняет текущее состояние для последующего использования.
     */
    private fun saveSync() {
        val file = storageFile()
        val snapshot = records.toMap()
        saveSnapshot(file, snapshot)
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    fun tick() {
        boostFurnacesAndBrewing()
        applyPassiveEquipmentEffects()
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isTechPlaceable(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        return placeableIds.contains(id.lowercase())
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isSpawnerPickaxe(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        return fatiguePickaxeIds.contains(id.lowercase())
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isUniqueFurnace(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        return uniqueFurnaceIds.contains(id.lowercase())
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getRecord(block: Block): TechBlockRecord? {
        return records[TechBlockKey.fromBlock(block)]
    }

    /**
     * Регистрирует объект или обработчик в инфраструктуре плагина.
     */
    fun registerBlock(block: Block, id: String, mob: String? = null) {
        val key = TechBlockKey.fromBlock(block)
        records[key] = TechBlockRecord(id.lowercase(), mob)
        recordRegionIdsCache.remove(key)
        queueSave()
    }

    /**
     * Удаляет объект или обработчик из текущей регистрации.
     */
    fun unregisterBlock(block: Block) {
        val key = TechBlockKey.fromBlock(block)
        records.remove(key)
        recordRegionIdsCache.remove(key)
        queueSave()
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isSpawnerMarkedEmpty(block: Block): Boolean {
        val rec = getRecord(block) ?: return false
        if (rec.id != SPAWNER_UNIQ) return false
        return rec.mob == EMPTY_MOB_MARKER
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    fun allowedMobsForSpawner(): List<String> {
        val fromCfg = getStringList(SPAWNER_UNIQ, "random-mobs")
            .mapNotNull { parseSpawnerMob(it) }
            .map { it.name.lowercase() }
            .distinct()
        if (fromCfg.isNotEmpty()) return fromCfg
        return listOf("cave_spider", "zoglin", "husk")
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    fun parseSpawnerMob(raw: String?): EntityType? {
        if (raw.isNullOrBlank()) return null
        val normalized = raw.trim().replace('-', '_').replace(' ', '_').uppercase()
        val alias = when (normalized) {
            "CADAVER", "CADAVR", "KADAVR", "КАДАВР", "КАДАВРОВ" -> "HUSK"
            else -> normalized
        }
        val type = runCatching { EntityType.valueOf(alias) }.getOrNull() ?: return null
        if (!type.isAlive) return null
        if (!type.isSpawnable) return null
        return type
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    fun prettyMob(type: EntityType): String {
        return NeuroTech.instance.ruConfig.getMobName(type)
    }

    /**
     * Создает и настраивает объект для дальнейшего использования.
     */
    fun createTechItem(id: String): ItemStack? {
        val custom = ItemManager.getItemById(id) ?: return null
        return ItemManager.createItemStack(custom)
    }

    /**
     * Создает и настраивает объект для дальнейшего использования.
     */
    fun createSpawnerItem(mob: EntityType?): ItemStack? {
        val item = createTechItem(SPAWNER_UNIQ) ?: return null
        val meta = item.itemMeta ?: return item
        if (mob != null) {
            meta.persistentDataContainer.set(Keys.TECH_SPAWNER_MOB, PersistentDataType.STRING, mob.name)
            meta.persistentDataContainer.set(Keys.TECH_SPAWNER_EMPTY, PersistentDataType.BYTE, 0.toByte())

            val filledName = getString(SPAWNER_UNIQ, "filled-name", "")
            if (filledName.isNotBlank()) {
                ItemTextComponents.setName(meta, filledName)
            }
            val lineTemplate = getString(SPAWNER_UNIQ, "filled-lore-line", "")
            if (lineTemplate.isNotBlank()) {
                ItemTextComponents.appendLore(
                    meta,
                    lineTemplate.replace("{mob}", prettyMob(mob))
                )
            }
        } else {
            meta.persistentDataContainer.remove(Keys.TECH_SPAWNER_MOB)
            meta.persistentDataContainer.set(Keys.TECH_SPAWNER_EMPTY, PersistentDataType.BYTE, 1.toByte())
        }
        item.itemMeta = meta
        return item
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    fun applyEmptySpawnerVisual(state: CreatureSpawner) {
        val previewMaterialName = getString(SPAWNER_UNIQ, "empty-preview-item", "BARRIER")
        val previewMaterial = Material.matchMaterial(previewMaterialName.uppercase())
            ?.takeIf { it.isItem && it != Material.AIR }
            ?: Material.BARRIER

        val fallbackMob = getStringList(SPAWNER_UNIQ, "random-mobs")
            .mapNotNull { parseSpawnerMob(it) }
            .firstOrNull()
            ?: EntityType.HUSK

        runCatching {
            state.setSpawnedItem(ItemStack(previewMaterial))
        }.onFailure {

            state.spawnedType = fallbackMob
        }
    }

    /**
     * Создает и настраивает объект для дальнейшего использования.
     */
    fun createSelectorDrop(id: String, contents: Array<ItemStack?>): ItemStack? {
        val item = createTechItem(id) ?: return null
        val meta = item.itemMeta as? BlockStateMeta ?: return item
        val state = meta.blockState as? ShulkerBox ?: return item
        state.inventory.clear()
        for (slot in contents.indices) {
            state.inventory.setItem(slot, contents[slot])
        }
        meta.blockState = state
        item.itemMeta = meta
        return item
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    fun extractSpawnerMob(item: ItemStack?): EntityType? {
        val meta = item?.itemMeta ?: return null
        val raw = meta.persistentDataContainer.get(Keys.TECH_SPAWNER_MOB, PersistentDataType.STRING) ?: return null
        return parseSpawnerMob(raw)
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    fun resolveSpawnerPlacement(item: ItemStack): EntityType? {
        val forced = extractSpawnerMob(item)
        if (forced != null) return forced

        val chance = getDouble(SPAWNER_UNIQ, "random-fill-chance", 0.01).coerceIn(0.0, 1.0)
        if (ThreadLocalRandom.current().nextDouble() > chance) return null

        val candidates = getStringList(SPAWNER_UNIQ, "random-mobs")
            .mapNotNull { parseSpawnerMob(it) }
            .distinct()

        val pool = if (candidates.isNotEmpty()) candidates else listOf(EntityType.CAVE_SPIDER, EntityType.ZOGLIN, EntityType.HUSK)
        return pool.random()
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    fun checkPlacementLimit(location: Location, id: String): Int? {
        val normalized = id.lowercase()
        if (normalized in uniqueFurnaceIds) {
            val limit = getInt(FURNACE_ULTRA, "furnace-group-limit", 4).coerceAtLeast(0)
            if (limit > 0) {
                val count = countInSameRegion(location) { it.id in uniqueFurnaceIds }
                if (count >= limit) return limit
            }
            return null
        }

        val perRegion = getInt(normalized, "limit-per-region", 0).coerceAtLeast(0)
        if (perRegion <= 0) return null
        val count = countInSameRegion(location) { it.id == normalized }
        if (count >= perRegion) return perRegion
        return null
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getDouble(id: String, key: String, default: Double): Double {
        val value = ItemManager.getItemById(id)?.extraSettings?.get(key)
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull() ?: default
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getInt(id: String, key: String, default: Int): Int {
        val value = ItemManager.getItemById(id)?.extraSettings?.get(key)
        return when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull() ?: default
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getBoolean(id: String, key: String, default: Boolean): Boolean {
        val value = ItemManager.getItemById(id)?.extraSettings?.get(key)
        return when (value) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            is String -> value.equals("true", true) || value == "1"
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getString(id: String, key: String, default: String): String {
        val value = ItemManager.getItemById(id)?.extraSettings?.get(key)
        return (value as? String) ?: default
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getStringList(id: String, key: String): List<String> {
        val value = ItemManager.getItemById(id)?.extraSettings?.get(key) ?: return emptyList()
        return when (value) {
            is List<*> -> value.filterIsInstance<String>()
            is String -> if (value.isNotBlank()) listOf(value) else emptyList()
            else -> emptyList()
        }
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isAllowPlace(id: String): Boolean {
        val value = ItemManager.getItemById(id)?.extraSettings?.get("allow-place")
        return when (value) {
            is Boolean -> value
            is Number -> value.toInt() != 0
            is String -> value.equals("true", true) || value == "1"
            else -> false
        }
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun storageFile(): File {
        return File(NeuroTech.instance.dataFolder, "tech_blocks.yml")
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun cleanupStaleRecords() {
        val it = records.iterator()
        while (it.hasNext()) {
            val (key, record) = it.next()
            val world = Bukkit.getWorld(key.world)
            if (world == null) {
                it.remove()
                recordRegionIdsCache.remove(key)
                continue
            }
            val type = world.getBlockAt(key.x, key.y, key.z).type
            val expected = expectedMaterial(record.id)
            if (expected != null && type != expected) {
                it.remove()
                recordRegionIdsCache.remove(key)
            }
        }
        queueSave()
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun expectedMaterial(id: String): Material? {
        return ItemManager.getItemById(id)?.material
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun countInSameRegion(location: Location, predicate: (TechBlockRecord) -> Boolean): Int {
        val world = location.world ?: return 0
        val targetWorld = world.name
        if (isWorldGuardEnabled()) {
            val targetRegions = resolveWorldGuardRegionIds(location)
            if (targetRegions != null) {
                if (targetRegions.isEmpty()) return 0
                var count = 0
                for ((blockKey, record) in records) {
                    if (!predicate(record)) continue
                    if (blockKey.world != targetWorld) continue
                    val blockRegions = recordRegionIdsCache.getOrPut(blockKey) {
                        resolveWorldGuardRegionIds(blockKey.world, blockKey.x, blockKey.y, blockKey.z) ?: emptySet()
                    }
                    if (blockRegions.isNotEmpty() && blockRegions.any(targetRegions::contains)) {
                        count++
                    }
                }
                return count
            }
        }

        val fallbackKey = regionKey(targetWorld, location.blockX, location.blockZ)
        var fallbackCount = 0
        for ((blockKey, record) in records) {
            if (!predicate(record)) continue
            if (regionKey(blockKey.world, blockKey.x, blockKey.z) == fallbackKey) {
                fallbackCount++
            }
        }
        return fallbackCount
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun regionKey(world: String, x: Int, z: Int): String {

        val chunkX = x shr 4
        val chunkZ = z shr 4
        return "$world:$chunkX:$chunkZ"
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isWorldGuardEnabled(): Boolean {
        val plugin = Bukkit.getPluginManager().getPlugin(WORLDGUARD_PLUGIN) ?: return false
        return plugin.isEnabled
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveWorldGuardRegionIds(location: Location): Set<String>? {
        val world = location.world ?: return emptySet()
        return resolveWorldGuardRegionIds(world.name, location.blockX, location.blockY, location.blockZ)
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveWorldGuardRegionIds(worldName: String, x: Int, y: Int, z: Int): Set<String>? {
        if (!isWorldGuardEnabled()) return null
        val world = Bukkit.getWorld(worldName) ?: return emptySet()

        return runCatching {
            val worldGuardClass = Class.forName("com.sk89q.worldguard.WorldGuard")
            val worldGuard = worldGuardClass.getMethod("getInstance").invoke(null)
            val platform = worldGuardClass.getMethod("getPlatform").invoke(worldGuard)
            val regionContainer = platform.javaClass.getMethod("getRegionContainer").invoke(platform)

            val bukkitAdapterClass = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter")
            val worldEditWorld = bukkitAdapterClass
                .getMethod("adapt", org.bukkit.World::class.java)
                .invoke(null, world)
            val worldEditWorldClass = Class.forName("com.sk89q.worldedit.world.World")

            val regionManager = regionContainer.javaClass
                .getMethod("get", worldEditWorldClass)
                .invoke(regionContainer, worldEditWorld)
                ?: return@runCatching emptySet<String>()

            val blockVectorClass = Class.forName("com.sk89q.worldedit.math.BlockVector3")
            val blockVector = blockVectorClass
                .getMethod("at", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .invoke(null, x, y, z)

            val applicable = regionManager.javaClass
                .getMethod("getApplicableRegions", blockVectorClass)
                .invoke(regionManager, blockVector) as? Iterable<*>
                ?: return@runCatching emptySet<String>()

            val ids = mutableSetOf<String>()
            for (region in applicable) {
                val id = region?.javaClass?.getMethod("getId")?.invoke(region) as? String ?: continue
                val normalized = id.lowercase()
                if (normalized == GLOBAL_REGION_ID) continue
                ids += normalized
            }
            ids
        }.onFailure {
            if (!worldGuardLookupFailedLogged) {
                NeuroTech.instance.logger.warning("WorldGuard region resolve failed, falling back to chunk limits: ${it.message}")
                worldGuardLookupFailedLogged = true
            }
        }.getOrNull()
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun queueSave() {
        saveDirty = true
        if (saveInProgress || queuedSaveTaskId != null) return

        queuedSaveTaskId = Bukkit.getScheduler().runTaskLater(NeuroTech.instance, Runnable {
            queuedSaveTaskId = null
            flushSaveAsync()
        }, 20L).taskId
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun flushSaveAsync() {
        if (!saveDirty || saveInProgress) return
        val snapshot = records.toMap()
        saveDirty = false
        saveInProgress = true
        val file = storageFile()

        Bukkit.getScheduler().runTaskAsynchronously(NeuroTech.instance, Runnable {
            saveSnapshot(file, snapshot)
            runCatching {
                Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                    saveInProgress = false
                    if (saveDirty) {
                        queueSave()
                    }
                })
            }.onFailure {
                saveInProgress = false
            }
        })
    }

    /**
     * Сохраняет текущее состояние для последующего использования.
     */
    private fun saveSnapshot(file: File, snapshot: Map<TechBlockKey, TechBlockRecord>) {
        val cfg = YamlConfiguration()
        for ((key, value) in snapshot) {
            val raw = "${key.world};${key.x};${key.y};${key.z}"
            cfg.set("blocks.$raw.id", value.id)
            cfg.set("blocks.$raw.mob", value.mob)
        }
        runCatching {
            file.parentFile.mkdirs()
            cfg.save(file)
        }.onFailure {
            NeuroTech.instance.logger.warning("Failed to save tech_blocks.yml: ${it.message}")
        }
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun boostFurnacesAndBrewing() {
        val snapshot = records.entries.toList()
        for ((key, record) in snapshot) {
            val world = Bukkit.getWorld(key.world) ?: continue
            val block = world.getBlockAt(key.x, key.y, key.z)
            when (record.id) {
                BREWSTAND_HAB -> boostBrewingStand(block, record.id)
                FURNACE_1, FURNACE_2, FURNACE_3, FURNACE_4, FURNACE_ULTRA -> boostFurnace(block, record.id)
            }
        }
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun boostFurnace(block: Block, id: String) {
        val state = block.state as? Furnace ?: return
        val speed = getDouble(id, "speed-multiplier", 1.0)
        if (speed <= 1.0) return
        val cookTime = state.cookTime.toInt()
        if (cookTime <= 0) return
        val extra = ceil(speed - 1.0).toInt().coerceAtLeast(1)
        val total = state.cookTimeTotal.coerceAtLeast(1)
        val boosted = (cookTime + extra).coerceAtMost(total)
        if (boosted == cookTime) return
        state.cookTime = boosted.toShort()
        state.update(true, false)
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    private fun boostBrewingStand(block: Block, id: String) {
        val state = block.state as? BrewingStand ?: return
        val speed = getDouble(id, "speed-multiplier", 1.0)
        if (speed <= 1.0) return
        val current = state.brewingTime
        if (current <= 1) return
        val extra = ceil(speed - 1.0).toInt().coerceAtLeast(1)
        val boosted = max(1, current - extra)
        if (boosted == current) return
        state.brewingTime = boosted
        state.update(true, false)
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyPassiveEquipmentEffects() {
        val fatigueAmplifier = getInt(PICKAXE_SPAWNER, "fatigue-amplifier", 1).coerceAtLeast(0)
        val fatigueDuration = getInt(PICKAXE_SPAWNER, "fatigue-duration-ticks", 60).coerceAtLeast(20)
        val graceAmplifier = getInt(GIDRO_HELMET, "dolphins-grace-amplifier", 0).coerceAtLeast(0)
        val graceDuration = getInt(GIDRO_HELMET, "dolphins-grace-duration-ticks", 60).coerceAtLeast(20)

        for (player in Bukkit.getOnlinePlayers()) {
            val mainItem = player.inventory.itemInMainHand
            val offItem = player.inventory.itemInOffHand
            val mainId = if (UniqueItemRegionGuard.isUseBlocked(player, mainItem)) null else getCustomId(mainItem)
            val offId = if (UniqueItemRegionGuard.isUseBlocked(player, offItem)) null else getCustomId(offItem)
            if (mainId in fatiguePickaxeIds || offId in fatiguePickaxeIds) {
                player.addPotionEffect(
                    PotionEffect(PotionEffectType.SLOW_DIGGING, fatigueDuration, fatigueAmplifier, true, false, false)
                )
            }

            val helmet = player.inventory.helmet
            val helmetId = if (UniqueItemRegionGuard.isUseBlocked(player, helmet)) null else getCustomId(helmet)
            if (helmetId == GIDRO_HELMET) {
                player.addPotionEffect(
                    PotionEffect(PotionEffectType.DOLPHINS_GRACE, graceDuration, graceAmplifier, true, false, false)
                )
            }
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    fun getCustomId(item: ItemStack?): String? {
        if (item == null || item.type == Material.AIR) return null
        val meta = item.itemMeta ?: return null
        return meta.persistentDataContainer.get(Keys.CUSTOM_ITEM_ID, PersistentDataType.STRING)
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    fun markSpawnerRecord(block: Block, mob: EntityType?) {
        if (mob == null) {
            registerBlock(block, SPAWNER_UNIQ, EMPTY_MOB_MARKER)
        } else {
            registerBlock(block, SPAWNER_UNIQ, mob.name)
        }
    }

    /**
     * Инкапсулирует отдельный шаг сервисной логики модуля.
     */
    fun mobFromRecord(record: TechBlockRecord): EntityType? {
        if (record.mob.isNullOrBlank()) return null
        if (record.mob == EMPTY_MOB_MARKER) return null
        return parseSpawnerMob(record.mob)
    }
}
