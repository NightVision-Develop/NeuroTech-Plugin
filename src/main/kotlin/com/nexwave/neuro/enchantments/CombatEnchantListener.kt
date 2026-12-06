package com.nexwave.neuro.enchantments

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.NeuroAbilityUseEvent
import com.nexwave.neuro.armor.VirtualArmorDurability
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.manager.EconomyManager
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Monster
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.entity.Trident
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.AreaEffectCloudApplyEvent
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDeathEvent
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.EntityTargetLivingEntityEvent
import org.bukkit.event.entity.EntityToggleGlideEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.entity.PotionSplashEvent
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.metadata.FixedMetadataValue
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom

/**
 * Содержит обработчики игровых событий для модуля кастомных чар.
 */
class CombatEnchantListener : Listener {

    private val tankRamCooldownUntil = mutableMapOf<UUID, Long>()
    private val explosiveCooldownUntil = mutableMapOf<UUID, Long>()
    private val explosivePending = mutableSetOf<UUID>()
    private val elytraDisabledUntil = mutableMapOf<UUID, Long>()
    private val communismProvoked = mutableMapOf<UUID, MutableSet<UUID>>()

    private val projectileTornWingsKey = "enchant_torn_wings"
    private val projectileBrokenCourseKey = "enchant_broken_course"
    private val projectileLongScopeKey = "enchant_long_scope"
    private val projectileLaunchLocKey = "enchant_launch_loc"
    private val projectileBrokenFocusKey = "enchant_trident_broken_focus"
    private val projectileHookKey = "enchant_trident_hook"
    private val projectileExplosiveKey = "enchant_trident_explosive"

    /**
     * Позволяет изменить или дополнить обработку урона в момент его нанесения.
     */
    @EventHandler(ignoreCancelled = true)
    fun onDamage(event: EntityDamageByEntityEvent) {
        val attacker = event.damager as? Player
        if (attacker != null) {
            handleMeleeDamage(event, attacker)
        }

        val projectile = event.damager as? Projectile
        if (projectile != null) {
            handleProjectileDamage(event, projectile)
        }

        val victim = event.entity as? Player
        if (victim != null) {
            handleVictimDefence(event, victim)
        }
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleMeleeDamage(event: EntityDamageByEntityEvent, attacker: Player) {
        val item = attacker.inventory.itemInMainHand
        if (event.entity is Monster && ItemManager.hasCustomEnchant(attacker.inventory.helmet, "communism")) {
            communismProvoked.getOrPut(attacker.uniqueId) { mutableSetOf() }.add(event.entity.uniqueId)
        }

        val tornWings = CustomEnchantManager.getCustomEnchantLevel(item, "torn_wings")
        if (tornWings > 0 && isFullMeleeAttack(attacker)) {
            val victim = event.entity as? Player
            if (victim != null) {
                applyElytraDisable(victim, EnchantSettings.getInt("torn_wings", "duration-seconds", 10))
                callAbility(attacker, "torn_wings", item, victim)
            }
        }

        val tankLevel = CustomEnchantManager.getCustomEnchantLevel(item, "tank_ram")
        if (tankLevel > 0) {
            val victim = event.entity as? Player
            if (victim != null && victim.isBlocking) {
                val now = System.currentTimeMillis()
                val cdMs = EnchantSettings.getInt("tank_ram", "cooldown-seconds", 30).coerceAtLeast(1) * 1000L
                if (now >= tankRamCooldownUntil.getOrDefault(attacker.uniqueId, 0L)) {
                    val disableSec = EnchantSettings.getLevelInt("tank_ram", tankLevel, "disable-seconds", when (tankLevel) {
                        1 -> 5
                        2 -> 7
                        else -> 10
                    })
                    victim.setCooldown(Material.SHIELD, disableSec * 20)
                    tankRamCooldownUntil[attacker.uniqueId] = now + cdMs
                    callAbility(attacker, "tank_ram", item, victim)
                }
            }
        }

        if (!isVanillaCritical(attacker)) return

        val victim = event.entity as? LivingEntity ?: return
        rollEffect(attacker, item, victim, "toxin", EnchantSettings.getDouble("toxin", "chance", 0.20)) { level, target ->
            val duration = EnchantSettings.getLevelInt("toxin", level, "duration-seconds", if (level == 1) 3 else 5)
            val amp = EnchantSettings.getLevelInt("toxin", level, "amplifier", if (level <= 2) 0 else 1)
            target.addPotionEffect(PotionEffect(PotionEffectType.POISON, duration * 20, amp, true, true, true))
        }

        rollEffect(attacker, item, victim, "black_wounds", EnchantSettings.getDouble("black_wounds", "chance", 0.15)) { level, target ->
            val amp = EnchantSettings.getLevelInt("black_wounds", level, "amplifier", if (level == 1) 1 else 2)
            target.addPotionEffect(PotionEffect(PotionEffectType.WITHER, 5 * 20, amp, true, true, true))
        }

        rollEffect(attacker, item, victim, "ice_shackles", EnchantSettings.getDouble("ice_shackles", "chance", 0.20)) { level, target ->
            val amp = EnchantSettings.getLevelInt("ice_shackles", level, "amplifier", (level - 1).coerceAtLeast(0))
            val duration = EnchantSettings.getLevelInt("ice_shackles", level, "duration-seconds", if (level == 3) 4 else 5)
            target.addPotionEffect(PotionEffect(PotionEffectType.SLOW, duration * 20, amp, true, true, true))
        }

        rollEffect(attacker, item, victim, "white_noise", EnchantSettings.getDouble("white_noise", "chance", 0.20)) { level, target ->
            val duration = EnchantSettings.getLevelInt("white_noise", level, "duration-seconds", if (level == 1) 3 else 5)
            target.addPotionEffect(PotionEffect(PotionEffectType.BLINDNESS, duration * 20, 0, true, true, true))
        }

        rollEffect(attacker, item, victim, "bloodsucker", EnchantSettings.getDouble("bloodsucker", "chance", 0.05)) { level, _ ->
            val heal = EnchantSettings.getLevelDouble("bloodsucker", level, "heal", when (level) {
                1 -> 1.0
                2 -> 2.0
                else -> 3.0
            })
            val maxHealth = attacker.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH)?.value ?: 20.0
            attacker.health = (attacker.health + heal).coerceAtMost(maxHealth)
        }

        rollEffect(attacker, item, victim, "marked", EnchantSettings.getDouble("marked", "chance", 0.40)) { level, target ->
            val duration = EnchantSettings.getLevelInt("marked", level, "duration-seconds", level * 5)
            target.addPotionEffect(PotionEffect(PotionEffectType.GLOWING, duration * 20, 0, true, true, true))
        }

        val corrosionLevel = CustomEnchantManager.getCustomEnchantLevel(item, "corrosion")
        if (corrosionLevel > 0 && victim is Player) {
            val chance = EnchantSettings.getLevelDouble("corrosion", corrosionLevel, "chance", if (corrosionLevel == 1) 0.30 else 0.35)
            if (ThreadLocalRandom.current().nextDouble() <= chance.coerceIn(0.0, 1.0)) {
                val extra = EnchantSettings.getLevelInt("corrosion", corrosionLevel, "extra-damage", if (corrosionLevel == 1) 1 else 2)
                damageArmor(victim, extra.coerceAtLeast(1))
                callAbility(attacker, "corrosion", item, victim)
            }
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun rollEffect(
        attacker: Player,
        item: ItemStack,
        victim: LivingEntity,
        enchantId: String,
        chance: Double,
        apply: (level: Int, target: LivingEntity) -> Unit
    ) {
        val level = CustomEnchantManager.getCustomEnchantLevel(item, enchantId)
        if (level <= 0) return
        if (ThreadLocalRandom.current().nextDouble() > chance.coerceIn(0.0, 1.0)) return
        apply(level, victim)
        callAbility(attacker, enchantId, item, victim)
    }

    /**
     * Обрабатывает событие `EntityShootBowEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onShoot(event: EntityShootBowEvent) {
        val shooter = event.entity as? Player ?: return
        val bow = event.bow ?: return
        val projectile = event.projectile

        val tornWings = CustomEnchantManager.getCustomEnchantLevel(bow, "torn_wings")
        if (tornWings > 0) {
            val minForce = EnchantSettings.getDouble("torn_wings", "bow-full-force", 1.0)
            if (bow.type == Material.CROSSBOW || event.force >= minForce) {
                projectile.setMetadata(projectileTornWingsKey, FixedMetadataValue(NeuroTech.instance, tornWings))
            }
        }

        val brokenCourse = CustomEnchantManager.getCustomEnchantLevel(bow, "broken_course")
        if (brokenCourse > 0) {
            val minForce = EnchantSettings.getDouble("broken_course", "bow-full-force", 1.0)
            if (bow.type == Material.CROSSBOW || event.force >= minForce) {
                projectile.setMetadata(projectileBrokenCourseKey, FixedMetadataValue(NeuroTech.instance, brokenCourse))
            }
        }

        val longScope = CustomEnchantManager.getCustomEnchantLevel(bow, "long_scope")
        if (longScope > 0 && bow.type == Material.CROSSBOW) {
            projectile.setMetadata(projectileLongScopeKey, FixedMetadataValue(NeuroTech.instance, longScope))
            val loc = shooter.location
            projectile.setMetadata(
                projectileLaunchLocKey,
                FixedMetadataValue(NeuroTech.instance, "${loc.world?.name ?: ""};${loc.x};${loc.y};${loc.z}")
            )
            val reloadTicks = EnchantSettings.getInt("long_scope", "crossbow-cooldown-ticks", 100).coerceAtLeast(0)
            if (reloadTicks > 0) {
                shooter.setCooldown(Material.CROSSBOW, reloadTicks)
            }
        }
    }

    /**
     * Обрабатывает событие `ProjectileLaunchEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onTridentLaunch(event: ProjectileLaunchEvent) {
        val trident = event.entity as? Trident ?: return
        val shooter = trident.shooter as? Player ?: return
        val item = shooter.inventory.itemInMainHand

        val brokenFocus = CustomEnchantManager.getCustomEnchantLevel(item, "broken_focus")
        if (brokenFocus > 0) {
            trident.setMetadata(projectileBrokenFocusKey, FixedMetadataValue(NeuroTech.instance, brokenFocus))
        }
        val hook = CustomEnchantManager.getCustomEnchantLevel(item, "hook")
        if (hook > 0) {
            trident.setMetadata(projectileHookKey, FixedMetadataValue(NeuroTech.instance, hook))
        }
        val explosive = CustomEnchantManager.getCustomEnchantLevel(item, "explosive")
        if (explosive > 0) {
            trident.setMetadata(projectileExplosiveKey, FixedMetadataValue(NeuroTech.instance, explosive))
        }
        val tornWings = CustomEnchantManager.getCustomEnchantLevel(item, "torn_wings")
        if (tornWings > 0) {
            trident.setMetadata(projectileTornWingsKey, FixedMetadataValue(NeuroTech.instance, tornWings))
        }

        val rebound = CustomEnchantManager.getCustomEnchantLevel(item, "rebound")
        if (rebound > 0) {
            val chance = EnchantSettings.getDouble("rebound", "chance", 0.30).coerceIn(0.0, 1.0)
            if (ThreadLocalRandom.current().nextDouble() <= chance) {
                Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                    if (!trident.isValid) return@Runnable
                    val returned = trident.item.clone()
                    trident.remove()
                    if (shooter.gameMode.name != "CREATIVE") {
                        val leftovers = shooter.inventory.addItem(returned)
                        leftovers.values.forEach { shooter.world.dropItemNaturally(shooter.location, it) }
                    }
                    runCatching { shooter.playSound(shooter.location, Sound.ITEM_TRIDENT_RETURN, 1f, 1f) }
                })
            }
        }
    }

    /**
     * Обрабатывает событие `ProjectileHitEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onTridentHit(event: ProjectileHitEvent) {
        val trident = event.entity as? Trident ?: return
        val shooter = trident.shooter as? Player ?: return

        val hook = getMetadataInt(trident, projectileHookKey)
        if (hook > 0) {
            val distance = EnchantSettings.getLevelDouble("hook", hook, "pull-distance", when (hook) {
                1 -> 3.0
                2 -> 5.0
                else -> 7.0
            })
            val direction = trident.location.toVector().subtract(shooter.location.toVector())
            if (direction.lengthSquared() > 0.0001 && distance > 0.0) {
                shooter.velocity = direction.normalize().multiply(distance * 0.3).setY(0.3)
                callAbility(shooter, "hook", shooter.inventory.itemInMainHand, event.hitEntity)
            }
        }

        val explosive = getMetadataInt(trident, projectileExplosiveKey)
        if (explosive > 0) {
            val shooterId = shooter.uniqueId
            if (shooterId in explosivePending ||
                System.currentTimeMillis() < (explosiveCooldownUntil[shooterId] ?: 0L)) return
            val chance = EnchantSettings.getDouble("explosive", "chance", 0.20).coerceIn(0.0, 1.0)
            if (ThreadLocalRandom.current().nextDouble() <= chance) {
                val delayTicks = EnchantSettings.getInt("explosive", "delay-ticks", 60).coerceAtLeast(1)
                val cooldownMillis = EnchantSettings.getInt("explosive", "cooldown-seconds", 60)
                    .coerceAtLeast(0) * 1000L
                val power = EnchantSettings.getDouble("explosive", "power", 4.0).toFloat().coerceAtLeast(0f)
                val breakBlocks = EnchantSettings.getBoolean("explosive", "break-blocks", true)
                val protectedRegions = protectedRegionsForExplosive()
                val loc = trident.location.clone()
                // Сразу режем, если уже в защищённом регионе (спавн и т.п.).
                if (RegionProtectionService.isInProtectedRegion(loc, protectedRegions) ||
                    RegionProtectionService.isExplosionBlocked(loc)) {
                    return
                }
                explosivePending.add(shooterId)
                Bukkit.getScheduler().runTaskLater(NeuroTech.instance, Runnable {
                    try {
                        // Повторная проверка на момент взрыва (через delay-ticks).
                        if (RegionProtectionService.isInProtectedRegion(loc, protectedRegions) ||
                            RegionProtectionService.isExplosionBlocked(loc)) {
                            return@Runnable
                        }
                        if (loc.world?.createExplosion(loc.x, loc.y, loc.z, power, false, breakBlocks) == true) {
                            explosiveCooldownUntil[shooterId] = System.currentTimeMillis() + cooldownMillis
                        }
                    } finally {
                        explosivePending.remove(shooterId)
                    }
                }, delayTicks.toLong())
            }
        }
    }

    /** Регионы из settings.protected-regions; если ключа нет — по умолчанию spawn. */
    private fun protectedRegionsForExplosive(): List<String> {
        val section = NeuroTech.instance.customEnchantsConfig.config
            .getConfigurationSection("enchantments.explosive.settings")
        if (section == null || !section.contains("protected-regions")) {
            return listOf("spawn")
        }
        return section.getStringList("protected-regions")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleProjectileDamage(event: EntityDamageByEntityEvent, projectile: Projectile) {
        val shooter = projectile.shooter as? Player ?: return

        val targetPlayer = event.entity as? Player
        if (targetPlayer != null) {
            val tornWings = getMetadataInt(projectile, projectileTornWingsKey)
            if (tornWings > 0) {
                applyElytraDisable(targetPlayer, EnchantSettings.getInt("torn_wings", "duration-seconds", 10))
                callAbility(shooter, "torn_wings", shooter.inventory.itemInMainHand, targetPlayer)
            }

            val brokenCourse = getMetadataInt(projectile, projectileBrokenCourseKey)
            if (brokenCourse > 0 && targetPlayer.inventory.chestplate?.type == Material.ELYTRA) {
                val bonus = EnchantSettings.getLevelDouble("broken_course", brokenCourse, "bonus", when (brokenCourse) {
                    1 -> 0.20
                    2 -> 0.30
                    else -> 0.40
                })
                event.damage *= (1.0 + bonus)
                callAbility(shooter, "broken_course", shooter.inventory.itemInMainHand, targetPlayer)
            }
        }

        val longScope = getMetadataInt(projectile, projectileLongScopeKey)
        if (longScope > 0 && projectile is org.bukkit.entity.Arrow) {
            val launch = parseLaunchLocation(getMetadataString(projectile, projectileLaunchLocKey))
            if (launch != null && launch.world == event.entity.world) {
                val minDistance = EnchantSettings.getDouble("long_scope", "min-distance", 10.0)
                val multiplier = EnchantSettings.getDouble("long_scope", "damage-multiplier", 2.0)
                if (launch.distance(event.entity.location) >= minDistance) {
                    event.damage *= multiplier
                    callAbility(shooter, "long_scope", shooter.inventory.itemInMainHand, event.entity)
                }
            }
        }

        val trident = projectile as? Trident ?: return
        val brokenFocus = getMetadataInt(trident, projectileBrokenFocusKey)
        if (brokenFocus <= 0) return
        val target = event.entity as? LivingEntity ?: return
        val slowAmp = EnchantSettings.getLevelInt("broken_focus", brokenFocus, "slow-amplifier", when (brokenFocus) {
            1 -> 0
            2 -> 1
            else -> 2
        })
        val slowDuration = EnchantSettings.getInt("broken_focus", "slow-duration-seconds", 5)
        val blindDuration = EnchantSettings.getLevelInt("broken_focus", brokenFocus, "blind-duration-seconds", when (brokenFocus) {
            1 -> 2
            2 -> 3
            else -> 5
        })
        target.addPotionEffect(PotionEffect(PotionEffectType.SLOW, slowDuration * 20, slowAmp, true, true, true))
        target.addPotionEffect(PotionEffect(PotionEffectType.BLINDNESS, blindDuration * 20, 0, true, true, true))
        callAbility(shooter, "broken_focus", shooter.inventory.itemInMainHand, target)
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleVictimDefence(event: EntityDamageByEntityEvent, victim: Player) {
        val chest = victim.inventory.chestplate ?: return

        val maneuver = CustomEnchantManager.getCustomEnchantLevel(chest, "maneuver")
        if (maneuver > 0) {
            val chance = EnchantSettings.getLevelDouble("maneuver", maneuver, "chance", if (maneuver == 1) 0.05 else 0.08)
            if (ThreadLocalRandom.current().nextDouble() <= chance.coerceIn(0.0, 1.0)) {
                event.isCancelled = true
                callAbility(victim, "maneuver", chest, victim)
                return
            }
        }

        val spinal = CustomEnchantManager.getCustomEnchantLevel(chest, "spinal_frame")
        if (spinal > 0) {
            val sourceLocation = resolveDamageSourceLocation(event.damager) ?: return
            if (isBackHit(victim, sourceLocation)) {
                val reduction = EnchantSettings.getDouble("spinal_frame", "damage-reduction", 0.15).coerceIn(0.0, 1.0)
                event.damage *= (1.0 - reduction)
                callAbility(victim, "spinal_frame", chest, victim)
            }
        }
    }

    /**
     * Обрабатывает событие `PotionSplashEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onPotionSplash(event: PotionSplashEvent) {
        val blocked = mutableListOf<LivingEntity>()
        for (entity in event.affectedEntities) {
            val player = entity as? Player ?: continue
            val chest = player.inventory.chestplate ?: continue
            val level = CustomEnchantManager.getCustomEnchantLevel(chest, "bio_protection")
            if (level <= 0) continue
            val chance = EnchantSettings.getLevelDouble("bio_protection", level, "chance", when (level) {
                1 -> 0.10
                2 -> 0.20
                else -> 0.30
            })
            if (ThreadLocalRandom.current().nextDouble() <= chance.coerceIn(0.0, 1.0)) {
                blocked += player
            }
        }
        for (player in blocked) {
            event.setIntensity(player, 0.0)
        }
    }

    /**
     * Обрабатывает событие `AreaEffectCloudApplyEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onCloudApply(event: AreaEffectCloudApplyEvent) {
        event.affectedEntities.removeIf { entity ->
            val player = entity as? Player ?: return@removeIf false
            val chest = player.inventory.chestplate ?: return@removeIf false
            val level = CustomEnchantManager.getCustomEnchantLevel(chest, "bio_protection")
            if (level <= 0) return@removeIf false
            val chance = EnchantSettings.getLevelDouble("bio_protection", level, "chance", when (level) {
                1 -> 0.10
                2 -> 0.20
                else -> 0.30
            })
            ThreadLocalRandom.current().nextDouble() <= chance.coerceIn(0.0, 1.0)
        }
    }

    /**
     * Обрабатывает событие `EntityTargetLivingEntityEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onCommunismTarget(event: EntityTargetLivingEntityEvent) {
        val mob = event.entity as? Monster ?: return
        val target = event.target as? Player ?: return
        val helmet = target.inventory.helmet ?: return
        if (!ItemManager.hasCustomEnchant(helmet, "communism")) return
        if (isBossMob(mob.type)) return

        val provoked = communismProvoked[target.uniqueId]
        if (provoked == null || !provoked.contains(mob.uniqueId)) {
            event.isCancelled = true
        }
    }

    /**
     * Обрабатывает событие `EntityToggleGlideEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onGlide(event: EntityToggleGlideEvent) {
        val player = event.entity as? Player ?: return
        if (!event.isGliding) return
        val until = elytraDisabledUntil[player.uniqueId] ?: return
        if (System.currentTimeMillis() < until) {
            event.isCancelled = true
        }
    }

    /**
     * Обрабатывает событие `PlayerDeathEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onPlayerDeath(event: PlayerDeathEvent) {
        val victim = event.entity

        val chest = victim.inventory.chestplate
        if (chest != null) {
            val bombovozLevel = CustomEnchantManager.getCustomEnchantLevel(chest, "bombovoz")
            if (bombovozLevel > 0) {
                val power = EnchantSettings.getDouble("bombovoz", "power", 4.0).toFloat().coerceAtLeast(0f)
                val breakBlocks = EnchantSettings.getBoolean("bombovoz", "break-blocks", true)
                val loc = victim.location.clone()
                Bukkit.getScheduler().runTask(NeuroTech.instance, Runnable {
                    if (RegionProtectionService.isExplosionBlocked(loc)) return@Runnable
                    loc.world?.createExplosion(loc.x, loc.y, loc.z, power, false, breakBlocks)
                })
            }
        }

        val killer = victim.killer ?: return
        val item = killer.inventory.itemInMainHand
        val pickpocketLevel = CustomEnchantManager.getCustomEnchantLevel(item, "pickpocket")
        if (pickpocketLevel <= 0) return

        spawnPickpocketAnimation(victim.location.clone())
        callAbility(killer, "pickpocket", item, victim)

        if (!EconomyManager.isEnabled()) return

        val balance = EconomyManager.getBalance(victim)
        val percent = EnchantSettings.getLevelDouble("pickpocket", pickpocketLevel, "steal-percent", when (pickpocketLevel) {
            1 -> 0.05
            2 -> 0.10
            else -> 0.15
        })
        val maxSteal = EnchantSettings.getDouble("pickpocket", "max-steal", 500.0).coerceAtLeast(0.0)
        val minSteal = EnchantSettings.getDouble("pickpocket", "min-steal", 1.0).coerceAtLeast(0.0)
        val stolen = (balance * percent).coerceIn(minSteal, maxSteal)

        if (stolen <= 0.0 || balance < stolen) return

        EconomyManager.withdraw(victim, stolen)
        EconomyManager.deposit(killer, stolen)

        val formatted = String.format("%.2f", stolen)
        killer.sendMessage(
            NeuroTech.instance.messagesConfig.getMessage(
                "enchantments.pickpocket_killer",
                mapOf("amount" to formatted, "victim" to victim.name)
            )
        )
        victim.sendMessage(
            NeuroTech.instance.messagesConfig.getMessage(
                "enchantments.pickpocket_victim",
                mapOf("amount" to formatted)
            )
        )
    }

    /**
     * Обрабатывает событие `EntityDeathEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler(ignoreCancelled = true)
    fun onEntityDeath(event: EntityDeathEvent) {
        val deadId = event.entity.uniqueId
        communismProvoked.values.forEach { it.remove(deadId) }

        val entity = event.entity
        if (entity is Player) return
        val killer = entity.killer ?: return
        val item = killer.inventory.itemInMainHand

        if (ItemManager.hasCustomEnchant(item, "selection") && isSelectionTarget(entity.type)) {
            event.drops.removeIf { isArmorOrWeapon(it.type) }
            callAbility(killer, "selection", item, entity)
        }

        val tariffLevel = CustomEnchantManager.getCustomEnchantLevel(item, "expensive_tariff")
        if (tariffLevel > 0 && EconomyManager.isEnabled()) {
            val multiplier = EnchantSettings.getLevelDouble("expensive_tariff", tariffLevel, "multiplier", when (tariffLevel) {
                1 -> 1.5
                2 -> 2.0
                else -> 3.0
            })
            val baseReward = EnchantSettings.getDouble("expensive_tariff", "base-reward", 5.0).coerceAtLeast(0.0)
            val reward = (baseReward * multiplier).coerceAtLeast(0.0)
            if (reward > 0.0) {
                EconomyManager.deposit(killer, reward)
                killer.sendMessage(
                    NeuroTech.instance.messagesConfig.getMessage(
                        "enchantments.expensive_tariff",
                        mapOf("amount" to String.format("%.2f", reward))
                    )
                )
                callAbility(killer, "expensive_tariff", item, entity)
            }
        }
    }

    /**
     * Обрабатывает событие `PlayerQuitEvent` и запускает профильную реакцию модуля.
     */
    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        val uuid = event.player.uniqueId
        elytraDisabledUntil.remove(uuid)
        tankRamCooldownUntil.remove(uuid)
        communismProvoked.remove(uuid)
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isVanillaCritical(player: Player): Boolean {
        if (player.fallDistance <= 0f) return false
        if (player.isOnGround) return false
        if (player.isSprinting) return false
        if (player.isInsideVehicle) return false
        if (player.hasPotionEffect(PotionEffectType.BLINDNESS)) return false
        if (player.attackCooldown < 0.9f) return false
        return !player.location.block.isLiquid
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isFullMeleeAttack(player: Player): Boolean {
        return player.attackCooldown >= 0.99f
    }

    /**
     * Применяет вычисленные настройки или эффекты к целевой сущности.
     */
    private fun applyElytraDisable(player: Player, durationSec: Int) {
        val until = System.currentTimeMillis() + durationSec.coerceAtLeast(1) * 1000L
        elytraDisabledUntil[player.uniqueId] = maxOf(elytraDisabledUntil[player.uniqueId] ?: 0L, until)
        if (player.isGliding) {
            player.isGliding = false
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun damageArmor(victim: Player, extraDamage: Int) {
        val armor = victim.inventory.armorContents
        val virtualDamage = mutableMapOf<String, Int>()

        for (piece in armor) {
            if (piece == null) continue
            if (VirtualArmorDurability.collectVirtualDamage(victim, piece, extraDamage, virtualDamage)) continue
            val meta = piece.itemMeta as? org.bukkit.inventory.meta.Damageable ?: continue
            val max = piece.type.maxDurability.toInt()
            if (max <= 0) continue
            meta.damage = (meta.damage + extraDamage).coerceAtMost(max)
            piece.itemMeta = meta as org.bukkit.inventory.meta.ItemMeta
        }

        if (virtualDamage.isNotEmpty()) {
            for ((helmetId, amount) in virtualDamage) {
                VirtualArmorDurability.applyDamage(victim, helmetId, amount, null, applyUnbreaking = false)
            }
        }
        victim.inventory.setArmorContents(armor)
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getMetadataInt(entity: Entity, key: String): Int {
        return entity.getMetadata(key).firstOrNull()?.asInt() ?: 0
    }

    /**
     * Возвращает данные, которыми управляет текущий модуль.
     */
    private fun getMetadataString(entity: Entity, key: String): String? {
        return entity.getMetadata(key).firstOrNull()?.asString()
    }

    /**
     * Разбирает входные данные и преобразует их в рабочую модель.
     */
    private fun parseLaunchLocation(serialized: String?): Location? {
        if (serialized.isNullOrBlank()) return null
        val parts = serialized.split(';')
        if (parts.size != 4) return null
        val world = Bukkit.getWorld(parts[0]) ?: return null
        val x = parts[1].toDoubleOrNull() ?: return null
        val y = parts[2].toDoubleOrNull() ?: return null
        val z = parts[3].toDoubleOrNull() ?: return null
        return Location(world, x, y, z)
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveDamageSourceLocation(damager: Entity): Location? {
        return when (damager) {
            is Projectile -> {
                val shooter = damager.shooter as? Entity
                shooter?.location ?: damager.location
            }
            else -> damager.location
        }
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isBackHit(victim: Player, attackerLocation: Location): Boolean {
        val toAttacker = attackerLocation.toVector().subtract(victim.location.toVector()).normalize()
        val facing = victim.location.direction.normalize()
        return facing.dot(toAttacker) < -0.2
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isSelectionTarget(type: org.bukkit.entity.EntityType): Boolean {
        return type == org.bukkit.entity.EntityType.ZOMBIE ||
            type == org.bukkit.entity.EntityType.ZOMBIFIED_PIGLIN ||
            type == org.bukkit.entity.EntityType.SKELETON ||
            type == org.bukkit.entity.EntityType.WITHER_SKELETON ||
            type == org.bukkit.entity.EntityType.VINDICATOR
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isArmorOrWeapon(type: Material): Boolean {
        if (type.name.endsWith("_HELMET")) return true
        if (type.name.endsWith("_CHESTPLATE")) return true
        if (type.name.endsWith("_LEGGINGS")) return true
        if (type.name.endsWith("_BOOTS")) return true
        if (type.name.endsWith("_SWORD")) return true
        if (type.name.endsWith("_AXE")) return true
        return type == Material.BOW || type == Material.CROSSBOW || type == Material.TRIDENT
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isBossMob(type: org.bukkit.entity.EntityType): Boolean {
        return type == org.bukkit.entity.EntityType.WITHER ||
            type == org.bukkit.entity.EntityType.ENDER_DRAGON ||
            type == org.bukkit.entity.EntityType.ELDER_GUARDIAN
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun spawnPickpocketAnimation(loc: Location) {
        val plugin = NeuroTech.instance
        val world = loc.world ?: return
        val chest = loc.clone().add(0.0, 1.0, 0.0)
        val s = "pickpocket"

        val phase1Delay = EnchantSettings.getInt(s, "anim-phase1-delay", 2).coerceAtLeast(1).toLong()
        val phase2Delay = EnchantSettings.getInt(s, "anim-phase2-delay", 4).coerceAtLeast(1).toLong()
        val phase3Delay = EnchantSettings.getInt(s, "anim-phase3-delay", 6).coerceAtLeast(1).toLong()
        val phase4Delay = EnchantSettings.getInt(s, "anim-phase4-delay", 9).coerceAtLeast(1).toLong()

        val ring0Radius = EnchantSettings.getDouble(s, "anim-ring0-radius", 1.8)
        val ring0Points = EnchantSettings.getInt(s, "anim-ring0-points", 40).coerceAtLeast(3)
        val ring1Radius = EnchantSettings.getDouble(s, "anim-ring1-radius", 1.1)
        val ring1Points = EnchantSettings.getInt(s, "anim-ring1-points", 28).coerceAtLeast(3)
        val ring2Radius = EnchantSettings.getDouble(s, "anim-ring2-radius", 0.6)
        val ring2Points = EnchantSettings.getInt(s, "anim-ring2-points", 16).coerceAtLeast(3)
        val ring3Radius = EnchantSettings.getDouble(s, "anim-ring3-radius", 0.2)
        val ring3Points = EnchantSettings.getInt(s, "anim-ring3-points", 8).coerceAtLeast(3)

        val ringR = EnchantSettings.getInt(s, "anim-ring-color-r", 255).coerceIn(0, 255)
        val ringG = EnchantSettings.getInt(s, "anim-ring-color-g", 200).coerceIn(0, 255)
        val ringB = EnchantSettings.getInt(s, "anim-ring-color-b", 0).coerceIn(0, 255)
        val ringDustSize = EnchantSettings.getDouble(s, "anim-ring-dust-size", 1.6).toFloat().coerceAtLeast(0.1f)
        val ringColor = org.bukkit.Color.fromRGB(ringR, ringG, ringB)

        val p0CritCount = EnchantSettings.getInt(s, "anim-p0-crit-count", 80).coerceAtLeast(0)
        val p0SoundVol = EnchantSettings.getDouble(s, "anim-p0-sound-volume", 1.5).toFloat()
        val p0SoundPitch = EnchantSettings.getDouble(s, "anim-p0-sound-pitch", 0.4).toFloat()

        val bellVol = EnchantSettings.getDouble(s, "anim-bell-volume", 1.2).toFloat()
        val p1BellPitch = EnchantSettings.getDouble(s, "anim-p1-bell-pitch", 0.6).toFloat()
        val p2BellPitch = EnchantSettings.getDouble(s, "anim-p2-bell-pitch", 1.0).toFloat()
        val p3BellPitch = EnchantSettings.getDouble(s, "anim-p3-bell-pitch", 1.6).toFloat()

        val p2FireworksCount = EnchantSettings.getInt(s, "anim-p2-fireworks-count", 35).coerceAtLeast(0)

        val p3CritCount = EnchantSettings.getInt(s, "anim-p3-crit-count", 20).coerceAtLeast(0)

        val p4CritCount = EnchantSettings.getInt(s, "anim-p4-crit-count", 30).coerceAtLeast(0)
        val p4BellVol = EnchantSettings.getDouble(s, "anim-p4-bell-volume", 1.5).toFloat()
        val p4BellPitch = EnchantSettings.getDouble(s, "anim-p4-bell-pitch", 2.0).toFloat()
        val p4OrbVol = EnchantSettings.getDouble(s, "anim-p4-orb-volume", 1.0).toFloat()
        val p4OrbPitch = EnchantSettings.getDouble(s, "anim-p4-orb-pitch", 1.8).toFloat()

        world.spawnParticle(Particle.CRIT, chest, p0CritCount, 0.9, 0.9, 0.9, 0.5)
        world.playSound(loc, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, p0SoundVol, p0SoundPitch)

        Bukkit.getScheduler().runTaskLater(plugin, Runnable {
            if (!world.isChunkLoaded(loc.blockX shr 4, loc.blockZ shr 4)) return@Runnable
            spawnGoldRing(world, loc.clone().add(0.0, 0.3, 0.0), ring0Radius, ring0Points, ringColor, ringDustSize)
            world.playSound(loc, Sound.BLOCK_NOTE_BLOCK_BELL, bellVol, p1BellPitch)
        }, phase1Delay)

        Bukkit.getScheduler().runTaskLater(plugin, Runnable {
            if (!world.isChunkLoaded(loc.blockX shr 4, loc.blockZ shr 4)) return@Runnable
            spawnGoldRing(world, loc.clone().add(0.0, 0.9, 0.0), ring1Radius, ring1Points, ringColor, ringDustSize)
            world.spawnParticle(Particle.FIREWORKS_SPARK, chest, p2FireworksCount, 0.3, 0.6, 0.3, 0.18)
            world.playSound(loc, Sound.BLOCK_NOTE_BLOCK_BELL, bellVol, p2BellPitch)
        }, phase2Delay)

        Bukkit.getScheduler().runTaskLater(plugin, Runnable {
            if (!world.isChunkLoaded(loc.blockX shr 4, loc.blockZ shr 4)) return@Runnable
            spawnGoldRing(world, loc.clone().add(0.0, 1.5, 0.0), ring2Radius, ring2Points, ringColor, ringDustSize)
            world.spawnParticle(Particle.CRIT, chest.clone().add(0.0, 0.6, 0.0), p3CritCount, 0.3, 0.3, 0.3, 0.2)
            world.playSound(loc, Sound.BLOCK_NOTE_BLOCK_BELL, bellVol, p3BellPitch)
        }, phase3Delay)

        Bukkit.getScheduler().runTaskLater(plugin, Runnable {
            if (!world.isChunkLoaded(loc.blockX shr 4, loc.blockZ shr 4)) return@Runnable
            spawnGoldRing(world, loc.clone().add(0.0, 1.9, 0.0), ring3Radius, ring3Points, ringColor, ringDustSize)
            world.spawnParticle(Particle.CRIT, chest.clone().add(0.0, 1.0, 0.0), p4CritCount, 0.15, 0.15, 0.15, 0.4)
            world.playSound(loc, Sound.BLOCK_NOTE_BLOCK_BELL, p4BellVol, p4BellPitch)
            world.playSound(loc, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, p4OrbVol, p4OrbPitch)
        }, phase4Delay)
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun spawnGoldRing(
        world: org.bukkit.World,
        center: Location,
        radius: Double,
        points: Int,
        color: org.bukkit.Color,
        dustSize: Float
    ) {
        val options = Particle.DustOptions(color, dustSize)
        val step = 2.0 * Math.PI / points
        for (i in 0 until points) {
            val angle = i * step
            val x = center.x + radius * Math.cos(angle)
            val z = center.z + radius * Math.sin(angle)
            world.spawnParticle(
                Particle.REDSTONE,
                Location(world, x, center.y, z),
                1, 0.0, 0.0, 0.0, 0.0, options
            )
        }
    }

    /**
     * Инкапсулирует отдельный шаг обработки игрового события.
     */
    private fun callAbility(player: Player, enchantId: String, item: ItemStack?, target: Entity?) {
        val abilityEvent = NeuroAbilityUseEvent(player, "enchant_$enchantId", item, "enchant_proc", target)
        Bukkit.getPluginManager().callEvent(abilityEvent)
    }
}
