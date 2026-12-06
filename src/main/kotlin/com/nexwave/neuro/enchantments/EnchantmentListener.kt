package com.nexwave.neuro.enchantments

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.armor.VirtualArmorDurability
import org.bukkit.Bukkit
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.inventory.PrepareAnvilEvent
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerTeleportEvent
import org.bukkit.event.player.PlayerItemBreakEvent
import org.bukkit.event.player.PlayerItemDamageEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.Damageable
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.scheduler.BukkitRunnable
import org.bukkit.block.Block
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.util.Vector
import java.util.Random
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * Содержит обработчики игровых событий для модуля кастомных чар.
 */
class EnchantmentListener : Listener {

    private val soulHunterStacks = mutableMapOf<UUID, Double>()
    private val soulHunterTime = mutableMapOf<UUID, Long>()
    private val random = Random()

    private data class RevertData(val taskId: Int, val originalData: org.bukkit.block.data.BlockData)
    private val pendingReverts = mutableMapOf<org.bukkit.block.Block, RevertData>()

    /**
     * Позволяет изменить или дополнить обработку урона в момент его нанесения.
     */
    @EventHandler
    fun onDamage(event: EntityDamageByEntityEvent) {
        if (event.isCancelled) return
        if (event.damager !is Player) return
        val attacker = event.damager as Player
        val item = attacker.inventory.itemInMainHand

        if (ItemManager.hasCustomEnchant(item, "no_roof")) {
            if (event.entity is Player) {
                val victim = event.entity as Player
                if (victim.inventory.helmet == null) {
                    val multiplier = getDoubleSetting("no_roof", "damage-multiplier", 2.0)
                    event.damage = event.damage * multiplier

                    val abilityEvent = NeuroAbilityUseEvent(attacker, "enchant_no_roof", item, "enchant_proc", victim)
                    Bukkit.getPluginManager().callEvent(abilityEvent)
                }
            }
        }

        val soulHunterLevel = CustomEnchantManager.getCustomEnchantLevel(item, "soul_hunter")
        if (soulHunterLevel > 0) {
            val bonus = soulHunterStacks.getOrDefault(attacker.uniqueId, 0.0)
            if (bonus > 0) {
                if (System.currentTimeMillis() > soulHunterTime.getOrDefault(attacker.uniqueId, 0)) {
                    soulHunterStacks.remove(attacker.uniqueId)
                } else {
                    event.damage = event.damage * (1.0 + bonus)

                    val abilityEvent = NeuroAbilityUseEvent(attacker, "enchant_soul_hunter", item, "enchant_proc", event.entity)
                    Bukkit.getPluginManager().callEvent(abilityEvent)
                }
            }
        }

        if (ItemManager.hasCustomEnchant(item, "antidef")) {
            if (event.entity is Player) {
                val victim = event.entity as Player
                val armor = victim.inventory.armorContents
                val helmetBefore = victim.inventory.helmet
                val damagePerHit = getIntSetting("antidef", "damage-per-hit", 3)
                val virtualDamage = mutableMapOf<String, Int>()

                for (piece in armor) {
                    if (piece == null) continue
                    if (VirtualArmorDurability.collectVirtualDamage(victim, piece, damagePerHit, virtualDamage)) {
                        continue
                    }
                    if (piece.hasItemMeta() && piece.itemMeta is Damageable) {
                        val meta = piece.itemMeta as Damageable
                        val damage = (meta.damage + damagePerHit).coerceAtMost(piece.type.maxDurability.toInt())
                        meta.damage = damage
                        piece.itemMeta = meta as ItemMeta
                    }
                }

                if (virtualDamage.isNotEmpty()) {
                    for ((helmetId, amount) in virtualDamage) {
                        VirtualArmorDurability.applyDamage(victim, helmetId, amount, null, applyUnbreaking = false)
                    }
                }

                val helmetAfter = victim.inventory.helmet
                if (helmetBefore == null || helmetAfter != null) {
                    victim.inventory.setArmorContents(armor)
                }
                val abilityEvent = NeuroAbilityUseEvent(attacker, "enchant_antidef", item, "enchant_proc", victim)
                Bukkit.getPluginManager().callEvent(abilityEvent)
            }
        }

        if (ItemManager.hasCustomEnchant(item, "bleeding")) {
            if (event.entity is org.bukkit.entity.LivingEntity) {
                val victim = event.entity as org.bukkit.entity.LivingEntity
                val chance = getDoubleSetting("bleeding", "chance", 0.07)
                if (random.nextDouble() < chance) {
                    victim.sendMessage(NeuroTech.instance.messagesConfig.getMessage("enchantments.bleeding"))

                    val abilityEvent = NeuroAbilityUseEvent(attacker, "enchant_bleeding", item, "enchant_proc", victim)
                    Bukkit.getPluginManager().callEvent(abilityEvent)

                    val ticksMax = getIntSetting("bleeding", "ticks", 5)
                    val damagePerTick = getDoubleSetting("bleeding", "damage", 1.0)
                    val intervalTicks = getIntSetting("bleeding", "interval", 20)
                    object : BukkitRunnable() {
                        var ticks = 0

                        /**
                         * Инкапсулирует отдельный шаг обработки игрового события.
                         */
                        override fun run() {
                            if (victim.isDead || !victim.isValid) {
                                this.cancel()
                                return
                            }
                            victim.damage(damagePerTick)
                            victim.world.spawnParticle(Particle.BLOCK_CRACK, victim.location.add(0.0, 1.0, 0.0), 10, 0.2, 0.2, 0.2, Material.REDSTONE_BLOCK.createBlockData())

                            ticks++
                            if (ticks >= ticksMax) this.cancel()
                        }
                    }.runTaskTimer(NeuroTech.instance, 0L, intervalTicks.toLong())
                }
            }
        }

        if (ItemManager.hasCustomEnchant(item, "silent_killer")) {
            val victim = event.entity
            val playerDir = attacker.location.direction
            val victimDir = victim.location.direction
            val dotThreshold = getDoubleSetting("silent_killer", "dot-threshold", 0.5)
            if (playerDir.dot(victimDir) > dotThreshold) {
                val multiplier = getDoubleSetting("silent_killer", "damage-multiplier", 1.5)
                event.damage = event.damage * multiplier
                val particleCount = getIntSetting("silent_killer", "particle-count", 10)
                attacker.world.spawnParticle(Particle.CRIT_MAGIC, victim.location.add(0.0, 1.0, 0.0), particleCount)
                attacker.sendMessage(NeuroTech.instance.messagesConfig.getMessage("enchantments.backstab"))

                val abilityEvent = NeuroAbilityUseEvent(attacker, "enchant_silent_killer", item, "enchant_proc", victim)
                Bukkit.getPluginManager().callEvent(abilityEvent)
            }
        }
    }

    /**
     * Обрабатывает событие `PlayerDeathEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onKill(event: PlayerDeathEvent) {
        val victim = event.entity
        val killer = victim.killer ?: return
        val item = killer.inventory.itemInMainHand

        val soulHunterLevel = CustomEnchantManager.getCustomEnchantLevel(item, "soul_hunter")
        if (soulHunterLevel > 0) {
            var current = soulHunterStacks.getOrDefault(killer.uniqueId, 0.0)
            val maxBonus = EnchantSettings.getLevelDouble("soul_hunter", soulHunterLevel, "max-bonus", if (soulHunterLevel == 1) 0.20 else 0.30)
            val bonusStep = getDoubleSetting("soul_hunter", "bonus-step", 0.05)
            if (current < maxBonus) {
                current = (current + bonusStep).coerceAtMost(maxBonus)
            }
            soulHunterStacks[killer.uniqueId] = current
            val durationSec = EnchantSettings.getLevelInt("soul_hunter", soulHunterLevel, "duration-seconds", if (soulHunterLevel == 1) 20 else 25)
            soulHunterTime[killer.uniqueId] = System.currentTimeMillis() + (durationSec * 1000L)
            killer.sendMessage(NeuroTech.instance.messagesConfig.getMessage("enchantments.soul_hunter", mapOf("percent" to ((current * 100).toInt()).toString())))
        }

        if (ItemManager.hasCustomEnchant(item, "berserk")) {
            val durationSec = getIntSetting("berserk", "duration", 3)
            val amplifier = getIntSetting("berserk", "amplifier", 3)
            killer.addPotionEffect(PotionEffect(PotionEffectType.INCREASE_DAMAGE, durationSec * 20, amplifier))
            killer.sendMessage(NeuroTech.instance.messagesConfig.getMessage("enchantments.berserk"))

            val abilityEvent = NeuroAbilityUseEvent(killer, "enchant_berserk", item, "enchant_proc", victim)
            Bukkit.getPluginManager().callEvent(abilityEvent)
        }
    }

    /**
     * Обрабатывает событие `PlayerMoveEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onMove(event: PlayerMoveEvent) {
        if (event is PlayerTeleportEvent) return
        val from = event.from
        val to = event.to
        if (from.x == to.x && from.y == to.y && from.z == to.z) return
        if (from.world != to.world) return

        val player = event.player
        val boots = player.inventory.boots ?: return

        if (ItemManager.hasCustomEnchant(boots, "lava_walker")) {
            val level = CustomEnchantManager.getCustomEnchantLevel(boots, "lava_walker").coerceAtLeast(1)
            val durabilityCost = EnchantSettings.getLevelInt(
                "lava_walker", level, "durability-cost-per-block", 2
            ).coerceAtLeast(0)
            for (block in lavaWalkerSurfaceBlocks(from, to, player.velocity)) {
                if (block.type != Material.LAVA || pendingReverts.containsKey(block)) continue
                val originalData = block.blockData
                val isSource = (originalData as? org.bukkit.block.data.Levelled)?.level == 0
                val freezeMaterial = if (isSource) Material.OBSIDIAN else Material.STONE

                block.type = freezeMaterial

                if (!isSource) {
                    val windowSec = EnchantSettings.getLevelInt("lava_walker", level, "revert-window-seconds", when (level) {
                        1 -> 5
                        2 -> 8
                        else -> 12
                    }).coerceAtLeast(1)
                    val revertTicks = windowSec * 20
                    val taskId = NeuroTech.instance.server.scheduler.runTaskLater(NeuroTech.instance, Runnable {
                        if (block.type == Material.STONE) {
                            block.blockData = originalData
                        }
                        pendingReverts.remove(block)
                    }, revertTicks.toLong()).taskId
                    pendingReverts[block] = RevertData(taskId, originalData)
                }
                if (!damageLavaWalkerItem(player, boots, durabilityCost)) break
            }
        }
    }

    /** Checks the projected footprint against exposed lava before the player enters it. */
    internal fun lavaWalkerSurfaceBlocks(from: Location, to: Location, velocity: Vector): Set<Block> {
        val world = to.world ?: return emptySet()
        val observedX = to.x - from.x
        val observedY = to.y - from.y
        val observedZ = to.z - from.z
        val leadX = (if (abs(observedX) > 0.01) observedX * 1.5 else velocity.x).coerceIn(-2.0, 2.0)
        val leadZ = (if (abs(observedZ) > 0.01) observedZ * 1.5 else velocity.z).coerceIn(-2.0, 2.0)
        val leadY = minOf(observedY, velocity.y, 0.0).coerceAtLeast(-4.0)
        val dx = to.x + leadX - from.x
        val dz = to.z + leadZ - from.z
        val highestY = floor(max(from.y, to.y) - 0.2).toInt()
        val lowestY = floor(minOf(from.y, to.y + leadY) - 0.2).toInt().coerceAtLeast(highestY - 12)
        val steps = ceil(max(abs(dx), abs(dz)) / 0.25).toInt().coerceIn(1, 24)
        val blocks = linkedSetOf<Block>()
        val columns = linkedSetOf<Pair<Int, Int>>()
        val footprint = arrayOf(
            0.0 to 0.0,
            -0.3 to -0.3,
            -0.3 to 0.3,
            0.3 to -0.3,
            0.3 to 0.3
        )

        for (step in 0..steps) {
            val fraction = step.toDouble() / steps
            val x = from.x + dx * fraction
            val z = from.z + dz * fraction
            for ((offsetX, offsetZ) in footprint) {
                val blockX = floor(x + offsetX).toInt()
                val blockZ = floor(z + offsetZ).toInt()
                columns.add(blockX to blockZ)
            }
        }

        for ((blockX, blockZ) in columns) {
            for (y in highestY downTo lowestY) {
                val block = world.getBlockAt(blockX, y, blockZ)
                if (block.type == Material.LAVA) {
                    if (world.getBlockAt(blockX, y + 1, blockZ).type != Material.LAVA) blocks.add(block)
                    break
                }
                if (block.type.isSolid) break
            }
        }
        return blocks
    }

    /** Charges once for each new block. Linked Neuro armor uses its shared visor durability. */
    private fun damageLavaWalkerItem(player: Player, boots: ItemStack, cost: Int): Boolean {
        if (cost <= 0 || player.gameMode == GameMode.CREATIVE) return true

        val virtualDamage = mutableMapOf<String, Int>()
        if (VirtualArmorDurability.collectVirtualDamage(player, boots, cost, virtualDamage)) {
            for ((helmetId, amount) in virtualDamage) {
                VirtualArmorDurability.applyDamage(player, helmetId, amount, null, applyUnbreaking = true)
            }
            return player.inventory.helmet != null && player.inventory.boots != null
        }

        val meta = boots.itemMeta as? Damageable ?: return true
        val maxDurability = boots.type.maxDurability.toInt()
        if (maxDurability <= 0 || (meta as ItemMeta).isUnbreakable) return true

        val unbreakingLevel = boots.getEnchantmentLevel(Enchantment.DURABILITY)
        val actualDamage = (0 until cost.coerceAtMost(maxDurability)).count {
            unbreakingLevel == 0 || random.nextInt(unbreakingLevel + 1) == 0
        }
        if (actualDamage == 0) return true

        val damageEvent = PlayerItemDamageEvent(player, boots, actualDamage)
        Bukkit.getPluginManager().callEvent(damageEvent)
        if (damageEvent.isCancelled || damageEvent.damage <= 0) return true

        val currentBoots = player.inventory.boots ?: return false
        if (currentBoots != boots) return false
        val currentMeta = currentBoots.itemMeta as? Damageable ?: return false
        val newDamage = currentMeta.damage + damageEvent.damage
        if (newDamage >= maxDurability) {
            Bukkit.getPluginManager().callEvent(PlayerItemBreakEvent(player, currentBoots.clone()))
            player.inventory.boots = null
            return false
        }

        currentMeta.damage = newDamage
        currentBoots.itemMeta = currentMeta as ItemMeta
        player.inventory.boots = currentBoots
        return true
    }

    /**
     * Обрабатывает событие `PrepareAnvilEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onAnvil(event: PrepareAnvilEvent) {
        val inventory = event.inventory
        val left = inventory.getItem(0)
        val right = inventory.getItem(1)
        if (CustomEnchantManager.isCustomEnchantBook(right)) return
        val result = event.result ?: return

        val hasAutoRepair = ItemManager.hasCustomEnchant(left, "auto_repair") ||
            ItemManager.hasCustomEnchant(right, "auto_repair")
        if (!hasAutoRepair) return

        val configuredCost = getIntSetting("auto_repair", "repair-cost", 5).coerceAtLeast(0)
        inventory.repairCost = configuredCost

        runCatching {
            val setter = inventory.javaClass.getMethod("setMaximumRepairCost", Int::class.javaPrimitiveType)
            setter.invoke(inventory, configuredCost.coerceAtLeast(40))
        }

        event.result = result.clone()
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    fun cleanupPlayer(uuid: UUID) {
        soulHunterStacks.remove(uuid)
        soulHunterTime.remove(uuid)
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    fun revertAllBlocks() {
        for ((block, revertData) in pendingReverts) {
            Bukkit.getScheduler().cancelTask(revertData.taskId)
            if (block.type == Material.STONE) {
                block.blockData = revertData.originalData
            }
        }
        pendingReverts.clear()
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getSettingsSection(id: String): ConfigurationSection? {
        return NeuroTech.instance.customEnchantsConfig.config.getConfigurationSection("enchantments.$id.settings")
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getDoubleSetting(id: String, key: String, default: Double): Double {
        val value = getSettingsSection(id)?.get(key)
        return when (value) {
            is Number -> value.toDouble()
            is String -> value.toDoubleOrNull() ?: default
            else -> default
        }
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getIntSetting(id: String, key: String, default: Int): Int {
        val value = getSettingsSection(id)?.get(key)
        return when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull() ?: default
            else -> default
        }
    }
}
