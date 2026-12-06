package com.nexwave.neuro.pvp.state

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.enchantments.RegionProtectionService
import com.nexwave.neuro.pvp.service.PvpItemsService
import com.nexwave.neuro.pvp.api.PvpItemType
import org.bukkit.block.Block
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.block.TileState
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.entity.EntityToggleGlideEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerTeleportEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.util.Vector
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

/**
 * Содержит логику, связанную с модулем PvP-предметов.
 */
private data class BlockKey(
    val worldUid: UUID,
    val x: Int,
    val y: Int,
    val z: Int
)

/**
 * Содержит логику, связанную с модулем PvP-предметов.
 */
private data class VortexState(
    val center: Location,
    val startMs: Long,
    val ownerUuid: UUID,
    val isBlock: Boolean,      
    val blockKey: BlockKey?,
    val durationMs: Long,
    val radius: Double
)

/**
 * Координирует состояние и операции, связанные с модулем PvP-предметов.
 */
object GraviFunnelManager : Listener {

    private val activeVortexes = mutableListOf<VortexState>()
    private var tickCounter = 0L

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun activate(center: Location, owner: Player, plugin: JavaPlugin, isBlock: Boolean) {
        val durationSec = PvpItemsService.getDouble(PvpItemType.GRAVI_FUNNEL, "duration-seconds", 20.0)
        val radius = PvpItemsService.getDouble(PvpItemType.GRAVI_FUNNEL, "radius", 10.0)
        val placedBlockKey: BlockKey? = if (isBlock) center.toGraviBlockKey() else null
        activeVortexes.add(
            VortexState(
                center = center.clone(),
                startMs = System.currentTimeMillis(),
                ownerUuid = owner.uniqueId,
                isBlock = isBlock,
                blockKey = placedBlockKey,
                durationMs = (durationSec * 1000).toLong(),
                radius = radius
            )
        )

        center.world?.playSound(center, Sound.BLOCK_CONDUIT_ACTIVATE, 1.5f, 0.6f)
        center.world?.playSound(center, Sound.ITEM_TOTEM_USE, 0.8f, 0.3f)
        owner.sendMessage(
            NeuroTech.instance.messagesConfig.getMessage(
                "pvp.gravi_funnel.activated",
                mapOf("time" to durationSec.toInt().toString())
            )
        )
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun cleanup(uuid: UUID) {
        activeVortexes.removeIf { it.ownerUuid == uuid }
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun markPlacedBlock(block: Block) {
        val state = block.state as? TileState ?: return
        state.persistentDataContainer.set(
            Keys.GRAVI_FUNNEL_BLOCK_ID,
            PersistentDataType.STRING,
            PvpItemType.GRAVI_FUNNEL.itemId
        )
        state.update(true, false)
    }

    /**
     * Ищет подходящий объект по доступному контексту.
     */
    private fun findPlacedVortex(block: Block): VortexState? {
        val placedBlockKey = block.toGraviBlockKey()
        return activeVortexes.firstOrNull { vortex ->
            if (!vortex.isBlock) return@firstOrNull false
            vortex.blockKey == placedBlockKey || vortex.center.toGraviBlockKey() == placedBlockKey
        }
    }

    /**
     * Проверяет наличие состояния или свойства, важного для текущей логики.
     */
    private fun hasPlacedBlockMarker(block: Block): Boolean {
        val state = block.state as? TileState ?: return false
        val marker = state.persistentDataContainer.get(Keys.GRAVI_FUNNEL_BLOCK_ID, PersistentDataType.STRING)
        return marker == PvpItemType.GRAVI_FUNNEL.itemId
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun clearPlacedBlockMarker(block: Block) {
        val state = block.state as? TileState ?: return
        state.persistentDataContainer.remove(Keys.GRAVI_FUNNEL_BLOCK_ID)
        state.update(true, false)
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    fun tick() {
        tickCounter++
        val now = System.currentTimeMillis()
        val toRemove = mutableListOf<VortexState>()

        for (vortex in activeVortexes) {
            val elapsed = now - vortex.startMs
            val world = vortex.center.world ?: continue

            if (elapsed >= vortex.durationMs) {

                triggerFinalExplosion(vortex)
                if (vortex.isBlock) {
                    clearPlacedBlockMarker(vortex.center.block)
                    vortex.center.block.type = Material.AIR
                }
                toRemove.add(vortex)
                continue
            }

            pullPlayersAndParticles(vortex, now)
        }
        activeVortexes.removeAll(toRemove)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    fun isInVortex(player: Player): Boolean {
        return activeVortexes.any { vortex ->
            player.world == vortex.center.world &&
                    player.location.distance(vortex.center) <= vortex.radius
        }
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun pullPlayersAndParticles(vortex: VortexState, nowMs: Long) {
        val world = vortex.center.world ?: return
        val pullStrength = PvpItemsService.getDouble(PvpItemType.GRAVI_FUNNEL, "pull-strength", 0.25)
        val spinStrength = PvpItemsService.getDouble(PvpItemType.GRAVI_FUNNEL, "spin-strength", 0.18)
        val upStrength   = PvpItemsService.getDouble(PvpItemType.GRAVI_FUNNEL, "up-strength", 0.04)
        val ringParticles = PvpItemsService.getInt(PvpItemType.GRAVI_FUNNEL, "visual-ring-particles", 14).coerceAtLeast(0)
        val coreParticles = PvpItemsService.getInt(PvpItemType.GRAVI_FUNNEL, "visual-core-particles", 8).coerceAtLeast(0)
        val playerParticles = PvpItemsService.getInt(PvpItemType.GRAVI_FUNNEL, "visual-player-particles", 4).coerceAtLeast(0)
        val playerLayers = PvpItemsService.getInt(PvpItemType.GRAVI_FUNNEL, "visual-player-layers", playerParticles)
            .coerceIn(2, 8)
        val playerRadius = PvpItemsService.getDouble(PvpItemType.GRAVI_FUNNEL, "visual-player-radius", 0.26)
            .coerceIn(0.12, 0.65)
        val playerParticle = resolveSimpleParticle("visual-player-particle", Particle.PORTAL)
        val playerAccentParticle = resolveOptionalSimpleParticle("visual-player-accent-particle", Particle.ENCHANTMENT_TABLE)
        val visualTickStep = PvpItemsService.getInt(PvpItemType.GRAVI_FUNNEL, "visual-tick-step", 1).coerceAtLeast(1)
        val shouldRenderVisuals = tickCounter % visualTickStep.toLong() == 0L
        val pulledPlayers = mutableListOf<Player>()
        val radiusSquared = vortex.radius * vortex.radius

        world.players.forEach { player ->

            if (player.uniqueId == vortex.ownerUuid) return@forEach

            val playerLocation = player.location
            val distSquared = playerLocation.distanceSquared(vortex.center)
            if (distSquared > radiusSquared || distSquared < 0.25) return@forEach

            val toCenter = vortex.center.clone().subtract(playerLocation).toVector()
            val normalized = toCenter.clone().normalize()
            val up = Vector(0.0, 1.0, 0.0)
            val tangent = up.crossProduct(normalized).normalize().multiply(spinStrength)
            val pull = normalized.multiply(pullStrength)
            val upward = Vector(0.0, upStrength, 0.0)

            val velocity = pull.add(tangent).add(upward)

            player.velocity = player.velocity.multiply(0.4).add(velocity)
            pulledPlayers += player
        }

        if (!shouldRenderVisuals) {
            return
        }

        val elapsed = (nowMs - vortex.startMs).toDouble()
        val angle = (elapsed / 450.0) * 2 * Math.PI
        val ringRadius = (vortex.radius * 0.72).coerceAtLeast(2.0)
        repeat(ringParticles) { index ->
            val ratio = index / ringParticles.toDouble().coerceAtLeast(1.0)
            val pointAngle = angle + ratio * 2 * Math.PI
            val x = cos(pointAngle) * ringRadius
            val z = sin(pointAngle) * ringRadius
            val y = 0.2 + sin(pointAngle * 2.0) * 0.18
            world.spawnParticle(
                Particle.PORTAL,
                vortex.center.clone().add(x, y, z),
                2,
                0.05,
                0.08,
                0.05,
                0.02
            )
        }

        repeat(coreParticles) { index ->
            val progress = index / coreParticles.toDouble().coerceAtLeast(1.0)
            val spiralAngle = angle * 1.8 + progress * 4.5 * Math.PI
            val spiralRadius = 0.45 + progress * (vortex.radius * 0.16)
            val y = 0.25 + progress * 3.4
            world.spawnParticle(
                Particle.ENCHANTMENT_TABLE,
                vortex.center.clone().add(cos(spiralAngle) * spiralRadius, y, sin(spiralAngle) * spiralRadius),
                1,
                0.0,
                0.0,
                0.0,
                0.0
            )
        }

        val flowSteps = (coreParticles / 2).coerceAtLeast(3)
        repeat(flowSteps) { index ->
            val progress = index / flowSteps.toDouble().coerceAtLeast(1.0)
            val flowAngle = angle + progress * 2 * Math.PI
            val flowRadius = 0.12 + progress * 0.25
            world.spawnParticle(
                Particle.CLOUD,
                vortex.center.clone().add(cos(flowAngle) * flowRadius, 0.4 + progress * 3.2, sin(flowAngle) * flowRadius),
                1,
                0.04,
                0.02,
                0.04,
                0.01
            )
        }

        if (playerParticles > 0) {
            pulledPlayers.forEach { player ->
                renderPulledPlayerEffect(
                    player = player,
                    angle = angle,
                    layers = playerLayers,
                    baseRadius = playerRadius,
                    bodyParticle = playerParticle,
                    accentParticle = playerAccentParticle
                )
            }
        }

        if (tickCounter % maxOf(2L, visualTickStep.toLong() * 2L) == 0L) {
            world.playSound(vortex.center, Sound.BLOCK_CONDUIT_AMBIENT, 0.5f, 0.7f)
        }
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun renderPulledPlayerEffect(
        player: Player,
        angle: Double,
        layers: Int,
        baseRadius: Double,
        bodyParticle: Particle,
        accentParticle: Particle?
    ) {
        val world = player.world
        val location = player.location
        val baseX = location.x
        val baseY = location.y
        val baseZ = location.z
        val bodyHeight = if (player.isSneaking) 1.15 else 1.55
        val layerCount = layers.coerceIn(2, 8)

        repeat(layerCount) { index ->
            val progress = if (layerCount == 1) 0.5 else index / (layerCount - 1).toDouble()
            val y = baseY + 0.15 + progress * bodyHeight
            val pulse = sin(angle * 1.9 + progress * Math.PI) * 0.035
            val radius = (baseRadius + pulse).coerceAtLeast(0.08)
            val twist = angle * 2.8 + progress * 2.5 * Math.PI

            world.spawnParticle(
                bodyParticle,
                baseX + cos(twist) * radius,
                y,
                baseZ + sin(twist) * radius,
                1,
                0.0,
                0.0,
                0.0,
                0.02
            )
            world.spawnParticle(
                bodyParticle,
                baseX + cos(twist + Math.PI) * radius,
                y,
                baseZ + sin(twist + Math.PI) * radius,
                1,
                0.0,
                0.0,
                0.0,
                0.02
            )
        }

        val torsoY = baseY + if (player.isSneaking) 0.78 else 0.96
        val torsoAngle = angle * 3.1
        accentParticle?.let { particle ->
            world.spawnParticle(
                particle,
                baseX + cos(torsoAngle) * (baseRadius * 0.55),
                torsoY,
                baseZ + sin(torsoAngle) * (baseRadius * 0.55),
                1,
                0.0,
                0.0,
                0.0,
                0.0
            )
        }
        world.spawnParticle(
            Particle.CLOUD,
            baseX,
            torsoY,
            baseZ,
            1,
            0.08,
            0.22,
            0.08,
            0.0
        )
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveSimpleParticle(path: String, default: Particle): Particle {
        val configured = PvpItemsService.getString(PvpItemType.GRAVI_FUNNEL, path, default.name).trim()
        val particle = runCatching { Particle.valueOf(configured.uppercase()) }.getOrNull() ?: return default
        return if (particle.dataType == java.lang.Void::class.java) particle else default
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveOptionalSimpleParticle(path: String, default: Particle): Particle? {
        val configured = PvpItemsService.getString(PvpItemType.GRAVI_FUNNEL, path, default.name).trim()
        if (configured.equals("NONE", ignoreCase = true)) {
            return null
        }

        val particle = runCatching { Particle.valueOf(configured.uppercase()) }.getOrNull() ?: return default
        return if (particle.dataType == java.lang.Void::class.java) particle else default
    }

    /**
     * Инкапсулирует отдельный шаг управления состоянием модуля.
     */
    private fun triggerFinalExplosion(vortex: VortexState) {
        val world = vortex.center.world ?: return
        if (RegionProtectionService.isExplosionBlocked(vortex.center)) return
        val explosionRadius = PvpItemsService.getDouble(PvpItemType.GRAVI_FUNNEL, "explosion-radius", 3.0)
        val explosionDamage = PvpItemsService.getDouble(PvpItemType.GRAVI_FUNNEL, "explosion-damage", 10.0)
        val knockbackForce = PvpItemsService.getDouble(PvpItemType.GRAVI_FUNNEL, "explosion-knockback", 1.5)

        world.spawnParticle(Particle.EXPLOSION_HUGE, vortex.center, 5, 1.0, 1.0, 1.0, 0.0)
        world.spawnParticle(Particle.FLAME, vortex.center, 40, 1.5, 1.5, 1.5, 0.1)
        world.playSound(vortex.center, Sound.ENTITY_GENERIC_EXPLODE, 2.0f, 0.7f)
        world.playSound(vortex.center, Sound.BLOCK_CONDUIT_DEACTIVATE, 1.5f, 0.5f)

        world.players.forEach { player ->
            val dist = player.location.distance(vortex.center)
            if (dist > explosionRadius) return@forEach
            if (RegionProtectionService.isExplosionBlocked(player.location)) return@forEach

            player.damage(explosionDamage)

            val away = player.location.clone().subtract(vortex.center).toVector()
            if (away.lengthSquared() < 0.01) {
                away.x = 0.0
                away.y = 1.0
                away.z = 0.0
            }
            player.velocity = away.normalize().multiply(knockbackForce).add(Vector(0.0, 0.5, 0.0))
        }
    }

    /**
     * Обрабатывает событие `PlayerTeleportEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onTeleport(event: PlayerTeleportEvent) {
        val cause = event.cause
        if (cause != PlayerTeleportEvent.TeleportCause.ENDER_PEARL &&
            cause != PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT &&
            cause != PlayerTeleportEvent.TeleportCause.PLUGIN) return
        if (!isInVortex(event.player)) return
        event.isCancelled = true
        event.player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("pvp.gravi_funnel.no_teleport"))
    }

    /**
     * Обрабатывает событие `EntityToggleGlideEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onGlide(event: EntityToggleGlideEvent) {
        val player = event.entity as? Player ?: return
        if (!event.isGliding) return
        if (!isInVortex(player)) return
        event.isCancelled = true
        player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("pvp.gravi_funnel.no_elytra"))
    }

    /**
     * Обрабатывает событие `ProjectileLaunchEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onProjectile(event: ProjectileLaunchEvent) {
        val player = event.entity.shooter as? Player ?: return
        val isEnderPearl = event.entity.type == org.bukkit.entity.EntityType.ENDER_PEARL
        val isFirework = event.entity.type == org.bukkit.entity.EntityType.FIREWORK
        if (!isEnderPearl && !isFirework) return
        if (!isInVortex(player)) return
        event.isCancelled = true
    }

    /**
     * Обрабатывает событие `BlockBreakEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onBlockBreak(event: BlockBreakEvent) {
        val hasMarker = hasPlacedBlockMarker(event.block)
        val vortex = findPlacedVortex(event.block)
        if (!hasMarker && vortex == null) return
        if (vortex != null) {
            activeVortexes.remove(vortex)
        }
        clearPlacedBlockMarker(event.block)

        event.isDropItems = false
        event.expToDrop = 0

        val def = PvpItemsService.getItem(PvpItemType.GRAVI_FUNNEL.itemId) ?: return
        val drop = PvpItemsService.createItem(def, 1)
        event.block.world.dropItemNaturally(event.block.location.add(0.5, 0.5, 0.5), drop)
    }

    private fun Block.toGraviBlockKey(): BlockKey = BlockKey(world.uid, x, y, z)

    private fun Location.toGraviBlockKey(): BlockKey = block.toGraviBlockKey()
}
