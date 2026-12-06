package com.nexwave.neuro.weapon.impl

import com.nexwave.neuro.NeuroTech
import com.nexwave.neuro.api.Keys
import com.nexwave.neuro.items.CustomItem
import com.nexwave.neuro.items.ItemManager
import com.nexwave.neuro.items.ItemTextComponents
import com.nexwave.neuro.weapon.WeaponHandler
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.entity.Entity
import org.bukkit.entity.Fireball
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileHitEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.CrossbowMeta
import org.bukkit.metadata.FixedMetadataValue
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.bukkit.Material
import org.bukkit.scheduler.BukkitRunnable
import java.util.concurrent.ThreadLocalRandom

/**
 * Содержит логику, связанную с модулем оружия.
 */
class PulseRifle(override val id: String) : WeaponHandler() {
    private val shotCounts = mutableMapOf<java.util.UUID, Int>()

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onShoot(player: Player, item: ItemStack, event: Event) {
        if (event is EntityShootBowEvent) {
            event.isCancelled = true
            event.projectile.remove()
            clearVanillaCharge(item)

            val projectile = spawnProjectile(player)
            startProjectileTrail(projectile)
            handleShot(player, projectile)
        }
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    override fun onInteract(player: Player, item: ItemStack, event: Event) {
        // Keep the technical projectile charged until EntityShootBowEvent consumes it.
    }

    override fun onHit(player: Player, target: Entity?, event: Event) {
        if (event is ProjectileHitEvent) {
            val projectile = event.entity
            if (!projectile.hasMetadata(Keys.WEAPON_ID_TAG)) return

            spawnExplosionSphere(projectile.location)

            if (event.hitBlock != null) {
                projectile.remove()
            }
        } else if (event is org.bukkit.event.entity.EntityDamageByEntityEvent && target is LivingEntity) {
            val projectile = event.damager
            if (!projectile.hasMetadata(Keys.WEAPON_ID_TAG)) return

            target.fireTicks = 0
            event.damage = getDouble("base-damage", 4.0)

            if (projectile.hasMetadata(Keys.PULSE_FIRE_CORE_TAG)) {
                target.fireTicks = getInt("fire-hit-ticks", 60)
                event.damage = getDouble("fire-damage", 8.0)
                spawnParticle(target, "fire-hit-particle", "FLAME", 20)
                playSound(target.location, "fire-hit-sound", "ENTITY_GENERIC_EXPLODE", 0.5f, 2f)
            }

            if (projectile.hasMetadata(Keys.PULSE_EMP_SHOT_TAG)) {
                val duration = (getDouble("emp-duration", 5.0) * 20).toInt()
                target.addPotionEffect(PotionEffect(PotionEffectType.BLINDNESS, duration, getInt("emp-blindness-amplifier", 0)))
                target.addPotionEffect(PotionEffect(PotionEffectType.WEAKNESS, duration, getInt("emp-weakness-amplifier", 255)))
                spawnParticle(target, "emp-hit-particle", "CRIT_MAGIC", 30)
                playSound(target.location, "emp-hit-sound", "BLOCK_BEACON_DEACTIVATE", 1f, 1.5f)
                player.sendMessage(NeuroTech.instance.messagesConfig.getMessage("weapon.pulse.emp_hit"))
            }

            NeuroTech.instance.server.scheduler.runTask(NeuroTech.instance, Runnable { projectile.remove() })
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun spawnProjectile(player: Player): Fireball {
        val projectile = player.launchProjectile(Fireball::class.java)

        projectile.setIsIncendiary(false)
        projectile.yield = 0.0f

        projectile.velocity = player.eyeLocation.direction.normalize().multiply(getDouble("projectile-speed", 2.4))
        projectile.setMetadata(Keys.WEAPON_ID_TAG, FixedMetadataValue(NeuroTech.instance, id))
        return projectile
    }

    /**
     * Запускает сопутствующий визуальный или звуковой эффект.
     */
    private fun playSound(player: Player, keyBase: String, defaultSound: String, defaultVol: Float, defaultPitch: Float) {
        val soundName = getString(keyBase, defaultSound)
        if (soundName.equals("NONE", ignoreCase = true) || soundName.equals("false", ignoreCase = true)) return

        try {
            val sound = Sound.valueOf(soundName.uppercase())
            val volume = getDouble("$keyBase-volume", defaultVol.toDouble()).toFloat()
            val pitch = getDouble("$keyBase-pitch", defaultPitch.toDouble()).toFloat()
            player.playSound(player.location, sound, volume, pitch)
        } catch (e: IllegalArgumentException) {
            NeuroTech.instance.logger.warning("PulseRifle: Invalid sound '$soundName'")
        }
    }

    /**
     * Запускает сопутствующий визуальный или звуковой эффект.
     */
    private fun playSound(location: org.bukkit.Location, keyBase: String, defaultSound: String, defaultVol: Float, defaultPitch: Float) {
        val soundName = getString(keyBase, defaultSound)
        if (soundName.equals("NONE", ignoreCase = true) || soundName.equals("false", ignoreCase = true)) return

        try {
            val sound = Sound.valueOf(soundName.uppercase())
            val volume = getDouble("$keyBase-volume", defaultVol.toDouble()).toFloat()
            val pitch = getDouble("$keyBase-pitch", defaultPitch.toDouble()).toFloat()
            location.world?.playSound(location, sound, volume, pitch)
        } catch (e: IllegalArgumentException) {
            NeuroTech.instance.logger.warning("PulseRifle: Invalid sound '$soundName'")
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun spawnParticle(entity: Entity, keyBase: String, defaultParticle: String, defaultCount: Int) {
        val particleName = getString(keyBase, defaultParticle)
        if (particleName.equals("NONE", ignoreCase = true) || particleName.equals("false", ignoreCase = true)) return

        try {
            val particle = Particle.valueOf(particleName.uppercase())
            val count = getDouble("$keyBase-count", defaultCount.toDouble()).toInt()
            entity.world.spawnParticle(particle, entity.location, count, 0.5, 0.5, 0.5, 0.1)
        } catch (e: IllegalArgumentException) {
            NeuroTech.instance.logger.warning("PulseRifle: Invalid particle '$particleName'")
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun startProjectileTrail(projectile: Entity) {
        val interval = getInt("trail-interval-ticks", 1).coerceAtLeast(1).toLong()
        object : BukkitRunnable() {

            /**
             * Инкапсулирует отдельный шаг внутренней логики модуля.
             */
            override fun run() {
                if (!projectile.isValid || projectile.isDead) {
                    cancel()
                    return
                }
                spawnTrailParticle(projectile, "trail-particle", "FLAME", 4)
                spawnTrailParticle(projectile, "trail-accent-particle", "SMOKE_NORMAL", 2)
            }
        }.runTaskTimer(NeuroTech.instance, 0L, interval)
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun spawnTrailParticle(projectile: Entity, keyBase: String, defaultParticle: String, defaultCount: Int) {
        val particleName = getString(keyBase, defaultParticle)
        if (particleName.equals("NONE", ignoreCase = true) || particleName.equals("false", ignoreCase = true)) return

        val particle = runCatching { Particle.valueOf(particleName.uppercase()) }.getOrNull() ?: return
        val count = getInt("$keyBase-count", defaultCount).coerceAtLeast(1)
        val offset = getDouble("$keyBase-offset", 0.06)
        val extra = getDouble("$keyBase-extra", 0.0)
        projectile.world.spawnParticle(particle, projectile.location, count, offset, offset, offset, extra)
    }

    /**
     * Обрабатывает основной сценарий и применяет связанную бизнес-логику.
     */
    private fun handleShot(player: Player, projectile: Entity) {
        val playerId = player.uniqueId
        val currentShots = shotCounts.getOrDefault(playerId, 0) + 1
        shotCounts[playerId] = currentShots

        if (currentShots % getInt("shots-for-emp", 5) == 0) {
            projectile.setMetadata(Keys.PULSE_EMP_SHOT_TAG, FixedMetadataValue(NeuroTech.instance, true))
            playSound(player, "emp-shoot-sound", "ENTITY_FIREWORK_ROCKET_LAUNCH", 1f, 0.5f)
        } else if (ThreadLocalRandom.current().nextDouble() * 100 < getDouble("fire-chance", 30.0)) {
            projectile.setMetadata(Keys.PULSE_FIRE_CORE_TAG, FixedMetadataValue(NeuroTech.instance, true))
            playSound(player, "fire-shoot-sound", "ENTITY_BLAZE_SHOOT", 1f, 1f)
        } else {
            playSound(player, "normal-shoot-sound", "ENTITY_ARROW_SHOOT", 1f, 2f)
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun consumeAmmoIfNeeded(player: Player): Boolean {
        val ammoMaterial = resolveAmmoMaterial() ?: return false
        val perShot = getInt("ammo-per-shot", 1).coerceAtLeast(1)
        val available = countAmmo(player, ammoMaterial)
        if (available < perShot) return false

        consumeAmmo(player, ammoMaterial, perShot)
        return true
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun countAmmo(player: Player, ammoMaterial: Material): Int {
        var total = 0
        for (stack in player.inventory.contents) {
            if (stack == null || stack.type == Material.AIR) continue
            if (stack.type == ammoMaterial) {
                total += stack.amount
            }
        }
        return total
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun consumeAmmo(player: Player, ammoMaterial: Material, amount: Int) {
        var remaining = amount
        val inv = player.inventory
        for (slot in 0 until inv.size) {
            val stack = inv.getItem(slot) ?: continue
            if (stack.type == Material.AIR) continue
            if (stack.type != ammoMaterial) continue

            val take = minOf(stack.amount, remaining)
            stack.amount = stack.amount - take
            if (stack.amount <= 0) {
                inv.setItem(slot, null)
            } else {
                inv.setItem(slot, stack)
            }
            remaining -= take
            if (remaining <= 0) break
        }
    }

    /**
     * Определяет итоговое значение с учетом текущего контекста.
     */
    private fun resolveAmmoMaterial(): Material? {
        val ammoItemId = getString("ammo-item-id", "").trim()
        if (ammoItemId.isEmpty()) return null
        return ItemManager.getItemById(ammoItemId)?.material
    }

    /**
     * Обрабатывает входящее событие и применяет логику модуля.
     */
    fun onCrossbowLoad(player: Player, item: ItemStack): Boolean {
        val meta = item.itemMeta as? CrossbowMeta ?: return false
        val technicalProjectile = buildTechnicalChargedProjectile() ?: return false
        if (!consumeAmmoIfNeeded(player)) {
            sendNoAmmoMessage(player)
            return false
        }
        runCatching {
            meta.setChargedProjectiles(listOf(technicalProjectile))
        }.onFailure {
            meta.addChargedProjectile(technicalProjectile)
        }
        item.itemMeta = meta
        playSound(player, "load-sound", "ITEM_CROSSBOW_LOADING_END", 1f, 1f)
        return true
    }

    /**
     * Собирает итоговый объект из подготовленных данных.
     */
    private fun buildTechnicalChargedProjectile(): ItemStack? {
        val ammoItemId = getString("ammo-item-id", "").trim()
        if (ammoItemId.isEmpty()) return null

        val ammoDefinition = ItemManager.getItemById(ammoItemId)
        val actualAmmo = ammoDefinition?.let { ItemManager.createItemStack(it) } ?: ItemStack(resolveAmmoMaterial() ?: return null)
        actualAmmo.amount = 1
        if (isSupportedCrossbowProjectile(actualAmmo.type)) {
            return actualAmmo
        }

        return buildFallbackChargedProjectile(actualAmmo, ammoDefinition)
    }

    /**
     * Собирает итоговый объект из подготовленных данных.
     */
    private fun buildFallbackChargedProjectile(source: ItemStack, ammoDefinition: CustomItem?): ItemStack {
        val projectile = ItemStack(Material.FIREWORK_ROCKET)
        val projectileMeta = projectile.itemMeta ?: return projectile
        val sourceMeta = source.itemMeta

        if (sourceMeta != null) {
            if (sourceMeta.hasDisplayName()) {
                ItemTextComponents.copyName(sourceMeta, projectileMeta)
            } else if (ammoDefinition != null) {
                ItemTextComponents.setName(projectileMeta, ammoDefinition.name)
            }
            if (sourceMeta.hasLore()) {
                ItemTextComponents.copyLore(sourceMeta, projectileMeta)
            }
            if (sourceMeta.hasCustomModelData()) {
                projectileMeta.setCustomModelData(sourceMeta.customModelData)
            }
            projectileMeta.isUnbreakable = sourceMeta.isUnbreakable
            if (sourceMeta.itemFlags.isNotEmpty()) {
                projectileMeta.addItemFlags(*sourceMeta.itemFlags.toTypedArray())
            }
            for ((enchant, level) in sourceMeta.enchants) {
                projectileMeta.addEnchant(enchant, level, true)
            }
        } else if (ammoDefinition != null) {
            ItemTextComponents.setName(projectileMeta, ammoDefinition.name)
        }

        projectile.itemMeta = projectileMeta
        projectile.amount = 1
        return projectile
    }

    /**
     * Проверяет, выполняется ли условие, важное для текущей логики.
     */
    private fun isSupportedCrossbowProjectile(material: Material): Boolean {
        return material == Material.ARROW ||
                material == Material.SPECTRAL_ARROW ||
                material == Material.TIPPED_ARROW ||
                material == Material.FIREWORK_ROCKET
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun clearVanillaCharge(item: ItemStack) {
        val meta = item.itemMeta as? CrossbowMeta ?: return
        if (!meta.hasChargedProjectiles()) return
        runCatching {
            meta.setChargedProjectiles(emptyList())
        }.onFailure {
            runCatching {
                meta.chargedProjectiles.clear()
            }
        }
        item.itemMeta = meta
    }

    /**
     * Отправляет данные или уведомление в нужную точку системы.
     */
    private fun sendNoAmmoMessage(player: Player) {
        val msg = NeuroTech.instance.messagesConfig.getMessage("weapon.pulse.no_ammo")
        if (msg.isNotBlank()) {
            player.sendMessage(msg)
        }
    }

    /**
     * Инкапсулирует отдельный шаг внутренней логики модуля.
     */
    private fun spawnExplosionSphere(location: org.bukkit.Location) {
        val particleName = getString("explosion-particle", "FLAME")
        if (particleName.equals("NONE", ignoreCase = true) || particleName.equals("false", ignoreCase = true)) return

        val particle = runCatching { Particle.valueOf(particleName.uppercase()) }.getOrNull() ?: Particle.FLAME
        val radius = getDouble("explosion-radius", 0.8)
        val density = getInt("explosion-density", 50).coerceAtLeast(1)

        val world = location.world ?: return
        val offset = 2.0 / density
        val increment = Math.PI * (3.0 - Math.sqrt(5.0))

        for (i in 0 until density) {
            val y = ((i * offset) - 1) + (offset / 2)
            val r = Math.sqrt(1 - y * y)
            val phi = i * increment

            val x = Math.cos(phi) * r
            val z = Math.sin(phi) * r

            world.spawnParticle(
                particle,
                location.clone().add(x * radius, y * radius, z * radius),
                1, 0.0, 0.0, 0.0, 0.01
            )
        }
    }
}
